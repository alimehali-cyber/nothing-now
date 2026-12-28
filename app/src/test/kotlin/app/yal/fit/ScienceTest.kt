package app.yal.fit

import app.yal.fit.data.Bi
import app.yal.fit.data.BiList
import app.yal.fit.data.CardioEntry
import app.yal.fit.data.Equip
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.data.Experience
import app.yal.fit.data.FoodEntry
import app.yal.fit.data.Goal
import app.yal.fit.data.ItemRole
import app.yal.fit.data.Kind
import app.yal.fit.data.Level
import app.yal.fit.data.MuscleShare
import app.yal.fit.data.Pattern
import app.yal.fit.data.ProgramItem
import app.yal.fit.data.ReadinessEntry
import app.yal.fit.data.SessionSkip
import app.yal.fit.data.SetEntry
import app.yal.fit.data.UserProfile
import app.yal.fit.data.WeightEntry
import app.yal.fit.data.WorkoutLog
import app.yal.fit.domain.Science
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.roundToInt

class ScienceTest {

    private fun profile(goal: Goal = Goal.MUSCLE) = UserProfile(
        name = "Test",
        age = 30,
        weightKg = 80f,
        heightCm = 180,
        goal = goal,
    )

    private fun sets(weight: Float, reps: Int, rir: Int? = 2, count: Int = 3): List<SetEntry> =
        (0 until count).map { SetEntry("ex", it, reps, weight, rir) }

    private fun weights(startKg: Float, days: Int, dailyDelta: Float): List<WeightEntry> {
        val start = LocalDate.of(2026, 1, 5)
        return (0 until days).map { i ->
            WeightEntry(start.plusDays(i.toLong()).toString(), startKg + i * dailyDelta)
        }
    }

    private fun exercise(
        id: String,
        kind: Kind = Kind.STRENGTH,
        muscles: List<MuscleShare>,
    ) = ExerciseInfo(
        id = id,
        name = Bi(id, id),
        pattern = Pattern.SQUAT,
        level = Level.BEGINNER,
        kind = kind,
        equipment = listOf(Equip.BODYWEIGHT),
        tempo = Bi("2-0-2", "2-0-2"),
        cues = BiList(listOf("cue"), listOf("cue")),
        frames = 10,
        fps = 10,
        muscles = muscles,
        mistakes = emptyList(),
    )

    private fun volumeLog(dateIso: String, exerciseId: String, setCount: Int, reps: Int = 10) = WorkoutLog(
        id = "$dateIso-$exerciseId-$setCount-$reps",
        dateIso = dateIso,
        dayIndex = 0,
        week = 1,
        seconds = 1800,
        sets = (0 until setCount).map { SetEntry(exerciseId, it, reps, 50f, 2) },
    )

    @Test
    fun e1rmUsesEpleyAndIgnoresEmptySets() {
        // A zero-rep set has no meaningful 1RM estimate.
        assertEquals(0f, Science.e1RM(100f, 0), 0.01f)
        assertEquals(130f, Science.e1RM(100f, 9), 0.01f)
        assertEquals(0f, Science.e1RM(0f, 10), 0.01f)
        assertEquals(0f, Science.bestE1RM(emptyList()), 0.01f)
        assertEquals(130f, Science.bestE1RM(sets(100f, 9)), 0.01f)
    }

    @Test
    fun progressionAddsPlateOnlyWhenAllSetsHitTopWithRirHeadroom() {
        // 3x12 at 60 kg, rep range 8-12, target RIR 2: all sets at top, RIR ok -> +2.5
        assertEquals(62.5f, Science.nextWeight(sets(60f, 12, rir = 2), 8, 12, 2, 2.5f, false)!!, 0.01f)
        // Same reps but ground out (RIR 0 < target-1): hold the load.
        assertEquals(60f, Science.nextWeight(sets(60f, 12, rir = 0), 8, 12, 2, 2.5f, false)!!, 0.01f)
        // Mid-range reps: hold.
        assertEquals(60f, Science.nextWeight(sets(60f, 10, rir = 2), 8, 12, 2, 2.5f, false)!!, 0.01f)
        // No RIR reported: progression still allowed on reps alone.
        assertEquals(62.5f, Science.nextWeight(sets(60f, 12, rir = null), 8, 12, 2, 2.5f, false)!!, 0.01f)
    }

    @Test
    fun progressionStepsDownBelowRangeAndScalesInDeload() {
        assertEquals(57.5f, Science.nextWeight(sets(60f, 5, rir = 1), 8, 12, 2, 2.5f, false)!!, 0.01f)
        // Deload: 80% of 60 = 48, rounded to the 2.5 plate grid.
        assertEquals(47.5f, Science.nextWeight(sets(60f, 10, rir = 2), 8, 12, 2, 2.5f, true)!!, 0.01f)
        assertNull(Science.nextWeight(emptyList(), 8, 12, 2, 2.5f, false))
        assertNull(Science.nextWeight(sets(0f, 10), 8, 12, 2, 2.5f, false))
    }

    @Test
    fun plateauStepsDownAfterThreeStalledSessionsAtSameLoad() {
        val sessions = listOf(
            sets(60f, 10, rir = 0),
            sets(60f, 10, rir = 0),
            sets(60f, 9, rir = 0),
        )
        // Single-session logic would hold 60 kg forever; three stalled
        // sessions with no rep progress step down one plate to rebuild.
        assertEquals(60f, Science.nextWeight(sessions.last(), 8, 12, 2, 2.5f, false, prescribedSets = 3)!!, 0.01f)
        assertEquals(57.5f, Science.nextWeightFromSessions(sessions, 8, 12, 2, 2.5f, false, prescribedSets = 3)!!, 0.01f)
    }

    @Test
    fun repProgressAtSameLoadIsNotAPlateau() {
        val sessions = listOf(
            sets(60f, 8, rir = 2),
            sets(60f, 9, rir = 2),
            sets(60f, 10, rir = 2),
        )
        assertEquals(60f, Science.nextWeightFromSessions(sessions, 8, 12, 2, 2.5f, false, prescribedSets = 3)!!, 0.01f)
    }

