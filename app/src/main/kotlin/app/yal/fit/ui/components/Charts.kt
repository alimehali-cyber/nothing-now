package app.yal.fit.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.yal.fit.data.VolumeRow
import app.yal.fit.i18n.Strings
import app.yal.fit.ui.theme.Palette
import kotlin.math.max

/** A row of the volume chart: one muscle group against its useful range. */
@Composable
fun VolumeBar(row: VolumeRow, name: String, strings: Strings, modifier: Modifier = Modifier) {
    val ceiling = max(max(row.maxUseful, row.sets), 1f)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            name,
            style = MaterialTheme.typography.bodySmall,
            color = Palette.textSoft,
            modifier = Modifier.width(96.dp),
        )
        Canvas(
            Modifier
                .weight(1f)
                .height(12.dp)
                .padding(horizontal = 4.dp),
        ) {
            // Canvas coordinates are physical: mirror the segments in RTL so
            // bars grow from the start (right) edge like the labels do.
            val rtl = layoutDirection == LayoutDirection.Rtl
            val h = size.height
            val radius = CornerRadius(h / 2, h / 2)
            drawRoundRect(Palette.strokeSoft, size = Size(size.width, h), cornerRadius = radius)
            val bandStart = (row.minRecommended / ceiling).coerceIn(0f, 1f) * size.width
            val bandEnd = (row.maxUseful / ceiling).coerceIn(0f, 1f) * size.width
            val bandWidth = (bandEnd - bandStart).coerceAtLeast(2f)
            drawRoundRect(
                Palette.azure.copy(alpha = 0.22f),
                topLeft = Offset(if (rtl) size.width - bandStart - bandWidth else bandStart, 0f),
                size = Size(bandWidth, h),
                cornerRadius = radius,
            )
            // Direct sets are solid; indirect sets (rows saved before the
            // split existed report zero of both and fall back to all-direct)
            // extend the bar in a lighter tone so the split stays readable.
            val accounted = row.directSets + row.indirectSets
            val directSets = if (accounted > 0f) row.directSets else row.sets
            val indirectSets = if (accounted > 0f) row.indirectSets else 0f
            val directWidth = (directSets / ceiling).coerceIn(0f, 1f) * size.width
            val indirectWidth = (indirectSets / ceiling).coerceIn(0f, 1f) * size.width
            val directShown = directWidth.coerceAtLeast(3f)
            drawRoundRect(
                Palette.mint,
                topLeft = Offset(if (rtl) size.width - directShown else 0f, 0f),
                size = Size(directShown, h),
                cornerRadius = radius,
            )
            if (indirectWidth > 0f) {
                drawRoundRect(
                    Palette.azure.copy(alpha = 0.55f),
                    topLeft = Offset(if (rtl) size.width - directWidth - indirectWidth else directWidth, 0f),
                    size = Size(indirectWidth, h),
                    cornerRadius = radius,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            strings.n(row.sets.toInt()),
            style = MaterialTheme.typography.labelMedium,
            color = Palette.mint,
            modifier = Modifier.width(22.dp),
        )
    }
}

/** A simple, honest line chart. No smoothing is applied to the data. */
@Composable
fun WeightChart(
    points: List<Float>,
    modifier: Modifier = Modifier,
    accent: Color = Palette.mint,
    labels: List<String> = emptyList(),
    /** Smoothed trend sampled at the same x positions as [points]; empty hides it. */
    trend: List<Float> = emptyList(),
    trendAccent: Color = Palette.azure,
) {
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            if (points.isEmpty()) return@Canvas
            val trendShown = if (trend.size == points.size && points.size > 1) trend else emptyList()
            val low = (points + trendShown).min()
            val high = (points + trendShown).max()
            val span = (high - low).coerceAtLeast(1.2f)
            val top = 10.dp.toPx()
            val bottom = size.height - 10.dp.toPx()
            fun y(value: Float) = bottom - (value - low) / span * (bottom - top)
            if (points.size == 1) {
                drawCircle(accent, radius = 5.dp.toPx(), center = Offset(size.width / 2, y(points[0])))
                return@Canvas
            }
            val stepX = size.width / (points.size - 1)
            // Mirror positions in RTL: the first/last labels below sit at the
            // right/left ends (Row flips), so point 0 must sit at the right.
            val rtl = layoutDirection == LayoutDirection.Rtl
            fun x(index: Int) = if (rtl) size.width - index * stepX else index * stepX
            val line = Path()
            points.forEachIndexed { index, value ->
                if (index == 0) line.moveTo(x(index), y(value)) else line.lineTo(x(index), y(value))
            }
            val area = Path().apply {
                addPath(line)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(
                area,
                brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.30f), Color.Transparent)),
            )
            drawPath(line, color = accent, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            if (trendShown.isNotEmpty()) {
                val trendPath = Path()
                trendShown.forEachIndexed { index, value ->
                    if (index == 0) trendPath.moveTo(x(index), y(value)) else trendPath.lineTo(x(index), y(value))
                }
                drawPath(
                    trendPath,
                    color = trendAccent,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f)),
                    ),
                )
            }
            points.forEachIndexed { index, value ->
                drawCircle(Palette.deep, radius = 3.5.dp.toPx(), center = Offset(x(index), y(value)))
                drawCircle(accent, radius = 2.2.dp.toPx(), center = Offset(x(index), y(value)))
            }
        }
        if (labels.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(labels.first(), style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
                Text(labels.last(), style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
            }
        }
    }
}

/** Weekly set counts as soft bars. */
@Composable
fun WeeklyBars(
    values: List<Int>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    accent: Color = Palette.azure,
) {
    val ceiling = max(values.maxOrNull() ?: 1, 1)
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().height(120.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            values.forEachIndexed { index, value ->
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((96f * value / ceiling).dp.coerceAtLeast(if (value > 0) 4.dp else 1.dp))
                            .background(
                                Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.35f))),
                                CircleShape,
                            ),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        labels.getOrElse(index) { "" },
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.textQuiet,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** A small legend dot with a label, reused in the plan and progress pages. */
@Composable
fun LegendDot(color: Color, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.labelSmall, color = Palette.textQuiet)
    }
}
