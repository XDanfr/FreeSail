-- Reverses 20261217003000_tracker_publish.sql (roadmap PR 7). Run by hand
-- only, in a transaction. Versions and posts the tracker created stay (they
-- are ordinary versions now; withdraw them first if needed, see
-- docs/runbooks/rollback.md); the queue, logs and settings are dropped, and
-- record_source_check and claim_scan go back to their previous definitions.
begin;

select cron.unschedule('freesail-tracker-inspect');
select cron.unschedule('freesail-tracker-publish');

-- From 20261217002000_app_sources.sql.
create or replace function public.record_source_check(
  p_source_id uuid, p_seen text, p_etag text, p_not_modified boolean, p_hold text, p_detail jsonb, p_error text)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
  s       public.app_sources;
  outcome text;
  v_would text;
begin
  select * into s from public.app_sources where id = p_source_id for update;
  if not found then
    raise exception using errcode = 'P0002', message = 'source_not_found';
  end if;

  if p_error is not null then
    outcome := 'error';
  elsif coalesce(p_not_modified, false) then
    outcome := 'unchanged';
  elsif p_seen is null then
    outcome := 'unknown';
  elsif s.last_seen is null then
    outcome := 'baseline';
  elsif p_seen = s.last_seen then
    outcome := 'unchanged';
  else
    outcome := 'changed';
  end if;
  v_would := case
    when outcome = 'changed' and p_hold is not null then 'hold'
    when outcome in ('changed', 'unknown') then 'inspect'
  end;

  insert into private.source_checks (source_id, outcome, seen, would, detail, error)
  values (s.id, outcome, left(p_seen, 500), v_would,
    coalesce(p_detail, '{}'::jsonb) || case when p_hold is null then '{}'::jsonb else jsonb_build_object('hold', p_hold) end,
    left(p_error, 300));

  if outcome = 'error' then
    update public.app_sources
    set last_checked_at = now(), last_error = left(p_error, 300), consecutive_failures = s.consecutive_failures + 1,
        next_check_at = now() + least(s.check_interval * power(2, least(s.consecutive_failures, 6)), interval '1 day')
    where id = s.id;
  else
    update public.app_sources
    set last_checked_at = now(), last_error = null, consecutive_failures = 0,
        last_seen = case when outcome in ('baseline', 'changed') then left(p_seen, 500) else s.last_seen end,
        etag = coalesce(left(p_etag, 300), s.etag),
        next_check_at = now() + case when outcome = 'unknown' then greatest(s.check_interval, interval '1 day') else s.check_interval end
    where id = s.id;
  end if;
  return outcome;
end;
$$;

-- From 20261210003000_scan_live_apps.sql.
create or replace function public.claim_scan()
returns table (version_id uuid, file_sha256 text, apk_url text)
language plpgsql
security definer
set search_path = ''
as $$
declare
  next_id uuid;
begin
  -- Tell the reviewer about files that never finished.
  update public.posts p
  set review_reasons = p.review_reasons || 'scan_stuck'::text
  from public.versions v
  where v.id = p.version_id and v.scan_status = 'pending' and v.scan_attempts >= 8
    and p.status = 'review' and not 'scan_stuck' = any(p.review_reasons);

  select v.id into next_id
  from public.versions v
  where private.scan_due(v)
  order by (v.status = 'live'), v.scan_checked_at nulls first, v.created_at
  limit 1
  for update skip locked;
  if next_id is null or not public.take_scan_quota(1) then
    return;
  end if;

  return query
    update public.versions v
    set scan_checked_at = now(), scan_attempts = v.scan_attempts + 1
    where v.id = next_id
    returning v.id, v.file_sha256::text, v.apk_url;
end;
$$;

drop function private.request_tracker_inspections();
drop function private.withdraw_version(uuid, text);
drop function public.publish_tracked_versions();
drop function public.take_scan_quota_for(uuid, integer);
drop function public.record_tracker_inspection(bigint, jsonb, text, boolean);
drop function public.claim_tracker_inspection();
drop function private.alert_tracker(text, text);
drop function private.is_tracker_version(uuid);
drop function private.tracker_user();

drop table private.version_withdrawals;
drop table private.tracker_publishes;
drop table private.tracker_inspections;
drop table private.tracker_settings;

commit;
