package roomokh.android.ui.common

import roomokh.android.R

/**
 * Server messages arrive in Persian and are never shown raw: they are mapped to
 * an English string. The Persian literals below are used for matching only.
 */
fun serverMessageToUiText(message: String?): UiText {
    val text = message.orEmpty().trim().replace('ي', 'ی').replace('ك', 'ک')
    fun has(vararg keys: String) = keys.any { it in text }

    return when {
        text.isEmpty() -> UiText.Res(R.string.error_server_generic)
        // Plain non-Arabic-script messages are safe to show as they are.
        text.none { it in '\u0600'..'\u06FF' || it in '\uFB50'..'\uFEFF' } -> UiText.Raw(text)
        has("تلاش بیش", "بیش از حد", "صبر", "دقیقه دیگر", "ثانیه دیگر") ->
            UiText.Res(R.string.error_too_many_attempts)
        has("منقضی", "انقضا") -> UiText.Res(R.string.error_expired)
        has("امنیتی", "تصویر", "کپچا") -> UiText.Res(R.string.error_wrong_captcha)
        has("کد تایید", "کد تأیید", "کد یکبار", "کد پیامک") -> UiText.Res(R.string.error_wrong_code)
        has("موبایل", "شماره") -> UiText.Res(R.string.error_mobile_rejected)
        else -> UiText.Res(R.string.error_server_generic)
    }
}
