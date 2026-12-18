-- Search (Phase 1 plan §3.8, roadmap 0.10 item 16; assessment F1 and C2).
--
-- Adds:
--   pg_trgm, for typos and partial words
--   apps.search_doc: a generated full-text document (name A; developer and
--     tags B; description C; package name D), 'simple' dictionary because
--     app names aren't English words
--   search_fold / search_key: accent-insensitive text for search
--   apps.search_name: search_key(name), stored, for name matching
--   GIN indexes on search_doc and on search_name (trigrams)
--   an index on versions(app_id, created_at), for "recently updated"
--   the TV's categories as tag lists (the same as tv-app util/Categories.kt),
--     inside search_apps until a categories table exists (Browse)
--   public.search_apps(query, category, sort, limit, cursor)
--
-- search_apps is SECURITY INVOKER, so the apps RLS policy applies, and it also
-- keeps only live, non-18+ apps itself: owners and moderators can read drafts
-- through RLS, but search shows them only what everyone sees (is_public_app).
-- It is STABLE, so the TV can call it with GET.
--
-- Ranking for a query:
--   0  the exact short code (5-7 digits)
--   1  the exact name (compared with search_key)
--   2  a name starting with the query
--   3  full-text match on name, developer, tags, description, package name
--      (each word as a prefix), by rank
--   4  a name containing the query, or similar to it or to a part of it
--      (typos, from 4 letters), by similarity
-- Ties go to the app with more likes, then by name. Without a query, every
-- public app is listed (sort "relevance" then means "popular").
--
-- Paging is keyset: each row carries a cursor; pass the last row's cursor to
-- get the rows after it. Rows don't repeat or go missing when another app
-- is added between pages.

create extension if not exists pg_trgm with schema extensions;

-- ---------------------------------------------------------------------------
-- Accent-insensitive text
-- ---------------------------------------------------------------------------
-- search_fold: lowercase, accents removed ("Émulateur" -> "emulateur",
-- "Straße" -> "strasse"), everything else kept. Unicode NFD splits a letter
-- from its accents, which are then dropped; a few letters that don't split
-- are mapped by hand. Built in, so no extension and truly IMMUTABLE.
-- Used on both sides: the stored search_doc and name index, and the query.
create function public.search_fold(p_text text)
returns text
language sql
immutable
strict
parallel safe
set search_path = ''
as $$
  select normalize(
    translate(
      replace(replace(replace(
        regexp_replace(normalize(lower(p_text), NFD), '[\u0300-\u036f]', '', 'g'),
        'ß', 'ss'), 'æ', 'ae'), 'œ', 'oe'),
      'øłđħıŀ', 'oldhil'),
    NFC);
$$;

-- The name for exact, prefix, substring and typo matching: folded, then
-- normalize_name (look-alike letters mapped, only a-z and 0-9 kept).
-- normalize_name itself is unchanged: the ingest look-alike checks use it.
create function public.search_key(p_text text)
returns text
language sql
immutable
strict
parallel safe
set search_path = ''
as $$ select public.normalize_name(public.search_fold(p_text)) $$;

-- Pure text functions. search_apps runs as the caller, and whoever writes an
-- app row computes search_doc, so they are callable like normalize_name.
revoke execute on function public.search_fold(text) from public;
revoke execute on function public.search_key(text) from public;
grant execute on function public.search_fold(text) to anon, authenticated, service_role;
grant execute on function public.search_key(text) to anon, authenticated, service_role;

-- ---------------------------------------------------------------------------
-- The search document
-- ---------------------------------------------------------------------------
-- A wrapper, because array_to_string is only STABLE and a generated column
-- needs an IMMUTABLE expression. Tags are plain text, so this is safe.
-- In public, because whoever writes an app row computes the column: the
-- ingest (service_role) can't use the private schema. Not callable by clients.
create function public.apps_search_doc(
  p_name text, p_developer text, p_tags text[], p_description text, p_package text
)
returns tsvector
language sql
immutable
parallel safe
set search_path = ''
as $$
  select setweight(to_tsvector('simple'::regconfig, public.search_fold(coalesce(p_name, ''))), 'A')
      || setweight(to_tsvector('simple'::regconfig, public.search_fold(
           coalesce(p_developer, '') || ' ' || coalesce(array_to_string(p_tags, ' '), ''))), 'B')
      || setweight(to_tsvector('simple'::regconfig, public.search_fold(coalesce(p_description, ''))), 'C')
      -- "org.xbmc.kodi" -> "org xbmc kodi", so typing kodi finds it.
      || setweight(to_tsvector('simple'::regconfig, translate(coalesce(p_package, ''), '._', '  ')), 'D');
