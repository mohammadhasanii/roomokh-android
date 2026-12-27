package roomokh.android.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import roomokh.android.R
import roomokh.android.captcha.CaptchaReader
import roomokh.android.core.Constants
import roomokh.android.core.toAsciiDigits
import roomokh.android.data.model.ApiResult
import roomokh.android.data.model.ErrorKind
import roomokh.android.data.model.LoginResponse
import roomokh.android.network.AuthRepository
import roomokh.android.session.PhoneStore
import roomokh.android.session.SessionManager
import roomokh.android.ui.common.UiText
import roomokh.android.ui.common.serverMessageToUiText
import roomokh.android.ui.common.toUiText

/** Where the login screen should go once the OTP request is accepted. */
enum class LoginDestination { OTP, SUCCESS }

data class LoginUiState(
    /** Prefilled with the last number a code was sent to; always editable. */
    val mobile: String = "",
    /** True while [mobile] is that saved number. */
    val isMobilePrefilled: Boolean = false,
    val captcha: String = "",
    /** True while [captcha] holds the recognized value the user has not edited. */
    val isCaptchaAutoFilled: Boolean = false,
    val captchaImage: ByteArray? = null,
    val isCaptchaLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: UiText? = null,
    val destination: LoginDestination? = null,
)

/**
 * Drives the first step of the flow: session initialization, captcha loading
 * and the OTP request.
 */
class LoginViewModel(
    private val repository: AuthRepository,
    private val session: SessionManager,
    private val captchaReader: CaptchaReader,
    private val phoneStore: PhoneStore,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private var captchaGeneration = 0
    private var captchaTyped = false
    private var recognitionJob: Job? = null
    private var mobileTyped = false

    init {
        if (session.consumeExpiredNotice()) {
            _uiState.update { it.copy(errorMessage = UiText.Res(R.string.error_session_expired)) }
        }
        startSession()
        prefillMobile()
    }

    private fun prefillMobile() {
        viewModelScope.launch {
            val saved = withContext(io) { phoneStore.load() } ?: return@launch
            // A slow read must not replace what the user has already typed.
            if (mobileTyped) return@launch
            _uiState.update { it.copy(mobile = saved, isMobilePrefilled = true) }
        }
    }

    /** Step 1: initialize the session, then immediately load the captcha. */
    private fun startSession() {
        _uiState.update { it.copy(isCaptchaLoading = true) }
        viewModelScope.launch {
            when (val result = repository.initializeSession()) {
                is ApiResult.Success -> loadCaptcha()
                is ApiResult.Failure -> _uiState.update {
                    it.copy(isCaptchaLoading = false, errorMessage = result.toUiText())
                }
            }
        }
    }

    /** Step 2: fetch a fresh captcha image using the same session. */
    private fun loadCaptcha() {
        // Any recognition still running belongs to an image that is going away.
        val generation = ++captchaGeneration
        recognitionJob?.cancel()
        _uiState.update { it.copy(isCaptchaLoading = true) }
        viewModelScope.launch {
            when (val result = repository.loadCaptcha()) {
                is ApiResult.Success -> {
                    captchaTyped = false
                    _uiState.update {
                        it.copy(
                            isCaptchaLoading = false,
                            captchaImage = result.data,
                            captcha = "",
                            isCaptchaAutoFilled = false,
                        )
                    }
                    recognizeCaptcha(result.data, generation)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isCaptchaLoading = false, errorMessage = result.toUiText())
                }
            }
        }
    }

    /**
     * Prefills the field from the image already on screen. It never submits,
     * never overwrites typed input and fails silently.
     */
    private fun recognizeCaptcha(image: ByteArray, generation: Int) {
        if (generation != captchaGeneration) return
        recognitionJob = viewModelScope.launch {
            val code = runCatching { captchaReader.read(image) }.getOrNull() ?: return@launch
            if (generation != captchaGeneration || captchaTyped) return@launch
            _uiState.update {
                if (it.captcha.isEmpty() && !it.isSubmitting) {
                    it.copy(captcha = code, isCaptchaAutoFilled = true)
                } else {
                    it
                }
            }
        }
    }

    /** Manual refresh, triggered by the refresh icon or by tapping the image. */
    fun refreshCaptcha() {
        _uiState.update { it.copy(errorMessage = null) }
        loadCaptcha()
    }

    fun onMobileChange(value: String) {
        val digits = value.filter { it.isDigit() }.take(Constants.PHONE_LENGTH)
        if (digits != _uiState.value.mobile) mobileTyped = true
        _uiState.update {
            it.copy(
                mobile = digits,
                isMobilePrefilled = it.isMobilePrefilled && digits == it.mobile,
                errorMessage = null,
            )
        }
    }

    fun onCaptchaChange(value: String) {
        val cleaned = value.toAsciiDigits().filter { it in '0'..'9' }.take(MAX_CAPTCHA_INPUT)
        // Cursor moves report the same text and do not count as typing.
        if (cleaned != _uiState.value.captcha) captchaTyped = true
        _uiState.update {
            it.copy(
                captcha = cleaned,
                isCaptchaAutoFilled = it.isCaptchaAutoFilled && cleaned == it.captcha,
                errorMessage = null,
            )
        }
    }

    /** Step 3: submit the mobile number and captcha to trigger the SMS. */
    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val validationError = validate(state)
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }

        viewModelScope.launch {
            when (val result = repository.requestOtpCode(state.mobile, state.captcha)) {
                is ApiResult.Success -> {
                    if (result.data.isAccepted) withContext(io) { phoneStore.save(state.mobile) }
                    handleResponse(result.data)
                }
                is ApiResult.Failure -> handleFailure(result)
            }
        }
    }

    /** Clears the one-shot navigation signal after it has been consumed. */
    fun onNavigated() {
        _uiState.update { it.copy(destination = null) }
    }

    private fun validate(state: LoginUiState): UiText? = when {
        state.mobile.length != Constants.PHONE_LENGTH -> UiText.Res(R.string.error_mobile_length)
        state.captcha.isBlank() -> UiText.Res(R.string.error_captcha_empty)
        else -> null
    }

    private fun handleResponse(response: LoginResponse) {
        when {
            // The server reports the session is already authenticated.
            response.isLoggedIn -> _uiState.update {
                it.copy(isSubmitting = false, destination = LoginDestination.SUCCESS)
            }

            // Accepted: the OTP is on its way, move to the verification screen.
            response.isAccepted -> _uiState.update {
                it.copy(isSubmitting = false, destination = LoginDestination.OTP)
            }

            // Rejected (invalid captcha, rate limit, ...). Clear the single-use
            // captcha and fetch a new one so the next attempt can succeed.
            else -> {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        captcha = "",
                        isCaptchaAutoFilled = false,
                        errorMessage = response.serverError(),
                    )
                }
                loadCaptcha()
            }
        }
    }

    private fun handleFailure(failure: ApiResult.Failure) {
        _uiState.update { it.copy(isSubmitting = false, errorMessage = failure.toUiText()) }
        if (failure.kind == ErrorKind.SESSION_EXPIRED) {
            recoverSession()
        }
    }

    /** Re-establishes the session after it expired, without losing the UI. */
    private fun recoverSession() {
        viewModelScope.launch {
            repository.initializeSession(force = true)
            loadCaptcha()
        }
    }

    private companion object {
        /** Upper bound only; the exact captcha length is never assumed. */
        const val MAX_CAPTCHA_INPUT = 12
    }
}

/** Prefers the server's own message, otherwise falls back to a generic error. */
internal fun LoginResponse?.serverError(): UiText {
    return serverMessageToUiText(this?.errmsg)
}
