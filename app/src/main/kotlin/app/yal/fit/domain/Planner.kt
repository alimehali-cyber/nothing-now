package app.yal.fit.domain

import app.yal.fit.data.DayPlan
import app.yal.fit.data.Equip
import app.yal.fit.data.EquipmentAccess
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.data.Experience
import app.yal.fit.data.Focus
import app.yal.fit.data.Goal
import app.yal.fit.data.ItemRole
import app.yal.fit.data.Kind
import app.yal.fit.data.Level
import app.yal.fit.data.Library
import app.yal.fit.data.Pattern
import app.yal.fit.data.Program
import app.yal.fit.data.ProgramItem
import app.yal.fit.data.SetEntry
import app.yal.fit.data.Split
import app.yal.fit.data.UserProfile
import app.yal.fit.data.VolumeRow
import app.yal.fit.data.WorkoutLog
import app.yal.fit.data.fallbacks
import app.yal.fit.data.fits
import app.yal.fit.data.has
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Builds a rolling, open-ended plan from what the person told us.
 *
 * The rules are boring on purpose: pick a split that fits the weekdays the
 * person actually chose, cover the movement patterns in a stable order, put
 * the hardest work first, and keep the weekly sets per muscle inside a known
 * range. There is no last week: blocks of building repeat with a deload at
 * the end of each (see Science.blockWeeks), and progression comes from the
 * logged sessions, so week 40 works exactly like week 4. Nothing here guesses
 * how strong someone is; the first two weeks are there to calibrate weights.
 */
class Planner(private val library: Library) {

    private data class Slot(
        val pattern: Pattern,
        val role: ItemRole,
        val required: Boolean = true,
    )

    private data class DayTemplate(val key: String, val focus: Focus, val slots: List<Slot>)

    /**
     * Builds the plan. [history] (when supplied by the caller) seeds the
     * recent-exposure counts: exercises trained in the last 14 days score
     * lower, so a rebuilt plan rotates away from movements already stressed
     * this fortnight instead of repeating the selections blindly. The seed
     * is capped at 2 sessions per exercise, so it nudges variety without
     * ever excluding a needed movement. Repeatedly skipped exercises (the
     * 90-day skip counts below) are penalised the same way.
     */
    fun plan(
        profile: UserProfile,
        startIso: String,
        history: List<WorkoutLog> = emptyList(),
        today: LocalDate = LocalDate.now(),
    ): Program {
        val pool = pool(profile)
        val templates = templates(profile)
        val used = HashMap<String, Int>()
        val windowStart = today.minusDays(13)
        for (log in history) {
            val date = Schedule.parse(log.dateIso) ?: continue
            if (date.isBefore(windowStart) || date.isAfter(today)) continue
            for (exerciseId in log.sets.map { it.exerciseId }.distinct()) {
                used[exerciseId] = minOf(2, (used[exerciseId] ?: 0) + 1)
            }
        }
        // Learned skips (personalisation): exercises the person keeps
        // skipping in sessions score lower for the next plan — counted once
        // per session over a rolling 90 days, so changing circumstances
        // rehabilitate an exercise instead of banning it forever. This is a
        // strong score penalty, not a hard exclusion: if it is the only
        // option for a pattern it can still be programmed.
        val skipWindowStart = today.minusDays(89)
        val skipCounts = HashMap<String, Int>()
        for (log in history) {
            val date = Schedule.parse(log.dateIso) ?: continue
            if (date.isBefore(skipWindowStart) || date.isAfter(today)) continue
            for (exerciseId in log.skippedExerciseIds.distinct()) {
                skipCounts[exerciseId] = (skipCounts[exerciseId] ?: 0) + 1
            }
        }
        // Exercises whose most recent logged session (within the rolling
        // 28 days) was ground out get a more conservative prescription.
        val struggling = strugglingExercises(history, today)
        // Effective volume already planned across the week, so selection can
        // favour muscles that are still under-covered (see score()).
        val plannedVolume = HashMap<String, Float>()
        val days = templates.mapIndexed { index, template ->
            buildDay(profile, pool, template, index, used, plannedVolume, struggling, skipCounts)
        }
        val topped = topUp(profile, pool, days, used, struggling, skipCounts)
        val volume = volume(profile, topped)
        val cardioClips = library.all.filter { it.kind == Kind.CARDIO && profile.equipment.has(it.equipment) && it.fits(profile.limitations) }
        val chosenDays = profile.effectiveTrainingDays()
        return Program(
            createdAt = System.currentTimeMillis(),
            startDateIso = startIso,
            weeks = 0, // open-ended: no final week, blocks repeat indefinitely
            split = splitFor(chosenDays.size),
            trainingDays = chosenDays,
            sessionTimes = chosenDays.associateWith { offset ->
                profile.trainingTimeByDay[offset]?.coerceIn(0, 23 * 60 + 30) ?: Schedule.DEFAULT_TIME_MINUTES
            },
            days = topped,
            volume = volume,
            nutrition = Science.nutrition(profile),
            cardio = Science.cardio(profile, cardioClips),
            outlook = Science.outlook(profile),
            deloadWeeks = Science.deloadWeeks(profile.experience),
            goal = profile.goal,
            experience = profile.experience,
        )
    }

