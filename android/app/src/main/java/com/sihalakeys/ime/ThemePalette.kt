package com.sihalakeys.ime

import android.graphics.Color

/**
 * FlorisBoard-inspired Material 3 color palettes for SihalaKeys.
 */
data class ThemePalette(
    val id: String,
    val name: String,
    val isDark: Boolean,
    val background: Int,
    val smartbarBackground: Int,
    val smartbarDivider: Int,
    val keyBackground: Int,
    val keySpecialBackground: Int,
    val keyPressedBackground: Int,
    val keyBorder: Int,
    val accent: Int,
    val accentSoft: Int,
    val onAccent: Int,
    val keyText: Int,
    val keyHintText: Int,
    val spacebarText: Int,
    val chipBackground: Int,
    val chipText: Int,
    val chipPrimaryText: Int,
    val shadow: Int,
    val popupBackground: Int,
    val popupBorder: Int,
    val popupText: Int
)

object Themes {
    /** Classic FlorisBoard Dark (clean slate charcoal + soft green accent). */
    val FLORIS_DARK = ThemePalette(
        id = "floris_dark",
        name = "Floris Dark",
        isDark = true,
        background = Color.parseColor("#1B1C1E"),
        smartbarBackground = Color.parseColor("#1B1C1E"),
        smartbarDivider = Color.parseColor("#2E3136"),
        keyBackground = Color.parseColor("#2D2F34"),
        keySpecialBackground = Color.parseColor("#23252A"),
        keyPressedBackground = Color.parseColor("#42464E"),
        keyBorder = Color.parseColor("#35383E"),
        accent = Color.parseColor("#66BB6A"),
        accentSoft = Color.parseColor("#263D2A"),
        onAccent = Color.parseColor("#0D1F10"),
        keyText = Color.parseColor("#ECEFF1"),
        keyHintText = Color.parseColor("#9AA0A6"),
        spacebarText = Color.parseColor("#B0B7C0"),
        chipBackground = Color.parseColor("#282B30"),
        chipText = Color.parseColor("#DCE1E6"),
        chipPrimaryText = Color.parseColor("#81C784"),
        shadow = Color.parseColor("#101113"),
        popupBackground = Color.parseColor("#383B42"),
        popupBorder = Color.parseColor("#545A64"),
        popupText = Color.parseColor("#FFFFFF")
    )

    /** Classic FlorisBoard Light (crisp neutral gray + pure white flat keys). */
    val FLORIS_LIGHT = ThemePalette(
        id = "floris_light",
        name = "Floris Light",
        isDark = false,
        background = Color.parseColor("#E9ECF0"),
        smartbarBackground = Color.parseColor("#E9ECF0"),
        smartbarDivider = Color.parseColor("#D0D5DC"),
        keyBackground = Color.parseColor("#FFFFFF"),
        keySpecialBackground = Color.parseColor("#D8DDE6"),
        keyPressedBackground = Color.parseColor("#C7D0DC"),
        keyBorder = Color.parseColor("#D6DBE2"),
        accent = Color.parseColor("#2E7D32"),
        accentSoft = Color.parseColor("#D5E9D6"),
        onAccent = Color.WHITE,
        keyText = Color.parseColor("#1F2328"),
        keyHintText = Color.parseColor("#656D76"),
        spacebarText = Color.parseColor("#57606A"),
        chipBackground = Color.parseColor("#DCE1E8"),
        chipText = Color.parseColor("#24292F"),
        chipPrimaryText = Color.parseColor("#1B5E20"),
        shadow = Color.parseColor("#C8CED6"),
        popupBackground = Color.parseColor("#FFFFFF"),
        popupBorder = Color.parseColor("#C4CBD4"),
        popupText = Color.parseColor("#111418")
    )

