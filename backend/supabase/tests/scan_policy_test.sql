-- Scan policy (decision 0003): results log, second check, report address,
-- flagged alert, tracker quota reserve, and who may call what.
begin;
create extension if not exists pgtap with schema extensions;
select plan(49);
select set_config('request.jwt.claims', '{"role":"service_role"}', true);

create temp table t (k text primary key, v jsonb);
-- A posted (in review) version with its own file and its own poster (posting
-- is rate-limited per account); look it up with vid().
create function pg_temp.uid(key text) returns uuid language sql as $$ select md5('scan-policy-' || key)::uuid $$;
create function pg_temp.add(key text, pkg text, n text) returns void language sql as $$
  insert into auth.users (id) values (pg_temp.uid(key));
  insert into t select key, public.create_draft(pg_temp.uid(key), jsonb_build_object(
    'package_name', pkg, 'cert_sha256', repeat(n, 32), 'file_sha256', repeat(n, 32), 'file_size', 1000,
    'version_code', 1, 'version_name', '1', 'min_sdk', 23, 'apk_url', 'https://example.org/' || n || '.apk',
    'apk_label', pkg, 'permissions', '[]'::jsonb, 'scan_status', 'pending', 'name', key || ' Test Application',
    'description', 'x', 'tags', '[]'::jsonb, 'developer_name', 'Dev', 'preview_urls', '[]'::jsonb,
    'is_adult', false, 'source_type', 'apk_url', 'source_url', 'https://example.org', 'review_reasons', '[]'::jsonb));
  select public.confirm_post((select (v ->> 'post_id')::uuid from t where k = key), pg_temp.uid(key));
$$;
create function pg_temp.vid(key text) returns uuid language sql as $$
  select version_id from public.posts where id = (select (v ->> 'post_id')::uuid from t where k = key) $$;
create function pg_temp.policy(key text) returns text language sql as $$ select public.scan_policy(pg_temp.vid(key)) $$;
-- A finished result at a chosen time (minutes from now; negative = past), and the version's status to match.
create function pg_temp.result(key text, s public.scan_status, mins int) returns void language sql as $$
  insert into private.scan_results (version_id, status, hits, checked_at)
  values (pg_temp.vid(key), s, case s when 'clean' then 0 else 2 end, now() + mins * interval '1 minute');
  update public.versions set scan_status = s, scan_checked_at = now() + least(mins, 0) * interval '1 minute'
  where id = pg_temp.vid(key);
$$;
create function pg_temp.unseen(key text) returns void language sql as $$ select public.note_scan_unseen(pg_temp.vid(key)) $$;
create function pg_temp.claims(n int) returns int language plpgsql as $$
declare c int := 0; begin
  for i in 1..n loop c := c + (select count(*) from public.claim_scan()); end loop; return c; end $$;

select pg_temp.add('known', 'org.policy.known', 'a1');
select pg_temp.add('iffy', 'org.policy.iffy', 'a2');
select pg_temp.add('bad', 'org.policy.bad', 'a3');
select pg_temp.add('new1', 'org.policy.new1', 'a4');
select pg_temp.add('new2', 'org.policy.new2', 'a5');
select pg_temp.add('new3', 'org.policy.new3', 'a6');
select pg_temp.add('new4', 'org.policy.new4', 'a7');
select pg_temp.add('new5', 'org.policy.new5', 'a8');
select pg_temp.add('new6', 'org.policy.new6', 'a9');
select pg_temp.add('new7', 'org.policy.new7', 'b1');
select pg_temp.add('due', 'org.policy.due', 'b2');

-- Results and what they store.
select is(pg_temp.policy('known'), 'wait', 'no finished result yet: wait');
select public.record_scan(pg_temp.vid('known'), 'pending', 0);
select is((select count(*)::int from private.scan_results where version_id = pg_temp.vid('known')), 0,
  'a pending answer is not a result and is not logged');
select public.record_scan(pg_temp.vid('known'), 'clean', 0);
select is((select scan_hits from public.versions where id = pg_temp.vid('known')), 0, 'hits are stored');
select is((select scan_report_url from public.versions where id = pg_temp.vid('known')),
  'https://www.virustotal.com/gui/file/' || repeat('a1', 32), 'the report address is VirusTotal''s page for the file');
select is((select count(*)::int from private.scan_results where version_id = pg_temp.vid('known')), 1, 'the result is logged');
select is(pg_temp.policy('known'), 'publish', 'a file VirusTotal already knew: one clean result is enough');

select public.record_scan(pg_temp.vid('iffy'), 'unknown', 2);
select is(pg_temp.policy('iffy'), 'review', 'unknown (a few engines object): a person reviews it');
select is((select scan_report_url from public.versions where id = pg_temp.vid('iffy')),
  'https://www.virustotal.com/gui/file/' || repeat('a2', 32), 'and the report address is kept for them');
