package app.yal.fit.i18n

import app.yal.fit.data.Bi
import app.yal.fit.data.BodyType
import app.yal.fit.data.DayPlan
import app.yal.fit.data.EquipmentAccess
import app.yal.fit.data.Experience
import app.yal.fit.data.Focus
import app.yal.fit.data.Goal
import app.yal.fit.data.ItemRole
import app.yal.fit.data.Lang
import app.yal.fit.data.Limitation
import app.yal.fit.data.Metric
import app.yal.fit.data.Pattern
import app.yal.fit.data.ProgramItem
import app.yal.fit.data.Sex
import app.yal.fit.data.Split
import kotlin.math.abs
import kotlin.math.roundToInt

/** A section of the "how this works" page. */
data class ScienceSection(val title: String, val paragraphs: List<String>)

/** One source. The citation itself stays in its original language. */
data class Reference(val text: String, val note: String)

/**
 * All the words in the app, in one of the two languages. Written per language
 * instead of translated line by line, so the Persian reads like Persian.
 */
interface Strings {
    val lang: Lang
    val isRtl: Boolean

    // --- shell
    val appName: String
    val tagline: String
    val tabToday: String
    val tabPlan: String
    val tabProgress: String
    val tabMe: String

    // --- shared verbs
    val next: String
    val back: String
    val skip: String
    val done: String
    val cancel: String
    val save: String
    val edit: String
    val close: String
    val start: String
    val pause: String
    val play: String
    val resume: String

    // --- health screening (original questions; general structure follows
    // established pre-participation screening practice, e.g. PAR-Q+)
    val screeningTitle: String
    val screeningIntro: String
    val screeningQHeart: String
    val screeningQChest: String
    val screeningQDizzy: String
    val screeningQJoints: String
    val screeningQMeds: String
    val screeningQOther: String
    val screeningYes: String
    val screeningNo: String
    val screeningUnsure: String
    val screeningReadyNote: String
    val screeningAdviceNote: String
    val screeningOutcomeReady: String
    val screeningOutcomeAdvice: String
    val screeningPromptTitle: String
    val screeningPromptBody: String
    val screeningPromptButton: String
    val screeningGentleNote: String

    // --- unfinished workout draft
    val resumeWorkoutTitle: String
    fun resumeWorkoutBody(focus: String, sets: Int): String
    val abandonWorkout: String
    val abandonConfirmTitle: String
    val abandonConfirmBody: String
    val conflictTitle: String
    fun conflictBody(focus: String): String
    val conflictResumeDraft: String
    val conflictAbandonStart: String

    // --- data safety
    val corruptTitle: String
    val corruptBody: String
    val corruptNewerBody: String
    val corruptRetry: String
    val corruptStartFresh: String
    val corruptCopy: String
    val saveFailedNote: String

    // --- units and formats
    fun n(value: Int): String
    fun n(value: Float, decimals: Int = 1): String
    fun sets(value: Int): String
    fun reps(low: Int, high: Int): String
    fun repsExact(value: Int): String
    fun seconds(value: Int): String
    fun minutes(value: Int): String
    fun kg(value: Float): String
    fun kgRange(low: Float, high: Float): String
    fun percent(low: Float, high: Float): String
    fun relativeDay(offset: Int): String
    fun date(iso: String): String
    fun weekdayShort(offsetFromSaturday: Int): String
    fun prescription(item: ProgramItem, isometric: Boolean): String
    fun restOf(seconds: Int): String
    val setsLabel: String
    val repsLabel: String
    val kgLabel: String
    val cmLabel: String
    val rirLabel: String
    fun rir(value: Int): String
    fun workoutCount(value: Int): String
    fun exerciseCount(value: Int): String
    fun sessionLine(count: Int, minutes: Int): String

    // --- onboarding
    val stepOfTemplate: (Int, Int) -> String
    val introTitle: String
    val introBody: String
    val introPointOne: String
    val introPointTwo: String
    val introPointThree: String
    val startSetup: String
    val languageTitle: String
    val languageBody: String
    val aboutYouTitle: String
    val aboutYouBody: String
    val nameLabel: String
    val nameHint: String
    val ageLabel: String
    val sexLabel: String
    fun sexName(value: Sex): String
    val heightLabel: String
    val weightLabel: String
    val bodyTitle: String
    val bodyBody: String
    fun bodyTypeName(value: BodyType): String
    fun bodyTypeNote(value: BodyType): String
    val bodyDisclaimer: String
    val trainingTitle: String
    val trainingBody: String
    fun experienceName(value: Experience): String
    fun experienceNote(value: Experience): String
    val experienceSuggestionTitle: String
    fun experienceSuggestionBody(suggested: String): String
    fun experienceSuggestionApply(suggested: String): String
    val goalTitle: String
    val goalBody: String
    fun goalName(value: Goal): String
    fun goalNote(value: Goal): String
    val timeTitle: String
    val timeBody: String
    val daysLabel: String
    val minutesLabel: String
    val scheduleTitle: String
    val scheduleBody: String
    val startTimeLabel: String
    val noRestDayNote: String
    val consecutiveNote: String
    fun daysPreset(days: Int): String
    fun clock(minutesFromMidnight: Int): String
    val equipmentLabel: String
    val equipmentBody: String
    fun equipmentName(value: EquipmentAccess): String
    fun equipmentNote(value: EquipmentAccess): String
    val limitsTitle: String
    val limitsBody: String
    fun limitationName(value: Limitation): String
    val noneLabel: String
    val reviewTitle: String
    val reviewBody: String
    val buildPlan: String
    val safetyTitle: String
    val safetyBody: String
    val safetyAccept: String

    // --- plan
    val planTitle: String
    fun splitName(value: Split): String
    fun focusName(value: Focus): String
    fun weekOf(week: Int, total: Int): String
    val deloadBadge: String
    val deloadBody: String
    val startWorkout: String
    val seeSession: String
    val volumeTitle: String
    val volumeBody: String
    val nutritionTitle: String
    val nutritionBody: String
    val bmrLabel: String
    val tdeeLabel: String
    val caloriesLabel: String
    val proteinLabel: String
    val fatLabel: String
    val carbsLabel: String
    val nutritionAdjust: String
    val directionDeficit: String
    val directionMaintenance: String
    val directionSurplus: String
    val nutritionDirectionBody: String
    val proteinRangeLabel: String
    fun gramsRange(low: Int, high: Int): String
    val cardioTitle: String
    fun cardioLine(sessions: Int, minutes: Int, weekly: Int): String
    val cardioBody: String
    val outlookTitle: String
    val outlookBody: String
    fun metricName(value: Metric): String
    val methodLink: String
    val regenerate: String
    val regenerateBody: String
    val sessionPreview: String
    val upcoming: String

    // --- today
    fun greeting(name: String): String
    val todayTitle: String
    val restDayTitle: String
    val restDayBody: String
    val nextSessionLabel: String
    val thisWeek: String
    val sessionsDone: String
    val totalSets: String
    val currentWeight: String
    val quickStart: String
    val todayCompleted: String
    val todayCompletedBody: String
    val startGuided: String
    val activeWeek: String
    val skipSession: String
    val skippedTodayTitle: String
    val skippedTodayBody: String
    val undoSkip: String
    val rolledForwardBody: String
    fun layoffBody(days: Int): String

    // --- session
    val warmup: String
    val cooldown: String
    val cardioBlock: String
    fun roleName(value: ItemRole): String
    fun exerciseAt(index: Int, total: Int): String
    val setOf: (Int, Int) -> String
    val tapToLog: String
    val logSet: String
    val setDone: String
    val restTitle: String
    fun restLeft(seconds: Int): String
    val skipRest: String
    val addTenSeconds: String
    val howHardTitle: String
    fun howHardOption(index: Int): String
    val weightHint: String
    val startingLoadHint: String
    val bodyweightHint: String
    val perHandHint: String
    val progressionHint: String
    val warmupHint: String
    val isometricHint: String
    val unilateralHint: String
    val finishWorkout: String
    val finishBody: String
    val summaryTitle: String
    val summaryDuration: String
    val summarySets: String
    val summaryVolume: String
    val noteLabel: String
    val noteHint: String
    val backToPlan: String
    val techniqueTitle: String
    val openIn3d: String
    val previousBest: String
    val calibrateTitle: String
    val calibrateBody: String
    val calibrateStart: String
    val calibrateLight: String
    val calibrateRight: String
    val calibrateHeavy: String
    val calibrateResult: String
    val calibrateHint: String
    val skipExercise: String
    val skipRemainingSets: String
    val undoLastSet: String
    val swapExercise: String
    val swapTitle: String
    val swapBody: String
    val swapEmpty: String
    val partialWorkoutBody: String

    // --- exercise
    val mistakeHint: String
    val goodForm: String
    val showMistake: String
    val mistakeLabel: String
    val musclesTitle: String
    val cuesTitle: String
    val tempoTitle: String
    val nextStepTitle: String
    val noNextStep: String
    val speedLabel: String
    val rotateHint: String
    val threeD: String
    fun bodyLabel(value: Sex): String
    fun patternName(value: Pattern): String
    val formCompare: String
    val muscleTapHint: String