    /**
     * Exercises whose latest logged session in the last 28 days was ground
     * out: at least two RIR-reported sets averaging under 1 rep in reserve.
     * Only the latest session counts, so one bad day followed by a better
     * session clears the flag.
     */
    private fun strugglingExercises(history: List<WorkoutLog>, today: LocalDate): Set<String> {
        val windowStart = today.minusDays(27)
        val latestByExercise = HashMap<String, List<SetEntry>>()
        val dated = history.mapNotNull { log -> Schedule.parse(log.dateIso)?.let { it to log } }
            .filter { (date, _) -> !date.isBefore(windowStart) && !date.isAfter(today) }
            .sortedBy { it.first }
        for ((_, log) in dated) {
            val byExercise = log.sets
                .filter { it.weightKg > 0f && it.reps > 0 }
                .groupBy { it.exerciseId }
            for ((exerciseId, sets) in byExercise) {
                latestByExercise[exerciseId] = sets
            }
        }
        return latestByExercise.filterValues { sets ->
            val rirs = sets.mapNotNull { it.rir }
            rirs.size >= 2 && rirs.sum().toFloat() / rirs.size < 1f
        }.keys
    }

    // ------------------------------------------------------------ what is usable

    private fun pool(profile: UserProfile): List<ExerciseInfo> = library.all.filter { info ->
        info.kind != Kind.MOBILITY &&
            info.id !in profile.excludedExerciseIds &&
            profile.equipment.has(info.equipment) &&
            info.fits(profile.limitations) &&
            !(profile.experience == Experience.BEGINNER && info.level == app.yal.fit.data.Level.ADVANCED)
    }

    private fun mobility(profile: UserProfile): List<ExerciseInfo> = library.all.filter { info ->
        info.kind == Kind.MOBILITY && profile.equipment.has(info.equipment) && info.fits(profile.limitations)
    }

    private fun splitFor(days: Int): Split = when (days) {
        1 -> Split.FULL_BODY_1
        2 -> Split.FULL_BODY_2
        3 -> Split.FULL_BODY_3
        4 -> Split.UPPER_LOWER
        5 -> Split.UPPER_LOWER_PPL
        6 -> Split.PPL_X2
        7 -> Split.PPL_X2_FULL
        // Defensive: an empty choice falls back to the spaced 3-day default.
        else -> Split.FULL_BODY_3
    }

    // ------------------------------------------------------------ templates

