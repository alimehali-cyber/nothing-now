package app.yal.fit.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room entities for the ten approved Phase 1B.1 tables.
 *
 * Field-for-field mirrors of the persisted domain models in `Models.kt`:
 * scalar fields become columns, the complex non-relational collections the
 * design keeps as JSON blobs (see `RoomConverters`). Uniqueness follows the
 * invariants the current JSON layer already enforces in `AppState`:
 * one weight per date, one calibration per exercise, one skipped session
 * per date, and singleton profile/program/active-session rows (`id = 0`).
 * The `meta` table itself lives in `YalDatabase.kt` (Step 1).
 */

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 0,
    val name: String,
    val age: Int,
    val sex: Sex,
    val heightCm: Int,
    val weightKg: Float,
    val bodyType: BodyType,
    val experience: Experience,
    val goal: Goal,
    val daysPerWeek: Int,
    val trainingDays: List<Int>,
    val trainingTimeByDay: Map<Int, Int>,
    val minutesPerSession: Int,
    val equipment: EquipmentAccess,
    val limitations: List<Limitation>,
    val createdAt: Long,
    val screening: Screening?,
)

/**
 * The whole [Program] as one JSON payload (the approved blob), plus the
 * start/creation columns the design keeps queryable alongside it.
 */
@Entity(tableName = "program")
data class ProgramEntity(
    @PrimaryKey val id: Int = 0,
    val payloadJson: String,
    val startDateIso: String,
    val createdAt: Long,
)

@Entity(tableName = "workout", indices = [Index("dateIso")])
data class WorkoutEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val dayIndex: Int,
    val week: Int,
    val seconds: Int,
    val note: String,
    val skippedExerciseIds: List<String>,
    val partial: Boolean,
    /** Programme focus snapshotted at log time (null on pre-focus logs). */
    val focus: Focus?,
)

/**
 * One logged set. [ordinal] is the set's position within its workout's set
 * list (0-based, assigned at write time) and preserves ordering exactly;
 * [setIndex] keeps the domain model's per-exercise set number. Deleting a
 * workout cascades to its set rows.
 */
@Entity(
    tableName = "set_entry",
    primaryKeys = ["workoutId", "ordinal"],
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("exerciseId")],
)
data class SetEntryEntity(
    val workoutId: String,
    val ordinal: Int,
    val exerciseId: String,
    val setIndex: Int,
    val reps: Int,
    val weightKg: Float,
    val rir: Int?,
)

@Entity(tableName = "skipped_session")
data class SkippedSessionEntity(
    @PrimaryKey val dateIso: String,
    val dayIndex: Int,
)

@Entity(tableName = "weight_entry")
data class WeightEntryEntity(
    @PrimaryKey val dateIso: String,
    val kg: Float,
)

@Entity(tableName = "food_entry", indices = [Index("dateIso")])
data class FoodEntryEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val name: String,
    val kcal: Int,
    val proteinG: Int,
)

@Entity(tableName = "calibration")
data class CalibrationEntity(
    @PrimaryKey val exerciseId: String,
    val weightKg: Float,
    val reps: Int,
    val dateIso: String,
)

@Entity(tableName = "active_session")
data class ActiveSessionEntity(
    @PrimaryKey val id: Int = 0,
    val dayIndex: Int,
    val entries: List<SetEntry>,
    val skippedExerciseIds: List<String>,
    val swapOverrides: Map<Int, String>,
    val itemIndex: Int,
    val note: String,
    val startedAtEpochMs: Long,
    val bankedMs: Long,
    val segmentStartEpochMs: Long?,
    val updatedAtEpochMs: Long,
)
