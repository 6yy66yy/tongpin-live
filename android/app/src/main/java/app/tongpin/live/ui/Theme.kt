package app.tongpin.live.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight

private val LightColors = lightColorScheme(
    primary = Color(0xFFE7655A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5E0),
    onPrimaryContainer = Color(0xFF4B1814),
    secondary = Color(0xFF2F8A78),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF5ED),
    onSecondaryContainer = Color(0xFF0B3B33),
    tertiary = Color(0xFF5269B6),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE4E9FF),
    onTertiaryContainer = Color(0xFF202B60),
    background = Color(0xFFF6F7F8),
    surface = Color.White,
    surfaceVariant = Color(0xFFEDF1F2),
    onSurface = Color(0xFF17242B),
    onSurfaceVariant = Color(0xFF64747A),
    outline = Color(0xFFD4DDDE)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFA091),
    onPrimary = Color(0xFF43120E),
    primaryContainer = Color(0xFF6F2D28),
    onPrimaryContainer = Color(0xFFFFDAD5),
    secondary = Color(0xFF83D6C4),
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF145047),
    onSecondaryContainer = Color(0xFFA0F2DE),
    tertiary = Color(0xFFB8C1FF),
    onTertiary = Color(0xFF292A67),
    background = Color(0xFF0D171D),
    surface = Color(0xFF16252D),
    surfaceVariant = Color(0xFF25363D),
    onSurface = Color(0xFFF1F5F4),
    onSurfaceVariant = Color(0xFFAAB9BC),
    outline = Color(0xFF53666B),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF3B0907)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

private val AppTypography = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold),
        bodyLarge = bodyLarge.copy(lineHeight = bodyLarge.fontSize * 1.32f),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold)
    )
}

@Composable
fun TongpinTheme(content: @Composable () -> Unit) {
    val darkTheme = isSystemInDarkTheme()
    val colorScheme = if (darkTheme) DarkColors else LightColors
    // The XML theme is a light Material theme, so without this the status
    // and navigation bars stay light in system dark mode.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = AppShapes,
        typography = AppTypography,
        content = content
    )
}
