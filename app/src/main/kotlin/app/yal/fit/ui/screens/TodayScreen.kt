package app.yal.fit.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yal.fit.AppState
import app.yal.fit.data.ActiveSession
import app.yal.fit.data.DayPlan
import app.yal.fit.data.ItemRole
import app.yal.fit.data.ReadinessEntry
import app.yal.fit.domain.Adaptation
import app.yal.fit.domain.MissLevel
import app.yal.fit.domain.Schedule
import app.yal.fit.domain.Science
import app.yal.fit.domain.ScreeningLogic
import app.yal.fit.domain.ScreeningOutcome
import app.yal.fit.ui.components.GlassCard
import app.yal.fit.ui.components.Label
import app.yal.fit.ui.components.NoteBox
import app.yal.fit.ui.components.PrimaryButton
import app.yal.fit.ui.components.Quiet
import app.yal.fit.ui.components.SecondaryButton
import app.yal.fit.ui.components.StatTile
import app.yal.fit.ui.components.Tag
import app.yal.fit.ui.components.ThreeDExercise
import app.yal.fit.ui.theme.Palette
import java.time.LocalDate

@Composable
fun TodayScreen(
    state: AppState,
    onStart: (Int) -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenScreening: () -> Unit = {},
) {
    val strings = state.strings
    val program = state.data.program ?: return
    val profile = state.data.profile ?: return
    val library = state.library ?: return

    val today = Schedule.today()
    val skips = state.data.skippedSessions
    // Training week (blocks/deloads) counts completed sessions; the hero
    // session is the next one in the rotation, which rolls forward past a
    // missed day instead of the missed focus silently vanishing.
    val week = Schedule.effectiveWeekNumber(program, state.data.workouts)
    val scheduled = Schedule.sessionFor(program, today)
    val due = Schedule.nextDueDay(program, state.data.workouts, skips)
    val todayIso = Schedule.iso(today)
    val todaysLogs = state.data.workouts.filter { it.dateIso == todayIso }
    val doneToday = todaysLogs.isNotEmpty()
    val skippedToday = skips.any { it.dateIso == todayIso }
    val heroDay = todaysLogs.lastOrNull()
        ?.let { log -> program.days.firstOrNull { it.index == log.dayIndex } }
        ?: due
    val overdue = !doneToday && !skippedToday &&
        Schedule.isOverdue(program, state.data.workouts, skips, today)
    val rolledForward = !doneToday && !skippedToday && scheduled != null && due != null &&
        due.index != scheduled.index
    val layoffDays = Science.daysSinceLastTraining(state.data.workouts, today)
    val miss = Adaptation.assess(program, state.data.workouts, skips, today)
    val comeback = Adaptation.comebackActive(state.data.workouts, today)
    val weekLogs = Schedule.workoutsThisWeek(state.data.workouts, today)
    val streak = Schedule.streak(state.data.workouts, today)
    val latestWeight = state.data.weights.lastOrNull()?.kg ?: profile.weightKg
    val setsThisWeek = weekLogs.sumOf { log -> log.sets.size }
    val deload = Schedule.isDeloadWeek(program, week, state.data.workouts, state.data.skippedSessions)
    // Deterministic coaching feedback (deload signals, training load,
    // per-muscle volume bands) — see Science.coachingNotes. Empty is fine:
    // no note is better than filler.
    val repHighs = program.days.flatMap { it.items }.associateBy({ it.exerciseId }, { it.repHigh })
    val coachNotes = Science.coachingNotes(
        state.data.workouts, skips, profile.experience, week,
        { id -> library.find(id) }, today, repHighs = repHighs,
    )
    // Opt-in smart-coach insights (Phase 8): cross-domain patterns, computed
    // only when enabled. They explain logged history; the plan, loads and
    // targets never read them (see Science.coachInsights).
    val coachInsights = remember(state.data, library, today) {
        if (!state.data.coachInsightsEnabled) {
            emptyList()
        } else {
            Science.coachInsights(
                profile = profile,
                workouts = state.data.workouts,
                skippedSessions = skips,
                weights = state.data.weights,
                foodEntries = state.data.foodEntries,
                readinessEntries = state.data.readinessEntries,
                cardioEntries = state.data.cardioEntries,
                exerciseInfo = { id -> library.find(id) },
                today = today,
            )
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))

        // --- header
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(strings.greeting(profile.name.trim()), style = MaterialTheme.typography.headlineLarge, color = Palette.text)
                Text(
                    "${strings.date(Schedule.iso(today))} · ${strings.weekdayShort(Schedule.weekdayOffset(today))}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.textSoft,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Tag(strings.weekOf(week, program.weeks), Palette.azure)
                if (deload) {
                    Spacer(Modifier.height(6.dp))
                    Tag(strings.deloadBadge, Palette.amber)
                }
            }
        }

        WeekStrip(state = state, today = today)

        // --- coaching feedback, only when the engine has something to say
        if (coachNotes.isNotEmpty()) {
            GlassCard {
                Text(strings.coachTitle, style = MaterialTheme.typography.titleMedium, color = Palette.text)
                Spacer(Modifier.height(10.dp))
                coachNotes.forEachIndexed { index, note ->
                    if (index > 0) Spacer(Modifier.height(10.dp))
                    val muscleName = note.muscle?.let { library.muscleName(it, strings.lang) } ?: ""
                    val (body, color) = when (note.kind) {
                        Science.CoachNoteKind.DELOAD -> {
                            val signals = note.signals.joinToString(
                                if (strings.isRtl) "، " else ", ",
                            ) { signal ->
                                when (signal) {
                                    Science.FatigueSignal.DECLINING_PERFORMANCE -> strings.coachSignalPerformance
                                    Science.FatigueSignal.STRUGGLING_SETS -> strings.coachSignalStruggling
                                    Science.FatigueSignal.LOW_COMPLETION -> strings.coachSignalPartial
                                    Science.FatigueSignal.FREQUENT_MISSES -> strings.coachSignalSkips
                                }
                            }
                            strings.coachDeloadBody(signals) to Palette.amber
                        }
                        Science.CoachNoteKind.PLATEAU -> strings.coachPlateauBody(
                            note.exerciseId?.let { library.find(it)?.name?.of(strings.lang) } ?: "",
                        ) to Palette.lilac
                        Science.CoachNoteKind.LOAD_SPIKE -> strings.loadSpike to Palette.coral
                        Science.CoachNoteKind.LOAD_CAUTION -> strings.loadCaution to Palette.amber
                        Science.CoachNoteKind.VOLUME_LOW -> strings.coachVolumeLowBody(muscleName) to Palette.azure
                        Science.CoachNoteKind.VOLUME_HIGH -> strings.coachVolumeHighBody(muscleName) to Palette.lilac
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.padding(top = 6.dp).size(7.dp)
                                .background(color, CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            body,
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.textSoft,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // --- smart-coach insights (Phase 8, opt-in): patterns across domains
        if (coachInsights.isNotEmpty()) {
            GlassCard {
                Text(strings.coachInsightsTitle, style = MaterialTheme.typography.titleMedium, color = Palette.text)
                Spacer(Modifier.height(10.dp))
                coachInsights.forEachIndexed { index, insight ->
                    if (index > 0) Spacer(Modifier.height(10.dp))
                    val (body, color) = when (insight.kind) {
                        Science.CoachInsightKind.RECOVERY_PATTERN -> strings.coachInsightRecoveryBody(
                            insight.checkIns, insight.poorSleepDays, insight.verySoreDays, insight.jointPainDays,
                        ) to Palette.amber
                        Science.CoachInsightKind.WEIGHT_TREND -> strings.coachInsightWeightBody(
                            insight.trendKgPerWeek,
                        ) to Palette.coral
                        Science.CoachInsightKind.PROTEIN_CONSISTENCY -> strings.coachInsightProteinBody(
                            insight.proteinHitDays, insight.daysLogged,
                        ) to Palette.azure
                        Science.CoachInsightKind.CARDIO_GAP -> strings.coachInsightCardioBody(
                            insight.minutesLogged, insight.minutesTarget,
                        ) to Palette.mint
                        Science.CoachInsightKind.TRAINING_RHYTHM -> strings.coachInsightRhythmBody(
                            insight.sessionsCompleted, insight.sessionsPlanned,
                        ) to Palette.lilac
                        Science.CoachInsightKind.RECENT_RECORD -> strings.coachInsightRecordBody(
                            insight.exerciseId?.let { library.find(it)?.name?.of(strings.lang) } ?: "",
                        ) to Palette.mint
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.padding(top = 6.dp).size(7.dp)
                                .background(color, CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            body,
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.textSoft,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Quiet(strings.coachInsightsNote)
            }
        }

        // --- unfinished workout (survives navigation and process death)
        val activeDraft = state.data.activeSession
        if (activeDraft != null) {
            ResumeWorkoutCard(
                state = state,
                draft = activeDraft,
                onResume = { onStart(activeDraft.dayIndex) },
            )
        }

        // --- missed training: re-align the plan rather than carry a debt
        // (see Adaptation). Shown only when there is something to act on.
        if (miss.level == MissLevel.RESYNC) {
            GlassCard {
                Text(strings.resyncTitle, style = MaterialTheme.typography.titleMedium, color = Palette.text)
                Spacer(Modifier.height(6.dp))
                Quiet(strings.resyncBody(miss.missed))
                Spacer(Modifier.height(12.dp))
                PrimaryButton(strings.resyncButton, modifier = Modifier.fillMaxWidth()) { state.resyncRotation() }
            }
        }
        miss.suggestedDays?.let { days ->
            GlassCard {
                Text(strings.fewerDaysTitle, style = MaterialTheme.typography.titleMedium, color = Palette.text)
                Spacer(Modifier.height(6.dp))
                Quiet(strings.fewerDaysBody(miss.attendedLast21, miss.expectedLast21))
                Spacer(Modifier.height(12.dp))
                SecondaryButton(strings.fewerDaysButton(days), modifier = Modifier.fillMaxWidth()) {
                    state.adoptWeeklyDays(days)
                }
            }
        }
        if (comeback) {
            NoteBox(strings.comebackBody, accent = Palette.azure)
        }

        // --- readiness check-in: before the session, so today's entry can
        // ease the effort (RIR) or shorten the session (Phase 5).
        ReadinessCard(
            state = state,
            plannedMinutes = heroDay?.minutes ?: profile.minutesPerSession,
        )

        // --- today
        if (skippedToday && !doneToday) {
            SkippedTodayCard(state = state, onUndo = { state.removeSkip(todayIso) })
        } else if (heroDay != null && (scheduled != null || overdue || doneToday)) {
            if (rolledForward || (overdue && scheduled == null)) {
                NoteBox(strings.rolledForwardBody, accent = Palette.amber)
            }
            SessionHero(
                state = state,
                day = heroDay,
                done = doneToday,
                deload = deload,
                timeMinutes = Schedule.timeMinutesForDay(program, heroDay.index),
                onStart = { onStart(heroDay.index) },
                onOpenExercise = onOpenExercise,
                onSkip = if (doneToday) null else ({ state.skipSession(heroDay.index, todayIso) }),
            )
        } else {
            RestCard(state = state)
        }

        if (layoffDays != null && layoffDays > 21 && !doneToday && !skippedToday) {
            NoteBox(strings.layoffBody(layoffDays), accent = Palette.azure)
        }

        // --- cardio outside the session block (a walk counts)
        CardioTodayCard(state = state)

        // --- health screening status
        when (ScreeningLogic.outcome(profile.screening)) {
            ScreeningOutcome.NOT_COMPLETED -> {
                GlassCard {
                    Text(
                        strings.screeningPromptTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = Palette.text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Quiet(strings.screeningPromptBody)
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(strings.screeningPromptButton) { onOpenScreening() }
                }
            }
            ScreeningOutcome.SEEK_ADVICE -> {
                NoteBox(strings.screeningGentleNote, accent = Palette.amber)
            }
            ScreeningOutcome.READY -> Unit
        }

        // --- this week
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                label = strings.sessionsDone,
                value = "${strings.n(weekLogs.size)}/${strings.n(program.days.size)}",
                modifier = Modifier.weight(1f),
                accent = Palette.mint,
            )
            StatTile(
                label = strings.totalSets,
                value = strings.n(setsThisWeek),
                modifier = Modifier.weight(1f),
                accent = Palette.azure,
            )
            StatTile(
                label = strings.currentWeight,
                value = strings.kg(latestWeight),
                modifier = Modifier.weight(1f),
                accent = Palette.lilac,
            )
        }

        if (streak > 0) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Palette.amber.copy(alpha = 0.10f))
                    .border(1.dp, Palette.amber.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Palette.amber))
                Text(strings.streakLabel, style = MaterialTheme.typography.bodyMedium, color = Palette.textSoft)
                Spacer(Modifier.weight(1f))
                Text(strings.streakWeeks(streak), style = MaterialTheme.typography.titleMedium, color = Palette.amber)
            }
        }

        if (scheduled == null && !overdue) {
            NextSessionCard(state = state, today = today, onStart = onStart)
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun WeekStrip(state: AppState, today: LocalDate) {
    val strings = state.strings
    val program = state.data.program ?: return
    val dates = remember(today) { Schedule.weekDates(today) }
    val skippedDates = state.data.skippedSessions.map { it.dateIso }.toSet()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        dates.forEachIndexed { index, date ->
            val iso = Schedule.iso(date)
            val isToday = date == today
            val training = Schedule.sessionFor(program, date)
            val done = state.data.workouts.any { it.dateIso == iso }
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(
                        when {
                            isToday -> Palette.mint.copy(alpha = 0.14f)
                            else -> Palette.fillFaint
                        },
                    )
                    .border(
                        1.dp,
                        if (isToday) Palette.mint.copy(alpha = 0.45f) else Palette.strokeSoft,
                        shape,
                    )
                    .padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val label = strings.weekdayShort(index)
                Text(
                    if (strings.isRtl) label.take(1) else label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isToday) Palette.mint else Palette.textQuiet,
                    fontSize = 11.sp,
                )
                Box(
                    Modifier.size(6.dp).clip(CircleShape).background(
                        when {
                            done -> Palette.mint
                            iso in skippedDates -> Palette.amber
                            training != null -> Palette.azure.copy(alpha = 0.85f)
                            else -> Palette.strokeSoft
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun SessionHero(
    state: AppState,
    day: DayPlan,
    done: Boolean,
    deload: Boolean,
    timeMinutes: Int,
    onStart: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onSkip: (() -> Unit)? = null,
) {
    val strings = state.strings
    val library = state.library ?: return
    val main = day.items.firstOrNull { it.role == ItemRole.MAIN } ?: day.items.firstOrNull { it.role != ItemRole.WARMUP }
    val info = main?.let { library.find(it.exerciseId) }
    val count = day.items.count { it.role != ItemRole.WARMUP && it.role != ItemRole.COOLDOWN }

    GlassCard(padding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        Box(Modifier.fillMaxWidth().height(238.dp)) {
            if (info != null) {
                ThreeDExercise(
                    info = info,
                    state = state,
                    sex = state.data.bodyModel,
                    modifier = Modifier.fillMaxSize(),
                    corner = 28.dp,
                    playing = true,
                    speed = 0.55f,
                )
            } else {
                Box(Modifier.fillMaxSize().background(Palette.deep))
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xCC060A12)),
                        ),
                    ),
            )
            // White on the dark scrim in BOTH themes: the scrim stays dark
            // over the player art even in Pretty, where Palette.text would
            // be dark-on-dark and unreadable.
            Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                Text(
                    strings.focusName(day.focus),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
                Text(
                    strings.sessionLine(count, day.minutes) + " · " + strings.clock(timeMinutes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
            Row(Modifier.align(Alignment.TopEnd).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (deload) Tag(strings.deloadBadge, Palette.amber)
                Tag(strings.threeD, Palette.mint)
            }
        }
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            day.items.filter { it.role != ItemRole.WARMUP && it.role != ItemRole.COOLDOWN }.take(3).forEach { item ->
                val exercise = library.find(item.exerciseId) ?: return@forEach
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenExercise(exercise.id) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Palette.fillSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Palette.mint, modifier = Modifier.size(15.dp))
                    }
                    Text(
                        exercise.name.of(strings.lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.text,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        strings.prescription(item, exercise.isometric),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.textQuiet,
                    )
                }
            }
            if (done) {
                Text(strings.todayCompleted, style = MaterialTheme.typography.titleSmall, color = Palette.mint)
                Quiet(strings.todayCompletedBody)
                SecondaryButton(strings.startWorkout, modifier = Modifier.fillMaxWidth(), onClick = onStart)
            } else {
                PrimaryButton(strings.startWorkout, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.PlayArrow, onClick = onStart)
                if (onSkip != null) {
                    SecondaryButton(strings.skipSession, modifier = Modifier.fillMaxWidth(), onClick = onSkip)
                }
            }
        }
    }
}

@Composable
private fun SkippedTodayCard(state: AppState, onUndo: () -> Unit) {
    val strings = state.strings
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(Palette.amber))
            Text(strings.skippedTodayTitle, style = MaterialTheme.typography.titleLarge, color = Palette.text)
        }
        Spacer(Modifier.height(8.dp))
        Quiet(strings.skippedTodayBody)
        Spacer(Modifier.height(12.dp))
        SecondaryButton(strings.undoSkip, modifier = Modifier.fillMaxWidth(), onClick = onUndo)
    }
}

@Composable
private fun RestCard(state: AppState) {
    val strings = state.strings
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(Palette.azure))
            Text(strings.restDayTitle, style = MaterialTheme.typography.titleLarge, color = Palette.text)
        }
        Spacer(Modifier.height(8.dp))
        Quiet(strings.restDayBody)
    }
}

