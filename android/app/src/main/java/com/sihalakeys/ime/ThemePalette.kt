package com.sihalakeys.ime

import android.graphics.Color

data class ThemePalette(
    val id: String,
    val name: String,
    val background: Int,
    val topBarBackground: Int,
    val keyBackground: Int,
    val keySpecialBackground: Int,
    val keyPressedBackground: Int,
    val accent: Int,
    val keyText: Int,
    val keyHintText: Int,
    val chipBackground: Int,
    val chipText: Int,
    val shadow: Int,
    val popupBackground: Int,
    val popupText: Int
)

object Themes {
    val SIHALA_BLUE = ThemePalette(
        id = "blue",
        name = "Sihala Blue",
        background = Color.parseColor("#0D1B2A"),
        topBarBackground = Color.parseColor("#13263B"),
        keyBackground = Color.parseColor("#1E344D"),
        keySpecialBackground = Color.parseColor("#16283D"),
        keyPressedBackground = Color.parseColor("#2B6CB0"),
        accent = Color.parseColor("#38BDF8"),
        keyText = Color.parseColor("#F1F5F9"),
        keyHintText = Color.parseColor("#7DD3FC"),
        chipBackground = Color.parseColor("#1E3A5F"),
        chipText = Color.parseColor("#E0F2FE"),
        shadow = Color.parseColor("#08111B"),
        popupBackground = Color.parseColor("#0284C7"),
        popupText = Color.WHITE
    )

    val MIDNIGHT_DARK = ThemePalette(
        id = "dark",
        name = "Midnight Dark",
        background = Color.parseColor("#111318"),
        topBarBackground = Color.parseColor("#181B22"),
        keyBackground = Color.parseColor("#252932"),
        keySpecialBackground = Color.parseColor("#1D2028"),
        keyPressedBackground = Color.parseColor("#3A4150"),
        accent = Color.parseColor("#22D3EE"),
        keyText = Color.parseColor("#F8FAFC"),
        keyHintText = Color.parseColor("#94A3B8"),
        chipBackground = Color.parseColor("#272C37"),
        chipText = Color.parseColor("#E2E8F0"),
        shadow = Color.parseColor("#090A0D"),
        popupBackground = Color.parseColor("#0891B2"),
        popupText = Color.WHITE
    )

    val PURE_LIGHT = ThemePalette(
        id = "light",
        name = "Pure Light",
        background = Color.parseColor("#E5E9F0"),
        topBarBackground = Color.parseColor("#F1F5F9"),
        keyBackground = Color.parseColor("#FFFFFF"),
        keySpecialBackground = Color.parseColor("#D5DCE6"),
        keyPressedBackground = Color.parseColor("#BFDBFE"),
        accent = Color.parseColor("#1D4ED8"),
        keyText = Color.parseColor("#0F172A"),
        keyHintText = Color.parseColor("#475569"),
        chipBackground = Color.parseColor("#FFFFFF"),
        chipText = Color.parseColor("#1E293B"),
        shadow = Color.parseColor("#B6C0CE"),
        popupBackground = Color.parseColor("#1D4ED8"),
        popupText = Color.WHITE
    )

    val EMERALD_LANKA = ThemePalette(
        id = "emerald",
        name = "Emerald Lanka",
        background = Color.parseColor("#0B241E"),
        topBarBackground = Color.parseColor("#103129"),
        keyBackground = Color.parseColor("#174237"),
        keySpecialBackground = Color.parseColor("#11332B"),
        keyPressedBackground = Color.parseColor("#0F766E"),
        accent = Color.parseColor("#FBBF24"),
        keyText = Color.parseColor("#ECFDF5"),
        keyHintText = Color.parseColor("#FCD34D"),
        chipBackground = Color.parseColor("#194A3E"),
        chipText = Color.parseColor("#FEF3C7"),
        shadow = Color.parseColor("#061713"),
        popupBackground = Color.parseColor("#047857"),
        popupText = Color.WHITE
    )

    val ALL = listOf(SIHALA_BLUE, MIDNIGHT_DARK, PURE_LIGHT, EMERALD_LANKA)

    fun byId(id: String?): ThemePalette = ALL.firstOrNull { it.id == id } ?: SIHALA_BLUE

    fun next(currentId: String?): ThemePalette {
        val idx = ALL.indexOfFirst { it.id == currentId }
        return ALL[(idx + 1) % ALL.size]
    }
}