    // --- progress
    val progressTitle: String
    val weightChartTitle: String
    val noWeightYet: String
    val logWeight: String
    val weightTodayLabel: String
    val historyTitle: String
    val noHistory: String
    val weeklyVolume: String
    val weeklyVolumeEmpty: String
    val totalVolumeLabel: String
    val actualVolumeTitle: String
    val actualVolumeBody: String
    val directSetsLabel: String
    val indirectSetsLabel: String
    val adherence: String
    val progressNote: String
    val streakLabel: String
    fun streakWeeks(value: Int): String
    val chartSetsLegend: String
    val changeSinceStart: String
    val trendWeightLabel: String
    val adaptiveNote: String
    val loadTitle: String
    val loadNote: String
    val loadAcuteLabel: String
    val loadChronicLabel: String
    val loadRatioLabel: String
    val loadLow: String
    val loadSweet: String
    val loadCaution: String
    val loadSpike: String
    val coachTitle: String
    fun coachDeloadBody(signals: String): String
    fun coachVolumeLowBody(muscle: String): String
    fun coachVolumeHighBody(muscle: String): String
    val coachSignalPerformance: String
    val coachSignalStruggling: String
    val coachSignalPartial: String
    val coachSignalSkips: String
    fun coachPlateauBody(exercise: String): String
    val coachInsightsTitle: String
    val coachInsightsBody: String
    val coachInsightsNote: String
    val themeTitle: String
    val themeDark: String
    val themeDarkNote: String
    val themePretty: String
    val themePrettyNote: String
    val creatorCredit: String
    val creditsTitle: String
    val creditsBody: String
    fun coachInsightRecoveryBody(checkIns: Int, poorSleepDays: Int, verySoreDays: Int, jointPainDays: Int): String
    fun coachInsightWeightBody(trendKgPerWeek: Float): String
    fun coachInsightProteinBody(hitDays: Int, daysLogged: Int): String
    fun coachInsightCardioBody(minutesLogged: Int, minutesTarget: Int): String
    fun coachInsightRhythmBody(completed: Int, planned: Int): String
    fun coachInsightRecordBody(exercise: String): String
    val exercisePrefsTitle: String
    val exercisePrefsBody: String
    val exerciseExcludeLabel: String
    val exerciseRestoreLabel: String
    val exerciseSubstituteLabel: String
    fun exerciseSubstituteCurrent(name: String): String
    val exerciseSubstituteClear: String
    val exercisePrefsNone: String
    val foodTitle: String
    val foodNameLabel: String
    val foodKcalLabel: String
    val foodProteinLabel: String
    val addFood: String
    val noFoodYet: String
    val e1rmTitle: String
    val e1rmEmpty: String
    val e1rmNote: String
    val removeLabel: String
    val foodTodayTitle: String
    val nutritionSummaryTitle: String
    fun nutritionSummaryBody(
        daysLogged: Int,
        averageCalories: Int,
        averageProteinG: Int,
        proteinHitDays: Int,
        calorieHitDays: Int,
        calorieTarget: Int,
        proteinTargetG: Int,
    ): String
    fun proteinPerMealBody(grams: Int): String
    fun nutritionAdjustedBody(shiftKcal: Int): String
    val readinessTitle: String
    val readinessBody: String
    val readinessSleepLabel: String
    val readinessSorenessLabel: String
    val readinessTimeLabel: String
    val readinessPainLabel: String
    val readinessPainYes: String
    val readinessPainNo: String
    fun durationHM(minutes: Int): String
    fun readinessEasedBody(rirBump: Int): String
    fun readinessShortBody(availableMinutes: Int, plannedMinutes: Int): String
    val readinessPainBody: String
    val healthSleepButton: String
    val healthSleepUnavailable: String
    val cardioTodayTitle: String
    fun cardioTodayBody(minutes: Int): String
    val cardioAddLabel: String
    val cardioWeekTitle: String
    fun cardioWeekBody(actualMinutes: Int, targetMinutes: Int): String
    val cardioImportButton: String
    fun cardioImportedBody(days: Int): String
    val historyEditTitle: String
    val historyDeleteWorkout: String
    val historyDeleteConfirm: String
    val setEditTitle: String
    val setRirLabel: String
    val deleteSetLabel: String
    val progressionTitle: String
    val progressionRepsBody: String
    fun prHeaviestBody(kg: Float, dateIso: String): String
    fun prE1rmBody(kg: Float, dateIso: String): String
    val prBadge: String
    val remindersTitle: String
    val remindersBody: String
    val remindersChannelName: String
    fun reminderTitle(focusName: String): String
    val reminderBody: String
    val remindersDeniedNote: String
    val tabLibrary: String
    val allLabel: String
    val libraryTitle: String
    val librarySearchHint: String
    val libraryFavorites: String
    val libraryMyEquipment: String
    val libraryNoResults: String
    fun libraryAllMuscles(): String
    fun kindName(value: app.yal.fit.data.Kind): String
    fun levelName(value: app.yal.fit.data.Level): String
    val similarTitle: String
    val exerciseFavoriteAdd: String
    val exerciseFavoriteRemove: String
    val foodAddLabel: String
    val foodNameHint: String
    val kcalLabel: String
    val proteinShort: String
    val add: String
    val remove: String
    val foodSearchLabel: String
    val foodSearchHint: String
    val foodSearchNote: String
    val foodSearchEmpty: String
    val foodSearchError: String
    val foodPer100g: String
    val searchButton: String
    val scanBarcodeButton: String
    val cameraDenied: String
    val scannerHint: String
    val barcodeNotFound: String

    // --- profile
    val profileTitle: String
    val editProfile: String
    val languageLabel: String
    val bodyModelLabel: String
    val bodyModelNote: String
    val methodTitle: String
    val licensesTitle: String
    val licensesBody: String
    val disclaimerTitle: String
    val disclaimerBody: String
    val resetData: String
    val resetBody: String
    val resetConfirm: String
    val versionLabel: String
    val profileSummary: String
    val saved: String
    val backupTitle: String
    val backupBody: String
    val exportButton: String
    val importButton: String
    val importHint: String
    val copiedLabel: String
    val restoredLabel: String
    val invalidBackup: String
    val restoreReplaceTitle: String
    val restoreReplaceBody: String
    val resyncTitle: String
    fun resyncBody(missed: Int): String
    val resyncButton: String
    val fewerDaysTitle: String
    fun fewerDaysBody(attended: Int, expected: Int): String
    fun fewerDaysButton(days: Int): String
    val comebackBody: String
    val exportFileButton: String
    val importFileButton: String
    val healthTitle: String
    val healthBody: String
    val healthUnavailable: String
    val healthConnect: String
    val healthConnected: String
    val healthDisconnect: String
    val healthDenied: String

    // --- method page
    val methodIntro: String
    val sourcesTitle: String
    fun sections(): List<ScienceSection>
    fun references(): List<Reference>

    // --- errors
    val loadError: String
    val playerError: String
    val retry: String
}

/** Persian. Written first; the English file is written to match. */
class FaStrings : Strings {
    override val lang = Lang.FA
    override val isRtl = true

    private val digits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    private fun localize(text: String): String {
        val builder = StringBuilder(text.length)
        for (c in text) builder.append(if (c in '0'..'9') digits[c - '0'] else c)
        return builder.toString()
    }

    override val appName = "یال"
    override val tagline = "برنامه‌ی تمرین، بر پایه‌ی شواهد"
    override val tabToday = "امروز"
    override val tabPlan = "برنامه"
    override val tabProgress = "روند"
    override val tabMe = "من"

    override val next = "بعدی"
    override val back = "قبلی"
    override val skip = "رد کردن"
    override val done = "تمام"
    override val cancel = "بی‌خیال"
    override val save = "ذخیره"
    override val edit = "ویرایش"
    override val close = "بستن"
    override val start = "شروع"
    override val pause = "توقف"
    override val play = "پخش"
    override val resume = "ادامه"

    override val screeningTitle = "سلامت و آمادگی"
    override val screeningIntro =
        "چند سؤال کوتاه دربارهٔ سلامتتان. پاسخ‌ها تشخیص پزشکی نیستند؛ فقط مشخص می‌کنند آیا بهتر است پیش از شروع تمرین جدی با پزشک یا فیزیوتراپ صحبت کنید. صادقانه پاسخ دهید."
    override val screeningQHeart = "آیا پزشک تاکنون گفته است که بیماری قلبی دارید؟"
    override val screeningQChest =
        "آیا هنگام فعالیت — یا حتی در حالت استراحت — درد، فشار یا ناراحتی در قفسهٔ سینه داشته‌اید؟"
    override val screeningQDizzy = "آیا سرگیجه، احساس غش یا اختلال تعادل داشته‌اید؟"
    override val screeningQJoints =
        "آیا مشکل استخوان، مفصل یا عضله‌ای دارید که فعالیت بدنی آن را بدتر کند؟"
    override val screeningQMeds =
        "آیا برای قلب، فشار خون یا بیماری دیگری که بر توانایی فعالیتتان اثر می‌گذارد دارو مصرف می‌کنید؟"
    override val screeningQOther =
        "آیا — به هر دلیل دیگری — فکر می‌کنید باید پیش از ورزش با یک متخصص مشورت کنید؟"
    override val screeningYes = "بله"
    override val screeningNo = "خیر"
    override val screeningUnsure = "مطمئن نیستم"
    override val screeningReadyNote =
        "بر اساس پاسخ‌هایتان مانعی برای شروع دیده نمی‌شود. کم‌کم و تدریجی شروع کنید؛ این پاسخ‌ها جای مشاورهٔ پزشکی را نمی‌گیرند. اگر هنگام تمرین دچار درد قفسهٔ سینه، سرگیجه یا تنگی نفس شدید، تمرین را متوقف کنید و به پزشک مراجعه کنید."
    override val screeningAdviceNote =
        "یک یا چند پاسخ شما نشان می‌دهد بهتر است پیش از تمرین سنگین با پزشک یا فیزیوتراپ مشورت کنید. برنامه بر این اساس در ملایم‌ترین سطح شروع می‌شود و تا وقتی این پاسخ‌ها برقرار است وزنه‌ها افزایش نمی‌یابند؛ اما شروع ملایم مجوز پزشکی نیست و جای مشاورهٔ متخصص را نمی‌گیرد. اگر پاسخ‌هایتان شامل درد قفسهٔ سینه، غش یا سرگیجهٔ شدید بوده است، سریعاً به پزشک مراجعه کنید و تا زمان بررسی، ورزش نکنید."
    override val screeningOutcomeReady = "بدون علامت هشدار در پاسخ‌ها"
    override val screeningOutcomeAdvice = "مشورت با متخصص پیش از تمرین شدید توصیه می‌شود"
    override val screeningPromptTitle = "پرسشنامهٔ کوتاه سلامت"
    override val screeningPromptBody =
        "برای اینکه برنامه متناسب با وضعیت سلامتیتان باشد، چند سؤال کوتاه را پاسخ دهید. کمتر از یک دقیقه طول می‌کشد."
    override val screeningPromptButton = "پاسخ‌دادن به پرسشنامه"
    override val screeningGentleNote =
        "بر اساس پاسخ‌های پرسشنامهٔ سلامت، برنامهٔ شما در ملایم‌ترین سطح شروع شده و افزایش وزنه متوقف است. این مجوز پزشکی نیست؛ پیش از تمرین سنگین با پزشک یا فیزیوتراپ مشورت کنید."

