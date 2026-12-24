package libkray

import (
	"fmt"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"

	"github.com/xtls/xray-core/common/log"
)

func TestLiveLogger(t *testing.T) {
	path := filepath.Join(t.TempDir(), "xray.log")
	cfg := fmt.Sprintf(`{"log":{"loglevel":"warning","error":%q,"access":"none"},"outbounds":[{"protocol":"freedom"}]}`, path)
	if err := Start(cfg); err != nil {
		t.Fatal(err)
	}
	defer Stop()
	if msg := Validate(`{"log":{"loglevel":"none"},"outbounds":[{"protocol":"freedom"}]}`); msg != "" {
		t.Fatal(msg)
	}
	log.Record(&log.GeneralMessage{Severity: log.Severity_Warning, Content: "after validation"})
	for deadline := time.Now().Add(3 * time.Second); time.Now().Before(deadline); {
		data, err := os.ReadFile(path)
		if err == nil && strings.Contains(string(data), "after validation") {
			return
		}
		time.Sleep(20 * time.Millisecond)
	}
	t.Fatal("live Xray log stopped receiving messages after validation")
}
