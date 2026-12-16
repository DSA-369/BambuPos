package com.bambufoodtruck.pos.ui.theme

import androidx.compose.ui.graphics.Color

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

enum class ThemeMode(val label: String, val icon: String) {
    SYSTEM("Sistema", "🌓"),
    LIGHT("Claro", "☀️"),
    DARK("Oscuro", "🌙");

    companion object {
        fun fromName(name: String): ThemeMode {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
        }
    }
}

enum class BrandPalette(
    val displayName: String,
    val previewColor: Color
) {
    BAMBU_GREEN("Verde Bambú", Color(0xFF1B6D3D)),
    OCEAN_BLUE("Azul Comercial", Color(0xFF0D5C91)),
    TERRACOTTA_ORANGE("Terracota", Color(0xFFB84A14)),
    WINE_RED("Vino / Rojo", Color(0xFF9E1C34)),
    GRAPHITE_GOLD("Grafito Dorado", Color(0xFF37474F));

    companion object {
        fun fromName(name: String): BrandPalette {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: BAMBU_GREEN
        }
    }
}