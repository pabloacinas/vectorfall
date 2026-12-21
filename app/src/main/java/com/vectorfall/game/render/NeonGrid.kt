package com.vectorfall.game.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.vectorfall.game.engine.GameConfig
import kotlin.math.sqrt

/**
 * Spring-mass deformable vector grid inspired by Geometry Wars.
 * Explosions, dashes, bombs, and boss spawns deform the grid in real time.
 * Zero allocations during update/draw.
 */
class NeonGrid(
    private val cols: Int = GameConfig.GRID_COLS,
    private val rows: Int = GameConfig.GRID_ROWS,
    private val arenaW: Float = GameConfig.ARENA_WIDTH,
    private val arenaH: Float = GameConfig.ARENA_HEIGHT
) {
    private val count = cols * rows
    private val restX = FloatArray(count)
    private val restY = FloatArray(count)
    private val posX = FloatArray(count)
    private val posY = FloatArray(count)
    private val velX = FloatArray(count)
    private val velY = FloatArray(count)

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
        color = Color.argb(72, 26, 84, 165)
    }

    private val stressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
        color = Color.argb(175, 0, 235, 255)
    }

    init {
        reset()
    }

    fun reset() {
        val stepX = arenaW / (cols - 1)
        val stepY = arenaH / (rows - 1)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val i = r * cols + c
                val x = c * stepX
                val y = r * stepY
                restX[i] = x
                restY[i] = y
                posX[i] = x
                posY[i] = y
                velX[i] = 0f
                velY[i] = 0f
            }
        }
    }

    fun applyExplosiveForce(cx: Float, cy: Float, radius: Float, strength: Float) {
        val rSq = radius * radius
        for (i in 0 until count) {
            val dx = posX[i] - cx
            val dy = posY[i] - cy
            val dSq = dx * dx + dy * dy
            if (dSq < rSq && dSq > 1f) {
                val d = sqrt(dSq)
                val falloff = 1f - (d / radius)
                val impulse = strength * falloff * falloff
                velX[i] += (dx / d) * impulse
                velY[i] += (dy / d) * impulse
            }
        }
    }

    fun applyImplosiveForce(cx: Float, cy: Float, radius: Float, strength: Float) {
        applyExplosiveForce(cx, cy, radius, -strength)
    }

    fun update(dt: Float) {
        val stiffness = 92f
        val damping = 0.87f
        val neighborPull = 14f

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val i = r * cols + c
                // Anchor perimeter tightly
                if (r == 0 || r == rows - 1 || c == 0 || c == cols - 1) {
                    posX[i] = restX[i]
                    posY[i] = restY[i]
                    velX[i] = 0f
                    velY[i] = 0f
                    continue
                }

                // Spring back to rest
                var ax = (restX[i] - posX[i]) * stiffness
                var ay = (restY[i] - posY[i]) * stiffness

                // Subtle neighbor coupling for wave ripples
                val avgX = (posX[i - 1] + posX[i + 1] + posX[i - cols] + posX[i + cols]) * 0.25f
                val avgY = (posY[i - 1] + posY[i + 1] + posY[i - cols] + posY[i + cols]) * 0.25f
                ax += (avgX - posX[i]) * neighborPull
                ay += (avgY - posY[i]) * neighborPull

                velX[i] = (velX[i] + ax * dt) * damping
                velY[i] = (velY[i] + ay * dt) * damping
            }
        }

        for (i in 0 until count) {
            posX[i] += velX[i] * dt
            posY[i] += velY[i] * dt
        }
    }

    fun draw(canvas: Canvas) {
        // Horizontal lines
        for (r in 0 until rows) {
            val rowOff = r * cols
            for (c in 0 until cols - 1) {
                val i1 = rowOff + c
                val i2 = i1 + 1
                val dispSq = (posX[i1] - restX[i1]) * (posX[i1] - restX[i1]) +
                    (posY[i1] - restY[i1]) * (posY[i1] - restY[i1])
                val p = if (dispSq > 36f) stressedPaint else basePaint
                canvas.drawLine(posX[i1], posY[i1], posX[i2], posY[i2], p)
            }
        }
        // Vertical lines
        for (c in 0 until cols) {
            for (r in 0 until rows - 1) {
                val i1 = r * cols + c
                val i2 = i1 + cols
                val dispSq = (posX[i1] - restX[i1]) * (posX[i1] - restX[i1]) +
                    (posY[i1] - restY[i1]) * (posY[i1] - restY[i1])
                val p = if (dispSq > 36f) stressedPaint else basePaint
                canvas.drawLine(posX[i1], posY[i1], posX[i2], posY[i2], p)
            }
        }
    }
}
