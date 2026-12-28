package app.yal.fit.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yal.fit.AppState
import app.yal.fit.data.DayPlan
import app.yal.fit.data.Equip
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.data.ItemRole
import app.yal.fit.data.ProgramItem
import app.yal.fit.data.SetEntry
import app.yal.fit.data.WorkoutLog
import app.yal.fit.domain.Schedule
import app.yal.fit.domain.Science
import app.yal.fit.ui.components.GlassCard
import app.yal.fit.ui.components.HairLine
import app.yal.fit.ui.components.Label
import app.yal.fit.ui.components.NoteBox
import app.yal.fit.ui.components.PrimaryButton
import app.yal.fit.ui.components.Quiet
import app.yal.fit.ui.components.RoundIconButton
import app.yal.fit.ui.components.Tag
import app.yal.fit.ui.components.ThreeDExercise
import app.yal.fit.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun SessionScreen(
    state: AppState,
    dayIndex: Int,
    onClose: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onCalibrate: (String) -> Unit = {},
) {
    val strings = state.strings
    val program = state.data.program ?: return
    val library = state.library ?: return
    val profile = state.data.profile ?: return
    val day = program.days.firstOrNull { it.index == dayIndex } ?: return
    val week = Schedule.weekNumber(program)
    val deload = Schedule.isDeloadWeek(program, week)

    val entries = remember(dayIndex) { mutableStateListOf<SetEntry>() }
    var itemIndex by remember(dayIndex) { mutableIntStateOf(0) }
    var setIndex by remember(dayIndex) { mutableIntStateOf(1) }
    var playing by remember { mutableStateOf(true) }
    var speed by remember { mutableStateOf(1f) }
    var finished by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var restLeft by remember { mutableIntStateOf(0) }
    var resting by remember { mutableStateOf(false) }
    var reps by remember { mutableIntStateOf(8) }
    var weight by remember { mutableStateOf(0f) }
    var rirChoice by remember { mutableIntStateOf(1) }
    val startedAt = remember(dayIndex) { System.currentTimeMillis() }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val item = day.items.getOrNull(itemIndex)
    val info = item?.let { library.find(it.exerciseId) }
    // Deload weeks actually take half the sets (see Science.setsForWeek).
    val effectiveSets = item?.let {
        if (it.role in setOf(ItemRole.MAIN, ItemRole.SECONDARY, ItemRole.ACCESSORY, ItemRole.CORE)) {
            Science.setsForWeek(it.sets, week, profile.experience)
        } else it.sets
    } ?: 0

    // A new movement starts with sensible numbers again.
    LaunchedEffect(itemIndex) {
        val current = day.items.getOrNull(itemIndex) ?: return@LaunchedEffect
        val exercise = library.find(current.exerciseId) ?: return@LaunchedEffect
        playing = true
        setIndex = 1
        reps = current.repLow.coerceAtLeast(1)
        rirChoice = when {
            current.rir <= 0 -> 2
            current.rir <= 2 -> 1
            else -> 0
        }
        weight = suggestWeight(state, exercise, current, profile, week)
    }

    LaunchedEffect(resting) {
        if (!resting) return@LaunchedEffect
        while (restLeft > 0) {
            delay(1000)
            restLeft -= 1
        }
        resting = false
    }

    fun nextItem() {
        if (itemIndex < day.items.lastIndex) {
            itemIndex += 1
            resting = false
            restLeft = 0
        } else {
            finished = true
        }
    }

    fun logSet() {
        val current = item ?: return
        val exercise = info ?: return
        if (current.role == ItemRole.WARMUP || current.role == ItemRole.COOLDOWN || current.role == ItemRole.CARDIO) {
            nextItem()
            return
        }
        val loggedRir = when (rirChoice) {
            0 -> 4
            1 -> 2
            else -> 0
        }
        entries += SetEntry(exercise.id, setIndex, reps, weight, rir = loggedRir)
        // Autoregulation: ground out below the rep floor? Step down now.
        weight = Science.autoregulatedNextWeight(weight, reps, current.repLow, loggedRir, stepFor(exercise))
        if (setIndex < effectiveSets) {
            setIndex += 1
            restLeft = current.restSec
            resting = true
        } else {
            restLeft = 0
            resting = false
            nextItem()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(6.dp))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.Rounded.Close, label = strings.close, onClick = onClose)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(strings.focusName(day.focus), style = MaterialTheme.typography.titleLarge, color = Palette.text)
                Text(
                    strings.weekOf(week, program.weeks) + " · " + strings.exerciseAt((itemIndex + 1).coerceAtMost(day.items.size), day.items.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.textQuiet,
                )
            }
            if (deload) Tag(strings.deloadBadge, Palette.amber)
        }

        if (finished) {
            SummaryCard(
                state = state,
                day = day,
                week = week,
                entries = entries.toList(),
                seconds = ((System.currentTimeMillis() - startedAt) / 1000).toInt(),
                note = note,
                onNote = { note = it },
                onSave = {
                    state.logWorkout(
                        WorkoutLog(
                            id = state.newWorkoutId(),
                            dateIso = Schedule.iso(Schedule.today()),
                            dayIndex = day.index,
                            week = week,
                            seconds = ((System.currentTimeMillis() - startedAt) / 1000).toInt(),
                            sets = entries.toList(),
                            note = note,
                        ),
                    )
                    onClose()
                },
            )
            return@Column
        }

        if (item == null || info == null) {
            Quiet(strings.loadError)
            return@Column
        }

        // --- the body, live
        Box(Modifier.fillMaxWidth().height(320.dp)) {
            ThreeDExercise(
                info = info,
                state = state,
                sex = state.data.bodyModel,
                modifier = Modifier.fillMaxSize(),
                playing = playing,
                speed = speed,
                onError = { },
                overlay = {
                    Row(
                        Modifier.align(Alignment.TopStart),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Tag(strings.threeD, Palette.mint)
                        Tag(strings.roleName(item.role), Palette.azure)
                    }
                    Row(
                        Modifier.align(Alignment.BottomEnd),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RoundIconButton(
                            icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            label = if (playing) strings.pause else strings.play,
                            onClick = { playing = !playing },
                        )
                        RoundIconButton(
                            icon = Icons.Rounded.PlayArrow,
                            label = strings.speedLabel,
                            selected = speed < 1f,
                            onClick = { speed = if (speed < 1f) 1f else 0.5f },
                        )
                    }
                },
            )
        }

        // --- the movement
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    info.name.of(strings.lang),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Palette.text,
                )
                Text(
                    strings.prescription(item.copy(sets = effectiveSets), info.isometric) + " · " + strings.restOf(item.restSec),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.textSoft,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag(strings.roleName(item.role), Palette.lilac)
                Tag(
                    strings.openIn3d,
                    Palette.mint,
                    Modifier.clickable(onClickLabel = strings.openIn3d) { onOpenExercise(info.id) },
                )
            }
        }

        GlassCard(padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            info.cues.of(strings.lang).take(2).forEach { cue ->
                Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.padding(top = 8.dp).size(5.dp).clip(CircleShape).background(Palette.mint))
                    Text(cue, style = MaterialTheme.typography.bodySmall, color = Palette.textSoft)
                }
            }
            if (info.isometric) {
                Spacer(Modifier.height(6.dp))
                NoteBox(strings.isometricHint, accent = Palette.azure)
            }
            if (info.unilateral && item.role != ItemRole.WARMUP && item.role != ItemRole.COOLDOWN) {
                Spacer(Modifier.height(6.dp))
                Text(strings.unilateralHint, style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
            }
            val done = entries.filter { it.exerciseId == info.id }
            if (done.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                HairLine()
                Spacer(Modifier.height(8.dp))
                done.forEach { entry ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(
                            strings.setOf(entry.setIndex, effectiveSets),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.textQuiet,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${strings.repsExact(entry.reps)} × ${strings.kg(entry.weightKg)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Palette.mint,
                        )
                    }
                }
            }
        }

        // --- logging
        if (item.role == ItemRole.WARMUP || item.role == ItemRole.COOLDOWN) {
            PrimaryButton(strings.next, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Check, onClick = { nextItem() })
            Text(
                strings.warmupHint,
                style = MaterialTheme.typography.labelSmall,
                color = Palette.textQuiet,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        } else if (item.role == ItemRole.CARDIO) {
            GlassCard(padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Text(strings.cardioBlock, style = MaterialTheme.typography.titleMedium, color = Palette.text)
                Spacer(Modifier.height(4.dp))
                Quiet(strings.minutes(item.minutes))
            }
            PrimaryButton(strings.done, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Check, onClick = { nextItem() })
        } else {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        strings.setOf(setIndex, effectiveSets),
                        style = MaterialTheme.typography.titleMedium,
                        color = Palette.text,
                    )
                    Spacer(Modifier.weight(1f))
                    Tag(strings.rir(item.rir), Palette.amber)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Stepper(
                        label = strings.repsLabel,
                        value = strings.n(reps),
                        modifier = Modifier.weight(1f),
                        onMinus = { if (reps > 1) reps -= 1 },
                        onPlus = { reps += 1 },
                    )
                    val suggestion = Science.startingLoad(info, profile, item.repLow, item.rir)
                    if (suggestion.bodyweight) {
                        Column(Modifier.weight(1f)) {
                            Label(strings.weightHint)
                            Spacer(Modifier.height(6.dp))
                            Text(strings.kgLabel + " —", style = MaterialTheme.typography.titleMedium, color = Palette.textQuiet)
                            Spacer(Modifier.height(4.dp))
                            Text(strings.bodyweightHint, style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
                        }
                    } else {
                        Stepper(
                            label = if (suggestion.perHand) "${strings.weightHint} (${strings.perHandHint})" else strings.weightHint,
                            value = strings.kg(weight),
                            modifier = Modifier.weight(1f),
                            onMinus = { weight = (weight - stepFor(info)).coerceAtLeast(0f) },
                            onPlus = { weight += stepFor(info) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { index ->
                        val selected = rirChoice == index
                        Row(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) Palette.amber.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.04f))
                                .border(
                                    1.dp,
                                    if (selected) Palette.amber.copy(alpha = 0.55f) else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(14.dp),
                                )
                                .padding(vertical = 8.dp)
                                .clickable { rirChoice = index },
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                listOf(strings.n(4), strings.n(2), strings.n(0))[index],
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) Palette.amber else Palette.textQuiet,
                            )
                        }
                    }
                }
                Text(
                    strings.howHardTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.textQuiet,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    strings.logSet,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.Check,
                    onClick = { logSet() },
                )
                val start = Science.startingLoad(info, profile, item.repLow, item.rir)
                if (!start.bodyweight && setIndex == 1 && entries.none { it.exerciseId == info.id }) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${strings.startingLoadHint}: ${strings.kgRange(start.kgLow, start.kgHigh)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.textQuiet,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(strings.progressionHint, style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
                if (state.calibrationFor(info.id) == null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Palette.azure.copy(alpha = 0.10f))
                            .clickable(onClickLabel = strings.calibrateStart) { onCalibrate(info.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            strings.calibrateStart,
                            style = MaterialTheme.typography.labelMedium,
                            color = Palette.azure,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            strings.calibrateBody,
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.textQuiet,
                            maxLines = 2,
                            modifier = Modifier.weight(2f),
                        )
                    }
                }
            }
        }

        // --- rest
        AnimatedVisibility(visible = resting) {
            GlassCard(tint = Palette.azure.copy(alpha = 0.10f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Label(strings.restTitle)
                        Text(
                            strings.restLeft(restLeft),
                            style = MaterialTheme.typography.displayMedium,
                            color = Palette.azure,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(strings.addTenSeconds) { restLeft += 10 }
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
                                .clickable {
                                    resting = false
                                    restLeft = 0
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(strings.skipRest, style = MaterialTheme.typography.labelMedium, color = Palette.textSoft)
                        }
                    }
                }
            }
        }

        // --- move around the session
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (itemIndex > 0) {
                Row(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.05f))
                        .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                        .padding(vertical = 12.dp)
                        .clickable(onClickLabel = strings.back) {
                            if (itemIndex > 0) {
                                itemIndex -= 1
                                resting = false
                            }
                        },
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(strings.back, style = MaterialTheme.typography.labelMedium, color = Palette.textSoft)
                }
            }
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.05f))
                    .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                    .padding(vertical = 12.dp)
                    .clickable(onClickLabel = strings.finishWorkout) { finished = true },
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(strings.finishWorkout, style = MaterialTheme.typography.labelMedium, color = Palette.textSoft)
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun Stepper(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Column(modifier) {
        Label(label)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton(Icons.Rounded.Remove, onMinus)
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall,
                color = Palette.text,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            StepButton(Icons.Rounded.Add, onPlus)
        }
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.07f))
            .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.14f), CircleShape)
            .clickableStep(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Palette.text, modifier = Modifier.size(18.dp))
    }
}

