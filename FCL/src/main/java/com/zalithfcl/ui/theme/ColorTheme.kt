package com.zalithfcl.ui.theme

import androidx.compose.ui.graphics.Color

data class ColorTheme(
    val embermire: Color,
    val velvetRose: Color,
    val mistwave: Color,
    val glacier: Color,
    val verdantField: Color,
    val urbanAsh: Color,
    val verdantDawn: Color
) {
    fun pick(type: ColorThemeType): Color = when (type) {
        ColorThemeType.EMBERMIRE -> embermire
        ColorThemeType.VELVET_ROSE -> velvetRose
        ColorThemeType.MISTWAVE -> mistwave
        ColorThemeType.GLACIER -> glacier
        ColorThemeType.VERDANTFIELD -> verdantField
        ColorThemeType.URBAN_ASH -> urbanAsh
        ColorThemeType.VERDANT_DAWN -> verdantDawn
        ColorThemeType.DYNAMIC -> glacier
    }
}

enum class ColorThemeType(val displayName: String) {
    DYNAMIC("Material You (Dynamic)"),
    EMBERMIRE("Embermire"),
    VELVET_ROSE("Velvet Rose"),
    MISTWAVE("Mistwave"),
    GLACIER("Glacier"),
    VERDANTFIELD("Verdant Field"),
    URBAN_ASH("Urban Ash"),
    VERDANT_DAWN("Verdant Dawn")
}

enum class ActionMenuSide(val label: String) {
    LEFT("Trái"),
    RIGHT("Phải")
}
