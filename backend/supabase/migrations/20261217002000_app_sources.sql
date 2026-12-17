-- Source tracker, detect stage (roadmap PR 6, decision 0004). DRY RUN ONLY:
-- this notices new upstream versions and logs what it would do. Nothing here
-- inspects, downloads, scans, creates or publishes a version; that is PR 7,
-- behind its own switch.
--
-- - public.app_sources: where an app's new versions come from. Moderators can
--   read it; only definer functions write it. Uploaded apps never get a row
--   (a trigger refuses them) and the tracker ignores apps without one.
-- - private.source_checks: one row per check, the dry-run log the owner reviews.
-- - claim_sources / record_source_check: called by the ingest Edge Function
--   (POST /ingest/track), service role only.
-- - report_source_changed(version_id): a signed-in TV asks for a recheck
--   (hash mismatch). One request per source per 10 minutes, whoever sends it.
-- - private.request_tracking + cron every 30 minutes, with the Vault secrets
--   the scan job already uses (no new secret).
-- - Seed rows for live apps: GitHub release links, F-Droid links, and the five
--   latest-only links from the plan. Other versioned links are not tracked yet.

create table public.app_sources (
  id                   uuid primary key default gen_random_uuid(),
  app_id               uuid not null references public.apps (id) on delete cascade,
  kind                 text not null check (kind in ('github_release', 'fdroid', 'url_rolling')),
  -- github_release: owner/repo; fdroid: package name; url_rolling: the https link.
  locator              text not null,
  -- github_release: the asset file name last tracked (new releases look for the same file).
  asset_name           text check (char_length(asset_name) <= 255),
  enabled              boolean not null default true,
  check_interval       interval not null default interval '6 hours' check (check_interval >= interval '15 minutes'),
  next_check_at        timestamptz not null default now(),
  last_checked_at      timestamptz,
  -- What the last good check saw: github_release the release tag, fdroid the
  -- version code, url_rolling the ETag | Last-Modified | Content-Length.
  last_seen            text check (char_length(last_seen) <= 500),
  etag                 text check (char_length(etag) <= 300),  -- GitHub's, for conditional requests
  last_error           text check (char_length(last_error) <= 300),
  consecutive_failures integer not null default 0 check (consecutive_failures >= 0),
  recheck_requested_at timestamptz,
  created_at           timestamptz not null default now(),
  constraint app_sources_locator_shape check (
    (kind = 'github_release' and locator ~ '^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$')
    or (kind = 'fdroid' and locator ~ '^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$')
    or (kind = 'url_rolling' and locator ~ '^https://[A-Za-z0-9.-]+/[^[:space:]@]*$' and char_length(locator) <= 2048)),
  unique (app_id, kind, locator)
);
create index app_sources_due_idx on public.app_sources (next_check_at) where enabled;

alter table public.app_sources enable row level security;
revoke all on public.app_sources from public, anon, authenticated;
grant select on public.app_sources to authenticated;
create policy app_sources_moderators on public.app_sources
  for select to authenticated using ((select public.is_moderator()));

-- Only apps posted from a link or a GitHub repo can be tracked.
create function private.app_sources_trackable()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if not exists (select 1 from public.apps a where a.id = new.app_id and a.source_type in ('apk_url', 'github')) then
    raise exception using errcode = '22023', message = 'source_not_trackable';
  end if;
  return new;
end;
$$;
create trigger app_sources_trackable before insert or update of app_id on public.app_sources
  for each row execute function private.app_sources_trackable();

create table private.source_checks (
  id         bigint generated always as identity primary key,
  source_id  uuid not null references public.app_sources (id) on delete cascade,
  checked_at timestamptz not null default now(),
  -- baseline: first value seen; unchanged; changed; unknown: the link gives
  -- nothing to compare (it would need a download and hash); error.
  outcome    text not null check (outcome in ('baseline', 'unchanged', 'changed', 'unknown', 'error')),
  seen       text,
  -- Dry run: what PR 7 would do. inspect = fetch and check the new file;
  -- hold = send it to review (detail->>'hold' says why).
  would      text check (would in ('inspect', 'hold')),
  detail     jsonb not null default '{}'::jsonb,
  error      text
);
create index source_checks_source_idx on private.source_checks (source_id, checked_at);
alter table private.source_checks enable row level security; -- no policies: definer functions only
revoke all on private.source_checks from public, anon, authenticated;

-- Up to p_limit due sources of live apps, oldest first. Each is leased for
-- 20 minutes, so a run that dies doesn't make it hot.
create function public.claim_sources(p_limit integer default 10)
returns table (source_id uuid, kind text, locator text, asset_name text, last_seen text, etag text)
language plpgsql
security definer
set search_path = ''
as $$
begin
  return query
    with due as (
      select s.id
      from public.app_sources s
      join public.apps a on a.id = s.app_id
      where s.enabled and s.next_check_at <= now() and a.status = 'live'
      order by s.next_check_at
      limit greatest(least(coalesce(p_limit, 10), 50), 0)
      for update of s skip locked
    )
    update public.app_sources s
    set next_check_at = now() + interval '20 minutes'
    from due
    where s.id = due.id
    returning s.id, s.kind, s.locator, s.asset_name, s.last_seen, s.etag;