    override val resumeWorkoutTitle = "تمرین ناتمام"
    override fun resumeWorkoutBody(focus: String, sets: Int): String =
        "تمرین «$focus» ناتمام مانده است؛ ${n(sets)} ست ثبت شده و منتظر ادامهٔ شماست."
    override val abandonWorkout = "رها کردن تمرین"
    override val abandonConfirmTitle = "این تمرین ناتمام رها شود؟"
    override val abandonConfirmBody =
        "ست‌های ثبت‌شدهٔ این جلسه حذف می‌شوند و در تاریخچه ذخیره نخواهند شد. این کار قابل بازگشت نیست."
    override val conflictTitle = "تمرین ناتمامی در جریان است"
    override fun conflictBody(focus: String): String =
        "یک تمرین ناتمام («$focus») در جریان است. ابتدا آن را ادامه دهید، یا رهایش کنید و تمرین تازه را شروع کنید."
    override val conflictResumeDraft = "ادامهٔ تمرین ناتمام"
    override val conflictAbandonStart = "رها و شروع تمرین تازه"

    override val corruptTitle = "داده‌های ذخیره‌شده خوانا نیستند"
    override val corruptBody =
        "فایل ذخیرهٔ برنامه خراب شده است و نمی‌توان آن را خواند. برای از دست نرفتن اطلاعات، یک نسخهٔ پشتیبان از فایل اصلی نگه داشته شده است. می‌توانید آن را کپی کنید، دوباره تلاش کنید، یا با حذف دادهٔ خراب از نو شروع کنید."
    override val corruptNewerBody =
        "این داده‌ها با نسخهٔ جدیدتری از برنامه ذخیره شده‌اند و این نسخه نمی‌تواند آن‌ها را بخواند. برای از دست نرفتن اطلاعات، یک نسخهٔ پشتیبان نگه داشته شده است. برنامه را به‌روز کنید، یا با حذف داده‌ها از نو شروع کنید."
    override val corruptRetry = "تلاش دوباره"
    override val corruptStartFresh = "شروع از نو"
    override val corruptCopy = "کپی فایل خراب"
    override val saveFailedNote =
        "ذخیرهٔ تغییرات ناموفق بود. لطفاً برنامه را باز نگه دارید و یک نسخهٔ پشتیبان بگیرید."

    override fun n(value: Int) = localize(value.toString())
    override fun n(value: Float, decimals: Int): String {
        val rounded = if (decimals == 0) value.roundToInt().toString() else {
            val factor = if (decimals == 1) 10 else 100
            val scaled = (value * factor).roundToInt()
            val whole = scaled / factor
            val rest = abs(scaled % factor)
            "$whole" + "٫" + rest.toString().padStart(decimals, '0')
        }
        return localize(rounded)
    }
    override fun sets(value: Int) = "${n(value)} ست"
    override fun reps(low: Int, high: Int) = "${n(low)} تا ${n(high)} تکرار"
    override fun repsExact(value: Int) = "${n(value)} تکرار"
    override fun seconds(value: Int) = "${n(value)} ثانیه"
    override fun minutes(value: Int) = "${n(value)} دقیقه"
    override fun kg(value: Float) = "${n(value, if (value % 1f == 0f) 0 else 1)} کیلو"
    override fun kgRange(low: Float, high: Float) = "${kg(low)} تا ${kg(high)}"
    override fun percent(low: Float, high: Float) = "${n(low, 0)}٪ تا ${n(high, 0)}٪"
    override fun relativeDay(offset: Int) = when (offset) {
        0 -> "امروز"
        1 -> "فردا"
        2 -> "پس‌فردا"
        else -> "${n(offset)} روز بعد"
    }
    override fun date(iso: String): String = Jalali.fa(iso, this)
    override fun weekdayShort(offsetFromSaturday: Int): String =
        listOf("شنبه", "یک‌شنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه")
            .getOrElse(offsetFromSaturday) { "" }
    override fun prescription(item: ProgramItem, isometric: Boolean): String = when {
        item.role == ItemRole.CARDIO -> minutes(item.minutes)
        isometric -> "${sets(item.sets)} × ${seconds(item.repLow)} تا ${seconds(item.repHigh)}"
        else -> "${sets(item.sets)} × ${reps(item.repLow, item.repHigh)}"
    }
    override fun restOf(seconds: Int) = "استراحت ${this.seconds(seconds)}"
    override val setsLabel = "ست"
    override val repsLabel = "تکرار"
    override val kgLabel = "کیلو"
    override val cmLabel = "سانتی‌متر"
    override val rirLabel = "تکرار در ذخیره"
    override fun rir(value: Int) = "تا ${n(value)} تکرار پیش از ناتوانی"
    override fun workoutCount(value: Int) = "${n(value)} تمرین"
    override fun exerciseCount(value: Int) = "${n(value)} حرکت"
    override fun sessionLine(count: Int, minutes: Int) = "${n(count)} حرکت · ${n(minutes)} دقیقه"

    override val stepOfTemplate: (Int, Int) -> String = { step, total -> "قدم ${n(step)} از ${n(total)}" }
    override val introTitle = "برنامه‌ای که به تو می‌خورد"
    override val introBody = "چند سؤال کوتاه، بعد یک برنامه‌ی باز که با روزها و ساعت‌های واقعی تو ساخته می‌شود و هفته‌به‌هفته ادامه دارد. هر عددی که می‌بینی یک دلیل دارد و می‌توانی همان‌جا بخوانی‌اش."
    override val introPointOne = "حرکت‌ها سه‌بعدی‌اند: می‌توانی بچرخانی، کند کنی و اشتباه‌های رایج را ببینی."
    override val introPointTwo = "هیچ وعده‌ی عجیبی نمی‌دهیم؛ بازه‌ی واقعی پیشرفت را نشان می‌دهیم."
    override val introPointThree = "همه‌چیز روی گوشی می‌ماند. برنامه و سابقه‌ات جایی فرستاده نمی‌شود."
    override val startSetup = "شروع کنیم"
    override val languageTitle = "زبان"
    override val languageBody = "فارسی یا انگلیسی؛ هر وقت خواستی از تنظیمات عوضش کن."
    override val aboutYouTitle = "درباره‌ی تو"
    override val aboutYouBody = "این‌ها فقط برای تنظیم برنامه استفاده می‌شوند."
    override val nameLabel = "اسم"
    override val nameHint = "اختیاری"
    override val ageLabel = "سن"
    override val sexLabel = "جنسیت"
    override fun sexName(value: Sex) = if (value == Sex.MALE) "مرد" else "زن"
    override val heightLabel = "قد"
    override val weightLabel = "وزن"
    override val bodyTitle = "بدن فعلی"
    override val bodyBody = "بدنت تا حالا چطور به غذا و تمرین جواب داده؟"
    override fun bodyTypeName(value: BodyType) = when (value) {
        BodyType.LEAN -> "لاغر می‌مانم"
        BodyType.ATHLETIC -> "متعادل"
        BodyType.SOFTER -> "زود چربی جمع می‌کنم"
        BodyType.UNSURE -> "نمی‌دانم"
    }
    override fun bodyTypeNote(value: BodyType) = when (value) {
        BodyType.LEAN -> "اضافه‌وزن کم می‌آید و عضله سخت. کالری کمی بالاتر و حجم کمتر ولی متمرکزتر می‌بینی."
        BodyType.ATHLETIC -> "با تمرین خوب جواب می‌دهی و اضافه‌وزن هم آرام جمع می‌شود."
        BodyType.SOFTER -> "چربی راحت می‌آید. کسری کالری محافظه‌کارانه‌تر است و کاردیو بیشتر می‌شود."
        BodyType.UNSURE -> "از حالت میانه شروع می‌کنیم و بعد از چهار هفته با روند وزن تنظیمش می‌کنیم."
    }
    override val bodyDisclaimer = "این دسته‌بندی تقدیر نیست؛ فقط کالری و حجم را کمی جابه‌جا می‌کند."
    override val trainingTitle = "سابقه‌ی تمرین"
    override val trainingBody = "چند وقت است منظم با وزنه تمرین می‌کنی؟"
    override fun experienceName(value: Experience) = when (value) {
        Experience.BEGINNER -> "تازه شروع کرده‌ام"
        Experience.INTERMEDIATE -> "یک تا سه سال"
        Experience.ADVANCED -> "بیش از سه سال"
    }
    override fun experienceNote(value: Experience) = when (value) {
        Experience.BEGINNER -> "کمتر از شش ماه تمرین منظم، یا برگشتن بعد از وقفه"
        Experience.INTERMEDIATE -> "فرم حرکات اصلی را می‌شناسم و هفته‌ای چند بار تمرین کرده‌ام"
        Experience.ADVANCED -> "سال‌های اول پیشرفت را پشت سر گذاشته‌ام و برنامه‌ی منظم داشته‌ام"
    }
    override val experienceSuggestionTitle = "سطح تجربه‌ی شما عوض شده است؟"
    override fun experienceSuggestionBody(suggested: String) =
        "بر اساس تمرین‌های ثبت‌شده‌ی شما، به نظر می‌رسد حالا در سطح «$suggested» هستید. این سطح حجم و ریتم دوره‌ها را کمی بالاتر می‌برد. فقط اگر با شیوه‌ی واقعی تمرین‌تان می‌خواند اعمال کنید؛ برنامه با همان تاریخ شروع و سابقه‌ی شما دوباره ساخته می‌شود."
    override fun experienceSuggestionApply(suggested: String) = "تغییر به: $suggested"
    override val goalTitle = "هدف"
    override val goalBody = "هدف اصلی این دوره چیست؟"
    override fun goalName(value: Goal) = when (value) {
        Goal.FAT_LOSS -> "کاهش چربی"
        Goal.MUSCLE -> "افزایش عضله"
        Goal.STRENGTH -> "قدرت"
        Goal.HEALTH -> "سلامتی و تناسب"
        Goal.ENDURANCE -> "استقامت"
    }
    override fun goalNote(value: Goal) = when (value) {
        Goal.FAT_LOSS -> "کسری کالری ملایم، وزنه برای نگه داشتن عضله و کاردیوی منظم"
        Goal.MUSCLE -> "اضافه‌ی کالری کم و حجم کافی برای رشد"
        Goal.STRENGTH -> "حرکات اصلی سنگین‌تر، تکرار کم و استراحت زیاد"
        Goal.HEALTH -> "تمرین متعادل، فشار خون و قامت بهتر، انرژی بیشتر"
        Goal.ENDURANCE -> "کاردیوی برنامه‌دار و قدرتی که دویدن را نگه دارد"
    }
    override val timeTitle = "وقت و امکانات"
    override val timeBody = "برنامه به وقت واقعی تو ساخته می‌شود، نه به وقت آرمانی."
    override val daysLabel = "چند روز در هفته؟"
    override val minutesLabel = "هر جلسه چقدر وقت داری؟"
    override val scheduleTitle = "روز و ساعت تمرین"
    override val scheduleBody = "روزهایی را انتخاب کن که واقعاً می‌توانی تمرین کنی، و برای هر کدام ساعت شروع را بگذار. ساعت ثابت، ساختن عادت را آسان‌تر می‌کند."
    override val startTimeLabel = "ساعت شروع"
    override val noRestDayNote = "هر هفت روز انتخاب شده است؛ یعنی هیچ روز استراحت کاملی نداری. برنامه طوری چیده می‌شود که هر روز تمرکز تازه‌ای باشد، ولی ریکاوری کمتر می‌شود."
    override val consecutiveNote = "دو روز پیاپی با بدن کامل، ریکاوری را سخت می‌کند. اگر می‌توانی، بین جلسه‌ها دست‌کم یک روز فاصله بگذار."
    override fun daysPreset(days: Int) = "${n(days)} روز در هفته"
    override fun clock(minutesFromMidnight: Int): String {
        val safe = minutesFromMidnight.coerceIn(0, 24 * 60 - 1)
        val minute = (safe % 60).toString().padStart(2, '0')
        return localize("${safe / 60}:$minute")
    }
    override val equipmentLabel = "کجا تمرین می‌کنی؟"
    override val equipmentBody = "حرکت‌هایی که وسیله‌شان را نداری اصلاً وارد برنامه نمی‌شوند."
    override fun equipmentName(value: EquipmentAccess) = when (value) {
        EquipmentAccess.BODYWEIGHT -> "فقط وزن بدن"
        EquipmentAccess.HOME -> "خانه، با کش و دمبل"
        EquipmentAccess.GYM -> "باشگاه"
    }
    override fun equipmentNote(value: EquipmentAccess) = when (value) {
        EquipmentAccess.BODYWEIGHT -> "بدون هیچ وسیله‌ای؛ از میز و صندلی و دیوار استفاده می‌کنیم"
        EquipmentAccess.HOME -> "کش، دمبل و بارفیکس؛ بدون نیمکت و دستگاه"
        EquipmentAccess.GYM -> "هالتر، دستگاه، کابل و کاردیو"
    }
    override val limitsTitle = "محدودیت‌ها"
    override val limitsBody = "اگر جایی درد داری بگو تا حرکات فشارآور حذف شوند."
    override fun limitationName(value: Limitation) = when (value) {
        Limitation.KNEE -> "زانو"
        Limitation.LOW_BACK -> "کمر"
        Limitation.SHOULDER -> "شانه"
        Limitation.WRIST -> "مچ دست"
        Limitation.ANKLE -> "مچ پا"
        Limitation.HIP -> "لگن"
    }
    override val noneLabel = "هیچ‌کدام"
    override val reviewTitle = "مرور"
    override val reviewBody = "اگر چیزی را عوض کنی، برنامه هم عوض می‌شود."
    override val buildPlan = "ساختن برنامه"
    override val safetyTitle = "قبل از شروع"
    override val safetyBody = "این برنامه جای پزشک را نمی‌گیرد. اگر بیماری قلبی، فشار خون کنترل‌نشده، بارداری یا درد مفصلی تازه داری، اول با پزشک حرف بزن. اگر در حرکتی درد تیز حس کردی، همان‌جا بایست و آن حرکت را عوض کن."
    override val safetyAccept = "می‌فهمم"

