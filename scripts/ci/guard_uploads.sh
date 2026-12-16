#!/usr/bin/env bash
# Upload/storage guard for FreeSail CI.
#
# Why: the APK upload path and the Supabase "apks" bucket (its configuration,
# policies, permissions and files) must not change. This script fails a pull
# request or push whose changes could touch them, and it holds other sensitive
# files for the owner's review. It fails closed: if it can't tell what changed,
# it fails.
#
#   Hard rules  (H*)  fail, even with the owner's approval.
#   Review rules (R*) fail unless the owner approved this exact commit
#                     (an "/approve <head SHA>" comment, verified by
#                     scripts/ci/approval_check.sh in the guard-gate workflow,
#                     which then passes --approved).
#
# Usage:
#   guard_uploads.sh                         # in GitHub Actions: works out the range itself
#   guard_uploads.sh --base SHA --head SHA [--approved] [--paths FILE]
#
# Exit status: 0 = pass, 1 = blocked, 2 = could not run (also a failure).
# Works with bash 3.2 (macOS) and later.

set -euo pipefail

# Git hardening: ignore system-wide config and any global attributes file, and
# never run diff or textconv programs (see g() below).
export GIT_CONFIG_NOSYSTEM=1

INGEST="backend/supabase/functions/ingest/index.ts"
VALIDATE="backend/supabase/functions/_shared/validate.ts"
CONFIG="backend/supabase/config.jsonc"

# Content patterns (extended regex) for the hard rules. These are TRIPWIRES:
# they catch obvious and lightly disguised changes, but text matching can't
# catch every disguise. The real protection is that every migration and every
# function change also needs the owner's approval (R7, R8), backed by the
# apks bucket snapshot test.
#
# H2 (migrations, matched case-insensitively):
#   storage.  "storage"  bucket_id  'apks' "apks" `apks`  $$apks$$ / $tag$apks$tag$
#   /object/...apks
#   a search_path setting that mentions storage (plain search_path = '' is
#     normal for security definer functions and is not matched)
#   dynamic SQL: execute format(...), execute '...', execute $..$, execute <var>;
#     (grant execute / execute function are not dynamic SQL and are not matched)
H2_RE="storage[[:space:]]*\.|\"storage\"|bucket_id|['\"\`]apks['\"\`]|[\$][A-Za-z_]*[\$]apks[\$]|/object/.*apks|search_path[^;]*storage|set_config[^;]*search_path|execute[[:space:]]+(format[[:space:]]*\(|'|[\$])|execute[[:space:]]+[A-Za-z_][A-Za-z0-9_]*[[:space:]]*(;|using|into)|execute[[:space:]]*\$"
H3_RE="['\"\`]apks['\"\`]|/object/.*apks|['\"\`]upload['\"\`]"
H4_RE="['\"\`]upload['\"\`]|['\"\`]apks['\"\`]"
H5_RE="[Uu]pload"

base="" head="" approved=0 paths_file=""

die() { # could not run: fail closed
  echo "guard: ERROR: $*" >&2
  echo "guard: failing closed because the change set could not be checked reliably." >&2
  exit 2
}

while [ $# -gt 0 ]; do
  case "$1" in
    --base) base="${2:-}"; shift 2 ;;
    --head) head="${2:-}"; shift 2 ;;
    --approved) approved=1; shift ;;
    --paths) paths_file="${2:-}"; shift 2 ;;
    *) die "unknown argument: $1" ;;
  esac
done

# In GitHub Actions, file names from a pull request are printed below; pause
# workflow-command processing so a name like "::add-mask::x" is only text.
if [ "${GITHUB_ACTIONS:-}" = "true" ]; then
  stop_token="guard-$(od -An -N8 -tx1 /dev/urandom | tr -d ' \n')"
  echo "::stop-commands::$stop_token"
  trap 'echo "::$stop_token::"' EXIT
fi

