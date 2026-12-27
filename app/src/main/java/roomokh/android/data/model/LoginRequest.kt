package roomokh.android.data.model

import kotlinx.serialization.Serializable

/**
 * Body sent to `POST /api/noauth/login/mfa`.
 *
 * The web client serializes the whole login form to JSON and posts it while
 * still declaring `application/x-www-form-urlencoded; charset=UTF-8`
 * (jQuery sets that header by default for a string payload). We reproduce
 * that exact shape.
 */
@Serializable
data class LoginRequest(
    val mobile: String,
    val otpCode: String,
    val captchaCode: String,
    val csrfToken: String,
)