    private fun templates(profile: UserProfile): List<DayTemplate> {
        val days = profile.effectiveTrainingDays().size.coerceIn(1, 7)
        // One weekly session has to cover everything in a single visit.
        val fullSingle = DayTemplate(
            "A", Focus.FULL_BODY, listOf(
                Slot(Pattern.SQUAT, ItemRole.MAIN),
                Slot(Pattern.H_PUSH, ItemRole.MAIN),
                Slot(Pattern.V_PULL, ItemRole.MAIN),
                Slot(Pattern.HINGE, ItemRole.SECONDARY),
                Slot(Pattern.LUNGE, ItemRole.SECONDARY),
                Slot(Pattern.H_PULL, ItemRole.ACCESSORY),
                Slot(Pattern.LAT_RAISE, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.BICEPS, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.TRICEPS, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.CALVES, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.CORE_ANTI_EXT, ItemRole.CORE, required = false),
            ),
        )
        val fullA = DayTemplate(
            "A", Focus.FULL_BODY, listOf(
                Slot(Pattern.SQUAT, ItemRole.MAIN),
                Slot(Pattern.H_PUSH, ItemRole.MAIN),
                Slot(Pattern.V_PULL, ItemRole.MAIN),
                Slot(Pattern.HINGE, ItemRole.SECONDARY),
                Slot(Pattern.CORE_ANTI_EXT, ItemRole.CORE, required = false),
                Slot(Pattern.LAT_RAISE, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.CALVES, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.TRICEPS, ItemRole.ACCESSORY, required = false),
            ),
        )
        val fullB = DayTemplate(
            "B", Focus.FULL_BODY, listOf(
                Slot(Pattern.HINGE, ItemRole.MAIN),
                Slot(Pattern.H_PUSH, ItemRole.MAIN),
                Slot(Pattern.H_PULL, ItemRole.MAIN),
                Slot(Pattern.LUNGE, ItemRole.SECONDARY),
                Slot(Pattern.CORE_FLEX, ItemRole.CORE, required = false),
                Slot(Pattern.REAR_DELT, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.BICEPS, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.CALVES, ItemRole.ACCESSORY, required = false),
            ),
        )
        val fullC = DayTemplate(
            "C", Focus.FULL_BODY, listOf(
                Slot(Pattern.LUNGE, ItemRole.MAIN),
                Slot(Pattern.V_PUSH, ItemRole.MAIN),
                Slot(Pattern.V_PULL, ItemRole.MAIN),
                Slot(Pattern.SQUAT, ItemRole.SECONDARY),
                Slot(Pattern.CORE_ANTI_ROT, ItemRole.CORE, required = false),
                Slot(Pattern.HIP_ABDUCT, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.TRICEPS, ItemRole.ACCESSORY, required = false),
            ),
        )
        val upperA = DayTemplate(
            "A", Focus.UPPER, listOf(
                Slot(Pattern.H_PUSH, ItemRole.MAIN),
                Slot(Pattern.V_PULL, ItemRole.MAIN),
                Slot(Pattern.V_PUSH, ItemRole.SECONDARY),
                Slot(Pattern.H_PULL, ItemRole.ACCESSORY),
                Slot(Pattern.LAT_RAISE, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.TRICEPS, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.BICEPS, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.REAR_DELT, ItemRole.ACCESSORY, required = false),
            ),
        )
        val upperB = DayTemplate(
            "B", Focus.UPPER, listOf(
                Slot(Pattern.V_PULL, ItemRole.MAIN),
                Slot(Pattern.H_PUSH, ItemRole.MAIN),
                Slot(Pattern.H_PULL, ItemRole.SECONDARY),
                Slot(Pattern.V_PUSH, ItemRole.ACCESSORY),
                Slot(Pattern.REAR_DELT, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.BICEPS, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.TRICEPS, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.SHRUG, ItemRole.ACCESSORY, required = false),
            ),
        )
        val lowerA = DayTemplate(
            "A", Focus.LOWER, listOf(
                Slot(Pattern.SQUAT, ItemRole.MAIN),
                Slot(Pattern.HINGE, ItemRole.SECONDARY),
                Slot(Pattern.LUNGE, ItemRole.ACCESSORY),
                Slot(Pattern.HAM_CURL, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.CALVES, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.HIP_ABDUCT, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.CORE_ANTI_EXT, ItemRole.CORE, required = false),
            ),
        )
        val lowerB = DayTemplate(
            "B", Focus.LOWER, listOf(
                Slot(Pattern.HINGE, ItemRole.MAIN),
                Slot(Pattern.SQUAT, ItemRole.SECONDARY),
                Slot(Pattern.QUAD_ISO, ItemRole.ACCESSORY),
                Slot(Pattern.HAM_CURL, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.CALVES, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.CORE_ANTI_ROT, ItemRole.CORE, required = false),
                Slot(Pattern.HIP_ABDUCT, ItemRole.ACCESSORY, required = false),
            ),
        )
        val pushA = DayTemplate(
            "A", Focus.PUSH, listOf(
                Slot(Pattern.H_PUSH, ItemRole.MAIN),
                Slot(Pattern.V_PUSH, ItemRole.MAIN),
                Slot(Pattern.LAT_RAISE, ItemRole.ACCESSORY),
                Slot(Pattern.TRICEPS, ItemRole.ACCESSORY),
                Slot(Pattern.CORE_ANTI_EXT, ItemRole.CORE, required = false),
            ),
        )
        val pushB = DayTemplate(
            "B", Focus.PUSH, listOf(
                Slot(Pattern.V_PUSH, ItemRole.MAIN),
                Slot(Pattern.H_PUSH, ItemRole.SECONDARY),
                Slot(Pattern.LAT_RAISE, ItemRole.ACCESSORY),
                Slot(Pattern.TRICEPS, ItemRole.ACCESSORY, required = false),
                Slot(Pattern.CORE_LATERAL, ItemRole.CORE, required = false),
            ),
        )
        val pullA = DayTemplate(
            "A", Focus.PULL, listOf(
                Slot(Pattern.V_PULL, ItemRole.MAIN),
                Slot(Pattern.H_PULL, ItemRole.SECONDARY),
                Slot(Pattern.REAR_DELT, ItemRole.ACCESSORY),
                Slot(Pattern.BICEPS, ItemRole.ACCESSORY),
                Slot(Pattern.CORE_ANTI_ROT, ItemRole.CORE, required = false),
            ),
        )
        val pullB = DayTemplate(
            "B", Focus.PULL, listOf(
                Slot(Pattern.H_PULL, ItemRole.MAIN),
                Slot(Pattern.V_PULL, ItemRole.SECONDARY),
                Slot(Pattern.REAR_DELT, ItemRole.ACCESSORY),
                Slot(Pattern.BICEPS, ItemRole.ACCESSORY),
                Slot(Pattern.SHRUG, ItemRole.ACCESSORY, required = false),
            ),
        )
        return when (days) {
            1 -> listOf(fullSingle)
            2 -> listOf(fullA, fullB)
            3 -> listOf(fullA, fullB, fullC)
            4 -> listOf(upperA, lowerA, upperB, lowerB)
            5 -> listOf(upperA, lowerA, pushA, pullA, lowerB.copy(key = "C", focus = Focus.LEGS))
            6 -> listOf(
                pushA, pullA, lowerA.copy(key = "A").copy(focus = Focus.LEGS),
                pushB, pullB, lowerB.copy(key = "B").copy(focus = Focus.LEGS),
            )
            // Seven days: push/pull/legs twice plus one full-body day. The UI
            // warns that this leaves no rest day; the split still alternates
            // focus so no muscle is hit hard two days running.
            else -> listOf(
                pushA, pullA, lowerA.copy(key = "A").copy(focus = Focus.LEGS),
                pushB, pullB, lowerB.copy(key = "B").copy(focus = Focus.LEGS),
                fullC.copy(key = "C"),
            )
        }
    }

