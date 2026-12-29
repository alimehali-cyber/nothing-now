package app.yal.fit

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.room.Room
import app.yal.fit.data.ActiveSession
import app.yal.fit.data.AppData
import app.yal.fit.data.Calibration
import app.yal.fit.data.CardioEntry
import app.yal.fit.data.DecodeOutcome
import app.yal.fit.data.FoodEntry
import app.yal.fit.data.JsonStore
import app.yal.fit.data.JsonToRoomMigrator
import app.yal.fit.data.Lang
import app.yal.fit.data.Library
import app.yal.fit.data.ReadinessEntry
import app.yal.fit.data.SessionSkip
import app.yal.fit.data.Sex
import app.yal.fit.data.ThemeMode
import app.yal.fit.data.sanitized
import app.yal.fit.data.UserProfile
import app.yal.fit.data.WeightEntry
import app.yal.fit.data.WorkoutLog
import app.yal.fit.data.YalDatabase
import app.yal.fit.data.YalRepository
import app.yal.fit.data.decodeAppData
import app.yal.fit.data.normalizedAfterDeath
import app.yal.fit.data.yalJson
import app.yal.fit.domain.Planner
import app.yal.fit.domain.forPlanning
import app.yal.fit.health.HealthConnectSync
import app.yal.fit.reminders.ReminderScheduler
import app.yal.fit.domain.Adaptation
import app.yal.fit.domain.Schedule
import app.yal.fit.domain.effectiveTrainingDays
import app.yal.fit.i18n.EnStrings
import app.yal.fit.i18n.FaStrings
import app.yal.fit.i18n.Strings
import app.talktofit.exerciseplayer.ExerciseLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/**
 * Backup text uses the same JSON config and version-migration pipeline as
 * the on-device store, so a backup decodes exactly like a saved file (old
 * backups load with new-field defaults and migrate to the current schema).
 */
fun encodeBackup(data: AppData): String = yalJson.encodeToString(AppData.serializer(), data)

fun decodeBackup(text: String): AppData? =
    (decodeAppData(text) as? DecodeOutcome.Ok)?.data

/**
 * The saved file could not be read (corrupt, or written by a newer app
 * version). [quarantinePath] holds a preserved copy of the original file;
 * writes stay blocked until the user explicitly chooses how to proceed, so
 * the original data is never overwritten before recovery options exist.
 */
data class CorruptionInfo(val quarantinePath: String, val newerVersion: Boolean)

sealed interface LibraryState {
    data object Loading : LibraryState
    data class Ready(val library: Library) : LibraryState
    data class Failed(val message: String) : LibraryState
}

/**
 * The single source of truth for the screens. It holds the saved data, the
 * library of exercises and the 3D player, and it is the only place that writes.
 */
class AppState(context: Context) {
    private val app = context.applicationContext

    // Room is the primary store (Phase 1 cutover). The JSON store object is
    // kept only for its quarantine-copy load path during boot/recovery; the
    // original yal.json is consumed once by JsonToRoomMigrator and archived.
    private val jsonFile = File(app.filesDir, "yal.json")
    private val store = JsonStore(jsonFile)
    private val database = Room.databaseBuilder(app, YalDatabase::class.java, YalDatabase.DATABASE_NAME).build()
    private val repository = YalRepository(database)
    private val migrator = JsonToRoomMigrator(database, repository)
    private val saveSeq = AtomicLong(0)
    private val saveMutex = Mutex()

    @Volatile
    private var lastSavedSeq: Long = -1L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var data by mutableStateOf(AppData())
        private set

    var libraryState by mutableStateOf<LibraryState>(LibraryState.Loading)
        private set

    var ready by mutableStateOf(false)
        private set

    /** Non-null while the saved file is unreadable and awaiting the user's recovery choice. */
    var corruption by mutableStateOf<CorruptionInfo?>(null)
        private set

    /** True when the latest save attempt failed; cleared by the next successful write. */
    var saveFailed by mutableStateOf(false)
        private set

    /** The vendored player reads the clips from assets/data. */
    val playerLibrary: ExerciseLibrary = ExerciseLibrary(app.assets, "data")

