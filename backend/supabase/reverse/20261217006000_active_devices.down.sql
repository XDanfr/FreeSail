-- Reverses 20261217006000_active_devices.sql (roadmap PR 12). Run by hand only.
-- Drops the counts too. TVs from this release keep calling mark_active and
-- ignore the error, so nothing else breaks.
begin;
select cron.unschedule('freesail-active-devices-rollup');
drop function private.roll_up_active_devices();
drop function public.mark_active(uuid);
drop table private.active_device_totals;
drop table private.active_devices;
commit;
