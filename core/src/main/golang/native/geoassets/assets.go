// Package geoassets is the Android file provider for the Mihomo build overlay.
package geoassets

import (
	"errors"
	"os"
)

var ErrUnavailable = errors.New("cannot prepare bundled rule database")

// Registered by the Android bridge before the first configuration is parsed.
var Extract func(name string) bool

func Ensure(path, name string) error {
	// Respect alternative names resolved by Mihomo, e.g. Country.mmdb.
	if info, err := os.Stat(path); err == nil && info.Mode().IsRegular() {
		return nil
	} else if !os.IsNotExist(err) || Extract == nil || !Extract(name) {
		return ErrUnavailable
	}
	return nil
}
