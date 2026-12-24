// Package libkray is a small gomobile wrapper around Xray-core for the
// Konjed Ray Android client.
package libkray

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net"
	"net/http"
	neturl "net/url"
	"os"
	"slices"
	"strings"
	"sync"
	"time"

	xlog "github.com/xtls/xray-core/app/log"
	xnet "github.com/xtls/xray-core/common/net"
	"github.com/xtls/xray-core/common/serial"
	"github.com/xtls/xray-core/core"
	_ "github.com/xtls/xray-core/main/distro/all"
)

var (
	mu       sync.Mutex
	instance *core.Instance
)

// InitEnv sets the asset directory used by Xray (geo files etc).
func InitEnv(assetDir string) {
	os.Setenv("xray.location.asset", assetDir)
	os.Setenv("XRAY_LOCATION_ASSET", assetDir)
}

// CoreVersion returns the embedded Xray-core version.
func CoreVersion() string {
	return core.Version()
}

func load(configJSON string) (*core.Config, error) {
	return core.LoadConfig("json", strings.NewReader(configJSON))
}

// Start launches Xray with the given JSON config. Any running instance is stopped first.
func Start(configJSON string) error {
	configJSON, err := PinInsecure(configJSON)
	if err != nil {
		return err
	}
	mu.Lock()
	defer mu.Unlock()
	if instance != nil {
		instance.Close()
		instance = nil
	}
	cfg, err := load(configJSON)
	if err != nil {
		return fmt.Errorf("config: %w", err)
	}
	inst, err := core.New(cfg)
	if err != nil {
		return fmt.Errorf("init: %w", err)
	}
	if err := inst.Start(); err != nil {
		inst.Close()
		return fmt.Errorf("start: %w", err)
	}
	instance = inst
	return nil
}

// Stop shuts down the running instance.
func Stop() error {
	mu.Lock()
	defer mu.Unlock()
	if instance == nil {
		return nil
	}
	err := instance.Close()
	instance = nil
	return err
}

// IsRunning reports whether Xray is running.
func IsRunning() bool {
	mu.Lock()
	defer mu.Unlock()
	return instance != nil
}

// Even a disabled Xray logger replaces the process-wide handler. Temporary
// cores must leave the VPN logger installed, including during parallel checks.
func newTemporaryCore(cfg *core.Config) (*core.Instance, error) {
	logType := serial.GetMessageType(&xlog.Config{})
	cfg.App = slices.DeleteFunc(cfg.App, func(app *serial.TypedMessage) bool {
		return app.Type == logType
	})
	return core.New(cfg)
}

// Validate checks a JSON config without starting it. Returns "" when valid.
func Validate(configJSON string) string {
	cfg, err := load(StripInsecure(configJSON))
	if err != nil {
		return err.Error()
	}
	inst, err := newTemporaryCore(cfg)
	if err != nil {
		return err.Error()
	}
	inst.Close()
	restoreDialer()
	return ""
}

func stripInbounds(configJSON string) (string, error) {
	var m map[string]any
	if err := json.Unmarshal([]byte(configJSON), &m); err != nil {
		return "", err
	}
	delete(m, "inbounds")
	delete(m, "api")
	delete(m, "stats")
	b, err := json.Marshal(m)
	return string(b), err
}

func measure(ctx context.Context, inst *core.Instance, url string) (int64, error) {
	tr := &http.Transport{
		DialContext: func(ctx context.Context, network, addr string) (net.Conn, error) {
			dest, err := xnet.ParseDestination(fmt.Sprintf("%s:%s", network, addr))
			if err != nil {
				return nil, err
			}
			return core.Dial(ctx, inst, dest)
		},
		DisableKeepAlives: false,
	}
	client := &http.Client{Transport: tr, Timeout: 12 * time.Second}
	defer tr.CloseIdleConnections()

	do := func() (int64, error) {
		req, _ := http.NewRequestWithContext(ctx, "GET", url, nil)
		start := time.Now()
		resp, err := client.Do(req)
		if err != nil {
			return -1, err
		}
		io.Copy(io.Discard, resp.Body)
		resp.Body.Close()
		if resp.StatusCode != 204 && resp.StatusCode != 200 {
			return -1, fmt.Errorf("unexpected status %d", resp.StatusCode)
		}
		return time.Since(start).Milliseconds(), nil
	}
	// First request warms up the connection (handshake); second one measures
	// the real round trip, like v2rayNG's "real delay". If the second fails,
	// fall back to the first.
	first, err := do()
	if err != nil {
		return -1, err
	}
	second, err := do()
	if err != nil || second <= 0 {
		return first, nil
	}
	return second, nil
}

