package app.yal.fit

import app.yal.fit.data.LibraryFile
import app.yal.fit.data.yalJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Release-gate integrity checks for the shipped catalogue (Phase 9).
 * These re-derive the Phase 7 audit invariants from the real
 * `assets/exercises.json` and clip files, so a bad data regeneration
 * fails CI before it can ship: 680 exercises with unique ids, unique
 * Persian and English names, resolvable muscles with the strongest
 * listed first, complete playback/guidance fields, resolvable `next` steps,
 * and both 3D clips present for every exercise.
 */
class LibraryDataTest {

    private fun assetsRoot(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets"),
            File("../app/src/main/assets"),
        )
        return candidates.firstOrNull { File(it, "exercises.json").isFile }
            ?: throw AssertionError("exercises.json not found from ${File("").absolutePath}")
    }

    private val root: File by lazy { assetsRoot() }

    private val file: LibraryFile by lazy {
        yalJson.decodeFromString(LibraryFile.serializer(), File(root, "exercises.json").readText())
    }

    @Test
    fun catalogSizeAndIdsAreExact() {
        assertEquals(680, file.exercises.size)
        val ids = file.exercises.map { it.id }
        assertTrue(ids.all { it.isNotBlank() })
        assertEquals(ids.size, ids.distinct().size)
    }

    @Test
    fun namesAreUniqueInBothLanguages() {
        val fa = file.exercises.map { it.name.fa }
        val en = file.exercises.map { it.name.en }
        assertTrue(fa.all { it.isNotBlank() })
        assertTrue(en.all { it.isNotBlank() })
        assertEquals("duplicate Persian names", fa.size, fa.distinct().size)
        assertEquals("duplicate English names", en.size, en.distinct().size)
    }

    @Test
    fun musclesResolveWithStrongestListedFirst() {
        val referenced = file.exercises.flatMap { info -> info.muscles.map { it.name } }.toSet()
        assertEquals(file.muscles.keys, referenced)
        file.exercises.forEach { info ->
            assertTrue("${info.id} has no muscles", info.muscles.isNotEmpty())
            assertTrue(
                "${info.id} shares out of range",
                info.muscles.all { it.share in 0.2f..1.0f },
            )
            assertTrue(
                "${info.id} strongest muscle not listed first",
                info.muscles.first().share == info.muscles.maxOf { it.share },
            )
        }
    }

    @Test
    fun playbackAndGuidanceFieldsAreComplete() {
        file.exercises.forEach { info ->
            assertTrue("${info.id} frames", info.frames > 0)
            assertTrue("${info.id} fps", info.fps > 0)
            assertTrue("${info.id} equipment", info.equipment.isNotEmpty())
            assertTrue("${info.id} tempo fa", info.tempo.fa.isNotBlank())
            assertTrue("${info.id} tempo en", info.tempo.en.isNotBlank())
            assertTrue("${info.id} cues fa", info.cues.fa.isNotEmpty())
            assertTrue("${info.id} cues en", info.cues.en.isNotEmpty())
            assertTrue("${info.id} mistakes", info.mistakes.isNotEmpty())
        }
    }

    @Test
    fun nextReferencesResolve() {
        val ids = file.exercises.map { it.id }.toSet()
        val dangling = file.exercises
            .mapNotNull { info -> info.next?.let { info.id to it } }
            .filter { (_, next) -> next !in ids }
        assertTrue("dangling next: $dangling", dangling.isEmpty())
    }

    @Test
    fun everyExerciseHasBothClips() {
        val clips = File(root, "data/clips")
        val missing = file.exercises.flatMap { info ->
            listOf("male", "female")
                .map { sex -> "${info.id}-$sex.bin" }
                .filter { name -> !File(clips, name).isFile }
        }
        assertTrue("missing clips: ${missing.take(10)}", missing.isEmpty())
    }
}
