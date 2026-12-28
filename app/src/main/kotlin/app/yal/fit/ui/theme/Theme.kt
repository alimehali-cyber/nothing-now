package app.yal.fit.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yal.fit.R
import app.yal.fit.data.Lang
import app.yal.fit.data.ThemeMode
import app.yal.fit.i18n.EnStrings
import app.yal.fit.i18n.FaStrings
import app.yal.fit.i18n.Strings

/**
 * The colours of the app, as one token table per theme.
 *
 * Two looks share every token: **Midnight**, the original dark night sky,
 * and **Pretty**, a clean light theme of white space, ice blue, navy and
 * burgundy. Fields are snapshot state, so [apply] swaps the whole table
 * atomically and every reader recomposes; [YalTheme] calls it whenever the
 * persisted mode changes. Semantic colours (mint/azure/amber…) keep their
 * hues in both themes but darken on Pretty so they stay legible on white.
 */
object Palette {
    var isLight: Boolean by mutableStateOf(false)
    var night: Color by mutableStateOf(Color(0xFF060A12))
    var deep: Color by mutableStateOf(Color(0xFF0A101C))
    var glassTop: Color by mutableStateOf(Color(0x26FFFFFF))
    var glassBottom: Color by mutableStateOf(Color(0x0DFFFFFF))
    var glassStrong: Color by mutableStateOf(Color(0x30FFFFFF))
    /** Diagonal sheen a light source leaves across a liquid-glass pane. */
    var glassSheen: Color by mutableStateOf(Color(0x2BFFFFFF))
    /** Deep-tint stop at the foot of a glass pane (light bending through thickness). */
    var glassDeep: Color by mutableStateOf(Color(0x2E0A101C))
    /** Bright rim light for glass edges and selected capsules. */
    var glassRim: Color by mutableStateOf(Color(0x73FFFFFF))
    var strokeTop: Color by mutableStateOf(Color(0x5CFFFFFF))
    /** Catch-light along the top edge of a glass surface (visionOS-style specular). */
    var specularTop: Color by mutableStateOf(Color(0x8CFFFFFF))
    /** The bright capsule behind the selected tab / primary surface. */
    var selectedPill: Color by mutableStateOf(Color(0xF5F9FF))
    var strokeBottom: Color by mutableStateOf(Color(0x0DFFFFFF))
    var text: Color by mutableStateOf(Color(0xFFF3F7FC))
    var textSoft: Color by mutableStateOf(Color(0xB8C9D6E8))
    var textQuiet: Color by mutableStateOf(Color(0x80A5B6CC))
    var mint: Color by mutableStateOf(Color(0xFF5FE3B4))
    var azure: Color by mutableStateOf(Color(0xFF6FA8FF))
    var lilac: Color by mutableStateOf(Color(0xFFB18CFF))
    var amber: Color by mutableStateOf(Color(0xFFFFC978))
    var coral: Color by mutableStateOf(Color(0xFFFF8A7A))
    var onAccent: Color by mutableStateOf(Color(0xFF06110E))
    /** Primary action accent: mint on Midnight, burgundy on Pretty. */
    var accent: Color by mutableStateOf(Color(0xFF5FE3B4))
    /** Secondary accent: azure on Midnight, navy on Pretty. */
    var accentSecondary: Color by mutableStateOf(Color(0xFF6FA8FF))
    /** Page background gradient (top → bottom). */
    var pageTop: Color by mutableStateOf(Color(0xFF0C182B))
    var pageBottom: Color by mutableStateOf(Color(0xFF060A12))
    var shadowAmbient: Color by mutableStateOf(Color.Black.copy(alpha = 0.55f))
    var shadowSpot: Color by mutableStateOf(Color(0xFF6FA8FF).copy(alpha = 0.20f))
    /** Thickness shade at the foot of a glass pane. */
    var footShade: Color by mutableStateOf(Color.Black.copy(alpha = 0.14f))
    /** Soft unselected control fills / borders on glass. */
    var fillSoft: Color by mutableStateOf(Color.White.copy(alpha = 0.06f))
    var fillFaint: Color by mutableStateOf(Color.White.copy(alpha = 0.05f))
    var strokeSoft: Color by mutableStateOf(Color.White.copy(alpha = 0.14f))
    var hairline: Color by mutableStateOf(Color.White.copy(alpha = 0.14f))
    /** Selected Dock pill gradient + the ink that sits on it. */
    var dockSelectedStart: Color by mutableStateOf(Color(0xFFFFFFFF))
    var dockSelectedEnd: Color by mutableStateOf(Color(0xFFDCE9FF))
    var onDockSelected: Color by mutableStateOf(Color(0xFF060A12))
    /** Primary button gradient (white on Midnight, burgundy→navy on Pretty). */
    var actionStart: Color by mutableStateOf(Color(0xFFFFFFFF))
    var actionEnd: Color by mutableStateOf(Color(0xFFDCE9FF))
    /** Card inner padding; Pretty breathes a little more. */
    var cardPadding: Dp by mutableStateOf(22.dp)

