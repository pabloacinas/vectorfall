package com.vectorfall.game.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.vectorfall.game.engine.GameConfig
import com.vectorfall.game.engine.GameEngine
import com.vectorfall.game.engine.GameState
import com.vectorfall.game.entities.Enemy
import com.vectorfall.game.entities.EnemyType
import com.vectorfall.game.entities.ParticleKind
import com.vectorfall.game.entities.PickupType
import com.vectorfall.game.maps.BoxPhase
import com.vectorfall.game.maps.InteractableKind
import com.vectorfall.game.maps.MapId
import com.vectorfall.game.maps.MapInteractable
import com.vectorfall.game.weapons.PerkType
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-contrast layered-glow neon renderer for VECTORFALL: ZOMBIES EDITION.
 * Renders multi-zone maps, walls, buyable doors, glowing Zombies stations, Mystery Box holograms,
 * Tesla lightning arcs, hitmarkers, fever edge auras, tactical minimap, and map selection UI.
 * Pre-allocates Paint/Path/RectF objects for smooth 60 FPS with zero GC churn.
 */
class NeonRenderer {
    private var screenW = 1920f
    private var screenH = 1080f

    // Reusable Paints & Paths
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tmpPath = Path()
    private val tmpRect = RectF()
    private val minimapRect = RectF()
    private val rng = Random(1337)

    // Interactive UI button hitboxes (read by GameEngine)
    val menuPlayRect = RectF()
    val menuHowToRect = RectF()
    val menuSettingsRect = RectF()
    val backBtnRect = RectF()

    val mapCardRects = arrayOf(RectF(), RectF(), RectF())

    val pauseResumeRect = RectF()
    val pauseRestartRect = RectF()
    val pauseSettingsRect = RectF()
    val pauseMenuRect = RectF()

    val gameOverRetryRect = RectF()
    val gameOverMenuRect = RectF()

    val upgradeCardRects = arrayOf(RectF(), RectF(), RectF())

    val setMusicBarRect = RectF()
    val setMusicMuteRect = RectF()
    val setSfxBarRect = RectF()
    val setSfxMuteRect = RectF()
    val setVibRect = RectF()
    val setShakeRect = RectF()

    fun onResize(w: Float, h: Float) {
        screenW = w
        screenH = h
        vignettePaint.shader = RadialGradient(
            w * 0.5f, h * 0.5f, maxOf(w, h) * 0.68f,
            intArrayOf(Color.TRANSPARENT, Color.argb(44, 0, 0, 14), Color.argb(182, 2, 4, 10)),
            floatArrayOf(0.54f, 0.82f, 1.0f),
            Shader.TileMode.CLAMP
        )
        layoutUiRects()
    }

    private fun layoutUiRects() {
        val cx = screenW * 0.5f
        val cy = screenH * 0.5f
        val btnW = (screenW * 0.27f).coerceIn(320f, 520f)
        val btnH = (screenH * 0.105f).coerceIn(72f, 112f)
        val gap = btnH * 0.28f

        // Main menu buttons
        menuPlayRect.set(cx - btnW * 0.5f, cy + btnH * 0.12f, cx + btnW * 0.5f, cy + btnH * 1.12f)
        menuHowToRect.set(cx - btnW * 0.5f, menuPlayRect.bottom + gap, cx + btnW * 0.5f, menuPlayRect.bottom + gap + btnH)
        menuSettingsRect.set(cx - btnW * 0.5f, menuHowToRect.bottom + gap, cx + btnW * 0.5f, menuHowToRect.bottom + gap + btnH)

        // Shared back button
        val backW = (screenW * 0.18f).coerceIn(220f, 320f)
        val backH = (screenH * 0.082f).coerceIn(58f, 86f)
        backBtnRect.set(cx - backW * 0.5f, screenH - backH - screenH * 0.045f, cx + backW * 0.5f, screenH - screenH * 0.045f)

        // Map select cards (3 side-by-side)
        val cardW = (screenW * 0.275f).coerceIn(270f, 490f)
        val cardH = (screenH * 0.56f).coerceIn(330f, 580f)
        val cardGap = screenW * 0.025f
        val totalMapW = cardW * 3f + cardGap * 2f
        val mapStartX = cx - totalMapW * 0.5f
        val mapTop = screenH * 0.22f
        for (i in 0 until 3) {
            val l = mapStartX + i * (cardW + cardGap)
            mapCardRects[i].set(l, mapTop, l + cardW, mapTop + cardH)
        }

        // Pause buttons
        val pTop = cy - btnH * 1.6f
        pauseResumeRect.set(cx - btnW * 0.5f, pTop, cx + btnW * 0.5f, pTop + btnH)
        pauseRestartRect.set(cx - btnW * 0.5f, pauseResumeRect.bottom + gap, cx + btnW * 0.5f, pauseResumeRect.bottom + gap + btnH)
        pauseSettingsRect.set(cx - btnW * 0.5f, pauseRestartRect.bottom + gap, cx + btnW * 0.5f, pauseRestartRect.bottom + gap + btnH)
        pauseMenuRect.set(cx - btnW * 0.5f, pauseSettingsRect.bottom + gap, cx + btnW * 0.5f, pauseSettingsRect.bottom + gap + btnH)

        // Game Over buttons
        val goY = screenH * 0.77f
        val goW = btnW * 0.85f
        gameOverRetryRect.set(cx - goW - 24f, goY, cx - 24f, goY + btnH)
        gameOverMenuRect.set(cx + 24f, goY, cx + goW + 24f, goY + btnH)

        // Upgrade cards (3 side-by-side)
        val uCardW = (screenW * 0.255f).coerceIn(260f, 460f)
        val uCardH = (screenH * 0.52f).coerceIn(320f, 540f)
        val uGap = screenW * 0.03f
        val totalUW = uCardW * 3f + uGap * 2f
        val uStartX = cx - totalUW * 0.5f
        val uTop = cy - uCardH * 0.44f
        for (i in 0 until 3) {
            val l = uStartX + i * (uCardW + uGap)
            upgradeCardRects[i].set(l, uTop, l + uCardW, uTop + uCardH)
        }

        // Settings controls
        val sLeft = cx - screenW * 0.22f
        val barW = screenW * 0.30f
        val barH = (screenH * 0.068f).coerceIn(46f, 70f)
        val muteW = screenW * 0.13f
        val row1 = screenH * 0.28f
        val rowStep = screenH * 0.125f

        setMusicBarRect.set(sLeft, row1, sLeft + barW, row1 + barH)
        setMusicMuteRect.set(setMusicBarRect.right + 24f, row1, setMusicBarRect.right + 24f + muteW, row1 + barH)

        val row2 = row1 + rowStep
        setSfxBarRect.set(sLeft, row2, sLeft + barW, row2 + barH)
        setSfxMuteRect.set(setSfxBarRect.right + 24f, row2, setSfxBarRect.right + 24f + muteW, row2 + barH)

        val row3 = row2 + rowStep
        setVibRect.set(sLeft, row3, sLeft + barW + 24f + muteW, row3 + barH)

        val row4 = row3 + rowStep
        setShakeRect.set(sLeft, row4, sLeft + barW + 24f + muteW, row4 + barH)

        // Minimap top-right (left of pause button)
        val margin = (screenH * 0.038f).coerceIn(22f, 46f)
        val pauseSize = (screenH * 0.092f).coerceIn(62f, 104f)
        val mmW = (screenW * 0.135f).coerceIn(170f, 270f)
        val mmH = mmW * 0.60f
        minimapRect.set(
            screenW - margin - pauseSize - 18f - mmW,
            margin,
            screenW - margin - pauseSize - 18f,
            margin + mmH
        )
    }

    fun render(canvas: Canvas, engine: GameEngine) {
        val isWorldActive = engine.state == GameState.PLAYING || engine.state == GameState.PAUSED ||
            engine.state == GameState.UPGRADE_SELECT || engine.state == GameState.GAME_OVER

        // 1. Deep space AMOLED themed background
        val bgCol = if (isWorldActive) engine.map.mapId.bgColor else Color.rgb(5, 7, 14)
        canvas.drawColor(bgCol)

        // 2. World space camera transform
        val viewScale = minOf(screenW / 1460f, screenH / 820f).coerceIn(0.62f, 1.42f)
        val shakeAmp = engine.screenShake * engine.screenShake * 30f
        val shakeX = if (shakeAmp > 0.2f) (rng.nextFloat() * 2f - 1f) * shakeAmp else 0f
        val shakeY = if (shakeAmp > 0.2f) (rng.nextFloat() * 2f - 1f) * shakeAmp else 0f

        val halfViewW = (screenW * 0.5f) / viewScale + 120f
        val halfViewH = (screenH * 0.5f) / viewScale + 120f

        canvas.save()
        canvas.translate(screenW * 0.5f + shakeX, screenH * 0.5f + shakeY)
        canvas.scale(viewScale, viewScale)
        val camX: Float
        val camY: Float
        if (!isWorldActive) {
            camX = GameConfig.ARENA_WIDTH * 0.5f
            camY = GameConfig.ARENA_HEIGHT * 0.5f
        } else {
            camX = engine.camPos.x
            camY = engine.camPos.y
        }
        canvas.translate(-camX, -camY)

        // Draw deformable neon grid with viewport culling
        engine.grid.draw(canvas, camX - halfViewW, camY - halfViewH, camX + halfViewW, camY + halfViewH)

        if (isWorldActive) {
            drawMapZonesAndFloor(canvas, engine)
            drawArenaBorder(canvas, engine.map.width, engine.map.height, engine.map.mapId.primaryColor, engine.uiAnimTime)
            drawMapTraps(canvas, engine)
            drawMapWalls(canvas, engine)
            drawMapDoors(canvas, engine)
            drawMapInteractables(canvas, engine)
            drawPortals(canvas, engine)
            drawMines(canvas, engine)
            drawPickups(canvas, engine)
            drawParticles(canvas, engine)
            drawProjectiles(canvas, engine)
            drawEnemies(canvas, engine)
            drawPlayer(canvas, engine)
            drawHitMarker(canvas, engine)
            drawFloatTexts(canvas, engine)
        } else {
            drawArenaBorder(canvas, GameConfig.ARENA_WIDTH, GameConfig.ARENA_HEIGHT, engine.selectedMap.primaryColor, engine.uiAnimTime)
            drawParticles(canvas, engine)
        }
        canvas.restore()

        // 3. Screen-space post-processing: vignette, hellhound fog, combo fever aura, flashes
        canvas.drawRect(0f, 0f, screenW, screenH, vignettePaint)

        if (isWorldActive && engine.waveDirector.currentPlan.isHellhoundWave) {
            val pulse = 0.5f + 0.5f * sin(engine.uiAnimTime * 4.5f)
            strokePaint.color = Color.argb((42 + pulse * 38).toInt(), 255, 30, 20)
            strokePaint.strokeWidth = 28f
            canvas.drawRect(0f, 0f, screenW, screenH, strokePaint)
        }

        if (isWorldActive && engine.feverGlow > 0.05f) {
            val auraCol = if (engine.player.instaKillTimer > 0f) 0xFF39FF14.toInt() else engine.map.mapId.accentColor
            val pulse = 0.65f + 0.35f * sin(engine.uiAnimTime * 8f)
            strokePaint.color = auraCol
            strokePaint.alpha = (engine.feverGlow * pulse * 95f).toInt().coerceIn(0, 120)
            strokePaint.strokeWidth = 14f + engine.feverGlow * 14f
            canvas.drawRect(0f, 0f, screenW, screenH, strokePaint)
        }

        if (engine.damageFlash > 0.01f) {
            fillPaint.color = Color.argb((engine.damageFlash * 115f).toInt().coerceIn(0, 150), 255, 24, 58)
            canvas.drawRect(0f, 0f, screenW, screenH, fillPaint)
        }
        if (engine.bombFlash > 0.01f) {
            fillPaint.color = Color.argb((engine.bombFlash * 155f).toInt().coerceIn(0, 180), 210, 245, 255)
            canvas.drawRect(0f, 0f, screenW, screenH, fillPaint)
        }
        if (engine.nukeFlash > 0.01f) {
            fillPaint.color = Color.argb((engine.nukeFlash * 205f).toInt().coerceIn(0, 220), 255, 240, 200)
            canvas.drawRect(0f, 0f, screenW, screenH, fillPaint)
        }
        if (engine.map.powerOnFlash > 0.01f) {
            fillPaint.color = Color.argb((engine.map.powerOnFlash * 115f).toInt().coerceIn(0, 130), 255, 240, 90)
            canvas.drawRect(0f, 0f, screenW, screenH, fillPaint)
        }

        // 4. HUD / Overlays
        when (engine.state) {
            GameState.MAIN_MENU -> drawMainMenu(canvas, engine)
            GameState.MAP_SELECT -> drawMapSelect(canvas, engine)
            GameState.HOW_TO_PLAY -> drawHowToPlay(canvas, engine)
            GameState.PLAYING -> {
                drawOffscreenEnemyPointers(canvas, engine)
                drawGameplayHud(canvas, engine)
            }
            GameState.PAUSED -> {
                drawGameplayHud(canvas, engine)
                drawPauseOverlay(canvas, engine)
            }
            GameState.UPGRADE_SELECT -> {
                drawGameplayHud(canvas, engine)
                drawUpgradeOverlay(canvas, engine)
            }
            GameState.GAME_OVER -> drawGameOverOverlay(canvas, engine)
            GameState.SETTINGS -> drawSettingsOverlay(canvas, engine)
        }
    }

