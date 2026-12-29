package app.yal.fit.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * One JSON config for the on-device file and for backup text, so a backup
 * decodes exactly like a saved file (old backups load with new-field
 * defaults, then migrate like any other v1 data).
 */
val yalJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
}

sealed interface DecodeOutcome {
    data class Ok(val data: AppData, val fromVersion: Int) : DecodeOutcome
    data object Unreadable : DecodeOutcome
    data object NewerVersion : DecodeOutcome
}

/**
 * Version-aware decoding shared by the on-device store and backup import.
 * A file without `schemaVersion` is version 1 (everything written before
 * versioning existed) and is migrated forward before decoding; a file from
 * a newer version is refused rather than misread.
 */
fun decodeAppData(text: String): DecodeOutcome {
    val root = try {
        yalJson.parseToJsonElement(text.trim()).jsonObject
    } catch (e: Exception) {
        return DecodeOutcome.Unreadable
    }
    val version = (root["schemaVersion"] as? JsonPrimitive)?.intOrNull ?: 1
    if (version > SCHEMA_VERSION) return DecodeOutcome.NewerVersion
    val migrated = if (version < SCHEMA_VERSION) migrateJsonObject(root, version) else root
    return try {
        val decoded = yalJson.decodeFromJsonElement(AppData.serializer(), migrated)
        // Hygiene at the one decode choke point (boot file and backups):
        // clamp profile numbers and logged weights/sets into sane ranges so
        // a corrupt or hand-edited file can never crash maths downstream.
        // Identity for anything the app itself wrote.
        val clean = decoded.copy(
            profile = decoded.profile?.sanitized(),
            weights = decoded.weights
                .filter { it.kg.isFinite() }
                .map { it.copy(kg = it.kg.coerceIn(0f, 1000f)) },
            workouts = decoded.workouts.map { log ->
                log.copy(
                    sets = log.sets.map { set ->
                        set.copy(
                            weightKg = if (set.weightKg.isFinite()) set.weightKg.coerceIn(0f, 5000f) else 0f,
                            reps = set.reps.coerceIn(0, 10_000),
                        )
                    },
                )
            },
        )
        DecodeOutcome.Ok(clean, version)
    } catch (e: Exception) {
        DecodeOutcome.Unreadable
    }
}

private fun migrateJsonObject(root: JsonObject, fromVersion: Int): JsonObject {
    var current = root
    if (fromVersion <= 1) {
        // v1 -> v2: schemaVersion and activeSession were introduced. Both
        // carry defaults, so every existing key carries over untouched and
        // the migrated tree only needs the new version stamped on it.
        current = buildJsonObject {
            current.forEach { (key, value) -> put(key, value) }
            put("schemaVersion", SCHEMA_VERSION)
        }
    }
    return current
}

/**
 * The on-device store: one JSON file, written atomically (temp file in the
 * same folder, fsync, rename — the same guarantees as Android's AtomicFile,
 * in plain java.io so the logic is unit-testable on the JVM).
 *
 * Saves are serialized under a [Mutex] and guarded by a monotonic sequence
 * number: a snapshot older than the last one written can never overwrite
 * newer data, no matter how callers race. Failures are returned to the
 * caller, never swallowed.
 *
 * A file that cannot be decoded is never silently replaced with empty
 * data: [load] preserves a copy of the original next to the data file
 * (yal-corrupt-*.json) and reports [LoadOutcome.Corrupt], leaving the
 * original untouched until the user decides what to do.
 */
class JsonStore(private val file: File) {

    sealed interface LoadOutcome {
        data class Ok(val data: AppData, val fromVersion: Int) : LoadOutcome
        data object Empty : LoadOutcome
        data class Corrupt(val quarantine: File, val newerVersion: Boolean) : LoadOutcome
    }

    private val mutex = Mutex()

    @Volatile
    private var lastSeq: Long = -1L

    fun load(): LoadOutcome {
        if (!file.exists()) return LoadOutcome.Empty
        val text = try {
            file.readText()
        } catch (e: Exception) {
            return quarantine(newerVersion = false)
        }
        return when (val outcome = decodeAppData(text)) {
            is DecodeOutcome.Ok -> LoadOutcome.Ok(outcome.data, outcome.fromVersion)
            DecodeOutcome.Unreadable -> quarantine(newerVersion = false)
            DecodeOutcome.NewerVersion -> quarantine(newerVersion = true)
        }
    }

    private fun quarantine(newerVersion: Boolean): LoadOutcome.Corrupt {
        val copy = File(file.parentFile, "yal-corrupt-${System.currentTimeMillis()}.json")
        try {
            file.copyTo(copy, overwrite = false)
        } catch (e: Exception) {
            // Even if the copy fails, corruption is reported so the caller
            // blocks writes; the original file is still on disk, untouched.
        }
        return LoadOutcome.Corrupt(copy, newerVersion)
    }

    /**
     * Writes [data] unless a snapshot with a higher [seq] was already
     * written. Returns failure instead of throwing so callers can surface it.
     */
    suspend fun save(data: AppData, seq: Long): Result<Unit> = mutex.withLock {
        if (seq <= lastSeq) {
            // Newer data is already on disk (or queued ahead); an older
            // snapshot must never overwrite it.
            Result.success(Unit)
        } else {
            try {
                writeAtomically(yalJson.encodeToString(AppData.serializer(), data).toByteArray(Charsets.UTF_8))
                // Only a landed write advances the sequence: a failed save
                // must not make older queued snapshots look stale.
                lastSeq = seq
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    /** Waits until every save enqueued before this call has finished. */
    suspend fun flush() {
        mutex.withLock { }
    }

    private fun writeAtomically(bytes: ByteArray) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(bytes)
            out.flush()
            out.fd.sync()
        }
        if (!tmp.renameTo(file)) {
            // A few filesystems refuse to rename over an existing file.
            // Move the current file aside first so a failed second rename
            // can be undone instead of leaving no data file at all.
            val backup = File(file.parentFile, file.name + ".bak")
            val movedAside = file.renameTo(backup)
            if (!tmp.renameTo(file)) {
                tmp.delete()
                if (movedAside) backup.renameTo(file)
                throw IOException("Could not replace ${file.name}")
            }
            backup.delete()
        }
    }
}
