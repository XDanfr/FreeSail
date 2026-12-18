#!/bin/bash
# Manual check for loading, error and retry (roadmap PR 10), on a TV emulator or
# a TV with adb on, with the debug build installed and the local stack running.
#
#   1. Airplane mode on, open FreeSail: Home shows "offline" and a Try again button.
#   2. Airplane mode off, press OK (Try again has focus): Home loads.
#
# Screenshots go to $OUT (default: a new temp folder); look at both.
#
# How "offline" is made: airplane mode by default (Android 11+). The emulator
# still reaches the host (10.0.2.2) in airplane mode, so against a local stack
# stop its API gateway instead:
#   OFFLINE_CMD='docker stop supabase_kong_backend' ONLINE_CMD='docker start supabase_kong_backend' \
#     tv-app/scripts/offline_check.sh
#
# Usage: tv-app/scripts/offline_check.sh [package]
set -euo pipefail
pkg="${1:-app.freesail.tv}"
out="${OUT:-$(mktemp -d)}"
offline="${OFFLINE_CMD:-adb shell cmd connectivity airplane-mode enable}"
online="${ONLINE_CMD:-adb shell cmd connectivity airplane-mode disable}"

restore() { eval "$online" >/dev/null 2>&1 || true; }
trap restore EXIT

adb shell am force-stop "$pkg"
eval "$offline" >/dev/null
sleep 3
adb shell monkey -p "$pkg" -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1
sleep 12   # the request has to fail first (connect timeout)
adb exec-out screencap -p > "$out/1-offline.png"

eval "$online" >/dev/null
sleep 8    # network back
adb shell input keyevent DPAD_CENTER   # Try again
sleep 8
adb exec-out screencap -p > "$out/2-after-retry.png"

echo "Screenshots: $out/1-offline.png (expect the error and Try again), $out/2-after-retry.png (expect Home)"