    @Test
    fun plateauNeedsThreeSessionsAtTheSameLoad() {
        val twoStalled = listOf(sets(60f, 10, rir = 0), sets(60f, 10, rir = 0))
        assertEquals(60f, Science.nextWeightFromSessions(twoStalled, 8, 12, 2, 2.5f, false, prescribedSets = 3)!!, 0.01f)

        val loadChanged = listOf(
            sets(60f, 10, rir = 0),
            sets(60f, 10, rir = 0),
            sets(62.5f, 9, rir = 0),
        )
        assertEquals(62.5f, Science.nextWeightFromSessions(loadChanged, 8, 12, 2, 2.5f, false, prescribedSets = 3)!!, 0.01f)

        val brokeThrough = listOf(
            sets(60f, 10, rir = 0),
            sets(60f, 10, rir = 0),
            sets(60f, 12, rir = 2),
        )
        assertEquals(62.5f, Science.nextWeightFromSessions(brokeThrough, 8, 12, 2, 2.5f, false, prescribedSets = 3)!!, 0.01f)
    }

    @Test
    fun stalledExerciseDetectionMatchesProgressionPlateau() {
        val today = LocalDate.of(2026, 1, 19)
        val stalledLogs = listOf(
            fatigueLog("2026-01-05", "ex", 60f, rir = 0),
            fatigueLog("2026-01-12", "ex", 60f, rir = 0),
            fatigueLog("2026-01-19", "ex", 60f, rir = 0),
        )
        assertEquals(
            listOf("ex"),
            Science.stalledExerciseIds(stalledLogs, mapOf("ex" to 12), today = today),
        )

        // Same load, but reps climb 8 -> 9 -> 10: progress, not a plateau.
        fun log(id: String, dateIso: String, reps: Int) = WorkoutLog(
            id = id,
            dateIso = dateIso,
            dayIndex = 0,
            week = 1,
            seconds = 1800,
            sets = sets(60f, reps, rir = 2),
        )
        val progressingLogs = listOf(
            log("p1", "2026-01-05", 8),
            log("p2", "2026-01-12", 9),
            log("p3", "2026-01-19", 10),
        )
        assertTrue(
            Science.stalledExerciseIds(progressingLogs, mapOf("ex" to 12), today = today).isEmpty(),
        )
        // Without a programmed rep range the exercise is never judged.
        assertTrue(Science.stalledExerciseIds(stalledLogs, emptyMap(), today = today).isEmpty())
    }

    @Test
    fun coachingNotesIncludePlateauWithExerciseId() {
        val today = LocalDate.of(2026, 1, 19)
        val stalledLogs = listOf(
            fatigueLog("2026-01-05", "ex", 60f, rir = 0),
            fatigueLog("2026-01-12", "ex", 60f, rir = 0),
            fatigueLog("2026-01-19", "ex", 60f, rir = 0),
        )
        val notes = Science.coachingNotes(
            stalledLogs, emptyList(), Experience.BEGINNER, 1,
            { null }, today, repHighs = mapOf("ex" to 12),
        )
        assertEquals(listOf(Science.CoachNoteKind.PLATEAU), notes.map { it.kind })
        assertEquals("ex", notes.first().exerciseId)
    }

    @Test
    fun deloadHalvesSetsButKeepsAtLeastOne() {
        assertEquals(2, Science.setsForWeek(4, 6, Experience.BEGINNER))
        assertEquals(1, Science.setsForWeek(1, 6, Experience.BEGINNER))
        assertEquals(4, Science.setsForWeek(4, 5, Experience.BEGINNER))
        assertEquals(2, Science.setsForWeek(4, 4, Experience.ADVANCED))
    }

    @Test
    fun volumeContributionsSplitDirectAndCappedIndirect() {
        val squat = exercise(
            "squat",
            muscles = listOf(
                MuscleShare("Quads", 1f),
                MuscleShare("Glutes", 0.85f),
                MuscleShare("Hamstrings", 0.3f),
            ),
        )
        val byMuscle = Science.volumeContributions(squat, 4f).associateBy { it.muscle }
        // Strongest muscle: full direct sets.
        assertEquals(4f, byMuscle.getValue("Quads").directSets, 0.01f)
        assertEquals(0f, byMuscle.getValue("Quads").indirectSets, 0.01f)
        // Close synergist: capped at half a set, scaled by relative share.
        assertEquals(0f, byMuscle.getValue("Glutes").directSets, 0.01f)
        assertEquals(1.7f, byMuscle.getValue("Glutes").indirectSets, 0.01f)
        // Minor muscle: a small indirect fraction, never a full set.
        assertEquals(0.6f, byMuscle.getValue("Hamstrings").effectiveSets, 0.01f)
        assertTrue(Science.volumeContributions(squat, 0f).isEmpty())
    }

    @Test
    fun volumeBandFollowsExperienceLandmarks() {
        assertEquals(Science.VolumeBand.BELOW_MINIMUM, Science.volumeBand(3.9f, Experience.BEGINNER))
        assertEquals(Science.VolumeBand.BUILDING, Science.volumeBand(4f, Experience.BEGINNER))
        assertEquals(Science.VolumeBand.TARGET, Science.volumeBand(8f, Experience.BEGINNER))
        assertEquals(Science.VolumeBand.TARGET, Science.volumeBand(12f, Experience.BEGINNER))
        assertEquals(Science.VolumeBand.HIGH, Science.volumeBand(12.1f, Experience.BEGINNER))
        assertEquals(Science.VolumeBand.HIGH, Science.volumeBand(16f, Experience.BEGINNER))
        assertEquals(Science.VolumeBand.ABOVE_MAXIMUM, Science.volumeBand(16.1f, Experience.BEGINNER))
        assertEquals(Science.VolumeBand.TARGET, Science.volumeBand(18f, Experience.INTERMEDIATE))
        assertEquals(Science.VolumeBand.ABOVE_MAXIMUM, Science.volumeBand(22.1f, Experience.INTERMEDIATE))
    }

    private fun weeklyLogs(weeks: Int, setsPerLog: Int = 1): List<WorkoutLog> {
        val start = LocalDate.of(2026, 1, 5)
        return (0 until weeks).map { i ->
            volumeLog(start.plusWeeks(i.toLong()).toString(), "ex", setsPerLog)
        }
    }

