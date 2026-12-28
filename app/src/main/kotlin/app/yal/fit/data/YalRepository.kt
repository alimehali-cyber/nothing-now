package app.yal.fit.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

private const val META_LANG = "lang"
private const val META_BODY_MODEL = "bodyModel"
private const val META_ONBOARDED = "onboarded"
private const val META_HEALTH_CONNECT_ENABLED = "healthConnectEnabled"
private const val META_REMINDERS_ENABLED = "remindersEnabled"
private const val META_COACH_INSIGHTS_ENABLED = "coachInsightsEnabled"
private const val META_THEME_MODE = "themeMode"
private const val META_FAVORITE_EXERCISES = "favoriteExerciseIds"
private const val META_PLAN_VERSION = "planVersion"
private const val META_SCHEMA_VERSION = "schemaVersion"

// Permanent exercise preferences live in meta (JSON text) rather than new
// profile columns, so adding them needs no Room schema migration; missing
// or undecodable values fall back to empty (no preferences).
private const val META_EXCLUDED_EXERCISES = "excludedExerciseIds"
private const val META_EXERCISE_SUBSTITUTES = "exerciseSubstitutes"

// Readiness check-ins and cardio logs (Phase 5) also live in meta as JSON,
// for the same reason: no Room schema migration for additive day-log data.
private const val META_READINESS_ENTRIES = "readinessEntries"
private const val META_CARDIO_ENTRIES = "cardioEntries"

private fun decodeStringListOrEmpty(value: String?): List<String> =
    value?.let { runCatching { yalJson.decodeFromString(ListSerializer(String.serializer()), it) }.getOrNull() }
        ?: emptyList()

private fun decodeStringMapOrEmpty(value: String?): Map<String, String> =
    value?.let {
        runCatching {
            yalJson.decodeFromString(MapSerializer(String.serializer(), String.serializer()), it)
        }.getOrNull()
    } ?: emptyMap()

private fun decodeReadinessOrEmpty(value: String?): List<ReadinessEntry> =
    value?.let {
        runCatching {
            yalJson.decodeFromString(ListSerializer(ReadinessEntry.serializer()), it)
        }.getOrNull()
    } ?: emptyList()

private fun decodeCardioOrEmpty(value: String?): List<CardioEntry> =
    value?.let {
        runCatching {
            yalJson.decodeFromString(ListSerializer(CardioEntry.serializer()), it)
        }.getOrNull()
    } ?: emptyList()

/** Joins workout rows with their set rows, preserving date order and set [SetEntryEntity.ordinal] order. */
internal fun assembleWorkouts(
    workouts: List<WorkoutEntity>,
    sets: List<SetEntryEntity>,
): List<WorkoutLog> {
    val setsByWorkout = sets.groupBy { it.workoutId }
    return workouts.map { workout ->
        WorkoutLog(
            id = workout.id,
            dateIso = workout.dateIso,
            dayIndex = workout.dayIndex,
            week = workout.week,
            seconds = workout.seconds,
            sets = setsByWorkout[workout.id].orEmpty().map { set ->
                SetEntry(
                    exerciseId = set.exerciseId,
                    setIndex = set.setIndex,
                    reps = set.reps,
                    weightKg = set.weightKg,
                    rir = set.rir,
                )
            },
            note = workout.note,
            skippedExerciseIds = workout.skippedExerciseIds,
            partial = workout.partial,
            focus = workout.focus,
        )
    }
}

/**
 * Assembles the [AppData] snapshot from entity rows. Missing singleton/meta
 * rows fall back to the same defaults a fresh JSON file starts with, so an
 * empty database assembles to `AppData()`.
 */