/**
 * An unfinished workout is one tap from where it stopped. Resuming opens
 * the session screen on the draft's day (sets, skips and substitutes are
 * restored from disk); abandoning is a deliberate, confirmed choice that
 * discards the draft without writing any history.
 */
@Composable
private fun ResumeWorkoutCard(state: AppState, draft: ActiveSession, onResume: () -> Unit) {
    val strings = state.strings
    var confirmAbandon by remember { mutableStateOf(false) }
    val focus = state.data.program?.days?.firstOrNull { it.index == draft.dayIndex }
        ?.let { strings.focusName(it.focus) } ?: strings.todayTitle
    GlassCard {
        Text(
            strings.resumeWorkoutTitle,
            style = MaterialTheme.typography.titleMedium,
            color = Palette.amber,
        )
        Spacer(Modifier.height(4.dp))
        Quiet(strings.resumeWorkoutBody(focus, draft.entries.size))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(
                strings.resume,
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.PlayArrow,
                onClick = onResume,
            )
            SecondaryButton(strings.abandonWorkout, modifier = Modifier.weight(1f)) {
                confirmAbandon = true
            }
        }
    }
    if (confirmAbandon) {
        AlertDialog(
            onDismissRequest = { confirmAbandon = false },
            containerColor = Palette.deep,
            titleContentColor = Palette.text,
            textContentColor = Palette.textSoft,
            title = { Text(strings.abandonConfirmTitle) },
            text = { Quiet(strings.abandonConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmAbandon = false
                        state.clearActiveSession()
                    },
                ) {
                    Text(strings.abandonWorkout, color = Palette.amber)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAbandon = false }) {
                    Text(strings.cancel, color = Palette.textSoft)
                }
            },
        )
    }
}

