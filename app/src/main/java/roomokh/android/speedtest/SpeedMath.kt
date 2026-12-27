package roomokh.android.speedtest

import kotlin.math.abs

/** Bytes transferred so far, [timeMs] after the phase started (monotonic clock). */
data class Sample(val timeMs: Long, val bytes: Long)

/** The arithmetic of the speed test, free of I/O so it can be tested with made-up time. */
object SpeedMath {

    const val RAMP_UP_MS = 2_000L
    const val WINDOW_MS = 500L
    private const val MIN_WINDOWS = 6

    fun mbps(bytes: Long, millis: Long): Double = if (millis <= 0) 0.0 else bytes * 8.0 / millis / 1_000.0

    /**
     * The one method used for a final figure: skip the first [rampUpMs], cut the
     * rest into windows of at least [windowMs], then average the windows after
     * dropping the slowest 20% and the fastest 10%. Null when there are too few
     * windows to trust.
     */
    fun throughput(samples: List<Sample>, rampUpMs: Long = RAMP_UP_MS, windowMs: Long = WINDOW_MS): Double? {
        val windows = ArrayList<Double>()
        var start: Sample? = null
        for (sample in samples) {
            if (sample.timeMs < rampUpMs) continue
            val from = start
            if (from == null) {
                start = sample
            } else if (sample.timeMs - from.timeMs >= windowMs) {
                windows.add(mbps(sample.bytes - from.bytes, sample.timeMs - from.timeMs))
                start = sample
            }
        }
        if (windows.size < MIN_WINDOWS) return null
        windows.sort()
        val kept = windows.subList(windows.size * 2 / 10, windows.size - windows.size / 10)
        return kept.average().takeIf { it > 0 }
    }

    /** Rate over the last [spanMs], for the live display. */
    fun recent(samples: List<Sample>, spanMs: Long = 1_000L): Double {
        val last = samples.lastOrNull() ?: return 0.0
        val from = samples.lastOrNull { it.timeMs <= last.timeMs - spanMs } ?: samples.first()
        return mbps(last.bytes - from.bytes, last.timeMs - from.timeMs)
    }

    fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
    }

    /** Mean absolute difference between consecutive samples. */
    fun jitter(values: List<Double>): Double =
        if (values.size < 2) 0.0 else values.zipWithNext { a, b -> abs(a - b) }.average()

    /** Aim for about one second per request, within [min]..[max]. */
    fun nextChunk(lastBytes: Long, lastMillis: Long, min: Long, max: Long): Long =
        (lastBytes * 1_000 / lastMillis.coerceAtLeast(1)).coerceIn(min, max.coerceAtLeast(min))

    private val planPattern = Regex("""(\d+)\s*[Mm][Bb]""")

    /** The line speed named in the service title, such as "1000Mb". */
    fun planMbps(subtitle: String): Int? =
        planPattern.find(subtitle)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }
}
