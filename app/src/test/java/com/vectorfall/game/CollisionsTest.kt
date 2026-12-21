package com.vectorfall.game

import com.vectorfall.game.math.Collisions
import com.vectorfall.game.math.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollisionsTest {

    @Test
    fun circleIntersectsCircle_detectsOverlapAndSeparation() {
        assertTrue(Collisions.circleIntersectsCircle(0f, 0f, 10f, 15f, 0f, 6f))
        assertFalse(Collisions.circleIntersectsCircle(0f, 0f, 10f, 25f, 0f, 6f))
    }

    @Test
    fun circleIntersectsSegment_detectsFastBulletTunneling() {
        assertTrue(Collisions.circleIntersectsSegment(50f, 5f, 10f, 0f, 0f, 100f, 0f))
        assertFalse(Collisions.circleIntersectsSegment(50f, 25f, 10f, 0f, 0f, 100f, 0f))
    }

    @Test
    fun clampToArena_keepsEntityInsideBounds() {
        val pos = Vec2(-20f, 1300f)
        val hit = Collisions.clampToArena(pos, 22f, 2200f, 1240f)
        assertTrue(hit)
        assertEquals(22f, pos.x, 1e-4f)
        assertEquals(1218f, pos.y, 1e-4f)
    }

    @Test
    fun isAngleWithinArc_checksOrbiterFrontShield() {
        assertTrue(Collisions.isAngleWithinArc(0.2f, 0f, 0.9f))
        assertFalse(Collisions.isAngleWithinArc(2.5f, 0f, 0.9f))
    }
}
