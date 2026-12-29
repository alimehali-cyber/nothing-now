package app.yal.fit.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import app.yal.fit.ui.theme.Palette
import app.yal.fit.ui.theme.SquircleShape

// ---------------------------------------------------------------------------
// Background
// ---------------------------------------------------------------------------

/** The space everything floats on: a dark sky on Midnight, bright air on Pretty. */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val light = Palette.isLight
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Palette.pageTop, Palette.pageBottom))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (!light) {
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
                // A soft shaft of light falling diagonally through the space.
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.05f), Color.Transparent),
                        start = Offset(w * 0.08f, 0f),
                        end = Offset(w * 0.72f, h * 0.52f),
                    ),
                )
                // Dust motes in the light: deterministic points, depth cues only.
                for (i in 0 until 44) {
                    val fx = ((i * 37 + 11) % 100) / 100f
                    val fy = ((i * 53 + 7) % 100) / 100f
                    val r = if (i % 3 == 0) 1.7f else 1.05f
                    drawCircle(
                        color = Color.White.copy(alpha = if (i % 4 == 0) 0.15f else 0.07f),
                        radius = r,
                        center = Offset(w * fx, h * fy),
                    )
                }
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xFF04070C).copy(alpha = 0.55f)),
                        startY = h * 0.55f,
                        endY = h,
                    ),
                )
            } else {
                // Pretty: daylight through a clean room — ice blue and a whisper
                // of burgundy over white, nothing to clutter the page.
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFA8D8EA).copy(alpha = 0.50f), Color.Transparent),
                        center = Offset(w * 0.08f, h * 0.02f),
                        radius = w * 1.05f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF7F1233).copy(alpha = 0.13f), Color.Transparent),
                        center = Offset(w * 0.98f, h * 0.10f),
                        radius = w * 0.95f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF1B3A6B).copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(w * 0.25f, h * 0.92f),
                        radius = w * 1.1f,
                    ),
                )
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                        start = Offset(w * 0.10f, 0f),
                        end = Offset(w * 0.66f, h * 0.46f),
                    ),
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.45f)),
                        startY = h * 0.62f,
                        endY = h,
                    ),
                )
            }
        }
        content()
    }
}

// ---------------------------------------------------------------------------
// Surfaces
// ---------------------------------------------------------------------------