internal fun assembleAppData(
    meta: List<MetaEntity>,
    profile: ProfileEntity?,
    program: ProgramEntity?,
    workouts: List<WorkoutLog>,
    skippedSessions: List<SkippedSessionEntity>,
    weights: List<WeightEntryEntity>,
    foodEntries: List<FoodEntryEntity>,
    calibrations: List<CalibrationEntity>,
    activeSession: ActiveSessionEntity?,
): AppData {
    val flags = meta.associate { it.key to it.value }
    return AppData(
        lang = flags[META_LANG]?.let { value -> Lang.entries.firstOrNull { it.name == value } } ?: Lang.FA,
        profile = profile?.let { entity ->
            UserProfile(
                name = entity.name,
                age = entity.age,
                sex = entity.sex,
                heightCm = entity.heightCm,
                weightKg = entity.weightKg,
                bodyType = entity.bodyType,
                experience = entity.experience,
                goal = entity.goal,
                daysPerWeek = entity.daysPerWeek,
                trainingDays = entity.trainingDays,
                trainingTimeByDay = entity.trainingTimeByDay,
                minutesPerSession = entity.minutesPerSession,
                equipment = entity.equipment,
                limitations = entity.limitations,
                createdAt = entity.createdAt,
                screening = entity.screening,
                excludedExerciseIds = decodeStringListOrEmpty(flags[META_EXCLUDED_EXERCISES]),
                exerciseSubstitutes = decodeStringMapOrEmpty(flags[META_EXERCISE_SUBSTITUTES]),
            )
        },
        // A corrupt program payload quarantines to "no program" instead of
        // failing the whole snapshot: AppState rebuilds the plan from the
        // surviving profile/history on boot (see rebuildProgramIfMissing).
        program = program?.let { entity ->
            runCatching { yalJson.decodeFromString(Program.serializer(), entity.payloadJson) }.getOrNull()
        },
        workouts = workouts,
        skippedSessions = skippedSessions.map { SessionSkip(dateIso = it.dateIso, dayIndex = it.dayIndex) },
        weights = weights.map { WeightEntry(dateIso = it.dateIso, kg = it.kg) },
        foodEntries = foodEntries.map { entity ->
            FoodEntry(
                id = entity.id,
                dateIso = entity.dateIso,
                name = entity.name,
                kcal = entity.kcal,
                proteinG = entity.proteinG,
            )
        },
        readinessEntries = decodeReadinessOrEmpty(flags[META_READINESS_ENTRIES]),
        cardioEntries = decodeCardioOrEmpty(flags[META_CARDIO_ENTRIES]),
        remindersEnabled = flags[META_REMINDERS_ENABLED]?.toBooleanStrictOrNull() ?: false,
        coachInsightsEnabled = flags[META_COACH_INSIGHTS_ENABLED]?.toBooleanStrictOrNull() ?: false,
        themeMode = flags[META_THEME_MODE]?.let { value -> ThemeMode.entries.firstOrNull { it.name == value } } ?: ThemeMode.DARK,
        favoriteExerciseIds = decodeStringListOrEmpty(flags[META_FAVORITE_EXERCISES]),
        healthConnectEnabled = flags[META_HEALTH_CONNECT_ENABLED]?.toBooleanStrictOrNull() ?: false,
        calibrations = calibrations.map { entity ->
            Calibration(
                exerciseId = entity.exerciseId,
                weightKg = entity.weightKg,
                reps = entity.reps,
                dateIso = entity.dateIso,
            )
        },
        bodyModel = flags[META_BODY_MODEL]?.let { value -> Sex.entries.firstOrNull { it.name == value } } ?: Sex.MALE,
        onboarded = flags[META_ONBOARDED]?.toBooleanStrictOrNull() ?: false,
        planVersion = flags[META_PLAN_VERSION]?.toIntOrNull() ?: 1,
        schemaVersion = flags[META_SCHEMA_VERSION]?.toIntOrNull() ?: SCHEMA_VERSION,
        activeSession = activeSession?.let { entity ->
            ActiveSession(
                dayIndex = entity.dayIndex,
                entries = entity.entries,
                skippedExerciseIds = entity.skippedExerciseIds,
                swapOverrides = entity.swapOverrides,
                itemIndex = entity.itemIndex,
                note = entity.note,
                startedAtEpochMs = entity.startedAtEpochMs,
                bankedMs = entity.bankedMs,
                segmentStartEpochMs = entity.segmentStartEpochMs,
                updatedAtEpochMs = entity.updatedAtEpochMs,
            )
        },
    )
}

