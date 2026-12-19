#!/usr/bin/env bash
# Keeps the R8 mapping file of the release that was just built, outside the repo:
#   scripts/keep_mapping.sh <the .apk or .aab that will be released>
# Without it, crash reports from that release can't be read. See docs/runbooks/release-mapping.md.
set -euo pipefail
app="$(cd "$(dirname "$0")/../app" && pwd)"
file="${1:?usage: keep_mapping.sh <app-release.apk or .aab>}"
map="$app/build/outputs/mapping/release/mapping.txt"
[ -f "$file" ] || { echo "No such file: $file" >&2; exit 1; }
[ -f "$map" ] || { echo "No mapping file at $map: build the release first" >&2; exit 1; }
id="$(sed -n '1,20s/^# pg_map_id: //p' "$map")"
[ -n "$id" ] || { echo "$map has no pg_map_id" >&2; exit 1; }

# The GitHub APK and the Play bundle write their mapping to the same place, so make
# sure this one belongs to this file: R8 writes the mapping's id into the code.
tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
unzip -oq "$file" '*.dex' -d "$tmp"
grep -raqF "$id" "$tmp" ||
  { echo "This mapping file belongs to another build. Build $file again, then run this straight after." >&2; exit 1; }

sha="$(shasum -a 256 "$file" | cut -d' ' -f1)"
dir="${FREESAIL_MAPPINGS:-$HOME/freesail-mappings}/${id:0:12}-$(basename "$file")-${sha:0:12}"
umask 077
mkdir -p "$dir"
gzip -9 -c "$map" > "$dir/mapping.txt.gz"
printf 'file: %s\nsha256: %s\nmapping id: %s\ncommit: %s\nkept: %s\n' \
  "$(basename "$file")" "$sha" "$id" "$(git -C "$app" rev-parse HEAD)" "$(date -u +%FT%TZ)" > "$dir/info.txt"
echo "Kept in $dir"
