package app.yal.fit.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.yal.fit.AppState
import app.yal.fit.data.BodyType
import app.yal.fit.data.EquipmentAccess
import app.yal.fit.data.Experience
import app.yal.fit.data.Goal
import app.yal.fit.data.Lang
import app.yal.fit.data.Limitation
import app.yal.fit.data.Screening
import app.yal.fit.data.ScreeningAnswer
import app.yal.fit.data.Sex
import app.yal.fit.data.UserProfile
import app.yal.fit.ui.components.ChoiceTile
import app.yal.fit.ui.components.GlassCard
import app.yal.fit.ui.components.HairLine
import app.yal.fit.ui.components.NoteBox
import app.yal.fit.ui.components.NumericField
import app.yal.fit.i18n.Strings
import app.yal.fit.ui.components.PrimaryButton
import app.yal.fit.ui.components.Quiet
import app.yal.fit.ui.components.RoundIconButton
import app.yal.fit.domain.Schedule
import app.yal.fit.domain.ScreeningLogic
import app.yal.fit.domain.ScreeningOutcome
import app.yal.fit.domain.effectiveTrainingDays
import app.yal.fit.ui.components.ScheduleEditor
import app.yal.fit.ui.components.SecondaryButton
import app.yal.fit.ui.theme.Palette

private const val STEP_INTRO = 0
private const val STEP_LANGUAGE = 1
private const val STEP_ABOUT = 2
private const val STEP_BODY = 3
private const val STEP_HISTORY = 4
private const val STEP_GOAL = 5
private const val STEP_TIME = 6
private const val STEP_LIMITS = 7
// Public on purpose: AppRoot deep-links here for the health-check prompt.
const val STEP_SCREENING = 8
private const val STEP_REVIEW = 9

