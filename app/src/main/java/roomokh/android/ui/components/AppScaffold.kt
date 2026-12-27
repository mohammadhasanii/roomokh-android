package roomokh.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import roomokh.android.ui.theme.Background
import roomokh.android.ui.theme.Ink
import roomokh.android.ui.theme.StatusBar

/**
 * App root: paints the status bar area (the system colour attribute is ignored
 * from Android 15) and keeps every screen below it. The status bar inset is
 * consumed here, so screens using systemBarsPadding do not apply it twice.
 */
@Composable
fun AppScaffold(content: @Composable () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = Background, contentColor = Ink) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(StatusBar)
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .consumeWindowInsets(WindowInsets.statusBars)
            ) {
                content()
            }
        }
    }
}