/**
 * The Room persistence boundary: assembles the existing [AppData] snapshot
 * from the Room tables and exposes the write commands the design approves.
 *
 * Step 2 scope: this repository is NOT connected to AppState and is NOT
 * instantiated at startup — the JSON store remains the live path and no
 * migration runs. It exists so the persistence layer can be exercised and
 * verified independently before any later, separately approved cutover.
 */
class YalRepository(private val db: YalDatabase) {

    private val metaDao: MetaDao = db.metaDao()
    private val profileDao: ProfileDao = db.profileDao()
    private val programDao: ProgramDao = db.programDao()
    private val workoutDao: WorkoutDao = db.workoutDao()
    private val skippedSessionDao: SkippedSessionDao = db.skippedSessionDao()
    private val weightDao: WeightDao = db.weightDao()
    private val foodDao: FoodDao = db.foodDao()
    private val calibrationDao: CalibrationDao = db.calibrationDao()
    private val activeSessionDao: ActiveSessionDao = db.activeSessionDao()

    /** The full app-data snapshot, re-emitted whenever any underlying table changes. */
    fun observeSnapshot(): Flow<AppData> {
        val metaProfileProgram = combine(
            metaDao.observeAll(),
            profileDao.observe(),
            programDao.observe(),
        ) { meta, profile, program -> Triple(meta, profile, program) }
        val firstHalf = combine(
            metaProfileProgram,
            workoutDao.observeAll(),
            workoutDao.observeAllSets(),
        ) { (meta, profile, program), workouts, sets ->
            SnapshotParts(
                meta = meta,
                profile = profile,
                program = program,
                workouts = assembleWorkouts(workouts, sets),
            )
        }
        val secondHalf = combine(
            firstHalf,
            skippedSessionDao.observeAll(),
            weightDao.observeAll(),
        ) { part, skipped, weights ->
            part.copy(skippedSessions = skipped, weights = weights)
        }
        return combine(
            secondHalf,
            foodDao.observeAll(),
            calibrationDao.observeAll(),
            activeSessionDao.observe(),
        ) { part, food, calibrations, active ->
            assembleAppData(
                meta = part.meta,
                profile = part.profile,
                program = part.program,
                workouts = part.workouts,
                skippedSessions = part.skippedSessions,
                weights = part.weights,
                foodEntries = food,
                calibrations = calibrations,
                activeSession = active,
            )
        }
    }

    private data class SnapshotParts(
        val meta: List<MetaEntity> = emptyList(),
        val profile: ProfileEntity? = null,
        val program: ProgramEntity? = null,
        val workouts: List<WorkoutLog> = emptyList(),
        val skippedSessions: List<SkippedSessionEntity> = emptyList(),
        val weights: List<WeightEntryEntity> = emptyList(),
    )

    // Meta / preferences ------------------------------------------------------

    suspend fun putMeta(key: String, value: String) {
        metaDao.upsert(MetaEntity(key = key, value = value))
    }

    suspend fun removeMeta(key: String) {
        metaDao.delete(key)
    }

    // Profile / program (singletons) -----------------------------------------

