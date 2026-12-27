package roomokh.android.ui.dashboard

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
import roomokh.android.core.QuotaReset
import roomokh.android.data.model.ApiResult
import roomokh.android.data.model.ErrorKind
import roomokh.android.data.model.ServiceDashboard
import roomokh.android.network.AuthRepository
import roomokh.android.network.ServiceRepository
import roomokh.android.session.SessionManager
import roomokh.android.ui.common.UiText
import roomokh.android.ui.common.toUiText

enum class QuotaState { READY, LOADING, FAILED }

data class DashboardUiState(
    val isLoading: Boolean = false,
    val data: ServiceDashboard? = null,
    val quota: QuotaState = QuotaState.READY,
    val daysToReset: Int = 0,
    val cycleLength: Int = 0,
    val error: UiText? = null,
    /** Set when the session is gone, by expiry or log out. */
    val signedOut: Boolean = false,
    val showLoginSuccess: Boolean = false,
)

class DashboardViewModel(
    private val serviceRepository: ServiceRepository,
    private val authRepository: AuthRepository,
    private val session: SessionManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState(showLoginSuccess = session.consumeJustLoggedIn()))
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        refresh()
        if (_uiState.value.showLoginSuccess) {
            viewModelScope.launch {
                delay(SUCCESS_BANNER_MS)
                _uiState.update { it.copy(showLoginSuccess = false) }
            }
        }
    }

    /** Also used by Retry. Cancels a quota load still running. */
    fun refresh() {
        if (_uiState.value.isLoading) return
        loadJob?.cancel()
        _uiState.update {
            it.copy(
                isLoading = true,
                error = null,
                quota = if (it.data != null && it.data.remainingQuotaGb == null) QuotaState.LOADING else it.quota,
            )
        }

        loadJob = viewModelScope.launch {
            val generation = session.generation
            when (val result = serviceRepository.loadDashboard()) {
                is ApiResult.Success -> {
                    val raw = result.data
                    val needsScripts = raw.remainingQuotaGb == null || raw.hasPlaceholders
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            data = raw,
                            quota = if (raw.remainingQuotaGb == null) QuotaState.LOADING else QuotaState.READY,
                            daysToReset = QuotaReset.daysUntilReset(),
                            cycleLength = QuotaReset.cycleLength(),
                        )
                    }
                    if (needsScripts) completeQuota(raw, generation)
                }

                is ApiResult.Failure -> handleFailure(result, generation)
            }
        }
    }

    fun logout() {
        loadJob?.cancel()
        session.logout()
        authRepository.reset()
        _uiState.update { it.copy(signedOut = true) }
    }

    private suspend fun completeQuota(raw: ServiceDashboard, generation: Int) {
        when (val result = serviceRepository.completeWithScripts(raw)) {
            is ApiResult.Success -> _uiState.update {
                it.copy(
                    data = result.data,
                    quota = if (result.data.remainingQuotaGb == null) QuotaState.FAILED else QuotaState.READY,
                )
            }

            is ApiResult.Failure ->
                if (result.kind == ErrorKind.SESSION_EXPIRED) {
                    handleFailure(result, generation)
                } else {
                    // A quota the server did send stays on screen.
                    if (raw.remainingQuotaGb == null) _uiState.update { it.copy(quota = QuotaState.FAILED) }
                }
        }
    }

    /** Only a real expiry signs out; everything else keeps the session and offers Retry. */
    private fun handleFailure(failure: ApiResult.Failure, generation: Int) {
        if (failure.kind == ErrorKind.SESSION_EXPIRED) {
            if (session.expire(generation)) {
                authRepository.reset()
                _uiState.update { it.copy(isLoading = false, signedOut = true) }
            }
            return
        }
        val message = if (failure.kind == ErrorKind.PARSE) {
            UiText.Res(R.string.error_no_service_data)
        } else {
            failure.toUiText()
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                error = message,
                quota = if (it.quota == QuotaState.LOADING) QuotaState.FAILED else it.quota,
                showLoginSuccess = false,
            )
        }
    }

    private companion object {
        const val SUCCESS_BANNER_MS = 2_500L
    }
}
