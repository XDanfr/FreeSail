-- Daily active devices (roadmap PR 12, plan §2.3 and decision 8): how many
-- TVs open FreeSail each day, to tell whether people come back.
--
-- Privacy (docs/decisions/0006-active-devices.md):
--   - stored: the day (UTC) and a random id the TV app made for this purpose
--     only. No account, no IP address, no hardware id, no app or version.
--   - The id is not the one installs use, so activity can't be joined to
--     installs or to an account.
--   - Nobody can read the rows through the API; counts are read in the SQL editor.
--   - Rows are kept 90 days (enough for 30-day return rates); after that only
--     the daily total remains (private.active_device_totals).

create table private.active_devices (
  day       date not null,
  device_id uuid not null,
  primary key (day, device_id)
);
revoke all on private.active_devices from public, anon, authenticated;

create table private.active_device_totals (
  day     date primary key,
  devices integer not null check (devices >= 0)
);
revoke all on private.active_device_totals from public, anon, authenticated;

-- Called by the TV once a day when it's opened. Signed in or not; the
-- account is not recorded. A repeat on the same day changes nothing.
create function public.mark_active(p_device_id uuid)
returns void
language sql
volatile
security definer
set search_path = ''
as $$
  insert into private.active_devices (day, device_id)
  values ((now() at time zone 'utc')::date, p_device_id)
  on conflict do nothing;
$$;
revoke execute on function public.mark_active(uuid) from public;
grant execute on function public.mark_active(uuid) to anon, authenticated;

-- Daily totals for the days that are over, then drop rows older than 90 days.
create function private.roll_up_active_devices()
returns void
language sql
security definer
set search_path = ''
as $$
  insert into private.active_device_totals (day, devices)
  select day, count(*)::integer from private.active_devices
  where day < (now() at time zone 'utc')::date
  group by day
  on conflict (day) do update set devices = excluded.devices;
  delete from private.active_devices where day < (now() at time zone 'utc')::date - 90;
$$;
revoke execute on function private.roll_up_active_devices() from public, anon, authenticated;

select cron.schedule('freesail-active-devices-rollup', '23 0 * * *', $$ select private.roll_up_active_devices() $$);
