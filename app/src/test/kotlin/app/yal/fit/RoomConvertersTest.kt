package app.yal.fit

import app.yal.fit.data.BodyType
import app.yal.fit.data.EquipmentAccess
import app.yal.fit.data.Experience
import app.yal.fit.data.Goal
import app.yal.fit.data.Limitation
import app.yal.fit.data.RoomConverters
import app.yal.fit.data.Screening
import app.yal.fit.data.ScreeningAnswer
import app.yal.fit.data.SetEntry
import app.yal.fit.data.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Converters are plain JSON/text mappings, so they test on the JVM without Robolectric. */
class RoomConvertersTest {

    private val converters = RoomConverters()

    @Test
    fun enumRoundTrips() {
        Sex.entries.forEach { assertEquals(it, converters.stringToSex(converters.sexToString(it))) }
        BodyType.entries.forEach { assertEquals(it, converters.stringToBodyType(converters.bodyTypeToString(it))) }
        Experience.entries.forEach {
            assertEquals(it, converters.stringToExperience(converters.experienceToString(it)))
        }
        Goal.entries.forEach { assertEquals(it, converters.stringToGoal(converters.goalToString(it))) }
        EquipmentAccess.entries.forEach {
            assertEquals(it, converters.stringToEquipment(converters.equipmentToString(it)))
        }
    }

    @Test
    fun intListAndMapsRoundTrip() {
        assertEquals(emptyList<Int>(), converters.jsonToIntList(converters.intListToJson(emptyList())))
        assertEquals(listOf(0, 2, 6), converters.jsonToIntList(converters.intListToJson(listOf(0, 2, 6))))

        val times = mapOf(1 to 480, 3 to 1080)
        assertEquals(times, converters.jsonToIntIntMap(converters.intIntMapToJson(times)))
        assertEquals(emptyMap<Int, Int>(), converters.jsonToIntIntMap(converters.intIntMapToJson(emptyMap())))

        val swaps = mapOf(0 to "ex-a", 2 to "ex-b")
        assertEquals(swaps, converters.jsonToIntStringMap(converters.intStringMapToJson(swaps)))
    }

    @Test
    fun stringAndLimitationListsRoundTrip() {
        val ids = listOf("ex-1", "ex-2")
        assertEquals(ids, converters.jsonToStringList(converters.stringListToJson(ids)))
        assertEquals(emptyList<String>(), converters.jsonToStringList(converters.stringListToJson(emptyList())))

        val limitations = listOf(Limitation.KNEE, Limitation.WRIST)
        assertEquals(
            limitations,
            converters.jsonToLimitationList(converters.limitationListToJson(limitations)),
        )
    }

    @Test
    fun screeningRoundTripIncludingNull() {
        assertNull(converters.screeningToJson(null))
        assertNull(converters.jsonToScreening(null))
        val screening = Screening(
            answers = mapOf("q1" to ScreeningAnswer.NO, "q2" to ScreeningAnswer.NOT_SURE),
            completedAtIso = "2026-01-01T00:00:00Z",
        )
        assertEquals(screening, converters.jsonToScreening(converters.screeningToJson(screening)))
    }

    @Test
    fun setEntryListRoundTrip() {
        val sets = listOf(
            SetEntry(exerciseId = "ex-a", setIndex = 0, reps = 8, weightKg = 42.5f, rir = 2),
            SetEntry(exerciseId = "ex-a", setIndex = 1, reps = 6, weightKg = 45f, rir = null),
        )
        assertEquals(sets, converters.jsonToSetEntryList(converters.setEntryListToJson(sets)))
        assertEquals(emptyList<SetEntry>(), converters.jsonToSetEntryList(converters.setEntryListToJson(emptyList())))
    }
}