    suspend fun saveProfile(profile: UserProfile) {
        profileDao.upsert(
            ProfileEntity(
                id = 0,
                name = profile.name,
                age = profile.age,
                sex = profile.sex,
                heightCm = profile.heightCm,
                weightKg = profile.weightKg,
                bodyType = profile.bodyType,
                experience = profile.experience,
                goal = profile.goal,
                daysPerWeek = profile.daysPerWeek,
                trainingDays = profile.trainingDays,
                trainingTimeByDay = profile.trainingTimeByDay,
                minutesPerSession = profile.minutesPerSession,
                equipment = profile.equipment,
                limitations = profile.limitations,
                createdAt = profile.createdAt,
                screening = profile.screening,
            ),
        )
        putMeta(
            META_EXCLUDED_EXERCISES,
            yalJson.encodeToString(ListSerializer(String.serializer()), profile.excludedExerciseIds),
        )
        putMeta(
            META_EXERCISE_SUBSTITUTES,
            yalJson.encodeToString(
                MapSerializer(String.serializer(), String.serializer()),
                profile.exerciseSubstitutes,
            ),
        )
    }

    suspend fun clearProfile() {
        profileDao.clear()
    }

    suspend fun saveProgram(program: Program) {
        programDao.upsert(
            ProgramEntity(
                id = 0,
                payloadJson = yalJson.encodeToString(Program.serializer(), program),
                startDateIso = program.startDateIso,
                createdAt = program.createdAt,
            ),
        )
    }

    suspend fun clearProgram() {
        programDao.clear()
    }

    // Workouts ------------------------------------------------------------------

    /** Atomically writes a finished workout and its sets. */
    suspend fun logWorkout(workout: WorkoutLog) {
        workoutDao.insertWorkoutWithSets(workout.toEntity(), workout.sets.toEntities(workout.id))
    }

    suspend fun deleteWorkout(id: String) {
        workoutDao.deleteById(id)
    }

    /** Finishing a session and clearing its draft is one transaction: both or neither. */
    suspend fun finishWorkoutAndClearDraft(workout: WorkoutLog) {
        db.withTransaction {
            workoutDao.insertWorkoutWithSets(workout.toEntity(), workout.sets.toEntities(workout.id))
            activeSessionDao.clear()
        }
    }

    /** Skipping a session with no logged sets and clearing its draft is one transaction. */
    suspend fun skipSessionAndClearDraft(skip: SessionSkip) {
        db.withTransaction {
            skippedSessionDao.upsert(SkippedSessionEntity(dateIso = skip.dateIso, dayIndex = skip.dayIndex))
            activeSessionDao.clear()
        }
    }

    // Skips / weights / food / calibrations --------------------------------------

    suspend fun recordSkippedSession(skip: SessionSkip) {
        skippedSessionDao.upsert(SkippedSessionEntity(dateIso = skip.dateIso, dayIndex = skip.dayIndex))
    }

    suspend fun removeSkippedSession(dateIso: String) {
        skippedSessionDao.deleteByDate(dateIso)
    }

    suspend fun recordWeight(entry: WeightEntry) {
        weightDao.upsert(WeightEntryEntity(dateIso = entry.dateIso, kg = entry.kg))
    }

    suspend fun addFoodEntry(entry: FoodEntry) {
        foodDao.upsert(
            FoodEntryEntity(
                id = entry.id,
                dateIso = entry.dateIso,
                name = entry.name,
                kcal = entry.kcal,
                proteinG = entry.proteinG,
            ),
        )
    }

    suspend fun deleteFoodEntry(id: String) {
        foodDao.deleteById(id)
    }

    suspend fun saveCalibration(calibration: Calibration) {
        calibrationDao.upsert(
            CalibrationEntity(
                exerciseId = calibration.exerciseId,
                weightKg = calibration.weightKg,
                reps = calibration.reps,
                dateIso = calibration.dateIso,
            ),
        )
    }

    // Active draft ------------------------------------------------------------

    suspend fun saveActiveSession(session: ActiveSession) {
        activeSessionDao.upsert(
            ActiveSessionEntity(
                id = 0,
                dayIndex = session.dayIndex,
                entries = session.entries,
                skippedExerciseIds = session.skippedExerciseIds,
                swapOverrides = session.swapOverrides,
                itemIndex = session.itemIndex,
                note = session.note,
                startedAtEpochMs = session.startedAtEpochMs,
                bankedMs = session.bankedMs,
                segmentStartEpochMs = session.segmentStartEpochMs,
                updatedAtEpochMs = session.updatedAtEpochMs,
            ),
        )
    }

