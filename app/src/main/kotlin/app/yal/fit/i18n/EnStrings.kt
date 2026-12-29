package app.yal.fit.i18n

import app.yal.fit.data.BodyType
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

class EnStrings : Strings {
    override val lang = Lang.EN
    override val isRtl = false

    override val appName = "YAL"
    override val tagline = "Training that follows the evidence"
    override val tabToday = "Today"
    override val tabPlan = "Plan"
    override val tabProgress = "Trends"
    override val tabMe = "You"

    override val next = "Next"
    override val back = "Back"
    override val skip = "Skip"
    override val done = "Done"
    override val cancel = "Cancel"
    override val save = "Save"
    override val edit = "Edit"
    override val close = "Close"
    override val start = "Start"
    override val pause = "Pause"
    override val play = "Play"
    override val resume = "Resume"

    override val screeningTitle = "Health & readiness"
    override val screeningIntro =
        "A few short questions about your health. Your answers are not a medical diagnosis; they only show whether it is wise to talk to a doctor or physiotherapist before starting serious training. Please answer honestly."
    override val screeningQHeart = "Has a doctor ever told you that you have a heart condition?"
    override val screeningQChest =
        "Have you had pain, pressure or discomfort in your chest during activity — or even at rest?"
    override val screeningQDizzy = "Have you felt dizzy, faint, or unsteady?"
    override val screeningQJoints =
        "Do you have a bone, joint or muscle problem that physical activity could make worse?"
    override val screeningQMeds =
        "Do you take medication for your heart, blood pressure, or another condition that affects your ability to be active?"
    override val screeningQOther =
        "For any other reason, do you think you should consult a professional before exercising?"
    override val screeningYes = "Yes"
    override val screeningNo = "No"
    override val screeningUnsure = "Not sure"
    override val screeningReadyNote =
        "Based on your answers, nothing stands in the way of starting. Begin gently and build up gradually; these answers are not a substitute for medical advice. If you feel chest pain, dizziness or severe breathlessness while training, stop and see a doctor."
    override val screeningAdviceNote =
        "One or more of your answers suggests talking to a doctor or physiotherapist before hard training. Your program will therefore start at the gentlest level and loads will not increase while these answers stand — but starting gently is not medical clearance and does not replace professional advice. If your answers included chest pain, fainting or severe breathlessness, get medical advice promptly and avoid exercise until you have been reviewed."
    override val screeningOutcomeReady = "No warning signs in answers"
    override val screeningOutcomeAdvice = "Professional advice before hard training is recommended"
    override val screeningPromptTitle = "Quick health check"
    override val screeningPromptBody =
        "Answer a few short questions so your program fits your health. It takes less than a minute."
    override val screeningPromptButton = "Answer the health check"
    override val screeningGentleNote =
        "Based on your health-check answers, your program starts at the gentlest level and load increases are paused. This is not medical clearance — talk to a doctor or physiotherapist before training hard."

    override val resumeWorkoutTitle = "Unfinished workout"
    override fun resumeWorkoutBody(focus: String, sets: Int): String =
        "The “$focus” workout is unfinished — ${n(sets)} sets logged and waiting for you."
    override val abandonWorkout = "Abandon workout"
    override val abandonConfirmTitle = "Abandon this unfinished workout?"
    override val abandonConfirmBody =
        "The sets logged in this session will be deleted and will not be saved to your history. This cannot be undone."
    override val conflictTitle = "An unfinished workout is in progress"
    override fun conflictBody(focus: String): String =
        "An unfinished workout (“$focus”) is in progress. Resume it first, or abandon it and start the new workout."
    override val conflictResumeDraft = "Resume unfinished workout"
    override val conflictAbandonStart = "Abandon it and start new"

    override val corruptTitle = "Saved data can't be read"
    override val corruptBody =
        "The app's saved data file is damaged and cannot be read. To avoid losing information, a preserved copy of the original file has been kept. You can copy it, try reading again, or remove the damaged data and start over."
    override val corruptNewerBody =
        "This data was saved by a newer version of the app, and this version cannot read it. To avoid losing information, a preserved copy has been kept. Update the app, or remove the data and start over."
    override val corruptRetry = "Try again"
    override val corruptStartFresh = "Start over"
    override val corruptCopy = "Copy damaged file"
    override val saveFailedNote =
        "Saving your changes failed. Please keep the app open and take a backup."

