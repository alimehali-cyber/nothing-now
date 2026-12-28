package app.yal.fit.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yal.fit.AppState
import app.yal.fit.LibraryState
import app.yal.fit.ui.components.AuroraBackground
import app.yal.fit.ui.components.PrimaryButton
import app.yal.fit.ui.components.Quiet
import app.yal.fit.ui.screens.EditProfileScreen
import app.yal.fit.ui.screens.CalibrationScreen
import app.yal.fit.ui.screens.ExerciseScreen
import app.yal.fit.ui.screens.MethodScreen
import app.yal.fit.ui.screens.OnboardingScreen
import app.yal.fit.ui.screens.PlanScreen
import app.yal.fit.ui.screens.ProfileScreen
import app.yal.fit.ui.screens.ProgressScreen
import app.yal.fit.ui.screens.LibraryScreen
import app.yal.fit.ui.screens.STEP_SCREENING
import app.yal.fit.ui.screens.SessionScreen
import app.yal.fit.ui.screens.TodayScreen
import app.yal.fit.ui.theme.SquircleCapsule
import app.yal.fit.ui.theme.SquircleShape
import app.yal.fit.ui.theme.Palette
import app.yal.fit.ui.theme.yal

sealed interface Route {
    data object Home : Route
    data class Session(val dayIndex: Int) : Route
    data class Exercise(val id: String, val dayIndex: Int? = null) : Route
    data class Calibration(val exerciseId: String, val returnTo: Route) : Route
    data object Method : Route
    data class EditProfile(val startStep: Int? = null) : Route
}

