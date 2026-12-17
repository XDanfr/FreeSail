#!/usr/bin/env bash
# Offline tests for scripts/ci/approval_check.sh, using pull request comments
# in the shape the GitHub API returns them. No network.
#
# Usage: scripts/ci/approval_check_test.sh   (exit 0 = all cases behaved as expected)

set -euo pipefail

root=$(git rev-parse --show-toplevel)
check="$root/scripts/ci/approval_check.sh"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

OWNER=213724082
OTHER=99999999
HEAD=5d5a06e070a7cf6f6775116e02ca2000a96aa3b6     # "current head"
OLD=59171434da1745f151da1f60f28a372321373169      # an earlier commit

# c <id> <author id> <created> <updated> <body as a JSON string>
c() { printf '{"id":%s,"user":{"login":"u%s","id":%s},"created_at":"%s","updated_at":"%s","body":%s}' "$1" "$2" "$2" "$3" "$4" "$5"; }
j() { jq -Rs . <<<"$1" | sed 's/\\n"$/"/'; }   # JSON-encode text (without the trailing newline)

pass=0 fail=0 n=0 report=""
T1=2026-12-16T10:00:00Z T2=2026-12-16T11:00:00Z T3=2026-12-16T12:00:00Z T4=2026-12-16T13:00:00Z

# case_ <title> <expected exit> <comments json> [head]
case_() {
  local title="$1" want="$2"
  n=$((n + 1))
  printf '%s' "$3" > "$work/c.json"
  local out code
  set +e
  out=$(GITHUB_ACTIONS= bash "$check" --comments "$work/c.json" --head "${4:-$HEAD}" 2>&1)
  code=$?
  set -e
  if [ "$code" = "$want" ]; then
    pass=$((pass + 1)); report="$report$(printf '  ok   %2s  %-66s exit %s' "$n" "$title" "$code")"$'\n'
  else
    fail=$((fail + 1)); report="$report$(printf '  FAIL %2s  %-66s want %s, got %s: %s' "$n" "$title" "$want" "$code" "$out")"$'\n'
  fi
}

A="$(j "/approve $HEAD")"
R="$(j "/revoke")"

