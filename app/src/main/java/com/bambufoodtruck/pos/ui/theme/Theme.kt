package com.bambufoodtruck.pos.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 1. Verde Bambú (Natural, Food Truck, Fruterías, Abastos)
private val BambuLightScheme = lightColorScheme(
    primary = Color(0xFF1B6D3D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA4F5BC),
    onPrimaryContainer = Color(0xFF00210E),
    secondary = Color(0xFF4E6353),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0E8D4),
    onSecondaryContainer = Color(0xFF0C1F13),
    tertiary = Color(0xFFAF52EE),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF9752EA),
    onTertiaryContainer = Color(0xFFA961EE)
)

private val BambuDarkScheme = darkColorScheme(
    primary = Color(0xFF89D8A1),
    onPrimary = Color(0xFF00391C),
    primaryContainer = Color(0xFF00522B),
    onPrimaryContainer = Color(0xFFA4F5BC),
    secondary = Color(0xFFB5CCB8),
    onSecondary = Color(0xFF213527),
    secondaryContainer = Color(0xFF374B3C),
    onSecondaryContainer = Color(0xFFD0E8D4),
    tertiary = Color(0xFFCE93D8),
    onTertiary = Color(0xFFA66AEE),
    tertiaryContainer = Color(0xFF9752EA),
    onTertiaryContainer = Color(0xFFF3E5F5)
)

// 2. Azul Comercial (Repuestos, Farmacias, Ferreterías, Minimarkets)
private val OceanLightScheme = lightColorScheme(
    primary = Color(0xFF0D5C91),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE5FF),
    onPrimaryContainer = Color(0xFF001D32),
    secondary = Color(0xFF51606F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4E4F6),
    onSecondaryContainer = Color(0xFF0D1D2A),
    tertiary = Color(0xFF006A60),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF74F8E5),
    onTertiaryContainer = Color(0xFF00201C)
)

private val OceanDarkScheme = darkColorScheme(
    primary = Color(0xFF94CCFF),
    onPrimary = Color(0xFF003352),
    primaryContainer = Color(0xFF004B74),
    onPrimaryContainer = Color(0xFFCDE5FF),
    secondary = Color(0xFFB8C8DA),
    onSecondary = Color(0xFF23323F),
    secondaryContainer = Color(0xFF394857),
    onSecondaryContainer = Color(0xFFD4E4F6),
    tertiary = Color(0xFF53DBC9),
    onTertiary = Color(0xFF003731),
    tertiaryContainer = Color(0xFF005048),
    onTertiaryContainer = Color(0xFF74F8E5)
)

// 3. Terracota (Panaderías, Cafeterías, Comida Rápida)
private val TerracottaLightScheme = lightColorScheme(
    primary = Color(0xFFB84A14),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCD),
    onPrimaryContainer = Color(0xFF3B0E00),
    secondary = Color(0xFF77574A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDBCD),
    onSecondaryContainer = Color(0xFF2C160C),
    tertiary = Color(0xFF685F12),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF1E48A),
    onTertiaryContainer = Color(0xFF201C00)
)

private val TerracottaDarkScheme = darkColorScheme(
    primary = Color(0xFFFFB596),
    onPrimary = Color(0xFF601B00),
    primaryContainer = Color(0xFF872900),
    onPrimaryContainer = Color(0xFFFFDBCD),
    secondary = Color(0xFFE7BDB0),
    onSecondary = Color(0xFF442A20),
    secondaryContainer = Color(0xFF5D4034),
    onSecondaryContainer = Color(0xFFFFDBCD),
    tertiary = Color(0xFFD4C871),
    onTertiary = Color(0xFF363100),
    tertiaryContainer = Color(0xFF4F4800),
    onTertiaryContainer = Color(0xFFF1E48A)
)

// 4. Vino / Rojo (Carnicerías, Charcuterías, Restaurantes)
private val WineLightScheme = lightColorScheme(
    primary = Color(0xFF9E1C34),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9DD),
    onPrimaryContainer = Color(0xFF40000D),
    secondary = Color(0xFF765659),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9DD),
    onSecondaryContainer = Color(0xFF2C1518),
    tertiary = Color(0xFF785930),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDDB5),
    onTertiaryContainer = Color(0xFF2B1700)
)

private val WineDarkScheme = darkColorScheme(
    primary = Color(0xFFFFB2BC),
    onPrimary = Color(0xFF650019),
    primaryContainer = Color(0xFF820724),
    onPrimaryContainer = Color(0xFFFFD9DD),
    secondary = Color(0xFFE6BDC0),
    onSecondary = Color(0xFF44292C),
    secondaryContainer = Color(0xFF5C3F42),
    onSecondaryContainer = Color(0xFFFFD9DD),
    tertiary = Color(0xFFE9C08E),
    onTertiary = Color(0xFF442B06),
    tertiaryContainer = Color(0xFF5E411B),
    onTertiaryContainer = Color(0xFFFFDDB5)
)

// 5. Grafito Dorado (Boutiques, Electrónica, Estilo Ejecutivo)
private val GraphiteLightScheme = lightColorScheme(
    primary = Color(0xFF37474F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5E4EC),
    onPrimaryContainer = Color(0xFF0E1D24),
    secondary = Color(0xFF546067),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8E4EC),
    onSecondaryContainer = Color(0xFF111D23),
    tertiary = Color(0xFF825500),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDDB2),
    onTertiaryContainer = Color(0xFF291800)
)

private val GraphiteDarkScheme = darkColorScheme(
    primary = Color(0xFFB9C8D0),
    onPrimary = Color(0xFF233239),
    primaryContainer = Color(0xFF3A4950),
    onPrimaryContainer = Color(0xFFD5E4EC),
    secondary = Color(0xFFBCC8D0),
    onSecondary = Color(0xFF263238),
    secondaryContainer = Color(0xFF3C484F),
    onSecondaryContainer = Color(0xFFD8E4EC),
    tertiary = Color(0xFFFFB94F),
    onTertiary = Color(0xFF452B00),
    tertiaryContainer = Color(0xFF633F00),
    onTertiaryContainer = Color(0xFFFFDDB2)
)

private fun getColorSchemeForPalette(palette: BrandPalette, darkTheme: Boolean): ColorScheme {
    return when (palette) {
        BrandPalette.BAMBU_GREEN -> if (darkTheme) BambuDarkScheme else BambuLightScheme
        BrandPalette.OCEAN_BLUE -> if (darkTheme) OceanDarkScheme else OceanLightScheme
        BrandPalette.TERRACOTTA_ORANGE -> if (darkTheme) TerracottaDarkScheme else TerracottaLightScheme
        BrandPalette.WINE_RED -> if (darkTheme) WineDarkScheme else WineLightScheme
        BrandPalette.GRAPHITE_GOLD -> if (darkTheme) GraphiteDarkScheme else GraphiteLightScheme
    }
}

@Composable
fun BambuPosTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    brandPalette: BrandPalette = BrandPalette.BAMBU_GREEN,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = getColorSchemeForPalette(brandPalette, darkTheme)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}