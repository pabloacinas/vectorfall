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
        var labels = 0
        for (z in map.zones) {
            val flag = 1 shl z.id
            val showName = labels and flag == 0 && z.w >= 900f
            if (showName) labels = labels or flag
            if (!view.intersects(z.x,z.y,z.x+z.w,z.y+z.h)) continue
            if (game.settings.quality > 0) dress(c,z,theme,game.uiAnimTime)

            if (!map.isZoneUnlocked(z.id)) {
                brush.color = 0x89040809.toInt()
                c.drawRect(z.x, z.y, z.x + z.w, z.y + z.h, brush)
            }
            if (showName) {
                label.color = 0x54e7e2d3
                label.textSize = 42f
                c.drawText(z.name,z.x+z.w/2,z.y+55f,label)
            }
        }
        for (sp in map.spawnPoints) {
            if (!view.contains(sp.x,sp.y)) continue
            if (theme == 2) atlas.gear(c,13,sp.x,sp.y,92f,200)
            else atlas.detail(c,10,sp.x,sp.y,82f,210)
        }
        for (w in map.walls) {
            if (!view.intersects(w.x, w.y, w.x + w.w, w.y + w.h)) continue
            if (w.void) {
                // Recesses have their own sunken floor. Draw one rim per exposed edge.
                if (game.settings.quality > 0) {
                    var x = w.x+160f
                    while (x < w.x+w.w) {
                        if (view.contains(x,w.y+160)) atlas.prop(c,theme,1,x-120,w.y+40,240f,240f)
                        x += 320f
                    }
                }
                brush.color = 0xd6060b10.toInt()
                c.drawRect(w.x,w.y,w.x+w.w,w.y+w.h,brush)
                brush.color = surface[theme]
                brush.alpha = 155
                c.drawRect(w.x,w.y,w.x+9,w.y+w.h,brush)
                c.drawRect(w.x+w.w-9,w.y,w.x+w.w,w.y+w.h,brush)
                for (z in map.zones) {
                    val y = when {
                        z.y+z.h == w.y -> w.y
                        z.y == w.y+w.h -> z.y-10f
                        else -> continue
                    }
                    val l = max(z.x,w.x)
                    val r = min(z.x+z.w,w.x+w.w)
                    if (l < r) c.drawRect(l,y,r,y+10,brush)
                }
                continue
            }
            if (!w.isPillar) block(c, w.x, w.y, w.w, w.h, theme)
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
                val cx = w.x+w.w/2
                val cy = w.y+w.h/2
                brush.color = 0x88040505.toInt()
                c.drawOval(w.x+5,w.y+12,w.x+w.w+14,w.y+w.h+15,brush)
                atlas.gear(c,w.art,cx,cy,w.w*1.13f,if (occludes) 145 else 255)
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
            station(c,st,st.x,st.y)
            val text = when {
                st.kind == InteractableKind.POWER_SWITCH && map.powerOn -> "EN LÍNEA"
                st.kind == InteractableKind.SALVAGE -> if (st.used) "AGOTADO" else "ABRIR GRATIS"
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
            val title = if (st.perkType == null) st.label else st.label + " / " +
                com.vectorfall.game.weapons.PerkType.entries[st.perkType.ordinal+4].title
            caption(c,st.x,st.y-74f,title,text,ready && (!st.used || st.kind == InteractableKind.POWER_SWITCH))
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

    fun station(c: Canvas, st: MapInteractable, x: Float, y: Float) {
        brush.color = 0x90030607.toInt()
        c.drawOval(x-50,y-35,x+57,y+56,brush)
        when (st.kind) {
            InteractableKind.SUPPLY -> atlas.gear(c,0,x,y,105f)
            InteractableKind.WORKBENCH -> atlas.gear(c,1,x,y,112f)
            InteractableKind.POWER_SWITCH -> atlas.gear(c,2,x,y,115f)
            InteractableKind.PACK_A_PUNCH -> atlas.gear(c,3,x,y,112f)
            InteractableKind.PERK_MACHINE -> atlas.gear(c,4+requireNotNull(st.perkType).ordinal,x,y,110f)
            InteractableKind.MYSTERY_BOX -> atlas.detail(c,0,x,y,110f)
            InteractableKind.TELEPORTER -> atlas.detail(c,1,x,y,120f)
            InteractableKind.LASER_TRAP -> atlas.detail(c,2,x,y,106f)
            InteractableKind.WALL_WEAPON -> {
                brush.color = 0xff282d28.toInt()
                c.drawRoundRect(x-65,y-32,x+65,y+32,6f,6f,brush)
                atlas.weapon(c,requireNotNull(st.weaponId).ordinal,x,y,138f)
            }
            InteractableKind.SALVAGE -> {
                atlas.prop(c,0,0,x-54,y-54,108f,108f,if (st.used) 100 else 255)
                if (!st.used) atlas.badge(c,8,x,y,58f)
            }
            InteractableKind.CRYO -> atlas.gear(c,10,x,y,110f)
            InteractableKind.BRAZIER -> atlas.gear(c,14,x,y,110f)
        }
    }

    // Stable positions shared by every visit. Never consume the simulation RNG for scenery.
    private fun dress(c: Canvas, z: ZoneInfo, theme: Int, time: Float) {
        val row = (z.y/320).toInt()
        for (col in (z.x/320).toInt() until ((z.x+z.w)/320).toInt()) {
            val seed = ((col*73471 + row*91283 + z.id*1117) xor (col*row*1337)) % 100003
            val x = col*320f + 84 + seed*23%150
            val y = z.y + 86 + seed*37%146
            when (theme) {
                0 -> {
                    if (col%3 == 1) {
                        brush.color = 0x6edaad54
                        for (i in 0..3) c.drawRect(col*320f+32,z.y+i*80,col*320f+41,z.y+i*80+50,brush)
                    }
                    val id = when (seed%7) { 0 -> 4; 1,2 -> 5; 3 -> 6; 4 -> 7; else -> 11 }
                    atlas.detail(c,id,x,y,if (id == 5) 275f else 130f,if (id == 7) 110 else 185)
                }
                1 -> {
                    brush.color = 0x7855ddeb
                    c.drawRect(col*320f,z.y+18,col*320f+320,z.y+23,brush)
                    brush.color = 0x5520343a
                    c.drawRect(col*320f,z.y+25,col*320f+320,z.y+35,brush)
                    for (i in 0..3) c.drawRect(col*320f+20+i*14,z.y+12,col*320f+28+i*14,z.y+29,brush)
                    val id = 8+(seed/13)%4
                    atlas.detail(c,id,x,y,if (id==9) 170f else 105f,185)
                }
                else -> {
                    val id = 12+(seed/31)%4
                    if (id == 14) {
                        c.save()
                        c.translate(x,y)
                        val scale = .74f+.06f*sin(time*6f+col)
                        c.scale(scale,scale)
                        c.drawCircle(0f,0f,195f,lights[2])
                        c.restore()
                    }
                    atlas.detail(c,id,x,y,when (id) { 12 -> 230f; 14 -> 76f; else -> 160f },
                        if (id==12) 140 else 220)
                }
            }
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