# Every git call that reads pull request content goes through g(): no global
# attributes file, no external diff programs, no textconv filters.
g() { git -c core.attributesFile=/dev/null -c diff.external= "$@"; }

root=$(git rev-parse --show-toplevel 2>/dev/null) || die "not inside a git repository"
cd "$root"
[ -n "$paths_file" ] || paths_file="$root/scripts/ci/protected_paths.txt"
[ -f "$paths_file" ] && [ -r "$paths_file" ] || die "protected path list not found: $paths_file"

is_commit() { git cat-file -e "$1^{commit}" 2>/dev/null; }

# ---------------------------------------------------------------- range
event="${GITHUB_EVENT_NAME:-}"
if [ -z "$base" ] && [ -z "$head" ]; then
  case "$event" in
    pull_request)
      [ -n "${GITHUB_BASE_REF:-}" ] || die "GITHUB_BASE_REF is not set"
      head=$(git rev-parse HEAD) || die "no HEAD"
      git rev-parse --verify -q "origin/$GITHUB_BASE_REF^{commit}" >/dev/null || die "origin/$GITHUB_BASE_REF not fetched"
      base=$(git merge-base "origin/$GITHUB_BASE_REF" "$head") || die "no common history with origin/$GITHUB_BASE_REF"
      # Informational run inside the pull request's own CI: it can't verify
      # the owner's approval, so review-level changes show as held here.
      # The guard-gate workflow decides.
      ;;
    push)
      [ -r "${GITHUB_EVENT_PATH:-}" ] || die "event payload not readable"
      base=$(jq -r '.before // empty' "$GITHUB_EVENT_PATH") || die "could not read push payload"
      head="${GITHUB_SHA:-}"
      case "$base" in ""|0000000000000000000000000000000000000000)
        die "push has no previous commit (new branch or deleted ref)" ;;
      esac
      ;;
    *) die "give --base and --head, or run inside GitHub Actions (pull_request or push)" ;;
  esac
fi
[ -n "$base" ] && [ -n "$head" ] || die "both --base and --head are needed"
is_commit "$base" || die "base commit $base not found (shallow clone or force push?)"
is_commit "$head" || die "head commit $head not found"
git merge-base "$base" "$head" >/dev/null 2>&1 || die "base and head share no history"
if [ "$event" = "push" ]; then
  git merge-base --is-ancestor "$base" "$head" || die "previous commit is not an ancestor of the new one (force push?)"
fi

echo "guard: checking $(git rev-parse --short "$base")..$(git rev-parse --short "$head")"

# ---------------------------------------------------------------- helpers
tmp=$(mktemp -d) || die "mktemp failed"
if [ -n "${stop_token:-}" ]; then
  trap 'rm -rf "$tmp"; echo "::$stop_token::"' EXIT
else
  trap 'rm -rf "$tmp"' EXIT
fi

hard=0 review=0
hard_msgs="" review_msgs=""
add_hard()   { hard=$((hard + 1));     hard_msgs="$hard_msgs  [$1] $2"$'\n'; }
add_review() { review=$((review + 1)); review_msgs="$review_msgs  [$1] $2"$'\n'; }

# Does path $2 match any glob listed for rule $1?
rule_matches() {
  local rule="$1" path="$2" r g
  while read -r r g _; do
    case "$r" in ""|\#*) continue ;; esac
    [ "$r" = "$rule" ] || continue
    [ -n "$g" ] || continue
    # shellcheck disable=SC2254
    case "$path" in $g) return 0 ;; esac
  done < "$paths_file"
  return 1
}

any_rule_matches() {
  local path="$1" r
  for r in H1 H2 H3 H4 H5 H6 H7 R1 R2 R3 R4 R5 R6 R7 R8; do
    rule_matches "$r" "$path" && return 0
  done
  return 1
}