    // ------------------------------------------------------------ picking work

    private fun candidates(pattern: Pattern, pool: List<ExerciseInfo>, role: ItemRole): List<ExerciseInfo> {
        val strengthOnly = role in setOf(ItemRole.MAIN, ItemRole.SECONDARY, ItemRole.ACCESSORY, ItemRole.CORE)
        fun of(p: Pattern) = pool.filter { it.pattern == p }
        val direct = of(pattern)
        if (direct.isNotEmpty() || !strengthOnly) {
            return if (strengthOnly) direct.filter { it.kind == Kind.STRENGTH || it.kind == Kind.CONDITIONING } else direct
        }
        val alternatives = pattern.fallbacks.flatMap { of(it) }
        return if (strengthOnly) alternatives.filter { it.kind == Kind.STRENGTH || it.kind == Kind.CONDITIONING } else alternatives
    }

    private fun score(
        info: ExerciseInfo,
        slot: Slot,
        profile: UserProfile,
        used: Map<String, Int>,
        plannedVolume: Map<String, Float> = emptyMap(),
        skips: Map<String, Int> = emptyMap(),
    ): Float {
        var score = 0f
        val expected = when (profile.experience) {
            Experience.BEGINNER -> 0
            Experience.INTERMEDIATE -> 1
            Experience.ADVANCED -> 2
        }
        val diff = info.level.ordinal - expected
        score += when (diff) {
            -2 -> -4f
            -1 -> if (profile.experience == Experience.BEGINNER) 1f else -1f
            0 -> 4f
            1 -> if (profile.experience == Experience.BEGINNER) -1f else 1.5f
            else -> -3f
        }
        if (info.compound && slot.role == ItemRole.MAIN) score += 3f
        if (info.compound && slot.role == ItemRole.SECONDARY) score += 1.5f
        if (!info.compound && slot.role == ItemRole.MAIN) score -= 2f
        score -= (used[info.id] ?: 0) * 3.5f
        // Learned skip penalty: up to −6 for repeated skips, plus a further
        // −4 once an exercise has been skipped three or more times.
        val skipCount = skips[info.id] ?: 0
        score -= minOf(3, skipCount) * 2f
        if (skipCount >= 3) score -= 4f
        score += when (profile.equipment) {
            EquipmentAccess.GYM -> when {
                Equip.BARBELL in info.equipment -> 2f
                Equip.MACHINE in info.equipment -> 1.5f
                Equip.CABLE in info.equipment -> 1.2f
                Equip.DUMBBELL in info.equipment -> 0.8f
                else -> 0f
            }
            EquipmentAccess.HOME -> when {
                Equip.DUMBBELL in info.equipment -> 2f
                Equip.BAND in info.equipment -> 1.2f
                else -> 0.5f
            }
            EquipmentAccess.BODYWEIGHT -> 1f
        }
        // Goal effectiveness: small, role-aware nudges on top of the level,
        // compound and equipment terms above — never enough on their own to
        // override a level mismatch or missing kit.
        score += when (profile.goal) {
            Goal.STRENGTH -> if (info.compound) 1f else 0f
            Goal.MUSCLE -> if (info.compound && slot.role in setOf(ItemRole.MAIN, ItemRole.SECONDARY)) 0.5f else 0f
            Goal.FAT_LOSS -> when {
                info.kind == Kind.CONDITIONING -> 1.5f
                info.compound -> 0.5f
                else -> 0f
            }
            Goal.ENDURANCE -> when {
                info.kind == Kind.CONDITIONING -> 1.5f
                info.isometric -> 0.5f
                else -> 0f
            }
            Goal.HEALTH -> if (info.level == Level.BEGINNER) 0.5f else 0f
        }
        // Muscle-coverage deficit: favour exercises whose primary muscle is
        // still under-covered in the plan built so far, and ease off muscles
        // already at or beyond the useful maximum.
        val landmarks = Science.landmarks(profile.experience)
        val planned = plannedVolume[info.primaryMuscle] ?: 0f
        score += when {
            planned < landmarks.minimum -> 2.5f * (1f - planned / landmarks.minimum)
            planned < landmarks.targetLow -> 1.25f
            planned <= landmarks.targetHigh -> 0.25f
            planned <= landmarks.maximum -> -1.25f
            else -> -2.5f
        }
        // A tiny stable jitter keeps the picks from repeating in a boring way
        // without making the plan different every time it is rebuilt.
        score += ((info.id.hashCode() * 31 + slot.pattern.ordinal * 17) and 0x7fffffff) % 100 / 260f
        return score
    }

