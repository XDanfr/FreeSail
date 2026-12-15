-- Publish the apps from 20261212001000_more_tv_apps_drafts.sql whose files
-- came back clean (0 detections) from VirusTotal through the production scan
-- job on 2026-12-13. Each listed package goes from draft to live, keeping the
-- time of that check.
--
-- Not published here (they stay hidden drafts):
--   Amnezia VPN (org.amnezia.vpn): still being scanned; published by a later migration
--   Android TV Notifier (com.smrtprjcts.atvnotif): still being scanned; published by a later migration
--   App Manager (io.github.muntashirakon.AppManager): still being scanned; published by a later migration
--   CastBay (com.weenas.castbay): still being scanned; published by a later migration
--   EPGStation Player (com.daigorian.epcltvapp): still being scanned; published by a later migration
--   Flicky (app.flicky): still being scanned; published by a later migration
--   Flow (io.github.aedev.flow): still being scanned; published by a later migration
--   Hiddify (app.hiddify.com): still being scanned; published by a later migration
--   Kreate (me.knighthat.kreate): still being scanned; published by a later migration
--   Les Pas (site.leos.apps.lespas): still being scanned; published by a later migration
--   Litefin (org.litefin.app): still being scanned; published by a later migration
--   MassDroid TV (net.asksakis.massdroidv2.tv): still being scanned; published by a later migration
--   Mouse Toggle (MATVT) (io.github.virresh.matvt): still being scanned; published by a later migration
--   Neo Backup (com.machiav3lli.backup): still being scanned; published by a later migration
--   NicotinD TV (ar.kevinroberts.nicotind.tv): still being scanned; published by a later migration
--   Open Surge (org.opensurge2d.surgeengine.ale): still being scanned; published by a later migration
--   S0undTV (com.s0und.s0undtv): still being scanned; published by a later migration
--   SimpleHIIT (fr.shiningcat.simplehiit): still being scanned; published by a later migration
--   Streamyfin (com.fredrikburmester.streamyfin): still being scanned; published by a later migration
--   Voyager (com.voyagerfiles): still being scanned; published by a later migration
--   AT4K Launcher (com.overdevs.at4k): some detections below the malware threshold (at most 2 malicious), held for review
--   Chora (com.craftworks.music): some detections below the malware threshold (at most 2 malicious), held for review
--   YAACC (de.yaacc): some detections below the malware threshold (at most 2 malicious), held for review
--
-- Only drafts from that batch are touched, so a package that someone else
-- listed in the meantime is left alone.

create temporary table publish (package_name text primary key, checked_at timestamptz) on commit drop;
insert into publish values
  ('InfinityLoop1309.NewPipeEnhanced', '2026-12-13 07:54:33.704336+00'),
  ('app.fluffy', '2026-12-13 07:55:01.95888+00'),
  ('com.arn.scrobble', '2026-12-13 08:07:05.407288+00'),
  ('com.astroloop.game', '2026-12-13 08:16:04.308868+00'),
  ('com.boxlabs.hexdroid', '2026-12-13 08:06:11.552093+00'),
  ('com.conreo.couchytv', '2026-12-13 08:04:23.780363+00'),
  ('com.futo.platformplayer', '2026-12-13 07:57:14.260612+00'),
  ('com.lonelycatgames.Xplore', '2026-12-13 07:50:59.26473+00'),
  ('com.looker.droidify', '2026-12-13 08:01:42.434081+00'),
  ('com.omeda.arc', '2026-12-13 08:19:14.330246+00'),
  ('com.porter.tvremote', '2026-12-13 08:15:01.618753+00'),
  ('com.privateinternetaccess.android', '2026-12-13 08:00:48.748887+00'),
  ('com.retroarch.aarch64', '2026-12-13 07:58:08.118974+00'),
  ('com.stremio.one', '2026-12-13 07:55:27.203911+00'),
  ('com.tachibana.downloader', '2026-12-13 08:21:01.672407+00'),
  ('com.threethan.launcher', '2026-12-13 08:18:45.518306+00'),
  ('com.tvlauncher', '2026-12-13 08:03:30.171019+00'),
  ('com.v2ray.ang', '2026-12-13 07:50:03.041398+00'),
  ('com.xstreaming', '2026-12-13 08:00:02.646072+00'),
  ('com.zaneschepke.wireguardautotunnel', '2026-12-13 08:05:18.340011+00'),
  ('deckers.thibault.aves.libre', '2026-12-13 08:20:02.641311+00'),
  ('dev.anilbeesetti.nextplayer', '2026-12-13 07:49:11.720367+00'),
  ('dev.clombardo.dnsnet', '2026-12-13 07:50:05.220193+00'),
  ('dev.dworks.apps.anexplorer', '2026-12-13 07:51:53.007522+00'),
  ('github.daneren2005.dsub', '2026-12-13 08:20:07.670039+00'),
  ('io.github.jqssun.airplay', '2026-12-13 08:12:29.571408+00'),
  ('io.github.yazanj082.momiji', '2026-12-13 08:11:34.555638+00'),
  ('nl.neerdael.projectmtv', '2026-12-13 08:10:02.009584+00'),
  ('org.azahar_emu.azahar', '2026-12-13 07:59:55.70733+00'),
  ('org.moonfin.androidtv', '2026-12-13 07:53:40.234985+00'),
  ('org.pegasus_frontend.android', '2026-12-13 07:59:01.567883+00'),
  ('org.screenlite.webkiosk', '2026-12-13 08:05:01.78275+00'),
  ('pan.alexander.tordnscrypt', '2026-12-13 08:17:51.881769+00'),
  ('systems.sieber.fsclock', '2026-12-13 08:07:59.143082+00'),
  ('tv.emby.embyatv', '2026-12-13 07:56:20.990284+00');

update public.versions v
set status = 'live', scan_status = 'clean', scan_checked_at = p.checked_at
from public.apps a, publish p
where v.app_id = a.id and a.package_name = p.package_name
  and a.id::text like '5eed0001-%' and a.status = 'draft' and v.status = 'draft';

update public.apps a
set status = 'live'
from publish p
where a.package_name = p.package_name and a.id::text like '5eed0001-%' and a.status = 'draft';
