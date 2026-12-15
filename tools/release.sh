#!/bin/sh
# Run in a clean checkout with release signing variables set outside the repository.
set +x
set -eu
cd "$(dirname "$0")/.."
umask 022
# Never ship a default debug certificate or a renamed development package.
HK_MAP_PACKAGE=dev.hkmap.atlas sh build.sh --release
unset HK_MAP_KEYSTORE HK_MAP_KEY_ALIAS HK_MAP_STORE_PASSWORD HK_MAP_KEY_PASSWORD
python3 -B -W error -m unittest discover -s tests -p 'test_*.py'
go test -count=1 tools/live/relay.go tools/live/relay_test.go
go test -count=1 tools/journal/read.go tools/journal/read_test.go
python3 tools/live/build-patch.py --capture-compass
export GOOS=linux GOARCH=arm64 CGO_ENABLED=0
go build -buildvcs=false -trimpath -ldflags="-s -w" -o build/hk-map-relay tools/live/relay.go
go build -buildvcs=false -trimpath -ldflags="-s -w" -o build/hk-map-journal tools/journal/read.go tools/journal/server_linux.go
python3 -B tools/package-release.py