    val strings: Strings
        get() = if (data.lang == Lang.FA) faStrings else enStrings

    private val faStrings = FaStrings()
    private val enStrings = EnStrings()

    val library: Library? get() = (libraryState as? LibraryState.Ready)?.library

    init {
        io.launch {
            val loaded = runCatching { loadMigratedData() }
            val result = runCatching { Library.load(app) }
            withContext(Dispatchers.Main) {
                loaded.fold(
                    onSuccess = { attempt ->
                        if (attempt.corruption != null) {
                            // Never silently start over: the in-memory
                            // default is held, writes stay blocked, and the
                            // recovery dialog offers retry / copy / fresh.
                            corruption = attempt.corruption
                            data = attempt.data
                        } else {
                            data = attempt.data
                        }
                    },
                    onFailure = {
                        corruption = CorruptionInfo(jsonFile.absolutePath, newerVersion = false)
                        saveFailed = true
                    },
                )
                // A draft whose timer was still running when the process
                // died is banked only up to its last saved change, so time
                // away from the app never counts as training time.
                val normalized = data.activeSession?.normalizedAfterDeath()
                if (normalized != null && normalized != data.activeSession) {
                    val next = data.copy(activeSession = normalized)
                    data = next
                    persistNow(next)
                }
                libraryState = result.fold(
                    onSuccess = { LibraryState.Ready(it) },
                    onFailure = { LibraryState.Failed(it.message ?: "exercises.json") },
                )
                rebuildProgramIfMissing()
                ready = true
                // Alarms may have been lost while the process was dead.
                rescheduleReminders()
            }
        }
    }

    private class LoadAttempt(val data: AppData, val corruption: CorruptionInfo?)

    /**
     * Boot/retry load path: run the JSON -> Room migration first (a no-op
     * once Room holds the data), then read the Room snapshot. An unreadable
     * or newer JSON file short-circuits into the existing quarantine
     * recovery flow with writes blocked and Room untouched.
     */
    private suspend fun loadMigratedData(): LoadAttempt =
        when (migrator.migrate(jsonFile)) {
            JsonToRoomMigrator.Outcome.UnreadablePreserved -> corruptAttempt(newerVersion = false)
            JsonToRoomMigrator.Outcome.NewerVersionPreserved -> corruptAttempt(newerVersion = true)
            else -> LoadAttempt(repository.observeSnapshot().first(), corruption = null)
        }

    private fun corruptAttempt(newerVersion: Boolean): LoadAttempt =
        when (val outcome = store.load()) {
            is JsonStore.LoadOutcome.Corrupt -> {
                // Best effort: keep the recovery dialog in the language the
                // damaged file was saved with.
                val preserved = runCatching { outcome.quarantine.readText() }.getOrNull().orEmpty()
                val lang = if (Regex("\"lang\"\\s*:\\s*\"EN\"").containsMatchIn(preserved)) Lang.EN else Lang.FA
                LoadAttempt(
                    data = AppData(lang = lang),
                    corruption = CorruptionInfo(outcome.quarantine.absolutePath, outcome.newerVersion),
                )
            }
            is JsonStore.LoadOutcome.Ok -> LoadAttempt(outcome.data, corruption = null)
            JsonStore.LoadOutcome.Empty -> LoadAttempt(AppData(), corruption = null)
        }

    /** Tries again when the library failed to load, for example after a reboot. */
    fun reload() {
        libraryState = LibraryState.Loading
        io.launch {
            val result = runCatching { Library.load(app) }
            withContext(Dispatchers.Main) {
                libraryState = result.fold(
                    onSuccess = { LibraryState.Ready(it) },
                    onFailure = { LibraryState.Failed(it.message ?: "exercises.json") },
                )
                rebuildProgramIfMissing()
                ready = true
            }
        }
    }

    // ------------------------------------------------------------------ writing

    private fun update(block: (AppData) -> AppData) {
        val next = block(data)
        data = next
        persistNow(next)
    }

