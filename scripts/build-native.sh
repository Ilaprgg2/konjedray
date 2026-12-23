#!/usr/bin/env bash
# Builds the native parts of Konjed Ray for arm64-v8a and armeabi-v7a:
#   app/libs/libkray.aar                   Xray (newest) + our Go wrapper "libkray", via gomobile
#   app/src/main/jniLibs/<abi>/libhev-socks5-tunnel.so   the TUN -> SOCKS tunnel
#   app/src/main/jniLibs/<abi>/libxraylegacy.so          Xray 26.2.6 as a separate program
# Needs Go 1.27 and the Android NDK (ANDROID_NDK_HOME). Downloads the sources it needs into ext/.
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
EXT=$ROOT/ext
XRAY_TAG=${XRAY_TAG:-v26.12.22}
XRAY_LEGACY_TAG=${XRAY_LEGACY_TAG:-v26.2.6}
HEV_TAG=${HEV_TAG:-2.9.3}
NDK=${ANDROID_NDK_HOME:?set ANDROID_NDK_HOME to the Android NDK (30.0.16248370)}
: "${ANDROID_HOME:?set ANDROID_HOME to the Android SDK (gomobile needs it)}"
export GOTOOLCHAIN=local GOFLAGS=-buildvcs=false PATH=$(go env GOPATH)/bin:$PATH
APP=$ROOT/app
TC=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin

mkdir -p "$EXT" "$APP/libs" "$APP/src/main/jniLibs/arm64-v8a" "$APP/src/main/jniLibs/armeabi-v7a"
clone() { [ -d "$2/.git" ] || git clone -q --depth 1 -b "$1" "${@:3}" "$2"; }
clone "$XRAY_TAG" "$ROOT/xray" https://github.com/XTLS/Xray-core.git            # used by libkray (go.mod replace ../xray)
if ! git -C "$ROOT/xray" describe --tags --exact-match HEAD 2>/dev/null | grep -Fxq "$XRAY_TAG"; then
  echo "Cached xray/ does not match $XRAY_TAG. Move it aside before rebuilding." >&2
  exit 1
fi
clone "$XRAY_LEGACY_TAG" "$EXT/xray-legacy" https://github.com/XTLS/Xray-core.git
if [ ! -d "$EXT/hev/.git" ]; then
  git clone -q --depth 1 -b "$HEV_TAG" --recursive --shallow-submodules https://github.com/heiher/hev-socks5-tunnel.git "$EXT/hev"
  (cd "$EXT/hev/src" && patch -p0 < "$ROOT/scripts/hev-jni.patch")
fi

echo "== hev-socks5-tunnel"
B=$(mktemp -d); ln -s "$EXT/hev" "$B/jni"
(cd "$B" && "$NDK/ndk-build" NDK_PROJECT_PATH=. APP_BUILD_SCRIPT=jni/Android.mk NDK_APPLICATION_MK=jni/Application.mk \
  "APP_ABI=arm64-v8a armeabi-v7a" APP_PLATFORM=android-26 \
  "APP_CFLAGS=-O3 -DPKGNAME=com/konjed/ray/core -DCLSNAME=TProxy -DLWIP_ERRNO_STDINCLUDE=1" -j"$(nproc)" > "$B/hev.log" 2>&1) || { tail -40 "$B/hev.log"; exit 1; }
for abi in arm64-v8a armeabi-v7a; do cp "$B/libs/$abi/libhev-socks5-tunnel.so" "$APP/src/main/jniLibs/$abi/"; done

echo "== Xray $XRAY_LEGACY_TAG (separate program)"
cd "$EXT/xray-legacy"
CGO_ENABLED=1 GOOS=android GOARCH=arm64 CC=$TC/aarch64-linux-android26-clang \
  go build -trimpath -ldflags "-s -w -checklinkname=0 -buildid=" -o "$APP/src/main/jniLibs/arm64-v8a/libxraylegacy.so" ./main
CGO_ENABLED=1 GOOS=android GOARCH=arm GOARM=7 CC=$TC/armv7a-linux-androideabi26-clang \
  go build -trimpath -ldflags "-s -w -checklinkname=0 -buildid=" -o "$APP/src/main/jniLibs/armeabi-v7a/libxraylegacy.so" ./main

echo "== libkray (Xray $XRAY_TAG) with gomobile"
go install golang.org/x/mobile/cmd/gomobile@latest golang.org/x/mobile/cmd/gobind@latest
cd "$ROOT/libkray"
go get golang.org/x/mobile/bind@latest
gomobile init
gomobile bind -target=android/arm64,android/arm -androidapi 26 -javapkg com.konjed.ray.go -trimpath \
  -ldflags "-checklinkname=0 -s -w" -o "$APP/libs/libkray.aar" .
ls -la "$APP/libs" "$APP/src/main/jniLibs/"*
echo NATIVE_DONE
