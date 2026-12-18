-- The TV's source line (roadmap PR 8): kind and domain of a public app's
-- tracked source, and nothing else.
begin;
create extension if not exists pgtap with schema extensions;
select plan(8);

select is(pg_get_function_result('public.app_source(uuid)'::regprocedure), 'TABLE(kind text, domain text)',
  'only the kind and the domain are returned');
select set_config('test.gh', (select id::text from public.apps where package_name = 'com.v2ray.ang'), true);
select set_config('test.fd', (select id::text from public.apps where package_name = 'org.fdroid.fdroid'), true);
select set_config('test.roll', (select id::text from public.apps where package_name = 'ar.tvplayer.tv'), true);
select set_config('test.none', (select id::text from public.apps where package_name = 'org.videolan.vlc'), true);

set local role anon;
select set_config('request.jwt.claims', '{"role":"anon"}', true);
select is((select row(kind, domain)::text from public.app_source(current_setting('test.gh')::uuid)), '(github_release,github.com)',
  'a GitHub release source');
select is((select row(kind, domain)::text from public.app_source(current_setting('test.fd')::uuid)), '(fdroid,f-droid.org)',
  'an F-Droid source');
select is((select row(kind, domain)::text from public.app_source(current_setting('test.roll')::uuid)), '(url_rolling,files.tivimate.com)',
  'a latest-only link: its host');
select is((select count(*)::int from public.app_source(current_setting('test.none')::uuid)), 0, 'an app without a source: nothing');
reset role;

update public.app_sources set enabled = false where app_id = current_setting('test.gh')::uuid;
update public.apps set status = 'removed' where id = current_setting('test.fd')::uuid;
set local role anon;
select set_config('request.jwt.claims', '{"role":"anon"}', true);
select is((select count(*)::int from public.app_source(current_setting('test.gh')::uuid)), 0, 'a source that is off: nothing');
select is((select count(*)::int from public.app_source(current_setting('test.fd')::uuid)), 0, 'an app that is not public: nothing');
select is((select count(*)::int from public.app_source(gen_random_uuid())), 0, 'an unknown app: nothing');
reset role;

select * from finish();
rollback;
