-- Reverses migrations/20261217001000_scan_policy.sql (decision 0003).
-- Run by hand against the database, only if the scan policy has to be taken out:
--   psql "$DB_URL" -v ON_ERROR_STOP=1 -1 -f backend/supabase/reverse/20261217001000_scan_policy.down.sql
-- It puts scan_due and record_scan back exactly as their latest earlier
-- definitions (20261210003000_scan_live_apps.sql, 20261210002000_virus_scan.sql),
-- then drops what the migration added. Scan results kept in
-- private.scan_results and the new versions columns are lost.

-- From 20261210003000_scan_live_apps.sql:
create or replace function private.scan_due(v public.versions)
returns boolean
language sql
stable
set search_path = ''
as $$
  select v.scan_status = 'pending' and v.status in ('draft', 'review', 'live') and v.scan_attempts < 8
    and (v.scan_checked_at is null
      or v.scan_checked_at < now() - interval '10 minutes' * power(2, greatest(v.scan_attempts - 1, 0)));
$$;

-- From 20261210002000_virus_scan.sql:
create or replace function public.record_scan(p_version_id uuid, p_status public.scan_status, p_hits int)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  if p_status = 'pending' then
    return;
  end if;
  update public.versions set scan_status = p_status, scan_checked_at = now() where id = p_version_id;
  update public.posts
  set review_reasons = array_remove(array_remove(review_reasons, 'malware_scan_pending'), 'scan_stuck')
    || case p_status
         when 'flagged' then array['malware_flagged:' || p_hits]
         when 'unknown' then array['scanner_hits:' || p_hits]
         else '{}'::text[]
       end
  where version_id = p_version_id and status in ('draft', 'review');
end;
$$;

drop function if exists public.take_tracker_scan_quota(int);
drop function if exists public.scan_policy(uuid);
drop function if exists private.alert_flagged_live(uuid, int);
drop function if exists private.scan_confirmed(uuid);
drop function if exists public.note_scan_unseen(uuid);
drop table if exists private.scan_results;
alter table public.versions
  drop constraint if exists versions_scan_report_url_check,
  drop column if exists scan_unseen,
  drop column if exists scan_report_url,
  drop column if exists scan_hits;
