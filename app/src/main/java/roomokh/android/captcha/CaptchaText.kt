package roomokh.android.captcha

import roomokh.android.core.toAsciiDigits

/** Turns raw OCR output into a captcha code. */
object CaptchaText {

    private const val EXPECTED_DIGITS = 3

    private val lookalikes = mapOf(
        'O' to '0', 'o' to '0',
        'I' to '1', 'l' to '1', '|' to '1',
        'Z' to '2', 'z' to '2',
        'S' to '5', 's' to '5',
        'B' to '8',
    )

    /** Returns exactly three ASCII digits, or null. */
    fun normalize(raw: String): String? = raw.toAsciiDigits()
        .map { lookalikes[it] ?: it }
        .filter { it in '0'..'9' }
        .joinToString("")
        .takeIf { it.length == EXPECTED_DIGITS }
}