    // =========================================================================
    // ZOMBIES MAP RENDERING (Zones, Walls, Doors, Traps, Stations, Holograms)
    // =========================================================================
    private fun drawMapZonesAndFloor(canvas: Canvas, engine: GameEngine) {
        val m = engine.map
        for (z in m.zones) {
            val unlocked = m.isZoneUnlocked(z.id)
            if (!unlocked) {
                // Dark containment fog over locked sectors
                fillPaint.color = Color.argb(150, 4, 6, 14)
                canvas.drawRect(z.x, z.y, z.x + z.w, z.y + z.h, fillPaint)
            }
            // Subtle architectural floor watermark
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 44f
            textPaint.color = m.mapId.primaryColor
            textPaint.alpha = if (unlocked) (if (m.powerOn) 34 else 22) else 26
            canvas.drawText(z.name, z.x + z.w * 0.5f, z.y + z.h * 0.5f, textPaint)
            if (!unlocked) {
                textPaint.textSize = 24f
                textPaint.color = 0xFFFFAA22.toInt()
                textPaint.alpha = 90
                canvas.drawText("[ SECTOR SELLADO ]", z.x + z.w * 0.5f, z.y + z.h * 0.5f + 42f, textPaint)
            }
        }
        textPaint.alpha = 255
    }

    private fun drawMapWalls(canvas: Canvas, engine: GameEngine) {
        val m = engine.map
        val wallCol = if (m.powerOn) m.mapId.primaryColor else blendDark(m.mapId.primaryColor, 0.58f)
        val pillarCol = if (m.powerOn) m.mapId.accentColor else blendDark(m.mapId.accentColor, 0.62f)

        for (i in 0 until m.walls.size) {
            val w = m.walls[i]
            val col = if (w.isPillar) pillarCol else wallCol
            fillPaint.color = Color.argb(232, 8, 12, 24)
            canvas.drawRect(w.x, w.y, w.x + w.w, w.y + w.h, fillPaint)

            // Inner technical diagonal / bevel accent on pillars
            if (w.isPillar) {
                strokePaint.color = col
                strokePaint.alpha = 70
                strokePaint.strokeWidth = 2f
                canvas.drawLine(w.x + 12f, w.y + 12f, w.x + w.w - 12f, w.y + w.h - 12f, strokePaint)
                canvas.drawLine(w.x + w.w - 12f, w.y + 12f, w.x + 12f, w.y + w.h - 12f, strokePaint)
            }
            drawNeonRect(canvas, w.x, w.y, w.x + w.w, w.y + w.h, col, 3.0f)
        }
    }

    private fun drawMapDoors(canvas: Canvas, engine: GameEngine) {
        val t = engine.uiAnimTime
        val pulse = 0.65f + 0.35f * sin(t * 6.5f)
        for (d in engine.map.doors) {
            if (d.isOpen) {
                if (d.openAnim > 0.02f) {
                    drawNeonRect(canvas, d.x, d.y, d.x + d.w, d.y + d.h, 0xFFFFCC44.toInt(), 3f * d.openAnim)
                }
                continue
            }
            val canAfford = engine.player.essence >= d.cost
            val col = if (canAfford) 0xFFFFBB22.toInt() else 0xFFFF4433.toInt()

            fillPaint.color = Color.argb((60 + pulse * 45).toInt(), Color.red(col), Color.green(col), Color.blue(col))
            canvas.drawRect(d.x, d.y, d.x + d.w, d.y + d.h, fillPaint)

            // Energy laser bars across the doorway
            strokePaint.color = col
            strokePaint.alpha = (160 + pulse * 90).toInt().coerceIn(0, 255)
            strokePaint.strokeWidth = 3.5f
            if (d.h > d.w) {
                var y = d.y + 24f
                while (y < d.y + d.h - 12f) {
                    canvas.drawLine(d.x, y, d.x + d.w, y, strokePaint)
                    y += 32f
                }
            } else {
                var x = d.x + 24f
                while (x < d.x + d.w - 12f) {
                    canvas.drawLine(x, d.y, x, d.y + d.h, strokePaint)
                    x += 32f
                }
            }
            drawNeonRect(canvas, d.x, d.y, d.x + d.w, d.y + d.h, col, 3.2f)

            // World-space door cost badge
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 22f
            textPaint.color = Color.WHITE
            canvas.drawText(d.label, d.centerX, d.centerY - 6f, textPaint)
            textPaint.textSize = 24f
            textPaint.color = col
            canvas.drawText("${d.cost} PTS", d.centerX, d.centerY + 22f, textPaint)
        }
    }

    private fun drawMapTraps(canvas: Canvas, engine: GameEngine) {
        val t = engine.uiAnimTime
        for (st in engine.map.interactables) {
            if (st.kind != InteractableKind.LASER_TRAP) continue
            if (!engine.map.isZoneUnlocked(st.zoneId)) continue
            if (st.activeTimer > 0f) {
                val pulse = 0.6f + 0.4f * sin(t * 24f)
                fillPaint.color = Color.argb((52 + pulse * 42).toInt(), 0, 235, 255)
                canvas.drawRect(st.trapX, st.trapY, st.trapX + st.trapW, st.trapY + st.trapH, fillPaint)
                drawNeonRect(canvas, st.trapX, st.trapY, st.trapX + st.trapW, st.trapY + st.trapH, 0xFF00FFFF.toInt(), 3.2f)
            } else {
                strokePaint.color = 0xFF00BBDD.toInt()
                strokePaint.alpha = 45
                strokePaint.strokeWidth = 2f
                canvas.drawRect(st.trapX, st.trapY, st.trapX + st.trapW, st.trapY + st.trapH, strokePaint)
            }
        }
    }

