# Audit: how YAL compares, and how it learned to adapt

*Method note: the app parts below were audited line-by-line in this
repository (`domain/Planner.kt`, `domain/Science.kt`, `domain/Schedule.kt`,
the session/today/plan/progress screens). The competitor and study material
comes from the sources listed at the end, checked in December 2026.*

## What YAL already did well (keep)

YAL's core programming was already more evidence-based than most of the
commercial field:

- **Real periodisation structure** — split follows chosen days, hard work
  first, volume landmarks per muscle, RIR targets by goal and role, rest by
  age, repeating build/deload blocks. Hevy and Strong, for all their polish,
  are *loggers*: they show last time's numbers and leave every programming
  decision to you. Boostcamp is a program library with program-specific
  auto-progression. YAL generating the plan *and* progressing it puts it
  closer to RP Hypertrophy / Alpha Progression than to Hevy/Strong.
- **Double progression with an RIR gate + in-session autoregulation**
  (step down after a ground-out set) — this is APRE/RIR autoregulation
  reduced to rules a beginner can follow. The 2025–26 network
  meta-analyses rank APRE and RPE/RIR-based training above fixed
  percentage/linear schemes for maximal strength. YAL was already on the
  right side of that evidence.
- **Calibration instead of a guessed 1RM**, **trend-weight + adaptive TDEE**
  instead of a printed calorie number, **ACWR-style load bands** presented
  honestly as a trend — few free apps do any of this, and none do it
  offline, in Persian, with no account and a 3D body per movement.
- **Chosen weekdays + start times** for habit formation, equipment and
  limitation filtering, and a Method page that shows its working. That
  transparency is a genuine differentiator; RP charges ~$35/mo for a
  comparable evidence claim.

## Where YAL fell behind the best apps

| Capability | RP Hypertrophy | Boostcamp | Fitbod | Hevy / Strong | wger / openGym (open source) | YAL before this change |
|---|---|---|---|---|---|---|
| Next session after a missed day | Continues mesocycle sequence | Continues program sequence | Regenerates from history/recovery | User's problem | wger: routine advances on logs; openGym: rotation mode | **Focus silently dropped that week** — weekday↔session were hard-bound |
| Skip a whole day deliberately | Adjusts mesocycle | Skip/resume | Adapts around edits | Skip freely | Rotate past it | **Impossible** — no concept of a skipped session |
| Skip one exercise / some sets | Feedback-driven volume cuts | Per-workout edits | Rebuilds around missing kit | Just don't log it | Just don't log it | **Impossible cleanly** — only "finish workout" saved stubs as complete |
| Undo a mistyped set | — | Edit sets | Edit sets | Edit/delete sets | Edit/delete sets | **Impossible** — entries were append-only, and Back restarted set numbering (duplicating sets) |
| Swap a busy exercise mid-workout | Technique-video alternatives | Program editor | Equipment-aware generation | Manual swap | gymledger/others: in-workout swap | **Impossible** — regenerate-plan was the nuclear option |
| Load after 2–8 weeks away | Mesocycle logic | Program logic | History-based estimates | Last-used numbers | Last-used numbers | **Same/+plate as if never away** |
| Deload timing | End of mesocycle (training done) | Program-based | n/a | Manual | Week-based rules | **Calendar week** — a holiday could trigger a deload after 3 real weeks |
| Progression after a partial session | Feedback-adjusted | Program rules | Conservative | Manual | wger: gated rules, no back-filling | **One good set could earn a plate increase** |
| Readiness feedback (sleep/soreness/time) | Core feature (pump/soreness/workload) | Effort logging | Recovery modelling | No | Partial | None (note field only) |
| Per-muscle *actual* volume vs landmarks | Yes | Heatmap (Pro) | Yes | Hevy: distribution | openGym: recovery map | Planned volume only; actuals only as total sets/week |
| Plate calculator / warm-up sets / PRs | Planned | Plate calc | Max-effort days | Strong/Hevy: plate calc, PRs | openGym: plate math, PR flags | None |