    suspend fun clearActiveSession() {
        activeSessionDao.clear()
    }

    // Whole-snapshot replacement (migration / backup-import seam) ------------

    /**
     * Replaces every table with [data] in ONE transaction: all rows or none.
     * Clearing workouts cascades to their set rows. Preferences are written
     * from the snapshot fields; any other meta keys (e.g. migration markers
     * managed by the migrator) must be (re)set by the caller inside the same
     * surrounding transaction — see `JsonToRoomMigrator`.
     */
    suspend fun replaceAll(data: AppData) {
        db.withTransaction {
            // Once Room holds the authoritative snapshot the JSON migration
            // is done for good; preserve its provenance across the meta
            // clear so a stale yal.json can never be re-imported over Room.
            val migratedFrom = metaDao.getValue(META_JSON_MIGRATION_FROM_VERSION)
            metaDao.clearAll()
            putMeta(META_JSON_MIGRATION_DONE, "true")
            if (migratedFrom != null) putMeta(META_JSON_MIGRATION_FROM_VERSION, migratedFrom)
            putMeta(META_LANG, data.lang.name)
            putMeta(META_BODY_MODEL, data.bodyModel.name)
            putMeta(META_ONBOARDED, data.onboarded.toString())
            putMeta(META_HEALTH_CONNECT_ENABLED, data.healthConnectEnabled.toString())
            putMeta(META_REMINDERS_ENABLED, data.remindersEnabled.toString())
            putMeta(META_COACH_INSIGHTS_ENABLED, data.coachInsightsEnabled.toString())
            putMeta(META_THEME_MODE, data.themeMode.name)
            putMeta(
                META_FAVORITE_EXERCISES,
                yalJson.encodeToString(ListSerializer(String.serializer()), data.favoriteExerciseIds),
            )
            putMeta(META_PLAN_VERSION, data.planVersion.toString())
            putMeta(META_SCHEMA_VERSION, data.schemaVersion.toString())
            putMeta(
                META_READINESS_ENTRIES,
                yalJson.encodeToString(ListSerializer(ReadinessEntry.serializer()), data.readinessEntries),
            )
            putMeta(
                META_CARDIO_ENTRIES,
                yalJson.encodeToString(ListSerializer(CardioEntry.serializer()), data.cardioEntries),
            )

            profileDao.clear()
            data.profile?.let { saveProfile(it) }
            programDao.clear()
            data.program?.let { saveProgram(it) }

            workoutDao.clearAll()
            data.workouts.forEach { logWorkout(it) }

            skippedSessionDao.clearAll()
            data.skippedSessions.forEach { recordSkippedSession(it) }

            weightDao.clearAll()
            data.weights.forEach { recordWeight(it) }

            foodDao.clearAll()
            data.foodEntries.forEach { addFoodEntry(it) }

            calibrationDao.clearAll()
            data.calibrations.forEach { saveCalibration(it) }

            activeSessionDao.clear()
            data.activeSession?.let { saveActiveSession(it) }
        }
    }
}

private fun WorkoutLog.toEntity(): WorkoutEntity = WorkoutEntity(
    id = id,
    dateIso = dateIso,
    dayIndex = dayIndex,
    week = week,
    seconds = seconds,
    note = note,
    skippedExerciseIds = skippedExerciseIds,
    partial = partial,
    focus = focus,
)

/** Maps domain sets to rows; the list position becomes the row's [SetEntryEntity.ordinal]. */
private fun List<SetEntry>.toEntities(workoutId: String): List<SetEntryEntity> =
    mapIndexed { ordinal, set ->
        SetEntryEntity(
            workoutId = workoutId,
            ordinal = ordinal,
            exerciseId = set.exerciseId,
            setIndex = set.setIndex,
            reps = set.reps,
            weightKg = set.weightKg,
            rir = set.rir,
        )
    }
