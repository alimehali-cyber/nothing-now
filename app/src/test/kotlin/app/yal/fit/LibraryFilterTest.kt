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
import app.yal.fit.data.LibraryFilter
import app.yal.fit.data.MuscleShare
import app.yal.fit.data.Pattern
import app.yal.fit.data.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Phase 7 library quality: the pure [Library.filter] behind the Exercises
 * tab, plus the strongest-share rule for [ExerciseInfo.primaryMuscle] that
 * the planner's volume accounting relies on.
 */
class LibraryFilterTest {

    private fun exercise(
        id: String,
        faName: String,
        enName: String,
        kind: Kind = Kind.STRENGTH,
        level: Level = Level.BEGINNER,
        pattern: Pattern = Pattern.SQUAT,
        equipment: List<Equip> = listOf(Equip.BODYWEIGHT),
        muscles: List<MuscleShare> = listOf(MuscleShare("Quads", 1.0f)),
    ) = ExerciseInfo(
        id = id,
        name = Bi(faName, enName),
        pattern = pattern,
        level = level,
        kind = kind,
        equipment = equipment,
        tempo = Bi("۲-۰-۲", "2-0-2"),
        cues = BiList(listOf("نکته"), listOf("cue")),
        frames = 30,
        fps = 30,
        muscles = muscles,
        mistakes = emptyList(),
    )

    private val squat = exercise(
        id = "bodyweight-squat",
        faName = "اسکوات با وزن بدن",
        enName = "Bodyweight Squat",
    )
    private val row = exercise(
        id = "dumbbell-row",
        faName = "قایقی دمبل",
        enName = "Dumbbell Row",
        pattern = Pattern.H_PULL,
        equipment = listOf(Equip.DUMBBELL, Equip.BENCH),
        muscles = listOf(MuscleShare("Lats", 1.0f), MuscleShare("Biceps", 0.6f)),
    )
    private val stretch = exercise(
        id = "hip-stretch",
        faName = "کشش لگن",
        enName = "Hip Stretch",
        kind = Kind.MOBILITY,
        pattern = Pattern.MOBILITY,
        muscles = listOf(MuscleShare("Glutes", 1.0f)),
    )

    private val library = Library(
        LibraryFile(exercises = listOf(squat, row, stretch))
    )
    private val bodyweightProfile = UserProfile(equipment = EquipmentAccess.BODYWEIGHT)

    private fun ids(filter: LibraryFilter, profile: UserProfile? = null, favorites: Set<String> = emptySet()) =
        library.filter(filter, profile, favorites).map { it.id }

    @Test
    fun primaryMuscleUsesStrongestShareNotFirstListed() {
        val info = exercise(
            id = "out-of-order",
            faName = "حرکت",
            enName = "Move",
            muscles = listOf(
                MuscleShare("Traps", 0.8f),
                MuscleShare("Upper Back", 1.0f),
                MuscleShare("Lats", 0.7f),
            ),
        )
        assertEquals("Upper Back", info.primaryMuscle)
    }

    @Test
    fun emptyFilterReturnsEverythingInFileOrder() {
        assertEquals(
            listOf("bodyweight-squat", "dumbbell-row", "hip-stretch"),
            ids(LibraryFilter()),
        )
    }

    @Test
    fun queryMatchesPersianName() {
        assertEquals(listOf("bodyweight-squat"), ids(LibraryFilter(query = "اسکوات")))
    }

    @Test
    fun queryMatchesEnglishNameCaseInsensitively() {
        assertEquals(listOf("dumbbell-row"), ids(LibraryFilter(query = "DUMBbell")))
    }

    @Test
    fun kindFilterNarrowsToThatKind() {
        assertEquals(listOf("hip-stretch"), ids(LibraryFilter(kind = Kind.MOBILITY)))
        assertEquals(
            listOf("bodyweight-squat", "dumbbell-row"),
            ids(LibraryFilter(kind = Kind.STRENGTH)),
        )
    }

    @Test
    fun muscleFilterMatchesAnyContributorNotOnlyPrimary() {
        // Biceps is only a secondary muscle of the row, never primary.
        assertEquals(listOf("dumbbell-row"), ids(LibraryFilter(muscle = "Biceps")))
        assertEquals(listOf("bodyweight-squat"), ids(LibraryFilter(muscle = "Quads")))
    }

    @Test
    fun favoritesOnlyKeepsBookmarkedExercises() {
        assertEquals(
            listOf("dumbbell-row"),
            ids(LibraryFilter(favoritesOnly = true), favorites = setOf("dumbbell-row")),
        )
        assertEquals(emptyList<String>(), ids(LibraryFilter(favoritesOnly = true)))
    }

    @Test
    fun availableOnlyAppliesThePersonsEquipment() {
        // A bodyweight-only person cannot see the dumbbell row; the squat and
        // the stretch need no equipment beyond the body.
        assertEquals(
            listOf("bodyweight-squat", "hip-stretch"),
            ids(LibraryFilter(availableOnly = true), profile = bodyweightProfile),
        )
    }

    @Test
    fun availableOnlyWithoutProfileMatchesNothing() {
        assertEquals(emptyList<String>(), ids(LibraryFilter(availableOnly = true), profile = null))
    }

    @Test
    fun criteriaCombine() {
        // Persian query hits the squat, but the kind filter removes it.
        assertEquals(
            emptyList<String>(),
            ids(LibraryFilter(query = "اسکوات", kind = Kind.MOBILITY)),
        )
        assertEquals(
            listOf("bodyweight-squat"),
            ids(LibraryFilter(query = "اسکوات", kind = Kind.STRENGTH, availableOnly = true), profile = bodyweightProfile),
        )
    }
}