    /**
     * Serialized, ordered saving to Room: every update takes the next
     * sequence number and writes run under a mutex via one whole-snapshot
     * transaction (`replaceAll`), ignoring any snapshot older than the last
     * one landed — rapid successive changes can no longer race or resurrect
     * stale data. While a corrupted save file is unresolved, writes are
     * blocked so the original is never overwritten before the user has had
     * the choice. Failures surface via [saveFailed] instead of being
     * swallowed.
     */
    private fun persistNow(snapshot: AppData) {
        if (corruption != null) return
        val seq = saveSeq.incrementAndGet()
        io.launch {
            val result = runCatching {
                saveMutex.withLock {
                    if (seq > lastSavedSeq) {
                        repository.replaceAll(snapshot)
                        lastSavedSeq = seq
                    }
                }
            }
            withContext(Dispatchers.Main) {
                if (result.isFailure) {
                    saveFailed = true
                } else if (seq == saveSeq.get()) {
                    saveFailed = false
                }
            }
        }
    }

    /** Waits for queued saves to finish; called when the app pauses. */
    suspend fun flushSaves() {
        saveMutex.withLock { }
    }

    /** Text of the preserved corrupted file, for the recovery dialog's "copy" action. */
    fun corruptedText(): String =
        corruption?.let { runCatching { File(it.quarantinePath).readText() }.getOrNull() } ?: ""

    /**
     * Re-runs migration + Room load after a corruption report (e.g. the
     * JSON file was repaired externally). A successful migration clears the
     * block; still-corrupt input re-enters the recovery flow untouched.
     */
    fun retryLoad() {
        io.launch {
            val loaded = runCatching { loadMigratedData() }
            withContext(Dispatchers.Main) {
                loaded.fold(
                    onSuccess = { attempt ->
                        corruption = attempt.corruption
                        if (attempt.corruption == null) data = attempt.data
                    },
                    onFailure = {
                        corruption = CorruptionInfo(jsonFile.absolutePath, newerVersion = false)
                        saveFailed = true
                    },
                )
            }
        }
    }

    /**
     * Moves a leftover `yal.json` aside (bytes preserved) so it can never be
     * re-imported over Room data the user has since chosen (fresh start or
     * backup restore). Room's migration marker is the second line of defence.
     */
    private fun shelveJsonFile() {
        runCatching {
            if (jsonFile.exists()) {
                val dest = File(jsonFile.parentFile, "yal.json.shelved-${System.currentTimeMillis()}.json")
                if (!jsonFile.renameTo(dest)) {
                    jsonFile.copyTo(dest, overwrite = false)
                    jsonFile.delete()
                }
            }
        }
    }

    /**
     * Explicit user choice after corruption: shelve the unreadable file
     * (the preserved copy stays on disk untouched) and start over with
     * empty data. Only this action unblocks writes.
     */
    fun startFreshAfterCorruption() {
        val fresh = AppData(lang = data.lang)
        shelveJsonFile()
        corruption = null
        data = fresh
        persistNow(fresh)
        rescheduleReminders()
    }

    fun setLang(lang: Lang) = update { it.copy(lang = lang) }

    fun setBodyModel(sex: Sex) = update { it.copy(bodyModel = sex) }

    fun finishOnboarding(profile: UserProfile) {
        val current = library ?: return
        val normalized = profile.normalizedSchedule().copy(createdAt = System.currentTimeMillis())
        val program = Planner(current).plan(normalized.forPlanning(), Schedule.iso(Schedule.today()))
        update {
            it.copy(
                profile = normalized,
                program = program,
                bodyModel = profile.sex,
                onboarded = true,
            )
        }
    }

    /**
     * Edits keep the original start date: changing the training days should not
     * silently put the person back on week one. The plan is open-ended, so the
     * current week number survives a rebuild untouched.
     */
    fun updateProfile(rawProfile: UserProfile, rebuild: Boolean = true) {
        val profile = rawProfile.sanitized()
        val current = library
        val normalized = profile.normalizedSchedule()
        val start = data.program?.startDateIso ?: Schedule.iso(Schedule.today())
        val program = if (rebuild && current != null) {
            Planner(current).plan(normalized.forPlanning(), start, history = data.workouts)
        } else data.program
        update { it.copy(profile = normalized, program = program, bodyModel = normalized.sex) }
        // Days/times may have moved: rebuild reminder alarms from scratch.
        rescheduleReminders()
    }

