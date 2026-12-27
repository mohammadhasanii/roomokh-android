package roomokh.android.ui.speed

import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import roomokh.android.ui.theme.Accent
import roomokh.android.ui.theme.Ink
import roomokh.android.ui.theme.InkMuted
import roomokh.android.ui.theme.SurfaceMuted

/** Evenly spaced on the dial, so 1 Mbps and 1000 Mbps both read well. */
private val stops = floatArrayOf(0f, 1f, 5f, 10f, 25f, 50f, 100f, 250f, 500f, 1000f, 2000f)

internal fun gaugeFraction(mbps: Float): Float {
    val value = mbps.coerceIn(0f, stops.last())
    val index = (1 until stops.size).first { value <= stops[it] }
    return (index - 1 + (value - stops[index - 1]) / (stops[index] - stops[index - 1])) / (stops.size - 1)
}

/** Semicircular dial with an arc and needle. */
@Composable
fun SpeedGauge(mbps: Float, description: String) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val fraction by animateFloatAsState(
        targetValue = gaugeFraction(mbps),
        animationSpec = if (reducedMotion) snap() else tween(350),
        label = "gauge",
    )
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = InkMuted)
    val track = SurfaceMuted
    val fill = Accent
    val needle = Ink

    Canvas(
        Modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .aspectRatio(1.85f)
            .semantics { contentDescription = description }
    ) {
        val stroke = 14.dp.toPx()
        val radius = minOf(size.width / 2, size.height - 12.dp.toPx()) - stroke / 2
        val centre = Offset(size.width / 2, size.height - 10.dp.toPx())
        val topLeft = Offset(centre.x - radius, centre.y - radius)
        val arc = Size(radius * 2, radius * 2)
        drawArc(track, 180f, 180f, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
        drawArc(fill, 180f, 180f * fraction, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))

        fun point(position: Float, distance: Float): Offset {
            val angle = Math.PI * (1 + position)
            return Offset(centre.x + distance * cos(angle).toFloat(), centre.y + distance * sin(angle).toFloat())
        }
        for (index in stops.indices step 2) {
            val text = measurer.measure(stops[index].toInt().toString(), labelStyle)
            val at = point(index / (stops.size - 1f), radius - stroke - 10.dp.toPx())
            drawText(text, topLeft = Offset(at.x - text.size.width / 2, at.y - text.size.height / 2))
        }
        drawLine(needle, centre, point(fraction, radius - stroke * 2.6f), 4.dp.toPx(), StrokeCap.Round)
        drawCircle(needle, 7.dp.toPx(), centre)
    }
}

/** Live throughput of the running phase. */
@Composable
fun ThroughputLine(history: List<Float>, description: String) {
    val colour = Accent
    val base = SurfaceMuted
    Box(Modifier.fillMaxWidth().height(56.dp).semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(56.dp)) {
            drawLine(base, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            if (history.size < 2) return@Canvas
            val top = history.max().coerceAtLeast(1f)
            val path = Path()
            history.forEachIndexed { index, value ->
                val x = size.width * index / (history.size - 1)
                val y = size.height - (size.height - 2.dp.toPx()) * value / top
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, colour, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
