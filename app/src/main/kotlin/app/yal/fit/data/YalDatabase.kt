package app.yal.fit.data

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Room database entry point.
 *
 * Phase 1B.2 Step 1 (foundation only): no entities or DAOs yet, and this
 * database is not instantiated by the app — the existing JSON persistence
 * (see `Store.kt`) remains the live path. Entities/DAOs and the JSON -> Room
 * migration are added in later, separately approved steps, before version 1
 * ever ships. Schema export is on so the generated schema is checked in.
 */
@Database(entities = [], version = 1, exportSchema = true)
abstract class YalDatabase : RoomDatabase() {
    companion object {
        const val DATABASE_NAME: String = "yal.db"
    }
}
