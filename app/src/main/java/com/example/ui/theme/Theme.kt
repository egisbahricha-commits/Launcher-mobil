package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class CockpitThemeMode(
    val id: String,
    val label: String,
    val primaryAccent: Color
) {
    VIOLET_COCKPIT("VIOLET_COCKPIT", "Violet Obsidian", VioletOrchid),
    MIDNIGHT_TEAL("MIDNIGHT_TEAL", "Midnight Teal", TealPulse),
    AMBER_CRUISE("AMBER_CRUISE", "Amber Night", AmberDrive),
    HIGH_CONTRAST("HIGH_CONTRAST", "High Contrast", Color(0xFF38BDF8));

    companion object {
        fun fromId(raw: String?): CockpitThemeMode =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: VIOLET_COCKPIT
    }
}

private val VioletObsidianColorScheme = darkColorScheme(
    primary = VioletOrchid,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = VioletContainer,
    onPrimaryContainer = VioletGlow,
    secondary = VioletDeep,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF27183D),
    onSecondaryContainer = VioletGlow,
    tertiary = EmeraldSafe,
    onTertiary = Color(0xFF081205),
    background = CockpitBg,
    onBackground = TextPrimary,
    surface = CockpitSurface,
    onSurface = TextPrimary,
    surfaceVariant = CockpitSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = CockpitCardBorder,
    error = RoseAlert,
    onError = CockpitBg
)

private val MidnightTealColorScheme = darkColorScheme(
    primary = TealPulse,
    onPrimary = Color(0xFF070C12),
    primaryContainer = TealContainer,
    onPrimaryContainer = TealPulse,
    secondary = AmberDrive,
    onSecondary = Color(0xFF070C12),
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberDrive,
    tertiary = EmeraldSafe,
    onTertiary = Color(0xFF070C12),
    background = Color(0xFF070C12),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0E1621),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF152130),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF233447),
    error = RoseAlert,
    onError = Color(0xFF070C12)
)

private val AmberCruiseColorScheme = darkColorScheme(
    primary = AmberDrive,
    onPrimary = Color(0xFF0A0806),
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberDrive,
    secondary = TealPulse,
    onSecondary = Color(0xFF0A0806),
    secondaryContainer = TealContainer,
    onSecondaryContainer = TealPulse,
    tertiary = EmeraldSafe,
    onTertiary = Color(0xFF0A0806),
    background = Color(0xFF0A0806),
    onBackground = TextPrimary,
    surface = Color(0xFF16110B),
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF231B12),
    onSurfaceVariant = Color(0xFFD6C5B3),
    outline = Color(0xFF3F3121),
    error = RoseAlert,
    onError = Color(0xFF0A0806)
)

private val HighContrastColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF020617),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFFFACC15),
    onSecondary = Color(0xFF020617),
    secondaryContainer = Color(0xFF422006),
    onSecondaryContainer = Color(0xFFFEF08A),
    tertiary = EmeraldSafe,
    onTertiary = Color(0xFF020617),
    background = Color(0xFF020617),
    onBackground = Color.White,
    surface = Color(0xFF0F172A),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF475569),
    error = RoseAlert,
    onError = Color(0xFF020617)
)

private val MonyetShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MonyetDriveTheme(
    themeMode: CockpitThemeMode = CockpitThemeMode.VIOLET_COCKPIT,
    content: @Composable () -> Unit
) {
    val scheme = when (themeMode) {
        CockpitThemeMode.VIOLET_COCKPIT -> VioletObsidianColorScheme
        CockpitThemeMode.MIDNIGHT_TEAL -> MidnightTealColorScheme
        CockpitThemeMode.AMBER_CRUISE -> AmberCruiseColorScheme
        CockpitThemeMode.HIGH_CONTRAST -> HighContrastColorScheme
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = MonyetTypography,
        shapes = MonyetShapes,
        content = content
    )
}
