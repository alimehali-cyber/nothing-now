package app.yal.fit.data

import kotlinx.serialization.Serializable

// ---------------------------------------------------------------------------
// Language
// ---------------------------------------------------------------------------

@Serializable
enum class Lang { FA, EN }

/** Visual theme: the original dark sky, or the light "Pretty" palette. */
@Serializable
enum class ThemeMode { DARK, PRETTY }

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

/**
 * One answer to the pre-exercise health questionnaire. NOT_SURE is treated
 * as cautiously as YES (see ScreeningLogic in domain/Screening.kt).
 */
@Serializable
enum class ScreeningAnswer { NO, NOT_SURE, YES }

/**
 * Answers to the short health questionnaire asked at onboarding (original
 * wording, following the general structure of established pre-participation
 * screening such as PAR-Q+: general questions first, professional advice
 * when any answer is not a clear "no"). Keys are the stable question ids
 * in domain/Screening.kt. This records self-reported answers only; it is
 * not a diagnosis and never implies medical clearance.
 */
@Serializable
data class Screening(
    val answers: Map<String, ScreeningAnswer> = emptyMap(),
    val completedAtIso: String = "",
)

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
    /** Health questionnaire answers; null for profiles created before screening existed. */
    val screening: Screening? = null,
    /**
     * Permanent exercise preferences (personalisation): exercises the person
     * asked never to program again. The planner excludes them from its pool;
     * learned skips (see Planner) are a separate, softer signal.
     */
    val excludedExerciseIds: List<String> = emptyList(),
    /**
     * Permanent substitutes: exerciseId -> exerciseId the planner should
     * program instead whenever it would pick the key. Only applied when the
     * substitute fits the slot (same pattern/fallback candidates) and the
     * person's kit and limitations.
     */
    val exerciseSubstitutes: Map<String, String> = emptyMap(),
)

/**
 * Clamps the numeric profile fields into sane ranges. Applied at the decode
 * choke point (boot file and backup import) and on profile updates, so a
 * corrupt or hand-edited backup can never crash the nutrition maths with
 * out-of-range values (e.g. Float.roundToInt() overflow). Identity for
 * anything the app's own bounded steppers can produce.
 */
