package roomokh.android.ui.login

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import roomokh.android.R
import roomokh.android.ui.components.AppTextField
import roomokh.android.ui.components.BottomActionScreen
import roomokh.android.ui.components.MessageBanner
import roomokh.android.ui.components.PrimaryButton
import roomokh.android.ui.theme.Ink
import roomokh.android.ui.theme.InkMuted
import roomokh.android.ui.theme.Outline
import roomokh.android.ui.theme.SurfaceMuted

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    onOtpRequested: () -> Unit,
    onAlreadyLoggedIn: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.destination) {
        when (state.destination) {
            LoginDestination.OTP -> {
                onOtpRequested()
                viewModel.onNavigated()
            }

            LoginDestination.SUCCESS -> {
                onAlreadyLoggedIn()
                viewModel.onNavigated()
            }

            null -> Unit
        }
    }

    LoginContent(
        state = state,
        onMobileChange = viewModel::onMobileChange,
        onCaptchaChange = viewModel::onCaptchaChange,
        onRefreshCaptcha = viewModel::refreshCaptcha,
        onSubmit = viewModel::submit,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LoginContent(
    state: LoginUiState,
    onMobileChange: (String) -> Unit,
    onCaptchaChange: (String) -> Unit,
    onRefreshCaptcha: () -> Unit,
    onSubmit: () -> Unit,
) {
    // Keep the captcha, its field and any error above the keyboard and button.
    val captchaArea = remember { BringIntoViewRequester() }
    var captchaFocused by remember { mutableStateOf(false) }
    val keyboardHeight = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(keyboardHeight, captchaFocused, state.errorMessage) {
        if (captchaFocused || state.errorMessage != null) {
            delay(100)
            captchaArea.bringIntoView()
        }
    }

    // With the number already there, the security code is the next thing to type.
    val captchaFocus = remember { FocusRequester() }
    LaunchedEffect(state.isMobilePrefilled) {
        if (state.isMobilePrefilled && state.captcha.isEmpty()) captchaFocus.requestFocus()
    }

    BottomActionScreen(
        action = {
            PrimaryButton(
                text = stringResource(R.string.action_send_code),
                onClick = onSubmit,
                enabled = !state.isCaptchaLoading,
                isLoading = state.isSubmitting,
            )
        },
    ) {
        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.login_title),
            style = MaterialTheme.typography.displaySmall,
            color = Ink,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.login_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = InkMuted,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(24.dp))

        AppTextField(
            value = state.mobile,
            onValueChange = onMobileChange,
            label = stringResource(R.string.label_mobile),
            placeholder = stringResource(R.string.hint_mobile),
            enabled = !state.isSubmitting,
            keyboardType = KeyboardType.Phone,
            imeAction = ImeAction.Next,
            trailingIcon = if (state.mobile.isNotEmpty() && !state.isSubmitting) {
                {
                    IconButton(onClick = { onMobileChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.mobile_clear),
                            tint = InkMuted,
                        )
                    }
                }
            } else {
                null
            },
        )

        Spacer(Modifier.height(16.dp))

        Column(Modifier.bringIntoViewRequester(captchaArea)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CaptchaImage(
                    imageData = state.captchaImage,
                    isLoading = state.isCaptchaLoading,
                    onRefresh = onRefreshCaptcha,
                    modifier = Modifier.weight(1f),
                )

                IconButton(
                    onClick = onRefreshCaptcha,
                    enabled = !state.isCaptchaLoading && !state.isSubmitting,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.captcha_refresh),
                        tint = Ink,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            AppTextField(
                value = state.captcha,
                onValueChange = onCaptchaChange,
                label = stringResource(R.string.label_captcha),
                modifier = Modifier
                    .focusRequester(captchaFocus)
                    .onFocusChanged { captchaFocused = it.isFocused },
                placeholder = stringResource(R.string.hint_captcha),
                enabled = !state.isSubmitting,
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
                onImeAction = onSubmit,
                supportingText = if (state.isCaptchaAutoFilled) {
                    stringResource(R.string.captcha_autofilled)
                } else {
                    null
                },
            )

            if (state.errorMessage != null) {
                Spacer(Modifier.height(12.dp))
                MessageBanner(message = state.errorMessage, isError = true)
            }
        }
    }
}

/**
 * Renders the captcha bitmap with its aspect ratio preserved and lets the user
 * refresh it by tapping the image itself.
 */
@Composable
private fun CaptchaImage(
    imageData: ByteArray?,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val bitmap = remember(imageData) {
        imageData?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }

    Box(
        modifier = modifier
            .height(64.dp)
            .clip(shape)
            // Captchas are drawn for a light page: keep a white plate in both themes.
            .background(if (bitmap != null && !isLoading) Color.White else SurfaceMuted)
            .border(1.dp, Outline, shape)
            .clickable(enabled = !isLoading, onClick = onRefresh),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoading -> CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = InkMuted,
            )

            bitmap != null -> Image(
                bitmap = bitmap,
                contentDescription = stringResource(R.string.captcha_image),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )

            else -> Text(
                text = stringResource(R.string.action_retry),
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted,
            )
        }
    }
}