    fun apply(mode: ThemeMode) {
        if (mode == ThemeMode.DARK) {
            isLight = false
            night = Color(0xFF060A12)
            deep = Color(0xFF0A101C)
            glassTop = Color(0x26FFFFFF)
            glassBottom = Color(0x0DFFFFFF)
            glassStrong = Color(0x30FFFFFF)
            glassSheen = Color(0x2BFFFFFF)
            glassDeep = Color(0x2E0A101C)
            glassRim = Color(0x73FFFFFF)
            strokeTop = Color(0x5CFFFFFF)
            specularTop = Color(0x8CFFFFFF)
            selectedPill = Color(0xF5F9FF)
            strokeBottom = Color(0x0DFFFFFF)
            text = Color(0xFFF3F7FC)
            textSoft = Color(0xB8C9D6E8)
            textQuiet = Color(0x80A5B6CC)
            mint = Color(0xFF5FE3B4)
            azure = Color(0xFF6FA8FF)
            lilac = Color(0xFFB18CFF)
            amber = Color(0xFFFFC978)
            coral = Color(0xFFFF8A7A)
            onAccent = Color(0xFF06110E)
            accent = Color(0xFF5FE3B4)
            accentSecondary = Color(0xFF6FA8FF)
            pageTop = Color(0xFF0C182B)
            pageBottom = Color(0xFF060A12)
            shadowAmbient = Color.Black.copy(alpha = 0.55f)
            shadowSpot = Color(0xFF6FA8FF).copy(alpha = 0.20f)
            footShade = Color.Black.copy(alpha = 0.14f)
            fillSoft = Color.White.copy(alpha = 0.06f)
            fillFaint = Color.White.copy(alpha = 0.05f)
            strokeSoft = Color.White.copy(alpha = 0.14f)
            hairline = Color.White.copy(alpha = 0.14f)
            dockSelectedStart = Color(0xFFFFFFFF)
            dockSelectedEnd = Color(0xFFDCE9FF)
            onDockSelected = Color(0xFF060A12)
            actionStart = Color(0xFFFFFFFF)
            actionEnd = Color(0xFFDCE9FF)
            cardPadding = 22.dp
        } else {
            // Pretty: white space, ice blue, navy ink, burgundy accents.
            isLight = true
            night = Color(0xFFF7FAFC)
            deep = Color(0xFFFFFFFF)
            glassTop = Color(0xB8FFFFFF)
            glassBottom = Color(0x59FFFFFF)
            glassStrong = Color(0xD9FFFFFF)
            glassSheen = Color(0x8CFFFFFF)
            glassDeep = Color(0x0F0A1F44)
            glassRim = Color(0x400A1F44)
            strokeTop = Color(0x330A1F44)
            specularTop = Color(0x99FFFFFF)
            selectedPill = Color(0xFF7F1233)
            strokeBottom = Color(0x1F0A1F44)
            text = Color(0xFF10234B)
            textSoft = Color(0xB310234B)
            textQuiet = Color(0x8010234B)
            mint = Color(0xFF0E9F7A)
            azure = Color(0xFF2E63B8)
            lilac = Color(0xFFA64D79)
            amber = Color(0xFFB97A12)
            coral = Color(0xFFD8503C)
            onAccent = Color(0xFFFFFFFF)
            accent = Color(0xFF7F1233)
            accentSecondary = Color(0xFF1B3A6B)
            pageTop = Color(0xFFFFFFFF)
            pageBottom = Color(0xFFEFF6FA)
            shadowAmbient = Color(0xFF0A1F44).copy(alpha = 0.16f)
            shadowSpot = Color(0xFF0A1F44).copy(alpha = 0.10f)
            footShade = Color(0xFF0A1F44).copy(alpha = 0.07f)
            fillSoft = Color.White.copy(alpha = 0.62f)
            fillFaint = Color.White.copy(alpha = 0.45f)
            strokeSoft = Color(0xFF0A1F44).copy(alpha = 0.14f)
            hairline = Color(0xFF0A1F44).copy(alpha = 0.12f)
            dockSelectedStart = Color(0xFF8E1B3F)
            dockSelectedEnd = Color(0xFF16336B)
            onDockSelected = Color(0xFFFFFFFF)
            actionStart = Color(0xFF8E1B3F)
            actionEnd = Color(0xFF16336B)
            cardPadding = 26.dp
        }
    }
}

