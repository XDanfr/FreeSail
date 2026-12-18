-- Reverses 20261217005000_like_limits.sql (roadmap PR 11). Run by hand only.
-- Likes stay as they are; only the limits and their log go.
begin;
select cron.unschedule('freesail-like-events-purge');
drop trigger likes_log on public.likes;
drop trigger likes_guard on public.likes;
drop function private.likes_log();
drop function private.likes_guard();
drop table private.like_events;
commit;
