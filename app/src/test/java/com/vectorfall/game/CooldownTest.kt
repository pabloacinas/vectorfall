package com.vectorfall.game

import com.vectorfall.game.waves.Cooldown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CooldownTest {

    @Test
    fun triggerUpdateAndReset_followDeterministicTiming() {
        val cd = Cooldown(2.0f)
        assertTrue(cd.isReady)
        assertEquals(1f, cd.progress, 1e-4f)

        assertTrue(cd.trigger())
        assertFalse(cd.isReady)
        assertFalse(cd.trigger())
        assertEquals(0f, cd.progress, 1e-4f)

        cd.update(1.0f)
        assertEquals(0.5f, cd.progress, 1e-4f)
        assertFalse(cd.isReady)

        cd.update(1.0f)
        assertTrue(cd.isReady)
        assertEquals(1f, cd.progress, 1e-4f)

        cd.trigger()
        cd.reset()
        assertTrue(cd.isReady)
    }
}
