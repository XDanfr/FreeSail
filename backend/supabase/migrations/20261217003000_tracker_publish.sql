-- Source tracker, inspect and publish (roadmap PR 7, decision 0005). Builds
-- on the detect stage (0004) and the scan policy (0003).
--
-- A change the detect stage found, with a file link, is queued; the ingest
-- Edge Function inspects one at a time through the worker (POST
-- /ingest/track/inspect) and record_tracker_inspection checks it. What then
-- happens depends on two owner-only settings (private.tracker_settings):
--
--   no tracker account (default)  -> logged only ("would_create"): the dry run
--   account set, autopublish off  -> a version and an update post from the
--                                    tracker account, in the review queue
--   account set, autopublish on   -> the same, and publish_tracked_versions
--                                    publishes a clean, eligible one by itself
--                                    (at most one per app per 24 hours)
--
-- New versions are scanned by the existing scan job; tracker versions take
-- the tracker's quota (take_tracker_scan_quota), so user posts keep their
-- reserve. private.withdraw_version is the rollback (docs/runbooks/rollback.md).

-- ---------------------------------------------------------------- settings
create table private.tracker_settings (
  id              boolean primary key default true check (id),
  autopublish     boolean not null default false,
  tracker_user_id uuid references public.users (id) on delete set null,
  updated_at      timestamptz not null default now()
);
insert into private.tracker_settings default values;
alter table private.tracker_settings enable row level security; -- no policies: owner SQL only
revoke all on private.tracker_settings from public, anon, authenticated;

create function private.tracker_user()
returns uuid
language sql
stable
security definer
set search_path = ''
as $$ select tracker_user_id from private.tracker_settings $$;

-- Was this version posted by the tracker account?
create function private.is_tracker_version(p_version_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1 from public.posts p
    where p.version_id = p_version_id and p.user_id = private.tracker_user());
$$;

