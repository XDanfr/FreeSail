-- Search timing inside the database (runbook: docs/runbooks/search-benchmark.md).
-- Read-only: one READ ONLY transaction, rolled back; it writes nothing and
-- changes no setting outside this session. About 90 small queries in total.
-- Run with: psql "$DB_URL" -X -q -f backend/supabase/snippets/search_benchmark.sql
begin transaction read only;
set local statement_timeout = '5s';
set local role anon;  -- as the TV calls it: RLS applies

\echo 'Fixed query set: 10 runs each after one warm-up, milliseconds inside the database.'
do $$
declare r record; i int; t0 timestamptz; ms numeric[]; n int;
begin
  for r in select * from unnest(array['kodi', 'vpn', 'youtube', 'jelly', 'jellyfn', 'smart tu', 'émulator', '']) with ordinality as t(q, ord) order by ord loop
    perform count(*) from public.search_apps(r.q);           -- warm-up
    ms := '{}';
    for i in 1..10 loop
      t0 := clock_timestamp();
      select count(*) into n from public.search_apps(r.q);
      ms := ms || round(extract(epoch from clock_timestamp() - t0) * 1000, 2);
    end loop;
    raise notice '% | rows % | median % ms | max % ms',
      rpad(coalesce(nullif(r.q, ''), '(empty)'), 10), n,
      (select percentile_cont(0.5) within group (order by x) from unnest(ms) x),
      (select max(x) from unnest(ms) x);
  end loop;
end;
$$;

\echo 'Short code: the most liked app''s code.'
select count(*) as rows from public.search_apps(
  (select short_code::text from public.apps where status = 'live' and not is_adult and short_code is not null
   order by like_count desc limit 1));

\echo 'The search indexes exist and are valid (all four should say t):'
select c.relname as index, i.indisvalid as valid
from pg_index i join pg_class c on c.oid = i.indexrelid
where c.relname in ('apps_search_doc_idx', 'apps_name_trgm_idx', 'versions_app_created_idx', 'apps_status_idx')
order by 1;
\echo 'Catalog size the timings were taken at:'
select count(*) filter (where status = 'live' and not is_adult) as public_apps, count(*) as all_apps from public.apps;
rollback;
