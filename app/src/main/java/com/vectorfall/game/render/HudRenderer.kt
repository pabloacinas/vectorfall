package com.vectorfall.game.render

import android.graphics.*
import com.vectorfall.game.engine.GameEngine
import kotlin.math.*

class HudRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }
    private var delayed = 1f
    private var lastTime = 0f

    fun vitals(c: Canvas, game: GameEngine, margin: Float, scale: Float, playerX: Float, playerY: Float) {
        val p = game.player
        val ratio = p.health.toFloat() / p.maxHealth
        val elapsed = game.runElapsedSec - lastTime
        delayed = if (elapsed < 0f) ratio else max(ratio, delayed - elapsed * 0.62f)
        lastTime = game.runElapsedSec
        val critical = ratio < 0.3f
        c.save()
        c.translate(margin, margin)
        c.scale(scale, scale)
        paint.color = 0xcc0b0e0e.toInt()
        c.drawRect(0f, 0f, 338f, 145f, paint)
        paint.color = when {
            critical -> Color.rgb(235, (55 + 35 * sin(game.uiAnimTime * 9)).toInt(), 40)
            ratio <= 0.6f -> 0xffffb452.toInt()
            else -> 0xffa3cc74.toInt()
        }
        c.drawRect(15f, 19f, 41f, 27f, paint)
        c.drawRect(24f, 10f, 32f, 36f, paint)
        paint.textSize = 30f
        c.drawText("${p.health} / ${p.maxHealth}", 51f, 34f, paint)
        val healthColor = paint.color
        paint.color = 0xff393c39.toInt()
        c.drawRect(15f, 46f, 323f, 64f, paint)
        paint.color = Color.WHITE
        c.drawRect(15f, 46f, 15f + 308f * delayed, 64f, paint)
        paint.color = healthColor
        c.drawRect(15f, 46f, 15f + 308f * ratio, 64f, paint)
        val plates = p.maxArmor / 25
        val w = 312f / plates
        for (i in 0 until plates) {
            val x = 15f + w * i
            paint.color = 0xff383f43.toInt()
            c.drawRect(x, 71f, x + w - 4f, 81f, paint)
            paint.color = 0xff88ccee.toInt()
            c.drawRect(x, 71f, x + (w - 4f) * (p.armor / 25f - i).coerceIn(0f, 1f), 81f, paint)
        }
        paint.color = 0xffffb452.toInt()
        paint.textSize = 24f
        c.drawText("${p.essence} PTS", 15f, 110f, paint)
        paint.textSize = 18f
        paint.color = Color.WHITE
        c.drawText("BAJAS  ${game.killsThisRun}    ×${game.combo.multiplier}", 15f, 134f, paint)
        paint.textAlign = Paint.Align.RIGHT
        c.drawText("${game.score}", 321f, 32f, paint)
        paint.textAlign = Paint.Align.LEFT
        c.restore()
        if (game.damageFlash > 0f) {
            c.save()
            c.translate(playerX, playerY)
            c.rotate(p.hitFrom * 57.29578f)
            paint.style = Paint.Style.STROKE
            paint.color = Color.argb((game.damageFlash * 255).toInt(), 255, 65, 33)
            paint.strokeWidth = 9f * scale
            val radius = 115f * scale
            c.drawArc(-radius, -radius, radius, radius, -32f, 64f, false, paint)
            paint.style = Paint.Style.FILL
            c.restore()
        }
    }
}