val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semi_bold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
    Font(R.font.vazirmatn_extra_bold, FontWeight.ExtraBold),
)

/** Line heights are generous because Persian needs the room under the baseline. */
private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, lineHeight = 56.sp, letterSpacing = 0.sp),
    displayMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 47.sp),
    displaySmall = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 44.sp),
    headlineLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 31.sp, lineHeight = 44.sp),
    headlineMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold, fontSize = 25.sp, lineHeight = 37.sp),
    headlineSmall = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 27.sp),
    titleSmall = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 28.sp),
    bodyMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Normal, fontSize = 14.5.sp, lineHeight = 25.sp),
    bodySmall = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp),
    labelMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 19.sp),
    labelSmall = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, lineHeight = 16.sp),
)

// Material3's Shapes must be CornerBasedShape in this Compose version, so
// the Material scale stays rounded-rect; custom surfaces use the squircle
// family on large cards only (see docs/DESIGN.md).
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(30.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

// Literal colours (not Palette) so the scheme is correct the first frame a
// mode is shown; Palette.apply runs in a SideEffect right after.
private val MidnightColors = darkColorScheme(
    primary = Color(0xFF5FE3B4),
    onPrimary = Color(0xFF06110E),
    secondary = Color(0xFF6FA8FF),
    background = Color(0xFF060A12),
    onBackground = Color(0xFFF3F7FC),
    surface = Color(0xFF0A101C),
    onSurface = Color(0xFFF3F7FC),
    surfaceVariant = Color(0x30FFFFFF),
    onSurfaceVariant = Color(0xB8C9D6E8),
    outline = Color(0x5CFFFFFF),
    error = Color(0xFFFF8A7A),
)

private val PrettyColors = lightColorScheme(
    primary = Color(0xFF7F1233),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF1B3A6B),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF7FAFC),
    onBackground = Color(0xFF10234B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF10234B),
    surfaceVariant = Color(0xFFE3EEF6),
    onSurfaceVariant = Color(0xB310234B),
    outline = Color(0x330A1F44),
    error = Color(0xFFD8503C),
)

val LocalStrings = staticCompositionLocalOf<Strings> { FaStrings() }

@Composable
fun yal(): Strings = LocalStrings.current

fun stringsFor(lang: Lang): Strings = if (lang == Lang.FA) FaStrings() else EnStrings()

@Composable
fun YalTheme(lang: Lang, themeMode: ThemeMode = ThemeMode.DARK, content: @Composable () -> Unit) {
    val strings = remember(lang) { stringsFor(lang) }
    val direction = if (strings.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    SideEffect { Palette.apply(themeMode) }
    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalLayoutDirection provides direction,
    ) {
        MaterialTheme(
            colorScheme = if (themeMode == ThemeMode.PRETTY) PrettyColors else MidnightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