    private fun choose(
        slot: Slot,
        pool: List<ExerciseInfo>,
        profile: UserProfile,
        used: MutableMap<String, Int>,
        banned: Set<String>,
        plannedVolume: Map<String, Float> = emptyMap(),
        skips: Map<String, Int> = emptyMap(),
    ): ExerciseInfo? {
        val options = candidates(slot.pattern, pool, slot.role).filter { it.id !in banned }
        if (options.isEmpty()) return null
        val best = options.maxByOrNull { score(it, slot, profile, used, plannedVolume, skips) } ?: return null
        // Permanent substitute: if the person set one for the winning pick
        // and it is itself a valid candidate for this slot (right patterns,
        // kit, limitations — the pool already enforces those), program it
        // instead and charge the usage count to the substitute.
        val substituteId = profile.exerciseSubstitutes[best.id]
        val substitute = substituteId
            ?.takeIf { it != best.id }
            ?.let { id -> options.firstOrNull { it.id == id } }
        if (substitute != null) {
            used[substitute.id] = (used[substitute.id] ?: 0) + 1
            return substitute
        }
        used[best.id] = (used[best.id] ?: 0) + 1
        return best
    }

    // ------------------------------------------------------------ building a day

    private fun buildDay(
        profile: UserProfile,
        pool: List<ExerciseInfo>,
        template: DayTemplate,
        index: Int,
        used: MutableMap<String, Int>,
        plannedVolume: MutableMap<String, Float>,
        struggling: Set<String>,
        skips: Map<String, Int>,
    ): DayPlan {
        val mobilityPool = mobility(profile)
        val items = mutableListOf<ProgramItem>()
        val dayIds = mutableSetOf<String>()

        // Warm-up: two mobility drills that fit the day.
        val warmupPatterns = when (template.focus) {
            Focus.LOWER, Focus.LEGS -> listOf("worlds-greatest-stretch", "leg-swings-front-to-back", "hip-circles", "cat-camel")
            Focus.UPPER, Focus.PUSH -> listOf("arm-circles-front-back", "quadruped-thoracic-rotation", "band-shoulder-dislocates", "cat-camel")
            Focus.PULL -> listOf("band-shoulder-dislocates", "arm-circles-front-back", "cat-camel", "quadruped-thoracic-rotation")
            Focus.FULL_BODY -> listOf("worlds-greatest-stretch", "arm-circles-front-back", "cat-camel", "hip-circles")
        }
        val rotated = warmupPatterns.drop(index % 2) + warmupPatterns.take(index % 2)
        rotated.take(2).forEach { id ->
            mobilityPool.firstOrNull { it.id == id }?.let {
                items += ProgramItem(it.id, ItemRole.WARMUP, 1, 30, 45, 0, 0)
                dayIds += it.id
            }
        }

        val budget = profile.minutesPerSession - 8 - 3 // warm-up and cool-down
        var estimate = 6f

        // Cardio at the end earns its place in fat loss and health plans.
        val wantsCardio = profile.goal == Goal.FAT_LOSS || profile.goal == Goal.HEALTH || profile.goal == Goal.ENDURANCE
        var cardioItem: ProgramItem? = null

        for (slot in template.slots) {
            if (estimate > budget) break
            val pick = choose(slot, pool, profile, used, dayIds, plannedVolume, skips) ?: continue
            val item = prescribe(profile, pick, slot.role, struggling)
            val cost = cost(item)
            if (slot.required || estimate + cost <= budget) {
                items += item
                dayIds += pick.id
                estimate += cost
                for (contribution in Science.volumeContributions(pick, item.sets.toFloat())) {
                    plannedVolume[contribution.muscle] =
                        (plannedVolume[contribution.muscle] ?: 0f) + contribution.effectiveSets
                }
            } else {
                // Not needed and does not fit: put the pick back in the bag.
                used[pick.id] = maxOf(0, (used[pick.id] ?: 1) - 1)
            }
        }
        if (wantsCardio) {
            val cardioPool = pool.filter { it.kind == Kind.CARDIO || it.pattern == Pattern.CONDITIONING }
            val pick = cardioPool
                .filter { it.id !in dayIds }
                .maxByOrNull { ((it.id.hashCode() * 13 + index * 7) and 0x7fffffff) % 100 }
            if (pick != null) {
                val minutes = when (profile.goal) {
                    Goal.ENDURANCE -> 20
                    Goal.FAT_LOSS -> 12
                    else -> 10
                }
                cardioItem = ProgramItem(pick.id, ItemRole.CARDIO, 1, 0, 0, 0, 0, minutes)
            }
        }

        // A very short session cannot hold all the required work: drop the
        // optional frames of the session, keeping the main lifts untouched.
        val removable = listOf(ItemRole.CORE, ItemRole.ACCESSORY, ItemRole.SECONDARY)
        for (role in removable) {
            while (estimate > budget && items.any { it.role == role }) {
                val drop = items.lastOrNull { it.role == role } ?: break
                items.remove(drop)
                estimate -= cost(drop)
                library.find(drop.exerciseId)?.let { droppedInfo ->
                    for (contribution in Science.volumeContributions(droppedInfo, drop.sets.toFloat())) {
                        plannedVolume[contribution.muscle] =
                            (plannedVolume[contribution.muscle] ?: 0f) - contribution.effectiveSets
                    }
                }
            }
        }

        // Cool-down: one stretch that is not already in the warm-up.
        mobilityPool.filter { it.id !in dayIds }.drop(index % 3).firstOrNull()?.let {
            items += ProgramItem(it.id, ItemRole.COOLDOWN, 1, 30, 45, 0, 0)
        }

        cardioItem?.let { items += it }

        return DayPlan(
            index = index,
            key = template.key,
            focus = template.focus,
            items = items,
            minutes = estimate.roundToInt() + (cardioItem?.minutes ?: 0),
        )
    }

