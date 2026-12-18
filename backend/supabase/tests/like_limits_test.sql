-- Like protection (roadmap PR 11): rate limits, churn on one app, and the
-- cap on new accounts. Users like through RLS as in the app.
begin;
create extension if not exists pgtap with schema extensions;
select plan(16);

-- Twelve live apps to like.
create temp table apps12 as
  select id, row_number() over (order by name) as n from public.apps where status = 'live' order by name limit 12;
grant select on apps12 to authenticated;
select is((select count(*)::int from apps12), 12, 'twelve live apps to like');

insert into auth.users (id) values (md5('likes-old')::uuid), (md5('likes-new')::uuid), (md5('likes-churn')::uuid);
-- Old enough not to be "new".
update public.users set created_at = now() - interval '3 days' where id in (md5('likes-old')::uuid, md5('likes-churn')::uuid);

create function pg_temp.as_user(name text) returns void language sql as $$
  select set_config('request.jwt.claims', json_build_object('role', 'authenticated', 'sub', md5(name)::uuid)::text, true);
$$;
create function pg_temp.like_n(name text, n bigint) returns void language plpgsql as $$
begin
  insert into public.likes (user_id, app_id) select md5(name)::uuid, id from apps12 where apps12.n = like_n.n;
end;
$$;
grant execute on function pg_temp.as_user(text) to authenticated;
grant execute on function pg_temp.like_n(text, bigint) to authenticated;

-- An old account: 10 likes a minute, the 11th is refused.
set local role authenticated;
select pg_temp.as_user('likes-old');
select lives_ok($$ select pg_temp.like_n('likes-old', n) from generate_series(1, 10) n $$, 'an account can like 10 apps in a minute');
select throws_ok($$ select pg_temp.like_n('likes-old', 11) $$, 'P0001', 'like_rate_limited', 'the 11th like in a minute is refused');
reset role;
select is((select count(*)::int from public.likes where user_id = md5('likes-old')::uuid), 10, 'the refused like was not saved');

-- A minute later it can like again.
update private.like_events set at = at - interval '2 minutes' where user_id = md5('likes-old')::uuid;
set local role authenticated;
select pg_temp.as_user('likes-old');
select lives_ok($$ select pg_temp.like_n('likes-old', 11) $$, 'after a minute it can like again');
reset role;

-- 100 a day.
insert into private.like_events (user_id, app_id, at)
  select md5('likes-old')::uuid, gen_random_uuid(), now() - interval '2 hours' from generate_series(1, 89);
set local role authenticated;
select pg_temp.as_user('likes-old');
select throws_ok($$ select pg_temp.like_n('likes-old', 12) $$, 'P0001', 'like_rate_limited', 'the 101st like in a day is refused');
reset role;

-- Churn: the same app liked 3 times in a day, then no more.
set local role authenticated;
select pg_temp.as_user('likes-churn');
select lives_ok($$
  select pg_temp.like_n('likes-churn', 1);
  delete from public.likes where user_id = md5('likes-churn')::uuid;
  select pg_temp.like_n('likes-churn', 1);
  delete from public.likes where user_id = md5('likes-churn')::uuid;
  select pg_temp.like_n('likes-churn', 1);
  delete from public.likes where user_id = md5('likes-churn')::uuid;
$$, 'like and unlike the same app three times');
select throws_ok($$ select pg_temp.like_n('likes-churn', 1) $$, 'P0001', 'like_churn', 'a fourth like of the same app in a day is refused');
select lives_ok($$ select pg_temp.like_n('likes-churn', 2) $$, 'another app is still fine');
reset role;

-- A new account: 10 different apps in total, unliking doesn't free a place.
update private.like_events set at = at - interval '2 minutes';  -- keep the per-minute limit out of the way
set local role authenticated;
select pg_temp.as_user('likes-new');
select lives_ok($$ select pg_temp.like_n('likes-new', n) from generate_series(1, 9) n $$, 'a new account likes 9 apps');
select lives_ok($$ delete from public.likes where user_id = md5('likes-new')::uuid and app_id = (select id from apps12 where n = 1) $$, 'and unlikes one');
reset role;
update private.like_events set at = at - interval '2 minutes';
set local role authenticated;
select pg_temp.as_user('likes-new');
select lives_ok($$ select pg_temp.like_n('likes-new', 10) $$, 'its 10th app is fine');
select throws_ok($$ select pg_temp.like_n('likes-new', 11) $$, 'P0001', 'like_new_account_limit', 'an 11th app is refused while the account is new');
select lives_ok($$ select pg_temp.like_n('likes-new', 1) $$, 'liking an app it liked before is not a new app');
reset role;

-- A day old: the cap no longer applies.
update public.users set created_at = now() - interval '25 hours' where id = md5('likes-new')::uuid;
set local role authenticated;
select pg_temp.as_user('likes-new');
select lives_ok($$ select pg_temp.like_n('likes-new', 11) $$, 'after a day the cap is gone');
reset role;

-- Seeds and the service role (no signed-in user) are not limited or logged.
select set_config('request.jwt.claims', '', true);
select lives_ok($$ insert into public.likes (user_id, app_id) select md5('likes-churn')::uuid, id from apps12 where n between 3 and 12 $$,
  'inserts without a signed-in user are not limited (10 at once, an old account at its daily limit is not counted)');

select * from finish();
rollback;