    /** FlorisBoard AMOLED (pure black OLED background). */
    val FLORIS_AMOLED = ThemePalette(
        id = "floris_amoled",
        name = "Floris AMOLED",
        isDark = true,
        background = Color.parseColor("#000000"),
        smartbarBackground = Color.parseColor("#000000"),
        smartbarDivider = Color.parseColor("#1F2226"),
        keyBackground = Color.parseColor("#181A1D"),
        keySpecialBackground = Color.parseColor("#101214"),
        keyPressedBackground = Color.parseColor("#2E3339"),
        keyBorder = Color.parseColor("#23262B"),
        accent = Color.parseColor("#66BB6A"),
        accentSoft = Color.parseColor("#162B19"),
        onAccent = Color.parseColor("#08150A"),
        keyText = Color.parseColor("#F5F7F9"),
        keyHintText = Color.parseColor("#8A9199"),
        spacebarText = Color.parseColor("#9DA5AE"),
        chipBackground = Color.parseColor("#16181B"),
        chipText = Color.parseColor("#E6EAF0"),
        chipPrimaryText = Color.parseColor("#81C784"),
        shadow = Color.parseColor("#000000"),
        popupBackground = Color.parseColor("#25282D"),
        popupBorder = Color.parseColor("#3E434B"),
        popupText = Color.WHITE
    )

    /** Material Blue theme (clean FlorisBoard layout with blue accent). */
    val SIHALA_BLUE = ThemePalette(
        id = "blue",
        name = "Material Blue",
        isDark = true,
        background = Color.parseColor("#171A21"),
        smartbarBackground = Color.parseColor("#171A21"),
        smartbarDivider = Color.parseColor("#2A303C"),
        keyBackground = Color.parseColor("#272D38"),
        keySpecialBackground = Color.parseColor("#1F242E"),
        keyPressedBackground = Color.parseColor("#384357"),
        keyBorder = Color.parseColor("#313948"),
        accent = Color.parseColor("#60A5FA"),
        accentSoft = Color.parseColor("#1E3250"),
        onAccent = Color.parseColor("#0A192F"),
        keyText = Color.parseColor("#F1F5F9"),
        keyHintText = Color.parseColor("#94A3B8"),
        spacebarText = Color.parseColor("#A3B1C6"),
        chipBackground = Color.parseColor("#242B37"),
        chipText = Color.parseColor("#E2E8F0"),
        chipPrimaryText = Color.parseColor("#93C5FD"),
        shadow = Color.parseColor("#0D1016"),
        popupBackground = Color.parseColor("#323A49"),
        popupBorder = Color.parseColor("#4B576D"),
        popupText = Color.WHITE
    )

    /** Emerald Lanka theme (deep green + warm gold accent). */
    val EMERALD_LANKA = ThemePalette(
        id = "emerald",
        name = "Emerald Lanka",
        isDark = true,
        background = Color.parseColor("#0E1D19"),
        smartbarBackground = Color.parseColor("#0E1D19"),
        smartbarDivider = Color.parseColor("#203932"),
        keyBackground = Color.parseColor("#1A312B"),
        keySpecialBackground = Color.parseColor("#132520"),
        keyPressedBackground = Color.parseColor("#264940"),
        keyBorder = Color.parseColor("#24423A"),
        accent = Color.parseColor("#FBBF24"),
        accentSoft = Color.parseColor("#332B13"),
        onAccent = Color.parseColor("#1F1804"),
        keyText = Color.parseColor("#ECFDF5"),
        keyHintText = Color.parseColor("#A7F3D0"),
        spacebarText = Color.parseColor("#9DD6C3"),
        chipBackground = Color.parseColor("#182E28"),
        chipText = Color.parseColor("#E6F9F2"),
        chipPrimaryText = Color.parseColor("#FCD34D"),
        shadow = Color.parseColor("#07110E"),
        popupBackground = Color.parseColor("#234038"),
        popupBorder = Color.parseColor("#3A6357"),
        popupText = Color.WHITE
    )

    val ALL = listOf(FLORIS_DARK, FLORIS_LIGHT, FLORIS_AMOLED, SIHALA_BLUE, EMERALD_LANKA)

    fun byId(id: String?): ThemePalette = ALL.firstOrNull { it.id == id } ?: FLORIS_DARK

    fun next(currentId: String?): ThemePalette {
        val idx = ALL.indexOfFirst { it.id == currentId }
        return ALL[(idx + 1) % ALL.size]
    }
}
