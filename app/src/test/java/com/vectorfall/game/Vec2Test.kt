package com.vectorfall.game

import com.vectorfall.game.math.Vec2
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI

class Vec2Test {

    @Test
    fun addSubAndScale_workCorrectly() {
        val v = Vec2(3f, 4f)
        assertEquals(5f, v.len(), 1e-4f)
        v.add(1f, -2f)
        assertEquals(4f, v.x, 1e-4f)
        assertEquals(2f, v.y, 1e-4f)
        v.scale(2f)
        assertEquals(8f, v.x, 1e-4f)
        assertEquals(4f, v.y, 1e-4f)
        v.sub(Vec2(3f, 4f))
        assertEquals(5f, v.x, 1e-4f)
        assertEquals(0f, v.y, 1e-4f)
    }

    @Test
    fun normalizeAndClampLength_handleNormalAndZeroVectors() {
        val v = Vec2(6f, 8f).normalize()
        assertEquals(0.6f, v.x, 1e-4f)
        assertEquals(0.8f, v.y, 1e-4f)

        val zero = Vec2(0f, 0f).normalize()
        assertEquals(0f, zero.x, 1e-4f)
        assertEquals(0f, zero.y, 1e-4f)

        val long = Vec2(30f, 40f).clampLength(10f)
        assertEquals(10f, long.len(), 1e-3f)
    }

    @Test
    fun fromAngleAndAngleDiff_areConsistent() {
        val v = Vec2.fromAngle((PI / 2.0).toFloat(), 10f)
        assertEquals(0f, v.x, 1e-3f)
        assertEquals(10f, v.y, 1e-3f)
        assertEquals((PI / 2.0).toFloat(), Vec2.angleDiff(0f, (PI / 2.0).toFloat()), 1e-4f)
    }
}