    @Test
    fun experienceSuggestionNeedsSustainedRecentTraining() {
        val start = LocalDate.of(2026, 1, 5)
        // 26 distinct training weeks, trained again 3 days ago: suggest up.
        val logs26 = weeklyLogs(26)
        val recentToday = start.plusWeeks(25).plusDays(3)
        assertEquals(
            Experience.INTERMEDIATE,
            Science.suggestedExperience(Experience.BEGINNER, logs26, recentToday),
        )
        // 25 weeks is not enough yet.
        assertNull(
            Science.suggestedExperience(
                Experience.BEGINNER,
                weeklyLogs(25),
                start.plusWeeks(24).plusDays(3),
            ),
        )
        // Same history, but the last session was 22 days ago: no longer
        // currently training, so the stale suggestion stays hidden.
        assertNull(
            Science.suggestedExperience(
                Experience.BEGINNER,
                logs26,
                start.plusWeeks(25).plusDays(22),
            ),
        )
        // Interim boundary: exactly 21 days after the last session still counts.
        assertEquals(
            Experience.INTERMEDIATE,
            Science.suggestedExperience(
                Experience.BEGINNER,
                logs26,
                start.plusWeeks(25).plusDays(21),
            ),
        )
    }

    @Test
    fun experienceSuggestionIntermediateNeedsFiftyTwoWeeks() {
        val start = LocalDate.of(2026, 1, 5)
        val logs52 = weeklyLogs(52)
        assertEquals(
            Experience.ADVANCED,
            Science.suggestedExperience(
                Experience.INTERMEDIATE,
                logs52,
                start.plusWeeks(51).plusDays(3),
            ),
        )
        // 26 weeks earns a beginner the suggestion, not an intermediate.
        assertNull(
            Science.suggestedExperience(
                Experience.INTERMEDIATE,
                weeklyLogs(26),
                start.plusWeeks(25).plusDays(3),
            ),
        )
        // Advanced is the ceiling: never suggest beyond it.
        assertNull(
            Science.suggestedExperience(
                Experience.ADVANCED,
                logs52,
                start.plusWeeks(51).plusDays(3),
            ),
        )
        // Sessions without logged sets do not count as training weeks.
        assertNull(
            Science.suggestedExperience(
                Experience.BEGINNER,
                weeklyLogs(26, setsPerLog = 0),
                start.plusWeeks(25).plusDays(3),
            ),
        )
    }

    @Test
    fun coachingNotesPutDeloadFirstWithItsSignals() {
        val infos = mapOf(
            "ex-a" to exercise("ex-a", muscles = listOf(MuscleShare("Quads", 1f))),
            "ex-b" to exercise("ex-b", muscles = listOf(MuscleShare("Chest", 1f))),
        )
        val fatigued = twoExerciseHistory(listOf(65f, 60f, 55f, 50f), listOf(2, 2, 0, 0))
        val notes = Science.coachingNotes(
            fatigued, emptyList(), Experience.BEGINNER, 5,
            { infos[it] }, LocalDate.of(2026, 1, 26),
        )
        assertEquals(Science.CoachNoteKind.DELOAD, notes.first().kind)
        assertEquals(
            setOf(Science.FatigueSignal.DECLINING_PERFORMANCE, Science.FatigueSignal.STRUGGLING_SETS),
            notes.first().signals.toSet(),
        )
    }

    @Test
    fun coachingNotesStaySilentOnCleanTargetHistory() {
        val bench = exercise("bench", muscles = listOf(MuscleShare("Chest", 1f)))
        val infos = mapOf("bench" to bench)
        val today = LocalDate.of(2026, 1, 26)
        val logs = listOf("2026-01-05", "2026-01-12", "2026-01-19", "2026-01-26")
            .map { date -> volumeLog(date, "bench", 9) }
        val notes = Science.coachingNotes(
            logs, emptyList(), Experience.BEGINNER, 5, { infos[it] }, today,
        )
        assertTrue(notes.isEmpty())
        assertTrue(
            Science.coachingNotes(
                emptyList(), emptyList(), Experience.BEGINNER, 1, { null }, today,
            ).isEmpty(),
        )
    }

    @Test
    fun coachingNotesFlagLowAndHighVolumeInOrder() {
        val squat = exercise("squat", muscles = listOf(MuscleShare("Quads", 1f)))
        val bench = exercise("bench", muscles = listOf(MuscleShare("Chest", 1f)))
        val infos = mapOf("squat" to squat, "bench" to bench)
        val today = LocalDate.of(2026, 1, 28)
        val dates = listOf("2026-01-07", "2026-01-14", "2026-01-21", "2026-01-28")
        val logs = dates.flatMap { date ->
            listOf(volumeLog(date, "squat", 20), volumeLog(date, "bench", 1))
        }
        val notes = Science.coachingNotes(
            logs, emptyList(), Experience.BEGINNER, 1, { infos[it] }, today,
        )
        assertEquals(
            listOf(Science.CoachNoteKind.VOLUME_LOW, Science.CoachNoteKind.VOLUME_HIGH),
            notes.map { it.kind },
        )
        assertEquals("Chest", notes[0].muscle)
        assertEquals("Quads", notes[1].muscle)
    }

    @Test
    fun coachingNotesSurfaceLoadSpike() {
        val today = LocalDate.of(2026, 1, 26)
        val logs = listOf(
            workoutLog("2026-01-05", 20),
            workoutLog("2026-01-12", 20),
            workoutLog("2026-01-19", 20),
            workoutLog("2026-01-26", 40),
        )
        val notes = Science.coachingNotes(
            logs, emptyList(), Experience.BEGINNER, 1, { null }, today,
        )
        assertEquals(listOf(Science.CoachNoteKind.LOAD_SPIKE), notes.map { it.kind })
    }