## What the evidence says about missed training (the design basis)

- **One missed session is physiologically negligible.** Strength and size
  are essentially preserved for roughly the first four weeks without
  training (Bosquet et al. 2013 meta-analysis of 103 cessation studies;
  Mujika & Padilla's reviews). Losses accelerate after ~28 days and are
  about twice as large in adults over 65. Regaining typically takes about
  half as long as the break itself.
- **Don't cram, don't double up.** The standard coaching answer for a miss
  is either shift the week forward (best at 1–3 days/week, where each
  focus is exposed rarely) or carry on with the next scheduled session
  (best at 4+ days/week). Explicitly *not* recommended: stacking the
  missed session onto tomorrow, or restarting the program.
- **Most adherence research is about the comeback, not the miss** —
  rewarding/planning the *next* session after a miss is what measurably
  raises return rates (Milkman et al. 2021 megastudy of 61,293 gym
  members); missing one opportunity does not break habit formation
  (Lally et al. 2010). An app should make returning easy and never present
  a debt of missed workouts.
- **Gated progression** (wger's model): an increment only applies when the
  qualifying performance actually happened, one step at a time, with no
  back-filling increments for skipped weeks. YAL now follows this.
- **Substitution beats skipping when kit is busy**: MacroFactor, Gymkee
  and Fitbod all treat "station taken" as a same-pattern swap with the
  substitute's own history, keeping the session's stimulus intact.

## Fixed in this change (the adaptive engine)

1. **Rotation pointer** (`Schedule.nextDueDayIndex` family). Chosen weekdays
   now say *when* training is intended; the sequence says *what* is next.
   A missed day rolls its focus forward to the next opportunity (offered as
   a catch-up even on a rest day when overdue) instead of deleting it from
   the week. Training on a rest day advances the pointer, so tomorrow
   offers the *following* session rather than a repeat.
2. **Explicit day skip** ("Skip this session" on Today, `AppData.skippedSessions`).
   Resolves the occurrence, advances the rotation, focus returns next
   cycle, no debt. Undo available the same day. Skips are excused in
   adherence maths.
3. **Per-exercise skip and early finish** in the session screen, recorded on
   the log (`skippedExerciseIds`, `partial`) — marked amber in history.
   Saving with zero sets now records a *skip*, not a fake completed workout.
4. **Undo last set** with reps/weight/RIR restored. Back-navigation now
   resumes after already-logged sets instead of duplicating them.
5. **Swap exercise, today only** (`Science.swapCandidates`): same pattern
   (or planned fallback), main muscle match, kit you have, limitations
   respected, different-equipment and previously-trained substitutes rank
   first. The fixed plan is untouched; the substitute's own history drives
   its suggested load.
6. **Gated progression** (`Science.nextWeight(..., prescribedSets)`): a
   plate increase needs at least two sets — all-but-one for longer
   prescriptions — so a one-set partial session holds the load.
7. **Training-week deloads** (`Schedule.effectiveWeekNumber`): blocks count
   finished sessions, not calendar weeks; skips don't count either.
8. **Layoff-aware return loads** (`Science.layoffFactor`): same load back
   within 3 weeks; −8% at 3–5 weeks, −15% at 5–10, −25% beyond, extra −5%
   over 65 — applied once to the return suggestion only, never compounded,
   never back-filled. The first logged sets then rebuild the load via
   double progression.
9. Overdue/rolled-forward and layoff explanations on Today, "Next session"
   tag on the Plan screen, skipped days marked amber in the week strip.

## Still missing — the roadmap, in priority order

These were deliberately **not** in this change; they are the honest gap to
RP/Fitbod-class adaptivity:

1. **Readiness check-in** (60 seconds before the first set: sleep, soreness,
   minutes actually available, anything hurting). RP's whole advantage is
   post-session pump/soreness/workload feedback reshaping next week; YAL
   has RIR per set but no session-level feedback loop. A "short on time
   today" mode that drops accessories/secondary work (the Planner already
   knows the drop order) is the cheapest big win.
2. **Permanent exercise preferences**: "always swap this for X" and "never
   program this again" learned from skips — `skippedExerciseIds` is now
   recorded, so the Planner can learn from it instead of reshuffling
   everything via Regenerate (which, with unchanged profile inputs, mostly
   rebuilds the identical plan anyway).
3. **Actual per-muscle volume vs landmarks** in Progress (last-7-days sets
   per muscle from logs, fractional counting like the Planner), and
   cardio minutes actually logged — today cardio items can't be logged
   with real durations, so the cardio plan's adherence is invisible.
4. **Edit/delete past sets** in history (`removeWorkout` exists in
   `AppState` but has no UI), PR flags per exercise (heaviest / best e1RM /
   best set), and per-exercise progression charts beyond the top-5 e1RM list.
5. **Experience self-updates**: after ~26 logged weeks the "beginner"
   volume/deload rhythm should at least be *suggested* to change; today
   experience is whatever onboarding said, forever.
6. **Streak freezes / excused weeks**: explicit skip weeks currently still
   break the streak (`Schedule.streak` counts calendar weeks with a
   workout). openGym's freeze mechanic is the model.
7. **Reminders at the chosen start times** — times are currently
   display-only ("the app sends no alarms", METHOD §11). A local
   notification at the planned time, with "start / skip / move" actions.
8. **Plate calculator and warm-up-set logging** (Strong/openGym staples),
   supersets for short days, and a rest timer that survives backgrounding
   with a notification.

## Sources

- Bosquet L, et al. Effect of resistance training cessation on muscular
  performance. *Scand J Med Sci Sports* meta-analysis (103 studies), 2013.
- Mujika I, Padilla S. Detraining: loss of training-induced physiological
  adaptations. *Sports Med* reviews, 2000–2010.
- Milkman KL, et al. A megastudy of interpretations (54 interventions,
  61,293 gym members). *Nature* 2021.
- Lally P, et al. How are habits formed. *Eur J Soc Psychol* 2010.
- Mann JB, et al. APRE vs linear periodization. *J Strength Cond Res* 2010;
  and the 2025 network meta-analysis of APRE/RPE/VBT vs percentage-based
  training (*J Exerc Sci Fit* 2025).
- Stronger By Science, "A Guide to Detraining" (synthesis of Bosquet,
  Bickel, Staron, Ogasawara et al.).
- Competitor/open-source references: RP Hypertrophy, Boostcamp, Fitbod,
  Hevy Trainer, Strong, Alpha Progression, MacroFactor help centre
  (smart substitutions); GitHub: wger-project/wger (routine advance,
  "needs logs to advance", gated progression rules, no back-fill),
  psngamer123/openGym (rotation vs fixed-week mode, streak freezes,
  progression-rule variants), kumodd/gymledger (in-workout swap),
  arkajyotiadhikary/gym-log issue #15 (Smart Swap design).

## Missed training: what the app does now (turn 4)

Engine: `domain/Adaptation.kt`. Pure functions over the program, logs and skips, covered by `AdaptationTest`.

| Situation | Behaviour |
|---|---|
| One or two planned sessions missed | Rotation rolls the focus forward. Nothing changes. |
| A full planned week (or more) missed | Today shows "You're behind the plan". "Continue from today" excuses the missed sessions as skips, so no debt is carried and nothing is back-filled. |
| Chronically low adherence (under half of the last 3 weeks, 3+ planned days) | Today offers a lower training-day count based on the weekdays actually trained. History is kept. |
| First week back after a 14+ day gap | Sets are halved for that week (comeback), in line with the deload guidance (cut volume roughly 40–60%, keep loads). Loads still come from the layoff factor, so the two reductions do not stack. The window runs from the return session for 6 days. |

Still open: the streak is counted in calendar weeks, `layoffFactor` does not reach the Planner, and short-session mode is not wired into the Planner.
