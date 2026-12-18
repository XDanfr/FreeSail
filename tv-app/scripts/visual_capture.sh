#!/bin/bash
# Manual visual regression: takes one picture of each main screen.
# When to run it: docs/ci.md, "Visual regression testing". CI never runs it.
#
# Needs a running TV emulator with the debug build installed, the TV in English,
# and the local stack running. One run takes a few minutes; keep the computer awake.
#
#   tv-app/scripts/visual_capture.sh before     # build of main installed
#   tv-app/scripts/visual_capture.sh after      # build of the change installed
#   python3 tv-app/scripts/visual_compare.py before after
#
# It clears FreeSail's data on that device, so it only runs on an emulator unless
# ANDROID_SERIAL names a device. It only moves around: it never installs, likes or posts.
set -euo pipefail
out="${1:?usage: visual_capture.sh <output folder>}"
pkg=app.freesail.tv
if [ -z "${ANDROID_SERIAL:-}" ]; then
  ANDROID_SERIAL="$(adb devices | awk '$1 ~ /^emulator-/ && $2 == "device" { print $1; exit }')"
  [ -n "$ANDROID_SERIAL" ] || { echo "no emulator running" >&2; exit 1; }
fi
export ANDROID_SERIAL
mkdir -p "$out"

# Keys go to whatever is in front, so stop if that isn't FreeSail.
# (Output is read in full first: with pipefail, "grep -q" closing the pipe early counts as a failure.)
front() { local s; s="$(adb shell dumpsys activity activities)"; s="$(grep -m1 topResumedActivity <<<"$s" || true)"; [[ "$s" == *"$pkg/"* ]] || { echo "FreeSail is not in front; stopping" >&2; exit 1; }; }
key() { local k; for k in "$@"; do front; adb shell input keyevent "$k"; sleep 0.4; done; }
waitfor() {
  local ui
  for _ in $(seq 1 40); do ui="$(adb exec-out uiautomator dump /dev/tty 2>/dev/null || true)"; [[ "$ui" == *"$1"* ]] && return 0; sleep 1; done
  echo "timed out waiting for \"$1\"" >&2; exit 1
}
shot() { sleep 2; front; adb exec-out screencap -p > "$out/$1.png"; echo "$1"; }
start() { adb shell am force-stop $pkg; adb shell am start -W -n $pkg/.MainActivity >/dev/null; waitfor "$1"; }
# Opens the tab <n> places to the right of Home (negative: left) and waits for a text on it.
tab() {
  local i; start "Most liked"; key DPAD_UP DPAD_UP
  for i in $(seq 1 "${1#-}"); do if [ "$1" -lt 0 ]; then key DPAD_LEFT; else key DPAD_RIGHT; fi; done
  key DPAD_CENTER; waitfor "$2"
}

adb shell pm clear $pkg >/dev/null
adb shell appops set $pkg REQUEST_INSTALL_PACKAGES allow
start "Start browsing"; shot 00_welcome
key DPAD_CENTER; waitfor "Most liked"; shot 01_home
key DPAD_DOWN DPAD_DOWN DPAD_CENTER; waitfor "Trust check"; shot 02_app
tab -1 "Popular searches"; shot 03_search
tab 1 "Ranked by"; shot 04_charts
tab 2 "Recently updated"; shot 05_browse
tab 3 "Enter a FreeSail code"; shot 06_code
tab 4 "My apps"; shot 07_myapps
tab 5 "Language"; shot 08_settings
echo "saved to $out"