    private fun drawMapInteractables(canvas: Canvas, engine: GameEngine) {
        val t = engine.uiAnimTime
        val pwr = engine.map.powerOn
        for (st in engine.map.interactables) {
            if (!engine.map.isZoneUnlocked(st.zoneId)) continue
            val powered = !st.requiresPower || pwr
            val pulse = 0.7f + 0.3f * sin(t * 5.2f + st.id)

            when (st.kind) {
                InteractableKind.POWER_SWITCH -> {
                    val col = if (pwr) 0xFF39FF14.toInt() else 0xFFFFEE22.toInt()
                    drawNeonCircle(canvas, st.x, st.y, st.radius * (0.95f + 0.1f * pulse), col, 3.6f, 0.9f)
                    drawNeonDiamond(canvas, st.x, st.y, st.radius * 0.55f, col, 3f)
                    drawStationLabel(canvas, st.x, st.y - st.radius - 14f, if (pwr) "ENERGÍA ACTIVA" else "⚡ ENERGÍA", if (pwr) "SISTEMA ONLINE" else "ACTIVAR GRATIS", col)
                }

                InteractableKind.MYSTERY_BOX -> {
                    val col = 0xFFFFD500.toInt()
                    val bw = 112f
                    val bh = 54f
                    fillPaint.color = Color.argb(180, 28, 22, 6)
                    canvas.drawRect(st.x - bw * 0.5f, st.y - bh * 0.5f, st.x + bw * 0.5f, st.y + bh * 0.5f, fillPaint)
                    drawNeonRect(canvas, st.x - bw * 0.5f, st.y - bh * 0.5f, st.x + bw * 0.5f, st.y + bh * 0.5f, col, 3.6f)
                    // Vertical golden beacon beam when rolling/ready
                    if (st.boxPhase != BoxPhase.IDLE) {
                        val beamCol = st.boxDisplayWeapon.color
                        fillPaint.color = Color.argb((65 + 45 * pulse).toInt(), Color.red(beamCol), Color.green(beamCol), Color.blue(beamCol))
                        canvas.drawRect(st.x - 36f, st.y - 165f, st.x + 36f, st.y, fillPaint)
                        // Floating weapon hologram above box!
                        val bob = sin(t * 10f) * 8f
                        drawNeonDiamond(canvas, st.x, st.y - 76f + bob, 24f, beamCol, 3.2f)
                        textPaint.textAlign = Paint.Align.CENTER
                        textPaint.textSize = 24f
                        textPaint.color = beamCol
                        canvas.drawText(st.boxDisplayWeapon.displayName, st.x, st.y - 114f + bob, textPaint)
                        if (st.boxPhase == BoxPhase.READY) {
                            textPaint.textSize = 19f
                            textPaint.color = Color.WHITE
                            canvas.drawText("¡PULSA USAR PARA EQUIPAR!", st.x, st.y - 142f + bob, textPaint)
                        }
                    } else {
                        textPaint.textAlign = Paint.Align.CENTER
                        textPaint.textSize = 28f
                        textPaint.color = col
                        canvas.drawText("? ? ?", st.x, st.y + 10f, textPaint)
                        drawStationLabel(canvas, st.x, st.y - 44f, "CAJA MISTERIOSA", "${st.cost} PTS", col)
                    }
                }

                InteractableKind.PACK_A_PUNCH -> {
                    val col = if (powered) 0xFFDD44FF.toInt() else 0xFF554466.toInt()
                    canvas.save()
                    canvas.translate(st.x, st.y)
                    canvas.rotate(if (powered) (t * 45f) % 360f else 0f)
                    drawNeonPolygon(canvas, 6, st.radius, col, 3.6f, if (powered) 1f else 0.5f)
                    canvas.rotate(if (powered) (-t * 95f) % 360f else 0f)
                    drawNeonPolygon(canvas, 3, st.radius * 0.58f, if (powered) 0xFFFFD500.toInt() else col, 2.8f, if (powered) 1f else 0.45f)
                    canvas.restore()
                    drawStationLabel(
                        canvas, st.x, st.y - st.radius - 16f,
                        "PACK-A-PUNCH",
                        if (powered) "${st.cost} PTS • OVERCLOCK" else "REQUIERE ENERGÍA",
                        col
                    )
                }

                InteractableKind.PERK_MACHINE -> {
                    val perk = st.perkType ?: continue
                    val owned = engine.player.hasPerk(perk)
                    val col = if (powered) perk.color else blendDark(perk.color, 0.35f)
                    canvas.save()
                    canvas.translate(st.x, st.y)
                    drawNeonPolygon(canvas, 6, st.radius * 0.85f, col, 3.2f, if (owned) 0.45f else 1f)
                    canvas.restore()
                    textPaint.textAlign = Paint.Align.CENTER
                    textPaint.textSize = 22f
                    textPaint.color = if (powered) Color.WHITE else 0xFF8899AA.toInt()
                    canvas.drawText(perk.shortCode, st.x, st.y + 8f, textPaint)
                    val sub = when {
                        owned -> "EQUIPADO"
                        !powered -> "SIN ENERGÍA"
                        else -> "${perk.cost} PTS"
                    }
                    drawStationLabel(canvas, st.x, st.y - st.radius - 12f, perk.title, sub, col)
                }

                InteractableKind.WALL_WEAPON -> {
                    val w = st.weaponId ?: continue
                    drawNeonRect(canvas, st.x - 44f, st.y - 26f, st.x + 44f, st.y + 26f, w.color, 2.6f)
                    drawNeonDiamond(canvas, st.x, st.y, 13f, w.color, 2.2f)
                    drawStationLabel(canvas, st.x, st.y - 38f, w.displayName, "${st.cost} PTS", w.color)
                }

                InteractableKind.LASER_TRAP -> {
                    val col = when {
                        !powered -> 0xFF445566.toInt()
                        st.activeTimer > 0f -> 0xFF00FFFF.toInt()
                        st.cooldownTimer > 0f -> 0xFF6688AA.toInt()
                        else -> 0xFF00D8FF.toInt()
                    }
                    drawNeonCircle(canvas, st.x, st.y, 26f, col, 3f)
                    val sub = when {
                        !powered -> "SIN ENERGÍA"
                        st.activeTimer > 0f -> "ACTIVA ${String.format("%.0fs", st.activeTimer)}"
                        st.cooldownTimer > 0f -> "RECARGA ${String.format("%.0fs", st.cooldownTimer)}"
                        else -> "${st.cost} PTS"
                    }
                    drawStationLabel(canvas, st.x, st.y - 36f, st.label, sub, col)
                }

                InteractableKind.TELEPORTER -> {
                    val col = if (powered && st.cooldownTimer <= 0f) 0xFF33FFCC.toInt() else 0xFF446666.toInt()
                    drawNeonCircle(canvas, st.x, st.y, st.radius, col, 3.2f)
                    drawNeonCircle(canvas, st.x, st.y, st.radius * (0.45f + 0.25f * pulse), Color.WHITE, 2f, 0.7f)
                    val sub = when {
                        !powered -> "SIN ENERGÍA"
                        st.cooldownTimer > 0f -> "ENFRIANDO ${String.format("%.0fs", st.cooldownTimer)}"
                        else -> "${st.cost} PTS"
                    }
                    drawStationLabel(canvas, st.x, st.y - st.radius - 14f, st.label, sub, col)
                }
            }
        }
    }

    private fun drawStationLabel(canvas: Canvas, x: Float, y: Float, title: String, sub: String, color: Int) {
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 20f
        textPaint.color = Color.WHITE
        canvas.drawText(title, x, y - 20f, textPaint)
        textPaint.textSize = 18f
        textPaint.color = color
        canvas.drawText(sub, x, y, textPaint)
    }

    // =========================================================================
    // WORLD OBJECT RENDERING (Layered Neon Glow)
    // =========================================================================
    private fun drawArenaBorder(canvas: Canvas, width: Float, height: Float, color: Int, t: Float) {
        val pulse = 0.85f + 0.15f * sin(t * 2.5f)
        drawNeonRect(canvas, 0f, 0f, width, height, color, 4.2f * pulse)
    }

    private fun drawPortals(canvas: Canvas, engine: GameEngine) {
        engine.portals.forEachActive { _, portal ->
            val u = 1f - (portal.timer / portal.duration).coerceIn(0f, 1f)
            val r = (1f - u) * 58f + 12f
            val col = when {
                portal.enemyType == EnemyType.BOSS -> 0xFFFF2A85.toInt()
                portal.isHellhound -> 0xFFFF3322.toInt()
                else -> 0xFFAA44FF.toInt()
            }
            drawNeonCircle(canvas, portal.pos.x, portal.pos.y, r, col, 3.2f, 0.7f + u * 0.3f)
            strokePaint.color = col
            strokePaint.alpha = (190 * u).toInt().coerceIn(40, 225)
            strokePaint.strokeWidth = 2.6f
            val s = r * 0.65f
            canvas.drawLine(portal.pos.x - s, portal.pos.y - s, portal.pos.x + s, portal.pos.y + s, strokePaint)
            canvas.drawLine(portal.pos.x + s, portal.pos.y - s, portal.pos.x - s, portal.pos.y + s, strokePaint)
        }
    }

    private fun drawMines(canvas: Canvas, engine: GameEngine) {
        engine.mines.forEachActive { _, m ->
            val armed = m.armTimer <= 0f
            val pulse = if (armed) (0.5f + 0.5f * sin(engine.uiAnimTime * 14f)) else 0.25f
            val col = if (armed) 0xFFFF5522.toInt() else 0xFFFFCC33.toInt()
            strokePaint.color = col
            strokePaint.alpha = (42 + pulse * 55).toInt()
            strokePaint.strokeWidth = 2f
            canvas.drawCircle(m.pos.x, m.pos.y, m.blastRadius * 0.8f, strokePaint)
            drawNeonCircle(canvas, m.pos.x, m.pos.y, m.radius, col, 3.2f)
        }
    }

    private fun drawPickups(canvas: Canvas, engine: GameEngine) {
        engine.pickups.forEachActive { _, p ->
            val bob = sin(p.age * 6f) * 4f
            val alpha = if (p.life < 2.6f) (0.35f + 0.65f * sin(p.age * 20f)).coerceIn(0.2f, 1f) else 1f
            if (p.type.isZombiesDrop) {
                // Iconic glowing Zombies power-up aura + rotating octagon + floating label!
                val pulse = 0.8f + 0.25f * sin(p.age * 9f)
                drawNeonCircle(canvas, p.pos.x, p.pos.y + bob, 26f * pulse, p.type.color, 2.8f, alpha * 0.75f)
                canvas.save()
                canvas.translate(p.pos.x, p.pos.y + bob)
                canvas.rotate((p.age * 70f) % 360f)
                drawNeonPolygon(canvas, 6, 17f, p.type.color, 3.2f, alpha)
                canvas.restore()
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 18f
                textPaint.color = p.type.color
                textPaint.alpha = (alpha * 255).toInt()
                canvas.drawText(p.type.label, p.pos.x, p.pos.y + bob - 32f, textPaint)
                textPaint.alpha = 255
            } else {
                val r = if (p.type == PickupType.SCORE_GEM) 9.5f else 15f
                canvas.save()
                canvas.translate(p.pos.x, p.pos.y + bob)
                canvas.rotate((p.age * 90f) % 360f)
                drawNeonDiamond(canvas, 0f, 0f, r, p.type.color, 2.8f, alpha)
                canvas.restore()
            }
        }
    }

    private fun drawParticles(canvas: Canvas, engine: GameEngine) {
        engine.particles.forEachActive { _, p ->
            val u = (p.life / p.maxLife).coerceIn(0f, 1f)
            val a = (u * 255f).toInt().coerceIn(0, 255)
            when (p.kind) {
                ParticleKind.SPARK -> {
                    val r = p.size * u
                    fillPaint.color = p.color
                    fillPaint.alpha = (a * 0.36f).toInt()
                    canvas.drawCircle(p.pos.x, p.pos.y, r * 2.5f, fillPaint)
                    fillPaint.color = Color.WHITE
                    fillPaint.alpha = a
                    canvas.drawCircle(p.pos.x, p.pos.y, r, fillPaint)
                }
                ParticleKind.RING -> {
                    val radius = p.size + (p.endSize - p.size) * (1f - u)
                    drawNeonCircle(canvas, p.pos.x, p.pos.y, radius, p.color, 3.6f * u + 1f, u)
                }
                ParticleKind.SHARD -> {
                    val s = p.size * (0.4f + 0.6f * u)
                    val dx = cos(p.angle) * s
                    val dy = sin(p.angle) * s
                    strokePaint.color = p.color
                    strokePaint.alpha = a
                    strokePaint.strokeWidth = 3.2f
                    canvas.drawLine(p.pos.x - dx, p.pos.y - dy, p.pos.x + dx, p.pos.y + dy, strokePaint)
                }
                ParticleKind.GHOST -> {
                    canvas.save()
                    canvas.translate(p.pos.x, p.pos.y)
                    canvas.rotate(Math.toDegrees(p.angle.toDouble()).toFloat())
                    drawShipSilhouette(canvas, p.size, p.color, u * 0.55f)
                    canvas.restore()
                }
                ParticleKind.LIGHTNING -> {
                    drawLightningArc(canvas, p.pos.x, p.pos.y, p.endX, p.endY, p.color, p.size * u + 1f, u)
                }
            }
        }
    }

    private fun drawLightningArc(
        canvas: Canvas,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        color: Int,
        width: Float,
        alphaMult: Float
    ) {
        val segments = 5
        val dx = x2 - x1
        val dy = y2 - y1
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / len
        val ny = dx / len

        tmpPath.reset()
        tmpPath.moveTo(x1, y1)
        for (i in 1 until segments) {
            val f = i.toFloat() / segments
            val jitter = (rng.nextFloat() * 2f - 1f) * 24f
            tmpPath.lineTo(x1 + dx * f + nx * jitter, y1 + dy * f + ny * jitter)
        }
        tmpPath.lineTo(x2, y2)
        drawNeonPath(canvas, tmpPath, color, width, alphaMult)
    }

