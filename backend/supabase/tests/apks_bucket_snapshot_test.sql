-- Snapshot of the "apks" storage bucket and its upload policy.
--
-- The APK upload flow and the apks bucket are a hard product constraint: they
-- must not change. This test pins the bucket's attributes, the policy's
-- attributes and, above all, its behaviour, so any migration that alters them
-- fails CI. It only runs against the local database, inside a transaction
-- that is rolled back.
--
-- Changing this file is a review-level change (guard rule R2): it needs the
-- owner's "/approve <head SHA>" comment, checked by guard-gate. See docs/ci.md.
begin;
create extension if not exists pgtap with schema extensions;
select plan(26);

-- Two test users: the uploader and someone else.
insert into auth.users (id) values
  ('00000000-0000-0000-0000-0000000a9c01'),
  ('00000000-0000-0000-0000-0000000a9c02');

-- ---------------------------------------------------------------- A. bucket attributes
select ok(exists (select 1 from storage.buckets where id = 'apks'), 'A1 the apks bucket exists');
select is((select public from storage.buckets where id = 'apks'), true, 'A2 apks is public (the TV downloads uploaded APKs by URL)');
select is((select file_size_limit from storage.buckets where id = 'apks'), 314572800::bigint, 'A3 apks file size limit is 300 MB');
select is((select type::text from storage.buckets where id = 'apks'), 'STANDARD', 'A4 apks is a standard bucket');
select is(
  (select array(select m from unnest(allowed_mime_types) m order by m) from storage.buckets where id = 'apks'),
  array['application/octet-stream', 'application/vnd.android.package-archive']::text[],
  'A5 apks allows exactly the APK and octet-stream types');

-- ---------------------------------------------------------------- B. policy attributes
create temp view apks_policies as
  select * from pg_policies
  where schemaname = 'storage' and tablename = 'objects'
    and (coalesce(qual, '') || ' ' || coalesce(with_check, '')) like '%apks%';

select ok((select relrowsecurity from pg_class where oid = 'storage.objects'::regclass), 'B1 row level security is on for storage.objects');
select is((select count(*)::int from apks_policies), 1, 'B2 exactly one storage policy mentions apks');
select is((select string_agg(policyname::text, ',' order by policyname) from apks_policies), 'apks_upload_own_folder', 'B3 it is apks_upload_own_folder');
select is((select string_agg(distinct cmd::text, ',') from apks_policies), 'INSERT', 'B4 it only covers INSERT');
select is((select string_agg(distinct permissive::text, ',') from apks_policies), 'PERMISSIVE', 'B5 it is permissive');
select is((select array_agg(distinct r order by r) from apks_policies, unnest(roles::text[]) r), array['authenticated']::text[], 'B6 it applies only to signed-in users');
select ok((select bool_and(qual is null) from apks_policies), 'B7 it has no USING clause (insert only)');
select is((select count(*)::int from apks_policies where cmd <> 'INSERT'), 0, 'B8 no select, update, delete or all policy mentions apks');
select is((select count(*)::int from apks_policies where roles && array['anon', 'public']::name[]), 0, 'B9 no policy gives anon or public access to apks');
-- A policy could reach apks without naming it (through a helper function), so
-- pin the complete policy list on storage.objects too. Adding a policy for
-- another bucket later means updating this list, with the owner's review.
select is(
  (select array_agg(policyname::text order by policyname) from pg_policies where schemaname = 'storage' and tablename = 'objects'),
  array['apks_upload_own_folder']::text[],
  'B11 storage.objects has no policies other than apks_upload_own_folder');
-- Secondary signal only; the behaviour checks below are what count.
select ok((select bool_and(with_check like '%foldername%' and with_check like '%auth.uid()%' and with_check like '%.apk$%') from apks_policies),
  'B10 the check still uses the own-folder rule and the .apk name pattern');

-- An object owned by user 1, put there as the database owner (as the Storage API would).
insert into storage.objects (bucket_id, name, owner, owner_id)
  values ('apks', '00000000-0000-0000-0000-0000000a9c01/existing.apk', '00000000-0000-0000-0000-0000000a9c01', '00000000-0000-0000-0000-0000000a9c01');

-- ---------------------------------------------------------------- C. behaviour (signed in as user 1)
select set_config('request.jwt.claims', '{"sub":"00000000-0000-0000-0000-0000000a9c01","role":"authenticated"}', true);
set local role authenticated;

select lives_ok(
  $$ insert into storage.objects (bucket_id, name) values ('apks', '00000000-0000-0000-0000-0000000a9c01/app.apk') $$,
  'C1 a signed-in user can upload an APK into their own folder');
select throws_ok(
  $$ insert into storage.objects (bucket_id, name) values ('apks', '00000000-0000-0000-0000-0000000a9c02/app.apk') $$,
  '42501', null, 'C2 ... but not into another user''s folder');
select throws_ok(
  $$ insert into storage.objects (bucket_id, name) values ('apks', '00000000-0000-0000-0000-0000000a9c01/app.exe') $$,
  '42501', null, 'C3 ... and not a file that isn''t named .apk');
select throws_ok(
  $$ insert into storage.objects (bucket_id, name) values ('apks', '00000000-0000-0000-0000-0000000a9c01/sub/app.apk') $$,
  '42501', null, 'C4 ... and not into a sub-folder');
select throws_ok(
  $$ insert into storage.objects (bucket_id, name) values ('apks', '00000000-0000-0000-0000-0000000a9c01/my app.apk') $$,
  '42501', null, 'C5 ... and not a name with spaces');

-- Update and delete attempts are swallowed here; the checks below look at what's left.
do $$ begin
  update storage.objects set name = '00000000-0000-0000-0000-0000000a9c01/renamed.apk'
    where bucket_id = 'apks' and name = '00000000-0000-0000-0000-0000000a9c01/existing.apk';
exception when others then null; end $$;
select throws_ok(
  $$ delete from storage.objects where bucket_id = 'apks' $$,
  '42501', null, 'C6 direct deletes from storage are blocked');
-- With the storage delete safeguard lifted, row level security must still stop it.
select set_config('storage.allow_delete_query', 'true', true);
do $$ begin
  delete from storage.objects where bucket_id = 'apks';
exception when others then null; end $$;
select set_config('storage.allow_delete_query', 'false', true);

-- ---------------------------------------------------------------- C. behaviour (user 2, then anon)
select set_config('request.jwt.claims', '{"sub":"00000000-0000-0000-0000-0000000a9c02","role":"authenticated"}', true);
select is((select count(*)::int from storage.objects where bucket_id = 'apks'), 0, 'C7 a signed-in user can''t list other users'' APK files');

reset role;
set local role anon;
select set_config('request.jwt.claims', '{"role":"anon"}', true);
select throws_ok(
  $$ insert into storage.objects (bucket_id, name) values ('apks', '00000000-0000-0000-0000-0000000a9c01/anon.apk') $$,
  '42501', null, 'C8 signed-out visitors can''t upload at all');

reset role;
select ok(exists (select 1 from storage.objects where bucket_id = 'apks' and name = '00000000-0000-0000-0000-0000000a9c01/existing.apk'),
  'C9 the owner couldn''t rename (update) their uploaded file');
select is((select count(*)::int from storage.objects where bucket_id = 'apks' and name like '00000000-0000-0000-0000-0000000a9c01/%'), 2,
  'C10 nothing was deleted, even with the storage delete safeguard lifted');

select * from finish();
rollback;
