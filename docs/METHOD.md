# How the plan is built, and what it will not promise

Every number in this app is produced by `domain/Science.kt` and assembled by
`domain/Planner.kt`. This document explains where those numbers come from, why
the choices were made, and where the evidence runs out.

Three rules hold everywhere:

1. **Prefer the boring, well-replicated finding.** Weekly sets, proximity to
   failure, protein, adherence and sleep explain most of the result. The plan is
   built on those and stops there.
2. **Leave room to be corrected.** Any estimate that depends on the individual —
   starting loads, calorie needs, twelve-week gains — is presented as a range or
   a starting point, never as a target the app claims to know.
3. **Say when something is a judgement.** Where a decision is coaching practice
   rather than a measured effect (session order, warm-up length), this page calls
   it that.

---

## 1. Energy

**Resting rate.** Mifflin-St Jeor (1990):

```
men:   10 × kg + 6.25 × cm − 5 × age + 5
women: 10 × kg + 6.25 × cm − 5 × age − 161
```

It is the most accurate of the simple equations for the general population and it
is wrong in predictable ways: it overestimates for very heavy bodies and
underestimates for very lean, muscular ones. This is why totals are rounded to 25
kcal and framed as a two-week starting point, not a prescription.

**Daily use.** Resting rate × an activity factor set by chosen training days:

| Sessions per week | Factor |
|---|---|
| 0–2 | 1.35 |
| 3 | 1.45 |
| 4 | 1.55 |
| 5 | 1.65 |
| 6+ | 1.75 |

Minus 0.05 from age 60 and another 0.05 from 70. The factors assume the training
you selected plus an ordinary day — not a job on your feet for ten hours. People
who move a lot for work eat more than the app says; the two-week adjustment
advice in the app exists for exactly that.

**Deficit.** 20 % of daily use, capped at 600 kcal, then adjusted ±100 kcal for
self-described softer or leaner body types. A floor of 1.1 × resting rate applies
so the plan cannot produce a crash diet. Expected rate is about 0.5 % of body
weight per week, which is the range where most of the loss is fat rather than
muscle when protein and training are in place.

**Surplus.** Modest on purpose: 300 kcal for lean, 200 kcal typical, 150 kcal for
someone who describes themselves as softer (where a large surplus mostly adds fat).
Strength goals get a small 100 kcal surplus; health and endurance goals aim at
maintenance.

**What the app shows.** The plan page shows the *direction* — a small deficit,
maintenance, or a small surplus — and a protein range, not a calorie figure. The
calorie and macro numbers are still computed and documented here, but a number
that rests on an equation is not presented in the app as if it were a measurement.
Two weeks of body weight is the measurement.

**Protein.** 1.5–2.1 g/kg depending on goal, plus 0.1 g/kg from age 45 and
0.2 g/kg from 60, because protein needs rise slightly with age and in a deficit.
The 1.6 g/kg plateau in the meta-analytic data is the anchor; the ranges above it
are margins, not extra benefit.

**Fat.** 0.85 g/kg, minimum 40 g. **Carbohydrate.** The remainder, minimum 50 g.

**High body-fat correction.** When BMI is above 30, protein and fat are calculated
on a reference weight — the weight at BMI 27 plus 25 % of the excess — instead of
total body weight. Otherwise a 140 kg person is told to eat 250 g of protein for
no added benefit.

---

## 2. Training

**Split by available days.**

| Days | Split |
|---|---|
| 1–2 | full body |
| 3 | full body, three different sessions |
| 4 | upper / lower |
| 5 | upper / lower / push / pull / legs |
| 6 | push / pull / legs twice |

Training each muscle twice a week is the default because frequency at equal
weekly volume has little effect on hypertrophy but makes each session shorter and
more repeatable — which is what makes a plan survive a busy week.

**Session structure.**

```
warm-up (2 movements, ~5 min, rotating)
main lift        — the heaviest, most technical movement of the day
secondary lift   — same pattern family, moderate load
accessory        — 1–2 isolation or single-leg movements
core             — anti-extension / anti-rotation
conditioning     — optional, goal dependent
cool-down (2 movements, rotating)
```

