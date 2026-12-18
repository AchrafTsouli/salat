# Salat (`com.tsouli.salat`): handoff

Prayer times, adhan, Quran, hadith and Islamic library. A personal Android app (Kotlin, Compose, Hilt,
Room, Media3, Glance). Modules: `:app`, `:prayer-engine`.
This folder used to be `D:\Projects\personal\android-mods\muslim-app`. It is now its own project.

## Next tasks (in order)

1. Listen to the 7 new studio Adhans in Salat → الصلاة → (any prayer) → صوت الأذان and pick your preferred voice.
2. Optional: test switching between all 8 Quran reciters (Warsh + Hafs) in both رواية ورش and رواية حفص.

## State

- `main` includes all `salat-next` features + Arabic-only RTL + Adhan & Quran fixes + stability/UX polish (updated 2026-12-17):
  - **Arabic-only RTL:** `tr()`, `Language`, and `localized()` removed; RTL + Noto Sans Arabic forced everywhere (UI, notifications, channels, widgets, Quick Settings tiles, shortcuts, manifest, alarm & Go Pray screens).
  - **System permissions verified on phone:** all 5 checks green in `حالة النظام` including `USE_FULL_SCREEN_INTENT` (auto-granted for ADB sideloaded apps).
  - **Adhan fixed & studio audio bundled:**
    - Replaced the 7 ambient Wikimedia Commons `.ogg` recordings with 7 clean studio MP3 adhans from Internet Archive (`adhan_makkah`, `adhan_fajr_afasy`, `adhan_afasy`, `adhan_madinah`, `adhan_aqsa`, `adhan_qatami`, `adhan_imadi`; defaults: Fajr = Mishary Alafasy Fajr, others = Makkah Masjid al-Haram).
    - `alarmsEnabled()` now defaults to ON when any prayer has an active alert (`mode != "mute"`) unless explicitly disabled; selecting Adhan/Notification in prayer detail sets `enabled=true`.
    - `AdhanService` now holds `PARTIAL_WAKE_LOCK` (`WAKE_LOCK` permission added), uses `ServiceCompat.startForeground` with `FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK`, requests exclusive alarm audio focus, plays all the way to `onCompletion` (10 min safety cap; test no longer cuts at 15s), defers `Silence.begin()` until after the adhan ends, and starts `fade` at 25% over 4s.
    - `Sound` screen (`Alerts.kt`) now starts playing an instant preview as soon as an adhan is tapped (tapping again stops it).
  - **RTL Sidebar Drawer & Compact Info Icons (`MainActivity.kt`, `Components.kt`, `Prayers.kt`):**
    - Replaced the 5-tab bottom `NavigationBar` with a full Material 3 RTL `ModalNavigationDrawer` (opened via swipe or top-bar menu icon; gestures disabled inside Mushaf `HorizontalPager`), organizing all 17 app sections into 4 clean groups.
    - Added compact clickable `InfoButton(title, text)` dialog icons in toolbars/settings (replacing bulky inline explanation banners) and made empty-state `Notice` rows compact.
  - **Quran audio sync, Full-Screen Mushaf & Numerals (`Reader.kt`, `Book.kt`, `Find.kt`, `Recitation.kt`, `Plus.kt`, `Audio.kt`):**
    - True full-screen Mushaf by default (`chromeVisible = false`, audio player hidden until toggled via the Headphones icon or ayah long-press). Floating translucent Top & Bottom overlays toggle on single tap anywhere on the page with zero text reflow; long-press on any ayah opens the verse action menu. All display/navigation tools live in one compact Quick Settings sheet (`Tune`).
    - Added numeral style setting (`useWesternDigits()`, default `123` / `876`, switchable to `١٢٣` / `٨٧٦`) applied across Mushaf ayah markers, page badges, Juz/Hizb headers, and Surah picker.
    - **Reciter-aware Warsh/Hafs audio numbering (`Recitation.kt`, `Book.kt`, `Audio.kt`):** `warsh/warsh_Abdul_Basit_128kbps` uses Warsh 6214 numbering while `yassin`, `dosary`, and the 5 Hafs reciters use Hafs 6236 numbering; all 16 `(Mushaf × Reciter)` pairs align 1:1 or via exact Warsh↔Hafs maps.
    - **Exact Mushaf page resolution (`resolveActualPages` in `Book.kt`):** Derives every verse's page directly from `page_line` (fixing 686 Warsh and 56 Hafs page-boundary mismatches).
    - **Fixed Surah navigation snapback & mid-page Surah focus (`Reader.kt`, `Plus.kt`):** Paused audio never hijacks navigation; mid-page Surahs (e.g., Al-Kahf p.293, An-Nas p.604) stay focused in the header & player; in-Mushaf Quick Surah Picker searches all 114 surahs.
  - **Ahkam & Ibadat expanded with movement illustrations (`guides.json`, `Library.kt`, `LibraryScreens.kt`, `GuideIllustrations.kt`):**
    - Expanded from 12 to 23 categorized guides (الطهارة، الصلوات، السنن والنوافل، المناسك والأركان، الآداب والعبادات — adding Rawatib, Qiyam/Witr, Duha, Istikhara, Jumu'ah, Voluntary Fasting, Umrah, Hajj, Masjid/Jama'ah etiquette, Adhan Sunan, Tawbah/Istighfar), all 100% verified against bundled `quran.sqlite` and `hadith.sqlite` by `LibraryIntegrityTest`.
    - Added custom Compose Canvas movement diagrams (`GuidePoseIllustration`) for Wudu, Tayammum, and Salat postures (Qiyam, Takbir, Recitation, Ruku', Sujud, Juloos/Tashahhud, Taslim).
  - **App-wide smoothness & correctness (`LibraryScreens.kt`, `Alerts.kt`, `Tracking.kt`, `Find.kt`):**
    - Moved `hadith.sqlite` (56 MB), `guides`, `texts.sqlite`, `GoPrayScreen` verse lookup, and `Jump` loading off the Main thread into `produceState(Dispatchers.IO)` to eliminate UI freezes.
    - Blocked marking future dates or future prayers of today in `PrayerTrackingScreen` (consistent with Home/Days).
  - **In-App GitHub Releases Auto-Updater (`core/update/Updater.kt`, `MoreSettings.kt`, `Prayers.kt`, `MainActivity.kt`):**
    - Checks `https://api.github.com/repos/AchrafTsouli/salat/releases/latest` automatically every 6h on startup (and on-demand in `حول التطبيق`), compares SemVer tag vs installed `versionName`, downloads the `.apk` asset with live progress bar, and launches Android's Package Installer via `FileProvider` (`REQUEST_INSTALL_PACKAGES`).
    - Current public GitHub Release: `v1.2.0` (`versionCode = 3`) on `AchrafTsouli/salat` (Public).
  - **Live Lock-Screen Notification (`LivePrayerNotif.kt`, `notif_prayer_live.xml`, `LiveNotifTest.kt`):**
    - Silent `IMPORTANCE_DEFAULT` + `VISIBILITY_PUBLIC` ongoing notification (`SalatLive`) with native Android `<Chronometer>`, mosque icon, Hijri date + City, and quick actions.
    - 3 exact transitions: normal (`-time`) > 15m before adhan, **RED** (`-time`) within 15m before adhan, and **`+time`** counting UP for 30m after adhan before automatically switching to the next prayer.
  - **6 Flagship App Themes & Redesigned Responsive Widgets (`Theme.kt`, `WidgetTheme.kt`, `NextWidget.kt`, `ExtraWidgets.kt`, `TasbihWidget.kt`, `MoreSettings.kt`):**
    - Added 6 WCAG-AA verified app themes (`زمرد زجاجي`, `OLED ذهبي`, `سماء المسجد`, `ليل عميق`, `ورقي كريمي`, `Material You`) + integrated Widget Studio (`المظهر والويدجت`) with live preview, style selector, and opacity slider (`35%–100%`).
    - Redesigned all 4 Glance widgets (`Next` 2×1/4×1/4×2, `Today` 4×1 pill bar ↔ 4×2 card, `Verse` 4×1/4×2 Warsh/Hafs aware, `Tasbih` 2×1/2×2) with anti-aliased rounded backgrounds, borders, user opacity, and live ticking `<Chronometer>` pills.
  - **Indoor GPS & Foreground Adhan Popup (`Setup.kt`, `Alarms.kt`, `AndroidManifest.xml`):**
    - `Gps` queries `FUSED_PROVIDER`, `NETWORK_PROVIDER`, and `GPS_PROVIDER` in parallel with instant `<30 min` last-known fallback (verified live on phone: `تم حفظ الموقع → سلا · MA · Africa/Casablanca`).
    - `AdhanService` launches `MainActivity("ring")` directly on top of active apps (`SYSTEM_ALERT_WINDOW` check added to `حالة النظام`).
  - **Library & Sira/Qisas:** `hadith.sqlite` (9 collections, 36,064 hadiths), `guides.json` (23 guides), `texts.sqlite` (Ibn Hisham, Ibn Kathir's al-Fusul & Qisas al-Anbiya').

## Build, test, install

```bash
export JAVA_HOME="C:/Program Files/Eclipse Adoptium/jdk-17.0.21.10002-hotspot" ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"
./gradlew :prayer-engine:test :app:testDebugUnitTest :app:assembleRelease --console=plain
```
- Release is R8-minified and signed with `debug.keystore` in this folder. It is git-ignored; never delete it, or updates won't install over the current app.
- Install (Git Bash, `export MSYS_NO_PATHCONV=1`, adb = `~/AppData/Local/Android/Sdk/platform-tools/adb.exe`):
  1. `adb shell "su -c 'sh /data/local/tmp/vector-ok.sh'"` must print **SAFE**;
  2. then `adb install -r "D:/Projects/personal/salat/app/build/outputs/apk/release/app-release.apk"`. Use a Windows path; `/d/...` fails.
- Tests:
  - `AssetsIntegrityTest` (includes `warshToHafsAudioMappingAndMushafSpansAreExact`), `BackupValidationTest`, `HisnIntegrityTest`, `LibraryIntegrityTest`;
  - `prayer-engine` `EngineTest`.

## Data tools (`data-tools/`, node 26 with `node:sqlite`; no Python on this PC)

- `hadith.js` builds `assets/hadith.sqlite` from hadith-api (fawazahmed0, Unlicense). Its cache is in `data-tools/.cache/hadith/` (git-ignored).
  - Muslim numbers: `ref` = Fuad Abd al-Baqi numbering (`arabicnumber`).
- `texts.js` builds `assets/texts.sqlite` from OpenITI (CC BY-NC-SA 4.0). Its cache is in `data-tools/.cache/texts/`.
- `check.js` prints a hadith (`book:num`). `check-guides.js` verifies `guides.json`.

## Rules

- **Nothing invented in religious content.** Every text comes from a named, verifiable source, credited in About (`MoreSettings.kt`). New references must be checked against the bundled data (there is a test).
- **APK size doesn't matter** to the user.
- Ask before downloading anything; give the file name, source and size.
- One feature at a time. Reports to the user in French.
- Commit after the phone test.
- No subagents.

## Phone (Galaxy S25 Ultra, Android 17, temporary KernelSU root)

- adb over Wi-Fi: `adb devices`; if it's not listed, `adb mdns services` and match the serial `R5CXC3HHGQH`.
- Before any UI test, check `dumpsys window | grep mCurrentFocus`. Don't disturb the user while they are using the phone (RustDesk etc.).
- Don't approve permission prompts for the user. Never show the user's phone number.
- Atlas (another app) also runs on this phone. Never force-stop `com.tsouli.atlas` or `com.example.batteryoverlay`.
