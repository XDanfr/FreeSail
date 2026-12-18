-- IPTV players as UNCLAIMED listings, added the same way as
-- 20261212001000_more_tv_apps_drafts.sql. This changes the earlier rule in
-- docs/catalog/candidates-to-100.md that left IPTV players to community posts:
-- players that open a playlist the user brings are fine, the same as VLC or Kodi.
-- No provider-branded builds, no "premium unlocked" mods, no apps with
-- channels or playlists built in.
--
-- Every value was read on 2026-12-15 (aapt2 + apksigner) from the exact APK at
-- apk_url, downloaded from the developer's own domain or GitHub releases. All
-- have one signer and a leanback (TV) launcher entry, and neither APK carries
-- playlist URLs. Icons and banners come from the APKs (M3U's vector icon is
-- rendered to PNG; it has no separate banner). StreamVault is under a
-- source-available non-commercial license; FreeSail links to the developer's
-- own release and does not re-host it.
--
-- Looked at and left out: OTT Navigator (ottnavigator.app is a "premium
-- unlocked" mod site, no official APK found), Perfect Player (niklabs.com is a
-- parked domain), IPTV Smarters Pro (official site could not be checked; the
-- TROYPOINT Toolbox copy is a MediaFire re-host of 3.1.5.1 from 2022).
--
-- They start as hidden DRAFTS with scan_status 'pending' for the VirusTotal
-- scan job. A later migration publishes the ones that come back clean.
--
-- Apps whose package is already listed are skipped.

create temporary table new_apps (like public.apps including defaults) on commit drop;
insert into new_apps
  (id, package_name, cert_sha256, name, description, tags, developer_name,
   status, source_type, source_url, icon_url, cover_url)
values
  ('5eed0001-0000-4000-8000-000000000096', 'ar.tvplayer.tv', 'cafa2c5e0affcc243b4df23d1a69720a78a92412afc210a051b88ca68fca2c5b', 'TiviMate',
   'IPTV player built for TV, with a TV guide, channel groups and favorites. Add the playlist from a service you already use; no channels are included. Recording, catch-up and some other features need a TiviMate Premium subscription.',
   '{live tv,video,player}', 'Armobsoft', 'draft', 'apk_url', 'https://tivimate.com',
   '/storage/v1/object/public/app-images/seed/ar.tvplayer.tv.png', '/storage/v1/object/public/app-images/seed/banners/ar.tvplayer.tv.png'),

  ('5eed0001-0000-4000-8000-000000000097', 'com.m3u.smartphone', '49545adef6b5b670f35249e02ead730971f2f8b4b9fedde1f8faf6b499edd747', 'M3U',
   'Open-source IPTV player for M3U playlists and Xtream accounts you provide, with a TV layout and program guide. No channels are included.',
   '{live tv,video,player}', 'oxyroid', 'draft', 'github', 'https://github.com/oxyroid/M3UAndroid',
   '/storage/v1/object/public/app-images/seed/com.m3u.smartphone.png', null),

  ('5eed0001-0000-4000-8000-000000000098', 'com.streamvault.app', 'c248b65f3ef3ac2b61c6b21e6129fb1396924a015b6bef21566aced827bf4f4d', 'StreamVault',
   'IPTV player designed for TV, for M3U playlists, Xtream and Stalker accounts you provide, and your own Jellyfin server. Includes a program guide. No channels are included. Source-available.',
   '{live tv,video,player}', 'Davidona', 'draft', 'github', 'https://github.com/Davidona/StreamVault-IPTV',
   '/storage/v1/object/public/app-images/seed/com.streamvault.app.png', '/storage/v1/object/public/app-images/seed/banners/com.streamvault.app.png');

insert into public.apps
  (id, package_name, cert_sha256, name, description, tags, developer_name,
   status, source_type, source_url, icon_url, cover_url)