    private fun cost(item: ProgramItem): Float {
        if (item.role == ItemRole.WARMUP || item.role == ItemRole.COOLDOWN) return 0f
        if (item.role == ItemRole.CARDIO) return item.minutes.toFloat()
        return item.sets * (item.restSec + 40) / 60f + 1.2f
    }

    private fun prescribe(
        profile: UserProfile,
        info: ExerciseInfo,
        role: ItemRole,
        struggling: Set<String> = emptySet(),
    ): ProgramItem {
        if (role == ItemRole.WARMUP || role == ItemRole.COOLDOWN) {
            return ProgramItem(info.id, role, 1, 30, 45, 0, 0)
        }
        if (info.isometric) {
            val (low, high) = when (profile.goal) {
                Goal.STRENGTH, Goal.MUSCLE -> 30 to 45
                else -> 25 to 40
            }
            return ProgramItem(info.id, role, 3, low, high, Science.restSeconds(60, profile.age), 1)
        }
        val beginner = profile.experience == Experience.BEGINNER
        val data = when (profile.goal) {
            Goal.MUSCLE -> when (role) {
                ItemRole.MAIN -> Triple(if (beginner) 3 else 4, 6 to 10, 150)
                ItemRole.SECONDARY -> Triple(3, 8 to 12, 120)
                ItemRole.ACCESSORY -> Triple(3, 10 to 15, 90)
                else -> Triple(3, 10 to 15, 60)
            }
            Goal.STRENGTH -> when (role) {
                ItemRole.MAIN -> Triple(if (beginner) 4 else 5, 3 to 5, 180)
                ItemRole.SECONDARY -> Triple(3, 5 to 8, 150)
                ItemRole.ACCESSORY -> Triple(3, 8 to 12, 90)
                else -> Triple(3, 8 to 12, 60)
            }
            Goal.FAT_LOSS -> when (role) {
                ItemRole.MAIN -> Triple(3, 6 to 10, 120)
                ItemRole.SECONDARY -> Triple(3, 10 to 15, 75)
                ItemRole.ACCESSORY -> Triple(3, 12 to 15, 60)
                else -> Triple(3, 12 to 20, 45)
            }
            Goal.HEALTH -> when (role) {
                ItemRole.MAIN -> Triple(3, 8 to 12, 120)
                ItemRole.SECONDARY -> Triple(2, 10 to 15, 90)
                ItemRole.ACCESSORY -> Triple(2, 12 to 15, 60)
                else -> Triple(2, 12 to 20, 45)
            }
            Goal.ENDURANCE -> when (role) {
                ItemRole.MAIN -> Triple(3, 10 to 15, 90)
                ItemRole.SECONDARY -> Triple(3, 12 to 20, 60)
                ItemRole.ACCESSORY -> Triple(2, 15 to 20, 45)
                else -> Triple(2, 15 to 20, 45)
            }
        }
        val (sets, range, rest) = data
        val rir = when (profile.goal) {
            Goal.MUSCLE -> if (role == ItemRole.MAIN) 2 else 1
            Goal.STRENGTH -> if (role == ItemRole.MAIN) 2 else 2
            Goal.FAT_LOSS -> 2
            Goal.HEALTH -> 3
            Goal.ENDURANCE -> 2
        }
        // Exercise-type and history adjustments on top of the goal/role base:
        // advanced muscle trainees earn one extra main-lift set; unilateral
        // work gets longer rests for switching sides and setup; an exercise
        // whose last logged session was ground out drops a set, leaves an
        // extra rep in reserve and rests longer.
        var adjustedSets = sets
        var adjustedRestBase = rest
        var adjustedRir = rir
        if (profile.experience == Experience.ADVANCED && profile.goal == Goal.MUSCLE && role == ItemRole.MAIN) {
            adjustedSets += 1
        }
        if (info.unilateral && role in setOf(ItemRole.MAIN, ItemRole.SECONDARY, ItemRole.ACCESSORY)) {
            adjustedRestBase += 30
        }
        if (info.id in struggling) {
            adjustedSets = maxOf(2, adjustedSets - 1)
            adjustedRir += 1
            adjustedRestBase += 30
        }
        val adjustedRest = Science.restSeconds(adjustedRestBase, profile.age)
        return ProgramItem(
            exerciseId = info.id,
            role = role,
            sets = adjustedSets.coerceAtMost(5),
            repLow = range.first,
            repHigh = range.second,
            restSec = adjustedRest,
            rir = adjustedRir,
        )
    }

