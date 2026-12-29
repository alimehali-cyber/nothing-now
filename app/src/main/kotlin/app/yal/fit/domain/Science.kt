package app.yal.fit.domain

import app.yal.fit.data.CardioEntry
import app.yal.fit.data.CardioPlan
import app.yal.fit.data.Equip
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.data.Experience
import app.yal.fit.data.FoodEntry
import app.yal.fit.data.Goal
import app.yal.fit.data.BodyType
import app.yal.fit.data.Kind
import app.yal.fit.data.Limitation
import app.yal.fit.data.Metric
import app.yal.fit.data.ItemRole
import app.yal.fit.data.NutritionPlan
import app.yal.fit.data.Outlook
import app.yal.fit.data.ProgramItem
import app.yal.fit.data.ReadinessEntry
import app.yal.fit.data.Pattern
import app.yal.fit.data.SetEntry
import app.yal.fit.data.SessionSkip
import app.yal.fit.data.Sex
import app.yal.fit.data.UserProfile
import app.yal.fit.data.WeightEntry
import app.yal.fit.data.WorkoutLog
import app.yal.fit.data.fallbacks
import app.yal.fit.data.fits
import app.yal.fit.data.has
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Every number this app multiplies, divides or prints comes from here, and every
 * constant is written down with the reason it was chosen. See docs/METHOD.md for
 * the sources behind them.
 */
object Science {

    // ---------------------------------------------------------------- energy

    /** Mifflin-St Jeor (1990). The most accurate of the simple equations for most adults. */
    fun bmr(profile: UserProfile): Int {
        val base = 10 * profile.weightKg + 6.25f * profile.heightCm - 5 * profile.age
        return (if (profile.sex == Sex.MALE) base + 5 else base - 161).roundToInt()
    }

    /**
     * Daily energy use. The multipliers are deliberately conservative: they assume
     * the training days you chose and a normal weekday, not a manual labour job.
     */
    fun activityFactor(profile: UserProfile): Float {
        var factor = when (profile.effectiveTrainingDays().size) {
            0, 1, 2 -> 1.35f
            3 -> 1.45f
            4 -> 1.55f
            5 -> 1.65f
            else -> 1.75f
        }
        if (profile.age >= 60) factor -= 0.05f
        if (profile.age >= 70) factor -= 0.05f
        return factor
    }

    fun tdee(profile: UserProfile): Int = (bmr(profile) * activityFactor(profile)).roundToInt()

    /**
     * Protein in grams per kilogram of body weight. 1.6 g/kg is the point where the
     * meta-analytic benefit flattens (Morton 2018); a deficit and age both push the
     * target up a little because protein protects muscle when food is short.
     */
    fun proteinPerKg(profile: UserProfile): Float {
        val base = when (profile.goal) {
            Goal.FAT_LOSS -> 2.1f
            Goal.MUSCLE -> 1.8f
            Goal.STRENGTH -> 1.7f
            Goal.ENDURANCE -> 1.6f
            Goal.HEALTH -> 1.5f
        }
        return when {
            profile.age >= 60 -> base + 0.2f
            profile.age >= 45 -> base + 0.1f
            else -> base
        }
    }

    /** Body weight that is used for protein and fat when BMI is high. */
    private fun referenceWeight(profile: UserProfile): Float {
        val heightM = profile.heightCm / 100f
        val bmi = profile.weightKg / (heightM * heightM)
        if (bmi <= 30f) return profile.weightKg
        val at27 = 27f * heightM * heightM
        return at27 + 0.25f * (profile.weightKg - at27)
    }

    fun nutrition(profile: UserProfile): NutritionPlan {
        val bmr = bmr(profile)
        val tdee = tdee(profile)
        val body = profile.bodyType
        val deficit = when (profile.goal) {
            Goal.FAT_LOSS -> {
                // 20 % is about 0.5 % of body weight per week for most people, with a
                // ceiling so that the first weeks stay comfortable.
                var planned = (tdee * 0.2f).roundToInt().coerceAtMost(600)
                if (body == BodyType.SOFTER) planned += 100
                if (body == BodyType.LEAN) planned -= 100
                planned
            }
            Goal.MUSCLE -> when (body) {
                BodyType.LEAN -> -300
                BodyType.SOFTER -> -150
                else -> -200
            }
            Goal.STRENGTH -> -100
            Goal.HEALTH, Goal.ENDURANCE -> 0
        }
        // Never drop below the resting rate plus a margin; crash diets cost muscle.
        val calories = roundedCalories(tdee - deficit, profile.goal, bmr)

        val reference = referenceWeight(profile)
        val protein = (reference * proteinPerKg(profile)).roundToInt()
        val fat = max(40, (reference * 0.85f).roundToInt())
        val carbs = max(50, ((calories - protein * 4 - fat * 9) / 4f).roundToInt())
        return NutritionPlan(
            bmr = bmr,
            tdee = tdee,
            calories = calories,
            proteinG = protein,
            fatG = fat,
            carbsG = carbs,
            deficit = calories - tdee,
        )
    }

    // ---------------------------------------------------------------- volume

    data class VolumeLandmarks(val minimum: Float, val targetLow: Float, val targetHigh: Float, val maximum: Float)

    /**
     * Weekly sets per muscle group. The ranges follow the dose-response work
     * (Schoenfeld 2017) and the practical volume landmarks in current coaching
     * literature; the upper end is where the returns per extra set become small,
     * not a hard safety limit.
     */
    fun landmarks(experience: Experience): VolumeLandmarks = when (experience) {
        Experience.BEGINNER -> VolumeLandmarks(4f, 8f, 12f, 16f)
        Experience.INTERMEDIATE -> VolumeLandmarks(6f, 12f, 18f, 22f)
        Experience.ADVANCED -> VolumeLandmarks(8f, 14f, 20f, 26f)
    }

    /**
     * Experience self-update suggestion (personalisation): after sustained
     * logged training the onboarding answer goes stale, so suggest the next
     * level — 26 distinct logged training weeks for a beginner to become
     * intermediate, 52 for intermediate to become advanced. Only sessions
     * with logged sets count, weeks are distinct 7-day periods from the
     * first logged session, and the person must still be training (a log
     * within the last 21 days) so a long-finished history never resurfaces
     * as advice. Returns null when no change is suggested; applying it is
     * always the user's tap, never automatic.
     */
    fun suggestedExperience(
        current: Experience,
        workouts: List<WorkoutLog>,
        today: LocalDate = LocalDate.now(),
    ): Experience? {
        val requiredWeeks = when (current) {
            Experience.BEGINNER -> 26
            Experience.INTERMEDIATE -> 52
            Experience.ADVANCED -> return null
        }
        val next = when (current) {
            Experience.BEGINNER -> Experience.INTERMEDIATE
            Experience.INTERMEDIATE -> Experience.ADVANCED
            Experience.ADVANCED -> return null
        }
        val dates = workouts
            .mapNotNull { log -> if (log.sets.isEmpty()) null else Schedule.parse(log.dateIso) }
            .filter { !it.isAfter(today) }
            .sorted()
        if (dates.isEmpty()) return null
        if (dates.last().isBefore(today.minusDays(21))) return null
        val first = dates.first()
        val trainingWeeks = dates
            .map { (ChronoUnit.DAYS.between(first, it) / 7).toInt() }
            .distinct()
            .size
        return if (trainingWeeks >= requiredWeeks) next else null
    }

    /** Where an effective weekly volume sits against [landmarks]. */
    enum class VolumeBand { BELOW_MINIMUM, BUILDING, TARGET, HIGH, ABOVE_MAXIMUM }

    /** One exercise's volume split for one muscle: direct sets and capped indirect sets. */
    data class VolumeContribution(
        val muscle: String,
        val directSets: Float,
        val indirectSets: Float,
    ) {
        val effectiveSets: Float get() = directSets + indirectSets
    }

    /** Weekly-average logged volume for one muscle over a rolling window. */
    data class MuscleVolume(
        val muscle: String,
        val directSetsPerWeek: Float,
        val indirectSetsPerWeek: Float,
        val effectiveSetsPerWeek: Float,
        val band: VolumeBand,
        /** Distinct logged workouts in the window that contributed to this muscle. */
        val sessions: Int,
    )

    /**
     * Splits [sets] sets of [info] into direct and indirect volume.
     *
     * The library's muscle shares are involvement weights relative to the
     * exercise's strongest muscle, not fractions that sum to one. The
     * strongest muscle(s) receive the full set as direct volume. Every other
     * involved muscle receives an indirect contribution capped at half a set
     * per set, scaled by its relative involvement (share / strongest share):
     * a close synergist at 0.85 therefore counts 0.425 sets, a minor one at
     * 0.30 counts 0.15 sets. The half-set cap is the conventional fractional
     * counting compromise — indirect work is real stimulus, but it is not a
     * direct set for that muscle, and uncapped shares would credit a squat
     * as a full direct set for glutes, adductors and hamstrings at once.
     */
    fun volumeContributions(info: ExerciseInfo, sets: Float): List<VolumeContribution> {
        if (sets <= 0f) return emptyList()
        val counted = info.muscles.filter { it.share > 0f }
        val strongest = counted.maxOfOrNull { it.share } ?: return emptyList()
        if (strongest <= 0f) return emptyList()
        return counted.map { muscle ->
            val relative = (muscle.share / strongest).coerceIn(0f, 1f)
            if (relative >= 0.999f) {
                VolumeContribution(muscle.name, directSets = sets, indirectSets = 0f)
            } else {
                VolumeContribution(muscle.name, directSets = 0f, indirectSets = sets * 0.5f * relative)
            }
        }
    }

