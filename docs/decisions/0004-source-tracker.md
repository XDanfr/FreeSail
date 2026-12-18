# 0004 Source tracker, detect stage (dry run)

Date: 2026-12-17. Status: accepted (owner approved the Phase 1 roadmap, §3.1 and §9 PR 6).
Builds on [0003](0003-scan-policy.md). Migration: `20261217002000_app_sources.sql`.

## Decision
FreeSail watches where tracked apps' new versions come from and **logs** what it would do. In
this stage nothing is downloaded, inspected, scanned, created or published. Roadmap PR 7 ([0005](0005-tracker-publishing.md)) adds
the inspect queue and automatic publishing, behind `tracker_autopublish` (off by default). That
switch is turned on only after the owner has reviewed 3 days of this log.

## Sources (`public.app_sources`)
| Kind | Locator | How a change is noticed | Default interval |
|---|---|---|---|
| `github_release` | `owner/repo`, plus the file name tracked so far | `GET /repos/{repo}/releases/latest`, sending back the last ETag (a 304 costs nothing) | 6 hours |
| `fdroid` | package name | `GET https://f-droid.org/api/v1/packages/{package}`: the suggested version code | 6 hours |
| `url_rolling` | the https link | `HEAD`: ETag, Last-Modified and Content-Length | 2 hours |

- **Seed rows** (in the migration) cover live apps only:
  - every app whose current file is a GitHub release download (with the listed tag and file name)
  - every F-Droid `…/repo/{package}_{code}.apk` link (with the listed version code)
  - the five latest-only links from the plan: TiviMate, Surfshark, Wiseplay, PiqoTV and Monitor Dot (if live)
- Other versioned links (VLC, Kodi, RetroArch, pinned raw.githubusercontent files, GitLab) are
  not tracked yet. They need a rule per site (`url_versioned`, planned but not built).
- **Uploaded apps never get a source.** A trigger refuses any row for an app not posted from a link
  or a GitHub repo, and the tracker only reads `app_sources`. Nothing here touches uploads or storage.
- Only moderators can read `app_sources`. Only definer functions write it.

## Outcomes (`record_source_check`, logged in `private.source_checks`)
| Outcome | When | Would (PR 7) |
|---|---|---|
| `baseline` | the first value seen for a source | nothing |
| `unchanged` | the same tag, version code or headers; or GitHub's 304 | nothing |
| `changed` | something new | `inspect`, or `hold` with a reason |
| `unknown` | a latest-only link sends none of the three headers | `inspect` (download and hash), checked again daily only |
| `error` | an HTTP error, a timeout or a bad answer | nothing; the next check backs off (doubling, at most 1 day) |

Hold reasons:
- `asset_renamed`: the new GitHub release has no file continuing the tracked one. The ingest's chooser picked one, but a person checks it.
- `asset_ambiguous`: no single file can be chosen.
- `lower_version`: F-Droid now suggests a lower version code.

A new release's file continues the tracked one when it has:
- the same name
- the same name with the version swapped in (`v1.2.3` as `1.2.3`, `32.80s` as `32.80`)
- or the only name that differs in its numbers alone (build numbers and dates)

On the real releases of all 78 seeded GitHub sources (2026-12-17), this gave no false holds: 62 were on the listed tag and 16 would be inspected.

## Rechecks (`report_source_changed(version_id)`)
A signed-in TV (anonymous accounts included) calls this when a listing's file no longer matches
(roadmap PR 9). It makes the app's sources due at the next run. It accepts **one request per
source per 10 minutes, whoever sends it**, so new accounts can't be used to bypass the limit. It
returns `queued`, `cooldown` or `not_tracked`.

## Running
The cron job `freesail-source-tracker` runs at :07 and :37. It posts to `/ingest/track` with the
scan job's Vault secrets (`freesail_url`, `freesail_anon_key`, `freesail_scan_secret`), so no new
secret is needed. It does nothing while no source is due. Each run claims up to 10 due sources,
leased for 20 minutes. `GITHUB_TOKEN` is optional: about 13 GitHub requests an hour fit the
unauthenticated limit of 60.

## Reviewing the dry run
```sql
-- What happened, per day and outcome
select date_trunc('day', checked_at) as day, outcome, would, count(*)
from private.source_checks group by 1, 2, 3 order by 1, 2, 3;

-- Every change it would act on
select c.checked_at, a.name, s.kind, c.seen, c.would, c.detail
from private.source_checks c
join public.app_sources s on s.id = c.source_id
join public.apps a on a.id = s.app_id
where c.outcome = 'changed' order by c.checked_at desc;

-- Sources that keep failing
select a.name, s.kind, s.locator, s.consecutive_failures, s.last_error
from public.app_sources s join public.apps a on a.id = s.app_id
where s.consecutive_failures > 0 order by s.consecutive_failures desc;
```
To pause one source: `update public.app_sources set enabled = false where id = …`. To stop
everything: `select cron.unschedule('freesail-source-tracker')`. The full removal script is
`backend/supabase/reverse/20261217002000_app_sources.down.sql`.
