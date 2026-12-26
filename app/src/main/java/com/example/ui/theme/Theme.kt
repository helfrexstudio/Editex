package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val StudioDarkColorScheme = darkColorScheme(
    primary = CreatorCrimson,
    onPrimary = Color.White,
    primaryContainer = CreatorCrimsonContainer,
    onPrimaryContainer = CreatorCrimsonBright,
    secondary = StudioTeal,
    onSecondary = Color(0xFF00201E),
    secondaryContainer = StudioTealContainer,
    onSecondaryContainer = StudioTeal,
    tertiary = CaptionAmber,
    onTertiary = Color(0xFF281900),
    tertiaryContainer = CaptionAmberContainer,
    onTertiaryContainer = CaptionAmber,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = StudioSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = Color(0xFF07080A),
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceVariant,
    surfaceContainerHigh = StudioElevated,
    surfaceContainerHighest = Color(0xFF303542),
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle,
    error = Color(0xFFFF5468),
    onError = Color.White,
)

private val StudioLightColorScheme = lightColorScheme(
    primary = CreatorCrimsonLight,
    onPrimary = Color.White,
    primaryContainer = CreatorCrimsonContainerLight,
    onPrimaryContainer = Color(0xFF6B0019),
    secondary = StudioTealLight,
    onSecondary = Color.White,
    secondaryContainer = StudioTealContainerLight,
    onSecondaryContainer = Color(0xFF003734),
    tertiary = Color(0xFFCC7A00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEBC2),
    onTertiaryContainer = Color(0xFF422700),
    background = LightStudioBg,
    onBackground = TextPrimaryLight,
    surface = LightStudioSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightStudioSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFC),
    surfaceContainer = LightStudioSurfaceVariant,
    surfaceContainerHigh = LightStudioElevated,
    surfaceContainerHighest = Color(0xFFD6DBE6),
    outline = LightStudioOutline,
    outlineVariant = Color(0xFFE5E9F0),
    error = Color(0xFFD92D46),
    onError = Color.White,
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HelfrexCutTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = StudioShapes,
        content = content,
    )
}
