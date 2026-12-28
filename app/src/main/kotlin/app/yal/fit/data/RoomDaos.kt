package app.yal.fit.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Single-purpose DAOs, one per aggregate. Reads are ordered to match the
 * ordering the JSON layer keeps in memory (workouts/weights/food/skips by
 * date, sets by their position inside the workout). Plain inserts abort on
 * conflict; the `upsert` methods are the explicit replace-by-key writes the
 * current AppState semantics (filter-out-then-append) map to.
 */

@Dao
interface MetaDao {
    @Query("SELECT * FROM meta ORDER BY `key` ASC")
    fun observeAll(): Flow<List<MetaEntity>>

    @Query("SELECT `value` FROM meta WHERE `key` = :key")
    suspend fun getValue(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MetaEntity)

    @Query("DELETE FROM meta WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM meta")
    suspend fun clearAll()
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 0 LIMIT 1")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 0 LIMIT 1")
    suspend fun get(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProfileEntity)

    @Query("DELETE FROM profile")
    suspend fun clear()
}

@Dao
interface ProgramDao {
    @Query("SELECT * FROM program WHERE id = 0 LIMIT 1")
    fun observe(): Flow<ProgramEntity?>

    @Query("SELECT * FROM program WHERE id = 0 LIMIT 1")
    suspend fun get(): ProgramEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProgramEntity)

    @Query("DELETE FROM program")
    suspend fun clear()
}

@Dao
abstract class WorkoutDao {

    @Query("SELECT * FROM workout ORDER BY dateIso ASC, id ASC")
    abstract fun observeAll(): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workout ORDER BY dateIso ASC, id ASC")
    abstract suspend fun getAll(): List<WorkoutEntity>

    @Query("SELECT * FROM set_entry ORDER BY workoutId ASC, ordinal ASC")
    abstract fun observeAllSets(): Flow<List<SetEntryEntity>>

    @Query("SELECT * FROM set_entry ORDER BY workoutId ASC, ordinal ASC")
    abstract suspend fun getAllSets(): List<SetEntryEntity>

    @Query("SELECT * FROM set_entry WHERE workoutId = :workoutId ORDER BY ordinal ASC")
    abstract suspend fun setsForWorkout(workoutId: String): List<SetEntryEntity>

    @Insert
    abstract suspend fun insertWorkout(entity: WorkoutEntity)

    @Insert
    abstract suspend fun insertSets(entities: List<SetEntryEntity>)

    /** Atomically writes a workout and all of its sets: all rows or none. */
    @Transaction
    open suspend fun insertWorkoutWithSets(workout: WorkoutEntity, sets: List<SetEntryEntity>) {
        insertWorkout(workout)
        if (sets.isNotEmpty()) insertSets(sets)
    }

    @Query("DELETE FROM workout WHERE id = :id")
    abstract suspend fun deleteById(id: String)

    /** Clearing workouts cascades to their set rows (see the `set_entry` FK). */
    @Query("DELETE FROM workout")
    abstract suspend fun clearAll()
}

@Dao
interface SkippedSessionDao {
    @Query("SELECT * FROM skipped_session ORDER BY dateIso ASC")
    fun observeAll(): Flow<List<SkippedSessionEntity>>

    @Query("SELECT * FROM skipped_session ORDER BY dateIso ASC")
    suspend fun getAll(): List<SkippedSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SkippedSessionEntity)

    @Query("DELETE FROM skipped_session WHERE dateIso = :dateIso")
    suspend fun deleteByDate(dateIso: String)

    @Query("DELETE FROM skipped_session")
    suspend fun clearAll()
}

@Dao
interface WeightDao {
    @Query("SELECT * FROM weight_entry ORDER BY dateIso ASC")
    fun observeAll(): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entry ORDER BY dateIso ASC")
    suspend fun getAll(): List<WeightEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WeightEntryEntity)

    @Query("DELETE FROM weight_entry WHERE dateIso = :dateIso")
    suspend fun deleteByDate(dateIso: String)

    @Query("DELETE FROM weight_entry")
    suspend fun clearAll()
}

@Dao
interface FoodDao {
    @Query("SELECT * FROM food_entry ORDER BY dateIso ASC, id ASC")
    fun observeAll(): Flow<List<FoodEntryEntity>>

    @Query("SELECT * FROM food_entry WHERE dateIso = :dateIso ORDER BY id ASC")
    fun observeForDate(dateIso: String): Flow<List<FoodEntryEntity>>

    @Query("SELECT * FROM food_entry ORDER BY dateIso ASC, id ASC")
    suspend fun getAll(): List<FoodEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FoodEntryEntity)

    @Query("DELETE FROM food_entry WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM food_entry")
    suspend fun clearAll()
}

@Dao
interface CalibrationDao {
    @Query("SELECT * FROM calibration ORDER BY exerciseId ASC")
    fun observeAll(): Flow<List<CalibrationEntity>>

    @Query("SELECT * FROM calibration ORDER BY exerciseId ASC")
    suspend fun getAll(): List<CalibrationEntity>

    @Query("SELECT * FROM calibration WHERE exerciseId = :exerciseId")
    suspend fun getByExercise(exerciseId: String): CalibrationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CalibrationEntity)

    @Query("DELETE FROM calibration WHERE exerciseId = :exerciseId")
    suspend fun deleteByExercise(exerciseId: String)

    @Query("DELETE FROM calibration")
    suspend fun clearAll()
}

@Dao
interface ActiveSessionDao {
    @Query("SELECT * FROM active_session WHERE id = 0 LIMIT 1")
    fun observe(): Flow<ActiveSessionEntity?>

    @Query("SELECT * FROM active_session WHERE id = 0 LIMIT 1")
    suspend fun get(): ActiveSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ActiveSessionEntity)

    @Query("DELETE FROM active_session")
    suspend fun clear()
}
