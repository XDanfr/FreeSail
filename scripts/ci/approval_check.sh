#!/usr/bin/env bash
# Decides whether the owner has approved the CURRENT head commit of a pull
# request. Approval is bound to the commit SHA, not to a time:
#
#   The owner comments, as the whole comment:   /approve <full 40-character head SHA>
#   To withdraw it:                             /revoke     (the ONLY supported way)
#
# Deleting comments is NOT a revocation. GitHub's API simply stops returning a
# deleted comment and keeps no record of it, so:
#   - deleting a /revoke reinstates the approval it had cancelled;
#   - deleting the newest /approve leaves any older /approve of the same
#     commit in force.
# Never edit or delete /approve or /revoke comments; post a new command instead.
#
# Rules (all must hold):
#   - Only conversation comments by the owner's numeric GitHub id count
#     (fixed below, not taken from the pull request). Everyone else's
#     comments are ignored.
#   - Comments are read as the API returns them NOW: deleted comments are
#     invisible (see above), edited comments count with their current text,
#     at the time of their last edit.
#   - The owner's most recent command (by last-edit time) decides. It must be
#     "/approve" followed by exactly the current head SHA (40 lowercase hex).
#     A new commit changes the head SHA, so an earlier approval stops counting.
#   - Any owner comment containing a line that starts with /approve or
#     /revoke but isn't exactly one of the two commands is malformed. If the
#     most recent owner command is malformed or ambiguous (two at the same
#     time), the result is "not approved".
#   - Ordinary comments never count.
#   - Missing, unreadable or malformed API data: "not approved".
#
# KNOWN LIMITATION: Claude currently works through the owner's own GitHub
# login (gitzero-io). This check verifies the account, so it CANNOT tell the
# owner and Claude apart. It keeps out every other account. Separating them
# needs a distinct automation identity (docs/ci.md).
#
# Usage:
#   approval_check.sh --comments COMMENTS.json --head SHA
#     COMMENTS.json  JSON array of the PR's conversation comments, all pages
#                    (GET /repos/{owner}/{repo}/issues/{number}/comments)
#     SHA            the pull request's current head commit
# Exit: 0 approved, 1 not approved, 2 input unusable (also "not approved").

set -euo pipefail

OWNER_ID=213724082            # github.com/gitzero-io (numeric id survives a rename)

comments="" head=""
while [ $# -gt 0 ]; do
  case "$1" in
    --comments) comments="${2:-}"; shift 2 ;;
    --head) head="${2:-}"; shift 2 ;;
    *) echo "approval: unknown argument" >&2; exit 2 ;;
  esac
done

# In GitHub Actions, don't let anything printed below act as a workflow command.
if [ "${GITHUB_ACTIONS:-}" = "true" ]; then
  stop_token="approval-$(od -An -N8 -tx1 /dev/urandom | tr -d ' \n')"
  echo "::stop-commands::$stop_token"
  trap 'echo "::$stop_token::"' EXIT
fi

unusable() { echo "approval: NOT APPROVED (input unusable: $*)"; exit 2; }
no() { echo "approval: NOT APPROVED ($*)"; exit 1; }

command -v jq >/dev/null || unusable "jq not available"
[[ "$head" =~ ^[0-9a-f]{40}$ ]] || unusable "head SHA is not 40 lowercase hex characters"
[ -n "$comments" ] && [ -r "$comments" ] || unusable "comments file missing"
jq -e 'type == "array"' "$comments" >/dev/null 2>&1 || unusable "comments are not a JSON array"
jq -e 'all(.[];
      type == "object"
      and (.id | type == "number")
      and (.user.id? | type == "number")
      and (.body | type == "string")
      and (.created_at | type == "string")
      and (.updated_at | type == "string"))' "$comments" >/dev/null 2>&1 \
  || unusable "a comment is missing its id, author id, text or times"

# Classify the owner's command comments; ignore everything else.
#   approve: the whole trimmed comment is "/approve <40 lowercase hex>"
#   revoke:  the whole trimmed comment is "/revoke"
#   malformed: any other owner comment with a line starting /approve or /revoke (any case)
result=$(jq -c --argjson owner "$OWNER_ID" '
  def clean: gsub("\r"; "") | sub("^[[:space:]]+"; "") | sub("[[:space:]]+$"; "");
  def commandish: (gsub("\r"; "") | split("\n") | map(clean) | any(test("^/(approve|revoke)"; "i")));
  [ .[] | select(.user.id == $owner) | select(.body | commandish)
    | (.body | clean) as $b
    | { id, at: (.updated_at | fromdateiso8601),
        kind: (if ($b | test("^/approve [0-9a-f]{40}$")) then "approve"
               elif $b == "/revoke" then "revoke"
               else "malformed" end),
        sha: (if ($b | test("^/approve [0-9a-f]{40}$")) then ($b | .[9:]) else null end) } ]
  | sort_by(.at, .id) as $cmds
  | { count: ($cmds | length),
      latest: ($cmds | last),
      tied: (($cmds | length) > 1 and ($cmds[-1].at == $cmds[-2].at)) }' "$comments") || unusable "comments could not be read (bad time format?)"

others=$(jq --argjson owner "$OWNER_ID" '
  [ .[] | select(.user.id != $owner)
    | select(.body | gsub("\r"; "") | split("\n") | any(sub("^[[:space:]]+"; "") | test("^/(approve|revoke)"; "i"))) ] | length' "$comments") \
  || unusable "comments could not be read"
if [ "$others" -gt 0 ]; then
  echo "approval: note: ignored $others /approve or /revoke comment(s) from accounts other than the owner"
fi

count=$(jq -r '.count' <<<"$result")
[ "$count" -gt 0 ] || no "the owner has not commented \"/approve <head SHA>\""

tied=$(jq -r '.tied' <<<"$result")
[ "$tied" = "false" ] || no "the owner's latest commands were made at the same time; ambiguous"

kind=$(jq -r '.latest.kind' <<<"$result")
cid=$(jq -r '.latest.id' <<<"$result")
case "$kind" in
  revoke) no "revoked by the owner (comment $cid)" ;;
  malformed) no "the owner's latest command (comment $cid) is malformed; use exactly \"/approve <full 40-character SHA>\" or \"/revoke\"" ;;
  approve) ;;
  *) unusable "unexpected command kind" ;;
esac

sha=$(jq -r '.latest.sha' <<<"$result")
[[ "$sha" =~ ^[0-9a-f]{40}$ ]] || unusable "approved SHA unreadable"
if [ "$sha" != "$head" ]; then
  no "the owner approved $sha, but the head is now $head (a newer commit needs a new /approve)"
fi

echo "approval: APPROVED (the owner approved head $head in comment $cid)"
exit 0
