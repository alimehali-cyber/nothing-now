# YAL pilot — install, smoke checklist, and release notes

YAL is an offline-first, Persian-first strength program. This document is
the pilot handoff: how to install a build, what to verify before calling
it good, what is intentionally limited, and what to send back when
something is wrong.

## Current pilot build

- **Version:** 1.1.0 (versionCode 2), shown in Me tab → version line.
- **Download:** https://github.com/alimehali-cyber/nothing-now/releases/download/apk-latest/app-release.apk
  (the rolling `apk-latest` release; rebuilt by CI on every push to the
  working branch).
- **Requirements:** Android 12 (API 31) or newer. About 180 MB download —
  the 680 animated exercise clips ship inside the APK so training works
  fully offline.
- **Signing:** until a release keystore secret is configured in GitHub,
  pilot APKs are signed with the debug key. That is fine for sideloading,
  but updates must come from the same signing key or Android will refuse
  the install — uninstall first if an update is rejected.

Install: open the APK link on the phone, allow "install unknown apps" for
the browser/files app when asked, then install.

## Smoke checklist (10 minutes)

Run this on a fresh install before a pilot build is announced:

1. **First run** — complete onboarding (profile, screening, schedule).
   The Today tab should show a session hero, not a blank screen.
2. **Start a workout** — log a set with reps/weight/RIR. Rotate the phone
   and background the app mid-workout; return and confirm the set is
   still there (drafts persist). Finish the session; Today should mark
   today done.
3. **Readiness** — add a check-in with poor sleep on Today; confirm the
   session suggestion eases (extra RIR) rather than changing loads.
4. **Library (Exercises tab)** — search a Persian name and an English
   name; filter by a muscle and by "my equipment"; star a favorite;
   open an exercise, scrub the animation slider, switch male/female
   body; tap a similar exercise.
5. **Plan** — scroll the week plan and nutrition card. Log a food entry
   from the built-in list; confirm kcal/protein totals move.
6. **Progress** — weight chart, volume bands, and history list render.
   Edit one logged set (change reps) and confirm the value sticks after
   leaving and returning.
7. **Me tab** — change the training schedule; toggle reminders (allow
   notifications when asked) and smart-coach insights. Switch language
   FA ↔ EN and confirm strings follow.
8. **Backup round-trip (the important one)** — Me tab → export backup,
   copy the text somewhere safe. Clear app storage (or install fresh),
   import the backup, and verify: profile, program, history, favorites,
   and toggles are restored.
9. **Optional integrations** — with permission granted, sync to Health
   Connect once; reminders should arrive near the chosen training time
   (inexact by design, a few minutes of drift is normal).
10. **Offline pass** — airplane mode: repeat steps 2 and 4. Everything
    except food *search* (which queries Open Food Facts) must work.

## Privacy and permissions, honestly

- Training, planning, the library and all coaching math run on-device.
  Nothing is uploaded automatically.
- `INTERNET` is used only when you tap food search or scan a barcode;
  only the search text / barcode number is sent to Open Food Facts.
- `CAMERA` decodes barcodes on-device; no photos are stored or sent.
- Health Connect permissions are opt-in: write workouts/weight, and
  (separately) read sleep and other apps' exercise sessions.
- OS auto-backup includes the app database (see
  `res/xml/data_extraction_rules.xml`), but the in-app JSON export in
  the Me tab is the canonical, portable backup — prefer it before
  switching devices, and treat exported text as personal data.

## Known limitations

- Reminders are inexact alarms (no exact-alarm permission); timing is
  approximate and the system may delay delivery.
- Food values are estimates from Open Food Facts or hand entry; the app
  shows ranges and adherence, not medical or dietary advice.
- Health Connect import covers sleep and exercise minutes for the last
  7 days; it does not import strength sets.
- The 3D explorer is a guided animation with common-mistake overlays —
  it is not motion analysis and cannot judge your form.

## Reporting a problem

Please include:

- Phone model and Android version, and the app version (Me tab).
- Exact steps: what you tapped, expected result, actual result.
- A screenshot if the screen looks wrong.
- Whether airplane mode changes anything.
- A backup export **only** if you are comfortable sharing it with the
  maintainer you trust — it contains your full training/food history.

## Maintainer release checklist

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`
   (the in-app version line and food-search user-agent read
   `BuildConfig`, so nothing else hard-codes it).
2. Push; wait for CI **and** Release workflows to go green. A failed
   build posts the Gradle errors as a commit comment on the SHA.
3. Verify the rolling `apk-latest` asset: new size and updated
   timestamp; download it and install over the previous pilot build.
4. Run the smoke checklist above on a real device/emulator.
5. Note anything deferred in this file's limitations before announcing.