    private fun drawProjectiles(canvas: Canvas, engine: GameEngine) {
        engine.playerBullets.forEachActive { _, b ->
            if (b.explosionRadius > 0f && b.isWonder) {
                // Iconic Ray-Vector glowing energy ring!
                drawNeonCircle(canvas, b.pos.x, b.pos.y, b.radius * 1.15f, b.color, 3.0f)
                fillPaint.color = Color.WHITE
                fillPaint.alpha = 245
                canvas.drawCircle(b.pos.x, b.pos.y, b.radius * 0.45f, fillPaint)
            } else {
                // Glowing laser streak from prevPos to pos
                strokePaint.color = b.color
                strokePaint.alpha = if (b.isPackAPunched) 110 else 80
                strokePaint.strokeWidth = b.radius * (if (b.isPackAPunched) 3.1f else 2.5f)
                canvas.drawLine(b.prevPos.x, b.prevPos.y, b.pos.x, b.pos.y, strokePaint)

                strokePaint.alpha = 240
                strokePaint.strokeWidth = b.radius * 1.15f
                canvas.drawLine(b.prevPos.x, b.prevPos.y, b.pos.x, b.pos.y, strokePaint)

                fillPaint.color = Color.WHITE
                fillPaint.alpha = 255
                canvas.drawCircle(b.pos.x, b.pos.y, b.radius * 0.55f, fillPaint)
            }
        }

        engine.enemyBullets.forEachActive { _, b ->
            drawNeonCircle(canvas, b.pos.x, b.pos.y, b.radius, b.color, 3f)
            fillPaint.color = Color.WHITE
            fillPaint.alpha = 230
            canvas.drawCircle(b.pos.x, b.pos.y, b.radius * 0.45f, fillPaint)
        }
    }

    private fun drawEnemies(canvas: Canvas, engine: GameEngine) {
        engine.enemies.forEachActive { _, e ->
            val baseCol = if (e.hitFlash > 0.25f) Color.WHITE else engine.enemyColor(e.type)

            if (e.type == EnemyType.CHARGER && e.isTelegraphing) {
                strokePaint.color = 0xFFFF2244.toInt()
                strokePaint.alpha = 175
                strokePaint.strokeWidth = 3.2f
                canvas.drawLine(
                    e.pos.x, e.pos.y,
                    e.pos.x + cos(e.targetAngle) * 440f,
                    e.pos.y + sin(e.targetAngle) * 440f,
                    strokePaint
                )
            }

            canvas.save()
            canvas.translate(e.pos.x, e.pos.y)
            canvas.rotate(Math.toDegrees(e.angle.toDouble()).toFloat())

            when (e.type) {
                EnemyType.CHASER, EnemyType.MINI_CHASER -> {
                    drawNeonDiamond(canvas, 0f, 0f, e.radius, baseCol, 3f)
                }
                EnemyType.WANDERER -> {
                    drawNeonPolygon(canvas, 6, e.radius, baseCol, 3f)
                }
                EnemyType.SPLITTER -> {
                    drawNeonPolygon(canvas, 4, e.radius, baseCol, 3.4f)
                    drawNeonPolygon(canvas, 4, e.radius * 0.48f, Color.WHITE, 1.8f)
                }
                EnemyType.CHARGER -> {
                    tmpPath.reset()
                    tmpPath.moveTo(e.radius * 1.25f, 0f)
                    tmpPath.lineTo(-e.radius, -e.radius * 0.85f)
                    tmpPath.lineTo(-e.radius * 0.45f, 0f)
                    tmpPath.lineTo(-e.radius, e.radius * 0.85f)
                    tmpPath.close()
                    drawNeonPath(canvas, tmpPath, baseCol, 3.2f)
                }
                EnemyType.ORBITER -> {
                    drawNeonCircle(canvas, 0f, 0f, e.radius * 0.78f, baseCol, 3.2f)
                    drawNeonPolygon(canvas, 3, e.radius * 0.45f, Color.WHITE, 2f)
                }
                EnemyType.BOMBER -> {
                    drawNeonPolygon(canvas, 8, e.radius, baseCol, 3.2f)
                    val pulse = 0.55f + 0.45f * sin(e.age * 10f)
                    fillPaint.color = 0xFFFF3322.toInt()
                    fillPaint.alpha = (pulse * 220f).toInt()
                    canvas.drawCircle(0f, 0f, e.radius * 0.36f, fillPaint)
                }
                EnemyType.BRUTE -> {
                    drawNeonPolygon(canvas, 6, e.radius, baseCol, 4.4f)
                    drawNeonPolygon(canvas, 6, e.radius * 0.62f, 0xFFFFCC22.toInt(), 3.0f)
                    drawNeonCircle(canvas, 0f, 0f, e.radius * 0.28f, Color.WHITE, 2.5f)
                }
                EnemyType.PHANTOM -> {
                    drawNeonPolygon(canvas, 3, e.radius * 1.15f, baseCol, 3.0f, e.phaseBlinkAlpha)
                    drawNeonPolygon(canvas, 3, e.radius * 0.58f, 0xFFCC44FF.toInt(), 2.2f, e.phaseBlinkAlpha)
                }
                EnemyType.BOSS -> {
                    drawBossGeometry(canvas, e, baseCol)
                }
            }
            canvas.restore()

            // Mini HP bar above armored Brutes
            if (e.type == EnemyType.BRUTE && e.hp < e.maxHp) {
                val bw = 64f
                val bx = e.pos.x - bw * 0.5f
                val by = e.pos.y - e.radius - 16f
                fillPaint.color = Color.argb(140, 20, 10, 10)
                canvas.drawRect(bx, by, bx + bw, by + 7f, fillPaint)
                fillPaint.color = 0xFFFF6622.toInt()
                canvas.drawRect(bx, by, bx + bw * (e.hp / e.maxHp).coerceIn(0f, 1f), by + 7f, fillPaint)
            }

            // Orbiter directional frontal energy shield arc
            if (e.type == EnemyType.ORBITER) {
                val sr = e.radius + 9f
                tmpRect.set(e.pos.x - sr, e.pos.y - sr, e.pos.x + sr, e.pos.y + sr)
                val startDeg = Math.toDegrees(e.shieldAngle.toDouble()).toFloat() - 55f
                strokePaint.color = 0xFF66EEFF.toInt()
                strokePaint.alpha = 95
                strokePaint.strokeWidth = 10f
                canvas.drawArc(tmpRect, startDeg, 110f, false, strokePaint)
                strokePaint.color = Color.WHITE
                strokePaint.alpha = 240
                strokePaint.strokeWidth = 3.5f
                canvas.drawArc(tmpRect, startDeg, 110f, false, strokePaint)
            }
        }
    }

    private fun drawBossGeometry(canvas: Canvas, boss: Enemy, col: Int) {
        when (boss.bossVariant % 3) {
            0 -> {
                drawNeonPolygon(canvas, 6, boss.radius, col, 4.8f)
                canvas.save()
                canvas.rotate(-Math.toDegrees(boss.angle.toDouble()).toFloat() * 1.8f)
                drawNeonPolygon(canvas, 3, boss.radius * 0.72f, 0xFFFFAA00.toInt(), 3.6f)
                canvas.restore()
                drawNeonCircle(canvas, 0f, 0f, boss.radius * 0.30f, Color.WHITE, 3.2f)
            }
            1 -> {
                drawNeonPolygon(canvas, 8, boss.radius, 0xFF39FF14.toInt(), 4.8f)
                canvas.save()
                canvas.rotate(-Math.toDegrees(boss.angle.toDouble()).toFloat() * 1.5f)
                drawNeonPolygon(canvas, 4, boss.radius * 0.72f, col, 3.8f)
                canvas.restore()
                drawNeonCircle(canvas, 0f, 0f, boss.radius * 0.34f, 0xFFFFEE22.toInt(), 3.4f)
            }
            else -> {
                drawNeonPolygon(canvas, 5, boss.radius * 1.05f, 0xFFAA44FF.toInt(), 4.8f)
                canvas.save()
                canvas.rotate(-Math.toDegrees(boss.angle.toDouble()).toFloat() * 2.2f)
                drawNeonPolygon(canvas, 5, boss.radius * 0.68f, col, 3.8f)
                canvas.restore()
                drawNeonDiamond(canvas, 0f, 0f, boss.radius * 0.35f, Color.WHITE, 3.2f)
            }
        }
    }

    private fun drawPlayer(canvas: Canvas, engine: GameEngine) {
        val p = engine.player
        val trailCol = when {
            p.instaKillTimer > 0f -> 0xFF39FF14.toInt()
            p.overdriveTimer > 0f -> 0xFFFF44F0.toInt()
            p.activeWeapon.packAPunched -> p.activeWeapon.activeColor
            else -> 0xFF00F0FF.toInt()
        }

        // Neon motion ribbon trail
        if (p.trailCount >= 2) {
            val size = p.trailX.size
            for (i in 0 until p.trailCount - 1) {
                val i1 = (p.trailHead - p.trailCount + i + size) % size
                val i2 = (i1 + 1) % size
                val frac = (i + 1f) / p.trailCount
                strokePaint.color = trailCol
                strokePaint.alpha = (frac * (155f + engine.feverGlow * 70f)).toInt().coerceIn(0, 255)
                strokePaint.strokeWidth = frac * (11f + engine.feverGlow * 4f)
                canvas.drawLine(p.trailX[i1], p.trailY[i1], p.trailX[i2], p.trailY[i2], strokePaint)
            }
        }

        // Shield aura ring
        if (p.shield > 0) {
            val pulse = 0.75f + 0.25f * sin(engine.uiAnimTime * 5f)
            drawNeonCircle(canvas, p.pos.x, p.pos.y, p.radius + 11f, 0xFF44AAFF.toInt(), 2.4f, pulse * 0.75f)
        }

        val blinkAlpha = if (p.invulnTimer > 0f && !p.isDashing) {
            if (((engine.uiAnimTime * 20f).toInt() % 2) == 0) 0.45f else 1f
        } else 1f

        val shipCol = when {
            p.hurtFlash > 0.2f -> 0xFFFF3355.toInt()
            p.instaKillTimer > 0f -> 0xFF39FF14.toInt()
            p.overdriveTimer > 0f -> 0xFFFF44F0.toInt()
            p.activeWeapon.packAPunched -> p.activeWeapon.activeColor
            else -> 0xFF00F0FF.toInt()
        }

        canvas.save()
        canvas.translate(p.pos.x, p.pos.y)
        canvas.rotate(Math.toDegrees(p.aimAngle.toDouble()).toFloat())
        // Muzzle flash cone for crisp weapon feedback
        if (p.muzzleFlashTimer > 0f) {
            val u = p.muzzleFlashTimer / 0.055f
            fillPaint.color = p.activeWeapon.activeColor
            fillPaint.alpha = (u * 190f).toInt()
            canvas.drawCircle(p.radius + 14f, 0f, 15f * u, fillPaint)
            fillPaint.color = Color.WHITE
            fillPaint.alpha = (u * 240f).toInt()
            canvas.drawCircle(p.radius + 12f, 0f, 7f * u, fillPaint)
        }
        drawShipSilhouette(canvas, p.radius, shipCol, blinkAlpha)
        canvas.restore()
    }