/** The look every panel shares: a soft edge of light on a tinted glass. */
fun Modifier.glass(
    corner: Dp = 30.dp,
    tint: Color = Color.Transparent,
    strong: Boolean = false,
): Modifier {
    // Squircle corners are reserved for large cards; smaller surfaces use
    // plain rounded rects (see docs/DESIGN.md).
    val shape: Shape = if (corner >= 24.dp) SquircleShape(corner) else RoundedCornerShape(corner)
    return this
        .shadow(
            elevation = 24.dp,
            shape = shape,
            ambientColor = Palette.shadowAmbient,
            spotColor = Palette.shadowSpot,
        )
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(
                    if (strong) Palette.glassStrong else Palette.glassTop,
                    Palette.glassBottom,
                    Palette.glassDeep,
                ),
            ),
        )
        .background(tint)
        .drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            if (outline is Outline.Generic) {
                val path = outline.path
                with(drawContext.canvas) {
                    save()
                    clipPath(path)
                    // Light falling across the pane from the top-start corner.
                    val rtl = layoutDirection == LayoutDirection.Rtl
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Palette.glassSheen, Color.Transparent),
                            start = if (rtl) Offset(size.width, 0f) else Offset.Zero,
                            end = if (rtl) {
                                Offset(size.width * 0.28f, size.height * 0.62f)
                            } else {
                                Offset(size.width * 0.72f, size.height * 0.62f)
                            },
                        ),
                    )
                    // Thickness: the foot of the pane darkens like glass edge-on.
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Palette.footShade),
                            startY = size.height * 0.62f,
                            endY = size.height,
                        ),
                    )
                    restore()
                }
                // Specular rim: bright along the top edge, fading downward,
                // the way a catch-light sits on a sheet of glass.
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        colors = listOf(Palette.specularTop, Color.Transparent),
                        startY = 0f,
                        endY = corner.toPx() * 2.4f,
                    ),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }
        }
        .border(
            BorderStroke(
                1.dp,
                Brush.verticalGradient(listOf(Palette.glassRim, Palette.strokeBottom)),
            ),
            shape,
        )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 30.dp,
    tint: Color = Color.Transparent,
    padding: PaddingValues = PaddingValues(Palette.cardPadding),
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
    accent: Color = Palette.accent,
    onClick: (() -> Unit)? = null,
    height: Dp = 40.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val fill by animateColorAsState(if (selected) accent.copy(alpha = 0.22f) else Palette.fillSoft, label = "pill")
    val stroke by animateColorAsState(if (selected) accent.copy(alpha = 0.65f) else Palette.strokeSoft, label = "pillStroke")
    val shape = RoundedCornerShape(50)
    val interaction = remember { MutableInteractionSource() }
    val scale = gelScale(interaction, 0.96f)
    Row(
        modifier
            .height(height)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(fill)
            .background(Brush.verticalGradient(listOf(Palette.glassSheen, Color.Transparent)))
            .border(1.dp, stroke, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
                } else Modifier,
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

/** Press-state squish with a jelly spring — the gel feel of a glass control. */
@Composable
private fun gelScale(interaction: MutableInteractionSource, pressedScale: Float): Float {
    val pressed by interaction.collectIsPressedAsState()
    return animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = 0.55f, stiffness = 620f),
        label = "gel",
    ).value
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    accent: Color = Palette.accent,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    val alpha by animateFloatAsState(if (enabled) 1f else 0.4f, label = "buttonAlpha")
    val interaction = remember { MutableInteractionSource() }
    val scale = gelScale(interaction, 0.965f)
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(16.dp, shape, ambientColor = Palette.shadowAmbient, spotColor = accent.copy(alpha = 0.35f))
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Palette.actionStart, Palette.actionEnd),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                ),
            )
            .border(1.dp, Brush.verticalGradient(listOf(Palette.glassRim, Palette.strokeTop)), shape)
            .then(
                if (enabled) {
                    Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
                } else Modifier,
            )
            .padding(horizontal = 26.dp, vertical = 15.dp)
            .graphicsAlpha(alpha),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Palette.onAccent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = Palette.onAccent, fontSize = 16.sp)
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
    val shape = RoundedCornerShape(50)
    val interaction = remember { MutableInteractionSource() }
    val scale = gelScale(interaction, 0.965f)
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Palette.glassStrong,
                        Palette.fillFaint,
                        Palette.glassDeep,
                    ),
                ),
            )
            .border(1.dp, Brush.verticalGradient(listOf(Palette.glassRim, Palette.strokeBottom)), shape)
            .then(
                if (enabled) {
                    Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
                } else Modifier,
            )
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
    accent: Color = Palette.accent,
    onClick: () -> Unit,
) {
    val shape = CircleShape
    val interaction = remember { MutableInteractionSource() }
    val scale = gelScale(interaction, 0.9f)
    val fillBrush = Brush.verticalGradient(
        if (selected) {
            listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.14f))
        } else {
            listOf(Palette.glassStrong, Palette.fillFaint)
        },
    )
    val rimBrush = Brush.verticalGradient(
        if (selected) {
            listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.35f))
        } else {
            listOf(Palette.glassRim, Palette.strokeBottom)
        },
    )
    Box(
        modifier
            .size(44.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(fillBrush)
            .border(1.dp, rimBrush, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = label, onClick = onClick),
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
    accent: Color = Palette.accent,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val fill by animateColorAsState(
        if (selected) accent.copy(alpha = 0.16f) else Palette.fillFaint,
        label = "tileFill",
    )
    val stroke by animateColorAsState(
        if (selected) accent.copy(alpha = 0.75f) else Palette.strokeSoft,
        label = "tileStroke",
    )
    val interaction = remember { MutableInteractionSource() }
    val scale = gelScale(interaction, 0.985f)
    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(fill)
            .background(Brush.verticalGradient(listOf(Palette.glassSheen, Color.Transparent)))
            .border(1.dp, stroke, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.RadioButton, onClick = onClick)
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
                    .border(1.5.dp, if (selected) accent else Palette.strokeTop, CircleShape),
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
    accent: Color = Palette.accent,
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
    accent: Color = Palette.accent,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(Palette.glassTop, Palette.fillFaint)))
            .border(1.dp, Palette.strokeSoft, RoundedCornerShape(22.dp))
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
            .background(Brush.horizontalGradient(listOf(Color.Transparent, Palette.hairline, Color.Transparent))),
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
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(50))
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
