package app.yal.fit

import app.yal.fit.data.CardioPlan
import app.yal.fit.data.Experience
import app.yal.fit.data.Goal
import app.yal.fit.data.NutritionPlan
import app.yal.fit.data.Program
import app.yal.fit.domain.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScheduleTest {

    private fun program(days: Int, startIso: String = "2026-01-05") = Program(
        createdAt = 0L,
        startDateIso = startIso,
        weeks = 12,
        split = app.yal.fit.data.Split.FULL_BODY_3,
        days = (0 until days).map { i ->
            app.yal.fit.data.DayPlan(i, "D$i", app.yal.fit.data.Focus.FULL_BODY, emptyList(), 45)
        },
        volume = emptyList(),
        nutrition = NutritionPlan(1700, 2400, 2200, 140, 60, 200, -200),
        cardio = CardioPlan(2, 25, emptyList(), 50),
        outlook = emptyList(),
        deloadWeeks = listOf(6, 12),
        goal = Goal.MUSCLE,
        experience = Experience.BEGINNER,
    )

    @Test
    fun weekdayOffsetStartsOnSaturday() {
        // 2026-01-03 is a Saturday, 2026-01-04 a Sunday, 2026-01-09 a Friday.
        assertEquals(0, Schedule.weekdayOffset(LocalDate.of(2026, 1, 3)))
        assertEquals(1, Schedule.weekdayOffset(LocalDate.of(2026, 1, 4)))
        assertEquals(6, Schedule.weekdayOffset(LocalDate.of(2026, 1, 9)))
    }

    @Test
    fun offsetsStayInsideTheWeekAndMatchDayCount() {
        for (d in 2..6) {
            val o = Schedule.offsets(d)
            assertEquals(d, o.size)
            assertTrue(o.all { it in 0..6 })
            assertEquals(o.size, o.distinct().size)
        }
        assertEquals(listOf(0, 3), Schedule.offsets(2))
        assertEquals(listOf(0, 1, 2, 3, 4, 5), Schedule.offsets(6))
    }

    @Test
    fun weekNumberCyclesEveryTwelveWeeks() {
        val p = program(3)
        val start = LocalDate.of(2026, 1, 5)
        assertEquals(1, Schedule.weekNumber(p, start))
        assertEquals(2, Schedule.weekNumber(p, start.plusDays(7)))
        assertEquals(1, Schedule.weekNumber(p, start.plusDays(84)))
        assertEquals(1, Schedule.weekNumber(p, start.minusDays(3)))
    }

    @Test
    fun sessionForOnlyOnTrainingDays() {
        val p = program(2) // offsets 0 (Sat) and 3 (Tue)
        assertTrue(Schedule.sessionFor(p, LocalDate.of(2026, 1, 3)) != null) // Saturday
        assertNull(Schedule.sessionFor(p, LocalDate.of(2026, 1, 4))) // Sunday
        val next = Schedule.nextSession(p, LocalDate.of(2026, 1, 4))
        assertEquals(LocalDate.of(2026, 1, 6), next?.first) // Tuesday
    }

    @Test
    fun weekStartIsSaturday() {
        assertEquals(LocalDate.of(2026, 1, 3), Schedule.weekStart(LocalDate.of(2026, 1, 7)))
        assertEquals(7, Schedule.weekDates(LocalDate.of(2026, 1, 7)).size)
    }
}