    /**
     * Quick schedule edit from the profile: chosen weekdays and start times.
     * Rebuilds the plan on the new days (the split follows the day count)
     * while keeping the original start date and all logged history.
     */
    fun updateSchedule(trainingDays: List<Int>, trainingTimeByDay: Map<Int, Int>) {
        val profile = data.profile ?: return
        updateProfile(
            profile.copy(
                trainingDays = trainingDays.filter { it in 0..6 }.distinct().sorted().ifEmpty { profile.effectiveTrainingDays() },
                trainingTimeByDay = trainingTimeByDay,
            ),
        )
    }

    /**
     * "Continue from today": resolves every planned session that went by
     * untrained, so the rotation's next focus is the next scheduled session
     * from today on. Nothing is back-filled; the missed sessions are simply
     * excused (they count as skips, so adherence is not punished for them).
     */
    fun resyncRotation() {
        val program = data.program ?: return
        val extra = Adaptation.resyncSkips(program, data.workouts, data.skippedSessions, Schedule.today())
        if (extra.isEmpty()) return
        update { it.copy(skippedSessions = (it.skippedSessions + extra).sortedBy { skip -> skip.dateIso }) }
        rescheduleReminders()
    }

    /** Switches to the [days] weekdays the person actually trains on; history and start date are kept. */
    fun adoptWeeklyDays(days: Int) {
        val profile = data.profile ?: return
        if (data.program == null || days < 1) return
        val chosen = Adaptation.weekdaysToKeep(data.workouts, days, Schedule.today())
        updateSchedule(chosen, profile.trainingTimeByDay.filterKeys { it in chosen })
    }

    /** "Never program this again" (or undo it). Rebuilds the plan without it. */
    fun setExerciseExcluded(exerciseId: String, excluded: Boolean) {
        val profile = data.profile ?: return
        val current = profile.excludedExerciseIds
        val next = if (excluded) {
            if (exerciseId in current) current else current + exerciseId
        } else {
            current - exerciseId
        }
        if (next == current) return
        updateProfile(profile.copy(excludedExerciseIds = next))
    }

    /** "Always program this instead" (or clear it with null). Rebuilds the plan. */
    fun setExerciseSubstitute(exerciseId: String, substituteId: String?) {
        val profile = data.profile ?: return
        val current = profile.exerciseSubstitutes
        val next = when {
            substituteId == null || substituteId == exerciseId -> current - exerciseId
            else -> current + (exerciseId to substituteId)
        }
        if (next == current) return
        updateProfile(profile.copy(exerciseSubstitutes = next))
    }

    fun regenerate() {
        val profile = data.profile ?: return
        val current = library ?: return
        val start = data.program?.startDateIso ?: Schedule.iso(Schedule.today())
        val program = Planner(current).plan(profile.forPlanning(), start, history = data.workouts)
        update { it.copy(program = program, planVersion = it.planVersion + 1) }
    }

    /**
     * Boot recovery: a profile with no program (corrupt payload quarantined
     * by the repository, or an interrupted onboarding) gets a fresh plan
     * built from the surviving history instead of a blank home screen.
     * Never runs inside the corruption-recovery flow (profile is null there).
     */
    private fun rebuildProgramIfMissing() {
        if (corruption == null && data.profile != null && data.program == null) {
            regenerate()
        }
    }

    fun logWorkout(log: WorkoutLog) {
        val sync = data.healthConnectEnabled
        val title = strings.todayTitle
        update { it.copy(workouts = (it.workouts + log).sortedBy { entry -> entry.dateIso }) }
        // Today's reminder must not fire once today's session is done.
        rescheduleReminders()
        if (sync) io.launch { HealthConnectSync.writeWorkout(app, log, title) }
    }

    fun logWeight(kg: Float, dateIso: String = Schedule.iso(Schedule.today())) {
        val entry = WeightEntry(dateIso, kg)
        val sync = data.healthConnectEnabled
        update {
            it.copy(weights = (it.weights.filterNot { old -> old.dateIso == dateIso } + entry).sortedBy { w -> w.dateIso })
        }
        if (sync) io.launch { HealthConnectSync.writeWeight(app, kg, dateIso) }
    }

