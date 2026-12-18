# 0009 TV data layer: repositories, memory cache, installed-app index

Date: 2026-12-17. Status: accepted (Phase 1 plan §3.7, assessment C1 and C3; release 0.10,
roadmap PR 15: "screens switched over without visual change").

## Before
- View models called the global `Services.api` (the network client) directly.
- Browse, Categories, My apps and Charts each downloaded the whole app list.
- Likes were checked with one request per app shown.
- Install state came from `getPackageInfo` per app. My apps asked about every catalog app on every
  redraw, on the main thread.

## After
- **`data/repo/CatalogRepository`:**
  - the leaderboard, the app list, app details and Home's feed, through a `MemoryCache` with a
    60 s time limit (the same as `Loader.STALE_AFTER_MS`)
  - screens opened within a minute share one fetch
  - reports, codes and the tracked source pass straight through (not cached)
- **`data/repo/AccountRepository`:**
  - "my likes" as one set, loaded once and kept current
  - like and unlike move every cached count
  - the account's own reports pass through
  - Sign-in stays in `FreeSailApi`, unchanged.
- **`install/InstalledApps`:**
  - one `getInstalledPackages` pass into a map, off the main thread
  - rebuilt on every package change (`PackageChanges`) and whenever FreeSail returns to the front
  - Until the first pass, single packages are asked about directly, as before.
  - The installer still checks packages directly.
- **`Loader(cached = …)`:** a screen with a cached copy shows it at once and refreshes behind it
  (stale-while-revalidate). Without one, the skeleton shows, as before.
- **`FreeSailApi`:**
  - implements `CatalogSource` and `AccountSource`, so tests use fakes
  - the four read RPCs (`leaderboard`, `lookup_code`, `recent_reports`, `app_source`) use GET.
    All are `stable`, and GET returned the same status and bytes as POST locally.
  - "my likes" filters by user as well as by RLS (a moderator can read every like)
- **`Services`** holds the repositories (no DI framework).
- **Not moved:** the phone-pairing, sharing and posting dialogs still call the API. They're
  one-off actions with nothing to cache.

## Behaviour
- Screens look the same: 9 screens compared pixel by pixel with the previous build.
- Differences:
  - Revisiting a screen within a minute shows its data without a skeleton or a request.
  - A like shows in the counts on other screens when they next load.
