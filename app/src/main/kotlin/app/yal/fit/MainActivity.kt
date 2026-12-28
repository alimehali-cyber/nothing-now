package app.yal.fit

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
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
            YalTheme(lang = state.data.lang) {
                AppRoot(state)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Let queued saves land before the process can be reclaimed.
        flushScope.launch { state.flushSaves() }
    }
}
