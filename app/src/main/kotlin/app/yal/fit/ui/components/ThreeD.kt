package app.yal.fit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.yal.fit.AppState
import app.yal.fit.data.ExerciseInfo
import app.yal.fit.data.Sex
import app.yal.fit.ui.theme.SquircleShape
import app.yal.fit.ui.theme.Palette
import app.talktofit.exerciseplayer.Exercise
import app.talktofit.exerciseplayer.ExercisePlayer
import app.talktofit.exerciseplayer.ExerciseSex
import app.talktofit.exerciseplayer.ExerciseTheme

/**
 * A 3D body, drawn live by the player that ships with the app.
 *
 * The player keeps its own camera, so dragging turns the body, a pinch zooms and
 * a tap on a muscle isolates it. Nothing here is a video or a picture.
 */
@Composable
fun ThreeDExercise(
    info: ExerciseInfo,
    state: AppState,
    sex: Sex,
    modifier: Modifier = Modifier,
    corner: Dp = 26.dp,
    playing: Boolean = true,
    speed: Float = 1f,
    muscle: Int = 0,
    mistakeId: String? = null,
    wrong: Boolean = true,
    frame: Int? = null,
    onFrame: (Int) -> Unit = {},
    onError: (String) -> Unit = {},
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val strings = state.strings
    val exercise: Exercise = remember(info.id, strings.lang) {
        state.library?.playerExercise(info, strings.lang)
            ?: Exercise(info.id, info.name.of(strings.lang), info.frames, info.fps, emptyList(), emptyList())
    }
    val mistake = remember(exercise, mistakeId) { exercise.mistakes.firstOrNull { it.id == mistakeId } }
    var internalMuscle by remember(info.id) { mutableStateOf(muscle) }
    var failed by remember(info.id) { mutableStateOf(false) }
    val shownMuscle = if (muscle != 0) muscle else internalMuscle
    val shape = SquircleShape(corner) as androidx.compose.ui.graphics.Shape

    Box(
        modifier
            .clip(shape)
            .background(Color(0xFF0B1A2E))
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape),
    ) {
        ExercisePlayer(
            exercise = exercise,
            library = state.playerLibrary,
            modifier = Modifier.fillMaxSize(),
            sex = if (sex == Sex.MALE) ExerciseSex.MALE else ExerciseSex.FEMALE,
            playing = playing,
            speed = speed,
            frame = frame,
            mistake = mistake,
            wrong = wrong,
            muscle = shownMuscle.takeIf { it > 0 },
            theme = ExerciseTheme.DARK,
            accent = Palette.mint,
            onMuscle = { internalMuscle = it },
            onFrame = onFrame,
            onError = {
                failed = true
                onError(it.message ?: "3D")
            },
        )
        // A soft edge so the render blends into the glass around it.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Transparent, Color(0xFF060A12).copy(alpha = 0.55f)),
                    ),
                ),
        )
        if (failed) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    strings.playerError,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = Palette.textSoft,
                )
            }
        }
        Box(Modifier.fillMaxSize().padding(12.dp)) {
            overlay()
        }
    }
}
