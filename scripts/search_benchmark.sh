#!/usr/bin/env bash
# Search timing as the TV sees it: GET /rest/v1/rpc/search_apps with the public
# anon key (runbook: docs/runbooks/search-benchmark.md).
#
# Not a load test: one request at a time, a pause between requests, 10 per
# query, about 90 in all. Reads only; needs no secret beyond the public anon key.
#
#   SUPABASE_URL=https://<project>.supabase.co SUPABASE_ANON_KEY=<anon key> scripts/search_benchmark.sh
set -euo pipefail
: "${SUPABASE_URL:?set SUPABASE_URL}"
: "${SUPABASE_ANON_KEY:?set SUPABASE_ANON_KEY (the public anon key the TV app ships with)}"
RUNS=${RUNS:-10}
[ "$RUNS" -le 20 ] || { echo "RUNS above 20 is not allowed: this is not a load test" >&2; exit 1; }
base="${SUPABASE_URL%/}/rest/v1/rpc/search_apps"
queries=(kodi vpn youtube jelly jellyfn "smart tu" "émulator" "")

enc() { python3 -c 'import sys, urllib.parse; print(urllib.parse.quote(sys.argv[1]))' "$1"; }

printf '%-11s %5s %9s %9s %9s\n' query rows median_ms p90_ms max_ms
for q in "${queries[@]}"; do
  url="$base?p_query=$(enc "$q")&p_limit=30"
  # One warm-up, not counted.
  curl -s -o /dev/null -H "apikey: $SUPABASE_ANON_KEY" -H "Authorization: Bearer $SUPABASE_ANON_KEY" "$url"
  times=(); rows=0
  for _ in $(seq 1 "$RUNS"); do
    out=$(curl -s -w '\n%{http_code} %{time_total}' -H "apikey: $SUPABASE_ANON_KEY" -H "Authorization: Bearer $SUPABASE_ANON_KEY" "$url")
    status=$(tail -1 <<<"$out" | cut -d' ' -f1); t=$(tail -1 <<<"$out" | cut -d' ' -f2)
    [ "$status" = 200 ] || { echo "HTTP $status for '$q': $(head -c 300 <<<"$out")" >&2; exit 1; }
    rows=$(sed '$d' <<<"$out" | python3 -c 'import sys,json; print(len(json.load(sys.stdin)))')
    times+=("$t"); sleep 0.5
  done
  python3 - "$q" "$rows" "${times[@]}" <<'PY'
import sys, statistics
q, rows, ts = sys.argv[1] or "(empty)", sys.argv[2], sorted(float(t) * 1000 for t in sys.argv[3:])
p90 = ts[max(0, int(round(0.9 * len(ts))) - 1)]
print(f"{q:<11} {rows:>5} {statistics.median(ts):9.1f} {p90:9.1f} {ts[-1]:9.1f}")
PY
done
