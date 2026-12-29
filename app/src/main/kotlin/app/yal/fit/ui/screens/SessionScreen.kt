package app.yal.fit.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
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
import app.yal.fit.data.ActiveSession
import app.yal.fit.data.DayPlan
import app.yal.fit.data.Equip
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.data.ItemRole
import app.yal.fit.data.ProgramItem
import app.yal.fit.data.SetEntry
import app.yal.fit.data.draftDurationMs
import app.yal.fit.data.WorkoutLog
import app.yal.fit.domain.Schedule
import app.yal.fit.domain.Science
import app.yal.fit.domain.ScreeningLogic
import app.yal.fit.domain.forPlanning
import app.yal.fit.ui.components.GlassCard
import app.yal.fit.ui.components.HairLine
import app.yal.fit.ui.components.Label
import app.yal.fit.ui.components.NoteBox
import app.yal.fit.ui.components.PrimaryButton
import app.yal.fit.ui.components.SecondaryButton
import app.yal.fit.ui.components.Quiet
import app.yal.fit.ui.components.RoundIconButton
import app.yal.fit.ui.components.Tag
import app.yal.fit.ui.components.ThreeDExercise
import app.yal.fit.ui.theme.Palette
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
    // The block rhythm counts training weeks completed, not calendar weeks:
    // a holiday does not silently consume the build phase or trigger a deload.
    val week = Schedule.effectiveWeekNumber(program, state.data.workouts)
    val deload = Schedule.isDeloadWeek(program, week, state.data.workouts, state.data.skippedSessions)

    // A persisted draft for this day restores the session exactly where it
    // left off — logged sets, skipped exercises, substitutes, position,
    // note and active time — across navigation and process death.
    val savedDraft = state.data.activeSession?.takeIf { it.dayIndex == dayIndex }
    val entries = remember(dayIndex) {
        mutableStateListOf<SetEntry>().apply { savedDraft?.entries?.forEach { add(it) } }
    }
    val skippedExercises = remember(dayIndex) {
        mutableStateListOf<String>().apply { savedDraft?.skippedExerciseIds?.forEach { add(it) } }
    }
    // One-tap substitutes for today's session only (machine busy, joint
    // complaining); the fixed plan is never rewritten mid-workout.
    val swapOverrides = remember(dayIndex) {
        mutableStateMapOf<Int, String>().apply {
            savedDraft?.swapOverrides?.forEach { (at, id) -> put(at, id) }
        }
    }
    var showSwap by remember(dayIndex) { mutableStateOf(false) }
    var itemIndex by remember(dayIndex) { mutableIntStateOf(savedDraft?.itemIndex ?: 0) }
    var setIndex by remember(dayIndex) { mutableIntStateOf(1) }
    var playing by remember { mutableStateOf(true) }
    var speed by remember { mutableStateOf(1f) }
    var finished by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(savedDraft?.note ?: "") }
    var restLeft by remember { mutableIntStateOf(0) }
    var resting by remember { mutableStateOf(false) }
    var reps by remember { mutableIntStateOf(8) }
    var weight by remember { mutableStateOf(0f) }
    var rirChoice by remember { mutableIntStateOf(1) }
    val startedAt = remember(dayIndex) { System.currentTimeMillis() }

    /**
     * Writes the whole in-progress session through to disk on every change,
     * so a completed set is durable the moment it is logged. Timing fields
     * are merged by AppState (banked time and the running segment survive
     * these saves untouched).
     */
    fun persistDraft(noteText: String = note) {
        state.saveActiveSession(
            ActiveSession(
                dayIndex = dayIndex,
                entries = entries.toList(),
                skippedExerciseIds = skippedExercises.toList(),
                swapOverrides = swapOverrides.toMap(),
                itemIndex = itemIndex,
                note = noteText,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    /**
     * Active training time only: banked segments plus the currently running
     * one. Paused or away time never counts toward the workout duration.
     */
    fun sessionSeconds(): Int {
        val draft = state.data.activeSession?.takeIf { it.dayIndex == dayIndex }
        val ms = draft?.let { draftDurationMs(it, System.currentTimeMillis()) }
            ?: (System.currentTimeMillis() - startedAt)
        return (ms / 1000).toInt().coerceAtLeast(0)
    }

    // Create the draft on entry (and restart its timer segment after a
    // pause), then keep the saved position in sync as the session moves.
    LaunchedEffect(itemIndex) { persistDraft() }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            // Leaving the workout banks its active time; time away from
            // this screen is never counted as training time.
            state.pauseDraftSegment()
        }
    }
    // Returning after the app was backgrounded (MainActivity banks the
    // segment on pause) restarts the running segment via the draft merge,
    // so away time never counts and resumed training counts from return.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) persistDraft()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Today's readiness check-in (Phase 5): poor sleep/soreness eases the
    // target RIR, and short-on-time drops optional items first (the
    // Planner's drop order). Derived from today's entry on every
    // recomposition, so a resumed draft — same day, same entry — lands on
    // the same item list.
    val readinessEntry = state.data.readinessEntries.firstOrNull { it.dateIso == Schedule.iso(Schedule.today()) }
    val readiness = Science.readinessAdvice(readinessEntry, day.minutes)
    val availableMinutes = readinessEntry?.availableMinutes
    val sessionItems = if (readiness?.shortOnTime == true && availableMinutes != null) {
        Science.shortSessionItems(day.items, availableMinutes)
    } else {
        day.items
    }
    // A draft can outlive the item list it was started on (readiness edited
    // while the draft sits on Today, or the plan rebuilt from Profile):
    // never sit past the end of the list it would resume into.
    LaunchedEffect(sessionItems.size) {
        if (itemIndex > sessionItems.lastIndex) {
            itemIndex = sessionItems.lastIndex.coerceAtLeast(0)
        }
    }

    val baseItem = sessionItems.getOrNull(itemIndex)
    val item = baseItem?.let { base ->
        val swapped = swapOverrides[itemIndex]?.let { base.copy(exerciseId = it) } ?: base
        val bump = readiness?.rirBump ?: 0
        if (bump > 0 && swapped.role in setOf(ItemRole.MAIN, ItemRole.SECONDARY, ItemRole.ACCESSORY, ItemRole.CORE)) {
            swapped.copy(rir = minOf(4, swapped.rir + bump))
        } else {
            swapped
        }
    }
    val info = item?.let { library.find(it.exerciseId) }
    fun effSetsOf(it: ProgramItem): Int =
        if (it.role in setOf(ItemRole.MAIN, ItemRole.SECONDARY, ItemRole.ACCESSORY, ItemRole.CORE)) {
            Science.setsForWeek(it.sets, week, profile.experience, state.data.workouts, state.data.skippedSessions)
        } else it.sets
    // Deload weeks actually take half the sets (see Science.setsForWeek).
    val effectiveSets = item?.let { effSetsOf(it) } ?: 0

    // Cardio minutes actually done (Phase 5): the stepper starts at the
    // planned minutes; completing the block logs what was really done —
    // once per card visit, so Back-and-return never double-logs — and
    // only then moves on. Logged immediately, like a set, so the minutes
    // survive even if the rest of the session is abandoned.
    val cardioLoggedAt = remember(dayIndex) {
        mutableStateMapOf<Int, Int>().apply {
            // A resumed draft sits past any cardio block already completed
            // (or skipped) before the interruption: seed those indices so
            // backing into the block after a resume cannot log twice.
            if (savedDraft != null) {
                sessionItems.forEachIndexed { index, sessionItem ->
                    if (sessionItem.role == ItemRole.CARDIO && index < savedDraft.itemIndex) {
                        put(index, sessionItem.minutes)
                    }
                }
            }
        }
    }
    var cardioMinutes by remember(dayIndex) { mutableIntStateOf(0) }

    // A new movement starts with sensible numbers again. Returning to a
    // movement already trained in this session (Back button) resumes after
    // its logged sets instead of restarting at set 1 and duplicating them.
    LaunchedEffect(itemIndex, item?.exerciseId) {
        val current = item ?: return@LaunchedEffect
        val exercise = library.find(current.exerciseId) ?: return@LaunchedEffect
        playing = true
        // Cardio starts at the planned minutes (or what was already logged
        // when backing into a completed block), never at zero.
        if (current.role == ItemRole.CARDIO) {
            cardioMinutes = cardioLoggedAt[itemIndex] ?: current.minutes
        }
        val doneForThis = entries.filter { it.exerciseId == exercise.id }
        setIndex = (doneForThis.size + 1).coerceAtMost(maxOf(1, effSetsOf(current)))
        reps = doneForThis.lastOrNull()?.reps ?: current.repLow.coerceAtLeast(1)
        rirChoice = when {
            current.rir <= 0 -> 2
            current.rir <= 2 -> 1
            else -> 0
        }
        weight = doneForThis.lastOrNull()?.weightKg
            ?: suggestWeight(state, exercise, current, profile, week)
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
        if (itemIndex < sessionItems.lastIndex) {
            itemIndex += 1
            resting = false
            restLeft = 0
        } else {
            finished = true
        }
    }

    fun completeCardio() {
        if (itemIndex !in cardioLoggedAt) {
            if (cardioMinutes > 0) state.logCardio(cardioMinutes)
            cardioLoggedAt[itemIndex] = cardioMinutes
        }
        nextItem()
    }

    fun logSet() {
        val current = item ?: return
        val exercise = info ?: return
        if (current.role == ItemRole.WARMUP || current.role == ItemRole.COOLDOWN) {
            nextItem()
            return
        }
        if (current.role == ItemRole.CARDIO) {
            completeCardio()
            return
        }
        val loggedRir = when (rirChoice) {
            0 -> 4
            1 -> 2
            else -> 0
        }
        entries += SetEntry(exercise.id, setIndex, reps, weight, rir = loggedRir)
        // A completed set is durable immediately, before anything else happens.
        persistDraft()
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

    /**
     * Move on without the rest of this exercise. With no sets logged the
     * exercise is recorded as skipped (equipment busy, a joint complaining,
     * no time); with sets logged it simply ends early and those sets stand.
     */
    fun skipCurrentExercise() {
        val exercise = info ?: return
        if (entries.none { it.exerciseId == exercise.id } && exercise.id !in skippedExercises) {
            skippedExercises += exercise.id
        }
        resting = false
        restLeft = 0
        persistDraft()
        nextItem()
    }

    /** Takes back the last logged set of the current exercise, numbers restored. */
    fun undoLastSet() {
        val exercise = info ?: return
        val at = entries.indexOfLast { it.exerciseId == exercise.id }
        if (at < 0) return
        val removed = entries.removeAt(at)
        setIndex = (entries.count { it.exerciseId == exercise.id } + 1).coerceAtLeast(1)
        reps = removed.reps.coerceAtLeast(1)
        if (removed.weightKg > 0f) weight = removed.weightKg
        rirChoice = when (removed.rir) {
            4 -> 0
            0 -> 2
            else -> 1
        }
        resting = false
        restLeft = 0
        persistDraft()
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .imePadding()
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
                    strings.weekOf(week, program.weeks) + " · " + strings.exerciseAt((itemIndex + 1).coerceAtMost(sessionItems.size), sessionItems.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.textQuiet,
                )
            }
            if (deload) Tag(strings.deloadBadge, Palette.amber)
        }

        if (finished) {
            val prescribedTotal = sessionItems
                .filter { it.role in setOf(ItemRole.MAIN, ItemRole.SECONDARY, ItemRole.ACCESSORY, ItemRole.CORE) }
                .sumOf { effSetsOf(it) }
            val partialNow = skippedExercises.isNotEmpty() || entries.size < prescribedTotal
            SummaryCard(
                state = state,
                day = day,
                week = week,
                entries = entries.toList(),
                partial = partialNow,
                seconds = sessionSeconds(),
                note = note,
                onNote = { note = it; persistDraft(it) },
                onResume = { finished = false },
                onSave = {
                    // Saving with no sets at all is a skipped session, not a
                    // completed workout: it must not advance the rotation as
                    // training, inflate adherence, or feed progression.
                    if (entries.isEmpty()) {
                        state.skipSession(day.index)
                    } else {
                        state.logWorkout(
                            WorkoutLog(
                                id = state.newWorkoutId(),
                                dateIso = Schedule.iso(Schedule.today()),
                                dayIndex = day.index,
                                week = week,
                                seconds = sessionSeconds(),
                                sets = entries.toList(),
                                note = note,
                                skippedExerciseIds = skippedExercises.toList(),
                                partial = partialNow,
                                focus = day.focus,
                            ),
                        )
                    }
                    // The draft has served its purpose: saved as history
                    // above (or recorded as a skip), it must not resurface.
                    state.clearActiveSession()
                    onClose()
                },
            )
            return@Column
        }

        if (item == null || info == null) {
            Quiet(strings.loadError)
            return@Column
        }

        // --- today's check-in, applied (Phase 5)
        readiness?.let { advice ->
            if (advice.rirBump > 0) {
                NoteBox(strings.readinessEasedBody(advice.rirBump), accent = Palette.amber)
            }
            if (advice.shortOnTime) {
                NoteBox(
                    strings.readinessShortBody(availableMinutes ?: day.minutes, day.minutes),
                    accent = Palette.azure,
                )
            }
            if (advice.jointPain) {
                NoteBox(strings.readinessPainBody, accent = Palette.coral)
            }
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
                Spacer(Modifier.height(10.dp))
                Stepper(
                    label = strings.cardioBlock,
                    value = strings.minutes(cardioMinutes),
                    modifier = Modifier.fillMaxWidth(),
                    onMinus = { if (cardioMinutes > 0) cardioMinutes -= 1 },
                    onPlus = { if (cardioMinutes < 600) cardioMinutes += 1 },
                )
            }
            PrimaryButton(strings.done, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Check, onClick = { completeCardio() })
            Spacer(Modifier.height(8.dp))
            SecondaryButton(strings.skipExercise, modifier = Modifier.fillMaxWidth()) { nextItem() }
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
                        onPlus = { if (reps < 200) reps += 1 },
                    )
                    val suggestion = Science.startingLoad(info, profile.forPlanning(), item.repLow, item.rir)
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
                            onPlus = { weight = (weight + stepFor(info)).coerceAtMost(500f) },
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
                                .background(if (selected) Palette.amber.copy(alpha = 0.16f) else Palette.fillFaint)
                                .border(
                                    1.dp,
                                    if (selected) Palette.amber.copy(alpha = 0.55f) else Palette.strokeSoft,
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
                Spacer(Modifier.height(10.dp))
                // Adapt today without rewriting the plan: take back a mistyped
                // set, stop this exercise early, or substitute a movement
                // whose station is busy. Skips are recorded, never punished.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val loggedHere = entries.any { it.exerciseId == info.id }
                    if (loggedHere) {
                        SmallAction(strings.undoLastSet, Modifier.weight(1f)) { undoLastSet() }
                    }
                    SmallAction(
                        if (loggedHere) strings.skipRemainingSets else strings.skipExercise,
                        Modifier.weight(1f),
                    ) { skipCurrentExercise() }
                    SmallAction(strings.swapExercise, Modifier.weight(1f)) { showSwap = true }
                }
                val start = Science.startingLoad(info, profile.forPlanning(), item.repLow, item.rir)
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
                                .border(1.dp, Palette.strokeSoft, RoundedCornerShape(50))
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
                        .background(Palette.fillFaint)
                        .border(1.dp, Palette.strokeSoft, RoundedCornerShape(50))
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
                    .background(Palette.fillFaint)
                    .border(1.dp, Palette.strokeSoft, RoundedCornerShape(50))
                    .padding(vertical = 12.dp)
                    .clickable(onClickLabel = strings.finishWorkout) { finished = true },
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(strings.finishWorkout, style = MaterialTheme.typography.labelMedium, color = Palette.textSoft)
            }
        }

        if (showSwap) {
            val currentInfo = info
            val candidates = if (currentInfo == null) emptyList() else Science.swapCandidates(
                original = currentInfo,
                pool = library.all,
                profile = profile,
                alreadyInSession = sessionItems.map { it.exerciseId }.toSet(),
                historyIds = state.data.workouts.flatMap { log -> log.sets.map { it.exerciseId } }.toSet(),
            )
            AlertDialog(
                onDismissRequest = { showSwap = false },
                containerColor = Palette.deep,
                titleContentColor = Palette.text,
                textContentColor = Palette.textSoft,
                title = { Text(strings.swapTitle) },
                text = {
                    Column {
                        Quiet(strings.swapBody)
                        Spacer(Modifier.height(10.dp))
                        if (candidates.isEmpty()) {
                            Quiet(strings.swapEmpty)
                        }
                        candidates.forEach { candidate ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        swapOverrides[itemIndex] = candidate.id
                                        showSwap = false
                                        persistDraft()
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    candidate.name.of(strings.lang),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Palette.text,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    strings.patternName(candidate.pattern),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Palette.textQuiet,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSwap = false }) {
                        Text(strings.cancel, color = Palette.textSoft)
                    }
                },
            )
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun SmallAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Palette.fillFaint)
            .border(1.dp, Palette.strokeSoft, RoundedCornerShape(50))
            .clickable(onClickLabel = label) { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = Palette.textSoft,
            maxLines = 1,
        )
    }
}

