#!/usr/bin/env bash
# Seeds the app state of a debug build running on an emulator, for the store screenshots.
#
#   seed-emulator.sh <emulator-serial> <fixture.json>
#
# Only emulators are accepted: the serial must start with "emulator-". Every adb call uses -s <serial>.
# lastCheckEpochMillis in the fixture is replaced with the emulator's current time, so the stored
# results count as final for the draw year and the app makes no network request.
set -euo pipefail

PACKAGE="com.jesuslcorominas.aim"

usage() {
  echo "usage: $0 <emulator-serial> <fixture.json>" >&2
  exit 2
}

[ "$#" -eq 2 ] || usage
serial="$1"
fixture="$2"

case "$serial" in
  emulator-*) ;;
  *)
    echo "refusing serial '$serial': only emulator-* devices are allowed" >&2
    exit 2
    ;;
esac

[ -f "$fixture" ] || { echo "fixture not found: $fixture" >&2; exit 2; }

adb_emu() { adb -s "$serial" "$@"; }

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

now_ms="$(( $(adb_emu shell date +%s | tr -d '\r') * 1000 ))"

python3 - "$fixture" "$now_ms" "$tmp/aim.xml" <<'PY'
import json
import sys
from xml.sax.saxutils import escape

fixture, now_ms, out = sys.argv[1], int(sys.argv[2]), sys.argv[3]
with open(fixture, encoding="utf-8") as f:
    state = json.load(f)
state["lastCheckEpochMillis"] = now_ms
doc = json.dumps(state, separators=(",", ":"))
with open(out, "w", encoding="utf-8") as f:
    f.write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n")
    f.write('<map>\n    <string name="aim.state">%s</string>\n</map>\n' % escape(doc, {'"': "&quot;"}))
PY

adb_emu shell am force-stop "$PACKAGE"
adb_emu push "$tmp/aim.xml" /data/local/tmp/aim.xml >/dev/null
adb_emu shell "run-as $PACKAGE sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/aim.xml shared_prefs/aim.xml'"
adb_emu shell rm /data/local/tmp/aim.xml
echo "seeded $PACKAGE on $serial from $fixture"
