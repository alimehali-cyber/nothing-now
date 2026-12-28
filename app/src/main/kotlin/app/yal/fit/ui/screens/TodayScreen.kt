package app.yal.fit.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yal.fit.AppState
import app.yal.fit.data.DayPlan
import app.yal.fit.data.ItemRole
import app.yal.fit.domain.Schedule
import app.yal.fit.ui.components.GlassCard
import app.yal.fit.ui.components.Label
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
) {
    val strings = state.strings
    val program = state.data.program ?: return
    val profile = state.data.profile ?: return
    val library = state.library ?: return

    val today = Schedule.today()
    val week = Schedule.weekNumber(program, today)
    val session = Schedule.sessionFor(program, today)
    val doneToday = Schedule.doneToday(state.data.workouts, today)
    val weekLogs = Schedule.workoutsThisWeek(state.data.workouts, today)
    val streak = Schedule.streak(state.data.workouts, today)
    val latestWeight = state.data.weights.lastOrNull()?.kg ?: profile.weightKg
    val setsThisWeek = weekLogs.sumOf { log -> log.sets.size }
    val deload = Schedule.isDeloadWeek(program, week)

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

        // --- today
        if (session != null) {
            SessionHero(
                state = state,
                day = session,
                done = doneToday,
                deload = deload,
                timeMinutes = Schedule.timeMinutesForDay(program, session.index),
                onStart = { onStart(session.index) },
                onOpenExercise = onOpenExercise,
            )
        } else {
            RestCard(state = state)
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

        if (session == null) {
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
                            else -> Color.White.copy(alpha = 0.04f)
                        },
                    )
                    .border(
                        1.dp,
                        if (isToday) Palette.mint.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.07f),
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
                            training != null -> Palette.azure.copy(alpha = 0.85f)
                            else -> Color.White.copy(alpha = 0.12f)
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
            Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                Text(
                    strings.focusName(day.focus),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Palette.text,
                )
                Text(
                    strings.sessionLine(count, day.minutes) + " · " + strings.clock(timeMinutes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.textSoft,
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
                            .background(Color.White.copy(alpha = 0.06f)),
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
            }
        }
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