@Composable
private fun NextSessionCard(state: AppState, today: LocalDate, onStart: (Int) -> Unit) {
    val strings = state.strings
    val program = state.data.program ?: return
    val library = state.library ?: return
    val next = Schedule.dayAfter(program, today) ?: return
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(strings.upcoming)
            Spacer(Modifier.weight(1f))
            Tag(
                strings.weekdayShort(Schedule.weekdayOffset(next.first)) + " · " +
                    strings.date(Schedule.iso(next.first)) + " · " +
                    strings.clock(Schedule.timeMinutesForDay(program, next.second.index)),
                Palette.azure,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(strings.focusName(next.second.focus), style = MaterialTheme.typography.headlineSmall, color = Palette.text)
        Spacer(Modifier.height(6.dp))
        val names = next.second.items
            .filter { it.role != ItemRole.WARMUP && it.role != ItemRole.COOLDOWN }
            .mapNotNull { library.find(it.exerciseId)?.name?.of(strings.lang) }
            .take(4)
        Text(names.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Palette.textSoft)
        Spacer(Modifier.height(14.dp))
        SecondaryButton(strings.startGuided, modifier = Modifier.fillMaxWidth()) { onStart(next.second.index) }
    }
}

/**
 * The 30-second morning check-in (Phase 5). The form starts from today's
 * saved entry when there is one; Save replaces it. Advice lines below the
 * form always reflect the *saved* entry, never half-typed values. The
 * Health Connect button (shown only when sync is on) pre-fills sleep from
 * last night's recorded session; failure just leaves the stepper alone.
 */
