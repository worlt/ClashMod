package tunnel

import (
	"encoding/json"
	"fmt"
	"strings"
	"testing"
	"time"

	C "github.com/metacubex/mihomo/constant"
	"github.com/metacubex/mihomo/tunnel/statistic"
)

type sampleConnection struct {
	statistic.Tracker
	id   string
	info *statistic.TrackerInfo
}

func (c sampleConnection) ID() string                   { return c.id }
func (c sampleConnection) Info() *statistic.TrackerInfo { return c.info }

func TestConnectionSummary(t *testing.T) {
	if got := Connections(true); got.Count != 0 || len(got.Rows) != 0 {
		t.Fatal("expected empty state")
	}
	for i := 0; i < 30; i++ {
		id := fmt.Sprintf("app%d", i)
		sample := sampleConnection{id: id, info: &statistic.TrackerInfo{
			Start: time.Unix(int64(i), 0), Chain: C.Chain{"DIRECT", "hidden-group"},
			Metadata:    &C.Metadata{Host: "demo.invalid", Process: id, InUser: "hidden-user", ProcessPath: "hidden-path"},
			RulePayload: "hidden-rule",
		}}
		statistic.DefaultManager.Join(sample)
		defer statistic.DefaultManager.Leave(sample)
	}
	if raw, err := json.Marshal(Connections(false)); err != nil || string(raw) != `{"count":30}` {
		t.Fatal("count-only contract")
	}
	got := Connections(true)
	if got.Count != 30 || len(got.Rows) != 24 {
		t.Fatal("incorrect count or cap")
	}
	for i, row := range got.Rows {
		if row.App != fmt.Sprintf("app%d", 29-i) || row.Host != "demo.invalid" || row.Route != "DIRECT" {
			t.Fatal("unexpected order or fields")
		}
	}
	raw, err := json.Marshal(got)
	if err != nil || strings.Contains(string(raw), "hidden") {
		t.Fatal("unexpected metadata")
	}
}

func TestShortLabel(t *testing.T) {
	if shortLabel("A\nB\u202eC") != "ABC" || len(shortLabel(strings.Repeat("a", 1024))) != 160 {
		t.Fatal("unsafe label")
	}
}
