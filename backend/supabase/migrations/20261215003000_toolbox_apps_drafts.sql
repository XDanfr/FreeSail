-- 12 more TV apps as UNCLAIMED listings, picked from the TROYPOINT Toolbox list
-- (troypoint.com/troypoint-toolboxbak). Only apps the Toolbox links to on the
-- developer's own domain, GitHub releases or F-Droid were considered; the APKs
-- were downloaded from those sources, never from the Toolbox's re-hosts
-- (MediaFire, catbox, Dropbox, APKPure and the like). Where the Toolbox linked an
-- old release, the current official release is used instead.
--
-- Every value was read on 2026-12-15 (aapt2 + apksigner) from the exact APK at
-- apk_url. All have one signer and a leanback (TV) launcher entry. The IPTV
-- players carry no playlist URLs except example.com placeholders. Icons and
-- banners come from the APKs.
--
-- Left out from that list (see docs/catalog/candidates-to-100.md): duplicates
-- already listed; re-hosted APKs; streaming aggregators (left to community
-- posts); Premium TV Launcher and ReVanced Manager (no TV launcher entry);
-- APKTime (debug-signed); "App Cloner" (dev.app.cloosi) and App Virtualizer
-- (not the real App Cloner package or signer).
--
-- Unversioned apk_url (the file changes in place on update; a new version has
-- to be posted when it does): Surfshark, Wiseplay, PiqoTV Player, Monitor Dot.
--
-- They start as hidden DRAFTS with scan_status 'pending' for the VirusTotal
-- scan job. A later migration publishes the ones that come back clean.

create temporary table new_apps (like public.apps including defaults) on commit drop;
insert into new_apps
  (id, package_name, cert_sha256, name, description, tags, developer_name,
   status, source_type, source_url, icon_url, cover_url)