    @Test
    fun rollingVolumeAveragesFullWindowAndIgnoresOutsideSets() {
        val squat = exercise(
            "squat",
            muscles = listOf(
                MuscleShare("Quads", 1f),
                MuscleShare("Glutes", 0.85f),
                MuscleShare("Hamstrings", 0.3f),
            ),
        )
        val today = LocalDate.of(2026, 1, 28)
        val lastDay = volumeLog("2026-01-28", "squat", 4).copy(
            sets = volumeLog("2026-01-28", "squat", 4).sets + SetEntry("squat", 4, 0, 50f, 2),
        )
        val logs = listOf(
            volumeLog("2025-12-31", "squat", 40), // before the window: excluded, but proves older history
            volumeLog("2026-01-07", "squat", 4),
            volumeLog("2026-01-14", "squat", 4),
            volumeLog("2026-01-21", "squat", 4),
            lastDay, // the extra zero-rep set must not count
            volumeLog("2026-01-29", "squat", 40), // future: excluded
        )
        val byMuscle = Science.rollingMuscleVolume(logs, { id -> if (id == "squat") squat else null }, Experience.BEGINNER, today)
            .associateBy { it.muscle }

        val quads = byMuscle.getValue("Quads")
        assertEquals(4f, quads.directSetsPerWeek, 0.01f) // 16 direct sets / 4 weeks
        assertEquals(4f, quads.effectiveSetsPerWeek, 0.01f)
        assertEquals(4, quads.sessions)
        assertEquals(Science.VolumeBand.BUILDING, quads.band)

        val glutes = byMuscle.getValue("Glutes")
        assertEquals(0f, glutes.directSetsPerWeek, 0.01f)
        assertEquals(1.7f, glutes.indirectSetsPerWeek, 0.01f)
        assertEquals(Science.VolumeBand.BELOW_MINIMUM, glutes.band)
        assertEquals(0.6f, byMuscle.getValue("Hamstrings").effectiveSetsPerWeek, 0.01f)
    }

    @Test
    fun rollingVolumeNewHistoryAveragesOverCoveredSpan() {
        val bench = exercise(
            "bench",
            muscles = listOf(MuscleShare("Chest", 1f), MuscleShare("Triceps", 0.5f)),
        )
        val stretch = exercise(
            "stretch",
            kind = Kind.MOBILITY,
            muscles = listOf(MuscleShare("Core", 1f)),
        )
        val infos = mapOf("bench" to bench, "stretch" to stretch)
        val today = LocalDate.of(2026, 1, 28)
        val logs = listOf(
            volumeLog("2026-01-22", "bench", 4),
            volumeLog("2026-01-28", "bench", 4),
            volumeLog("2026-01-28", "stretch", 6),
            volumeLog("2026-01-28", "ghost", 6),
        )
        val byMuscle = Science.rollingMuscleVolume(logs, { infos[it] }, Experience.BEGINNER, today)
            .associateBy { it.muscle }

        // First logged session was 7 days ago, so the average is over one
        // covered week, not diluted across four pre-start weeks.
        val chest = byMuscle.getValue("Chest")
        assertEquals(8f, chest.directSetsPerWeek, 0.01f)
        assertEquals(8f, chest.effectiveSetsPerWeek, 0.01f)
        assertEquals(2, chest.sessions)
        assertEquals(Science.VolumeBand.TARGET, chest.band)
        assertEquals(2f, byMuscle.getValue("Triceps").effectiveSetsPerWeek, 0.01f)
        assertNull(byMuscle["Core"]) // mobility sets never enter muscle volume
        assertNull(byMuscle["Ghost"]) // unknown exercises are skipped, not guessed
    }

    @Test
    fun trendSmoothsDailyNoise() {
        val trend = Science.trendWeights(weights(80f, 14, 0f))
        assertEquals(14, trend.size)
        assertTrue(trend.all { kotlin.math.abs(it.second - 80f) < 0.01f })
        assertEquals(0f, Science.trendChangePerWeek(weights(80f, 14, 0f))!!, 0.01f)

        val rising = weights(80f, 21, 0.1f) // +0.7 kg/week raw
        val perWeek = Science.trendChangePerWeek(rising)!!
        assertTrue("expected ~0.7 kg/week trend, got $perWeek", perWeek in 0.55f..0.85f)
        assertNull(Science.trendChangePerWeek(weights(80f, 3, 0f)))
    }

    @Test
    fun adaptiveTdeeNeedsEnoughLoggedDays() {
        val w = weights(80f, 21, 0f)
        val intake = w.associate { it.dateIso to 2500 }
        assertNull(Science.adaptiveTdee(w, emptyMap(), 2600))
        // Flat weight at 2500 kcal intake with a 2600 prior: measured ~= prior.
        val tdee = Science.adaptiveTdee(w, intake, 2600)!!
        assertTrue("tdee $tdee should be near 2500-2600", tdee in 2400..2700)
    }

    @Test
    fun calorieAdjustmentOnlyActsOnTwoWeeksOfTrend() {
        assertEquals(0, Science.suggestedCalorieAdjustment(profile(Goal.FAT_LOSS), weights(80f, 10, 0f)))
        // Losing faster than 0.8 kg/week on a fat-loss goal: add food back.
        val fastLoss = weights(80f, 21, -0.15f)
        assertEquals(150, Science.suggestedCalorieAdjustment(profile(Goal.FAT_LOSS), fastLoss))
        // Not losing at all on fat loss: tighten by 150.
        assertEquals(-150, Science.suggestedCalorieAdjustment(profile(Goal.FAT_LOSS), weights(80f, 21, 0f)))
        // Steady gain on a muscle goal: no change.
        assertEquals(0, Science.suggestedCalorieAdjustment(profile(Goal.MUSCLE), weights(80f, 21, 0.03f)))
    }

    @Test
    fun adjustedNutritionKeepsFatLossAboveBmrMargin() {
        val p = profile(Goal.FAT_LOSS)
        val adjusted = Science.adjustedNutrition(p, weights(80f, 21, -0.15f))
        val base = Science.nutrition(p)
        assertEquals(base.calories + 150, adjusted.calories)
        assertTrue(adjusted.calories >= (base.bmr * 1.1f).toInt() - 25)
    }

    @Test
    fun fatLossFloorHoldsAfterRounding() {
        // Stable/rising trend on a fat-loss goal pulls the target down onto
        // the 1.1xBMR floor; the published (25-kcal-rounded) target must
        // still sit at or above that floor, in both nutrition paths.
        val p = profile(Goal.FAT_LOSS)
        val floor = (Science.bmr(p) * 1.1f).roundToInt()
        val base = Science.nutrition(p)
        assertTrue("base ${base.calories} below floor $floor", base.calories >= floor)
        val adjusted = Science.adjustedNutrition(p, weights(80f, 21, 0f))
        assertTrue("adjusted ${adjusted.calories} below floor $floor", adjusted.calories >= floor)
    }

