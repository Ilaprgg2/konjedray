package libkray

// "Allow insecure" for TLS servers.
//
// Xray removed allowInsecure, so the core refuses any config that still has it.
// Its replacement is pinning: the config names the one certificate it accepts.
// So for every outbound with "allowInsecure": true we ask the server for its
// certificate right before starting (same TLS settings, no checks) and pin
// exactly that one. The core itself stays unmodified.

import (
	"context"
	"crypto/sha256"
	gotls "crypto/tls"
	"crypto/x509"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"net"
	"strconv"
	"strings"
	"time"

	"github.com/apernet/quic-go"

	xnet "github.com/xtls/xray-core/common/net"
	"github.com/xtls/xray-core/common/net/cnc"
	"github.com/xtls/xray-core/core"
	"github.com/xtls/xray-core/features/dns"
	"github.com/xtls/xray-core/features/outbound"
	"github.com/xtls/xray-core/infra/conf"
	"github.com/xtls/xray-core/transport/internet"
	"github.com/xtls/xray-core/transport/internet/tls"
)

const (
	insecureKey = "allowInsecure"
	probeTime   = 8 * time.Second
	// a hash no certificate has, for servers whose certificate couldn't be read
	noCert = "0000000000000000000000000000000000000000000000000000000000000000"
)

type obj = map[string]any

func child(m obj, key string) obj {
	c, _ := m[key].(obj)
	return c
}

func text(m obj, key string) string {
	s, _ := m[key].(string)
	return s
}

func truthy(v any) bool {
	switch b := v.(type) {
	case bool:
		return b
	case json.Number:
		return b != "0"
	case string:
		return b == "1" || strings.EqualFold(b, "true")
	}
	return false
}

// decode keeps numbers exactly as written.
func decode(s string) (obj, error) {
	var m obj
	d := json.NewDecoder(strings.NewReader(s))
	d.UseNumber()
	return m, d.Decode(&m)
}

func encode(m obj) (string, error) {
	var b strings.Builder
	e := json.NewEncoder(&b)
	e.SetEscapeHTML(false)
	err := e.Encode(m)
	return b.String(), err
}

// removeAll deletes every allowInsecure, wherever it is.
func removeAll(v any) {
	switch x := v.(type) {
	case obj:
		delete(x, insecureKey)
		for _, c := range x {
			removeAll(c)
		}
	case []any:
		for _, c := range x {
			removeAll(c)
		}
	}
}

// StripInsecure removes allowInsecure from a config, so a core can check the rest of it.
func StripInsecure(configJSON string) string {
	if !strings.Contains(configJSON, insecureKey) {
		return configJSON
	}
	m, err := decode(configJSON)
	if err != nil {
		return configJSON
	}
	removeAll(m)
	s, err := encode(m)
	if err != nil {
		return configJSON
	}
	return s
}

// target is one TLS server of an outbound: its main address, or a separate XHTTP download address.
type target struct {
	stream obj
	host   string
	port   string
}

func portText(v any) string {
	switch p := v.(type) {
	case json.Number:
		return p.String()
	case string:
		return p
	}
	return ""
}

func targets(ob obj) []target {
	stream := child(ob, "streamSettings")
	if stream == nil {
		return nil
	}
	set := child(ob, "settings")
	for _, k := range []string{"vnext", "servers"} {
		if l, ok := set[k].([]any); ok && len(l) > 0 {
			if first, ok := l[0].(obj); ok {
				set = first
			}
		}
	}
	out := []target{{stream, text(set, "address"), portText(set["port"])}}
	for _, k := range []string{"xhttpSettings", "splithttpSettings"} {
		x := child(stream, k)
		for _, d := range []obj{child(x, "downloadSettings"), child(child(x, "extra"), "downloadSettings")} {
			if d != nil {
				out = append(out, target{d, text(d, "address"), portText(d["port"])})
			}
		}
	}
	return out
}

// wantsPin reports whether t asks for allowInsecure and has nothing stricter set.
func wantsPin(t target) bool {
	ts := child(t.stream, "tlsSettings")
	return ts != nil && truthy(ts[insecureKey]) && text(t.stream, "security") == "tls" &&
		text(ts, "pinnedPeerCertSha256") == "" && text(ts, "verifyPeerCertByName") == ""
}

type resolver struct {
	obs  []obj
	done map[int]error
}

