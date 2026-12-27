package roomokh.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import roomokh.android.ui.common.UiText
import roomokh.android.ui.common.asString
import roomokh.android.ui.theme.Accent
import roomokh.android.ui.theme.Danger
import roomokh.android.ui.theme.DangerSurface
import roomokh.android.ui.theme.InkMuted
import roomokh.android.ui.theme.OnAccent
import roomokh.android.ui.theme.Success
import roomokh.android.ui.theme.SuccessSurface
import roomokh.android.ui.theme.SurfaceMuted

/** Full width primary action with an inline loading state. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
) {
    val isActive = enabled && !isLoading

    Button(
        onClick = onClick,
        enabled = isActive,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Accent,
            contentColor = OnAccent,
            disabledContainerColor = SurfaceMuted,
            disabledContentColor = InkMuted,
        ),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = InkMuted,
            )
        } else {
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Inline error or success banner. */
@Composable
fun MessageBanner(
    message: UiText,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    val background = if (isError) DangerSurface else SuccessSurface
    val contentColor = if (isError) Danger else Success

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (isError) Icons.Filled.Warning else Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = message.asString(),
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor,
        )
    }
}