    override fun n(value: Int) = value.toString()
    override fun n(value: Float, decimals: Int): String {
        val rounded = if (decimals == 0) value.roundToInt().toString() else {
            val factor = if (decimals == 1) 10 else 100
            val scaled = (value * factor).roundToInt()
            val whole = scaled / factor
            val rest = abs(scaled % factor)
            "$whole" + "." + rest.toString().padStart(decimals, '0')
        }
        return rounded
    }
    override fun sets(value: Int) = if (value == 1) "1 set" else "$value sets"
    override fun reps(low: Int, high: Int) = "$low to $high reps"
    override fun repsExact(value: Int) = if (value == 1) "1 rep" else "$value reps"
    override fun seconds(value: Int) = "$value s"
    override fun minutes(value: Int) = "$value min"
    override fun kg(value: Float) = "${n(value, if (value % 1f == 0f) 0 else 1)} kg"
    override fun kgRange(low: Float, high: Float) = "${kg(low)} to ${kg(high)}"
    override fun percent(low: Float, high: Float) = "${n(low, 0)}% to ${n(high, 0)}%"
    override fun relativeDay(offset: Int) = when (offset) {
        0 -> "today"
        1 -> "tomorrow"
        2 -> "in two days"
        else -> "in $offset days"
    }
    override fun date(iso: String): String {
        val parts = iso.split("-")
        if (parts.size != 3) return iso
        val month = parts[1].toIntOrNull() ?: return iso
        val names = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        return "${parts[2].trimStart('0')} ${names.getOrElse(month - 1) { "" }} ${parts[0]}"
    }
    override fun weekdayShort(offsetFromSaturday: Int) =
        listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri").getOrElse(offsetFromSaturday) { "" }
    override fun prescription(item: ProgramItem, isometric: Boolean): String = when {
        item.role == ItemRole.CARDIO -> minutes(item.minutes)
        isometric -> "${sets(item.sets)} × ${seconds(item.repLow)} to ${seconds(item.repHigh)}"
        else -> "${sets(item.sets)} × ${reps(item.repLow, item.repHigh)}"
    }
    override fun restOf(seconds: Int) = "Rest ${this.seconds(seconds)}"
    override val setsLabel = "Set"
    override val repsLabel = "Reps"
    override val kgLabel = "kg"
    override val cmLabel = "cm"
    override val rirLabel = "Reps in reserve"
    override fun rir(value: Int) = if (value == 0) "to failure" else "stop $value reps before failure"
    override fun workoutCount(value: Int) = if (value == 1) "1 workout" else "$value workouts"
    override fun exerciseCount(value: Int) = if (value == 1) "1 exercise" else "$value exercises"
    override fun sessionLine(count: Int, minutes: Int) = "$count exercises · $minutes min"

    override val stepOfTemplate: (Int, Int) -> String = { step, total -> "Step $step of $total" }
    override val introTitle = "A plan that fits you"
    override val introBody = "A few short questions, then an open-ended plan built around the days and times you really have, continuing week after week. Every number has a reason you can read."
    override val introPointOne = "Exercises are in 3D: turn the body, slow it down, compare it with common mistakes."
    override val introPointTwo = "No wild promises; you see the realistic range for your goal."
    override val introPointThree = "Everything stays on this phone. Your plan and history are never uploaded."
    override val startSetup = "Let's start"
    override val languageTitle = "Language"
    override val languageBody = "Persian or English. You can change it later in the settings."
    override val aboutYouTitle = "About you"
    override val aboutYouBody = "These are only used to build the plan."
    override val nameLabel = "Name"
    override val nameHint = "Optional"
    override val ageLabel = "Age"
    override val sexLabel = "Sex"
    override fun sexName(value: Sex) = if (value == Sex.MALE) "Male" else "Female"
    override val heightLabel = "Height"
    override val weightLabel = "Weight"
    override val bodyTitle = "Your body today"
    override val bodyBody = "How has your body responded to food and training so far?"
    override fun bodyTypeName(value: BodyType) = when (value) {
        BodyType.LEAN -> "I stay lean"
        BodyType.ATHLETIC -> "Middle of the road"
        BodyType.SOFTER -> "I gain fat easily"
        BodyType.UNSURE -> "Not sure"
    }
    override fun bodyTypeNote(value: BodyType) = when (value) {
        BodyType.LEAN -> "Weight is hard to gain and muscle comes slowly. You get a slightly higher calorie target and a little less volume, spent where it counts."
        BodyType.ATHLETIC -> "You respond well to training and do not gain weight easily."
        BodyType.SOFTER -> "Fat arrives easily. The deficit is a little more careful and cardio gets more room."
        BodyType.UNSURE -> "We start in the middle and adjust after four weeks of body weight data."
    }
    override val bodyDisclaimer = "This is not destiny; it only nudges calories and volume."
    override val trainingTitle = "Training history"
    override val trainingBody = "How long have you been training with weights?"
    override fun experienceName(value: Experience) = when (value) {
        Experience.BEGINNER -> "Just starting"
        Experience.INTERMEDIATE -> "One to three years"
        Experience.ADVANCED -> "More than three years"
    }
    override fun experienceNote(value: Experience) = when (value) {
        Experience.BEGINNER -> "Under six months of regular training, or coming back after a break"
        Experience.INTERMEDIATE -> "I know the main lifts and have trained a few times a week"
        Experience.ADVANCED -> "The early years are behind me and I train on a plan"
    }
    override val experienceSuggestionTitle = "Has your experience level changed?"
    override fun experienceSuggestionBody(suggested: String) =
        "Based on your logged training, you now look like “$suggested”. That level raises the volume landmarks and the build-block rhythm a little. Only apply it if it matches how you actually train; the plan rebuilds with the same start date and history."
    override fun experienceSuggestionApply(suggested: String) = "Switch to: $suggested"
    override val goalTitle = "Goal"
    override val goalBody = "What should this block of training be for?"
    override fun goalName(value: Goal) = when (value) {
        Goal.FAT_LOSS -> "Lose fat"
        Goal.MUSCLE -> "Build muscle"
        Goal.STRENGTH -> "Get stronger"
        Goal.HEALTH -> "Health and fitness"
        Goal.ENDURANCE -> "Endurance"
    }
    override fun goalNote(value: Goal) = when (value) {
        Goal.FAT_LOSS -> "A moderate deficit, weights to keep muscle, steady cardio"
        Goal.MUSCLE -> "A small surplus and enough weekly volume to grow"
        Goal.STRENGTH -> "Heavier main lifts, low reps, long rests"
        Goal.HEALTH -> "Balanced training, better blood pressure and posture, more energy"
        Goal.ENDURANCE -> "Planned cardio plus the strength that keeps it standing"
    }
    override val timeTitle = "Time and equipment"
    override val timeBody = "The plan is built on the time you really have, not the time you wish you had."
    override val daysLabel = "Days per week"
    override val minutesLabel = "Minutes per session"
    override val scheduleTitle = "Training days and times"
    override val scheduleBody = "Pick the weekdays you can really train, and a start time for each. A fixed time makes the habit much easier to keep."
    override val startTimeLabel = "Start time"
    override val noRestDayNote = "All seven days are selected, so there is no full rest day. The plan alternates focus every day, but recovery gets thinner."
    override val consecutiveNote = "Back-to-back full-body days make recovery hard. If you can, leave at least one day between sessions."
    override fun daysPreset(days: Int) = "$days days a week"
    override fun clock(minutesFromMidnight: Int): String {
        val safe = minutesFromMidnight.coerceIn(0, 24 * 60 - 1)
        return "${safe / 60}:${(safe % 60).toString().padStart(2, '0')}"
    }
    override val equipmentLabel = "Where do you train?"
    override val equipmentBody = "Exercises whose equipment you do not have never enter the plan."
    override fun equipmentName(value: EquipmentAccess) = when (value) {
        EquipmentAccess.BODYWEIGHT -> "Bodyweight only"
        EquipmentAccess.HOME -> "Home, with band and dumbbells"
        EquipmentAccess.GYM -> "Gym"
    }
    override fun equipmentNote(value: EquipmentAccess) = when (value) {
        EquipmentAccess.BODYWEIGHT -> "Nothing but a floor, a chair, a wall and a table"
        EquipmentAccess.HOME -> "Band, dumbbells and a pull-up bar; no bench or machines"
        EquipmentAccess.GYM -> "Barbells, machines, cables and cardio kit"
    }
    override val limitsTitle = "Limitations"
    override val limitsBody = "Tell us where it hurts and the exercises that load it are filtered out."
    override fun limitationName(value: Limitation) = when (value) {
        Limitation.KNEE -> "Knee"
        Limitation.LOW_BACK -> "Lower back"
        Limitation.SHOULDER -> "Shoulder"
        Limitation.WRIST -> "Wrist"
        Limitation.ANKLE -> "Ankle"
        Limitation.HIP -> "Hip"
    }
    override val noneLabel = "None"
    override val reviewTitle = "Review"
    override val reviewBody = "Change anything and the plan changes with it."
    override val buildPlan = "Build the plan"
    override val safetyTitle = "Before you start"
    override val safetyBody = "This app does not replace a doctor. If you have a heart condition, uncontrolled blood pressure, are pregnant, or have a new joint pain, talk to a clinician first. If an exercise gives you a sharp pain, stop and swap it."
    override val safetyAccept = "Understood"