    private fun drawShipSilhouette(canvas: Canvas, r: Float, color: Int, alpha: Float) {
        tmpPath.reset()
        tmpPath.moveTo(r * 1.25f, 0f)
        tmpPath.lineTo(-r * 0.9f, -r * 0.85f)
        tmpPath.lineTo(-r * 0.45f, 0f)
        tmpPath.lineTo(-r * 0.9f, r * 0.85f)
        tmpPath.close()
        drawNeonPath(canvas, tmpPath, color, 3.6f, alpha)
    }

    private fun drawHitMarker(canvas: Canvas, engine: GameEngine) {
        if (engine.hitMarkerTimer <= 0f) return
        val u = (engine.hitMarkerTimer / 0.13f).coerceIn(0f, 1f)
        val col = if (engine.hitMarkerKill) 0xFFFFD500.toInt() else Color.WHITE
        val inner = 6f
        val outer = if (engine.hitMarkerKill) 19f else 13f
        strokePaint.color = col
        strokePaint.alpha = (u * 255).toInt()
        strokePaint.strokeWidth = if (engine.hitMarkerKill) 3.8f else 2.6f
        val x = engine.hitMarkerX
        val y = engine.hitMarkerY
        canvas.drawLine(x - outer, y - outer, x - inner, y - inner, strokePaint)
        canvas.drawLine(x + outer, y - outer, x + inner, y - inner, strokePaint)
        canvas.drawLine(x - outer, y + outer, x - inner, y + inner, strokePaint)
        canvas.drawLine(x + outer, y + outer, x + inner, y + inner, strokePaint)
    }

    private fun drawFloatTexts(canvas: Canvas, engine: GameEngine) {
        engine.floatTexts.forEachActive { _, ft ->
            val u = (ft.life / ft.maxLife).coerceIn(0f, 1f)
            textPaint.textSize = 24f * ft.scale
            textPaint.color = ft.color
            textPaint.alpha = (u * 255f).toInt()
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(ft.text, ft.pos.x, ft.pos.y, textPaint)
        }
        textPaint.alpha = 255
    }

    // =========================================================================
    // LAYERED NEON PRIMITIVES (Fast GPU Glow without BlurMaskFilter stalls)
    // =========================================================================
    private fun drawNeonPath(canvas: Canvas, path: Path, color: Int, coreWidth: Float, alphaMult: Float = 1f) {
        strokePaint.color = color
        strokePaint.alpha = (62 * alphaMult).toInt().coerceIn(0, 255)
        strokePaint.strokeWidth = coreWidth * 3.6f
        canvas.drawPath(path, strokePaint)

        strokePaint.alpha = (165 * alphaMult).toInt().coerceIn(0, 255)
        strokePaint.strokeWidth = coreWidth * 1.8f
        canvas.drawPath(path, strokePaint)

        strokePaint.color = Color.WHITE
        strokePaint.alpha = (240 * alphaMult).toInt().coerceIn(0, 255)
        strokePaint.strokeWidth = coreWidth * 0.7f
        canvas.drawPath(path, strokePaint)
    }

    private fun drawNeonCircle(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int, coreWidth: Float, alphaMult: Float = 1f) {
        strokePaint.color = color
        strokePaint.alpha = (58 * alphaMult).toInt().coerceIn(0, 255)
        strokePaint.strokeWidth = coreWidth * 3.5f
        canvas.drawCircle(cx, cy, r, strokePaint)

        strokePaint.alpha = (175 * alphaMult).toInt().coerceIn(0, 255)
        strokePaint.strokeWidth = coreWidth * 1.6f
        canvas.drawCircle(cx, cy, r, strokePaint)

        strokePaint.color = Color.WHITE
        strokePaint.alpha = (235 * alphaMult).toInt().coerceIn(0, 255)
        strokePaint.strokeWidth = coreWidth * 0.65f
        canvas.drawCircle(cx, cy, r, strokePaint)
    }

    private fun drawNeonDiamond(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int, coreWidth: Float, alphaMult: Float = 1f) {
        tmpPath.reset()
        tmpPath.moveTo(cx, cy - r)
        tmpPath.lineTo(cx + r, cy)
        tmpPath.lineTo(cx, cy + r)
        tmpPath.lineTo(cx - r, cy)
        tmpPath.close()
        drawNeonPath(canvas, tmpPath, color, coreWidth, alphaMult)
    }

    private fun drawNeonPolygon(canvas: Canvas, sides: Int, r: Float, color: Int, coreWidth: Float, alphaMult: Float = 1f) {
        tmpPath.reset()
        for (i in 0 until sides) {
            val a = (i.toFloat() / sides) * 2f * PI.toFloat()
            val x = cos(a) * r
            val y = sin(a) * r
            if (i == 0) tmpPath.moveTo(x, y) else tmpPath.lineTo(x, y)
        }
        tmpPath.close()
        drawNeonPath(canvas, tmpPath, color, coreWidth, alphaMult)
    }

    private fun drawNeonRect(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int, coreWidth: Float) {
        strokePaint.color = color
        strokePaint.alpha = 60
        strokePaint.strokeWidth = coreWidth * 3.8f
        canvas.drawRect(l, t, r, b, strokePaint)
        strokePaint.alpha = 200
        strokePaint.strokeWidth = coreWidth * 1.4f
        canvas.drawRect(l, t, r, b, strokePaint)
        strokePaint.color = Color.WHITE
        strokePaint.alpha = 235
        strokePaint.strokeWidth = coreWidth * 0.55f
        canvas.drawRect(l, t, r, b, strokePaint)
    }

    // =========================================================================
    // OFF-SCREEN ENEMY POINTERS (Never hunt for the last zombie!)
    // =========================================================================
    private fun drawOffscreenEnemyPointers(canvas: Canvas, engine: GameEngine) {
        val showAll = engine.enemies.activeCount in 1..6
        val pad = 54f
        engine.enemies.forEachActive { _, e ->
            if (!showAll && e.type != EnemyType.BOSS) return@forEachActive
            val dx = e.pos.x - engine.camPos.x
            val dy = e.pos.y - engine.camPos.y
            val dist = hypot(dx, dy)
            if (dist < 480f) return@forEachActive
            val ang = atan2(dy, dx)
            val rx = screenW * 0.5f - pad
            val ry = screenH * 0.5f - pad
            val px = (screenW * 0.5f + cos(ang) * rx).coerceIn(pad, screenW - pad)
            val py = (screenH * 0.5f + sin(ang) * ry).coerceIn(pad, screenH - pad)
            val col = if (e.type == EnemyType.BOSS) 0xFFFF2A85.toInt() else 0xFFFF5544.toInt()

            canvas.save()
            canvas.translate(px, py)
            canvas.rotate(Math.toDegrees(ang.toDouble()).toFloat())
            tmpPath.reset()
            tmpPath.moveTo(16f, 0f)
            tmpPath.lineTo(-10f, -10f)
            tmpPath.lineTo(-10f, 10f)
            tmpPath.close()
            drawNeonPath(canvas, tmpPath, col, 2.5f)
            canvas.restore()
        }
    }