@Composable
fun AppRoot(state: AppState) {
    val strings = state.strings
    Box(Modifier.fillMaxSize()) {
        when {
            !state.ready -> BootScreen("", null)
            state.libraryState is LibraryState.Failed -> BootScreen(
                message = strings.loadError,
                retry = { state.reload() },
            )
            !state.data.onboarded || state.data.program == null -> AuroraBackground {
                OnboardingScreen(
                    state = state,
                    initial = state.data.profile,
                    editing = false,
                    onDone = { profile -> state.finishOnboarding(profile) },
                )
            }
            else -> HomeShell(state)
        }

        // A failed save is surfaced, never swallowed: the in-memory state is
        // still intact, and the next successful write clears this banner.
        if (state.saveFailed) {
            Box(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 10.dp, start = 20.dp, end = 20.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Row(
                    Modifier
                        .clip(SquircleCapsule())
                        .background(Palette.amber.copy(alpha = 0.16f))
                        .border(1.dp, Palette.amber.copy(alpha = 0.45f), SquircleCapsule())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Palette.amber))
                    Text(
                        strings.saveFailedNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.amber,
                    )
                }
            }
        }

        // Corrupted save file: the original is preserved untouched and
        // writes are blocked until the user picks a recovery path. There is
        // no dismiss-without-choosing, because any save would overwrite the
        // only copy of the data.
        val corruption = state.corruption
        if (corruption != null) {
            val clipboard = LocalClipboardManager.current
            AlertDialog(
                onDismissRequest = {},
                containerColor = Palette.deep,
                titleContentColor = Palette.text,
                textContentColor = Palette.textSoft,
                title = { Text(strings.corruptTitle) },
                text = {
                    Quiet(
                        if (corruption.newerVersion) strings.corruptNewerBody else strings.corruptBody,
                    )
                },
                confirmButton = {
                    TextButton(onClick = { state.retryLoad() }) {
                        Text(strings.corruptRetry, color = Palette.mint)
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(
                            onClick = { clipboard.setText(AnnotatedString(state.corruptedText())) },
                        ) {
                            Text(strings.corruptCopy, color = Palette.textSoft)
                        }
                        TextButton(onClick = { state.startFreshAfterCorruption() }) {
                            Text(strings.corruptStartFresh, color = Palette.amber)
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun HomeShell(state: AppState) {
    var route by remember { mutableStateOf<Route>(Route.Home) }
    var tab by remember { mutableIntStateOf(0) }
    val strings = state.strings

    // Starting a different day while an unfinished workout draft exists for
    // another day asks first (see the dialog below), so a live session is
    // never silently overwritten by a new one.
    var pendingSessionDay by remember { mutableStateOf<Int?>(null) }
    fun openSession(day: Int) {
        val draft = state.data.activeSession
        if (draft != null && draft.dayIndex != day) {
            pendingSessionDay = day
        } else {
            route = Route.Session(day)
        }
    }

    BackHandler(enabled = route != Route.Home) { route = Route.Home }

    AuroraBackground {
        Crossfade(targetState = route, label = "route") { current ->
            when (current) {
                Route.Home -> {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) {
                            when (tab) {
                                0 -> TodayScreen(
                                    state = state,
                                    onStart = { day -> openSession(day) },
                                    onOpenExercise = { id -> route = Route.Exercise(id) },
                                    onOpenScreening = { route = Route.EditProfile(STEP_SCREENING) },
                                )
                                1 -> PlanScreen(
                                    state = state,
                                    onStart = { day -> openSession(day) },
                                    onOpenExercise = { id -> route = Route.Exercise(id) },
                                    onOpenMethod = { route = Route.Method },
                                )
                                2 -> LibraryScreen(
                                    state = state,
                                    onOpenExercise = { id -> route = Route.Exercise(id) },
                                )
                                3 -> ProgressScreen(state)
                                else -> ProfileScreen(
                                    state = state,
                                    onEdit = { route = Route.EditProfile() },
                                    onMethod = { route = Route.Method },
                                )
                            }
                        }
                        Dock(
                            tab = tab,
                            onTab = { tab = it },
                            labels = listOf(strings.tabToday, strings.tabPlan, strings.tabLibrary, strings.tabProgress, strings.tabMe),
                        )
                    }
                }
                is Route.Session -> SessionScreen(
                    state = state,
                    dayIndex = current.dayIndex,
                    onClose = { route = Route.Home },
                    onOpenExercise = { id -> route = Route.Exercise(id, current.dayIndex) },
                    onCalibrate = { id -> route = Route.Calibration(id, current) },
                )
                is Route.Calibration -> CalibrationScreen(
                    state = state,
                    exerciseId = current.exerciseId,
                    onClose = { route = current.returnTo },
                )
                is Route.Exercise -> ExerciseScreen(
                    state = state,
                    exerciseId = current.id,
                    onClose = {
                        route = current.dayIndex?.let { Route.Session(it) } ?: Route.Home
                    },
                    onCalibrate = { id -> route = Route.Calibration(id, current) },
                    onOpenExercise = { id -> route = Route.Exercise(id, current.dayIndex) },
                )
                Route.Method -> MethodScreen(state = state, onClose = { route = Route.Home })
                is Route.EditProfile -> EditProfileScreen(
                    state = state,
                    startStep = current.startStep,
                    onDone = { route = Route.Home },
                    onCancel = { route = Route.Home },
                )
            }
        }

        val pendingDay = pendingSessionDay
        val liveDraft = state.data.activeSession
        if (pendingDay != null && liveDraft != null) {
            val focus = state.data.program?.days?.firstOrNull { it.index == liveDraft.dayIndex }
                ?.let { strings.focusName(it.focus) } ?: strings.todayTitle
            AlertDialog(
                onDismissRequest = { pendingSessionDay = null },
                containerColor = Palette.deep,
                titleContentColor = Palette.text,
                textContentColor = Palette.textSoft,
                title = { Text(strings.conflictTitle) },
                text = { Quiet(strings.conflictBody(focus)) },
                confirmButton = {
                    TextButton(onClick = {
                        pendingSessionDay = null
                        route = Route.Session(liveDraft.dayIndex)
                    }) { Text(strings.conflictResumeDraft, color = Palette.mint) }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            pendingSessionDay = null
                            state.clearActiveSession()
                            route = Route.Session(pendingDay)
                        }) { Text(strings.conflictAbandonStart, color = Palette.amber) }
                        TextButton(onClick = { pendingSessionDay = null }) {
                            Text(strings.cancel, color = Palette.textSoft)
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun Dock(tab: Int, onTab: (Int) -> Unit, labels: List<String>) {
    val icons: List<ImageVector> = listOf(Icons.Rounded.Home, Icons.Rounded.CalendarMonth, Icons.Rounded.FitnessCenter, Icons.Rounded.Insights, Icons.Rounded.Person)
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .shadow(22.dp, SquircleShape(34.dp), ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.3f))
                .clip(SquircleShape(34.dp))
                .background(Brush.verticalGradient(listOf(Color(0xB80E1626), Color(0x990A101C))))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                        start = Offset.Zero,
                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                    ),
                )
                .border(1.dp, Brush.verticalGradient(listOf(Palette.glassRim, Palette.strokeBottom)), SquircleShape(34.dp))
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            labels.forEachIndexed { index, label ->
                val selected = index == tab
                val capsule by animateColorAsState(
                    if (selected) Palette.selectedPill else Color.Transparent,
                    label = "dockCapsule",
                )
                val capsuleShape = SquircleCapsule()
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    if (pressed) 0.92f else 1f,
                    spring(dampingRatio = 0.6f, stiffness = 700f),
                    label = "dockGel",
                )
                Row(
                    Modifier
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(capsuleShape)
                        .background(capsule)
                        .border(
                            1.dp,
                            if (selected) Color.White.copy(alpha = 0.55f) else Color.Transparent,
                            capsuleShape,
                        )
                        .clickable(interactionSource = interaction, indication = null, role = Role.Button) { onTab(index) }
                        .padding(horizontal = if (labels.size > 4) 12.dp else 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(
                        icons[index],
                        contentDescription = label,
                        tint = if (selected) Palette.night else Palette.textQuiet,
                        modifier = Modifier.size(21.dp),
                    )
                    if (selected) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = Palette.night, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun BootScreen(message: String, retry: (() -> Unit)?) {
    val strings = yal()
    AuroraBackground {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(strings.appName, style = MaterialTheme.typography.displayMedium, color = Palette.text)
            Box(Modifier.padding(top = 10.dp))
            Quiet(strings.tagline)
            if (message.isNotEmpty()) {
                Box(Modifier.padding(top = 24.dp))
                Quiet(message)
                if (retry != null) {
                    Box(Modifier.padding(top = 16.dp)) {
                        PrimaryButton(strings.retry, onClick = retry)
                    }
                }
            }
        }
    }
}
