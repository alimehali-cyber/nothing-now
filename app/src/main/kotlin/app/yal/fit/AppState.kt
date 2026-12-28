package app.yal.fit

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.yal.fit.data.ActiveSession
import app.yal.fit.data.AppData
import app.yal.fit.data.Calibration
import app.yal.fit.data.DecodeOutcome
import app.yal.fit.data.FoodEntry
import app.yal.fit.data.JsonStore
import app.yal.fit.data.Lang
import app.yal.fit.data.Library
import app.yal.fit.data.SCHEMA_VERSION
import app.yal.fit.data.SessionSkip
import app.yal.fit.data.Sex
import app.yal.fit.data.UserProfile
import app.yal.fit.data.WeightEntry
import app.yal.fit.data.WorkoutLog
import app.yal.fit.data.decodeAppData
import app.yal.fit.data.normalizedAfterDeath
import app.yal.fit.data.yalJson
import app.yal.fit.domain.Planner
import app.yal.fit.domain.forPlanning
import app.yal.fit.health.HealthConnectSync
import app.yal.fit.domain.Schedule
import app.yal.fit.domain.effectiveTrainingDays
import app.yal.fit.i18n.EnStrings
import app.yal.fit.i18n.FaStrings
import app.yal.fit.i18n.Strings
import app.talktofit.exerciseplayer.ExerciseLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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
    private val store = JsonStore(File(app.filesDir, "yal.json"))
    private val saveSeq = AtomicLong(0)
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
            val outcome = store.load()
            val result = runCatching { Library.load(app) }
            withContext(Dispatchers.Main) {
                when (outcome) {
                    is JsonStore.LoadOutcome.Ok -> {
                        data = outcome.data
                        // Stamp the migrated schema version back to disk.
                        if (outcome.fromVersion < SCHEMA_VERSION) persistNow(outcome.data)
                    }
                    JsonStore.LoadOutcome.Empty -> Unit
                    is JsonStore.LoadOutcome.Corrupt -> {
                        // Never silently start over: an empty in-memory
                        // default is held, writes stay blocked, and the
                        // recovery dialog offers retry / copy / fresh start.
                        corruption = CorruptionInfo(
                            outcome.quarantine.absolutePath,
                            outcome.newerVersion,
                        )
                        // Best effort: keep the recovery dialog in the
                        // language the damaged file was saved with.
                        val preserved = runCatching { outcome.quarantine.readText() }.getOrNull().orEmpty()
                        if (Regex("\"lang\"\\s*:\\s*\"EN\"").containsMatchIn(preserved)) {
                            data = AppData(lang = Lang.EN)
                        }
                    }
                }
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
                ready = true
            }
        }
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
     * Serialized, ordered saving: every update takes the next sequence
     * number and the store writes under a mutex, ignoring any snapshot
     * older than the last one written — rapid successive changes can no
     * longer race or resurrect stale data. While a corrupted save file is
     * unresolved, writes are blocked so the original is never overwritten
     * before the user has had the choice. Failures surface via [saveFailed]
     * instead of being swallowed.
     */
    private fun persistNow(snapshot: AppData) {
        if (corruption != null) return
        val seq = saveSeq.incrementAndGet()
        io.launch {
            val result = store.save(snapshot, seq)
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
        store.flush()
    }

    /** Text of the preserved corrupted file, for the recovery dialog's "copy" action. */
    fun corruptedText(): String =
        corruption?.let { runCatching { File(it.quarantinePath).readText() }.getOrNull() } ?: ""

    /** Re-reads the save file after a corruption report (e.g. it was repaired externally). */
    fun retryLoad() {
        io.launch {
            when (val outcome = store.load()) {
                is JsonStore.LoadOutcome.Ok -> withContext(Dispatchers.Main) {
                    corruption = null
                    data = outcome.data
                    if (outcome.fromVersion < SCHEMA_VERSION) persistNow(outcome.data)
                }
                is JsonStore.LoadOutcome.Corrupt -> withContext(Dispatchers.Main) {
                    corruption = CorruptionInfo(
                        outcome.quarantine.absolutePath,
                        outcome.newerVersion,
                    )
                }
                JsonStore.LoadOutcome.Empty -> withContext(Dispatchers.Main) {
                    corruption = null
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
        corruption = null
        data = fresh
        persistNow(fresh)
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
    fun updateProfile(profile: UserProfile, rebuild: Boolean = true) {
        val current = library
        val normalized = profile.normalizedSchedule()
        val start = data.program?.startDateIso ?: Schedule.iso(Schedule.today())
        val program = if (rebuild && current != null) {
            Planner(current).plan(normalized.forPlanning(), start)
        } else data.program
        update { it.copy(profile = normalized, program = program, bodyModel = normalized.sex) }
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

    fun regenerate() {
        val profile = data.profile ?: return
        val current = library ?: return
        val start = data.program?.startDateIso ?: Schedule.iso(Schedule.today())
        val program = Planner(current).plan(profile.forPlanning(), start)
        update { it.copy(program = program, planVersion = it.planVersion + 1) }
    }

    fun logWorkout(log: WorkoutLog) {
        val sync = data.healthConnectEnabled
        val title = strings.todayTitle
        update { it.copy(workouts = (it.workouts + log).sortedBy { entry -> entry.dateIso }) }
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

    fun removeWorkout(id: String) = update { it.copy(workouts = it.workouts.filterNot { it.id == id }) }

    /**
     * "Not today": resolves today's occurrence in the rotation without
     * training it. One skip per date; tapping again does nothing. The focus
     * returns next cycle — a skip is a decision, not a debt, and it must
     * never stack into a punitive catch-up workout.
     */
    fun skipSession(dayIndex: Int, dateIso: String = Schedule.iso(Schedule.today())) = update { current ->
        if (current.skippedSessions.any { it.dateIso == dateIso }) current
        else current.copy(
            skippedSessions = (current.skippedSessions + SessionSkip(dateIso, dayIndex))
                .sortedBy { it.dateIso },
        )
    }

    /** Undoes a same-day skip made in error; the session becomes due again. */
    fun removeSkip(dateIso: String) = update { current ->
        current.copy(skippedSessions = current.skippedSessions.filterNot { it.dateIso == dateIso })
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

    /** Total logged calories per day, for the adaptive expenditure maths. */
    fun dailyCalories(): Map<String, Int> =
        data.foodEntries.groupBy { it.dateIso }.mapValues { (_, entries) -> entries.sumOf { it.kcal } }

    /** Full backup as portable JSON text. Stays on the device unless the user shares it. */
    fun exportJson(): String = encodeBackup(data)

    /** Restore from backup text. Returns false when the text is not a valid backup. */
    fun importJson(text: String): Boolean {
        val restored = decodeBackup(text) ?: return false
        if (restored.profile == null || restored.program == null) return false
        // A deliberate restore also resolves any corruption block: the
        // imported data replaces the unreadable file by the user's choice.
        corruption = null
        update { restored }
        return true
    }

    fun setHealthConnectEnabled(on: Boolean) = update { it.copy(healthConnectEnabled = on) }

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

    fun resetEverything() = update {
        AppData(lang = it.lang)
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
