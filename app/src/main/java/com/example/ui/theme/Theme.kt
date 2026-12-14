package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val CityLensLightColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = OnTerracotta,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = OnTerracottaContainer,
    secondary = OceanTealSecondary,
    onSecondary = OnOceanTeal,
    secondaryContainer = OceanTealContainer,
    onSecondaryContainer = OnOceanTealContainer,
    tertiary = OchreGoldTertiary,
    onTertiary = OnOchreGold,
    tertiaryContainer = OchreGoldContainer,
    onTertiaryContainer = OnOchreGoldContainer,
    background = TravertineBackground,
    onBackground = CharcoalInk,
    surface = ElevatedCreamSurface,
    onSurface = CharcoalInk,
    surfaceVariant = WarmSandSurfaceVariant,
    onSurfaceVariant = WarmSlateMuted,
    surfaceContainerLow = TravertineBackground,
    surfaceContainer = WarmSandSurfaceVariant,
    surfaceContainerHigh = WarmLinenContainerHigh,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = CrimsonAlert,
    onError = OnCrimsonAlert,
    errorContainer = CrimsonContainer
)

private val CityLensDarkColorScheme = darkColorScheme(
    primary = CoralTerracottaDark,
    onPrimary = OnCoralTerracottaDark,
    primaryContainer = TerracottaContainerDark,
    onPrimaryContainer = OnTerracottaContainerDark,
    secondary = SeafoamTealDark,
    onSecondary = OnSeafoamTealDark,
    secondaryContainer = TealContainerDark,
    onSecondaryContainer = OnTealContainerDark,
    tertiary = AmberGoldDark,
    onTertiary = OnAmberGoldDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    background = ObsidianBackground,
    onBackground = ParchmentInkDark,
    surface = CharcoalSurface,
    onSurface = ParchmentInkDark,
    surfaceVariant = DeepSlateSurfaceVariant,
    onSurfaceVariant = MutedSandDark,
    surfaceContainerLow = ObsidianBackground,
    surfaceContainer = DeepSlateSurfaceVariant,
    surfaceContainerHigh = DeepSlateContainerHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer
)

val CityLensShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Immutable
data class EditorialAtlasTokens(
    val sunlitAccent: Color,
    val rainAccent: Color,
    val freshGreenAccent: Color,
    val sunsetAccent: Color,
    val heroScrimStart: Color,
    val heroScrimEnd: Color,
    val isDark: Boolean
)

val LocalEditorialTokens = staticCompositionLocalOf {
    EditorialAtlasTokens(
        sunlitAccent = SunlitAmber,
        rainAccent = RainCobalt,
        freshGreenAccent = EmeraldFresh,
        sunsetAccent = SunsetCoral,
        heroScrimStart = Color(0xCC1E1C1A),
        heroScrimEnd = Color(0x331E1C1A),
        isDark = false
    )
}

@Composable
fun CityLensTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> CityLensDarkColorScheme
        else -> CityLensLightColorScheme
    }

    val extendedTokens = if (darkTheme) {
        EditorialAtlasTokens(
            sunlitAccent = AmberGoldDark,
            rainAccent = SeafoamTealDark,
            freshGreenAccent = Color(0xFF5AC28F),
            sunsetAccent = CoralTerracottaDark,
            heroScrimStart = Color(0xDE0E1011),
            heroScrimEnd = Color(0x4D0E1011),
            isDark = true
        )
    } else {
        EditorialAtlasTokens(
            sunlitAccent = SunlitAmber,
            rainAccent = RainCobalt,
            freshGreenAccent = EmeraldFresh,
            sunsetAccent = SunsetCoral,
            heroScrimStart = Color(0xCC241C18),
            heroScrimEnd = Color(0x2E241C18),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalEditorialTokens provides extendedTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CityLensTypography,
            shapes = CityLensShapes,
            content = content
        )
    }
}
