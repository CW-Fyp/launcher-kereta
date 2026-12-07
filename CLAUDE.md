# CLAUDE.md — Launcher Kereta

## Ringkasan
Launcher (Home) Android ringan gaya **Bento Playful** untuk **Galaxy Tab A8 (SM-X205, Android 14 / One UI 6.1)**
milik EMRAN, dipasang dalam kereta. Repo: `CW-Fyp/launcher-kereta`. Pengganti launcher lama (projek Android Studio di laptop).
Lakaran reka bentuk (canvas): https://claude.ai/artifact/NUdT5daYJSsFjiPpXdWALi

Skrin utama (landskap, 1280×800 dp):
- **Kiri – muzik**: baca & kawal lagu dari app lain melalui MediaSession (YT Music ReVanced diutamakan,
  pakej mengandungi `youtube.music`). Cover, tajuk, artis, lirik (LRCLIB, ikut masa), progres, ⏮ ▶ ⏭. Tiada pemain sendiri.
- **Kanan atas – jam**: jam kiri, tarikh kanan ("Sabtu, 5 Dis"), chip lokasi zon JAKIM, 5 waktu solat
  (waktu yang sedang berjalan diserlah kuning).
- **5 kotak app** (boleh tukar): YT Music (coral), Google Maps (mint), Waze (biru), YouTube (kuning), XEQ Equalizer (ungu, lebar) + **Semua App**.

Interaksi:
- Tekan = buka app. **Hold & lepas** = panel Tukar app (simpan dalam SharedPreferences `slots`).
- **Hold & seret** → kawasan KIRI/KANAN → buka app + `GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN` (SplitService) → split view Samsung, sisi lain = recent apps.

## Struktur fail
```
app/src/main/java/com/emran/kereta/
  MainActivity.kt       UI, tick 500ms, kotak app + seret, panel picker, jam/solat, muzik/lirik
  MusicController.kt    MediaSessionManager + MediaController (perlu Notification access)
  MediaListener.kt      NotificationListenerService kosong (syarat baca media session)
  SplitService.kt       AccessibilityService: toggleSplit() sahaja (tidak baca skrin)
  LyricsLogic.kt        Logik tulen: hurai LRC, indexAt, baca JSON LRCLIB, mm:ss
  LyricsRepository.kt   HTTP LRCLIB (/api/get, sandaran /api/search), cache memori
  Apps.kt               AppRepository (app terpasang), Slots.DEFAULTS (pakej/kata kunci/warna), SlotStore
  PickerAdapter.kt      Grid app panel Tukar app / Semua app
  PrayerLogic.kt        (dari mistick-launcher) + malayDateShort(), currentKey()
  PrayerRepository.kt   (dari mistick-launcher) e-Solat JAKIM month + sandaran waktusolat.app, cache ikut zon
  Zones.kt              (dari mistick-launcher) 60 zon JAKIM, lalai KDH01
app/src/main/res/layout/ activity_main (bento + drop_zones + picker), tile, item_app, item_prayer
app/src/test/...        PrayerLogicTest, LyricsLogicTest
app/kereta.keystore     Kunci tetap (pass android, alias kereta) supaya APK boleh update
.github/workflows/build.yml  Unit test + build + emulator API 34 1920x1200 (density 240) + screenshot + release "latest"
SETUP.md                Pasang & bagi kebenaran guna Bugjaeger (arahan ADB)
screenshots/            sebelum-launcher-lama.jpg, selepas-*.png
```

## Keputusan penting
- Kotlin + View biasa (tanpa Compose) supaya ringan. AGP 8.5.2, Gradle 8.9, Kotlin 1.9.24, Java 17, minSdk 26, target 34.
- Build hanya di GitHub Actions (tiada Android SDK di persekitaran Claude). APK: Releases tag `latest`.
- Hasil CI (build.log, home.png, picker.png, drag.png, after-drop.png, crash.log, app.log, api-check.txt) → branch `ci-out`.
  Baca: `git fetch origin +refs/heads/ci-out:refs/remotes/origin/ci-out`.
- Split view guna sistem Samsung (bukan buatan sendiri). Sisi KIRI pasti; KANAN: sistem letak app di kiri dahulu → toast suruh tekan swap.
- Font sistem (sans-serif/black), bukan Nunito (elak muat turun font). Ikon kotak = ikon sebenar app.
- Waktu solat: semula guna kod mistick-launcher.

## Status (7 Dis 2026)
- v1 dibina & lulus CI: unit test, build, emulator API 34 1920x1200 tanpa crash. Waktu solat KDH01 dimuat turun.
- Bug dibetulkan selepas CI pertama: (1) status akses notifikasi salah ("Perlukan akses" walaupun dah dibenarkan),
  (2) hold & lepas tidak buka Tukar app (kawasan drop belum ada saiz) → drop_zones kini sentiasa VISIBLE alpha 0.
- Belum diuji di tablet sebenar: YT Music ReVanced, lirik, split view Samsung.

## Isu tertunggak
- KANAN dalam split view perlu diuji di tablet sebenar (mungkin perlu tekan swap sendiri).
- `enabled_accessibility_services` via ADB menggantikan senarai accessibility lain.
- Lirik bergantung pada LRCLIB; tajuk YouTube bukan lagu (podcast/cerita) biasanya tiada lirik.
- Keystore dalam repo: risiko rendah untuk kegunaan peribadi.
