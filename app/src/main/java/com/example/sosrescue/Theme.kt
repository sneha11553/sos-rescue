package com.example.sosrescue

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

// ── Theme Mode ────────────────────────────────────────────
enum class AppThemeMode { LIGHT }

object ThemeManager {
    var mode by mutableStateOf(AppThemeMode.LIGHT)

    fun load(context: Context) {
        mode = AppThemeMode.LIGHT
        context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
            .edit().remove("theme_mode").apply()
    }
}

// ── Dark Theme (Midnight Blue) ────────────────────────────
object DarkTheme {
    val Bg          = Color(0xFF060B18)
    val Navy        = Color(0xFF0A1628)
    val Card        = Color(0xFF0D1E35)
    val CardHigh    = Color(0xFF112240)
    val TextPrimary = Color(0xFFEDF2FF)
    val TextSec     = Color(0xFF7B8EB8)
    val TextMuted   = Color(0xFF3D5070)
    val Border      = Color(0xFF1A3055)
}

// ── Light Theme ───────────────────────────────────────────
object LightTheme {
    val Bg          = Color(0xFFF4F6FB)
    val Navy        = Color(0xFFFFFFFF)
    val Card        = Color(0xFFFFFFFF)
    val CardHigh    = Color(0xFFF0F4FF)
    val TextPrimary = Color(0xFF0D1E35)
    val TextSec     = Color(0xFF4A5D7A)
    val TextMuted   = Color(0xFFAABBCC)
    val Border      = Color(0xFFDDE3EE)
}

// ── Dynamic Colors (switch based on mode) ─────────────────
val MidnightBg       get() = if (ThemeManager.mode == AppThemeMode.LIGHT) LightTheme.Bg       else DarkTheme.Bg
val MidnightNavy     get() = if (ThemeManager.mode == AppThemeMode.LIGHT) LightTheme.Navy     else DarkTheme.Navy
val MidnightCard     get() = if (ThemeManager.mode == AppThemeMode.LIGHT) LightTheme.Card     else DarkTheme.Card
val MidnightCardHigh get() = if (ThemeManager.mode == AppThemeMode.LIGHT) LightTheme.CardHigh else DarkTheme.CardHigh
val TextPrimary      get() = if (ThemeManager.mode == AppThemeMode.LIGHT) LightTheme.TextPrimary else DarkTheme.TextPrimary
val TextSecondary    get() = if (ThemeManager.mode == AppThemeMode.LIGHT) LightTheme.TextSec  else DarkTheme.TextSec
val TextMuted        get() = if (ThemeManager.mode == AppThemeMode.LIGHT) LightTheme.TextMuted else DarkTheme.TextMuted
val BorderColor      get() = if (ThemeManager.mode == AppThemeMode.LIGHT) LightTheme.Border   else DarkTheme.Border

// ── Accent colors (same across themes) ───────────────────
val ElectricBlue  = Color(0xFF2979FF)
val ElectricBlueDim = Color(0xFF1A4FBF)
val ElectricGlow  = Color(0xFF82B1FF)
val AlertRed      = Color(0xFFFF1744)
val AlertRedDim   = Color(0xFFB71C1C)
val SuccessGreen  = Color(0xFF00E5AA)
val WarnAmber     = Color(0xFFFFAB00)

// ── Legacy aliases ────────────────────────────────────────
val SOSRed      get() = AlertRed
val SOSRedLight = Color(0xFFFF4569)
val DarkBg      get() = MidnightBg
val CardBg      get() = MidnightCard
val MutedText   get() = TextSecondary
