-- Scan policy (decision 0003, roadmap PR 4, audit D2).
--
-- What this adds:
-- - versions.scan_hits and versions.scan_report_url: what the last finished
--   VirusTotal result found, and where a person can read the report.
-- - versions.scan_unseen: VirusTotal had never seen the file, so FreeSail sent
--   it. New malware is often 0 hits on its first day, so such files need a
--   second clean result at least 60 minutes after the first one.
-- - private.scan_results: every finished result, so the second check can be
--   proven later.
-- - public.scan_policy(version_id): the scan part of any publishing decision.
-- - public.take_tracker_scan_quota(n): keeps the last 100 of the daily 400
--   VirusTotal requests for user posts.
-- - A push alert when a file is flagged while another version of its app is live.
--
-- Nothing here publishes anything. User posts still go to a person (approve_post).
-- Reverse script: backend/supabase/reverse/20261217001000_scan_policy.down.sql

alter table public.versions
  add column scan_hits int check (scan_hits >= 0),
  add column scan_report_url text,
  add column scan_unseen boolean not null default false,
  -- Only ever VirusTotal's own page for this exact file.
  add constraint versions_scan_report_url_check
    check (scan_report_url is null or scan_report_url = 'https://www.virustotal.com/gui/file/' || file_sha256);

-- Every finished result, oldest first. Times come from the database clock only.
create table private.scan_results (
  id          bigint generated always as identity primary key,
  version_id  uuid not null references public.versions (id) on delete cascade,
  status      public.scan_status not null check (status <> 'pending'),
  hits        int not null check (hits >= 0),
  checked_at  timestamptz not null default now()
);
create index scan_results_version_idx on private.scan_results (version_id, checked_at);
alter table private.scan_results enable row level security; -- no policies: definer functions only
revoke all on private.scan_results from public, anon, authenticated;

-- VirusTotal had never seen this file (it answered 404), so FreeSail is sending it.
create function public.note_scan_unseen(p_version_id uuid)
returns void
language sql
security definer
set search_path = ''
as $$
  update public.versions set scan_unseen = true where id = p_version_id and not scan_unseen;
$$;

-- Has an unseen file had two clean results at least 60 minutes apart, with
-- nothing else since? Only results since the last non-clean one count, and a
-- time in the future is never trusted.
create function private.scan_confirmed(p_version_id uuid)
returns boolean
language sql
stable
set search_path = ''
as $$
  with since as (
    select r.status, r.checked_at
    from private.scan_results r
    where r.version_id = p_version_id and r.checked_at <= now()
      and r.checked_at > coalesce((
        select max(x.checked_at) from private.scan_results x
        where x.version_id = p_version_id and x.status <> 'clean' and x.checked_at <= now()
      ), '-infinity')
  )
  select count(*) >= 2 and max(checked_at) - min(checked_at) >= interval '60 minutes'
  from since where status = 'clean';
$$;

-- The scan part of a publishing decision (decision 0003):
--   'wait'              no finished result yet
--   'reject'            flagged: never published
--   'review'            unknown (a few engines object): a person decides, with the report
--   'wait_second_check' unseen file, not yet two clean results 60+ minutes apart
--   'publish'           clean (and, for an unseen file, confirmed)
-- Package, signer, version code, source and the tracker switch are checked
-- by the tracker itself (roadmap PR 7), which must call this first.
create function public.scan_policy(p_version_id uuid)
returns text
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v public.versions;
begin
  select * into v from public.versions where id = p_version_id;
  if not found then
    raise exception using errcode = 'P0002', message = 'version_not_found';
  end if;
  return case v.scan_status
    when 'pending' then 'wait'
    when 'flagged' then 'reject'
    when 'unknown' then 'review'
    else case when not v.scan_unseen or private.scan_confirmed(v.id) then 'publish' else 'wait_second_check' end
  end;
end;
$$;