    // =========================================================================
    // ZOMBIES HUD + MINIMAP + PERK BADGES + CONTEXTUAL INTERACT + VIRTUAL STICKS
    // =========================================================================
    private fun drawGameplayHud(canvas: Canvas, engine: GameEngine) {
        val margin = screenH * 0.036f
        val hudScale = (screenH / 1080f).coerceIn(0.65f, 1.35f)

        // Top-Left: Zombies Essence ($), Score, Combo Multiplier, Lives & Shields
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = 46f * hudScale
        textPaint.color = if (engine.player.doublePointsTimer > 0f) 0xFFFFEE44.toInt() else 0xFFFFD500.toInt()
        val essenceLabel = if (engine.player.doublePointsTimer > 0f) {
            "⚡ ${engine.player.essence} PTS (x2)"
        } else {
            "⚡ ${engine.player.essence} PTS"
        }
        canvas.drawText(essenceLabel, margin, margin + 40f * hudScale, textPaint)

        textPaint.textSize = 21f * hudScale
        textPaint.color = 0xFFBBD4EE.toInt()
        canvas.drawText("SCORE ${String.format("%07d", engine.score)}", margin, margin + 68f * hudScale, textPaint)

        if (engine.combo.streak > 0) {
            textPaint.textSize = 24f * hudScale
            textPaint.color = 0xFFFFAA22.toInt()
            canvas.drawText("COMBO x${engine.combo.multiplier} (${engine.combo.streak})", margin, margin + 98f * hudScale, textPaint)
            val barW = 200f * hudScale
            val barY = margin + 106f * hudScale
            fillPaint.color = Color.argb(90, 255, 255, 255)
            canvas.drawRect(margin, barY, margin + barW, barY + 6f * hudScale, fillPaint)
            fillPaint.color = 0xFFFFD500.toInt()
            canvas.drawRect(margin, barY, margin + barW * engine.combo.timerProgress, barY + 6f * hudScale, fillPaint)
        }

        // Lives (magenta diamonds) & Shields (cyan circles)
        val pipY = margin + 138f * hudScale
        var pipX = margin + 12f * hudScale
        for (i in 0 until engine.player.lives) {
            drawNeonDiamond(canvas, pipX, pipY, 10.5f * hudScale, 0xFFFF2A85.toInt(), 2.2f)
            pipX += 28f * hudScale
        }
        pipX += 12f * hudScale
        for (i in 0 until engine.player.maxShield) {
            val active = i < engine.player.shield
            drawNeonCircle(canvas, pipX, pipY, 9.5f * hudScale, if (active) 0xFF44AAFF.toInt() else 0xFF334466.toInt(), 2f, if (active) 1f else 0.4f)
            pipX += 26f * hudScale
        }

        // Top-Center: Zombies Round Badge / Boss Health Bar + Current Zone & Power Indicator
        val boss = engine.activeBoss
        if (boss != null) {
            val bw = screenW * 0.38f
            val bh = 22f * hudScale
            val bx = (screenW - bw) * 0.5f
            val by = margin + 30f * hudScale
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 23f * hudScale
            textPaint.color = 0xFFFF2A85.toInt()
            canvas.drawText("JEFE // ${boss.bossTitle()}", screenW * 0.5f, by - 8f * hudScale, textPaint)
            fillPaint.color = Color.argb(130, 30, 8, 22)
            canvas.drawRect(bx, by, bx + bw, by + bh, fillPaint)
            val hpFrac = (boss.hp / boss.maxHp).coerceIn(0f, 1f)
            fillPaint.color = 0xFFFF2A85.toInt()
            canvas.drawRect(bx, by, bx + bw * hpFrac, by + bh, fillPaint)
            drawNeonRect(canvas, bx, by, bx + bw, by + bh, 0xFFFF2A85.toInt(), 2f)
        } else {
            val remEnemies = engine.enemies.activeCount + engine.portals.activeCount + engine.waveDirector.budgetRemaining
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 34f * hudScale
            textPaint.color = if (engine.waveDirector.currentPlan.isHellhoundWave) 0xFFFF3322.toInt() else 0xFFFF2A66.toInt()
            canvas.drawText("RONDA ${String.format("%02d", engine.waveDirector.currentWave)}", screenW * 0.5f, margin + 36f * hudScale, textPaint)

            textPaint.textSize = 19f * hudScale
            textPaint.color = 0xFF99CCEE.toInt()
            val zoneName = engine.map.currentZoneName(engine.player.pos.x, engine.player.pos.y)
            val pwrTag = if (engine.map.powerOn) "⚡ ON" else "⚡ OFF"
            canvas.drawText("$zoneName  •  $pwrTag  •  HOSTILES: $remEnemies", screenW * 0.5f, margin + 62f * hudScale, textPaint)
        }

        // Active temporary Zombies Power-Up Pills
        var pPillY = margin + 90f * hudScale
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 21f * hudScale
        if (engine.player.instaKillTimer > 0f) {
            textPaint.color = 0xFF39FF14.toInt()
            canvas.drawText("☠ INSTA-KILL ${String.format("%.1fs", engine.player.instaKillTimer)}", screenW * 0.5f, pPillY, textPaint)
            pPillY += 26f * hudScale
        }
        if (engine.player.doublePointsTimer > 0f) {
            textPaint.color = 0xFFFFD700.toInt()
            canvas.drawText("★ DOBLE PUNTOS x2 ${String.format("%.1fs", engine.player.doublePointsTimer)}", screenW * 0.5f, pPillY, textPaint)
            pPillY += 26f * hudScale
        }
        if (engine.player.rapidFireTimer > 0f) {
            textPaint.color = 0xFFFFD500.toInt()
            canvas.drawText("CADENCIA TURBO ${String.format("%.1fs", engine.player.rapidFireTimer)}", screenW * 0.5f, pPillY, textPaint)
            pPillY += 26f * hudScale
        }
        if (engine.player.tripleShotTimer > 0f) {
            textPaint.color = 0xFF00E5FF.toInt()
            canvas.drawText("DISPARO TRIPLE ${String.format("%.1fs", engine.player.tripleShotTimer)}", screenW * 0.5f, pPillY, textPaint)
            pPillY += 26f * hudScale
        }
        if (engine.player.overdriveTimer > 0f) {
            textPaint.color = 0xFFFF44F0.toInt()
            canvas.drawText("OVERDRIVE ${String.format("%.1fs", engine.player.overdriveTimer)}", screenW * 0.5f, pPillY, textPaint)
        }

        // Dramatic Wave Transition Banner
        if (engine.waveBannerTimer > 0f) {
            val a = (engine.waveBannerTimer / 0.65f).coerceIn(0f, 1f)
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 58f * hudScale
            textPaint.color = Color.WHITE
            textPaint.alpha = (a * 255).toInt()
            canvas.drawText(engine.waveBannerText, screenW * 0.5f, screenH * 0.28f, textPaint)
            textPaint.textSize = 24f * hudScale
            textPaint.color = engine.waveBannerAccent
            textPaint.alpha = (a * 235).toInt()
            canvas.drawText(engine.waveBannerSub, screenW * 0.5f, screenH * 0.28f + 40f * hudScale, textPaint)
            textPaint.alpha = 255
        }

        // Zombies Power-Up / Purchase / Power-On Event Banner
        if (engine.powerUpBannerTimer > 0f) {
            val a = (engine.powerUpBannerTimer / 0.55f).coerceIn(0f, 1f)
            val yPos = if (engine.waveBannerTimer > 0f) screenH * 0.42f else screenH * 0.30f
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 44f * hudScale
            textPaint.color = engine.powerUpBannerColor
            textPaint.alpha = (a * 255).toInt()
            canvas.drawText(engine.powerUpBannerText, screenW * 0.5f, yPos, textPaint)
            textPaint.textSize = 22f * hudScale
            textPaint.color = Color.WHITE
            textPaint.alpha = (a * 230).toInt()
            canvas.drawText(engine.powerUpBannerSub, screenW * 0.5f, yPos + 34f * hudScale, textPaint)
            textPaint.alpha = 255
        }

        // Top-Right Tactical Minimap + Pause Button
        drawTacticalMinimap(canvas, engine)
        drawHudButton(canvas, engine.touch.pauseBtnRect, "||", 0xFF00F0FF.toInt(), 1f, false)

        // Bottom-Left: Owned Perk-a-Core Emblems (CoD Zombies style!)
        drawPerkBadges(canvas, engine, margin, hudScale)

        // Bottom-Right: Dash, EMP Bomb, and Active Weapon / Swap Pill
        val dashProg = engine.player.dashCooldown.progress
        drawHudButton(canvas, engine.touch.dashBtnRect, "DASH", 0xFF00F0FF.toInt(), dashProg, engine.touch.dashPressedVisual)

        val hasBomb = engine.player.bombs > 0
        drawHudButton(
            canvas,
            engine.touch.bombBtnRect,
            "EMP:${engine.player.bombs}",
            if (hasBomb) 0xFFFF5533.toInt() else 0xFF444455.toInt(),
            if (hasBomb) 1f else 0.25f,
            engine.touch.bombPressedVisual
        )

        drawWeaponPill(canvas, engine, hudScale)

        // Bottom-Center Contextual Interact Button (only visible near doors/stations)
        val act = engine.nearbyAction
        if (act != null) {
            drawContextualInteractButton(canvas, engine, act, hudScale)
        }

        // Virtual Twin-Sticks
        val t = engine.touch
        if (t.leftPointerId != -1) {
            drawVirtualStick(canvas, t.leftOriginX, t.leftOriginY, t.leftKnobX, t.leftKnobY, t.stickRadius, 0xFF00F0FF.toInt())
        }
        if (t.rightPointerId != -1) {
            drawVirtualStick(canvas, t.rightOriginX, t.rightOriginY, t.rightKnobX, t.rightKnobY, t.stickRadius, 0xFFFF2A85.toInt())
        }
    }

    private fun drawTacticalMinimap(canvas: Canvas, engine: GameEngine) {
        val r = minimapRect
        val m = engine.map
        val sx = r.width() / m.width
        val sy = r.height() / m.height

        fillPaint.color = Color.argb(175, 5, 9, 18)
        canvas.drawRoundRect(r, 10f, 10f, fillPaint)

        // Locked zones shaded darker
        for (z in m.zones) {
            if (!m.isZoneUnlocked(z.id)) {
                fillPaint.color = Color.argb(115, 25, 16, 12)
                canvas.drawRect(r.left + z.x * sx, r.top + z.y * sy, r.left + (z.x + z.w) * sx, r.top + (z.y + z.h) * sy, fillPaint)
            }
        }

        // Walls
        fillPaint.color = m.mapId.primaryColor
        fillPaint.alpha = 155
        for (i in 0 until m.walls.size) {
            val w = m.walls[i]
            canvas.drawRect(
                r.left + w.x * sx, r.top + w.y * sy,
                r.left + (w.x + w.w) * sx, r.top + (w.y + w.h) * sy,
                fillPaint
            )
        }

        // Closed doors (amber bars)
        fillPaint.color = 0xFFFFAA22.toInt()
        fillPaint.alpha = 230
        for (d in m.doors) {
            if (!d.isOpen) {
                canvas.drawRect(
                    r.left + d.x * sx, r.top + d.y * sy,
                    r.left + (d.x + d.w) * sx, r.top + (d.y + d.h) * sy,
                    fillPaint
                )
            }
        }

        // Key stations (Power = yellow, Box = gold, PaP = purple)
        for (st in m.interactables) {
            val dotCol = when (st.kind) {
                InteractableKind.POWER_SWITCH -> if (m.powerOn) 0xFF39FF14.toInt() else 0xFFFFEE22.toInt()
                InteractableKind.MYSTERY_BOX -> 0xFFFFD500.toInt()
                InteractableKind.PACK_A_PUNCH -> 0xFFDD44FF.toInt()
                InteractableKind.TELEPORTER -> 0xFF33FFCC.toInt()
                else -> continue
            }
            fillPaint.color = dotCol
            fillPaint.alpha = 240
            canvas.drawCircle(r.left + st.x * sx, r.top + st.y * sy, 3.6f, fillPaint)
        }

        // Enemies (red blips) + Boss (larger magenta pulse)
        engine.enemies.forEachActive { _, e ->
            fillPaint.color = if (e.type == EnemyType.BOSS) 0xFFFF2A85.toInt() else 0xFFFF4444.toInt()
            fillPaint.alpha = 235
            val rad = if (e.type == EnemyType.BOSS) 5.2f else 2.2f
            canvas.drawCircle(r.left + e.pos.x * sx, r.top + e.pos.y * sy, rad, fillPaint)
        }

        // Player blip (bright cyan/white)
        fillPaint.color = 0xFF00F0FF.toInt()
        fillPaint.alpha = 255
        canvas.drawCircle(r.left + engine.player.pos.x * sx, r.top + engine.player.pos.y * sy, 4.2f, fillPaint)

        // Frame border
        strokePaint.color = m.mapId.primaryColor
        strokePaint.alpha = 180
        strokePaint.strokeWidth = 2.2f
        canvas.drawRoundRect(r, 10f, 10f, strokePaint)
    }

    private fun drawPerkBadges(canvas: Canvas, engine: GameEngine, margin: Float, s: Float) {
        val badgeR = 24f * s
        var cx = margin + badgeR
        val cy = screenH - margin - badgeR
        for (perk in PerkType.entries) {
            if (!engine.player.hasPerk(perk)) continue
            fillPaint.color = Color.argb(170, 12, 16, 28)
            canvas.drawCircle(cx, cy, badgeR, fillPaint)
            canvas.save()
            canvas.translate(cx, cy)
            drawNeonPolygon(canvas, 6, badgeR, perk.color, 2.4f)
            canvas.restore()
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 15f * s
            textPaint.color = Color.WHITE
            canvas.drawText(perk.shortCode, cx, cy + 5.5f * s, textPaint)
            cx += badgeR * 2.4f
        }
    }

