# YAL — یال

A Persian-first Android training app. It asks a handful of questions, builds a
weekly plan from them, and shows every movement as a live 3D body you can turn,
scrub and study.

Everything runs on the phone. There is no account and no server. Training is
fully offline — the 3D clips ship inside the APK. The only network call is the
food search on the Progress tab, and only when you tap its buttons, and the only
other integration is an optional one-way sync to Health Connect that you turn
on yourself. See Privacy below.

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

**Adapts when life intervenes.** Sessions rotate in order rather than being
hard-bound to weekdays: miss a day and that focus rolls forward to the next
opportunity instead of vanishing from the week; skip it deliberately and the
plan moves on with no debt. Inside a session you can skip an exercise or its
remaining sets, undo a mistyped set, or swap a busy exercise for a same-pattern
substitute — partial work is recorded honestly and earns progression only for
sets actually done. Deloads count training weeks completed, and the first
session back after weeks away starts a little lighter, then rebuilds from your
logged sets. See [docs/ADAPTIVE.md](docs/ADAPTIVE.md) for the full audit
against leading trainer apps and the studies behind these rules.

**Gives direction, not a calorie count.** The plan says "a small deficit",
"maintenance" or "a small surplus" and a protein range, because a number derived
from an equation is not a measurement. The full energy model is documented for the
curious, not printed as an instruction.

**Keeps promises small.** The outlook card gives population ranges for the first twelve weeks of the plan
weeks, not a guarantee, and the app says so in the same breath.

**Speaks Persian first.** All copy was written in Persian, not translated into
it. Numbers use Persian digits, dates are Jalali, the whole layout flips to
right-to-left, and Vazirmatn carries the type. English is one tap away and is
written the same way, natively.

---

## Building

Requirements: JDK 17 and the Android SDK with platform 35.

```bash
./gradlew :app:assembleRelease
```

`minSdk` is 31 because the player needs OpenGL ES 3 and the modern asset APIs.

The **release** build is the one to install: R8 minifies and shrinks the code,
and the 289 MB of clips, rigs and equipment are deflated inside the zip instead
of being stored raw, which brings the APK to **148 MB** (155,088,866 bytes on the
first CI build) — less than half of the ~304 MB an unpacked-assets build weighs,
YAL is distributed as a sideloaded APK from GitHub releases, not through an
app store, so there is no package-size cap to meet. The clips compress about 3x on
their own; the equipment meshes compress closer to 2x, which is why the package
does not land nearer 100 MB.

Signing: set `YAL_KEYSTORE`, `YAL_KEYSTORE_PASSWORD`, `YAL_KEY_ALIAS` and
`YAL_KEY_PASSWORD` in the environment to sign with your own key; without them
the release build falls back to the debug key so it still installs.

### The APK from GitHub

`.github/workflows/release-apk.yml` builds `assembleRelease` on every push to
the main branch and can be started by hand from the Actions tab. A separate `ci.yml` workflow runs
the unit tests and a debug build on every branch push and pull request, without
publishing anything. The release workflow publishes the APK twice:

* as a workflow artifact (`yal-release-apk`, 30 days), and
* as the rolling release **apk-latest**, whose asset link needs no login.

If you add the four secret values above (the keystore base64 as
`YAL_KEYSTORE_BASE64`), the CI signs with your key instead of the debug one.

---

## Layout of the code

```
app/                      the app itself, package app.yal.fit
  data/Models.kt          everything that is serialised: profile, program, logs
  data/Library.kt         loads exercises.json from assets
  domain/Science.kt       every constant and formula the plan uses
  domain/Planner.kt       profile in, rolling open-ended program out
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
and equipment files for the movements it is asked for, rewrites the bilingual
library (`exercises.json`), rebuilds `catalog.json` for the player, and fails
loudly if an id is missing, duplicated or untranslated:

```bash
python3 tools/curate.py --source /path/to/talktofit-3d-exercises --all
```

The whole upstream library ships: **680 movements**, 1,360 clips (one male and
one female take each), every rig, equipment mesh and skin they need, about
295 MB in `app/src/main/assets`.

Ninety-seven of those movements are hand-written: name, cues, tempo, mistakes
and progression checked line by line in both languages. The other 583 come from
`tools/derive.py`, which composes a Persian name from a gym glossary
(`tools/glossary_fa.py` — no machine translation, unknown words fail the build),
classifies the movement from its own name and muscle map, and attaches the cues
written for that movement *pattern*. So the copy is real Persian and it is
correct about what the movement is, but cues for 583 movements are shared by
pattern rather than written per movement: two different squats can show the same
two sentences. That is the honest trade, and the app's Method page says so.

Consequence for size: with the assets stored raw the package is about 304 MB,
Deflated in the zip — how the release build packs them — the same library
lands at 148 MB. Because YAL is sideloaded rather than published to an app
store, that size is just the weight of the full library, not a limit problem:
there are no native libraries to ABI-split, and download-on-demand asset
packs were rejected because training must work fully offline. The clips are read with `AssetManager.open(...).readBytes()`,
so inflating them costs a few milliseconds per clip load and nothing else.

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

No analytics, no ads, no accounts, no trackers. Body weight, training history
and food entries live in the app's private storage. Two things can leave the
device, both only when you start them yourself:

* **Food search and barcode scan.** Searching on the Progress tab sends the
  search term to Open Food Facts (world.openfoodfacts.org) and brings back
  per-100 g nutrition; scanning a barcode sends only the decoded number.
  Scanning itself is on-device (ML Kit): no image ever leaves the phone, and
  the camera permission is asked for only when you tap "Scan barcode". These
  are the app's only network calls: no account, no user identifier.
* **Health Connect (off by default).** Turning it on in the profile tab grants
  YAL write-only access: finished workouts and body weight are written to
  Health Connect on the same phone. Nothing is read back, syncing stops the
  moment you turn it off or revoke the permission, and the permission screen
  links to an in-app page explaining exactly this.

Clearing app data or the reset button in the profile tab removes everything
YAL stored.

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
