package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class AppThemeMode(val label: String, val studioTitle: String) {
    SYSTEM("System", "Auto Sync"),
    LIGHT("Light", "Luminous Sky"),
    DARK("Dark", "Carbon Night"),
    EMERALD("Emerald", "Emerald Carbon"),
    SUNSET("Sunset", "Sunset Arena")
}

data class ThemePreviewPalette(
    val canvas: Color,
    val surface: Color,
    val primary: Color,
    val secondary: Color,
    val ink: Color,
    val outline: Color
)

fun AppThemeMode.previewPalette(isSystemDark: Boolean): ThemePreviewPalette {
    val effective = if (this == AppThemeMode.SYSTEM) {
        if (isSystemDark) AppThemeMode.DARK else AppThemeMode.LIGHT
    } else this
    return when (effective) {
        AppThemeMode.LIGHT -> ThemePreviewPalette(
            canvas = SkyAzureCanvas,
            surface = PastelSkySurface,
            primary = RoyalSkyBlue,
            secondary = CyanAzure,
            ink = DeepRoyalInk,
            outline = OutlinePastelBlue
        )
        AppThemeMode.EMERALD -> ThemePreviewPalette(
            canvas = EmeraldStudioCanvas,
            surface = EmeraldStudioSurface,
            primary = EmeraldStudioPrimary,
            secondary = EmeraldStudioSecondary,
            ink = EmeraldStudioInkPrimary,
            outline = EmeraldStudioOutline
        )
        AppThemeMode.SUNSET -> ThemePreviewPalette(
            canvas = SunsetArenaCanvas,
            surface = SunsetArenaSurface,
            primary = SunsetArenaPrimary,
            secondary = SunsetArenaSecondary,
            ink = SunsetArenaInkPrimary,
            outline = SunsetArenaOutline
        )
        AppThemeMode.DARK, AppThemeMode.SYSTEM -> ThemePreviewPalette(
            canvas = MidnightCanvas,
            surface = MidnightSurface,
            primary = DarkPrimaryBlue,
            secondary = DarkCyanAzure,
            ink = DarkInkPrimary,
            outline = MidnightOutline
        )
    }
}

data class GymSemanticColors(
    val activeGreen: Color,
    val activeGreenContainer: Color,
    val warningAmber: Color,
    val warningAmberContainer: Color,
    val alertCoral: Color,
    val alertCoralContainer: Color,
    val infoCyan: Color,
    val infoCyanContainer: Color,
    val accentVolt: Color,
    val onAccentVolt: Color,
    val isDark: Boolean,
    val modalSurface: Color = MidnightSurface,
    val modalBorder: Color = MidnightOutline,
    val heroBannerStart: Color = Color(0xFF1B3A7A),
    val heroBannerEnd: Color = Color(0xFF0E1D40),
    val heroContourColor: Color = Color(0xFF60A5FA),
    val updateActionBlue: Color = RoyalSkyBlue,
    val onUpdateActionBlue: Color = PureIceWhite
)

val LocalGymSemanticColors = staticCompositionLocalOf {
    GymSemanticColors(
        activeGreen = EmeraldActive,
        activeGreenContainer = EmeraldContainerLight,
        warningAmber = AmberWarning,
        warningAmberContainer = AmberContainerLight,
        alertCoral = CoralAlert,
        alertCoralContainer = CoralContainerLight,
        infoCyan = CyanInfo,
        infoCyanContainer = CyanContainerLight,
        accentVolt = RoyalSkyBlue,
        onAccentVolt = PureIceWhite,
        isDark = false,
        modalSurface = PureIceWhite,
        modalBorder = OutlinePastelBlue,
        heroBannerStart = Color(0xFF2251D1),
        heroBannerEnd = Color(0xFF0EA5E9),
        heroContourColor = Color(0xFFFFFFFF)
    )
}