    private fun food(dateIso: String, kcal: Int, proteinG: Int, id: String = "$dateIso-$kcal-$proteinG") =
        FoodEntry(id = id, dateIso = dateIso, name = "food", kcal = kcal, proteinG = proteinG)

    /** One food entry per day for [days] days starting at [from]. */
    private fun dailyFood(from: LocalDate, days: Int, kcal: Int, proteinG: Int): List<FoodEntry> =
        (0 until days).map { i -> food(from.plusDays(i.toLong()).toString(), kcal, proteinG, "day-$i") }

    @Test
    fun proteinPerMealRoundsCoarselyToNearestFive() {
        assertEquals(50, Science.proteinPerMealG(150, meals = 3))
        assertEquals(50, Science.proteinPerMealG(144, meals = 3)) // 48 g rounds to 50
        assertEquals(35, Science.proteinPerMealG(100, meals = 3)) // 33 g rounds to 35
        assertEquals(45, Science.proteinPerMealG(180, meals = 4))
        assertEquals(0, Science.proteinPerMealG(0, meals = 3))
        assertEquals(0, Science.proteinPerMealG(150, meals = 0))
    }

    @Test
    fun nutritionSummaryAveragesLoggedDaysOnly() {
        val p = profile(Goal.MUSCLE)
        val today = LocalDate.of(2026, 1, 28)
        val target = Science.nutrition(p) // no weights: adjusted target is the base estimate
        val entries = listOf(
            food("2026-01-27", 500, 60, "a"),
            food("2026-01-27", 500, 50, "b"),
            food("2026-01-21", 800, 200, "c"),
            food("2026-01-20", 1000, 30, "d"),
            food("2026-01-26", -500, 999, "invalid"), // negative kcal: ignored entirely
            food("2026-01-10", 9999, 999, "old"), // outside the 14-day window
            food("2026-01-29", 9999, 999, "future"), // after today
        )
        val summary = Science.nutritionSummary(p, entries, emptyList(), today)!!
        assertEquals(3, summary.daysLogged)
        assertEquals(933, summary.averageCalories) // (1000 + 800 + 1000) / 3 logged days, rounded
        assertEquals(113, summary.averageProteinG) // (110 + 200 + 30) / 3
        assertEquals(target.calories, summary.calorieTarget)
        assertEquals(target.proteinG, summary.proteinTargetG)
        assertEquals(listOf(110, 200, 30).count { it >= target.proteinG }, summary.proteinTargetHitDays)
        val low = target.calories * 0.9f
        val high = target.calories * 1.1f
        assertEquals(listOf(1000, 800, 1000).count { it >= low && it <= high }, summary.calorieTargetHitDays)
    }

    @Test
    fun nutritionSummaryIsNullWithoutLoggedDaysInWindow() {
        val p = profile(Goal.MUSCLE)
        val today = LocalDate.of(2026, 1, 28)
        assertNull(Science.nutritionSummary(p, emptyList(), emptyList(), today))
        assertNull(
            Science.nutritionSummary(
                p,
                listOf(food("2025-12-01", 2000, 150)),
                emptyList(),
                today,
            ),
        )
        assertNull(Science.nutritionSummary(p, listOf(food("2026-01-27", 2000, 150)), emptyList(), today, windowDays = 0))
    }

    @Test
    fun adaptiveExpenditureRequiresConsistentRecentLogging() {
        val p = profile(Goal.MUSCLE)
        val prior = Science.nutrition(p).tdee
        val w = weights(80f, 21, 0f) // 2026-01-05 .. 2026-01-25, flat
        val today = LocalDate.of(2026, 1, 25)
        val start = LocalDate.of(2026, 1, 5)

        // Consistent logging at 400 kcal below the prior: measured expenditure
        // follows, but stays within ±10% of the prior.
        val consistent = dailyFood(start, 21, prior - 400, 150)
        val expenditure = Science.adaptiveExpenditure(p, w, consistent, today)!!
        assertTrue("expenditure $expenditure should be below prior $prior", expenditure < prior)
        assertTrue(
            "expenditure $expenditure should stay within 10% of prior $prior",
            expenditure >= (prior * 0.9f).toInt() - 25,
        )

        // Sparse logging (5 of the last 14 trend days): the prior stands.
        val sparse = dailyFood(LocalDate.of(2026, 1, 21), 5, prior - 400, 150)
        assertNull(Science.adaptiveExpenditure(p, w, sparse, today))

        // Consistent logging, but the weigh-ins ended a month ago: stale.
        assertNull(Science.adaptiveExpenditure(p, w, consistent, LocalDate.of(2026, 2, 24)))

        // No weights at all: nothing to measure against.
        assertNull(Science.adaptiveExpenditure(p, emptyList(), consistent, today))
    }

    @Test
    fun adjustedNutritionUsesMeasuredExpenditureWithoutStackingStep() {
        val p = profile(Goal.FAT_LOSS)
        val base = Science.nutrition(p)
        val w = weights(80f, 21, 0f) // flat trend: the step path would suggest -150
        val today = LocalDate.of(2026, 1, 25)
        val entries = dailyFood(LocalDate.of(2026, 1, 5), 21, base.tdee, 150)

        val adjusted = Science.adjustedNutrition(p, w, entries, today)
        assertEquals(Science.adaptiveExpenditure(p, w, entries, today), adjusted.tdee)
        // Planned deficit applied to measured expenditure, within rounding —
        // and NOT the step adjustment stacked on top of it.
        val expected = adjusted.tdee + base.deficit
        assertTrue(
            "calories ${adjusted.calories} should be near tdee+deficit $expected",
            kotlin.math.abs(adjusted.calories - expected) <= 25,
        )
        assertTrue(
            "calories ${adjusted.calories} must not include the extra -150 step",
            kotlin.math.abs(adjusted.calories - (expected - 150)) > 25,
        )

        // Without food entries the previous behaviour is unchanged: step only.
        val stepOnly = Science.adjustedNutrition(p, w)
        assertTrue(
            "step-only calories ${stepOnly.calories} should be below measured ${adjusted.calories}",
            stepOnly.calories < adjusted.calories,
        )
    }

