package app.yal.fit.domain

import app.yal.fit.data.DayPlan
import app.yal.fit.data.Program
import app.yal.fit.data.WorkoutLog
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Dates and weeks. The Persian week starts on Saturday, so offset 0 is Saturday. */
object Schedule {

    fun today(): LocalDate = LocalDate.now()

    fun iso(date: LocalDate): String = date.toString()

    fun parse(iso: String): LocalDate? = runCatching { LocalDate.parse(iso) }.getOrNull()

    /** 0 = Saturday ... 6 = Friday. */
    fun weekdayOffset(date: LocalDate): Int = (date.dayOfWeek.value + 1) % 7

    /**
     * Which days of the week a plan trains on. The gaps are spread out on
     * purpose: two hard leg days in a row is how plans get abandoned.
     */
    fun offsets(days: Int): List<Int> = when (days) {
        1 -> listOf(0)
        2 -> listOf(0, 3)
        3 -> listOf(0, 2, 4)
        4 -> listOf(0, 1, 3, 4)
        5 -> listOf(0, 1, 2, 4, 5)
        6 -> listOf(0, 1, 2, 3, 4, 5)
        else -> listOf(0, 2, 4)
    }

    /** 1-based week of the plan, cycling after the last week. */
    fun weekNumber(program: Program, date: LocalDate = today()): Int {
        val start = parse(program.startDateIso) ?: return 1
        val days = ChronoUnit.DAYS.between(start, date)
        if (days < 0) return 1
        return (days / 7).toInt() % program.weeks + 1
    }

    fun weekIndexOf(program: Program, isoDate: String): Int {
        val date = parse(isoDate) ?: return weekNumber(program)
        return weekNumber(program, date)
    }

    fun isDeloadWeek(program: Program, week: Int): Boolean = week in program.deloadWeeks

    /** The session planned for that date, if the date is a training day. */
    fun sessionFor(program: Program, date: LocalDate = today()): DayPlan? {
        val offset = weekdayOffset(date)
        val index = offsets(program.days.size).indexOf(offset)
        return if (index >= 0) program.days.getOrNull(index) else null
    }

    /** The next training day, today included. */
    fun nextSession(program: Program, date: LocalDate = today()): Pair<LocalDate, DayPlan>? {
        for (i in 0..13) {
            val day = date.plusDays(i.toLong())
            val session = sessionFor(program, day)
            if (session != null) return day to session
        }
        return null
    }

    /** The day after the current one, used for the "tomorrow" line on a rest day. */
    fun dayAfter(program: Program, date: LocalDate): Pair<LocalDate, DayPlan>? {
        for (i in 1..13) {
            val day = date.plusDays(i.toLong())
            val session = sessionFor(program, day)
            if (session != null) return day to session
        }
        return null
    }

    fun doneToday(workouts: List<WorkoutLog>, date: LocalDate = today()): Boolean =
        workouts.any { it.dateIso == iso(date) }

    /** Saturday of the week that contains [date]. */
    fun weekStart(date: LocalDate): LocalDate {
        val offset = weekdayOffset(date)
        return date.minusDays(offset.toLong())
    }

    fun weekDates(date: LocalDate): List<LocalDate> {
        val start = weekStart(date)
        return (0..6).map { start.plusDays(it.toLong()) }
    }

    fun workoutsThisWeek(workouts: List<WorkoutLog>, date: LocalDate = today()): List<WorkoutLog> {
        val start = weekStart(date)
        val end = start.plusDays(6)
        return workouts.filter { log ->
            val d = parse(log.dateIso) ?: return@filter false
            !d.isBefore(start) && !d.isAfter(end)
        }
    }

    /** Consecutive weeks, counting back from this week, that contain at least one session. */
    fun streak(workouts: List<WorkoutLog>, date: LocalDate = today()): Int {
        if (workouts.isEmpty()) return 0
        val weeks = workouts.mapNotNull { parse(it.dateIso) }.map { weekStart(it) }.toSet()
        var cursor = weekStart(date)
        var count = 0
        while (weeks.contains(cursor) && count < 104) {
            count++
            cursor = cursor.minusWeeks(1)
        }
        return count
    }

    fun weekdayName(date: LocalDate): DayOfWeek = date.dayOfWeek

    /** Weeks since the start, 0-based, for the 12 week progress chart. */
    fun weekSlot(program: Program, date: LocalDate = today()): Int {
        val start = parse(program.startDateIso) ?: return 0
        val days = ChronoUnit.DAYS.between(start, date)
        if (days < 0) return 0
        return (days / 7).toInt().coerceAtMost(program.weeks - 1)
    }
}
