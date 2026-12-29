package app.yal.fit

import app.yal.fit.data.AppData
import app.yal.fit.data.FoodEntry
import app.yal.fit.data.Lang
import app.yal.fit.data.UserProfile
import app.yal.fit.data.sanitized
import app.yal.fit.data.WeightEntry
import app.yal.fit.domain.effectiveTrainingDays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class BackupTest {

    @Test
    fun roundTripKeepsEverything() {
        val data = AppData(
            lang = Lang.EN,
            profile = UserProfile(
                name = "Nadia",
                weightKg = 62f,
                daysPerWeek = 2,
                trainingDays = listOf(1, 4),
                trainingTimeByDay = mapOf(1 to 480, 4 to 1140),
            ),
            weights = listOf(WeightEntry("2026-01-05", 62.5f)),
            foodEntries = listOf(FoodEntry("id-1", "2026-01-05", "Rice", 360, 7)),
            healthConnectEnabled = true,
        )
        assertEquals(data, decodeBackup(encodeBackup(data)))
    }

    @Test
    fun oldBackupWithoutNewFieldsStillLoadsWithDefaults() {
        // A backup written before foodEntries/healthConnectEnabled existed.
        val restored = decodeBackup(
            """{"lang":"FA","foodEntries":[{"id":"a","dateIso":"2026-01-01","name":"Egg","kcal":70,"proteinG":6}]}""",
        )
        assertFalse(restored!!.healthConnectEnabled)
        assertEquals(1, restored.foodEntries.size)
        assertEquals("Egg", restored.foodEntries[0].name)
    }

    @Test
    fun corruptProfileNumbersAreClampedOnDecode() {
        // A hand-edited backup with absurd numbers must not crash the maths
        // downstream (Float.roundToInt overflows on out-of-range values):
        // decode clamps profile fields into sane ranges.
        val restored = decodeBackup(
            """{"lang":"FA","profile":{"name":"X","age":999,"heightCm":0,"weightKg":1000000000,"daysPerWeek":99,"minutesPerSession":45}}""",
        )!!
        val profile = restored.profile!!
        assertEquals(110, profile.age)
        assertEquals(100, profile.heightCm)
        assertEquals(600f, profile.weightKg)
        assertEquals(7, profile.daysPerWeek)
    }

    @Test
    fun hugeWeightsAreClampedOnDecode() {
        val restored = decodeBackup(
            """{"lang":"FA","weights":[{"dateIso":"2026-01-01","kg":5000}]}""",
        )!!
        assertEquals(listOf(1000f), restored.weights.map { it.kg })
    }

    @Test
    fun nonFiniteProfileWeightFallsBackToDefault() {
        // The app's own encoder can never write Infinity/NaN (the JSON
        // encoder refuses non-finite floats), so the non-finite guard is
        // exercised directly on sanitized() rather than via a hand-written
        // JSON literal whose overflow handling is parser-specific.
        assertEquals(75f, UserProfile(weightKg = Float.NaN).sanitized().weightKg)
        assertEquals(75f, UserProfile(weightKg = Float.POSITIVE_INFINITY).sanitized().weightKg)
    }

    @Test
    fun legacyProfileWithoutWeekdayChoiceDerivesSpacedDays() {
        // A profile saved before weekday choice existed: only the count is stored.
        val restored = decodeBackup(
            """{"lang":"FA","profile":{"name":"Old","daysPerWeek":5,"minutesPerSession":45}}""",
        )
        val profile = restored!!.profile!!
        assertEquals(emptyList<Int>(), profile.trainingDays)
        assertEquals(listOf(0, 1, 2, 4, 5), profile.effectiveTrainingDays())
    }

    @Test
    fun garbageIsRejected() {
        assertNull(decodeBackup("hello"))
        assertNull(decodeBackup(""))
        assertNull(decodeBackup("""{"lang":"XX"}"""))
    }
}