    override val planTitle = "My plan"
    override fun splitName(value: Split) = when (value) {
        Split.FULL_BODY_1 -> "Full body, one day"
        Split.FULL_BODY_2 -> "Full body, two days"
        Split.FULL_BODY_3 -> "Full body, three days"
        Split.UPPER_LOWER -> "Upper and lower"
        Split.UPPER_LOWER_PPL -> "Upper/lower and push/pull/legs"
        Split.PPL_X2 -> "Push, pull, legs twice a week"
        Split.PPL_X2_FULL -> "Push, pull, legs twice plus full body"
        Split.FULL_BODY_UPPER_LOWER -> "Full body and upper/lower"
    }
    override fun focusName(value: Focus) = when (value) {
        Focus.FULL_BODY -> "Full body"
        Focus.UPPER -> "Upper body"
        Focus.LOWER -> "Lower body"
        Focus.PUSH -> "Push"
        Focus.PULL -> "Pull"
        Focus.LEGS -> "Legs"
    }
    override fun weekOf(week: Int, total: Int) =
        if (total > 0 && week <= total) "Week $week of $total" else "Week $week"
    override val deloadBadge = "Light week"
    override val deloadBody = "This week takes half the sets and about 80% of the usual weight. Recovery is part of the plan."
    override val startWorkout = "Start workout"
    override val seeSession = "See session"
    override val volumeTitle = "Weekly volume"
    override val volumeBody = "Effective sets per muscle group per week. The bright part of the bar is the range where the evidence shows the most benefit."
    override val nutritionTitle = "Food"
    override val nutritionBody = "An estimate, not a measurement. Track weight for two weeks at this intake, then adjust from the trend."
    override val bmrLabel = "Resting burn"
    override val tdeeLabel = "Maintenance"
    override val caloriesLabel = "Daily calories"
    override val proteinLabel = "Protein"
    override val fatLabel = "Fat"
    override val carbsLabel = "Carbs"
    override val nutritionAdjust = "If weight has not moved after two weeks, drop 150 kcal (fat loss) or add 150 kcal (muscle)."
    override val directionDeficit = "a little below your daily need"
    override val directionMaintenance = "around your daily need"
    override val directionSurplus = "a little above your daily need"
    override val nutritionDirectionBody = "We give the direction instead of a calorie count: a small deficit, maintenance, or a small surplus. The exact number rests on an estimate of your metabolism, and two weeks of weight data beats any formula."
    override val proteinRangeLabel = "Daily protein"
    override fun gramsRange(low: Int, high: Int) = "${n(low)}-${n(high)} g"
    override val cardioTitle = "Cardio"
    override fun cardioLine(sessions: Int, minutes: Int, weekly: Int) =
        "$sessions × $minutes min = $weekly min per week"
    override val cardioBody = "Keep the effort where you can talk but not sing. A brisk walk counts."
    override val outlookTitle = "What the first twelve weeks realistically look like"
    override val outlookBody = "These ranges come from population data. The low end is compatible with a busy life; the high end needs sleep, protein and consistency."
    override fun metricName(value: Metric) = when (value) {
        Metric.WEIGHT_DOWN -> "Weight lost"
        Metric.WEIGHT_UP -> "Weight gained"
        Metric.MUSCLE_UP -> "Lean mass"
        Metric.STRENGTH_UP -> "Strength on the main lifts"
        Metric.HEALTH_UP -> "Cardio-metabolic fitness"
        Metric.ENDURANCE_UP -> "Speed over a fixed distance"
    }
    override val methodLink = "How this works and the sources"
    override val regenerate = "Build the plan again"
    override val regenerateBody = "A fresh plan is built from your current answers. History and weights stay."
    override val sessionPreview = "Exercises in this session"
    override val upcoming = "Next session"

