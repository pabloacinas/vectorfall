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

    /**
     * Pushes a circle smoothly out of an axis-aligned solid rectangle (wall/pillar/closed door).
     * Returns true if a collision occurred.
     */
    fun resolveCircleRect(
        pos: Vec2,
        radius: Float,
        rx: Float,
        ry: Float,
        rw: Float,
        rh: Float
    ): Boolean {
        val closestX = pos.x.coerceIn(rx, rx + rw)
        val closestY = pos.y.coerceIn(ry, ry + rh)
        val dx = pos.x - closestX
        val dy = pos.y - closestY
        val distSq = dx * dx + dy * dy
        if (distSq >= radius * radius) return false

        if (distSq > 1e-6f) {
            val dist = kotlin.math.sqrt(distSq)
            val push = radius - dist
            pos.x += (dx / dist) * push
            pos.y += (dy / dist) * push
        } else {
            // Center is inside rect: push out along nearest edge
            val leftPen = pos.x - rx
            val rightPen = (rx + rw) - pos.x
            val topPen = pos.y - ry
            val bottomPen = (ry + rh) - pos.y
            val minPen = minOf(leftPen, rightPen, topPen, bottomPen)
            when (minPen) {
                leftPen -> pos.x = rx - radius
                rightPen -> pos.x = rx + rw + radius
                topPen -> pos.y = ry - radius
                else -> pos.y = ry + rh + radius
            }
        }
        return true
    }

    /**
     * Slab intersection test for a bullet segment against an axis-aligned solid rectangle.
     * Returns 0 = no hit, 1 = hit vertical face (reflect X), 2 = hit horizontal face (reflect Y).
     */
    fun segmentIntersectsRectAxis(
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        rx: Float, ry: Float,
        rw: Float, rh: Float,
        pad: Float = 0f
    ): Int {
        val minX = rx - pad
        val maxX = rx + rw + pad
        val minY = ry - pad
        val maxY = ry + rh + pad

        val dx = x2 - x1
        val dy = y2 - y1

        var tMin = 0f
        var tMax = 1f
        var hitAxis = 1

        if (abs(dx) < 1e-6f) {
            if (x1 < minX || x1 > maxX) return 0
        } else {
            val invD = 1f / dx
            var t1 = (minX - x1) * invD
            var t2 = (maxX - x1) * invD
            if (t1 > t2) {
                val tmp = t1; t1 = t2; t2 = tmp
            }
            if (t1 > tMin) {
                tMin = t1
                hitAxis = 1
            }
            if (t2 < tMax) tMax = t2
            if (tMin > tMax) return 0
        }

        if (abs(dy) < 1e-6f) {
            if (y1 < minY || y1 > maxY) return 0
        } else {
            val invD = 1f / dy
            var t1 = (minY - y1) * invD
            var t2 = (maxY - y1) * invD
            if (t1 > t2) {
                val tmp = t1; t1 = t2; t2 = tmp
            }
            if (t1 > tMin) {
                tMin = t1
                hitAxis = 2
            }
            if (t2 < tMax) tMax = t2
            if (tMin > tMax) return 0
        }

        return hitAxis
    }
}

