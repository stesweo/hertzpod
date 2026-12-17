package com.music.bitchord.ipod

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

enum class BodyColor(
    val label: String,
    val top: Color,
    val bottom: Color,
    val wheel: Color,
    val wheelText: Color,
) {
    Silver("Silver", Color(0xFFE9EAEC), Color(0xFFB9BCC1), Color(0xFFFAFAFA), Color(0xFF9A9DA2)),
    Black("Black", Color(0xFF3A3B3E), Color(0xFF17181A), Color(0xFF0E0E0F), Color(0xFFB5B5B5)),
    Oled("OLED Black", Color.Black, Color.Black, Color(0xFF111111), Color(0xFF8A8A8A)),
    Red("Red", Color(0xFFD63A3F), Color(0xFF8E1217), Color(0xFFFAFAFA), Color(0xFF9A9DA2)),
    Blue("Blue", Color(0xFF4D8FD1), Color(0xFF1E4C80), Color(0xFFFAFAFA), Color(0xFF9A9DA2)),
}

/** Settings of the iPod interface only; Hertz's own settings stay where they were. */
object IPodSettings {
    private var prefs: SharedPreferences? = null

    var enabled by mutableStateOf(true)
        private set
    var body by mutableStateOf(BodyColor.Silver)
        private set
    var darkScreen by mutableStateOf(false)
        private set
    var clicks by mutableStateOf(true)
        private set
    var haptics by mutableStateOf(true)
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("hertzpod_ipod", Context.MODE_PRIVATE)
        prefs = p
        enabled = p.getBoolean("enabled", true)
        body = BodyColor.entries.firstOrNull { it.name == p.getString("body", null) } ?: BodyColor.Silver
        darkScreen = p.getBoolean("dark", false)
        clicks = p.getBoolean("clicks", true)
        haptics = p.getBoolean("haptics", true)
    }

    fun updateEnabled(value: Boolean) {
        enabled = value
        prefs?.edit()?.putBoolean("enabled", value)?.apply()
    }

    fun nextBody() {
        body = BodyColor.entries[(body.ordinal + 1) % BodyColor.entries.size]
        prefs?.edit()?.putString("body", body.name)?.apply()
    }

    fun toggleDark() {
        darkScreen = !darkScreen
        prefs?.edit()?.putBoolean("dark", darkScreen)?.apply()
    }

    fun toggleClicks() {
        clicks = !clicks
        prefs?.edit()?.putBoolean("clicks", clicks)?.apply()
    }

    fun toggleHaptics() {
        haptics = !haptics
        prefs?.edit()?.putBoolean("haptics", haptics)?.apply()
    }
}
