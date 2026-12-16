# Continuous integration

CI runs on every pull request and on every push to `main` (`.github/workflows/ci.yml`). It uses no secrets and never connects to the hosted Supabase project.

> **Branch protection is not enabled yet.** Until the project owner separately approves it and turns it on, every check below is **informative only**: a red check, including the upload/storage guard, does **not** stop a pull request from being merged, and nothing stops a direct push to `main`. When branch protection is on, this notice will be replaced by the list of required checks.

## Jobs

| Job | Runs | Locally |
|---|---|---|
| **TV app** | Unit tests and a debug build, on JDK 25 (`tv-app/gradle/gradle-daemon-jvm.properties` asks for a Java 25 daemon). No signing keys or `local.properties` are present, so the debug build uses its local defaults. | `cd tv-app && ./gradlew :app:testDebugUnitTest :app:assembleDebug` |
| **Worker** | `node --test` on Node 24. The end-to-end tests skip (they need `WORKER_URL` and `WORKER_SECRET`). | `cd worker && npm ci && npm test` |
| **Edge Function** | Deno unit tests in `functions/_shared/` and a type check of `functions/ingest/index.ts`. | `cd backend && deno test supabase/functions/_shared/ && deno check supabase/functions/ingest/index.ts` |
| **Database** | Starts a throwaway local Supabase stack on the runner, runs every pgTAP test in `backend/supabase/tests/`, then the content-filter test against that local database. | `cd backend && supabase start && supabase test db` |
| **Upload/storage guard** | Runs the guard's own self-tests, then the guard (below). | `bash scripts/ci/guard_uploads_test.sh`, then `bash scripts/ci/guard_uploads.sh --base origin/main --head HEAD` |

## Upload/storage guard

FreeSail's APK upload flow and the Supabase `apks` bucket (its configuration, policies, permissions and stored files) are a hard product constraint: they must not change. Two things protect them.

### 1. `scripts/ci/guard_uploads.sh`

The guard looks at what a pull request or push changes (the files, and the lines added or removed) and applies the rules listed in `scripts/ci/protected_paths.txt`.

**Hard rules: fail whatever labels the PR has.**

| Rule | Blocks |
|---|---|
| H1 | Any change, deletion or rename of `20261209000800_storage.sql` (the migration that creates the bucket and its policy) |
| H2 | Migration lines (new or existing files) mentioning `storage.`, `bucket_id`, a quoted `apks`, or a storage URL with `apks` |
| H3 | Edge Function lines mentioning a quoted `apks`, a storage URL with `apks`, or a quoted `"upload"` |
| H4 | Upload lines in `functions/ingest/index.ts`, or **any** change to `resolveApkUrl` (compared by fingerprint) |
| H5 | `upload` lines in `functions/_shared/validate.ts`, or any change to `SourceType` or the source rules block (fingerprint) |
| H6 | Any change to the `storage` section of `backend/supabase/config.jsonc`, or a new mention of `apks` there |
| H7 | Deleting or renaming any migration |
| F0, F1 | A change type the guard doesn't understand, or binary content in a protected path |

**Review rules: fail unless the PR has the `guard-review-approved` label.**

| Rule | Covers |
|---|---|
| R1 | The guard, its self-tests and `protected_paths.txt` (anything in `scripts/ci/`) |
| R2 | `backend/supabase/tests/apks_bucket_snapshot_test.sql` |
| R3 | Anything under `.github/` |
| R4 | Edits to migrations that already exist (they are already applied in production) |
| R5 | Any other change to `functions/ingest/index.ts` or `functions/_shared/validate.ts` |
| R6 | Any other change to `backend/supabase/config.jsonc` |

**It fails closed.** It fails if it can't work out the range, including:
- a missing base commit, a force push or unrelated history
- a git error
- an unknown change type
- binary content in a protected path
- a missing rules file
- a protected section it can't find

**It judges with the earlier copy.** CI runs the guard as it was on the base branch (or, for a push, the previous commit), so a change can't weaken the guard and be judged by the weakened version.

**Pushes to `main`:** review-level changes pass only if they came from a merged pull request that carried the label. The guard asks the GitHub API (read-only token). If that lookup fails, the guard fails.

### 2. `backend/supabase/tests/apks_bucket_snapshot_test.sql`

A pgTAP test on the local database. It pins three things:
- **Bucket attributes:**
  - public
  - 300 MB limit
  - standard bucket type
  - exactly the APK and octet-stream MIME types
- **Policy attributes:**
  - row level security on
  - one INSERT-only, permissive policy for signed-in users that names `apks`
  - no other policy on `storage.objects` at all
- **Behaviour:**
  - users can upload `.apk` files only into their own folder, not into another user's folder, sub-folders or under other names
  - signed-out visitors can't upload
  - nobody can list other users' files
  - owners can't rename or delete their files, even with Supabase's delete safeguard lifted

It runs inside a transaction that is rolled back.

### The approval label

`guard-review-approved` is reserved for the project owner. Only the owner adds it, after reading the diff. Contributors and automated tools (including Claude) never apply it. Adding or removing the label re-runs CI.

A deliberate change to something under a **hard** rule first needs an owner-approved change to the guard itself (rule R1). In the same pull request the change would still be judged by the base branch's guard, so the guard change has to land first, on its own.

### Known limit until branch protection is on

The guard can't stop a pull request that deletes the guard job from `ci.yml`: the job would simply not run. Branch protection with the guard as a **required** check closes that gap, because a missing required check blocks the merge. Until then:
- any change under `.github/` or `scripts/ci/` is listed explicitly in the pull request description for the owner's review
- red checks do not block merging (see the notice at the top)
