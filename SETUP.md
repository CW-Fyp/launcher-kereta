# Pasang Launcher Kereta di Galaxy Tab A8 (guna phone + Bugjaeger)

## 1. Muat turun APK
Di **tablet**, buka: https://github.com/CW-Fyp/launcher-kereta/releases/tag/latest
→ tekan **launcher-kereta.apk** → Install (benarkan "Install unknown apps" untuk browser jika diminta).

Atau dari **phone** (Bugjaeger): download APK ke phone → tab **Install (ikon anak panah ke atas)** → pilih fail.

## 2. Bagi kebenaran (sekali sahaja) — paling mudah guna Bugjaeger
Android 14 menyekat tetapan ini untuk app yang dipasang luar Play Store, jadi guna arahan ADB.
Dalam Bugjaeger, tab **Commands** → tekan **+** → tampal arahan → jalankan satu per satu:

```
cmd notification allow_listener com.emran.kereta/com.emran.kereta.MediaListener
settings put secure enabled_accessibility_services com.emran.kereta/com.emran.kereta.SplitService
settings put secure accessibility_enabled 1
cmd package set-home-activity com.emran.kereta/.MainActivity
```

| Arahan | Fungsi |
|---|---|
| `allow_listener` | Launcher boleh baca lagu dari YT Music ReVanced (tajuk, cover, butang) |
| `enabled_accessibility_services` + `accessibility_enabled` | Hold + seret kotak → split view Samsung |
| `set-home-activity` | Jadikan Launcher Kereta sebagai Home |

> Nota: arahan `enabled_accessibility_services` **menggantikan** senarai accessibility lain (jika ada).
> Jika tablet guna accessibility app lain, beritahu dulu.

### Cara manual (tanpa ADB)
Settings › Apps › Launcher Kereta › ⋮ (atas kanan) › **Allow restricted settings**, kemudian:
- Settings › Notifications › Device & app notifications (Notification access) › Launcher Kereta › ON
- Settings › Accessibility › Installed apps › Launcher Kereta – Split view › ON
- Settings › Apps › Choose default apps › Home app › Launcher Kereta

## 3. Cara guna
- **Tekan** kotak → buka app.
- **Hold & lepas** (tak gerak) → panel **Tukar app** → pilih → **Simpan**.
- **Hold & seret** → kawasan KIRI/KANAN keluar → lepas → app buka dalam split view, sisi lain papar recent apps.
- Tekan chip lokasi (bawah tarikh) → pilih zon waktu solat JAKIM.
- Tekan kotak lirik → buka app muzik.

## 4. Kemas kini
Setiap kali kod ditolak ke `main`, GitHub bina APK baru di tag `latest`. Install atas yang lama (kunci sama, tetapan kekal).
