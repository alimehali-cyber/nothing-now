package app.yal.fit.data

import kotlinx.serialization.Serializable

// ---------------------------------------------------------------------------
// Language
// ---------------------------------------------------------------------------

@Serializable
enum class Lang { FA, EN }

/** A string that exists in both languages. */
@Serializable
data class Bi(val fa: String, val en: String) {
    fun of(lang: Lang): String = if (lang == Lang.FA) fa else en
}

@Serializable
data class BiList(val fa: List<String>, val en: List<String>) {
    fun of(lang: Lang): List<String> = if (lang == Lang.FA) fa else en
}

// ---------------------------------------------------------------------------
// Profile
// ---------------------------------------------------------------------------

@Serializable
enum class Sex { MALE, FEMALE }

@Serializable
enum class Goal { FAT_LOSS, MUSCLE, STRENGTH, HEALTH, ENDURANCE }

@Serializable
enum class Experience { BEGINNER, INTERMEDIATE, ADVANCED }

/**
 * How the body has responded to food and training so far. It is a self
 * description, not a fixed category: it only nudges the calorie target and the
 * amount of weekly volume a little. See docs/METHOD.md.
 */
@Serializable
enum class BodyType { LEAN, ATHLETIC, SOFTER, UNSURE }

@Serializable
enum class EquipmentAccess { BODYWEIGHT, HOME, GYM }

@Serializable
enum class Limitation { KNEE, LOW_BACK, SHOULDER, WRIST, ANKLE, HIP }

@Serializable
data class UserProfile(
    val name: String = "",
    val age: Int = 30,
    val sex: Sex = Sex.MALE,
    val heightCm: Int = 175,
    val weightKg: Float = 75f,
    val bodyType: BodyType = BodyType.UNSURE,
    val experience: Experience = Experience.BEGINNER,
    val goal: Goal = Goal.MUSCLE,
    /** Mirror of trainingDays.size, kept for older backups and quick stats. */
    val daysPerWeek: Int = 3,
    /**
     * Weekday offsets the person chose (0 = Saturday ... 6 = Friday, the same
     * numbering as Schedule.weekdayOffset). Empty means "not chosen yet":
     * fall back to Schedule.offsets(daysPerWeek) so old backups keep working.
     */
    val trainingDays: List<Int> = emptyList(),
    /** Start time per weekday offset, minutes from midnight. Missing = default. */
    val trainingTimeByDay: Map<Int, Int> = emptyMap(),
    val minutesPerSession: Int = 45,
    val equipment: EquipmentAccess = EquipmentAccess.GYM,
    val limitations: List<Limitation> = emptyList(),
    val createdAt: Long = 0L,
)

// ---------------------------------------------------------------------------
// The exercise library (assets/exercises.json)
// ---------------------------------------------------------------------------

@Serializable
enum class Pattern {
    SQUAT, HINGE, LUNGE, CALVES, HAM_CURL, QUAD_ISO, HIP_ABDUCT,
    H_PUSH, V_PUSH, H_PULL, V_PULL, LAT_RAISE, REAR_DELT, SHRUG,
    BICEPS, TRICEPS, CORE_ANTI_EXT, CORE_LATERAL, CORE_FLEX, CORE_ANTI_ROT,
    CONDITIONING, CARDIO, MOBILITY,
}

@Serializable
enum class Level { BEGINNER, INTERMEDIATE, ADVANCED }

@Serializable
enum class Kind { STRENGTH, CARDIO, MOBILITY, CONDITIONING }

@Serializable
enum class Equip {
    BODYWEIGHT, BAND, DUMBBELL, EZ_BAR, BARBELL, KETTLEBELL, MACHINE, CABLE,
    BENCH, RACK, PULLUP_BAR, MAT, CHAIR, TOWEL, DOORFRAME, ROPE, CARDIO_MACHINE, TABLE,
    PLATE, SUSPENSION, BALL, MEDICINE_BALL, SLED,
}

@Serializable
data class MuscleShare(val name: String, val share: Float)

@Serializable
data class MistakeInfo(val id: String, val region: String, val label: Bi)

@Serializable
data class ExerciseInfo(
    val id: String,
    val name: Bi,
    val pattern: Pattern,
    val level: Level,
    val kind: Kind,
    val equipment: List<Equip>,
    val compound: Boolean = false,
    val unilateral: Boolean = false,
    val isometric: Boolean = false,
    val tempo: Bi,
    val cues: BiList,
    val safety: List<Limitation> = emptyList(),
    val next: String? = null,
    val frames: Int,
    val fps: Int,
    val muscles: List<MuscleShare>,
    val mistakes: List<MistakeInfo>,
) {
    val primaryMuscle: String get() = muscles.firstOrNull()?.name ?: ""
}

@Serializable
data class LibraryFile(
    val version: Int = 1,
    val muscles: Map<String, String> = emptyMap(),
    val exercises: List<ExerciseInfo> = emptyList(),
)

// ---------------------------------------------------------------------------
// Program
// ---------------------------------------------------------------------------

@Serializable
enum class Split { FULL_BODY_1, FULL_BODY_2, FULL_BODY_3, UPPER_LOWER, UPPER_LOWER_PPL, PPL_X2, PPL_X2_FULL, FULL_BODY_UPPER_LOWER }