    /** Classifies an effective weekly volume against the experience landmarks. */
    fun volumeBand(effectiveSetsPerWeek: Float, experience: Experience): VolumeBand {
        val landmarks = landmarks(experience)
        return when {
            effectiveSetsPerWeek < landmarks.minimum -> VolumeBand.BELOW_MINIMUM
            effectiveSetsPerWeek < landmarks.targetLow -> VolumeBand.BUILDING
            effectiveSetsPerWeek <= landmarks.targetHigh -> VolumeBand.TARGET
            effectiveSetsPerWeek <= landmarks.maximum -> VolumeBand.HIGH
            else -> VolumeBand.ABOVE_MAXIMUM
        }
    }

    /**
     * Rolling logged volume per muscle, as a weekly average over the last
     * [windowDays] days (default four weeks). Only strength and conditioning
     * sets with reps logged count; unknown exercises are skipped rather than
     * guessed. The denominator is the covered span: a long training history
     * is averaged over the full window, while a newer history is averaged
     * over the days since its first logged session (at least one week), so a
     * beginner's first fortnight is not diluted by weeks before they started.
     * Muscles under half an effective set per week are omitted as noise.
     */
    fun rollingMuscleVolume(
        workouts: List<WorkoutLog>,
        exerciseInfo: (String) -> ExerciseInfo?,
        experience: Experience,
        today: LocalDate = LocalDate.now(),
        windowDays: Int = 28,
    ): List<MuscleVolume> {
        if (windowDays <= 0) return emptyList()
        val windowStart = today.minusDays(windowDays - 1L)
        val dated = workouts.mapNotNull { log -> Schedule.parse(log.dateIso)?.let { it to log } }
        val earliestOverall = dated.minByOrNull { it.first }?.first

        val direct = HashMap<String, Float>()
        val indirect = HashMap<String, Float>()
        val sessions = HashMap<String, MutableSet<String>>()
        var earliestInWindow: LocalDate? = null

        for ((date, log) in dated) {
            if (date.isBefore(windowStart) || date.isAfter(today)) continue
            if (earliestInWindow == null || date.isBefore(earliestInWindow)) earliestInWindow = date
            val sessionKey = log.id.ifBlank { "$date-${log.dayIndex}" }
            val byExercise = log.sets.filter { it.reps > 0 }.groupBy { it.exerciseId }
            for ((exerciseId, loggedSets) in byExercise) {
                val info = exerciseInfo(exerciseId) ?: continue
                if (info.kind != Kind.STRENGTH && info.kind != Kind.CONDITIONING) continue
                for (contribution in volumeContributions(info, loggedSets.size.toFloat())) {
                    direct[contribution.muscle] = (direct[contribution.muscle] ?: 0f) + contribution.directSets
                    indirect[contribution.muscle] = (indirect[contribution.muscle] ?: 0f) + contribution.indirectSets
                    sessions.getOrPut(contribution.muscle) { mutableSetOf() } += sessionKey
                }
            }
        }
        if (direct.isEmpty() && indirect.isEmpty()) return emptyList()

        val coveredDays = when {
            earliestOverall != null && earliestOverall.isBefore(windowStart) -> windowDays
            else -> {
                val first = earliestInWindow ?: return emptyList()
                val span = ChronoUnit.DAYS.between(first, today).toInt() + 1
                max(7, min(span, windowDays))
            }
        }
        val weeks = coveredDays / 7f
        val muscles = (direct.keys + indirect.keys).toSet()
        return muscles.mapNotNull { muscle ->
            val directPerWeek = (direct[muscle] ?: 0f) / weeks
            val indirectPerWeek = (indirect[muscle] ?: 0f) / weeks
            val effective = directPerWeek + indirectPerWeek
            if (effective < 0.5f) {
                null
            } else {
                MuscleVolume(
                    muscle = muscle,
                    directSetsPerWeek = directPerWeek,
                    indirectSetsPerWeek = indirectPerWeek,
                    effectiveSetsPerWeek = effective,
                    band = volumeBand(effective, experience),
                    sessions = sessions[muscle]?.size ?: 0,
                )
            }
        }.sortedByDescending { it.effectiveSetsPerWeek }
    }

    // ------------------------------------------------------- coaching feedback

    /** Kinds of deterministic coaching feedback (see [coachingNotes]). */
    enum class CoachNoteKind { DELOAD, PLATEAU, LOAD_SPIKE, LOAD_CAUTION, VOLUME_LOW, VOLUME_HIGH }

    /**
     * One coaching note: a kind, the muscle it concerns when volume-related,
     * the exercise it concerns when plateau-related, and the fatigue signals
     * behind a deload note. Pure data — wording lives in the i18n layer.
     */
    data class CoachNote(
        val kind: CoachNoteKind,
        val muscle: String? = null,
        val signals: List<FatigueSignal> = emptyList(),
        val exerciseId: String? = null,
    )

    /**
     * Deterministic coaching feedback from already-computed signals, in
     * priority order and capped at three notes: a recommended deload first
     * (with its fatigue signals), then a stalled exercise plateau, then a
     * training-load spike/caution, then the lowest-volume muscle below its
     * minimum and the highest above its useful maximum. Empty when nothing
     * needs saying — silence is better than filler. These are coaching
     * signals from logged history, not medical advice.
     */
    fun coachingNotes(
        workouts: List<WorkoutLog>,
        skippedSessions: List<SessionSkip>,
        experience: Experience,
        week: Int,
        exerciseInfo: (String) -> ExerciseInfo?,
        today: LocalDate = LocalDate.now(),
        repHighs: Map<String, Int> = emptyMap(),
    ): List<CoachNote> {
        val notes = mutableListOf<CoachNote>()
        val deload = assessDeload(workouts, skippedSessions, experience, week, today)
        if (deload.recommendDeload) {
            notes += CoachNote(CoachNoteKind.DELOAD, signals = deload.signals)
        }
        stalledExerciseIds(workouts, repHighs, today = today)
            .firstOrNull()
            ?.let { notes += CoachNote(CoachNoteKind.PLATEAU, exerciseId = it) }
        when (trainingLoad(workouts, today)?.band) {
            LoadBand.SPIKE -> notes += CoachNote(CoachNoteKind.LOAD_SPIKE)
            LoadBand.CAUTION -> notes += CoachNote(CoachNoteKind.LOAD_CAUTION)
            else -> Unit
        }
        val volume = rollingMuscleVolume(workouts, exerciseInfo, experience, today)
        volume
            .filter { it.band == VolumeBand.BELOW_MINIMUM }
            .sortedBy { it.effectiveSetsPerWeek }
            .take(2)
            .forEach { notes += CoachNote(CoachNoteKind.VOLUME_LOW, muscle = it.muscle) }
        volume
            .filter { it.band == VolumeBand.ABOVE_MAXIMUM }
            .maxByOrNull { it.effectiveSetsPerWeek }
            ?.let { notes += CoachNote(CoachNoteKind.VOLUME_HIGH, muscle = it.muscle) }
        return notes.take(3)
    }

    // ------------------------------------------------ smart coach insights (Phase 8)

    /** Kinds of opt-in, cross-domain coach insight (see [coachInsights]). */
    enum class CoachInsightKind {
        RECOVERY_PATTERN,
        WEIGHT_TREND,
        PROTEIN_CONSISTENCY,
        CARDIO_GAP,
        TRAINING_RHYTHM,
        RECENT_RECORD,
    }

    /**
     * One smart-coach insight: pure facts; wording lives in the i18n layer.
     * Fields a kind does not use stay at their defaults. Insights explain
     * patterns in already-logged data only — they never feed back into the
     * planner, loads or nutrition targets, which stay with the deterministic
     * engine above. An insight is a pattern to look at, not a diagnosis.
     */
    data class CoachInsight(
        val kind: CoachInsightKind,
        val checkIns: Int = 0,
        val poorSleepDays: Int = 0,
        val verySoreDays: Int = 0,
        val jointPainDays: Int = 0,
        val trendKgPerWeek: Float = 0f,
        val proteinHitDays: Int = 0,
        val daysLogged: Int = 0,
        val minutesLogged: Int = 0,
        val minutesTarget: Int = 0,
        val sessionsCompleted: Int = 0,
        val sessionsPlanned: Int = 0,
        val exerciseId: String? = null,
    )

