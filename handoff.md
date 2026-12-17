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
    - `AdhanService` now holds `PARTIAL_WAKE_LOCK` (`WAKE_LOCK` permission added), uses `ServiceCompat.startForeground` with `FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK`, requests exclusive alarm audio focus, and uses clear volume on test.
    - Verified on phone: 6 exact `AlarmClock` alarms scheduled in `AlarmManager`, adhan keeps playing with screen off, and stops immediately on Volume Down.
  - **Quran audio sync, Surah navigation & Mushaf polish (verified live on phone):**
    - **Reciter-aware Warsh/Hafs audio numbering (`Recitation.kt`, `Book.kt`, `Audio.kt`):** EveryAyah's `warsh/warsh_Abdul_Basit_128kbps` uses true Warsh 6214 Madani numbering, while `warsh_yassin_al_jazaery_64kbps`, `warsh_ibrahim_aldosary_128kbps`, and all 5 Hafs reciters use Hafs 6236 Kufi numbering. Added `Voice.numbering`, `buildHafsToWarshMap`, `audioNumbersFor(displayRiwaya, audioNumbering, verse)`, and `surahCountFor(surah, numbering)` so all 16 `(Mushaf × Reciter)` pairs align 100% accurately, and switching reciter while playing resumes seamlessly on the current ayah.
    - **Exact Mushaf page resolution (`resolveActualPages` in `Book.kt`):** Derives every verse's page directly from `page_line` (fixing 686 Warsh and 56 Hafs page-boundary mismatches where `ayah.page` differed by ±1 page from the rendered Mushaf).
    - **Fixed Surah navigation snapping back to Al-Fatiha (`Reader.kt`, `Plus.kt`):** `LaunchedEffect` now auto-scrolls ONLY while actively playing on a new ayah (`lastFollowedId` guard); paused audio never hijacks Surah/Page navigation, and tapping Play on another page starts reciting the visible page/Surah instead of resuming the old one.
    - **Mid-page Surah focus & in-Mushaf Quick Surah Picker (`Reader.kt`):** Tapping a Surah that starts mid-page (e.g., Al-Kahf on p.293 or An-Nas on p.604) focuses that Surah in the top bar and `ReaderPlayer`; tapping the Surah title in the Mushaf top bar opens a searchable 114-Surah picker without leaving the Mushaf.
    - Exact per-ayah span highlighting (`parseMushafLineSpans` in `Book.kt` & `MushafPageView` in `Reader.kt`) + tap-offset detection, full Quran volume (`1.0f`), Warsh Tafsir mapping, Warsh Hifz verse lookup, and accurate offline surah download counts.
  - **App-wide smoothness & correctness (`LibraryScreens.kt`, `Alerts.kt`, `Tracking.kt`, `Find.kt`):**
    - Moved `hadith.sqlite` (56 MB), `guides`, `texts.sqlite`, `GoPrayScreen` verse lookup, and `Jump` loading off the Main thread into `produceState(Dispatchers.IO)` to eliminate UI freezes.
    - Blocked marking future dates or future prayers of today in `PrayerTrackingScreen` (consistent with Home/Days).
  - **Library & Sira/Qisas:** `hadith.sqlite` (9 collections, 36,064 hadiths), `guides.json` (12 guides), `texts.sqlite` (Ibn Hisham, Ibn Kathir's al-Fusul & Qisas al-Anbiya').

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