@Serializable
enum class Focus { FULL_BODY, UPPER, LOWER, PUSH, PULL, LEGS }

@Serializable
enum class ItemRole { WARMUP, MAIN, SECONDARY, ACCESSORY, CORE, CARDIO, COOLDOWN }

@Serializable
data class ProgramItem(
    val exerciseId: String,
    val role: ItemRole,
    val sets: Int,
    val repLow: Int,
    val repHigh: Int,
    val restSec: Int,
    /** Target reps in reserve, shown as "RIR 2". 0 means the set is taken to failure. */
    val rir: Int,
    /** Minutes, only for cardio items. */
    val minutes: Int = 0,
)

@Serializable
data class DayPlan(
    val index: Int,
    val key: String,
    val focus: Focus,
    val items: List<ProgramItem>,
    /** Minutes of the session, warm-up and cool-down included. */
    val minutes: Int,
)

@Serializable
data class VolumeRow(val muscle: String, val sets: Float, val minRecommended: Float, val maxUseful: Float)

@Serializable
enum class Metric { WEIGHT_DOWN, WEIGHT_UP, MUSCLE_UP, STRENGTH_UP, ENDURANCE_UP, HEALTH_UP }

@Serializable
data class Outlook(
    val metric: Metric,
    val low: Float,
    val high: Float,
    /** KG_OR_PERCENT: kilograms for body weight and muscle, percent for strength. */
    val percent: Boolean = false,
)

@Serializable
data class NutritionPlan(
    val bmr: Int,
    val tdee: Int,
    val calories: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbsG: Int,
    val deficit: Int,
)

@Serializable
data class CardioPlan(
    val sessionsPerWeek: Int,
    val minutesPerSession: Int,
    /** Which of the shipped cardio clips fit the plan, most suitable first. */
    val examples: List<String>,
    val weeklyMinutes: Int,
)

@Serializable
data class Program(
    val createdAt: Long,
    val startDateIso: String,
    /** 0 = open-ended: the plan rolls on indefinitely in repeating blocks. */
    val weeks: Int = 0,
    /** Weekday offsets (0 = Saturday) this program is scheduled on. Empty = legacy derivation from days.size. */
    val trainingDays: List<Int> = emptyList(),
    /** Planned start time per weekday offset, minutes from midnight. */
    val sessionTimes: Map<Int, Int> = emptyMap(),
    val split: Split,
    val days: List<DayPlan>,
    val volume: List<VolumeRow>,
    val nutrition: NutritionPlan,
    val cardio: CardioPlan,
    val outlook: List<Outlook>,
    val deloadWeeks: List<Int>,
    val goal: Goal,
    val experience: Experience,
)

// ---------------------------------------------------------------------------
// Training log
// ---------------------------------------------------------------------------

@Serializable
enum class SetType { WORKING, WARMUP, DROP, MYO_REP }

@Serializable
data class SetEntry(
    val exerciseId: String,
    val setIndex: Int,
    val reps: Int,
    val weightKg: Float,
    val rir: Int? = null,
    val type: SetType = SetType.WORKING,
)

@Serializable
data class ReadinessCheckIn(
    val dateIso: String,
    /** 1 (very fatigued) to 5 (fresh and ready). */
    val score: Int = 3,
    val note: String = "",
)

@Serializable
data class MuscleFeedback(
    val muscle: String,
    /** 1 (not sore) to 3 (very sore). */
    val soreness: Int = 2,
    /** 1 (low pump) to 3 (strong pump). */
    val pump: Int = 2,
    /** 1 (painful/irritated) to 3 (comfortable). */
    val jointComfort: Int = 3,
)

@Serializable
data class WorkoutLog(
    val id: String,
    val dateIso: String,
    val dayIndex: Int,
    val week: Int,
    val seconds: Int,
    val sets: List<SetEntry>,
    val note: String = "",
    val readiness: Int? = null,
    val muscleFeedback: List<MuscleFeedback> = emptyList(),
)

@Serializable
data class WeightEntry(val dateIso: String, val kg: Float)

/** One logged food item. Stored as a snapshot so editing a food never rewrites history. */
@Serializable
data class FoodEntry(
    val id: String,
    val dateIso: String,
    val name: String,
    val kcal: Int,
    val proteinG: Int,
)

/** A working weight found by the guided calibration, per exercise. */
@Serializable
data class Calibration(
    val exerciseId: String,
    val weightKg: Float,
    val reps: Int,
    val dateIso: String,
)

// ---------------------------------------------------------------------------
// Everything that is saved on the device
// ---------------------------------------------------------------------------

@Serializable
data class AppData(
    val lang: Lang = Lang.FA,
    val profile: UserProfile? = null,
    val program: Program? = null,
    val workouts: List<WorkoutLog> = emptyList(),
    val weights: List<WeightEntry> = emptyList(),
    val foodEntries: List<FoodEntry> = emptyList(),
    /** One-way Health Connect sync of workouts and weight; off until granted. */
    val healthConnectEnabled: Boolean = false,
    val calibrations: List<Calibration> = emptyList(),
    /** Which body the 3D player shows. Follows the profile sex unless changed. */
    val bodyModel: Sex = Sex.MALE,
    val onboarded: Boolean = false,
    /** Bumped when the program is regenerated. */
    val planVersion: Int = 1,
)
