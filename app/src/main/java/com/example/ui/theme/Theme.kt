package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode

private val TuboxDarkColorScheme = darkColorScheme(
    primary = BrandVibrantPurple,
    onPrimary = Color.White,
    primaryContainer = TuboxCrimsonContainerDark,
    onPrimaryContainer = Color(0xFFEFDFFF),
    secondary = BrandNeonMagenta,
    onSecondary = Color.White,
    secondaryContainer = TuboxVioletContainerDark,
    onSecondaryContainer = Color(0xFFFEDBFF),
    tertiary = BrandNeonCyan,
    onTertiary = Color(0xFF001F29),
    tertiaryContainer = TuboxAmberContainerDark,
    onTertiaryContainer = Color(0xFFB5F5FF),
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF242442),
    error = Color(0xFFFF4D6D),
    onError = Color.White
)

private val TuboxLightColorScheme = lightColorScheme(
    primary = Color(0xFF7B1FF2),
    onPrimary = Color.White,
    primaryContainer = TuboxCrimsonContainerLight,
    onPrimaryContainer = Color(0xFF28005E),
    secondary = Color(0xFFC414DE),
    onSecondary = Color.White,
    secondaryContainer = TuboxVioletContainerLight,
    onSecondaryContainer = Color(0xFF450052),
    tertiary = BrandElectricBlue,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDEE9FF),
    onTertiaryContainer = Color(0xFF001952),
    background = AlabasterBg,
    onBackground = AlabasterTextPrimary,
    surface = AlabasterSurface,
    onSurface = AlabasterTextPrimary,
    surfaceVariant = AlabasterSurfaceHigh,
    onSurfaceVariant = AlabasterTextSecondary,
    surfaceContainerLow = Color(0xFFFBFCFF),
    surfaceContainer = AlabasterSurfaceHigh,
    surfaceContainerHigh = Color(0xFFE4E7F6),
    outline = AlabasterOutline,
    outlineVariant = Color(0xFFDADDF0),
    error = Color(0xFFD32F2F),
    onError = Color.White
)

private val TuboxOceanBlueColorScheme = lightColorScheme(
    primary = BrandElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E6FF),
    onPrimaryContainer = Color(0xFF001C55),
    secondary = BrandCyanAccessible,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD2F6FF),
    onSecondaryContainer = Color(0xFF002633),
    tertiary = BrandVibrantPurple,
    onTertiary = Color.White,
    background = Color(0xFFF3F8FF),
    onBackground = Color(0xFF090D1C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF090D1C),
    surfaceVariant = Color(0xFFE6EFFF),
    onSurfaceVariant = Color(0xFF3E5278),
    surfaceContainerLow = Color(0xFFF8FBFF),
    surfaceContainer = Color(0xFFECF3FF),
    surfaceContainerHigh = Color(0xFFDCE9FF),
    outline = Color(0xFFBDD1EE),
    error = Color(0xFFD32F2F),
    onError = Color.White
)

private val TuboxEmeraldGreenColorScheme = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF022C22),
    secondary = BrandCyanAccessible,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = BrandElectricBlue,
    onTertiary = Color.White,
    background = Color(0xFFF2FBF7),
    onBackground = Color(0xFF0B291E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0B291E),
    surfaceVariant = Color(0xFFE3F7EE),
    onSurfaceVariant = Color(0xFF345E4C),
    surfaceContainerLow = Color(0xFFF7FDF9),
    surfaceContainer = Color(0xFFE8F9F0),
    surfaceContainerHigh = Color(0xFFD5F3E4),
    outline = Color(0xFFB5E0CB),
    error = Color(0xFFD32F2F),
    onError = Color.White
)

private val TuboxRoyalPurpleColorScheme = lightColorScheme(
    primary = Color(0xFF7B1FF2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE2FF),
    onPrimaryContainer = Color(0xFF28005E),
    secondary = BrandNeonMagentaDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFAE2FF),
    onSecondaryContainer = Color(0xFF4A044E),
    tertiary = BrandElectricBlue,
    onTertiary = Color.White,
    background = Color(0xFFF7F4FF),
    onBackground = Color(0xFF190B33),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF190B33),
    surfaceVariant = Color(0xFFEFE7FF),
    onSurfaceVariant = Color(0xFF4F3B78),
    surfaceContainerLow = Color(0xFFFAF8FF),
    surfaceContainer = Color(0xFFF1E9FF),
    surfaceContainerHigh = Color(0xFFE5D7FF),
    outline = Color(0xFFCBB8F2),
    error = Color(0xFFD32F2F),
    onError = Color.White
)

private val TuboxSunsetGoldColorScheme = lightColorScheme(
    primary = BrandElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDEE8FF),
    onPrimaryContainer = Color(0xFF001C52),
    secondary = Color(0xFFC414DE),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE2FF),
    onSecondaryContainer = Color(0xFF450052),
    tertiary = Color(0xFF0088A8),
    onTertiary = Color.White,
    background = Color(0xFFF6F7FE),
    onBackground = Color(0xFF0B0E1D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0B0E1D),
    surfaceVariant = Color(0xFFEAEEFA),
    onSurfaceVariant = Color(0xFF464E6B),
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = Color(0xFFEEF1FC),
    surfaceContainerHigh = Color(0xFFE0E5F8),
    outline = Color(0xFFC3CAE6),
    error = Color(0xFFD32F2F),
    onError = Color.White
)

val TuboxShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TuboxTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.LIGHT -> TuboxLightColorScheme
        AppThemeMode.DARK -> TuboxDarkColorScheme
        AppThemeMode.OCEAN_BLUE -> TuboxOceanBlueColorScheme
        AppThemeMode.EMERALD_GREEN -> TuboxEmeraldGreenColorScheme
        AppThemeMode.ROYAL_PURPLE -> TuboxRoyalPurpleColorScheme
        AppThemeMode.SUNSET_GOLD -> TuboxSunsetGoldColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TuboxTypography,
        shapes = TuboxShapes,
        content = content
    )
}