    fun calibrationFor(exerciseId: String): Calibration? =
        data.calibrations.lastOrNull { it.exerciseId == exerciseId }

    fun saveCalibration(exerciseId: String, weightKg: Float, reps: Int) = update { current ->
        val entry = Calibration(exerciseId, weightKg, reps, Schedule.iso(Schedule.today()))
        current.copy(calibrations = current.calibrations.filterNot { it.exerciseId == exerciseId } + entry)
    }

    fun removeWorkout(id: String) {
        update { it.copy(workouts = it.workouts.filterNot { it.id == id }) }
        rescheduleReminders()
    }

    /**
     * Correct one logged set by position in its workout (Phase 6 history
     * editing). Values are clamped to sane ranges; the set keeps its
     * exercise and set number, only reps/weight/effort change. Progression
     * and volume maths read logs afresh, so corrections take effect at once.
     */
    fun updateWorkoutSet(workoutId: String, position: Int, reps: Int, weightKg: Float, rir: Int?) {
        val cleanReps = reps.coerceIn(1, 200)
        val cleanKg = weightKg.coerceIn(0f, 500f)
        val cleanRir = rir?.coerceIn(0, 4)
        update { current ->
            current.copy(
                workouts = current.workouts.map { log ->
                    if (log.id != workoutId || position !in log.sets.indices) {
                        log
                    } else {
                        log.copy(
                            sets = log.sets.mapIndexed { index, set ->
                                if (index == position) {
                                    set.copy(reps = cleanReps, weightKg = cleanKg, rir = cleanRir)
                                } else {
                                    set
                                }
                            },
                        )
                    }
                },
            )
        }
    }

    /**
     * Delete one logged set by position. Remaining sets keep their order and
     * are renumbered per exercise; a workout left with no sets is removed
     * entirely (a zero-set log would read as training it never was).
     */
    fun removeWorkoutSet(workoutId: String, position: Int) {
        update { current ->
            current.copy(
                workouts = current.workouts.mapNotNull { log ->
                    if (log.id != workoutId || position !in log.sets.indices) {
                        log
                    } else {
                        val kept = log.sets.filterIndexed { index, _ -> index != position }
                        if (kept.isEmpty()) {
                            null
                        } else {
                            val counters = mutableMapOf<String, Int>()
                            val renumbered = kept.map { set ->
                                val next = (counters[set.exerciseId] ?: 0) + 1
                                counters[set.exerciseId] = next
                                set.copy(setIndex = next)
                            }
                            log.copy(sets = renumbered)
                        }
                    }
                },
            )
        }
    }

    /**
     * "Not today": resolves today's occurrence in the rotation without
     * training it. One skip per date; tapping again does nothing. The focus
     * returns next cycle — a skip is a decision, not a debt, and it must
     * never stack into a punitive catch-up workout.
     */
    fun skipSession(dayIndex: Int, dateIso: String = Schedule.iso(Schedule.today())) {
        update { current ->
            if (current.skippedSessions.any { it.dateIso == dateIso }) current
            else current.copy(
                skippedSessions = (current.skippedSessions + SessionSkip(dateIso, dayIndex))
                    .sortedBy { it.dateIso },
            )
        }
        rescheduleReminders()
    }

    /** Undoes a same-day skip made in error; the session becomes due again. */
    fun removeSkip(dateIso: String) {
        update { current ->
            current.copy(skippedSessions = current.skippedSessions.filterNot { it.dateIso == dateIso })
        }
        rescheduleReminders()
    }

    // ------------------------------------------------------- unfinished workout

    /**
     * Persists the in-progress workout. Timing fields are owned here: a new
     * draft starts its timer segment now; saving over an existing draft for
     * the same day keeps its start time, banked active time and running
     * segment, so set-by-set saves never reset the clock.
     */
    fun saveActiveSession(draft: ActiveSession) {
        val now = System.currentTimeMillis()
        update { current ->
            val existing = current.activeSession?.takeIf { it.dayIndex == draft.dayIndex }
            val merged = draft.copy(
                startedAtEpochMs = existing?.startedAtEpochMs?.takeIf { it > 0L } ?: now,
                bankedMs = existing?.bankedMs ?: 0L,
                segmentStartEpochMs = existing?.segmentStartEpochMs ?: now,
                updatedAtEpochMs = now,
            )
            current.copy(activeSession = merged)
        }
    }