func (r *resolver) find(tag string) int {
	for i, o := range r.obs {
		if text(o, "tag") == tag {
			return i
		}
	}
	return -1
}

func via(t target) string { return text(child(t.stream, "sockopt"), "dialerProxy") }

// resolve pins outbound i, after the outbounds it dials through.
func (r *resolver) resolve(i int) error {
	if err, ok := r.done[i]; ok {
		return err
	}
	r.done[i] = errors.New("the outbounds dial through each other in a circle")
	var first error
	for _, t := range targets(r.obs[i]) {
		hop := via(t)
		if hop != "" {
			j := r.find(hop)
			if j < 0 {
				continue // the core reports this itself
			}
			if err := r.resolve(j); err != nil && first == nil {
				first = err
			}
		}
		if !wantsPin(t) {
			continue
		}
		var pin string
		err := first
		if err == nil {
			pin, err = r.probe(t, hop)
		}
		ts := child(t.stream, "tlsSettings")
		delete(ts, insecureKey)
		if err != nil {
			pin = noCert
			if first == nil {
				first = fmt.Errorf("couldn't read the certificate of %s: %w", t.host, err)
			}
		}
		ts["pinnedPeerCertSha256"] = pin
	}
	r.done[i] = first
	return first
}

func (r *resolver) probe(t target, hop string) (string, error) {
	if hop != "" {
		// a small temporary core with just the servers in between
		var need []any
		for tag := hop; tag != ""; {
			j := r.find(tag)
			if j < 0 || len(need) > len(r.obs) {
				break
			}
			need = append(need, r.obs[j])
			tag = text(child(child(r.obs[j], "streamSettings"), "sockopt"), "dialerProxy")
		}
		s, err := encode(obj{"log": obj{"loglevel": "none"}, "outbounds": need})
		if err != nil {
			return "", err
		}
		cfg, err := load(StripInsecure(s))
		if err != nil {
			return "", err
		}
		inst, err := core.New(cfg)
		if err != nil {
			return "", err
		}
		defer restoreDialer()
		defer inst.Close()
		if err := inst.Start(); err != nil {
			return "", err
		}
	}
	return probeCert(t)
}

// PinInsecure replaces every allowInsecure in an (newest-format) Xray config with the pinned
// certificate the server shows right now. Configs without allowInsecure come back unchanged.
// It connects to the servers, so it can take a moment; it fails only if the main server's
// certificate can't be read.
func PinInsecure(configJSON string) (string, error) {
	if !strings.Contains(configJSON, insecureKey) {
		return configJSON, nil
	}
	m, err := decode(configJSON)
	if err != nil {
		return "", err
	}
	r := &resolver{done: map[int]error{}}
	list, _ := m["outbounds"].([]any)
	for _, o := range list {
		if ob, ok := o.(obj); ok {
			r.obs = append(r.obs, ob)
		}
	}
	main := r.find("proxy")
	if main < 0 {
		main = 0
	}
	for i := range r.obs {
		if err := r.resolve(i); err != nil && i == main {
			return "", err
		}
	}
	removeAll(m)
	return encode(m)
}

// probeCert connects to t the way Xray would and returns the SHA-256 of the certificate it shows.
func probeCert(t target) (string, error) {
	port, err := strconv.Atoi(t.port)
	if err != nil || t.host == "" {
		return "", errors.New("the config has no server address")
	}
	raw, err := json.Marshal(t.stream)
	if err != nil {
		return "", err
	}
	sc := new(conf.StreamConfig)
	if err := json.Unmarshal([]byte(StripInsecure(string(raw))), sc); err != nil {
		return "", err
	}
	built, err := sc.Build()
	if err != nil {
		return "", err
	}
	ms, err := internet.ToMemoryStreamConfig(built)
	if err != nil {
		return "", err
	}
	tc := tls.ConfigFromStreamSettings(ms)
	if tc == nil {
		return "", errors.New("no TLS settings")
	}
	dest := xnet.TCPDestination(xnet.ParseAddress(t.host), xnet.Port(port))
	opts := []tls.Option{tls.WithDestination(dest)}
	h11 := ms.ProtocolName == "websocket" || ms.ProtocolName == "httpupgrade"
	if h11 {
		opts = append(opts, tls.WithNextProto("http/1.1"))
	}
	cfg := tc.GetTLSConfig(opts...)
	cfg.ClientSessionCache = nil
	cfg.SessionTicketsDisabled = true
	cfg.InsecureSkipVerify = true
	var leaf []byte
	cfg.VerifyPeerCertificate = func(certs [][]byte, _ [][]*x509.Certificate) error {
		if len(certs) > 0 {
			leaf = certs[0]
		}
		return nil
	}

	ctx, cancel := context.WithTimeout(context.Background(), probeTime)
	defer cancel()
	isH3 := ms.ProtocolName == "hysteria" ||
		(ms.ProtocolName == "splithttp" && len(tc.NextProtocol) == 1 && tc.NextProtocol[0] == "h3")
	if isH3 {
		err = shakeQUIC(ctx, ms, dest, cfg)
	} else {
		err = shakeTCP(ctx, ms, dest, cfg, tc.Fingerprint, h11)
	}
	if leaf == nil {
		if err == nil {
			err = errors.New("it showed no certificate")
		}
		return "", err
	}
	// the certificate is known even if the server closed the connection afterwards
	sum := sha256.Sum256(leaf)
	return hex.EncodeToString(sum[:]), nil
}