$$;
revoke execute on function public.apps_search_doc(text, text, text[], text, text) from public, anon, authenticated;
grant execute on function public.apps_search_doc(text, text, text[], text, text) to service_role;

alter table public.apps
  add column search_doc tsvector
  generated always as (public.apps_search_doc(name, developer_name, tags, description, package_name)) stored,
  -- Computed once when the name is written, not for every app on every search.
  add column search_name text
  generated always as (public.search_key(name)) stored;

-- updated_at ignores derived columns (20261209000300_counters.sql). In a
-- BEFORE trigger the new row's search_doc and search_name aren't computed yet, so they would
-- always look changed and every like would bump updated_at.
create or replace function public.touch_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if (to_jsonb(new) - 'like_count' - 'working_pct' - 'updated_at' - 'search_doc' - 'search_name')
     is distinct from
     (to_jsonb(old) - 'like_count' - 'working_pct' - 'updated_at' - 'search_doc' - 'search_name') then
    new.updated_at := now();
  end if;
  return new;
end;
$$;

create index apps_search_doc_idx on public.apps using gin (search_doc);
create index apps_name_trgm_idx on public.apps
  using gin (search_name extensions.gin_trgm_ops);
create index versions_app_created_idx on public.versions (app_id, created_at);

-- ---------------------------------------------------------------------------
-- search_apps
-- ---------------------------------------------------------------------------
create function public.search_apps(
  p_query    text default null,
  p_category text default null,
  p_sort     text default 'relevance',
  p_limit    int  default 30,
  p_cursor   text default null
)
returns table (
  id                  uuid,
  short_code          text,
  name                text,
  description         text,
  developer_name      text,
  icon_url            text,
  cover_url           text,
  like_count          int,
  working_pct         numeric,
  package_name        text,
  cert_sha256         text,
  tags                text[],
  latest_version_code bigint,
  cursor              text
)
language plpgsql
stable
security invoker
set search_path = ''
as $$
#variable_conflict use_column
declare
  q     text := left(btrim(regexp_replace(coalesce(p_query, ''), '\s+', ' ', 'g')), 100);
  qn    text;
  tsq   tsquery;
  cats  text[];
  sort  text := coalesce(p_sort, 'relevance');
  c     jsonb;
  c1 numeric; c2 numeric; c3 numeric; c4 text; c5 uuid;
