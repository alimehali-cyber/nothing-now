# YAL — یال

A Persian-first Android training app. It asks a handful of questions, builds a
weekly plan from them, and shows every movement as a live 3D body you can turn,
scrub and study.

Everything runs on the phone. There is no account, no server, and no network
permission in the manifest. The 3D clips ship inside the APK.

---

## What it does

**Builds a plan, not a wish.** Age, sex, height, weight, training history, goal,
days per week, minutes per session, equipment and painful joints all change the
output: the split, the movements, the sets, the rest, the food targets and the
cardio. The numbers and the reasoning behind them are in
[docs/METHOD.md](docs/METHOD.md).

**Shows what to do, in 3D.** Every exercise in the library is a skeleton
animation rendered on the device: drag to orbit, pinch to zoom, tap a muscle to
isolate it, pause and scrub frame by frame, and switch between the correct form
and the common mistakes for that movement.

**Counts the work.** Each set is logged with reps, weight and reps-in-reserve.
The app suggests a starting load from body weight and training age, offers a short
guided calibration for anyone who would rather not guess, then follows your own
numbers instead. Rest timers, a session summary and a history follow from that.

**Gives direction, not a calorie count.** The plan says "a small deficit",
"maintenance" or "a small surplus" and a protein range, because a number derived
from an equation is not a measurement. The full energy model is documented for the
curious, not printed as an instruction.

**Keeps promises small.** The outlook card gives population ranges for twelve
weeks, not a guarantee, and the app says so in the same breath.

**Speaks Persian first.** All copy was written in Persian, not translated into
it. Numbers use Persian digits, dates are Jalali, the whole layout flips to
right-to-left, and Vazirmatn carries the type. English is one tap away and is
written the same way, natively.

---

## Building

Requirements: JDK 17 and the Android SDK with platform 35.

```bash
./gradlew :app:assembleDebug
```

`minSdk` is 31 because the player needs OpenGL ES 3 and the modern asset APIs.
The debug APK is roughly 60 MB, almost all of it the 3D clips.

---

## Layout of the code

```
app/                      the app itself, package app.yal.fit
  data/Models.kt          everything that is serialised: profile, program, logs
  data/Library.kt         loads exercises.json from assets
  domain/Science.kt       every constant and formula the plan uses
  domain/Planner.kt       profile in, twelve week program out
  domain/Schedule.kt      dates, weeks, streaks; the week starts on Saturday
  i18n/Strings.kt         the Persian copy, plus the shared interface
  i18n/EnStrings.kt       the English copy
  ui/theme/Theme.kt       palette, type, shapes, layout direction
  ui/components/          glass surfaces, charts, the 3D wrapper
  ui/screens/             onboarding, today, plan, session, exercise, progress, profile
  assets/exercises.json   the curated library: names, cues, muscles, mistakes
  assets/data/            clips, rigs, equipment, skins for the player
player/                   the 3D renderer, package app.talktofit.exerciseplayer
tools/curate.py           rebuilds assets/ from the upstream repository
```

State lives in one place: `AppState` holds the saved data, the exercise library
and the player, and every write goes through it. Persistence is a single JSON
file in the app's private directory (`files/yal.json`), written atomically.
There is no database because there is no query: the whole record is a few
hundred kilobytes at most.

---

## The 3D assets

The clips, rigs, equipment meshes and skins come from
[talktofit-3d-exercises](https://github.com/cihataykas/talktofit-3d-exercises)
(MIT, © Mustafa Cihat Aykaş) and are vendored under `app/src/main/assets/data`.

`tools/curate.py` is the only way those files should change. It copies the clip
and equipment files for a curated list of movements, rewrites the bilingual
library (`exercises.json`), rebuilds `catalog.json` for the player, and fails
loudly if an id is missing, duplicated or untranslated:

```bash
python3 tools/curate.py --source /path/to/talktofit-3d-exercises
```

97 movements are kept instead of the upstream 680, which takes the asset folder
from ~400 MB to ~55 MB. Every kept movement has its cues, muscles and mistakes
written or checked by hand, in both languages.

The remaining clips are the obvious next step and the obvious cost: all 680
movements is roughly 400 MB of assets and about 9,000 lines of copy to write by
hand. That does not fit in a base APK — Play caps it at 150 MB — and it would
also mean shipping machines, cables and benches that the plan cannot program
without curated cues. The workable path, when the copy exists, is an on-demand
asset pack (Play Asset Delivery) for the long tail, with the curated 97 in the
base install so the app is useful on the first launch and offline. `tools/curate.py`
already takes a list, so that split is a data change, not a rewrite.

The animations are keyframe-solved poses, so joint angles are close but not
measured. Muscle highlighting is approximate. Neither is a substitute for a
coach looking at you.

---

## Text and numbers

* **Font** — Vazirmatn (SIL Open Font License 1.1), five weights, bundled.
* **Digits** — `FaStrings` formats Persian digits and the Persian decimal
  separator; `EnStrings` uses Latin digits. Charts, timers and summary cards all
  go through those formatters.
* **Dates** — converted to the Jalali calendar in `Strings.kt`; the app never
  shows a Gregorian date in Persian.
* **Direction** — the theme provides `LayoutDirection.Rtl` for Persian, so
  chevrons, sliders and rows mirror themselves. There is no per-screen direction
  flag anywhere.

Adding a string means adding it to `Strings`, `FaStrings` and `EnStrings`. Both
implementations are checked for the same member set.

---

## Privacy

No permissions, no analytics, no network calls. Body weight and training history
are written to the app's private storage and never leave the device. Clearing app
data or the reset button in the profile tab removes everything.

---

## Honest limits

* The plan is built from published ranges and population averages. It does not
  measure you, and it is not a diagnosis.
* First-session loads are estimates from body weight and training age. They are
  there to be corrected by your first two weeks, not trusted.
* The calorie and protein targets use the Mifflin-St Jeor estimate, which is
  accurate for most adults and wrong for some, notably very lean or very heavy
  people and people with thyroid conditions.
* If a joint hurts, the app is not the thing to consult.

## Licences

* App code: see the repository's licence.
* 3D player and assets: MIT, © 2026 Mustafa Cihat Aykaş — notices in
  `app/src/main/assets/licenses/`.
* Vazirmatn: SIL Open Font License 1.1 — notice in
  `app/src/main/assets/licenses/`.
