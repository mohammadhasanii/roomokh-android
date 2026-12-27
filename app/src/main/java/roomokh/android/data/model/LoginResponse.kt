package roomokh.android.data.model

import kotlinx.serialization.Serializable

/**
 * Response of `POST /api/noauth/login/mfa`.
 *
 * `errcode == 0` means the request was accepted. For the OTP request step
 * `data.islogin` stays false, and becomes true once the OTP is verified.
 */
@Serializable
data class LoginResponse(
    val errcode: Int = -1,
    val errmsg: String? = null,
    val data: LoginData? = null,
) {
    /** Server accepted the submission (code may still be required). */
    val isAccepted: Boolean get() = errcode == 0

    /** Fully authenticated. */
    val isLoggedIn: Boolean get() = errcode == 0 && data?.islogin == true
}

@Serializable
data class LoginData(
    val islogin: Boolean = false,

    /**
     * Optional, forward compatible. Only used when the server actually sends
     * an expiration duration; otherwise the countdown stays hidden. No fixed
     * duration is ever assumed.
     */
    val expireSeconds: Int? = null,

    /**
     * Optional, forward compatible. The resend action is only offered when the
     * server explicitly permits it, otherwise it is hidden.
     */
    val canResend: Boolean? = null,
)
