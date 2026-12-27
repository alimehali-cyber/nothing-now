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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.yal.fit.AppState
import app.yal.fit.domain.Schedule
import app.yal.fit.i18n.Strings
import app.yal.fit.ui.components.GlassCard
import app.yal.fit.ui.components.Label
import app.yal.fit.ui.components.LegendDot
import app.yal.fit.ui.components.PrimaryButton
import app.yal.fit.ui.components.Quiet
import app.yal.fit.ui.components.SectionTitle
import app.yal.fit.ui.components.StatTile
import app.yal.fit.ui.components.Tag
import app.yal.fit.ui.components.WeeklyBars
import app.yal.fit.ui.components.WeightChart
import app.yal.fit.ui.theme.Palette
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(state: AppState) {
    val strings = state.strings
    val program = state.data.program ?: return
    val profile = state.data.profile ?: return
    val today = Schedule.today()
    val weights = state.data.weights.sortedBy { it.dateIso }
    val workouts = state.data.workouts.sortedBy { it.dateIso }

    val start = Schedule.parse(program.startDateIso)
    val expected = start?.let {
        val elapsedWeeks = (Schedule.weekStart(today).toEpochDay() - Schedule.weekStart(it).toEpochDay()) / 7
        ((elapsedWeeks + 1) * program.days.size).toInt().coerceAtLeast(1)
    } ?: program.days.size
    val adherence = ((workouts.size.toFloat() / expected) * 100f).roundToInt().coerceIn(0, 100)

    val change = if (weights.size >= 2) weights.last().kg - weights.first().kg else 0f

    val weeks = (7 downTo 0).map { Schedule.weekStart(today).minusWeeks(it.toLong()) }
    val weeklySets = weeks.map { ws ->
        val end = ws.plusDays(6)
        workouts.filter { log ->
            val date = Schedule.parse(log.dateIso)
            date != null && !date.isBefore(ws) && !date.isAfter(end)
        }.sumOf { it.sets.size }
    }
    val weekLabels = weeks.map { ws -> strings.n(Schedule.weekNumber(program, ws.plusDays(3))) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Text(strings.progressTitle, style = MaterialTheme.typography.headlineLarge, color = Palette.text)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(strings.adherence, percentText(strings, adherence), Modifier.weight(1f), Palette.mint)
            StatTile(strings.streakLabel, strings.streakWeeks(Schedule.streak(workouts, today)), Modifier.weight(1f), Palette.amber)
            StatTile(strings.totalSets, strings.n(workouts.sumOf { it.sets.size }), Modifier.weight(1f), Palette.azure)
        }

        // --- weight
        GlassCard {
            SectionTitle(strings.weightChartTitle)
            Spacer(Modifier.height(10.dp))
            if (weights.size >= 1) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        strings.kg(weights.last().kg),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Palette.mint,
                    )
                    if (weights.size >= 2) {
                        Tag(
                            (if (change >= 0f) "+" else "−") + strings.n(kotlin.math.abs(change), 1) + " " + strings.kgLabel,
                            if (change <= 0f) Palette.mint else Palette.amber,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                WeightChart(
                    points = weights.map { it.kg },
                    labels = listOf(strings.date(weights.first().dateIso), strings.date(weights.last().dateIso)),
                )
                Spacer(Modifier.height(4.dp))
                LegendDot(Palette.mint, strings.changeSinceStart)
            } else {
                Quiet(strings.noWeightYet)
            }
            Spacer(Modifier.height(14.dp))
            WeightLogger(
                state = state,
                initial = weights.lastOrNull()?.kg ?: profile.weightKg,
            )
        }

        // --- volume
        GlassCard {
            SectionTitle(strings.weeklyVolume)
            Spacer(Modifier.height(6.dp))
            Quiet(strings.chartSetsLegend)
            Spacer(Modifier.height(12.dp))
            if (weeklySets.any { it > 0 }) {
                WeeklyBars(values = weeklySets, labels = weekLabels)
                Spacer(Modifier.height(6.dp))
                Text(
                    strings.totalVolumeLabel + ": " + strings.n(weeklySets.sum()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.textQuiet,
                )
            } else {
                Quiet(strings.weeklyVolumeEmpty)
            }
        }

        // --- history
        GlassCard {
            SectionTitle(strings.historyTitle)
            Spacer(Modifier.height(10.dp))
            if (workouts.isEmpty()) {
                Quiet(strings.noHistory)
            } else {
                workouts.asReversed().take(12).forEach { log ->
                    val day = program.days.firstOrNull { it.index == log.dayIndex }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(Palette.mint))
                        Column(Modifier.weight(1f)) {
                            Text(
                                day?.let { strings.focusName(it.focus) } ?: strings.todayTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.text,
                            )
                            Text(
                                strings.date(log.dateIso) + " · " + strings.weekOf(log.week, program.weeks),
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.textQuiet,
                            )
                        }
                        Text(
                            strings.sets(log.sets.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = Palette.textSoft,
                        )
                    }
                }
            }
        }

        Quiet(strings.progressNote)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun WeightLogger(state: AppState, initial: Float) {
    val strings = state.strings
    var value by remember(initial) { mutableFloatStateOf(initial) }
    var saved by remember { mutableStateOf(false) }
    Label(strings.weightTodayLabel)
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MiniStep(Icons.Rounded.Remove) { value = (value - 0.5f).coerceAtLeast(30f) }
        Text(
            strings.kg(value),
            style = MaterialTheme.typography.headlineSmall,
            color = Palette.text,
            modifier = Modifier.weight(1f),
        )
        MiniStep(Icons.Rounded.Add) { value = (value + 0.5f).coerceAtMost(250f) }
    }
    Spacer(Modifier.height(10.dp))
    PrimaryButton(
        if (saved) strings.saved else strings.logWeight,
        modifier = Modifier.fillMaxWidth(),
    ) {
        state.logWeight(value)
        saved = true
    }
}

@Composable
private fun MiniStep(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Palette.text, modifier = Modifier.size(18.dp))
    }
}

fun percentText(strings: Strings, value: Int): String =
    strings.n(value) + if (strings.isRtl) "٪" else "%"