    override val planTitle = "برنامه‌ی من"
    override fun splitName(value: Split) = when (value) {
        Split.FULL_BODY_1 -> "بدن کامل، یک روز"
        Split.FULL_BODY_2 -> "بدن کامل، دو روز"
        Split.FULL_BODY_3 -> "بدن کامل، سه روز"
        Split.UPPER_LOWER -> "بالاتنه و پایین‌تنه"
        Split.UPPER_LOWER_PPL -> "بالا/پایین و فشاری/کششی/پا"
        Split.PPL_X2 -> "فشاری، کششی، پا — دو بار در هفته"
        Split.PPL_X2_FULL -> "فشاری، کششی، پا ×۲ به‌علاوه‌ی بدن کامل"
        Split.FULL_BODY_UPPER_LOWER -> "بدن کامل و بالاتنه/پایین‌تنه"
    }
    override fun focusName(value: Focus) = when (value) {
        Focus.FULL_BODY -> "بدن کامل"
        Focus.UPPER -> "بالاتنه"
        Focus.LOWER -> "پایین‌تنه"
        Focus.PUSH -> "فشاری"
        Focus.PULL -> "کششی"
        Focus.LEGS -> "پا"
    }
    override fun weekOf(week: Int, total: Int) =
        if (total > 0 && week <= total) "هفته‌ی ${n(week)} از ${n(total)}" else "هفته‌ی ${n(week)}"
    override val deloadBadge = "هفته‌ی سبک"
    override val deloadBody = "این هفته نصف ست‌ها را بزن و وزنه‌ها را حدود ۸۰٪ هفته‌های عادی نگه دار. ریکاوری بخشی از برنامه است."
    override val startWorkout = "شروع تمرین"
    override val seeSession = "دیدن جلسه"
    override val volumeTitle = "حجم هفتگی"
    override val volumeBody = "ست‌های مؤثر هر گروه عضلانی در هفته. ستون روشن محدوده‌ای است که شواهد در آن بیشترین سود را نشان می‌دهد."
    override val nutritionTitle = "خوراک"
    override val nutritionBody = "تخمین است، نه اندازه‌گیری. دو هفته وزن را با همان کالری بسنج و بعد بر اساس روند تنظیم کن."
    override val bmrLabel = "سوخت‌وساز پایه"
    override val tdeeLabel = "کالری نگه‌دارنده"
    override val caloriesLabel = "کالری روزانه"
    override val proteinLabel = "پروتئین"
    override val fatLabel = "چربی"
    override val carbsLabel = "کربوهیدرات"
    override val nutritionAdjust = "اگر بعد از دو هفته وزن تغییری نکرد، ۱۵۰ کالری کم کن (برای کاهش چربی) یا ۱۵۰ کالری اضافه کن (برای افزایش عضله)."
    override val directionDeficit = "کمی کمتر از نیاز روزانه"
    override val directionMaintenance = "حدود نیاز روزانه"
    override val directionSurplus = "کمی بیشتر از نیاز روزانه"
    override val nutritionDirectionBody = "به‌جای عدد کالری، جهت را می‌گوییم: کسری کوچک، نگه‌داشتن وزن، یا مازاد کوچک. عدد دقیق به تخمین سوخت‌وساز وابسته است و دو هفته وزن گرفتن آن را بهتر از هر فرمولی نشان می‌دهد."
    override val proteinRangeLabel = "پروتئین روزانه"
    override fun gramsRange(low: Int, high: Int) = "${n(low)} تا ${n(high)} گرم"
    override val cardioTitle = "کاردیو"
    override fun cardioLine(sessions: Int, minutes: Int, weekly: Int) =
        "${n(sessions)} جلسه × ${n(minutes)} دقیقه = ${n(weekly)} دقیقه در هفته"
    override val cardioBody = "شدت را طوری نگه دار که بتوانی حرف بزنی ولی نه آواز بخوانی. پیاده‌روی تند هم حساب است."
    override val outlookTitle = "در دوازده هفته‌ی اول چه انتظاری واقعی است"
    override val outlookBody = "بازه‌ها از داده‌های جمعیتی می‌آید. پایین بازه با زندگی شلوغ هم ممکن است؛ بالای بازه به خواب، پروتئین و پیوستگی نیاز دارد."
    override fun metricName(value: Metric) = when (value) {
        Metric.WEIGHT_DOWN -> "کاهش وزن"
        Metric.WEIGHT_UP -> "افزایش وزن"
        Metric.MUSCLE_UP -> "عضله‌ی خالص"
        Metric.STRENGTH_UP -> "قدرت در حرکات اصلی"
        Metric.HEALTH_UP -> "آمادگی قلبی و سلامت"
        Metric.ENDURANCE_UP -> "سرعت در مسافت ثابت"
    }
    override val methodLink = "روش کار و منابع"
    override val regenerate = "ساختن دوباره‌ی برنامه"
    override val regenerateBody = "با مشخصات فعلی برنامه‌ی تازه ساخته می‌شود. سابقه‌ی تمرین و وزن‌ها می‌مانند."
    override val sessionPreview = "حرکت‌های این جلسه"
    override val upcoming = "جلسه‌ی بعدی"

    override fun greeting(name: String) = if (name.isBlank()) "سلام" else "سلام $name"
    override val todayTitle = "امروز"
    override val restDayTitle = "امروز استراحت"
    override val restDayBody = "بدن در استراحت قوی‌تر می‌شود. پیاده‌روی سبک و کشش، فردا را بهتر می‌کند."
    override val nextSessionLabel = "جلسه‌ی بعد"
    override val thisWeek = "این هفته"
    override val sessionsDone = "تمرین انجام‌شده"
    override val totalSets = "مجموع ست"
    override val currentWeight = "وزن فعلی"
    override val quickStart = "شروع سریع"
    override val todayCompleted = "تمرین امروز ثبت شد"
    override val todayCompletedBody = "کار خوبی کردی. غذا و خواب هم بخشی از برنامه‌اند."
    override val startGuided = "شروع جلسه"
    override val activeWeek = "هفته‌ی جاری"
    override val skipSession = "این جلسه را رد کن"
    override val skippedTodayTitle = "جلسه‌ی امروز رد شد"
    override val skippedTodayBody = "اشکالی ندارد؛ جلسه‌ی بعدی جلو آمد و این تمرکز در چرخه‌ی بعد برمی‌گردد. لازم نیست چیزی را جبران کنی."
    override val undoSkip = "برگرداندن"
    override val rolledForwardBody = "این جلسه، جلسه‌ی بعدی چرخه‌ی توست و چون جلسه‌ی قبلی انجام نشد یا رد شد، جلو آمده است. همان را بزن؛ لازم نیست دو جلسه را پشت سر هم انجام دهی."
    override fun layoffBody(days: Int): String =
        "${n(days)} روز از آخرین تمرینت گذشته است. وزنه‌ی امروز کمی سبک‌تر پیشنهاد می‌شود تا ریتم برگردد؛ از جلسه‌ی بعد، ست‌هایی که ثبت می‌کنی سرعت برگشت را تعیین می‌کنند."