-- Ready for another lookup? Pending files, live ones included: as before
-- (20261210003000_scan_live_apps: 10, 20, 40... minutes, 8 tries). Unseen clean
-- submissions awaiting their second check: 60 minutes after the first clean
-- result, then every 30 minutes, at most 3 more lookups.
create or replace function private.scan_due(v public.versions)
returns boolean
language sql
stable
set search_path = ''
as $$
  select
    (v.scan_status = 'pending' and v.status in ('draft', 'review', 'live') and v.scan_attempts < 8
      and (v.scan_checked_at is null
        or v.scan_checked_at < now() - interval '10 minutes' * power(2, greatest(v.scan_attempts - 1, 0))))
    or (v.scan_status = 'clean' and v.scan_unseen and v.status in ('draft', 'review')
      and v.scan_checked_at < now() - interval '30 minutes'
      and not private.scan_confirmed(v.id)
      and (select count(*) < 4 and min(r.checked_at) <= now() - interval '60 minutes'
           from private.scan_results r
           where r.version_id = v.id and r.status = 'clean' and r.checked_at <= now()));
$$;

-- Tell staff when a file is flagged while another version of its app is live:
-- that version may need withdrawing. Best effort, like the review alert.
create function private.alert_flagged_live(p_version_id uuid, p_hits int)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  topic text;
  app   record;
begin
  select a.name, a.package_name, v.version_code into app
  from public.versions v join public.apps a on a.id = v.app_id
  where v.id = p_version_id
    and exists (select 1 from public.versions o where o.app_id = v.app_id and o.id <> v.id and o.status = 'live');
  if not found then
    return;
  end if;
  select decrypted_secret into topic from vault.decrypted_secrets where name = 'freesail_ntfy_topic';
  if topic is null then
    return;
  end if;
  perform net.http_post(
    url := 'https://ntfy.sh',
    headers := jsonb_build_object('content-type', 'application/json'),
    body := jsonb_build_object(
      'topic', topic,
      'title', 'FreeSail: malware flagged on a live app',
      'message', format('%s (%s) version %s: %s engines. Another version is live; check it.',
        app.name, app.package_name, app.version_code, p_hits),
      'priority', 5,
      'tags', jsonb_build_array('warning')
    ),
    timeout_milliseconds := 10000
  );
exception when others then
  raise warning 'flagged alert not sent: %', sqlerrm;
end;
$$;

-- Save a finished result (same as before), plus: keep it in scan_results,
-- store the hits and the report address, and alert on a flagged live app.
create or replace function public.record_scan(p_version_id uuid, p_status public.scan_status, p_hits int)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  if p_status = 'pending' then
    return;
  end if;
  if p_hits is null or p_hits < 0 then
    raise exception using errcode = '22023', message = 'invalid_scan_hits';
  end if;
  update public.versions
  set scan_status = p_status, scan_checked_at = now(), scan_hits = p_hits,
      scan_report_url = 'https://www.virustotal.com/gui/file/' || file_sha256
  where id = p_version_id;
  if not found then
    return;
  end if;
  insert into private.scan_results (version_id, status, hits) values (p_version_id, p_status, p_hits);
  update public.posts
  set review_reasons = array_remove(array_remove(review_reasons, 'malware_scan_pending'), 'scan_stuck')
    || case p_status
         when 'flagged' then array['malware_flagged:' || p_hits]
         when 'unknown' then array['scanner_hits:' || p_hits]
         else '{}'::text[]
       end
  where version_id = p_version_id and status in ('draft', 'review');
  if p_status = 'flagged' then
    perform private.alert_flagged_live(p_version_id, p_hits);
  end if;
end;
$$;

-- VirusTotal requests for the source tracker (roadmap PR 6-7). Same daily
-- counter as take_scan_quota, but stops at 300, so the last 100 of the 400
-- are always left for user posts. Every tracker request must come through here.
create function public.take_tracker_scan_quota(p_n int)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  today date := (now() at time zone 'utc')::date;
begin
  if p_n is null or p_n < 1 then
    return false;
  end if;
  insert into private.scan_usage (day) values (today) on conflict do nothing;
  update private.scan_usage set used = used + p_n where day = today and used + p_n <= 400 - 100;
  return found;
end;
$$;

revoke execute on function public.note_scan_unseen(uuid) from public, anon, authenticated;
revoke execute on function public.scan_policy(uuid) from public, anon, authenticated;
revoke execute on function public.take_tracker_scan_quota(int) from public, anon, authenticated;
revoke execute on function private.scan_confirmed(uuid) from public, anon, authenticated;
revoke execute on function private.alert_flagged_live(uuid, int) from public, anon, authenticated;
grant execute on function public.note_scan_unseen(uuid) to service_role;
grant execute on function public.scan_policy(uuid) to service_role;
grant execute on function public.take_tracker_scan_quota(int) to service_role;
