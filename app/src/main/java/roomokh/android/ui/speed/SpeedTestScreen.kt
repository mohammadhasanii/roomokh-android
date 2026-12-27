package roomokh.android.ui.speed

import android.app.Activity
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import roomokh.android.R
import roomokh.android.speedtest.SpeedError
import roomokh.android.speedtest.SpeedPhase
import roomokh.android.speedtest.SpeedResult
import roomokh.android.ui.common.UiText
import roomokh.android.ui.components.BottomActionScreen
import roomokh.android.ui.components.MessageBanner
import roomokh.android.ui.components.PrimaryButton
import roomokh.android.ui.theme.Accent
import roomokh.android.ui.theme.Ink
import roomokh.android.ui.theme.InkMuted
import roomokh.android.ui.theme.Warning

@Composable
fun SpeedTestScreen(viewModel: SpeedTestViewModel, planMbps: Int?, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val running = state is SpeedState.Running

    // Going to the background or leaving the screen cancels; rotating does not.
    DisposableEffect(lifecycle) {
        val changingConfiguration = { (context as? Activity)?.isChangingConfigurations == true }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !changingConfiguration()) viewModel.stop()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }
    val leave = {
        viewModel.stop()
        onBack()
    }
    BackHandler(onBack = leave)

    val vpn = run {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        manager?.getNetworkCapabilities(manager.activeNetwork)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    }

    BottomActionScreen(
        action = {
            PrimaryButton(
                text = stringResource(
                    when (state) {
                        is SpeedState.Running -> R.string.speed_stop
                        is SpeedState.Done -> R.string.speed_again
                        is SpeedState.Failed -> R.string.action_retry
                        SpeedState.Idle -> R.string.speed_start
                    }
                ),
                onClick = { if (running) viewModel.stop() else viewModel.start() },
            )
        },
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = leave) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back), tint = Ink)
            }
            Text(stringResource(R.string.speed_title), style = MaterialTheme.typography.titleLarge, color = Ink)
        }

        if (vpn) Note(stringResource(R.string.speed_vpn), warning = true)

        when (val current = state) {
            is SpeedState.Done -> Result(current.result, planMbps)
            else -> {
                val progress = (current as? SpeedState.Running)?.progress
                val phase = progress?.phase
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    listOf(
                        SpeedPhase.PING to R.string.speed_ping,
                        SpeedPhase.DOWNLOAD to R.string.speed_download,
                        SpeedPhase.UPLOAD to R.string.speed_upload,
                    ).forEach { (entry, label) ->
                        Text(
                            stringResource(label),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (entry == phase) Accent else InkMuted,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                val live = progress?.mbps ?: 0.0
                SpeedGauge(live.toFloat(), stringResource(R.string.speed_gauge_description, formatMbps(live)))
                Text(formatMbps(live), style = MaterialTheme.typography.displayMedium, color = Ink)
                Text(stringResource(R.string.speed_mbps), style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                if (progress != null) {
                    Spacer(Modifier.height(8.dp))
                    ThroughputLine(progress.history, stringResource(R.string.speed_line_description))
                    Note(stringResource(R.string.speed_data_used, formatData(progress.bytesUsed)))
                }
            }
        }

        (state as? SpeedState.Failed)?.let {
            Spacer(Modifier.height(12.dp))
            MessageBanner(message = UiText.Res(errorText(it.error)), isError = true)
        }

        Spacer(Modifier.height(12.dp))
        if (state is SpeedState.Idle || state is SpeedState.Failed) Note(stringResource(R.string.speed_data_warning))
        Note(stringResource(R.string.speed_about))
    }
}

@Composable
private fun Note(text: String, warning: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (warning) Warning else InkMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Result(result: SpeedResult, planMbps: Int?) {
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth()) {
        Figure(
            stringResource(R.string.speed_download),
            formatMbps(result.downloadMbps),
            stringResource(R.string.speed_mbps),
            Modifier.weight(1f),
        )
        Figure(
            stringResource(R.string.speed_upload),
            formatMbps(result.uploadMbps),
            stringResource(R.string.speed_mbps),
            Modifier.weight(1f),
        )
    }
    planMbps?.let {
        Note(stringResource(R.string.speed_of_plan, formatMbps(result.downloadMbps), it.toString()))
    }
    Spacer(Modifier.height(24.dp))
    Row(Modifier.fillMaxWidth()) {
        val millis = stringResource(R.string.speed_ms)
        Figure(stringResource(R.string.speed_ping), formatMbps(result.pingMs), millis, Modifier.weight(1f))
        Figure(stringResource(R.string.speed_jitter), formatMbps(result.jitterMs), millis, Modifier.weight(1f))
    }
    Spacer(Modifier.height(16.dp))
    Note(stringResource(R.string.speed_data_used, formatData(result.bytesUsed)))
}

@Composable
private fun Figure(label: String, value: String, unit: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
        Text(value, style = MaterialTheme.typography.displaySmall, color = Ink)
        Text(unit, style = MaterialTheme.typography.labelMedium, color = InkMuted)
    }
}

private fun errorText(error: SpeedError): Int = when (error) {
    SpeedError.OFFLINE -> R.string.speed_error_offline
    SpeedError.TIMEOUT -> R.string.speed_error_timeout
    SpeedError.RATE_LIMITED -> R.string.speed_error_limited
    SpeedError.SERVER -> R.string.speed_error_server
}
