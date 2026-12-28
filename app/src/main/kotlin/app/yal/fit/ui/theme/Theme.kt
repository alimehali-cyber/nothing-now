package app.yal.fit.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yal.fit.R
import app.yal.fit.data.Lang
import app.yal.fit.i18n.EnStrings
import app.yal.fit.i18n.FaStrings
import app.yal.fit.i18n.Strings

/** The colours of the app: a dark night sky with a few lights in it. */
object Palette {
    val night = Color(0xFF060A12)
    val deep = Color(0xFF0A101C)
    val glassTop = Color(0x26FFFFFF)
    val glassBottom = Color(0x0DFFFFFF)
    val glassStrong = Color(0x30FFFFFF)
    /** Diagonal sheen a light source leaves across a liquid-glass pane. */
    val glassSheen = Color(0x2BFFFFFF)
    /** Deep-tint stop at the foot of a glass pane (light bending through thickness). */
    val glassDeep = Color(0x2E0A101C)
    /** Bright rim light for glass edges and selected capsules. */
    val glassRim = Color(0x73FFFFFF)
    val strokeTop = Color(0x5CFFFFFF)
    /** Catch-light along the top edge of a glass surface (visionOS-style specular). */
    val specularTop = Color(0x8CFFFFFF)
    /** The bright capsule behind the selected tab / primary surface. */
    val selectedPill = Color(0xF5F9FF)
    val strokeBottom = Color(0x0DFFFFFF)
    val text = Color(0xFFF3F7FC)
    val textSoft = Color(0xB8C9D6E8)
    val textQuiet = Color(0x80A5B6CC)
    val mint = Color(0xFF5FE3B4)
    val azure = Color(0xFF6FA8FF)
    val lilac = Color(0xFFB18CFF)
    val amber = Color(0xFFFFC978)
    val coral = Color(0xFFFF8A7A)
    val onAccent = Color(0xFF06110E)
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

// Continuous corners at every Material size: dialogs, menus and fields
// inherit the same squircle family as the custom glass surfaces.
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(30.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

private val AppColors = darkColorScheme(
    primary = Palette.mint,
    onPrimary = Palette.onAccent,
    secondary = Palette.azure,
    background = Palette.night,
    onBackground = Palette.text,
    surface = Palette.deep,
    onSurface = Palette.text,
    surfaceVariant = Palette.glassStrong,
    onSurfaceVariant = Palette.textSoft,
    outline = Palette.strokeTop,
    error = Palette.coral,
)

val LocalStrings = staticCompositionLocalOf<Strings> { FaStrings() }

@Composable
fun yal(): Strings = LocalStrings.current

fun stringsFor(lang: Lang): Strings = if (lang == Lang.FA) FaStrings() else EnStrings()

@Composable
fun YalTheme(lang: Lang, content: @Composable () -> Unit) {
    val strings = remember(lang) { stringsFor(lang) }
    val direction = if (strings.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalLayoutDirection provides direction,
    ) {
        MaterialTheme(colorScheme = AppColors, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
