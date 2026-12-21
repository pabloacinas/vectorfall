package com.vectorfall.game.render

import android.graphics.*
import com.vectorfall.game.engine.GameEngine
import kotlin.math.*

/** Translucent patches drift across the floor, underneath actors and combat indicators. */
class LightingRenderer {
    private val fog = Paint().apply {
        shader = RadialGradient(0f, 0f, 210f, 0x52cfdbcc, Color.TRANSPARENT, Shader.TileMode.CLAMP)
    }
    private val mote = Paint(Paint.ANTI_ALIAS_FLAG)
    fun draw(c: Canvas, game: GameEngine, view: RectF) {
        if (game.settings.quality < 2) return
        val time = game.runElapsedSec
        val map = game.map
        val mist = map.mapId.ordinal == 2 || game.waveDirector.currentPlan.isHellhoundWave
        for (i in 0 until 95) {
            val x = ((i * 127f + time * 11f) % map.width)
            val y = ((i * 353f + sin(time * 0.6f + i) * 32f) % map.height)
            if (!view.contains(x, y)) continue
            if (mist && i % 4 == 0) {
                c.save()
                c.translate(x, y)
                c.scale(1.5f, 0.7f)
                c.drawCircle(0f, 0f, 210f, fog)
                c.restore()
            }
            mote.color = 0x65ffedc7
            c.drawCircle(x, y, 1.1f + 0.7f * sin(time + i), mote)
        }
    }
}