@Composable
fun OnboardingScreen(
    state: AppState,
    initial: UserProfile?,
    editing: Boolean,
    initialStep: Int? = null,
    onDone: (UserProfile) -> Unit,
    onCancel: () -> Unit = {},
) {
    val strings = state.strings
    val firstStep = if (editing) STEP_ABOUT else STEP_INTRO
    val lastStep = if (editing) STEP_SCREENING else STEP_REVIEW

    var step by remember { mutableIntStateOf((initialStep ?: firstStep).coerceIn(firstStep, lastStep)) }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var age by remember { mutableIntStateOf(initial?.age ?: 30) }
    var sex by remember { mutableStateOf(initial?.sex ?: Sex.MALE) }
    var height by remember { mutableIntStateOf(initial?.heightCm ?: 175) }
    var weight by remember { mutableStateOf(initial?.weightKg ?: 75f) }
    var body by remember { mutableStateOf(initial?.bodyType ?: BodyType.UNSURE) }
    var experience by remember { mutableStateOf(initial?.experience ?: Experience.BEGINNER) }
    var goal by remember { mutableStateOf(initial?.goal ?: Goal.MUSCLE) }
    var trainDays by remember { mutableStateOf(initial?.effectiveTrainingDays() ?: listOf(0, 2, 4)) }
    var trainTimes by remember { mutableStateOf(initial?.trainingTimeByDay ?: emptyMap<Int, Int>()) }
    var minutes by remember { mutableIntStateOf((initial?.minutesPerSession ?: 45).coerceIn(30, 90)) }
    var equipment by remember { mutableStateOf(initial?.equipment ?: EquipmentAccess.GYM) }
    var limitations by remember { mutableStateOf(initial?.limitations ?: emptyList()) }
    var accepted by remember { mutableStateOf(editing) }
    var screeningAnswers by remember {
        mutableStateOf(initial?.screening?.answers ?: emptyMap<String, ScreeningAnswer>())
    }


    fun profile() = UserProfile(
        name = name.trim(),
        age = age,
        sex = sex,
        heightCm = height,
        weightKg = weight,
        bodyType = body,
        experience = experience,
        goal = goal,
        daysPerWeek = trainDays.size,
        trainingDays = trainDays,
        trainingTimeByDay = trainTimes,
        minutesPerSession = minutes,
        equipment = equipment,
        limitations = limitations,
        createdAt = initial?.createdAt ?: 0L,
        screening = Screening(screeningAnswers, Schedule.iso(Schedule.today())),
        // Permanent preferences live on the stored profile, not in this
        // wizard: carry them over so editing the profile can never
        // silently forget the user's exclusions and substitutes.
        excludedExerciseIds = initial?.excludedExerciseIds ?: emptyList(),
        exerciseSubstitutes = initial?.exerciseSubstitutes ?: emptyMap(),
    )

    fun goNext() {
        if (step >= lastStep) {
            onDone(profile())
        } else {
            step += 1
        }
    }

    fun goBack() {
        if (step <= firstStep) {
            if (editing) onCancel()
        } else {
            step -= 1
        }
    }

    // System back walks the wizard backwards instead of dumping the user
    // out of the app mid-setup with everything lost. On the first-run
    // intro the handler stays disabled, so back exits as usual.
    BackHandler(enabled = editing || step > firstStep) {
        if (step > firstStep) goBack() else onCancel()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        // --- top
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // No close affordance on the first-run intro: there is
                // nowhere to cancel to yet, and a dead button is worse
                // than none.
                if (editing || step > firstStep) {
                    RoundIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        label = strings.back,
                        onClick = { goBack() },
                    )
                    Spacer(Modifier.width(14.dp))
                }
                Text(
                    if (editing) {
                        strings.editProfile
                    } else {
                        strings.stepOfTemplate(step - firstStep + 1, lastStep - firstStep + 1)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.textQuiet,
                    modifier = Modifier.weight(1f),
                )
                if (editing) {
                    SecondaryButton(strings.cancel, onClick = onCancel)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (index in firstStep..lastStep) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (index <= step) Palette.mint else Palette.strokeSoft),
                    )
                }
            }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (step) {
                STEP_INTRO -> {
                    Text(strings.introTitle, style = MaterialTheme.typography.displaySmall, color = Palette.text)
                    Quiet(strings.introBody)
                    listOf(strings.introPointOne, strings.introPointTwo, strings.introPointThree).forEach { point ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                Modifier
                                    .padding(top = 7.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Palette.mint),
                            )
                            Text(point, style = MaterialTheme.typography.bodyMedium, color = Palette.textSoft)
                        }
                    }
                    NoteBox(strings.disclaimerBody, accent = Palette.azure)
                    Text(strings.creatorCredit, style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
                }

                STEP_LANGUAGE -> {
                    StepHeader(strings.languageTitle, strings.languageBody)
                    ChoiceTile(
                        title = "فارسی",
                        note = "راست‌به‌چپ",
                        selected = strings.lang == Lang.FA,
                    ) { state.setLang(Lang.FA) }
                    ChoiceTile(
                        title = "English",
                        note = "Left to right",
                        selected = strings.lang == Lang.EN,
                    ) { state.setLang(Lang.EN) }
                }

                STEP_ABOUT -> {
                    StepHeader(strings.aboutYouTitle, strings.aboutYouBody)
                    GlassCard(padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                        Text(strings.nameLabel, style = MaterialTheme.typography.labelMedium, color = Palette.textQuiet)
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Palette.fillFaint)
                                .border(1.dp, Palette.strokeSoft, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            if (name.isEmpty()) {
                                Text(strings.nameHint, style = MaterialTheme.typography.bodyMedium, color = Palette.textQuiet)
                            }
                            BasicTextField(
                                value = name,
                                onValueChange = { if (it.length <= 24) name = it },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Palette.text),
                                cursorBrush = SolidColor(Palette.mint),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (option in listOf(Sex.MALE, Sex.FEMALE)) {
                            ChoiceTile(
                                title = strings.sexName(option),
                                selected = sex == option,
                                modifier = Modifier.weight(1f),
                            ) { sex = option }
                        }
                    }
                    NumberRow(strings.ageLabel, age, 14, 80, 1, strings.n(age)) { age = it }
                    EditableNumberRow(strings, strings.heightLabel, height.toFloat(), 140f, 210f, 1f, 0, strings.cmLabel) { height = it.toInt() }
                    EditableNumberRow(strings, strings.weightLabel, weight, 40f, 200f, 0.5f, 1, strings.kgLabel) { weight = it }
                }

                STEP_BODY -> {
                    StepHeader(strings.bodyTitle, strings.bodyBody)
                    BodyType.entries.forEach { type ->
                        ChoiceTile(
                            title = strings.bodyTypeName(type),
                            note = strings.bodyTypeNote(type),
                            selected = body == type,
                        ) { body = type }
                    }
                    NoteBox(strings.bodyDisclaimer, accent = Palette.amber)
                }

                STEP_HISTORY -> {
                    StepHeader(strings.trainingTitle, strings.trainingBody)
                    Experience.entries.forEach { level ->
                        ChoiceTile(
                            title = strings.experienceName(level),
                            note = strings.experienceNote(level),
                            selected = experience == level,
                        ) { experience = level }
                    }
                }

                STEP_GOAL -> {
                    StepHeader(strings.goalTitle, strings.goalBody)
                    Goal.entries.forEach { option ->
                        ChoiceTile(
                            title = strings.goalName(option),
                            note = strings.goalNote(option),
                            selected = goal == option,
                        ) { goal = option }
                    }
                }

                STEP_TIME -> {
                    StepHeader(strings.timeTitle, strings.timeBody)
                    Text(strings.scheduleTitle, style = MaterialTheme.typography.titleMedium, color = Palette.text)
                    Quiet(strings.scheduleBody)
                    ScheduleEditor(strings, trainDays, trainTimes) { chosen, times ->
                        trainDays = chosen
                        trainTimes = times
                    }
                    NumberRow(strings.minutesLabel, minutes, 30, 90, 5, strings.minutes(minutes)) { minutes = it }
                    Spacer(Modifier.height(4.dp))
                    Text(strings.equipmentLabel, style = MaterialTheme.typography.titleMedium, color = Palette.text)
                    Quiet(strings.equipmentBody)
                    EquipmentAccess.entries.forEach { option ->
                        ChoiceTile(
                            title = strings.equipmentName(option),
                            note = strings.equipmentNote(option),
                            selected = equipment == option,
                        ) { equipment = option }
                    }
                }

                STEP_LIMITS -> {
                    StepHeader(strings.limitsTitle, strings.limitsBody)
                    LimitationGrid(
                        selected = limitations,
                        machine = strings.noneLabel,
                        nameOf = { strings.limitationName(it) },
                    ) { limitations = it }
                    NoteBox(strings.safetyBody, accent = Palette.azure)
                }

                STEP_SCREENING -> {
                    StepHeader(strings.screeningTitle, strings.screeningIntro)
                    // Original questions in this app's own words, following the
                    // general structure of established pre-participation
                    // screening: general health questions, and any answer
                    // other than a clear "no" points to professional advice
                    // before hard training (never to a diagnosis).
                    val questionTexts = listOf(
                        strings.screeningQHeart,
                        strings.screeningQChest,
                        strings.screeningQDizzy,
                        strings.screeningQJoints,
                        strings.screeningQMeds,
                        strings.screeningQOther,
                    )
                    ScreeningLogic.questionIds.forEachIndexed { index, id ->
                        GlassCard(padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                            Text(
                                questionTexts[index],
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.textSoft,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val answer = screeningAnswers[id]
                                Pill(strings.screeningNo, answer == ScreeningAnswer.NO) {
                                    screeningAnswers = screeningAnswers + (id to ScreeningAnswer.NO)
                                }
                                Pill(strings.screeningUnsure, answer == ScreeningAnswer.NOT_SURE) {
                                    screeningAnswers = screeningAnswers + (id to ScreeningAnswer.NOT_SURE)
                                }
                                Pill(strings.screeningYes, answer == ScreeningAnswer.YES) {
                                    screeningAnswers = screeningAnswers + (id to ScreeningAnswer.YES)
                                }
                            }
                        }
                    }
                    when (ScreeningLogic.outcome(Screening(screeningAnswers))) {
                        ScreeningOutcome.SEEK_ADVICE ->
                            NoteBox(strings.screeningAdviceNote, accent = Palette.amber)
                        ScreeningOutcome.READY ->
                            NoteBox(strings.screeningReadyNote, accent = Palette.azure)
                        ScreeningOutcome.NOT_COMPLETED -> Unit
                    }
                }

                STEP_REVIEW -> {
                    StepHeader(strings.reviewTitle, strings.reviewBody)
                    GlassCard(padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                        ReviewRow(strings.nameLabel, name.ifBlank { "—" })
                        ReviewRow(strings.ageLabel, strings.n(age))
                        ReviewRow(strings.sexLabel, strings.sexName(sex))
                        ReviewRow(strings.heightLabel, strings.n(height))
                        ReviewRow(strings.weightLabel, strings.kg(weight))
                        ReviewRow(strings.bodyTitle, strings.bodyTypeName(body))
                        ReviewRow(strings.trainingTitle, strings.experienceName(experience))
                        ReviewRow(strings.goalTitle, strings.goalName(goal))
                        ReviewRow(
                            strings.scheduleTitle,
                            trainDays.sorted().joinToString(" · ") { offset ->
                                strings.weekdayShort(offset) + " " +
                                    strings.clock(trainTimes[offset] ?: Schedule.DEFAULT_TIME_MINUTES)
                            },
                        )
                        ReviewRow(strings.minutesLabel, strings.minutes(minutes))
                        ReviewRow(strings.equipmentLabel, strings.equipmentName(equipment))
                        ReviewRow(
                            strings.screeningTitle,
                            if (ScreeningLogic.outcome(Screening(screeningAnswers)) == ScreeningOutcome.SEEK_ADVICE) {
                                strings.screeningOutcomeAdvice
                            } else {
                                strings.screeningOutcomeReady
                            },
                        )
                        ReviewRow(
                            strings.limitsTitle,
                            if (limitations.isEmpty()) strings.noneLabel
                            else limitations.joinToString(" · ") { strings.limitationName(it) },
                        )
                    }
                    GlassCard {
                        Text(strings.safetyTitle, style = MaterialTheme.typography.titleMedium, color = Palette.text)
                        Spacer(Modifier.height(6.dp))
                        Quiet(strings.safetyBody)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(if (accepted) Palette.mint.copy(alpha = 0.20f) else Palette.fillSoft)
                                    .border(1.dp, if (accepted) Palette.mint else Palette.strokeSoft, CircleShape)
                                    .toggle {
                                        accepted = !accepted
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (accepted) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Palette.mint, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(
                                strings.safetyAccept,
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.textSoft,
                                modifier = Modifier.toggle { accepted = !accepted },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // --- bottom
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (step > firstStep) {
                SecondaryButton(strings.back, modifier = Modifier.weight(0.4f), onClick = { goBack() })
            }
            PrimaryButton(
                text = when {
                    editing && step >= lastStep -> strings.save
                    step == STEP_INTRO -> strings.startSetup
                    step >= lastStep -> strings.buildPlan
                    else -> strings.next
                },
                modifier = Modifier.weight(1f),
                enabled = if (step == STEP_SCREENING) {
                    ScreeningLogic.isComplete(Screening(screeningAnswers))
                } else {
                    !(step >= lastStep && !accepted)
                },
                onClick = { goNext() },
            )
        }
    }
}

@Composable
private fun StepHeader(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Palette.text)
        Quiet(body)
    }
}