@Composable
private fun ReadinessCard(state: AppState, plannedMinutes: Int) {
    val strings = state.strings
    val todayIso = Schedule.iso(Schedule.today())
    val saved = state.data.readinessEntries.firstOrNull { it.dateIso == todayIso }
    var sleepMinutes by remember(todayIso) { mutableIntStateOf(saved?.sleepMinutes ?: 420) }
    var soreness by remember(todayIso) { mutableIntStateOf(saved?.soreness ?: 2) }
    var available by remember(todayIso) { mutableIntStateOf(saved?.availableMinutes ?: plannedMinutes.coerceAtLeast(10)) }
    var pain by remember(todayIso) { mutableStateOf(saved?.jointPain ?: false) }
    var sleepUnavailable by remember(todayIso) { mutableStateOf(false) }
    val advice = Science.readinessAdvice(saved, plannedMinutes)

    GlassCard {
        Text(strings.readinessTitle, style = MaterialTheme.typography.titleMedium, color = Palette.text)
        Spacer(Modifier.height(6.dp))
        Quiet(strings.readinessBody)
        Spacer(Modifier.height(12.dp))
        Stepper(
            label = strings.readinessSleepLabel,
            value = strings.durationHM(sleepMinutes),
            modifier = Modifier.fillMaxWidth(),
            onMinus = { sleepMinutes = (sleepMinutes - 30).coerceAtLeast(0) },
            onPlus = { sleepMinutes = (sleepMinutes + 30).coerceAtMost(720) },
        )
        Spacer(Modifier.height(10.dp))
        Stepper(
            label = strings.readinessSorenessLabel,
            value = strings.n(soreness),
            modifier = Modifier.fillMaxWidth(),
            onMinus = { soreness = (soreness - 1).coerceAtLeast(1) },
            onPlus = { soreness = (soreness + 1).coerceAtMost(5) },
        )
        Spacer(Modifier.height(10.dp))
        Stepper(
            label = strings.readinessTimeLabel,
            value = strings.durationHM(available),
            modifier = Modifier.fillMaxWidth(),
            onMinus = { available = (available - 10).coerceAtLeast(10) },
            onPlus = { available = (available + 10).coerceAtMost(360) },
        )
        Spacer(Modifier.height(10.dp))
        Text(strings.readinessPainLabel, style = MaterialTheme.typography.bodyMedium, color = Palette.textSoft)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to strings.readinessPainNo, true to strings.readinessPainYes).forEach { (value, label) ->
                val selected = pain == value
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
                        .clickable { pain = value },
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) Palette.amber else Palette.textSoft,
                    )
                }
            }
        }
        if (state.data.healthConnectEnabled) {
            Spacer(Modifier.height(10.dp))
            SecondaryButton(strings.healthSleepButton, modifier = Modifier.fillMaxWidth()) {
                state.fetchLastNightSleep { minutes ->
                    if (minutes != null) {
                        sleepMinutes = minutes.coerceIn(0, 720)
                        sleepUnavailable = false
                    } else {
                        sleepUnavailable = true
                    }
                }
            }
            if (sleepUnavailable) {
                Spacer(Modifier.height(6.dp))
                Quiet(strings.healthSleepUnavailable)
            }
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(strings.save, modifier = Modifier.fillMaxWidth()) {
            state.saveReadiness(
                ReadinessEntry(
                    dateIso = todayIso,
                    sleepMinutes = sleepMinutes,
                    soreness = soreness,
                    availableMinutes = available,
                    jointPain = pain,
                ),
            )
        }
        advice?.let { savedAdvice ->
            if (savedAdvice.rirBump > 0) {
                Spacer(Modifier.height(10.dp))
                Quiet(strings.readinessEasedBody(savedAdvice.rirBump))
            }
            if (savedAdvice.shortOnTime) {
                Spacer(Modifier.height(6.dp))
                Quiet(strings.readinessShortBody(saved?.availableMinutes ?: plannedMinutes, plannedMinutes))
            }
            if (savedAdvice.jointPain) {
                Spacer(Modifier.height(6.dp))
                Quiet(strings.readinessPainBody)
            }
        }
    }
}

