package app.yal.fit.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.yal.fit.AppState
import app.yal.fit.data.ItemRole
import app.yal.fit.data.Metric
import app.yal.fit.domain.Schedule
import app.yal.fit.domain.Science
import app.yal.fit.ui.components.GlassCard
import app.yal.fit.ui.components.HairLine
import app.yal.fit.ui.components.Label
import app.yal.fit.ui.components.NoteBox
import app.yal.fit.ui.components.PrimaryButton
import app.yal.fit.ui.components.Quiet
import app.yal.fit.ui.components.SecondaryButton
import app.yal.fit.ui.components.SectionTitle
import app.yal.fit.ui.components.StatTile
import app.yal.fit.ui.components.Tag
import app.yal.fit.ui.components.VolumeBar
import app.yal.fit.ui.theme.Palette
import kotlin.math.roundToInt

@Composable
fun PlanScreen(
    state: AppState,
    onStart: (Int) -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenMethod: () -> Unit,
) {
    val strings = state.strings
    val program = state.data.program ?: return
    val library = state.library ?: return
    val profile = state.data.profile ?: return
    val week = Schedule.effectiveWeekNumber(program, state.data.workouts)
    val nextIdx = Schedule.nextDayIndex(program, state.data.workouts, state.data.skippedSessions)
    val deload = Schedule.isDeloadWeek(program, week, state.data.workouts, state.data.skippedSessions)
    // Refined nutrition: consistent food logging + a recent weight trend can
    // replace the estimate's expenditure; otherwise the small trend step applies.
    val baseNutrition = Science.nutrition(profile)
    val nutrition = Science.adjustedNutrition(profile, state.data.weights, state.data.foodEntries)
    var expanded by remember { mutableStateOf<Int?>(null) }
    var confirmRegenerate by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(strings.planTitle, style = MaterialTheme.typography.headlineLarge, color = Palette.text)
                Text(strings.splitName(program.split), style = MaterialTheme.typography.bodyMedium, color = Palette.textSoft)
            }
            Column(horizontalAlignment = Alignment.End) {
                Tag(strings.weekOf(week, program.weeks), Palette.azure)
                if (deload) {
                    Spacer(Modifier.height(6.dp))
                    Tag(strings.deloadBadge, Palette.amber)
                }
            }
        }

        if (deload) NoteBox(strings.deloadBody, accent = Palette.amber)

        // --- the sessions
        program.days.forEach { day ->
            val open = expanded == day.index
            GlassCard(
                padding = androidx.compose.foundation.layout.PaddingValues(18.dp),
                onClick = { expanded = if (open) null else day.index },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Palette.mint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(day.key, style = MaterialTheme.typography.titleLarge, color = Palette.mint)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(strings.focusName(day.focus), style = MaterialTheme.typography.titleMedium, color = Palette.text)
                        val count = day.items.count { it.role != ItemRole.WARMUP && it.role != ItemRole.COOLDOWN }
                        Text(
                            strings.weekdayShort(Schedule.trainingOffsets(program).getOrElse(day.index) { 0 }) +
                                " · " + strings.clock(Schedule.timeMinutesForDay(program, day.index)) +
                                " · " + strings.sessionLine(count, day.minutes),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.textSoft,
                        )
                    }
                    if (day.index == nextIdx) {
                        Tag(strings.upcoming, Palette.mint)
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = Palette.textQuiet,
                        modifier = Modifier.size(20.dp).rotate(if (strings.isRtl) 180f else 0f),
                    )
                }
                AnimatedVisibility(visible = open) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spacer(Modifier.height(6.dp))
                        HairLine()
                        day.items.forEach { item ->
                            val info = library.find(item.exerciseId) ?: return@forEach
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenExercise(info.id) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        info.name.of(strings.lang),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Palette.text,
                                    )
                                    Text(
                                        strings.roleName(item.role) + " · " + strings.restOf(item.restSec),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Palette.textQuiet,
                                    )
                                }
                                Text(
                                    strings.prescription(
                                        if (deload && item.role in setOf(ItemRole.MAIN, ItemRole.SECONDARY, ItemRole.ACCESSORY, ItemRole.CORE)) {
                                            item.copy(
                                                sets = Science.setsForWeek(
                                                    item.sets, week, profile.experience,
                                                    state.data.workouts, state.data.skippedSessions,
                                                ),
                                            )
                                        } else item,
                                        info.isometric,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Palette.mint,
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        SecondaryButton(
                            strings.startWorkout,
                            modifier = Modifier.fillMaxWidth(),
                            icon = Icons.Rounded.PlayArrow,
                        ) { onStart(day.index) }
                    }
                }
            }
        }

        // --- volume
        GlassCard {
            SectionTitle(strings.volumeTitle)
            Spacer(Modifier.height(6.dp))
            Quiet(strings.volumeBody)
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                program.volume.take(9).forEach { row ->
                    VolumeBar(
                        row = row,
                        name = library.muscleName(row.muscle, strings.lang),
                        strings = strings,
                    )
                }
            }
        }

        // --- food: the direction, not a calorie count
        GlassCard {
            SectionTitle(strings.nutritionTitle)
            Spacer(Modifier.height(12.dp))
            val deficit = nutrition.deficit
            val direction = when {
                deficit < -50 -> strings.directionDeficit
                deficit > 50 -> strings.directionSurplus
                else -> strings.directionMaintenance
            }
            val tone = when {
                deficit < -50 -> Palette.mint
                deficit > 50 -> Palette.amber
                else -> Palette.azure
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(tone))
                Text(direction, style = MaterialTheme.typography.titleLarge, color = tone)
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(strings.proteinRangeLabel)
                Spacer(Modifier.weight(1f))
                Text(
                    strings.gramsRange(
                        (nutrition.proteinG * 0.9f / 5f).roundToInt() * 5,
                        (nutrition.proteinG * 1.1f / 5f).roundToInt() * 5,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.mint,
                )
            }
            Spacer(Modifier.height(8.dp))
            Quiet(strings.proteinPerMealBody(Science.proteinPerMealG(nutrition.proteinG)))
            val shift = nutrition.calories - baseNutrition.calories
            if (shift != 0) {
                Spacer(Modifier.height(8.dp))
                Quiet(strings.nutritionAdjustedBody(shift))
            }
            Spacer(Modifier.height(12.dp))
            Quiet(strings.nutritionDirectionBody)
            Spacer(Modifier.height(8.dp))
            Quiet(strings.nutritionAdjust)
        }

        // --- cardio
        GlassCard {
            SectionTitle(strings.cardioTitle)
            Spacer(Modifier.height(8.dp))
            Text(
                strings.cardioLine(program.cardio.sessionsPerWeek, program.cardio.minutesPerSession, program.cardio.weeklyMinutes),
                style = MaterialTheme.typography.titleMedium,
                color = Palette.azure,
            )
            Spacer(Modifier.height(8.dp))
            Quiet(strings.cardioBody)
            val examples = program.cardio.examples.mapNotNull { library.find(it)?.name?.of(strings.lang) }.take(3)
            if (examples.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(examples.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Palette.textSoft)
            }
        }

        // --- expectations
        GlassCard {
            SectionTitle(strings.outlookTitle)
            Spacer(Modifier.height(6.dp))
            Quiet(strings.outlookBody)
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                program.outlook.forEach { outlook ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            strings.metricName(outlook.metric),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.textSoft,
                            modifier = Modifier.weight(1f),
                        )
                        val value = when {
                            outlook.percent -> strings.percent(outlook.low, outlook.high)
                            outlook.metric == Metric.WEIGHT_DOWN || outlook.metric == Metric.WEIGHT_UP ->
                                strings.kgRange(outlook.low, outlook.high)
                            else -> strings.kgRange(outlook.low, outlook.high)
                        }
                        Text(value, style = MaterialTheme.typography.titleSmall, color = Palette.mint)
                    }
                }
            }
        }

        SecondaryButton(strings.methodLink, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.ArrowForward, onClick = onOpenMethod)
        // Rebuilding changes every session, so it asks first and says what
        // is kept (history and weights) — the copy existed but was never shown.
        SecondaryButton(strings.regenerate, modifier = Modifier.fillMaxWidth()) {
            confirmRegenerate = true
        }
        Spacer(Modifier.height(8.dp))
    }

    if (confirmRegenerate) {
        AlertDialog(
            onDismissRequest = { confirmRegenerate = false },
            containerColor = Palette.deep,
            titleContentColor = Palette.text,
            textContentColor = Palette.textSoft,
            title = { Text(strings.regenerate) },
            text = { Text(strings.regenerateBody) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRegenerate = false
                    state.regenerate()
                    expanded = null
                }) { Text(strings.regenerate, color = Palette.mint) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRegenerate = false }) {
                    Text(strings.cancel, color = Palette.textSoft)
                }
            },
        )
    }
}
