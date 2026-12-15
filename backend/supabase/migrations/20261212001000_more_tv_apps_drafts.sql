-- 59 more Android TV apps as UNCLAIMED listings (owner_id NULL), added the
-- same way as 20261210001000_popular_apps.sql. Candidates: docs/catalog/candidates-to-100.md,
-- the Awesome-Android-TV-FOSS-Apps list, and F-Droid/IzzyOnDroid apps that mention TV.
--
-- Every value was read on 2026-12-12 by the FreeSail worker (/inspect: aapt2 +
-- apksigner) from the exact official APK at apk_url. All have one signer and a
-- leanback (TV) launcher entry. Icons and banners come from those APKs (vector
-- icons are rendered to PNG) and live in supabase/seed-images/seed/.
--
-- They start as hidden DRAFTS with scan_status 'pending': the scan job
-- (private.request_scans / claim_scan) sends each file to VirusTotal. The next
-- migration publishes only the ones that came back clean.
--
-- Apps whose package is already listed are skipped.

create temporary table new_apps (like public.apps including defaults) on commit drop;
insert into new_apps
  (id, package_name, cert_sha256, name, description, tags, developer_name,
   status, source_type, source_url, icon_url, cover_url)
values
  ('5eed0001-0000-4000-8000-000000000037', 'com.stremio.one', '7e6a979c968f771e3fbcf2c2e8718ce61e708d87caf91fc13e2d4c19a8022c6b', 'Stremio',
   'Media center that keeps your library, watch progress and add-ons in one place, synced across devices. What you can watch depends on the add-ons you choose.',
   '{media,video}', 'Stremio', 'draft', 'apk_url', 'https://www.stremio.com/downloads',
   '/storage/v1/object/public/app-images/seed/com.stremio.one.png', '/storage/v1/object/public/app-images/seed/banners/com.stremio.one.png'),

  ('5eed0001-0000-4000-8000-000000000038', 'tv.emby.embyatv', '7aa70c91a0852372a4f2cde427fa3ca5b7adc3dae42f21d6575cc378018130c9', 'Emby for Android TV',
   'Official Android TV app for Emby. Browse and play the movies, shows and music on your own Emby server. Some features need Emby Premiere.',
   '{media,video,music}', 'Emby', 'draft', 'apk_url', 'https://emby.media/emby-for-android-tv.html',
   '/storage/v1/object/public/app-images/seed/tv.emby.embyatv.png', '/storage/v1/object/public/app-images/seed/banners/tv.emby.embyatv.png'),

  ('5eed0001-0000-4000-8000-000000000039', 'com.futo.platformplayer', 'ef81eda98f617f7f1707d80509f28dae4e50f56e41e077eb3024d9c9072d074e', 'Grayjay',
   'Follow creators across several video platforms in one app, with subscriptions and history kept on your device. Source-available, made by FUTO; not affiliated with the platforms it supports.',
   '{video}', 'FUTO', 'draft', 'apk_url', 'https://grayjay.app',
   '/storage/v1/object/public/app-images/seed/com.futo.platformplayer.png', null),

  ('5eed0001-0000-4000-8000-000000000040', 'com.retroarch.aarch64', 'd7a5eab30902c9b2775af6fb4eac2d294a64634fb47dd1382bc3ac5bf669982e', 'RetroArch (64-bit)',
   'The 64-bit build of RetroArch for newer TV boxes: dozens of emulators and game engines in one app, with controller support and shaders. Bring your own legally obtained games; none are included.',
   '{games,emulator,retro}', 'Libretro', 'draft', 'apk_url', 'https://www.retroarch.com/?page=platforms',
   '/storage/v1/object/public/app-images/seed/com.retroarch.aarch64.png', '/storage/v1/object/public/app-images/seed/banners/com.retroarch.aarch64.png'),

  ('5eed0001-0000-4000-8000-000000000041', 'org.pegasus_frontend.android', '99ea1ec9971be91de245778dfb3c5cdde835243bde274fc1236c1cae54b27a78', 'Pegasus Frontend',
   'Open-source game launcher that gathers your emulators and games into one themeable library you browse with a controller. Can be set as the home screen. No games are included.',
   '{games,retro,launcher}', 'Mátyás Mustoha', 'draft', 'github', 'https://github.com/mmatyas/pegasus-frontend',
   '/storage/v1/object/public/app-images/seed/org.pegasus_frontend.android.png', '/storage/v1/object/public/app-images/seed/banners/org.pegasus_frontend.android.png'),

  ('5eed0001-0000-4000-8000-000000000042', 'org.azahar_emu.azahar', '5ba2563e0d13fae2aba067d1c230cd1c863a93005c10d648ce5b331792aa0af1', 'Azahar',
   'Open-source Nintendo 3DS emulator that continues the Citra project, with controller support. Needs a fairly powerful TV box. Bring your own legally obtained games; none are included.',
   '{games,emulator}', 'Azahar Emulator Project', 'draft', 'github', 'https://github.com/azahar-emu/azahar',
   '/storage/v1/object/public/app-images/seed/org.azahar_emu.azahar.png', null),

  ('5eed0001-0000-4000-8000-000000000043', 'com.xstreaming', '43acc2ee39cc1014c1396f556288f505ba11727236d5ae7b7e4231c19d8c0531', 'XStreaming',
   'Stream games from your own Xbox console over your home network, or use Xbox Cloud Gaming with an eligible subscription. Open source; not affiliated with Microsoft or Xbox.',
   '{games,remote-play}', 'Geocld', 'draft', 'github', 'https://github.com/Geocld/XStreaming',
   '/storage/v1/object/public/app-images/seed/com.xstreaming.png', null),

  ('5eed0001-0000-4000-8000-000000000044', 'com.privateinternetaccess.android', '8b6ae2b9b06f4d1817fd3f846f88e440dd431a3f46620bdd4a152b70fc9089a2', 'Private Internet Access',
   'Open-source VPN app with a TV interface and WireGuard and OpenVPN support. Needs a paid Private Internet Access subscription.',
   '{vpn,network}', 'Private Internet Access', 'draft', 'apk_url', 'https://www.privateinternetaccess.com/download/android-vpn-app',
   '/storage/v1/object/public/app-images/seed/com.privateinternetaccess.android.png', '/storage/v1/object/public/app-images/seed/banners/com.privateinternetaccess.android.png'),

  ('5eed0001-0000-4000-8000-000000000045', 'com.lonelycatgames.Xplore', 'd46cd5fa44ae52141346da0e2c21d0cea7c6e0587b1ee5ad121d909031efec57', 'X-plore File Manager',
   'Dual-pane file manager that works well with a remote. Browse internal, USB and network storage (SMB, FTP) and install APK files. Some extras need a paid licence.',
   '{files,tools}', 'Lonely Cat Games', 'draft', 'apk_url', 'https://www.lonelycatgames.com/apps/xplore',
   '/storage/v1/object/public/app-images/seed/com.lonelycatgames.Xplore.webp', '/storage/v1/object/public/app-images/seed/banners/com.lonelycatgames.Xplore.png'),

  ('5eed0001-0000-4000-8000-000000000046', 'dev.dworks.apps.anexplorer', '67016069e9d0dfa00ae36f8bb5ae1487b6665f317f0d44cb30227fcbce975680', 'AnExplorer',
   'File manager with a TV layout. Browse internal and USB storage and network shares, and manage installed apps.',
   '{files,tools}', 'DWorks', 'draft', 'apk_url', 'https://anexplorer.io/download/android',
   '/storage/v1/object/public/app-images/seed/dev.dworks.apps.anexplorer.png', null),

  ('5eed0001-0000-4000-8000-000000000047', 'org.moonfin.androidtv', '7d00411fa20a6fb82c0eddffb73daa91a101dbe5ccfb9387b720e836cf71d7a1', 'Moonfin',
   'Open-source Jellyfin client with a modern TV interface. Browse and play the movies, shows and music on your own Jellyfin server.',
   '{media,video,music}', 'Moonfin', 'draft', 'github', 'https://github.com/Moonfin-Client/Moonfin-Core',
   '/storage/v1/object/public/app-images/seed/org.moonfin.androidtv.png', '/storage/v1/object/public/app-images/seed/banners/org.moonfin.androidtv.png'),

  ('5eed0001-0000-4000-8000-000000000048', 'InfinityLoop1309.NewPipeEnhanced', 'dec73429ce2563275f5ed19825e44652b32b363a46f38bdff9ad6dcde4842d88', 'PipePipe',
   'Open-source NewPipe fork for watching videos from several sites without an account, with SponsorBlock built in. Not affiliated with the sites it supports.',
   '{video,music}', 'InfinityLoop1308', 'draft', 'github', 'https://github.com/InfinityLoop1308/PipePipe',
   '/storage/v1/object/public/app-images/seed/InfinityLoop1309.NewPipeEnhanced.png', '/storage/v1/object/public/app-images/seed/banners/InfinityLoop1309.NewPipeEnhanced.png'),

  ('5eed0001-0000-4000-8000-000000000049', 'dev.anilbeesetti.nextplayer', 'd37cabf3676cf58224fb242c8dd209129d05880379295faaa6d0fb607bec131b', 'Next Player',
   'Simple open-source video player for files on your TV and USB drives, with subtitle, audio track and playback speed controls. No ads.',
   '{video,player}', 'anilbeesetti', 'draft', 'github', 'https://github.com/anilbeesetti/nextplayer',
   '/storage/v1/object/public/app-images/seed/dev.anilbeesetti.nextplayer.webp', null),

  ('5eed0001-0000-4000-8000-000000000050', 'com.v2ray.ang', 'b7dc883e7678d6c618569e48a1c8c267a134a75f8bcb763510c8bffb3b90b077', 'v2rayNG',
   'Open-source client for V2Ray and Xray proxy servers (VMess, VLESS, Trojan, Shadowsocks). Import a server you run or one from your provider.',
   '{vpn,network}', '2dust', 'draft', 'github', 'https://github.com/2dust/v2rayNG',
   '/storage/v1/object/public/app-images/seed/com.v2ray.ang.png', '/storage/v1/object/public/app-images/seed/banners/com.v2ray.ang.png'),

  ('5eed0001-0000-4000-8000-000000000051', 'com.looker.droidify', 'ed8859c55af311162658b94af982b9f091dcd27628d4de3486d1217ebf3c9935', 'Droid-ify',
   'Clean, fast client for F-Droid and other F-Droid-style repositories. Browse, install and update open-source apps without an account.',
   '{tools}', 'Droid-ify', 'draft', 'github', 'https://github.com/Droid-ify/client',
   '/storage/v1/object/public/app-images/seed/com.looker.droidify.png', null),

  ('5eed0001-0000-4000-8000-000000000052', 'com.overdevs.at4k', 'bfc84ab1296c72653ebca20a2f4cd293bc342a67dd4c61df931edfbad5271685', 'AT4K Launcher',
   'Lightweight, ad-free home screen for Android TV and Google TV. Arrange your apps the way you like, with no sponsored rows.',
   '{launcher}', 'avadhesh18', 'draft', 'github', 'https://github.com/avadhesh18/at4k',
   '/storage/v1/object/public/app-images/seed/com.overdevs.at4k.png', '/storage/v1/object/public/app-images/seed/banners/com.overdevs.at4k.png'),

  ('5eed0001-0000-4000-8000-000000000053', 'app.flicky', '4aed2f691df64a7b0fea25a6b8c80183c6dc520e049dac0178defa1d6472228f', 'Flicky',
   'F-Droid client made for wide screens and remotes. Browse, install and update open-source apps from F-Droid-style repositories without an account.',
   '{tools}', 'mlm-games', 'draft', 'github', 'https://github.com/mlm-games/flicky',
   '/storage/v1/object/public/app-images/seed/app.flicky.webp', '/storage/v1/object/public/app-images/seed/banners/app.flicky.png'),

  ('5eed0001-0000-4000-8000-000000000054', 'com.s0und.s0undtv', '3561f1eb70818c4628b6c7e4096c653e1ace29f1822bf6de6eb080a9c8b4b632', 'S0undTV',
   'Open-source Twitch client built for the remote, with chat beside the stream and low-latency playback. Not affiliated with Twitch.',
   '{video}', 'S0und', 'draft', 'github', 'https://github.com/S0und/S0undTV',
   '/storage/v1/object/public/app-images/seed/com.s0und.s0undtv.webp', '/storage/v1/object/public/app-images/seed/banners/com.s0und.s0undtv.png'),

  ('5eed0001-0000-4000-8000-000000000055', 'io.github.virresh.matvt', '3c89a9e9c6b9ae61b16a5710e54ae3521e4df8fc9a0251cb79356ddf52461c6c', 'Mouse Toggle (MATVT)',
   'Adds a mouse pointer you move with the remote, for apps that were not made for TV. Open source; needs the accessibility permission to work.',
   '{tools}', 'virresh', 'draft', 'github', 'https://github.com/virresh/matvt',
   '/storage/v1/object/public/app-images/seed/io.github.virresh.matvt.png', '/storage/v1/object/public/app-images/seed/banners/io.github.virresh.matvt.png'),

  ('5eed0001-0000-4000-8000-000000000056', 'org.litefin.app', '11387d18d7a3cee5fa1ae8d7fa982615744314ecf0b70c99ab18826e2c03a095', 'Litefin',
   'Lightweight open-source Jellyfin client. Browse and play the movies, shows and music on your own Jellyfin server.',
   '{media,video,music}', 'MoazSalem', 'draft', 'github', 'https://github.com/MoazSalem/litefin',
   '/storage/v1/object/public/app-images/seed/org.litefin.app.png', '/storage/v1/object/public/app-images/seed/banners/org.litefin.app.png'),

  ('5eed0001-0000-4000-8000-000000000057', 'com.daigorian.epcltvapp', '5d8bd5d9e03ff57b97000dc34fa4c6eb17092c246b4c3242dc36b016c146b4a7', 'EPGStation Player',
   'Watch live broadcasts and recordings from your own EPGStation recording server (Japanese TV tuner software) on your TV. Open source.',
   '{video,live tv}', 'daig0rian', 'draft', 'github', 'https://github.com/daig0rian/epcltvapp',
   '/storage/v1/object/public/app-images/seed/com.daigorian.epcltvapp.png', '/storage/v1/object/public/app-images/seed/banners/com.daigorian.epcltvapp.png'),

  ('5eed0001-0000-4000-8000-000000000058', 'com.smrtprjcts.atvnotif', '7fdfbf6ccb8a611810dd7ecfec081fac72be24ec71edc2edc1ba13337816fc18', 'Android TV Notifier',
   'Shows notifications sent from your phone, Home Assistant or other tools as pop-ups on your TV, over your home network.',
   '{tools,smart-home}', 'smrtprjcts', 'draft', 'github', 'https://github.com/smrtprjcts/atvnotif',
   '/storage/v1/object/public/app-images/seed/com.smrtprjcts.atvnotif.png', '/storage/v1/object/public/app-images/seed/banners/com.smrtprjcts.atvnotif.png'),

  ('5eed0001-0000-4000-8000-000000000059', 'com.fredrikburmester.streamyfin', '16d9fd71477fa875c7f16a36cb29dd1b64e1084abe95e3093406c54cc26a3dca', 'Streamyfin',
   'Open-source Jellyfin client with a modern interface. Browse and play the movies and shows on your own Jellyfin server. This is the TV build.',
   '{media,video}', 'Streamyfin', 'draft', 'github', 'https://github.com/streamyfin/streamyfin',
   '/storage/v1/object/public/app-images/seed/com.fredrikburmester.streamyfin.png', null),

  ('5eed0001-0000-4000-8000-000000000060', 'org.amnezia.vpn', '735ded9e687ab6b4ebc7b1f93b57f1f07310282167d160e684cfafaaff0d3e94', 'Amnezia VPN',
   'Open-source VPN client for servers you set up yourself (AmneziaWG, WireGuard, OpenVPN, XRay and more), or for the paid Amnezia Premium service. Needs Android 11 or newer.',
   '{vpn,network}', 'Amnezia', 'draft', 'github', 'https://github.com/amnezia-vpn/amnezia-client',
   '/storage/v1/object/public/app-images/seed/org.amnezia.vpn.png', '/storage/v1/object/public/app-images/seed/banners/org.amnezia.vpn.png'),

  ('5eed0001-0000-4000-8000-000000000061', 'app.hiddify.com', '454bf1f622d0fd5ebf93d4ce51fe5d4a93083b710bf2a01480cd570254c73d92', 'Hiddify',
   'Open-source proxy client built on sing-box, with VLESS, VMess, Trojan, Shadowsocks, Hysteria and WireGuard support. Import a config or subscription from your provider.',
   '{vpn,network}', 'Hiddify', 'draft', 'github', 'https://github.com/hiddify/hiddify-app',
   '/storage/v1/object/public/app-images/seed/app.hiddify.com.webp', '/storage/v1/object/public/app-images/seed/banners/app.hiddify.com.png'),

  ('5eed0001-0000-4000-8000-000000000062', 'me.knighthat.kreate', '1bd03a8de5df4dbd7faddb81b9f2aaf55681a584a93d6fb47e9a5ccc736ef7ac', 'Kreate',
   'Open-source music player for your OpenSubsonic server, local files and online music catalogs, with lyrics and playlists. Not affiliated with any streaming service.',
   '{music}', 'knighthat', 'draft', 'github', 'https://github.com/knighthat/Kreate',
   '/storage/v1/object/public/app-images/seed/me.knighthat.kreate.png', '/storage/v1/object/public/app-images/seed/banners/me.knighthat.kreate.png'),

  ('5eed0001-0000-4000-8000-000000000063', 'io.github.aedev.flow', '4322294ed4caa2d4294140095818080ffe8acc1fbe3cdc76107df45c5286be40', 'Flow',
   'Video and music client with local recommendations, background play and no account needed. Your history stays on the device. Not affiliated with the sites it supports.',
   '{video,music}', 'Flow-Tube', 'draft', 'github', 'https://github.com/Flow-Tube/Flow',
   '/storage/v1/object/public/app-images/seed/io.github.aedev.flow.png', null),

  ('5eed0001-0000-4000-8000-000000000064', 'com.voyagerfiles', 'db496277d456751abe8ca6405026337c81a561a134e38d49c8e21fb8f036badf', 'Voyager',
   'File browser for local storage and network drives over SFTP, FTP, SMB and WebDAV, with a clean Material layout.',
   '{files,tools}', 'AlanHuang99', 'draft', 'github', 'https://github.com/AlanHuang99/Voyager',
   '/storage/v1/object/public/app-images/seed/com.voyagerfiles.png', null),

  ('5eed0001-0000-4000-8000-000000000065', 'app.mpvnova.player', 'cbea6185b33252ae753634d5a0635d5d90e4fc0589d3d197efa7d13366f77b4b', 'mpvNova',
   'Fork of the mpv video player built for TV first, with a remote-friendly interface, audio controls and decoder settings. Open source.',
   '{video,player}', 'Laskco', 'draft', 'github', 'https://github.com/Laskco/mpvNova',
   '/storage/v1/object/public/app-images/seed/app.mpvnova.player.png', '/storage/v1/object/public/app-images/seed/banners/app.mpvnova.player.png'),

  ('5eed0001-0000-4000-8000-000000000066', 'io.github.muntashirakon.AppManager', '320c0c0fe8cef873f2b554cb88c837f1512589dcced50c5b25c43c04596760ab', 'App Manager',
   'Open-source app manager: see what each installed app contains, including permissions and trackers, and uninstall, disable or back up apps. Some features need root or ADB.',
   '{tools}', 'Muntashir Al-Islam', 'draft', 'github', 'https://github.com/MuntashirAkon/AppManager',
   '/storage/v1/object/public/app-images/seed/io.github.muntashirakon.AppManager.png', '/storage/v1/object/public/app-images/seed/banners/io.github.muntashirakon.AppManager.png'),

  ('5eed0001-0000-4000-8000-000000000067', 'com.machiav3lli.backup', 'c94f10243c14d57dd69dede61c234bb5e8bb0704d61b45dafe496728ac32f378', 'Neo Backup',
   'Open-source backup tool for your apps and their data, with schedules and encryption. Needs root access.',
   '{tools}', 'NeoApplications', 'draft', 'github', 'https://github.com/NeoApplications/Neo-Backup',
   '/storage/v1/object/public/app-images/seed/com.machiav3lli.backup.png', null),

  ('5eed0001-0000-4000-8000-000000000068', 'com.tachibana.downloader', '9efaf537e2e5be433f32db3e7854e0fb4c79e2942bca43ea32e196bbbb089da8', 'Download Navi',
   'Open-source download manager that splits files into parts for faster downloads, with pause, resume and a download queue.',
   '{tools,files}', 'Tachibana General Laboratories', 'draft', 'github', 'https://github.com/TachibanaGeneralLaboratories/download-navi',
   '/storage/v1/object/public/app-images/seed/com.tachibana.downloader.png', '/storage/v1/object/public/app-images/seed/banners/com.tachibana.downloader.png'),

  ('5eed0001-0000-4000-8000-000000000069', 'github.daneren2005.dsub', '9a5fa60e79e17437923a612be35b6a0041d39177acbb681a518d993e23a4bf91', 'DSub',
   'Open-source client for Subsonic-compatible music servers such as Navidrome and Airsonic. Stream or cache your own music and podcasts.',
   '{music}', 'daneren2005', 'draft', 'github', 'https://github.com/daneren2005/Subsonic',
   '/storage/v1/object/public/app-images/seed/github.daneren2005.dsub.png', null),

  ('5eed0001-0000-4000-8000-000000000070', 'deckers.thibault.aves.libre', 'f4794727e45416d87c487138292b709f11d1cd7dab5584d8c6857d92e066604b', 'Aves',
   'Open-source photo and video gallery with a TV layout, slideshows, maps and detailed metadata for the pictures on your device.',
   '{media,tools}', 'Thibault Deckers', 'draft', 'github', 'https://github.com/deckerst/aves',
   '/storage/v1/object/public/app-images/seed/deckers.thibault.aves.libre.png', '/storage/v1/object/public/app-images/seed/banners/deckers.thibault.aves.libre.png'),

  ('5eed0001-0000-4000-8000-000000000071', 'com.omeda.arc', '93cd0cff69f6df008d0d6c10a20890c6702067e7f2cd0afa61cd01a4cb3d0ae7', 'Arc Launcher',
   'Minimal, ad-free home screen for Android TV, forked from FLauncher, with a Wi-Fi data usage widget and an OLED-friendly screensaver.',
   '{launcher}', 'meddouribadis', 'draft', 'github', 'https://github.com/meddouribadis/arclauncher',
   '/storage/v1/object/public/app-images/seed/com.omeda.arc.png', '/storage/v1/object/public/app-images/seed/banners/com.omeda.arc.png'),

  ('5eed0001-0000-4000-8000-000000000072', 'app.fluffy', '4aed2f691df64a7b0fea25a6b8c80183c6dc520e049dac0178defa1d6472228f', 'Fluffy',
   'Browse and open archive files on your TV with a remote-friendly layout. From the maker of Flicky.',
   '{files,tools}', 'mlm-games', 'draft', 'github', 'https://github.com/mlm-games/Fluffy',
   '/storage/v1/object/public/app-images/seed/app.fluffy.webp', '/storage/v1/object/public/app-images/seed/banners/app.fluffy.png'),

  ('5eed0001-0000-4000-8000-000000000073', 'dev.clombardo.dnsnet', 'd76f6207d8182cdc1ee2dcbfe74db2edf37f36b82d084b017f79fe9f067121e4', 'DNSNet',
   'Open-source DNS filter that blocks ads and trackers across the device using block lists you choose. Works without root.',
   '{network,ad-free}', 't895', 'draft', 'github', 'https://github.com/t895/DNSNet',
   '/storage/v1/object/public/app-images/seed/dev.clombardo.dnsnet.png', '/storage/v1/object/public/app-images/seed/banners/dev.clombardo.dnsnet.png'),

  ('5eed0001-0000-4000-8000-000000000074', 'com.threethan.launcher', '07e74724ec6e8baab50068ae1ca19582de0e2ef70473490c4f278d9d4afd25cb', 'Lightning Launcher',
   'Simple app launcher for Android TV and VR headsets: a clean grid of your apps that you can group and sort.',
   '{launcher}', 'threethan', 'draft', 'github', 'https://github.com/threethan/LightningLauncher',
   '/storage/v1/object/public/app-images/seed/com.threethan.launcher.png', '/storage/v1/object/public/app-images/seed/banners/com.threethan.launcher.png'),

  ('5eed0001-0000-4000-8000-000000000075', 'pan.alexander.tordnscrypt', '1ea09e9062285984ffe8965605edab8b01ed19dfa019c31484a3382accc19ace', 'InviZible Pro',
   'Open-source privacy tool that combines Tor, DNSCrypt and I2P with a firewall, so you can encrypt DNS and route apps through Tor.',
   '{network,vpn}', 'Gedsh', 'draft', 'github', 'https://github.com/Gedsh/InviZible',
   '/storage/v1/object/public/app-images/seed/pan.alexander.tordnscrypt.webp', '/storage/v1/object/public/app-images/seed/banners/pan.alexander.tordnscrypt.png'),

  ('5eed0001-0000-4000-8000-000000000076', 'ar.kevinroberts.nicotind.tv', '5bf701a0ff9a2cd75f279404d2c8b4bf16ed2bb8591709ae2c8560bc557d6bea', 'NicotinD TV',
   'TV player for your own self-hosted NicotinD music server. Browse your library and play music with the remote. Open source.',
   '{music}', 'kevinch3', 'draft', 'github', 'https://github.com/kevinch3/NicotinD',
   '/storage/v1/object/public/app-images/seed/ar.kevinroberts.nicotind.tv.png', '/storage/v1/object/public/app-images/seed/banners/ar.kevinroberts.nicotind.tv.png'),

  ('5eed0001-0000-4000-8000-000000000077', 'com.astroloop.game', '394c5537712d64294494954f89c63a28634347f994754922b17806c2374c2ef9', 'Astro Loop',
   'Open-source roguelike space shooter that is quick to pick up. No ads and no tracking; works with a controller.',
   '{games}', 'PubDeer', 'draft', 'github', 'https://github.com/PubDeer/astro-loop',
   '/storage/v1/object/public/app-images/seed/com.astroloop.game.png', '/storage/v1/object/public/app-images/seed/banners/com.astroloop.game.png'),

  ('5eed0001-0000-4000-8000-000000000078', 'com.craftworks.music', 'e9bb5b8ae10a9bea918b34148d6de6666321660b9cc7e29e29ea81d9133e8d66', 'Chora',
   'Open-source music player for your own Subsonic or Navidrome server, with a TV layout, playlists and radio.',
   '{music}', 'CraftWorksMC', 'draft', 'github', 'https://github.com/CraftWorksMC/Chora',
   '/storage/v1/object/public/app-images/seed/com.craftworks.music.png', null),

  ('5eed0001-0000-4000-8000-000000000079', 'com.porter.tvremote', '4e2335afa65e6a6f0b42a30ef91f32fcad61c95d8ae153696f3293fdf8cbf563', 'TV Remote',
   'Install on your TV, then use any phone''s web browser as a remote and keyboard. No phone app or account needed. Open source.',
   '{tools}', 'Legvan', 'draft', 'github', 'https://github.com/Legvan/tv-remote',
   '/storage/v1/object/public/app-images/seed/com.porter.tvremote.png', '/storage/v1/object/public/app-images/seed/banners/com.porter.tvremote.png'),

  ('5eed0001-0000-4000-8000-000000000080', 'com.weenas.castbay', 'a33fd34b57c7320068ccbcc2a5ee0c58e6112288048a80e609c98bc68a753d8d', 'CastBay',
   'Receive AirPlay and DLNA casts from your phone or computer on your TV. Open source; not affiliated with Apple.',
   '{media,tools}', 'weenas', 'draft', 'github', 'https://github.com/weenas/castbay',
   '/storage/v1/object/public/app-images/seed/com.weenas.castbay.png', '/storage/v1/object/public/app-images/seed/banners/com.weenas.castbay.png'),

  ('5eed0001-0000-4000-8000-000000000081', 'de.yaacc', '30c0301ac2ab2843cfef5366e3da09fc0f9bd8a94a28beebeaaa5f90f9484d14', 'YAACC',
   'Open-source UPnP/DLNA media player and controller: play music, videos and photos from media servers on your home network.',
   '{media,tools}', 'tobexyz', 'draft', 'github', 'https://github.com/tobexyz/yaacc-code',
   '/storage/v1/object/public/app-images/seed/de.yaacc.png', '/storage/v1/object/public/app-images/seed/banners/de.yaacc.png'),

  ('5eed0001-0000-4000-8000-000000000082', 'fr.shiningcat.simplehiit', '1cc457578fcaf1bc07ff2bc48d01ec08e7680d304fedf0a0ce7c685016628d94', 'SimpleHIIT',
   'Open-source interval training timer with animated exercises shown on the big screen. Set your own work and rest times.',
   '{fitness}', 'shining-cat', 'draft', 'github', 'https://github.com/shining-cat/SimpleHIIT',
   '/storage/v1/object/public/app-images/seed/fr.shiningcat.simplehiit.png', '/storage/v1/object/public/app-images/seed/banners/fr.shiningcat.simplehiit.png'),

  ('5eed0001-0000-4000-8000-000000000083', 'io.github.jqssun.airplay', '64ca1fa39ddf9e0e89c57d73fb681d2a5b35ae20f071771e2eb401b5032ef1a9', 'AirPlay Server',
   'Open-source AirPlay receiver: mirror the screen or play video and audio from an iPhone, iPad or Mac on your TV. Not affiliated with Apple.',
   '{media,tools}', 'jqssun', 'draft', 'github', 'https://github.com/jqssun/android-airplay-server',
   '/storage/v1/object/public/app-images/seed/io.github.jqssun.airplay.png', null),

  ('5eed0001-0000-4000-8000-000000000084', 'io.github.yazanj082.momiji', 'd0e5ef0d6627e1177b7acb9ff1c1288695770bf2febd607115479b7bb7c9c5b8', 'Momiji',
   'Stream games from your own PS5 or PS4 to your TV over your home network. Open source; not affiliated with Sony.',
   '{games,remote-play}', 'yazanj082', 'draft', 'github', 'https://github.com/yazanj082/momiji',
   '/storage/v1/object/public/app-images/seed/io.github.yazanj082.momiji.png', '/storage/v1/object/public/app-images/seed/banners/io.github.yazanj082.momiji.png'),

  ('5eed0001-0000-4000-8000-000000000085', 'net.asksakis.massdroidv2.tv', 'dc753bb1448a837f4fc3731a477b3e2b3f1c81b611eec784dfdc950d5816ddf1', 'MassDroid TV',
   'Control Music Assistant from your TV: browse your music and choose what plays on each speaker. Open source.',
   '{music,smart-home}', 'sfortis', 'draft', 'github', 'https://github.com/sfortis/massdroid_native',
   '/storage/v1/object/public/app-images/seed/net.asksakis.massdroidv2.tv.png', '/storage/v1/object/public/app-images/seed/banners/net.asksakis.massdroidv2.tv.png'),

  ('5eed0001-0000-4000-8000-000000000086', 'nl.neerdael.projectmtv', 'ee51370f485325d703adbca4d811989d90e044da6181f7629965e6add03cfcef', 'ProjectM TV',
   'Music visualizer for Android TV built on projectM, the open-source MilkDrop engine, with thousands of presets.',
   '{music,screensaver}', 'johnneerdael', 'draft', 'github', 'https://github.com/johnneerdael/ProjectM-Android',
   '/storage/v1/object/public/app-images/seed/nl.neerdael.projectmtv.png', '/storage/v1/object/public/app-images/seed/banners/nl.neerdael.projectmtv.png'),

  ('5eed0001-0000-4000-8000-000000000087', 'org.opensurge2d.surgeengine.ale', '68e408fa6562e178113777ddde2e69a93244bd4d25a31902244027857f93f934', 'Open Surge',
   'Open-source retro platformer and game engine inspired by 16-bit classics. Play the built-in game with a controller.',
   '{games,retro}', 'alemart', 'draft', 'github', 'https://github.com/alemart/opensurge',
   '/storage/v1/object/public/app-images/seed/org.opensurge2d.surgeengine.ale.png', '/storage/v1/object/public/app-images/seed/banners/org.opensurge2d.surgeengine.ale.png'),

  ('5eed0001-0000-4000-8000-000000000088', 'site.leos.apps.lespas', '45b0be53dd8e815eb6b37965255db5475196061570d0e04ad68a918fc64baa45', 'Les Pas',
   'Open-source photo album for your own Nextcloud server. Browse albums and run slideshows on your TV.',
   '{media}', 'scubajeff', 'draft', 'github', 'https://github.com/scubajeff/lespas',
   '/storage/v1/object/public/app-images/seed/site.leos.apps.lespas.png', '/storage/v1/object/public/app-images/seed/banners/site.leos.apps.lespas.png'),

  ('5eed0001-0000-4000-8000-000000000089', 'systems.sieber.fsclock', '4d8a9f12fa7692154a3953e5b5b402b60ad252e63a136cbff2390541c48d843f', 'Clock Screensaver',
   'Full-screen analog and digital clock that can run as your TV''s screensaver, with date and event display. Open source.',
   '{screensaver,tools}', 'schorschii', 'draft', 'github', 'https://github.com/schorschii/FsClock-Android',
   '/storage/v1/object/public/app-images/seed/systems.sieber.fsclock.png', '/storage/v1/object/public/app-images/seed/banners/systems.sieber.fsclock.png'),

  ('5eed0001-0000-4000-8000-000000000090', 'com.arn.scrobble', '9e68ab6bd611ce79dd5d53e35a15cf93cf739a4e94c49ab1bf10dd1265f02e6c', 'Pano Scrobbler',
   'Keeps a record of the music you play (scrobbling) with charts and stats, for services such as ListenBrainz. Open source.',
   '{music,tools}', 'kawaiiDango', 'draft', 'github', 'https://github.com/kawaiiDango/pano-scrobbler',
   '/storage/v1/object/public/app-images/seed/com.arn.scrobble.png', null),

  ('5eed0001-0000-4000-8000-000000000091', 'com.boxlabs.hexdroid', 'e1ded97f0c949958a990f72fc0a8c14533cc31bf1c0daf41922f7301e2537213', 'HexDroid IRC',
   'Lightweight, modern IRC chat client. Open source.',
   '{tools}', 'boxlabss', 'draft', 'github', 'https://github.com/boxlabss/HexDroid',
   '/storage/v1/object/public/app-images/seed/com.boxlabs.hexdroid.webp', '/storage/v1/object/public/app-images/seed/banners/com.boxlabs.hexdroid.png'),

  ('5eed0001-0000-4000-8000-000000000092', 'com.zaneschepke.wireguardautotunnel', '5204d82e766e8aa14dcbb06dc70aebae2bdd812d4d6203cd521a8a685d7d3d80', 'WG Tunnel',
   'Open-source WireGuard and AmneziaWG client with automatic tunnels by network, a kill switch and a TV interface.',
   '{vpn,network}', 'wgtunnel', 'draft', 'github', 'https://github.com/wgtunnel/android',
   '/storage/v1/object/public/app-images/seed/com.zaneschepke.wireguardautotunnel.webp', '/storage/v1/object/public/app-images/seed/banners/com.zaneschepke.wireguardautotunnel.png'),

  ('5eed0001-0000-4000-8000-000000000093', 'org.screenlite.webkiosk', 'dba85542bf1d3597ee9785a79b3080f10b888806d36fa37a1e2844927e833b8b', 'Screenlite Web Kiosk',
   'Shows a web page full screen and keeps it there, for dashboards and digital signage. Open source.',
   '{tools,browser}', 'Screenlite', 'draft', 'github', 'https://github.com/screenlite/android-web-kiosk',
   '/storage/v1/object/public/app-images/seed/org.screenlite.webkiosk.webp', '/storage/v1/object/public/app-images/seed/banners/org.screenlite.webkiosk.png'),

  ('5eed0001-0000-4000-8000-000000000094', 'com.conreo.couchytv', 'ac27073beac802ce1aa6a7ba7e0cf5029e3afa27ae09f7388a0576357c7d33b0', 'Couchy Launcher',
   'Fast, private home screen that fits all your apps on one screen. No ads and no tracking. Open source.',
   '{launcher}', 'conreo', 'draft', 'github', 'https://github.com/conreo/couchy-launcher',
   '/storage/v1/object/public/app-images/seed/com.conreo.couchytv.png', null),

  ('5eed0001-0000-4000-8000-000000000095', 'com.tvlauncher', '571290f03a477842ec4c5ab441a1ce3250f97efcf1ef052e32ade146332483cd', 'TV Launcher',
   'Lightweight home screen for Android TV that uses little memory, for older or low-end TV boxes. Open source.',
   '{launcher}', 'wiiguy', 'draft', 'github', 'https://github.com/wiiguy/lightweight_androidtv_launcher',
   '/storage/v1/object/public/app-images/seed/com.tvlauncher.png', null);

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
  ('5eed0001-0000-4000-8000-000000000037', 33145732, '1.10.4', 24,
   'https://dl.strem.io/android/v1.10.4-androidTV/com.stremio.one-1.10.4-33145732-arm64-v8a.apk',
   'caaf4faba423a47c3174eda08b94057956ce32af616c6377b3485f4f5dec993c', 95701510,
   '7e6a979c968f771e3fbcf2c2e8718ce61e708d87caf91fc13e2d4c19a8022c6b', 'Stremio',
   '{android.permission.INTERNET,android.permission.RECORD_AUDIO,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.POST_NOTIFICATIONS,android.permission.ACCESS_NETWORK_STATE,android.permission.WAKE_LOCK,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.google.android.gms.permission.AD_ID,android.permission.ACCESS_ADSERVICES_ATTRIBUTION,android.permission.ACCESS_ADSERVICES_AD_ID,com.android.providers.tv.permission.WRITE_EPG_DATA,com.android.providers.tv.permission.READ_EPG_DATA,com.stremio.one.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000038', 250300, '2.5.03g', 24,
   'https://raw.githubusercontent.com/MediaBrowser/Emby.Releases/9cdbfeb711e8281cdf0a0261f00c02d5f04706c5/androidtv/app-google-release.apk',
   '0246821852b9a7b6e1448f751601c0040c1f3a9de80c4ea778fb2ba67a16d147', 57044508,
   '7aa70c91a0852372a4f2cde427fa3ca5b7adc3dae42f21d6575cc378018130c9', 'Emby',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.RECORD_AUDIO,android.permission.READ_EXTERNAL_STORAGE,com.android.providers.tv.permission.READ_EPG_DATA,com.android.providers.tv.permission.WRITE_EPG_DATA,com.android.vending.BILLING,tv.emby.embyatv.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000039', 421, '421', 28,
   'https://rel.grayjay.app/421/app-arm64-v8a-release.apk',
   '871d13ff03dd87450df9eeb0f86a11cddcfcbec5f528ae2651b00d8b6fb340ae', 137735165,
   'ef81eda98f617f7f1707d80509f28dae4e50f56e41e077eb3024d9c9072d074e', 'Grayjay',
   '{android.permission.REQUEST_INSTALL_PACKAGES,android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.POST_NOTIFICATIONS,android.permission.FOREGROUND_SERVICE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.READ_EXTERNAL_STORAGE,com.android.alarm.permission.SET_ALARM,android.permission.SCHEDULE_EXACT_ALARM,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.WRITE_SETTINGS,android.permission.READ_MEDIA_VIDEO,android.permission.READ_MEDIA_AUDIO,android.permission.WAKE_LOCK,android.permission.RECEIVE_BOOT_COMPLETED,com.futo.platformplayer.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,android.permission.CAMERA}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000040', 1763607214, '1.22.2_GIT', 16,
   'https://buildbot.libretro.com/stable/1.22.2/android/RetroArch_aarch64.apk',
   '7bd5d208dfe93cc8e2ea6c04608948ce1a045980f160a58ca2d0993aa20ad213', 183956821,
   'd7a5eab30902c9b2775af6fb4eac2d294a64634fb47dd1382bc3ac5bf669982e', 'RetroArch (AArch64)',
   '{android.permission.WRITE_EXTERNAL_STORAGE,android.permission.READ_EXTERNAL_STORAGE,android.permission.INTERNET,android.permission.VIBRATE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000041', 1945, 'alpha16-82-gc3462e68', 21,
   'https://github.com/mmatyas/pegasus-frontend/releases/download/weekly_2024w38/pegasus-fe_alpha16-82-gc3462e68_android64.apk',
   'e8211f8607a21b1cdd3436dd133be21538411eeec32e273c3343f8715d0eba0a', 18165810,
   '99ea1ec9971be91de245778dfb3c5cdde835243bde274fc1236c1cae54b27a78', 'Pegasus',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.QUERY_ALL_PACKAGES,android.permission.READ_EXTERNAL_STORAGE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000042', 34437200, '2127.1-vanilla', 29,
   'https://github.com/azahar-emu/azahar/releases/download/2127.1/azahar-android-vanilla-2127.1.apk',
   '237e005c31f547b85d2483aa35ad63b789a222c0fc211ec8c93f2cb1c9eda600', 51235759,
   '5ba2563e0d13fae2aba067d1c230cd1c863a93005c10d648ce5b331792aa0af1', 'Azahar',
   '{android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_LOCAL_NETWORK,android.permission.INTERNET,android.permission.CAMERA,android.permission.RECORD_AUDIO,android.permission.POST_NOTIFICATIONS,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.WAKE_LOCK,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.FOREGROUND_SERVICE,org.azahar_emu.azahar.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,android.permission.READ_EXTERNAL_STORAGE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000043', 1, '2.13.0', 26,
   'https://github.com/Geocld/XStreaming/releases/download/v2.13.0/XStreaming-2.13.0.apk',
   'ec785c6368670aba08bad189e2bb0f8fc4ccc71ed940b5bb9d11e495a92373e8', 85379784,
   '43acc2ee39cc1014c1396f556288f505ba11727236d5ae7b7e4231c19d8c0531', 'XStreaming',
   '{android.permission.INTERNET,android.permission.VIBRATE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.ACCESS_NETWORK_STATE,android.permission.CHANGE_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.READ_PHONE_STATE,android.permission.CHANGE_WIFI_STATE,android.permission.WAKE_LOCK,android.permission.HIGH_SAMPLING_RATE_SENSORS,android.permission.MODIFY_AUDIO_SETTINGS,android.permission.BLUETOOTH,android.permission.BLUETOOTH_ADMIN,android.permission.BLUETOOTH_CONNECT,android.permission.RECORD_AUDIO,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.READ_EXTERNAL_STORAGE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000044', 10695, '4.0.26', 24,
   'https://installers.privateinternetaccess.com/download/pia-android-4.0.26-10695.apk',
   '0379407f7c9124fc629142403843422bd12db62457a0eb26bd2e532375deb5cc', 48255053,
   '8b6ae2b9b06f4d1817fd3f846f88e440dd431a3f46620bdd4a152b70fc9089a2', 'PIA VPN',
   '{android.permission.INTERNET,android.permission.FOREGROUND_SERVICE,android.permission.ACCESS_NETWORK_STATE,android.permission.CHANGE_NETWORK_STATE,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.POST_NOTIFICATIONS,android.permission.SCHEDULE_EXACT_ALARM,android.permission.FOREGROUND_SERVICE_LOCATION,android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED,android.permission.ACCESS_FINE_LOCATION,android.permission.ACCESS_BACKGROUND_LOCATION,android.permission.CHANGE_WIFI_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.WAKE_LOCK,com.privateinternetaccess.android.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000045', 45308, '4.53.08', 26,
   'https://www.lonelycatgames.com/download/4-53-08?wpdmdl=3649',
   '3af0e0e1888f8d6f389ddd4bbded02daebccca358d84f8ae6879fcb6b8d9cac8', 14776640,
   'd46cd5fa44ae52141346da0e2c21d0cea7c6e0587b1ee5ad121d909031efec57', 'X-plore',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_WIFI_STATE,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.USE_FINGERPRINT,android.permission.USE_BIOMETRIC,android.permission.REQUEST_DELETE_PACKAGES,android.permission.VIBRATE,android.permission.WAKE_LOCK,android.permission.GET_ACCOUNTS,android.permission.USE_CREDENTIALS,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.RECEIVE_BOOT_COMPLETED,com.android.vending.BILLING,com.android.launcher.permission.INSTALL_SHORTCUT,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.QUERY_ALL_PACKAGES,android.permission.POST_NOTIFICATIONS,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.ACCESS_LOCAL_NETWORK,com.google.android.gms.permission.AD_ID,android.permission.ACCESS_ADSERVICES_AD_ID,android.permission.ACCESS_ADSERVICES_ATTRIBUTION,android.permission.ACCESS_ADSERVICES_TOPICS,com.google.android.c2dm.permission.RECEIVE,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.lonelycatgames.Xplore.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,moe.shizuku.manager.permission.API_V23}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000046', 60804, '6.0.8', 24,
   'https://raw.githubusercontent.com/1hakr/data/4add130ffc5b6e9e50b497f809e18db8a6d979bc/apps/files/otherTelevisionFree-release.apk',
   '868b5a7400bcbdb81e3c3a6febc80091231cfa8d69b067165062183d58c52880', 61886950,
   '67016069e9d0dfa00ae36f8bb5ae1487b6665f317f0d44cb30227fcbce975680', 'AnExplorer',
   '{com.android.vending.BILLING,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.KILL_BACKGROUND_PROCESSES,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.REQUEST_DELETE_PACKAGES,android.permission.QUERY_ALL_PACKAGES,android.permission.PACKAGE_USAGE_STATS,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.ACCESS_NETWORK_STATE,android.permission.CHANGE_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_WIFI_STATE,android.permission.WAKE_LOCK,android.permission.ACCESS_LOCAL_NETWORK,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.ACCESS_SUPERUSER,android.permission.INTERNET,com.android.launcher.permission.INSTALL_SHORTCUT,android.permission.POST_NOTIFICATIONS,android.permission.POST_PROMOTED_NOTIFICATIONS,android.permission.READ_MEDIA_IMAGES,android.permission.READ_MEDIA_AUDIO,android.permission.READ_MEDIA_VIDEO,com.google.android.c2dm.permission.RECEIVE,android.permission.READ_BASIC_PHONE_STATE,com.google.android.gms.permission.AD_ID,android.permission.USE_BIOMETRIC,android.permission.USE_FINGERPRINT,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,android.permission.ACCESS_ADSERVICES_ATTRIBUTION,android.permission.ACCESS_ADSERVICES_AD_ID,com.android.providers.tv.permission.WRITE_EPG_DATA,com.android.providers.tv.permission.READ_EPG_DATA,dev.dworks.apps.anexplorer.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000047', 30000165, '3.1.1', 24,
   'https://github.com/Moonfin-Client/Moonfin-Core/releases/download/3.1.1/Moonfin_Android_v3.1.1.apk',
   'd09b7176a7274ab75d9b3c9ec909738687f40fd60082270877d4111cccd0d13d', 146303754,
   '7d00411fa20a6fb82c0eddffb73daa91a101dbe5ccfb9387b720e836cf71d7a1', 'Moonfin',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.READ_EXTERNAL_STORAGE,android.permission.READ_MEDIA_AUDIO,android.permission.POST_NOTIFICATIONS,android.permission.WAKE_LOCK,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.RECORD_AUDIO,com.android.providers.tv.permission.WRITE_EPG_DATA,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.VIBRATE,com.android.providers.tv.permission.READ_EPG_DATA,com.google.android.c2dm.permission.RECEIVE,org.moonfin.androidtv.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000048', 111304, '5.6.2', 24,
   'https://github.com/InfinityLoop1308/PipePipe/releases/download/v5.6.2/PipePipe_5.6.2-arm64-v8a-release.apk',
   'fbdd4b82d1dce74d942cb50a8116fc656cdb0595eba01e71a3f99473038d2867', 33820905,
   'dec73429ce2563275f5ed19825e44652b32b363a46f38bdff9ad6dcde4842d88', 'PipePipe',
   '{android.permission.INTERNET,android.permission.WAKE_LOCK,android.permission.ACCESS_NETWORK_STATE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.SYSTEM_ALERT_WINDOW,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.FOREGROUND_SERVICE_SPECIAL_USE,android.permission.POST_NOTIFICATIONS,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.READ_EXTERNAL_STORAGE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000049', 78, '0.21.0', 24,
   'https://github.com/anilbeesetti/nextplayer/releases/download/v0.21.0/nextplayer-v0.21.0-arm64-v8a.apk',
   '8e1d88a9f5e0c25aa10cf9a72b30a8055bc9ddaf5ed7234086fd848e62ce1c37', 20639817,
   'd37cabf3676cf58224fb242c8dd209129d05880379295faaa6d0fb607bec131b', 'Next Player',
   '{android.permission.INTERNET,android.permission.ACCESS_LOCAL_NETWORK,android.permission.READ_MEDIA_VIDEO,com.android.launcher.permission.INSTALL_SHORTCUT,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.USE_BIOMETRIC,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.USE_FINGERPRINT,android.permission.ACCESS_NETWORK_STATE,android.permission.WAKE_LOCK,dev.anilbeesetti.nextplayer.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000050', 4000755, '2.3.15', 24,
   'https://github.com/2dust/v2rayNG/releases/download/2.3.15/v2rayNG_2.3.15_arm64-v8a.apk',
   'ec53590f042ebb3998169506164ca72eeb84de938d6ed8e888d3b10031f548e3', 32462468,
   'b7dc883e7678d6c618569e48a1c8c267a134a75f8bcb763510c8bffb3b90b077', 'v2rayNG',
   '{android.permission.QUERY_ALL_PACKAGES,android.permission.ACCESS_NETWORK_STATE,android.permission.CHANGE_NETWORK_STATE,android.permission.ACCESS_LOCAL_NETWORK,android.permission.INTERNET,android.permission.CAMERA,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_SPECIAL_USE,android.permission.POST_NOTIFICATIONS,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.WAKE_LOCK,com.v2ray.ang.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000051', 780, '0.7.8', 23,
   'https://github.com/Droid-ify/client/releases/download/v0.7.8/app-release.apk',
   '3e7934ff9b811c2f77794793381241095a02bac2d163bf922cb5a5a0ed25ca82', 5997579,
   'ed8859c55af311162658b94af982b9f091dcd27628d4de3486d1217ebf3c9935', 'Droid-ify',
   '{android.permission.ACCESS_NETWORK_STATE,android.permission.INTERNET,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.POST_NOTIFICATIONS,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.REQUEST_DELETE_PACKAGES,android.permission.RUN_USER_INITIATED_JOBS,android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION,android.permission.ENFORCE_UPDATE_OWNERSHIP,android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,android.permission.QUERY_ALL_PACKAGES,android.permission.CAMERA,android.permission.WAKE_LOCK,com.looker.droidify.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,moe.shizuku.manager.permission.API_V23}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000052', 21, '1.4', 27,
   'https://github.com/avadhesh18/at4k/releases/download/v1.4/app-release.apk',
   'be12ff10d4528a8e02705e52c96eee3290dcfef3e745a57d7cfe3fa4b72362c8', 8840869,
   'bfc84ab1296c72653ebca20a2f4cd293bc342a67dd4c61df931edfbad5271685', 'AT4K Launcher',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.READ_MEDIA_IMAGES,android.permission.READ_MEDIA_VIDEO,android.permission.READ_MEDIA_VISUAL_USER_SELECTED,android.permission.READ_TV_LISTINGS,com.android.providers.tv.permission.READ_CHANNELS,com.android.providers.tv.permission.READ_EPG_DATA,com.android.providers.tv.permission.WRITE_EPG_DATA,android.permission.RECEIVE_BOOT_COMPLETED,com.overdevs.at4k.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000053', 1070, '4.6.6', 23,
   'https://github.com/mlm-games/flicky/releases/download/4.6.6/flicky-4.6.6-arm64-v8a.apk',
   'dee77e9fd0109ef86626bb8297b38c6d81ec906af38c3c26d99e2e9f32665843', 4424942,
   '4aed2f691df64a7b0fea25a6b8c80183c6dc520e049dac0178defa1d6472228f', 'Flicky',
   '{android.permission.EXPAND_STATUS_BAR,android.permission.QUERY_ALL_PACKAGES,android.permission.REQUEST_DELETE_PACKAGES,android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.POST_NOTIFICATIONS,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION,android.permission.ENFORCE_UPDATE_OWNERSHIP,android.permission.WRITE_EXTERNAL_STORAGE,com.rosan.dhizuku.permission.API,android.permission.WAKE_LOCK,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.FOREGROUND_SERVICE,app.flicky.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,moe.shizuku.manager.permission.API_V23,android.permission.READ_EXTERNAL_STORAGE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000054', 150, 'beta_150', 23,
   'https://github.com/S0und/S0undTV/releases/download/beta/beta_150.apk',
   '0db7955636d488ae0c54180eb9a437f08dffea23b940430d8184cc61f31519d1', 13815507,
   '3561f1eb70818c4628b6c7e4096c653e1ace29f1822bf6de6eb080a9c8b4b632', 'Sound TV',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.RECORD_AUDIO,android.permission.WAKE_LOCK,android.permission.FOREGROUND_SERVICE,com.android.providers.tv.permission.READ_EPG_DATA,com.android.providers.tv.permission.WRITE_EPG_DATA,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.SYSTEM_ALERT_WINDOW,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.google.android.gms.permission.AD_ID,android.permission.ACCESS_ADSERVICES_ATTRIBUTION,android.permission.ACCESS_ADSERVICES_AD_ID,com.s0und.s0undtv.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,android.permission.CAMERA}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000055', 106, '1.0.6', 24,
   'https://github.com/virresh/matvt/releases/download/v1.0.6/matvt-app-release-v1.0.6.apk',
   '97bbd5fca20206c27721f0bcf97e93bcbf1e0d2556d2418ff93e1bdfaba56c15', 2175957,
   '3c89a9e9c6b9ae61b16a5710e54ae3521e4df8fc9a0251cb79356ddf52461c6c', 'MATVT - Mouse for Android TV Toggle',
   '{android.permission.SYSTEM_ALERT_WINDOW}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000056', 2012000, '2.12.0', 24,
   'https://github.com/MoazSalem/litefin/releases/download/v2.12.0/Litefin-2.12.0-Android-arm64.apk',
   'c2e072652848f0f42f689c21910a2cc91a8b30134858f2992d129201d82e54a0', 15928878,
   '11387d18d7a3cee5fa1ae8d7fa982615744314ecf0b70c99ab18826e2c03a095', 'Litefin',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.NEARBY_WIFI_DEVICES,android.permission.ACCESS_LOCAL_NETWORK,com.android.providers.tv.permission.READ_EPG_DATA,com.android.providers.tv.permission.WRITE_EPG_DATA,android.permission.WAKE_LOCK,org.litefin.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000057', 42, '1.42', 22,
   'https://github.com/daig0rian/epcltvapp/releases/download/v1.42/app-release.apk',
   '1ab106cd174efe333cee2e8ed983862bf8ec6bac660b3b0ae6cc3aa13d12e639', 9882564,
   '5d8bd5d9e03ff57b97000dc34fa4c6eb17092c246b4c3242dc36b016c146b4a7', 'EPGStation Player',
   '{android.permission.INTERNET,android.permission.RECORD_AUDIO,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.ACCESS_NETWORK_STATE,com.daigorian.epcltvapp.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000058', 90550, '0.9.5-full', 24,
   'https://github.com/smrtprjcts/atvnotif/releases/download/90550/ATVNotifier-github-release.apk',
   'bf6334bfe5a4754a22094b8c57bb8f2722582f99f133ec9a4b72bea9c931b46a', 17961967,
   '7fdfbf6ccb8a611810dd7ecfec081fac72be24ec71edc2edc1ba13337816fc18', 'Android TV Notifier',
   '{android.permission.READ_CALL_LOG,android.permission.READ_CONTACTS,android.permission.RECEIVE_SMS,android.permission.RECEIVE_MMS,android.permission.INTERNET,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.WAKE_LOCK,android.permission.SYSTEM_ALERT_WINDOW,android.permission.ACCESS_NETWORK_STATE,android.permission.CHANGE_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.READ_TV_LISTINGS,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE,android.permission.READ_PHONE_STATE,android.permission.POST_NOTIFICATIONS,android.permission.QUERY_ALL_PACKAGES,android.permission.CAMERA,com.smrtprjcts.permission.APP_UPDATE,com.google.android.gms.permission.AD_ID,android.permission.ACCESS_ADSERVICES_AD_ID,android.permission.ACCESS_ADSERVICES_ATTRIBUTION,android.permission.ACCESS_ADSERVICES_TOPICS,com.google.android.c2dm.permission.RECEIVE,com.android.vending.BILLING,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.android.providers.tv.permission.WRITE_EPG_DATA,com.android.providers.tv.permission.READ_EPG_DATA,com.smrtprjcts.atvnotif.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,moe.shizuku.manager.permission.API_V23,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.READ_EXTERNAL_STORAGE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000059', 159, '0.55.2', 26,
   'https://github.com/streamyfin/streamyfin/releases/download/v0.55.2/streamyfin-android-tv-apk.apk',
   '02b30ea3aad4ebcf97a6d1466f522c91648d3eebae017c4f6b5b6bc772036529', 217470115,
   '16d9fd71477fa875c7f16a36cb29dd1b64e1084abe95e3093406c54cc26a3dca', 'Streamyfin',
   '{android.permission.ACCESS_COARSE_LOCATION,android.permission.ACCESS_FINE_LOCATION,android.permission.CAMERA,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.INTERNET,android.permission.MODIFY_AUDIO_SETTINGS,android.permission.READ_EXTERNAL_STORAGE,android.permission.RECORD_AUDIO,android.permission.SYSTEM_ALERT_WINDOW,android.permission.VIBRATE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.WRITE_SETTINGS,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.POST_NOTIFICATIONS,android.permission.WAKE_LOCK,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.USE_BIOMETRIC,android.permission.USE_FINGERPRINT,com.google.android.c2dm.permission.RECEIVE,com.android.providers.tv.permission.WRITE_EPG_DATA,com.android.providers.tv.permission.READ_EPG_DATA,com.fredrikburmester.streamyfin.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE,com.sec.android.provider.badge.permission.READ,com.sec.android.provider.badge.permission.WRITE,com.htc.launcher.permission.READ_SETTINGS,com.htc.launcher.permission.UPDATE_SHORTCUT,com.sonyericsson.home.permission.BROADCAST_BADGE,com.sonymobile.home.permission.PROVIDER_INSERT_BADGE,com.anddoes.launcher.permission.UPDATE_COUNT,com.majeur.launcher.permission.UPDATE_BADGE,com.huawei.android.launcher.permission.CHANGE_BADGE,com.huawei.android.launcher.permission.READ_SETTINGS,com.huawei.android.launcher.permission.WRITE_SETTINGS,android.permission.READ_APP_BADGE,com.oppo.launcher.permission.READ_SETTINGS,com.oppo.launcher.permission.WRITE_SETTINGS,me.everything.badger.permission.BADGE_COUNT_READ,me.everything.badger.permission.BADGE_COUNT_WRITE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000060', 2195, '5.1.1.10', 30,
   'https://github.com/amnezia-vpn/amnezia-client/releases/download/5.1.1.10/AmneziaVPN_5.1.1.10_android11%2B_arm64-v8a.apk',
   '35a7f15db595db2c4a5adb67a5dfd9f0c5a3a84feb55c53df8feaf57139066a9', 77619170,
   '735ded9e687ab6b4ebc7b1f93b57f1f07310282167d160e684cfafaaff0d3e94', 'AmneziaVPN',
   '{android.permission.INTERNET,android.permission.CHANGE_NETWORK_STATE,android.permission.READ_EXTERNAL_STORAGE,android.permission.CAMERA,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED,android.permission.POST_NOTIFICATIONS,android.permission.QUERY_ALL_PACKAGES,android.permission.ACCESS_NETWORK_STATE,android.permission.USE_BIOMETRIC,android.permission.USE_FINGERPRINT,org.amnezia.vpn.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000061', 50915, '5.9.15', 24,
   'https://github.com/hiddify/hiddify-app/releases/download/v5.9.15/Hiddify-Android-arm64.apk',
   'd769cc01418df7b3871f4930b57527c00b4bc58ea10522d674b30c35e37f8bd9', 67260345,
   '454bf1f622d0fd5ebf93d4ce51fe5d4a93083b710bf2a01480cd570254c73d92', 'Hiddify',
   '{android.permission.INTERNET,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_SPECIAL_USE,android.permission.POST_NOTIFICATIONS,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.CHANGE_NETWORK_STATE,android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,android.permission.CAMERA,android.permission.QUERY_ALL_PACKAGES,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.REQUEST_DELETE_PACKAGES,app.hiddify.com.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,android.permission.ACCESS_NETWORK_STATE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000062', 1432, '2.2.5', 23,
   'https://github.com/knighthat/Kreate/releases/download/v2.2.5/Kreate-arm64-v8a.apk',
   '4cd1bb2a4bc58b58ff5e9b22a6586214bf8657745abdd52007d980ecce15f5bd', 15488069,
   '1bd03a8de5df4dbd7faddb81b9f2aaf55681a584a93d6fb47e9a5ccc736ef7ac', 'Kreate',
   '{android.permission.REQUEST_INSTALL_PACKAGES,android.permission.INTERNET,android.permission.POST_NOTIFICATIONS,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.WAKE_LOCK,android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.READ_MEDIA_AUDIO,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.RECORD_AUDIO,android.permission.MODIFY_AUDIO_SETTINGS,android.permission.ACCESS_NETWORK_STATE,android.permission.SET_WALLPAPER,me.knighthat.kreate.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000063', 20, '3.0.5', 26,
   'https://github.com/Flow-Tube/Flow/releases/download/v3.0.5/flow-arm64-v8a.apk',
   '7aaa8d9de16daeeb76813d31a6254c688a8a57e8c5ba92db80f7eccbc5e042f9', 27968548,
   '4322294ed4caa2d4294140095818080ffe8acc1fbe3cdc76107df45c5286be40', 'Flow',
   '{android.permission.REQUEST_INSTALL_PACKAGES,android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.WAKE_LOCK,android.permission.VIBRATE,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.POST_NOTIFICATIONS,android.permission.SYSTEM_ALERT_WINDOW,android.permission.DOWNLOAD_WITHOUT_NOTIFICATION,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.READ_EXTERNAL_STORAGE,android.permission.READ_MEDIA_VIDEO,android.permission.READ_MEDIA_AUDIO,android.permission.READ_MEDIA_VISUAL_USER_SELECTED,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,android.permission.RECORD_AUDIO,android.permission.ACCESS_WIFI_STATE,android.permission.CAMERA,android.permission.USE_BIOMETRIC,android.permission.USE_FINGERPRINT,android.permission.RECEIVE_BOOT_COMPLETED,io.github.aedev.flow.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000064', 26, '1.16.1', 26,
   'https://github.com/AlanHuang99/Voyager/releases/download/v1.16.1/voyager-v1.16.1-arm64-v8a.apk',
   '7b1f65c2c1ef7c9de58f0d0f70f59c431df4089d1ef8c31d62bbe3b872352a75', 14076438,
   'db496277d456751abe8ca6405026337c81a561a134e38d49c8e21fb8f036badf', 'Voyager',
   '{android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.WRITE_SETTINGS,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.POST_NOTIFICATIONS,android.permission.WAKE_LOCK,com.voyagerfiles.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,moe.shizuku.manager.permission.API_V23}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000065', 9058, '2026-12-09-hotfix2', 23,
   'https://github.com/Laskco/mpvNova/releases/download/2026-12-09-hotfix2/app-api29-universal-release.apk',
   'f50814041b52352cdd12ce8006999a17634f03853577d8be64f8f4697b8f96df', 193564129,
   'cbea6185b33252ae753634d5a0635d5d90e4fc0589d3d197efa7d13366f77b4b', 'mpvNova',
   '{android.permission.WRITE_EXTERNAL_STORAGE,android.permission.READ_EXTERNAL_STORAGE,android.permission.INTERNET,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,app.mpvnova.player.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000066', 451, '4.1.1', 21,
   'https://github.com/MuntashirAkon/AppManager/releases/download/v4.1.1/AppManager_v4.1.1.apk',
   '2540d6d9352acd8b04d6210140630a380abb1bc46ad4745c89ad97603dee3c40', 28270163,
   '320c0c0fe8cef873f2b554cb88c837f1512589dcced50c5b25c43c04596760ab', 'App Manager',
   '{android.permission.ACCESS_HIDDEN_PROFILES,android.permission.ACCESS_NETWORK_STATE,android.permission.ADJUST_RUNTIME_PERMISSIONS_POLICY,android.permission.BACKUP,android.permission.CHANGE_COMPONENT_ENABLED_STATE,android.permission.CHANGE_OVERLAY_PACKAGES,android.permission.CLEAR_APP_CACHE,android.permission.CLEAR_APP_USER_DATA,android.permission.DELETE_CACHE_FILES,android.permission.DELETE_PACKAGES,android.permission.DEVICE_POWER,android.permission.DUMP,android.permission.ENFORCE_UPDATE_OWNERSHIP,android.permission.FORCE_STOP_PACKAGES,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.FOREGROUND_SERVICE_SPECIAL_USE,android.permission.GET_PACKAGE_SIZE,android.permission.GET_APP_OPS_STATS,android.permission.GET_RUNTIME_PERMISSIONS,android.permission.GET_TASKS,android.permission.GRANT_RUNTIME_PERMISSIONS,com.android.permission.INSTALL_EXISTING_PACKAGES,android.permission.INSTALL_TEST_ONLY_PACKAGE,android.permission.INSTALL_PACKAGES,android.permission.INTERACT_ACROSS_USERS,android.permission.INTERACT_ACROSS_USERS_FULL,android.permission.INTERNAL_DELETE_CACHE_FILES,android.permission.INTERNET,android.permission.KILL_UID,android.permission.MANAGE_APP_OPS_MODES,android.permission.MANAGE_APPOPS,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.MANAGE_NETWORK_POLICY,android.permission.MANAGE_NOTIFICATION_LISTENERS,android.permission.MANAGE_USERS,android.permission.MANAGE_SENSORS,android.permission.NETWORK_SETTINGS,android.permission.PACKAGE_USAGE_STATS,android.permission.POST_NOTIFICATIONS,android.permission.QUERY_ALL_PACKAGES,android.permission.READ_EXTERNAL_STORAGE,android.permission.READ_LOGS,android.permission.READ_PHONE_STATE,android.permission.REAL_GET_TASKS,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.REQUEST_DELETE_PACKAGES,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.REVOKE_RUNTIME_PERMISSIONS,android.permission.START_ANY_ACTIVITY,android.permission.SUSPEND_APPS,android.permission.SYSTEM_ALERT_WINDOW,android.permission.UPDATE_APP_OPS_STATS,android.permission.UPDATE_DOMAIN_VERIFICATION_USER_SELECTION,android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION,android.permission.WAKE_LOCK,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.WRITE_SECURE_SETTINGS,com.android.launcher.permission.INSTALL_SHORTCUT,com.termux.permission.RUN_COMMAND,android.permission.USE_BIOMETRIC,android.permission.USE_FINGERPRINT,io.github.muntashirakon.AppManager.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000067', 8401, '8.4.0-1', 26,
   'https://github.com/NeoApplications/Neo-Backup/releases/download/8.4.0-1/Neo_Backup_8.4.0-1_release.apk',
   '5a1430525cf89f10e0b081d2992678aa19d32d88abdbede4f38a840e839a78e4', 10376177,
   'c94f10243c14d57dd69dede61c234bb5e8bb0704d61b45dafe496728ac32f378', 'Neo Backup',
   '{android.permission.POST_NOTIFICATIONS,android.permission.SCHEDULE_EXACT_ALARM,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.WAKE_LOCK,android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,android.permission.FOREGROUND_SERVICE,android.permission.KILL_BACKGROUND_PROCESSES,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.QUERY_ALL_PACKAGES,android.permission.PACKAGE_USAGE_STATS,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.READ_SMS,android.permission.SEND_SMS,android.permission.RECEIVE_SMS,android.permission.RECEIVE_MMS,android.permission.RECEIVE_WAP_PUSH,android.provider.Telephony.SMS_RECEIVED,android.permission.READ_CONTACTS,android.permission.READ_CALL_LOG,android.permission.WRITE_CALL_LOG,android.permission.USE_BIOMETRIC,android.permission.USE_FINGERPRINT,android.permission.REORDER_TASKS,com.machiav3lli.backup.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,android.permission.READ_EXTERNAL_STORAGE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000068', 15, '1.6.2', 19,
   'https://github.com/TachibanaGeneralLaboratories/download-navi/releases/download/1.6.2/Download_Navi-1.6.2.apk',
   '536169fed36c3718c469b2cf9246bae79339a510ac30288ae40af22069264bcd', 7738229,
   '9efaf537e2e5be433f32db3e7854e0fb4c79e2942bca43ea32e196bbbb089da8', 'Download Navi',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.QUICKBOOT_POWERON,android.permission.VIBRATE,com.android.launcher.permission.INSTALL_SHORTCUT,android.permission.FOREGROUND_SERVICE,android.permission.ACCESS_WIFI_STATE,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.WAKE_LOCK,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000069', 208, '5.5.3', 15,
   'https://github.com/daneren2005/Subsonic/releases/download/5.5.3/DSub.5.5.3-google-release.apk',
   'e4ecb11909c878007121ef9e211644bc7be585974631fef2209a43c5ec724220', 4271325,
   '9a5fa60e79e17437923a612be35b6a0041d39177acbb681a518d993e23a4bf91', 'DSub',
   '{android.permission.INTERNET,android.permission.READ_PHONE_STATE,android.permission.ACCESS_NETWORK_STATE,android.permission.WAKE_LOCK,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.RECORD_AUDIO,android.permission.MODIFY_AUDIO_SETTINGS,android.permission.READ_EXTERNAL_STORAGE,android.permission.BLUETOOTH,android.permission.READ_SYNC_SETTINGS,android.permission.WRITE_SYNC_SETTINGS,android.permission.AUTHENTICATE_ACCOUNTS,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.ACCESS_FINE_LOCATION,android.permission.FOREGROUND_SERVICE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000070', 18802, '1.15.14', 24,
   'https://github.com/deckerst/aves/releases/download/v1.15.14/app-libre-arm64-v8a-release.apk',
   'b4cefaf4050fde9c40e09afef83c492bf7b55c8a122f187ec8ba9f581d395fa7', 81040197,
   'f4794727e45416d87c487138292b709f11d1cd7dab5584d8c6857d92e066604b', 'Aves Libre',
   '{android.permission.READ_MEDIA_VISUAL_USER_SELECTED,android.permission.READ_MEDIA_IMAGES,android.permission.READ_MEDIA_VIDEO,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.ACCESS_MEDIA_LOCATION,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.FOREGROUND_SERVICE_MEDIA_PROCESSING,android.permission.INTERNET,android.permission.MANAGE_MEDIA,android.permission.POST_NOTIFICATIONS,android.permission.SET_WALLPAPER,android.permission.WAKE_LOCK,com.android.launcher.permission.INSTALL_SHORTCUT,android.permission.ACCESS_NETWORK_STATE,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.FOREGROUND_SERVICE,android.permission.USE_BIOMETRIC,android.permission.USE_FINGERPRINT,android.permission.ACCESS_WIFI_STATE,deckers.thibault.aves.libre.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000071', 4139, '1.3.0', 24,
   'https://github.com/meddouribadis/arclauncher/releases/download/1.3.0/arclauncher-1.3.0-arm64-v8a.apk',
   '374fab97b06f10d9b45cb23d1146ddc3648982b7bde5ca401f7e7202b9e91024', 22890263,
   '93cd0cff69f6df008d0d6c10a20890c6702067e7f2cd0afa61cd01a4cb3d0ae7', 'Arc Launcher',
   '{android.permission.REQUEST_INSTALL_PACKAGES,android.permission.READ_EXTERNAL_STORAGE,android.permission.READ_MEDIA_IMAGES,android.permission.READ_MEDIA_VIDEO,android.permission.PACKAGE_USAGE_STATS,android.permission.READ_TV_LISTINGS,com.android.providers.tv.permission.READ_CHANNELS,com.android.providers.tv.permission.READ_EPG_DATA,com.android.providers.tv.permission.WRITE_EPG_DATA,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_WIFI_STATE,android.permission.INTERNET,android.permission.REQUEST_DELETE_PACKAGES,android.permission.WRITE_SETTINGS,com.omeda.arc.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000072', 1040, '4.7.3', 24,
   'https://github.com/mlm-games/Fluffy/releases/download/4.7.3/fluffy-4.7.3-arm64-v8a.apk',
   '50d19625769f8b20844c0f9109dc112fd78559d2183ad06283bfdb7fdc9f6a51', 9463842,
   '4aed2f691df64a7b0fea25a6b8c80183c6dc520e049dac0178defa1d6472228f', 'Fluffy',
   '{android.permission.INTERNET,android.permission.EXPAND_STATUS_BAR,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.READ_MEDIA_VISUAL_USER_SELECTED,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.WAKE_LOCK,android.permission.RECEIVE_BOOT_COMPLETED,app.fluffy.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,moe.shizuku.manager.permission.API_V23}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000073', 78, '1.3.17', 24,
   'https://github.com/t895/DNSNet/releases/download/1.3.17/app-release.apk',
   '569c0cb4cf91069b98e6b75bfccbe548f40418e3cb3a73e1c13f57be9fa8fed0', 19104739,
   'd76f6207d8182cdc1ee2dcbfe74db2edf37f36b82d084b017f79fe9f067121e4', 'DNSNet',
   '{android.permission.RECEIVE_BOOT_COMPLETED,android.permission.POST_NOTIFICATIONS,android.permission.QUERY_ALL_PACKAGES,android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED,android.permission.WAKE_LOCK,dev.clombardo.dnsnet.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000074', 1014, '10.0.1', 24,
   'https://github.com/threethan/LightningLauncher/releases/download/10.0.1/LightningLauncher.apk',
   '0435357049f1e1a4f6e72203718a1d42456f8b411537327e6d510a68cf41cb56', 2814577,
   '07e74724ec6e8baab50068ae1ca19582de0e2ef70473490c4f278d9d4afd25cb', 'Lightning Launcher+',
   '{android.permission.INTERNET,android.permission.ACCESS_WIFI_STATE,android.permission.POST_NOTIFICATIONS,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.REQUEST_DELETE_PACKAGES,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,com.oculus.permission.HAND_TRACKING,com.android.launcher.permission.READ_SETTINGS,com.android.launcher.permission.WRITE_SETTINGS,android.permission.QUERY_ALL_PACKAGES,android.permission.PACKAGE_USAGE_STATS,com.threethan.launcher.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000075', 3279, '2.7.9', 23,
   'https://github.com/Gedsh/InviZible/releases/download/v2.7.9-beta/Invizible_Pro__beta_ver.2.7.9_arm64.apk',
   '59b96116e56244db81da44ac0a097ec3c4316c5248b4744a53cdaa1faf8a408a', 47857317,
   '1ea09e9062285984ffe8965605edab8b01ed19dfa019c31484a3382accc19ace', 'InviZible Pro',
   '{android.permission.WRITE_EXTERNAL_STORAGE,android.permission.READ_EXTERNAL_STORAGE,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_NETWORK_STATE,android.permission.CHANGE_WIFI_STATE,android.permission.ACCESS_NETWORK_STATE,android.permission.INTERNET,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_SPECIAL_USE,android.permission.FOREGROUND_SERVICE_DATA_SYNC,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.WAKE_LOCK,android.permission.POST_NOTIFICATIONS,android.permission.QUERY_ALL_PACKAGES,android.permission.VIBRATE,android.permission.NEARBY_WIFI_DEVICES,android.permission.WRITE_SETTINGS,android.permission.MANAGE_USERS,android.permission.INTERACT_ACROSS_USERS,pan.alexander.tordnscrypt.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000076', 8147, '0.8.147', 26,
   'https://github.com/kevinch3/NicotinD/releases/download/v0.8.147/NicotinD-TV-0.8.147.apk',
   '0f5e74ffe62d1416d38a2a7c34b1b72c267aea94da90bbfc39240c3f964a37b5', 2534909,
   '5bf701a0ff9a2cd75f279404d2c8b4bf16ed2bb8591709ae2c8560bc557d6bea', 'NicotinD',
   '{android.permission.INTERNET,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.POST_NOTIFICATIONS,android.permission.WAKE_LOCK,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.VIBRATE,android.permission.ACCESS_NETWORK_STATE,com.android.providers.tv.permission.WRITE_EPG_DATA,com.android.providers.tv.permission.READ_EPG_DATA,ar.kevinroberts.nicotind.tv.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000077', 6, '1.5', 24,
   'https://github.com/PubDeer/astro-loop/releases/download/1.5/astro-loop-1.5.apk',
   '79aa83482f64f7ae0bc245aa3550bc0e231fecdc046cb783b818917e418f6cf7', 52950747,
   '394c5537712d64294494954f89c63a28634347f994754922b17806c2374c2ef9', 'Astro Loop',
   '{android.permission.VIBRATE,com.astroloop.game.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000078', 311, '1.31.1', 23,
   'https://github.com/CraftWorksMC/Chora/releases/download/v1.31.1/Chora-v1.31.1-Release.apk',
   '09d2f4835f6515f8391c4f1587baade9eb3a6536e949de7b93206a61dbe2efe8', 4871403,
   'e9bb5b8ae10a9bea918b34148d6de6666321660b9cc7e29e29ea81d9133e8d66', 'Chora',
   '{android.permission.INTERNET,android.permission.POST_NOTIFICATIONS,android.permission.READ_MEDIA_AUDIO,android.permission.READ_EXTERNAL_STORAGE,android.permission.WAKE_LOCK,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.ACCESS_NETWORK_STATE,com.craftworks.music.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000079', 8, '1.7', 26,
   'https://github.com/Legvan/tv-remote/releases/download/v1.7/tv-remote-v1.7.apk',
   '5acd5bc03f8208552de2d4407b185c92c5765f333d879f700f2d1cbc13f48c09', 4049343,
   '4e2335afa65e6a6f0b42a30ef91f32fcad61c95d8ae153696f3293fdf8cbf563', 'TV Remote',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_WIFI_STATE,android.permission.WAKE_LOCK,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE,android.permission.POST_NOTIFICATIONS,android.permission.RECEIVE_BOOT_COMPLETED,com.porter.tvremote.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000080', 141, '1.13.1', 23,
   'https://github.com/weenas/castbay/releases/download/v1.13.1/CastBay-1.13.1.apk',
   '21326ed524097036d7ba9cbaf10d4d044401b67145bc28ece3aeffab131c3dff', 9617685,
   'a33fd34b57c7320068ccbcc2a5ee0c58e6112288048a80e609c98bc68a753d8d', 'CastBay',
   '{android.permission.REQUEST_INSTALL_PACKAGES,android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.ACCESS_FINE_LOCATION,android.permission.ACCESS_COARSE_LOCATION,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.SYSTEM_ALERT_WINDOW,android.permission.WAKE_LOCK,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE,com.weenas.castbay.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000081', 60100, '6.1.0', 27,
   'https://github.com/tobexyz/yaacc-code/releases/download/6.1.0/yaacc-6.1.0.apk',
   'd079bfdd8d3e1a43f1445fc88acd24599c691b1eb39163f43e90080a41fb71de', 14416178,
   '30c0301ac2ab2843cfef5366e3da09fc0f9bd8a94a28beebeaaa5f90f9484d14', 'YAACC',
   '{android.permission.INTERNET,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.CHANGE_WIFI_STATE,android.permission.ACCESS_NETWORK_STATE,android.permission.POST_NOTIFICATIONS,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.SCHEDULE_EXACT_ALARM,android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,android.permission.WAKE_LOCK,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.READ_EXTERNAL_STORAGE,android.permission.READ_MEDIA_IMAGES,android.permission.READ_MEDIA_PHOTOS,android.permission.READ_MEDIA_VIDEO,android.permission.READ_MEDIA_AUDIO,android.permission.READ_MEDIA_VISUAL_USER_SELECTED,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.RECORD_AUDIO,de.yaacc.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,android.permission.CAMERA}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000082', 26010107, '1.07', 26,
   'https://github.com/shining-cat/SimpleHIIT/releases/download/v1.07/SimpleHIIT-tv-v1.07.apk',
   '63115fd688f6a95513a01de30c3dfc7c3895c0347a069cd5be80c4668feb483a', 25671340,
   '1cc457578fcaf1bc07ff2bc48d01ec08e7680d304fedf0a0ce7c685016628d94', 'SimpleHIIT',
   '{fr.shiningcat.simplehiit.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000083', 36, '0.0.36', 23,
   'https://github.com/jqssun/android-airplay-server/releases/download/v0.0.36/app-release.apk',
   'b8c7c595ed93f91562feedce92c27800f08f9c84df424f6ac2045e82324cf2a4', 27335496,
   '64ca1fa39ddf9e0e89c57d73fb681d2a5b35ae20f071771e2eb401b5032ef1a9', 'AirPlay Server',
   '{android.permission.INTERNET,android.permission.ACCESS_LOCAL_NETWORK,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.CHANGE_WIFI_MULTICAST_STATE,android.permission.WAKE_LOCK,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.POST_NOTIFICATIONS,android.permission.SYSTEM_ALERT_WINDOW,io.github.jqssun.airplay.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000084', 30, '1.1.8', 24,
   'https://github.com/yazanj082/momiji/releases/download/v1.1.8/momiji-1.1.8.apk',
   '8e0e9d21cd4fd039f6d0f9def5abfc82842b95c89a48018ea381b4af04213928', 14260978,
   'd0e5ef0d6627e1177b7acb9ff1c1288695770bf2febd607115479b7bb7c9c5b8', 'Momiji',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.VIBRATE,android.permission.HIGH_SAMPLING_RATE_SENSORS,com.android.providers.tv.permission.WRITE_EPG_DATA,android.permission.WAKE_LOCK,io.github.yazanj082.momiji.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000085', 50, '2.44.0', 26,
   'https://github.com/sfortis/massdroid_native/releases/download/v2.44.0/massdroid-v2.44.0_tv.apk',
   '5bff7bcc80d00e48fdf2d0e822b6d8be90bd6210fb927be1516fcb208ddc10f4', 7132431,
   'dc753bb1448a837f4fc3731a477b3e2b3f1c81b611eec784dfdc950d5816ddf1', 'MassDroid TV',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.WAKE_LOCK,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,android.permission.POST_NOTIFICATIONS,android.permission.REQUEST_INSTALL_PACKAGES,net.asksakis.massdroidv2.tv.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000086', 106, '2.3.57', 21,
   'https://github.com/johnneerdael/ProjectM-Android/releases/download/v2.3.57/projectM-TV-2.3.57.apk',
   '59d32614d06c57b1c32b98215d7d7bac58d2ce80af00d8424639fd088375a4d9', 44284227,
   'ee51370f485325d703adbca4d811989d90e044da6181f7629965e6add03cfcef', 'ProjectM TV',
   '{android.permission.RECORD_AUDIO,android.permission.INTERNET,android.permission.REQUEST_INSTALL_PACKAGES}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000087', 30650, '6.1.3.0-android', 21,
   'https://github.com/alemart/opensurge/releases/download/v0.6.1.3/opensurge-0.6.1.3-android.apk',
   '12fc7e11fc515412a0bd33e445708c7f620488a0b918a363b50f2dc9ad50efb0', 45065524,
   '68e408fa6562e178113777ddde2e69a93244bd4d25a31902244027857f93f934', 'Surge Engine',
   '{android.permission.READ_EXTERNAL_STORAGE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000088', 121, '2.11.8', 26,
   'https://github.com/scubajeff/lespas/releases/download/2.11.8/LesPas-v2.11.8-release.apk',
   '32896b885dcdfbd406fb89cb54b6e26a89788270ee0003b1fd59f2e266520fc2', 50270675,
   '45b0be53dd8e815eb6b37965255db5475196061570d0e04ad68a918fc64baa45', 'Les Pas',
   '{android.permission.ACCESS_NETWORK_STATE,android.permission.INTERNET,android.permission.READ_SYNC_STATS,android.permission.READ_SYNC_SETTINGS,android.permission.WRITE_SYNC_SETTINGS,android.permission.READ_MEDIA_IMAGES,android.permission.READ_MEDIA_VIDEO,android.permission.READ_MEDIA_AUDIO,android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.ACCESS_MEDIA_LOCATION,android.permission.MANAGE_MEDIA,android.permission.POST_NOTIFICATIONS,android.permission.WRITE_SETTINGS,android.permission.WAKE_LOCK,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.FOREGROUND_SERVICE,android.permission.USE_BIOMETRIC,android.permission.USE_FINGERPRINT,site.leos.apps.lespas.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000089', 43, '2.3', 17,
   'https://github.com/schorschii/FsClock-Android/releases/download/v2.3/fsclock.apk',
   'd8dd60e6b0a3bf72bd2bb2ae809c3eba70ca1ef0d443500f98f848f3a2a6ed3b', 5545966,
   '4d8a9f12fa7692154a3953e5b5b402b60ad252e63a136cbff2390541c48d843f', 'Clock',
   '{android.permission.READ_CALENDAR,android.permission.INTERNET,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.SCHEDULE_EXACT_ALARM,android.permission.READ_EXTERNAL_STORAGE,systems.sieber.fsclock.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000090', 448, '4.48 GH', 24,
   'https://github.com/kawaiiDango/pano-scrobbler/releases/download/448/pano-scrobbler-android-universal.apk',
   '99824d344c18a5acf6bf24c71ec0ca1663f0a62076c1178a16c618113d37c94d', 9379501,
   '9e68ab6bd611ce79dd5d53e35a15cf93cf739a4e94c49ab1bf10dd1265f02e6c', 'Pano Scrobbler',
   '{android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_SPECIAL_USE,android.permission.POST_NOTIFICATIONS,android.permission.ACCESS_LOCAL_NETWORK,android.permission.WAKE_LOCK,com.arn.scrobble.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000091', 38, '1.8.0', 26,
   'https://github.com/boxlabss/HexDroid/releases/download/v1.8.0/app-release.apk',
   'af1ba0a3d272b265b2d929ea2278332402457cb4deca469bf5c97954e854d35a', 9005360,
   'e1ded97f0c949958a990f72fc0a8c14533cc31bf1c0daf41922f7301e2537213', 'HexDroid IRC',
   '{android.permission.SYSTEM_ALERT_WINDOW,android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.VIBRATE,android.permission.POST_NOTIFICATIONS,android.permission.ACCESS_LOCAL_NETWORK,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_SPECIAL_USE,android.permission.WAKE_LOCK,android.permission.RECEIVE_BOOT_COMPLETED,com.boxlabs.hexdroid.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000092', 51300, '5.13.0', 26,
   'https://github.com/wgtunnel/android/releases/download/5.13.0/wgtunnel-standalone-v5.13.0-arm64.apk',
   'b0081feafdb463af0041ec57d9198ccb533afb5a48b71b4a009b81c6ed3c9966', 19709054,
   '5204d82e766e8aa14dcbb06dc70aebae2bdd812d4d6203cd521a8a685d7d3d80', 'WG Tunnel',
   '{android.permission.REQUEST_INSTALL_PACKAGES,android.permission.INTERNET,android.permission.POST_NOTIFICATIONS,android.permission.POST_PROMOTED_NOTIFICATIONS,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.QUERY_ALL_PACKAGES,android.permission.FOREGROUND_SERVICE_SPECIAL_USE,android.permission.FOREGROUND_SERVICE,android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.ACCESS_WIFI_STATE,android.permission.ACCESS_COARSE_LOCATION,android.permission.ACCESS_FINE_LOCATION,android.permission.ACCESS_BACKGROUND_LOCATION,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_LOCAL_NETWORK,android.permission.CAMERA,android.permission.WAKE_LOCK,com.zaneschepke.wireguardautotunnel.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION,moe.shizuku.manager.permission.API_V23,android.permission.READ_EXTERNAL_STORAGE}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000093', 11, '0.0.11', 22,
   'https://github.com/Screenly-Labs/android-web-kiosk/releases/download/v0.0.11/screenlite-web-kiosk-v0-0-11.apk',
   '462cc87ae09620dfce9d7a7ec1005fa6fffef7f4b72c14b51599e83a423e8559', 10109088,
   'dba85542bf1d3597ee9785a79b3080f10b888806d36fa37a1e2844927e833b8b', 'Screenlite Web Kiosk',
   '{android.permission.RECEIVE_BOOT_COMPLETED,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_SPECIAL_USE,android.permission.WAKE_LOCK,android.permission.INTERNET,android.permission.SYSTEM_ALERT_WINDOW,android.permission.ACCESS_NETWORK_STATE,android.permission.POST_NOTIFICATIONS,org.screenlite.webkiosk.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000094', 7, '1.0.6', 21,
   'https://github.com/conreo/couchy-launcher/releases/download/v1.0.6/Couchy-Launcher-v1.0.6.apk',
   '9d065bbefada54eaad65e3174e606d03c2f767000efb5ebe6343ea8b6b439c8a', 2282007,
   'ac27073beac802ce1aa6a7ba7e0cf5029e3afa27ae09f7388a0576357c7d33b0', 'Couchy Launcher',
   '{android.permission.QUERY_ALL_PACKAGES,android.permission.ACCESS_NETWORK_STATE,android.permission.INTERNET,android.permission.KILL_BACKGROUND_PROCESSES,android.permission.REQUEST_DELETE_PACKAGES,com.conreo.couchytv.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft'),

  ('5eed0001-0000-4000-8000-000000000095', 10603, '1.6.3', 21,
   'https://github.com/wiiguy/lightweight_androidtv_launcher/releases/download/v1.6.3/app-release.apk',
   'a31be800181ace4600cee480f923557eda6ac9d7ff1db367fad12e5f7f730833', 1280626,
   '571290f03a477842ec4c5ab441a1ce3250f97efcf1ef052e32ade146332483cd', 'TV Launcher',
   '{android.permission.QUERY_ALL_PACKAGES,android.permission.INTERNET,android.permission.REQUEST_INSTALL_PACKAGES,android.permission.KILL_BACKGROUND_PROCESSES,android.permission.WAKE_LOCK,android.permission.ACCESS_NETWORK_STATE,android.permission.RECEIVE_BOOT_COMPLETED,android.permission.FOREGROUND_SERVICE,com.tvlauncher.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}',
   'pending', 'draft')
) as v (app_id, version_code, version_name, min_sdk, apk_url, file_sha256, file_size,
        cert_sha256, apk_label, permissions, scan_status, status)
where exists (select 1 from public.apps a where a.id = v.app_id::uuid);

-- Short codes from the same allocator the ingest pipeline uses.
select public.allocate_short_code('app', id)
from public.apps
where id::text like '5eed0001-%' and short_code is null
order by id;
