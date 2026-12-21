package com.vectorfall.game.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.vectorfall.game.engine.GameConfig
import kotlin.math.sqrt

/**
 * Spring-mass deformable vector grid inspired by Geometry Wars.
 * Supports dynamic map sizes, per-map neon themes, power-on intensity boost,
 * and viewport culling for locked 60 FPS across large Zombies maps.
 */
class NeonGrid(
    private var cols: Int = GameConfig.GRID_COLS,
    private var rows: Int = GameConfig.GRID_ROWS,
    private var arenaW: Float = GameConfig.ARENA_WIDTH,
    private var arenaH: Float = GameConfig.ARENA_HEIGHT
) {
    private var count = cols * rows
    private var restX = FloatArray(count)
    private var restY = FloatArray(count)
    private var posX = FloatArray(count)
    private var posY = FloatArray(count)
    private var velX = FloatArray(count)
    private var velY = FloatArray(count)

    private var baseColorNormal = Color.argb(72, 26, 84, 165)
    private var stressColorNormal = Color.argb(175, 0, 235, 255)

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
        color = baseColorNormal
    }

    private val stressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.7f
        color = stressColorNormal
    }

    init {
        reset()
    }

    fun configure(
        newCols: Int,
        newRows: Int,
        newW: Float,
        newH: Float,
        baseColor: Int,
        stressColor: Int
    ) {
        cols = newCols
        rows = newRows
        arenaW = newW
        arenaH = newH
        baseColorNormal = baseColor
        stressColorNormal = stressColor
        basePaint.color = baseColor
        stressedPaint.color = stressColor
        val newCount = cols * rows
        if (newCount != count) {
            count = newCount
            restX = FloatArray(count)
            restY = FloatArray(count)
            posX = FloatArray(count)
            posY = FloatArray(count)
            velX = FloatArray(count)
            velY = FloatArray(count)
        }
        reset()
    }

    fun setPowerVisual(powerOn: Boolean, hellhoundRed: Boolean = false) {
        if (hellhoundRed) {
            basePaint.color = Color.argb(85, 165, 22, 34)
            stressedPaint.color = Color.argb(210, 255, 70, 50)
            return
        }
        val r = Color.red(baseColorNormal)
        val g = Color.green(baseColorNormal)
        val b = Color.blue(baseColorNormal)
        val a = if (powerOn) 92 else 54
        basePaint.color = Color.argb(a, r, g, b)
        stressedPaint.color = stressColorNormal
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
                if (r == 0 || r == rows - 1 || c == 0 || c == cols - 1) {
                    posX[i] = restX[i]
                    posY[i] = restY[i]
                    velX[i] = 0f
                    velY[i] = 0f
                    continue
                }

                var ax = (restX[i] - posX[i]) * stiffness
                var ay = (restY[i] - posY[i]) * stiffness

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

    fun draw(canvas: Canvas, viewMinX: Float = -100f, viewMinY: Float = -100f, viewMaxX: Float = arenaW + 100f, viewMaxY: Float = arenaH + 100f) {
        val stepX = arenaW / (cols - 1)
        val stepY = arenaH / (rows - 1)
        val cStart = ((viewMinX / stepX).toInt() - 1).coerceIn(0, cols - 2)
        val cEnd = ((viewMaxX / stepX).toInt() + 2).coerceIn(1, cols - 1)
        val rStart = ((viewMinY / stepY).toInt() - 1).coerceIn(0, rows - 2)
        val rEnd = ((viewMaxY / stepY).toInt() + 2).coerceIn(1, rows - 1)

        // Horizontal lines
        for (r in rStart..rEnd) {
            val rowOff = r * cols
            for (c in cStart until cEnd) {
                val i1 = rowOff + c
                val i2 = i1 + 1
                val dispSq = (posX[i1] - restX[i1]) * (posX[i1] - restX[i1]) +
                    (posY[i1] - restY[i1]) * (posY[i1] - restY[i1])
                val p = if (dispSq > 32f) stressedPaint else basePaint
                canvas.drawLine(posX[i1], posY[i1], posX[i2], posY[i2], p)
            }
        }
        // Vertical lines
        for (c in cStart..cEnd) {
            for (r in rStart until rEnd) {
                val i1 = r * cols + c
                val i2 = i1 + cols
                val dispSq = (posX[i1] - restX[i1]) * (posX[i1] - restX[i1]) +
                    (posY[i1] - restY[i1]) * (posY[i1] - restY[i1])
                val p = if (dispSq > 32f) stressedPaint else basePaint
                canvas.drawLine(posX[i1], posY[i1], posX[i2], posY[i2], p)
            }
        }
    }
}