    private fun drawWeaponPill(canvas: Canvas, engine: GameEngine, s: Float) {
        val r = engine.touch.swapWeaponBtnRect
        val slot = engine.player.activeWeapon
        val col = slot.activeColor
        fillPaint.color = Color.argb(if (engine.touch.swapPressedVisual) 145 else 90, 10, 14, 28)
        canvas.drawRoundRect(r, 14f, 14f, fillPaint)
        strokePaint.color = col
        strokePaint.alpha = 220
        strokePaint.strokeWidth = if (slot.packAPunched) 3.8f else 2.5f
        canvas.drawRoundRect(r, 14f, 14f, strokePaint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 17f * s
        textPaint.color = col
        val prefix = if (slot.packAPunched) "★ " else ""
        canvas.drawText("$prefix${slot.activeName}", r.centerX(), r.centerY() - 2f * s, textPaint)

        textPaint.textSize = 13.5f * s
        textPaint.color = 0xFFCCDDEE.toInt()
        val hint = if (engine.player.hasSecondaryWeapon) {
            val other = engine.player.weapons[1 - engine.player.activeWeaponIndex]
            if (engine.gamepad.connected) "[Y] CAMBIAR: ${other.activeName}" else "⇄ ${other.activeName}"
        } else {
            slot.id.category
        }
        canvas.drawText(hint, r.centerX(), r.centerY() + 19f * s, textPaint)
    }

    private fun drawContextualInteractButton(
        canvas: Canvas,
        engine: GameEngine,
        action: com.vectorfall.game.maps.NearbyAction,
        s: Float
    ) {
        val r = engine.touch.interactBtnRect
        val pulse = 0.72f + 0.28f * sin(engine.uiAnimTime * 9f)
        val col = if (action.available) action.color else 0xFF778899.toInt()
        fillPaint.color = Color.argb(if (engine.touch.interactPressedVisual) 190 else 145, 10, 14, 28)
        canvas.drawRoundRect(r, 18f, 18f, fillPaint)

        strokePaint.color = col
        strokePaint.alpha = if (action.available) (180 + pulse * 75).toInt().coerceIn(0, 255) else 120
        strokePaint.strokeWidth = if (action.available) 4.2f else 2.4f
        canvas.drawRoundRect(r, 18f, 18f, strokePaint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 22f * s
        textPaint.color = Color.WHITE
        val padHint = if (engine.gamepad.connected) "[X] " else ""
        canvas.drawText("$padHint${action.label}", r.centerX(), r.centerY() - 4f * s, textPaint)
        textPaint.textSize = 18f * s
        textPaint.color = col
        canvas.drawText(action.subLabel, r.centerX(), r.centerY() + 23f * s, textPaint)
    }

    private fun drawVirtualStick(canvas: Canvas, ox: Float, oy: Float, kx: Float, ky: Float, r: Float, color: Int) {
        strokePaint.color = color
        strokePaint.alpha = 95
        strokePaint.strokeWidth = 3.5f
        canvas.drawCircle(ox, oy, r, strokePaint)

        fillPaint.color = color
        fillPaint.alpha = 95
        canvas.drawCircle(kx, ky, r * 0.38f, fillPaint)
        strokePaint.color = Color.WHITE
        strokePaint.alpha = 180
        strokePaint.strokeWidth = 2.5f
        canvas.drawCircle(kx, ky, r * 0.38f, strokePaint)
    }

    private fun drawHudButton(canvas: Canvas, rect: RectF, label: String, color: Int, readiness: Float, pressed: Boolean) {
        val cx = rect.centerX()
        val cy = rect.centerY()
        val r = rect.width() * 0.48f

        fillPaint.color = Color.argb(if (pressed) 135 else 80, Color.red(color), Color.green(color), Color.blue(color))
        canvas.drawCircle(cx, cy, r, fillPaint)

        strokePaint.color = color
        strokePaint.alpha = 70
        strokePaint.strokeWidth = 4f
        canvas.drawCircle(cx, cy, r, strokePaint)

        if (readiness > 0.01f) {
            strokePaint.color = color
            strokePaint.alpha = 230
            strokePaint.strokeWidth = 5f
            canvas.drawArc(rect, -90f, 360f * readiness, false, strokePaint)
        }

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = rect.height() * 0.27f
        textPaint.color = Color.WHITE
        canvas.drawText(label, cx, cy + textPaint.textSize * 0.35f, textPaint)
    }

    // =========================================================================
    // MENUS & OVERLAYS (Main Menu, Map Select, How-To-Play, Pause, Upgrades, Settings, GameOver)
    // =========================================================================
    private fun drawMainMenu(canvas: Canvas, engine: GameEngine) {
        val cx = screenW * 0.5f
        val scale = (screenH / 1080f).coerceIn(0.65f, 1.35f)
        val pulse = sin(engine.uiAnimTime * 3.2f) * 6f

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 112f * scale
        textPaint.color = 0x66FF2A85
        canvas.drawText("VECTORFALL", cx + 4f, screenH * 0.26f + 4f + pulse, textPaint)
        textPaint.color = 0xFF00F0FF.toInt()
        canvas.drawText("VECTORFALL", cx, screenH * 0.26f + pulse, textPaint)

        textPaint.textSize = 27f * scale
        textPaint.color = 0xFFFF3366.toInt()
        canvas.drawText("MODO ZOMBIES // TWIN-STICK NEON ARCADE", cx, screenH * 0.335f, textPaint)

        textPaint.textSize = 23f * scale
        textPaint.color = 0xFFFFD500.toInt()
        canvas.drawText(
            "RÉCORD: ${engine.careerStats.highScore}   |   MEJOR RONDA: ${engine.careerStats.bestWave}   |   MEJOR COMBO: ${engine.careerStats.bestCombo}",
            cx, screenH * 0.415f, textPaint
        )

        drawNeonButton(canvas, menuPlayRect, "ELEGIR MAPA Y JUGAR", 0xFF00F0FF.toInt(), engine.menuFocusIndex == 0)
        drawNeonButton(canvas, menuHowToRect, "CÓMO JUGAR", 0xFF00FFAA.toInt(), engine.menuFocusIndex == 1)
        drawNeonButton(canvas, menuSettingsRect, "AJUSTES", 0xFFFF2A85.toInt(), engine.menuFocusIndex == 2)

        if (engine.gamepad.connected) {
            textPaint.textSize = 20f * scale
            textPaint.color = 0xFF88FFAA.toInt()
            canvas.drawText("MANDO DETECTADO • D-PAD / STICK + A", cx, screenH * 0.955f, textPaint)
        }
    }

    private fun drawMapSelect(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val cx = screenW * 0.5f
        val s = (screenH / 1080f).coerceIn(0.65f, 1.35f)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 52f * s
        textPaint.color = 0xFF00F0FF.toInt()
        canvas.drawText("SELECCIONA SECTOR ZOMBIES", cx, screenH * 0.12f, textPaint)
        textPaint.textSize = 23f * s
        textPaint.color = 0xFFAADDEE.toInt()
        canvas.drawText("CADA MAPA TIENE SU PROPIO DISEÑO, TRAMPAS Y BANDA SONORA", cx, screenH * 0.175f, textPaint)

        val maps = MapId.entries
        for (i in maps.indices) {
            val mapId = maps[i]
            val r = mapCardRects[i]
            val focused = engine.menuFocusIndex == i
            val col = mapId.primaryColor

            fillPaint.color = Color.argb(if (focused) 220 else 175, 10, 14, 26)
            canvas.drawRoundRect(r, 20f, 20f, fillPaint)
            strokePaint.color = col
            strokePaint.alpha = if (focused) 255 else 160
            strokePaint.strokeWidth = if (focused) 5f else 2.8f
            canvas.drawRoundRect(r, 20f, 20f, strokePaint)

            // Difficulty badge
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 19f * s
            textPaint.color = mapId.accentColor
            canvas.drawText("[ ${mapId.difficulty} ]", r.centerX(), r.top + 38f * s, textPaint)

            // Map Title
            textPaint.textSize = 28f * s
            textPaint.color = Color.WHITE
            canvas.drawText(mapId.title, r.centerX(), r.top + 76f * s, textPaint)

            // Schematic mini preview of the map layout
            val prevMargin = 26f * s
            tmpRect.set(r.left + prevMargin, r.top + 96f * s, r.right - prevMargin, r.top + 235f * s)
            drawMapCardSchematic(canvas, tmpRect, i, col, mapId.accentColor)

            // Description
            textPaint.textSize = 19.5f * s
            textPaint.color = 0xFFCCE2FF.toInt()
            drawWrappedCenterText(canvas, mapId.subtitle, r.centerX(), tmpRect.bottom + 36f * s, r.width() - 36f, 26f * s)

            // Best round on this map
            val bestW = engine.careerStats.bestWaveForMap(i)
            textPaint.textSize = 20f * s
            textPaint.color = 0xFFFFD500.toInt()
            canvas.drawText("MEJOR RONDA: $bestW", r.centerX(), r.bottom - 58f * s, textPaint)

            textPaint.textSize = 19f * s
            textPaint.color = col
            canvas.drawText("[ TOCAR PARA DESPLEGAR ]", r.centerX(), r.bottom - 24f * s, textPaint)
        }

        drawNeonButton(canvas, backBtnRect, "VOLVER", 0xFFFF2A85.toInt(), false)
    }

    private fun drawMapCardSchematic(canvas: Canvas, box: RectF, mapIdx: Int, primary: Int, accent: Int) {
        fillPaint.color = Color.argb(190, 4, 8, 16)
        canvas.drawRoundRect(box, 10f, 10f, fillPaint)
        strokePaint.color = primary
        strokePaint.alpha = 180
        strokePaint.strokeWidth = 2.2f
        canvas.drawRoundRect(box, 10f, 10f, strokePaint)

        val l = box.left
        val t = box.top
        val w = box.width()
        val h = box.height()
        strokePaint.color = primary
        strokePaint.alpha = 210
        strokePaint.strokeWidth = 2.5f

        when (mapIdx) {
            0 -> {
                // Bunker Neon: 4 wings
                canvas.drawLine(l + w * 0.38f, t, l + w * 0.38f, t + h, strokePaint)
                canvas.drawLine(l + w * 0.72f, t, l + w * 0.72f, t + h, strokePaint)
                canvas.drawLine(l + w * 0.38f, t + h * 0.5f, l + w * 0.72f, t + h * 0.5f, strokePaint)
            }
            1 -> {
                // Hyperion: Central core ring
                canvas.drawLine(l + w * 0.30f, t, l + w * 0.30f, t + h, strokePaint)
                canvas.drawLine(l + w * 0.70f, t, l + w * 0.70f, t + h, strokePaint)
                canvas.drawRect(l + w * 0.30f, t + h * 0.30f, l + w * 0.70f, t + h * 0.70f, strokePaint)
            }
            else -> {
                // Vector Catacombs: Cross Crypt
                canvas.drawLine(l + w * 0.32f, t, l + w * 0.32f, t + h, strokePaint)
                canvas.drawLine(l + w * 0.68f, t, l + w * 0.68f, t + h, strokePaint)
                canvas.drawLine(l + w * 0.32f, t + h * 0.28f, l + w * 0.68f, t + h * 0.28f, strokePaint)
                canvas.drawLine(l + w * 0.32f, t + h * 0.72f, l + w * 0.68f, t + h * 0.72f, strokePaint)
            }
        }
        // Highlight key beacons
        fillPaint.color = 0xFFFFD500.toInt()
        canvas.drawCircle(l + w * 0.55f, t + h * 0.16f, 4.5f, fillPaint)
        fillPaint.color = accent
        canvas.drawCircle(l + w * 0.50f, t + h * 0.84f, 4.5f, fillPaint)
        fillPaint.color = 0xFF39FF14.toInt()
        canvas.drawCircle(l + w * 0.86f, t + h * 0.50f, 4.5f, fillPaint)
    }

    private fun drawHowToPlay(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val cx = screenW * 0.5f
        val s = (screenH / 1080f).coerceIn(0.65f, 1.35f)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 48f * s
        textPaint.color = 0xFF00F0FF.toInt()
        canvas.drawText("GUÍA MODO ZOMBIES", cx, screenH * 0.11f, textPaint)

        val lines = arrayOf(
            "CONTROLES: Stick Izq = Mover  |  Stick Der = Apuntar/Disparar  |  DASH  •  EMP",
            "INTERACTUAR: Acércate a puertas/estaciones y pulsa el botón central (Mando: X = Usar, Y = Arma)",
            "ECONOMÍA: Cada impacto da +10 PTS y cada baja da Esencia para abrir puertas y mejorar equipo",
            "ENERGÍA: Abre sectores hasta activar el INTERRUPTOR ⚡ para encender Perks y Pack-a-Punch",
            "ARMAS: Compra en pared, tira de la CAJA MISTERIOSA (950) y haz OVERCLOCK en PACK-A-PUNCH (3000)",
            "PERKS Y DROPS: Equipa Jugger, Speed, Double-Pulse y Stamin; caza Insta-Kill, x2, Kaboom y Carga Max",
            "OLEADAS: Rondas de Sabuesos (4, 9...), Brutos Blindados, Espectros y 3 Jefes distintos cada 5 rondas"
        )
        textPaint.textSize = 23f * s
        var y = screenH * 0.22f
        for (i in lines.indices) {
            textPaint.color = if (i % 2 == 0) Color.WHITE else 0xFFAADDEE.toInt()
            canvas.drawText(lines[i], cx, y, textPaint)
            y += 62f * s
        }

        drawNeonButton(canvas, backBtnRect, "VOLVER", 0xFF00F0FF.toInt(), true)
    }

    private fun drawPauseOverlay(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val s = (screenH / 1080f).coerceIn(0.65f, 1.35f)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 62f * s
        textPaint.color = 0xFF00F0FF.toInt()
        canvas.drawText("PAUSA", screenW * 0.5f, screenH * 0.18f, textPaint)

        drawNeonButton(canvas, pauseResumeRect, "REANUDAR", 0xFF00F0FF.toInt(), engine.menuFocusIndex == 0)
        drawNeonButton(canvas, pauseRestartRect, "REINICIAR MAPA", 0xFF00FFAA.toInt(), engine.menuFocusIndex == 1)
        drawNeonButton(canvas, pauseSettingsRect, "AJUSTES", 0xFFFFD500.toInt(), engine.menuFocusIndex == 2)
        drawNeonButton(canvas, pauseMenuRect, "MENÚ PRINCIPAL", 0xFFFF2A85.toInt(), engine.menuFocusIndex == 3)
    }

    private fun drawUpgradeOverlay(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val s = (screenH / 1080f).coerceIn(0.65f, 1.35f)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 50f * s
        textPaint.color = 0xFF00FFAA.toInt()
        canvas.drawText("RONDA ${engine.waveDirector.currentWave} COMPLETADA", screenW * 0.5f, screenH * 0.13f, textPaint)
        textPaint.textSize = 25f * s
        textPaint.color = Color.WHITE
        canvas.drawText("ELIGE 1 MEJORA ROGUELITE  •  ESENCIA: ${engine.player.essence} PTS", screenW * 0.5f, screenH * 0.19f, textPaint)

        val choices = engine.upgrades.currentChoices
        for (i in choices.indices) {
            val u = choices[i]
            val r = upgradeCardRects[i]
            val focused = engine.menuFocusIndex == i
            val col = u.accentColor

            fillPaint.color = Color.argb(if (focused) 210 else 175, 10, 14, 28)
            canvas.drawRoundRect(r, 20f, 20f, fillPaint)
            strokePaint.color = col
            strokePaint.alpha = if (focused) 255 else 170
            strokePaint.strokeWidth = if (focused) 5f else 3f
            canvas.drawRoundRect(r, 20f, 20f, strokePaint)

            val stacks = engine.upgrades.getStacks(u)
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 20f * s
            textPaint.color = col
            canvas.drawText("NIVEL ${stacks + 1} / ${u.maxStacks}", r.centerX(), r.top + 48f * s, textPaint)

            textPaint.textSize = 29f * s
            textPaint.color = Color.WHITE
            canvas.drawText(u.title, r.centerX(), r.centerY() - 20f * s, textPaint)

            textPaint.textSize = 21f * s
            textPaint.color = 0xFFCCE2FF.toInt()
            drawWrappedCenterText(canvas, u.description, r.centerX(), r.centerY() + 34f * s, r.width() - 36f, 28f * s)

            textPaint.textSize = 19f * s
            textPaint.color = col
            canvas.drawText("[ TOCAR PARA ELEGIR ]", r.centerX(), r.bottom - 28f * s, textPaint)
        }
    }

    private fun drawGameOverOverlay(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val cx = screenW * 0.5f
        val s = (screenH / 1080f).coerceIn(0.65f, 1.35f)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 70f * s
        textPaint.color = 0xFFFF2A85.toInt()
        canvas.drawText("SOBREVIVISTE ${engine.waveDirector.currentWave} RONDAS", cx, screenH * 0.16f, textPaint)

        if (engine.isNewHighScore) {
            textPaint.textSize = 28f * s
            textPaint.color = 0xFFFFD500.toInt()
            canvas.drawText("★ ¡NUEVO RÉCORD PERSONAL! ★", cx, screenH * 0.23f, textPaint)
        }

        val mins = engine.runElapsedSec.toInt() / 60
        val secs = engine.runElapsedSec.toInt() % 60
        val statsLines = arrayOf(
            "SECTOR: ${engine.map.mapId.title}   |   PUERTAS ABIERTAS: ${engine.doorsOpenedThisRun}",
            "PUNTUACIÓN: ${engine.score}   (RÉCORD: ${engine.careerStats.highScore})",
            "BAJAS: ${engine.killsThisRun}   |   MEJOR COMBO: x${engine.combo.bestStreak}   |   PERKS: ${engine.player.perkCount()}/4",
            "ARMA FINAL: ${engine.player.activeWeapon.activeName}   |   TIEMPO: ${String.format("%02d:%02d", mins, secs)}"
        )
        textPaint.textSize = 26f * s
        var y = screenH * 0.34f
        for (line in statsLines) {
            textPaint.color = Color.WHITE
            canvas.drawText(line, cx, y, textPaint)
            y += 62f * s
        }

        drawNeonButton(canvas, gameOverRetryRect, "REINTENTAR", 0xFF00F0FF.toInt(), engine.menuFocusIndex == 0)
        drawNeonButton(canvas, gameOverMenuRect, "MENÚ", 0xFFFF2A85.toInt(), engine.menuFocusIndex == 1)
    }

    private fun drawSettingsOverlay(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val cx = screenW * 0.5f
        val s = (screenH / 1080f).coerceIn(0.65f, 1.35f)
        val st = engine.settings

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 54f * s
        textPaint.color = 0xFFFF2A85.toInt()
        canvas.drawText("AJUSTES", cx, screenH * 0.14f, textPaint)

        drawSliderRow(canvas, setMusicBarRect, setMusicMuteRect, "MÚSICA", st.musicVolume, st.musicMuted, 0xFF00F0FF.toInt(), s)
        drawSliderRow(canvas, setSfxBarRect, setSfxMuteRect, "EFECTOS", st.sfxVolume, st.sfxMuted, 0xFF00FFAA.toInt(), s)

        drawNeonButton(
            canvas, setVibRect,
            "VIBRACIÓN: ${if (st.vibrationEnabled) "ACTIVADA" else "DESACTIVADA"}",
            if (st.vibrationEnabled) 0xFF00F0FF.toInt() else 0xFF667788.toInt(), false
        )
        drawNeonButton(
            canvas, setShakeRect,
            "SCREEN SHAKE: ${if (st.screenShakeEnabled) "ACTIVADO" else "DESACTIVADO"}",
            if (st.screenShakeEnabled) 0xFF00FFAA.toInt() else 0xFF667788.toInt(), false
        )

        drawNeonButton(canvas, backBtnRect, "VOLVER", 0xFF00F0FF.toInt(), true)
    }

    private fun drawSliderRow(
        canvas: Canvas, bar: RectF, muteRect: RectF,
        label: String, value: Float, muted: Boolean, color: Int, s: Float
    ) {
        textPaint.textAlign = Paint.Align.RIGHT
        textPaint.textSize = 26f * s
        textPaint.color = Color.WHITE
        canvas.drawText(label, bar.left - 24f, bar.centerY() + 9f * s, textPaint)

        fillPaint.color = Color.argb(140, 15, 22, 38)
        canvas.drawRoundRect(bar, 10f, 10f, fillPaint)
        fillPaint.color = if (muted) 0xFF445566.toInt() else color
        val fillW = bar.width() * value.coerceIn(0f, 1f)
        tmpRect.set(bar.left, bar.top, bar.left + fillW, bar.bottom)
        canvas.drawRoundRect(tmpRect, 10f, 10f, fillPaint)
        strokePaint.color = color
        strokePaint.alpha = 200
        strokePaint.strokeWidth = 2.5f
        canvas.drawRoundRect(bar, 10f, 10f, strokePaint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 22f * s
        textPaint.color = Color.WHITE
        canvas.drawText("${(value * 100).toInt()}%", bar.centerX(), bar.centerY() + 8f * s, textPaint)

        drawNeonButton(
            canvas, muteRect,
            if (muted) "MUTE" else "ON",
            if (muted) 0xFFFF3355.toInt() else color,
            false
        )
    }

    private fun drawNeonButton(canvas: Canvas, rect: RectF, label: String, color: Int, highlighted: Boolean) {
        fillPaint.color = Color.argb(if (highlighted) 95 else 45, Color.red(color), Color.green(color), Color.blue(color))
        canvas.drawRoundRect(rect, 14f, 14f, fillPaint)

        strokePaint.color = color
        strokePaint.alpha = if (highlighted) 255 else 175
        strokePaint.strokeWidth = if (highlighted) 4.2f else 2.6f
        canvas.drawRoundRect(rect, 14f, 14f, strokePaint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = rect.height() * 0.36f
        textPaint.color = Color.WHITE
        canvas.drawText(label, rect.centerX(), rect.centerY() + textPaint.textSize * 0.35f, textPaint)
    }

    private fun drawDimBackdrop(canvas: Canvas) {
        fillPaint.color = Color.argb(198, 4, 6, 14)
        canvas.drawRect(0f, 0f, screenW, screenH, fillPaint)
    }

    private fun drawWrappedCenterText(canvas: Canvas, text: String, cx: Float, startY: Float, maxW: Float, lineH: Float) {
        val words = text.split(" ")
        val line = StringBuilder()
        var y = startY
        for (w in words) {
            val test = if (line.isEmpty()) w else "$line $w"
            if (textPaint.measureText(test) > maxW && line.isNotEmpty()) {
                canvas.drawText(line.toString(), cx, y, textPaint)
                line.clear()
                line.append(w)
                y += lineH
            } else {
                if (line.isNotEmpty()) line.append(" ")
                line.append(w)
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line.toString(), cx, y, textPaint)
        }
    }

    private fun blendDark(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