private fun Modifier.clickableStep(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

private fun stepFor(info: ExerciseInfo): Float = when {
    info.equipment.contains(Equip.BARBELL) || info.equipment.contains(Equip.EZ_BAR) -> 2.5f
    info.equipment.contains(Equip.DUMBBELL) -> 2f
    else -> 2.5f
}

/**
 * The number the first set starts on: double progression from the last
 * session (see Science.nextWeight), then calibration, then the formula
 * estimate. Deload weeks suggest 80% of the result.
 */
private fun suggestWeight(
    state: AppState,
    info: ExerciseInfo,
    item: ProgramItem,
    profile: app.yal.fit.data.UserProfile,
    week: Int,
): Float {
    val start = Science.startingLoad(info, profile, item.repLow, item.rir)
    if (start.bodyweight) return 0f
    val deload = Science.isDeload(week, profile.experience)
    val step = stepFor(info)
    val lastLog = state.data.workouts.asReversed()
        .firstOrNull { log -> log.sets.any { it.exerciseId == info.id && it.weightKg > 0f } }
    val lastSession = lastLog?.sets?.filter { it.exerciseId == info.id } ?: emptyList()
    val daysSinceLast = lastLog?.let { log ->
        runCatching {
            val then = java.time.LocalDate.parse(log.dateIso)
            java.time.temporal.ChronoUnit.DAYS.between(then, java.time.LocalDate.now()).toInt().coerceAtLeast(0)
        }.getOrNull()
    }
    val progressed = Science.nextWeight(lastSession, item.repLow, item.repHigh, item.rir, step, deload, daysSinceLast)
    if (progressed != null) return progressed
    val calibrated = state.calibrationFor(info.id)
    if (calibrated != null && calibrated.weightKg > 0f) {
        return if (deload) (calibrated.weightKg * 0.95f / step).roundToInt() * step else calibrated.weightKg
    }
    return if (deload) (start.kg * 0.95f / step).roundToInt() * step else start.kg
}

@Composable
private fun SummaryCard(
    state: AppState,
    day: DayPlan,
    week: Int,
    entries: List<SetEntry>,
    seconds: Int,
    note: String,
    onNote: (String) -> Unit,
    onSave: () -> Unit,
) {
    val strings = state.strings
    val volume = entries.sumOf { (it.weightKg * it.reps).toDouble() }.roundToInt()
    GlassCard {
        Text(strings.summaryTitle, style = MaterialTheme.typography.headlineMedium, color = Palette.text)
        Text(
            strings.focusName(day.focus) + " · " + strings.weekOf(week, state.data.program?.weeks ?: 12),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.textSoft,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryStat(strings.summaryDuration, strings.minutes(seconds / 60), Modifier.weight(1f))
            SummaryStat(strings.summarySets, strings.n(entries.size), Modifier.weight(1f))
            SummaryStat(strings.summaryVolume, "${strings.n(volume)} ${strings.kgLabel}", Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Label(strings.noteLabel)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.05f))
                .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                .padding(14.dp),
        ) {
            if (note.isEmpty()) {
                Text(strings.noteHint, style = MaterialTheme.typography.bodySmall, color = Palette.textQuiet)
            }
            BasicTextField(
                value = note,
                onValueChange = onNote,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Palette.text),
                cursorBrush = SolidColor(Palette.mint),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(strings.finishBody, style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
        Spacer(Modifier.height(14.dp))
        PrimaryButton(strings.finishWorkout, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Check, onClick = onSave)
    }
}

@Composable
private fun SummaryStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.05f))
            .padding(12.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = Palette.mint)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
    }
}
