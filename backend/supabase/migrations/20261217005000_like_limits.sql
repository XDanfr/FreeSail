-- Like protection (roadmap PR 11, plan §3.3). Accounts are anonymous and
-- free, so limits per account alone are easy to get around; the cap on new
-- accounts is what limits how far one person can push the charts.
--
-- For a signed-in like (auth.uid() set; seeds and the service role are not limited):
--   like_rate_limited       10 likes a minute, or 100 a day, per account
--   like_churn              the same app liked 3 times in a day (like, unlike, like, unlike, like)
--   like_new_account_limit  an account less than a day old has liked 10 different apps
-- Errors are SQLSTATE P0001 with the key as the message; the TV shows "slow down".
-- The limits are the constants in private.likes_guard(); change them there.
--
-- Likes are logged in private.like_events, because an unlike deletes the
-- like and would otherwise free its place; the log keeps 2 days.

create table private.like_events (
  user_id uuid not null,
  app_id  uuid not null,
  at      timestamptz not null default now()
);
create index like_events_user_time_idx on private.like_events (user_id, at);
revoke all on private.like_events from public, anon, authenticated;

create function private.likes_guard()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  me uuid := auth.uid();
  per_minute constant integer := 10;
  per_day    constant integer := 100;
  same_app   constant integer := 3;
  new_apps   constant integer := 10;
  new_age    constant interval := interval '24 hours';
  joined timestamptz;
begin
  if me is null then
    return new;
  end if;
  -- One account's likes at a time, so two quick requests can't both pass.
  perform pg_advisory_xact_lock(hashtext('freesail-likes'), hashtext(me::text));

  if (select count(*) from private.like_events e where e.user_id = me and e.at > now() - interval '1 minute') >= per_minute
     or (select count(*) from private.like_events e where e.user_id = me and e.at > now() - interval '1 day') >= per_day then
    raise exception using errcode = 'P0001', message = 'like_rate_limited';
  end if;
  if (select count(*) from private.like_events e
      where e.user_id = me and e.app_id = new.app_id and e.at > now() - interval '1 day') >= same_app then
    raise exception using errcode = 'P0001', message = 'like_churn';
  end if;
  select u.created_at into joined from public.users u where u.id = me;
  if joined is not null and joined > now() - new_age
     and not exists (select 1 from private.like_events e where e.user_id = me and e.app_id = new.app_id)
     and (select count(distinct e.app_id) from private.like_events e where e.user_id = me) >= new_apps then
    raise exception using errcode = 'P0001', message = 'like_new_account_limit';
  end if;
  return new;
end;
$$;

-- Logged after the insert, so a like that was already there (ignored duplicate) isn't counted.
create function private.likes_log()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is not null then
    insert into private.like_events (user_id, app_id, at) values (new.user_id, new.app_id, now());
  end if;
  return null;
end;
$$;

create trigger likes_guard
  before insert on public.likes
  for each row execute function private.likes_guard();

create trigger likes_log
  after insert on public.likes
  for each row execute function private.likes_log();

revoke execute on function private.likes_guard() from public, anon, authenticated;
revoke execute on function private.likes_log() from public, anon, authenticated;

select cron.schedule('freesail-like-events-purge', '17 4 * * *',
  $$ delete from private.like_events where at < now() - interval '2 days' $$);