    override val warmup = "گرم کردن"
    override val cooldown = "سرد کردن"
    override val cardioBlock = "کاردیو"
    override val tabLibrary = "حرکت‌ها"
    override val allLabel = "همه"
    override val libraryTitle = "کتابخانه‌ی حرکت‌ها"
    override val librarySearchHint = "جست‌وجو با نام…"
    override val libraryFavorites = "علاقه‌مندی‌ها"
    override val libraryMyEquipment = "وسایل من"
    override val libraryNoResults = "چیزی پیدا نشد. فیلترها را پاک کن."
    override fun libraryAllMuscles() = "همه‌ی عضله‌ها"
    override fun kindName(value: app.yal.fit.data.Kind) = when (value) {
        app.yal.fit.data.Kind.STRENGTH -> "قدرتی"
        app.yal.fit.data.Kind.MOBILITY -> "تحرکی"
        app.yal.fit.data.Kind.CONDITIONING -> "آمادگی"
        app.yal.fit.data.Kind.CARDIO -> "هوازی"
    }
    override fun levelName(value: app.yal.fit.data.Level) = when (value) {
        app.yal.fit.data.Level.BEGINNER -> "مبتدی"
        app.yal.fit.data.Level.INTERMEDIATE -> "متوسط"
        app.yal.fit.data.Level.ADVANCED -> "پیشرفته"
    }
    override val similarTitle = "حرکت‌های مشابه"
    override val exerciseFavoriteAdd = "به علاقه‌مندی‌ها اضافه شد"
    override val exerciseFavoriteRemove = "از علاقه‌مندی‌ها حذف شد"
    override fun roleName(value: ItemRole) = when (value) {
        ItemRole.WARMUP -> "گرم کردن"
        ItemRole.MAIN -> "حرکت اصلی"
        ItemRole.SECONDARY -> "حرکت دوم"
        ItemRole.ACCESSORY -> "تکمیلی"
        ItemRole.CORE -> "شکم"
        ItemRole.CARDIO -> "کاردیو"
        ItemRole.COOLDOWN -> "سرد کردن"
    }
    override fun exerciseAt(index: Int, total: Int) = "حرکت ${n(index)} از ${n(total)}"
    override val setOf: (Int, Int) -> String = { current, total -> "ست ${n(current)} از ${n(total)}" }
    override val tapToLog = "برای ثبت، تکرارها و وزنه را بزن"
    override val logSet = "ثبت ست"
    override val setDone = "ثبت شد"
    override val restTitle = "استراحت"
    override fun restLeft(seconds: Int) = this.seconds(seconds)
    override val skipRest = "رد کردن استراحت"
    override val addTenSeconds = "‎+۱۰ ثانیه"
    override val howHardTitle = "این ست چطور بود؟"
    override fun howHardOption(index: Int) = when (index) {
        0 -> "راحت — می‌توانستم ۴ تکرار دیگر بزنم"
        1 -> "متوسط — ۲ تا ۳ تکرار دیگر"
        2 -> "سخت — صفر تا یک تکرار دیگر"
        else -> ""
    }
    override val weightHint = "وزنه"
    override val startingLoadHint = "برای اولین بار از این عدد شروع کن و بعد با حس ست تنظیمش کن"
    override val bodyweightHint = "بدون وزنه؛ کیفیت تکرارها مهم‌تر از تعداد است"
    override val perHandHint = "برای هر دست"
    override val progressionHint = "وقتی همه‌ی ست‌ها به بالای بازه رسیدند، هفته‌ی بعد وزنه را کم‌کم بالا ببر."
    override val warmupHint = "آرام و کامل، نفس را نگه ندار"
    override val isometricHint = "نگه‌داشتن؛ اگر فرم خراب شد، تمامش کن"
    override val unilateralHint = "تعداد برای هر طرف است"
    override val finishWorkout = "پایان تمرین"
    override val finishBody = "بعد از این، جلسه در سابقه ثبت می‌شود."
    override val summaryTitle = "جمع امروز"
    override val summaryDuration = "مدت"
    override val summarySets = "ست‌های ثبت‌شده"
    override val summaryVolume = "وزنه‌ی جابه‌جاشده"
    override val noteLabel = "یادداشت"
    override val noteHint = "مثلاً: زانوی راست کمی اذیت کرد"
    override val backToPlan = "برگشت به برنامه"
    override val techniqueTitle = "اجرای درست"
    override val openIn3d = "دیدن سه‌بعدی"
    override val previousBest = "بهترین ست قبلی"
    override val calibrateTitle = "وزنیابی"
    override val calibrateBody = "دو یا سه ست سبک تا متوسط، بدون خستگی. بعد از هر ست بگو چطور بود تا وزن کاری پیدا شود."
    override val calibrateStart = "وزنیابی"
    override val calibrateLight = "سبک بود"
    override val calibrateRight = "درست بود"
    override val calibrateHeavy = "سنگین بود"
    override val calibrateResult = "وزن کاری"
    override val calibrateHint = "این عدد نقطه شروع است. از جلسه بعد، برنامه با کاری که خودت ثبت می‌کنی جلو می‌رود."
    override val skipExercise = "رد کردن این حرکت"
    override val skipRemainingSets = "باقی ست‌ها را رد کن"
    override val undoLastSet = "آخرین ست را برگردان"
    override val swapExercise = "حرکت جایگزین"
    override val swapTitle = "جایگزین کردن حرکت"
    override val swapBody = "حرکتی با همان الگو و عضله‌های اصلی، با وسایلی که داری. برای امروز است؛ برنامه‌ی ثابت دست نمی‌خورد و وزنه از سابقه‌ی همان حرکت می‌آید."
    override val swapEmpty = "جایگزین مناسبی برای این حرکت در کتابخانه‌ات پیدا نشد."
    override val partialWorkoutBody = "این جلسه کامل نشد. ست‌هایی که زدی ذخیره می‌شوند؛ حرکت‌های ردشده در چرخه‌ی بعد برمی‌گردند و وزنه بر اساس ست‌های کامل جلو می‌رود، نه حدس."

    override val mistakeHint = "روی هر اشتباه بزن؛ دوربین همان ناحیه را نشان می‌دهد."
    override val goodForm = "فرم درست"
    override val showMistake = "نمایش اشتباه"
    override val mistakeLabel = "اشتباه رایج"
    override val musclesTitle = "عضله‌های درگیر"
    override val cuesTitle = "نکته‌های اجرا"
    override val tempoTitle = "تمپو"
    override val nextStepTitle = "قدم بعدی"
    override val noNextStep = "این حرکت خودش یک مقصد است؛ سنگین‌ترش کن."
    override val speedLabel = "سرعت"
    override val rotateHint = "بکش تا بچرخد، دو انگشت برای زوم، روی عضله بزن تا فقط همان را ببینی."
    override val threeD = "سه‌بعدی"
    override fun bodyLabel(value: Sex) = if (value == Sex.MALE) "بدن مرد" else "بدن زن"
    override fun patternName(value: Pattern) = when (value) {
        Pattern.SQUAT -> "اسکوات"
        Pattern.HINGE -> "لگن و پشت پا"
        Pattern.LUNGE -> "لانژ"
        Pattern.CALVES -> "ساق"
        Pattern.HAM_CURL -> "پشت پا"
        Pattern.QUAD_ISO -> "جلو پا"
        Pattern.HIP_ABDUCT -> "بیرون ران"
        Pattern.H_PUSH -> "پرس افقی"
        Pattern.V_PUSH -> "پرس بالای سر"
        Pattern.H_PULL -> "کشش افقی"
        Pattern.V_PULL -> "کشش عمودی"
        Pattern.LAT_RAISE -> "نشر جانب"
        Pattern.REAR_DELT -> "پشت سرشانه"
        Pattern.SHRUG -> "شراگ"
        Pattern.BICEPS -> "جلو بازو"
        Pattern.TRICEPS -> "پشت بازو"
        Pattern.CORE_ANTI_EXT -> "شکم، ضد قوس"
        Pattern.CORE_LATERAL -> "پهلوی شکم"
        Pattern.CORE_FLEX -> "شکم"
        Pattern.CORE_ANTI_ROT -> "ضد چرخش"
        Pattern.CONDITIONING -> "تمرین ترکیبی"
        Pattern.CARDIO -> "کاردیو"
        Pattern.MOBILITY -> "تحرک"
    }
    override val formCompare = "اشتباه / درست"
    override val muscleTapHint = "برای دیدن یک عضله، روی بدن بزن"