# --- approval
case_ "no comments"                                               1 "[]"
case_ "ordinary owner comment only"                               1 "[$(c 1 $OWNER $T1 $T1 "$(j "Looks good to me, approve!")")]"
case_ "owner: /approve <exact head SHA>"                          0 "[$(c 1 $OWNER $T1 $T1 "$A")]"
case_ "owner: /approve with surrounding whitespace and CRLF"      0 "[$(c 1 $OWNER $T1 $T1 "$(j $'  \r\n/approve '"$HEAD"$'\r\n  ')")]"
case_ "owner approved an older commit (new commit since)"         1 "[$(c 1 $OWNER $T1 $T1 "$(j "/approve $OLD")")]"
case_ "another account: /approve <exact head SHA>"                1 "[$(c 1 $OTHER $T1 $T1 "$A")]"
case_ "account id that only contains the owner id"                1 "[$(c 1 2137240820 $T1 $T1 "$A")]"
# --- malformed / ambiguous (fail closed)
case_ "abbreviated SHA (7 characters)"                            1 "[$(c 1 $OWNER $T1 $T1 "$(j "/approve ${HEAD:0:7}")")]"
case_ "uppercase SHA"                                             1 "[$(c 1 $OWNER $T1 $T1 "$(j "/approve $(tr a-f A-F <<<"$HEAD")")")]"
case_ "/approve with text after the SHA"                          1 "[$(c 1 $OWNER $T1 $T1 "$(j "/approve $HEAD looks good")")]"
case_ "/approve in backticks"                                     1 "[$(c 1 $OWNER $T1 $T1 "$(j "\`/approve $HEAD\`")")]"
case_ "text, then an /approve line in the same comment"           1 "[$(c 1 $OWNER $T1 $T1 "$(j $'Reviewed.\n/approve '"$HEAD")")]"
case_ "/approve with two SHAs"                                    1 "[$(c 1 $OWNER $T1 $T1 "$(j "/approve $HEAD $OLD")")]"
case_ "/approve without a SHA"                                    1 "[$(c 1 $OWNER $T1 $T1 "$(j "/approve")")]"
case_ "/approved <SHA> (not the command)"                         1 "[$(c 1 $OWNER $T1 $T1 "$(j "/approved $HEAD")")]"
case_ "/Approve <SHA> (wrong case)"                               1 "[$(c 1 $OWNER $T1 $T1 "$(j "/Approve $HEAD")")]"
case_ "/approve with a tab instead of a space"                    1 "[$(c 1 $OWNER $T1 $T1 "$(j $'/approve\t'"$HEAD")")]"
case_ "valid approve, then a newer malformed command"             1 "[$(c 1 $OWNER $T1 $T1 "$A"),$(c 2 $OWNER $T2 $T2 "$(j "/approve ${HEAD:0:12}")")]"
case_ "malformed command, then a newer valid approve"             0 "[$(c 1 $OWNER $T1 $T1 "$(j "/approve abc")"),$(c 2 $OWNER $T2 $T2 "$A")]"
case_ "approve and revoke at the same time (ambiguous)"           1 "[$(c 1 $OWNER $T2 $T2 "$A"),$(c 2 $OWNER $T2 $T2 "$R")]"
case_ "revoke and approve at the same time, approve id higher"   1 "[$(c 1 $OWNER $T2 $T2 "$R"),$(c 2 $OWNER $T2 $T2 "$A")]"
# --- revoke / delete / edit
case_ "owner: approve, then /revoke"                              1 "[$(c 1 $OWNER $T1 $T1 "$A"),$(c 2 $OWNER $T2 $T2 "$R")]"
case_ "owner: /revoke, then approve again"                        0 "[$(c 1 $OWNER $T1 $T1 "$R"),$(c 2 $OWNER $T2 $T2 "$A")]"
# --- deletion regression cases. GitHub's API stops returning deleted comments
# and keeps no record of them, so a deletion looks exactly like the comment
# never existed. These cases PIN that behaviour (some outcomes are deliberately
# "approved") so the documentation stays honest: /revoke is the only
# supported revocation, and approval comments must never be deleted.
case_ "deletion: before: /approve <head>, then /revoke"            1 "[$(c 1 $OWNER $T1 $T1 "$A"),$(c 2 $OWNER $T2 $T2 "$R")]"
case_ "deletion: /revoke deleted -> earlier approval REINSTATED"   0 "[$(c 1 $OWNER $T1 $T1 "$A")]"
case_ "deletion: before: /approve <head> twice"                    0 "[$(c 1 $OWNER $T1 $T1 "$A"),$(c 2 $OWNER $T2 $T2 "$A")]"
case_ "deletion: newest of two head approvals deleted -> STILL approved" 0 "[$(c 1 $OWNER $T1 $T1 "$A")]"
case_ "deletion: approve, revoke, approve; newest approve deleted" 1 "[$(c 1 $OWNER $T1 $T1 "$A"),$(c 2 $OWNER $T2 $T2 "$R")]"
case_ "deletion: approve <old>, approve <head>; newest deleted"   1 "[$(c 1 $OWNER $T1 $T1 "$(j "/approve $OLD")")]"
case_ "deletion: the only approval comment deleted"               1 "[]"
case_ "another account's /revoke doesn't revoke"                  0 "[$(c 1 $OWNER $T1 $T1 "$A"),$(c 2 $OTHER $T2 $T2 "$R")]"
case_ "edited: old /approve <old SHA> edited to the head SHA"     0 "[$(c 1 $OWNER $T1 $T3 "$A"),$(c 2 $OWNER $T2 $T2 "$R")]"
case_ "edited: approval edited into an ordinary comment"          1 "[$(c 1 $OWNER $T1 $T3 "$(j "Never mind, still reviewing.")")]"
case_ "edited: /revoke edited into /approve <head>"               0 "[$(c 1 $OWNER $T1 $T1 "$(j "/approve $OLD")"),$(c 2 $OWNER $T2 $T4 "$A")]"
case_ "edited: approval edited to a malformed command"            1 "[$(c 1 $OWNER $T1 $T3 "$(j "/approve ${HEAD:0:8}")")]"
case_ "edit time decides order, not creation time"                1 "[$(c 1 $OWNER $T1 $T3 "$R"),$(c 2 $OWNER $T2 $T2 "$A")]"
# --- unusable data (fail closed, exit 2)
case_ "comments are not an array (API error object)"              2 '{"message":"Not Found"}'
case_ "invalid JSON"                                              2 '[{'
case_ "comment without an author id"                              2 '[{"id":1,"user":null,"created_at":"2026-12-16T10:00:00Z","updated_at":"2026-12-16T10:00:00Z","body":"x"}]'
case_ "comment without a body"                                    2 "[{\"id\":1,\"user\":{\"id\":$OWNER},\"created_at\":\"$T1\",\"updated_at\":\"$T1\"}]"
case_ "owner command with an unreadable time"                     2 "[$(c 1 $OWNER $T1 yesterday "$A")]"
case_ "head SHA argument abbreviated"                             2 "[$(c 1 $OWNER $T1 $T1 "$A")]" "${HEAD:0:7}"
case_ "head SHA argument uppercase"                               2 "[$(c 1 $OWNER $T1 $T1 "$A")]" "$(tr a-f A-F <<<"$HEAD")"

# Missing comments file.
n=$((n + 1))
set +e; GITHUB_ACTIONS= bash "$check" --comments "$work/nope.json" --head "$HEAD" >/dev/null 2>&1; code=$?; set -e
if [ "$code" = 2 ]; then pass=$((pass + 1)); report="$report$(printf '  ok   %2s  %-66s exit %s' "$n" "comments file missing" "$code")"$'\n'
else fail=$((fail + 1)); report="$report$(printf '  FAIL %2s  %-66s got %s' "$n" "comments file missing" "$code")"$'\n'; fi

# In GitHub Actions mode, all output sits between stop-commands and its resume line.
n=$((n + 1))
printf '%s' "[$(c 1 $OTHER $T1 $T1 "$(j "::warning::hello")")]" > "$work/c.json"
out=$(GITHUB_ACTIONS=true bash "$check" --comments "$work/c.json" --head "$HEAD" 2>&1 || true)
first=$(printf '%s\n' "$out" | head -1); last=$(printf '%s\n' "$out" | tail -1)
tok="${first#::stop-commands::}"
if [ "$first" != "$tok" ] && [ -n "$tok" ] && [ "$last" = "::$tok::" ]; then
  pass=$((pass + 1)); report="$report$(printf '  ok   %2s  %-66s' "$n" "workflow commands paused around the output")"$'\n'
else fail=$((fail + 1)); report="$report$(printf '  FAIL %2s  %-66s %s' "$n" "workflow commands paused around the output" "$out")"$'\n'; fi

echo "approval check tests: $pass passed, $fail failed (of $n)"
printf '%s' "$report"
[ "$fail" = 0 ]
