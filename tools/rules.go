// Generate a tar stream for bsdtar's 7-zip writer. Run from core/src/foss/golang.
// Country and ASN ranges come exclusively from the two DB-IP Lite MMDB files.
package main

import (
	"archive/tar"
	"bytes"
	"encoding/binary"
	"fmt"
	"io"
	"net/netip"
	"os"
	"regexp"
	"sort"
	"strings"

	"github.com/klauspost/compress/zstd"
	"github.com/metacubex/mihomo/component/cidr"
	"github.com/oschwald/maxminddb-golang"
)

func check(err error) {
	if err != nil {
		panic(err)
	}
}
func emit(w *tar.Writer, name string, b []byte) {
	check(w.WriteHeader(&tar.Header{Name: name, Mode: 0644, Size: int64(len(b))}))
	_, err := w.Write(b)
	check(err)
}

// Keep the domain sets and named service ranges. Drop all upstream ASN
// and country sets, including the two-letter country entries in geo-lite.
func copySites(w *tar.Writer, path string) {
	f, err := os.Open(path)
	check(err)
	defer f.Close()
	r := tar.NewReader(f)
	allowed := regexp.MustCompile(`^geo(-lite)?/(geosite/[a-zA-Z0-9_@!+.-]+|geoip/(apple|bilibili|cloudflare|cloudfront|facebook|fastly|google|netflix|private|telegram|tor|twitter))\.mrs$`)
	for {
		h, err := r.Next()
		if err == io.EOF {
			break
		}
		check(err)
		if !allowed.MatchString(h.Name) {
			continue
		}
		if !h.FileInfo().Mode().IsRegular() || h.Size > 32<<20 {
			panic(h.Name)
		}
		b, err := io.ReadAll(r)
		check(err)
		emit(w, h.Name, b)
	}
}

func generate(w *tar.Writer, path string, asn bool) {
	reader, err := maxminddb.Open(path)
	check(err)
	defer reader.Close()
	groups := map[string]*cidr.IpCidrSet{}
	networks := reader.Networks(maxminddb.SkipAliasedNetworks)
	for networks.Next() {
		var record struct {
			Country struct {
				Code string `maxminddb:"iso_code"`
			} `maxminddb:"country"`
			ASN uint32 `maxminddb:"autonomous_system_number"`
		}
		network, err := networks.Network(&record)
		check(err)
		var name string
		if asn {
			if record.ASN == 0 {
				continue
			}
			name = fmt.Sprintf("asn/AS%d.mrs", record.ASN)
		} else {
			code := strings.ToLower(record.Country.Code)
			if len(code) != 2 || strings.Trim(code, "abcdefghijklmnopqrstuvwxyz") != "" {
				continue
			}
			name = "geo/geoip/" + code + ".mrs"
		}
		group := groups[name]
		if group == nil {
			group = cidr.NewIpCidrSet()
			groups[name] = group
		}
		prefix, err := netip.ParsePrefix(network.String())
		check(err)
		check(group.AddIpCidr(prefix))
	}
	check(networks.Err())
	fmt.Println(path, len(groups))
	if len(groups) < 200 {
		panic("incomplete database")
	}
	names := make([]string, 0, len(groups))
	for name := range groups {
		names = append(names, name)
	}
	sort.Strings(names)
	enc, err := zstd.NewWriter(nil, zstd.WithEncoderConcurrency(1))
	check(err)
	defer enc.Close()
	for _, name := range names {
		set := groups[name]
		check(set.Merge())
		var raw bytes.Buffer
		// Mihomo MRS v1: IPCIDR behavior, prefix count, empty extra, then IpCidrSet.
		raw.WriteString("MRS\x01\x01")
		var count int64
		set.Foreach(func(netip.Prefix) bool { count++; return true })
		check(binary.Write(&raw, binary.BigEndian, count))
		check(binary.Write(&raw, binary.BigEndian, int64(0)))
		check(set.WriteBin(&raw))
		data := enc.EncodeAll(raw.Bytes(), nil)
		emit(w, name, data)
		if name == "geo/geoip/cn.mrs" || name == "geo/geoip/jp.mrs" {
			emit(w, strings.Replace(name, "geo/", "geo-lite/", 1), data)
		}
	}
}
func main() {
	if len(os.Args) != 5 {
		panic("usage: rules.go upstream.tar geoip.metadb ASN.mmdb output.tar")
	}
	f, err := os.Create(os.Args[4])
	check(err)
	w := tar.NewWriter(f)
	copySites(w, os.Args[1])
	generate(w, os.Args[2], false)
	generate(w, os.Args[3], true)
	check(w.Close())
	check(f.Close())
}
