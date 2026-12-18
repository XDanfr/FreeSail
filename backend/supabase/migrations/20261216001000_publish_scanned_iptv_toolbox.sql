-- Publish the apps from 20261215002000_iptv_players_drafts.sql and
-- 20261215003000_toolbox_apps_drafts.sql whose files came back clean
-- (0 detections) from VirusTotal through the production scan job on
-- 2026-12-16. Each listed package goes from draft to live, keeping the time
-- of that check.
--
-- Not published here (they stay hidden drafts):
--   StreamVault (com.streamvault.app): scan result 'unknown' (detections below the malware threshold), held for review
--   ChillHub (app.lumoslabs.chillhub): still being scanned; published by a later migration
--   Leanback on Fire (com.amazon.tv.leanbacklauncher): still being scanned; published by a later migration
--   TizenTube (io.gh.reisxd.tizentube.cobalt): still being scanned; published by a later migration
--   Aurora Store (com.aurora.store): still being scanned; published by a later migration
--   Launch on Boot (news.androidtv.launchonboot): still being scanned; published by a later migration
--   Monitor Dot (com.omnisoft.vpndot): still being scanned; published by a later migration
--   Projectivy Icon Pack (dev.projectivy.blueprint.app): still being scanned; published by a later migration
--
-- Only drafts from those batches are touched, so a package that someone else
-- listed in the meantime is left alone.

create temporary table publish (package_name text primary key, checked_at timestamptz) on commit drop;
insert into publish values
  ('ar.tvplayer.tv', '2026-12-16 06:15:03.970558+00'),
  ('com.m3u.smartphone', '2026-12-16 06:20:04.254188+00'),
  ('com.surfshark.vpnclient.android', '2026-12-16 06:30:01.985238+00'),
  ('com.smartwave.wavetvplayer', '2026-12-16 06:35:03.144625+00'),
  ('com.dcsapp.iptv', '2026-12-16 06:40:04.00552+00'),
  ('com.wiseplay', '2026-12-16 06:45:02.834928+00'),
  ('com.piqotv.playercompose', '2026-12-16 06:50:03.739181+00');

update public.versions v
set status = 'live', scan_status = 'clean', scan_checked_at = p.checked_at
from public.apps a, publish p
where v.app_id = a.id and a.package_name = p.package_name
  and a.id::text like '5eed0001-%' and a.status = 'draft' and v.status = 'draft';

update public.apps a
set status = 'live'
from publish p
where a.package_name = p.package_name and a.id::text like '5eed0001-%' and a.status = 'draft';
