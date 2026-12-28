package app.yal.fit.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yal.fit.ui.theme.Palette

// ---------------------------------------------------------------------------
// Background
// ---------------------------------------------------------------------------

/** A dark sky with slowly drifting light. Everything floats on top of this. */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0C182B), Color(0xFF060A12)))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // A breath of environment light from above, like light in a room.
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.055f), Color.Transparent),
                    center = Offset(w * 0.5f, -h * 0.18f),
                    radius = w * 1.15f,
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Palette.mint.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(w * 0.12f, h * 0.06f),
                    radius = w * 0.85f,
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Palette.azure.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(w * 0.95f, h * 0.20f),
                    radius = w * 1.05f,
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Palette.lilac.copy(alpha = 0.13f), Color.Transparent),
                    center = Offset(w * 0.30f, h * 0.80f),
                    radius = w * 1.0f,
                ),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0xFF04070C).copy(alpha = 0.55f)),
                    startY = h * 0.55f,
                    endY = h,
                ),
            )
        }
        content()
    }
}

// ---------------------------------------------------------------------------
// Surfaces
// ---------------------------------------------------------------------------

/** The look every panel shares: a soft edge of light on a dark tinted glass. */
fun Modifier.glass(
    corner: Dp = 30.dp,
    tint: Color = Color.Transparent,
    strong: Boolean = false,
): Modifier = this
    .shadow(
        elevation = 22.dp,
        shape = RoundedCornerShape(corner),
        ambientColor = Color.Black.copy(alpha = 0.55f),
        spotColor = Palette.azure.copy(alpha = 0.18f),
    )
    .clip(RoundedCornerShape(corner))
    .background(
        Brush.verticalGradient(
            listOf(
                (Palette.glassTop).let { if (strong) Palette.glassStrong else it },
                Palette.glassBottom,
            ),
        ),
    )
    .background(tint)
    .drawBehind {
        // Specular catch-light: bright along the top edge, fading downward,
        // the way light sits on a sheet of glass.
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Palette.specularTop, Color.Transparent),
                startY = 0f,
                endY = corner.toPx() * 2.4f,
            ),
            cornerRadius = CornerRadius(corner.toPx(), corner.toPx()),
            style = Stroke(width = 1.2.dp.toPx()),
        )
    }
    .border(
        BorderStroke(
            1.dp,
            Brush.verticalGradient(listOf(Palette.strokeTop, Palette.strokeBottom)),
        ),
        RoundedCornerShape(corner),
    )

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 30.dp,
    tint: Color = Color.Transparent,
    padding: PaddingValues = PaddingValues(22.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val clickable = if (onClick != null) {
        Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
    } else Modifier
    Column(
        modifier
            .glass(corner, tint)
            .then(clickable)
            .padding(padding),
        content = content,
    )
}

/** A smaller round surface, used for pills and icon buttons. */
@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accent: Color = Palette.mint,
    onClick: (() -> Unit)? = null,
    height: Dp = 40.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val fill by animateColorAsState(if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f), label = "pill")
    val stroke by animateColorAsState(if (selected) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f), label = "pillStroke")
    val shape = RoundedCornerShape(percent = 50)
    Row(
        modifier
            .height(height)
            .clip(shape)
            .background(fill)
            .border(1.dp, stroke, shape)
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier,
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

// ---------------------------------------------------------------------------
// Text
// ---------------------------------------------------------------------------

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = Palette.text, modifier = Modifier.weight(1f, fill = false))
        trailing?.invoke()
    }
}

@Composable
fun Quiet(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = Palette.textSoft,
        textAlign = align,
    )
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = Palette.textQuiet) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.labelMedium, color = color)
}

// ---------------------------------------------------------------------------
// Buttons
// ---------------------------------------------------------------------------

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    accent: Color = Palette.mint,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(percent = 50)
    val alpha by animateFloatAsState(if (enabled) 1f else 0.4f, label = "buttonAlpha")
    Row(
        modifier
            .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = accent.copy(alpha = 0.35f))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE9EFF8))))
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 26.dp, vertical = 15.dp)
            .graphicsAlpha(alpha),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Palette.night, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = Palette.night, fontSize = 16.sp)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(percent = 50)
    Row(
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.09f))
            .border(1.dp, Color.White.copy(alpha = 0.20f), shape)
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Palette.text, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = Palette.text)
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accent: Color = Palette.mint,
    onClick: () -> Unit,
) {
    val shape = CircleShape
    Box(
        modifier
            .size(44.dp)
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.07f))
            .border(1.dp, if (selected) accent.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.14f), shape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) accent else Palette.text, modifier = Modifier.size(20.dp))
    }
}

// ---------------------------------------------------------------------------
// Choice tiles
// ---------------------------------------------------------------------------

@Composable
fun ChoiceTile(
    title: String,
    modifier: Modifier = Modifier,
    note: String? = null,
    selected: Boolean,
    accent: Color = Palette.mint,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val fill by animateColorAsState(
        if (selected) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
        label = "tileFill",
    )
    val stroke by animateColorAsState(
        if (selected) accent.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.10f),
        label = "tileStroke",
    )
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .border(1.dp, stroke, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) Palette.text else Palette.text.copy(alpha = 0.92f),
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, if (selected) accent else Color.White.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Box(Modifier.size(9.dp).clip(CircleShape).background(accent))
            }
        }
        if (note != null) {
            Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.textSoft)
        }
    }
}

@Composable
fun Chip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    accent: Color = Palette.mint,
    onClick: () -> Unit,
) {
    GlassPill(modifier = modifier, selected = selected, accent = accent, onClick = onClick) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) accent else Palette.text.copy(alpha = 0.85f),
        )
    }
}

// ---------------------------------------------------------------------------
// Stats and structure
// ---------------------------------------------------------------------------

@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = Palette.mint,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = accent)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet, maxLines = 2)
    }
}

@Composable
fun HairLine(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.14f), Color.Transparent))),
    )
}

@Composable
fun AccentDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(7.dp).clip(CircleShape).background(color))
}

/** A tag such as "3D" or "main lift". */
@Composable
fun Tag(text: String, color: Color = Palette.azure, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(percent = 50))
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

/** A short paragraph in a glass box, used for the honest caveats. */
@Composable
fun NoteBox(text: String, modifier: Modifier = Modifier, accent: Color = Palette.amber) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(accent.copy(alpha = 0.09f))
            .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .padding(top = 7.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.textSoft)
    }
}

// ---------------------------------------------------------------------------
// Small helpers
// ---------------------------------------------------------------------------

fun Modifier.graphicsAlpha(alpha: Float): Modifier = this.graphicsLayer(alpha = alpha)

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.textQuiet, textAlign = TextAlign.Center)
    }
}