-- Alerts to the moderators' ntfy topic (as the review queue does). Never
-- blocks the caller.
create function private.alert_tracker(p_title text, p_message text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  topic text;
begin
  select decrypted_secret into topic from vault.decrypted_secrets where name = 'freesail_ntfy_topic';
  if topic is null then
    return;
  end if;
  perform net.http_post(
    url := 'https://ntfy.sh',
    headers := jsonb_build_object('content-type', 'application/json'),
    body := jsonb_build_object('topic', topic, 'title', p_title, 'message', p_message,
      'tags', jsonb_build_array('warning')),
    timeout_milliseconds := 10000);
exception when others then
  raise warning 'tracker alert not sent: %', sqlerrm;
end;
$$;

-- ---------------------------------------------------------------- inspection queue
create table private.tracker_inspections (
  id              bigint generated always as identity primary key,
  source_id       uuid not null references public.app_sources (id) on delete cascade,
  apk_url         text not null check (apk_url ~ '^https://' and char_length(apk_url) <= 2048),
  expected        jsonb not null default '{}'::jsonb,   -- what the detect stage saw (tag, asset, version code)
  hold            text,                                 -- the detect stage's hold reason, if any
  status          text not null default 'queued' check (status in ('queued', 'done', 'failed')),
  attempts        integer not null default 0 check (attempts >= 0),
  next_attempt_at timestamptz not null default now(),
  created_at      timestamptz not null default now(),
  finished_at     timestamptz,
  -- created | would_create | known_file | not_newer | wrong_package |
  -- wrong_signer | refused | failed
  decision        text,
  reasons         text[] not null default '{}',
  facts           jsonb,
  version_id      uuid references public.versions (id) on delete set null,
  error           text check (char_length(error) <= 300)
);
create unique index tracker_inspections_one_open on private.tracker_inspections (source_id) where status = 'queued';
create index tracker_inspections_due_idx on private.tracker_inspections (next_attempt_at) where status = 'queued';
alter table private.tracker_inspections enable row level security; -- no policies: definer functions only
revoke all on private.tracker_inspections from public, anon, authenticated;

create table private.tracker_publishes (
  id           bigint generated always as identity primary key,
  app_id       uuid not null references public.apps (id) on delete cascade,
  version_id   uuid not null references public.versions (id) on delete cascade,
  published_at timestamptz not null default now()
);
create index tracker_publishes_app_idx on private.tracker_publishes (app_id, published_at);
alter table private.tracker_publishes enable row level security;
revoke all on private.tracker_publishes from public, anon, authenticated;

create table private.version_withdrawals (
  id           bigint generated always as identity primary key,
  version_id   uuid not null references public.versions (id) on delete cascade,
  reason       text not null check (char_length(reason) between 1 and 300),
  withdrawn_at timestamptz not null default now()
);
alter table private.version_withdrawals enable row level security;
revoke all on private.version_withdrawals from public, anon, authenticated;

-- ---------------------------------------------------------------- detect stage, now queueing
-- As in 20261217002000_app_sources.sql, plus: a change (or an unknown
-- latest-only link) with a file to fetch is queued for inspection. One open
-- inspection per source: a newer change replaces a queued one.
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
  v_url   text;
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

  -- Queue the file. A lower F-Droid version is never fetched.
  v_url := coalesce(p_detail ->> 'apk_url', case when s.kind = 'url_rolling' then s.locator end);
  if v_would is not null and coalesce(p_hold, '') <> 'lower_version'
     and v_url ~ '^https://' and char_length(v_url) <= 2048 then
    insert into private.tracker_inspections (source_id, apk_url, expected, hold)
    values (s.id, v_url, coalesce(p_detail, '{}'::jsonb), p_hold)
    on conflict (source_id) where status = 'queued'
    do update set apk_url = excluded.apk_url, expected = excluded.expected, hold = excluded.hold,
                  attempts = 0, next_attempt_at = now(), error = null;
  end if;
  return outcome;
end;
$$;

-- The next due inspection (one), for a live app with an enabled source.
-- Leased with a growing delay; after 5 attempts it is given up.
create function public.claim_tracker_inspection()
returns table (inspection_id bigint, app_id uuid, apk_url text)
language plpgsql
security definer
set search_path = ''
as $$
declare
  next_id bigint;
begin
  update private.tracker_inspections
  set status = 'failed', decision = 'failed', finished_at = now()
  where status = 'queued' and attempts >= 5;

  select i.id into next_id
  from private.tracker_inspections i
  join public.app_sources s on s.id = i.source_id
  join public.apps a on a.id = s.app_id
  where i.status = 'queued' and i.next_attempt_at <= now() and s.enabled and a.status = 'live'
  order by i.next_attempt_at
  limit 1
  for update of i skip locked;
  if next_id is null then
    return;
  end if;

  return query
    update private.tracker_inspections i
    set attempts = i.attempts + 1,
        next_attempt_at = now() + interval '30 minutes' * power(2, i.attempts)
    from public.app_sources s
    where i.id = next_id and s.id = i.source_id
    returning i.id, s.app_id, i.apk_url;
end;
$$;

-- What the worker found, checked against the listing. Returns the decision.
--   p_error + not p_final -> retry later (timeouts, busy worker)
--   p_error + p_final     -> refused (the worker refused the file: not an APK,
--                            bad or several signers); moderators are alerted
--   p_facts               -> known_file / wrong_package / wrong_signer /
--                            not_newer / would_create (no tracker account) /
--                            created (version + update post in review)
create function public.record_tracker_inspection(p_inspection_id bigint, p_facts jsonb, p_error text, p_final boolean)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
  i        private.tracker_inspections;
  s        public.app_sources;
  a        public.apps;
  v_code   bigint;
  v_sha    text;
  max_code bigint;
  v_decision text;
  v_reasons  text[] := '{}';
  tracker  uuid := private.tracker_user();
  v_ver    uuid;
  v_facts  jsonb;
begin
  select * into i from private.tracker_inspections where id = p_inspection_id and status = 'queued' for update;
  if not found then
    raise exception using errcode = 'P0002', message = 'inspection_not_found';
  end if;
  select * into s from public.app_sources where id = i.source_id;
  select * into a from public.apps where id = s.app_id;

  if p_error is not null then
    if not coalesce(p_final, false) then
      update private.tracker_inspections set error = left(p_error, 300) where id = i.id;
      return 'retry';
    end if;
    update private.tracker_inspections
    set status = 'done', decision = 'refused', error = left(p_error, 300), finished_at = now()
    where id = i.id;
    perform private.alert_tracker('FreeSail tracker: file refused',
      format('%s (%s): %s', a.name, a.package_name, left(p_error, 200)));
    return 'refused';
  end if;

  -- Only the facts a version needs are kept (no images).
  v_facts := jsonb_strip_nulls(jsonb_build_object(
    'package_name', p_facts ->> 'package_name', 'version_code', p_facts -> 'version_code',
    'version_name', p_facts ->> 'version_name', 'min_sdk', p_facts -> 'min_sdk',
    'cert_sha256', p_facts ->> 'cert_sha256', 'file_sha256', p_facts ->> 'file_sha256',
    'file_size', p_facts -> 'file_size', 'label', p_facts ->> 'label', 'permissions', p_facts -> 'permissions'));
  v_sha := v_facts ->> 'file_sha256';
  v_code := case when v_facts ->> 'version_code' ~ '^[0-9]{1,18}$' then (v_facts ->> 'version_code')::bigint end;
  if v_sha is null or v_sha !~ '^[0-9a-f]{64}$' or v_code is null or v_code < 1
     or coalesce(v_facts ->> 'cert_sha256', '') !~ '^[0-9a-f]{64}$' then
    update private.tracker_inspections
    set status = 'done', decision = 'refused', error = 'bad_facts', facts = v_facts, finished_at = now()
    where id = i.id;
    return 'refused';
  end if;

  select max(v.version_code) into max_code from public.versions v where v.app_id = a.id and v.status <> 'rejected';

  if exists (select 1 from public.versions v where v.file_sha256 = v_sha) then
    v_decision := 'known_file';
  elsif v_facts ->> 'package_name' is distinct from a.package_name then
    v_decision := 'wrong_package';
  elsif v_facts ->> 'cert_sha256' is distinct from a.cert_sha256 then
    v_decision := 'wrong_signer';
  elsif max_code is not null and v_code <= max_code then
    v_decision := 'not_newer';
  else
    v_reasons := array['tracker_update']
      || case when i.hold is not null then array['tracker_hold:' || i.hold] else '{}'::text[] end;
    if tracker is null then
      v_decision := 'would_create';
    else
      insert into public.versions (
        app_id, version_code, version_name, min_sdk, apk_url, file_sha256, file_size,
        cert_sha256, apk_label, permissions, scan_status, status)
      values (
        a.id, v_code, left(v_facts ->> 'version_name', 100),
        case when v_facts ->> 'min_sdk' ~ '^[0-9]{1,3}$' then (v_facts ->> 'min_sdk')::int end,
        i.apk_url, v_sha,
        case when v_facts ->> 'file_size' ~ '^[0-9]{1,15}$' then (v_facts ->> 'file_size')::bigint end,
        v_facts ->> 'cert_sha256', left(v_facts ->> 'label', 200),
        coalesce(private.json_text_array(v_facts -> 'permissions'), '{}'),
        'pending', 'review')
      returning id into v_ver;
      insert into public.posts (user_id, app_id, version_id, kind, status, review_reasons)
      values (tracker, a.id, v_ver, 'update', 'review', v_reasons || 'malware_scan_pending'::text);
      v_decision := 'created';
    end if;
    -- The tracked file name moves on with the release.
    if s.kind = 'github_release' and i.expected ->> 'asset' is not null then
      update public.app_sources set asset_name = left(i.expected ->> 'asset', 255) where id = s.id;
    end if;
  end if;

  update private.tracker_inspections
  set status = 'done', decision = v_decision, reasons = v_reasons,
      facts = v_facts, version_id = v_ver, error = null, finished_at = now()
  where id = i.id;

  if v_decision in ('wrong_package', 'wrong_signer') then
    perform private.alert_tracker('FreeSail tracker: ' || replace(v_decision, '_', ' '),
      format('%s (%s): %s', a.name, a.package_name, i.apk_url));
  end if;
  return v_decision;
end;
$$;

-- ---------------------------------------------------------------- scan quota by origin
-- Tracker versions take the tracker's share; everything else the shared cap.
create function public.take_scan_quota_for(p_version_id uuid, p_n integer)
returns boolean
language sql
security definer
set search_path = ''
as $$
  select case when private.is_tracker_version(p_version_id)
              then public.take_tracker_scan_quota(p_n)
              else public.take_scan_quota(p_n) end;
$$;

-- As in 20261210003000_scan_live_apps.sql, but quota is taken per version's
-- origin, and a version whose pool is used up no longer blocks the others.
create or replace function public.claim_scan()
returns table (version_id uuid, file_sha256 text, apk_url text)
language plpgsql
security definer
set search_path = ''
as $$
declare
  next_id uuid;
  cand    uuid;
begin
  -- Tell the reviewer about files that never finished.
  update public.posts p
  set review_reasons = p.review_reasons || 'scan_stuck'::text
  from public.versions v
  where v.id = p.version_id and v.scan_status = 'pending' and v.scan_attempts >= 8
    and p.status = 'review' and not 'scan_stuck' = any(p.review_reasons);

  for cand in
    select v.id
    from public.versions v
    where private.scan_due(v)
    order by (v.status = 'live'), v.scan_checked_at nulls first, v.created_at
    limit 20
    for update skip locked
  loop
    if public.take_scan_quota_for(cand, 1) then
      next_id := cand;
      exit;
    end if;
  end loop;
  if next_id is null then
    return;
  end if;

  return query
    update public.versions v
    set scan_checked_at = now(), scan_attempts = v.scan_attempts + 1
    where v.id = next_id
    returning v.id, v.file_sha256::text, v.apk_url;
end;
$$;

-- ---------------------------------------------------------------- automatic publishing
-- With autopublish on, publishes tracker updates that are still in review
-- only because they came from the tracker, when every condition holds:
--   package and the single signer match the listing (checked at inspection,
--   the signer again here), the version code is higher than the live one,
--   scan_policy says publish, the source is enabled, and the app had no
--   automatic publish in the last 24 hours (a newer update waits).
-- Anything else stays in review for a person. Returns how many it published.
create function public.publish_tracked_versions()
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
  cfg     private.tracker_settings;
  c       record;
  n       integer := 0;
begin
  select * into cfg from private.tracker_settings;
  if not cfg.autopublish or cfg.tracker_user_id is null then
    return 0;
  end if;

  for c in
    select distinct on (v.app_id) p.id as post_id, v.id as version_id, v.app_id
    from public.posts p
    join public.versions v on v.id = p.version_id
    join public.apps a on a.id = v.app_id
    where p.user_id = cfg.tracker_user_id and p.kind = 'update' and p.status = 'review' and v.status = 'review'
      and array_remove(p.review_reasons, 'malware_scan_pending') = array['tracker_update']
      and a.status = 'live' and v.cert_sha256 = a.cert_sha256
      and v.version_code > coalesce((select max(x.version_code) from public.versions x
                                     where x.app_id = a.id and x.status = 'live'), 0)
      and exists (select 1 from public.app_sources s where s.app_id = a.id and s.enabled)
      and not exists (select 1 from private.tracker_publishes t
                      where t.app_id = a.id and t.published_at > now() - interval '24 hours')
      and public.scan_policy(v.id) = 'publish'
    order by v.app_id, v.version_code desc
  loop
    update public.posts set status = 'live', reviewed_at = now() where id = c.post_id;
    update public.versions set status = 'live' where id = c.version_id;
    insert into private.tracker_publishes (app_id, version_id) values (c.app_id, c.version_id);
    n := n + 1;
  end loop;
  return n;
end;
$$;

-- ---------------------------------------------------------------- rollback
-- Takes a live version down (docs/runbooks/rollback.md). The app then lists
-- its previous live version again (refresh_latest_version). Devices that
-- installed it keep it: Android doesn't downgrade. Owner SQL only.
create function private.withdraw_version(p_version_id uuid, p_reason text)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  v public.versions;
begin
  if p_reason is null or char_length(trim(p_reason)) = 0 then
    raise exception using errcode = '22023', message = 'reason_required';
  end if;
  select * into v from public.versions where id = p_version_id for update;
  if not found or v.status <> 'live' then
    raise exception using errcode = 'P0002', message = 'live_version_not_found';
  end if;
  update public.versions set status = 'removed' where id = v.id;
  update public.posts set status = 'removed' where version_id = v.id and status = 'live';
  insert into private.version_withdrawals (version_id, reason) values (v.id, left(trim(p_reason), 300));
  return (select latest_version_id from public.apps where id = v.app_id);
end;
$$;

-- ---------------------------------------------------------------- cron
create function private.request_tracker_inspections()
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  base   text;
  anon   text;
  secret text;
begin
  select decrypted_secret into base   from vault.decrypted_secrets where name = 'freesail_url';
  select decrypted_secret into anon   from vault.decrypted_secrets where name = 'freesail_anon_key';
  select decrypted_secret into secret from vault.decrypted_secrets where name = 'freesail_scan_secret';
  if base is null or anon is null or secret is null then
    return;
  end if;
  if not exists (select 1 from private.tracker_inspections where status = 'queued' and next_attempt_at <= now()) then
    return;
  end if;
  perform net.http_post(
    url := base || '/functions/v1/ingest/track/inspect',
    headers := jsonb_build_object('content-type', 'application/json',
      'authorization', 'Bearer ' || anon, 'apikey', anon, 'x-freesail-scan-secret', secret),
    body := '{}'::jsonb,
    timeout_milliseconds := 150000
  );
end;
$$;

revoke execute on function private.tracker_user() from public, anon, authenticated;
revoke execute on function private.is_tracker_version(uuid) from public, anon, authenticated;
revoke execute on function private.alert_tracker(text, text) from public, anon, authenticated;
revoke execute on function private.withdraw_version(uuid, text) from public, anon, authenticated;
revoke execute on function private.request_tracker_inspections() from public, anon, authenticated;
revoke execute on function public.claim_tracker_inspection() from public, anon, authenticated;
revoke execute on function public.record_tracker_inspection(bigint, jsonb, text, boolean) from public, anon, authenticated;
revoke execute on function public.take_scan_quota_for(uuid, integer) from public, anon, authenticated;
revoke execute on function public.publish_tracked_versions() from public, anon, authenticated;
grant execute on function public.claim_tracker_inspection() to service_role;
grant execute on function public.record_tracker_inspection(bigint, jsonb, text, boolean) to service_role;
grant execute on function public.take_scan_quota_for(uuid, integer) to service_role;
grant execute on function public.publish_tracked_versions() to service_role;

select cron.schedule('freesail-tracker-inspect', '*/10 * * * *', $$ select private.request_tracker_inspections() $$);
select cron.schedule('freesail-tracker-publish', '3,13,23,33,43,53 * * * *', $$ select public.publish_tracked_versions() $$);
