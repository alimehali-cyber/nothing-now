package app.yal.fit

import app.yal.fit.data.AppData
import app.yal.fit.data.FoodEntry
import app.yal.fit.data.Lang
import app.yal.fit.data.UserProfile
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
