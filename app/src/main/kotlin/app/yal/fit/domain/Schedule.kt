package app.yal.fit.domain

import app.yal.fit.data.DayPlan
import app.yal.fit.data.Program
import app.yal.fit.data.SessionSkip
import app.yal.fit.data.UserProfile
import app.yal.fit.data.WorkoutLog
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * The weekdays a profile actually trains on: the person's own choice when
 * they made one, otherwise the spaced default for their day count (which is
 * also how profiles saved before weekday choice existed keep working).
 */
fun UserProfile.effectiveTrainingDays(): List<Int> {
    val chosen = trainingDays.filter { it in 0..6 }.distinct().sorted()
    return chosen.ifEmpty { Schedule.offsets(daysPerWeek) }
}

/** Dates and weeks. The Persian week starts on Saturday, so offset 0 is Saturday. */
object Schedule {

    /** Default session start, 17:00, when a day has no chosen time. */
    const val DEFAULT_TIME_MINUTES = 17 * 60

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
        7 -> (0..6).toList()
        else -> listOf(0, 2, 4)
    }

    /**
     * 1-based week of the plan. The plan is open-ended: weeks keep counting
     * past twelve (13, 30, 80...) instead of cycling back to week one.
     */
    fun weekNumber(program: Program, date: LocalDate = today()): Int {
        val start = parse(program.startDateIso) ?: return 1
        val days = ChronoUnit.DAYS.between(start, date)
        if (days < 0) return 1
        return (days / 7).toInt() + 1
    }

    fun weekIndexOf(program: Program, isoDate: String): Int {
        val date = parse(isoDate) ?: return weekNumber(program)
        return weekNumber(program, date)
    }

    /**
     * Deload weeks repeat every block (see Science.isDeload), so an
     * open-ended plan keeps easing off forever, not just in the first twelve.
     */
    fun isDeloadWeek(program: Program, week: Int): Boolean = Science.isDeload(week, program.experience)

    /** Fatigue-aware deload check using the logged history (see Science.assessDeload). */
    fun isDeloadWeek(
        program: Program,
        week: Int,
        workouts: List<WorkoutLog>,
        skippedSessions: List<SessionSkip>,
        date: LocalDate = today(),
    ): Boolean = Science.isDeload(week, program.experience, workouts, skippedSessions, date)

    /** The weekday offsets this program is scheduled on (its own choice, or the legacy default). */
    fun trainingOffsets(program: Program): List<Int> {
        val chosen = program.trainingDays.filter { it in 0..6 }.distinct().sorted()
        return chosen.ifEmpty { offsets(program.days.size) }
    }

    /** The session planned for that date, if the date is one of the chosen training days. */
    fun sessionFor(program: Program, date: LocalDate = today()): DayPlan? {
        val offset = weekdayOffset(date)
        val index = trainingOffsets(program).indexOf(offset)
        return if (index >= 0) program.days.getOrNull(index) else null
    }

    /** Planned start time (minutes from midnight) for a weekday offset. */
    fun timeMinutesFor(program: Program, offset: Int): Int =
        program.sessionTimes[offset] ?: DEFAULT_TIME_MINUTES

    /** Planned start time for the day at [dayIndex] in the program. */
    fun timeMinutesForDay(program: Program, dayIndex: Int): Int {
        val offset = trainingOffsets(program).getOrNull(dayIndex) ?: return DEFAULT_TIME_MINUTES
        return timeMinutesFor(program, offset)
    }

    // ------------------------------------------------------------ rotation
    //
    // The chosen weekdays say *when* a person intends to train; they do not
    // hard-assign a focus to a weekday forever. Sessions rotate in order:
    // every finished or explicitly skipped session advances the pointer by
    // one. That is the model mature program apps converge on (wger's routine
    // advance / "needs logs to advance", openGym's rotation mode): miss a
    // day and the missed session is simply next, instead of vanishing from
    // the week while the calendar moves on. Skipping explicitly ("not
    // today") resolves the occurrence and moves on — the focus returns next
    // cycle, with no debt and no doubling up. For low-frequency plans (1–3
    // days) this is exactly the shift-the-week-forward advice in the
    // missed-workout literature; for higher-frequency plans the explicit
    // skip is the one-tap way to carry on with the next scheduled focus.

    /** How many scheduled occurrences have been resolved (trained or explicitly skipped). */
    fun resolvedCount(workouts: List<WorkoutLog>, skips: List<SessionSkip>): Int =
        workouts.size + skips.size

    /** Index (into [Program.days]) of the next session in the rotation. */
    fun nextDayIndex(program: Program, workouts: List<WorkoutLog>, skips: List<SessionSkip>): Int {
        if (program.days.isEmpty()) return 0
        // Use the sessions' own positions, not list order: days are stored
        // 0..n-1, and the pointer is positional in that same order.
        val ordered = program.days.sortedBy { it.index }
        val pointer = resolvedCount(workouts, skips) % ordered.size
        return ordered[pointer].index
    }

    /** The next session in the rotation, whatever weekday it falls on. */
    fun nextDueDay(program: Program, workouts: List<WorkoutLog>, skips: List<SessionSkip>): DayPlan? =
        program.days.firstOrNull { it.index == nextDayIndex(program, workouts, skips) }

    /**
     * Training weeks actually completed: a "week" of the block/deload rhythm
     * is [Program.days].size finished sessions, not seven calendar days since
     * the start date — and deliberately skipped sessions do not count either,
     * because a deload should follow training that actually happened. Someone
     * who missed two weeks in month two is in training week 5, not calendar
     * week 9 — and the deload arrives after the work it is meant to relieve.
     */
    fun effectiveWeekNumber(program: Program, workouts: List<WorkoutLog>): Int {
        if (program.days.isEmpty()) return 1
        return (workouts.size / program.days.size) + 1
    }

    /** Scheduled training dates from the program start up to and including [to]. */
    fun scheduledDates(program: Program, to: LocalDate = today()): List<LocalDate> {
        val start = parse(program.startDateIso) ?: return emptyList()
        if (to.isBefore(start)) return emptyList()
        val offsets = trainingOffsets(program).toSet()
        val result = mutableListOf<LocalDate>()
        var cursor = start
        var guard = 0
        while (!cursor.isAfter(to) && guard < 5000) {
            if (weekdayOffset(cursor) in offsets) result += cursor
            cursor = cursor.plusDays(1)
            guard += 1
        }
        return result
    }

    /** Number of scheduled occurrences up to and including [to]. */
    fun scheduledOccurrences(program: Program, to: LocalDate = today()): Int =
        scheduledDates(program, to).size

    /**
     * The calendar date the next session in the rotation is expected on:
     * the (resolvedCount)-th scheduled occurrence since the start. In the
     * past means the session is overdue and is offered as a catch-up today;
     * in the future means the person is ahead of the calendar (e.g. they
     * trained on a rest day) and the weekdays re-align naturally.
     */
    fun dueDate(program: Program, workouts: List<WorkoutLog>, skips: List<SessionSkip>): LocalDate? {
        val start = parse(program.startDateIso) ?: return null
        val horizon = maxOf(today(), start).plusDays(366)
        return scheduledDates(program, horizon).getOrNull(resolvedCount(workouts, skips))
    }

    /** True when the next session in the rotation was expected before [date] and has not happened. */
    fun isOverdue(program: Program, workouts: List<WorkoutLog>, skips: List<SessionSkip>, date: LocalDate = today()): Boolean {
        val due = dueDate(program, workouts, skips) ?: return false
        return due.isBefore(date)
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

    /**
     * Consecutive weeks that contain at least one session, counting back
     * from this week. A current week with no session yet does not break the
     * streak (the week is still in progress): counting then starts from
     * last week, so the streak only resets once a full week is missed.
     */
    fun streak(workouts: List<WorkoutLog>, date: LocalDate = today()): Int {
        if (workouts.isEmpty()) return 0
        val weeks = workouts.mapNotNull { parse(it.dateIso) }.map { weekStart(it) }.toSet()
        var cursor = weekStart(date)
        if (!weeks.contains(cursor)) cursor = cursor.minusWeeks(1)
        var count = 0
        while (weeks.contains(cursor) && count < 104) {
            count++
            cursor = cursor.minusWeeks(1)
        }
        return count
    }

    fun weekdayName(date: LocalDate): DayOfWeek = date.dayOfWeek

    /** Weeks since the start, 0-based, for the progress chart. Unbounded. */
    fun weekSlot(program: Program, date: LocalDate = today()): Int {
        val start = parse(program.startDateIso) ?: return 0
        val days = ChronoUnit.DAYS.between(start, date)
        if (days < 0) return 0
        return (days / 7).toInt()
    }
}
