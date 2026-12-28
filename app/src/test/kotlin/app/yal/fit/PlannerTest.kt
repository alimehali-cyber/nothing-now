package app.yal.fit

import app.yal.fit.data.Bi
import app.yal.fit.data.BiList
import app.yal.fit.data.Equip
import app.yal.fit.data.EquipmentAccess
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.data.Kind
import app.yal.fit.data.Level
import app.yal.fit.data.Library
import app.yal.fit.data.LibraryFile
import app.yal.fit.data.MuscleShare
import app.yal.fit.data.Pattern
import app.yal.fit.data.Split
import app.yal.fit.data.UserProfile
import app.yal.fit.domain.Planner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
            profile(3, trainDays = listOf(0, 1, 4, 5), times = mapOf(0 to 420)),
            "2026-01-05",
        )
        assertEquals(Split.UPPER_LOWER, program.split)
        assertEquals(4, program.days.size)
        assertEquals(listOf(0, 1, 4, 5), program.trainingDays)
        assertEquals(420, program.sessionTimes[0])
        assertEquals(17 * 60, program.sessionTimes[1]) // unset days get the default
        assertEquals(0, program.weeks) // open-ended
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