fun UserProfile.sanitized(): UserProfile = copy(
    age = age.coerceIn(5, 110),
    heightCm = heightCm.coerceIn(100, 260),
    weightKg = if (weightKg.isFinite()) weightKg.coerceIn(20f, 600f) else 75f,
    daysPerWeek = daysPerWeek.coerceIn(1, 7),
    minutesPerSession = minutesPerSession.coerceIn(10, 480),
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
    /**
     * The strongest-worked muscle, by share — not merely the first listed,
     * so an out-of-order muscle list can never mislabel the exercise (the
     * planner's volume accounting and weak-point top-up key off this).
     */
    val primaryMuscle: String get() = muscles.maxByOrNull { it.share }?.name ?: ""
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
data class VolumeRow(
    val muscle: String,
    /** Effective weekly sets: direct sets plus capped indirect contributions. */
    val sets: Float,
    val minRecommended: Float,
    val maxUseful: Float,
    /** Direct weekly sets in the direct/indirect accounting (see Science.volumeContributions). */
    val directSets: Float = 0f,
    /** Indirect weekly sets, already capped at half a set per logged/planned set. */
    val indirectSets: Float = 0f,
)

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
data class SetEntry(
    val exerciseId: String,
    val setIndex: Int,
    val reps: Int,
    val weightKg: Float,
    val rir: Int? = null,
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
    /**
     * Exercises the person deliberately skipped in this session (equipment
     * busy, a joint complaining, no time). Recorded so a partial session is
     * never mistaken for a complete one by the progression maths: logged sets
     * still count, skipped exercises simply contribute nothing this time.
     */
    val skippedExerciseIds: List<String> = emptyList(),
    /** True when prescribed sets were skipped or exercises were dropped early. */
    val partial: Boolean = false,
    /**
     * The programme day's focus at the time this workout was logged,
     * snapshotted so history labels stay correct after the programme is
     * regenerated with a different split. Null on logs written before this
     * field existed (history then falls back to the current programme).
     */
    val focus: Focus? = null,
)

/**
 * One scheduled session the person explicitly skipped ("not today").
 * A skip resolves that occurrence in the rotation: the plan moves on to the
 * next session instead of stacking a debt of missed workouts, and the
 * skipped focus returns the following cycle. A session that is simply
 * missed (never opened, no record) does the opposite by design — the
 * rotation rolls it forward to the next training opportunity.
 */
@Serializable
data class SessionSkip(
    val dateIso: String,
    val dayIndex: Int,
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

/**
 * One day's readiness check-in (Phase 5): how the person arrives today.
 * Every field is optional — a partial check-in (only what they know) is
 * better than none, and missing answers simply stay out of the advice.
 * [sleepMinutes] is time asleep last night; [soreness] runs 1 (fresh) to
 * 5 (very sore); [availableMinutes] is the time actually available today
 * (null = the full planned session); [jointPain] means "train around a
 * hurting joint today".
 */
@Serializable
data class ReadinessEntry(
    val dateIso: String,
    val sleepMinutes: Int? = null,
    val soreness: Int? = null,
    val availableMinutes: Int? = null,
    val jointPain: Boolean = false,
)

/**
 * One bout of logged cardio (Phase 5): a session's cardio block with the
 * minutes actually done, a walk added by hand, or minutes imported from
 * Health Connect (other apps only, one entry per day). Planned cardio was
 * previously invisible after the session screen waved past it.
 */
@Serializable
data class CardioEntry(
    val id: String,
    val dateIso: String,
    val minutes: Int,
)

/** A working weight found by the guided calibration, per exercise. */
@Serializable
data class Calibration(
    val exerciseId: String,
    val weightKg: Float,
    val reps: Int,
    val dateIso: String,
)

/**
 * An unfinished workout, persisted on every change so the session survives
 * navigation, activity recreation and process death. Logged sets always
 * win: finishing turns this into a [WorkoutLog] (or a session skip when no
 * set was logged); abandoning discards it without touching history.
 *
 * Timing: [bankedMs] holds active segments already banked (the screen was
 * left), [segmentStartEpochMs] is when the current running segment began
 * (null while paused). Time away from the session screen never counts as
 * training time.
 */
@Serializable
data class ActiveSession(
    val dayIndex: Int,
    val entries: List<SetEntry> = emptyList(),
    val skippedExerciseIds: List<String> = emptyList(),
    /** itemIndex -> substitute exercise id, this session only. */
    val swapOverrides: Map<Int, String> = emptyMap(),
    val itemIndex: Int = 0,
    val note: String = "",
    val startedAtEpochMs: Long = 0L,
    val bankedMs: Long = 0L,
    val segmentStartEpochMs: Long? = null,
    val updatedAtEpochMs: Long = 0L,
)

/** Active milliseconds of a draft: banked segments plus the running one. */
fun draftDurationMs(draft: ActiveSession, nowMs: Long): Long {
    val running = draft.segmentStartEpochMs?.let { (nowMs - it).coerceAtLeast(0L) } ?: 0L
    return draft.bankedMs + running
}

/**
 * After process death a still-running segment is banked only up to the last
 * saved change ([ActiveSession.updatedAtEpochMs]): the gap while the app was
 * dead is unknown time, and unknown time must never become training time.
 */
fun ActiveSession.normalizedAfterDeath(): ActiveSession {
    val start = segmentStartEpochMs ?: return this
    val extra = (updatedAtEpochMs - start).coerceAtLeast(0L)
    return copy(bankedMs = bankedMs + extra, segmentStartEpochMs = null)
}

// ---------------------------------------------------------------------------
// Everything that is saved on the device
// ---------------------------------------------------------------------------

/**
 * Current on-disk schema version. Version 1 is every file written before
 * versioning existed (no `schemaVersion` field at all); loading migrates
 * v1 -> v2 explicitly (see data/Store.kt) and stamps the new version, so
 * existing user data and old backups keep working unchanged.
 */
const val SCHEMA_VERSION: Int = 2

@Serializable
data class AppData(
    val lang: Lang = Lang.FA,
    val profile: UserProfile? = null,
    val program: Program? = null,
    val workouts: List<WorkoutLog> = emptyList(),
    /** Scheduled sessions the person deliberately skipped; each one advances the rotation. */
    val skippedSessions: List<SessionSkip> = emptyList(),
    val weights: List<WeightEntry> = emptyList(),
    val foodEntries: List<FoodEntry> = emptyList(),
    /** Daily readiness check-ins (meta-backed; see YalRepository). */
    val readinessEntries: List<ReadinessEntry> = emptyList(),
    /** Logged cardio bouts (meta-backed; see YalRepository). */
    val cardioEntries: List<CardioEntry> = emptyList(),
    /** Bookmarked library exercises (meta-backed; see YalRepository). */
    val favoriteExerciseIds: List<String> = emptyList(),
    /** One-way Health Connect sync of workouts and weight; off until granted. */
    val healthConnectEnabled: Boolean = false,
    /** Training-time reminder notifications (Phase 6); off until turned on. */
    val remindersEnabled: Boolean = false,
    /**
     * Opt-in smart-coach insights (Phase 8): cross-domain patterns explained
     * on-device. Off by default; never changes the program or loads.
     */
    val coachInsightsEnabled: Boolean = false,
    /** Visual theme (meta-backed; see YalRepository). Dark until chosen. */
    val themeMode: ThemeMode = ThemeMode.DARK,
    val calibrations: List<Calibration> = emptyList(),
    /** Which body the 3D player shows. Follows the profile sex unless changed. */
    val bodyModel: Sex = Sex.MALE,
    val onboarded: Boolean = false,
    /** Bumped when the program is regenerated. */
    val planVersion: Int = 1,
    /** On-disk schema version; see [SCHEMA_VERSION]. */
    val schemaVersion: Int = SCHEMA_VERSION,
    /** Unfinished workout in progress; null when no session is open. */
    val activeSession: ActiveSession? = null,
)