    override fun greeting(name: String) = if (name.isBlank()) "Hello" else "Hello $name"
    override val todayTitle = "Today"
    override val restDayTitle = "Rest today"
    override val restDayBody = "You get stronger while you rest. An easy walk and a stretch make tomorrow better."
    override val nextSessionLabel = "Next session"
    override val thisWeek = "This week"
    override val sessionsDone = "Workouts done"
    override val totalSets = "Sets logged"
    override val currentWeight = "Current weight"
    override val quickStart = "Quick start"
    override val todayCompleted = "Today is logged"
    override val todayCompletedBody = "Good work. Food and sleep are part of the programme too."
    override val startGuided = "Start session"
    override val activeWeek = "Current week"
    override val skipSession = "Skip this session"
    override val skippedTodayTitle = "Today's session skipped"
    override val skippedTodayBody = "That's fine; the next session moved up and this focus returns next cycle. Nothing to make up."
    override val undoSkip = "Undo"
    override val rolledForwardBody = "This is the next session in your rotation, moved forward because the previous one was missed or skipped. Do this one; there is no need to double up."
    override fun layoffBody(days: Int): String =
        "It has been $days days since your last workout. Today's weights are suggested a little lighter to get the rhythm back; from the next session, the sets you log decide how fast the load returns."

    override val warmup = "Warm-up"
    override val cooldown = "Cool-down"
    override val cardioBlock = "Cardio"
    override fun roleName(value: ItemRole) = when (value) {
        ItemRole.WARMUP -> "Warm-up"
        ItemRole.MAIN -> "Main lift"
        ItemRole.SECONDARY -> "Second lift"
        ItemRole.ACCESSORY -> "Accessory"
        ItemRole.CORE -> "Core"
        ItemRole.CARDIO -> "Cardio"
        ItemRole.COOLDOWN -> "Cool-down"
    }
    override fun exerciseAt(index: Int, total: Int) = "Exercise $index of $total"
    override val setOf: (Int, Int) -> String = { current, total -> "Set $current of $total" }
    override val tapToLog = "Tap reps and weight to log the set"
    override val logSet = "Log set"
    override val setDone = "Logged"
    override val restTitle = "Rest"
    override fun restLeft(seconds: Int) = this.seconds(seconds)
    override val skipRest = "Skip rest"
    override val addTenSeconds = "+10 s"
    override val howHardTitle = "How hard was that set?"
    override fun howHardOption(index: Int) = when (index) {
        0 -> "Easy — 4 or more reps left"
        1 -> "Moderate — 2 or 3 reps left"
        2 -> "Hard — 0 or 1 rep left"
        else -> ""
    }
    override val weightHint = "Weight"
    override val startingLoadHint = "Start here the first time, then adjust by how the set feels"
    override val bodyweightHint = "No weight; the quality of the reps matters more than the count"
    override val perHandHint = "per hand"
    override val progressionHint = "When every set reaches the top of the range, add a little weight next week."
    override val warmupHint = "Slow and full; keep breathing"
    override val isometricHint = "A hold; stop when the position breaks"
    override val unilateralHint = "The count is per side"
    override val finishWorkout = "Finish workout"
    override val finishBody = "The session is then saved to your history."
    override val summaryTitle = "Today's total"
    override val summaryDuration = "Duration"
    override val summarySets = "Sets logged"
    override val summaryVolume = "Weight moved"
    override val noteLabel = "Note"
    override val noteHint = "e.g. right knee felt a bit off"
    override val backToPlan = "Back to the plan"
    override val techniqueTitle = "Technique"
    override val openIn3d = "Open in 3D"
    override val previousBest = "Previous best set"
    override val calibrateTitle = "Find your weight"
    override val calibrateBody = "Two or three easy sets, well short of fatigue. After each one, say how it felt and the working weight falls out of that."
    override val calibrateStart = "Find my weight"
    override val calibrateLight = "Too light"
    override val calibrateRight = "About right"
    override val calibrateHeavy = "Too heavy"
    override val calibrateResult = "Working weight"
    override val calibrateHint = "This is a starting point. From the next session the plan follows what you actually log."
    override val skipExercise = "Skip this exercise"
    override val skipRemainingSets = "Skip remaining sets"
    override val undoLastSet = "Undo last set"
    override val swapExercise = "Swap exercise"
    override val swapTitle = "Substitute exercise"
    override val swapBody = "Same pattern and main muscles, with kit you actually have. For today only; your fixed plan is untouched and the weight comes from your history of the substitute."
    override val swapEmpty = "No suitable substitute for this exercise in your library."
    override val partialWorkoutBody = "This session was partial. Sets you did are saved; skipped exercises return next cycle, and progression follows your completed sets, not a guess."