    override val progressTitle = "روند"
    override val weightChartTitle = "وزن"
    override val noWeightYet = "وزن اول را ثبت کن تا نمودار ساخته شود."
    override val logWeight = "ثبت وزن"
    override val weightTodayLabel = "وزن امروز"
    override val historyTitle = "سابقه‌ی تمرین‌ها"
    override val noHistory = "هنوز تمرینی ثبت نشده. اولین جلسه که تمام شود، همین‌جا می‌آید."
    override val weeklyVolume = "ست‌ها در هفته"
    override val weeklyVolumeEmpty = "بعد از چند جلسه، این نمودار پر می‌شود."
    override val totalVolumeLabel = "حجم کل"
    override val actualVolumeTitle = "حجم واقعی هر عضله"
    override val actualVolumeBody = "میانگین هفتگی ست‌ها در ۴ هفته‌ی گذشته، از روی تمرین‌های ثبت‌شده. ست مستقیم بخش اصلی ستون است و ست غیرمستقیم حداکثر نیم‌ست حساب می‌شود؛ نوار روشن محدوده‌ی مفید بر اساس سطح تجربه‌ی شماست."
    override val directSetsLabel = "ست مستقیم"
    override val indirectSetsLabel = "ست غیرمستقیم"
    override val adherence = "پیوستگی"
    override val progressNote = "روند مهم‌تر از عدد یک روز است. هفته‌ای یک بار، صبح، با همان ترازو وزن کن."
    override val streakLabel = "هفته‌های پیوسته"
    override fun streakWeeks(value: Int) = "${n(value)} هفته"
    override val chartSetsLegend = "ست"
    override val changeSinceStart = "تغییر از شروع"
    override val trendWeightLabel = "وزن روند (میانگین)"
    override val adaptiveNote = "روند وزن، نوسان روزانه را صاف می‌کند. اگر دو هفته در جهت هدف پیش نرفتی، کالری کمی تنظیم می‌شود."
    override val loadTitle = "بار تمرین"
    override val loadNote = "ست‌های هفت روز اخیر در برابر میانگین چهار هفته‌ی قبل. جهش ناگهانی به بافت‌ها فرصت سازگاری نمی‌دهد. این یک روند کلی جمعیتی است، نه پیش‌بینی آسیب."
    override val loadAcuteLabel = "هفته‌ی اخیر (ست)"
    override val loadChronicLabel = "میانگین ۴ هفته (ست)"
    override val loadRatioLabel = "نسبت بار"
    override val loadLow = "پایین‌تر از بار معمول؛ اگر هدفت پیشرفت است، چند ست اضافه کن."
    override val loadSweet = "در محدوده‌ی مطلوب؛ بار با ثبات در حال پیشرفت است."
    override val loadCaution = "بالاتر از محدوده‌ی ایده‌آل؛ کمی آرام‌تر پیش برو."
    override val loadSpike = "جهش بار نسبت به هفته‌های قبل؛ این هفته را سبک‌تر نگه دار."
    override val coachTitle = "یادداشت مربی"
    override fun coachDeloadBody(signals: String) =
        if (signals.isBlank()) {
            "این هفته، هفته‌ی سبک است: نصف ست‌ها، همان حرکت‌ها. ریکاوری بخشی از برنامه است."
        } else {
            "نشانه‌های خستگی: $signals. این هفته سبک‌تر بزن: نصف ست‌ها، همان حرکت‌ها."
        }
    override fun coachVolumeLowBody(muscle: String) =
        "«$muscle» در چهار هفته‌ی گذشته زیر حداقل حجم مفید بوده است؛ اگر جا دارد یک یا دو ست اضافه کن."
    override fun coachVolumeHighBody(muscle: String) =
        "«$muscle» از بیشترین حجم مفید گذشته است؛ ست‌های اضافه سود کمی دارند، نگهش دار یا کمی کمش کن."
    override val coachSignalPerformance = "افت عملکرد"
    override val coachSignalStruggling = "ست‌های برده‌شده تا ناتوانی"
    override val coachSignalPartial = "نیمه‌تمام ماندن جلسه‌ها"
    override val coachSignalSkips = "غیبت‌های مکرر"
    override fun coachPlateauBody(exercise: String) =
        "«$exercise» سه جلسه روی یک وزنه مانده و تعداد تکرارها بهتر نشده است؛ پیشنهاد جلسه‌ی بعد یک پله سبک‌تر است تا شتاب برگردد."
    override val coachInsightsTitle = "بینش مربی هوشمند"
    override val coachInsightsBody = "الگوهای میان حوزه‌ها—ریکاوری، وزن، تغذیه، کاردیو و ریتم تمرین—را روی همین گوشی کنار هم می‌گذارد و توضیح می‌دهد. برنامه، وزنه‌ها و هدف کالری را تغییر نمی‌دهد و چیزی از گوشی بیرون نمی‌رود."
    override val coachInsightsNote = "فقط توضیح الگوهای ثبت‌شده‌ی خودت است؛ برنامه و وزنه‌ها دست نخورده‌اند."
    override val themeTitle = "ظاهر برنامه"
    override val themeDark = "نیمه‌شب"
    override val themeDarkNote = "همان آسمان تیره‌ی همیشگی."
    override val themePretty = "پریتی"
    override val themePrettyNote = "روشن و تمیز؛ سفید، آبی یخی، سرمه‌ای و شرابی، با فضای بیشتر."
    override val creatorCredit = "ساختهٔ علی جعفری"
    override val creditsTitle = "سازنده"
    override val creditsBody = "یال را علی جعفری طراحی و ساخته است؛ از علم تمرین و موتور مربی‌گری تا رابط کاربری."
    override fun coachInsightRecoveryBody(checkIns: Int, poorSleepDays: Int, verySoreDays: Int, jointPainDays: Int): String {
        val pain = if (jointPainDays > 0) " و در ${n(jointPainDays)} روز درد مفصل هم بوده است" else ""
        return "در ${n(checkIns)} چک‌این اخیر، ${n(poorSleepDays)} شب خواب کمتر از شش ساعت و ${n(verySoreDays)} روز بی‌حالی شدید ثبت شده است$pain. یک یا دو جلسه‌ی سبک‌تر یا خواب بهتر می‌تواند ریتم را برگرداند؛ برنامه خودش را تغییر نمی‌دهد."
    }
    override fun coachInsightWeightBody(trendKgPerWeek: Float) =
        "روند وزن تو حدود ${kg(trendKgPerWeek)} در هفته حرکت می‌کند و با هدفت هم‌جهت نیست. هدف کالری همین روند را در نظر می‌گیرد؛ ثبت یکدست غذا و خواب کافی کمک می‌کند، نه تغییر ناگهانی."
    override fun coachInsightProteinBody(hitDays: Int, daysLogged: Int) =
        "پروتئین فقط در ${n(hitDays)} از ${n(daysLogged)} روز ثبت‌شده به هدف رسیده است؛ یک منبع پروتئین ثابت در هر وعده این فاصله را کوچک می‌کند."
    override fun coachInsightCardioBody(minutesLogged: Int, minutesTarget: Int) =
        "کاردیوی ثبت‌شده در چهار هفته‌ی اخیر ${n(minutesLogged)} دقیقه بوده و برنامه حدود ${n(minutesTarget)} دقیقه می‌خواهد. پیاده‌روی هم حساب می‌شود؛ لازم نیست جلسه‌ی جدا باشد."
    override fun coachInsightRhythmBody(completed: Int, planned: Int) =
        "در دو هفته‌ی اخیر ${n(completed)} جلسه از ریتم تقریبی ${n(planned)} جلسه‌ای انجام شده است. جلسه‌های کوتاه هم حساب‌اند؛ همین که ریتم ادامه پیدا کند کافی است."
    override fun coachInsightRecordBody(exercise: String) =
        "«$exercise» در آخرین جلسه بهترین رکورد برآوردی‌اش را ثبت کرد. همین پیشرفت آرام را ادامه بده."
    override val exercisePrefsTitle = "تنظیمات این حرکت"
    override val exercisePrefsBody = "می‌توانید بگویید این حرکت دیگر در برنامه نیاید، یا حرکت دیگری همیشه جایش را بگیرد. سابقه‌ی تمرین پاک نمی‌شود."
    override val exerciseExcludeLabel = "دیگر در برنامه نیاورد"
    override val exerciseRestoreLabel = "دوباره در برنامه بیاورد"
    override val exerciseSubstituteLabel = "همیشه به جای آن:"
    override fun exerciseSubstituteCurrent(name: String) = "جایگزین همیشگی: $name"
    override val exerciseSubstituteClear = "حذف جایگزین همیشگی"
    override val exercisePrefsNone = "هنوز ترجیح دائمی‌ای ثبت نشده است. در صفحه‌ی هر حرکت می‌توانید آن را تنظیم کنید."
    override val foodTitle = "غذا"
    override val foodNameLabel = "نام غذا"
    override val foodKcalLabel = "کالری"
    override val foodProteinLabel = "پروتئین (گرم)"
    override val addFood = "افزودن غذا"
    override val noFoodYet = "هنوز غذایی برای امروز ثبت نشده."
    override val e1rmTitle = "بهترین رکوردها (e1RM)"
    override val e1rmEmpty = "بعد از چند جلسه، بهترین رکورد هر حرکت همین‌جا دیده می‌شود."
    override val e1rmNote = "برآورد یک‌تکرار بیشینه از روی ست‌هایی که زدی؛ رکورد واقعی نیست."
    override val removeLabel = "حذف"
    override val foodTodayTitle = "غذای امروز"
    override val nutritionSummaryTitle = "خوراک در دو هفته‌ی گذشته"
    override fun nutritionSummaryBody(
        daysLogged: Int,
        averageCalories: Int,
        averageProteinG: Int,
        proteinHitDays: Int,
        calorieHitDays: Int,
        calorieTarget: Int,
        proteinTargetG: Int,
    ) = "${n(daysLogged)} روز از دو هفته‌ی گذشته ثبت شده است. میانگین هر روز ثبت‌شده: ${n(averageCalories)} ${kcalLabel} و ${n(averageProteinG)} گرم پروتئین (هدف: ${n(calorieTarget)} کالری و ${n(proteinTargetG)} گرم پروتئین). پروتئین هدف در ${n(proteinHitDays)} روز و کالری نزدیک هدف در ${n(calorieHitDays)} روز رسیده است. روزهای بدون ثبت در میانگین نیستند."
    override fun proteinPerMealBody(grams: Int) =
        "آن را در حدود سه وعده تقسیم کنید: هر وعده تقریباً ${n(grams)} گرم پروتئین."
    override fun nutritionAdjustedBody(shiftKcal: Int) =
        "بر اساس روند وزن و خوراک ثبت‌شده تنظیم شده است: ${if (shiftKcal > 0) "+" else "−"}${n(abs(shiftKcal))} کالری در روز نسبت به برآورد اول."
    override val readinessTitle = "آمادگی امروز"
    override val readinessBody = "سی ثانیه: دیشب چقدر خوابیدی، عضلات چقدر کوفته‌اند و امروز واقعاً چقدر وقت داری؟ برنامه عوض نمی‌شود؛ فقط روز در صورت نیاز آسان‌تر یا کوتاه‌تر می‌شود."
    override val readinessSleepLabel = "خواب دیشب"
    override val readinessSorenessLabel = "کوفتگی عضلات (۱ تا ۵)"
    override val readinessTimeLabel = "وقت موجود امروز"
    override val readinessPainLabel = "یک مفصل درد می‌کند؟"
    override val readinessPainYes = "بله"
    override val readinessPainNo = "نه"
    override fun durationHM(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h <= 0 -> "${n(m)} دقیقه"
            m == 0 -> "${n(h)} ساعت"
            else -> "${n(h)} ساعت و ${n(m)} دقیقه"
        }
    }
    override fun readinessEasedBody(rirBump: Int) =
        "خواب کم یا کوفتگی زیاد: ست‌های امروز را با حدود ${n(rirBump)} تکرار اضافه در ذخیره تمام کن (RIR بیشتر). وزن‌های برنامه همان قبلی می‌مانند؛ فقط تلاش امروز سبک‌تر است."
    override fun readinessShortBody(availableMinutes: Int, plannedMinutes: Int) =
        "امروز فقط ${n(availableMinutes)} دقیقه وقت داری و جلسه ${n(plannedMinutes)} دقیقه برنامه‌ریزی شده است: حرکت‌های اصلی می‌مانند و تمرین‌های کمکی و میان‌تنه اول حذف می‌شوند."
    override val readinessPainBody = "مفصل دردناک: نسخه‌ی بدون درد حرکت‌ها را انتخاب کن (تعویض درون جلسه هست) و هر حرکت تیز و دردناک را متوقف کن."
    override val healthSleepButton = "خواب دیشب از Health Connect"
    override val healthSleepUnavailable = "خواب دیشبی در Health Connect پیدا نشد."
    override val cardioTodayTitle = "کاردیوی امروز"
    override fun cardioTodayBody(minutes: Int) = "امروز ${n(minutes)} دقیقه کاردیو ثبت شده است."
    override val cardioAddLabel = "ثبت کاردیو"
    override val cardioWeekTitle = "کاردیو در روزهای گذشته"
    override fun cardioWeekBody(actualMinutes: Int, targetMinutes: Int) =
        "در ${n(7)} روز گذشته ${n(actualMinutes)} دقیقه از هدف ${n(targetMinutes)} دقیقه‌ای ثبت شده است."
    override val cardioImportButton = "وارد کردن تمرین‌های اپ‌های دیگر"
    override fun cardioImportedBody(days: Int) = "${n(days)} روز از Health Connect وارد شد."
    override val historyEditTitle = "ویرایش جلسه"
    override val historyDeleteWorkout = "حذف این جلسه"
    override val historyDeleteConfirm = "برای حذف دوباره بزن"
    override val setEditTitle = "ویرایش ست"
    override val setRirLabel = "تلاش (RIR)"
    override val deleteSetLabel = "حذف ست"
    override val progressionTitle = "پیشرفت حرکت"
    override val progressionRepsBody = "این حرکت با وزن بدن است؛ نمودار مجموع تکرارهای هر جلسه را نشان می‌دهد."
    override fun prHeaviestBody(kg: Float, dateIso: String) =
        "سنگین‌ترین ست: ${kg(kg)} در ${date(dateIso)}"
    override fun prE1rmBody(kg: Float, dateIso: String) =
        "بهترین رکورد برآوردی (e1RM): ${kg(kg)} در ${date(dateIso)}"
    override val prBadge = "رکورد"
    override val remindersTitle = "یادآوری تمرین"
    override val remindersBody = "در روزهای تمرین، نزدیک ساعت شروع انتخاب‌شده‌ات اعلان می‌آید. زمان تقریبی است و سیستم ممکن است کمی دیرتر نشانش دهد؛ وقتی پرسیده شد اجازه‌ی اعلان بده."
    override val remindersChannelName = "یادآوری تمرین"
    override fun reminderTitle(focusName: String) = "وقت تمرین: $focusName"
    override val reminderBody = "جلسه‌ات آماده است؛ هر وقت خواستی شروع کن."
    override val remindersDeniedNote = "اعلان‌های یال خاموش است؛ برای شنیدن یادآوری، از تنظیمات اندروید آن را روشن کن."
    override val foodAddLabel = "افزودن غذا"
    override val foodNameHint = "نام غذا…"
    override val kcalLabel = "کالری"
    override val proteinShort = "پروتئین"
    override val add = "افزودن"
    override val remove = "حذف"
    override val foodSearchLabel = "جست‌وجوی غذا"
    override val foodSearchHint = "مثلاً برنج، تخم‌مرغ…"
    override val foodSearchNote = "فقط عبارت جست‌وجو برای Open Food Facts فرستاده می‌شود؛ بدون حساب و بدون ردیابی."
    override val foodSearchEmpty = "غذایی پیدا نشد."
    override val foodSearchError = "جست‌وجو ناموفق بود؛ اتصال اینترنت را بررسی کن."
    override val foodPer100g = "در هر ۱۰۰ گرم"
    override val searchButton = "جست‌وجو"
    override val scanBarcodeButton = "اسکن بارکد"
    override val cameraDenied = "برای اسکن بارکد، اجازه‌ی دوربین لازم است."
    override val scannerHint = "دوربین را به‌سمت بارکد بگیر"
    override val barcodeNotFound = "برای این بارکد غذایی پیدا نشد."

    override val profileTitle = "من"
    override val editProfile = "ویرایش مشخصات"
    override val languageLabel = "زبان"
    override val bodyModelLabel = "بدن سه‌بعدی"
    override val bodyModelNote = "هر دو بدن ساخته شده‌اند؛ انتخابت روی برنامه اثری ندارد."
    override val methodTitle = "روش کار"
    override val licensesTitle = "مجوزها"
    override val licensesBody = "حرکت‌های سه‌بعدی و موتور نمایش از پروژه‌ی talktofit-3d-exercises با مجوز MIT آمده‌اند. فونت وزیرمتن با مجوز OFL است. متن کامل مجوزها در پوشه‌ی licenses برنامه است."
    override val disclaimerTitle = "هشدار"
    override val disclaimerBody = "این برنامه ابزار آموزشی است و جای توصیه‌ی پزشکی، فیزیوتراپی یا تغذیه‌ی بالینی را نمی‌گیرد. اگر درد، سرگیجه یا تنگی نفس غیرعادی داشتی، تمرین را قطع کن."
    override val resetData = "پاک کردن داده‌ها"
    override val resetBody = "برنامه، سابقه و وزن‌ها پاک می‌شوند و برنامه از اول ساخته می‌شود."
    override val resetConfirm = "همه‌چیز پاک شود؟"
    override val versionLabel = "نسخه"
    override val profileSummary = "مشخصات"
    override val saved = "ذخیره شد"
    override val backupTitle = "پشتیبان‌گیری"
    override val backupBody = "همه‌ی داده‌ها روی گوشی می‌مانند. برای انتقال به گوشی جدید، متن پشتیبان را کپی کن و در گوشی جدید بچسبان."
    override val exportButton = "کپی متن پشتیبان"
    override val importButton = "بازیابی"
    override val importHint = "متن پشتیبان را اینجا بچسبان…"
    override val copiedLabel = "کپی شد"
    override val restoredLabel = "بازیابی شد"
    override val invalidBackup = "این متن پشتیبان معتبر نیست."
    override val restoreReplaceTitle = "اطلاعات فعلی با این پشتیبان جایگزین شود؟"
    override val restoreReplaceBody = "پروفایل، برنامه، سابقهٔ تمرین و وزن‌های فعلی با محتوای این پشتیبان عوض می‌شوند. این کار برگشت ندارد."
    override val resyncTitle = "عقب افتاده‌ای از برنامه"
    override fun resyncBody(missed: Int) =
        "${n(missed)} جلسهٔ برنامه‌ریزی‌شده بدون تمرین گذشت. جلسه‌های از دست‌رفته قرض نیستند و چیزی جبران نمی‌شود. از تمرکز امروز ادامه بده تا برنامه با تقویم هم‌تراز شود."
    override val resyncButton = "ادامه از امروز"
    override val fewerDaysTitle = "برنامهٔ کم‌تر، ولی واقعی‌تر"
    override fun fewerDaysBody(attended: Int, expected: Int) =
        "در سه هفتهٔ گذشته ${n(attended)} از ${n(expected)} جلسهٔ برنامه را تمرین کردی. برنامه‌ای که بتوانی ادامه بدهی، از برنامهٔ کامل ولی رهاشده بهتر است. سابقه‌ات دست نمی‌خورد."
    override fun fewerDaysButton(days: Int) = "تغییر به ${n(days)} روز در هفته"
    override val comebackBody = "بازگشت آرام: ست‌های این هفته بعد از وقفه کم‌تر شده‌اند. وزن‌ها همچنان از آخرین عددهای ثبت‌شده می‌آیند."
    override val exportFileButton = "ذخیره فایل پشتیبان"
    override val importFileButton = "بارگذاری از فایل"
    override val healthTitle = "اتصال به Health Connect"
    override val healthBody = "اگر اجازه بدهی، تمرین‌های تمام‌شده و وزنت در Health Connect نوشته می‌شود تا در اپ سلامت گوشی هم دیده شود. اگر خواندن را هم اجازه بدهی، یال می‌تواند خواب دیشب و تمرین‌های اپ‌های دیگر را — فقط وقتی خودت وارد کردن را بزنی — وارد کند. هیچ داده‌ای از گوشی بیرون نمی‌رود."
    override val healthUnavailable = "Health Connect روی این گوشی در دسترس نیست."
    override val healthConnect = "اتصال و اجازه"
    override val healthConnected = "متصل است؛ تمرین و وزن همگام می‌شود و خواب و تمرین اپ‌های دیگر قابل وارد کردن است."
    override val healthDisconnect = "قطع همگام‌سازی"
    override val healthDenied = "اجازه داده نشد. بعداً از تنظیمات Health Connect هم می‌توانی اجازه بدهی."

    override val methodIntro = "این صفحه توضیح می‌دهد هر عددی که در برنامه‌ات می‌بینی از کجا آمده. جایی که شواهد محکم نیست، همان‌جا نوشته‌ایم."
    override val sourcesTitle = "منابع"
    override fun sections(): List<ScienceSection> = listOf(
        ScienceSection(
            "چیدمان هفته",
            listOf(
                "تعداد روزها از وقت واقعی تو می‌آید. با دو یا سه روز، بدن کامل منطقی‌تر است؛ با چهار روز بالاتنه و پایین‌تنه؛ با پنج و شش روز، تقسیم فشاری/کششی/پا. با دو روز هم رشد ممکن است، فقط هر گروه عضلانی کمتر تحریک می‌شود.",
                "هر گروه عضلانی در هفته حداقل دو بار کار می‌شود، چون شواهد نشان می‌دهد با حجم برابر، تمرین دو بار در هفته کمی بهتر از یک بار است.",
                "در هر جلسه اول حرکات سنگین و چندمفصلی می‌آید، بعد تکمیلی‌ها. ترتیب روی خستگی اثر می‌گذارد، نه روی نتیجه‌ی نهایی.",
            ),
        ),
        ScienceSection(
            "حجم",
            listOf(
                "حجم، ستی است که نزدیک ناتوانی زده می‌شود. بازه‌ی ۱۰ تا ۲۰ ست در هفته برای هر گروه عضلانی جایی است که بیشترین سود دیده شده؛ زیر ۵ ست خیلی کم است و بالای ۲۵ ست معمولاً هزینه‌اش از سودش بیشتر می‌شود.",
                "در نمودار حجم، ست‌های حرکات چندمفصلی به همه‌ی عضله‌های درگیر نسبت داده می‌شوند؛ مثلاً اسکوات برای سرینی هم ست حساب می‌شود. پس عدد دقیق نیست، ولی برای مقایسه‌ی گروه‌ها کافی است.",
            ),
        ),
        ScienceSection(
            "شدت",
            listOf(
                "ست‌ها را تا ۱ تا ۳ تکرار پیش از ناتوانی ببر (RIR ۱ تا ۳). تفاوت رشد بین RIR ۰ و RIR ۳ کم است، ولی خستگی و ریسک فرم خراب با RIR ۰ زیاد می‌شود.",
                "در حرکات چندمفصلی سنگین، یک تکرار در ذخیره بگذار؛ در حرکات تک‌مفصلی و دستگاه، نزدیک‌تر شدن به ناتوانی امن‌تر است.",
            ),
        ),
        ScienceSection(
            "تمپو و دامنه",
            listOf(
                "بخش پایین‌آمدن را دست‌کم دو ثانیه کن و دامنه‌ی کامل را حفظ کن. دامنه‌ی کامل با وزنه‌ی کمتر، از نیمه‌دامنه با وزنه‌ی بیشتر بهتر جواب می‌دهد.",
                "قفل کردن ناگهانی مفصل و استفاده از تاب بدن، تمرین را به یک حرکت دیگر تبدیل می‌کند. اگر لازم است تاب بدهی، وزنه زیاد است.",
            ),
        ),
        ScienceSection(
            "اضافه بار",
            listOf(
                "پیشرفت دوگانه: اول تکرارها را در بازه‌ی تعیین‌شده بالا ببر، وقتی همه‌ی ست‌ها به سقف بازه رسیدند وزنه را کم اضافه کن (۲٫۵ کیلو بالاتنه، ۵ کیلو پایین‌تنه) و برگرد به کف بازه.",
                "دو هفته‌ی اول کالیبراسیون است: وزنه را طوری انتخاب کن که ست آخر حدود ۲ تکرار پیش از ناتوانی تمام شود. عدد پیشنهادی برنامه فقط نقطه‌ی شروع است.",
            ),
        ),
        ScienceSection(
            "هفته‌ی سبک",
            listOf(
                "هر چهار تا شش هفته یک هفته با نصف ست‌ها و حدود ۸۰٪ وزنه می‌آید. این کار عملکرد را در هفته‌های بعد بالا نگه می‌دارد و به مفاصل و خواب اجازه‌ی جبران می‌دهد.",
                "اگر خواب بد، درد مفصلی یا افت شدید تکرارها داشتی، زودتر از موعد هفته‌ی سبک را بگیر.",
            ),
        ),
        ScienceSection(
            "کاردیو",
            listOf(
                "سازمان جهانی بهداشت برای بزرگسالان هفته‌ای ۱۵۰ تا ۳۰۰ دقیقه فعالیت هوازی متوسط یا ۷۵ تا ۱۵۰ دقیقه شدید، به‌همراه دو جلسه قدرتی، توصیه می‌کند. برنامه‌ی تو همین را به وقت و هدفت ترجمه می‌کند.",
                "کاردیو شدید زیاد، اگر خواب و غذا کافی نباشد، رشد عضله را کند می‌کند. برای همین در هدف عضله، کاردیو کم و جدا از جلسه‌ی پا گذاشته می‌شود.",
            ),
        ),
        ScienceSection(
            "خوراک",
            listOf(
                "کالری نگه‌دارنده از فرمول Mifflin-St Jeor و ضریب فعالیت محافظه‌کارانه می‌آید. خطای این تخمین در افراد مختلف زیاد است؛ روند وزن دو هفته اول، معتبرتر از هر فرمولی است.",
                "پروتئین ۱٫۶ تا ۲٫۲ گرم برای هر کیلو وزن بدن؛ در کسری کالری و در سن بالاتر، نزدیک سقف. چربی کمتر از ۰٫۷ گرم برای هر کیلو نمی‌شود و بقیه‌ی کالری از کربوهیدرات می‌آید.",
                "برای کاهش چربی، کسری ۲۰٪ حدود نیم درصد وزن بدن در هفته است؛ بیشتر از این، هزینه‌اش عضله و انرژی است. برای افزایش عضله، اضافه‌ی ۵ تا ۱۰ درصد کافی است.",
            ),
        ),
        ScienceSection(
            "چه انتظاری واقعی است",
            listOf(
                "افزایش عضله با سابقه‌ی تمرین کند می‌شود: تازه‌کار شاید ماهی حدود یک کیلو، بعد از چند سال یک‌چهارم کیلو. زنان در بالاتنه حدود دو سوم سرعت مردان پیش می‌روند و در پایین‌تنه نزدیک‌تر.",
                "بعد از چهل سالگی سرعت کاهش پیدا می‌کند ولی متوقف نمی‌شود؛ تمرین قدرتی در سن بالا یکی از مؤثرترین کارهایی است که می‌شود کرد.",
                "این بازه‌ها میانگین‌اند. ژنتیک، خواب، استرس و پیوستگی، تفاوت بین دو نفر را می‌سازند.",
            ),
        ),
        ScienceSection(
            "محدودیت‌ها",
            listOf(
                "حرکت‌های سه‌بعدی از زاویه‌های کلیدی ساخته شده‌اند، نه از فیلم واقعی؛ حرکات سریع کمی نرم‌اند و تغییر بین مرحله‌ها گاهی ماشینی می‌شود.",
                "رنگ عضله‌ها نشان می‌دهد کدام عضله کار می‌کند و تقریباً چقدر، نه اندازه‌گیری دقیق. این برنامه ابزار آموزشی است، نه نسخه‌ی پزشکی.",
            ),
        ),
    )
    override fun references(): List<Reference> = References.all

    override val loadError = "کتابخانه‌ی حرکت‌ها باز نشد. برنامه را ببند و دوباره باز کن."
    override val playerError = "این حرکت روی این گوشی نمایش داده نمی‌شود."
    override val retry = "تلاش دوباره"
}

