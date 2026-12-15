#!/bin/sh
# Start the optional, read-only Atlas companion on a connected AYN Thor.
set -eu
cd "$(dirname "$0")/.."
: "${SERIAL:?Set SERIAL to the ADB serial of the Thor}"
package=${HK_MAP_PACKAGE:-dev.hkmap.atlas}
eden=${EDEN_PACKAGE:-dev.eden.eden_emulator}
case "$eden" in
    *[!A-Za-z0-9_.]*|.*|*..*|*.) echo "Invalid Eden package name." >&2; exit 1 ;;
esac
case "$package" in
    dev.hkmap.companion|dev.hkmap.atlas) ;;
    *) echo "Choose dev.hkmap.companion or dev.hkmap.atlas." >&2; exit 1 ;;
esac
device() { adb -s "$SERIAL" "$@"; }
uid=$(device shell pm list packages -U "$package" | tr -d '\r' | awk -v p="package:$package" '$1==p {sub(/^uid:/,"",$2); print $2}')
case "$uid" in
    ''|*[!0-9]*) echo "Install $package first." >&2; exit 1 ;;
esac
root=/sdcard/Android/data/$eden/files/nand/user/save
directory=$(device shell "ls -d $root/*/*/0100633007D48000 2>/dev/null" | tr -d '\r' | awk -v user="${EDEN_USER:-}" -F / 'user=="" || $(NF-1)==user')
if [ "$(printf '%s\n' "$directory" | wc -l)" -ne 1 ] || ! printf '%s\n' "$directory" | grep -Eq "^$root/[0-9A-Fa-f]+/[0-9A-Fa-f]+/0100633007D48000$"; then
    echo "Expected one Hollow Knight directory. Set EDEN_USER to the selected Eden user directory if needed." >&2
    exit 1
fi
if device shell pidof hk-map-journal >/dev/null; then
    echo "A journal reader is already running. Check its package and Eden user before replacing it." >&2
    exit 1
fi
mkdir -p build
CGO_ENABLED=0 GOOS=linux GOARCH=arm64 go build -trimpath -o build/hk-map-journal tools/journal/read.go tools/journal/server_linux.go
device push build/hk-map-journal /data/local/tmp/hk-map-journal
device shell chmod 755 /data/local/tmp/hk-map-journal
device shell "nohup /data/local/tmp/hk-map-journal '$directory' $uid </dev/null >/data/local/tmp/hk-map-journal.log 2>&1 &"
sleep 1
device shell cat /data/local/tmp/hk-map-journal.log
device shell pidof hk-map-journal
