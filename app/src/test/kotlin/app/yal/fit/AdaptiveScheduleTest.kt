package app.yal.fit

import app.yal.fit.data.Bi
import app.yal.fit.data.BiList
import app.yal.fit.data.CardioPlan
import app.yal.fit.data.DayPlan
import app.yal.fit.data.Equip
import app.yal.fit.data.EquipmentAccess
import app.yal.fit.data.Experience
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.data.Focus
import app.yal.fit.data.Goal
import app.yal.fit.data.Kind
import app.yal.fit.data.Level
import app.yal.fit.data.Limitation
import app.yal.fit.data.MuscleShare
import app.yal.fit.data.NutritionPlan
import app.yal.fit.data.Pattern
import app.yal.fit.data.Program
import app.yal.fit.data.SessionSkip
import app.yal.fit.data.SetEntry
import app.yal.fit.data.Split
import app.yal.fit.data.UserProfile
import app.yal.fit.data.WorkoutLog
import app.yal.fit.domain.Schedule
import app.yal.fit.domain.Science
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The rotation model: chosen weekdays say when training is intended, the
 * sequence of sessions says what is next. These tests pin down what happens
 * when life intervenes — the cases the old weekday-only schedule got wrong
 * by silently dropping the missed focus for the rest of that week.
 */
class AdaptiveScheduleTest {

    // 2026-01-03 is a Saturday. Offsets [0, 2, 4] train Sat / Mon / Wed.
    private fun program(startIso: String = "2026-01-03") = Program(
        createdAt = 0L,
        startDateIso = startIso,
        weeks = 0,
        trainingDays = listOf(0, 2, 4),
        sessionTimes = emptyMap(),
        split = Split.FULL_BODY_3,
        days = (0 until 3).map { i -> DayPlan(i, "D$i", Focus.FULL_BODY, emptyList(), 45) },
        volume = emptyList(),
        nutrition = NutritionPlan(1700, 2400, 2200, 140, 60, 200, -200),
        cardio = CardioPlan(3, 30, emptyList(), 90),
        outlook = emptyList(),
        deloadWeeks = listOf(6, 12),
        goal = Goal.MUSCLE,
        experience = Experience.BEGINNER,
    )

    private fun log(dateIso: String, dayIndex: Int, exerciseId: String = "ex") = WorkoutLog(
        id = "$dateIso-$dayIndex",
        dateIso = dateIso,
        dayIndex = dayIndex,
        week = 1,
        seconds = 1800,
        sets = listOf(SetEntry(exerciseId, 0, 10, 50f)),
    )

    @Test
    fun perfectAdherencePointerMatchesWeekday() {
        val p = program()
        val workouts = listOf(log("2026-01-03", 0)) // Saturday A done
        val monday = LocalDate.of(2026, 1, 5)
        assertEquals(1, Schedule.nextDayIndex(p, workouts, emptyList()))
        assertEquals(
            Schedule.sessionFor(p, monday)?.index,
            Schedule.nextDueDay(p, workouts, emptyList())?.index,
        )
    }

    @Test
    fun missedDayRollsForwardInsteadOfDroppingTheFocus() {
        val p = program()
        // Saturday done, Monday missed entirely, it is now Wednesday.
        val workouts = listOf(log("2026-01-03", 0))
        val wednesday = LocalDate.of(2026, 1, 7)
        assertEquals(2, Schedule.sessionFor(p, wednesday)?.index) // calendar says C
        // Rotation says B, the missed session — it is offered today, and the
        // week shifts by one rather than losing a focus until next week.
        assertEquals(1, Schedule.nextDueDay(p, workouts, emptyList())?.index)
        assertEquals(LocalDate.of(2026, 1, 5), Schedule.dueDate(p, workouts, emptyList()))
        assertTrue(Schedule.isOverdue(p, workouts, emptyList(), wednesday))
    }

