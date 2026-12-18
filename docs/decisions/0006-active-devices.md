# 0006 Daily active devices

Date: 2026-12-17. Status: accepted. The owner approved roadmap PR 12 on 2026-12-17; the Phase 1 plan had
deferred it (§2.3, decision 8). Migration: `20261217006000_active_devices.sql`. Rollback: its
reverse script in `backend/supabase/reverse/`.

## Why
Nothing recorded app opens, only installs. Without a daily count of TVs that open FreeSail, there
is no way to tell whether Home, Search and Updates bring people back.

## What the plan fixed
"A daily count per random device id, no IP or hardware id", used only in aggregate (plan §2.3,
decision 8).

## What was chosen here (the plan left these open; each is the more private option)
- **Only two things are stored:** the UTC day, and a random id the TV made for this count alone
  (`activity_id`). No account, no IP address, no hardware id, no app version, no other apps.
- **A separate id.** Installs already carry a random `device_id`, and installs can carry the
  account. The activity id is a second random id that is sent nowhere else, so the count can't be
  joined to installs, likes or an account.
- **Not signed in.** The TV calls `mark_active` with the public key, not the account's token.
- **Write-only through the API.** Anyone can mark a device active; nobody can read the rows or totals
  through the API. Counts are read in the SQL editor (below).
- **90 days of rows, then totals only.** Each night `private.roll_up_active_devices()` (cron
  `freesail-active-devices-rollup`) stores each finished day's total in
  `private.active_device_totals`, then deletes rows older than 90 days. 90 days is enough for 30-day
  return rates.
- **Once a day per TV.** The TV calls on opening, at most once per UTC day by its own clock, and
  ignores failures (the next opening tries again).

## Limits
- **It counts installs of FreeSail, not people.** Clearing the app's data, or reinstalling it, makes
  a new id.
- **Anyone can add made-up ids**, since the call is public. It's an internal measure only. Nothing
  public or ranked depends on it, so the incentive is low; a jump in the count is the sign.
- **A TV with a wrong clock** still sends once per its own day. One whose clock never changes
  stops being counted after its first day.
- **Play's data safety form** may need to list "device or other IDs" (an app-generated random id,
  used for analytics, not shared). That's for the owner to confirm before the next Play release.

## Reading the counts
```sql
-- Active TVs per day: totals for days that are over, plus today so far.
select day, devices from private.active_device_totals
union all
select day, count(*) from private.active_devices where day = (now() at time zone 'utc')::date group by day
order by day desc limit 30;

-- Of the TVs active on a day 7 days ago, how many came back in the 7 days after.
with first_day as (select device_id from private.active_devices where day = (now() at time zone 'utc')::date - 7)
select count(*) as active_then,
       count(*) filter (where exists (
         select 1 from private.active_devices a
         where a.device_id = f.device_id and a.day > (now() at time zone 'utc')::date - 7)) as came_back
from first_day f;
```
