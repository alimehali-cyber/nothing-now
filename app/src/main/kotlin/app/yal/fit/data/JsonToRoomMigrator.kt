package app.yal.fit.data

import androidx.room.withTransaction
import java.io.File

internal const val META_JSON_MIGRATION_DONE = "jsonMigrationDone"
internal const val META_JSON_MIGRATION_FROM_VERSION = "jsonMigrationFromVersion"

/**
 * One-way JSON -> Room migration, as an independently testable component.
 *
 * Behaviour contract (Phase 1B.1 design):
 * - Idempotent: once the `jsonMigrationDone` meta flag exists in Room, this
 *   never imports again. A crash after the Room commit but before the file
 *   rename therefore cannot double-import; the rename is retried lazily by
 *   the future cutover instead of being load-bearing here.
 * - Atomic: decode, clear+insert, marker flags and a count verification all
 *   run in ONE Room transaction. Any failure rolls everything back and the
 *   JSON file is left exactly as it was (exceptions propagate to the caller).
 * - Conservative: an unreadable or newer-version JSON file is never
 *   imported, archived, or deleted — it stays byte-for-byte in place for the
 *   existing corrupt-data recovery flow to handle. The database stays empty
 *   (no flag), so a later fixed file can still migrate.
 * - The source file is renamed to `<name>.migrated-v<fromVersion>.json`
 *   only AFTER the transaction commits. A failed rename leaves the flag set
 *   (no re-import) and reports `archivedTo = null`.
 *
 * Wired at boot (AppState.loadMigratedData runs it before the first Room
 * read); the rename-retry for a crash between commit and archive happens
 * naturally because the flag check short-circuits later runs.
 */
class JsonToRoomMigrator(
    private val db: YalDatabase,
    private val repository: YalRepository,
) {

    sealed interface Outcome {
        data class Migrated(val fromVersion: Int, val archivedTo: File?) : Outcome
        data object AlreadyMigrated : Outcome
        data object NoSourceFile : Outcome
        data object UnreadablePreserved : Outcome
        data object NewerVersionPreserved : Outcome
    }

    suspend fun migrate(jsonFile: File): Outcome {
        if (db.metaDao().getValue(META_JSON_MIGRATION_DONE) != null) return Outcome.AlreadyMigrated
        if (!jsonFile.exists()) return Outcome.NoSourceFile

        val text = try {
            jsonFile.readText()
        } catch (e: Exception) {
            return Outcome.UnreadablePreserved
        }

        val (data, fromVersion) = when (val decoded = decodeAppData(text)) {
            is DecodeOutcome.Ok -> decoded.data to decoded.fromVersion
            DecodeOutcome.Unreadable -> return Outcome.UnreadablePreserved
            DecodeOutcome.NewerVersion -> return Outcome.NewerVersionPreserved
        }

        var migrated = false
        db.withTransaction {
            // Re-checked inside the transaction: the flag and the data land
            // (or roll back) together, never one without the other.
            if (db.metaDao().getValue(META_JSON_MIGRATION_DONE) == null) {
                repository.replaceAll(data)
                repository.putMeta(META_JSON_MIGRATION_DONE, "true")
                repository.putMeta(META_JSON_MIGRATION_FROM_VERSION, fromVersion.toString())
                verifyCounts(data)
                migrated = true
            }
        }
        if (!migrated) return Outcome.AlreadyMigrated

        return Outcome.Migrated(fromVersion = fromVersion, archivedTo = archive(jsonFile, fromVersion))
    }

    private suspend fun verifyCounts(data: AppData) {
        fun check(condition: Boolean, what: String) {
            require(condition) { "JSON->Room migration verification failed: $what" }
        }
        check(db.metaDao().getValue(META_JSON_MIGRATION_DONE) == "true", "migration marker")
        check((db.profileDao().get() != null) == (data.profile != null), "profile presence")
        check((db.programDao().get() != null) == (data.program != null), "program presence")
        check(db.workoutDao().getAll().size == data.workouts.size, "workout count")
        check(
            db.workoutDao().getAllSets().size == data.workouts.sumOf { it.sets.size },
            "set count",
        )
        check(db.skippedSessionDao().getAll().size == data.skippedSessions.size, "skipped-session count")
        check(db.weightDao().getAll().size == data.weights.size, "weight count")
        check(db.foodDao().getAll().size == data.foodEntries.size, "food-entry count")
        check(db.calibrationDao().getAll().size == data.calibrations.size, "calibration count")
        check((db.activeSessionDao().get() != null) == (data.activeSession != null), "active-session presence")
    }

    private fun archive(jsonFile: File, fromVersion: Int): File? {
        val dir = jsonFile.parentFile ?: return null
        var dest = File(dir, "${jsonFile.name}.migrated-v$fromVersion.json")
        if (dest.exists()) {
            dest = File(dir, "${jsonFile.name}.migrated-v$fromVersion-${System.currentTimeMillis()}.json")
        }
        return if (jsonFile.renameTo(dest)) dest else null
    }
}
