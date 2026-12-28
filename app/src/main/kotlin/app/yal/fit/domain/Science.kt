package app.yal.fit.domain

import app.yal.fit.data.CardioPlan
import app.yal.fit.data.Equip
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.data.Experience
import app.yal.fit.data.Goal
import app.yal.fit.data.BodyType
import app.yal.fit.data.Kind
import app.yal.fit.data.Limitation
import app.yal.fit.data.Metric
import app.yal.fit.data.NutritionPlan
import app.yal.fit.data.Outlook
import app.yal.fit.data.Pattern
import app.yal.fit.data.SetEntry
import app.yal.fit.data.SetType
import app.yal.fit.data.Sex
import app.yal.fit.data.UserProfile
import app.yal.fit.data.WeightEntry
import app.yal.fit.data.WorkoutLog
import java.time.LocalDate
import java.time.temporal.ChronoUnit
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
        var calories = tdee - deficit
        // Never drop below the resting rate plus a margin; crash diets cost muscle.
        if (profile.goal == Goal.FAT_LOSS) calories = max(calories, (bmr * 1.1f).roundToInt())
        calories = (calories / 25f).roundToInt() * 25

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
        fun round(kg: Float) = (max(step, (kg / step).roundToInt() * step))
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

    /** True when the person should talk to a doctor before starting. */
    /**
     * When it is worth asking a doctor before starting. Three or more painful
     * joints, an age where a check-up is sensible anyway, or a BMI well into the
     * range where hard training is worth a five minute conversation.
     */
    fun needsClearance(profile: UserProfile): Boolean =
        profile.age >= 65 || profile.limitations.size >= 3 || bmi(profile) >= 35f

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

    /**
     * Block-periodized weekly sets with optional autoregulation:
     * - Deload week (`week % blockWeeks == 0`): ~50% volume.
     * - Build weeks: ramps from base sets early in the block toward +1 set in
     *   the final build week(s) before the deload (MEV -> MAV -> MRV rhythm).
     * - Autoregulation: low readiness (<= 2) or high soreness trims 1 set.
     */
    fun setsForWeek(
        baseSets: Int,
        week: Int,
        experience: Experience,
        readinessScore: Int? = null,
        muscleFeedbackAdjustment: Int = 0,
    ): Int {
        if (isDeload(week, experience)) return max(1, (baseSets * 0.5f).roundToInt())
        val block = blockWeeks(experience)
        val buildWeeks = (block - 1).coerceAtLeast(1)
        val posInBlock = ((week - 1).coerceAtLeast(0) % block) + 1
        // Add +1 set in the final build week (for blocks with >= 3 build weeks, final 1-2 weeks).
        val ramp = if (buildWeeks >= 3 && posInBlock == buildWeeks) 1 else 0
        val readinessAdj = if (readinessScore != null && readinessScore <= 2) -1 else 0
        return (baseSets + ramp + readinessAdj + muscleFeedbackAdjustment).coerceIn(1, 6)
    }

    /**
     * Target RIR adjusted for block position and daily readiness:
     * deloads add +2 RIR (easy, crisp reps); low readiness adds +1 RIR buffer.
     */
    fun rirForWeek(
        baseRir: Int,
        week: Int,
        experience: Experience,
        readinessScore: Int? = null,
    ): Int {
        if (isDeload(week, experience)) return (baseRir + 2).coerceAtMost(4)
        val readinessAdj = if (readinessScore != null && readinessScore <= 2) 1 else 0
        return (baseRir + readinessAdj).coerceIn(0, 4)
    }

    /**
     * Per-muscle weekly set adjustment from post-session feedback (RP style):
     * - High soreness (3) or low joint comfort (1) -> -1 set.
     * - Low soreness (1) with comfortable joints (3) -> +1 set.
     * - Otherwise hold steady (0).
     */
    fun volumeAdjustment(feedback: List<app.yal.fit.data.MuscleFeedback>): Int {
        if (feedback.isEmpty()) return 0
        val avgSoreness = feedback.map { it.soreness }.average()
        val minJoint = feedback.minOf { it.jointComfort }
        return when {
            minJoint <= 1 || avgSoreness >= 2.5 -> -1
            avgSoreness <= 1.25 && minJoint >= 3 -> 1
            else -> 0
        }
    }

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

    /** Best estimated 1RM across logged working sets (0 when there are none). */
    fun bestE1RM(sets: List<SetEntry>): Float =
        sets.filter { it.type != SetType.WARMUP && it.weightKg > 0f && it.reps > 0 }
            .maxOfOrNull { e1RM(it.weightKg, it.reps) } ?: 0f

    enum class TargetReason { INCREASE_LOAD, PROGRESS_REPS, HOLD_TOO_HARD, STEP_DOWN, DELOAD, RE_ENTRY }

    data class NextTarget(
        val weightKg: Float,
        val targetReps: List<Int>,
        val reason: TargetReason,
    )

    /**
     * Full double-progression target from the last session's sets for one
     * exercise: suggests both the next working weight and per-set rep targets.
     *
     * - Ignores warm-up sets (`SetType.WARMUP`).
     * - Uses the modal working weight (ties broken by highest load) so mixed
     *   top/back-off sessions do not distort the progression gate.
     * - Holds progression and reduces load on re-entry after a 10+ day layoff
     *   (10% for 10-20 days, 20% for 21+ days).
     * - Deloads reduce volume (~50% via [setsForWeek]) while maintaining
     *   intensity (~95% of working load) to preserve neural adaptations.
     */
    fun nextTarget(
        lastSessionSets: List<SetEntry>,
        repLow: Int,
        repHigh: Int,
        targetRir: Int,
        stepKg: Float,
        deload: Boolean,
        daysSinceLastSession: Int? = null,
    ): NextTarget? {
        val usable = lastSessionSets.filter { it.type != SetType.WARMUP && it.weightKg > 0f && it.reps > 0 }
        if (usable.isEmpty()) return null

        val modalWeight = usable
            .groupingBy { it.weightKg }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<Float, Int>> { it.value }.thenByDescending { it.key })
            .first()
            .key
        val working = usable.filter { it.weightKg == modalWeight }
        val base = modalWeight
        val avgReps = working.sumOf { it.reps } / working.size.toFloat()
        val rirs = working.mapNotNull { it.rir }
        val avgRir = if (rirs.isEmpty()) null else rirs.sum() / rirs.size.toFloat()
        val allHitTop = working.all { it.reps >= repHigh }
        val tooHard = avgRir != null && avgRir < (targetRir - 1).coerceAtLeast(0).toFloat()

        fun roundToStep(kg: Float): Float = max(stepKg, (kg / stepKg).roundToInt() * stepKg)

        // Re-entry after an extended layoff takes priority over progression.
        if (daysSinceLastSession != null && daysSinceLastSession >= 10) {
            val factor = if (daysSinceLastSession >= 21) 0.80f else 0.90f
            return NextTarget(
                weightKg = roundToStep(base * factor),
                targetReps = List(working.size) { repLow },
                reason = TargetReason.RE_ENTRY,
            )
        }

        val (rawWeight, targetReps, reason) = when {
            avgReps < repLow && base > stepKg -> Triple(
                base - stepKg,
                List(working.size) { repLow },
                TargetReason.STEP_DOWN,
            )
            allHitTop && !tooHard -> Triple(
                base + stepKg,
                List(working.size) { repLow },
                TargetReason.INCREASE_LOAD,
            )
            tooHard -> Triple(
                base,
                working.map { it.reps.coerceIn(repLow, repHigh) },
                TargetReason.HOLD_TOO_HARD,
            )
            else -> {
                val sortedReps = working.map { it.reps.coerceIn(repLow, repHigh) }.toMutableList()
                val minIdx = sortedReps.indices.minByOrNull { sortedReps[it] } ?: 0
                if (sortedReps[minIdx] < repHigh) sortedReps[minIdx] = sortedReps[minIdx] + 1
                Triple(base, sortedReps, TargetReason.PROGRESS_REPS)
            }
        }

        if (deload) {
            // Maintain ~95% intensity while setsForWeek halves volume.
            return NextTarget(
                weightKg = roundToStep(base * 0.95f),
                targetReps = List(working.size) { repLow },
                reason = TargetReason.DELOAD,
            )
        }
        return NextTarget(roundToStep(rawWeight), targetReps, reason)
    }

    /**
     * Double progression weight suggestion from the last session's sets.
     * Delegates to [nextTarget] so all progression, deload, and re-entry
     * rules stay in one place.
     */
    fun nextWeight(
        lastSessionSets: List<SetEntry>,
        repLow: Int,
        repHigh: Int,
        targetRir: Int,
        stepKg: Float,
        deload: Boolean,
        daysSinceLastSession: Int? = null,
    ): Float? = nextTarget(
        lastSessionSets = lastSessionSets,
        repLow = repLow,
        repHigh = repHigh,
        targetRir = targetRir,
        stepKg = stepKg,
        deload = deload,
        daysSinceLastSession = daysSinceLastSession,
    )?.weightKg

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
     * Static nutrition refined by adaptive expenditure when enough food logs
     * exist, otherwise by the trend-based adjustment step (carbs absorb changes).
     */
    fun adjustedNutrition(
        profile: UserProfile,
        weights: List<WeightEntry>,
        dailyCalories: Map<String, Int> = emptyMap(),
    ): NutritionPlan {
        val base = nutrition(profile)
        val measuredTdee = if (dailyCalories.isNotEmpty()) {
            adaptiveTdee(weights, dailyCalories, base.tdee)
        } else {
            null
        }
        val calories = if (measuredTdee != null) {
            val deltaFromPrior = base.calories - base.tdee
            var updated = measuredTdee + deltaFromPrior
            if (profile.goal == Goal.FAT_LOSS) updated = max(updated, (base.bmr * 1.1f).roundToInt())
            (updated / 25f).roundToInt() * 25
        } else {
            val adj = suggestedCalorieAdjustment(profile, weights)
            if (adj == 0) return base
            var updated = base.calories + adj
            if (profile.goal == Goal.FAT_LOSS) updated = max(updated, (base.bmr * 1.1f).roundToInt())
            (updated / 25f).roundToInt() * 25
        }
        val effectiveTdee = measuredTdee ?: base.tdee
        val carbs = max(50, ((calories - base.proteinG * 4 - base.fatG * 9) / 4f).roundToInt())
        return base.copy(tdee = effectiveTdee, calories = calories, carbsG = carbs, deficit = calories - effectiveTdee)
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

        fun isHardSet(set: SetEntry): Boolean =
            set.type != SetType.WARMUP && (set.rir == null || set.rir <= 4)

        fun setsBetween(from: LocalDate, to: LocalDate): Float =
            workouts.sumOf { log ->
                val date = runCatching { LocalDate.parse(log.dateIso) }.getOrNull()
                    ?: return@sumOf 0
                if (!date.isBefore(from) && !date.isAfter(to)) log.sets.count(::isHardSet) else 0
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

    // ---------------------------------------------------------------- P2 helpers

    data class WarmupSet(val weightKg: Float, val reps: Int, val type: SetType = SetType.WARMUP)

    /**
     * Progressive warm-up sets scaled from the planned working weight.
     * Returns an empty list for bodyweight or very light loads where a ramp
     * would not be useful.
     */
    fun warmupSets(
        workingWeightKg: Float,
        barKg: Float = 20f,
        stepKg: Float = 2.5f,
    ): List<WarmupSet> {
        if (workingWeightKg <= 0f || workingWeightKg <= barKg * 1.2f) return emptyList()
        fun round(kg: Float): Float = max(barKg, (kg / stepKg).roundToInt() * stepKg)
        val ramp = listOf(
            barKg to 10,
            round(workingWeightKg * 0.50f) to 6,
            round(workingWeightKg * 0.70f) to 4,
            round(workingWeightKg * 0.85f) to 2,
        )
        return ramp
            .filter { (w, _) -> w < workingWeightKg }
            .distinctBy { it.first }
            .map { (w, r) -> WarmupSet(w, r) }
    }

    data class PlateBreakdown(
        val barKg: Float,
        /** Plates needed per side as (plateKg, count). */
        val perSide: List<Pair<Float, Int>>,
        val achievedKg: Float,
        val remainderKg: Float,
    )

    /**
     * Greedy per-side barbell plate calculator for a target total weight.
     */
    fun plateBreakdown(
        targetKg: Float,
        barKg: Float = 20f,
        availablePlates: List<Float> = listOf(25f, 20f, 15f, 10f, 5f, 2.5f, 1.25f),
    ): PlateBreakdown {
        if (targetKg <= barKg) {
            return PlateBreakdown(barKg, emptyList(), barKg, 0f)
        }
        var remainingPerSide = (targetKg - barKg) / 2f
        val used = mutableListOf<Pair<Float, Int>>()
        for (plate in availablePlates.sortedDescending()) {
            if (plate <= 0f || remainingPerSide + 1e-4f < plate) continue
            val count = ((remainingPerSide + 1e-4f) / plate).toInt()
            if (count > 0) {
                used += plate to count
                remainingPerSide -= count * plate
            }
        }
        val achieved = barKg + 2f * used.sumOf { (p, c) -> (p * c).toDouble() }.toFloat()
        return PlateBreakdown(
            barKg = barKg,
            perSide = used,
            achievedKg = achieved,
            remainderKg = max(0f, targetKg - achieved),
        )
    }
}