Warm-up and cool-down rotate by day of the week so the same two movements are not
repeated every session. If the chosen minutes cannot fit the template, accessory
items are dropped from the end first, then secondary, then the least important
main lift — the first exercise is never cut. On deload weeks, sets are halved
(rounded up to at least one) and the top set is not taken close to failure.

**Sets, reps and rest by goal.**

| Goal | Main | Secondary | Accessory | Rest (main) |
|---|---|---|---|---|
| Muscle | 3–4 × 6–10 | 3 × 8–12 | 3 × 10–15 | 150 s |
| Strength | 4–5 × 3–5 | 3 × 5–8 | 3 × 8–12 | 180 s |
| Fat loss | 3 × 6–10 | 3 × 10–15 | 3 × 12–15 | 120 s |
| Health | 3 × 8–12 | 2 × 10–15 | 2 × 12–15 | 120 s |
| Endurance | 3 × 10–15 | 3 × 12–20 | 2 × 15–20 | 90 s |

Rest gets +10 s from age 40 and +15 s from 50: recovery between sets slows with
age and the sessions get worse, not better, when rest is cut to save time.

**Proximity to failure.** Expressed as reps in reserve (RIR): 2 for main lifts on
a muscle goal, 1 for accessories, 2–3 for health and endurance. Sets are not
programmed to failure — the evidence shows similar hypertrophy a rep or two short
of it, with less fatigue and better technique, and the app would rather you came
back on Thursday.

**Weekly volume.** Sets per muscle per week, split into direct and indirect sets.
The strongest muscle of a movement receives the full set as direct volume; every
other involved muscle receives an indirect contribution capped at half a set per
set, scaled by its share relative to the strongest muscle (so a 0.85 synergist
counts 0.425 sets). The same accounting is used for the planned volume in the plan
and for logged volume averaged over a rolling four-week window in Progress:

| Experience | Minimum | Target | Upper useful |
|---|---|---|---|
| Beginner | 4 | 8–12 | 16 |
| Intermediate | 6 | 12–18 | 22 |
| Advanced | 8 | 14–20 | 26 |

These are volume *landmarks* from the dose-response literature and current
coaching practice. The upper figure is where extra sets stop buying much, not a
safety limit.

**Progression.** Double progression: stay in the rep range, add a rep when you can
keep the target RIR, add load when the top of the range is reached on all sets
(with at least two sets, or all but one of a long prescription, actually logged).
The session screen looks at the last three sessions for the exercise: three
sessions stuck at the same load, with no rep progress and sets ground out,
step the suggestion down one increment instead of holding a stalled load
forever. It is deliberately unexciting: linear progress stops working after a
few months and the app does not pretend otherwise.

