package roomokh.android.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import roomokh.android.core.Constants
import roomokh.android.ui.theme.Accent
import roomokh.android.ui.theme.Danger
import roomokh.android.ui.theme.Ink
import roomokh.android.ui.theme.Outline
import roomokh.android.ui.theme.Surface

/**
 * Fixed length numeric code input.
 *
 * - One box per digit with automatic focus advance.
 * - Pasting the whole code into any box fills the remaining ones.
 * - Rendered left-to-right, because numeric codes are read that way.
 */
@Composable
fun OtpInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    length: Int = Constants.OTP_LENGTH,
    enabled: Boolean = true,
    isError: Boolean = false,
) {
    val focusRequesters = remember(length) { List(length) { FocusRequester() } }
    val focusManager = LocalFocusManager.current

    // Open the numeric keyboard on entry, and again after a rejected code is cleared.
    LaunchedEffect(value.isEmpty(), enabled) {
        if (value.isEmpty() && enabled) focusRequesters.first().requestFocus()
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(length) { index ->
                val boxValue = value.getOrNull(index)?.toString().orEmpty()

                OutlinedTextField(
                    value = boxValue,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }
                        val updated = when {
                            // Everything after this box was deleted.
                            digits.isEmpty() -> value.take(index)
                            // Plain entry, or a paste that fills following boxes.
                            else -> (value.take(index) + digits).take(length)
                        }
                        onValueChange(updated)

                        when {
                            updated.length >= length -> focusManager.clearFocus()
                            else -> {
                                val target = (index + digits.length.coerceAtLeast(1))
                                    .coerceAtMost(length - 1)
                                focusRequesters[target].requestFocus()
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequesters[index]),
                    enabled = enabled,
                    singleLine = true,
                    isError = isError,
                    shape = RoundedCornerShape(16.dp),
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        color = Ink,
                        textAlign = TextAlign.Center,
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusRequesters.getOrNull(index + 1)?.requestFocus() },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Outline,
                        errorBorderColor = Danger,
                        cursorColor = Accent,
                        focusedContainerColor = Surface,
                        unfocusedContainerColor = Surface,
                        errorContainerColor = Surface,
                    ),
                )
            }
        }
    }
}
