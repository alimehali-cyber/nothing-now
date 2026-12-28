package app.yal.fit

import app.yal.fit.data.DecodeOutcome
import app.yal.fit.data.SCHEMA_VERSION
import app.yal.fit.data.decodeAppData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Schema v1 is every file written before versioning existed: no
 * `schemaVersion` field, and none of the newer fields. Loading must migrate
 * it forward (stamping v2) without losing user data, and backups must keep
 * working through the same pipeline.
 */
class MigrationTest {

    @Test
    fun legacyUnversionedDataDecodesAndIsStampedV2() {
        val outcome = decodeAppData(
            """{"lang":"EN","planVersion":3,"weights":[{"dateIso":"2026-01-01","kg":70.0}]}""",
        )
        assertTrue(outcome is DecodeOutcome.Ok)
        val ok = outcome as DecodeOutcome.Ok
        assertEquals(1, ok.fromVersion)
        assertEquals(SCHEMA_VERSION, ok.data.schemaVersion)
        assertEquals(70f, ok.data.weights[0].kg, 0.001f)
        assertEquals(3, ok.data.planVersion)
        // Fields introduced after v1 default cleanly.
        assertNull(ok.data.activeSession)
        assertTrue(ok.data.skippedSessions.isEmpty())
        assertTrue(ok.data.workouts.isEmpty())
    }

    @Test
    fun legacyWorkoutAndProfileSurviveMigration() {
        val outcome = decodeAppData(
            """
            {"lang":"FA",
             "profile":{"name":"Old","daysPerWeek":4,"minutesPerSession":45},
             "workouts":[{"id":"w1","dateIso":"2026-01-01","dayIndex":0,"week":1,"seconds":1800,
               "sets":[{"exerciseId":"squat","setIndex":1,"reps":8,"weightKg":60.0}]}]}
            """.trimIndent(),
        )
        assertTrue(outcome is DecodeOutcome.Ok)
        val ok = outcome as DecodeOutcome.Ok
        assertEquals("Old", ok.data.profile!!.name)
        assertNull(ok.data.profile!!.screening)
        val log = ok.data.workouts.single()
        assertEquals(1, log.sets.size)
        assertEquals(60f, log.sets[0].weightKg, 0.001f)
        assertTrue(log.skippedExerciseIds.isEmpty())
        assertTrue(!log.partial)
    }

    @Test
    fun explicitVersionOneMigratesToo() {
        val outcome = decodeAppData("""{"lang":"FA","schemaVersion":1}""")
        assertTrue(outcome is DecodeOutcome.Ok)
        val ok = outcome as DecodeOutcome.Ok
        assertEquals(1, ok.fromVersion)
        assertEquals(SCHEMA_VERSION, ok.data.schemaVersion)
    }

    @Test
    fun currentVersionPassesThroughUntouched() {
        val outcome = decodeAppData(encodeBackup(app.yal.fit.data.AppData()))
        assertTrue(outcome is DecodeOutcome.Ok)
        val ok = outcome as DecodeOutcome.Ok
        assertEquals(SCHEMA_VERSION, ok.fromVersion)
        assertEquals(SCHEMA_VERSION, ok.data.schemaVersion)
    }

    @Test
    fun newerVersionIsRefusedNotMisread() {
        assertEquals(DecodeOutcome.NewerVersion, decodeAppData("""{"schemaVersion":99}"""))
    }

    @Test
    fun garbageIsUnreadable() {
        assertEquals(DecodeOutcome.Unreadable, decodeAppData("not json"))
        assertEquals(DecodeOutcome.Unreadable, decodeAppData(""))
        assertEquals(DecodeOutcome.Unreadable, decodeAppData("""{"lang":"XX"}"""))
    }

    @Test
    fun backupRoundTripKeepsSchemaVersion() {
        val data = app.yal.fit.data.AppData()
        val restored = decodeBackup(encodeBackup(data))!!
        assertEquals(SCHEMA_VERSION, restored.schemaVersion)
        assertEquals(data, restored)
    }
}
