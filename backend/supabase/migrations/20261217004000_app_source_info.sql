-- Where a public app's new versions come from, for the TV's trust card
-- (roadmap PR 8): the kind and the domain only. app_sources itself stays
-- moderator-only; locators, ETags, errors and check times are not shown.
create function public.app_source(p_app_id uuid)
returns table (kind text, domain text)
language sql
stable
security definer
set search_path = ''
as $$
  select s.kind,
         case s.kind
           when 'github_release' then 'github.com'
           when 'fdroid' then 'f-droid.org'
           else lower(substring(s.locator from '^https://([^/:]+)'))
         end
  from public.app_sources s
  where s.app_id = p_app_id and s.enabled and public.is_public_app(p_app_id)
  order by s.created_at
  limit 1;
$$;

revoke execute on function public.app_source(uuid) from public;
grant execute on function public.app_source(uuid) to anon, authenticated;
