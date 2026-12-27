package roomokh.android.ui.otp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import roomokh.android.R
import roomokh.android.core.Constants
import roomokh.android.ui.components.BottomActionScreen
import roomokh.android.ui.components.MessageBanner
import roomokh.android.ui.components.OtpInput
import roomokh.android.ui.components.PrimaryButton
import roomokh.android.ui.theme.Accent
import roomokh.android.ui.theme.Ink
import roomokh.android.ui.theme.InkMuted
import roomokh.android.ui.theme.SurfaceMuted

@Composable
fun OtpScreen(
    viewModel: OtpViewModel,
    onBack: () -> Unit,
    onVerified: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.navigateToSuccess) {
        if (state.navigateToSuccess) {
            onVerified()
            viewModel.onSuccessHandled()
        }
    }

    OtpContent(
        state = state,
        onOtpChange = viewModel::onOtpChange,
        onVerify = viewModel::verify,
        onResend = viewModel::resend,
        onBack = onBack,
    )
}

@Composable
private fun OtpContent(
    state: OtpUiState,
    onOtpChange: (String) -> Unit,
    onVerify: () -> Unit,
    onResend: () -> Unit,
    onBack: () -> Unit,
) {
    BottomActionScreen(
        action = {
            PrimaryButton(
                text = stringResource(R.string.action_verify),
                onClick = onVerify,
                enabled = state.otp.length == Constants.OTP_LENGTH,
                isLoading = state.isVerifying,
            )
        },
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.Start),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = Ink,
            )
        }

        Text(
            text = stringResource(R.string.otp_title),
            style = MaterialTheme.typography.displaySmall,
            color = Ink,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.otp_sent_to),
            style = MaterialTheme.typography.bodyMedium,
            color = InkMuted,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(12.dp))

        // Destination mobile number, shown as a subtle chip.
        Text(
            text = state.mobile,
            style = MaterialTheme.typography.titleMedium,
            color = Ink,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceMuted)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )

        Spacer(Modifier.height(24.dp))

        OtpInput(
            value = state.otp,
            onValueChange = onOtpChange,
            enabled = !state.isVerifying,
            isError = state.errorMessage != null,
        )

        if (state.errorMessage != null) {
            Spacer(Modifier.height(12.dp))
            MessageBanner(message = state.errorMessage, isError = true)
        }

        val remaining = state.remainingSeconds
        if (remaining != null && remaining > 0) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.otp_resend_in, formatDuration(remaining)),
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted,
            )
        }

        if (state.resendAvailable) {
            TextButton(
                onClick = onResend,
                enabled = state.canResend,
            ) {
                Text(
                    text = stringResource(R.string.action_resend),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (state.canResend) Accent else InkMuted,
                )
            }
        }
    }
}

/** Formats a countdown as `m:ss`. */
private fun formatDuration(seconds: Int): String {
    val minutes = seconds / 60
    val secs = seconds % 60
    return "$minutes:${secs.toString().padStart(2, '0')}"
}
