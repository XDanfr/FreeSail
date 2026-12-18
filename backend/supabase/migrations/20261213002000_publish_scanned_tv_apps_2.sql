-- Second publish: the rest of the apps from 20261212001000_more_tv_apps_drafts.sql whose files
-- came back clean (0 detections) from VirusTotal through the production scan
-- job on 2026-12-13. Each listed package goes from draft to live, keeping the
-- time of that check.
--
-- Not published here (they stay hidden drafts):
--   AT4K Launcher (com.overdevs.at4k): some detections below the malware threshold (at most 2 malicious), held for review
--   Chora (com.craftworks.music): some detections below the malware threshold (at most 2 malicious), held for review
--   YAACC (de.yaacc): some detections below the malware threshold (at most 2 malicious), held for review
--
-- Only drafts from that batch are touched, so a package that someone else
-- listed in the meantime is left alone.

create temporary table publish (package_name text primary key, checked_at timestamptz) on commit drop;
insert into publish values
  ('app.flicky', '2026-12-13 08:55:02.642085+00'),
  ('app.hiddify.com', '2026-12-13 08:25:02.398101+00'),
  ('ar.kevinroberts.nicotind.tv', '2026-12-13 09:35:02.50165+00'),
  ('com.daigorian.epcltvapp', '2026-12-13 08:45:03.137549+00'),
  ('com.fredrikburmester.streamyfin', '2026-12-13 08:30:03.056261+00'),
  ('com.machiav3lli.backup', '2026-12-13 08:21:54.870291+00'),
  ('com.s0und.s0undtv', '2026-12-13 09:00:02.818979+00'),
  ('com.smrtprjcts.atvnotif', '2026-12-13 08:35:03.1087+00'),
  ('com.voyagerfiles', '2026-12-13 08:40:03.013739+00'),
  ('com.weenas.castbay', '2026-12-13 09:30:02.10324+00'),
  ('fr.shiningcat.simplehiit', '2026-12-13 09:10:03.271744+00'),
  ('io.github.aedev.flow', '2026-12-13 08:23:41.407935+00'),
  ('io.github.muntashirakon.AppManager', '2026-12-13 08:22:48.095564+00'),
  ('io.github.virresh.matvt', '2026-12-13 08:50:02.230896+00'),
  ('me.knighthat.kreate', '2026-12-13 08:24:35.186331+00'),
  ('net.asksakis.massdroidv2.tv', '2026-12-13 09:25:03.243455+00'),
  ('org.amnezia.vpn', '2026-12-13 08:25:28.548398+00'),
  ('org.litefin.app', '2026-12-13 09:40:02.896574+00'),
  ('org.opensurge2d.surgeengine.ale', '2026-12-13 09:20:02.937587+00'),
  ('site.leos.apps.lespas', '2026-12-13 09:15:03.42282+00');

update public.versions v
set status = 'live', scan_status = 'clean', scan_checked_at = p.checked_at
from public.apps a, publish p
where v.app_id = a.id and a.package_name = p.package_name
  and a.id::text like '5eed0001-%' and a.status = 'draft' and v.status = 'draft';

update public.apps a
set status = 'live'
from publish p
where a.package_name = p.package_name and a.id::text like '5eed0001-%' and a.status = 'draft';
