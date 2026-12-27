package roomokh.android

import roomokh.android.captcha.DigitRecognizer

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class DigitRecognizerTest {

    private val recognizer = DigitRecognizer()

    @Test
    fun blankImageGivesNothing() {
        assertNull(recognizer.recognize(IntArray(215 * 80) { -1 }, 215, 80))
    }

    @Test
    fun unexpectedSizesGiveNothing() {
        assertNull(recognizer.recognize(IntArray(10 * 10), 10, 10))
        assertNull(recognizer.recognize(IntArray(1000 * 60), 1000, 60))
    }

    /**
     * Regression over the labelled samples (skipped when the folder is absent).
     * 001-120 built the templates; only 121-200 say anything about accuracy.
     */
    @Test
    fun labelledSamples() {
        val samples = CaptchaSamples.load().filter { sample -> sample.label.all { it.isDigit() } }
        assumeTrue("captcha-samples not present", samples.isNotEmpty())

        val results = samples.parallelStream().map { sample ->
            sample to recognizer.recognize(sample.pixels, sample.width, sample.height)
        }.toList()

        for ((name, part) in listOf("training" to results.filter { it.first.number <= 120 },
            "held-out" to results.filter { it.first.number > 120 })) {
            val whole = part.count { (s, r) -> r?.digits == s.label }
            val digits = part.sumOf { (s, r) -> (0..2).count { r?.digits?.get(it) == s.label[it] } }
            val prefilled = part.filter { (_, r) -> r != null && r.confidence >= DigitRecognizer.MIN_CONFIDENCE }
            val wrong = prefilled.filter { (s, r) -> r!!.digits != s.label }
            println(
                "$name: whole $whole/${part.size}, digits $digits/${part.size * 3}, " +
                    "prefilled ${prefilled.size}, left empty ${part.size - prefilled.size}, " +
                    "wrong prefilled ${wrong.size} ${wrong.map { (s, r) -> "${s.number}:${s.label}>${r!!.digits}" }}"
            )
            if (name == "held-out") {
                assertTrue("whole $whole", whole >= MIN_HELD_OUT_WHOLE)
                assertTrue("wrong ${wrong.size}", wrong.size <= MAX_HELD_OUT_WRONG)
            }
        }
    }

    private companion object {
        const val MIN_HELD_OUT_WHOLE = 69
        const val MAX_HELD_OUT_WRONG = 0
    }
}
