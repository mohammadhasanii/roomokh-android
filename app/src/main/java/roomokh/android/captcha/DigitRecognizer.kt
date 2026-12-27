package roomokh.android.captcha

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Three digits plus the log-likelihood margin of the weakest one over its best alternative. */
data class Recognition(val digits: String, val confidence: Float)

/**
 * Template matcher for this captcha style: three grey digits of varying size on
 * white, crossed by darker lines and sprinkled with specks.
 *
 * Line pixels are treated as unknown (neither ink nor background), which bridges
 * the gaps they cut. Every digit, size and position is scored as a
 * log-likelihood ratio against plain background, and the best three
 * left-to-right placements are chosen together, so no explicit segmentation is
 * needed. Pure Kotlin so it runs in JVM tests.
 */
class DigitRecognizer(private val templates: DigitTemplates = DigitTemplates.bundled) {

    /** A digit placed with its glyph box at [x], [y]. */
    internal data class Placement(
        val digit: Int,
        val x: Int,
        val y: Int,
        val width: Int,
        val height: Int,
        val score: Float,
    )

    internal class Mask(val width: Int, val height: Int, val cells: ByteArray)

    private class Stamp(val width: Int, val height: Int, val ink: FloatArray, val blank: FloatArray)

    /** Stamps by digit, height and horizontal stretch (-1, 0, +1 px). */
    private val stamps: Array<Array<Array<Stamp>>> = Array(10) { digit ->
        Array(MAX_HEIGHT - MIN_HEIGHT + 1) { h -> Array(3) { stamp(digit, MIN_HEIGHT + h, it - 1) } }
    }

    /** Returns null when three digits cannot be placed at all. */
    fun recognize(pixels: IntArray, width: Int, height: Int): Recognition? {
        require(pixels.size == width * height)
        if (width < MAX_HEIGHT || height < MAX_HEIGHT || width > MAX_SIDE || height > MAX_SIDE) return null
        val candidates = candidates(mask(pixels, width, height), (0..9).toSet())
        val solution = solve(candidates, null) ?: return null

        var confidence = Float.MAX_VALUE
        for (slot in 0..2) {
            var alternative = Float.NEGATIVE_INFINITY
            for (i in candidates.indices) {
                if (candidates[i].digit != solution.chosen[slot].digit) {
                    alternative = max(alternative, solution.marginals[slot][i])
                }
            }
            confidence = min(confidence, solution.total - alternative)
        }
        return Recognition(solution.chosen.joinToString("") { it.digit.toString() }, confidence)
    }

    /** Best placement of known digits; used to build templates from labelled samples. */
    internal fun align(mask: Mask, digits: String): List<Placement>? {
        val wanted = digits.map { it - '0' }
        return solve(candidates(mask, wanted.toSet()), wanted)?.chosen
    }

    /** Classifies pixels as digit ink, unknown (under a line) or background, dropping specks. */
    internal fun mask(pixels: IntArray, width: Int, height: Int): Mask {
        val cells = ByteArray(pixels.size) { i ->
            val p = pixels[i]
            val grey = (((p shr 16) and 255) + ((p shr 8) and 255) + (p and 255)) / 3
            when {
                (p ushr 24) < 128 -> BLANK
                grey < LINE_BELOW -> UNKNOWN
                grey <= INK_UPTO -> INK
                else -> BLANK
            }
        }

        val seen = BooleanArray(cells.size)
        val component = IntArray(cells.size)
        for (start in cells.indices) {
            if (seen[start] || cells[start] != INK) continue
            var size = 1
            var next = 0
            var touchesLine = false
            component[0] = start
            seen[start] = true
            while (next < size) {
                val index = component[next++]
                val x = index % width
                val y = index / width
                for (ny in max(0, y - 1)..min(height - 1, y + 1)) {
                    for (nx in max(0, x - 1)..min(width - 1, x + 1)) {
                        val n = ny * width + nx
                        if (cells[n] == UNKNOWN) touchesLine = true
                        if (cells[n] == INK && !seen[n]) {
                            seen[n] = true
                            component[size++] = n
                        }
                    }
                }
            }
            // Fragments next to a line are probably pieces of a digit.
            if (size <= SPECK_SIZE && !touchesLine) {
                for (i in 0 until size) cells[component[i]] = BLANK
            }
        }
        return Mask(width, height, cells)
    }