# Added and removed lines of one file (hunk bodies only, never diff headers),
# written to $tmp/lines. Runs in the main shell so a failure stops the guard.
changed_lines() {
  g diff -U0 --text --no-renames --no-color --no-ext-diff --no-textconv "$base" "$head" -- "$1" > "$tmp/d" || die "git diff failed for $1"
  awk '/^diff --git /{h=0; next} /^@@/{h=1; next} h && /^[-+]/{print}' "$tmp/d" > "$tmp/lines" || die "could not read the diff of $1"
}
# Lines from $tmp/lines matching an extended regex (empty when none).
lines_matching() { grep -E "$1" "$tmp/lines" || true; }
lines_matching_i() { grep -Ei "$1" "$tmp/lines" || true; }

# Text of a file at a revision; empty when it doesn't exist there.
# (cat-file reads the raw blob: no textconv, no filters.)
file_at() { g cat-file blob "$1:$2" 2>/dev/null || true; }

hash_of() { git hash-object --stdin; }

# The resolveApkUrl function, from its signature to the closing brace in column 0.
extract_resolve() { awk '/^async function resolveApkUrl\(/{f=1} f{print} f && /^}/{exit}'; }
# The SourceType declaration.
extract_sourcetype() { grep -E '^export type SourceType' || true; }
# The source validation block, from "const src = (b.source" to its closing "  }".
extract_source_rules() { awk '/const src = \(b\.source/{f=1} f{print} f && /^  }$/{exit}'; }
# The "storage" object in config.jsonc (2-space indent, closes at "  }").
extract_storage_block() { awk '/^  "storage": \{/{f=1} f{print} f && /^  \},?$/{exit}'; }

# ---------------------------------------------------------------- files changed
g diff --name-status -z -M -C --no-color --no-ext-diff --no-textconv "$base" "$head" > "$tmp/ns" || die "git diff --name-status failed"
g diff --numstat -z -M -C --no-color --no-ext-diff --no-textconv "$base" "$head" > "$tmp/num" || die "git diff --numstat failed"

if [ ! -s "$tmp/ns" ] && [ "$(git rev-parse "$base^{tree}")" != "$(git rev-parse "$head^{tree}")" ]; then
  die "trees differ but no changed files were listed"
fi

# Parse NUL-separated name-status into "STATUS<TAB>OLD<TAB>NEW" lines.
: > "$tmp/changes"
{
  while IFS= read -r -d '' st; do
    case "$st" in
      R*|C*)
        IFS= read -r -d '' old || die "truncated rename entry"
        IFS= read -r -d '' new || die "truncated rename entry"
        ;;
      *)
        IFS= read -r -d '' old || die "truncated entry"
        new="$old"
        ;;
    esac
    case "$old$new" in *$'\t'*|*$'\n'*) die "path with tab or newline: $old" ;; esac
    printf '%s\t%s\t%s\n' "$st" "$old" "$new" >> "$tmp/changes"
  done
} < "$tmp/ns"

# Paths touched (both sides of renames), for the content checks.
: > "$tmp/paths"
while IFS=$'\t' read -r st old new; do
  letter="${st:0:1}"
  case "$letter" in
    A|M|D|R|C) ;;
    *) add_hard "F0" "unsupported change type '$st' for $old"; continue ;;
  esac
  printf '%s\n%s\n' "$old" "$new" >> "$tmp/paths"
  # Both sides of a rename or copy; just the one path otherwise.
  second="$new"; [ "$new" != "$old" ] || second=""

  for p in "$old" "$second"; do
    [ -n "$p" ] || continue
    if rule_matches H1 "$p"; then add_hard H1 "$p: the storage migration may not change ($st)"; fi
  done
  if [ "$letter" = D ] || [ "$letter" = R ]; then
    if rule_matches H7 "$old"; then add_hard H7 "$old: migrations may not be deleted or renamed ($st)"; fi
  fi
  for p in "$old" "$second"; do
    [ -n "$p" ] || continue
    for r in R1 R2 R3 R5 R6 R7 R8; do
      if rule_matches "$r" "$p"; then add_review "$r" "$p ($st)"; fi
    done
  done
  if [ "$letter" = M ] && rule_matches R4 "$old"; then
    add_review R4 "$old: edits an existing migration"
  fi
