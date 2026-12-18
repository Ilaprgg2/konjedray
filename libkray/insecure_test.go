package libkray

// Runs real Xray servers with self-signed certificates on this machine and connects to them.
// XRAY_BIN = an xray binary for the servers (XRAY_OLD = 26.2.6, optional).

import (
	"bytes"
	"crypto/ecdsa"
	"crypto/elliptic"
	"crypto/rand"
	"crypto/x509"
	"crypto/x509/pkix"
	"encoding/json"
	"encoding/pem"
	"fmt"
	"math/big"
	"net"
	"net/http"
	"net/http/httptest"
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"testing"
	"time"
)

func selfSigned(t *testing.T, dir string) (string, string) {
	k, _ := ecdsa.GenerateKey(elliptic.P256(), rand.Reader)
	tpl := &x509.Certificate{SerialNumber: big.NewInt(time.Now().UnixNano()), Subject: pkix.Name{CommonName: "wrong.example"},
		DNSNames: []string{"wrong.example"}, NotBefore: time.Now().Add(-48 * time.Hour), NotAfter: time.Now().Add(-24 * time.Hour)} // expired too
	der, err := x509.CreateCertificate(rand.Reader, tpl, tpl, &k.PublicKey, k)
	if err != nil {
		t.Fatal(err)
	}
	kb, _ := x509.MarshalPKCS8PrivateKey(k)
	c, p := filepath.Join(dir, "c.pem"), filepath.Join(dir, "k.pem")
	os.WriteFile(c, pem.EncodeToMemory(&pem.Block{Type: "CERTIFICATE", Bytes: der}), 0600)
	os.WriteFile(p, pem.EncodeToMemory(&pem.Block{Type: "PRIVATE KEY", Bytes: kb}), 0600)
	return c, p
}

func freePort() int {
	l, _ := net.Listen("tcp", "127.0.0.1:0")
	defer l.Close()
	return l.Addr().(*net.TCPAddr).Port
}

func js(v any) string { b, _ := json.Marshal(v); return string(b) }

func merge(a, b obj) obj {
	o := obj{}
	for k, v := range a {
		o[k] = v
	}
	for k, v := range b {
		o[k] = v
	}
	return o
}

const uid = "b831381d-6324-4d53-ad4f-8cda48b30811"

type tcase struct {
	name, proto string
	stream      obj
	tlsX        obj
}

var cases = []tcase{
	{"tcp", "vless", obj{"network": "tcp"}, obj{"fingerprint": "chrome"}},
	{"tcp_nofp_unsafe", "trojan", obj{"network": "tcp"}, obj{"fingerprint": "unsafe"}},
	{"ws", "vmess", obj{"network": "ws", "wsSettings": obj{"path": "/w"}}, obj{"serverName": "wrong.example"}},
	{"httpupgrade", "vless", obj{"network": "httpupgrade", "httpupgradeSettings": obj{"path": "/u"}}, obj{}},
	{"grpc", "vless", obj{"network": "grpc", "grpcSettings": obj{"serviceName": "g"}}, obj{"serverName": "sni.example"}},
	{"xhttp", "vless", obj{"network": "xhttp", "xhttpSettings": obj{"path": "/x"}}, obj{"alpn": []string{"h2"}}},
	{"xhttp_h3", "vless", obj{"network": "xhttp", "xhttpSettings": obj{"path": "/x"}}, obj{"alpn": []string{"h3"}}},
	{"kcp", "vless", obj{"network": "kcp", "kcpSettings": obj{}}, obj{}},
	{"hy2", "hysteria", obj{"network": "hysteria", "hysteriaSettings": obj{"version": 2, "auth": "pw"}}, obj{"alpn": []string{"h3"}}},
	{"hy2_obfs", "hysteria", obj{"network": "hysteria", "hysteriaSettings": obj{"version": 2, "auth": "pw"},
		"finalmask": obj{"udp": []obj{{"type": "salamander", "settings": obj{"password": "obfspass"}}}}}, obj{"alpn": []string{"h3"}}},
}

func inbound(c tcase, port int, cert, key string) obj {
	set := obj{"vless": obj{"clients": []obj{{"id": uid}}, "decryption": "none"}, "vmess": obj{"clients": []obj{{"id": uid}}},
		"trojan": obj{"clients": []obj{{"password": "pw"}}}, "hysteria": obj{"version": 2, "clients": []obj{{"auth": "pw"}}}}[c.proto]
	ts := obj{"certificates": []obj{{"certificateFile": cert, "keyFile": key}}}
	if a, ok := c.tlsX["alpn"]; ok {
		ts["alpn"] = a
	}
	return obj{"listen": "127.0.0.1", "port": port, "protocol": c.proto, "settings": set,
		"streamSettings": merge(c.stream, obj{"security": "tls", "tlsSettings": ts})}
}

func outbnd(c tcase, port int, tag string, insecure bool) obj {
	set := obj{"address": "127.0.0.1", "port": port}
	switch c.proto {
	case "vless":
		set["id"], set["encryption"] = uid, "none"
	case "vmess":
		set["id"] = uid
	case "trojan":
		set["password"] = "pw"
	case "hysteria":
		set["version"] = 2
	}
	ts := merge(c.tlsX, obj{})
	if insecure {
		ts["allowInsecure"] = true
	}
	return obj{"tag": tag, "protocol": c.proto, "settings": set,
		"streamSettings": merge(c.stream, obj{"security": "tls", "tlsSettings": ts})}
}

