# Salat (`com.tsouli.salat`): handoff

Prayer times, adhan, Quran, hadith and Islamic library. A personal Android app (Kotlin, Compose, Hilt,
Room, Media3, Glance). Modules: `:app`, `:prayer-engine`.
This folder used to be `D:\Projects\personal\android-mods\muslim-app`. It is now its own project.

## Next tasks (in order)

1. **Replace field-recorded adhan files with clean studio adhan voices** (awaiting user confirmation before downloading from Internet Archive: Makkah Masjid al-Haram / Ali Ahmed Mullah, Mishary Rashid al-Afasy Fajr, Nasser al-Qatami, Ahmed al-Imadi, Majed al-Hamathani; remove the 7 ambient `.ogg` recordings including `adhan_call.ogg`).
2. **User action on phone:** grant `USE_FULL_SCREEN_INTENT` ("ملء الشاشة") in Salat → حالة النظام so the adhan and "قم إلى الصلاة" screens appear directly over the lock screen on Android 17.
3. Optional: finish manual walkthrough of Library / Location search / Go Pray on unlocked phone.

## State

- `main` includes all `salat-next` features + Arabic-only RTL + Adhan & Quran fixes (merged 2026-12-17):
  - **Arabic-only RTL:** `tr()`, `Language`, and `localized()` removed; RTL + Noto Sans Arabic forced everywhere (UI, notifications, channels, widgets, Quick Settings tiles, shortcuts, manifest, alarm & Go Pray screens).
  - **Adhan fixed:**
    - `alarmsEnabled()` now defaults to ON when any prayer has an active alert (`mode != "mute"`) unless explicitly disabled; selecting Adhan/Notification in prayer detail sets `enabled=true`.
    - `AdhanService` now holds `PARTIAL_WAKE_LOCK` (`WAKE_LOCK` permission added), uses `ServiceCompat.startForeground` with `FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK`, requests exclusive alarm audio focus, and uses clear volume on test.
    - Verified on phone: 6 exact `AlarmClock` alarms scheduled in `AlarmManager`, adhan keeps playing with screen off, and stops immediately on Volume Down.
  - **Quran fixed:**
    - Exact Warsh ↔ Hafs alignment (`buildWarshToHafsMap` in `Book.kt`) maps all 6,214 Warsh verses to their exact EveryAyah (Hafs-indexed) MP3 tracks (covering all 6,235 non-Basmala Hafs verses across the 59 differing surahs, deduplicating shared tracks like Warsh 1:6+1:7 → `001007.mp3`).
    - Exact per-ayah span highlighting (`parseMushafLineSpans` in `Book.kt` & `MushafPageView` in `Reader.kt`) + tap-offset detection so tapping any ayah selects that exact ayah and playback highlights only the recited ayah words.
    - Fixed Quran audio volume (`0.4f` → `1.0f`), Warsh Tafsir mapping, Warsh Hifz verse lookup, and offline surah download count.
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