Prescriptions also react to the exercise and to recent history: advanced
trainees on a muscle goal get one extra main-lift set, unilateral work rests
longer for switching sides, and an exercise whose last logged session averaged
under 1 RIR drops a set and leaves an extra rep in reserve. Selection favours
patterns that fit the goal and muscles still under-covered in the plan built
so far, and it learns from behaviour: an exercise skipped in three or more
sessions over the last 90 days is strongly deprioritised (but never banned
outright, in case it is the only option for its pattern). On top of that,
permanent preferences can be set from any exercise page: "never program
again" removes the exercise from the planner's pool, and "always substitute"
programs a chosen replacement whenever the original would have been picked
(only when the replacement fits the slot's pattern, kit and limitations).
Both are reversible from the profile screen and never touch logged history.
The Today screen also surfaces a plateau note when an exercise has stalled
at the same load for three sessions with no rep progress — the same window
the progression rule uses to step the suggestion down.

Experience also updates from the log rather than staying at the onboarding
answer forever: after 26 distinct logged training weeks a beginner is
*suggested* the intermediate level (52 weeks for intermediate → advanced),
only while still training (a session within the last 21 days). The change is
always the person's tap; the plan rebuilds with the same start date and
history.

**Deloads.** Blocks run 6 weeks for beginners, 5 for intermediate and 4 for
advanced, repeating indefinitely. A deload (half the sets, same movements, no
testing) is due at the block boundary unless logged history is clean enough
to extend the block; declining performance, ground-out sets, partial sessions
or frequent skips can also bring a deload on early.

---

## 3. Cardio

| Goal | Sessions | Minutes |
|---|---|---|
| Fat loss | 3 | 35 |
| Health | 3 | 30 |
| Endurance | 4 | 40 |
| Muscle | 2 | 25 |
| Strength | 1 | 20 |

Cardio is placed away from the hardest lower-body session where the schedule
allows it, and low-impact options are ordered first for people over 55 or with
knee pain. The WHO guideline of 150–300 minutes of moderate activity per week is
the floor the health goal aims at, not a target the app enforces.

---

## 4. What twelve weeks looks like

Population ranges, not promises. The low end is what happens when life interferes;
the high end needs good sleep, enough food and near-perfect attendance.

| Goal | Muscle | Strength | Weight |
|---|---|---|---|
| Muscle | ×0.6–1.3 of the experience rate | +15–30 % (beginner), +6–12 % (trained) | up |
| Fat loss | — | +10–20 % (beginner), +4–10 % (trained) | −2.5 % to −5.5 % |
| Strength | 0.6–1.8 kg | +18–32 % (beginner), +4–9 % (advanced) | — |
| Health | — | +15–30 % (beginner) | — |

Experience rates before adjustment: 1.0 kg of muscle per month for a beginner,
0.5 for intermediate, 0.25 for advanced; ×0.65 for women, ×0.6 over 55, ×0.9 for
a softer starting point. Strength percentages shrink with training age and by
about 30 % over 55.

Anyone who promises more than this — or who prints a single number instead of a
range — is selling something.

---

## 5. Starting loads and calibration

First-session weights are estimates from body weight, movement pattern, training
age, sex and age:

```
ratio  = pattern base × training-age factor × limb factor
load   = ratio × body weight   (adjusted for machine/cable, age, sex)
```

Bodyweight-only movements start at body weight with no added load. The app shows
the estimate *and* a range, labels it an estimate, and switches to your own logged
weights from the second session onward.

For anyone who would rather not guess, the exercise page and the first set of a
movement offer a **calibration**: two or three easy sets, well short of failure,
starting at about 45 % of the estimate. After each set you say whether it felt
light, right or heavy; light climbs by 20 %, heavy drops to 85 %, and the first
"right" becomes the working weight. It takes a few minutes, it is stored per
exercise, and from then on the suggestion comes from that number instead of a
formula. Logged sets always outrank it.

---

## 6. Exercise selection

* Only movements whose 3D clip ships with the app can be programmed.
* Movements you are not equipped for are excluded by equipment set, not by wish.
* Movements whose recorded `safety` list intersects your reported painful joints
  are excluded; the remaining library still covers every movement pattern.
* A main lift is compound and free-weight where one exists for the pattern;
  machines and cables fill in for accessories and for beginners who need the
  stability.
* Each movement carries cues, the mistakes that matter for it, and what to
  progress to next.
* The library is the full 680-movement upstream set. Ninety-seven movements were
  written by hand; the remaining 583 get their Persian name from a glossary
  (`tools/glossary_fa.py`) composed by `tools/derive.py`, and their cues from the
  pattern they belong to. Names are never machine-translated — a word the
  glossary does not know fails the build instead of being guessed.
* Honest limit of that: cues are pattern-level for 583 of the 680 movements, so
  two squats can show the same two sentences. The pattern, muscles, equipment,
  safety flags and progression links are per movement.

---

## 7. The 3D layer

The player renders a rigged skeleton with skinned equipment, driven by keyframed
poses. It is a teaching tool: joint angles are close to the reference footage but
not measured, muscle highlighting is an approximation of a share, and it cannot
see you. It is not a form check.

---

## 8. Where this stops

* Not medical advice, and not a diagnosis. Joint pain, chest pain, dizziness,
  pregnancy, recent surgery, or a BMI well into the highest range are reasons to
  talk to a clinician before starting — the app says this on the way in.
* No injury prediction. The app removes movements flagged for the joints you
  reported and nothing more.
* No claim about fat loss beyond the energy balance above; adherence explains more
  of the outcome than any macro split.
* The calorie estimate is an estimate. Two weeks of weight data beats it every
  time, and the app tells you to adjust there rather than defend the number.

---

## 9. Progression, trend weight and food (added in v1.1 work)

**Double progression with an RIR gate.** Each exercise holds its load until
every set of the last session reaches the top of its rep range; only then does
one plate step (2.5 kg barbell/EZ, 2 kg dumbbell) get added. If the average
reported RIR is below `target − 1`, the sets were ground out and the load is
held instead. If average reps fall below the bottom of the range, the load
steps down once. Deload weeks use 80% of the result and roughly half the sets
(`Science.setsForWeek`, `Science.nextWeight`). The Epley formula
`weight × (1 + reps/30)` gives an estimated 1RM per set; the best estimate per
exercise is shown in Progress.

**Trend weight.** Daily scale noise is mostly water and gut contents, so the
app interpolates missing days and smooths the series with an exponentially
weighted moving average (α = 0.10). Two decisions use the trend, never a
single morning: the Plan screen's calorie direction adjusts by ±100–150 kcal
only after at least 15 days of trend (and never below 1.1 × BMR on fat loss).
With consistent food logging, `Science.adaptiveTdee` instead estimates real
expenditure from logged intake plus trend change via energy balance
(≈7700 kcal per kg), blended with the Mifflin-St Jeor prior. It is used only
when the data supports it — at least 10 of the last 14 trend days logged and
a weigh-in within the last week (stale or sparse data keeps the prior) —
its influence is bounded to ±10% of the prior, and the ±100–150 kcal step is
not stacked on top, because the trend is already inside the measurement.

**Food logging.** Manual entries (name, kcal, protein) are stored as
snapshots per day. They feed the daily calorie totals above. The optional
barcode scan and text search look foods up in Open Food Facts; scanning is
decoded on-device and only the resulting number is sent.

**Practical guidance, not meal plans.** The Plan screen spreads the daily
protein target over about three meals (rounded to the nearest 5 g — a coarse
anchor, not a prescription) and states the total calorie shift when the
target has been refined, in plain kcal/day versus the starting estimate.
Progress summarises the last 14 days of logged food against the same
refined targets: averages per *logged* day (unlogged days are unknown, never
zero), days reaching the protein target, and days within ±10% of the calorie
target. No micronutrient, hydration or supplement guidance is offered: those
needs vary too much for honest generic numbers, and the app is not a
dietitian.

**Readiness check-in.** Before a session the person can record, in seconds,
last night's sleep, muscle soreness (1–5), the minutes actually available
today, and whether a joint hurts. The response is deterministic and small:
sleep under ~6 h or soreness ≥ 4 eases today's target effort by +1 RIR each
(capped at +2 — sets finished with more in reserve; planned loads unchanged,
progression still belongs to logged performance), and less available time
than the planned session drops trailing core, then accessory, then
secondary work — the Planner's own drop order — keeping main lifts, warm-up,
cool-down and cardio. A hurting joint only advises pain-free variants; the
app never diagnoses or clears anyone to train.

**Cardio logging.** The session's cardio block records the minutes actually
done (stepper, starting from the planned minutes) instead of waving past;
walks and rides can be added by hand on Today, and Progress compares the
last 7 days of logged minutes with the plan's weekly target. Health Connect
reads (only with the separate read grant, only on tap) import last night's
sleep into the check-in and other apps' exercise sessions per day — YAL's
own written sessions are excluded by package name, and days already logged
by hand are never imported twice. Nothing is read in the background and
nothing leaves the phone.

**History editing and records.** Progress history now opens the logged
session: a mistyped set can be corrected (reps, weight, effort) or deleted,
sets renumber per exercise after a deletion, a workout left with no sets is
removed, and a whole session can be deleted behind a two-tap confirm.
Corrections feed the same maths as fresh logs — progression, volume and the
planner all read the corrected history. The exercise page charts logged
progression (best e1RM per session, or total reps for bodyweight work) with
the heaviest set and best e1RM on record, and Progress flags an exercise
whose latest session set a new e1RM record.

**Reminders.** An opt-in notification fires around the chosen start time
on training days. Alarms are deliberately inexact (`setAndAllowWhileIdle`):
no exact-alarm permission is requested, so battery saver may delay a
reminder slightly. They rebuild after schedule/profile edits and on reboot,
and nothing is sent anywhere — notifications never leave the phone.

## 10. Training load and in-session autoregulation

**Acute:chronic workload ratio (ACWR).** The Progress tab compares the last
7 days of logged working sets (acute) with the mean weekly sets over the last
28 days (chronic). Ratios of 0.8-1.3 are the commonly cited "sweet spot"
(Gabbett 2016); above ~1.5, the same literature associates sudden spikes with
higher injury risk in team-sport cohorts. Two honest limits: the evidence is
group-level and contested (Impellizzeri et al. 2020 argue the ratio itself
adds statistical noise, and later running studies do not replicate a simple
danger threshold), and this app's "load" is set count, not the session-RPE
or GPS loads most studies used. So the card is presented as a load-balance
trend to eyeball, never as an injury prediction. It needs at least two weeks
of logged history before it says anything.

**In-session step-down.** If a set is logged at RIR 0 (to failure) and below
the bottom of its rep range, the suggested load for the next set drops one
plate step immediately, instead of waiting for next session's progression
rules. This is the autoregulated-progression idea (adjust from performance
on the day, as in APRE-style models) reduced to one conservative rule the
person can always override with the weight stepper.

## 11. Your week, your hours, an open-ended plan

**Chosen weekdays.** The plan trains on the weekdays the person picks
(Saturday-first offsets 0-6), not on a fixed pattern. The split follows the
count of chosen days — 1 day full body, 2-3 days full body rotations, 4 days
upper/lower, 5 days upper/lower plus push/pull/legs, 6 days push/pull/legs
twice, 7 days push/pull/legs twice plus one full-body day — and sessions are
assigned to the chosen days in week order, so focus always rotates between
consecutive sessions. Profiles saved before this choice existed keep their
old spaced pattern derived from the day count, unchanged.

**Chosen start times.** Each training day carries its own planned start
time (default 17:00). The evidence here is mostly about behaviour, not
physiology: performance tends to peak in the late afternoon, but the hour
a person can keep every week beats the theoretically perfect hour they
cannot. A fixed time is also the strongest scheduling cue for habit
formation, which is why the editor sets one per day rather than asking
for a different time every week. Times are display-and-planning data;
the app sends no alarms.

**No last week.** The program is open-ended (`weeks = 0`). Week numbers
count upward without cycling (week 13, 40, 100), and deloads are periodic:
the final week of every block is lighter — blocks of 6 weeks for beginners,
5 for intermediates, 4 for advanced lifters. This is plain block
periodization: build, ease off, build again, indefinitely. Progression
between blocks comes from the logged sessions (double progression and
calibration, section 9), not from a fixed twelve-week script, so nothing
needs to be "finished" or regenerated for the plan to continue. The
outlook card in section 4 is deliberately framed as *the first twelve
weeks*; after that the same block rhythm carries on.

**Recovery guardrails.** Two soft rules are shown in the editor, never
enforced: seven chosen days means no full rest day, and back-to-back
full-body days (with 2-3 training days) squeeze recovery. The person can
ignore both; the splits already alternate focus so consecutive days never
hammer the same muscles twice in the common configurations.

## 12. Missed days, skipped sets, and coming back (the rotation)

**Sessions rotate; weekdays intend.** Chosen weekdays say when training is
meant to happen, but the *next* session is always the next one in the
sequence (`Schedule.nextDueDay`): every finished or deliberately skipped
session advances the pointer by one, in day order. This is the model wger
("needs logs to advance") and openGym's rotation mode converge on, and it
matches the missed-workout literature: a single missed session is
physiologically negligible — strength is largely preserved for roughly
four weeks (Bosquet et al. 2013) — so the app never stacks a debt, never
asks for a double session, and never deletes a focus from the week.

- **Missed silently** (later-than-planned, no record): the focus rolls
  forward and is offered at the next training opportunity — on a rest day
  too, once its expected date has passed (overdue catch-up). This is the
  shift-the-week-forward remedy, best at 1–3 days/week.
- **Skipped deliberately** ("Skip this session" on Today): the occurrence
  is resolved (`AppData.skippedSessions`), the rotation moves on, the
  focus returns next cycle, and the skip is excused in adherence. This is
  the carry-on remedy, best at 4+ days/week. One tap each way; a same-day
  skip can be undone.
- **Training off-schedule works too**: finishing any session advances the
  pointer, so tomorrow offers the following focus instead of a repeat.

**Inside a session, today can be adapted without rewriting the plan.**
Skipping an exercise (station busy, joint complaining) or stopping it
early records what was skipped (`WorkoutLog.skippedExerciseIds`,
`partial`) and moves on; logged sets stand. A mistyped set can be undone
with its numbers restored. An exercise can be substituted for today only
(`Science.swapCandidates`): same pattern or its planned fallback, main
muscle match, equipment actually available, limitations respected —
different-kit and previously-trained substitutes rank first, because a
busy station is the usual reason. Saving a session with no sets at all
records a skip, not a completed workout. Partial sessions earn no
progression credit they didn't prove: `Science.nextWeight` now requires
at least two sets (all but one of a long prescription) before adding a
plate — gated progression with no back-filling, as in wger's rules.

**Weeks count training, not calendar.** The block/deload rhythm uses
training weeks completed (`Schedule.effectiveWeekNumber`: finished
sessions ÷ sessions-per-week). A holiday no longer burns the build phase
or triggers a deload after three real weeks; skipped sessions don't count
toward it either.

**Coming back after a layoff.** Suggested loads for the return session are
scaled by `Science.layoffFactor`: unchanged up to 21 days away, then
0.92 (22–35 d), 0.85 (36–70 d), 0.75 (71 d+), with a further −0.05 over 65,
where detraining losses are roughly twice as fast (Bosquet et al. 2013).
These are deliberately mild coaching judgements for the return session —
the regain literature suggests strength returns in about half the layoff
time — and the factor applies once, to that session's suggestion only.
From the next session, the sets actually logged (double progression) set
the pace back up; missed increments are never back-filled.

Details and the remaining roadmap (readiness check-in, learned exercise
preferences, actual per-muscle volume) are in
[docs/ADAPTIVE.md](ADAPTIVE.md).

## 13. The exercise library (added in Phase 7)

The library lives in the fifth tab. It is a browser over the same 680
exercises the planner draws from — no second catalogue to drift out of
sync. Search matches the Persian *and* English name; filters narrow by
kind (strength, mobility, conditioning, cardio), by any contributing
muscle (not only the primary one), by your own bookmarks, and by whether
your equipment (bodyweight / home / gym) can actually do the movement —
the same equipment rule the planner uses, so what you see here is what
you could be programmed. Tapping a row opens the same animated detail
page used in a workout, with its cues, mistakes, progression chart and
records.

Two small data-integrity rules came with the audit. `primaryMuscle` is
the strongest-worked muscle by share, never merely the first one listed,
because the planner's volume accounting and weak-point top-up key off
it; three exercises shipped with their muscle lists out of order and
would have mislabelled themselves. And Persian names are unique in the
catalogue (two duplicated names were disambiguated), so search results
are never ambiguous in the person's own language.

Bookmarks are just exercise ids stored with your backup; they change
nothing in programming. The detail page's "similar exercises" list is
the same movement pattern, favorites first, then your level — a way to
find a cousin of what you are looking at, not a recommendation engine.

## 14. Smart-coach insights (added in Phase 8)

The deterministic coach notes (section on deload/volume/plateau) watch
single training signals. The smart-coach layer is one opt-in synthesis
pass over the domains side by side — recovery check-ins, trend weight
against the goal, protein-logging consistency, logged cardio against the
planned minutes, two-week training rhythm, and a just-set record — in a
fixed priority order, at most three at a time.

It is deliberately not an oracle. Every insight is a count or a trend
computed from the person's own logs, with the numbers shown in the
sentence ("protein on 2 of 9 logged days"), and every rule stays silent
until there is enough data to say anything honestly — four check-ins for
recovery, five logged food days for protein, four weeks of history for
cardio. It runs entirely on-device, it is off until the person turns it
on in the Me tab, and — the important boundary — it never feeds back:
the planner, loads and calorie targets do not read these insights. They
explain what the logs already contain; the deterministic engine alone
decides what gets programmed.

## Sources

1. Schoenfeld BJ, Ogborn D, Krieger JW. Dose-response relationship between weekly
   resistance training volume and increases in muscle mass. *J Sports Sci.*
   2017;35(11):1073-1082.
2. Schoenfeld BJ, Grgic J, Ogborn D, Krieger JW. Strength and hypertrophy
   adaptations between low- vs. high-load resistance training: a systematic review
   and meta-analysis. *J Strength Cond Res.* 2017;31(12):3508-3523.
3. Refalo MC, Helms ER, Trexler ET, Hamilton DL, Fyfe JJ. Influence of resistance
   training proximity-to-failure on skeletal muscle hypertrophy. *Sports Med.*
   2023;53(3):649-665.
4. Morton RW, Murphy KT, McKellar SR, et al. A systematic review, meta-analysis and
   meta-regression of the effect of protein supplementation on resistance
   training-induced gains in muscle mass and strength. *Br J Sports Med.*
   2018;52(6):376-384.
5. Helms ER, Aragon AA, Fitschen PJ. Evidence-based recommendations for natural
   bodybuilding contest preparation: nutrition and supplementation. *J Int Soc
   Sports Nutr.* 2014;11:20.
6. Aragon AA, Schoenfeld BJ. Magnitude and composition of the energy surplus for
   maximizing muscle hypertrophy. *J Strength Cond Res.* 2020;34(3):885-889.
7. Mifflin MD, St Jeor ST, Hill LA, et al. A new predictive equation for resting
   energy expenditure in healthy individuals. *Am J Clin Nutr.* 1990;51(2):241-247.
8. Bull FC, Al-Ansari SS, Biddle S, et al. World Health Organization 2020
   guidelines on physical activity and sedentary behaviour. *Br J Sports Med.*
   2020;54(24):1451-1462.
9. Ralston GW, Kilgore L, Wyatt FB, Baker JS. Weekly training frequency effects on
   strength gain: a meta-analysis. *Sports Med Open.* 2018;4:36.
10. Schoenfeld BJ, Pope ZK, Benik FM, et al. Longer interset rest periods enhance
    muscle strength and hypertrophy in resistance-trained men. *J Strength Cond
    Res.* 2016;30(7):1805-1812.
11. Israetel M, Hoffmann J, Smith CW. *Scientific Principles of Hypertrophy
    Training.* RP Strength Publishing; 2020.
12. Ratamess NA, Alvar BA, Evetoch TK, et al. Progression models in resistance
    training for healthy adults. *Med Sci Sports Exerc.* 2009;41(3):687-708.
13. Gabbett TJ. The training-injury prevention paradox: should athletes be
    training smarter and harder? *Br J Sports Med.* 2016;50(5):273-280.
14. Impellizzeri FM, et al. Acute:chronic workload ratio: conceptual issues
    and fundamental pitfalls. *Int J Sports Physiol Perform.* 2020.
15. Bosquet L, Montcourt C, Arprimé G, et al. Effect of resistance training
    cessation on muscular performance: a meta-analysis. *Scand J Med Sci
    Sports.* 2013;23(5):e1-e10.
16. Mujika I, Padilla S. Detraining: loss of training-induced physiological
    adaptations and its determinants. *Sports Med.* 2000;30(2):79-87.
17. Mann JB, Thyfault JP, et al. The effect of autoregulatory progressive
    resistance exercise vs. linear periodization. *J Strength Cond Res.*
    2010;24(7):1718-1723.
18. Milkman KL, Gromet D, et al. Megastudy interventions increase exercise
    adherence among gym members. *Nature.* 2021.