    @Test
    fun explicitSkipAdvancesTheRotationAndExcusesTheSession() {
        val p = program()
        val workouts = listOf(log("2026-01-03", 0))
        // Monday explicitly skipped: carry on with Wednesday's session.
        val skips = listOf(SessionSkip("2026-01-05", 1))
        assertEquals(2, Schedule.nextDayIndex(p, workouts, skips))
        assertEquals(LocalDate.of(2026, 1, 7), Schedule.dueDate(p, workouts, skips))
        assertFalse(Schedule.isOverdue(p, workouts, skips, LocalDate.of(2026, 1, 7)))
        assertTrue(Schedule.isOverdue(p, workouts, skips, LocalDate.of(2026, 1, 8)))
    }

    @Test
    fun trainingOnARestDayRealignsTheCalendar() {
        val p = program()
        // Saturday A on time; B caught up on Tuesday (a rest day).
        val workouts = listOf(log("2026-01-03", 0), log("2026-01-06", 1))
        val wednesday = LocalDate.of(2026, 1, 7)
        // Wednesday now offers C — its calendar session — instead of repeating B.
        assertEquals(2, Schedule.nextDueDay(p, workouts, emptyList())?.index)
        assertEquals(Schedule.sessionFor(p, wednesday)?.index, 2)
    }

    @Test
    fun effectiveWeekCountsTrainingNotCalendar() {
        val p = program()
        assertEquals(1, Schedule.effectiveWeekNumber(p, emptyList()))
        val threeWeeks = (0 until 15).map { i -> log("2026-01-03", i % 3) }
        // Fifteen finished sessions on a 3-day plan = five training weeks,
        // whatever the calendar says; week 6 is the beginner deload.
        assertEquals(6, Schedule.effectiveWeekNumber(p, threeWeeks))
        assertTrue(Schedule.isDeloadWeek(p, Schedule.effectiveWeekNumber(p, threeWeeks)))
        // Even if those fifteen sessions took nine calendar weeks to happen.
        val stretched = (0 until 15).map { i ->
            log(LocalDate.of(2026, 1, 3).plusDays((i * 4).toLong()).toString(), i % 3)
        }
        assertEquals(6, Schedule.effectiveWeekNumber(p, stretched))
        assertEquals(9, Schedule.weekNumber(p, LocalDate.of(2026, 3, 4)))
    }

    @Test
    fun scheduledOccurrencesCountChosenWeekdays() {
        val p = program()
        assertEquals(3, Schedule.scheduledOccurrences(p, LocalDate.of(2026, 1, 7)))
        assertEquals(6, Schedule.scheduledOccurrences(p, LocalDate.of(2026, 1, 14)))
        assertEquals(0, Schedule.scheduledOccurrences(p, LocalDate.of(2026, 1, 2)))
    }

    @Test
    fun layoffBandsAreMildEarlyAndSteeperLater() {
        assertEquals(1f, Science.layoffFactor(10, 30), 0.001f)
        assertEquals(1f, Science.layoffFactor(21, 30), 0.001f)
        assertEquals(0.92f, Science.layoffFactor(28, 30), 0.001f)
        assertEquals(0.85f, Science.layoffFactor(50, 30), 0.001f)
        assertEquals(0.75f, Science.layoffFactor(100, 30), 0.001f)
        // Older lifters lose ground a little faster (Bosquet et al. 2013).
        assertEquals(0.80f, Science.layoffFactor(50, 70), 0.001f)
        assertEquals(1f, Science.layoffFactor(10, 70), 0.001f)
    }

    @Test
    fun daysSinceLastTrainingUsesTheExerciseThenAnyWorkout() {
        val workouts = listOf(
            log("2026-01-05", 0, exerciseId = "squat"),
            log("2026-01-12", 1, exerciseId = "press"),
        )
        val today = LocalDate.of(2026, 1, 20)
        assertEquals(15, Science.daysSinceLastTraining(workouts, today, exerciseId = "squat"))
        assertEquals(8, Science.daysSinceLastTraining(workouts, today, exerciseId = "press"))
        // An exercise never trained falls back to the last session overall.
        assertEquals(8, Science.daysSinceLastTraining(workouts, today, exerciseId = "deadlift"))
        assertEquals(8, Science.daysSinceLastTraining(workouts, today))
        assertNull(Science.daysSinceLastTraining(emptyList(), today))
    }

