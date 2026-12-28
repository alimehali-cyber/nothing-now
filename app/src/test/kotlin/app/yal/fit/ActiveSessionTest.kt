package app.yal.fit

import app.yal.fit.data.ActiveSession
import app.yal.fit.data.AppData
import app.yal.fit.data.SetEntry
import app.yal.fit.data.draftDurationMs
import app.yal.fit.data.normalizedAfterDeath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The unfinished-workout draft: duration is active time only, death
 * normalization never invents training time, and the whole draft (sets,
 * skips, substitutes, position, note) survives the persistence round-trip
 * that restoration relies on.
 */
class ActiveSessionTest {

    @Test
    fun pausedDraftCountsOnlyBankedTime() {
        val draft = ActiveSession(
            dayIndex = 0,
            bankedMs = 60_000,
            segmentStartEpochMs = null,
            updatedAtEpochMs = 100_000,
        )
        assertEquals(60_000L, draftDurationMs(draft, nowMs = 999_000))
    }

    @Test
    fun runningSegmentAddsElapsedTime() {
        val draft = ActiveSession(
            dayIndex = 0,
            bankedMs = 60_000,
            segmentStartEpochMs = 100_000,
            updatedAtEpochMs = 100_000,
        )
        assertEquals(90_000L, draftDurationMs(draft, nowMs = 130_000))
    }

    @Test
    fun clockSkewNeverGoesNegative() {
        val draft = ActiveSession(
            dayIndex = 0,
            bankedMs = 0,
            segmentStartEpochMs = 200_000,
            updatedAtEpochMs = 200_000,
        )
        assertEquals(0L, draftDurationMs(draft, nowMs = 100_000))
    }

    @Test
    fun deathNormalizationBanksOnlyToLastSave() {
        // Segment started at 100s, last set saved at 160s, process died
        // sometime after. Only the 60s up to the last save may be banked;
        // the (long) dead time afterwards must not count.
        val draft = ActiveSession(
            dayIndex = 0,
            bankedMs = 10_000,
            segmentStartEpochMs = 100_000,
            updatedAtEpochMs = 160_000,
        )
        val normalized = draft.normalizedAfterDeath()
        assertEquals(70_000L, normalized.bankedMs)
        assertNull(normalized.segmentStartEpochMs)
        assertEquals(70_000L, draftDurationMs(normalized, nowMs = 9_999_999))
    }

    @Test
    fun pausedDraftIsUnchangedByNormalization() {
        val draft = ActiveSession(
            dayIndex = 2,
            bankedMs = 5_000,
            segmentStartEpochMs = null,
            updatedAtEpochMs = 42,
        )
        assertEquals(draft, draft.normalizedAfterDeath())
    }

    @Test
    fun draftSurvivesPersistenceRoundTrip() {
        val data = AppData(
            activeSession = ActiveSession(
                dayIndex = 2,
                entries = listOf(
                    SetEntry("bench", 1, 10, 60f, rir = 2),
                    SetEntry("bench", 2, 9, 60f, rir = 0),
                ),
                skippedExerciseIds = listOf("row"),
                swapOverrides = mapOf(3 to "incline-press"),
                itemIndex = 4,
                note = "felt strong",
                startedAtEpochMs = 1_000,
                bankedMs = 600_000,
                segmentStartEpochMs = null,
                updatedAtEpochMs = 2_000,
            ),
        )
        val restored = decodeBackup(encodeBackup(data))!!
        assertEquals(data, restored)
        val draft = restored.activeSession!!
        assertEquals(2, draft.entries.size)
        assertEquals(listOf("row"), draft.skippedExerciseIds)
        assertEquals("incline-press", draft.swapOverrides[3])
        assertEquals(4, draft.itemIndex)
        assertEquals("felt strong", draft.note)
        assertEquals(600_000L, draftDurationMs(draft, nowMs = 5_000_000))
    }
}
