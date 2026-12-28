package app.yal.fit

import app.yal.fit.data.AppData
import app.yal.fit.data.JsonStore
import app.yal.fit.data.Lang
import app.yal.fit.data.WeightEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun storeFile(): File = File(tmp.root, "yal.json")

    @Test
    fun emptyFileReportsEmpty() {
        assertEquals(JsonStore.LoadOutcome.Empty, JsonStore(storeFile()).load())
    }

    @Test
    fun saveThenLoadRoundTrips() = runBlocking {
        val store = JsonStore(storeFile())
        val data = AppData(lang = Lang.EN, weights = listOf(WeightEntry("2026-01-01", 71.5f)))
        assertTrue(store.save(data, seq = 1).isSuccess)
        val loaded = store.load()
        assertTrue(loaded is JsonStore.LoadOutcome.Ok)
        val ok = loaded as JsonStore.LoadOutcome.Ok
        assertEquals(data, ok.data)
        assertEquals(2, ok.fromVersion)
    }

    @Test
    fun corruptFileIsPreservedAndOriginalIsUntouched() {
        val file = storeFile()
        file.writeText("{not json!!")
        val outcome = JsonStore(file).load()
        assertTrue(outcome is JsonStore.LoadOutcome.Corrupt)
        val corrupt = outcome as JsonStore.LoadOutcome.Corrupt
        assertTrue(!corrupt.newerVersion)
        // The recoverable copy holds the original bytes...
        assertTrue(corrupt.quarantine.exists())
        assertEquals("{not json!!", corrupt.quarantine.readText())
        // ...and the original file itself was not overwritten or deleted.
        assertEquals("{not json!!", file.readText())
    }

    @Test
    fun newerSchemaVersionIsReportedNotLoaded() {
        val file = storeFile()
        file.writeText("""{"lang":"FA","schemaVersion":99}""")
        val outcome = JsonStore(file).load()
        assertTrue(outcome is JsonStore.LoadOutcome.Corrupt)
        assertTrue((outcome as JsonStore.LoadOutcome.Corrupt).newerVersion)
    }

    @Test
    fun staleSnapshotNeverOverwritesNewerOne() = runBlocking {
        val store = JsonStore(storeFile())
        assertTrue(store.save(AppData(lang = Lang.EN), seq = 2).isSuccess)
        // An older snapshot arriving late must be ignored, not written.
        assertTrue(store.save(AppData(lang = Lang.FA), seq = 1).isSuccess)
        val loaded = store.load() as JsonStore.LoadOutcome.Ok
        assertEquals(Lang.EN, loaded.data.lang)
    }

    @Test
    fun concurrentSavesStayConsistentAndLatestSeqWins() = runBlocking {
        val store = JsonStore(storeFile())
        val results = (1..40).map { seq ->
            async(Dispatchers.IO) {
                store.save(
                    AppData(weights = listOf(WeightEntry("2026-01-01", seq.toFloat()))),
                    seq = seq.toLong(),
                )
            }
        }.awaitAll()
        assertTrue(results.all { it.isSuccess })
        // The file on disk is always a complete document, and it holds the
        // newest snapshot regardless of the order the writes raced in.
        val loaded = store.load()
        assertTrue(loaded is JsonStore.LoadOutcome.Ok)
        val ok = loaded as JsonStore.LoadOutcome.Ok
        assertEquals(40f, ok.data.weights[0].kg, 0.001f)
    }

    @Test
    fun flushWaitsForQueuedSaves() = runBlocking {
        val store = JsonStore(storeFile())
        val data = AppData(lang = Lang.EN)
        val pending = async(Dispatchers.IO) { store.save(data, seq = 1) }
        store.flush()
        assertTrue(pending.await().isSuccess)
        val loaded = store.load() as JsonStore.LoadOutcome.Ok
        assertEquals(data, loaded.data)
    }

    @Test
    fun writeFailuresAreSurfacedNotSwallowed() = runBlocking {
        // The "directory" is a regular file, so creating the temp file fails.
        val blocker = File(tmp.root, "blocker").apply { writeText("x") }
        val store = JsonStore(File(blocker, "yal.json"))
        val result = store.save(AppData(), seq = 1)
        assertTrue(result.isFailure)
    }
}
