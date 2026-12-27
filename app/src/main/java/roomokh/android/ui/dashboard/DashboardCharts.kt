package roomokh.android.ui.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import roomokh.android.core.Insights
import roomokh.android.ui.theme.Accent
import roomokh.android.ui.theme.Danger
import roomokh.android.ui.theme.Ink
import roomokh.android.ui.theme.Surface
import roomokh.android.ui.theme.SurfaceMuted
import roomokh.android.ui.theme.Warning

/** Grows from zero once, then follows changes. */
@Composable
private fun animatedFraction(target: Float): Float {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val value by animateFloatAsState(if (shown) target else 0f, tween(500), label = "chart")
    return value
}

/** Share of the monthly quota still available. */
@Composable
fun QuotaRing(
    fraction: Float,
    description: String,
    size: Dp,
    content: @Composable () -> Unit,
) {
    val sweep = 360f * animatedFraction(fraction.coerceIn(0f, 1f))
    val track = SurfaceMuted
    val fill = Accent
    Box(
        modifier = Modifier.size(size).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val stroke = 10.dp.toPx()
            val inset = Offset(stroke / 2, stroke / 2)
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, inset, arc, style = Stroke(stroke))
            drawArc(fill, -90f, sweep, false, inset, arc, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        content()
    }
}

/** One segment per day of the billing cycle; past days are filled, today is marked. */
@Composable
fun CycleBar(daysLeft: Int, length: Int, description: String) {
    val elapsed = (length - daysLeft).coerceIn(0, length)
    val past = Accent
    val ahead = SurfaceMuted
    val today = Ink
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(14.dp)
            .semantics { contentDescription = description }
    ) {
        if (length <= 0) return@Canvas
        val gap = 2.dp.toPx()
        val width = (size.width - gap * (length - 1)) / length
        val radius = CornerRadius(2.dp.toPx())
        for (day in 0 until length) {
            val isToday = day == elapsed
            val height = if (isToday) size.height else size.height - 6.dp.toPx()
            drawRoundRect(
                color = when {
                    isToday -> today
                    day < elapsed -> past
                    else -> ahead
                },
                topLeft = Offset(day * (width + gap), (size.height - height) / 2),
                size = Size(width, height),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
fun zoneColor(zone: Insights.Zone): Color = when (zone) {
    Insights.Zone.CRITICAL -> Danger
    Insights.Zone.ENDING_SOON -> Warning
    Insights.Zone.GOOD, Insights.Zone.EXCELLENT -> Accent
}

/** Four equal zones from 0 to 100% remaining, with a marker at the current share. */
@Composable
fun ZoneBar(percent: Int, description: String) {
    val zone = Insights.zone(percent)
    val active = zoneColor(zone)
    val idle = SurfaceMuted
    val marker = Ink
    val ring = Surface
    val position = animatedFraction(percent.coerceIn(0, 100) / 100f)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(16.dp)
            .semantics { contentDescription = description }
    ) {
        val gap = 2.dp.toPx()
        val width = (size.width - gap * 3) / 4
        val bar = 8.dp.toPx()
        Insights.Zone.entries.forEachIndexed { index, entry ->
            drawRoundRect(
                color = if (entry == zone) active else idle,
                topLeft = Offset(index * (width + gap), (size.height - bar) / 2),
                size = Size(width, bar),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
        }
        val radius = 6.dp.toPx()
        val centre = Offset(radius + (size.width - radius * 2) * position, size.height / 2)
        drawCircle(ring, radius + 2.dp.toPx(), centre)
        drawCircle(marker, radius, centre)
    }
}
