package com.nextdesk.app.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.nextdesk.app.core.settings.AccentColor
import com.nextdesk.app.core.settings.ThemeMode
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Paleta "Nexus" (proposta A da identidade visual). */
object NexusColors {
    val AzulNoite = Color(0xFF14215A)
    val AzulPauta = Color(0xFF2F4BD0)
    val Turquesa = Color(0xFF2DD4C4)
    val Nevoa = Color(0xFFE8EDFF)
    val Grafite = Color(0xFF475569)
}

private val LightColors = lightColorScheme(
    primary = NexusColors.AzulPauta,
    onPrimary = Color.White,
    primaryContainer = NexusColors.Nevoa,
    onPrimaryContainer = NexusColors.AzulNoite,
    secondary = NexusColors.AzulNoite,
    onSecondary = Color.White,
    tertiary = NexusColors.Turquesa,
    onTertiary = NexusColors.AzulNoite,
    background = Color(0xFFF3F5FF),
    onBackground = NexusColors.AzulNoite,
    surface = Color.White,
    onSurface = NexusColors.AzulNoite,
    surfaceVariant = NexusColors.Nevoa,
    onSurfaceVariant = NexusColors.Grafite,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DB0FF),
    onPrimary = Color(0xFF0B1440),
    primaryContainer = Color(0xFF22358F),
    onPrimaryContainer = NexusColors.Nevoa,
    secondary = Color(0xFFB8C4F5),
    onSecondary = Color(0xFF0B1440),
    tertiary = NexusColors.Turquesa,
    onTertiary = NexusColors.AzulNoite,
    background = Color(0xFF0B1230),
    onBackground = NexusColors.Nevoa,
    surface = Color(0xFF121B45),
    onSurface = NexusColors.Nevoa,
    surfaceVariant = Color(0xFF1B2658),
    onSurfaceVariant = Color(0xFFB8C4E6),
)

/** Cores de destaque: primária e container, no claro e no escuro. O restante da paleta Nexus não muda. */
private class AccentSet(val light: Color, val lightContainer: Color, val dark: Color, val darkContainer: Color)

private fun accentSet(accent: AccentColor): AccentSet? = when (accent) {
    AccentColor.NEXUS -> null
    AccentColor.TURQUESA -> AccentSet(Color(0xFF0F8F85), Color(0xFFD5F7F3), Color(0xFF4FE0D2), Color(0xFF0F4D48))
    AccentColor.VIOLETA -> AccentSet(Color(0xFF6D3FD0), Color(0xFFEADFFF), Color(0xFFC4A8FF), Color(0xFF3F2680))
    AccentColor.VERDE -> AccentSet(Color(0xFF1E8A4C), Color(0xFFD8F5E3), Color(0xFF6FD99A), Color(0xFF145A33))
    AccentColor.LARANJA -> AccentSet(Color(0xFFC25A10), Color(0xFFFFE6D2), Color(0xFFFFB27A), Color(0xFF6B3207))
}

/** Cor mostrada na bolinha de escolha da tela de Configurações. */
fun accentPreview(accent: AccentColor): Color = accentSet(accent)?.light ?: NexusColors.AzulPauta

@Composable
fun NextDeskTheme(
    mode: ThemeMode,
    accent: AccentColor = AccentColor.NEXUS,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val set = accentSet(accent)
    val colors = when {
        set == null -> if (dark) DarkColors else LightColors
        dark -> DarkColors.copy(primary = set.dark, primaryContainer = set.darkContainer)
        else -> LightColors.copy(primary = set.light, primaryContainer = set.lightContainer)
    }
    val base = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(base.density, base.fontScale * fontScale)) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
