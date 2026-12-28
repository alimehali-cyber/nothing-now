package app.yal.fit

import app.yal.fit.data.Bi
import app.yal.fit.data.BiList
import app.yal.fit.data.CardioEntry
import app.yal.fit.data.Equip
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.data.FoodEntry
import app.yal.fit.data.Goal
import app.yal.fit.data.Level
import app.yal.fit.data.MuscleShare
import app.yal.fit.data.Pattern
import app.yal.fit.data.ReadinessEntry
import app.yal.fit.data.SetEntry
import app.yal.fit.data.UserProfile
import app.yal.fit.data.WeightEntry
import app.yal.fit.data.WorkoutLog
import app.yal.fit.domain.Science
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Phase 8 smart-coach layer: cross-domain patterns explained in priority
 * order, silent on thin data, capped at three. These tests pin both the
 * triggers and the silence — filler is the failure mode being avoided.
 */
class CoachInsightsTest {

    private val today: LocalDate = LocalDate.of(2026, 1, 20)

    private fun profile(
        goal: Goal = Goal.MUSCLE,
        trainingDays: List<Int> = listOf(0, 2, 4),
    ) = UserProfile(
        name = "Test",
        age = 30,
        weightKg = 80f,
        heightCm = 180,
        goal = goal,
        trainingDays = trainingDays,
    )

    private fun exercise(id: String) = ExerciseInfo(
        id = id,
        name = Bi(id, id),
        pattern = Pattern.SQUAT,
        level = Level.BEGINNER,
        kind = app.yal.fit.data.Kind.STRENGTH,
        equipment = listOf(Equip.BODYWEIGHT),
        tempo = Bi("2-0-2", "2-0-2"),
        cues = BiList(listOf("cue"), listOf("cue")),
        frames = 10,
        fps = 10,
        muscles = listOf(MuscleShare("Quads", 1.0f)),
        mistakes = emptyList(),
    )

    private fun workout(
        dateIso: String,
        exerciseId: String = "ex",
        weightKg: Float = 60f,
        reps: Int = 5,
        sets: Int = 3,
    ) = WorkoutLog(
        id = "$dateIso-$exerciseId-$weightKg-$reps-$sets",
        dateIso = dateIso,
        dayIndex = 0,
        week = 1,
        seconds = 1800,
        sets = (0 until sets).map { SetEntry(exerciseId, it, reps, weightKg, 2) },
    )

    private fun insights(
        person: UserProfile? = profile(),
        workouts: List<WorkoutLog> = emptyList(),
        weights: List<WeightEntry> = emptyList(),
        food: List<FoodEntry> = emptyList(),
        readiness: List<ReadinessEntry> = emptyList(),
        cardio: List<CardioEntry> = emptyList(),
        withExercises: Boolean = false,
    ) = Science.coachInsights(
        profile = person,
        workouts = workouts,
        skippedSessions = emptyList(),
        weights = weights,
        foodEntries = food,
        readinessEntries = readiness,
        cardioEntries = cardio,
        exerciseInfo = { id -> if (withExercises) exercise(id) else null },
        today = today,
    )

    private fun roughWeek() = listOf(
        ReadinessEntry("2026-01-08", sleepMinutes = 300, soreness = 2),
        ReadinessEntry("2026-01-11", sleepMinutes = 320, soreness = 5),
        ReadinessEntry("2026-01-14", sleepMinutes = 300, soreness = 3, jointPain = true),
        ReadinessEntry("2026-01-17", sleepMinutes = 480, soreness = 2),
        ReadinessEntry("2026-01-19", sleepMinutes = 500, soreness = 4),
    )

    @Test
    fun recoveryPatternNamesRepeatedRoughCheckIns() {
        val result = insights(readiness = roughWeek())
        val recovery = result.firstOrNull { it.kind == Science.CoachInsightKind.RECOVERY_PATTERN }
        assertTrue(recovery != null)
        assertEquals(Science.CoachInsightKind.RECOVERY_PATTERN, result.first().kind)
        assertEquals(5, recovery!!.checkIns)
        assertEquals(3, recovery.poorSleepDays)
        assertEquals(2, recovery.verySoreDays)
        assertEquals(1, recovery.jointPainDays)
    }

    @Test
    fun recoveryPatternStaysSilentOnThinOrCleanData() {
        val thin = listOf(
            ReadinessEntry("2026-01-18", sleepMinutes = 240, soreness = 5, jointPain = true),
            ReadinessEntry("2026-01-19", sleepMinutes = 240, soreness = 5, jointPain = true),
            ReadinessEntry("2026-01-20", sleepMinutes = 240, soreness = 5, jointPain = true),
        )
        assertFalse(insights(readiness = thin).any { it.kind == Science.CoachInsightKind.RECOVERY_PATTERN })

        val clean = (0 until 6).map { i ->
            ReadinessEntry(today.minusDays(i.toLong()).toString(), sleepMinutes = 480, soreness = 2)
        }
        assertFalse(insights(readiness = clean).any { it.kind == Science.CoachInsightKind.RECOVERY_PATTERN })
    }

