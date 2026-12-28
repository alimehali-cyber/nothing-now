package app.yal.fit.data

import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.RoomDatabase

/**
 * Key/value flags table (the `meta` table of the Phase 1B.1 design; it will
 * hold flags such as the JSON -> Room migration marker).
 *
 * This is currently the database's only entity because Room's compiler
 * rejects a `@Database` with an empty entity list. The remaining planned
 * tables land in Step 2; version 1 has not shipped, so its schema is simply
 * regenerated as entities are added.
 */
@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)

/**
 * Room database entry point.
 *
 * Phase 1B.2 Step 1 (foundation only): no DAOs yet, and this database is not
 * instantiated by the app — the existing JSON persistence (see `Store.kt`)
 * remains the live path. DAOs and the JSON -> Room migration are added in
 * later, separately approved steps, before version 1 ever ships. Schema
 * export is on so the generated schema is checked in.
 */
@Database(entities = [MetaEntity::class], version = 1, exportSchema = true)
abstract class YalDatabase : RoomDatabase() {
    companion object {
        const val DATABASE_NAME: String = "yal.db"
    }
}
