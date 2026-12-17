# Salat (`com.tsouli.salat`): handoff

Prayer times, adhan, Quran, hadith and Islamic library. A personal Android app (Kotlin, Compose, Hilt,
Room, Media3, Glance). Modules: `:app`, `:prayer-engine`.
This folder used to be `D:\Projects\personal\android-mods\muslim-app`. It is now its own project.

## Next tasks (in order)

1. **The app in Arabic only** (asked 2026-12-17). Remove French and English everywhere:
   - `tr(fr, ar, en)` returns Arabic;
   - remove the language setting and the "language" preference;
   - force RTL;
   - Arabic labels in notifications, widgets and the alarm screen;
   - check the Arabic texts that only existed in French.

   Keep the code simple: `tr()` can become `ar` only, then clean up the calls.
2. **Phone test of branch `salat-next`.** It is installed on the phone (2026-12-16 23:03) but not tested yet. See "Test checklist" below.
3. Fix what the test finds, then merge `salat-next` into `main`.
4. Remove the bad adhan recordings once the user has listened to them (`adhan_call` from Mahfoudou may be a talk, not an adhan).

## State

- `main` = `d002c67` (audit fixes merged).
- `salat-next` (not merged), 4 commits:
  - `f93d849` Prayer:
    - 7 Commons adhans in `res/raw`;
    - the adhan is no longer cut at screen-off;
    - "Go pray" mode (`GoPray` in `scheduling/Alarms.kt`);
    - honest tracking dialog (`PrayerCheck`);
    - GPS anywhere (Geocoder, method by country, worldwide search), 9 new methods in `prayer-engine`.
  - `e51679b` Quran:
    - checkpoints (prefs `cp:<name>`) and reading history;
    - `ReaderPlayer` inside the reader;
    - surah groups;
    - Hifz from a checkpoint.

    All in `feature/quran/Plus.kt`.
  - `3f9a3af` Library: `hadith.sqlite` (9 collections, 36,064 hadiths) and `guides.json` (12 guides, every evidence checked), in `feature/library/`.
  - `45a4d9c` Sira and Qisas: `texts.sqlite` (Ibn Hisham, Ibn Kathir's al-Fusul, Ibn Kathir's Qisas al-Anbiya').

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
  - `AssetsIntegrityTest`, `BackupValidationTest`, `HisnIntegrityTest`, `LibraryIntegrityTest` (sqlite-jdbc + org.json, test-only);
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
- One feature at a time. Reports to the user in French (until the app is Arabic-only, UI texts stay fr/ar/en).
- Commit after the phone test. Commit trailer: `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- No subagents.

## Phone (Galaxy S25 Ultra, Android 17, temporary KernelSU root)

- adb over Wi-Fi: `adb devices`; if it's not listed, `adb mdns services` and match the serial `R5CXC3HHGQH`.
- Before any UI test, check `dumpsys window | grep mCurrentFocus`. Don't disturb the user while they are using the phone (RustDesk etc.).
- Don't approve permission prompts for the user. Never show the user's phone number.
- Atlas (another app) also runs on this phone. Never force-stop `com.tsouli.atlas` or `com.example.batteryoverlay`.

## Test checklist (salat-next)

1. **Adhan:**
   - set a prayer to sound, listen to the 7 recordings (Settings → adhan sound);
   - "Test in 6 seconds", then let the screen go off: the adhan must keep playing;
   - a volume key or Stop stops it.
2. **Go pray mode:** turn it on and check the full-screen reminder after a real adhan.
3. **Tracking:** tapping a prayer opens the dialog; a future prayer is refused. Today's 5 prayers were wrongly marked done on 2026-12-16.
4. **Location:** world search (Paris), then put the user's own city back.
5. **Quran:** add a checkpoint, check the 🚩 list, use the reader player (repeat, speed), open the surah groups.
6. **Library:**
   - hadith (book → chapter), search for "النية", the hadith of the day;
   - the Sira and the Prophets books;
   - Ahkam → Wudu' → evidence.