    @Test
    fun weightTrendSpeaksWhenMovingAwayFromFatLossGoal() {
        val rising = (0 until 20).map { i ->
            WeightEntry(LocalDate.of(2026, 1, 1).plusDays(i.toLong()).toString(), 80f + i * 0.05f)
        }
        val result = insights(person = profile(goal = Goal.FAT_LOSS), weights = rising)
        val trend = result.firstOrNull { it.kind == Science.CoachInsightKind.WEIGHT_TREND }
        assertTrue(trend != null)
        assertTrue("trend ${trend!!.trendKgPerWeek} should be clearly up", trend.trendKgPerWeek > 0.15f)
    }

    @Test
    fun weightTrendStaysSilentWhenMovingWithTheGoal() {
        val falling = (0 until 20).map { i ->
            WeightEntry(LocalDate.of(2026, 1, 1).plusDays(i.toLong()).toString(), 80f - i * 0.03f)
        }
        val result = insights(person = profile(goal = Goal.FAT_LOSS), weights = falling)
        assertFalse(result.any { it.kind == Science.CoachInsightKind.WEIGHT_TREND })
    }

    @Test
    fun proteinConsistencySpeaksWhenTargetRarelyReached() {
        val food = (0 until 6).map { i ->
            FoodEntry("f$i", today.minusDays(i.toLong()).toString(), "meal", 2000, 10)
        }
        val result = insights(food = food)
        val protein = result.firstOrNull { it.kind == Science.CoachInsightKind.PROTEIN_CONSISTENCY }
        assertTrue(protein != null)
        assertEquals(6, protein!!.daysLogged)
        assertEquals(0, protein.proteinHitDays)
    }

    @Test
    fun proteinConsistencyStaysSilentWhenTargetUsuallyReached() {
        val food = (0 until 6).map { i ->
            FoodEntry("f$i", today.minusDays(i.toLong()).toString(), "meal", 2600, 220)
        }
        assertFalse(insights(food = food).any { it.kind == Science.CoachInsightKind.PROTEIN_CONSISTENCY })
    }

    @Test
    fun cardioGapComparesLoggedMinutesWithFourWeekPlan() {
        val result = insights(
            person = profile(goal = Goal.HEALTH),
            workouts = listOf(workout("2025-12-20")),
            cardio = listOf(CardioEntry("c1", "2026-01-15", 30)),
        )
        val gap = result.firstOrNull { it.kind == Science.CoachInsightKind.CARDIO_GAP }
        assertTrue(gap != null)
        assertEquals(30, gap!!.minutesLogged)
        assertEquals(360, gap.minutesTarget) // HEALTH plan: 3 x 30 min/week, x4 weeks
    }

    @Test
    fun cardioGapStaysSilentWithoutFourWeeksOfHistory() {
        val result = insights(
            person = profile(goal = Goal.HEALTH),
            cardio = listOf(CardioEntry("c1", "2026-01-15", 30)),
        )
        assertFalse(result.any { it.kind == Science.CoachInsightKind.CARDIO_GAP })
    }

    @Test
    fun trainingRhythmComparesCompletedDaysWithChosenWeekdays() {
        val result = insights(
            workouts = listOf(workout("2025-12-20"), workout("2026-01-18")),
        )
        val rhythm = result.firstOrNull { it.kind == Science.CoachInsightKind.TRAINING_RHYTHM }
        assertTrue(rhythm != null)
        assertEquals(1, rhythm!!.sessionsCompleted)
        assertEquals(6, rhythm.sessionsPlanned) // 3 chosen days/week x 2 weeks
    }

    @Test
    fun recentRecordCelebratesLatestBestEstimated1Rm() {
        val result = insights(
            workouts = listOf(
                workout("2026-01-06", weightKg = 60f),
                workout("2026-01-13", weightKg = 60f),
                workout("2026-01-19", weightKg = 65f),
            ),
            withExercises = true,
        )
        val record = result.firstOrNull { it.kind == Science.CoachInsightKind.RECENT_RECORD }
        assertTrue(record != null)
        assertEquals("ex", record!!.exerciseId)
    }

    @Test
    fun insightsAreCappedAndRecoveryLeads() {
        val food = (0 until 6).map { i ->
            FoodEntry("f$i", today.minusDays(i.toLong()).toString(), "meal", 2000, 10)
        }
        val result = insights(
            workouts = listOf(workout("2025-12-20"), workout("2026-01-18")),
            food = food,
            readiness = roughWeek(),
        )
        assertEquals(3, result.size)
        assertEquals(Science.CoachInsightKind.RECOVERY_PATTERN, result.first().kind)
        assertTrue(result.any { it.kind == Science.CoachInsightKind.PROTEIN_CONSISTENCY })
        assertFalse(result.any { it.kind == Science.CoachInsightKind.TRAINING_RHYTHM })
    }

    @Test
    fun nullProfileStaysSilent() {
        assertTrue(insights(person = null, readiness = roughWeek()).isEmpty())
    }
}
