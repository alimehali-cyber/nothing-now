package app.yal.fit.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
    data object EditProfile : Route
}

@Composable
fun AppRoot(state: AppState) {
    val strings = state.strings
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
}

@Composable
private fun HomeShell(state: AppState) {
    var route by remember { mutableStateOf<Route>(Route.Home) }
    var tab by remember { mutableIntStateOf(0) }
    val strings = state.strings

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
                                    onStart = { day -> route = Route.Session(day) },
                                    onOpenExercise = { id -> route = Route.Exercise(id) },
                                )
                                1 -> PlanScreen(
                                    state = state,
                                    onStart = { day -> route = Route.Session(day) },
                                    onOpenExercise = { id -> route = Route.Exercise(id) },
                                    onOpenMethod = { route = Route.Method },
                                )
                                2 -> ProgressScreen(state)
                                else -> ProfileScreen(
                                    state = state,
                                    onEdit = { route = Route.EditProfile },
                                    onMethod = { route = Route.Method },
                                )
                            }
                        }
                        Dock(
                            tab = tab,
                            onTab = { tab = it },
                            labels = listOf(strings.tabToday, strings.tabPlan, strings.tabProgress, strings.tabMe),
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
                )
                Route.Method -> MethodScreen(state = state, onClose = { route = Route.Home })
                Route.EditProfile -> EditProfileScreen(
                    state = state,
                    onDone = { route = Route.Home },
                    onCancel = { route = Route.Home },
                )
            }
        }
    }
}

@Composable
private fun Dock(tab: Int, onTab: (Int) -> Unit, labels: List<String>) {
    val icons: List<ImageVector> = listOf(Icons.Rounded.Home, Icons.Rounded.CalendarMonth, Icons.Rounded.Insights, Icons.Rounded.Person)
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .shadow(22.dp, RoundedCornerShape(34.dp), ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.3f))
                .clip(RoundedCornerShape(34.dp))
                .background(Brush.verticalGradient(listOf(Color(0xB80E1626), Color(0x990A101C))))
                .border(1.dp, Brush.verticalGradient(listOf(Palette.strokeTop, Palette.strokeBottom)), RoundedCornerShape(34.dp))
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            labels.forEachIndexed { index, label ->
                val selected = index == tab
                val capsule by animateColorAsState(
                    if (selected) Palette.selectedPill else Color.Transparent,
                    label = "dockCapsule",
                )
                Row(
                    Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .background(capsule)
                        .clickable(role = Role.Button) { onTab(index) }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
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
