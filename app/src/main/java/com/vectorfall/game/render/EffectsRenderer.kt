package com.vectorfall.game.render

import android.graphics.*
import com.vectorfall.game.engine.GameEngine
import kotlin.math.*

class EffectsRenderer(private val atlas: SpriteAtlas) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    fun draw(c: Canvas, game: GameEngine, view: RectF) {
        val time = game.runElapsedSec
        val traces = game.aftermath
        if (game.settings.blood) for (t in traces.stains) {
            val age = time - t.start
            if (age > 25f || !view.contains(t.pos.x, t.pos.y)) continue
            paint.color = 0xff581815.toInt()
            paint.alpha = (178f * (1f - age / 25f)).toInt()
            val r = t.size
            c.save()
            c.translate(t.pos.x, t.pos.y)
            c.rotate(t.angle * 57.29578f)
            c.drawOval(-r, -r * 0.62f, r, r * 0.7f, paint)
            for (i in 1..8) c.drawCircle(cos(i * 5f) * r, sin(i * 7f) * r, r / i, paint)
            c.restore()
        }
        if (game.settings.quality == 0) return
        for (t in traces.fallen) {
            val age = time - t.start
            if (age > 5f || !view.contains(t.pos.x, t.pos.y)) continue
            val progress = min(1f, age * 3f)
            c.save()
            c.translate(t.pos.x, t.pos.y)
            c.rotate(t.angle * 57.29578f + progress * 73f)
            c.scale(1f + progress * 0.3f, 1f - progress * 0.3f)
            atlas.draw(c, t.row, (progress * 7).toInt(), 0f, 0f, t.size * 3.8f,
                ((240 - 125 * progress) * (1f - age / 5)).toInt())
            c.restore()
        }
        if (game.settings.quality < 2) return
        paint.color = 0xffd1ab62.toInt()
        for (t in traces.casings) {
            val age = time - t.start
            if (age > 4f || !view.contains(t.pos.x, t.pos.y)) continue
            val d = min(42f, age * 195f)
            val x = t.pos.x - sin(t.angle) * d
            val y = t.pos.y + cos(t.angle) * d
            c.drawRect(x, y, x + 5f, y + 2.5f, paint)
        }
    }
}
