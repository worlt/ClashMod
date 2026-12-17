package tunnel

import (
	"sort"
	"strings"
	"unicode"

	"github.com/metacubex/mihomo/tunnel/statistic"
)

const maxConnections = 24

type ConnectionList struct {
	Count int             `json:"count"`
	Rows  []ConnectionRow `json:"rows,omitempty"`
}

type ConnectionRow struct {
	App   string `json:"app"`
	Host  string `json:"host"`
	Route string `json:"route"`
}

// Keep tracker addresses, rule payloads and authentication fields out of Binder.
func Connections(details bool) ConnectionList {
	var result ConnectionList
	var latest []*statistic.TrackerInfo
	statistic.DefaultManager.Range(func(c statistic.Tracker) bool {
		result.Count++
		if details {
			latest = keepLatest(latest, c.Info())
		}
		return true
	})
	for _, info := range latest {
		m := info.Metadata
		app := m.Process
		if app == "" {
			app = strings.ToUpper(m.NetWork.String())
		}
		result.Rows = append(result.Rows, ConnectionRow{shortLabel(app), shortLabel(m.Host), shortLabel(info.Chain.Last())})
	}
	return result
}

func keepLatest(rows []*statistic.TrackerInfo, info *statistic.TrackerInfo) []*statistic.TrackerInfo {
	if info == nil || info.Metadata == nil {
		return rows
	}
	pos := sort.Search(len(rows), func(i int) bool { return !rows[i].Start.After(info.Start) })
	if pos >= maxConnections {
		return rows
	}
	if len(rows) < maxConnections {
		rows = append(rows, nil)
	}
	copy(rows[pos+1:], rows[pos:])
	rows[pos] = info
	return rows
}

func shortLabel(value string) string {
	var out strings.Builder
	for _, r := range value {
		if out.Len() >= 160 {
			break
		}
		if unicode.IsPrint(r) {
			out.WriteRune(r)
		}
	}
	return out.String()
}
