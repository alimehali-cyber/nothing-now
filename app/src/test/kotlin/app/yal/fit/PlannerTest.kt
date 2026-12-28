package app.yal.fit

import app.yal.fit.data.Bi
import app.yal.fit.data.BiList
import app.yal.fit.data.Equip
import app.yal.fit.data.EquipmentAccess
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.data.Experience
import app.yal.fit.data.Kind
import app.yal.fit.data.Level
import app.yal.fit.data.ItemRole
import app.yal.fit.data.Library
import app.yal.fit.data.LibraryFile
import app.yal.fit.data.MuscleShare
import app.yal.fit.data.Pattern
import app.yal.fit.data.SetEntry
import app.yal.fit.data.Split
import app.yal.fit.data.UserProfile
import app.yal.fit.data.WorkoutLog
import app.yal.fit.domain.Planner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlannerTest {

    private fun exercise(id: String, pattern: Pattern, kind: Kind = Kind.STRENGTH) = ExerciseInfo(
        id = id,
        name = Bi(id, id),
        pattern = pattern,
        level = Level.BEGINNER,
        kind = kind,
        equipment = listOf(Equip.BODYWEIGHT),
        tempo = Bi("2-0-2", "2-0-2"),
        cues = BiList(listOf("cue"), listOf("cue")),
        frames = 10,
        fps = 10,
        muscles = listOf(MuscleShare("Quads", 1f)),
        mistakes = emptyList(),
    )

    private fun library(): Library {
        val patterns = Pattern.entries.filter { it != Pattern.MOBILITY && it != Pattern.CARDIO && it != Pattern.CONDITIONING }
        val exercises = patterns.flatMap { p ->
            (0..2).map { exercise("ex-${p.name}-$it", p) }
        } + listOf(
            exercise("worlds-greatest-stretch", Pattern.MOBILITY, Kind.MOBILITY),
            exercise("arm-circles-front-back", Pattern.MOBILITY, Kind.MOBILITY),
            exercise("cat-camel", Pattern.MOBILITY, Kind.MOBILITY),
            exercise("hip-circles", Pattern.MOBILITY, Kind.MOBILITY),
            exercise("elliptical", Pattern.CARDIO, Kind.CARDIO),
        )
        return Library(LibraryFile(exercises = exercises))
    }

    private fun profile(
        days: Int,
        trainDays: List<Int> = emptyList(),
        times: Map<Int, Int> = emptyMap(),
    ) = UserProfile(
        name = "Test",
        age = 30,
        weightKg = 75f,
        heightCm = 175,
        daysPerWeek = days,
        trainingDays = trainDays,
        trainingTimeByDay = times,
        minutesPerSession = 60,
        equipment = EquipmentAccess.BODYWEIGHT,
    )

    @Test
    fun planHasOneDayPerTrainingDay() {
        val planner = Planner(library())
        for (d in 1..7) {
            val program = planner.plan(profile(d), "2026-01-05")
            assertEquals("days=$d", d, program.days.size)
            assertTrue(program.days.all { it.items.isNotEmpty() })
        }
    }

    @Test
    fun oneDayPlanIsASingleFullBodySession() {
        val program = Planner(library()).plan(profile(1), "2026-01-05")
        assertEquals(Split.FULL_BODY_1, program.split)
        assertEquals(1, program.days.size)
        assertTrue(program.days[0].items.isNotEmpty())
    }

    @Test
    fun chosenWeekdaysDriveSplitDaysAndTimes() {
        // daysPerWeek says 3, but the person chose Sat/Sun/Thu/Fri at 07:00 on Saturday.
        val program = Planner(library()).plan(
            profile(3, trainDays = listOf(0, 1, 5, 6), times = mapOf(0 to 420)),
            "2026-01-05",
        )
        assertEquals(Split.UPPER_LOWER, program.split)
        assertEquals(4, program.days.size)
        assertEquals(listOf(0, 1, 5, 6), program.trainingDays)
        assertEquals(420, program.sessionTimes[0])
        assertEquals(17 * 60, program.sessionTimes[1]) // unset days get the default
        assertEquals(0, program.weeks) // open-ended
    }

    private fun historyLog(dateIso: String, exerciseId: String) = WorkoutLog(
        id = "$dateIso-$exerciseId",
        dateIso = dateIso,
        dayIndex = 0,
        week = 1,
        seconds = 1800,
        sets = listOf(SetEntry(exerciseId, 0, 10, 20f, 2)),
    )

    @Test
    fun recentHistoryRotatesSelectionAwayFromOverusedExercise() {
        val planner = Planner(library())
        val today = LocalDate.of(2026, 1, 15)
        fun mainSquatId(history: List<WorkoutLog>): String =
            planner.plan(profile(1), "2026-01-16", history = history, today = today)
                .days[0].items.first { it.role == ItemRole.MAIN }.exerciseId

        // Deterministic baseline pick for the SQUAT slot with no history.
        val baseline = mainSquatId(emptyList())
        assertEquals("ex-SQUAT-0", baseline)

        // The baseline exercise was trained twice in the last 14 days, the
        // alternatives once each: the rebuilt plan must rotate away from it.
        val history = listOf(
            historyLog("2026-01-14", "ex-SQUAT-0"),
            historyLog("2026-01-13", "ex-SQUAT-0"),
            historyLog("2026-01-14", "ex-SQUAT-1"),
            historyLog("2026-01-14", "ex-SQUAT-2"),
        )
        assertNotEquals(baseline, mainSquatId(history))

        // History outside the 14-day window does not penalise.
        val stale = listOf(historyLog("2025-12-01", "ex-SQUAT-0"))
        assertEquals(baseline, mainSquatId(stale))
    }

    private fun skipLog(dateIso: String, skippedId: String) = WorkoutLog(
        id = "$dateIso-skip-$skippedId",
        dateIso = dateIso,
        dayIndex = 0,
        week = 1,
        seconds = 1800,
        sets = emptyList(),
        skippedExerciseIds = listOf(skippedId),
    )

    @Test
    fun repeatedlySkippedExerciseLosesSelection() {
        val planner = Planner(library())
        val today = LocalDate.of(2026, 1, 15)
        fun mainSquatId(history: List<WorkoutLog>): String =
            planner.plan(profile(1), "2026-01-16", history = history, today = today)
                .days[0].items.first { it.role == ItemRole.MAIN }.exerciseId

        val baseline = mainSquatId(emptyList())
        assertEquals("ex-SQUAT-0", baseline)

        // Skipped in three recent sessions: the learned penalty rotates the
        // rebuilt plan away from it (soft exclusion — alternatives exist).
        val recentSkips = listOf(
            skipLog("2026-01-13", "ex-SQUAT-0"),
            skipLog("2026-01-14", "ex-SQUAT-0"),
            skipLog("2026-01-14", "ex-SQUAT-0"),
        )
        assertNotEquals(baseline, mainSquatId(recentSkips))

        // Skips older than the 90-day learning window no longer penalise.
        val staleSkips = listOf(
            skipLog("2025-09-01", "ex-SQUAT-0"),
            skipLog("2025-09-02", "ex-SQUAT-0"),
            skipLog("2025-09-03", "ex-SQUAT-0"),
        )
        assertEquals(baseline, mainSquatId(staleSkips))
    }

    @Test
    fun excludedExerciseIsNeverProgrammed() {
        val planner = Planner(library())
        val profile = profile(1).copy(excludedExerciseIds = listOf("ex-SQUAT-0"))
        val program = planner.plan(
            profile, "2026-01-16", today = LocalDate.of(2026, 1, 15),
        )
        assertTrue(program.days.flatMap { it.items }.none { it.exerciseId == "ex-SQUAT-0" })
        assertTrue(program.days[0].items.any { it.role == ItemRole.MAIN })
    }

    @Test
    fun permanentSubstituteReplacesTheProgrammedPick() {
        val planner = Planner(library())
        val profile = profile(1).copy(
            exerciseSubstitutes = mapOf("ex-SQUAT-0" to "ex-SQUAT-2"),
        )
        val main = planner.plan(profile, "2026-01-16", today = LocalDate.of(2026, 1, 15))
            .days[0].items.first { it.role == ItemRole.MAIN }
        assertEquals("ex-SQUAT-2", main.exerciseId)
    }

    @Test
    fun substituteFallsBackWhenSubstituteItselfIsExcluded() {
        val planner = Planner(library())
        val profile = profile(1).copy(
            excludedExerciseIds = listOf("ex-SQUAT-2"),
            exerciseSubstitutes = mapOf("ex-SQUAT-0" to "ex-SQUAT-2"),
        )
        val main = planner.plan(profile, "2026-01-16", today = LocalDate.of(2026, 1, 15))
            .days[0].items.first { it.role == ItemRole.MAIN }
        // The substitute cannot be programmed, so the original pick stands.
        assertEquals("ex-SQUAT-0", main.exerciseId)
    }

    @Test
    fun groundOutHistoryMakesPrescriptionMoreConservative() {
        val planner = Planner(library())
        val today = LocalDate.of(2026, 1, 15)
        fun mainSquat(history: List<WorkoutLog>) =
            planner.plan(profile(1), "2026-01-16", history = history, today = today)
                .days[0].items.first { it.role == ItemRole.MAIN }

        val baseline = mainSquat(emptyList())
        assertEquals("ex-SQUAT-0", baseline.exerciseId)
        assertEquals(3, baseline.sets)
        assertEquals(2, baseline.rir)

        // Last logged session for the baseline lift was taken to failure on
        // every set. It sits outside the 14-day selection window (so the
        // same exercise is still picked) but inside the 28-day struggle
        // window: one set fewer, one more rep in reserve.
        val groundOut = WorkoutLog(
            id = "2026-01-01-ex-SQUAT-0",
            dateIso = "2026-01-01",
            dayIndex = 0,
            week = 1,
            seconds = 1800,
            sets = (0..2).map { SetEntry("ex-SQUAT-0", it, 10, 20f, 0) },
        )
        val adjusted = mainSquat(listOf(groundOut))
        assertEquals("ex-SQUAT-0", adjusted.exerciseId)
        assertEquals(2, adjusted.sets)
        assertEquals(3, adjusted.rir)
        assertTrue(adjusted.restSec > baseline.restSec)
    }

    @Test
    fun advancedMuscleMainLiftEarnsExtraSet() {
        val planner = Planner(library())
        val today = LocalDate.of(2026, 1, 15)
        fun mainSets(experience: Experience): Int =
            planner.plan(profile(1).copy(experience = experience), "2026-01-16", today = today)
                .days[0].items.first { it.role == ItemRole.MAIN }.sets

        assertEquals(3, mainSets(Experience.BEGINNER))
        assertEquals(5, mainSets(Experience.ADVANCED))
    }

    @Test
    fun syntheticProfilesAlwaysGetUsableDays() {
        // Benchmark invariants across day counts: every day keeps main work
        // from the filtered pool (strength kinds in working roles).
        val planner = Planner(library())
        val lib = library()
        for (d in 1..7) {
            val program = planner.plan(profile(d), "2026-01-05", today = LocalDate.of(2026, 1, 5))
            assertEquals("days=$d", d, program.days.size)
            for (day in program.days) {
                assertTrue("days=$d day=${day.index} has main work", day.items.any { it.role == ItemRole.MAIN })
                for (item in day.items) {
                    if (item.role in setOf(ItemRole.MAIN, ItemRole.SECONDARY, ItemRole.ACCESSORY, ItemRole.CORE)) {
                        val info = lib.find(item.exerciseId)
                        assertTrue("days=$d ${item.exerciseId} is strength work", info?.kind == Kind.STRENGTH)
                        assertTrue("days=$d ${item.exerciseId} fits equipment", info?.equipment?.all { it == Equip.BODYWEIGHT } == true)
                    }
                }
            }
        }
    }

    @Test
    fun splitMatchesDays() {
        val planner = Planner(library())
        assertEquals(Split.FULL_BODY_2, planner.plan(profile(2), "2026-01-05").split)
        assertEquals(Split.FULL_BODY_3, planner.plan(profile(3), "2026-01-05").split)
        assertEquals(Split.UPPER_LOWER, planner.plan(profile(4), "2026-01-05").split)
        assertEquals(Split.UPPER_LOWER_PPL, planner.plan(profile(5), "2026-01-05").split)
        assertEquals(Split.PPL_X2, planner.plan(profile(6), "2026-01-05").split)
        assertEquals(Split.PPL_X2_FULL, planner.plan(profile(7), "2026-01-05").split)
    }
}
