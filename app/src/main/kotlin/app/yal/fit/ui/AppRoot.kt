package app.yal.fit.ui

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import kotlin.math.roundToInt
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
                        .clip(RoundedCornerShape(50))
                        .background(Palette.amber.copy(alpha = 0.16f))
                        .border(1.dp, Palette.amber.copy(alpha = 0.45f), RoundedCornerShape(50))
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

/**
 * The floating pill dock — a stadium-shaped glass capsule, never a squircle.
 * The selection pill springs between tabs with a damped spring, follows a
 * finger dragged across the bar (switching as tab centres are crossed),
 * lifts like a lens while pressed, and carries a soft highlight that tracks
 * the fingertip. This is the interaction model of Kyant's Backdrop sample
 * tab bar, implemented in-house (see docs/DESIGN.md).
 */
@Composable
private fun Dock(tab: Int, onTab: (Int) -> Unit, labels: List<String>) {
    val icons: List<ImageVector> = listOf(Icons.Rounded.Home, Icons.Rounded.CalendarMonth, Icons.Rounded.FitnessCenter, Icons.Rounded.Insights, Icons.Rounded.Person)
    val count = labels.size
    val haptics = LocalHapticFeedback.current
    val currentTab by rememberUpdatedState(tab)
    val currentOnTab by rememberUpdatedState(onTab)
    // Row order flips in RTL and CenterStart is the right edge there, while
    // Modifier.offset and pointer coordinates stay physical — so pill
    // travel and pointer-to-tab math mirror in RTL. Handlers read the
    // updated value (their pointerInput blocks are keyed only on count).
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentRtl by rememberUpdatedState(rtl)

    // Continuous selection in tab units: springs to the chosen tab, follows
    // the finger while dragging.
    val pos = remember { Animatable(tab.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    var fingerX by remember { mutableFloatStateOf(0f) }
    var dragStartX by remember { mutableFloatStateOf(0f) }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    var dragFraction by remember { mutableFloatStateOf(tab.toFloat()) }

    LaunchedEffect(tab, dragging) {
        if (!dragging) {
            pos.animateTo(tab.toFloat(), spring(dampingRatio = 0.72f, stiffness = 420f))
        }
    }
    // While dragging the pill follows the latest finger fraction;
    // collectLatest cancels superseded snaps, so on release no stale snap
    // can race the settle spring.
    LaunchedEffect(dragging) {
        if (dragging) {
            snapshotFlow { dragFraction }.collectLatest { value -> pos.snapTo(value) }
        }
    }
    val swell by animateFloatAsState(
        if (pressed || dragging) 0.985f else 1f,
        spring(dampingRatio = 0.6f, stiffness = 520f),
        label = "dockSwell",
    )
    val lift by animateFloatAsState(
        if (pressed || dragging) 1.05f else 1f,
        spring(dampingRatio = 0.55f, stiffness = 620f),
        label = "dockLift",
    )

    val pillShape = RoundedCornerShape(50)
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                // Explicit height: the tab slots use fillMaxHeight, which
                // would otherwise claim the full incoming max height and
                // crush the weighted content above the dock.
                .height(60.dp)
                .graphicsLayer { scaleX = swell; scaleY = swell }
                .shadow(20.dp, pillShape, ambientColor = Palette.shadowAmbient, spotColor = Palette.shadowSpot)
                .clip(pillShape)
                .background(Brush.verticalGradient(listOf(Palette.glassTop, Palette.glassBottom, Palette.glassDeep)))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Palette.glassSheen, Color.Transparent),
                        start = Offset.Zero,
                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                    ),
                )
                .drawBehind {
                    if (pressed || dragging) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Palette.specularTop.copy(alpha = if (Palette.isLight) 0.35f else 0.16f),
                                    Color.Transparent,
                                ),
                                center = Offset(fingerX, size.height / 2f),
                                radius = size.width * 0.32f,
                            ),
                        )
                    }
                }
                .border(1.dp, Brush.verticalGradient(listOf(Palette.glassRim, Palette.strokeBottom)), pillShape)
                .pointerInput(count) {
                    val padPx = 6.dp.toPx()
                    detectTapGestures(
                        onPress = { offset ->
                            fingerX = offset.x
                            pressed = true
                            try {
                                tryAwaitRelease()
                            } finally {
                                // A cancelled press (drag takeover or a
                                // vertical slide-off) must not stick pressed.
                                if (!dragging) pressed = false
                            }
                        },
                        onTap = { offset ->
                            val slotPx = (size.width - padPx * 2f) / count
                            val fromLeft = ((offset.x - padPx) / slotPx).toInt().coerceIn(0, count - 1)
                            val index = if (currentRtl) count - 1 - fromLeft else fromLeft
                            if (index != currentTab) {
                                currentOnTab(index)
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                    )
                }
                .pointerInput(count) {
                    val padPx = 6.dp.toPx()
                    // Width read live at event time: this block is keyed only
                    // on count, and rotation/resize (handled without
                    // recreation via configChanges) must not leave it stale.
                    val fractionAt: (Float) -> Float = { x ->
                        val slotPx = (size.width - padPx * 2f) / count
                        val fromLeft = ((x - padPx) / slotPx - 0.5f).coerceIn(0f, (count - 1).toFloat())
                        if (currentRtl) (count - 1).toFloat() - fromLeft else fromLeft
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragStartX = offset.x
                            dragTotal = 0f
                            fingerX = offset.x
                            dragFraction = fractionAt(offset.x)
                            dragging = true
                            pressed = true
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragTotal += dragAmount
                            val x = (dragStartX + dragTotal).coerceIn(padPx, size.width - padPx)
                            fingerX = x
                            val fx = fractionAt(x)
                            dragFraction = fx
                            val nearest = fx.roundToInt()
                            if (nearest != currentTab) {
                                currentOnTab(nearest)
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onDragEnd = { dragging = false; pressed = false },
                        onDragCancel = { dragging = false; pressed = false },
                    )
                }
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            val slot = (maxWidth - 12.dp) / count
            // The selection pill: springs between tabs, lifts like a lens
            // while the finger is down.
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    // CenterStart is the right edge in RTL and offset is
                    // physical, so the pill travels leftwards there.
                    .offset(x = if (rtl) -(slot * pos.value) else slot * pos.value)
                    .width(slot)
                    .height(48.dp)
                    .graphicsLayer { scaleX = lift; scaleY = lift }
                    .shadow(10.dp, pillShape, ambientColor = Palette.shadowAmbient, spotColor = Palette.dockSelectedStart.copy(alpha = 0.35f))
                    .clip(pillShape)
                    .background(Brush.verticalGradient(listOf(Palette.dockSelectedStart, Palette.dockSelectedEnd)))
                    .border(1.dp, Palette.specularTop.copy(alpha = 0.6f), pillShape),
            )
            Row(Modifier.fillMaxWidth().align(Alignment.CenterStart)) {
                labels.forEachIndexed { index, label ->
                    val closeness = (1f - abs(pos.value - index)).coerceIn(0f, 1f)
                    val ink = lerp(Palette.textQuiet, Palette.onDockSelected, closeness)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics(mergeDescendants = true) {
                                role = Role.Tab
                                selected = index == tab
                                onClick { onTab(index); true }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val iconScale = 1f + 0.16f * closeness
                            Icon(
                                icons[index],
                                contentDescription = null,
                                tint = ink,
                                modifier = Modifier.size(21.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                            )
                            if (closeness > 0.04f) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Palette.onDockSelected.copy(alpha = closeness),
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(top = 1.dp),
                                )
                            }
                        }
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
            Box(Modifier.padding(top = 8.dp))
            Text(strings.creatorCredit, style = MaterialTheme.typography.labelMedium, color = Palette.textQuiet)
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