values
  ('5eed0001-0000-4000-8000-000000000099', 'com.surfshark.vpnclient.android', '4a0dc39f29beeeed408f8c33acbb3b18c14eac24a76208aa566e5cab8f3e3726', 'Surfshark',
   'VPN app with a TV interface, WireGuard and OpenVPN support, and split tunneling. Needs a paid Surfshark subscription.',
   '{vpn,network}', 'Surfshark', 'draft', 'apk_url', 'https://surfshark.com/download/android',
   '/storage/v1/object/public/app-images/seed/com.surfshark.vpnclient.android.png', '/storage/v1/object/public/app-images/seed/banners/com.surfshark.vpnclient.android.png'),

  ('5eed0001-0000-4000-8000-000000000100', 'com.smartwave.wavetvplayer', 'e2b7413ee0fd05c320b0f6ee04d10649390edce1ea060edc480cd775a483a24a', 'WAVEO',
   'IPTV player built for TV, for M3U playlists and Xtream accounts you provide. No channels are included.',
   '{live tv,video,player}', 'Smartwave Tech', 'draft', 'github', 'https://github.com/sm4rtw4v3t3ch/WAVEO',
   '/storage/v1/object/public/app-images/seed/com.smartwave.wavetvplayer.png', '/storage/v1/object/public/app-images/seed/banners/com.smartwave.wavetvplayer.png'),

  ('5eed0001-0000-4000-8000-000000000101', 'com.dcsapp.iptv', '97b94044b324ade7809745a2acb1bfa73c14304db472e13fb98cc36c5cc9b1ec', 'NexTv',
   'IPTV player for TV boxes, for playlists and accounts you provide, with a program guide. No channels are included.',
   '{live tv,video,player}', 'DCS', 'draft', 'github', 'https://github.com/nextv-apps/android-tv',
   '/storage/v1/object/public/app-images/seed/com.dcsapp.iptv.png', '/storage/v1/object/public/app-images/seed/banners/com.dcsapp.iptv.png'),

  ('5eed0001-0000-4000-8000-000000000102', 'com.wiseplay', '5add9afa0d9b7e2c0009082a31fb6a87d89a957d02771b1a1276a8362f322e32', 'Wiseplay',
   'Video player for your own files, links and playlists, with a TV layout. No content is included.',
   '{video,player}', 'Mulgoi', 'draft', 'apk_url', 'https://wiseplay.tv',
   '/storage/v1/object/public/app-images/seed/com.wiseplay.png', '/storage/v1/object/public/app-images/seed/banners/com.wiseplay.png'),

  ('5eed0001-0000-4000-8000-000000000103', 'com.piqotv.playercompose', 'a8b5439ddec9186229ea87bc937335d936d1195bbf7470a182344ea88b07d419', 'PiqoTV Player',
   'IPTV player for M3U playlists and accounts you provide. No channels are included.',
   '{live tv,video,player}', 'PiqoTV', 'draft', 'apk_url', 'https://piqotv.com',
   '/storage/v1/object/public/app-images/seed/com.piqotv.playercompose.png', '/storage/v1/object/public/app-images/seed/banners/com.piqotv.playercompose.png'),

  ('5eed0001-0000-4000-8000-000000000104', 'app.lumoslabs.chillhub', '4b3516cff97db09dbaa159b0a59deea25dc80a75c2b697c1cb3090c98be252d0', 'ChillHub',
   'Home screen launcher for Android TV with a clean, customizable layout.',
   '{launcher,home screen}', 'LumosLabs', 'draft', 'github', 'https://github.com/AppleChillVibez/ChillHub',
   '/storage/v1/object/public/app-images/seed/app.lumoslabs.chillhub.png', '/storage/v1/object/public/app-images/seed/banners/app.lumoslabs.chillhub.png'),

  ('5eed0001-0000-4000-8000-000000000105', 'com.amazon.tv.leanbacklauncher', '567b25bac986afcc6a42ae40a72f7d1d20f750a79b41a12d71e35121e2f70ceb', 'Leanback on Fire',
   'The classic Android TV home screen, reworked so it also runs on Fire TV and other boxes, with extra settings. Not made by Amazon or Google.',
   '{launcher,home screen}', 'tsynik', 'draft', 'github', 'https://github.com/tsynik/LeanbackLauncher',
   '/storage/v1/object/public/app-images/seed/com.amazon.tv.leanbacklauncher.png', '/storage/v1/object/public/app-images/seed/banners/com.amazon.tv.leanbacklauncher.png'),

  ('5eed0001-0000-4000-8000-000000000106', 'io.gh.reisxd.tizentube.cobalt', '378ea3935af1b95c32f6ce193f4ff7f420cdc2d7160c8c866d28d6a91042ec9a', 'TizenTube',
   'YouTube client for TV that skips ads and sponsored segments, built on the Cobalt engine. Open source; not affiliated with YouTube or Google.',
   '{video,ad-free}', 'reisxd', 'draft', 'github', 'https://github.com/reisxd/TizenTubeCobalt',
   '/storage/v1/object/public/app-images/seed/io.gh.reisxd.tizentube.cobalt.png', '/storage/v1/object/public/app-images/seed/banners/io.gh.reisxd.tizentube.cobalt.png'),

  ('5eed0001-0000-4000-8000-000000000107', 'com.aurora.store', '4c626157ad02bda3401a7263555f68a79663fc3e13a4d4369a12570941aa280f', 'Aurora Store',
   'Open-source client for installing and updating apps from the Google Play catalog without Google services. Not affiliated with Google.',
   '{tools}', 'Aurora OSS', 'draft', 'apk_url', 'https://auroraoss.com',
   '/storage/v1/object/public/app-images/seed/com.aurora.store.png', '/storage/v1/object/public/app-images/seed/banners/com.aurora.store.png'),

  ('5eed0001-0000-4000-8000-000000000108', 'news.androidtv.launchonboot', '60af311220c2a543d1a79305ee00bcfcb397409eb1591589286ac5ee642d3a9d', 'Launch on Boot',
   'Opens the app you choose when the TV turns on, instead of the home screen. Open source.',
   '{tools}', 'Android TV News', 'draft', 'apk_url', 'https://f-droid.org/packages/news.androidtv.launchonboot/',
   '/storage/v1/object/public/app-images/seed/news.androidtv.launchonboot.png', '/storage/v1/object/public/app-images/seed/banners/news.androidtv.launchonboot.png'),

  ('5eed0001-0000-4000-8000-000000000109', 'com.omnisoft.vpndot', 'c590e029b3cf86e196cf51fd5a8a58170b5991ebc83896c4284de98e60fd9224', 'Monitor Dot',
   'Shows a small colored dot on screen with your VPN status, so you can tell at a glance whether it is connected.',
   '{vpn,tools}', 'Omnisoft', 'draft', 'apk_url', 'https://monitordot.com',
   '/storage/v1/object/public/app-images/seed/com.omnisoft.vpndot.png', null),

  ('5eed0001-0000-4000-8000-000000000110', 'dev.projectivy.blueprint.app', '6344d0c81081067b11bc64a37a0df56f0c8055645be279547f0484e50e57383f', 'Projectivy Icon Pack',
   'Icon pack for Projectivy Launcher, with matching icons for many TV apps.',
   '{launcher}', 'SicMundus', 'draft', 'github', 'https://github.com/SicMundus86/ProjectivyIconPack',
   '/storage/v1/object/public/app-images/seed/dev.projectivy.blueprint.app.png', '/storage/v1/object/public/app-images/seed/banners/dev.projectivy.blueprint.app.png');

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
  ('5eed0001-0000-4000-8000-000000000099', 310053246, '3.40.0', 23,
   'https://downloads.surfshark.com/android/Surfshark.apk',
   '9606035c1461831f6c3b4b421613be3faacf4f1d50b4656d6a0cd0696f26f8b8', 156574647,
   '4a0dc39f29beeeed408f8c33acbb3b18c14eac24a76208aa566e5cab8f3e3726', 'Surfshark',
   '{android.permission.INTERNET,android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.ACCESS_FINE_LOCATION,android.permission.ACCESS_COARSE_LOCATION,android.permission.ACCESS_BACKGROUND_LOCATION,android.permission.FOREGROUND_SERVICE,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.REQUEST_DELETE_PACKAGES,android.permission.WAKE_LOCK,android.permission.READ_EXTERNAL_STORAGE,android.permission.POST_NOTIFICATIONS,android.permission.ANSWER_PHONE_CALLS,android.permission.MANAGE_OWN_CALLS,android.permission.RECORD_AUDIO,android.permission.READ_PHONE_NUMBERS,android.permission.READ_PHONE_STATE,android.permission.READ_CONTACTS,android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED,android.permission.FOREGROUND_SERVICE_SPECIAL_USE,android.permission.FOREGROUND_SERVICE_PHONE_CALL,android.permission.FOREGROUND_SERVICE_MICROPHONE,android.permission.QUERY_ALL_PACKAGES,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.MANAGE_EXTERNAL_STORAGE,com.google.android.providers.gsf.permission.READ_GSERVICES,com.google.android.providers.gsf.permission.WRITE_GSERVICES,android.permission.ACCESS_MOCK_LOCATION,android.permission.SCHEDULE_EXACT_ALARM,android.permission.SYSTEM_ALERT_WINDOW,android.permission.READ_SMS,android.permission.RECEIVE_SMS,com.android.vending.BILLING,android.permission.MODIFY_AUDIO_SETTINGS,android.permission.BROADCAST_CLOSE_SYSTEM_DIALOGS,com.google.android.c2dm.permission.RECEIVE,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.google.android.gms.permission.AD_ID,android.permission.ACCESS_ADSERVICES_ATTRIBUTION,android.permission.ACCESS_ADSERVICES_AD_ID,com.samsung.android.mapsagent.permission.READ_APP_INFO,com.huawei.appmarket.service.commondata.permission.GET_COMMON_DATA,com.surfshark.vpnclient.android.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,com.android.vending.CHECK_LICENSE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000100', 130, '2.3.2', 26,
   'https://github.com/sm4rtw4v3t3ch/WAVEO/releases/download/2.3.2/waveo-tv-2.3.2.apk',
   'f50625d5e3fbd45763fa2a5b1dad38ee28cd141443d4432399ca1d46eb75b719', 43322797,
   'e2b7413ee0fd05c320b0f6ee04d10649390edce1ea060edc480cd775a483a24a', 'WAVEO',
   '{android.permission.REQUEST_INSTALL_PACKAGES,android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.READ_EXTERNAL_STORAGE,android.permission.READ_MEDIA_IMAGES,android.permission.READ_MEDIA_VISUAL_USER_SELECTED,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.WAKE_LOCK,com.android.providers.tv.permission.WRITE_EPG_DATA,android.permission.RECORD_AUDIO,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.REORDER_TASKS,android.permission.SYSTEM_ALERT_WINDOW,android.permission.SCHEDULE_EXACT_ALARM,android.permission.POST_NOTIFICATIONS,com.android.vending.BILLING,com.google.android.c2dm.permission.RECEIVE,com.google.android.gms.permission.AD_ID,android.permission.ACCESS_ADSERVICES_ATTRIBUTION,android.permission.ACCESS_ADSERVICES_AD_ID,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.google.android.providers.gsf.permission.READ_GSERVICES,com.android.providers.tv.permission.READ_EPG_DATA,com.smartwave.wavetvplayer.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000101', 403050009, '3.5.0-rev9-tv-boxes', 24,
   'https://github.com/nextv-apps/android-tv/releases/download/v3.5.0-rev9/tv-other-release.apk',
   '9fa0b0477d690cb3a0e8ad4086eafc36628601c5c1187590e9751425629fc2a6', 29275948,
   '97b94044b324ade7809745a2acb1bfa73c14304db472e13fb98cc36c5cc9b1ec', 'NexTv',
   '{android.permission.FOREGROUND_SERVICE,android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.RECORD_AUDIO,com.android.vendor.BILLING,com.android.providers.tv.permission.WRITE_EPG_DATA,android.permission.WAKE_LOCK,android.permission.RECEIVE_BOOT_COMPLETED,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.google.android.gms.permission.AD_ID,com.android.vending.BILLING,com.google.android.providers.gsf.permission.READ_GSERVICES,com.dcsapp.iptv.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,android.permission.ACCESS_ADSERVICES_ATTRIBUTION,android.permission.ACCESS_ADSERVICES_AD_ID}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000102', 4231, '8.7.3-tv', 23,
   'https://static.wiseplay.tv/files/wiseplay-tv-latest.apk',
   '5a7d6e5e1b52a906ca304c383cc5c5c633ce1bf90b55ac1b0d32168822069c1e', 43864906,
   '5add9afa0d9b7e2c0009082a31fb6a87d89a957d02771b1a1276a8362f322e32', 'Wiseplay',
   '{android.permission.RECORD_AUDIO,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.INTERNET,android.permission.READ_EXTERNAL_STORAGE,android.permission.READ_MEDIA_VIDEO,android.permission.READ_MEDIA_VISUAL_USER_SELECTED,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.BLUETOOTH,android.permission.BLUETOOTH_ADMIN,android.permission.CHANGE_WIFI_STATE,android.permission.ACCESS_COARSE_LOCATION,android.permission.ACCESS_FINE_LOCATION,android.permission.WAKE_LOCK,com.google.android.gms.permission.AD_ID,com.google.android.c2dm.permission.RECEIVE,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.wiseplay.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000103', 65, '1.5.0', 28,
   'https://dl.piqotv.com/androidtv/piqotv-v8a.apk',
   '90be47caca3c74021c311372ef3d8cfe5a2339528d764180bb94842768ca97b3', 87312061,
   'a8b5439ddec9186229ea87bc937335d936d1195bbf7470a182344ea88b07d419', 'PiqoTV Player',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.WAKE_LOCK,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.FOREGROUND_SERVICE,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.google.android.gms.permission.AD_ID,android.permission.ACCESS_ADSERVICES_ATTRIBUTION,android.permission.ACCESS_ADSERVICES_AD_ID,com.google.android.providers.gsf.permission.READ_GSERVICES,com.piqotv.playercompose.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,android.permission.CAMERA}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000104', 66, '1.5.0', 24,
   'https://github.com/AppleChillVibez/ChillHub/releases/download/v1.5.0-66/chillhub.apk',
   'b91a960febf918bc54ad4f7aef5463980956b7c6f1fe93435f7db1f9cc2afb5f', 7274187,
   '4b3516cff97db09dbaa159b0a59deea25dc80a75c2b697c1cb3090c98be252d0', 'ChillHub',
   '{android.permission.REQUEST_INSTALL_PACKAGES,android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.QUERY_ALL_PACKAGES,android.permission.REQUEST_DELETE_PACKAGES,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.PACKAGE_USAGE_STATS,android.permission.READ_TV_LISTINGS,com.android.providers.tv.permission.READ_EPG_DATA,com.android.providers.tv.permission.WRITE_EPG_DATA,android.permission.WAKE_LOCK,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.google.android.gms.permission.AD_ID,android.permission.ACCESS_ADSERVICES_ATTRIBUTION,android.permission.ACCESS_ADSERVICES_AD_ID,app.lumoslabs.chillhub.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000105', 63, '1.63', 22,
   'https://github.com/tsynik/LeanbackLauncher/releases/download/v1.63/LeanbackOnFire_v1.63-release.apk',
   '98824777eb845204fc82022a88b82dbce9940a802eaa0f55a28b58cdb9e5cacc', 14439946,
   '567b25bac986afcc6a42ae40a72f7d1d20f750a79b41a12d71e35121e2f70ceb', 'LeanbackOnFire',
   '{android.permission.ACCESS_COARSE_LOCATION,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_NOTIFICATIONS,android.permission.ACCESS_WIFI_STATE,android.permission.BIND_APPWIDGET,android.permission.BROADCAST_STICKY,android.permission.CHANGE_COMPONENT_ENABLED_STATE,android.permission.FOREGROUND_SERVICE,android.permission.GET_PACKAGE_SIZE,android.permission.INTERACT_ACROSS_USERS,android.permission.INTERNET,android.permission.MEDIA_CONTENT_CONTROL,android.permission.PACKAGE_USAGE_STATS,android.permission.READ_EXTERNAL_STORAGE,android.permission.REQUEST_DELETE_PACKAGES,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.SET_WALLPAPER_HINTS,android.permission.SET_WALLPAPER,android.permission.SYSTEM_ALERT_WINDOW,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.WRITE_SECURE_SETTINGS,android.permission.WRITE_SETTINGS,com.amazon.tv.leanbacklauncher.recommendations.permission.RECOMMENDATIONS,com.android.providers.tv.permission.READ_EPG_DATA,com.android.providers.tv.permission.WRITE_EPG_DATA,com.google.android.providers.gsf.permission.READ_GSERVICES,android.permission.ACCESS_FINE_LOCATION,android.permission.CHANGE_WIFI_STATE,android.permission.WAKE_LOCK,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.google.android.gms.permission.AD_ID,android.permission.ACCESS_ADSERVICES_ATTRIBUTION,android.permission.ACCESS_ADSERVICES_AD_ID,com.amazon.tv.leanbacklauncher.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000106', 203, '2.0.3', 24,
   'https://github.com/reisxd/TizenTubeCobalt/releases/download/v2.0.3/cobalt-arm64.apk',
   '4e3df211abb243cb06b06ba3676fe62c3d5b59baa47c1a0050cb180b3493e539', 153048724,
   '378ea3935af1b95c32f6ce193f4ff7f420cdc2d7160c8c866d28d6a91042ec9a', 'TizenTube',
   '{android.permission.ACCESS_COARSE_LOCATION,android.permission.ACCESS_NETWORK_STATE,android.permission.CAMERA,android.permission.INTERNET,android.permission.MODIFY_AUDIO_SETTINGS,android.permission.RECORD_AUDIO,android.permission.VIBRATE,android.permission.WAKE_LOCK,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.ACCESS_NETWORK_STATE,android.permission.GET_ACCOUNTS,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.QUERY_ALL_PACKAGES,android.permission.GET_TASKS,com.google.android.gms.permission.AD_ID}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000107', 65, '4.6.4', 21,
   'https://auroraoss.com/downloads/AuroraStore/Release/AuroraStore-4.6.4.apk',
   '3b7e872bd430a93dc02cbf69fe684a55907d50096b3a38b66f129d547e326862', 7431013,
   '4c626157ad02bda3401a7263555f68a79663fc3e13a4d4369a12570941aa280f', 'Aurora Store',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.QUERY_ALL_PACKAGES,android.permission.INSTALL_PACKAGES,android.permission.DELETE_PACKAGES,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.REQUEST_DELETE_PACKAGES,android.permission.ENFORCE_UPDATE_OWNERSHIP,android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION,android.permission.POST_NOTIFICATIONS,android.permission.USE_CREDENTIALS,android.permission.WAKE_LOCK,android.permission.RECEIVE_BOOT_COMPLETED,com.aurora.store.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,moe.shizuku.manager.permission.API_V23}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000108', 12, '1.1.3', 21,
   'https://f-droid.org/repo/news.androidtv.launchonboot_12.apk',
   '13c4be477f63d1507fa77622e7c65ea3688d2141db85fd1e069c59ec9ea2790a', 3451244,
   '60af311220c2a543d1a79305ee00bcfcb397409eb1591589286ac5ee642d3a9d', 'Launch on Boot',
   '{android.permission.RECEIVE_BOOT_COMPLETED}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000109', 1252, '1.252', 23,
   'https://monitordot.com/monitordotagtv.apk',
   'be14c79015ac2002788c6565fafc0e46110fa663b5101465f9959fa8007a5634', 1251010,
   'c590e029b3cf86e196cf51fd5a8a58170b5991ebc83896c4284de98e60fd9224', 'Monitor Dot',
   '{android.permission.INTERNET,android.permission.ACCESS_WIFI_STATE,android.permission.ACCESS_NETWORK_STATE,android.permission.POST_NOTIFICATIONS,android.permission.WAKE_LOCK,android.permission.SYSTEM_ALERT_WINDOW,android.permission.SYSTEM_ERROR_WINDOW,android.permission.FOREGROUND_SERVICE,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.SCHEDULE_EXACT_ALARM,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000110', 119, '1.1.9', 21,
   'https://github.com/SicMundus86/ProjectivyIconPack/releases/download/1.1.9/Projectivy_Icon_Pack_1.1.9.apk',
   'c3343564f6ff7a5ab51542a086f52820997fadbf26d947c1d30c3ef7bdad2d83', 17139097,
   '6344d0c81081067b11bc64a37a0df56f0c8055645be279547f0484e50e57383f', 'Projectivy Icon Pack',
   '{com.android.vending.BILLING,android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.READ_EXTERNAL_STORAGE,com.android.vending.CHECK_LICENSE,android.permission.WRITE_SETTINGS,android.permission.ACCESS_WIFI_STATE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.SET_WALLPAPER,android.permission.SET_WALLPAPER_HINTS,android.permission.WAKE_LOCK,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.VIBRATE,android.permission.POST_NOTIFICATIONS,android.permission.FOREGROUND_SERVICE,dev.projectivy.blueprint.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft')
) as v (app_id, version_code, version_name, min_sdk, apk_url, file_sha256, file_size,
        cert_sha256, apk_label, permissions, scan_status, status)
where exists (select 1 from public.apps a where a.id = v.app_id::uuid);

-- Short codes from the same allocator the ingest pipeline uses.
select public.allocate_short_code('app', id)
from public.apps
where id::text like '5eed0001-%' and short_code is null
order by id;
