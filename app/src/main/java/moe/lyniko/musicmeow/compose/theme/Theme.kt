package moe.lyniko.musicmeow.compose.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import moe.lyniko.musicmeow.compose.model.DarkThemePreference

private val LightPalette = lightColorScheme(
    primary = HarborBlue,
    onPrimary = Mist,
    primaryContainer = HarborBlueDark,
    onPrimaryContainer = Mist,
    secondary = Copper,
    onSecondary = Stone,
    secondaryContainer = Color(0xFFF9E2D6),
    onSecondaryContainer = Stone,
    background = Color(0xFFF8FAFA),
    onBackground = Stone,
    surface = Color(0xFFFFFFFF),
    onSurface = Stone
)

private val DarkPalette = darkColorScheme(
    primary = HarborBlueNight,
    onPrimary = SlateNight,
    primaryContainer = HarborBlueDark,
    onPrimaryContainer = CloudNight,
    secondary = CopperNight,
    onSecondary = SlateNight,
    secondaryContainer = Color(0xFF4B2B1C),
    onSecondaryContainer = Color(0xFFFFE6D7),
    background = Color(0xFF0B1014),
    onBackground = CloudNight,
    surface = Color(0xFF121A1F),
    onSurface = CloudNight
)

@Composable
fun MusicTagTheme(
    darkThemePreference: DarkThemePreference = DarkThemePreference.FollowSystem,
    primaryColorHex: String = "#245A73",
    accentColorHex: String = "#C16B3B",
    allowBlackTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (darkThemePreference) {
        DarkThemePreference.FollowSystem -> isSystemInDarkTheme()
        DarkThemePreference.On -> true
        DarkThemePreference.Off -> false
    }

    val primary = parseColor(primaryColorHex, if (darkTheme) HarborBlueNight else HarborBlue)
    val accent = parseColor(accentColorHex, if (darkTheme) CopperNight else Copper)
    val palette = (if (darkTheme) DarkPalette else LightPalette).customize(
        primary = primary,
        secondary = accent,
        useBlackTheme = allowBlackTheme && darkTheme
    )

    MaterialTheme(
        colorScheme = palette,
        typography = MusicTagTypography,
        content = content
    )
}

private fun parseColor(value: String, fallback: Color): Color {
    val normalized = value.trim()
    val longValue = normalized.removePrefix("#").toLongOrNull(16) ?: return fallback
    return when (normalized.length) {
        7 -> Color((0xFF000000 or longValue).toInt())
        9 -> Color(longValue.toInt())
        else -> fallback
    }
}

private fun ColorScheme.customize(primary: Color, secondary: Color, useBlackTheme: Boolean): ColorScheme {
    val blackSurface = Color(0xFF000000)
    val blackBackground = Color(0xFF000000)
    return this.copy(
        primary = primary,
        secondary = secondary,
        surface = if (useBlackTheme) blackSurface else surface,
        background = if (useBlackTheme) blackBackground else background
    )
}
