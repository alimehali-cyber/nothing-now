package app.yal.fit

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.yal.fit.ui.AppRoot
import app.yal.fit.ui.theme.YalTheme

class MainActivity : ComponentActivity() {

    private lateinit var state: AppState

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
}