    private fun stamp(digit: Int, height: Int, stretch: Int): Stamp {
        val width = max(3, (height * templates.aspect(digit)).roundToInt() + stretch)
        // One pixel of expected background around the glyph.
        val w = width + 2
        val h = height + 2
        val ink = FloatArray(w * h)
        val blank = FloatArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val inside = x in 1..width && y in 1..height
                val raw = if (inside) {
                    templates.sample(digit, (x - 0.5f) / width, (y - 0.5f) / height)
                } else {
                    0f
                }
                val p = raw.coerceIn(MIN_P, 1f - MIN_P)
                ink[y * w + x] = ln(p / NOISE)
                blank[y * w + x] = ln((1f - p) / (1f - NOISE))
            }
        }
        return Stamp(width, height, ink, blank)
    }

    private fun score(mask: Mask, stamp: Stamp, x: Int, y: Int): Float {
        var total = 0f
        val w = stamp.width + 2
        for (dy in 0 until stamp.height + 2) {
            val my = y - 1 + dy
            if (my < 0 || my >= mask.height) continue
            for (dx in 0 until w) {
                val mx = x - 1 + dx
                if (mx < 0 || mx >= mask.width) continue
                when (mask.cells[my * mask.width + mx]) {
                    INK -> total += stamp.ink[dy * w + dx]
                    BLANK -> total += stamp.blank[dy * w + dx]
                }
            }
        }
        return total
    }

    private fun place(mask: Mask, digit: Int, x: Int, y: Int, height: Int, stretch: Int = 0): Placement {
        val stamp = stamps[digit][height - MIN_HEIGHT][stretch + 1]
        return Placement(digit, x, y, stamp.width, height, score(mask, stamp, x, y))
    }

    /** Coarse search on a 2px grid, then refinement of the best placement per digit and column. */
    private fun candidates(mask: Mask, digits: Set<Int>): List<Placement> {
        val result = ArrayList<Placement>()
        for (digit in digits) {
            var x = mask.width / 8
            while (x < mask.width * 7 / 8) {
                var best: Placement? = null
                for (height in MIN_HEIGHT..MAX_HEIGHT step 2) {
                    val centred = (mask.height - height) / 2
                    var y = max(0, centred - DRIFT)
                    while (y <= min(mask.height - height, centred + DRIFT)) {
                        val p = place(mask, digit, x, y, height)
                        if (best == null || p.score > best.score) best = p
                        y += 2
                    }
                }
                val coarse = best
                if (coarse != null && coarse.score > MIN_SCORE) {
                    var refined: Placement = coarse
                    for (height in max(MIN_HEIGHT, coarse.height - 1)..min(MAX_HEIGHT, coarse.height + 1)) {
                        for (ny in coarse.y - 1..coarse.y + 1) {
                            for (nx in coarse.x - 1..coarse.x + 1) {
                                for (stretch in -1..1) {
                                    val p = place(mask, digit, nx, ny, height, stretch)
                                    if (p.score > refined.score) refined = p
                                }
                            }
                        }
                    }
                    result.add(refined)
                }
                x += 2
            }
        }
        result.sortBy { it.x * 2 + it.width }
        return result
    }

    /** [marginals] holds, per slot and candidate, the best total that uses it there. */
    private class Solution(val chosen: List<Placement>, val total: Float, val marginals: Array<FloatArray>)

    /** Score adjustment for two neighbouring digits, or null if they cannot be neighbours. */
    private fun joint(left: Placement, right: Placement): Float? {
        val centreGap = (right.x + right.width / 2) - (left.x + left.width / 2)
        val gap = right.x - (left.x + left.width)
        val drift = (right.y + right.height / 2) - (left.y + left.height / 2)
        if (centreGap <= 0 || gap < -MAX_OVERLAP || gap > MAX_GAP || drift !in -MAX_DRIFT..MAX_DRIFT) return null
        // Shared columns would otherwise be counted twice.
        return if (gap < 0) gap * OVERLAP_PENALTY else 0f
    }

    private fun solve(candidates: List<Placement>, wanted: List<Int>?): Solution? {
        val n = candidates.size
        val none = Float.NEGATIVE_INFINITY
        fun own(slot: Int, i: Int): Float =
            if (wanted == null || candidates[i].digit == wanted[slot]) candidates[i].score else none

        val links = Array(n) { i ->
            FloatArray(n) { j -> joint(candidates[i], candidates[j]) ?: none }
        }
        val forward = Array(3) { FloatArray(n) { none } }
        val backward = Array(3) { FloatArray(n) { none } }
        val from = Array(3) { IntArray(n) { -1 } }
        for (i in 0 until n) {
            forward[0][i] = own(0, i)
            backward[2][i] = own(2, i)
        }
        for (slot in 1..2) {
            for (j in 0 until n) {
                for (i in 0 until n) {
                    val value = forward[slot - 1][i] + links[i][j] + own(slot, j)
                    if (value > forward[slot][j]) {
                        forward[slot][j] = value
                        from[slot][j] = i
                    }
                }
            }
        }
        for (slot in 1 downTo 0) {
            for (i in 0 until n) {
                for (j in 0 until n) {
                    val value = backward[slot + 1][j] + links[i][j] + own(slot, i)
                    if (value > backward[slot][i]) backward[slot][i] = value
                }
            }
        }

        var last = -1
        for (i in 0 until n) if (forward[2][i] > none && (last < 0 || forward[2][i] > forward[2][last])) last = i
        if (last < 0) return null
        val middle = from[2][last]
        val first = from[1][middle]
        val marginals = Array(3) { slot ->
            FloatArray(n) { i ->
                val value = forward[slot][i] + backward[slot][i] - own(slot, i)
                if (value.isNaN()) none else value
            }
        }
        return Solution(
            listOf(candidates[first], candidates[middle], candidates[last]),
            forward[2][last],
            marginals,
        )
    }

    internal companion object {
        /**
         * Smallest margin trusted for prefilling. Chosen by 4-fold cross-validation
         * on training samples 001-120: just above the most confident wrong reading.
         */
        const val MIN_CONFIDENCE = 75f

        const val INK: Byte = 1
        const val BLANK: Byte = 0
        const val UNKNOWN: Byte = 2

        /** Lines are drawn at grey 112-117, digits and specks at 140. */
        private const val LINE_BELOW = 129
        private const val INK_UPTO = 165
        private const val SPECK_SIZE = 6

        private const val MIN_HEIGHT = 22
        private const val MAX_HEIGHT = 52
        private const val MAX_SIDE = 400
        private const val DRIFT = 11
        private const val NOISE = 0.05f
        private const val MIN_P = 0.03f
        private const val MIN_SCORE = 25f
        private const val MAX_OVERLAP = 7
        private const val MAX_GAP = 16
        private const val MAX_DRIFT = 10
        private const val OVERLAP_PENALTY = 6f
    }
}