@Composable
private fun NumberRow(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    display: String,
    onChange: (Int) -> Unit,
) {
    GlassCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.textSoft, modifier = Modifier.weight(1f))
            MiniRound(Icons.Rounded.Remove) { if (value - step >= min) onChange(value - step) }
            Text(
                display,
                style = MaterialTheme.typography.titleLarge,
                color = Palette.text,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(74.dp),
            )
            MiniRound(Icons.Rounded.Add) { if (value + step <= max) onChange(value + step) }
        }
    }
}

/**
 * A measurement the person can either count with +/- or type with the
 * number keyboard (see [NumericField]). Used for height and weight.
 */
@Composable
private fun EditableNumberRow(
    strings: Strings,
    label: String,
    value: Float,
    min: Float,
    max: Float,
    step: Float,
    decimals: Int,
    unit: String,
    onChange: (Float) -> Unit,
) {
    fun format(v: Float) = strings.n(v, if (decimals == 0 || v % 1f == 0f) 0 else decimals)
    GlassCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.textSoft, modifier = Modifier.weight(1f))
            MiniRound(Icons.Rounded.Remove) { if (value - step >= min) onChange(value - step) }
            Spacer(Modifier.width(8.dp))
            NumericField(
                value = value,
                min = min,
                max = max,
                decimals = decimals,
                format = { v -> format(v) },
                onValue = onChange,
            )
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(unit, style = MaterialTheme.typography.labelMedium, color = Palette.textQuiet)
            }
            Spacer(Modifier.width(8.dp))
            MiniRound(Icons.Rounded.Add) { if (value + step <= max) onChange(value + step) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LimitationGrid(
    selected: List<Limitation>,
    machine: String,
    nameOf: (Limitation) -> String,
    onChange: (List<Limitation>) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill(
            label = machine,
            selected = selected.isEmpty(),
        ) { onChange(emptyList()) }
        Limitation.entries.forEach { limit ->
            Pill(
                label = nameOf(limit),
                selected = limit in selected,
            ) {
                onChange(
                    if (limit in selected) selected - limit else selected + limit,
                )
            }
        }
    }
}

@Composable
private fun Pill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Palette.mint.copy(alpha = 0.18f) else Palette.fillFaint)
            .border(
                1.dp,
                if (selected) Palette.mint.copy(alpha = 0.55f) else Palette.strokeSoft,
                RoundedCornerShape(50),
            )
            .toggle(onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Palette.mint else Palette.textSoft,
        )
    }
}

@Composable
private fun MiniRound(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Palette.strokeSoft)
            .border(1.dp, Palette.strokeSoft, CircleShape)
            .toggle(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Palette.text, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ReviewRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.textQuiet, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Palette.text)
    }
}


private fun Modifier.toggle(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

@Composable
fun EditProfileScreen(state: AppState, onDone: () -> Unit, onCancel: () -> Unit, startStep: Int? = null) {
    OnboardingScreen(
        state = state,
        initial = state.data.profile,
        editing = true,
        initialStep = startStep,
        onDone = { profile ->
            state.updateProfile(profile)
            onDone()
        },
        onCancel = onCancel,
    )
}
