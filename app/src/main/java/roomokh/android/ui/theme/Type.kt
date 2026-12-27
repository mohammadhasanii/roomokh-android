package roomokh.android.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun style(weight: FontWeight, size: Int, lineHeight: Int) =
    TextStyle(fontWeight = weight, fontSize = size.sp, lineHeight = lineHeight.sp)

/** System font with a small, clear hierarchy. */
val AppTypography = Typography(
    displaySmall = style(FontWeight.SemiBold, 28, 36),
    titleLarge = style(FontWeight.SemiBold, 20, 28),
    titleMedium = style(FontWeight.SemiBold, 16, 24),
    bodyLarge = style(FontWeight.Normal, 16, 24),
    bodyMedium = style(FontWeight.Normal, 14, 20),
    labelLarge = style(FontWeight.SemiBold, 15, 20),
    labelMedium = style(FontWeight.Medium, 12, 16),
)
