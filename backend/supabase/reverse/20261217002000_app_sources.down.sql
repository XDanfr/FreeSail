-- Reverses 20261217002000_app_sources.sql (roadmap PR 6). Run by hand only,
-- in a transaction, if the source tracker has to come out. It removes the
-- tracker's cron job, functions, sources and dry-run log; nothing else in the
-- catalog is touched (the tracker never changed apps or versions).
begin;

select cron.unschedule('freesail-source-tracker');

drop function private.request_tracking();
drop function public.report_source_changed(uuid);
drop function public.record_source_check(uuid, text, text, boolean, text, jsonb, text);
drop function public.claim_sources(integer);

drop table private.source_checks;
drop table public.app_sources;
drop function private.app_sources_trackable();

commit;