    // ------------------------------------------------------------ volume

    private fun volume(profile: UserProfile, days: List<DayPlan>): List<VolumeRow> {
        val landmarks = Science.landmarks(profile.experience)
        // Planned volume uses the same direct/indirect accounting as logged
        // volume (Science.volumeContributions), so the plan chart and the
        // progress chart are comparable instead of two different currencies.
        val direct = HashMap<String, Float>()
        val indirect = HashMap<String, Float>()
        for (day in days) for (item in day.items) {
            if (item.role == ItemRole.WARMUP || item.role == ItemRole.COOLDOWN) continue
            if (item.role == ItemRole.CARDIO) continue
            val info = library.find(item.exerciseId) ?: continue
            if (info.kind != Kind.STRENGTH && info.kind != Kind.CONDITIONING) continue
            for (contribution in Science.volumeContributions(info, item.sets.toFloat())) {
                direct[contribution.muscle] = (direct[contribution.muscle] ?: 0f) + contribution.directSets
                indirect[contribution.muscle] = (indirect[contribution.muscle] ?: 0f) + contribution.indirectSets
            }
        }
        val muscles = (direct.keys + indirect.keys).toSet()
        return muscles.mapNotNull { muscle ->
            val directSets = direct[muscle] ?: 0f
            val indirectSets = indirect[muscle] ?: 0f
            val effective = directSets + indirectSets
            if (effective < 2f) {
                null
            } else {
                VolumeRow(
                    muscle = muscle,
                    sets = effective,
                    minRecommended = landmarks.minimum,
                    maxUseful = landmarks.maximum,
                    directSets = directSets,
                    indirectSets = indirectSets,
                )
            }
        }.sortedByDescending { it.sets }
    }

