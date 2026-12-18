-- Reverses 20261217004000_app_source_info.sql (roadmap PR 8). Run by hand only.
-- TVs from this release handle a missing app_source (they show the link's domain).
begin;
drop function public.app_source(uuid);
commit;