/** The citations, kept in their original language in both versions. */
object References {
    val all = listOf(
        Reference(
            "Schoenfeld BJ, Ogborn D, Krieger JW. Dose-response relationship between weekly resistance training volume and increases in muscle mass. J Sports Sci. 2017;35(11):1073-1082.",
            "حجم هفتگی و رشد عضله",
        ),
        Reference(
            "Schoenfeld BJ, Grgic J, Ogborn D, Krieger JW. Strength and hypertrophy adaptations between low- vs. high-load resistance training: a systematic review and meta-analysis. J Strength Cond Res. 2017;31(12):3508-3523.",
            "بار سبک و سنگین، وقتی ست نزدیک ناتوانی است",
        ),
        Reference(
            "Refalo MC, Helms ER, Trexler ET, Hamilton DL, Fyfe JJ. Influence of resistance training proximity-to-failure on skeletal muscle hypertrophy: a systematic review with meta-analysis. Sports Med. 2023;53(3):649-665.",
            "RIR و فاصله از ناتوانی",
        ),
        Reference(
            "Morton RW, Murphy KT, McKellar SR, et al. A systematic review, meta-analysis and meta-regression of the effect of protein supplementation on resistance training-induced gains in muscle mass and strength. Br J Sports Med. 2018;52(6):376-384.",
            "پروتئین",
        ),
        Reference(
            "Helms ER, Aragon AA, Fitschen PJ. Evidence-based recommendations for natural bodybuilding contest preparation: nutrition and supplementation. J Int Soc Sports Nutr. 2014;11:20.",
            "کسری کالری و حفظ عضله",
        ),
        Reference(
            "Aragon AA, Schoenfeld BJ. Magnitude and composition of the energy surplus for maximizing muscle hypertrophy. J Strength Cond Res. 2020;34(3):885-889.",
            "اضافه‌ی کالری",
        ),
        Reference(
            "Mifflin MD, St Jeor ST, Hill LA, et al. A new predictive equation for resting energy expenditure in healthy individuals. Am J Clin Nutr. 1990;51(2):241-247.",
            "سوخت‌وساز پایه",
        ),
        Reference(
            "Bull FC, Al-Ansari SS, Biddle S, et al. World Health Organization 2020 guidelines on physical activity and sedentary behaviour. Br J Sports Med. 2020;54(24):1451-1462.",
            "کاردیو و سلامت",
        ),
        Reference(
            "Ralston GW, Kilgore L, Wyatt FB, Baker JS. Weekly training frequency effects on strength gain: a meta-analysis. Sports Med Open. 2018;4:36.",
            "تعداد روزهای تمرین",
        ),
        Reference(
            "Schoenfeld BJ, Pope ZK, Benik FM, et al. Longer interset rest periods enhance muscle strength and hypertrophy in resistance-trained men. J Strength Cond Res. 2016;30(7):1805-1812.",
            "استراحت بین ست‌ها",
        ),
        Reference(
            "Israetel M, Hoffmann J, Smith CW. Scientific Principles of Hypertrophy Training. RP Strength Publishing; 2020.",
            "چارچوب حجم و بازیابی",
        ),
        Reference(
            "Ratamess NA, Alvar BA, Evetoch TK, et al. Progression models in resistance training for healthy adults. Med Sci Sports Exerc. 2009;41(3):687-708.",
            "اضافه بار تدریجی",
        ),
    )
}

/** Small Jalali date helper, shared by both languages. */
object Jalali {
    private val months = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )

    fun toJalali(year: Int, month: Int, day: Int): Triple<Int, Int, Int> {
        val gDays = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (month > 2) year + 1 else year
        var days = 355666 + 365 * year + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 + day + gDays[month - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        return if (days < 186) {
            Triple(jy, 1 + days / 31, 1 + days % 31)
        } else {
            Triple(jy, 7 + (days - 186) / 30, 1 + (days - 186) % 30)
        }
    }

    fun fa(iso: String, strings: Strings): String {
        val parts = iso.split("-")
        if (parts.size != 3) return iso
        val (year, month, day) = parts.map { it.toIntOrNull() ?: return iso }
        val (jy, jm, jd) = toJalali(year, month, day)
        return "${strings.n(jd)} ${months.getOrElse(jm - 1) { "" }} ${strings.n(jy)}"
    }
}
