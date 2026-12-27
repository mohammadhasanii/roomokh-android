package roomokh.android.network

import roomokh.android.data.model.ApiResult
import roomokh.android.data.model.ErrorKind
import roomokh.android.data.model.LoginRequest
import roomokh.android.data.model.LoginResponse
import roomokh.android.session.SessionManager

/**
 * Owns the authentication state for the whole flow.
 *
 * It keeps the CSRF token together with the mobile number and captcha value
 * that were used for the OTP request, so verification reuses the exact same
 * session and captcha. No new session is created between the two steps.
 */
class AuthRepository(
    private val api: AuthApi,
    private val session: SessionManager,
) {

    private val lock = Any()

    private var csrfToken: String = ""
    private var pendingMobile: String = ""
    private var pendingCaptcha: String = ""

    /** Mobile number currently being authenticated. */
    @Volatile
    var currentMobile: String = ""
        private set

    /** Countdown duration, only set when the server actually reports one. */
    @Volatile
    var otpExpirySeconds: Int? = null
        private set

    /** Resend is only offered when the server explicitly allows it. */
    @Volatile
    var otpResendAllowed: Boolean = false
        private set

    /** Forgets the login in progress; the next login page load starts afresh. */
    fun reset() {
        synchronized(lock) {
            csrfToken = ""
            pendingMobile = ""
            pendingCaptcha = ""
        }
    }

    val hasPendingOtpRequest: Boolean
        get() = pendingMobile.isNotEmpty() && pendingCaptcha.isNotEmpty()

    /**
     * Step 1. Fetches the login page, persists its cookies through the shared
     * cookie jar and stores the extracted CSRF token.
     *
     * Already having a token is treated as success unless [force] is set, so
     * navigating back and forth can never rotate the session that is waiting
     * for an OTP.
     */
    suspend fun initializeSession(force: Boolean = false): ApiResult<Unit> {
        if (!force && csrfToken.isNotEmpty()) return ApiResult.Success(Unit)

        // Leftovers of an earlier login must not leak into this one.
        session.beginLogin()

        return when (val page = api.fetchLoginPage()) {
            is ApiResult.Success -> {
                val token = CsrfTokenExtractor.extract(page.data)
                if (token.isNullOrEmpty()) {
                    ApiResult.Failure(ErrorKind.PARSE)
                } else {
                    synchronized(lock) {
                        csrfToken = token
                        pendingMobile = ""
                        pendingCaptcha = ""
                        otpExpirySeconds = null
                        otpResendAllowed = false
                    }
                    ApiResult.Success(Unit)
                }
            }

            is ApiResult.Failure -> page
        }
    }

    /** Step 2. Same session, binary captcha image. */
    suspend fun loadCaptcha(): ApiResult<ByteArray> = api.fetchCaptcha()

    /** Step 3. Submits the mobile number and captcha, which triggers the SMS. */
    suspend fun requestOtpCode(mobile: String, captcha: String): ApiResult<LoginResponse> {
        val token = csrfToken
        if (token.isEmpty()) return ApiResult.Failure(ErrorKind.SESSION_EXPIRED)

        val result = api.submitMfa(
            LoginRequest(
                mobile = mobile,
                otpCode = "",
                captchaCode = captcha,
                csrfToken = token,
            )
        )

        // The server says this session is already signed in.
        if (result is ApiResult.Success && result.data.isLoggedIn) session.markAuthenticated()

        if (result is ApiResult.Success && result.data.isAccepted) {
            synchronized(lock) {
                pendingMobile = mobile
                pendingCaptcha = captcha
                currentMobile = mobile
                otpExpirySeconds = result.data.data?.expireSeconds
                otpResendAllowed = result.data.data?.canResend == true
            }
        }
        return result
    }

    /**
     * Step 4. Verifies the OTP with the original mobile, captcha and CSRF token.
     * The captcha is intentionally not refreshed here.
     */
    suspend fun verifyOtpCode(otp: String): ApiResult<LoginResponse> {
        val token = csrfToken
        val mobile = pendingMobile
        val captcha = pendingCaptcha

        if (token.isEmpty() || mobile.isEmpty() || captcha.isEmpty()) {
            return ApiResult.Failure(ErrorKind.SESSION_EXPIRED)
        }

        val result = api.submitMfa(
            LoginRequest(
                mobile = mobile,
                otpCode = otp,
                captchaCode = captcha,
                csrfToken = token,
            )
        )
        if (result is ApiResult.Success && result.data.isLoggedIn) session.markAuthenticated()
        return result
    }

    /** Re-sends the code, allowed only when the server permits it. */
    suspend fun resendOtpCode(): ApiResult<LoginResponse> {
        if (!otpResendAllowed || !hasPendingOtpRequest) {
            return ApiResult.Failure(ErrorKind.SESSION_EXPIRED)
        }
        return requestOtpCode(pendingMobile, pendingCaptcha)
    }

    /** Step 5. Confirms the authenticated page can be retrieved. */
    suspend fun fetchAuthenticatedPage(): ApiResult<String> = api.fetchAuthenticatedPage()
}
