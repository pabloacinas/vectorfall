package com.vectorfall.game.waves

/**
 * Deterministic cooldown tracker for dash, weapons, boss patterns, and power-ups.
 */
class Cooldown(var duration: Float) {
    var remaining: Float = 0f
        private set

    val isReady: Boolean
        get() = remaining <= 0f

    /** Progress in [0f, 1f] where 1f means completely ready. */
    val progress: Float
        get() = if (duration <= 0f) 1f else (1f - (remaining / duration)).coerceIn(0f, 1f)

    fun trigger(): Boolean {
        if (!isReady) return false
        remaining = duration
        return true
    }

    fun forceStart(customDuration: Float = duration) {
        remaining = customDuration.coerceAtLeast(0f)
    }

    fun update(dt: Float) {
        if (remaining > 0f) {
            remaining = (remaining - dt).coerceAtLeast(0f)
        }
    }

    fun reset() {
        remaining = 0f
    }
}
