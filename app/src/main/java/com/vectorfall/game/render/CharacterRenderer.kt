package com.vectorfall.game.render

import android.graphics.*
import com.vectorfall.game.engine.GameConfig
import com.vectorfall.game.engine.GameEngine
import com.vectorfall.game.entities.*
import kotlin.math.*

class CharacterRenderer(private val atlas: SpriteAtlas) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    private val order = arrayOfNulls<Enemy>(GameConfig.MAX_ENEMIES)
    private val lamp = Paint().apply {
        shader = RadialGradient(65f, 0f, 225f, 0x45fff2bd, 0x00fff2bd, Shader.TileMode.CLAMP)
    }
    private val cone = Path().apply {
        moveTo(12f, -6f)
        lineTo(285f, -104f)
        lineTo(285f, 104f)
        lineTo(12f, 6f)
        close()
    }
    private val gunLengths = floatArrayOf(52f, 77f, 95f, 112f, 90f, 91f, 83f)
    private fun shadow(c: Canvas, x: Float, y: Float, r: Float) {
        brush.color = 0x87070808.toInt()
        c.drawOval(x - r, y - r * 0.55f, x + r * 1.15f, y + r, brush)
    }

    fun draw(c: Canvas, game: GameEngine, view: RectF) {
        val player = game.player
        var n = 0
        game.enemies.forEachActive { _, e ->
            if (view.contains(e.pos.x, e.pos.y)) {
                if (game.settings.quality > 0) shadow(c, e.pos.x, e.pos.y, e.radius)
                var i = n++
                while (i > 0 && order[i - 1]!!.pos.y > e.pos.y) {
                    order[i] = order[i - 1]
                    i--
                }
                order[i] = e
            }
        }
        shadow(c, player.pos.x, player.pos.y, player.radius)
        for (i in 0 until n) infected(c, order[i]!!)
        // Keep the operator visible even inside a dense crowd.
        operator(c, player, game.runElapsedSec)
    }

    private fun operator(c: Canvas, p: Player, time: Float) {
        c.save()
        c.translate(p.pos.x, p.pos.y)
        brush.color = 0xfff4e4ae.toInt()
        c.drawRoundRect(-13f, -44f, 13f, -40f, 2f, 2f, brush)
        c.drawRoundRect(-5f, -42f, 5f, -37f, 2f, 2f, brush)
        c.scale(1f, 0.94f)
        c.rotate(p.moveAngle * 57.29578f)
        val frame = if (p.vel.lenSq() < 400f) 0 else (time * if (p.isDashing) 32f else 16f).toInt() and 7
        atlas.draw(c, 0, frame, 0f, 0f, 91f)
        c.rotate((p.aimAngle - p.moveAngle) * 57.29578f)
        c.drawPath(cone, lamp)
        val kick = p.muzzleFlashTimer * 68f
        val lean = if (p.isDashing) -7f else sin(time * 4f)
        atlas.draw(c, 1, frame, lean - kick, 0f, 91f, if (p.hurtFlash > 0.65f) 175 else 255)
        val weapon = p.activeWeapon.id.ordinal
        val width = 128f * 24f / gunLengths[weapon]
        if (p.needsKnife) atlas.weapon(c,7,23f,0f,46f)
        else atlas.draw(c,14,weapon,8f+width*0.44f-kick,1f,width)
        if (kick > 0f) {
            brush.color = 0x55ffbb40
            c.drawCircle(34f, 0f, kick * 8f, brush)
            brush.color = 0xffffe39b.toInt()
            c.drawOval(31f, -5f, 42f + kick * 4f, 5f, brush)
            brush.color = Color.WHITE
            c.drawOval(30f, -2f, 41f + kick, 2f, brush)
        }
        c.restore()
    }

    private fun infected(c: Canvas, e: Enemy) {
        val row = e.spriteRow
        c.save()
        c.translate(e.pos.x, e.pos.y)
        c.rotate(e.facing * 57.29578f)
        val r = e.radius
        if (e.type == EnemyType.PHANTOM && e.aiTimer < 0.45f || e.type == EnemyType.BRUTE && e.aiTimer < 0.45f) {
            brush.color = 0x7affaf2a
            c.drawCircle(0f, 0f, r * 1.65f, brush)
        }
        if (e.isTelegraphing) {
            brush.color = 0x70ed3e21
            c.drawRect(r, -r * 0.6f, r + 300f, r * 0.6f, brush)
        }
        val alpha = if (e.hitFlash > 0.5f) 155 else (255 * e.phaseBlinkAlpha).toInt()
        val frame = ((e.age * 12f).toInt() + e.hashCode()) and 7
        atlas.draw(c, row, frame, if (e.recovery > 0.5f) 4f else 0f, 0f, r * 3.8f, alpha)
        if (e.stun > 0f || e.burn > 0f) {
            brush.color = if (e.stun > 0f) 0x997de7ff.toInt() else 0x98ff6323.toInt()
            c.drawCircle(0f,0f,r*1.1f,brush)
        }
        if (row == 2 && e.hashCode() and 1 == 0) {
            brush.color = 0xcc535d51.toInt()
            c.drawRoundRect(-r * 0.6f, -r * 0.62f, -r * 0.15f, r * 0.62f, 3f, 3f, brush)
        }
        if (e.elite) {
            brush.color = 0xfffcaa38.toInt()
            c.drawRoundRect(-r * 0.82f, -r * 0.75f, -r * 0.36f, r * 0.75f, 4f, 4f, brush)
            brush.color = Color.BLACK
            for (i in -1..1) c.drawRect(-r * 0.8f, i * 7f, -r * 0.4f, i * 7f + 3f, brush)
        }
        c.restore()
    }
}