    @Test
    fun readinessAdviceIsNullWithoutCheckIn() {
        assertNull(Science.readinessAdvice(null, plannedMinutes = 60))
    }

    @Test
    fun readinessAdviceEasesForPoorSleepOrSoreness() {
        val today = "2026-01-25"
        val poorSleep = Science.readinessAdvice(ReadinessEntry(today, sleepMinutes = 300), 60)!!
        assertTrue(poorSleep.poorSleep)
        assertEquals(1, poorSleep.rirBump)

        val sore = Science.readinessAdvice(ReadinessEntry(today, sleepMinutes = 480, soreness = 4), 60)!!
        assertTrue(sore.verySore)
        assertEquals(1, sore.rirBump)

        val both = Science.readinessAdvice(ReadinessEntry(today, sleepMinutes = 300, soreness = 5), 60)!!
        assertEquals(2, both.rirBump)

        val good = Science.readinessAdvice(ReadinessEntry(today, sleepMinutes = 480, soreness = 2), 60)!!
        assertFalse(good.poorSleep)
        assertFalse(good.verySore)
        assertEquals(0, good.rirBump)

        // Out-of-range stored values are clamped, never trusted as-is.
        val wild = Science.readinessAdvice(ReadinessEntry(today, sleepMinutes = -10, soreness = 99), 60)!!
        assertTrue(wild.poorSleep)
        assertTrue(wild.verySore)
        assertEquals(2, wild.rirBump)
    }

    @Test
    fun readinessAdviceShortOnTimeAndPain() {
        val today = "2026-01-25"
        val short = Science.readinessAdvice(ReadinessEntry(today, availableMinutes = 45, jointPain = true), 60)!!
        assertTrue(short.shortOnTime)
        assertTrue(short.jointPain)

        val exactlyPlanned = Science.readinessAdvice(ReadinessEntry(today, availableMinutes = 60), 60)!!
        assertFalse(exactlyPlanned.shortOnTime)

        val unknown = Science.readinessAdvice(ReadinessEntry(today), 60)!!
        assertFalse(unknown.shortOnTime)
        assertFalse(unknown.jointPain)
    }

    private fun sessionItem(role: ItemRole, sets: Int = 3, restSec: Int = 90, minutes: Int = 0) =
        ProgramItem(
            exerciseId = role.name.lowercase(),
            role = role,
            sets = sets,
            repLow = 8,
            repHigh = 12,
            restSec = restSec,
            rir = 2,
            minutes = minutes,
        )

    @Test
    fun shortSessionItemsDropsOptionalWorkInPlannerOrder() {
        // Costs (Science.itemMinutes): MAIN 13.9, SECONDARY 9.2, each
        // ACCESSORY 7.7, CORE 6.2, CARDIO 12 — total ≈ 56.7 min.
        val items = listOf(
            sessionItem(ItemRole.WARMUP, sets = 1, restSec = 45),
            sessionItem(ItemRole.MAIN, sets = 4, restSec = 150),
            sessionItem(ItemRole.SECONDARY, sets = 3, restSec = 120),
            sessionItem(ItemRole.ACCESSORY, sets = 3, restSec = 90),
            sessionItem(ItemRole.ACCESSORY, sets = 3, restSec = 90),
            sessionItem(ItemRole.CORE, sets = 3, restSec = 60),
            sessionItem(ItemRole.COOLDOWN, sets = 1, restSec = 45),
            sessionItem(ItemRole.CARDIO, sets = 1, restSec = 0, minutes = 12),
        )
        fun roles(available: Int) = Science.shortSessionItems(items, available).map { it.role }

        // 52 min: only the trailing CORE goes.
        assertEquals(
            listOf(ItemRole.WARMUP, ItemRole.MAIN, ItemRole.SECONDARY, ItemRole.ACCESSORY, ItemRole.ACCESSORY, ItemRole.COOLDOWN, ItemRole.CARDIO),
            roles(52),
        )
        // 40 min: CORE and both ACCESSORYs go; SECONDARY stays.
        assertEquals(
            listOf(ItemRole.WARMUP, ItemRole.MAIN, ItemRole.SECONDARY, ItemRole.COOLDOWN, ItemRole.CARDIO),
            roles(40),
        )
        // 5 min: every optional item goes; MAIN and CARDIO always stay.
        assertEquals(
            listOf(ItemRole.WARMUP, ItemRole.MAIN, ItemRole.COOLDOWN, ItemRole.CARDIO),
            roles(5),
        )
        // No fitting needed: unchanged.
        assertEquals(items.map { it.role }, roles(120))
    }

    @Test
    fun cardioMinutesInWindowCountsLoggedDaysOnly() {
        val today = LocalDate.of(2026, 1, 28)
        val entries = listOf(
            CardioEntry("a", "2026-01-28", 20),
            CardioEntry("b", "2026-01-22", 15), // first day of the 7-day window
            CardioEntry("c", "2026-01-21", 10), // just outside
            CardioEntry("d", "2026-01-29", 99), // future
            CardioEntry("e", "2026-01-27", -5), // invalid
            CardioEntry("f", "not-a-date", 50), // unparseable
            CardioEntry("g", "2026-01-25", 0), // zero
        )
        assertEquals(35, Science.cardioMinutesInWindow(entries, today, windowDays = 7))
        assertEquals(20, Science.cardioMinutesInWindow(entries, today, windowDays = 1))
        assertEquals(0, Science.cardioMinutesInWindow(entries, today, windowDays = 0))
    }

    @Test
    fun nutritionSummaryTargetMatchesAdjustedNutrition() {
        val p = profile(Goal.FAT_LOSS)
        val base = Science.nutrition(p)
        val w = weights(80f, 21, 0f)
        val today = LocalDate.of(2026, 1, 25)
        val entries = dailyFood(LocalDate.of(2026, 1, 5), 21, base.tdee, 150)
        val summary = Science.nutritionSummary(p, entries, w, today)!!
        assertEquals(14, summary.daysLogged)
        assertEquals(
            Science.adjustedNutrition(p, w, entries, today).calories,
            summary.calorieTarget,
        )
    }


