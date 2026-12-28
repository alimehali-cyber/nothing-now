# YAL research references

Central library for the scientific and technical sources behind YAL's
coaching decisions. One row per source: what it is, how YAL uses it, and —
critically — the limits of that evidence and whether the full text has been
appraised before encoding anything from it. **No recommendation is hardcoded
from a headline or a single paper**: a source only drives code after its
population, outcomes, limitations, and applicability to YAL's users
(Persian-first, offline, general exercisers incl. beginners and older
adults) have been recorded here.

Status key: **Appraised** = full text / official docs read and reflected in
code; **Roadmap-noted** = known via the master roadmap summary, full-text
appraisal still required before it changes behaviour.

## Scientific references

| Source | Topic | How YAL uses it | Evidence notes / limits | Status |
| --- | --- | --- | --- | --- |
| ACSM 2026 resistance-training position stand (PMC12965823) | Programming foundations: consistency, progressive overload, individualisation, volume | Phase 2 engine redesign anchor (split/frequency/volume/progression rules) | Large synthesis (137 reviews, >30k participants per roadmap). General-population guidance; does not prescribe exact per-user loads | Roadmap-noted |
| 2025 volume dose-response meta-regression (PMID 41343037) | Weekly volume vs adaptation, fractional-set counting methods, diminishing returns | Phase 2 volume accounting: direct vs indirect contribution, rolling windows, diminishing returns | Effect sizes depend on counting method; diminishing returns ≠ hard caps; trained-status moderates response | Roadmap-noted |
| 2024 proximity-to-failure / RIR meta-regression (PMID 38970765) | Effort (RIR) and hypertrophy/strength outcomes | RIR-gated progression; RIR treated as an estimate, not precision measurement | Closer to failure may help hypertrophy on average; not a licence to take every set to failure (fatigue cost, technique risk) | Roadmap-noted |
| Progression models in resistance training (PMID 27433992) | Linear/nonlinear progression principles | Phase 2 adaptive progression (double progression starting point, plateau handling) | Models are frameworks; individual response varies around them | Roadmap-noted |
| Resistance-training frequency research (PMID 29470825) | Weekly frequency per muscle | Flexible split selection by available days (Phase 2) | Frequency effects are largely mediated by total volume; schedule fit matters most | Roadmap-noted |
| Load and hypertrophy research (PMID 27102172) | Load continuum and hypertrophy | Rep-range/load prescriptions by goal (Phase 2) | Wide load range can drive hypertrophy when effort is sufficient; strength is more load-specific | Roadmap-noted |
| ISSN protein & exercise position stand (PMC5477153) | Protein intake for exercising adults (1.4–2.0 g/kg/day range cited) | Phase 4 simple protein guidance (range, not prescription) | Adult exercising population; **not** applied automatically to minors or users reporting relevant medical circumstances | Roadmap-noted |
| PAR-Q+ (ePARmed-X+, eparmedx.com) | Pre-participation screening structure | Onboarding screening already implemented from this structure with original wording; any non-"no" answer routes to professional-advice pathway and caps load progression. Never presented as medical clearance | Screening ≠ diagnosis or clearance; licensed text is not reproduced | Appraised (structure) |
| MacroFactor expenditure methodology | Energy-expenditure estimation from intake + trend weight | Phase 4 weight-trend adaptation concept (small adjustments only with consistent data) | Accuracy depends on consistent logging; YAL must not claim equivalent precision with sparse input | Roadmap-noted |
| USDA FoodData Central / Open Food Facts | Food composition & barcode/product data | Phase 4 optional, cached, offline-first food lookup | Database values vary in quality; online lookup must stay optional | Roadmap-noted |

## Technical references

| Source | Topic | How YAL uses it | Status |
| --- | --- | --- | --- |
| Android Room documentation (developer.android.com/training/data-storage/room) | Structured local persistence, schemas, migrations | Room 2.6.1 primary-store migration (Phases 1B.2–1B.3); schema export committed | Appraised |
| AndroidX Room release notes | Version compatibility (Kotlin/AGP/Gradle/KSP), Gradle plugin, schema export | Version pins in `gradle/libs.versions.toml` (Room 2.6.1 + KSP 2.0.21-1.0.28 for Kotlin 2.0.21) | Appraised |
| Kotlin KSP documentation & releases (kotlinlang.org, github.com/google/ksp) | Annotation processing for Room | Processor pinning matched to Kotlin 2.0.21 | Appraised |
| Robolectric compatibility table (robolectric.org) | JVM Android-framework tests | 4.14.1 @ SDK 35 on JDK 17 for Room persistence tests (4.16/SDK 36 needs JDK 21) | Appraised |
| Android Health Connect documentation | Exercise/weight/sleep data APIs | Write-sync (workouts/weight) plus Phase 5 permission-gated reads: last night's sleep for the check-in, other apps' exercise minutes for cardio (own sessions excluded) | Implemented (Phase 5) |
| Android architecture / data-layer guidance | Layering (data ← domain ← presentation) | `data/` Room layer behind existing `AppData` snapshot; AppState API unchanged | Appraised |

## Implementation-pattern repositories (study, do not copy blindly)

| Repository | Study for | Caution |
| --- | --- | --- |
| GymTrack (github.com/Znypr/GymTrack) | Room workout-history model, migrations, unilateral/superset handling (Phases 1, 6) | Inspect licence & maintenance state before any reuse |
| GetFitPro (github.com/warpirate/GetFitPro) | Offline Compose/Room patterns, PRs, unit conversion (Phases 1, 6, 7) | Check repo + asset licences and dependency compatibility first |
| Timber (github.com/BoydyP/Timber) | Offline templates/programmes, progression & volume charts (Phases 3, 6) | Pattern reference only |
| wger (github.com/wger-project/wger) | Taxonomy/data-structure ideas (Phases 4, 7) | AGPL-3.0-or-later (app code): do not incorporate code without licence review |
| OpenWorkout Mobile (github.com/open-workout/openworkout-mobile) | Programme-editing/progression UX ideas | Different stack; not an architecture model for YAL |

A public repository — or its exercise/food data — is not automatically free
to copy. Licence, maintenance status, and Android/Kotlin compatibility must
be checked before reuse, per the master roadmap.

## Product references (behaviour benchmarks, not algorithms to copy)

- Fitbod Help Center (exercise selection, sets/reps/load logic, recovery
  estimates): benchmark for feedback-loop behaviour in Phases 2–3/5; its
  proprietary algorithms are not reproduced.
- MacroFactor Help Center (expenditure): conceptual model for Phase 4
  trend-based adjustment.
