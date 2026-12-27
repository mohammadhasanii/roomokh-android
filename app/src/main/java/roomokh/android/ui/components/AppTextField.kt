package roomokh.android.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import roomokh.android.ui.theme.Accent
import roomokh.android.ui.theme.Danger
import roomokh.android.ui.theme.Ink
import roomokh.android.ui.theme.InkMuted
import roomokh.android.ui.theme.Outline
import roomokh.android.ui.theme.Surface
import roomokh.android.ui.theme.SurfaceMuted

/** Rounded text field used across the app. */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    isError: Boolean = false,
    enabled: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
    supportingText: String? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val hint: String? = placeholder
    val placeholderContent: (@Composable () -> Unit)? = if (hint != null) {
        {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted,
            )
        }
    } else {
        null
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        isError = isError,
        shape = RoundedCornerShape(16.dp),
        label = {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
        },
        placeholder = placeholderContent,
        trailingIcon = trailingIcon,
        supportingText = supportingText?.let { text ->
            { Text(text = text, style = MaterialTheme.typography.labelMedium, color = InkMuted) }
        },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction?.invoke() },
            onDone = { onImeAction?.invoke() },
            onGo = { onImeAction?.invoke() },
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Accent,
            unfocusedBorderColor = Outline,
            errorBorderColor = Danger,
            focusedLabelColor = Accent,
            unfocusedLabelColor = InkMuted,
            errorLabelColor = Danger,
            cursorColor = Accent,
            focusedContainerColor = Surface,
            unfocusedContainerColor = Surface,
            errorContainerColor = Surface,
            disabledContainerColor = SurfaceMuted,
        ),
    )
}
