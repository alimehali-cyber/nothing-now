package app.yal.fit.data

import android.content.Context
import app.talktofit.exerciseplayer.Exercise
import kotlinx.serialization.json.Json

/** The exercise library, loaded once from `assets/exercises.json`. */
class Library(val file: LibraryFile) {
    private val byId: Map<String, ExerciseInfo> = file.exercises.associateBy { it.id }

    val all: List<ExerciseInfo> get() = file.exercises

    fun find(id: String): ExerciseInfo? = byId[id]

    /** Persian name of a muscle group, falling back to the English one. */
    fun muscleName(name: String, lang: Lang): String =
        if (lang == Lang.FA) file.muscles[name] ?: name else name

    /** The form of an exercise that the 3D player knows how to draw. */
    fun playerExercise(info: ExerciseInfo, lang: Lang): Exercise = Exercise(
        id = info.id,
        name = info.name.of(lang),
        frames = info.frames,
        fps = info.fps,
        muscles = info.muscles.map { Exercise.Muscle(it.name, it.share) },
        mistakes = info.mistakes.map { Exercise.Mistake(it.id, it.region, it.label.of(lang)) },
    )

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun load(context: Context): Library {
            val text = context.assets.open("exercises.json").bufferedReader().use { it.readText() }
            return Library(json.decodeFromString(LibraryFile.serializer(), text))
        }
    }
}

/** Which equipment a place has. */
val EquipmentAccess.allowed: Set<Equip>
    get() = when (this) {
        EquipmentAccess.BODYWEIGHT -> setOf(
            Equip.BODYWEIGHT, Equip.MAT, Equip.CHAIR, Equip.TOWEL, Equip.DOORFRAME, Equip.TABLE,
        )
        EquipmentAccess.HOME -> setOf(
            Equip.BODYWEIGHT, Equip.MAT, Equip.CHAIR, Equip.TOWEL, Equip.DOORFRAME, Equip.TABLE,
            Equip.BAND, Equip.DUMBBELL, Equip.PULLUP_BAR, Equip.ROPE,
        )
        EquipmentAccess.GYM -> Equip.entries.toSet()
    }

fun EquipmentAccess.has(equipment: List<Equip>): Boolean {
    val allowed = allowed
    return equipment.all { it in allowed }
}

/** True when the exercise is safe for every limitation the person reported. */
fun ExerciseInfo.fits(limitations: List<Limitation>): Boolean =
    limitations.isEmpty() || limitations.none { it in safety }

/**
 * Patterns that can stand in for each other when the library has nothing for
 * the first one (for example a vertical pull without a bar).
 */
val Pattern.fallbacks: List<Pattern>
    get() = when (this) {
        Pattern.V_PULL -> listOf(Pattern.H_PULL)
        Pattern.H_PULL -> listOf(Pattern.V_PULL)
        Pattern.V_PUSH -> listOf(Pattern.H_PUSH)
        Pattern.HAM_CURL -> listOf(Pattern.HINGE)
        Pattern.HIP_ABDUCT -> listOf(Pattern.LUNGE)
        Pattern.QUAD_ISO -> listOf(Pattern.SQUAT)
        Pattern.SHRUG -> listOf(Pattern.REAR_DELT)
        Pattern.REAR_DELT -> listOf(Pattern.H_PULL)
        Pattern.LAT_RAISE -> listOf(Pattern.V_PUSH)
        Pattern.BICEPS, Pattern.TRICEPS -> listOf(Pattern.H_PULL)
        Pattern.CORE_LATERAL, Pattern.CORE_FLEX, Pattern.CORE_ANTI_ROT -> listOf(Pattern.CORE_ANTI_EXT)
        Pattern.CALVES -> listOf(Pattern.SQUAT)
        else -> emptyList()
    }