done < "$tmp/changes"
sort -u "$tmp/paths" -o "$tmp/paths"

# Binary content in any protected path: can't be checked, so it fails.
# numstat -z: "added<TAB>deleted<TAB>path\0", or for renames "added<TAB>deleted<TAB>\0old\0new\0".
{
  while IFS= read -r -d '' rec; do
    a="${rec%%$'\t'*}"; rest="${rec#*$'\t'}"; d="${rest%%$'\t'*}"; p="${rest#*$'\t'}"
    if [ -z "$p" ]; then
      IFS= read -r -d '' _old || die "truncated numstat entry"
      IFS= read -r -d '' p || die "truncated numstat entry"
    fi
    if [ "$a" = "-" ] && [ "$d" = "-" ] && any_rule_matches "$p"; then
      add_hard "F1" "$p: binary content in a protected path can't be checked"
    fi
  done
} < "$tmp/num"

# Symlinks and submodules in any protected path: a symlink can point a
# migration at an unchecked file, and a submodule hides its content. Both
# fail closed. --raw lists each side's file mode (120000 = symlink,
# 160000 = submodule).
g diff --raw -z --no-abbrev -M -C --no-color --no-ext-diff --no-textconv "$base" "$head" > "$tmp/raw" || die "git diff --raw failed"
{
  while IFS= read -r -d '' meta; do
    # ":<old mode> <new mode> <old sha> <new sha> <status>"
    case "$meta" in :*) ;; *) die "unexpected --raw record" ;; esac
    set -- ${meta#:}
    [ $# -ge 5 ] || die "unexpected --raw record"
    omode="$1"; nmode="$2"; st="$5"
    IFS= read -r -d '' p1 || die "truncated --raw entry"
    p2="$p1"
    case "$st" in R*|C*) IFS= read -r -d '' p2 || die "truncated --raw entry" ;; esac
    for mode in "$omode" "$nmode"; do
      case "$mode" in
        120000|160000)
          for p in "$p1" "$p2"; do
            if any_rule_matches "$p"; then
              kind="symlink"; [ "$mode" = 160000 ] && kind="submodule"
              add_hard F2 "$p: a $kind in a protected path can't be checked"
            fi
          done ;;
      esac
    done
  done
} < "$tmp/raw"
set --

# ---------------------------------------------------------------- content checks
while IFS= read -r p; do
  [ -n "$p" ] || continue
  if rule_matches H2 "$p"; then
    changed_lines "$p"; hits=$(lines_matching_i "$H2_RE")
    if [ -n "$hits" ]; then add_hard H2 "$p: migration lines touch storage or the apks bucket:"$'\n'"$(printf '%s\n' "$hits" | sed 's/^/        /' | head -n 10)"; fi
  fi
  if rule_matches H3 "$p"; then
    changed_lines "$p"; hits=$(lines_matching "$H3_RE")
    if [ -n "$hits" ]; then add_hard H3 "$p: function lines touch the apks bucket or the upload source:"$'\n'"$(printf '%s\n' "$hits" | sed 's/^/        /' | head -n 10)"; fi
  fi
done < "$tmp/paths"

if grep -qxF "$INGEST" "$tmp/paths"; then
  changed_lines "$INGEST"; hits=$(lines_matching "$H4_RE")
  if [ -n "$hits" ]; then add_hard H4 "$INGEST: upload lines changed"; fi
  b=$(file_at "$base" "$INGEST" | extract_resolve)
  h=$(file_at "$head" "$INGEST" | extract_resolve)
  [ -n "$b" ] || die "could not locate resolveApkUrl in the base version of $INGEST"
  if [ -z "$h" ]; then add_hard H4 "$INGEST: resolveApkUrl is missing or moved"
  elif [ "$(printf '%s' "$b" | hash_of)" != "$(printf '%s' "$h" | hash_of)" ]; then
    add_hard H4 "$INGEST: resolveApkUrl (the upload path) changed"
  fi