/**
 * Cardio done outside a session's cardio block (Phase 5): a walk, a ride,
 * anything the plan's brisk-walk note counts. Today's entries can be
 * removed again; the weekly total lives in Progress.
 */
@Composable
private fun CardioTodayCard(state: AppState) {
    val strings = state.strings
    val today = Schedule.today()
    val todayIso = Schedule.iso(today)
    val todaysEntries = state.data.cardioEntries.filter { it.dateIso == todayIso }
    val todayMinutes = Science.cardioMinutesInWindow(state.data.cardioEntries, today, windowDays = 1)
    var addMinutes by remember(todayIso) { mutableIntStateOf(20) }

    GlassCard {
        Text(strings.cardioTodayTitle, style = MaterialTheme.typography.titleMedium, color = Palette.text)
        Spacer(Modifier.height(6.dp))
        Quiet(strings.cardioTodayBody(todayMinutes))
        Spacer(Modifier.height(10.dp))
        Stepper(
            label = strings.cardioBlock,
            value = strings.minutes(addMinutes),
            modifier = Modifier.fillMaxWidth(),
            onMinus = { addMinutes = (addMinutes - 5).coerceAtLeast(0) },
            onPlus = { addMinutes = (addMinutes + 5).coerceAtMost(300) },
        )
        Spacer(Modifier.height(10.dp))
        PrimaryButton(strings.cardioAddLabel, modifier = Modifier.fillMaxWidth()) {
            if (addMinutes > 0) state.logCardio(addMinutes)
        }
        todaysEntries.forEach { entry ->
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(strings.minutes(entry.minutes), style = MaterialTheme.typography.bodyMedium, color = Palette.textSoft)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { state.removeCardio(entry.id) }) {
                    Text(strings.removeLabel, style = MaterialTheme.typography.labelMedium, color = Palette.coral)
                }
            }
        }
    }
}
