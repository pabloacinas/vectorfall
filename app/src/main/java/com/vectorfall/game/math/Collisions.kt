package com.vectorfall.game.math

import kotlin.math.abs

/**
 * Pure geometric collision helpers (zero allocations).
 */
object Collisions {

    fun circleIntersectsCircle(
        ax: Float, ay: Float, ar: Float,
        bx: Float, by: Float, br: Float
    ): Boolean {
        val dx = ax - bx
        val dy = ay - by
        val r = ar + br
        return dx * dx + dy * dy <= r * r
    }

    fun circleIntersectsSegment(
        cx: Float, cy: Float, cr: Float,
        x1: Float, y1: Float,
        x2: Float, y2: Float
    ): Boolean {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq < 1e-6f) {
            return Vec2.distSq(cx, cy, x1, y1) <= cr * cr
        }
        var t = ((cx - x1) * dx + (cy - y1) * dy) / lenSq
        if (t < 0f) t = 0f else if (t > 1f) t = 1f
        val closestX = x1 + t * dx
        val closestY = y1 + t * dy
        return Vec2.distSq(cx, cy, closestX, closestY) <= cr * cr
    }

    fun pointInRect(
        px: Float, py: Float,
        left: Float, top: Float, right: Float, bottom: Float
    ): Boolean {
        return px >= left && px <= right && py >= top && py <= bottom
    }

    fun isAngleWithinArc(testAngle: Float, centerAngle: Float, halfArcRad: Float): Boolean {
        return abs(Vec2.angleDiff(centerAngle, testAngle)) <= halfArcRad
    }

    fun clampToArena(pos: Vec2, radius: Float, width: Float, height: Float): Boolean {
        var hitWall = false
        if (pos.x < radius) {
            pos.x = radius
            hitWall = true
        } else if (pos.x > width - radius) {
            pos.x = width - radius
            hitWall = true
        }
        if (pos.y < radius) {
            pos.y = radius
            hitWall = true
        } else if (pos.y > height - radius) {
            pos.y = height - radius
            hitWall = true
        }
        return hitWall
    }
}
