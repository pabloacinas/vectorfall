package com.vectorfall.game.persistence

import android.content.Context
import android.content.SharedPreferences
import com.vectorfall.game.engine.GameConfig

data class GameSettings(
    var musicVolume: Float = 0.55f,
    var sfxVolume: Float = 0.80f,
    var musicMuted: Boolean = false,
    var sfxMuted: Boolean = false,
    var vibrationEnabled: Boolean = true,
    var screenShakeEnabled: Boolean = true,
    var gamepadDeadzone: Float = GameConfig.DEFAULT_DEADZONE
)

data class CareerStats(
    var highScore: Long = 0L,
    var bestWave: Int = 0,
    var bestCombo: Int = 0,
    var totalKills: Long = 0L,
    var totalGames: Int = 0,
    var totalPlaySeconds: Long = 0L
)

class PersistenceManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("vectorfall_local_v1", Context.MODE_PRIVATE)

    fun loadSettings(): GameSettings = GameSettings(
        musicVolume = prefs.getFloat("music_vol", 0.55f).coerceIn(0f, 1f),
        sfxVolume = prefs.getFloat("sfx_vol", 0.80f).coerceIn(0f, 1f),
        musicMuted = prefs.getBoolean("music_muted", false),
        sfxMuted = prefs.getBoolean("sfx_muted", false),
        vibrationEnabled = prefs.getBoolean("vibration", true),
        screenShakeEnabled = prefs.getBoolean("screen_shake", true),
        gamepadDeadzone = prefs.getFloat("deadzone", GameConfig.DEFAULT_DEADZONE).coerceIn(0.05f, 0.35f)
    )

    fun saveSettings(s: GameSettings) {
        prefs.edit()
            .putFloat("music_vol", s.musicVolume)
            .putFloat("sfx_vol", s.sfxVolume)
            .putBoolean("music_muted", s.musicMuted)
            .putBoolean("sfx_muted", s.sfxMuted)
            .putBoolean("vibration", s.vibrationEnabled)
            .putBoolean("screen_shake", s.screenShakeEnabled)
            .putFloat("deadzone", s.gamepadDeadzone)
            .apply()
    }

    fun loadStats(): CareerStats = CareerStats(
        highScore = prefs.getLong("high_score", 0L),
        bestWave = prefs.getInt("best_wave", 0),
        bestCombo = prefs.getInt("best_combo", 0),
        totalKills = prefs.getLong("total_kills", 0L),
        totalGames = prefs.getInt("total_games", 0),
        totalPlaySeconds = prefs.getLong("total_play_sec", 0L)
    )

    fun recordRun(score: Long, wave: Int, bestCombo: Int, kills: Int, durationSec: Int): CareerStats {
        val current = loadStats()
        if (score > current.highScore) current.highScore = score
        if (wave > current.bestWave) current.bestWave = wave
        if (bestCombo > current.bestCombo) current.bestCombo = bestCombo
        current.totalKills += kills.toLong()
        current.totalGames += 1
        current.totalPlaySeconds += durationSec.toLong()

        prefs.edit()
            .putLong("high_score", current.highScore)
            .putInt("best_wave", current.bestWave)
            .putInt("best_combo", current.bestCombo)
            .putLong("total_kills", current.totalKills)
            .putInt("total_games", current.totalGames)
            .putLong("total_play_sec", current.totalPlaySeconds)
            .apply()
        return current
    }
}
