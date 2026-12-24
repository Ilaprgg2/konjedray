<div align="center">

# Konjed Ray

A beautiful Xray VPN client for Android.

**[Download 1.5 beta](https://github.com/konjeddev/konjedray/releases)** · [Telegram](https://t.me/vpnizen)

![Konjed Ray in six of its themes](docs/screenshots.png)

</div>

## 1.5 beta

Swipe right to delete a server and use Undo to restore it. Swipe left for JSON. Compact rows now include the protocol and address. The field editor uses 30% less space between fields.

Long-press a subscription tab and choose Delete, then confirm removal of the subscription and its servers. Deleting the connected server or a hop in the active chain stops the VPN.

## 1.4 beta

Tap the pencil for fields, swipe left for JSON, or long-press a server to delete it. Pasted JSON opens directly in the JSON editor. Server rows show the port and TLS or REALITY when configured.

Tap the globe beside Address to resolve the address locally and send its public IP to ipwho.is over HTTPS. This shows the endpoint country, which may be a CDN location. Choose **Use as name** and save to rename the server.

Core logs highlight levels, timestamps and connection IDs. The trash button clears the current log without stopping Xray.

## 1.3 beta

Open **Settings → Core logs** to choose Off, Error, Warning (default), Info or Debug. Changing the level restarts an active core and clears the previous session. Verbose logs may include destinations. Access logging stays off.

Subscription update messages now appear at the top of the screen.

## 1.2 beta

Choose **Newest** in core settings for Xray 26.12.22. The older core remains at 26.2.6.

- **MASQUE** uses TLS. Select HTTP/3 or HTTP/2, enter your endpoint and credentials, and optionally set the path, host, SNI and DNS addresses. For **Cloudflare WARP**, select your HTTP version, enable the switch and paste a local Usque config using **Import Usque JSON from clipboard**, or enter both keys and the assigned tunnel addresses manually. Check the endpoint before saving. The importer ignores the account ID and access token. Clear your clipboard after import. Advanced JSON still supports headers and xmux.
- **VLESS → XDrive** requires a VLESS encryption value from the server. Paste the contents of the server-provided client `xdriveSettings` object into the JSON field. The editor accepts `s3`, `google-drive` and `template`. Use a dedicated storage account with limited access. For S3 and Google Drive, enter the storage front address and port supplied by the operator. Xray uses them to reach storage.
- Konjed Ray links use `masque://user:password@host:443?alpn=h3` and VLESS links with `type=xdrive` and URL-encoded `xdriveSettings`. Other clients may use different formats. Links and QR codes contain credentials, including any storage secrets. Share privately.

## Features

- **Every Xray share link:** VLESS, VMess, Trojan, Shadowsocks, Hysteria2, WireGuard, SOCKS and HTTP, with raw/TCP, WebSocket, HTTPUpgrade, gRPC, XHTTP and mKCP, over TLS or REALITY
- **Subscriptions**, clipboard import, QR codes, or a full JSON config of your own
- **Response-time test** for every server: pull the list down to test them all
- **Share over hotspot:** other devices on your hotspot or Wi-Fi can use the VPN through a proxy
- Chains of up to 5 servers, a DNS leak guard, picking which apps use the VPN, and a Quick Settings tile
- Many color themes, lots of animation, and Konjed the cockatiel 🐦
- English, Persian, Russian and Chinese

## Which file do I download?

Every release has two APKs:

| File | For |
| --- | --- |
| `…-arm64-v8a.apk` | Almost every phone from the last ~8 years. Pick this if you're not sure. |
| `…-armeabi-v7a.apk` | Older or low-end phones with a 32-bit processor. |

Needs Android 8.0 or newer.

## How it's built

A new release is built automatically by GitHub Actions as a prerelease on every push to `beta` (see `.github/workflows/build.yml`):

1. `scripts/build-native.sh` builds the core: [Xray-core](https://github.com/XTLS/Xray-core) (via the Go wrapper in `libkray/` and gomobile), Xray 26.2.6 as a separate program for older servers, and [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel) for the VPN tunnel.
2. Gradle builds and signs one APK per processor type.
3. Both APKs are published as a release.

The signing key is never stored in the repo. GitHub Actions reads it from the repository's secrets: `KEYSTORE_BASE64` (the keystore file, base64), `KEYSTORE_PASSWORD`, and optionally `KEY_ALIAS` and `KEY_PASSWORD`.

To build it yourself, you need JDK 21, Go 1.27, the Android SDK and NDK 30.0.16248370:

```sh
export ANDROID_HOME=… ANDROID_NDK_HOME=$ANDROID_HOME/ndk/30.0.16248370
bash scripts/build-native.sh
./gradlew :app:assembleRelease   # signing: put konjedray.jks + keystore.properties in the project folder
```

<div align="center">

Made with ❤️ using Claude

</div>