    override val mistakeHint = "Tap a mistake; the camera turns to that part of the body."
    override val goodForm = "Good form"
    override val showMistake = "Show the mistake"
    override val mistakeLabel = "Common mistake"
    override val musclesTitle = "Muscles at work"
    override val cuesTitle = "Coaching points"
    override val tempoTitle = "Tempo"
    override val nextStepTitle = "Next step"
    override val noNextStep = "This one is the destination; make it heavier."
    override val speedLabel = "Speed"
    override val rotateHint = "Drag to turn, pinch to zoom, tap a muscle to isolate it."
    override val threeD = "3D"
    override fun bodyLabel(value: Sex) = if (value == Sex.MALE) "Male body" else "Female body"
    override fun patternName(value: Pattern) = when (value) {
        Pattern.SQUAT -> "Squat"
        Pattern.HINGE -> "Hinge"
        Pattern.LUNGE -> "Lunge"
        Pattern.CALVES -> "Calves"
        Pattern.HAM_CURL -> "Hamstring curl"
        Pattern.QUAD_ISO -> "Knee extension"
        Pattern.HIP_ABDUCT -> "Hip abduction"
        Pattern.H_PUSH -> "Horizontal push"
        Pattern.V_PUSH -> "Overhead push"
        Pattern.H_PULL -> "Horizontal pull"
        Pattern.V_PULL -> "Vertical pull"
        Pattern.LAT_RAISE -> "Lateral raise"
        Pattern.REAR_DELT -> "Rear delt"
        Pattern.SHRUG -> "Shrug"
        Pattern.BICEPS -> "Biceps"
        Pattern.TRICEPS -> "Triceps"
        Pattern.CORE_ANTI_EXT -> "Anti-extension"
        Pattern.CORE_LATERAL -> "Side core"
        Pattern.CORE_FLEX -> "Core flexion"
        Pattern.CORE_ANTI_ROT -> "Anti-rotation"
        Pattern.CONDITIONING -> "Conditioning"
        Pattern.CARDIO -> "Cardio"
        Pattern.MOBILITY -> "Mobility"
    }
    override val formCompare = "Mistake / good form"
    override val muscleTapHint = "Tap the body to isolate a muscle"

