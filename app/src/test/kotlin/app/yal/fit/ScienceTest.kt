package app.yal.fit

import app.yal.fit.data.Experience
import app.yal.fit.data.Goal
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
    fun deloadHalvesSetsButKeepsAtLeastOne() {
        assertEquals(2, Science.setsForWeek(4, 6, Experience.BEGINNER))
        assertEquals(1, Science.setsForWeek(1, 6, Experience.BEGINNER))
        assertEquals(4, Science.setsForWeek(4, 5, Experience.BEGINNER))
        assertEquals(2, Science.setsForWeek(4, 4, Experience.ADVANCED))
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
