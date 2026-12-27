package roomokh.android.ui.speed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import roomokh.android.speedtest.SpeedError
import roomokh.android.speedtest.SpeedProgress
import roomokh.android.speedtest.SpeedResult
import roomokh.android.speedtest.SpeedStore
import roomokh.android.speedtest.SpeedTestEngine
import roomokh.android.speedtest.SpeedTestException

sealed interface SpeedState {
    data object Idle : SpeedState
    data class Running(val progress: SpeedProgress) : SpeedState
    data class Done(val result: SpeedResult) : SpeedState
    data class Failed(val error: SpeedError) : SpeedState
}

/** Tests run only when [start] is called from a tap. */
class SpeedTestViewModel(
    private val engine: SpeedTestEngine,
    private val store: SpeedStore,
) : ViewModel() {

    private val _state = MutableStateFlow<SpeedState>(SpeedState.Idle)
    val state: StateFlow<SpeedState> = _state.asStateFlow()

    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.value = try {
                val result = engine.run { _state.value = SpeedState.Running(it) }
                store.save(result)
                SpeedState.Done(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SpeedTestException) {
                SpeedState.Failed(e.error)
            } catch (e: Exception) {
                SpeedState.Failed(SpeedError.SERVER)
            }
        }
    }

    fun stop() {
        if (job?.isActive != true) return
        job?.cancel()
        _state.value = SpeedState.Idle
    }
}