    /**
     * One gentle pass: if a main muscle group ends up under the minimum that is
     * worth training, add one small exercise for it where the session has room.
     */
    private fun topUp(
        profile: UserProfile,
        pool: List<ExerciseInfo>,
        days: List<DayPlan>,
        used: MutableMap<String, Int>,
        struggling: Set<String> = emptySet(),
        skips: Map<String, Int> = emptyMap(),
    ): List<DayPlan> {
        val important = listOf("Chest", "Lats", "Upper Back", "Quads", "Glutes", "Hamstrings", "Side Delts", "Biceps", "Triceps", "Core")
        val landmarks = Science.landmarks(profile.experience)
        var current = days
        repeat(6) {
            val rows = volume(profile, current).associate { it.muscle to it.sets }
            val weak = important.filter { (rows[it] ?: 0f) < landmarks.minimum }.maxByOrNull { landmarks.minimum - (rows[it] ?: 0f) } ?: return current
            val pick = pool
                .filter { it.primaryMuscle == weak }
                .filter { info -> current.none { day -> day.items.any { it.exerciseId == info.id } } }
                .maxByOrNull { info ->
                    (if (info.compound) 0f else 1f) +
                        ((info.id.hashCode() and 0x7fffffff) % 100) / 200f -
                        (used[info.id] ?: 0) * 2f -
                        minOf(3, skips[info.id] ?: 0) * 2f
                } ?: return current
            val target = current
                .filter { day -> day.items.none { it.role == ItemRole.CARDIO } }
                .minByOrNull { it.minutes }
                ?: return current
            if (target.minutes + 6 > profile.minutesPerSession) return current
            val item = prescribe(profile, pick, ItemRole.ACCESSORY, struggling)
            val insertAt = target.items.indexOfLast { it.role != ItemRole.COOLDOWN && it.role != ItemRole.CARDIO }.coerceAtLeast(0)
            val items = target.items.toMutableList().apply { add(insertAt + 1, item) }
            current = current.map {
                if (it.index == target.index) it.copy(items = items, minutes = it.minutes + 6) else it
            }
            used[pick.id] = (used[pick.id] ?: 0) + 1
        }
        return current
    }
}
