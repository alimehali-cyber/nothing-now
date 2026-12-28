package app.yal.fit.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * A continuous-corner ("squircle") rectangle: the superellipse family
 * visionOS/iOS screens use, where the curve leaves the straight edge
 * gradually instead of switching abruptly from line to circle
 * (WWDC25 "Meet Liquid Glass"; Figma's 60% corner smoothing preset is
 * the equivalent in design tools). [smoothing] is the superellipse
 * exponent: 2 is a plain circle-cornered rounded rect, 4 is the
 * full-bodied squircle used across this app, higher runs squarer.
 *
 * Extends [CornerBasedShape] so it drops straight into Material3
 * `Shapes` (dialogs, menus, fields) as well as custom modifiers.
 */
class SquircleShape(
    private val radius: Dp,
    private val smoothing: Float = DEFAULT_SMOOTHING,
) : CornerBasedShape(CornerSize(radius), CornerSize(radius), CornerSize(radius), CornerSize(radius)) {

    // CornerBasedShape.createOutline is final and delegates here; the
    // rounded-rect outline is where the superellipse path is built. The
    // per-corner radii it passes in are ignored — this shape's corners all
    // come from its own radius (converted with the layout density).
    protected override fun createRoundedRectOutline(
        size: Size,
        topStartRadius: Float,
        topEndRadius: Float,
        bottomEndRadius: Float,
        bottomStartRadius: Float,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Rectangle(size.toRect())
        val r = minOf(with(density) { radius.toPx() }, w / 2f, h / 2f)
        if (r <= 0f) return Outline.Rectangle(size.toRect())
        val exponent = 2f / smoothing.coerceAtLeast(2f)
        val path = Path()
        path.moveTo(r, 0f)
        path.lineTo(w - r, 0f)
        corner(path, w - r, r, startDegrees = -90f, r = r, exponent = exponent)
        path.lineTo(w, h - r)
        corner(path, w - r, h - r, startDegrees = 0f, r = r, exponent = exponent)
        path.lineTo(r, h)
        corner(path, r, h - r, startDegrees = 90f, r = r, exponent = exponent)
        path.lineTo(0f, r)
        corner(path, r, r, startDegrees = 180f, r = r, exponent = exponent)
        path.close()
        return Outline.Generic(path)
    }

    private fun corner(path: Path, cx: Float, cy: Float, startDegrees: Float, r: Float, exponent: Float) {
        for (step in 1..STEPS) {
            val radians = Math.toRadians((startDegrees + 90f * step / STEPS).toDouble()).toFloat()
            val c = cos(radians)
            val s = sin(radians)
            val x = cx + r * c.sign * abs(c).pow(exponent)
            val y = cy + r * s.sign * abs(s).pow(exponent)
            path.lineTo(x, y)
        }
    }

    // Material shape interpolation asks for lerped corners via copy(); the
    // squircle keeps its own radius instead of morphing (no crashes, no
    // visible pop — nothing in this app animates shape morphs).
    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ): CornerBasedShape = this

    override fun equals(other: Any?): Boolean =
        other is SquircleShape && radius == other.radius && smoothing == other.smoothing

    override fun hashCode(): Int = 31 * radius.hashCode() + smoothing.hashCode()

    companion object {
        const val DEFAULT_SMOOTHING = 4f
        private const val STEPS = 16
    }
}

private fun Size.toRect() = androidx.compose.ui.geometry.Rect(0f, 0f, width, height)

/** A stadium whose ends are squircle arcs — the visionOS capsule. */
fun SquircleCapsule(): Shape = SquircleShape(999.dp)