    /** Banks the running timer segment (session screen left, app paused). */
    fun pauseDraftSegment() {
        val now = System.currentTimeMillis()
        update { current ->
            val draft = current.activeSession
            val segmentStart = draft?.segmentStartEpochMs
            if (draft == null || segmentStart == null) {
                current
            } else {
                current.copy(
                    activeSession = draft.copy(
                        bankedMs = draft.bankedMs + (now - segmentStart).coerceAtLeast(0L),
                        segmentStartEpochMs = null,
                        updatedAtEpochMs = now,
                    ),
                )
            }
        }
    }

    /** Finished or abandoned: the draft is cleared; it never becomes history by itself. */
    fun clearActiveSession() = update { current ->
        if (current.activeSession == null) current else current.copy(activeSession = null)
    }

    fun logFood(name: String, kcal: Int, proteinG: Int, dateIso: String = Schedule.iso(Schedule.today())) {
        val entry = FoodEntry(newWorkoutId(), dateIso, name.trim(), kcal.coerceIn(0, 5000), proteinG.coerceIn(0, 500))
        update { it.copy(foodEntries = (it.foodEntries + entry).sortedBy { e -> e.dateIso }) }
    }

    fun removeFood(id: String) = update { it.copy(foodEntries = it.foodEntries.filterNot { it.id == id }) }

    /**
     * Save today's readiness check-in (one entry per day; saving again
     * replaces it). Values are clamped to sane ranges here so stored data
     * can never carry nonsense into the advice maths.
     */
    fun saveReadiness(entry: ReadinessEntry) {
        val clean = entry.copy(
            sleepMinutes = entry.sleepMinutes?.coerceIn(0, 16 * 60),
            soreness = entry.soreness?.coerceIn(1, 5),
            availableMinutes = entry.availableMinutes?.coerceIn(5, 24 * 60),
        )
        update { current ->
            val kept = current.readinessEntries.filterNot { it.dateIso == clean.dateIso }
            current.copy(readinessEntries = (kept + clean).sortedBy { it.dateIso })
        }
    }

    /** Log a bout of cardio: a session's actual minutes, or minutes added by hand. */
    fun logCardio(minutes: Int, dateIso: String = Schedule.iso(Schedule.today())) {
        val clean = minutes.coerceIn(0, 600)
        if (clean <= 0) return
        val entry = CardioEntry(newWorkoutId(), dateIso, clean)
        update { it.copy(cardioEntries = (it.cardioEntries + entry).sortedBy { e -> e.dateIso }) }
    }

    fun removeCardio(id: String) = update { it.copy(cardioEntries = it.cardioEntries.filterNot { it.id == id }) }

    /** Last night's sleep from Health Connect (other apps), for the check-in form. Null when unavailable or not granted. */
    fun fetchLastNightSleep(onResult: (Int?) -> Unit) {
        io.launch {
            val minutes = HealthConnectSync.readLastNightSleepMinutes(app)
            withContext(Dispatchers.Main) { onResult(minutes) }
        }
    }

    /**
     * Import the last 7 days of exercise minutes recorded by *other* apps in
     * Health Connect, one entry per day. Days that already have a manual
     * entry are skipped, so a walk logged by hand is never counted twice.
     * Reports how many days were imported (0 when nothing was granted/found).
     */
    fun importCardioFromHealthConnect(onDone: (Int) -> Unit) {
        io.launch {
            val repo = repository
            val today = Schedule.today()
            val byDay = HealthConnectSync.readExerciseMinutesByDay(app, today.minusDays(6), today)
            var imported = 0
            withContext(Dispatchers.Main) {
                val haveDay = data.cardioEntries.map { it.dateIso }.toSet()
                val fresh = byDay.entries
                    .filter { (dateIso, _) -> dateIso !in haveDay }
                    .map { (dateIso, minutes) -> CardioEntry(newWorkoutId(), dateIso, minutes.coerceIn(1, 600)) }
                if (fresh.isNotEmpty()) {
                    imported = fresh.size
                    update { it.copy(cardioEntries = (it.cardioEntries + fresh).sortedBy { e -> e.dateIso }) }
                }
                onDone(imported)
            }
        }
    }

