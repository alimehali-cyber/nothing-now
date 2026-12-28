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

    private fun program(
        days: Int,
        startIso: String = "2026-01-05",
        weeks: Int = 0,
        trainDays: List<Int> = emptyList(),
        times: Map<Int, Int> = emptyMap(),
    ) = Program(
        createdAt = 0L,
        startDateIso = startIso,
        weeks = weeks,
        trainingDays = trainDays,
        sessionTimes = times,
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
    fun weekNumberKeepsCountingPastTwelveForever() {
        val p = program(3)
        val start = LocalDate.of(2026, 1, 5)
        assertEquals(1, Schedule.weekNumber(p, start))
        assertEquals(2, Schedule.weekNumber(p, start.plusDays(7)))
        assertEquals(12, Schedule.weekNumber(p, start.plusDays(77)))
        assertEquals(13, Schedule.weekNumber(p, start.plusDays(84)))
        assertEquals(53, Schedule.weekNumber(p, start.plusDays(364)))
        assertEquals(1, Schedule.weekNumber(p, start.minusDays(3)))
        assertEquals(12, Schedule.weekSlot(p, start.plusDays(84)))
    }

    @Test
    fun chosenWeekdaysAndTimesDriveTheSchedule() {
        // Sunday (offset 1) and Thursday (offset 4), 08:00 on Sunday only.
        val p = program(2, trainDays = listOf(1, 4), times = mapOf(1 to 480))
        val sunday = LocalDate.of(2026, 1, 4)
        val thursday = LocalDate.of(2026, 1, 8)
        assertEquals(0, Schedule.sessionFor(p, sunday)?.index)
        assertEquals(1, Schedule.sessionFor(p, thursday)?.index)
        assertNull(Schedule.sessionFor(p, LocalDate.of(2026, 1, 3))) // Saturday: rest
        assertEquals(480, Schedule.timeMinutesForDay(p, 0))
        assertEquals(Schedule.DEFAULT_TIME_MINUTES, Schedule.timeMinutesForDay(p, 1))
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