begin
  if sort not in ('relevance', 'popular', 'new', 'updated', 'name') then
    raise exception using errcode = 'P0001', message = 'invalid_sort',
      detail = 'sort must be relevance, popular, new, updated or name';
  end if;
  if p_category is not null then
    -- The TV's categories (tv-app util/Categories.kt), as tag keys: lowercase
    -- letters and digits only, like tagKey() there ("Live TV" -> "livetv").
    cats := case p_category
      when 'video'     then array['media', 'video', 'player', 'players', 'movies', 'mediacenter']
      when 'music'     then array['music', 'audio', 'radio', 'podcasts']
      when 'games'     then array['games', 'game', 'emulator', 'emulators', 'remoteplay', 'retro']
      when 'live_tv'   then array['livetv', 'sports', 'news']
      when 'browsers'  then array['browser', 'browsers', 'web']
      when 'network'   then array['vpn', 'network', 'networking', 'remoteaccess']
      when 'launchers' then array['launcher', 'launchers', 'keyboard', 'homescreen']
      when 'tools'     then array['tools', 'tool', 'utilities', 'utility', 'files']
      when 'kids'      then array['kids', 'children', 'family']
    end;
    if cats is null then
      raise exception using errcode = 'P0001', message = 'invalid_category';
    end if;
  end if;
  if p_cursor is not null then
    begin
      c := p_cursor::jsonb;
      c1 := (c ->> 0)::numeric; c2 := (c ->> 1)::numeric; c3 := (c ->> 2)::numeric;
      c4 := c ->> 3; c5 := (c ->> 4)::uuid;
    exception when others then
      raise exception using errcode = 'P0001', message = 'invalid_cursor';
    end;
    if jsonb_typeof(c) <> 'array' or jsonb_array_length(c) <> 5 or c5 is null then
      raise exception using errcode = 'P0001', message = 'invalid_cursor';
    end if;
  end if;

  if q <> '' then
    qn := public.search_key(q);
    -- Every word as a prefix, all required: "smart tu" -> 'smart':* & 'tu':*
    select to_tsquery('simple'::regconfig, string_agg(quote_literal(w) || ':*', ' & '))
      into tsq
      from regexp_split_to_table(public.search_fold(q), '[^[:alnum:]]+') w
     where w <> '';
  else
    sort := case sort when 'relevance' then 'popular' else sort end;
  end if;

  return query
  with matched as (
    select
      a.*,
      a.search_name as nname,
      case
        when q = '' then 5
        when q ~ '^[0-9]{5,7}$' and a.short_code = q then 0
        when qn <> '' and a.search_name = qn then 1
        when qn <> '' and a.search_name like qn || '%' then 2
        when tsq is not null and a.search_doc @@ tsq then 3
        when qn <> '' and (
               (char_length(qn) >= 3 and a.search_name like '%' || qn || '%')
            or a.search_name operator(extensions.%) qn
            -- A typo in one word of a longer name ("jellyfn"); too loose for very short queries.
            or (char_length(qn) >= 4 and qn operator(extensions.<%) a.search_name)
        ) then 4
      end as tier
    from public.apps a
    where a.status = 'live' and not a.is_adult
      -- The same tests as the tiers, written so the GIN indexes can find the
      -- candidates first instead of scoring every app.
      and (q = ''
        or a.short_code = q
        or a.search_doc @@ tsq
        or (qn <> '' and a.search_name like qn || '%')
        or (char_length(qn) >= 3 and a.search_name like '%' || qn || '%')
        or (qn <> '' and a.search_name operator(extensions.%) qn)
        or (char_length(qn) >= 4 and qn operator(extensions.<%) a.search_name))
      and (cats is null or exists (
        select 1 from unnest(a.tags) t where regexp_replace(lower(t), '[^[:alnum:]]', '', 'g') = any (cats)))
  ),
  keyed as (
    select
      m.*,
      v.version_code as v_code,
      -- Ascending sort keys: k1, k2, k3, k4 (text, "C" collation), id.
      case
        when sort = 'relevance' then m.tier::numeric
        when sort = 'popular'   then -m.like_count::numeric
        when sort = 'new'       then -round(extract(epoch from coalesce(m.listed_at, m.created_at))::numeric, 3)
        when sort = 'updated'   then -round(extract(epoch from coalesce(v.created_at, m.listed_at, m.created_at))::numeric, 3)
        else 0
      end as k1,
      case
        when sort = 'relevance' and m.tier = 3 then -round(ts_rank(m.search_doc, tsq)::numeric, 6)
        when sort = 'relevance' and m.tier = 4 then -round(greatest(extensions.similarity(m.nname, qn), extensions.word_similarity(qn, m.nname))::numeric, 6)
        else 0
      end as k2,
      case when sort = 'relevance' then -m.like_count::numeric else 0 end as k3,
      lower(m.name) collate "C" as k4
    from matched m
    left join public.versions v on v.id = m.latest_version_id
    where m.tier is not null
  )
  select
    k.id, k.short_code::text, k.name, k.description, k.developer_name, k.icon_url, k.cover_url,
    k.like_count, k.working_pct, k.package_name, k.cert_sha256::text, k.tags, k.v_code,
    jsonb_build_array(k.k1, k.k2, k.k3, k.k4, k.id)::text
  from keyed k
  where p_cursor is null
     or (k.k1, k.k2, k.k3, k.k4, k.id) > (c1, c2, c3, c4 collate "C", c5)
  order by k.k1, k.k2, k.k3, k.k4, k.id
  limit least(greatest(coalesce(p_limit, 30), 1), 60);
end;
$$;

revoke execute on function public.search_apps(text, text, text, int, text) from public;
grant execute on function public.search_apps(text, text, text, int, text) to anon, authenticated;
