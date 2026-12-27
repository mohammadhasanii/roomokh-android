package roomokh.android

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import roomokh.android.ui.components.AppScaffold
import roomokh.android.ui.components.StartupScreen
import roomokh.android.ui.navigation.RoomokhApp
import roomokh.android.ui.theme.Background
import roomokh.android.ui.theme.RoomokhTheme
import roomokh.android.ui.theme.StatusBar
import java.util.Locale

private const val STARTUP_MS = 1_600L

class MainActivity : ComponentActivity() {

    /**
     * The interface is English only. Fixing the locale also keeps system and
     * library strings, number formatting and plurals in English.
     */
    override fun attachBaseContext(newBase: Context) {
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(Locale.ENGLISH)
        config.setLayoutDirection(Locale.ENGLISH)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val container = (application as MyApplication).container

        setContent {
            // Cold start only: rotation or returning to the app skips the startup screen.
            var authenticated by remember {
                mutableStateOf(container.sessionManager.restored.takeIf { container.startupShown })
            }
            LaunchedEffect(Unit) {
                if (authenticated != null) return@LaunchedEffect
                val started = SystemClock.uptimeMillis()
                val restored = container.sessionManager.restore()
                delay(STARTUP_MS - (SystemClock.uptimeMillis() - started))
                container.startupShown = true
                authenticated = restored
            }

            RoomokhTheme {
                // Icon colour follows the colour actually behind each system bar.
                val darkStatusIcons = StatusBar.luminance() > 0.4f
                val behindNavigation = if (authenticated == null) StatusBar else Background
                val darkNavigationIcons = behindNavigation.luminance() > 0.4f
                val windowColor = behindNavigation.toArgb()
                SideEffect {
                    window.decorView.setBackgroundColor(windowColor)
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = darkStatusIcons
                        isAppearanceLightNavigationBars = darkNavigationIcons
                    }
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    val signedIn = authenticated
                    if (signedIn == null) {
                        StartupScreen()
                    } else {
                        AppScaffold {
                            RoomokhApp(container = container, authenticated = signedIn)
                        }
                    }
                }
            }
        }
    }
}
