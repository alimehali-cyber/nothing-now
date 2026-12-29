package app.yal.fit.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.yal.fit.AppState
import app.yal.fit.domain.Science
import app.yal.fit.domain.forPlanning
import app.yal.fit.ui.components.GlassCard
import app.yal.fit.ui.components.Label
import app.yal.fit.ui.components.NoteBox
import app.yal.fit.ui.components.PrimaryButton
import app.yal.fit.ui.components.Quiet
import app.yal.fit.ui.components.RoundIconButton
import app.yal.fit.ui.components.SecondaryButton
import app.yal.fit.ui.components.SectionTitle
import app.yal.fit.ui.components.Tag
import app.yal.fit.ui.components.ThreeDExercise
import app.yal.fit.ui.theme.Palette
import kotlin.math.roundToInt

/**
 * The first time a movement is trained, the app does not want to guess a weight
 * and be wrong for a month. It runs a short ramp instead: start light, report how
 * it felt, and stop at the first set that felt like work. The result is stored as
 * the working weight and the estimate steps back.
 */
@Composable
fun CalibrationScreen(
    state: AppState,
    exerciseId: String,
    onClose: () -> Unit,
) {
    val strings = state.strings
    val library = state.library ?: return
    val profile = state.data.profile ?: return
    val info = library.find(exerciseId) ?: return
    // System back returns like the Close button (to the session or
    // exercise page this was opened from), not Home.
    BackHandler { onClose() }
    val start = Science.startingLoad(info, profile.forPlanning(), 8, 2)

    var playing by remember(exerciseId) { mutableStateOf(true) }
    var weight by remember(exerciseId) {
        mutableFloatStateOf(roundToStep(start.kg * 0.45f).coerceAtLeast(2.5f))
    }
    var step by remember(exerciseId) { mutableIntStateOf(1) }
    var result by remember(exerciseId) { mutableStateOf<Float?>(null) }
    val bodyweight = start.bodyweight
    // The ramp never suggests beyond twice the estimate's top end.
    val capKg = (start.kgHigh * 2f).coerceAtLeast(50f)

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
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.Rounded.Close, label = strings.close, onClick = onClose)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(strings.calibrateTitle, style = MaterialTheme.typography.titleLarge, color = Palette.text)
                Text(info.name.of(strings.lang), style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
            }
            Tag(strings.threeD, Palette.mint)
        }

        Box(Modifier.fillMaxWidth().height(250.dp)) {
            ThreeDExercise(
                info = info,
                state = state,
                sex = state.data.bodyModel,
                modifier = Modifier.fillMaxSize(),
                playing = playing,
                speed = 0.8f,
                overlay = {
                    RoundIconButton(
                        icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        label = if (playing) strings.pause else strings.play,
                        modifier = Modifier.align(Alignment.BottomEnd),
                        onClick = { playing = !playing },
                    )
                },
            )
        }

        if (bodyweight) {
            NoteBox(strings.bodyweightHint, accent = Palette.azure)
            Quiet(strings.calibrateHint)
            PrimaryButton(strings.done, modifier = Modifier.fillMaxWidth()) {
                state.saveCalibration(info.id, 0f, 0)
                onClose()
            }
            Spacer(Modifier.height(16.dp))
            return@Column
        }

        if (result == null) {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(strings.calibrateTitle)
                    Spacer(Modifier.weight(1f))
                    Tag("${strings.n(step)} / ${strings.n(4)}", Palette.azure)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    strings.calibrateBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.textSoft,
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepIcon(Icons.Rounded.Remove) { weight = (weight - 2.5f).coerceAtLeast(2.5f) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Label(strings.weightHint)
                        Text(
                            strings.kg(weight),
                            style = MaterialTheme.typography.displaySmall,
                            color = Palette.text,
                        )
                    }
                    StepIcon(Icons.Rounded.Add) { weight = (weight + 2.5f).coerceAtMost(capKg) }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    strings.startingLoadHint + ": " + strings.kgRange(start.kgLow, start.kgHigh),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.textQuiet,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton(strings.calibrateLight, modifier = Modifier.weight(1f)) {
                        // Always visibly heavier: rounding alone can stall
                        // at small weights (2.5 * 1.2 rounds back to 2.5).
                        weight = maxOf(roundToStep(weight * 1.2f), weight + 2.5f).coerceAtMost(capKg)
                        step = (step + 1).coerceAtMost(4)
                    }
                    SecondaryButton(strings.calibrateHeavy, modifier = Modifier.weight(1f)) {
                        result = roundToStep(weight * 0.85f).coerceAtLeast(2.5f)
                    }
                }
                Spacer(Modifier.height(10.dp))
                PrimaryButton(strings.calibrateRight, modifier = Modifier.fillMaxWidth()) {
                    result = weight
                }
            }
        } else {
            GlassCard(tint = Palette.mint.copy(alpha = 0.08f)) {
                SectionTitle(strings.calibrateResult)
                Spacer(Modifier.height(10.dp))
                Text(
                    strings.kg(result ?: 0f),
                    style = MaterialTheme.typography.displayLarge,
                    color = Palette.mint,
                )
                Spacer(Modifier.height(8.dp))
                Quiet(strings.calibrateHint)
                Spacer(Modifier.height(18.dp))
                PrimaryButton(strings.save, modifier = Modifier.fillMaxWidth()) {
                    state.saveCalibration(info.id, result ?: 0f, 8)
                    onClose()
                }
                Spacer(Modifier.height(8.dp))
                SecondaryButton(strings.retry, modifier = Modifier.fillMaxWidth()) {
                    result = null
                    step = 1
                    weight = roundToStep(start.kg * 0.45f).coerceAtLeast(2.5f)
                }
            }
        }

        Quiet(strings.calibrateHint)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun StepIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Palette.strokeSoft)
            .border(1.dp, Palette.strokeSoft, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Palette.text, modifier = Modifier.size(20.dp))
    }
}

private fun roundToStep(value: Float): Float = (value / 2.5f).roundToInt() * 2.5f
