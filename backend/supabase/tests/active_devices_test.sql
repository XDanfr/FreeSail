-- Daily active devices (roadmap PR 12): what is stored, who can read it,
-- and the 90-day roll-up.
begin;
create extension if not exists pgtap with schema extensions;
select plan(14);

-- Only the day and the random id are stored.
select columns_are('private', 'active_devices', array['day', 'device_id'], 'only the day and the random id are stored (no account, IP or hardware id)');
select columns_are('private', 'active_device_totals', array['day', 'devices'], 'totals: day and count only');

-- Anyone can mark a device active; repeats on the same day count once.
set local role anon;
select set_config('request.jwt.claims', '{"role":"anon"}', true);
select lives_ok($$ select public.mark_active('00000000-0000-4000-8000-00000000a001') $$, 'a TV that is not signed in can mark itself active');
select lives_ok($$ select public.mark_active('00000000-0000-4000-8000-00000000a001') $$, 'and again the same day');
select throws_ok($$ select * from private.active_devices $$, '42501', null, 'anon cannot read the rows');
select throws_ok($$ select * from private.active_device_totals $$, '42501', null, 'anon cannot read the totals');
reset role;

insert into auth.users (id) values (md5('active-user')::uuid);
set local role authenticated;
select set_config('request.jwt.claims', json_build_object('role', 'authenticated', 'sub', md5('active-user')::uuid)::text, true);
select lives_ok($$ select public.mark_active('00000000-0000-4000-8000-00000000a002') $$, 'a signed-in TV can mark itself active');
select throws_ok($$ select * from private.active_devices $$, '42501', null, 'a signed-in user cannot read the rows');
select throws_ok($$ select private.roll_up_active_devices() $$, '42501', null, 'nor run the roll-up');
reset role;

select is((select count(*)::int from private.active_devices where day = (now() at time zone 'utc')::date), 2,
  'two devices today, each once');

-- Roll-up: totals for days that are over; rows past 90 days removed; today untouched.
insert into private.active_devices (day, device_id)
  select (now() at time zone 'utc')::date - 1, gen_random_uuid() from generate_series(1, 3)
  union all
  select (now() at time zone 'utc')::date - 91, gen_random_uuid() from generate_series(1, 5);
select private.roll_up_active_devices();
select is((select devices from private.active_device_totals where day = (now() at time zone 'utc')::date - 1), 3, 'yesterday: 3 devices');
select is((select devices from private.active_device_totals where day = (now() at time zone 'utc')::date - 91), 5, 'an old day keeps its total');
select is((select count(*)::int from private.active_devices where day < (now() at time zone 'utc')::date - 90), 0, 'rows older than 90 days are gone');
select is((select count(*)::int from private.active_device_totals where day = (now() at time zone 'utc')::date), 0, 'today is not totalled until it is over');

select * from finish();
rollback;
