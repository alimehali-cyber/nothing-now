package app.yal.fit

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import app.yal.fit.data.ThemeMode
import androidx.activity.enableEdgeToEdge
import app.yal.fit.ui.AppRoot
import app.yal.fit.ui.theme.YalTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var state: AppState
    private val flushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        state = AppState(applicationContext)
        setContent {
            // Reading the language here keeps the whole tree in one direction
            // and one typeface, and flips it the moment the setting changes.
            val themeMode = state.data.themeMode
            YalTheme(lang = state.data.lang, themeMode = themeMode) {
                // System-bar icon tint follows the theme (dark icons on Pretty).
                SideEffect {
                    val style = if (themeMode == ThemeMode.PRETTY) {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                AppRoot(state)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Bank the workout timer segment first (a synchronous state
        // update), so backgrounded time never counts as training time;
        // the session screen restarts the segment when it resumes.
        state.pauseDraftSegment()
        // Let queued saves land before the process can be reclaimed.
        flushScope.launch { state.flushSaves() }
    }
}
