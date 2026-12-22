package com.vectorfall.game.waves

/**
 * Arcade kill-streak combo and score multiplier system.
 */
class ComboSystem(
    var baseDecaySeconds: Float = 3.6f,
    val maxMultiplier: Int = 16
) {
    var streak: Int = 0
        private set
    var bestStreak: Int = 0
        private set
    var multiplier: Int = 1
        private set
    var timer: Float = 0f
        private set
    var bonusDecaySeconds: Float = 0f

    val maxTimer: Float
        get() = baseDecaySeconds + bonusDecaySeconds

    val timerProgress: Float
        get() = if (streak <= 0 || maxTimer <= 0f) 0f else (timer / maxTimer).coerceIn(0f, 1f)

    fun registerKill(basePoints: Int): Int {
        streak++
        if (streak > bestStreak) bestStreak = streak
        multiplier = (1 + (streak / 4)).coerceAtMost(maxMultiplier)
        timer = maxTimer
        return basePoints * multiplier
    }

    fun update(dt: Float) {
        if (streak > 0) {
            timer -= dt
            if (timer <= 0f) {
                streak = 0
                multiplier = 1
                timer = 0f
            }
        }
    }

    fun onPlayerDamaged() {
        streak = (streak / 2)
        multiplier = (1 + (streak / 4)).coerceAtMost(maxMultiplier)
        if (streak == 0) timer = 0f
    }

    fun reset() {
        bonusDecaySeconds = 0f
        streak = 0
        bestStreak = 0
        multiplier = 1
        timer = 0f
    }
}
