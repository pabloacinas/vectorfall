package com.vectorfall.game

import com.vectorfall.game.waves.ComboSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComboSystemTest {

    @Test
    fun registerKill_scalesMultiplierAndScore() {
        val combo = ComboSystem(baseDecaySeconds = 3.0f, maxMultiplier = 16)
        assertEquals(100, combo.registerKill(100)) // streak 1 -> 1x
        repeat(3) { combo.registerKill(100) }      // streak 4 -> 2x
        assertEquals(2, combo.multiplier)
        assertEquals(200, combo.registerKill(100)) // streak 5 -> 2x
        assertEquals(5, combo.bestStreak)
    }

    @Test
    fun update_decaysAndResetsComboWhenTimerExpires() {
        val combo = ComboSystem(baseDecaySeconds = 2.0f)
        combo.registerKill(100)
        assertEquals(1, combo.streak)
        combo.update(1.5f)
        assertTrue(combo.timer > 0f)
        combo.update(0.6f)
        assertEquals(0, combo.streak)
        assertEquals(1, combo.multiplier)
    }

    @Test
    fun onPlayerDamaged_halvesCurrentStreak() {
        val combo = ComboSystem()
        repeat(10) { combo.registerKill(100) }
        assertEquals(10, combo.streak)
        combo.onPlayerDamaged()
        assertEquals(5, combo.streak)
    }
}