// MeasureDelay starts a temporary Xray instance with the given config (inbounds
// removed) and returns the HTTP response time to url in milliseconds.
func MeasureDelay(configJSON string, url string) (int64, error) {
	stripped, err := stripInbounds(configJSON)
	if err != nil {
		return -1, err
	}
	if stripped, err = PinInsecure(stripped); err != nil {
		return -1, err
	}
	cfg, err := load(stripped)
	if err != nil {
		return -1, err
	}
	inst, err := newTemporaryCore(cfg)
	if err != nil {
		return -1, err
	}
	defer restoreDialer()
	if err := inst.Start(); err != nil {
		inst.Close()
		return -1, err
	}
	defer inst.Close()
	ctx, cancel := context.WithTimeout(context.Background(), 15*time.Second)
	defer cancel()
	return measure(ctx, inst, url)
}

// MeasureRunning measures the response time through the currently running instance.
func MeasureRunning(url string) (int64, error) {
	mu.Lock()
	inst := instance
	mu.Unlock()
	if inst == nil {
		return -1, errors.New("not running")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 15*time.Second)
	defer cancel()
	return measure(ctx, inst, url)
}

// FetchRunning downloads a small text page (up to 8 KB) through the running
// instance, e.g. to learn the public IP the VPN gives. Times out after 10 s.
func FetchRunning(url string) (string, error) {
	mu.Lock()
	inst := instance
	mu.Unlock()
	if inst == nil {
		return "", errors.New("not running")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	tr := &http.Transport{
		DialContext: func(ctx context.Context, network, addr string) (net.Conn, error) {
			dest, err := xnet.ParseDestination(fmt.Sprintf("%s:%s", network, addr))
			if err != nil {
				return nil, err
			}
			return core.Dial(ctx, inst, dest)
		},
	}
	defer tr.CloseIdleConnections()
	client := &http.Client{Transport: tr, Timeout: 10 * time.Second}
	req, _ := http.NewRequestWithContext(ctx, "GET", url, nil)
	req.Header.Set("User-Agent", "KonjedRay")
	resp, err := client.Do(req)
	if err != nil {
		return "", err
	}
	defer resp.Body.Close()
	b, err := io.ReadAll(io.LimitReader(resp.Body, 8192))
	if err != nil {
		return "", err
	}
	return string(b), nil
}

// ErrorText trims long error chains for display.
func ErrorText(err string) string {
	if i := strings.LastIndex(err, " > "); i > 0 && len(err) > 200 {
		return err[i+3:]
	}
	return err
}

func socksClient(addr string, timeout time.Duration) (*http.Client, *http.Transport, error) {
	u, err := neturl.Parse("socks5://" + addr)
	if err != nil {
		return nil, nil, err
	}
	tr := &http.Transport{Proxy: http.ProxyURL(u)}
	return &http.Client{Transport: tr, Timeout: timeout}, tr, nil
}

// MeasureSocks measures the HTTP response time to url through a SOCKS5 proxy
// (used for the separate Xray 26.2.6 core, which runs as its own process).
func MeasureSocks(addr string, url string) (int64, error) {
	client, tr, err := socksClient(addr, 12*time.Second)
	if err != nil {
		return -1, err
	}
	defer tr.CloseIdleConnections()
	ctx, cancel := context.WithTimeout(context.Background(), 15*time.Second)
	defer cancel()
	do := func() (int64, error) {
		req, _ := http.NewRequestWithContext(ctx, "GET", url, nil)
		start := time.Now()
		resp, err := client.Do(req)
		if err != nil {
			return -1, err
		}
		io.Copy(io.Discard, resp.Body)
		resp.Body.Close()
		if resp.StatusCode != 204 && resp.StatusCode != 200 {
			return -1, fmt.Errorf("unexpected status %d", resp.StatusCode)
		}
		return time.Since(start).Milliseconds(), nil
	}
	first, err := do()
	if err != nil {
		return -1, err
	}
	second, err := do()
	if err != nil || second <= 0 {
		return first, nil
	}
	return second, nil
}

// FetchSocks downloads a small text page (up to 8 KB) through a SOCKS5 proxy.
func FetchSocks(addr string, url string) (string, error) {
	client, tr, err := socksClient(addr, 10*time.Second)
	if err != nil {
		return "", err
	}
	defer tr.CloseIdleConnections()
	req, _ := http.NewRequest("GET", url, nil)
	req.Header.Set("User-Agent", "KonjedRay")
	resp, err := client.Do(req)
	if err != nil {
		return "", err
	}
	defer resp.Body.Close()
	b, err := io.ReadAll(io.LimitReader(resp.Body, 8192))
	return string(b), err
}