    override val progressTitle = "Trends"
    override val weightChartTitle = "Body weight"
    override val noWeightYet = "Log your first weight to start the chart."
    override val logWeight = "Log weight"
    override val weightTodayLabel = "Today's weight"
    override val historyTitle = "Workout history"
    override val noHistory = "Nothing logged yet. Your first finished session shows up here."
    override val weeklyVolume = "Sets per week"
    override val weeklyVolumeEmpty = "This chart fills up after a few sessions."
    override val totalVolumeLabel = "Total volume"
    override val actualVolumeTitle = "Actual volume per muscle"
    override val actualVolumeBody = "Weekly-average sets over the last 4 weeks, from your logged training. Direct sets are solid; indirect sets count at most half a set. The bright band spans the useful range for your experience level."
    override val directSetsLabel = "Direct sets"
    override val indirectSetsLabel = "Indirect sets"
    override val adherence = "Adherence"
    override val progressNote = "The trend matters more than one morning. Weigh yourself once a week, in the morning, on the same scale."
    override val streakLabel = "Weeks in a row"
    override fun streakWeeks(value: Int) = if (value == 1) "1 week" else "$value weeks"
    override val chartSetsLegend = "sets"
    override val changeSinceStart = "Since the start"
    override val trendWeightLabel = "Trend weight (smoothed)"
    override val adaptiveNote = "Trend weight smooths daily noise. If two weeks move against your goal, calories adjust slightly."
    override val loadTitle = "Training load"
    override val loadNote = "This week's sets against your four-week average. Sudden spikes give tissue no time to adapt. A population pattern, not an injury prediction."
    override val loadAcuteLabel = "Last 7 days (sets)"
    override val loadChronicLabel = "4-week avg (sets)"
    override val loadRatioLabel = "Load ratio"
    override val loadLow = "Below your usual load; add a few sets if progress is the goal."
    override val loadSweet = "In the sweet spot; load is progressing steadily."
    override val loadCaution = "Above the ideal range; build a little slower."
    override val loadSpike = "A load spike versus recent weeks; keep this week lighter."
    override val coachTitle = "Coach note"
    override fun coachDeloadBody(signals: String) =
        if (signals.isBlank()) {
            "This is a light week: half the sets, same movements. Recovery is part of the plan."
        } else {
            "Recovery signals: $signals. Keep this week light — half the sets, same movements."
        }
    override fun coachVolumeLowBody(muscle: String) =
        "“$muscle” has been below the minimum useful volume over the last 4 weeks; add a set or two if it fits."
    override fun coachVolumeHighBody(muscle: String) =
        "“$muscle” is past the maximum useful volume; extra sets buy little — hold it or trim a little."
    override val coachSignalPerformance = "declining performance"
    override val coachSignalStruggling = "sets taken to failure"
    override val coachSignalPartial = "partial sessions"
    override val coachSignalSkips = "frequent skips"
    override fun coachPlateauBody(exercise: String) =
        "“$exercise” has stalled at the same weight for three sessions with no rep progress; the next suggestion steps down one increment to rebuild momentum."
    override val coachInsightsTitle = "Smart coach insights"
    override val coachInsightsBody = "Combines patterns across recovery, weight, food, cardio and training rhythm on this phone and explains them. It never changes your program, loads or calorie target, and nothing leaves the phone."
    override val coachInsightsNote = "It only explains patterns in your own logs — your plan and loads are untouched."
    override val themeTitle = "Appearance"
    override val themeDark = "Midnight"
    override val themeDarkNote = "The original dark sky."
    override val themePretty = "Pretty"
    override val themePrettyNote = "Clean and bright — white, ice blue, navy and burgundy, with room to breathe."
    override val creatorCredit = "Created by Ali Jafari"
    override val creditsTitle = "Credits"
    override val creditsBody = "YAL was designed and built by Ali Jafari — from the training science and coaching engine to the interface."
    override fun coachInsightRecoveryBody(checkIns: Int, poorSleepDays: Int, verySoreDays: Int, jointPainDays: Int): String {
        val pain = if (jointPainDays > 0) " and ${n(jointPainDays)} days carried joint pain" else ""
        return "Across your last ${n(checkIns)} check-ins, ${n(poorSleepDays)} nights were under six hours of sleep and ${n(verySoreDays)} days felt very sore$pain. A lighter session or two, or better sleep, can restore the rhythm; the plan itself does not change."
    }
    override fun coachInsightWeightBody(trendKgPerWeek: Float) =
        "Your trend weight is moving about ${kg(trendKgPerWeek)} per week, away from your goal. Your calorie target already accounts for this trend — consistent logging and enough sleep help more than a sudden change."
    override fun coachInsightProteinBody(hitDays: Int, daysLogged: Int) =
        "Protein reached its target on only ${n(hitDays)} of ${n(daysLogged)} logged days. One steady protein source at each meal shrinks that gap."
    override fun coachInsightCardioBody(minutesLogged: Int, minutesTarget: Int) =
        "Logged cardio over the last four weeks is ${n(minutesLogged)} minutes against about ${n(minutesTarget)} planned. Walks count too — it does not have to be a separate session."
    override fun coachInsightRhythmBody(completed: Int, planned: Int) =
        "In the last two weeks you completed ${n(completed)} sessions against a rough rhythm of ${n(planned)}. Short sessions count — keeping the rhythm going is enough."
    override fun coachInsightRecordBody(exercise: String) =
        "“$exercise” just set its best estimated 1RM in the latest session. Keep the same steady progression."
    override val exercisePrefsTitle = "Exercise preferences"
    override val exercisePrefsBody = "Tell the planner never to program this exercise again, or to always substitute another one for it. Your logged history is never deleted."
    override val exerciseExcludeLabel = "Never program again"
    override val exerciseRestoreLabel = "Program it again"
    override val exerciseSubstituteLabel = "Always substitute with:"
    override fun exerciseSubstituteCurrent(name: String) = "Permanent substitute: $name"
    override val exerciseSubstituteClear = "Clear permanent substitute"
    override val exercisePrefsNone = "No permanent exercise preferences yet. Set them from any exercise page."
    override val foodTitle = "Food"
    override val foodNameLabel = "Food name"
    override val foodKcalLabel = "Calories"
    override val foodProteinLabel = "Protein (g)"
    override val addFood = "Add food"
    override val noFoodYet = "No food logged for today yet."
    override val e1rmTitle = "Best lifts (e1RM)"
    override val e1rmEmpty = "After a few sessions, each exercise's best estimated 1RM appears here."
    override val e1rmNote = "Estimated one-rep max from your logged sets; not a tested max."
    override val removeLabel = "Remove"
    override val foodTodayTitle = "Food today"
    override val nutritionSummaryTitle = "Nutrition — last 14 days"
    override fun nutritionSummaryBody(
        daysLogged: Int,
        averageCalories: Int,
        averageProteinG: Int,
        proteinHitDays: Int,
        calorieHitDays: Int,
        calorieTarget: Int,
        proteinTargetG: Int,
    ) = "Logged $daysLogged of the last 14 days. Per logged day: $averageCalories kcal and $averageProteinG g protein (targets: $calorieTarget kcal, $proteinTargetG g). Protein target reached on $proteinHitDays days, calories near target on $calorieHitDays days. Unlogged days are not averaged as zero."
    override fun proteinPerMealBody(grams: Int) =
        "Spread it over about three meals: roughly $grams g protein per meal."
    override fun nutritionAdjustedBody(shiftKcal: Int) =
        "Adjusted from your weight trend and logged food: ${if (shiftKcal > 0) "+" else "−"}${kotlin.math.abs(shiftKcal)} kcal/day versus the starting estimate."
    override val readinessTitle = "Today's check-in"
    override val readinessBody = "Thirty seconds: how you slept, how sore you are, and how much time you actually have. The plan stays the same; today just gets easier or shorter when needed."
    override val readinessSleepLabel = "Sleep last night"
    override val readinessSorenessLabel = "Muscle soreness (1 to 5)"
    override val readinessTimeLabel = "Time available today"
    override val readinessPainLabel = "A joint hurts today?"
    override val readinessPainYes = "Yes"
    override val readinessPainNo = "No"
    override fun durationHM(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h <= 0 -> "${m}m"
            m == 0 -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }
    override fun readinessEasedBody(rirBump: Int) =
        "Short sleep or heavy soreness: finish today's sets with about $rirBump extra rep(s) in reserve (higher RIR). Planned loads stay the same; only today's effort eases."
    override fun readinessShortBody(availableMinutes: Int, plannedMinutes: Int) =
        "Only $availableMinutes min available today against a $plannedMinutes min session: main lifts stay, accessories and core are dropped first."
    override val readinessPainBody = "Hurting joint: choose pain-free variants (swap works in the session) and stop anything sharp."
    override val healthSleepButton = "Last night's sleep from Health Connect"
    override val healthSleepUnavailable = "No sleep found in Health Connect for last night."
    override val cardioTodayTitle = "Cardio today"
    override fun cardioTodayBody(minutes: Int) = "$minutes min of cardio logged today."
    override val cardioAddLabel = "Log cardio"
    override val cardioWeekTitle = "Cardio — last 7 days"
    override fun cardioWeekBody(actualMinutes: Int, targetMinutes: Int) =
        "$actualMinutes of $targetMinutes minutes logged in the last 7 days."
    override val cardioImportButton = "Import exercise from other apps"
    override fun cardioImportedBody(days: Int) = "Imported $days day(s) from Health Connect."
    override val historyEditTitle = "Edit session"
    override val historyDeleteWorkout = "Delete session"
    override val historyDeleteConfirm = "Tap again to delete"
    override val setEditTitle = "Edit set"
    override val setRirLabel = "Effort (RIR)"
    override val deleteSetLabel = "Delete set"
    override val progressionTitle = "Progression"
    override val progressionRepsBody = "This one is bodyweight, so the chart shows total reps per session."
    override fun prHeaviestBody(kg: Float, dateIso: String) =
        "Heaviest set: ${kg(kg)} on ${date(dateIso)}"
    override fun prE1rmBody(kg: Float, dateIso: String) =
        "Best estimated 1RM: ${kg(kg)} on ${date(dateIso)}"
    override val prBadge = "PR"
    override val remindersTitle = "Training reminder"
    override val remindersBody = "On training days a notification arrives around your chosen start time. Timing is approximate and the system may delay it slightly; allow notifications when asked."
    override val remindersChannelName = "Training reminders"
    override fun reminderTitle(focusName: String) = "Time to train: $focusName"
    override val reminderBody = "Your session is ready when you are."
    override val remindersDeniedNote = "Notifications are off for YAL — enable them in Android settings to hear the reminder."
    override val tabLibrary = "Exercises"
    override val allLabel = "All"
    override val libraryTitle = "Exercise Library"
    override val librarySearchHint = "Search by name…"
    override val libraryFavorites = "Favorites"
    override val libraryMyEquipment = "My equipment"
    override val libraryNoResults = "Nothing matches. Clear the filters."
    override fun libraryAllMuscles() = "All muscles"
    override fun kindName(value: app.yal.fit.data.Kind) = when (value) {
        app.yal.fit.data.Kind.STRENGTH -> "Strength"
        app.yal.fit.data.Kind.MOBILITY -> "Mobility"
        app.yal.fit.data.Kind.CONDITIONING -> "Conditioning"
        app.yal.fit.data.Kind.CARDIO -> "Cardio"
    }
    override fun levelName(value: app.yal.fit.data.Level) = when (value) {
        app.yal.fit.data.Level.BEGINNER -> "Beginner"
        app.yal.fit.data.Level.INTERMEDIATE -> "Intermediate"
        app.yal.fit.data.Level.ADVANCED -> "Advanced"
    }
    override val similarTitle = "Similar exercises"
    override val exerciseFavoriteAdd = "Saved to favorites"
    override val exerciseFavoriteRemove = "Removed from favorites"
    override val foodAddLabel = "Add food"
    override val foodNameHint = "Food name…"
    override val kcalLabel = "kcal"
    override val proteinShort = "Protein"
    override val add = "Add"
    override val remove = "Remove"
    override val foodSearchLabel = "Search food"
    override val foodSearchHint = "e.g. rice, eggs…"
    override val foodSearchNote = "Only your search term goes to Open Food Facts; no account, no tracking."
    override val foodSearchEmpty = "No food found."
    override val foodSearchError = "Search failed; check your connection."
    override val foodPer100g = "per 100 g"
    override val searchButton = "Search"
    override val scanBarcodeButton = "Scan barcode"
    override val cameraDenied = "Camera permission is needed to scan a barcode."
    override val scannerHint = "Point the camera at a barcode"
    override val barcodeNotFound = "No food found for this barcode."

