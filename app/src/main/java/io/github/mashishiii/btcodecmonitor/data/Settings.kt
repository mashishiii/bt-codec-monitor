package io.github.mashishiii.btcodecmonitor.data

import android.content.Context

data class Settings(
    /** 画面を出している間の読み取り間隔。 */
    val pollMs: Long = 1000,
    /** Shizuku が使えても標準モードで読む。 */
    val forceStandard: Boolean = false,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load() = Settings(
        pollMs = prefs.getLong("pollMs", 1000).coerceIn(500, 5000),
        forceStandard = prefs.getBoolean("forceStandard", false),
    )

    fun save(s: Settings) {
        prefs.edit().putLong("pollMs", s.pollMs).putBoolean("forceStandard", s.forceStandard).apply()
    }
}
