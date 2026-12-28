package app.yal.fit

import app.yal.fit.data.Bi
import app.yal.fit.data.BiList
import app.yal.fit.data.Equip
import app.yal.fit.data.EquipmentAccess
import app.yal.fit.data.Experience
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.data.ItemRole
import app.yal.fit.data.Kind
import app.yal.fit.data.Level
import app.yal.fit.data.Library
import app.yal.fit.data.LibraryFile
import app.yal.fit.data.MuscleShare
import app.yal.fit.data.Pattern
import app.yal.fit.data.Program
import app.yal.fit.data.SetEntry
import app.yal.fit.data.Screening
import app.yal.fit.data.ScreeningAnswer
import app.yal.fit.data.Sex
import app.yal.fit.data.UserProfile
import app.yal.fit.domain.Planner
import app.yal.fit.domain.Science
import app.yal.fit.domain.ScreeningLogic
import app.yal.fit.domain.ScreeningOutcome
import app.yal.fit.domain.forPlanning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreeningTest {

    private fun screening(value: ScreeningAnswer): Screening =
        Screening(ScreeningLogic.questionIds.associateWith { value })

    private fun screeningWith(vararg flagged: String): Screening {
        val answers = ScreeningLogic.questionIds.associateWith { ScreeningAnswer.NO }.toMutableMap()
        flagged.forEach { answers[it] = ScreeningAnswer.YES }
        return Screening(answers)
    }

    @Test
    fun allNoIsReady() {
        assertEquals(ScreeningOutcome.READY, ScreeningLogic.outcome(screening(ScreeningAnswer.NO)))
        assertTrue(ScreeningLogic.isComplete(screening(ScreeningAnswer.NO)))
    }

    @Test
    fun anyYesSeeksProfessionalAdvice() {
        assertEquals(ScreeningOutcome.SEEK_ADVICE, ScreeningLogic.outcome(screeningWith("heart")))
        assertEquals(ScreeningOutcome.SEEK_ADVICE, ScreeningLogic.outcome(screeningWith("chest")))
        assertEquals(ScreeningOutcome.SEEK_ADVICE, ScreeningLogic.outcome(screeningWith("other")))
    }

    @Test
    fun unsureIsTreatedCautiously() {
        val answers = ScreeningLogic.questionIds.associateWith { ScreeningAnswer.NO }.toMutableMap()
        answers["dizziness"] = ScreeningAnswer.NOT_SURE
        assertEquals(ScreeningOutcome.SEEK_ADVICE, ScreeningLogic.outcome(Screening(answers)))
    }

    @Test
    fun incompleteScreeningIsNotCompleted() {
        assertEquals(ScreeningOutcome.NOT_COMPLETED, ScreeningLogic.outcome(null))
        assertEquals(ScreeningOutcome.NOT_COMPLETED, ScreeningLogic.outcome(Screening()))
        assertEquals(
            ScreeningOutcome.NOT_COMPLETED,
            ScreeningLogic.outcome(Screening(mapOf("heart" to ScreeningAnswer.NO))),
        )
        val missingOne = screeningWith("heart").copy(
            answers = screeningWith("heart").answers - "chest",
        )
        assertFalse(ScreeningLogic.isComplete(missingOne))
    }

    @Test
    fun planningCoercionAppliesOnlyOnAdvice() {
        val advised = UserProfile(experience = Experience.ADVANCED, screening = screening(ScreeningAnswer.YES))
        assertEquals(Experience.BEGINNER, advised.forPlanning().experience)
        // The stored profile itself is never rewritten by coercion.
        assertEquals(Experience.ADVANCED, advised.experience)

        val ready = UserProfile(experience = Experience.ADVANCED, screening = screening(ScreeningAnswer.NO))
        assertEquals(Experience.ADVANCED, ready.forPlanning().experience)

        // Profiles from before screening existed are prompted, not silently
        // re-prescribed.
        val legacy = UserProfile(experience = Experience.ADVANCED)
        assertEquals(Experience.ADVANCED, legacy.forPlanning().experience)
    }

    // --- the screening actually changes what generation produces ----------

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

    private fun profile(screening: Screening) = UserProfile(
        name = "Test",
        age = 30,
        sex = Sex.MALE,
        heightCm = 175,
        weightKg = 75f,
        experience = Experience.ADVANCED,
        daysPerWeek = 3,
        trainingDays = listOf(0, 2, 4),
        minutesPerSession = 60,
        equipment = EquipmentAccess.GYM,
        screening = screening,
    )

    private fun mainSets(program: Program): Int =
        program.days.sumOf { day -> day.items.filter { it.role == ItemRole.MAIN }.sumOf { it.sets } }

    @Test
    fun adviceOutcomeGeneratesGentlerPrescription() {
        val planner = Planner(library())
        val advised = planner.plan(
            profile(screening(ScreeningAnswer.YES)).forPlanning(),
            "2026-01-03",
        )
        val ready = planner.plan(
            profile(screening(ScreeningAnswer.NO)).forPlanning(),
            "2026-01-03",
        )
        assertEquals(Experience.BEGINNER, advised.experience)
        assertEquals(Experience.ADVANCED, ready.experience)
        assertTrue(mainSets(advised) <= mainSets(ready))
        assertTrue(advised.days.isNotEmpty())
    }

    @Test
    fun cappedWeightHoldsLoadWhileAdviceApplies() {
        // With history: never above the last logged top weight.
        assertEquals(60f, ScreeningLogic.cappedWeight(ScreeningOutcome.SEEK_ADVICE, 62.5f, 60f, 55f), 0.001f)
        assertEquals(55f, ScreeningLogic.cappedWeight(ScreeningOutcome.SEEK_ADVICE, 55f, 60f, 55f), 0.001f)
        // No history yet: the gentlest estimate is the ceiling, so even a
        // heavy calibration locked in earlier cannot be suggested verbatim.
        assertEquals(55f, ScreeningLogic.cappedWeight(ScreeningOutcome.SEEK_ADVICE, 100f, null, 55f), 0.001f)
        assertEquals(45f, ScreeningLogic.cappedWeight(ScreeningOutcome.SEEK_ADVICE, 45f, null, 55f), 0.001f)
        // Ready / not completed: progression is untouched.
        assertEquals(62.5f, ScreeningLogic.cappedWeight(ScreeningOutcome.READY, 62.5f, 60f, 55f), 0.001f)
        assertEquals(62.5f, ScreeningLogic.cappedWeight(ScreeningOutcome.NOT_COMPLETED, 62.5f, 60f, 55f), 0.001f)
    }

    @Test
    fun firstSessionsNeverIncreaseWhileAdviceApplies() {
        // Session 1, no history: a calibrated 100 kg must come back as the
        // beginner estimate, never as-is.
        val estimateKg = 50f
        val firstSuggestion = ScreeningLogic.cappedWeight(
            outcome = ScreeningOutcome.SEEK_ADVICE,
            suggestedKg = 100f,
            lastTopKg = null,
            estimateKg = estimateKg,
        )
        assertEquals(50f, firstSuggestion, 0.001f)

        // The user logs the estimate load and crushes it (top reps, easy):
        // the progression engine on its own would add a plate...
        val logged = listOf(
            SetEntry("ex", 1, 10, 50f, rir = 4),
            SetEntry("ex", 2, 10, 50f, rir = 4),
            SetEntry("ex", 3, 10, 50f, rir = 4),
        )
        val progressed = Science.nextWeight(
            logged, repLow = 6, repHigh = 10, targetRir = 2,
            stepKg = 2.5f, deload = false, prescribedSets = 3,
        )
        assertEquals(52.5f, progressed!!, 0.001f)

        // ...but while advice applies the suggestion is held at the last
        // logged weight, this session and every following one.
        val secondSuggestion = ScreeningLogic.cappedWeight(
            outcome = ScreeningOutcome.SEEK_ADVICE,
            suggestedKg = progressed,
            lastTopKg = 50f,
            estimateKg = estimateKg,
        )
        assertEquals(50f, secondSuggestion, 0.001f)

        // A READY outcome progresses normally through the same machinery.
        assertEquals(
            52.5f,
            ScreeningLogic.cappedWeight(ScreeningOutcome.READY, progressed, 50f, estimateKg),
            0.001f,
        )
    }

    @Test
    fun beginnerWithAdviceKeepsBeginnerDoseButIsFlaggedForHold() {
        // Beginner is the floor of the prescription scale: coercion cannot
        // lower the dose further, so safety comes from holding progression
        // (cappedWeight) and the explicit non-clearance copy, not from the
        // experience level — a gentler start is not medical clearance.
        val beginner = UserProfile(
            experience = Experience.BEGINNER,
            screening = screening(ScreeningAnswer.YES),
        )
        assertEquals(Experience.BEGINNER, beginner.forPlanning().experience)
        assertEquals(ScreeningOutcome.SEEK_ADVICE, ScreeningLogic.outcome(beginner.screening))
    }
}
