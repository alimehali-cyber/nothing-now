package app.yal.fit

import app.yal.fit.data.Experience
import app.yal.fit.data.Goal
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
        // Deload maintains intensity (~95% of working load) while volume is halved.
        assertEquals(57.5f, Science.nextWeight(sets(60f, 10, rir = 2), 8, 12, 2, 2.5f, true)!!, 0.01f)
        assertNull(Science.nextWeight(emptyList(), 8, 12, 2, 2.5f, false))
        assertNull(Science.nextWeight(sets(0f, 10), 8, 12, 2, 2.5f, false))
    }

    @Test
    fun nextTargetSupportsReEntryModalWeightAndRepTargets() {
        val reEntry14 = Science.nextTarget(sets(100f, 12, rir = 2), 8, 12, 2, 2.5f, false, daysSinceLastSession = 14)!!
        assertEquals(90f, reEntry14.weightKg, 0.01f)
        assertEquals(Science.TargetReason.RE_ENTRY, reEntry14.reason)
        assertEquals(listOf(8, 8, 8), reEntry14.targetReps)

        val reEntry30 = Science.nextTarget(sets(100f, 12, rir = 2), 8, 12, 2, 2.5f, false, daysSinceLastSession = 30)!!
        assertEquals(80f, reEntry30.weightKg, 0.01f)

        val mixed = listOf(
            SetEntry("ex", 0, 10, 40f, rir = 5, type = app.yal.fit.data.SetType.WARMUP),
            SetEntry("ex", 1, 6, 100f, rir = 1),
            SetEntry("ex", 2, 10, 80f, rir = 2),
            SetEntry("ex", 3, 10, 80f, rir = 2),
            SetEntry("ex", 4, 10, 80f, rir = 2),
        )
        val target = Science.nextTarget(mixed, 8, 12, 2, 2.5f, false)!!
        assertEquals(80f, target.weightKg, 0.01f)
        assertEquals(Science.TargetReason.PROGRESS_REPS, target.reason)
        assertEquals(listOf(11, 10, 10), target.targetReps)
    }

    @Test
    fun deloadHalvesSetsButKeepsAtLeastOne() {
        assertEquals(2, Science.setsForWeek(4, 6, Experience.BEGINNER))
        assertEquals(1, Science.setsForWeek(1, 6, Experience.BEGINNER))
        assertEquals(4, Science.setsForWeek(4, 5, Experience.BEGINNER))
        assertEquals(2, Science.setsForWeek(4, 4, Experience.ADVANCED))
    }

    @Test
    fun blockVolumeRampAndAutoregulationCheckIns() {
        // Beginner block is 6 weeks: build week 5 ramps +1 set, week 6 deloads to half.
        assertEquals(3, Science.setsForWeek(3, 1, Experience.BEGINNER, readinessScore = 4))
        assertEquals(4, Science.setsForWeek(3, 5, Experience.BEGINNER, readinessScore = 4))
        assertEquals(2, Science.setsForWeek(3, 6, Experience.BEGINNER, readinessScore = 4))
        // Low readiness (<= 2) trims 1 set and adds +1 RIR buffer.
        assertEquals(2, Science.setsForWeek(3, 1, Experience.BEGINNER, readinessScore = 2))
        assertEquals(3, Science.rirForWeek(2, 1, Experience.BEGINNER, readinessScore = 2))
        assertEquals(4, Science.rirForWeek(2, 6, Experience.BEGINNER, readinessScore = 4))

        // Per-muscle feedback: high soreness or joint discomfort -> -1; fresh + comfortable -> +1.
        assertEquals(-1, Science.volumeAdjustment(listOf(app.yal.fit.data.MuscleFeedback("Chest", soreness = 3, jointComfort = 3))))
        assertEquals(-1, Science.volumeAdjustment(listOf(app.yal.fit.data.MuscleFeedback("Chest", soreness = 1, jointComfort = 1))))
        assertEquals(1, Science.volumeAdjustment(listOf(app.yal.fit.data.MuscleFeedback("Chest", soreness = 1, jointComfort = 3))))
        assertEquals(0, Science.volumeAdjustment(listOf(app.yal.fit.data.MuscleFeedback("Chest", soreness = 2, jointComfort = 3))))
    }

    @Test
    fun warmupSetsAndPlateBreakdownWorkCleanly() {
        val warmups = Science.warmupSets(100f, barKg = 20f, stepKg = 2.5f)
        assertTrue(warmups.isNotEmpty())
        assertTrue(warmups.all { it.weightKg < 100f && it.type == app.yal.fit.data.SetType.WARMUP })
        assertEquals(20f, warmups.first().weightKg, 0.01f)
        assertTrue(Science.warmupSets(20f, barKg = 20f).isEmpty())

        val plates = Science.plateBreakdown(100f, barKg = 20f)
        assertEquals(100f, plates.achievedKg, 0.01f)
        assertEquals(0f, plates.remainderKg, 0.01f)
        assertEquals(listOf(25f to 1, 15f to 1), plates.perSide)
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
}