private val SkyLuxuryLightColorScheme = lightColorScheme(
    primary = RoyalSkyBlue,
    onPrimary = PureIceWhite,
    primaryContainer = PastelSkyCard,
    onPrimaryContainer = DeepRoyalInk,
    secondary = CyanAzure,
    onSecondary = PureIceWhite,
    secondaryContainer = CyanContainerLight,
    onSecondaryContainer = DeepRoyalInk,
    tertiary = OrchidLavender,
    onTertiary = PureIceWhite,
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = DeepRoyalInk,
    background = SkyAzureCanvas,
    onBackground = DeepRoyalInk,
    surface = PastelSkySurface,
    onSurface = DeepRoyalInk,
    surfaceVariant = PastelSkyCard,
    onSurfaceVariant = RichSapphireInk,
    surfaceContainerLow = Color(0xFFF7FAFF),
    surfaceContainer = Color(0xFFF0F5FF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = PastelSkyCard,
    outline = OutlinePastelBlue,
    outlineVariant = OutlinePastelBlue,
    error = CoralAlert,
    onError = PureIceWhite,
    errorContainer = CoralContainerLight,
    onErrorContainer = CoralAlert
)

private val MidnightDarkColorScheme = darkColorScheme(
    primary = DarkPrimaryBlue,
    onPrimary = PureIceWhite,
    primaryContainer = Color(0xFF1D3261),
    onPrimaryContainer = Color(0xFFDCEBFF),
    secondary = DarkCyanAzure,
    onSecondary = MidnightCanvas,
    secondaryContainer = Color(0xFF12304A),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = DarkOrchidLavender,
    onTertiary = MidnightCanvas,
    tertiaryContainer = Color(0xFF2B204D),
    onTertiaryContainer = Color(0xFFEDE9FE),
    background = MidnightCanvas,
    onBackground = DarkInkPrimary,
    surface = MidnightSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = MidnightCard,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerLow = Color(0xFF10192B),
    surfaceContainer = MidnightSurface,
    surfaceContainerHigh = Color(0xFF1B2945),
    surfaceContainerHighest = MidnightCard,
    outline = MidnightOutline,
    outlineVariant = MidnightOutlineSubtle,
    error = CoralAlertDark,
    onError = MidnightCanvas,
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralAlertDark
)

private val EmeraldCarbonColorScheme = darkColorScheme(
    primary = EmeraldStudioPrimary,
    onPrimary = EmeraldStudioOnPrimary,
    primaryContainer = Color(0xFF113F2E),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = EmeraldStudioSecondary,
    onSecondary = EmeraldStudioCanvas,
    secondaryContainer = Color(0xFF12383D),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = EmeraldStudioTertiary,
    onTertiary = EmeraldStudioCanvas,
    tertiaryContainer = Color(0xFF193C31),
    onTertiaryContainer = Color(0xFFECFDF5),
    background = EmeraldStudioCanvas,
    onBackground = EmeraldStudioInkPrimary,
    surface = EmeraldStudioSurface,
    onSurface = EmeraldStudioInkPrimary,
    surfaceVariant = EmeraldStudioCard,
    onSurfaceVariant = EmeraldStudioInkSecondary,
    surfaceContainerLow = Color(0xFF0E1B16),
    surfaceContainer = EmeraldStudioSurface,
    surfaceContainerHigh = EmeraldStudioContainerHigh,
    surfaceContainerHighest = EmeraldStudioCard,
    outline = EmeraldStudioOutline,
    outlineVariant = EmeraldStudioOutlineSubtle,
    error = CoralAlertDark,
    onError = EmeraldStudioCanvas,
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralAlertDark
)

private val SunsetCrimsonColorScheme = darkColorScheme(
    primary = SunsetArenaPrimary,
    onPrimary = PureIceWhite,
    primaryContainer = Color(0xFF4F1A22),
    onPrimaryContainer = Color(0xFFFFE4E6),
    secondary = SunsetArenaSecondary,
    onSecondary = SunsetArenaCanvas,
    secondaryContainer = Color(0xFF452C12),
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = SunsetArenaTertiary,
    onTertiary = SunsetArenaCanvas,
    tertiaryContainer = Color(0xFF471E26),
    onTertiaryContainer = Color(0xFFFFE4E6),
    background = SunsetArenaCanvas,
    onBackground = SunsetArenaInkPrimary,
    surface = SunsetArenaSurface,
    onSurface = SunsetArenaInkPrimary,
    surfaceVariant = SunsetArenaCard,
    onSurfaceVariant = SunsetArenaInkSecondary,
    surfaceContainerLow = Color(0xFF180F13),
    surfaceContainer = SunsetArenaSurface,
    surfaceContainerHigh = SunsetArenaContainerHigh,
    surfaceContainerHighest = SunsetArenaCard,
    outline = SunsetArenaOutline,
    outlineVariant = SunsetArenaOutlineSubtle,
    error = CoralAlertDark,
    onError = SunsetArenaCanvas,
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralAlertDark
)

@Composable
fun ApexPulseTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    accentOverrideHex: String? = null,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val resolvedMode = when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemDark) AppThemeMode.DARK else AppThemeMode.LIGHT
        else -> themeMode
    }
    val useDarkTheme = resolvedMode != AppThemeMode.LIGHT

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDarkTheme
                controller.isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }

    val baseColorScheme = when (resolvedMode) {
        AppThemeMode.LIGHT -> SkyLuxuryLightColorScheme
        AppThemeMode.DARK -> MidnightDarkColorScheme
        AppThemeMode.EMERALD -> EmeraldCarbonColorScheme
        AppThemeMode.SUNSET -> SunsetCrimsonColorScheme
        AppThemeMode.SYSTEM -> MidnightDarkColorScheme
    }

    val baseSemanticColors = when (resolvedMode) {
        AppThemeMode.LIGHT -> GymSemanticColors(
            activeGreen = EmeraldActive,
            activeGreenContainer = EmeraldContainerLight,
            warningAmber = AmberWarning,
            warningAmberContainer = AmberContainerLight,
            alertCoral = CoralAlert,
            alertCoralContainer = CoralContainerLight,
            infoCyan = CyanInfo,
            infoCyanContainer = CyanContainerLight,
            accentVolt = RoyalSkyBlue,
            onAccentVolt = PureIceWhite,
            isDark = false,
            modalSurface = PureIceWhite,
            modalBorder = OutlinePastelBlue,
            heroBannerStart = Color(0xFF2251D1),
            heroBannerEnd = Color(0xFF0EA5E9),
            heroContourColor = Color(0xFFFFFFFF),
            updateActionBlue = RoyalSkyBlue,
            onUpdateActionBlue = PureIceWhite
        )
        AppThemeMode.EMERALD -> GymSemanticColors(
            activeGreen = EmeraldStudioPrimary,
            activeGreenContainer = Color(0xFF103829),
            warningAmber = AmberWarningDark,
            warningAmberContainer = AmberContainerDark,
            alertCoral = CoralAlertDark,
            alertCoralContainer = CoralContainerDark,
            infoCyan = EmeraldStudioSecondary,
            infoCyanContainer = Color(0xFF11353B),
            accentVolt = EmeraldStudioPrimary,
            onAccentVolt = EmeraldStudioOnPrimary,
            isDark = true,
            modalSurface = EmeraldStudioContainerHigh,
            modalBorder = EmeraldStudioOutline,
            heroBannerStart = Color(0xFF0F3D2E),
            heroBannerEnd = Color(0xFF0A221B),
            heroContourColor = EmeraldStudioPrimary,
            updateActionBlue = RoyalSkyBlue,
            onUpdateActionBlue = PureIceWhite
        )
        AppThemeMode.SUNSET -> GymSemanticColors(
            activeGreen = EmeraldActiveDark,
            activeGreenContainer = EmeraldContainerDark,
            warningAmber = SunsetArenaSecondary,
            warningAmberContainer = Color(0xFF422810),
            alertCoral = SunsetArenaPrimary,
            alertCoralContainer = Color(0xFF4A1821),
            infoCyan = SunsetArenaSecondary,
            infoCyanContainer = Color(0xFF3E2614),
            accentVolt = SunsetArenaPrimary,
            onAccentVolt = PureIceWhite,
            isDark = true,
            modalSurface = SunsetArenaContainerHigh,
            modalBorder = SunsetArenaOutline,
            heroBannerStart = Color(0xFF5C1B28),
            heroBannerEnd = Color(0xFF231118),
            heroContourColor = SunsetArenaSecondary,
            updateActionBlue = RoyalSkyBlue,
            onUpdateActionBlue = PureIceWhite
        )
        AppThemeMode.DARK, AppThemeMode.SYSTEM -> GymSemanticColors(
            activeGreen = EmeraldActiveDark,
            activeGreenContainer = EmeraldContainerDark,
            warningAmber = AmberWarningDark,
            warningAmberContainer = AmberContainerDark,
            alertCoral = CoralAlertDark,
            alertCoralContainer = CoralContainerDark,
            infoCyan = CyanInfoDark,
            infoCyanContainer = CyanContainerDark,
            accentVolt = DarkPrimaryBlue,
            onAccentVolt = PureIceWhite,
            isDark = true,
            modalSurface = Color(0xFF17243E),
            modalBorder = MidnightOutline,
            heroBannerStart = Color(0xFF1C3873),
            heroBannerEnd = Color(0xFF0E1933),
            heroContourColor = DarkCyanAzure,
            updateActionBlue = RoyalSkyBlue,
            onUpdateActionBlue = PureIceWhite
        )
    }

    val overrideColor = com.example.remote.parseHexColorOrNull(accentOverrideHex)
    val colorScheme = if (overrideColor != null) {
        baseColorScheme.copy(
            primary = overrideColor,
            primaryContainer = overrideColor.copy(alpha = if (useDarkTheme) 0.24f else 0.14f)
        )
    } else {
        baseColorScheme
    }
    val semanticColors = if (overrideColor != null) {
        baseSemanticColors.copy(
            accentVolt = overrideColor,
            infoCyan = overrideColor,
            infoCyanContainer = overrideColor.copy(alpha = if (useDarkTheme) 0.22f else 0.13f),
            heroContourColor = overrideColor
        )
    } else {
        baseSemanticColors
    }

    CompositionLocalProvider(LocalGymSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ApexPulseTypography,
            shapes = ApexPulseShapes,
            content = content
        )
    }
}
