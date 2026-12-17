# makmirzaAddons

A curated suite of **12 frosted-glass Android home-screen widgets** built with Kotlin, Jetpack Compose, Material 3, and native `RemoteViews` — designed for offline speed, zero ads, zero tracking, and foldable devices (including dual-pane layout at `width >= 600dp`).

**By Dr. Mohammad Amin K. Mirza** — Makkah, Saudi Arabia

## Features (12 Curated Widgets)

### Time, Sky & Date
- **Swiss Chronometer Watch (`3x3`)** — 4 classical bezels (Brushed Steel, 18K Gold, Everose Gold, Black Titanium), 5 luxury dials (Obsidian, Royal Navy, Emerald, Ivory Classic, Burgundy), 5 second-hand accents, live native second hand, and twin Hijri/Gregorian date windows.
- **Animated 3D Weather & Moon Phases (`4x2`)** — 4-frame native `<ViewFlipper>` atmospheric motion overlay on the home screen, 60 fps animated backdrop in-app, AQI, UV, sunrise/sunset, and realistic 3D moon phases across 10 cities.
- **Hijri–Gregorian Date Converter** — Instant offline conversion inside the app.

### Quran & Worship
- **Quran Khatmah 1 & 2 + Hifz (`4x2`)** — Independent dual Khatmah trackers, all 10 Qira'at / 20 Riwayat (Hafs 'an Asim default), automatic daily page targets, 4 gentle daily reminders, and step-by-step Hifz tracking.
- **Prayer Times & Qiblah (`4x2`)** — 12 global calculation methods, 4-phase Prayer/Iqamah flow (2m Adhan banner → Iqamah countdown `15m` / `5m` Maghrib → 15m `Iqamah Now` banner → Next Prayer), per-prayer toggles, Male/Female TTS or bundled MP3 (`azan_takbir.mp3` & `iqamah.mp3`), optional 15-minute auto-vibrate with safe restore, Duha reminder, and Qiblah compass with live Figure-8 calibration.
- **Smart Tasbeeh (`2x2`)** — OLED black full-screen counter with volume-key counting, milestone feedback, and monthly stats.
- **Morning & Evening Athkar (`4x2`)** — Auto-switching interactive counter with daily reset.
- **Night Thirds & Tahajjud Strip (`4x1`)** — Offline Duha, Zawal, first third, midnight, and last third indicators.
- **Daily Ayah & Wisdom (`4x2`)** — Classical Arabic calligraphy pod with bookmarks and custom entries.

### Countdowns, Wellness, Telemetry & Analytics
- **Saudi School & Gov Holidays (`2x2`)** and **Islamic Occasions (`2x2`)**.
- **Fasting Chrono-Ring (`2x2`)** — Synced with daily hydration (`+250 ml`) and morning/evening supplements.
- **Device Telemetry & Torch (`4x1`)** — Battery, temperature, storage, and RAM dials with tap-to-clean and torch toggle.
- **Progress Analytics & Portable Backup** — Day / Week / Month motivational analytics, streak tracking, 30-day heatmap, and zero-permission JSON backup/restore.

## Typography & Licensing

- **Public Build:** Bundles `ae_Cortoba` (Hijazi Arabic font) licensed under **GNU GPL v2** (`app/src/main/assets/fonts/Cortoba-GPL.txt`).
- **Source License:** Released under **GNU GPL v2** (`LICENSE`).
- **Optional External Font Pack:** `ThuluthFontLoader` checks for an optional companion package (`com.makmirza.fontpack.thuluth`) if installed on a user's device, falling back automatically to the bundled Hijazi font everywhere else.

## Building

1. Open the project in Android Studio (AGP 9 / JDK 17).
2. Build a signed APK via **Build → Generate Signed App Bundle / APK → APK** (`release` variant).
3. R8 full-mode shrinking and `proguard-rules.pro` rules for WorkManager/Room/DataStore are pre-configured.

## Notes for Samsung & Foldable Devices

- Exclude `MakmirzaAddon` from battery optimization in **Settings & About** so Adhan, Iqamah, Duha, and Quran alarms fire reliably.
- To enable automatic 15-minute vibrate during prayer, grant **Do Not Disturb / Notification Policy Access** from the **Prayer & Qiblah** tab.

---

### نبذة مختصرة
حزمة من **١٢ ويدجت زجاجية فاخرة** للأندرويد بدون إعلانات أو تتبع، تجمع بين الساعة السويسرية الكرونوميتر، الطقس المتحرك، ختمة القرآن والحفظ، مواقيت الصلاة والإقامة وكتم الصوت التلقائي ١٥ دقيقة، بوصلة القبلة مع المعايرة، المسبحة الذكية، الأذكار، الصيام والماء، عدادات الجهاز، وإحصائيات يومية/أسبوعية/شهرية مع نسخ احتياطي.
