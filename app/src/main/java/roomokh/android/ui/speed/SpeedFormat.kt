package roomokh.android.ui.speed

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** One decimal below 10, whole numbers above. */
fun formatMbps(value: Double): String =
    if (value < 10) String.format(Locale.US, "%.1f", value) else value.roundToInt().toString()

fun formatData(bytes: Long): String =
    if (bytes >= 1_000_000_000) {
        String.format(Locale.US, "%.2f GB", bytes / 1e9)
    } else {
        "${(bytes / 1e6).roundToInt()} MB"
    }

fun formatWhen(millis: Long): String = SimpleDateFormat("d MMM, HH:mm", Locale.ENGLISH).format(Date(millis))