    /**
     * Optional smart-coach layer (Phase 8): one synthesis pass over the
     * domains the deterministic notes treat separately — recovery check-ins,
     * trend weight against the goal, protein-logging consistency, logged
     * cardio against the planned minutes, two-week training rhythm, and a
     * just-set personal record. Priority order is fixed (recovery first,
     * celebration last) and at most three insights are returned; silence
     * when the data is thin is deliberate, never filled with guesses.
     * Nothing here changes a plan: the UI presents these; the planner
     * never reads them.
     */
    fun coachInsights(
        profile: UserProfile?,
        workouts: List<WorkoutLog>,
        skippedSessions: List<SessionSkip>,
        weights: List<WeightEntry>,
        foodEntries: List<FoodEntry>,
        readinessEntries: List<ReadinessEntry>,
        cardioEntries: List<CardioEntry>,
        exerciseInfo: (String) -> ExerciseInfo?,
        today: LocalDate = LocalDate.now(),
    ): List<CoachInsight> {
        val person = profile ?: return emptyList()
        val insights = mutableListOf<CoachInsight>()

        // Recovery pattern: repeated poor sleep / high soreness (or repeated
        // joint pain) across the last two weeks of check-ins. One rough
        // night is life; a pattern is worth naming. Latest entry per day wins.
        val recoveryStart = today.minusDays(13)
        val latestByDay = readinessEntries
            .mapNotNull { entry -> Schedule.parse(entry.dateIso)?.let { it to entry } }
            .filter { (date, _) -> !date.isBefore(recoveryStart) && !date.isAfter(today) }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, dayEntries) -> dayEntries.last() }
        if (latestByDay.size >= 4) {
            val poorSleepDays = latestByDay.values.count { entry ->
                entry.sleepMinutes?.let { it.coerceIn(0, 24 * 60) < POOR_SLEEP_MINUTES } == true
            }
            val verySoreDays = latestByDay.values.count { entry ->
                entry.soreness?.let { it.coerceIn(1, 5) >= VERY_SORE } == true
            }
            val jointPainDays = latestByDay.values.count { it.jointPain }
            if (poorSleepDays + verySoreDays >= 3 || jointPainDays >= 2) {
                insights += CoachInsight(
                    kind = CoachInsightKind.RECOVERY_PATTERN,
                    checkIns = latestByDay.size,
                    poorSleepDays = poorSleepDays,
                    verySoreDays = verySoreDays,
                    jointPainDays = jointPainDays,
                )
            }
        }

        // Trend weight against the goal, using the same smoothed trend the
        // energy maths uses. Only off-track (or implausibly fast) movement
        // speaks; a stale trend (last weighing over a week ago) stays silent.
        val trend = trendWeights(weights)
        val trendRate = trendChangePerWeek(weights)
        val lastTrendDate = trend.lastOrNull()?.let { Schedule.parse(it.first) }
        if (
            trend.size >= 15 && trendRate != null && lastTrendDate != null &&
            !lastTrendDate.isAfter(today) && !lastTrendDate.isBefore(today.minusDays(7))
        ) {
            val offTrack = when (person.goal) {
                Goal.FAT_LOSS -> trendRate >= 0.15f
                Goal.MUSCLE, Goal.STRENGTH -> trendRate <= -0.15f
                else -> false
            }
            val tooFast = when (person.goal) {
                Goal.FAT_LOSS -> trendRate <= -0.8f
                Goal.MUSCLE -> trendRate >= 0.4f
                else -> false
            }
            if (offTrack || tooFast) {
                insights += CoachInsight(
                    kind = CoachInsightKind.WEIGHT_TREND,
                    trendKgPerWeek = trendRate,
                )
            }
        }

        // Protein consistency: over the logged days of the last fortnight,
        // reaching the target on at most a third of them is the pattern that
        // quietly eats muscle-gain and fat-loss alike. Unlogged days do not
        // count against the person (nutritionSummary already keeps them out).
        nutritionSummary(person, foodEntries, weights, today, windowDays = 14)?.let { summary ->
            if (summary.daysLogged >= 5 && summary.proteinTargetHitDays * 3 <= summary.daysLogged) {
                insights += CoachInsight(
                    kind = CoachInsightKind.PROTEIN_CONSISTENCY,
                    proteinHitDays = summary.proteinTargetHitDays,
                    daysLogged = summary.daysLogged,
                )
            }
        }

        // Logged cardio against four weeks of the plan's own cardio minutes.
        // Only speaks once at least four weeks of history exist, and only
        // about what was logged — unlogged minutes stay unknown, not zero.
        val cardioStart = today.minusDays(27)
        val cardioTarget = cardio(person, emptyList()).weeklyMinutes * 4
        if (cardioTarget > 0) {
            val historyDates = (workouts.mapNotNull { Schedule.parse(it.dateIso) } +
                cardioEntries.mapNotNull { Schedule.parse(it.dateIso) })
                .filter { !it.isAfter(today) }
            val hasFourWeekHistory = historyDates.minOrNull()?.let { !it.isAfter(cardioStart) } == true
            if (hasFourWeekHistory) {
                val logged = cardioMinutesInWindow(cardioEntries, today, windowDays = 28)
                if (logged * 2 < cardioTarget) {
                    insights += CoachInsight(
                        kind = CoachInsightKind.CARDIO_GAP,
                        minutesLogged = logged,
                        minutesTarget = cardioTarget,
                    )
                }
            }
        }

        // Two-week training rhythm against the chosen weekdays. Counts
        // distinct trained days; explicit skips resolve a session but are
        // not training, so a heap of skips still shows up here — gently.
        val rhythmStart = today.minusDays(13)
        val plannedPerWeek = person.effectiveTrainingDays().size
        if (plannedPerWeek > 0) {
            val eventDates = (workouts.mapNotNull { Schedule.parse(it.dateIso) } +
                skippedSessions.mapNotNull { Schedule.parse(it.dateIso) })
                .filter { !it.isAfter(today) }
            val hasTwoWeekHistory = eventDates.minOrNull()?.let { !it.isAfter(rhythmStart) } == true
            if (hasTwoWeekHistory) {
                val completed = workouts
                    .mapNotNull { Schedule.parse(it.dateIso) }
                    .filter { !it.isBefore(rhythmStart) && !it.isAfter(today) }
                    .distinct()
                    .size
                val planned = plannedPerWeek * 2
                if (completed * 2 < planned) {
                    insights += CoachInsight(
                        kind = CoachInsightKind.TRAINING_RHYTHM,
                        sessionsCompleted = completed,
                        sessionsPlanned = planned,
                    )
                }
            }
        }

        // A just-set record is worth one line when nothing needs fixing:
        // exercises trained in the last fortnight whose latest session is
        // their best estimated 1RM (see latestSessionIsRecord).
        val recentExerciseIds = workouts
            .filter { log ->
                Schedule.parse(log.dateIso)?.let { date ->
                    !date.isBefore(rhythmStart) && !date.isAfter(today)
                } == true
            }
            .flatMap { log -> log.sets.map { it.exerciseId } }
            .distinct()
        val recordId = recentExerciseIds.firstOrNull { exerciseId ->
            exerciseInfo(exerciseId) != null && latestSessionIsRecord(workouts, exerciseId, today)
        }
        if (recordId != null) {
            insights += CoachInsight(
                kind = CoachInsightKind.RECENT_RECORD,
                exerciseId = recordId,
            )
        }

        return insights.take(3)
    }

    // ---------------------------------------------------------------- cardio

    fun cardio(profile: UserProfile, cardioClips: List<ExerciseInfo>): CardioPlan {
        val (sessions, minutes) = when (profile.goal) {
            Goal.FAT_LOSS -> 3 to 35
            Goal.HEALTH -> 3 to 30
            Goal.ENDURANCE -> 4 to 40
            Goal.MUSCLE -> 2 to 25
            Goal.STRENGTH -> 1 to 20
        }
        var examples = cardioClips.map { it.id }
        if (profile.age >= 55 || Limitation.KNEE in profile.limitations) {
            // Low impact first for older knees and for recovery days.
            examples = examples.sortedBy { id ->
                when {
                    id == "incline-treadmill-walk" || id == "elliptical" || id == "indoor-cycling-spin-bike" -> 0
                    id == "high-knees-running" || id == "jump-rope" || id == "burpee" -> 2
                    else -> 1
                }
            }
        }
        if (profile.goal == Goal.ENDURANCE) {
            examples = examples.sortedBy { if (it == "running-intervals") 0 else 1 }
        }
        return CardioPlan(
            sessionsPerWeek = sessions,
            minutesPerSession = minutes,
            examples = examples,
            weeklyMinutes = sessions * minutes,
        )
    }

    // ---------------------------------------------------------------- outlook

    /**
     * What a realistic 12 weeks looks like. These are population ranges, not a
     * promise: the low end is what happens when life gets in the way, the high end
     * needs good sleep, food and consistency.
     */
    fun outlook(profile: UserProfile): List<Outlook> {
        val result = mutableListOf<Outlook>()
        val young = profile.age < 40
        val older = profile.age >= 55
        when (profile.goal) {
            Goal.FAT_LOSS -> {
                val low = profile.weightKg * 0.025f
                val high = profile.weightKg * 0.055f
                result += Outlook(Metric.WEIGHT_DOWN, low, high)
                result += Outlook(Metric.STRENGTH_UP, if (profile.experience == Experience.BEGINNER) 10f else 4f, if (profile.experience == Experience.BEGINNER) 20f else 10f, percent = true)
            }
            Goal.MUSCLE -> {
                val monthly = when (profile.experience) {
                    Experience.BEGINNER -> 1.0f
                    Experience.INTERMEDIATE -> 0.5f
                    Experience.ADVANCED -> 0.25f
                }
                var kg = monthly * 2.76f // 12 weeks
                if (profile.sex == Sex.FEMALE) kg *= 0.65f
                if (profile.age >= 55) kg *= 0.6f else if (profile.age >= 40) kg *= 0.8f
                if (profile.bodyType == BodyType.SOFTER) kg *= 0.9f
                result += Outlook(Metric.MUSCLE_UP, kg * 0.6f, kg * 1.3f)
                result += Outlook(Metric.WEIGHT_UP, kg * 0.9f, kg * 2.0f)
                result += Outlook(Metric.STRENGTH_UP, if (profile.experience == Experience.BEGINNER) 15f else 6f, if (profile.experience == Experience.BEGINNER) 30f else 12f, percent = true)
            }
            Goal.STRENGTH -> {
                val (low, high) = when (profile.experience) {
                    Experience.BEGINNER -> 18f to 32f
                    Experience.INTERMEDIATE -> 9f to 16f
                    Experience.ADVANCED -> 4f to 9f
                }
                result += Outlook(Metric.STRENGTH_UP, if (older) low * 0.7f else low, if (older) high * 0.7f else high, percent = true)
                result += Outlook(Metric.MUSCLE_UP, 0.6f, 1.8f)
            }
            Goal.HEALTH -> {
                result += Outlook(Metric.HEALTH_UP, 5f, 12f, percent = true)
                result += Outlook(Metric.STRENGTH_UP, if (profile.experience == Experience.BEGINNER) 15f else 6f, if (profile.experience == Experience.BEGINNER) 30f else 12f, percent = true)
            }
            Goal.ENDURANCE -> {
                result += Outlook(Metric.ENDURANCE_UP, 3f, 8f, percent = true)
                result += Outlook(Metric.HEALTH_UP, 4f, 10f, percent = true)
            }
        }
        if (!young && result.none { it.metric == Metric.HEALTH_UP }) {
            result += Outlook(Metric.HEALTH_UP, 3f, 8f, percent = true)
        }
        return result
    }

    // ---------------------------------------------------------------- load

    data class LoadSuggestion(
        val kg: Float,
        val perHand: Boolean = false,
        val bodyweight: Boolean = false,
        /** A second number in kilograms is shown when the estimate is wide. */
        val kgLow: Float = kg,
        val kgHigh: Float = kg,
    )

    /**
     * A conservative first working weight, from ratio tables by training age.
     * It is an estimate to calibrate from, in the first two weeks, not a test.
     */
    fun startingLoad(info: ExerciseInfo, profile: UserProfile, reps: Int, rir: Int): LoadSuggestion {
        val bodyweightOnly = info.equipment.all { it == Equip.BODYWEIGHT || it == Equip.MAT || it == Equip.CHAIR || it == Equip.TOWEL || it == Equip.DOORFRAME || it == Equip.TABLE }
        if (bodyweightOnly) return LoadSuggestion(0f, bodyweight = true)

        val base = when (info.pattern) {
            Pattern.SQUAT -> 0.85f
            Pattern.HINGE -> 1.15f
            Pattern.LUNGE -> 0.55f
            Pattern.H_PUSH -> 0.6f
            Pattern.V_PUSH -> 0.4f
            Pattern.H_PULL -> 0.5f
            Pattern.V_PULL -> 0.55f
            else -> 0.16f
        }
        val byLevel = when (profile.experience) {
            Experience.BEGINNER -> 1f
            Experience.INTERMEDIATE -> 1.45f
            Experience.ADVANCED -> 1.8f
        }
        val lower = info.pattern in setOf(Pattern.SQUAT, Pattern.HINGE, Pattern.LUNGE, Pattern.HAM_CURL, Pattern.QUAD_ISO, Pattern.CALVES, Pattern.HIP_ABDUCT)
        var ratio = base * byLevel * (if (lower) 0.9f else 0.75f)
        if (profile.sex == Sex.FEMALE) ratio *= if (lower) 0.85f else 0.7f
        if (profile.age >= 55) ratio *= 0.8f else if (profile.age >= 45) ratio *= 0.9f
        if (info.equipment.contains(Equip.MACHINE) || info.equipment.contains(Equip.CABLE)) ratio *= 0.8f

        val oneRepMax = ratio * profile.weightKg
        val effectiveReps = reps + rir
        val estimate = oneRepMax / (1f + effectiveReps / 30f)

        val perHand = info.equipment.contains(Equip.DUMBBELL)
        val value = if (perHand) estimate / 2 else estimate
        val step = when {
            info.equipment.contains(Equip.BARBELL) || info.equipment.contains(Equip.EZ_BAR) -> 2.5f
            perHand -> 2f
            else -> 5f
        }
        fun round(kg: Float) = (max(step, (kg / step).coerceIn(0f, 1_000_000f).roundToInt() * step))
        val mid = round(value)
        return LoadSuggestion(
            kg = mid,
            perHand = perHand,
            bodyweight = false,
            kgLow = round(value * 0.85f),
            kgHigh = round(value * 1.15f),
        )
    }

    // ---------------------------------------------------------------- checks

    /** Body mass index, only used to phrase a caution, never to pick exercises. */
    fun bmi(profile: UserProfile): Float {
        val m = profile.heightCm / 100f
        return profile.weightKg / (m * m)
    }

    /**
     * Health screening used to live here as an age/BMI/joint-count heuristic
     * (`needsClearance`) that was never called from any screen. It was
     * replaced by the questionnaire-driven ScreeningLogic in
     * domain/Screening.kt, which onboarding actually asks and generation
     * actually follows.
     */

    /** Length of one training block: build weeks, then one lighter week. */
    fun blockWeeks(experience: Experience): Int = when (experience) {
        Experience.BEGINNER -> 6
        Experience.INTERMEDIATE -> 5
        Experience.ADVANCED -> 4
    }

    /** Deload weeks within the first twelve, kept for stored programs. */
    fun deloadWeeks(experience: Experience): List<Int> {
        val block = blockWeeks(experience)
        return (1..12).filter { it % block == 0 }
    }

    /**
     * The plan is open-ended, so deloads are periodic: the last week of every
     * block is lighter, forever (week 18 for a beginner, week 16 for an
     * advanced lifter, and so on). Matches deloadWeeks inside the first 12.
     */
    fun isDeload(week: Int, experience: Experience): Boolean =
        week >= 1 && week % blockWeeks(experience) == 0

    /** Sets shown for a week: a deload week keeps roughly half of them. */
    fun setsForWeek(sets: Int, week: Int, experience: Experience): Int =
        if (isDeload(week, experience)) max(1, (sets * 0.5f).roundToInt()) else sets

    // ------------------------------------------------- fatigue-aware deload

    /** Signals that accumulated fatigue may be building (see [assessDeload]). */
    enum class FatigueSignal { DECLINING_PERFORMANCE, STRUGGLING_SETS, LOW_COMPLETION, FREQUENT_MISSES }

    data class DeloadAssessment(
        val recommendDeload: Boolean,
        val periodicDue: Boolean,
        val signals: List<FatigueSignal>,
        val enoughHistory: Boolean,
    )

    /**
     * Fatigue-aware deload decision (roadmap Phase 2): the periodic block
     * boundary alone no longer forces a deload. Signals are computed only
     * from logged history — declining estimated strength, ground-out sets
     * (reported RIR 0), partial sessions, and frequent explicit skips.
     * Two or more signals recommend a deload at any time; one signal plus a
     * due block boundary also does. At a boundary with a clean, sufficient
     * history the block simply extends (the next boundary is rechecked with
     * fresh history). With too little history to judge, the periodic
     * boundary stands as the fallback. These are coaching signals, not a
     * diagnosis, and thresholds are deliberately coarse (see tests).
     */
    fun assessDeload(
        workouts: List<WorkoutLog>,
        skippedSessions: List<SessionSkip>,
        experience: Experience,
        week: Int,
        today: LocalDate = LocalDate.now(),
    ): DeloadAssessment {
        val periodicDue = isDeload(week, experience)
        val sorted = workouts
            .mapNotNull { log -> Schedule.parse(log.dateIso)?.let { it to log } }
            .sortedBy { it.first }
            .map { it.second }
        val spanDays = if (sorted.size >= 2) {
            ChronoUnit.DAYS.between(Schedule.parse(sorted.first().dateIso), Schedule.parse(sorted.last().dateIso)).toInt()
        } else 0
        val enoughHistory = sorted.size >= 4 && spanDays >= 13

        val signals = mutableListOf<FatigueSignal>()

        // Declining performance: per exercise with >=4 logged sessions,
        // mean best e1RM of the last 2 sessions vs the previous 2.
        val byExercise = mutableMapOf<String, MutableList<Float>>()
        for (log in sorted) {
            val bestByExercise = log.sets
                .filter { it.weightKg > 0f && it.reps > 0 }
                .groupBy { it.exerciseId }
                .mapValues { (_, sets) -> bestE1RM(sets) }
            for ((exerciseId, best) in bestByExercise) {
                if (best > 0f) byExercise.getOrPut(exerciseId) { mutableListOf() } += best
            }
        }
        val declining = byExercise.values.count { history ->
            if (history.size < 4) false else {
                val recent = (history[history.size - 1] + history[history.size - 2]) / 2f
                val previous = (history[history.size - 3] + history[history.size - 4]) / 2f
                previous > 0f && recent < previous * 0.95f
            }
        }
        if (declining >= 2) signals += FatigueSignal.DECLINING_PERFORMANCE

        // Struggling sets: at least half of the RIR-reported sets across the
        // last 3 workouts were taken to failure (RIR 0), with >=8 reports.
        val recentLogs = sorted.takeLast(3)
        val reportedRir = recentLogs.flatMap { it.sets }.mapNotNull { it.rir }
        if (reportedRir.size >= 8 && reportedRir.count { it <= 0 } * 2 >= reportedRir.size) {
            signals += FatigueSignal.STRUGGLING_SETS
        }

        // Low completion: at least 2 of the last 3 workouts were partial.
        if (recentLogs.size == 3 && recentLogs.count { it.partial } >= 2) {
            signals += FatigueSignal.LOW_COMPLETION
        }

        // Frequent misses: >=3 explicit skips in the last 14 days.
        val recentSkips = skippedSessions.count { skip ->
            val date = Schedule.parse(skip.dateIso)
            date != null && !date.isBefore(today.minusDays(13)) && !date.isAfter(today)
        }
        if (recentSkips >= 3) signals += FatigueSignal.FREQUENT_MISSES

        val recommend = when {
            signals.size >= 2 -> true
            periodicDue && signals.size == 1 -> true
            periodicDue && !enoughHistory -> true
            else -> false
        }
        return DeloadAssessment(recommend, periodicDue, signals, enoughHistory)
    }

    /** History-aware deload check; see [assessDeload]. */
    fun isDeload(
        week: Int,
        experience: Experience,
        workouts: List<WorkoutLog>,
        skippedSessions: List<SessionSkip>,
        today: LocalDate = LocalDate.now(),
    ): Boolean = assessDeload(workouts, skippedSessions, experience, week, today).recommendDeload

    /** Sets shown for a week under the fatigue-aware deload decision. */
    fun setsForWeek(
        sets: Int,
        week: Int,
        experience: Experience,
        workouts: List<WorkoutLog>,
        skippedSessions: List<SessionSkip>,
        today: LocalDate = LocalDate.now(),
    ): Int =
        // A deload week, or the first week back after a long break (see
        // Adaptation.comebackActive), takes roughly half the sets.
        if (isDeload(week, experience, workouts, skippedSessions, today) ||
            Adaptation.comebackActive(workouts, today)
        ) {
            max(1, (sets * 0.5f).roundToInt())
        } else sets

    // ---------------------------------------------------------------- card sort

    private val compoundPatterns = setOf(
        Pattern.SQUAT, Pattern.HINGE, Pattern.LUNGE, Pattern.H_PUSH, Pattern.V_PUSH,
        Pattern.H_PULL, Pattern.V_PULL, Pattern.CONDITIONING, Pattern.CARDIO,
    )

    fun isCompoundPattern(pattern: Pattern) = pattern in compoundPatterns

    fun movementClass(info: ExerciseInfo): String = when (info.pattern) {
        Pattern.SQUAT, Pattern.LUNGE -> "squat"
        Pattern.HINGE, Pattern.HAM_CURL -> "hinge"
        Pattern.H_PUSH -> "pushH"
        Pattern.V_PUSH -> "pushV"
        Pattern.H_PULL, Pattern.V_PULL -> "pull"
        else -> "iso"
    }

    fun cardioKinds(clips: List<ExerciseInfo>): List<ExerciseInfo> =
        clips.filter { it.kind == Kind.CARDIO }

    /** Small helper used by the session screen for the rest timer. */
    fun restSeconds(base: Int, age: Int): Int = base + if (age >= 50) 15 else if (age >= 40) 10 else 0

    // ---------------------------------------------------------------- progression

    /** Epley estimate of one-rep max from a single set. */
    fun e1RM(weightKg: Float, reps: Int): Float {
        if (weightKg <= 0f || reps <= 0) return 0f
        return weightKg * (1f + reps / 30f)
    }

    /** Best estimated 1RM across logged sets (0 when there are none). */
    fun bestE1RM(sets: List<SetEntry>): Float =
        sets.filter { it.weightKg > 0f && it.reps > 0 }.maxOfOrNull { e1RM(it.weightKg, it.reps) } ?: 0f

    /**
     * Double progression from the last session's sets for one exercise.
     *
     * Stay at the same load until every set hits the top of the rep range, then
     * add one plate step — but only when the reported RIR says the sets were
     * not taken to failure (average RIR below target-1 blocks progression).
     * If average reps fell below the bottom of the range, step down once.
     * Deload weeks suggest 80% of the result. Returns null with no history.
     */
    fun nextWeight(
        lastSessionSets: List<SetEntry>,
        repLow: Int,
        repHigh: Int,
        targetRir: Int,
        stepKg: Float,
        deload: Boolean,
        prescribedSets: Int = 0,
    ): Float? {
        val usable = lastSessionSets.filter { it.weightKg > 0f && it.reps > 0 }
        if (usable.isEmpty()) return null
        val base = usable.maxOf { it.weightKg }
        val avgReps = usable.sumOf { it.reps } / usable.size.toFloat()
        val rirs = usable.mapNotNull { it.rir }
        val avgRir = if (rirs.isEmpty()) null else rirs.sum() / rirs.size.toFloat()
        val allHitTop = usable.all { it.reps >= repHigh }
        val tooHard = avgRir != null && avgRir < (targetRir - 1).coerceAtLeast(0).toFloat()
        // Gated progression: one good set out of a prescribed four proves very
        // little, so a plate is only added when at least two sets — and for a
        // long prescription, all but one of them — were actually done. A
        // partial session therefore holds the load instead of advancing it,
        // and no missed weeks are ever "back-filled" with extra increments.
        val requiredSets = if (prescribedSets > 0) maxOf(2, prescribedSets - 1) else 2
        val enoughSets = usable.size >= requiredSets
        var next = when {
            avgReps < repLow && base > stepKg -> base - stepKg
            allHitTop && enoughSets && !tooHard -> base + stepKg
            else -> base
        }
        if (deload) next *= 0.8f
        if (stepKg <= 0f) return next.coerceAtLeast(0f)
        return max(stepKg, (next / stepKg).coerceIn(0f, 1_000_000f).roundToInt() * stepKg)
    }

    /**
     * Multi-session progression with plateau handling. [sessions] are the
     * logged sets for one exercise, oldest first; the suggestion starts from
     * the single-session rule on the most recent session. A plateau is three
     * consecutive sessions at the same top load where at least two were
     * stalled (not every set at the top of the range with RIR headroom) and
     * total reps did not improve across the window: holding the same load a
     * fourth time teaches nothing, so the suggestion steps down one plate
     * step to rebuild momentum. Rep progress at the same load is progress,
     * not a plateau, and a changed load breaks the window. Deload weeks keep
     * the single-session scaling untouched.
     */
    fun nextWeightFromSessions(
        sessions: List<List<SetEntry>>,
        repLow: Int,
        repHigh: Int,
        targetRir: Int,
        stepKg: Float,
        deload: Boolean,
        prescribedSets: Int = 0,
    ): Float? {
        if (sessions.isEmpty()) return null
        val suggestion = nextWeight(sessions.last(), repLow, repHigh, targetRir, stepKg, deload, prescribedSets)
            ?: return null
        if (deload || sessions.size < 3 || stepKg <= 0f) return suggestion

        val window = sessions.takeLast(3).map { sets -> sets.filter { it.weightKg > 0f && it.reps > 0 } }
        if (isStalledWindow(window, repHigh, targetRir)) {
            val top = window.last().maxOf { it.weightKg }
            return max(stepKg, ((top - stepKg) / stepKg).roundToInt() * stepKg)
        }
        return suggestion
    }

    /**
     * Plateau detection shared by progression and coaching feedback: three
     * sessions at the same top load, at least two of them stalled (not every
     * set at the top of the rep range with RIR headroom), and no total-rep
     * progress across the window. [window] sessions must already be filtered
     * to usable sets (weight and reps logged).
     */
    private fun isStalledWindow(
        window: List<List<SetEntry>>,
        repHigh: Int,
        targetRir: Int,
    ): Boolean {
        if (window.size < 3 || window.any { it.isEmpty() }) return false
        val topWeights = window.map { it.maxOf { set -> set.weightKg } }
        val top = topWeights.last()
        if (topWeights.any { abs(it - top) > 0.01f }) return false

        fun stalled(sets: List<SetEntry>): Boolean {
            val rirs = sets.mapNotNull { it.rir }
            val headroom = rirs.isEmpty() ||
                rirs.sum().toFloat() / rirs.size >= (targetRir - 1).coerceAtLeast(0).toFloat()
            val allHitTopWithHeadroom = sets.all { it.reps >= repHigh } && headroom
            return !allHitTopWithHeadroom
        }
        val totalReps = window.map { sets -> sets.sumOf { it.reps } }
        val noRepProgress = totalReps.last() <= totalReps.first()
        return window.count { stalled(it) } >= 2 && noRepProgress
    }

    /**
     * Exercises currently on a plateau (see [isStalledWindow]), for coaching
     * feedback. [repHighs] maps exerciseId to the top of its programmed rep
     * range; exercises without a range are skipped. Sorted by id so the
     * result is deterministic.
     */
    fun stalledExerciseIds(
        workouts: List<WorkoutLog>,
        repHighs: Map<String, Int>,
        targetRir: Int = 2,
        today: LocalDate = LocalDate.now(),
    ): List<String> {
        val dated = workouts
            .mapNotNull { log -> Schedule.parse(log.dateIso)?.let { it to log } }
            .filter { (date, _) -> !date.isAfter(today) }
            .sortedBy { it.first }
        val byExercise = HashMap<String, MutableList<List<SetEntry>>>()
        for ((_, log) in dated) {
            val usable = log.sets.filter { it.weightKg > 0f && it.reps > 0 }
            for ((exerciseId, sets) in usable.groupBy { it.exerciseId }) {
                byExercise.getOrPut(exerciseId) { mutableListOf() } += sets
            }
        }
        return byExercise.entries
            .filter { (exerciseId, sessions) ->
                val repHigh = repHighs[exerciseId]
                repHigh != null && isStalledWindow(sessions.takeLast(3), repHigh, targetRir)
            }
            .map { it.key }
            .sorted()
    }

    // ---------------------------------------------------------------- adaptive nutrition

    /**
     * Smoothed trend weight: a daily grid with linear interpolation over missing
     * days, then an exponentially weighted moving average (alpha 0.10). Daily
     * scale noise (water, glycogen, gut contents) is filtered out; the trend is
     * what the energy-balance maths below uses. Returns (dateIso, trendKg).
     */
    fun trendWeights(weights: List<WeightEntry>): List<Pair<String, Float>> {
        val sorted = weights.sortedBy { it.dateIso }.distinctBy { it.dateIso }
        if (sorted.isEmpty()) return emptyList()
        val start = runCatching { LocalDate.parse(sorted.first().dateIso) }.getOrNull()
            ?: return sorted.map { it.dateIso to it.kg }
        val end = runCatching { LocalDate.parse(sorted.last().dateIso) }.getOrNull()
            ?: return sorted.map { it.dateIso to it.kg }
        val totalDays = ChronoUnit.DAYS.between(start, end).toInt()
        if (totalDays <= 0) return listOf(sorted.first().dateIso to sorted.first().kg)
        val known = sorted.mapNotNull { w ->
            val d = runCatching { LocalDate.parse(w.dateIso) }.getOrNull() ?: return@mapNotNull null
            ChronoUnit.DAYS.between(start, d).toInt() to w.kg
        }.sortedBy { it.first }
        if (known.isEmpty()) return emptyList()
        val daily = FloatArray(totalDays + 1)
        for (i in 0..totalDays) {
            val before = known.lastOrNull { it.first <= i }
            val after = known.firstOrNull { it.first >= i }
            daily[i] = when {
                before == null -> after!!.second
                after == null -> before.second
                before.first == after.first -> before.second
                else -> {
                    val span = (after.first - before.first).toFloat()
                    val frac = (i - before.first) / span
                    before.second + (after.second - before.second) * frac
                }
            }
        }
        val result = mutableListOf<Pair<String, Float>>()
        var trend = daily[0]
        for (i in 0..totalDays) {
            trend = if (i == 0) daily[0] else 0.10f * daily[i] + 0.90f * trend
            result += start.plusDays(i.toLong()).toString() to trend
        }
        return result
    }

    /** Trend change over the last 7 days in kg/week, or null with <8 days of trend. */
    fun trendChangePerWeek(weights: List<WeightEntry>): Float? {
        val trend = trendWeights(weights)
        if (trend.size < 8) return null
        return trend.last().second - trend[trend.size - 8].second
    }

    /**
     * Adaptive expenditure from logged intake + trend weight (energy balance):
     * expenditure = mean intake - (delta trend * 7700) / days, over a 14-day
     * window with at least 6 logged days, blended with the Mifflin prior until
     * 21 logged days accumulate. Returns null until there is enough data.
     */
    fun adaptiveTdee(
        weights: List<WeightEntry>,
        dailyCalories: Map<String, Int>,
        priorTdee: Int,
    ): Int? {
        val trend = trendWeights(weights)
        if (trend.size < 8) return null
        val window = trend.takeLast(14)
        val days = window.size
        val intakes = window.mapNotNull { dailyCalories[it.first] }
        if (intakes.size < 6) return null
        val meanIntake = intakes.sum() / intakes.size.toFloat()
        val delta = window.last().second - window.first().second
        val measured = meanIntake - (delta * 7700f) / days
        val blend = min(1f, intakes.size / 21f)
        val blended = priorTdee * (1f - blend) + measured * blend
        return (blended / 25f).roundToInt() * 25
    }

    /**
     * Calorie adjustment suggested by two weeks of trend weight. Only acts with
     * at least 15 days of trend; otherwise the static estimate stands. Steps
     * are small (100-150 kcal) and rate-limited by design.
     */
    fun suggestedCalorieAdjustment(profile: UserProfile, weights: List<WeightEntry>): Int {
        val trend = trendWeights(weights)
        if (trend.size < 15) return 0
        val change = trendChangePerWeek(weights) ?: return 0
        return when (profile.goal) {
            Goal.FAT_LOSS -> when {
                change > -0.10f -> -150
                change < -0.80f -> 150
                else -> 0
            }
            Goal.MUSCLE -> when {
                change < 0.05f -> 150
                change > 0.40f -> -100
                else -> 0
            }
            Goal.STRENGTH, Goal.HEALTH, Goal.ENDURANCE -> when {
                change > 0.30f -> -100
                change < -0.30f -> 100
                else -> 0
            }
        }
    }

    /**
     * Measured expenditure from logged intake + trend weight ([adaptiveTdee]),
     * used only when the data can support it: the trend must end within the
     * last week (stale weigh-ins cannot describe current expenditure) and at
     * least 10 of the last 14 trend days must have logged intake (sparse or
     * partial logging biases the energy-balance maths). The result is bounded
     * to ±10% of the Mifflin prior — a refinement, never a replacement
     * estimate. Null when the data is not consistent enough.
     */
    fun adaptiveExpenditure(
        profile: UserProfile,
        weights: List<WeightEntry>,
        foodEntries: List<FoodEntry>,
        today: LocalDate = LocalDate.now(),
    ): Int? {
        if (foodEntries.isEmpty()) return null
        val trend = trendWeights(weights)
        if (trend.size < 8) return null
        val lastDate = Schedule.parse(trend.last().first) ?: return null
        if (lastDate.isBefore(today.minusDays(7)) || lastDate.isAfter(today)) return null
        val dailyCalories = foodEntries
            .filter { it.kcal >= 0 }
            .mapNotNull { entry -> Schedule.parse(entry.dateIso)?.let { Schedule.iso(it) to entry.kcal } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, values) -> values.sum() }
        val loggedDays = trend.takeLast(14).count { dailyCalories.containsKey(it.first) }
        if (loggedDays < 10) return null
        val prior = tdee(profile)
        val estimate = adaptiveTdee(weights, dailyCalories, prior) ?: return null
        val low = (prior * 0.9f).roundToInt()
        val high = (prior * 1.1f).roundToInt()
        return (estimate.coerceIn(low, high) / 25f).roundToInt() * 25
    }

    /**
     * Calorie targets are rounded to the nearest 25 kcal for display, but
     * the fat-loss safety floor (1.1x BMR) must also hold *after* rounding:
     * rounding alone can land up to 12 kcal under a floor that was applied
     * only before it, and a floor that does not bind at the end is not one.
     */
    private fun roundedCalories(raw: Int, goal: Goal, bmr: Int): Int {
        val floor = (bmr * 1.1f).roundToInt()
        var calories = if (goal == Goal.FAT_LOSS) max(raw, floor) else raw
        calories = (calories / 25f).roundToInt() * 25
        if (goal == Goal.FAT_LOSS && calories < floor) calories += 25
        return calories
    }

    /**
     * Static nutrition with data-driven refinement (carbs absorb it). With
     * consistent logging and a recent trend, the measured expenditure
     * ([adaptiveExpenditure]) replaces the prior and the planned
     * deficit/surplus is applied to it — the step adjustment is deliberately
     * not stacked on top, because the trend is already inside the
     * measurement. Without enough logged data the older behaviour stands:
     * the prior plus the small ±100–150 kcal trend step.
     */
    fun adjustedNutrition(
        profile: UserProfile,
        weights: List<WeightEntry>,
        foodEntries: List<FoodEntry> = emptyList(),
        today: LocalDate = LocalDate.now(),
    ): NutritionPlan {
        val base = nutrition(profile)
        val expenditure = adaptiveExpenditure(profile, weights, foodEntries, today)
        if (expenditure != null) {
            val calories = roundedCalories(expenditure + base.deficit, profile.goal, base.bmr)
            val carbs = max(50, ((calories - base.proteinG * 4 - base.fatG * 9) / 4f).roundToInt())
            return base.copy(
                tdee = expenditure,
                calories = calories,
                carbsG = carbs,
                deficit = calories - expenditure,
            )
        }
        val adj = suggestedCalorieAdjustment(profile, weights)
        if (adj == 0) return base
        val calories = roundedCalories(base.calories + adj, profile.goal, base.bmr)
        val carbs = max(50, ((calories - base.proteinG * 4 - base.fatG * 9) / 4f).roundToInt())
        return base.copy(calories = calories, carbsG = carbs, deficit = calories - base.tdee)
    }

    /** Logged-nutrition adherence over a rolling window (see [nutritionSummary]). */
    data class NutritionSummary(
        val daysLogged: Int,
        /** Mean kcal per logged day (unlogged days never dilute the average). */
        val averageCalories: Int,
        /** Mean protein grams per logged day. */
        val averageProteinG: Int,
        /** Logged days whose protein reached the daily target. */
        val proteinTargetHitDays: Int,
        /** Logged days within ±10% of the calorie target. */
        val calorieTargetHitDays: Int,
        val calorieTarget: Int,
        val proteinTargetG: Int,
    )

    /**
     * Practical nutrition adherence (Phase 4): what was actually logged over
     * the last [windowDays] days, compared with the same refined targets the
     * Plan screen shows ([adjustedNutrition] with the same food entries, so
     * the two screens never disagree). Averages are per *logged* day — a day
     * with no entries is unknown, not zero — and the summary stays null until
     * at least one day in the window has a valid entry. Entries with negative
     * values (only possible via a hand-edited backup) are ignored. Guidance
     * only: food-log values are estimates, and this is not dietary advice.
     */
    fun nutritionSummary(
        profile: UserProfile,
        foodEntries: List<FoodEntry>,
        weights: List<WeightEntry>,
        today: LocalDate = LocalDate.now(),
        windowDays: Int = 14,
    ): NutritionSummary? {
        if (windowDays <= 0) return null
        val windowStart = today.minusDays(windowDays - 1L)
        val byDay = foodEntries
            .filter { it.kcal >= 0 && it.proteinG >= 0 }
            .mapNotNull { entry -> Schedule.parse(entry.dateIso)?.let { it to entry } }
            .filter { (date, _) -> !date.isBefore(windowStart) && !date.isAfter(today) }
            .groupBy { it.first }
        if (byDay.isEmpty()) return null
        val target = adjustedNutrition(profile, weights, foodEntries, today)
        val dailyCalories = byDay.values.map { day -> day.sumOf { it.second.kcal } }
        val dailyProtein = byDay.values.map { day -> day.sumOf { it.second.proteinG } }
        val calorieLow = target.calories * 0.9f
        val calorieHigh = target.calories * 1.1f
        return NutritionSummary(
            daysLogged = byDay.size,
            averageCalories = (dailyCalories.sum().toFloat() / dailyCalories.size).roundToInt(),
            averageProteinG = (dailyProtein.sum().toFloat() / dailyProtein.size).roundToInt(),
            proteinTargetHitDays = dailyProtein.count { it >= target.proteinG },
            calorieTargetHitDays = dailyCalories.count { it >= calorieLow && it <= calorieHigh },
            calorieTarget = target.calories,
            proteinTargetG = target.proteinG,
        )
    }

    /**
     * Practical per-meal protein guidance: the daily target spread evenly
     * over [meals] meals, rounded to the nearest 5 g. Deliberately coarse —
     * a single "about X g per meal" number, not a meal plan. Returns 0 for
     * non-positive inputs.
     */
    fun proteinPerMealG(proteinTargetG: Int, meals: Int = 3): Int {
        if (proteinTargetG <= 0 || meals <= 0) return 0
        val perMeal = proteinTargetG.toFloat() / meals
        return max(5, (perMeal / 5f).roundToInt() * 5)
    }

    // ---------------------------------------------------------------- readiness & cardio (Phase 5)

    /** What today's check-in changes about the session, in plain rules. */
    data class ReadinessAdvice(
        /** Extra reps in reserve suggested today (0, 1 or 2). */
        val rirBump: Int,
        val poorSleep: Boolean,
        val verySore: Boolean,
        val shortOnTime: Boolean,
        val jointPain: Boolean,
    )

    private const val POOR_SLEEP_MINUTES = 360 // under ~6 h asleep
    private const val VERY_SORE = 4 // on the 1..5 soreness scale

    /**
     * Deterministic readiness advice from one day's check-in. Poor sleep
     * (< 6 h) or high soreness (≥ 4/5) eases today's effort by +1 RIR each
     * (capped at +2): sets are finished with more in reserve, planned loads
     * unchanged — progression still belongs to the logged performance, this
     * only makes today gentler. Less time than the planned session means
     * short-on-time mode (see [shortSessionItems]). Null without a check-in.
     * Out-of-range stored values are clamped, never trusted.
     */
    fun readinessAdvice(entry: ReadinessEntry?, plannedMinutes: Int): ReadinessAdvice? {
        if (entry == null) return null
        val sleep = entry.sleepMinutes?.coerceIn(0, 24 * 60)
        val soreness = entry.soreness?.coerceIn(1, 5)
        val available = entry.availableMinutes?.coerceAtLeast(0)
        val poorSleep = sleep != null && sleep < POOR_SLEEP_MINUTES
        val verySore = soreness != null && soreness >= VERY_SORE
        val bump = (if (poorSleep) 1 else 0) + (if (verySore) 1 else 0)
        return ReadinessAdvice(
            rirBump = bump.coerceAtMost(2),
            poorSleep = poorSleep,
            verySore = verySore,
            shortOnTime = available != null && plannedMinutes > 0 && available < plannedMinutes,
            jointPain = entry.jointPain,
        )
    }

    /**
     * Session cost in minutes: the Planner's own estimate (warm-up/cool-down
     * free, cardio at face value, strength items by sets × (rest + 40 s)),
     * kept in one place so the planner's budget and the short-on-time trim
     * below can never disagree.
     */
    fun itemMinutes(item: ProgramItem): Float {
        if (item.role == ItemRole.WARMUP || item.role == ItemRole.COOLDOWN) return 0f
        if (item.role == ItemRole.CARDIO) return item.minutes.toFloat()
        return item.sets * (item.restSec + 40) / 60f + 1.2f
    }

    /**
     * Short-on-time session (Phase 5): drop optional work until the session
     * fits [availableMinutes], in the Planner's own drop order — trailing
     * CORE first, then ACCESSORY, then SECONDARY. MAIN lifts, warm-up,
     * cool-down and the cardio block always stay; if even those do not fit,
     * what remains is returned as-is (a short main-lift session still counts).
     */
    fun shortSessionItems(items: List<ProgramItem>, availableMinutes: Int): List<ProgramItem> {
        if (availableMinutes <= 0) return items
        val kept = items.toMutableList()
        var estimate = kept.sumOf { itemMinutes(it).toDouble() }.toFloat()
        for (role in listOf(ItemRole.CORE, ItemRole.ACCESSORY, ItemRole.SECONDARY)) {
            while (estimate > availableMinutes) {
                val index = kept.indexOfLast { it.role == role }
                if (index < 0) break
                estimate -= itemMinutes(kept.removeAt(index))
            }
            if (estimate <= availableMinutes) break
        }
        return kept
    }

    /**
     * Logged cardio minutes in the last [windowDays] days (today included).
     * Future-dated and non-positive entries are ignored; unlogged days are
     * simply absent from the total, never estimated.
     */
    fun cardioMinutesInWindow(
        entries: List<CardioEntry>,
        today: LocalDate = LocalDate.now(),
        windowDays: Int = 7,
    ): Int {
        if (windowDays <= 0) return 0
        val start = today.minusDays(windowDays - 1L)
        return entries
            .filter { it.minutes > 0 }
            .sumOf { entry ->
                val date = Schedule.parse(entry.dateIso) ?: return@sumOf 0
                if (!date.isBefore(start) && !date.isAfter(today)) entry.minutes else 0
            }
    }

    // ---------------------------------------------------------------- progression & records (Phase 6)

    /** One logged session for one exercise, distilled for charts/records. */
    data class ExercisePoint(
        val dateIso: String,
        /** Heaviest set load that session (0 for bodyweight work). */
        val topWeightKg: Float,
        /** Best estimated 1RM that session (0 when nothing was weighted). */
        val bestE1rmKg: Float,
        val totalReps: Int,
        val sessionVolumeKg: Float,
    )

    /**
     * Per-exercise progression: one point per logged session for
     * [exerciseId], oldest first, future-dated logs excluded. Only sessions
     * that actually logged sets for the exercise count.
     */
    fun exerciseProgression(
        workouts: List<WorkoutLog>,
        exerciseId: String,
        today: LocalDate = LocalDate.now(),
    ): List<ExercisePoint> {
        val dated = workouts
            .mapNotNull { log -> Schedule.parse(log.dateIso)?.let { it to log } }
            .filter { (date, _) -> !date.isAfter(today) }
            .sortedBy { it.first }
        return dated.mapNotNull { (date, log) ->
            val sets = log.sets.filter { it.exerciseId == exerciseId && it.reps > 0 }
            if (sets.isEmpty()) return@mapNotNull null
            ExercisePoint(
                dateIso = Schedule.iso(date),
                topWeightKg = sets.maxOfOrNull { it.weightKg } ?: 0f,
                bestE1rmKg = sets.maxOfOrNull { e1RM(it.weightKg, it.reps) } ?: 0f,
                totalReps = sets.sumOf { it.reps },
                sessionVolumeKg = sets.fold(0f) { acc, set -> acc + set.weightKg * set.reps },
            )
        }
    }

    /** All-time records for one exercise; first session achieving each max wins ties. */
    data class PersonalRecords(
        val heaviestKg: Float,
        val heaviestDateIso: String,
        val bestE1rmKg: Float,
        val bestE1rmDateIso: String,
    )

    /** Heaviest set and best e1RM across logged history; null when nothing was ever weighted. */
    fun personalRecords(
        workouts: List<WorkoutLog>,
        exerciseId: String,
        today: LocalDate = LocalDate.now(),
    ): PersonalRecords? {
        val points = exerciseProgression(workouts, exerciseId, today).filter { it.topWeightKg > 0f }
        if (points.isEmpty()) return null
        val heaviest = points.maxByOrNull { it.topWeightKg }!!
        val bestE1rm = points.maxByOrNull { it.bestE1rmKg }!!
        return PersonalRecords(
            heaviestKg = heaviest.topWeightKg,
            heaviestDateIso = heaviest.dateIso,
            bestE1rmKg = bestE1rm.bestE1rmKg,
            bestE1rmDateIso = bestE1rm.dateIso,
        )
    }

    /**
     * True when the most recent logged session set a new best e1RM (strictly
     * above every earlier session) — the PR flag in Progress. Needs at
     * least two weighted sessions; bodyweight-only history never flags.
     */
    fun latestSessionIsRecord(
        workouts: List<WorkoutLog>,
        exerciseId: String,
        today: LocalDate = LocalDate.now(),
    ): Boolean {
        val points = exerciseProgression(workouts, exerciseId, today).filter { it.bestE1rmKg > 0f }
        if (points.size < 2) return false
        val latest = points.last()
        return points.dropLast(1).all { latest.bestE1rmKg > it.bestE1rmKg }
    }

    // ---------------------------------------------------------------- training load

    enum class LoadBand { LOW, SWEET_SPOT, CAUTION, SPIKE }

    data class TrainingLoad(
        val acuteSets: Float,
        val chronicSets: Float,
        val ratio: Float,
        val band: LoadBand,
    )

    /**
     * Acute:chronic workload ratio from logged working sets (Gabbett 2016):
     * acute = sets in the last 7 days, chronic = mean weekly sets across the
     * last 28 days. Bands follow the sports-science literature: below 0.8 is
     * detraining territory, 0.8-1.3 the usual sweet spot, 1.3-1.5 caution,
     * above 1.5 a spike. This is a group-level pattern applied to set volume
     * as a load proxy — a trend to eyeball, never an injury prediction —
     * and it stays silent until at least two weeks of history exist.
     */
    fun trainingLoad(workouts: List<WorkoutLog>, today: LocalDate = LocalDate.now()): TrainingLoad? {
        if (workouts.isEmpty()) return null
        val dates = workouts.mapNotNull {
            runCatching { LocalDate.parse(it.dateIso) }.getOrNull()
        }
        val earliest = dates.minOrNull() ?: return null
        val spanDays = ChronoUnit.DAYS.between(earliest, today) + 1
        if (spanDays < 14) return null

        fun setsBetween(from: LocalDate, to: LocalDate): Float =
            workouts.sumOf { log ->
                val date = runCatching { LocalDate.parse(log.dateIso) }.getOrNull()
                    ?: return@sumOf 0
                if (!date.isBefore(from) && !date.isAfter(to)) log.sets.size else 0
            }.toFloat()

        val acute = setsBetween(today.minusDays(6), today)
        val weeksCovered = min(4, ((spanDays + 6) / 7).toInt()).coerceAtLeast(1)
        val chronic = setsBetween(today.minusDays(27), today) / weeksCovered
        if (chronic <= 0f) return null
        val ratio = acute / chronic
        val band = when {
            ratio < 0.8f -> LoadBand.LOW
            ratio <= 1.3f -> LoadBand.SWEET_SPOT
            ratio <= 1.5f -> LoadBand.CAUTION
            else -> LoadBand.SPIKE
        }
        return TrainingLoad(acute, chronic, ratio, band)
    }

    /**
     * In-session autoregulation: a set taken to failure (RIR 0) that also
     * missed the bottom of its rep range means the load is too heavy today,
     * so the next set starts one plate step lighter instead of grinding.
     * The person can always override it with the weight stepper.
     */
    fun autoregulatedNextWeight(
        currentKg: Float,
        reps: Int,
        repLow: Int,
        rir: Int?,
        stepKg: Float,
    ): Float {
        if (currentKg <= 0f || stepKg <= 0f) return currentKg
        val groundOut = (rir ?: 2) <= 0
        return if (groundOut && reps < repLow) max(stepKg, currentKg - stepKg) else currentKg
    }

    // ---------------------------------------------------------------- layoff

    /**
     * Suggested-load factor for the first session back after a layoff.
     *
     * The detraining literature (Bosquet et al. 2013, 103 studies; Mujika &
     * Padilla's reviews) finds maximal strength is largely preserved for
     * roughly the first four weeks without training, losses accelerate after
     * ~28 days, and adults over 65 lose about twice as much. Regaining is
     * typically about twice as fast as losing. These bands are therefore
     * deliberately mild — a coaching judgement for the *return* session, not
     * a measured percentage: up to three weeks back at the same load, then
     * roughly 8–25% off so the first sessions rebuild rhythm, with slightly
     * more off over 65. After the return session, the logged sets themselves
     * (double progression) decide how fast the load climbs back — the factor
     * is never compounded forward, and missed progressions are not back-filled.
     */
    fun layoffFactor(daysSinceLastTraining: Int, age: Int): Float {
        var factor = when {
            daysSinceLastTraining <= 21 -> 1f
            daysSinceLastTraining <= 35 -> 0.92f
            daysSinceLastTraining <= 70 -> 0.85f
            else -> 0.75f
        }
        if (age >= 65 && daysSinceLastTraining > 21) factor -= 0.05f
        return factor.coerceAtLeast(0.6f)
    }

    /** Days since the person last trained [exerciseId] (or trained at all), or null with no history. */
    fun daysSinceLastTraining(
        workouts: List<WorkoutLog>,
        today: LocalDate = LocalDate.now(),
        exerciseId: String? = null,
    ): Int? {
        val relevant = if (exerciseId == null) workouts else workouts.filter { log ->
            log.sets.any { it.exerciseId == exerciseId }
        }
        val last = (if (relevant.isEmpty()) workouts else relevant)
            .mapNotNull { runCatching { LocalDate.parse(it.dateIso) }.getOrNull() }
            .maxOrNull() ?: return null
        val days = ChronoUnit.DAYS.between(last, today).toInt()
        return days.coerceAtLeast(0)
    }

    // ---------------------------------------------------------------- swap

    /**
     * Sensible in-session substitutes for [original], best first: same movement
     * pattern (or its planned fallback), same primary muscle where possible,
     * equipment the person actually has, no clash with their limitations, and
     * nothing already in today's session. Alternatives that need *different*
     * equipment rank higher — the usual reason to swap mid-workout is that a
     * bench, rack or machine is taken — followed by movements the person has
     * trained before, whose loads are already known. Pure function; the
     * session screen owns the UI.
     */
    fun swapCandidates(
        original: ExerciseInfo,
        pool: List<ExerciseInfo>,
        profile: UserProfile,
        alreadyInSession: Set<String>,
        historyIds: Set<String>,
    ): List<ExerciseInfo> {
        val expectedLevel = when (profile.experience) {
            Experience.BEGINNER -> 0
            Experience.INTERMEDIATE -> 1
            Experience.ADVANCED -> 2
        }
        val primary = original.primaryMuscle
        val wantedPatterns = listOf(original.pattern) + original.pattern.fallbacks
        return pool
            .filter { info ->
                info.id != original.id &&
                    info.id !in alreadyInSession &&
                    (info.kind == Kind.STRENGTH || info.kind == Kind.CONDITIONING) &&
                    info.pattern in wantedPatterns &&
                    profile.equipment.has(info.equipment) &&
                    info.fits(profile.limitations) &&
                    !(profile.experience == Experience.BEGINNER && info.level.ordinal > 1)
            }
            .sortedByDescending { info ->
                var score = 0f
                if (info.pattern == original.pattern) score += 4f
                if (info.primaryMuscle == primary && primary.isNotBlank()) score += 3f
                if (info.equipment.toSet() != original.equipment.toSet()) score += 2f
                if (info.id in historyIds) score += 2f
                if (info.compound == original.compound) score += 1f
                if (info.level.ordinal == expectedLevel) score += 1f
                // Stable jitter, as in the planner, so ties break the same way every time.
                score + (((info.id.hashCode() * 17) and 0x7fffffff) % 100) / 400f
            }
            .take(5)
    }
}