    override val profileTitle = "You"
    override val editProfile = "Edit details"
    override val languageLabel = "Language"
    override val bodyModelLabel = "3D body"
    override val bodyModelNote = "Both bodies are modelled; the choice does not change the plan."
    override val methodTitle = "How this works"
    override val licensesTitle = "Licences"
    override val licensesBody = "The 3D exercises and the player come from the talktofit-3d-exercises project under the MIT licence. The font is Vazirmatn under the OFL. The full texts are in the app's licences folder."
    override val disclaimerTitle = "Caution"
    override val disclaimerBody = "This app is an educational tool and not medical, physiotherapy or clinical nutrition advice. If you feel pain, dizziness or unusual breathlessness, stop training."
    override val resetData = "Delete all data"
    override val resetBody = "The plan, history and weights are removed and you start over."
    override val resetConfirm = "Delete everything?"
    override val versionLabel = "Version"
    override val profileSummary = "Details"
    override val saved = "Saved"
    override val backupTitle = "Backup"
    override val backupBody = "All data stays on this phone. To move to a new phone, copy the backup text and paste it on the new phone."
    override val exportButton = "Copy backup text"
    override val importButton = "Restore"
    override val importHint = "Paste backup text here…"
    override val copiedLabel = "Copied"
    override val restoredLabel = "Restored"
    override val invalidBackup = "This backup text is not valid."
    override val restoreReplaceTitle = "Replace your current data?"
    override val restoreReplaceBody = "Your current profile, plan, training history and weights will be replaced by this backup. This cannot be undone."
    override val resyncTitle = "You're behind the plan"
    override fun resyncBody(missed: Int) =
        "$missed planned ${if (missed == 1) "session" else "sessions"} went by untrained. Missed sessions are not owed: nothing is added back. Continuing from today's focus keeps the plan in step with the calendar."
    override val resyncButton = "Continue from today"
    override val fewerDaysTitle = "Try fewer days"
    override fun fewerDaysBody(attended: Int, expected: Int) =
        "In the last three weeks you trained $attended of $expected planned sessions. A plan you can keep beats a full one you keep missing. Your history stays as it is."
    override fun fewerDaysButton(days: Int) = "Switch to $days ${if (days == 1) "day" else "days"} a week"
    override val comebackBody = "Easing back in: sets are reduced this week after your break. Loads still follow your last logged numbers."
    override val exportFileButton = "Save backup file"
    override val importFileButton = "Load from file"
    override val healthTitle = "Health Connect"
    override val healthBody = "With your permission, finished workouts and body weight are written to Health Connect so they also show in your phone's health app. If you also allow reads, YAL can import last night's sleep and exercise from other apps — only when you tap import. Nothing leaves the phone."
    override val healthUnavailable = "Health Connect is not available on this phone."
    override val healthConnect = "Connect and allow"
    override val healthConnected = "Connected; workouts and weight sync, and sleep and other apps' exercise can be imported."
    override val healthDisconnect = "Stop syncing"
    override val healthDenied = "Not allowed. You can grant it later in Health Connect settings."

