-- Reverses 20261217007000_search.sql (roadmap 0.10 item 16). Run by hand only.
-- TVs with Search then show "offline" on the Search screen; nothing else uses it.
begin;
drop function public.search_apps(text, text, text, int, text);
drop index public.versions_app_created_idx;
drop index public.apps_name_trgm_idx;
drop index public.apps_search_doc_idx;
alter table public.apps drop column search_name;
alter table public.apps drop column search_doc;
drop function public.apps_search_doc(text, text, text[], text, text);
drop function public.search_key(text);
drop function public.search_fold(text);
-- updated_at: back to ignoring only the counters.
create or replace function public.touch_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if (to_jsonb(new) - 'like_count' - 'working_pct' - 'updated_at')
     is distinct from
     (to_jsonb(old) - 'like_count' - 'working_pct' - 'updated_at') then
    new.updated_at := now();
  end if;
  return new;
end;
$$;
-- pg_trgm stays: dropping an extension is not needed to undo this.
commit;