    @Test
    fun exerciseProgressionBuildsDatedPointsAndExcludesFuture() {
        fun session(date: String, id: String = "ex", entries: List<Pair<Float, Int>>) = WorkoutLog(
            id = date + id,
            dateIso = date,
            dayIndex = 0,
            week = 1,
            seconds = 1800,
            sets = entries.mapIndexed { i, (kg, reps) -> SetEntry(id, i, reps, kg) },
        )
        val logs = listOf(
            session("2026-01-05", entries = listOf(100f to 5, 100f to 5)),
            session("2026-01-12", entries = listOf(105f to 3)),
            session("2026-01-19", entries = listOf(105f to 6)),
            session("2026-01-26", id = "other", entries = listOf(60f to 10)),
            session("2026-02-02", entries = listOf(200f to 1)), // future vs today below
        )
        val today = LocalDate.of(2026, 1, 28)
        val points = Science.exerciseProgression(logs, "ex", today)
        assertEquals(3, points.size)
        assertEquals("2026-01-05", points[0].dateIso)
        assertEquals(100f, points[0].topWeightKg, 0.01f)
        assertEquals(116.7f, points[0].bestE1rmKg, 0.1f) // 100 kg x 5 by Epley
        assertEquals(10, points[0].totalReps)
        assertEquals(1000f, points[0].sessionVolumeKg, 0.1f)
        assertEquals(126f, points[2].bestE1rmKg, 0.1f) // 105 kg x 6
        assertTrue(Science.exerciseProgression(logs, "missing", today).isEmpty())
    }

    @Test
    fun personalRecordsUseFirstSessionAchievingEachMax() {
        fun session(date: String, kg: Float, reps: Int) = WorkoutLog(
            id = date,
            dateIso = date,
            dayIndex = 0,
            week = 1,
            seconds = 1800,
            sets = listOf(SetEntry("ex", 0, reps, kg)),
        )
        val logs = listOf(
            session("2026-01-05", 100f, 5),
            session("2026-01-12", 105f, 3), // heaviest first hit here
            session("2026-01-19", 105f, 6), // best e1RM here
        )
        val today = LocalDate.of(2026, 1, 28)
        val records = Science.personalRecords(logs, "ex", today)!!
        assertEquals(105f, records.heaviestKg, 0.01f)
        assertEquals("2026-01-12", records.heaviestDateIso)
        assertEquals(126f, records.bestE1rmKg, 0.1f)
        assertEquals("2026-01-19", records.bestE1rmDateIso)

        // Bodyweight-only history has no weighted records.
        val bodyweight = listOf(session("2026-01-05", 0f, 12))
        assertNull(Science.personalRecords(bodyweight, "ex", today))
    }

    @Test
    fun latestSessionIsRecordOnlyWhenItBeatsEveryEarlierSession() {
        fun session(date: String, kg: Float, reps: Int) = WorkoutLog(
            id = date,
            dateIso = date,
            dayIndex = 0,
            week = 1,
            seconds = 1800,
            sets = listOf(SetEntry("ex", 0, reps, kg)),
        )
        val today = LocalDate.of(2026, 1, 28)
        val record = listOf(
            session("2026-01-05", 100f, 5), // e1RM 116.7
            session("2026-01-12", 105f, 3), // e1RM 115.5
            session("2026-01-19", 105f, 6), // e1RM 126 -> new record
        )
        assertTrue(Science.latestSessionIsRecord(record, "ex", today))
        assertFalse(Science.latestSessionIsRecord(record.dropLast(1), "ex", today))
        assertFalse(Science.latestSessionIsRecord(record.take(1), "ex", today))
    }

    private fun workoutLog(dateIso: String, sets: Int) = WorkoutLog(
        id = "$dateIso-$sets",
        dateIso = dateIso,
        dayIndex = 0,
        week = 1,
        seconds = 1800,
        sets = (0 until sets).map { SetEntry("ex", it, 10, 50f) },
    )

    private fun fatigueLog(
        dateIso: String,
        exerciseId: String,
        kg: Float,
        rir: Int? = 2,
        setCount: Int = 3,
        partial: Boolean = false,
    ) = WorkoutLog(
        id = "$dateIso-$exerciseId-$kg-$rir",
        dateIso = dateIso,
        dayIndex = 0,
        week = 1,
        seconds = 1800,
        sets = (0 until setCount).map { SetEntry(exerciseId, it, 10, kg, rir) },
        partial = partial,
    )

    /** Two exercises x four weekly sessions; [weights] per round, rir per round. */
    private fun twoExerciseHistory(weights: List<Float>, rirs: List<Int?>): List<WorkoutLog> {
        val dates = listOf("2026-01-05", "2026-01-12", "2026-01-19", "2026-01-26")
        return dates.flatMapIndexed { i, date ->
            listOf(
                fatigueLog(date, "ex-a", weights[i], rirs[i]),
                fatigueLog(date, "ex-b", weights[i], rirs[i]),
            )
        }
    }

    @Test
    fun trainingLoadNeedsTwoWeeksOfHistory() {
        val today = LocalDate.of(2026, 1, 26)
        assertNull(Science.trainingLoad(emptyList(), today))
        val recent = listOf(workoutLog("2026-01-20", 20), workoutLog("2026-01-26", 20))
        assertNull(Science.trainingLoad(recent, today))
    }

    @Test
    fun trainingLoadSteadyIsSweetSpotAndSpikeIsFlagged() {
        val today = LocalDate.of(2026, 1, 26)
        val steady = listOf(
            workoutLog("2026-01-05", 20),
            workoutLog("2026-01-12", 20),
            workoutLog("2026-01-19", 20),
            workoutLog("2026-01-26", 20),
        )
        val load = Science.trainingLoad(steady, today)!!
        assertEquals(20f, load.acuteSets, 0.01f)
        assertEquals(20f, load.chronicSets, 0.01f)
        assertEquals(1f, load.ratio, 0.01f)
        assertEquals(Science.LoadBand.SWEET_SPOT, load.band)

        val spiked = steady.dropLast(1) + workoutLog("2026-01-26", 40)
        val spike = Science.trainingLoad(spiked, today)!!
        assertEquals(40f, spike.acuteSets, 0.01f)
        assertEquals(25f, spike.chronicSets, 0.01f)
        assertEquals(Science.LoadBand.SPIKE, spike.band)
    }