    override val methodIntro = "This page explains where every number in your plan comes from. Where the evidence is thin, it says so."
    override val sourcesTitle = "Sources"
    override fun sections(): List<ScienceSection> = listOf(
        ScienceSection(
            "How the week is arranged",
            listOf(
                "The number of days comes from the time you really have. With two or three days a full-body split makes more sense; with four, upper and lower; with five or six, push/pull/legs. Two days can still build muscle, each muscle group is just stimulated less often.",
                "Every muscle group is trained at least twice a week, because with equal volume the evidence slightly favours training a muscle twice over once.",
                "The heaviest, most demanding lifts come first in a session and the accessories after. Order changes how tired you feel, not the final result.",
            ),
        ),
        ScienceSection(
            "Volume",
            listOf(
                "Volume means sets taken close to failure. Ten to twenty hard sets per muscle group per week is where most of the benefit shows; below five is clearly too little, and past about twenty-five the cost usually outweighs the return.",
                "In the volume chart, sets of compound lifts are credited to every muscle they involve, so the squat counts toward the glutes. The numbers are not exact, but they are good enough to compare groups.",
            ),
        ),
        ScienceSection(
            "Effort",
            listOf(
                "Take sets to one to three reps before failure (RIR 1 to 3). The difference in growth between RIR 0 and RIR 3 is small, while fatigue and form breakdown climb quickly at RIR 0.",
                "On heavy compound lifts, keep a rep in reserve; on machines and single-joint work, going closer to failure is safer.",
            ),
        ),
        ScienceSection(
            "Tempo and range",
            listOf(
                "Give the lowering at least two seconds and keep the full range. Full range with less weight beats half range with more.",
                "Snapping a joint into lockout or heaving with the body turns an exercise into a different one. If you have to swing, the weight is too heavy.",
            ),
        ),
        ScienceSection(
            "Progressive overload",
            listOf(
                "Double progression: add reps inside the prescribed range, and when every set reaches the top, add a small amount of weight (2.5 kg upper body, 5 kg lower) and start again at the bottom of the range.",
                "The first two weeks are calibration. Choose a weight that leaves about two reps in reserve on the last set. The suggested number is only a starting point.",
            ),
        ),
        ScienceSection(
            "The light week",
            listOf(
                "Every four to six weeks there is a week at half the sets and about 80% of the load. It keeps performance rising in the weeks that follow and gives joints and sleep a chance to catch up.",
                "If sleep is poor, a joint hurts or reps fall off sharply, take the light week early.",
            ),
        ),
        ScienceSection(
            "Cardio",
            listOf(
                "The World Health Organization recommends 150 to 300 minutes of moderate or 75 to 150 minutes of vigorous aerobic activity a week for adults, plus two strength sessions. Your plan translates that into your time and goal.",
                "Too much hard cardio without enough sleep and food slows muscle growth, so for a muscle goal the cardio is short and kept away from leg day.",
            ),
        ),
        ScienceSection(
            "Food",
            listOf(
                "Maintenance calories come from the Mifflin-St Jeor equation and a conservative activity factor. The error of that estimate varies a lot between people; two weeks of weight data beat any formula.",
                "Protein is 1.6 to 2.2 g per kilogram of body weight, towards the top in a deficit and at higher ages. Fat stays above 0.7 g/kg and the rest of the calories are carbohydrate.",
                "For fat loss, a 20% deficit is about half a percent of body weight per week; more than that costs muscle and energy. For muscle gain, a 5 to 10% surplus is enough.",
            ),
        ),
        ScienceSection(
            "What is realistic",
            listOf(
                "Muscle gain slows with training age: a beginner may gain around a kilogram a month, someone with years of training a quarter of that. Women gain upper-body muscle at roughly two thirds of the male rate and are closer to it in the lower body.",
                "After forty the rate falls but does not stop; strength training at an older age is one of the highest-return activities there is.",
                "These ranges are averages. Genetics, sleep, stress and consistency create the difference between two people.",
            ),
        ),
        ScienceSection(
            "Limits",
            listOf(
                "The 3D exercises are built from key poses rather than filmed; fast lifts look a little soft and the changes between phases can look mechanical.",
                "The muscle colours show which muscles work and roughly how hard, not a measurement. This app is educational, not a medical prescription.",
            ),
        ),
    )
    override fun references(): List<Reference> = References.all

    override val loadError = "The exercise library could not be opened. Close and reopen the app."
    override val playerError = "This exercise cannot be drawn on this phone."
    override val retry = "Try again"
}
