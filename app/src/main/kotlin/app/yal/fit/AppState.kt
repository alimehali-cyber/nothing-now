package app.yal.fit

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.yal.fit.data.AppData
import app.yal.fit.data.Calibration
import app.yal.fit.data.FoodEntry
import app.yal.fit.data.Lang
import app.yal.fit.data.Library
import app.yal.fit.data.Sex
import app.yal.fit.data.UserProfile
import app.yal.fit.data.WeightEntry
import app.yal.fit.data.WorkoutLog
import app.yal.fit.domain.Planner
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
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/** Everything the app remembers, saved as one small JSON file in the app's own folder. */
class Store(context: Context) {
    private val file = File(context.filesDir, "yal.json")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun load(): AppData {
        if (!file.exists()) return AppData()
        return runCatching { json.decodeFromString(AppData.serializer(), file.readText()) }
            .getOrElse { AppData() }
    }

    fun save(data: AppData) {
        runCatching {
            val temp = File(file.parentFile, "yal.json.tmp")
            temp.writeText(json.encodeToString(AppData.serializer(), data))
            temp.renameTo(file)
        }
    }

    fun encode(data: AppData): String = encodeBackup(data)

    fun decode(text: String): AppData? = decodeBackup(text)
}

/** Backup text uses the same JSON config as the on-device store, so a backup
 *  decodes exactly like a saved file (old backups load with new-field defaults). */
private val backupJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
}

fun encodeBackup(data: AppData): String = backupJson.encodeToString(AppData.serializer(), data)

fun decodeBackup(text: String): AppData? =
    runCatching { backupJson.decodeFromString(AppData.serializer(), text.trim()) }.getOrNull()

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
    private val store = Store(app)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var data by mutableStateOf(AppData())
        private set

    var libraryState by mutableStateOf<LibraryState>(LibraryState.Loading)
        private set

    var ready by mutableStateOf(false)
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
            val loaded = store.load()
            val result = runCatching { Library.load(app) }
            withContext(Dispatchers.Main) {
                data = loaded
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
        io.launch { store.save(next) }
    }

    fun setLang(lang: Lang) = update { it.copy(lang = lang) }

    fun setBodyModel(sex: Sex) = update { it.copy(bodyModel = sex) }

    fun finishOnboarding(profile: UserProfile) {
        val current = library ?: return
        val normalized = profile.normalizedSchedule().copy(createdAt = System.currentTimeMillis())
        val program = Planner(current).plan(normalized, Schedule.iso(Schedule.today()))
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
            Planner(current).plan(normalized, start)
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
        val program = Planner(current).plan(profile, start)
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

    fun logFood(name: String, kcal: Int, proteinG: Int, dateIso: String = Schedule.iso(Schedule.today())) {
        val entry = FoodEntry(newWorkoutId(), dateIso, name.trim(), kcal.coerceIn(0, 5000), proteinG.coerceIn(0, 500))
        update { it.copy(foodEntries = (it.foodEntries + entry).sortedBy { e -> e.dateIso }) }
    }

    fun removeFood(id: String) = update { it.copy(foodEntries = it.foodEntries.filterNot { it.id == id }) }

    /** Total logged calories per day, for the adaptive expenditure maths. */
    fun dailyCalories(): Map<String, Int> =
        data.foodEntries.groupBy { it.dateIso }.mapValues { (_, entries) -> entries.sumOf { it.kcal } }

    /** Full backup as portable JSON text. Stays on the device unless the user shares it. */
    fun exportJson(): String = store.encode(data)

    /** Restore from backup text. Returns false when the text is not a valid backup. */
    fun importJson(text: String): Boolean {
        val restored = store.decode(text) ?: return false
        if (restored.profile == null || restored.program == null) return false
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
