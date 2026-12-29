package app.yal.fit.data

import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Key/value flags table (the `meta` table of the Phase 1B.1 design; it holds
 * the app-data preferences and, later, the JSON -> Room migration marker).
 * Added in Step 1 because Room's compiler rejects a `@Database` with an
 * empty entity list; unchanged since.
 */
@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)

/**
 * Room database entry point holding the ten approved Phase 1B.1 tables.
 * This is the app's live store (Phase 1 cutover): AppState reads/writes the
 * snapshot through [YalRepository], and the legacy JSON file is consumed
 * once by [JsonToRoomMigrator] at boot. Schema export is on and the
 * generated schema is checked in; any future version bump needs an explicit
 * migration here — there is intentionally no destructive fallback.
 */
@Database(
    entities = [
        MetaEntity::class,
        ProfileEntity::class,
        ProgramEntity::class,
        WorkoutEntity::class,
        SetEntryEntity::class,
        SkippedSessionEntity::class,
        WeightEntryEntity::class,
        FoodEntryEntity::class,
        CalibrationEntity::class,
        ActiveSessionEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(RoomConverters::class)
abstract class YalDatabase : RoomDatabase() {

    abstract fun metaDao(): MetaDao
    abstract fun profileDao(): ProfileDao
    abstract fun programDao(): ProgramDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun skippedSessionDao(): SkippedSessionDao
    abstract fun weightDao(): WeightDao
    abstract fun foodDao(): FoodDao
    abstract fun calibrationDao(): CalibrationDao
    abstract fun activeSessionDao(): ActiveSessionDao

    companion object {
        const val DATABASE_NAME: String = "yal.db"
    }
}