    /** Total logged calories per day, for the adaptive expenditure maths. */
    fun dailyCalories(): Map<String, Int> =
        data.foodEntries.groupBy { it.dateIso }.mapValues { (_, entries) -> entries.sumOf { it.kcal } }

    /** Full backup as portable JSON text. Stays on the device unless the user shares it. */
    fun exportJson(): String = encodeBackup(data)

    /** Whether [text] is a backup [importJson] would accept (nothing is changed). */
    fun isValidBackup(text: String): Boolean {
        val restored = decodeBackup(text) ?: return false
        return restored.profile != null && restored.program != null
    }

    /** Restore from backup text. Returns false when the text is not a valid backup. */
    fun importJson(text: String): Boolean {
        val restored = decodeBackup(text) ?: return false
        if (restored.profile == null || restored.program == null) return false
        // A deliberate restore also resolves any corruption block: the
        // imported data replaces the unreadable file by the user's choice.
        // Shelve any leftover JSON first so it can never re-migrate over
        // the restored Room data on the next launch.
        shelveJsonFile()
        corruption = null
        update { restored }
        // Alarms follow the restored plan, not the one it replaced.
        rescheduleReminders()
        return true
    }

    fun setHealthConnectEnabled(on: Boolean) = update { it.copy(healthConnectEnabled = on) }

    /** Bookmark/unbookmark a library exercise (Phase 7 favorites). */
    fun toggleFavoriteExercise(exerciseId: String) = update { current ->
        val ids = current.favoriteExerciseIds
        val next = if (exerciseId in ids) ids - exerciseId else ids + exerciseId
        current.copy(favoriteExerciseIds = next)
    }

    /** Smart-coach insights on/off (Phase 8). Presentation only — the planner never reads this flag. */
    fun setCoachInsightsEnabled(on: Boolean) = update { it.copy(coachInsightsEnabled = on) }

    /** Visual theme choice; presentation only, never touches training data. */
    fun setThemeMode(mode: ThemeMode) = update { it.copy(themeMode = mode) }

    /** Training-time reminders on/off (Phase 6). Alarms rebuild immediately. */
    fun setRemindersEnabled(on: Boolean) {
        update { it.copy(remindersEnabled = on) }
        rescheduleReminders()
    }

    /** Rebuilds the next days' alarms from the current snapshot; never throws. */
    private fun rescheduleReminders() {
        ReminderScheduler.scheduleAll(app, data)
    }

    /** After Health Connect permission is granted, send the latest weight and
     *  the most recent workout once, so the history is not missing there. */
    fun syncLatestToHealthConnect() {
        val current = data
        val title = strings.todayTitle
        io.launch {
            current.weights.lastOrNull()?.let { HealthConnectSync.writeWeight(app, it.kg, it.dateIso) }
            current.workouts.lastOrNull()?.let { HealthConnectSync.writePastWorkout(app, it, title) }
        }
    }

    fun resetEverything() {
        update { AppData(lang = it.lang) }
        // Cancel the old plan's alarms instead of letting them fire
        // into the fresh, un-onboarded state.
        rescheduleReminders()
    }

    fun newWorkoutId(): String = UUID.randomUUID().toString()

    /** Kept for the session screen: run something after a frame. */
    fun launchMain(block: suspend () -> Unit) {
        scope.launch { block() }
    }
}

/**
 * One canonical schedule on the profile: the chosen weekdays written out in
 * full and daysPerWeek mirrored from them, so every reader (planner, energy
 * maths, stats) sees the same week no matter which field it looks at.
 */
fun UserProfile.normalizedSchedule(): UserProfile {
    val days = effectiveTrainingDays()
    return copy(
        trainingDays = days,
        daysPerWeek = days.size,
        trainingTimeByDay = trainingTimeByDay.filterKeys { it in days },
    )
}
