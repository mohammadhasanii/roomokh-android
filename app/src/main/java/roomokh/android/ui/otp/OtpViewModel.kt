package roomokh.android.ui.otp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import roomokh.android.R
import roomokh.android.core.Constants
import roomokh.android.data.model.ApiResult
import roomokh.android.data.model.LoginResponse
import roomokh.android.network.AuthRepository
import roomokh.android.ui.common.UiText
import roomokh.android.ui.common.serverMessageToUiText
import roomokh.android.ui.common.toUiText

data class OtpUiState(
    val mobile: String = "",
    val otp: String = "",
    val isVerifying: Boolean = false,
    val isResending: Boolean = false,
    val errorMessage: UiText? = null,
    /** Resend is offered only when the server explicitly permits it. */
    val resendAvailable: Boolean = false,
    /** Countdown value, present only when the server reports an expiry. */
    val remainingSeconds: Int? = null,
    val navigateToSuccess: Boolean = false,
) {
    val canResend: Boolean
        get() = resendAvailable && !isResending && (remainingSeconds == null || remainingSeconds == 0)
}

/**
 * Drives the OTP verification step. The session, mobile number and captcha are
 * all taken from [AuthRepository], which keeps them exactly as they were when
 * the code was requested.
 */
class OtpViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OtpUiState(
            mobile = repository.currentMobile,
            resendAvailable = repository.otpResendAllowed,
            remainingSeconds = repository.otpExpirySeconds,
        )
    )
    val uiState: StateFlow<OtpUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null

    init {
        startCountdown()
    }

    /**
     * Completing the code verifies it, once per completed value: an unchanged
     * code is never resubmitted automatically after a failure.
     */
    fun onOtpChange(value: String) {
        val digits = value.filter { it.isDigit() }.take(Constants.OTP_LENGTH)
        val state = _uiState.value
        if (digits == state.otp || state.isVerifying) return
        _uiState.update { it.copy(otp = digits, errorMessage = null) }
        if (digits.length == Constants.OTP_LENGTH) verify()
    }

    /** Step 4: verify the code with the original captcha, mobile and token. */
    fun verify() {
        val state = _uiState.value
        if (state.isVerifying) return

        if (state.otp.length != Constants.OTP_LENGTH) {
            _uiState.update { it.copy(errorMessage = UiText.Res(R.string.error_otp_length)) }
            return
        }

        _uiState.update { it.copy(isVerifying = true, errorMessage = null) }

        viewModelScope.launch {
            when (val result = repository.verifyOtpCode(state.otp)) {
                is ApiResult.Success -> handleVerifyResponse(result.data)
                is ApiResult.Failure -> _uiState.update {
                    it.copy(isVerifying = false, errorMessage = result.toUiText())
                }
            }
        }
    }

    fun resend() {
        if (!_uiState.value.canResend) return
        _uiState.update { it.copy(isResending = true, errorMessage = null) }

        viewModelScope.launch {
            when (val result = repository.resendOtpCode()) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isResending = false,
                            otp = "",
                            resendAvailable = repository.otpResendAllowed,
                            remainingSeconds = repository.otpExpirySeconds,
                        )
                    }
                    startCountdown()
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isResending = false, errorMessage = result.toUiText())
                }
            }
        }
    }

    /** Clears the one-shot navigation signal after it has been consumed. */
    fun onSuccessHandled() {
        _uiState.update { it.copy(navigateToSuccess = false) }
    }

    private suspend fun handleVerifyResponse(response: LoginResponse) {
        if (!response.isLoggedIn) {
            _uiState.update {
                it.copy(
                    isVerifying = false,
                    otp = "",
                    errorMessage = response.errorMessage(),
                )
            }
            return
        }

        // Step 5: confirm the authenticated page is reachable with the same
        // session. Authentication is already proven, so the flow completes
        // either way and the user is never trapped on this screen.
        repository.fetchAuthenticatedPage()
        _uiState.update { it.copy(isVerifying = false, navigateToSuccess = true) }
    }

    private fun startCountdown() {
        val total = repository.otpExpirySeconds ?: return
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            var remaining = total
            while (remaining > 0) {
                delay(COUNTDOWN_TICK_MS)
                remaining -= 1
                _uiState.update { it.copy(remainingSeconds = remaining) }
            }
        }
    }

    private fun LoginResponse.errorMessage(): UiText {
        return serverMessageToUiText(errmsg)
    }

    private companion object {
        const val COUNTDOWN_TICK_MS = 1_000L
    }
}