func startServer(t *testing.T, bin string, ins []obj) *bytes.Buffer {
	dir := t.TempDir()
	f := filepath.Join(dir, "s.json")
	free := obj{"protocol": "freedom", "settings": obj{"finalRules": []obj{{"action": "allow"}}}}
	os.WriteFile(f, []byte(js(obj{"log": obj{"loglevel": "info"}, "inbounds": ins, "outbounds": []obj{free}})), 0600)
	cmd := exec.Command(bin, "run", "-c", f)
	out := &bytes.Buffer{}
	cmd.Stdout, cmd.Stderr = out, out
	if err := cmd.Start(); err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { cmd.Process.Kill(); cmd.Wait() })
	time.Sleep(1200 * time.Millisecond)
	return out
}

func web(t *testing.T) string {
	s := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) { w.WriteHeader(204) }))
	t.Cleanup(s.Close)
	return s.URL
}

func TestInsecure(t *testing.T) {
	bin := os.Getenv("XRAY_BIN")
	if bin == "" {
		t.Skip("XRAY_BIN not set")
	}
	cert, key := selfSigned(t, t.TempDir())
	url := web(t)
	ports := map[string]int{}
	var ins []obj
	for _, c := range cases {
		ports[c.name] = freePort()
		ins = append(ins, inbound(c, ports[c.name], cert, key))
	}
	out := startServer(t, bin, ins)
	for _, c := range cases {
		t.Run(c.name, func(t *testing.T) {
			p := ports[c.name]
			on := js(obj{"log": obj{"loglevel": "none"}, "outbounds": []obj{outbnd(c, p, "proxy", true)}})
			off := js(obj{"log": obj{"loglevel": "none"}, "outbounds": []obj{outbnd(c, p, "proxy", false)}})
			if e := Validate(on); e != "" {
				t.Fatal("validate: ", e)
			}
			ms, err := MeasureDelay(on, url)
			if err != nil {
				lines := strings.Split(out.String(), "\n")
				t.Fatal("insecure on should work: ", err, "\n", strings.Join(lines[max(0, len(lines)-8):], "\n"))
			}
			if _, err := MeasureDelay(off, url); err == nil {
				t.Fatal("without allowInsecure the bad certificate must be refused")
			}
			t.Log(ms, "ms")
		})
	}
	t.Run("chain", func(t *testing.T) {
		a, b := outbnd(cases[0], ports["tcp"], "hop1", true), outbnd(cases[2], ports["ws"], "proxy", true)
		h := outbnd(cases[9], ports["hy2_obfs"], "proxy", true)
		for _, last := range []obj{b, h} {
			last["streamSettings"].(obj)["sockopt"] = obj{"dialerProxy": "hop1"}
			cfg := js(obj{"outbounds": []obj{last, a}})
			if err := Start(cfg); err != nil {
				t.Fatal(err)
			}
			if _, err := MeasureRunning(url); err != nil {
				t.Fatal(err)
			}
			// testing another server must not break the running chain
			if _, err := MeasureDelay(js(obj{"outbounds": []obj{outbnd(cases[3], ports["httpupgrade"], "proxy", true)}}), url); err != nil {
				t.Fatal(err)
			}
			if _, err := MeasureRunning(url); err != nil {
				t.Fatal("chain broken after a test: ", err)
			}
			Stop()
		}
	})
	t.Run("dead server", func(t *testing.T) {
		at := time.Now()
		err := Start(js(obj{"outbounds": []obj{outbnd(cases[0], freePort(), "proxy", true)}}))
		if err == nil || !strings.Contains(err.Error(), "certificate of 127.0.0.1") {
			t.Fatal(err)
		}
		t.Log(err, time.Since(at))
		// an unreachable extra outbound doesn't stop the main one
		if err := Start(js(obj{"outbounds": []obj{outbnd(cases[0], ports["tcp"], "proxy", true), outbnd(cases[0], freePort(), "spare", true)}})); err != nil {
			t.Fatal(err)
		}
		Stop()
	})
	t.Run("old core", func(t *testing.T) {
		old := os.Getenv("XRAY_OLD")
		if old == "" {
			t.Skip()
		}
		for _, c := range []tcase{cases[0], cases[2], cases[5], cases[8]} {
			sp := freePort()
			cfg, err := PinInsecure(js(obj{"inbounds": []obj{{"listen": "127.0.0.1", "port": sp, "protocol": "socks"}},
				"outbounds": []obj{outbnd(c, ports[c.name], "proxy", true)}}))
			if err != nil {
				t.Fatal(err)
			}
			f := filepath.Join(t.TempDir(), "c.json")
			os.WriteFile(f, []byte(cfg), 0600)
			cmd := exec.Command(old, "run", "-c", f)
			o := &bytes.Buffer{}
			cmd.Stdout, cmd.Stderr = o, o
			cmd.Start()
			time.Sleep(time.Second)
			_, err = MeasureSocks(fmt.Sprintf("127.0.0.1:%d", sp), url)
			cmd.Process.Kill()
			cmd.Wait()
			if err != nil {
				t.Fatal(c.name, err, o.String())
			}
		}
	})
}