fi

if grep -qxF "$VALIDATE" "$tmp/paths"; then
  changed_lines "$VALIDATE"; hits=$(lines_matching "$H5_RE")
  if [ -n "$hits" ]; then add_hard H5 "$VALIDATE: upload rule lines changed"; fi
  for part in extract_sourcetype extract_source_rules; do
    b=$(file_at "$base" "$VALIDATE" | $part)
    h=$(file_at "$head" "$VALIDATE" | $part)
    [ -n "$b" ] || die "could not locate the source rules ($part) in the base version of $VALIDATE"
    if [ "$(printf '%s' "$b" | hash_of)" != "$(printf '%s' "$h" | hash_of)" ]; then
      add_hard H5 "$VALIDATE: source type rules changed ($part)"
    fi
  done
fi

if grep -qxF "$CONFIG" "$tmp/paths"; then
  b=$(file_at "$base" "$CONFIG" | extract_storage_block)
  h=$(file_at "$head" "$CONFIG" | extract_storage_block)
  [ -n "$b" ] || die "could not locate the storage section in the base version of $CONFIG"
  if [ "$(printf '%s' "$b" | hash_of)" != "$(printf '%s' "$h" | hash_of)" ]; then
    add_hard H6 "$CONFIG: the storage section changed"
  fi
  changed_lines "$CONFIG"
  if [ -n "$(lines_matching '^\+.*apks')" ]; then add_hard H6 "$CONFIG: adds a mention of apks"; fi
fi

# ---------------------------------------------------------------- push to main
merged_pr=""
if [ "$review" -gt 0 ] && [ "$approved" = 0 ] && [ "$event" = "push" ]; then
  # Review-level changes on main must have arrived through a merged pull
  # request (where guard-gate checked the owner's approval). A direct push fails.
  [ -n "${GITHUB_REPOSITORY:-}" ] || die "GITHUB_REPOSITORY is not set"
  command -v gh >/dev/null || die "gh CLI not available to look up the merged pull request"
  merged_pr=$(gh api "repos/$GITHUB_REPOSITORY/commits/$head/pulls" \
      --jq "[.[] | select(.merged_at != null and (.merge_commit_sha == \"$head\" or .head.sha == \"$head\")) | .number] | first // empty") \
    || die "could not look up the pull request for $head"
  case "$merged_pr" in ""|*[!0-9]*) merged_pr="" ;; *) approved=1 ;; esac
fi

# ---------------------------------------------------------------- verdict
status=0
if [ "$hard" -gt 0 ]; then
  echo
  echo "guard: BLOCKED. $hard change(s) to the upload path or the apks bucket:"
  printf '%s' "$hard_msgs"
  echo
  echo "  The APK upload flow and the Supabase \"apks\" bucket (configuration, policies,"
  echo "  permissions, files) are a hard product constraint and must not change."
  echo "  The owner's approval doesn't override this. A deliberate change needs an owner-approved edit"
  echo "  to scripts/ci/guard_uploads.sh first. See docs/ci.md."
  status=1
fi
if [ "$review" -gt 0 ]; then
  echo
  if [ "$approved" = 1 ]; then
    if [ -n "$merged_pr" ]; then
      echo "guard: $review review-level change(s), merged through pull request #$merged_pr:"
    else
      echo "guard: $review review-level change(s), approved by the owner for this commit:"
    fi
    printf '%s' "$review_msgs"
  else
    echo "guard: HOLD. $review change(s) need the owner's review:"
    printf '%s' "$review_msgs"
    echo
    echo "  These files protect the review process or are already applied in production."
    echo "  The owner approves by commenting \"/approve <full head commit SHA>\" on the pull"
    echo "  request; the guard-gate workflow verifies it. See docs/ci.md."
    status=1
  fi
fi
if [ "$status" = 0 ]; then echo "guard: OK"; fi
exit "$status"
