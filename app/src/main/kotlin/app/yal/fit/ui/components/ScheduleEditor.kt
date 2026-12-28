package app.yal.fit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yal.fit.domain.Schedule
import app.yal.fit.i18n.Strings
import app.yal.fit.ui.theme.Palette

/**
 * Chooses the training weekdays (Saturday first, matching the app's week)
 * and a start time for each. The presets are the spaced defaults the plan
 * used before weekday choice existed, so one tap restores a known-good week.
 * At least one day always stays selected: a plan with no training day is
 * not a plan.
 */
@Composable
fun ScheduleEditor(
    strings: Strings,
    days: List<Int>,
    timeByDay: Map<Int, Int>,
    onChange: (List<Int>, Map<Int, Int>) -> Unit,
) {
    val sorted = days.filter { it in 0..6 }.distinct().sorted()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // --- the week itself
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0..6).forEach { offset ->
                val selected = offset in sorted
                val label = strings.weekdayShort(offset)
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) Palette.mint.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.05f))
                        .border(
                            1.dp,
                            if (selected) Palette.mint.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f),
                            RoundedCornerShape(16.dp),
                        )
                        .clickable(role = Role.Button) {
                            if (selected) {
                                if (sorted.size > 1) onChange(sorted - offset, timeByDay - offset)
                            } else {
                                onChange(
                                    (sorted + offset).sorted(),
                                    timeByDay + (offset to (timeByDay[offset] ?: Schedule.DEFAULT_TIME_MINUTES)),
                                )
                            }
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (strings.isRtl) label.take(1) else label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) Palette.mint else Palette.textSoft,
                        fontSize = if (strings.isRtl) 15.sp else 12.sp,
                    )
                }
            }
        }

        // --- spaced presets
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(3, 4, 5, 6).forEach { count ->
                val preset = Schedule.offsets(count)
                val isPreset = sorted == preset
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isPreset) Palette.azure.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f))
                        .border(
                            1.dp,
                            if (isPreset) Palette.azure.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                            RoundedCornerShape(50),
                        )
                        .clickable(role = Role.Button) {
                            onChange(
                                preset,
                                preset.associateWith { timeByDay[it] ?: Schedule.DEFAULT_TIME_MINUTES },
                            )
                        }
                        .padding(horizontal = 13.dp, vertical = 9.dp),
                ) {
                    Text(
                        strings.daysPreset(count),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isPreset) Palette.azure else Palette.textSoft,
                    )
                }
            }
        }

        // --- a start time for every chosen day
        Label(strings.startTimeLabel)
        sorted.forEach { offset ->
            val minutes = timeByDay[offset] ?: Schedule.DEFAULT_TIME_MINUTES
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    strings.weekdayShort(offset),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.text,
                    modifier = Modifier.weight(1f),
                )
                TimeStepButton(Icons.Rounded.Remove, strings.startTimeLabel) {
                    val next = (minutes - 30).coerceIn(0, 23 * 60 + 30)
                    onChange(sorted, timeByDay + (offset to next))
                }
                Text(
                    strings.clock(minutes),
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.mint,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(68.dp),
                )
                TimeStepButton(Icons.Rounded.Add, strings.startTimeLabel) {
                    val next = (minutes + 30).coerceIn(0, 23 * 60 + 30)
                    onChange(sorted, timeByDay + (offset to next))
                }
            }
        }

        // --- recovery common sense, said once
        when {
            sorted.size >= 7 -> NoteBox(strings.noRestDayNote, accent = Palette.amber)
            sorted.size in 2..3 && hasConsecutiveDays(sorted) -> NoteBox(strings.consecutiveNote, accent = Palette.amber)
        }
    }
}

private fun hasConsecutiveDays(days: List<Int>): Boolean {
    val set = days.toSet()
    val adjacent = (0..5).any { it in set && (it + 1) in set }
    val wraps = 6 in set && 0 in set // Friday then Saturday, across the week edge
    return adjacent || wraps
}

@Composable
private fun TimeStepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = Palette.text, modifier = Modifier.size(18.dp))
    }
}
