package roomokh.android.network

/**
 * Extracts the CSRF token from the server rendered login page.
 *
 * The page embeds it as `<input type="hidden" id="csrfToken" name="csrfToken" value="...">`.
 * Several fallbacks are kept so a minor markup change does not break login.
 * The value is never hardcoded, it is always read from the live response.
 */
internal object CsrfTokenExtractor {

    private val patterns = listOf(
        Regex("""id=["']csrfToken["'][^>]*?value=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""name=["']csrfToken["'][^>]*?value=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""value=["']([^"']+)["'][^>]*?name=["']csrfToken["']""", RegexOption.IGNORE_CASE),
        Regex("""name=["']csrf-token["'][^>]*?content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""csrfToken["']?\s*[:=]\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
    )

    fun extract(html: String): String? {
        if (html.isBlank()) return null
        return patterns.firstNotNullOfOrNull { pattern ->
            pattern.find(html)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        }
    }
}