select id, package_name, cert_sha256, name, description, tags, developer_name,
       status, source_type, source_url, icon_url, cover_url
from new_apps n
where not exists (select 1 from public.apps a where a.package_name = n.package_name);

insert into public.versions
  (app_id, version_code, version_name, min_sdk, apk_url, file_sha256, file_size,
   cert_sha256, apk_label, permissions, scan_status, status)
select v.app_id::uuid, v.version_code, v.version_name, v.min_sdk, v.apk_url, v.file_sha256,
       v.file_size, v.cert_sha256, v.apk_label, v.permissions::text[],
       v.scan_status::public.scan_status, v.status::public.listing_status
from (values
  ('5eed0001-0000-4000-8000-000000000096', 1000005332, '5.3.3', 23,
   'https://files.tivimate.com/tivimate.apk',
   'beaebb25bf818450bf496d4cefb16885b190f156815dea280c31eaae0909ee6c', 21122308,
   'cafa2c5e0affcc243b4df23d1a69720a78a92412afc210a051b88ca68fca2c5b', 'TiviMate',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.READ_MEDIA_IMAGES,android.permission.READ_MEDIA_VIDEO,android.permission.READ_MEDIA_AUDIO,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.FOREGROUND_SERVICE_SPECIAL_USE,android.permission.RECORD_AUDIO,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.SCHEDULE_EXACT_ALARM,android.permission.SYSTEM_ALERT_WINDOW,com.android.vending.BILLING,android.permission.WAKE_LOCK,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.google.android.gms.permission.AD_ID,android.permission.ACCESS_ADSERVICES_ATTRIBUTION,android.permission.ACCESS_ADSERVICES_AD_ID,ar.tvplayer.tv.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000097', 144, '1.15.0', 26,
   'https://github.com/oxyroid/M3UAndroid/releases/download/v1.15.0/1.15.0_arm64-v8a.apk',
   '5a3fe9104447bb8241c540705ee3a5be5ae01e6610201ceb9fe9360848421883', 15500800,
   '49545adef6b5b670f35249e02ead730971f2f8b4b9fedde1f8faf6b499edd747', 'M3U',
   '{android.permission.INTERNET,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_WIFI_STATE,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.ACCESS_NETWORK_STATE,android.permission.POST_NOTIFICATIONS,android.permission.WAKE_LOCK,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.WRITE_EXTERNAL_STORAGE,com.android.providers.tv.permission.WRITE_EPG_DATA,android.permission.READ_EXTERNAL_STORAGE,android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,android.permission.RECEIVE_BOOT_COMPLETED,com.android.providers.tv.permission.READ_EPG_DATA,com.m3u.smartphone.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000098', 30, '1.2.8', 25,
   'https://github.com/Davidona/StreamVault-IPTV/releases/download/v1.2.8/StreamVault-1.2.8.apk',
   '4de34f143549c8013c403659dc059fe8ce7849d299f3571436b9da4eaae9fb08', 60295949,
   'c248b65f3ef3ac2b61c6b21e6129fb1396924a015b6bef21566aced827bf4f4d', 'StreamVault',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.POST_NOTIFICATIONS,android.permission.REQUEST_INSTALL_PACKAGES,com.android.providers.tv.permission.READ_EPG_DATA,com.android.providers.tv.permission.WRITE_EPG_DATA,android.permission.BIND_TV_INPUT,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.RUN_USER_INITIATED_JOBS,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.SCHEDULE_EXACT_ALARM,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.WAKE_LOCK,com.streamvault.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft')
) as v (app_id, version_code, version_name, min_sdk, apk_url, file_sha256, file_size,
        cert_sha256, apk_label, permissions, scan_status, status)
where exists (select 1 from public.apps a where a.id = v.app_id::uuid);

-- Short codes from the same allocator the ingest pipeline uses.
select public.allocate_short_code('app', id)
from public.apps
where id::text like '5eed0001-%' and short_code is null
order by id;