@Composable
fun Stepper(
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
            .background(Palette.strokeSoft)
            .border(1.dp, Palette.strokeSoft, CircleShape)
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
    val start = Science.startingLoad(info, profile.forPlanning(), item.repLow, item.rir)
    if (start.bodyweight) return 0f
    val deload = Science.isDeload(week, profile.experience, state.data.workouts, state.data.skippedSessions)
    val step = stepFor(info)
    val lastSession = state.data.workouts.asReversed()
        .firstOrNull { log -> log.sets.any { it.exerciseId == info.id && it.weightKg > 0f } }
        ?.sets?.filter { it.exerciseId == info.id } ?: emptyList()
    // Return from a layoff starts lighter (see Science.layoffFactor); the
    // factor applies once, to this return session's suggestion only.
    val daysAway = Science.daysSinceLastTraining(state.data.workouts, exerciseId = info.id) ?: 0
    val layoff = Science.layoffFactor(daysAway, profile.age)
    fun applyLayoff(value: Float): Float =
        maxOf(step, (value * layoff / step).roundToInt() * step)
    // The last three logged sessions for this exercise (oldest first) feed
    // the plateau-aware progression rule in Science.nextWeight.
    val sessionsForExercise = state.data.workouts
        .sortedBy { it.dateIso }
        .mapNotNull { log ->
            log.sets
                .filter { it.exerciseId == info.id && it.weightKg > 0f && it.reps > 0 }
                .takeIf { it.isNotEmpty() }
        }
        .takeLast(3)
    val progressed = Science.nextWeightFromSessions(
        sessionsForExercise, item.repLow, item.repHigh, item.rir, step, deload,
        prescribedSets = item.sets,
    )
    val calibrated = state.calibrationFor(info.id)
    // The gentlest estimate for this exercise (beginner-based while advice
    // applies — see startingLoad above): the ceiling for a first-ever
    // suggestion when there is no logged history to hold against.
    val estimate = applyLayoff(
        if (deload) (start.kg * 0.8f / step).roundToInt() * step else start.kg,
    )
    val suggested = when {
        progressed != null -> applyLayoff(progressed)
        calibrated != null && calibrated.weightKg > 0f -> applyLayoff(
            if (deload) (calibrated.weightKg * 0.8f / step).roundToInt() * step else calibrated.weightKg,
        )
        else -> estimate
    }
    // While the health questionnaire advises professional input first, the
    // app never suggests a heavier load than the last one logged — and,
    // with no history yet, never heavier than the gentlest estimate. A
    // gentler starting dose is a harm-reduction on-ramp, not medical
    // clearance to progress like a healthy beginner (see Screening.kt).
    val lastTopKg = lastSession.maxOfOrNull { it.weightKg }
    return ScreeningLogic.cappedWeight(
        ScreeningLogic.outcome(profile.screening),
        suggested,
        lastTopKg,
        estimate,
    )
}

@Composable
private fun SummaryCard(
    state: AppState,
    day: DayPlan,
    week: Int,
    entries: List<SetEntry>,
    partial: Boolean = false,
    seconds: Int,
    note: String,
    onNote: (String) -> Unit,
    onResume: () -> Unit,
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
        if (partial) {
            Spacer(Modifier.height(12.dp))
            Quiet(strings.partialWorkoutBody)
        }
        Spacer(Modifier.height(16.dp))
        Label(strings.noteLabel)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Palette.fillFaint)
                .border(1.dp, Palette.strokeSoft, RoundedCornerShape(16.dp))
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
        Spacer(Modifier.height(8.dp))
        // Tapped Finish by accident? The draft is still on disk either
        // way; this just walks back into the workout.
        SecondaryButton(strings.back, modifier = Modifier.fillMaxWidth()) { onResume() }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.fillFaint)
            .padding(12.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = Palette.mint)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
    }
}
