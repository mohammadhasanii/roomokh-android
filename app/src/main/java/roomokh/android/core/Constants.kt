package roomokh.android.core

/**
 * Endpoints and fixed values for the TCI FTTH login flow.
 *
 * Nothing security related (cookies, CSRF token, captcha value) is ever
 * hardcoded here; those are always read from the live session.
 */
object Constants {

    const val HOST = "https://myftth.tci.ir"
    const val BASE_URL = "$HOST/"

    /** Initializes the PHP session and returns the page holding the CSRF token. */
    const val PATH_LOGIN_MFA = "login/mfa/"

    /** Securimage captcha image endpoint. */
    const val PATH_CAPTCHA = "login/securimage/securimage_show.php"

    /** Single endpoint used for both OTP request and OTP verification. */
    const val PATH_API_MFA = "api/noauth/login/mfa"

    /** Authenticated page, requested only to confirm the session is logged in. */
    const val PATH_LOGIN = "login/"

    /** Service overview page shown on the dashboard. */
    const val PATH_SERVICE = "service/"

    const val PHONE_LENGTH = 11
    const val OTP_LENGTH = 4

    /** Browser user agent used so the server responds exactly as it does for the web client. */
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/120.0.0.0 Mobile Safari/537.36"
}
