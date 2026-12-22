package com.vectorfall.game.render

import android.graphics.*
import com.vectorfall.game.engine.GameEngine
import com.vectorfall.game.maps.*
import kotlin.math.*

class WorldRenderer(private val atlas: SpriteAtlas) {
    private val materials = atlas.materials.map {
        Paint().apply { shader = BitmapShader(it, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR) }
    }
    private val floors = atlas.floors.map {
        Paint().apply { shader = BitmapShader(it, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
    }
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        setShadowLayer(4f, 1f, 2f, Color.BLACK)
    }
    private val lights = intArrayOf(0x64ffb452, 0x585eccff, 0x72ff7e26, 0x92e63228.toInt()).map {
        Paint().apply { shader = RadialGradient(0f, 0f, 195f, it, Color.TRANSPARENT, Shader.TileMode.CLAMP) }
    }
    private val surface = intArrayOf(0xff656557.toInt(), 0xff9aa7a7.toInt(), 0xff756252.toInt())
    private val area = RectF()

    fun terrain(c: Canvas, game: GameEngine, view: RectF) {
        val map = game.map
        val theme = map.mapId.ordinal
        c.drawRect(0f, 0f, map.width, map.height, if (game.settings.quality == 0) floors[theme] else materials[theme])
        brush.color = if (map.powerOn) 0x18202a32 else 0x40101519
        c.drawRect(0f, 0f, map.width, map.height, brush)
        for (z in map.zones) {
            if (!map.isZoneUnlocked(z.id)) {
                brush.color = 0x89040809.toInt()
                c.drawRect(z.x, z.y, z.x + z.w, z.y + z.h, brush)
            }
            label.color = 0x42e7e2d3
            label.textSize = 46f
            c.drawText(z.name, z.x + z.w / 2f, z.y + 88f, label)
        }
        for (sp in map.spawnPoints) {
            if (view.contains(sp.x, sp.y)) atlas.draw(c, 15, 7, sp.x, sp.y, 81f)
        }
        var pillar = 0
        for (w in map.walls) {
            if (w.isPillar) pillar++
            if (!view.intersects(w.x, w.y, w.x + w.w, w.y + w.h)) continue
            block(c, w.x, w.y, w.w, w.h, theme)
            if (game.settings.quality == 2 && !w.isPillar) {
                val x = w.x + w.w / 2f
                val y = w.y + w.h / 2f
                c.save()
                c.translate(x, y)
                if (w.h > w.w) c.rotate(90f)
                val color = if (map.powerOn || theme == 2) theme else 3
                val pulse = if (map.powerOn) 1f else 0.72f + 0.22f * sin(game.uiAnimTime * 4f + x)
                c.scale(pulse, pulse)
                c.drawCircle(0f, 0f, 195f, lights[color])
                brush.color = if (color == 3) 0xffff5732.toInt() else 0xffffeabe.toInt()
                c.drawRoundRect(-26f, -4f, 26f, 4f, 3f, 3f, brush)
                c.restore()
            }
            if (w.isPillar) {
                val p = game.player.pos
                val occludes = p.x in (w.x - 20f)..(w.x + w.w + 20f) && p.y in (w.y - 36f)..(w.y + w.h)
                atlas.prop(c, theme, pillar % 3, w.x - 7f, w.y - 14f, w.w + 14f, w.h + 19f,
                    if (occludes) 112 else 255)
            }
        }
        for (d in map.doors) {
            if (d.isOpen) continue
            block(c, d.x, d.y, d.w, d.h, 0)
            brush.color = 0xffbf892f.toInt()
            for (i in 0..8) {
                val x = d.x + if (d.w > d.h) i * d.w / 9 else 0f
                val y = d.y + if (d.w > d.h) 0f else i * d.h / 9
                c.drawRect(x, y, x + if (d.w > d.h) 12f else d.w, y + if (d.w > d.h) d.h else 12f, brush)
            }
            caption(c, d.centerX, d.centerY, d.label, "${d.cost} PTS", game.player.essence >= d.cost)
        }
        for (st in map.interactables) {
            if (!map.isZoneUnlocked(st.zoneId) || !view.contains(st.x, st.y)) continue
            val ready = (!st.requiresPower || map.powerOn) && st.cooldownTimer <= 0f
            if (game.settings.quality > 0) {
                c.save()
                c.translate(st.x, st.y)
                c.drawCircle(0f, 0f, 195f, lights[if (ready) theme else 3])
                c.restore()
            }
            when (st.kind) {
                InteractableKind.POWER_SWITCH -> atlas.prop(c, 0, 2, st.x - 42, st.y - 42, 84f, 84f)
                InteractableKind.MYSTERY_BOX -> atlas.prop(c, 0, 0, st.x - 42, st.y - 42, 84f, 84f)
                InteractableKind.SUPPLY -> atlas.prop(c,1,0,st.x-45,st.y-45,90f,90f)
                InteractableKind.WORKBENCH -> atlas.prop(c,2,2,st.x-45,st.y-45,90f,90f)
                else -> atlas.draw(c, 15, st.kind.ordinal, st.x, st.y, 88f)
            }
            val text = when {
                st.kind == InteractableKind.POWER_SWITCH && map.powerOn -> "EN LÍNEA"
                st.kind == InteractableKind.SUPPLY -> "MUNICIÓN • PLACAS"
                st.kind == InteractableKind.WORKBENCH -> "MODIFICAR ARMA"
                st.perkType != null && ready -> "VER VENTAJAS"
                st.kind == InteractableKind.PACK_A_PUNCH && ready -> "VER POTENCIA"
                st.kind == InteractableKind.WALL_WEAPON -> "ARMA • MUNICIÓN"
                st.boxPhase == BoxPhase.ROLLING -> st.boxDisplayWeapon.displayName
                st.boxPhase == BoxPhase.READY -> st.boxResultWeapon.displayName
                st.cooldownTimer > 0f -> "${ceil(st.cooldownTimer).toInt()} s"
                !ready -> "SIN ENERGÍA"
                st.cost == 0 -> "ACTIVAR"
                else -> "${st.cost} PTS"
            }
            caption(c, st.x, st.y - 62f, st.label, text, ready && game.player.essence >= st.cost)
        }
        game.portals.forEachActive { _, p ->
            brush.color = 0xffff4627.toInt()
            brush.alpha = (135 + 105 * sin(p.timer * 22)).toInt()
            for (i in -2..2) c.drawRect(p.pos.x + i * 10 - 2, p.pos.y - 20, p.pos.x + i * 10 + 2, p.pos.y + 20, brush)
            c.save()
            c.translate(p.pos.x, p.pos.y)
            c.scale(0.55f, 0.55f)
            c.drawCircle(0f, 0f, 195f, lights[3])
            c.restore()
        }
    }

    private fun block(c: Canvas, x: Float, y: Float, w: Float, h: Float, theme: Int) {
        brush.color = 0x88000000.toInt()
        c.drawRect(x + 7, y + 9, x + w + 9, y + h + 13, brush)
        brush.color = 0xff1a1e1b.toInt()
        c.drawRect(x, y, x + w, y + h, brush)
        brush.color = surface[theme]
        c.drawRect(x + 3, y + 2, x + w - 3, y + h - 9, brush)
        brush.color = 0x7afff4ce
        c.drawRect(x + 3, y + 2, x + w - 3, y + 5, brush)
        brush.color = 0x93201e19.toInt()
        for (i in 1 until (max(w, h) / 72).toInt()) {
            if (w > h) c.drawRect(x + 72*i, y, x + 72*i + 4, y + h, brush)
            else c.drawRect(x, y + 72*i, x + w, y + 72*i + 4, brush)
        }
    }

    private fun caption(c: Canvas, x: Float, y: Float, title: String, status: String, ready: Boolean) {
        label.textSize = 17f
        val width = max(label.measureText(title), label.measureText(status)) / 2 + 10f
        area.set(x - width, y - 25f, x + width, y + 17f)
        brush.color = 0xcf111310.toInt()
        c.drawRoundRect(area, 4f, 4f, brush)
        label.color = Color.WHITE
        c.drawText(title, x, y - 7f, label)
        label.color = if (ready) 0xffffbf63.toInt() else 0xffff7e64.toInt()
        c.drawText(status, x, y + 11f, label)
    }
}