select ok((select 'scanner_hits:2' = any(review_reasons) from public.posts where version_id = pg_temp.vid('iffy')),
  'the reviewer sees the hit count');

select public.record_scan(pg_temp.vid('bad'), 'flagged', 9);
select is(pg_temp.policy('bad'), 'reject', 'flagged: rejected');
select throws_ok(format('select public.approve_post(%L)', (select id from public.posts where version_id = pg_temp.vid('bad'))),
  'P0001', 'malware_flagged', 'and a person cannot approve it either');

select throws_ok(format('select public.record_scan(%L, %L, -1)', pg_temp.vid('known'), 'clean'),
  '22023', 'invalid_scan_hits', 'negative hit counts are refused');
select throws_ok(format('select public.record_scan(%L, %L, null)', pg_temp.vid('known'), 'clean'),
  '22023', 'invalid_scan_hits', 'and so is a missing one');
select lives_ok($$ select public.record_scan('00000000-0000-0000-0000-00000000dead', 'clean', 0) $$,
  'a result for a version that no longer exists is ignored');
select is((select count(*)::int from private.scan_results where version_id = '00000000-0000-0000-0000-00000000dead'), 0,
  'and not logged');
select throws_ok($$ select public.scan_policy('00000000-0000-0000-0000-00000000dead') $$,
  'P0002', 'version_not_found', 'the policy of an unknown version is an error, not a verdict');
select throws_ok(format('update public.versions set scan_report_url = %L where id = %L', 'https://evil.example/x', pg_temp.vid('known')),
  '23514', null, 'the report address can only be VirusTotal''s page for that exact file');

-- Files VirusTotal had never seen: two clean results at least 60 minutes apart.
select pg_temp.unseen('new1');
select ok((select scan_unseen from public.versions where id = pg_temp.vid('new1')), 'a file VirusTotal had never seen is marked');
select public.record_scan(pg_temp.vid('new1'), 'clean', 0);
select is(pg_temp.policy('new1'), 'wait_second_check', 'unseen, one clean result: waits for the second check');

select pg_temp.unseen('new2');
select pg_temp.result('new2', 'clean', -100);
select pg_temp.result('new2', 'clean', -41);
select is(pg_temp.policy('new2'), 'wait_second_check', 'two clean results 59 minutes apart: still waiting');
select pg_temp.result('new2', 'clean', -40);
select is(pg_temp.policy('new2'), 'publish', 'two clean results 60 minutes apart: publish');

select pg_temp.unseen('new3');
select pg_temp.result('new3', 'clean', -90);
select pg_temp.result('new3', 'clean', -90);
select is(pg_temp.policy('new3'), 'wait_second_check', 'duplicate results at the same time count as one check');

select pg_temp.unseen('new4');
select pg_temp.result('new4', 'clean', -90);
select pg_temp.result('new4', 'clean', 120);
select is(pg_temp.policy('new4'), 'wait_second_check', 'a result dated in the future is never trusted');

select pg_temp.unseen('new5');
select pg_temp.result('new5', 'clean', -10);
select pg_temp.result('new5', 'clean', -80);
select is(pg_temp.policy('new5'), 'publish', 'results logged out of order are ordered by time');

select pg_temp.unseen('new6');
select pg_temp.result('new6', 'clean', -300);
select pg_temp.result('new6', 'clean', -200);
select pg_temp.result('new6', 'unknown', -150);
select pg_temp.result('new6', 'clean', -100);
select is(pg_temp.policy('new6'), 'wait_second_check', 'clean results before a non-clean one no longer count');
select pg_temp.result('new6', 'clean', -30);
select is(pg_temp.policy('new6'), 'publish', 'two clean results after it, 70 minutes apart: publish');

select pg_temp.unseen('new7');
select pg_temp.result('new7', 'clean', -20);
select pg_temp.result('new7', 'unknown', -400); -- logged late, but older than both clean results
select pg_temp.result('new7', 'clean', -100);
select is(pg_temp.policy('new7'), 'publish', 'an old non-clean result logged late does not erase newer clean ones');
select pg_temp.result('new7', 'flagged', -5);
select is(pg_temp.policy('new7'), 'reject', 'the latest status always wins: flagged is rejected');

