package roomokh.android.core

/** Converts Persian (U+06F0..) and Arabic-Indic (U+0660..) digits to ASCII. */
fun String.toAsciiDigits(): String = buildString(length) {
    for (c in this@toAsciiDigits) {
        append(
            when (c) {
                in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
                in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
                else -> c
            }
        )
    }
}
