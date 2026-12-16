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
| **Upload/storage guard** (informational) | Runs the guard's self-tests and the approval-check tests, then the guard without any approval (so review-level changes always show as held here). Because it runs the pull request's own copy of `ci.yml`, it isn't the authority. | `bash scripts/ci/guard_uploads_test.sh`, `bash scripts/ci/approval_check_test.sh`, then `bash scripts/ci/guard_uploads.sh --base origin/main --head HEAD` |
| **guard-gate** (`guard-gate.yml`, authoritative) | The guard as it exists on `main`, plus the owner-approval check. See "Guard gate" below. | Not run locally (it needs the pull request's comments) |

## Known limitations (read first)

1. **Shared identity.** Claude currently works through the owner's own GitHub login, `gitzero-io`. The approval check verifies the **numeric account ID** of whoever wrote the `/approve` comment. It **cannot tell the owner and Claude apart**, because GitHub sees the same account. It keeps out every other account, and approvals are bound to one commit, but the rule that only the owner approves is, for now, a commitment, not a technical control. Claude never writes `/approve` or `/revoke` comments. Separating the two needs a distinct automation identity for Claude (see "Future: separate automation identity"). The same login is an admin, so it could also change repository settings.
2. **Branch protection is pending.** No check is a required merge check yet (see the notice above).
3. **Bootstrap.** `guard-gate.yml` is taken from `main`, so it only exists for pull requests opened after it has been merged. The pull request that introduces it is reviewed by hand.
4. **Approval takes effect when the gate re-runs.** A comment doesn't start the gate by itself. A comment-triggered run would report against `main`, not the pull request's commit, and starting a re-run from a comment would need a write token. After commenting `/approve <SHA>` or `/revoke`, re-run the `guard-gate` job ("Re-run jobs") so the check on the head commit updates. Until then the check shows the previous result. **That includes a green check after a `/revoke` (or deleted approval) until it's re-run.** Any new push re-runs it automatically, and a new commit always needs a new `/approve`.
5. **Not yet observed on GitHub:** that a `pull_request_target` job's result attaches to the pull request's head commit, so branch protection can require it. This can only be confirmed once the gate is on `main`, with a harmless test pull request. If it doesn't attach, the gate can't be a required check, and the issue goes back to the owner.
6. **Only conversation comments count.** Review summaries and inline code comments are not read.

## Upload/storage guard

FreeSail's APK upload flow and the Supabase `apks` bucket (its configuration, policies, permissions and stored files) are a hard product constraint: they must not change. Two things protect them.

### 1. `scripts/ci/guard_uploads.sh`

The guard looks at what a pull request or push changes (the files, and the lines added or removed) and applies the rules listed in `scripts/ci/protected_paths.txt`.

**Hard rules: fail even with the owner's approval.**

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

**Review rules: fail unless the owner approved the pull request's exact head commit** (see "Approval").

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

**Pushes to `main`:** review-level changes pass only if they arrived through a merged pull request, where `guard-gate` checked the approval. A direct push fails. The guard asks the GitHub API (read-only token), and if that lookup fails, the guard fails.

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

### Guard gate (`.github/workflows/guard-gate.yml`)

The authoritative check, built so a pull request can't influence how it is judged.

**Trusted definition:** `pull_request_target`, so GitHub always uses the copy **on `main`**. It reacts to: opened, synchronize (new commits), reopened, edited, ready_for_review. It can also be re-run by hand (see "Approval"). Only pull requests into `main` are gated, and a newer run cancels an older one.

**Token, secrets and caches:**
- Read-only token: `contents`, `pull-requests` and `issues`, all read.
- No secrets, no environment, no caches, no artifacts.
- The only action is `actions/checkout`, pinned by commit SHA.

**Pull request code is data only:**
- `main` is checked out (without stored credentials). The pull request's commits are **fetched as git objects only** and never checked out, run, built, installed or sourced.
- The fetched head must equal the event's head SHA, and the pull request must still point at it (checked through the API). Otherwise the run fails and the newer run decides.
- Pull request text (title, body, branch names) is never placed in a script. Only the PR number and SHAs, validated by pattern.

**What it runs:** `main`'s `scripts/ci/approval_check.sh` and `scripts/ci/guard_uploads.sh` against those objects.

**Git hardening:**
- no system git config or global attributes file
- no external diff programs or textconv filters
- raw blobs read with `cat-file`
- `--text` on content diffs, so a `.gitattributes` `-diff` trick can't hide lines (binary changes in protected paths still fail closed)

**Workflow-command injection:** before printing anything derived from the pull request, the scripts pause workflow-command processing (`::stop-commands::<random token>`), so a file named like `::add-mask::…` is printed as plain text.

### Approval (`scripts/ci/approval_check.sh`)

The owner approves **one exact commit** by writing a pull request conversation comment that contains only:

```
/approve <full 40-character head commit SHA>
```

for example `/approve 5d5a06e070a7cf6f6775116e02ca2000a96aa3b6`. Use the SHA exactly as GitHub shows it in full: lowercase, no backticks, nothing else in the comment. Then re-run the `guard-gate` job.

Rules (all enforced, all fail closed):
1. **Only the owner's numeric account ID, 213724082** (`gitzero-io`), counts. The ID is fixed in the script on `main` and survives a rename. Everyone else's comments are ignored.
2. **Bound to the commit:** the SHA must equal the current head exactly. A new commit changes the head, so any earlier approval stops counting automatically.
3. **Revoking:** a comment that is exactly `/revoke`, or deleting the approval comment. Comments are read as they are now: deleted ones are gone, edited ones count with their current text, at the time of their last edit.
4. **The owner's latest command decides,** ordered by last-edit time.
5. **Malformed or ambiguous means not approved.** That covers abbreviated or uppercase SHAs, extra text, backticks, wrong case such as `/Approve`, `/approved`, two commands at the same time, or a comment mixing text and a command line.
6. **Ordinary comments never count.**
7. **Missing, unreadable or malformed API data means not approved.**

Tests: `scripts/ci/approval_check_test.sh` (offline, comments in the GitHub API's shape).

A deliberate change to something under a **hard** rule first needs an owner-approved change to the guard itself (rule R1). The pull request is still judged by the base branch's guard, so the guard change has to land first, on its own.

### Until branch protection is on

A pull request can still edit `ci.yml` and change its informational guard job. The authoritative `guard-gate` can't be changed by a pull request, but it only blocks merges once branch protection requires it. Proposed settings, for a separate owner approval:
- require a pull request
- require `guard-gate` and the four test jobs
- require branches to be up to date
- block force pushes and deletion
- no bypass, including for administrators

Until then:
- any change under `.github/` or `scripts/ci/` is listed explicitly in the pull request description for the owner's review
- red checks do not block merging (see the notice at the top)

## Future: separate automation identity

To make "only the owner approves" a technical fact:
1. Give Claude its own GitHub identity: a machine account, or a fine-grained token from one, limited to this repository, with no admin rights and no ability to merge.
2. Keep the approval check on the owner's account ID. It then genuinely separates the owner from Claude.
3. Optionally move to GitHub's own review approvals, which record the exact commit approved. That becomes possible once pull requests are opened by an account other than the owner's.
4. Turn on branch protection with no bypass for that identity.

This hasn't been set up; it's the owner's decision.
