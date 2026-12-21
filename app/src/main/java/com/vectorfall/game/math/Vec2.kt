package com.vectorfall.game.math

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mutable 2D vector designed for zero-allocation game loop physics.
 */
data class Vec2(var x: Float = 0f, var y: Float = 0f) {

    fun set(nx: Float, ny: Float): Vec2 {
        x = nx
        y = ny
        return this
    }

    fun set(other: Vec2): Vec2 {
        x = other.x
        y = other.y
        return this
    }

    fun add(dx: Float, dy: Float): Vec2 {
        x += dx
        y += dy
        return this
    }

    fun add(other: Vec2): Vec2 = add(other.x, other.y)

    fun addScaled(other: Vec2, scale: Float): Vec2 {
        x += other.x * scale
        y += other.y * scale
        return this
    }

    fun sub(dx: Float, dy: Float): Vec2 {
        x -= dx
        y -= dy
        return this
    }

    fun sub(other: Vec2): Vec2 = sub(other.x, other.y)

    fun scale(s: Float): Vec2 {
        x *= s
        y *= s
        return this
    }

    fun lenSq(): Float = x * x + y * y

    fun len(): Float = sqrt(lenSq())

    fun normalize(): Vec2 {
        val l = len()
        if (l > 1e-6f) {
            x /= l
            y /= l
        } else {
            x = 0f
            y = 0f
        }
        return this
    }

    fun dot(other: Vec2): Float = x * other.x + y * other.y

    fun angle(): Float = atan2(y, x)

    fun distSq(other: Vec2): Float {
        val dx = x - other.x
        val dy = y - other.y
        return dx * dx + dy * dy
    }

    fun dist(other: Vec2): Float = hypot(x - other.x, y - other.y)

    fun clampLength(maxLen: Float): Vec2 {
        val lSq = lenSq()
        if (lSq > maxLen * maxLen && lSq > 1e-8f) {
            val scale = maxLen / sqrt(lSq)
            x *= scale
            y *= scale
        }
        return this
    }

    fun lerp(target: Vec2, t: Float): Vec2 {
        x += (target.x - x) * t
        y += (target.y - y) * t
        return this
    }

    companion object {
        fun fromAngle(angleRad: Float, magnitude: Float = 1f): Vec2 {
            return Vec2(cos(angleRad) * magnitude, sin(angleRad) * magnitude)
        }

        fun distSq(ax: Float, ay: Float, bx: Float, by: Float): Float {
            val dx = ax - bx
            val dy = ay - by
            return dx * dx + dy * dy
        }

        fun angleDiff(a: Float, b: Float): Float {
            var diff = (b - a) % (2f * Math.PI.toFloat())
            if (diff > Math.PI.toFloat()) diff -= 2f * Math.PI.toFloat()
            if (diff < -Math.PI.toFloat()) diff += 2f * Math.PI.toFloat()
            return diff
        }
    }
}
