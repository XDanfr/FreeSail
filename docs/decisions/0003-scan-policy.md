# 0003 Malware scan policy

Date: 2026-12-17. Status: accepted (owner approved the Phase 1 roadmap, §3.2, including the
second-check rule). Closes audit item D2. Migration: `20261217001000_scan_policy.sql`.

## Verdicts
VirusTotal results are read by `readVirusTotal` (`functions/_shared/moderation.ts`), unchanged:
fewer than 20 engines answering = `pending`; 3 or more "malicious" = `flagged`; any other hit
= `unknown`; no hits = `clean`. Every finished result is stored with its hit count and
VirusTotal's report address (`versions.scan_hits`, `versions.scan_report_url`) and logged in
`private.scan_results` (database clock only).

## Policy: `public.scan_policy(version_id)`
| Result | Decision |
|---|---|
| no finished result | `wait` |
| `flagged` | `reject`: never published. `approve_post` already refuses it. If another version of the app is live, staff get a push alert (`private.alert_flagged_live`), since that version may need withdrawing. |
| `unknown` (a few engines object) | `review`: a person decides, with the hit count and report link. |
| `clean`, file VirusTotal already knew | `publish`: one clean result is enough. |
| `clean`, file VirusTotal had never seen | `wait_second_check` until two clean results at least 60 minutes apart, with no non-clean result after the first of them; then `publish`. |

"Never seen" means VirusTotal answered 404 and FreeSail sent the file (`versions.scan_unseen`,
set by the scan cron through `note_scan_unseen`). New malware is often 0/70 on its first day;
waiting an hour lets fast-updating engines catch up. Results dated in the future are ignored.
The scan cron schedules the second lookup itself (`scan_due`): 60 minutes after the first
clean result, then every 30 minutes, at most 3 extra lookups, within the daily cap.

Versions scanned before this decision have no log and count as already known to VirusTotal.

`scan_policy` decides publishing on scan grounds only. It publishes nothing: user posts still
go to a person (`approve_post`), whatever the scan says.

## Quota
All VirusTotal requests are counted in `private.scan_usage` (400 a day; the free key allows 500).
User posts take from it with `take_scan_quota` (lookups at posting time, cron lookups and file
submissions). The source tracker must use `take_tracker_scan_quota`, which stops at 300, so the
last 100 requests of each day are always left for user posts. Today every request comes from
user posts, so nothing can take the reserve.

## Deferred, on purpose
- **`publish_tracked_versions`** moves to roadmap PR 7 (done: [0005](0005-tracker-publishing.md)). Its other conditions (package and single
  signer match, higher version code, source enabled, `tracker_autopublish` switch, at most one
  automatic publish per app per 24 hours) depend on `app_sources` (PR 6) and the switch (PR 7),
  which don't exist yet. A function now would be a placeholder that can't check them. Interface
  for PR 7: it must publish a tracked version only when `scan_policy` returns `publish` and every
  other condition holds, and route anything else to review through the tracker account.
- **Tracker quota calls**: PR 6-7 must take quota with `take_tracker_scan_quota`.

## Where the key lives (roadmap PR 5, audit D7)
Only in the worker's environment (`VIRUSTOTAL_API_KEY` on Render). The worker makes every
VirusTotal request (`/vt/lookup`; `/scan` gets its own one-time address). The worker holds no
database keys, so the Edge Function keeps counting: it takes quota before every worker call
(1 per lookup, 2 per file sent, matching the worker's two requests). The worker also has its own
daily cap (`VT_DAILY_CAP`, default 400) as a backstop if its secret were misused.