-- The second check is scheduled by claim_scan, within the daily cap.
update public.versions set scan_status = 'unknown'
where scan_status = 'pending' and id not in (select pg_temp.vid(k) from t);
update public.versions set scan_status = 'unknown', scan_attempts = 8
where id in (select pg_temp.vid(k) from t) and id <> pg_temp.vid('due');
delete from private.scan_usage;
select pg_temp.unseen('due');
select pg_temp.result('due', 'clean', -59);
update public.versions set scan_checked_at = now() - interval '59 minutes' where id = pg_temp.vid('due');
select is(pg_temp.claims(3), 0, 'no second lookup within 60 minutes of the first clean result');
delete from private.scan_results where version_id = pg_temp.vid('due');
select pg_temp.result('due', 'clean', -61);
select is(pg_temp.claims(3), 1, 'after 60 minutes the second lookup is claimed, once');
select is((select used from private.scan_usage), 1, 'and counts toward the daily cap');
update public.versions set scan_checked_at = now() - interval '31 minutes' where id = pg_temp.vid('due');
select pg_temp.result('due', 'clean', -31);
select pg_temp.result('due', 'clean', -30);
select pg_temp.result('due', 'clean', -29);
update public.versions set scan_checked_at = now() - interval '31 minutes' where id = pg_temp.vid('due');
select is(pg_temp.claims(3), 0, 'at most 3 extra lookups: then it waits for a person');
delete from private.scan_results where version_id = pg_temp.vid('due');
select pg_temp.result('due', 'clean', -200);
select pg_temp.result('due', 'clean', -100);
update public.versions set scan_checked_at = now() - interval '100 minutes' where id = pg_temp.vid('due');
select is(pg_temp.claims(3), 0, 'a confirmed file is not looked up again');
update public.versions set scan_unseen = false where id = pg_temp.vid('due');
delete from private.scan_results where version_id = pg_temp.vid('due');
select pg_temp.result('due', 'clean', -100);
select is(pg_temp.claims(3), 0, 'a file VirusTotal already knew gets no second lookup');

-- Flagged while another version of the app is live: alert staff.
delete from vault.secrets where name = 'freesail_ntfy_topic';
select vault.create_secret('freesail-test-topic', 'freesail_ntfy_topic');
create function pg_temp.alerts() returns int language sql as
  $$ select count(*)::int from net.http_request_queue where url like 'https://ntfy.sh%' and convert_from(body, 'utf8') like '%malware flagged on a live app%' $$;
update public.versions set status = 'live' where id = pg_temp.vid('known');
insert into public.versions (app_id, version_code, apk_url, file_sha256, cert_sha256, status)
select app_id, 2, 'https://example.org/c1.apk', repeat('c1', 32), cert_sha256, 'review' from public.versions where id = pg_temp.vid('known');
create function pg_temp.v2() returns uuid language sql as $$ select id from public.versions where file_sha256 = repeat('c1', 32) $$;
select public.record_scan(pg_temp.v2(), 'flagged', 5);
select is(pg_temp.alerts(), 1, 'flagged while another version is live: staff are alerted');
select ok((select convert_from(body, 'utf8') like '%org.policy.known%' from net.http_request_queue
  where url like 'https://ntfy.sh%' order by id desc limit 1), 'the alert names the app');
select public.record_scan(pg_temp.vid('iffy'), 'flagged', 5);
select is(pg_temp.alerts(), 1, 'flagged with no live version: no alert (the reviewer sees it in the post)');

-- The tracker's share of the daily cap leaves 100 for user posts.
delete from private.scan_usage;
select ok(public.take_tracker_scan_quota(1), 'the tracker can use the cap');
update private.scan_usage set used = 299;
select ok(not public.take_tracker_scan_quota(2), 'but not past 300');
select ok(public.take_tracker_scan_quota(1), 'up to exactly 300');
select ok(not public.take_tracker_scan_quota(1), 'and nothing at 300');
select ok(public.take_scan_quota(100), 'user posts still have the last 100');
select ok(not public.take_scan_quota(1), 'and the overall cap of 400 holds');
select ok(not public.take_tracker_scan_quota(0) and not public.take_tracker_scan_quota(null), 'zero or missing counts are refused');

-- Nobody but the service role can call any of it.
select set_config('test.vid', pg_temp.vid('known')::text, true);
select set_config('test.claims', json_build_object('role', 'authenticated', 'sub', pg_temp.uid('known'))::text, true);
set local role authenticated;
select set_config('request.jwt.claims', current_setting('test.claims'), true);
select throws_ok(format('select public.scan_policy(%L)', current_setting('test.vid')), '42501', null, 'signed-in users cannot ask the policy');
select throws_ok(format('select public.note_scan_unseen(%L)', current_setting('test.vid')), '42501', null, 'or mark files');
select throws_ok('select public.take_tracker_scan_quota(1)', '42501', null, 'or take tracker quota');
select throws_ok('select * from private.scan_results', '42501', null, 'or read scan results');
reset role;
set local role anon;
select set_config('request.jwt.claims', '{"role":"anon"}', true);
select throws_ok(format('select public.record_scan(%L, %L, 0)', current_setting('test.vid'), 'clean'), '42501', null, 'anonymous callers cannot record results');
reset role;

select * from finish();
rollback;