    @Test
    fun autoregulationStepsDownOnlyWhenGroundOutBelowRange() {
        assertEquals(57.5f, Science.autoregulatedNextWeight(60f, 5, 8, 0, 2.5f), 0.01f)
        assertEquals(60f, Science.autoregulatedNextWeight(60f, 12, 8, 0, 2.5f), 0.01f)
        assertEquals(60f, Science.autoregulatedNextWeight(60f, 5, 8, 2, 2.5f), 0.01f)
        assertEquals(60f, Science.autoregulatedNextWeight(60f, 5, 8, null, 2.5f), 0.01f)
        assertEquals(2.5f, Science.autoregulatedNextWeight(2.5f, 0, 8, 0, 2.5f), 0.01f)
        assertEquals(0f, Science.autoregulatedNextWeight(0f, 5, 8, 0, 2.5f), 0.01f)
    }
    @Test
    fun deloadRepeatsAtEveryBlockBoundaryForever() {
        // Beginner blocks are 6 weeks, intermediate 5, advanced 4 — and they
        // keep repeating past week twelve because the plan never ends.
        assertTrue(Science.isDeload(6, Experience.BEGINNER))
        assertTrue(Science.isDeload(12, Experience.BEGINNER))
        assertTrue(Science.isDeload(18, Experience.BEGINNER))
        assertFalse(Science.isDeload(7, Experience.BEGINNER))
        assertFalse(Science.isDeload(0, Experience.BEGINNER))
        assertTrue(Science.isDeload(15, Experience.INTERMEDIATE))
        assertTrue(Science.isDeload(16, Experience.ADVANCED))
        assertFalse(Science.isDeload(14, Experience.ADVANCED))
    }

    @Test
    fun deloadExtendsBlockWhenHistoryIsClean() {
        val today = LocalDate.of(2026, 1, 26)
        val healthy = twoExerciseHistory(listOf(50f, 55f, 60f, 65f), listOf(2, 2, 2, 2))
        val atBoundary = Science.assessDeload(healthy, emptyList(), Experience.BEGINNER, 6, today)
        assertTrue(atBoundary.periodicDue)
        assertTrue(atBoundary.enoughHistory)
        assertTrue(atBoundary.signals.isEmpty())
        // Performing well at the boundary: extend instead of forcing a deload.
        assertFalse(atBoundary.recommendDeload)
        assertEquals(4, Science.setsForWeek(4, 6, Experience.BEGINNER, healthy, emptyList(), today))
    }

    @Test
    fun deloadKeepsPeriodicFallbackWithoutEnoughHistory() {
        val today = LocalDate.of(2026, 1, 26)
        val assessment = Science.assessDeload(emptyList(), emptyList(), Experience.BEGINNER, 6, today)
        assertFalse(assessment.enoughHistory)
        assertTrue(assessment.recommendDeload)
    }

    @Test
    fun deloadTriggersOnTwoFatigueSignalsOffBlock() {
        val today = LocalDate.of(2026, 1, 26)
        // Estimated strength falling on both exercises AND recent sets ground out.
        val fatigued = twoExerciseHistory(listOf(65f, 60f, 55f, 50f), listOf(2, 2, 0, 0))
        val assessment = Science.assessDeload(fatigued, emptyList(), Experience.BEGINNER, 5, today)
        assertFalse(assessment.periodicDue)
        assertEquals(
            setOf(Science.FatigueSignal.DECLINING_PERFORMANCE, Science.FatigueSignal.STRUGGLING_SETS),
            assessment.signals.toSet(),
        )
        assertTrue(assessment.recommendDeload)
        assertEquals(2, Science.setsForWeek(4, 5, Experience.BEGINNER, fatigued, emptyList(), today))
    }

    @Test
    fun singleFatigueSignalAloneDoesNotDeloadOffBlock() {
        val today = LocalDate.of(2026, 1, 26)
        val decliningOnly = twoExerciseHistory(listOf(65f, 60f, 55f, 50f), listOf(2, 2, 2, 2))
        val offBlock = Science.assessDeload(decliningOnly, emptyList(), Experience.BEGINNER, 5, today)
        assertEquals(listOf(Science.FatigueSignal.DECLINING_PERFORMANCE), offBlock.signals)
        assertFalse(offBlock.recommendDeload)
        // …but one signal plus a due boundary does trigger it.
        assertTrue(Science.assessDeload(decliningOnly, emptyList(), Experience.BEGINNER, 6, today).recommendDeload)

        val strugglingOnly = twoExerciseHistory(listOf(50f, 55f, 60f, 65f), listOf(2, 2, 0, 0))
        val struggling = Science.assessDeload(strugglingOnly, emptyList(), Experience.BEGINNER, 5, today)
        assertEquals(listOf(Science.FatigueSignal.STRUGGLING_SETS), struggling.signals)
        assertFalse(struggling.recommendDeload)
    }

    @Test
    fun deloadSignalsLowCompletionAndFrequentMisses() {
        val today = LocalDate.of(2026, 1, 26)
        val partials = listOf(
            fatigueLog("2026-01-12", "ex-a", 50f, partial = true),
            fatigueLog("2026-01-19", "ex-a", 50f, partial = true),
            fatigueLog("2026-01-26", "ex-a", 50f, partial = false),
        )
        val skips = listOf(
            SessionSkip("2026-01-20", 0),
            SessionSkip("2026-01-22", 1),
            SessionSkip("2026-01-24", 0),
            SessionSkip("2025-12-01", 0),
        )
        val assessment = Science.assessDeload(partials, skips, Experience.BEGINNER, 5, today)
        assertTrue(assessment.signals.contains(Science.FatigueSignal.LOW_COMPLETION))
        assertTrue(assessment.signals.contains(Science.FatigueSignal.FREQUENT_MISSES))
        assertTrue(assessment.recommendDeload)
    }
}
