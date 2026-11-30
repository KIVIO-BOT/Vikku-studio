package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.model.AccentPreset
import com.example.core.model.ThemePreference

@Immutable
data class VikkuExtendedColors(
    val isDark: Boolean,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val borderSubtle: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentCyan: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val codeBackground: Color,
    val codeGutter: Color
)

val LocalVikkuColors = staticCompositionLocalOf {
    VikkuExtendedColors(
        isDark = true,
        cardSurface = CharcoalCard,
        elevatedSurface = CharcoalElevated,
        borderSubtle = CharcoalBorder,
        accentPrimary = ElectricViolet,
        accentSecondary = CobaltBlue,
        accentCyan = CyberCyan,
        success = EmeraldSuccess,
        warning = AmberWarning,
        error = RoseError,
        codeBackground = ObsidianBlack,
        codeGutter = CharcoalSurface
    )
}

private val VikkuShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VikkuStudioTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    accentPreset: AccentPreset = AccentPreset.VIOLET_BLUE,
    content: @Composable () -> Unit
) {
    val isDark = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    val (primaryAccent, secondaryAccent, tertiaryAccent) = when (accentPreset) {
        AccentPreset.VIOLET_BLUE -> Triple(
            if (isDark) ElectricViolet else VioletDeep,
            if (isDark) CobaltBlue else BlueDeep,
            CyberCyan
        )
        AccentPreset.CYBER_CYAN -> Triple(
            if (isDark) CyberCyan else Color(0xFF0891B2),
            if (isDark) CobaltBlue else BlueDeep,
            ElectricViolet
        )
        AccentPreset.ROYAL_INDIGO -> Triple(
            if (isDark) Color(0xFF6366F1) else Color(0xFF4F46E5),
            if (isDark) ElectricViolet else VioletDeep,
            BlueSoft
        )
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = primaryAccent,
            onPrimary = Color.White,
            primaryContainer = VioletMuted,
            onPrimaryContainer = VioletSoft,
            secondary = secondaryAccent,
            onSecondary = Color.White,
            secondaryContainer = BlueMuted,
            onSecondaryContainer = BlueSoft,
            tertiary = tertiaryAccent,
            onTertiary = ObsidianBlack,
            background = ObsidianBlack,
            onBackground = TextPrimaryDark,
            surface = CharcoalSurface,
            onSurface = TextPrimaryDark,
            surfaceVariant = CharcoalCard,
            onSurfaceVariant = TextSecondaryDark,
            surfaceContainer = CharcoalCard,
            surfaceContainerHigh = CharcoalElevated,
            surfaceContainerLowest = ObsidianBlack,
            outline = CharcoalBorder,
            outlineVariant = Color(0xFF1F273A),
            error = RoseError,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primaryAccent,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFEDE9FE),
            onPrimaryContainer = VioletDeep,
            secondary = secondaryAccent,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFDBEAFE),
            onSecondaryContainer = BlueDeep,
            tertiary = Color(0xFF0891B2),
            onTertiary = Color.White,
            background = LightBackground,
            onBackground = TextPrimaryLight,
            surface = LightSurface,
            onSurface = TextPrimaryLight,
            surfaceVariant = LightCard,
            onSurfaceVariant = TextSecondaryLight,
            surfaceContainer = LightCard,
            surfaceContainerHigh = LightElevated,
            surfaceContainerLowest = LightSurface,
            outline = LightBorder,
            outlineVariant = Color(0xFFE2E8F0),
            error = Color(0xFFE11D48),
            onError = Color.White
        )
    }

    val extendedColors = VikkuExtendedColors(
        isDark = isDark,
        cardSurface = if (isDark) CharcoalCard else LightSurface,
        elevatedSurface = if (isDark) CharcoalElevated else LightCard,
        borderSubtle = if (isDark) CharcoalBorder else LightBorder,
        accentPrimary = primaryAccent,
        accentSecondary = secondaryAccent,
        accentCyan = tertiaryAccent,
        success = EmeraldSuccess,
        warning = AmberWarning,
        error = if (isDark) RoseError else Color(0xFFE11D48),
        codeBackground = if (isDark) Color(0xFF06080D) else Color(0xFFF8FAFC),
        codeGutter = if (isDark) Color(0xFF0E131D) else Color(0xFFEEF2F6)
    )

    CompositionLocalProvider(LocalVikkuColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VikkuTypography,
            shapes = VikkuShapes,
            content = content
        )
    }
}