    private fun sets(reps: Int, rir: Int? = 2, count: Int): List<SetEntry> =
        (0 until count).map { SetEntry("ex", it, reps, 60f, rir) }

    @Test
    fun partialSessionDoesNotEarnAPlateIncrease() {
        // One set at the top of the range out of a prescribed four: hold.
        assertEquals(
            60f,
            Science.nextWeight(sets(12, count = 1), 8, 12, 2, 2.5f, false, prescribedSets = 4)!!,
            0.01f,
        )
        // Two sets out of five: still hold.
        assertEquals(
            60f,
            Science.nextWeight(sets(12, count = 2), 8, 12, 2, 2.5f, false, prescribedSets = 5)!!,
            0.01f,
        )
        // Three of four at the top: that is a full performance, progress.
        assertEquals(
            62.5f,
            Science.nextWeight(sets(12, count = 3), 8, 12, 2, 2.5f, false, prescribedSets = 4)!!,
            0.01f,
        )
    }

    private fun exercise(
        id: String,
        pattern: Pattern,
        equipment: List<Equip>,
        primary: String = "Quads",
        level: Level = Level.BEGINNER,
        safety: List<Limitation> = emptyList(),
        compound: Boolean = true,
    ) = ExerciseInfo(
        id = id,
        name = Bi(id, id),
        pattern = pattern,
        level = level,
        kind = Kind.STRENGTH,
        equipment = equipment,
        compound = compound,
        tempo = Bi("2-0-2", "2-0-2"),
        cues = BiList(listOf("cue"), listOf("cue")),
        safety = safety,
        frames = 10,
        fps = 10,
        muscles = listOf(MuscleShare(primary, 1f)),
        mistakes = emptyList(),
    )

    @Test
    fun swapCandidatesMatchPatternMuscleAndKit() {
        val profile = UserProfile(
            name = "Test",
            age = 30,
            weightKg = 75f,
            heightCm = 175,
            equipment = EquipmentAccess.GYM,
            experience = Experience.BEGINNER,
            limitations = listOf(Limitation.KNEE),
        )
        val original = exercise("barbell-squat", Pattern.SQUAT, listOf(Equip.BARBELL))
        val machineSquat = exercise("hack-squat", Pattern.SQUAT, listOf(Equip.MACHINE))
        val kneeRisky = exercise("deep-squat", Pattern.SQUAT, listOf(Equip.DUMBBELL), safety = listOf(Limitation.KNEE))
        val hinge = exercise("deadlift", Pattern.HINGE, listOf(Equip.BARBELL), primary = "Glutes")
        val pool = listOf(original, machineSquat, kneeRisky, hinge)

        val candidates = Science.swapCandidates(
            original = original,
            pool = pool,
            profile = profile,
            alreadyInSession = setOf("barbell-squat"),
            historyIds = setOf("hack-squat"),
        )
        // Only the machine squat survives: knee-risky is filtered by the
        // reported limitation, the hinge is a different pattern entirely.
        assertEquals(listOf("hack-squat"), candidates.map { it.id })
    }

    @Test
    fun swapCandidatesNeverOfferWhatIsAlreadyInTheSession() {
        val profile = UserProfile(
            name = "Test",
            age = 30,
            weightKg = 75f,
            heightCm = 175,
            equipment = EquipmentAccess.BODYWEIGHT,
            experience = Experience.ADVANCED,
        )
        val original = exercise("push-up", Pattern.H_PUSH, listOf(Equip.BODYWEIGHT), primary = "Chest")
        val inSession = exercise("bench-press", Pattern.H_PUSH, listOf(Equip.BODYWEIGHT), primary = "Chest")
        val available = exercise("floor-press", Pattern.H_PUSH, listOf(Equip.BODYWEIGHT), primary = "Chest")
        val candidates = Science.swapCandidates(
            original = original,
            pool = listOf(original, inSession, available),
            profile = profile,
            alreadyInSession = setOf("push-up", "bench-press"),
            historyIds = emptySet(),
        )
        assertEquals(listOf("floor-press"), candidates.map { it.id })
    }
}