func shakeTCP(ctx context.Context, ms *internet.MemoryStreamConfig, dest xnet.Destination, cfg *gotls.Config, fp string, h11 bool) error {
	var conn net.Conn
	var err error
	switch {
	case ms.ProtocolName == "mkcp":
		plain := *ms
		plain.SecurityType, plain.SecuritySettings = "", nil
		conn, err = internet.Dial(ctx, dest, &plain)
	case ms.FinalMask != nil:
		conn, err = ms.FinalMask.DialTCP(ctx, dest)
	default:
		conn, err = internet.DialSystem(ctx, dest, ms.SocketSettings)
	}
	if err != nil {
		return err
	}
	defer conn.Close()
	stop := context.AfterFunc(ctx, func() { conn.Close() })
	defer stop()
	if id := tls.GetFingerprint(fp); id != nil {
		u := tls.UClient(conn, cfg, id).(*tls.UConn)
		if h11 {
			return u.WebsocketHandshakeContext(ctx)
		}
		return u.HandshakeContext(ctx)
	}
	return gotls.Client(conn, cfg).HandshakeContext(ctx)
}

func shakeQUIC(ctx context.Context, ms *internet.MemoryStreamConfig, dest xnet.Destination, cfg *gotls.Config) error {
	dest.Network = xnet.Network_UDP
	var conn net.Conn
	var err error
	if ms.FinalMask != nil {
		conn, err = ms.FinalMask.DialUDP(ctx, dest)
	} else {
		conn, err = internet.DialSystem(ctx, dest, ms.SocketSettings)
	}
	if err != nil {
		return err
	}
	var pc net.PacketConn
	var addr net.Addr
	switch c := conn.(type) {
	case *xnet.PacketConnWrapper:
		pc, addr = c.PacketConn, c.RemoteAddr()
	case *cnc.Connection:
		pc, addr = &internet.FakePacketConn{Conn: c}, &net.UDPAddr{IP: []byte{0, 0, 0, 0}}
	default:
		conn.Close()
		return fmt.Errorf("unexpected connection type %T", conn)
	}
	parrot, gso := true, false
	if q := ms.QuicParams; q != nil {
		parrot, gso = !q.DisableChromeParrot, q.DisableGSO
	}
	tr := &quic.Transport{Conn: pc, DisableGSO: gso}
	// the socket first: inside a chain, the transport would otherwise wait forever for one more packet
	defer func() { pc.Close(); conn.Close(); go tr.Close() }()
	if parrot {
		tr.ConnectionIDGenerator = quic.ZeroLengthConnectionIDGenerator{}
		cfg.GetCertificate = nil
	}
	cfg.NextProtos = []string{"h3"}
	qc, err := tr.Dial(ctx, addr, cfg, &quic.Config{ChromeParrot: parrot, HandshakeIdleTimeout: probeTime})
	if err != nil {
		return err
	}
	return qc.CloseWithError(0, "")
}

// restoreDialer points Xray's global dialer back at the running core. Every core that's created,
// even a temporary one for a test, takes it over, and then a running chain can't find its hops.
func restoreDialer() {
	mu.Lock()
	defer mu.Unlock()
	if instance == nil {
		return
	}
	dc, _ := instance.GetFeature(dns.ClientType()).(dns.Client)
	om, _ := instance.GetFeature(outbound.ManagerType()).(outbound.Manager)
	if om != nil {
		internet.InitSystemDialer(dc, om)
	}
}
