package app.yal.fit.domain

import app.yal.fit.data.Program
import app.yal.fit.data.SessionSkip
import app.yal.fit.data.WorkoutLog
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * How far behind the plan the person is.
 *
 * - [NONE]: nothing unresolved.
 * - [ROLLING]: fewer missed sessions than a full week. The rotation already
 *   carries the missed focus to the next opportunity, so nothing is changed.
 * - [RESYNC]: a full week (or more) of planned sessions went by. Carrying a
 *   backlog forward would leave the plan permanently behind the calendar,
 *   so the rotation is re-aligned to today.
 */
enum class MissLevel { NONE, ROLLING, RESYNC }

data class MissAssessment(
    /** Planned sessions that passed without being trained or skipped. */
    val missed: Int,
    val level: MissLevel,
    val plannedPerWeek: Int,
    /** Sessions trained in the last three weeks. */
    val attendedLast21: Int,
    /** Planned sessions in the last three weeks, excluding deliberate skips. */
    val expectedLast21: Int,
    /** A weekly training-day count the person can realistically keep, when adherence is chronically low. */
    val suggestedDays: Int?,
)

/**
 * Intelligent handling of missed training (see docs/ADAPTIVE.md).
 *
 * The rules follow the missed-workout guidance the app is built on: a miss
 * is never "owed back" (no cramming, no doubling up), the plan continues
 * from the next focus, and a long gap eases the return rather than
 * resuming at full stress. Everything here is a pure function of the
 * program, the logs and the skips, so the same history always gives the
 * same advice.
 */
object Adaptation {

    private const val WINDOW_DAYS = 21L
    private const val LOW_ADHERENCE = 0.5f
    private const val COMEBACK_GAP_DAYS = 14L
    private const val COMEBACK_WINDOW_DAYS = 6L
    private const val CHOICE_WINDOW_WEEKS = 6L

    fun assess(
        program: Program,
        workouts: List<WorkoutLog>,
        skips: List<SessionSkip>,
        today: LocalDate = Schedule.today(),
    ): MissAssessment {
        val planned = Schedule.trainingOffsets(program).size.coerceAtLeast(1)
        val yesterday = today.minusDays(1)
        val pastScheduled = Schedule.scheduledDates(program, yesterday)
        val resolved = Schedule.resolvedCount(workouts, skips)
        val missed = (pastScheduled.size - resolved).coerceAtLeast(0)
        val level = when {
            missed == 0 -> MissLevel.NONE
            missed < planned -> MissLevel.ROLLING
            else -> MissLevel.RESYNC
        }

        val windowStart = today.minusDays(WINDOW_DAYS)
        val attended = workouts.count { log ->
            Schedule.parse(log.dateIso)?.let { !it.isBefore(windowStart) && !it.isAfter(today) } ?: false
        }
        val scheduledInWindow = pastScheduled.count { !it.isBefore(windowStart) }
        val skippedInWindow = skips.count { skip ->
            Schedule.parse(skip.dateIso)?.let { !it.isBefore(windowStart) && !it.isAfter(yesterday) } ?: false
        }
        val expected = (scheduledInWindow - skippedInWindow).coerceAtLeast(0)

        // Only suggest fewer days when there is enough evidence (3+ planned
        // days a week, at least two planned sessions a week over the window)
        // and the person is clearly not keeping up. Never below two days.
        val suggested = if (planned >= 3 && expected >= 2 * 3 &&
            attended.toFloat() / expected < LOW_ADHERENCE
        ) {
            maxOf(2, (attended / 3f).roundToInt()).takeIf { it < planned }
        } else null

        return MissAssessment(
            missed = missed,
            level = level,
            plannedPerWeek = planned,
            attendedLast21 = attended,
            expectedLast21 = expected,
            suggestedDays = suggested,
        )
    }

    /**
     * Skips that re-align the rotation to today: one per missed planned
     * session, for the focus that was due, oldest first. Dates that have no
     * log or skip yet are preferred. Nothing is trained or back-filled; the
     * sessions are simply resolved, so the next due session is the next
     * scheduled one from today on.
     */
    fun resyncSkips(
        program: Program,
        workouts: List<WorkoutLog>,
        skips: List<SessionSkip>,
        today: LocalDate = Schedule.today(),
    ): List<SessionSkip> {
        if (program.days.isEmpty()) return emptyList()
        val pastScheduled = Schedule.scheduledDates(program, today.minusDays(1))
        val resolved = Schedule.resolvedCount(workouts, skips)
        val needed = pastScheduled.size - resolved
        if (needed <= 0) return emptyList()

        val taken = (workouts.map { it.dateIso } + skips.map { it.dateIso }).toSet()
        val free = pastScheduled.filter { Schedule.iso(it) !in taken }
        val chosen = (free + pastScheduled.filter { it !in free }).take(needed).sorted()

        val ordered = program.days.sortedBy { it.index }
        return chosen.mapIndexed { offset, date ->
            SessionSkip(
                dateIso = Schedule.iso(date),
                dayIndex = ordered[(resolved + offset) % ordered.size].index,
            )
        }
    }

    /**
     * Comeback week: the person returned after a gap of two weeks or more
     * and it is still within the first week back. Sets are reduced for that
     * week (see Science.setsForWeek); the load itself is handled by the
     * per-exercise layoff factor, so the two reductions never stack.
     */
    fun comebackActive(workouts: List<WorkoutLog>, today: LocalDate = Schedule.today()): Boolean {
        val dates = workouts.mapNotNull { Schedule.parse(it.dateIso) }.distinct().sorted()
        // The most recent return: the first session after a gap of two weeks or more.
        var returnDate: LocalDate? = null
        for (i in 1 until dates.size) {
            if (ChronoUnit.DAYS.between(dates[i - 1], dates[i]) >= COMEBACK_GAP_DAYS) returnDate = dates[i]
        }
        val back = returnDate ?: return false
        val sinceReturn = ChronoUnit.DAYS.between(back, today)
        return sinceReturn in 0..COMEBACK_WINDOW_DAYS
    }

    /**
     * The [count] weekdays (offsets, 0 = Saturday) the person has actually
     * trained on over the last six weeks. Ties and untrained weekdays fall
     * back to the spaced default for that day count.
     */
    fun weekdaysToKeep(
        workouts: List<WorkoutLog>,
        count: Int,
        today: LocalDate = Schedule.today(),
    ): List<Int> {
        val since = today.minusWeeks(CHOICE_WINDOW_WEEKS)
        val counts = IntArray(7)
        for (log in workouts) {
            val date = Schedule.parse(log.dateIso) ?: continue
            if (date.isBefore(since) || date.isAfter(today)) continue
            counts[Schedule.weekdayOffset(date)] += 1
        }
        val spaced = Schedule.offsets(count)
        val ranked = (0..6).sortedWith(
            compareByDescending<Int> { counts[it] }
                .thenBy { spaced.indexOf(it).let { i -> if (i < 0) 99 else i } }
                .thenBy { it },
        )
        return ranked.take(count.coerceIn(1, 7)).sorted()
    }
}
