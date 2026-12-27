package roomokh.android.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** A neutral palette with one restrained green accent, in a light and a dark variant. */
data class Palette(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val outline: Color,
    val ink: Color,
    val inkMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val dangerSurface: Color,
    val success: Color,
    val successSurface: Color,
    val warning: Color,
    /** Keep in sync with R.color.status_bar, which covers startup. */
    val statusBar: Color,
)

val LightPalette = Palette(
    background = Color(0xFFF7F8F8),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFECEEF0),
    outline = Color(0xFFDDE1E4),
    ink = Color(0xFF17191C),
    inkMuted = Color(0xFF565D66),
    accent = Color(0xFF14694F),
    onAccent = Color(0xFFFFFFFF),
    danger = Color(0xFFB3261E),
    dangerSurface = Color(0xFFFCEEEE),
    success = Color(0xFF3F7D0C),
    successSurface = Color(0xFFEFF6E6),
    warning = Color(0xFF8A5A00),
    statusBar = Color(0xFF0B3D33),
)

val DarkPalette = Palette(
    background = Color(0xFF101214),
    surface = Color(0xFF191C1F),
    surfaceMuted = Color(0xFF262A2F),
    outline = Color(0xFF3A4046),
    ink = Color(0xFFECEEF0),
    inkMuted = Color(0xFFA7AEB6),
    accent = Color(0xFFB9F27C),
    onAccent = Color(0xFF0B2A22),
    danger = Color(0xFFF2B8B5),
    dangerSurface = Color(0xFF3A1F1E),
    success = Color(0xFF3DDC84),
    successSurface = Color(0xFF17301F),
    warning = Color(0xFFF2C266),
    statusBar = Color(0xFF0B3D33),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

val Background: Color @Composable get() = LocalPalette.current.background
val Surface: Color @Composable get() = LocalPalette.current.surface
val SurfaceMuted: Color @Composable get() = LocalPalette.current.surfaceMuted
val Outline: Color @Composable get() = LocalPalette.current.outline
val Ink: Color @Composable get() = LocalPalette.current.ink
val InkMuted: Color @Composable get() = LocalPalette.current.inkMuted
val Accent: Color @Composable get() = LocalPalette.current.accent
val OnAccent: Color @Composable get() = LocalPalette.current.onAccent
val Danger: Color @Composable get() = LocalPalette.current.danger
val DangerSurface: Color @Composable get() = LocalPalette.current.dangerSurface
val Success: Color @Composable get() = LocalPalette.current.success
val SuccessSurface: Color @Composable get() = LocalPalette.current.successSurface
val Warning: Color @Composable get() = LocalPalette.current.warning
val StatusBar: Color @Composable get() = LocalPalette.current.statusBar
