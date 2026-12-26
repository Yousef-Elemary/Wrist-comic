package com.yousef.wristcomic

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily

class Theme(val name: String, val font: FontFamily, val c: List<Color>)

val THEMES = listOf(
    Theme("Noir Ink", FontFamily.Default, listOf(Color(0xFF111111), Color(0xFF000000), Color(0xFF000000), Color(0xFF141A2A), Color(0xFFE8E2D0), Color(0xFFFFF8E6), Color(0xFFF5C518), Color(0xFFC8102E), Color(0xFF3D7BFF), Color(0xFF52D6A2), Color(0xFFFF7EB6), Color(0xFF8E6BFF), Color(0xFFCFE0F5))),
    Theme("Classic", FontFamily.Default, listOf(Color(0xFF111111), Color(0xFF111111), Color(0xFF111111), Color(0xFFFFF4D6), Color(0xFFFFF6D8), Color(0xFFFFFFFF), Color(0xFFFFD60A), Color(0xFFE63946), Color(0xFF2EA3F2), Color(0xFF52D6A2), Color(0xFFFF7EB6), Color(0xFF8E6BFF), Color(0xFFCFE8FF))),
    Theme("Golden Age", FontFamily.Serif, listOf(Color(0xFF2B1B0E), Color(0xFF3A2614), Color(0xFF5A3A22), Color(0xFFE9D9AE), Color(0xFFF7ECC9), Color(0xFFFFF8DC), Color(0xFFFFD23F), Color(0xFFC0261C), Color(0xFF2B5C9E), Color(0xFF7FAE8C), Color(0xFFD9848B), Color(0xFF7D5BA6), Color(0xFFCFE0D8))),
    Theme("Manga", FontFamily.SansSerif, listOf(Color(0xFF000000), Color(0xFF000000), Color(0xFF000000), Color(0xFFFFFFFF), Color(0xFFF4F4F4), Color(0xFFFFFFFF), Color(0xFFDDDDDD), Color(0xFF222222), Color(0xFF555555), Color(0xFFBBBBBB), Color(0xFF999999), Color(0xFF444444), Color(0xFFEEEEEE))),
    Theme("Neon Glass", FontFamily.Monospace, listOf(Color(0xFFFFFFFF), Color(0xFF23F0FF), Color(0x80FF2BD6), Color(0xFF07040F), Color(0xFF140E30), Color(0xB31A1238), Color(0xFF7A1F6E), Color(0xFFE0249F), Color(0xFF1E7FC0), Color(0xFF0F8F7A), Color(0xFFB0267F), Color(0xFF6A35D9), Color(0xFF1D2A55))),
    Theme("Pop Art", FontFamily.Default, listOf(Color(0xFF111111), Color(0xFF000000), Color(0xFF000000), Color(0xFFFFDF00), Color(0xFFFFF3A0), Color(0xFFFFFFFF), Color(0xFFFFDF00), Color(0xFFE6002E), Color(0xFF0090E7), Color(0xFF00C98D), Color(0xFFFF2E93), Color(0xFF7B2FF7), Color(0xFF7EE8FA))),
    Theme("Sunday Strip", FontFamily.Cursive, listOf(Color(0xFF3B2F2F), Color(0xFF3B2F2F), Color(0xFF8C7B6B), Color(0xFFFDF6E8), Color(0xFFFFFBF2), Color(0xFFFFFFFF), Color(0xFFFFE27A), Color(0xFFE07A5F), Color(0xFF5AA9D6), Color(0xFF8FCB9B), Color(0xFFF2A0B5), Color(0xFFA993D1), Color(0xFFD6ECF7))),
)

object C {
    var theme by mutableStateOf(THEMES[0])
    val Ink get() = theme.c[0]
    val Line get() = theme.c[1]
    val Shadow get() = theme.c[2]
    val Paper get() = theme.c[3]
    val Surface get() = theme.c[4]
    val Card get() = theme.c[5]
    val Yellow get() = theme.c[6]
    val Red get() = theme.c[7]
    val Blue get() = theme.c[8]
    val Mint get() = theme.c[9]
    val Pink get() = theme.c[10]
    val Purple get() = theme.c[11]
    val Sky get() = theme.c[12]
    val font get() = theme.font

    /** Restyles a panel colour for the current theme. */
    fun tint(bg: Color): Color = when (theme.name) {
        "Noir Ink" -> lerp(bg, Color(0xFFE8E2D0), 0.5f)
        "Golden Age" -> lerp(bg, Color(0xFFF7ECC9), 0.55f)
        "Manga" -> bg.luminance().let { l -> lerp(Color(l, l, l), Color.White, 0.6f) }
        "Neon Glass" -> lerp(Color(0xFF140E30), bg.copy(alpha = 1f), 0.15f).copy(alpha = 0.72f)
        "Sunday Strip" -> lerp(bg, Color.White, 0.35f)
        else -> bg
    }

    fun load(c: Context) {
        val n = c.getSharedPreferences("ui", 0).getString("theme", null)
        theme = THEMES.firstOrNull { it.name == n } ?: THEMES[0]
    }

    fun pick(c: Context, t: Theme) {
        theme = t
        c.getSharedPreferences("ui", 0).edit().putString("theme", t.name).apply()
    }
}
