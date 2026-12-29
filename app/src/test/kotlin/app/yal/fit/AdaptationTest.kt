package app.yal.fit

import app.yal.fit.data.CardioPlan
import app.yal.fit.data.DayPlan
import app.yal.fit.data.Experience
import app.yal.fit.data.Focus
import app.yal.fit.data.Goal
import app.yal.fit.data.NutritionPlan
import app.yal.fit.data.Program
import app.yal.fit.data.SessionSkip
import app.yal.fit.data.SetEntry
import app.yal.fit.data.Split
import app.yal.fit.data.WorkoutLog
import app.yal.fit.domain.Adaptation
import app.yal.fit.domain.MissLevel
import app.yal.fit.domain.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * A three-day plan on Saturday / Monday / Wednesday, starting Saturday
 * 2026-01-03. Saturday 2026-01-24 is exactly three weeks later.
 */
class AdaptationTest {

    private val start = LocalDate.of(2026, 1, 3)
    private val threeWeeksLater = LocalDate.of(2026, 1, 24)

    private fun program(days: Int = 3) = Program(
        createdAt = 0L,
        startDateIso = start.toString(),
        weeks = 0,
        split = Split.FULL_BODY_3,
        days = (0 until days).map { i -> DayPlan(i, "D$i", Focus.FULL_BODY, emptyList(), 45) },
        volume = emptyList(),
        nutrition = NutritionPlan(1700, 2400, 2200, 140, 60, 200, -200),
        cardio = CardioPlan(2, 25, emptyList(), 50),
        outlook = emptyList(),
        deloadWeeks = listOf(6, 12),
        goal = Goal.MUSCLE,
        experience = Experience.BEGINNER,
    )

    private fun log(date: LocalDate, dayIndex: Int = 0) = WorkoutLog(
        id = "w$date",
        dateIso = date.toString(),
        dayIndex = dayIndex,
        week = 1,
        seconds = 3000,
        sets = listOf(SetEntry("ex", 1, 8, 50f, rir = 2)),
    )

    @Test
    fun aMissedWeekIsARESYNCNotAQuietBacklog() {
        val a = Adaptation.assess(program(), emptyList(), emptyList(), threeWeeksLater)
        // Scheduled Sat/Mon/Wed from 3 Jan up to 23 Jan: nine sessions.
        assertEquals(9, a.missed)
        assertEquals(MissLevel.RESYNC, a.level)
    }

    @Test
    fun aSingleMissRollsForwardWithoutChangingThePlan() {
        // Trained on Sat 3 Jan; today is Tue 6 Jan. Mon 5 Jan was missed.
        val a = Adaptation.assess(program(), listOf(log(start)), emptyList(), LocalDate.of(2026, 1, 6))
        assertEquals(1, a.missed)
        assertEquals(MissLevel.ROLLING, a.level)
    }

    @Test
    fun resyncLeavesNoDebtAndIsAppliedOncePerMiss() {
        val p = program()
        val skips = Adaptation.resyncSkips(p, emptyList(), emptyList(), threeWeeksLater)
        assertEquals(9, skips.size)

        val after = Adaptation.assess(p, emptyList(), skips, threeWeeksLater)
        assertEquals(0, after.missed)
        assertEquals(MissLevel.NONE, after.level)
        assertFalse(Schedule.isOverdue(p, emptyList(), skips, threeWeeksLater))
        // A second tap changes nothing.
        assertTrue(Adaptation.resyncSkips(p, emptyList(), skips, threeWeeksLater).isEmpty())
    }

    @Test
    fun resyncSkipsFollowTheRotationOrder() {
        val skips = Adaptation.resyncSkips(program(), emptyList(), emptyList(), threeWeeksLater)
        assertEquals(listOf(0, 1, 2), skips.take(3).map { it.dayIndex })
    }

    @Test
    fun resyncKeepsTrainedSessionsCounted() {
        // Trained the first Saturday; eight planned sessions remain unresolved.
        val p = program()
        val workouts = listOf(log(start))
        val skips = Adaptation.resyncSkips(p, workouts, emptyList(), threeWeeksLater)
        assertEquals(8, skips.size)
        assertEquals(0, Adaptation.assess(p, workouts, skips, threeWeeksLater).missed)
    }

    @Test
    fun comebackWeekAfterALongGap() {
        val workouts = listOf(log(start), log(threeWeeksLater))
        assertTrue(Adaptation.comebackActive(workouts, LocalDate.of(2026, 1, 26)))
        // Only for the first week back.
        assertFalse(Adaptation.comebackActive(workouts, LocalDate.of(2026, 2, 15)))
    }

    @Test
    fun noComebackForAnOrdinaryGapOrFirstSession() {
        assertFalse(Adaptation.comebackActive(listOf(log(start), log(start.plusDays(7))), start.plusDays(8)))
        assertFalse(Adaptation.comebackActive(listOf(log(start)), start.plusDays(1)))
    }

    @Test
    fun fewerDaysSuggestedWhenAdherenceIsChronicallyLow() {
        // One session in three weeks against nine planned.
        val a = Adaptation.assess(program(), listOf(log(LocalDate.of(2026, 1, 10))), emptyList(), threeWeeksLater)
        assertEquals(9, a.expectedLast21)
        assertEquals(1, a.attendedLast21)
        assertEquals(2, a.suggestedDays)
    }

    @Test
    fun noFewerDaysSuggestionWhenTheSessionsAreKept() {
        val everySession = listOf(
            LocalDate.of(2026, 1, 3), LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 7),
            LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 12), LocalDate.of(2026, 1, 14),
            LocalDate.of(2026, 1, 17), LocalDate.of(2026, 1, 19), LocalDate.of(2026, 1, 21),
        ).map { log(it) }
        val a = Adaptation.assess(program(), everySession, emptyList(), threeWeeksLater)
        assertNull(a.suggestedDays)
        assertEquals(MissLevel.NONE, a.level)
    }

    @Test
    fun weekdaysToKeepFollowsWhereThePersonActuallyTrains() {
        val workouts = listOf(
            log(LocalDate.of(2026, 1, 10)), log(LocalDate.of(2026, 1, 17)), // Saturdays
            log(LocalDate.of(2026, 1, 12)), // Monday
        )
        assertEquals(listOf(0, 2), Adaptation.weekdaysToKeep(workouts, 2, threeWeeksLater))
    }
}
