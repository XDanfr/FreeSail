# Search: checking the 500 ms target on the hosted database

Plan §10 target: search results within 500 ms on the hosted database for the fixed query set (kodi, vpn, youtube, "jelly", the typo "jellyfn", a short code), plus an accented query and the empty query.

**Who runs it:** the owner, after migration `20261217007000_search.sql` is applied in production.

**What it may do:**
- It only reads.
- It is not a load test: one request at a time, about 90 in all.
- It changes no setting outside its own session and needs no secret beyond the TV's public anon key.

## Steps
1. **Inside the database.** This measures the query itself, without the network.
   - Connect with the read-only connection you normally use for checks (the SQL editor works too), and run:
     ```
     psql "$DB_URL" -X -q -f backend/supabase/snippets/search_benchmark.sql
     ```
   - It runs in a `READ ONLY` transaction as the `anon` role (RLS applies) with a 5 s statement timeout, then rolls back.
   - It prints, for each query, the row count and the median and maximum of 10 runs.
   - It also prints whether the search indexes exist and are valid, and the catalog size.
2. **As the TV sees it.** This adds the network, PostgREST and the API gateway.
   - Run this from a machine on an ordinary home connection:
     ```
     SUPABASE_URL=https://<project>.supabase.co SUPABASE_ANON_KEY=<public anon key> scripts/search_benchmark.sh
     ```
   - It makes GET calls to `rpc/search_apps`, exactly as the TV does, with 10 runs per query, one at a time, 0.5 s apart.
   - `RUNS` is capped at 20.
3. **Record the results.** Note the date, the catalog size and both tables in the PR or release notes.

## Pass and fail
- **Pass:** every query has a median under 500 ms in step 2 and under 100 ms in step 1.
- **Fail:** any step 2 median over 500 ms, or a step 1 median over 100 ms.
- **If it fails:**
  - Check the index lines from step 1.
  - Run `analyze public.apps;` during a quiet period. This is a production operation and the owner's call.
  - Report the numbers.
  - Don't change settings, plan or instance size without a decision.

## Repeat when
- the catalog grows past each multiple of 10× (1,000 apps, then 10,000)
- `search_apps` or the search columns change
- before each release that changes search

## Reference (local stack, MacBook under heavy load, 2026-12-17)
- **Inside the database:**

  | Catalog | Time per query |
  |---|---|
  | Local catalog (110 apps) | 0.5–13 ms |
  | Plus 20,000 synthetic apps (rolled back) | 32–97 ms |

- **Client script against the local stack:** medians of 20–55 ms.