end;
$$;

-- Records one check and returns its outcome. The database decides what
-- changed, so the rule is in one place:
--   p_error set            -> error (backoff, doubling, at most a day)
--   p_not_modified         -> unchanged (GitHub answered 304)
--   p_seen null            -> unknown: nothing to compare; next look in a day
--   nothing seen before    -> baseline
--   same as before         -> unchanged
--   different              -> changed; would inspect, or hold if p_hold says why
create function public.record_source_check(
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

-- A TV found that a listing's file no longer matches (or a person thinks
-- there's a newer version): check that app's sources at the next run.
-- Returns queued, cooldown (asked in the last 10 minutes, by anyone) or
-- not_tracked. Errors: not_signed_in (P0001), version_not_found (P0002).
create function public.report_source_changed(p_version_id uuid)
returns text
language plpgsql
volatile
security definer
set search_path = ''
as $$
declare
  v_app uuid;
  n     integer;
begin
  if auth.uid() is null then
    raise exception using errcode = 'P0001', message = 'not_signed_in';
  end if;
  select v.app_id into v_app
  from public.versions v join public.apps a on a.id = v.app_id
  where v.id = p_version_id and v.status = 'live' and a.status = 'live';
  if v_app is null then
    raise exception using errcode = 'P0002', message = 'version_not_found';
  end if;

  update public.app_sources
  set recheck_requested_at = now(), next_check_at = least(next_check_at, now())
  where app_id = v_app and enabled
    and (recheck_requested_at is null or recheck_requested_at <= now() - interval '10 minutes');
  get diagnostics n = row_count;
  if n > 0 then
    return 'queued';
  elsif exists (select 1 from public.app_sources where app_id = v_app and enabled) then
    return 'cooldown';
  end if;
  return 'not_tracked';
end;
$$;

-- The address and secrets are the scan job's, in Vault. Until they're added
-- this does nothing; with nothing due it doesn't wake the function.
create function private.request_tracking()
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
  if not exists (
    select 1 from public.app_sources s join public.apps a on a.id = s.app_id
    where s.enabled and s.next_check_at <= now() and a.status = 'live'
  ) then
    return;
  end if;
  perform net.http_post(
    url := base || '/functions/v1/ingest/track',
    headers := jsonb_build_object('content-type', 'application/json',
      'authorization', 'Bearer ' || anon, 'apikey', anon, 'x-freesail-scan-secret', secret),
    body := '{}'::jsonb,
    timeout_milliseconds := 120000
  );
end;
$$;

revoke execute on function public.claim_sources(integer) from public, anon, authenticated;
revoke execute on function public.record_source_check(uuid, text, text, boolean, text, jsonb, text) from public, anon, authenticated;
revoke execute on function public.report_source_changed(uuid) from public, anon;
revoke execute on function private.request_tracking() from public, anon, authenticated;
revoke execute on function private.app_sources_trackable() from public, anon, authenticated;
grant execute on function public.claim_sources(integer) to service_role;
grant execute on function public.record_source_check(uuid, text, text, boolean, text, jsonb, text) to service_role;
grant execute on function public.report_source_changed(uuid) to authenticated;

select cron.schedule('freesail-source-tracker', '7,37 * * * *', $$ select private.request_tracking() $$);

-- Seed: live apps whose current file comes from a GitHub release or F-Droid,
-- remembering what is listed now (the first check then shows whether the
-- listing is behind), plus the five latest-only links checked by HEAD every
-- 2 hours. Nothing for uploaded apps (the trigger would refuse them anyway).
insert into public.app_sources (app_id, kind, locator, asset_name, last_seen)
select a.id, 'github_release', m[1] || '/' || m[2], m[4], m[3]
from public.apps a
join public.versions v on v.id = a.latest_version_id,
lateral regexp_match(v.apk_url, '^https://github\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)/releases/download/([^/?#]+)/([^/?#]+)$') m
where a.status = 'live' and a.source_type in ('apk_url', 'github') and m is not null
on conflict do nothing;

insert into public.app_sources (app_id, kind, locator, last_seen)
select a.id, 'fdroid', m[1], m[2]
from public.apps a
join public.versions v on v.id = a.latest_version_id,
lateral regexp_match(v.apk_url, '^https://f-droid\.org/repo/([A-Za-z0-9_.]+)_([0-9]+)\.apk$') m
where a.status = 'live' and a.source_type in ('apk_url', 'github') and m is not null and m[1] = a.package_name
on conflict do nothing;

insert into public.app_sources (app_id, kind, locator, check_interval)
select a.id, 'url_rolling', v.apk_url, interval '2 hours'
from public.apps a
join public.versions v on v.id = a.latest_version_id
where a.status = 'live' and a.source_type = 'apk_url'
  and v.apk_url in (
    'https://files.tivimate.com/tivimate.apk',
    'https://downloads.surfshark.com/android/Surfshark.apk',
    'https://static.wiseplay.tv/files/wiseplay-tv-latest.apk',
    'https://dl.piqotv.com/androidtv/piqotv-v8a.apk',
    'https://monitordot.com/monitordotagtv.apk')
on conflict do nothing;
