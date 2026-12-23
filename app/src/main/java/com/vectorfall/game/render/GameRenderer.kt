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
import com.vectorfall.game.entities.EnemyType
import com.vectorfall.game.entities.ParticleKind
import com.vectorfall.game.entities.PickupType
import com.vectorfall.game.maps.InteractableKind
import com.vectorfall.game.maps.MapId
import com.vectorfall.game.weapons.PerkType
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class GameRenderer(context: android.content.Context) {
    private val atlas = SpriteAtlas(context)
    private val world = WorldRenderer(atlas)
    private val lighting = LightingRenderer()
    private val actors = CharacterRenderer(atlas)
    private val effects = EffectsRenderer(atlas)
    private val sectorSrc = android.graphics.Rect()
    private val hud = HudRenderer()
    private val view = RectF()
    private var cameraX = 0f
    private var cameraY = 0f
    private var zoom = 1f
    val setQualityRect = RectF()
    val setBloodRect = RectF()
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
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tmpPath = Path()
    private val tmpRect = RectF()
    private val minimapRect = RectF()
    private val rng = Random(1337)
    private var activeCam3D: com.vectorfall.game.render3d.Camera3D? = null
    private val tmpPt = FloatArray(2)
    private val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        setShadowLayer(4f, 1f, 2f, Color.BLACK)
    }

    // Interactive UI button hitboxes (read by GameEngine)
    val menuPlayRect = RectF()
    val menuHowToRect = RectF()
    val menuSettingsRect = RectF()
    val menuLabRect = RectF()
    val menuHelixLabRect = RectF()
    val backBtnRect = RectF()

    val mapCardRects = arrayOf(RectF(), RectF(), RectF())

    val pauseResumeRect = RectF()
    val pauseRestartRect = RectF()
    val pauseSettingsRect = RectF()
    val pauseMenuRect = RectF()

    val gameOverRetryRect = RectF()
    val gameOverMenuRect = RectF()

    val rows = Array(8) { RectF() }
    val primary = RectF()
    val secondary = RectF()
    val guideBtn = RectF()
    val guideMap = RectF()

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
        val btnW = (screenW * 0.28f).coerceIn(screenW * 0.24f, 500f)
        val btnH = (screenH * 0.102f).coerceIn(screenH * 0.092f, 106f)
        val gap = screenH * 0.028f

        // Main menu buttons (left-aligned over cinematic cover, 3 clean options; Lab 3D removed from player menu)
        val menuCx = (screenW * 0.27f).coerceAtLeast(btnW * 0.5f + screenW * 0.04f)
        val menuTop = screenH * 0.46f
        menuPlayRect.set(menuCx - btnW * 0.5f, menuTop, menuCx + btnW * 0.5f, menuTop + btnH)
        menuHowToRect.set(menuCx - btnW * 0.5f, menuPlayRect.bottom + gap, menuCx + btnW * 0.5f, menuPlayRect.bottom + gap + btnH)
        menuSettingsRect.set(menuCx - btnW * 0.5f, menuHowToRect.bottom + gap, menuCx + btnW * 0.5f, menuHowToRect.bottom + gap + btnH)
        menuLabRect.setEmpty()
        menuHelixLabRect.setEmpty()

        // Shared back button safely tucked inside bottom band (87.5% .. 96.0% of screenH)
        val backW = (screenW * 0.18f).coerceIn(screenW * 0.15f, 310f)
        val backH = (screenH * 0.082f).coerceIn(screenH * 0.076f, 82f)
        val backBottom = screenH * 0.962f
        backBtnRect.set(cx - backW * 0.5f, backBottom - backH, cx + backW * 0.5f, backBottom)

        // Map select cards (3 side-by-side) strictly above backBtnRect with clear safe margin
        val cardGap = screenW * 0.022f
        val cardW = ((screenW * 0.90f - cardGap * 2f) / 3f).coerceAtMost(480f)
        val mapTop = screenH * 0.205f
        val mapBottom = backBtnRect.top - screenH * 0.038f
        val cardH = (mapBottom - mapTop).coerceAtLeast(screenH * 0.48f)
        val totalMapW = cardW * 3f + cardGap * 2f
        val mapStartX = cx - totalMapW * 0.5f
        for (i in 0 until 3) {
            val l = mapStartX + i * (cardW + cardGap)
            mapCardRects[i].set(l, mapTop, l + cardW, mapTop + cardH)
        }

        // Pause buttons
        val pTop = screenH * 0.25f
        pauseResumeRect.set(cx - btnW * 0.5f, pTop, cx + btnW * 0.5f, pTop + btnH)
        pauseRestartRect.set(cx - btnW * 0.5f, pauseResumeRect.bottom + gap, cx + btnW * 0.5f, pauseResumeRect.bottom + gap + btnH)
        pauseSettingsRect.set(cx - btnW * 0.5f, pauseRestartRect.bottom + gap, cx + btnW * 0.5f, pauseRestartRect.bottom + gap + btnH)
        pauseMenuRect.set(cx - btnW * 0.5f, pauseSettingsRect.bottom + gap, cx + btnW * 0.5f, pauseSettingsRect.bottom + gap + btnH)

        // Game Over buttons
        val goY = screenH * 0.78f
        val goW = btnW * 0.86f
        val goGap = (screenW * 0.02f).coerceIn(14f, 28f)
        gameOverRetryRect.set(cx - goW - goGap, goY, cx - goGap, goY + btnH)
        gameOverMenuRect.set(cx + goGap, goY, cx + goW + goGap, goY + btnH)

        primary.set(screenW * .21f, screenH * .82f, screenW * .49f, screenH * .92f)
        secondary.set(screenW * .51f, primary.top, screenW * .79f, primary.bottom)
        guideBtn.set(screenW * .74f, pTop, screenW * .94f, pTop + btnH)
        for (i in rows.indices) {
            val x = screenW * (0.18f + (i / 4) * 0.33f)
            val y = screenH * (0.235f + (i % 4) * 0.098f)
            rows[i].set(x, y, x + screenW * .31f, y + screenH * .083f)
        }

        // Settings controls (5 compact rows safely above backBtnRect on 16:9 and 20:9)
        val sLeft = cx - screenW * 0.22f
        val barW = screenW * 0.30f
        val barH = (screenH * 0.074f).coerceIn(screenH * 0.068f, 68f)
        val muteGap = (screenW * 0.015f).coerceIn(12f, 24f)
        val muteW = screenW * 0.13f
        val row1 = screenH * 0.21f
        val rowStep = screenH * 0.122f

        setMusicBarRect.set(sLeft, row1, sLeft + barW, row1 + barH)
        setMusicMuteRect.set(setMusicBarRect.right + muteGap, row1, setMusicBarRect.right + muteGap + muteW, row1 + barH)

        val row2 = row1 + rowStep
        setSfxBarRect.set(sLeft, row2, sLeft + barW, row2 + barH)
        setSfxMuteRect.set(setSfxBarRect.right + muteGap, row2, setSfxBarRect.right + muteGap + muteW, row2 + barH)

        val row3 = row2 + rowStep
        setVibRect.set(sLeft, row3, sLeft + barW + muteGap + muteW, row3 + barH)

        val row4 = row3 + rowStep
        setShakeRect.set(sLeft, row4, sLeft + barW + muteGap + muteW, row4 + barH)

        val row5 = row4 + rowStep
        val halfGap = (screenW * 0.006f).coerceIn(5f, 10f)
        setQualityRect.set(sLeft, row5, cx - halfGap, row5 + barH)
        setBloodRect.set(cx + halfGap, row5, setShakeRect.right, row5 + barH)

        // Minimap top-right (left of pause button)
        val margin = (screenH * 0.036f).coerceIn(screenH * 0.028f, 44f)
        val pauseSize = (screenH * 0.092f).coerceIn(screenH * 0.082f, 104f)
        val mmW = (screenW * 0.135f).coerceIn(screenW * 0.12f, 260f)
        val mmH = mmW * 0.58f
        minimapRect.set(
            screenW - margin - pauseSize - margin * 0.55f - mmW,
            margin,
            screenW - margin - pauseSize - margin * 0.55f,
            margin + mmH
        )
    }

    fun render(canvas: Canvas, engine: GameEngine) {
        val isWorldActive = engine.state == GameState.PLAYING || engine.state == GameState.PAUSED ||
            engine.state == GameState.SHOP || engine.state == GameState.GAME_OVER

        // Clear outside the bounds of the compound.
        val bgCol = if (isWorldActive) engine.map.mapId.bgColor else Color.rgb(5, 7, 14)
        canvas.drawColor(bgCol)

        // 2. World space camera transform
        val viewScale = minOf(screenW / 1344f, screenH / 756f).coerceIn(0.50f, 1.95f)
        zoom = viewScale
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
            // Keep a small margin around the arena so the controls cannot hide a cornered operator.
            val left = (halfViewW - 240f).coerceIn(0f, engine.map.width / 2f)
            val top = (halfViewH - 240f).coerceIn(0f, engine.map.height / 2f)
            camX = engine.camPos.x.coerceIn(left, engine.map.width - left)
            camY = engine.camPos.y.coerceIn(top, engine.map.height - top)
        }
        cameraX = camX
        cameraY = camY
        canvas.translate(-camX, -camY)

        if (isWorldActive) {
            view.set(camX - halfViewW, camY - halfViewH, camX + halfViewW, camY + halfViewH)
            world.terrain(canvas, engine, view)
            effects.draw(canvas, engine, view)
            lighting.draw(canvas, engine, view)
            drawMapTraps(canvas, engine)
            drawMines(canvas, engine)
            drawPickups(canvas, engine)
            actors.draw(canvas, engine, view)
            drawParticles(canvas, engine)
            drawProjectiles(canvas, engine)
            drawHitMarker(canvas, engine)
            drawFloatTexts(canvas, engine)
            if (engine.input.aiming) drawGrenade(canvas,engine.grenadeTarget(),true)
            for (g in engine.grenades) drawGrenade(canvas,g,false)
        }
        canvas.restore()

        if (!isWorldActive) {
            val factor = maxOf(screenW / atlas.cover.width, screenH / atlas.cover.height)
            val h = atlas.cover.height * factor
            tmpRect.set(screenW - atlas.cover.width * factor, (screenH - h) / 2, screenW, (screenH + h) / 2)
            canvas.drawBitmap(atlas.cover, null, tmpRect, null)
        }
        // 3. Screen-space post-processing: vignette, hellhound fog, combo fever aura, flashes
        canvas.drawRect(0f, 0f, screenW, screenH, vignettePaint)

        if (isWorldActive && engine.waveDirector.currentPlan.isHellhoundWave) {
            val pulse = 0.5f + 0.5f * sin(engine.uiAnimTime * 4.5f)
            strokePaint.color = Color.argb((42 + pulse * 38).toInt(), 255, 30, 20)
            strokePaint.strokeWidth = 28f
            canvas.drawRect(0f, 0f, screenW, screenH, strokePaint)
        }

        if (isWorldActive && engine.feverGlow > 0.05f) {
            val auraCol = if (engine.player.instaKillTimer > 0f) 0xFFB7CA5A.toInt() else engine.map.mapId.accentColor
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
            GameState.TRAINING_PROMPT, GameState.HOW_TO_PLAY -> drawHowToPlay(canvas, engine)
            GameState.PLAYING -> {
                drawOffscreenEnemyPointers(canvas, engine)
                drawGameplayHud(canvas, engine)
            }
            GameState.PAUSED -> {
                drawGameplayHud(canvas, engine)
                if (engine.guide) drawHowToPlay(canvas,engine) else drawPauseOverlay(canvas, engine)
            }
            GameState.SHOP -> {
                drawShop(canvas,engine)
            }
            GameState.GAME_OVER -> drawGameOverOverlay(canvas, engine)
            GameState.SETTINGS -> drawSettingsOverlay(canvas, engine)
        }
    }

    /**
     * Draws transparent HUD, menus, shops, guide, post-processing flashes, and
     * 3D-projected world captions over the live OpenGL ES 2.0 GLSurfaceView.
     */
    fun render3DOverlay(canvas: Canvas, engine: GameEngine, camera3D: com.vectorfall.game.render3d.Camera3D) {
        val isWorldActive = engine.state == GameState.PLAYING || engine.state == GameState.PAUSED ||
            engine.state == GameState.SHOP || engine.state == GameState.GAME_OVER

        zoom = minOf(screenW / 1344f, screenH / 756f).coerceIn(0.50f, 1.95f)
        cameraX = engine.camPos.x
        cameraY = engine.camPos.y

        if (!isWorldActive) {
            canvas.drawColor(Color.rgb(5, 7, 14))
            val factor = maxOf(screenW / atlas.cover.width, screenH / atlas.cover.height)
            val h = atlas.cover.height * factor
            tmpRect.set(screenW - atlas.cover.width * factor, (screenH - h) / 2, screenW, (screenH + h) / 2)
            canvas.drawBitmap(atlas.cover, null, tmpRect, null)
            canvas.drawRect(0f, 0f, screenW, screenH, vignettePaint)
        } else {
            activeCam3D = camera3D
            if (engine.state == GameState.PLAYING || engine.state == GameState.PAUSED) {
                drawWorldCaptions3D(canvas, engine, camera3D)
            }
            canvas.drawRect(0f, 0f, screenW, screenH, vignettePaint)
        }

        try {
            if (isWorldActive && engine.waveDirector.currentPlan.isHellhoundWave) {
                val pulse = 0.5f + 0.5f * sin(engine.uiAnimTime * 4.5f)
                strokePaint.color = Color.argb((42 + pulse * 38).toInt(), 255, 30, 20)
                strokePaint.strokeWidth = 28f
                canvas.drawRect(0f, 0f, screenW, screenH, strokePaint)
            }
            if (isWorldActive && engine.feverGlow > 0.05f) {
                val auraCol = if (engine.player.instaKillTimer > 0f) 0xFFB7CA5A.toInt() else engine.map.mapId.accentColor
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

            when (engine.state) {
                GameState.MAIN_MENU -> drawMainMenu(canvas, engine)
                GameState.MAP_SELECT -> drawMapSelect(canvas, engine)
                GameState.TRAINING_PROMPT, GameState.HOW_TO_PLAY -> drawHowToPlay(canvas, engine)
                GameState.PLAYING -> {
                    drawOffscreenEnemyPointers(canvas, engine)
                    drawGameplayHud(canvas, engine)
                }
                GameState.PAUSED -> {
                    drawGameplayHud(canvas, engine)
                    if (engine.guide) drawHowToPlay(canvas, engine) else drawPauseOverlay(canvas, engine)
                }
                GameState.SHOP -> drawShop(canvas, engine)
                GameState.GAME_OVER -> drawGameOverOverlay(canvas, engine)
                GameState.SETTINGS -> drawSettingsOverlay(canvas, engine)
            }
        } finally {
            activeCam3D = null
        }
    }

    private fun drawCaptionPill(canvas: Canvas, x: Float, y: Float, title: String, status: String, ready: Boolean, s: Float) {
        // Respect HUD safe zones: top bar, top-right minimap, and bottom-right action controls
        if (x < screenW * 0.04f || x > screenW * 0.96f) return
        if (y < screenH * 0.145f || y > screenH * 0.87f) return
        if (x > minimapRect.left - screenW * 0.03f && y < minimapRect.bottom + screenH * 0.045f) return
        if (x > screenW * 0.72f && y > screenH * 0.67f) return

        capPaint.textSize = (16f * s).coerceIn(11f, 22f)
        val width = maxOf(capPaint.measureText(title), capPaint.measureText(status)) * 0.5f + 10f * s
        val clampedX = x.coerceIn(width + 8f, screenW - width - 8f)
        tmpRect.set(clampedX - width, y - 24f * s, clampedX + width, y + 16f * s)
        fillPaint.color = 0xcf111310.toInt()
        canvas.drawRoundRect(tmpRect, 4f * s, 4f * s, fillPaint)
        capPaint.color = Color.WHITE
        canvas.drawText(title, clampedX, y - 6f * s, capPaint)
        capPaint.color = if (ready) 0xffffbf63.toInt() else 0xffff7e64.toInt()
        canvas.drawText(status, clampedX, y + 11f * s, capPaint)
    }

    private fun drawWorldCaptions3D(canvas: Canvas, engine: GameEngine, cam: com.vectorfall.game.render3d.Camera3D) {
        val m = engine.map
        val s = (screenH / 1080f).coerceIn(0.65f, 1.35f) * 1.05f

        // Closed doors
        for (d in m.doors) {
            if (d.isOpen || !cam.isVisibleSim(d.centerX, d.centerY, 180f)) continue
            if (cam.project(d.centerX, 2.35f, d.centerY, screenW, screenH, tmpPt)) {
                drawCaptionPill(canvas, tmpPt[0], tmpPt[1], d.label, "${d.cost} PTS", engine.player.essence >= d.cost, s)
            }
        }

        // Stations in unlocked zones
        for (st in m.interactables) {
            if (!m.isZoneUnlocked(st.zoneId) || !cam.isVisibleSim(st.x, st.y, 120f)) continue
            val ready = (!st.requiresPower || m.powerOn) && st.cooldownTimer <= 0f
            val text = when {
                st.kind == InteractableKind.POWER_SWITCH && m.powerOn -> "EN LÍNEA"
                st.kind == InteractableKind.SALVAGE -> if (st.used) "AGOTADO" else "ABRIR GRATIS"
                st.kind == InteractableKind.SUPPLY -> "MUNICIÓN • PLACAS"
                st.kind == InteractableKind.WORKBENCH -> "MODIFICAR ARMA"
                st.perkType != null && ready -> "VER VENTAJAS"
                st.kind == InteractableKind.PACK_A_PUNCH && ready -> "VER POTENCIA"
                st.kind == InteractableKind.WALL_WEAPON -> "ARMA • MUNICIÓN"
                st.boxPhase == com.vectorfall.game.maps.BoxPhase.ROLLING -> st.boxDisplayWeapon.displayName
                st.boxPhase == com.vectorfall.game.maps.BoxPhase.READY -> st.boxResultWeapon.displayName
                st.cooldownTimer > 0f -> "${kotlin.math.ceil(st.cooldownTimer).toInt()} s"
                !ready -> "SIN ENERGÍA"
                st.cost == 0 -> "ACTIVAR"
                else -> "${st.cost} PTS"
            }
            val title = if (st.perkType == null) st.label else st.label + " / " +
                PerkType.entries[st.perkType.ordinal + 4].title
            if (cam.project(st.x, 2.25f, st.y, screenW, screenH, tmpPt)) {
                drawCaptionPill(canvas, tmpPt[0], tmpPt[1], title, text, ready && (!st.used || st.kind == InteractableKind.POWER_SWITCH), s)
            }
        }

        // Zombies drop pickup labels
        engine.pickups.forEachActive { _, p ->
            if (!p.type.isZombiesDrop || !cam.isVisibleSim(p.pos.x, p.pos.y, 80f)) return@forEachActive
            if (cam.project(p.pos.x, 1.35f, p.pos.y, screenW, screenH, tmpPt)) {
                capPaint.textSize = (17f * s).coerceIn(12f, 24f)
                capPaint.color = p.type.color
                canvas.drawText(p.type.label, tmpPt[0], tmpPt[1], capPaint)
            }
        }

        // Active / aimed grenade labels
        if (engine.input.aiming) {
            val g = engine.grenadeTarget()
            if (cam.project(g.x, 0.9f, g.y, screenW, screenH, tmpPt)) {
                capPaint.textSize = 20f * s
                capPaint.color = Color.WHITE
                canvas.drawText("SOLTAR", tmpPt[0], tmpPt[1], capPaint)
            }
        }
        for (g in engine.grenades) {
            if (cam.project(g.x, 0.9f, g.y, screenW, screenH, tmpPt)) {
                capPaint.textSize = 20f * s
                capPaint.color = Color.WHITE
                canvas.drawText("${kotlin.math.ceil(g.fuse * 10) / 10} s", tmpPt[0], tmpPt[1], capPaint)
            }
        }

        // Hitmarker projected in 3D space
        if (engine.hitMarkerTimer > 0f && cam.project(engine.hitMarkerX, 1.25f, engine.hitMarkerY, screenW, screenH, tmpPt)) {
            val u = (engine.hitMarkerTimer / 0.13f).coerceIn(0f, 1f)
            val col = if (engine.hitMarkerKill) 0xFFFFB452.toInt() else Color.WHITE
            val inner = 6f * s
            val outer = (if (engine.hitMarkerKill) 19f else 13f) * s
            strokePaint.color = col
            strokePaint.alpha = (u * 255).toInt()
            strokePaint.strokeWidth = (if (engine.hitMarkerKill) 3.8f else 2.6f) * s
            val hx = tmpPt[0]; val hy = tmpPt[1]
            canvas.drawLine(hx - outer, hy - outer, hx - inner, hy - inner, strokePaint)
            canvas.drawLine(hx + outer, hy - outer, hx + inner, hy - inner, strokePaint)
            canvas.drawLine(hx - outer, hy + outer, hx - inner, hy + inner, strokePaint)
            canvas.drawLine(hx + outer, hy + outer, hx + inner, hy + inner, strokePaint)
        }

        // Floating combat / purchase texts
        var shown = 0
        engine.floatTexts.forEachActive { _, ft ->
            if (!cam.isVisibleSim(ft.pos.x, ft.pos.y, 120f) || (shown >= 10 && ft.scale <= 1f)) return@forEachActive
            if (cam.project(ft.pos.x, 2.05f, ft.pos.y, screenW, screenH, tmpPt)) {
                shown++
                val u = (ft.life / ft.maxLife).coerceIn(0f, 1f)
                textPaint.textSize = 23f * s * ft.scale
                textPaint.color = ft.color
                textPaint.alpha = (u * 255f).toInt()
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(ft.text, tmpPt[0], tmpPt[1], textPaint)
            }
        }
        textPaint.alpha = 255
    }

    // =========================================================================
    // ZOMBIES MAP RENDERING (Zones, Walls, Doors, Traps, Stations, Holograms)
    // =========================================================================
    private fun drawMapTraps(canvas: Canvas, engine: GameEngine) {
        val t = engine.uiAnimTime
        for (st in engine.map.interactables) {
            if (st.kind != InteractableKind.LASER_TRAP) continue
            if (!engine.map.isZoneUnlocked(st.zoneId)) continue
            if (st.activeTimer > 0f) {
                val pulse = 0.6f + 0.4f * sin(t * 24f)
                fillPaint.color = Color.argb((52 + pulse * 42).toInt(), 0, 235, 255)
                canvas.drawRect(st.trapX, st.trapY, st.trapX + st.trapW, st.trapY + st.trapH, fillPaint)
                drawTacticalRect(canvas, st.trapX, st.trapY, st.trapX + st.trapW, st.trapY + st.trapH, 0xFF00FFFF.toInt(), 3.2f)
            } else {
                strokePaint.color = 0xFF00BBDD.toInt()
                strokePaint.alpha = 45
                strokePaint.strokeWidth = 2f
                canvas.drawRect(st.trapX, st.trapY, st.trapX + st.trapW, st.trapY + st.trapH, strokePaint)
            }
        }
    }

    private fun drawMines(canvas: Canvas, engine: GameEngine) {
        engine.hazards.forEachActive { _, h ->
            val warning = h.warning > 0f
            val color = if (h.toxic) 0xffb3dd54.toInt() else 0xffff5522.toInt()
            fillPaint.color = color
            fillPaint.alpha = if (warning) (50 + 30 * sin(engine.uiAnimTime * 15f)).toInt() else 108
            canvas.drawCircle(h.pos.x, h.pos.y, h.radius, fillPaint)
            strokePaint.color = color
            strokePaint.strokeWidth = 3.5f
            canvas.drawCircle(h.pos.x, h.pos.y, h.radius, strokePaint)
        }
        engine.mines.forEachActive { _, m ->
            val armed = m.armTimer <= 0f
            val pulse = if (armed) (0.5f + 0.5f * sin(engine.uiAnimTime * 14f)) else 0.25f
            val col = if (armed) 0xFFFF5522.toInt() else 0xFFFFCC33.toInt()
            strokePaint.color = col
            strokePaint.alpha = (42 + pulse * 55).toInt()
            strokePaint.strokeWidth = 2f
            canvas.drawCircle(m.pos.x, m.pos.y, m.blastRadius, strokePaint)
            fillPaint.color = 0xff302e21.toInt()
            canvas.drawCircle(m.pos.x, m.pos.y, m.radius, fillPaint)
            fillPaint.color = col
            canvas.drawCircle(m.pos.x, m.pos.y, 5f, fillPaint)
        }
    }

    private fun drawPickups(canvas: Canvas, engine: GameEngine) {
        engine.pickups.forEachActive { _, p ->
            if (!view.contains(p.pos.x, p.pos.y)) return@forEachActive
            val x = p.pos.x
            val y = p.pos.y + sin(p.age * 6f) * 3f
            val badge = when (p.type) {
                PickupType.AMMO -> 8
                PickupType.SHIELD_ORB -> 9
                PickupType.BOMB_CHARGE -> 7
                PickupType.REPAIR_KIT -> 6
                PickupType.INSTA_KILL -> 10
                PickupType.DOUBLE_POINTS -> 11
                PickupType.NUKE -> 12
                PickupType.MAX_CHARGE -> 13
                PickupType.OVERDRIVE -> 14
                PickupType.RAPID_FIRE -> 15
            }
            if (p.type == PickupType.REPAIR_KIT) atlas.detail(canvas,3,x,y,47f)
            else atlas.badge(canvas,badge,x,y,if (p.type.isZombiesDrop) 52f else 35f)
            if (p.type.isZombiesDrop) {
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 17f
                textPaint.color = p.type.color
                canvas.drawText(p.type.label,x,y-29f,textPaint)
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
                    if (p.endSize < 125f) return@forEachActive
                    val radius = p.size + (p.endSize - p.size) * (1f - u)
                    drawTacticalCircle(canvas, p.pos.x, p.pos.y, radius, p.color, 3.6f * u + 1f, u)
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
                    fillPaint.color = 0x55bbab92
                    fillPaint.alpha = (u * 80).toInt()
                    canvas.drawOval(-p.size, -p.size * u, p.size, p.size * u, fillPaint)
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
        drawTacticalPath(canvas, tmpPath, color, width, alphaMult)
    }

    private fun drawProjectiles(canvas: Canvas, engine: GameEngine) {
        engine.playerBullets.forEachActive { _, b ->
            if (b.explosionRadius > 0f && b.isWonder) {
                // Iconic Ray-Vector glowing energy ring!
                drawTacticalCircle(canvas, b.pos.x, b.pos.y, b.radius * 0.55f, b.color, 3.0f)
                fillPaint.color = Color.WHITE
                fillPaint.alpha = 245
                canvas.drawCircle(b.pos.x, b.pos.y, b.radius * 0.45f, fillPaint)
            } else {
                // Glowing laser streak from prevPos to pos
                strokePaint.color = if (b.isPackAPunched) 0xffffae39.toInt() else 0xffffedba.toInt()
                strokePaint.alpha = if (b.isPackAPunched) 110 else 80
                strokePaint.strokeWidth = b.radius * 1.4f
                canvas.drawLine(b.prevPos.x, b.prevPos.y, b.pos.x, b.pos.y, strokePaint)

                strokePaint.alpha = 240
                strokePaint.strokeWidth = b.radius * 0.55f
                canvas.drawLine(b.prevPos.x, b.prevPos.y, b.pos.x, b.pos.y, strokePaint)

                fillPaint.color = Color.WHITE
                fillPaint.alpha = 255
                canvas.drawCircle(b.pos.x, b.pos.y, b.radius * 0.55f, fillPaint)
            }
        }

        engine.enemyBullets.forEachActive { _, b ->
            drawTacticalCircle(canvas, b.pos.x, b.pos.y, b.radius, b.color, 3f)
            fillPaint.color = Color.WHITE
            fillPaint.alpha = 230
            canvas.drawCircle(b.pos.x, b.pos.y, b.radius * 0.45f, fillPaint)
        }
    }

    private fun drawHitMarker(canvas: Canvas, engine: GameEngine) {
        if (engine.hitMarkerTimer <= 0f) return
        val u = (engine.hitMarkerTimer / 0.13f).coerceIn(0f, 1f)
        val col = if (engine.hitMarkerKill) 0xFFFFB452.toInt() else Color.WHITE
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
        var shown = 0
        engine.floatTexts.forEachActive { _, ft ->
            if (!view.contains(ft.pos.x, ft.pos.y) || shown >= 10 && ft.scale <= 1f) return@forEachActive
            shown++
            val u = (ft.life / ft.maxLife).coerceIn(0f, 1f)
            textPaint.textSize = 24f * ft.scale
            textPaint.color = ft.color
            textPaint.alpha = (u * 255f).toInt()
            textPaint.textAlign = Paint.Align.CENTER
            val y = if (kotlin.math.abs(ft.pos.x - engine.player.pos.x) < 70f &&
                kotlin.math.abs(ft.pos.y - engine.player.pos.y) < 48f) engine.player.pos.y - 56f else ft.pos.y
            canvas.drawText(ft.text, ft.pos.x, y, textPaint)
        }
        textPaint.alpha = 255
    }

    // =========================================================================
    // TACTICAL INDICATORS (Fast GPU Glow without BlurMaskFilter stalls)
    // =========================================================================
    private fun drawTacticalPath(canvas: Canvas, path: Path, color: Int, coreWidth: Float, alphaMult: Float = 1f) {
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

    private fun drawTacticalCircle(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int, coreWidth: Float, alphaMult: Float = 1f) {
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

    private fun drawTacticalPolygon(canvas: Canvas, sides: Int, r: Float, color: Int, coreWidth: Float, alphaMult: Float = 1f) {
        tmpPath.reset()
        for (i in 0 until sides) {
            val a = (i.toFloat() / sides) * 2f * PI.toFloat()
            val x = cos(a) * r
            val y = sin(a) * r
            if (i == 0) tmpPath.moveTo(x, y) else tmpPath.lineTo(x, y)
        }
        tmpPath.close()
        drawTacticalPath(canvas, tmpPath, color, coreWidth, alphaMult)
    }

    private fun drawTacticalRect(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int, coreWidth: Float) {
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
        val cam3 = activeCam3D
        engine.enemies.forEachActive { _, e ->
            if (!showAll && e.type != EnemyType.BOSS) return@forEachActive
            val sx: Float
            val sy: Float
            if (cam3 != null) {
                if (!cam3.project(e.pos.x, 1.2f, e.pos.y, screenW, screenH, tmpPt)) return@forEachActive
                sx = tmpPt[0]; sy = tmpPt[1]
            } else {
                sx = screenW * 0.5f + (e.pos.x - cameraX) * zoom
                sy = screenH * 0.5f + (e.pos.y - cameraY) * zoom
            }
            if (sx in 0f..screenW && sy in 0f..screenH) return@forEachActive
            val dx = sx - screenW * 0.5f
            val dy = sy - screenH * 0.5f
            val ang = atan2(dy, dx)
            val rx = screenW * 0.5f - pad
            val ry = screenH * 0.5f - pad
            val px = (screenW * 0.5f + cos(ang) * rx).coerceIn(pad, screenW - pad)
            val py = (screenH * 0.5f + sin(ang) * ry).coerceIn(pad, screenH - pad)
            val col = if (e.type == EnemyType.BOSS) 0xFFE66B46.toInt() else 0xFFFF5544.toInt()

            canvas.save()
            canvas.translate(px, py)
            canvas.rotate(Math.toDegrees(ang.toDouble()).toFloat())
            tmpPath.reset()
            tmpPath.moveTo(16f, 0f)
            tmpPath.lineTo(-10f, -10f)
            tmpPath.lineTo(-10f, 10f)
            tmpPath.close()
            drawTacticalPath(canvas, tmpPath, col, 2.5f)
            canvas.restore()
        }
    }

    // =========================================================================
    // ZOMBIES HUD + MINIMAP + PERK BADGES + CONTEXTUAL INTERACT + VIRTUAL STICKS
    // =========================================================================
    private fun drawGameplayHud(canvas: Canvas, engine: GameEngine) {
        val margin = screenH * 0.036f
        val hudScale = (screenH / 1080f).coerceIn(0.65f, 1.35f)

        val px: Float
        val py: Float
        val cam3 = activeCam3D
        if (cam3 != null && cam3.project(engine.player.pos.x, 1.1f, engine.player.pos.y, screenW, screenH, tmpPt)) {
            px = tmpPt[0]; py = tmpPt[1]
        } else {
            px = screenW / 2 + (engine.player.pos.x - cameraX) * zoom
            py = screenH / 2 + (engine.player.pos.y - cameraY) * zoom
        }
        hud.vitals(canvas, engine, margin, hudScale, px, py)

        // Top-Center: Zombies Round Badge / Boss Health Bar + Current Zone & Power Indicator
        fillPaint.color = 0xb4111513.toInt()
        canvas.drawRect(screenW * 0.30f, margin - 6, screenW * 0.70f, margin + 75f * hudScale, fillPaint)
        val boss = engine.activeBoss
        if (boss != null) {
            val bw = screenW * 0.38f
            val bh = 22f * hudScale
            val bx = (screenW - bw) * 0.5f
            val by = margin + 30f * hudScale
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 23f * hudScale
            textPaint.color = 0xFFE66B46.toInt()
            canvas.drawText("R${engine.waveDirector.currentWave}   / ${boss.bossTitle()}", screenW * 0.5f, by - 8f * hudScale, textPaint)
            fillPaint.color = Color.argb(130, 30, 8, 22)
            canvas.drawRect(bx, by, bx + bw, by + bh, fillPaint)
            val hpFrac = (boss.hp / boss.maxHp).coerceIn(0f, 1f)
            fillPaint.color = 0xFFE66B46.toInt()
            canvas.drawRect(bx, by, bx + bw * hpFrac, by + bh, fillPaint)
            drawTacticalRect(canvas, bx, by, bx + bw, by + bh, 0xFFE66B46.toInt(), 2f)
        } else {
            val remEnemies = engine.enemies.activeCount + engine.portals.activeCount
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 34f * hudScale
            textPaint.color = if (engine.waveDirector.currentPlan.isHellhoundWave) 0xFFFF3322.toInt() else 0xFFFFB452.toInt()
            val heading = when {
                engine.intermission > 0f -> "TREGUA  " + kotlin.math.ceil(engine.intermission).toInt() + " s"
                engine.training.step > 0 -> "INSTRUCCIÓN  " + minOf(8,engine.training.step) + " / 8"
                else -> "RONDA " + engine.waveDirector.currentWave
            }
            canvas.drawText(heading, screenW * 0.5f, margin + 36f * hudScale, textPaint)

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
            textPaint.color = 0xFFB7CA5A.toInt()
            canvas.drawText("☠ INSTA-KILL ${String.format("%.1fs", engine.player.instaKillTimer)}", screenW * 0.5f, pPillY, textPaint)
            pPillY += 26f * hudScale
        }
        if (engine.player.doublePointsTimer > 0f) {
            textPaint.color = 0xFFFFD700.toInt()
            canvas.drawText("★ DOBLE PUNTOS x2 ${String.format("%.1fs", engine.player.doublePointsTimer)}", screenW * 0.5f, pPillY, textPaint)
            pPillY += 26f * hudScale
        }
        if (engine.player.rapidFireTimer > 0f) {
            textPaint.color = 0xFFFFB452.toInt()
            canvas.drawText("CADENCIA TURBO ${String.format("%.1fs", engine.player.rapidFireTimer)}", screenW * 0.5f, pPillY, textPaint)
            pPillY += 26f * hudScale
        }
        if (engine.player.overdriveTimer > 0f) {
            textPaint.color = 0xFFFF44F0.toInt()
            canvas.drawText("ADRENALINA ${String.format("%.1fs", engine.player.overdriveTimer)}", screenW * 0.5f, pPillY, textPaint)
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
        if (engine.powerUpBannerTimer > 0f && engine.training.step == 0) {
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
        drawHudButton(canvas, engine.touch.pauseBtnRect, "||", 0xFFE7E2D3.toInt(), 1f, false)

        // Bottom-Left: Owned Perk-a-Core Emblems (CoD Zombies style!)
        drawPerkBadges(canvas, engine, margin, hudScale)

        // Bottom-Right: Dash, EMP Bomb, and Active Weapon / Swap Pill
        val dashProg = engine.player.dashCooldown.progress
        drawHudButton(canvas, engine.touch.dashBtnRect, "EVADIR", 0xFFE7E2D3.toInt(), dashProg, engine.touch.dashPressedVisual)

        val hasBomb = engine.player.bombs > 0
        drawHudButton(
            canvas,
            engine.touch.bombBtnRect,
            "GRANADA ×${engine.player.bombs}",
            if (hasBomb) 0xFFFF5533.toInt() else 0xFF444455.toInt(),
            if (hasBomb) 1f else 0.25f,
            engine.touch.bombPressedVisual
        )

        drawWeaponPill(canvas, engine, hudScale)
        val gun = engine.player.activeWeapon
        val ammo = engine.touch.reloadBtnRect
        val label = when {
            engine.player.needsKnife -> "CUCHILLO"
            gun.reload > 0f -> "RECARGANDO…"
            gun.magazine + gun.reserve == 0 -> "CAMBIA DE ARMA"
            else -> gun.magazine.toString() + " / " + gun.reserve + if (engine.gamepad.connected) "   R3" else "   RECARGAR"
        }
        drawTacticalButton(canvas,ammo,label,0xffffb452.toInt(),gun.reload > 0f)
        drawInstruction(canvas,engine)

        // Bottom-Center Contextual Interact Button (only visible near doors/stations)
        val act = engine.nearbyAction
        if (act != null) {
            drawContextualInteractButton(canvas, engine, act, hudScale)
        }

        // Virtual Twin-Sticks
        val t = engine.touch
        if (t.leftPointerId != -1) {
            drawVirtualStick(canvas, t.leftOriginX, t.leftOriginY, t.leftKnobX, t.leftKnobY, t.stickRadius, 0xFFE7E2D3.toInt())
        }
        if (t.rightPointerId != -1) {
            drawVirtualStick(canvas, t.rightOriginX, t.rightOriginY, t.rightKnobX, t.rightKnobY, t.stickRadius, 0xFFE66B46.toInt())
        }
    }

    private fun drawTacticalMinimap(canvas: Canvas, engine: GameEngine, r: RectF = minimapRect) {
        val m = engine.map
        r.bottom = r.top + r.width() * m.height / m.width
        val sx = r.width() / m.width
        val sy = r.height() / m.height

        fillPaint.color = Color.argb(175, 5, 9, 18)
        canvas.drawRoundRect(r, 10f, 10f, fillPaint)

        for (z in m.zones) {
            fillPaint.color = if (m.isZoneUnlocked(z.id)) 0x874c6156.toInt() else 0x9353493c.toInt()
            canvas.drawRect(r.left + z.x*sx,r.top + z.y*sy,r.left+(z.x+z.w)*sx,r.top+(z.y+z.h)*sy,fillPaint)
        }

        // Walls
        fillPaint.color = m.mapId.primaryColor
        fillPaint.alpha = 155
        for (i in 0 until m.walls.size) {
            val w = m.walls[i]
            if (w.void) continue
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
            val x = r.left + st.x*sx
            val y = r.top + st.y*sy
            if (r === guideMap) {
                val size = screenH*.00038f
                canvas.save()
                canvas.translate(x,y)
                canvas.scale(size,size)
                world.station(canvas,st,0f,0f)
                canvas.restore()
                if (st === m.interactables[engine.guidePage]) {
                    strokePaint.color = 0xffffb452.toInt()
                    strokePaint.strokeWidth = 3f
                    canvas.drawCircle(x,y,screenH*.032f,strokePaint)
                }
                continue
            }
            if (st.kind == InteractableKind.WORKBENCH || st.kind == InteractableKind.SUPPLY) {
                strokePaint.color = if (st.kind == InteractableKind.SUPPLY) 0xff9affbf.toInt() else 0xffffb452.toInt()
                strokePaint.strokeWidth = 3f
                if (st.kind == InteractableKind.SUPPLY) {
                    canvas.drawLine(x-6,y,x+6,y,strokePaint)
                    canvas.drawLine(x,y-6,x,y+6,strokePaint)
                } else {
                    canvas.drawLine(x-5,y+5,x+3,y-3,strokePaint)
                    canvas.drawArc(x-1,y-7,x+7,y+1,0f,270f,false,strokePaint)
                }
                continue
            }
            val dotCol = when (st.kind) {
                InteractableKind.PERK_MACHINE -> 0xff7ac9ff.toInt()
                InteractableKind.SALVAGE -> if (!st.used) 0xffa4dc65.toInt() else continue
                InteractableKind.CRYO -> 0xff67fff4.toInt()
                InteractableKind.BRAZIER -> 0xffff7435.toInt()
                InteractableKind.POWER_SWITCH -> if (m.powerOn) 0xFFB7CA5A.toInt() else 0xFFFFEE22.toInt()
                InteractableKind.MYSTERY_BOX -> 0xFFFFB452.toInt()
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
            fillPaint.color = if (e.type == EnemyType.BOSS) 0xFFE66B46.toInt() else 0xFFFF4444.toInt()
            fillPaint.alpha = 235
            val rad = if (e.type == EnemyType.BOSS) 5.2f else 2.2f
            canvas.drawCircle(r.left + e.pos.x * sx, r.top + e.pos.y * sy, rad, fillPaint)
        }

        // Player blip (bright cyan/white)
        fillPaint.color = 0xFFE7E2D3.toInt()
        fillPaint.alpha = 255
        canvas.drawCircle(r.left + engine.player.pos.x*sx,r.top + engine.player.pos.y*sy,
            if (r === guideMap) 7f else 4.2f,fillPaint)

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
            atlas.badge(canvas,perk.ordinal,cx,cy,badgeR*2.15f)
            cx += badgeR * 2.4f
        }
    }

    private fun drawWeaponPill(canvas: Canvas, engine: GameEngine, s: Float) {
        val r = engine.touch.swapWeaponBtnRect
        val slot = engine.player.activeWeapon
        val col = 0xffe7e2d3.toInt()
        fillPaint.color = Color.argb(if (engine.touch.swapPressedVisual) 145 else 90, 10, 14, 28)
        canvas.drawRoundRect(r, 14f, 14f, fillPaint)
        strokePaint.color = col
        strokePaint.alpha = 220
        strokePaint.strokeWidth = if (slot.packAPunched) 3.8f else 2.5f
        canvas.drawRoundRect(r, 14f, 14f, strokePaint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 17f * s
        textPaint.color = col
        atlas.weapon(canvas,if (engine.player.needsKnife) 7 else slot.id.ordinal,
            r.left - 72f*s,r.centerY(),135f*s)
        val prefix = if (slot.packAPunched) "★ " else ""
        textPaint.textSize *= minOf(1f, (r.width() - 12) / textPaint.measureText("$prefix${slot.activeName}"))
        canvas.drawText("$prefix${slot.activeName}", r.centerX(), r.centerY() - 2f * s, textPaint)

        textPaint.textSize = 13.5f * s
        textPaint.color = 0xFFCCDDEE.toInt()
        val hint = if (engine.player.hasSecondaryWeapon) {
            val other = engine.player.weapons[1 - engine.player.activeWeaponIndex]
            if (engine.gamepad.connected) "[Y] CAMBIAR: ${other.activeName}" else "⇄ ${other.activeName}"
        } else {
            slot.id.category
        }
        textPaint.textSize *= minOf(1f, (r.width() - 10) / textPaint.measureText(hint))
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
        textPaint.textSize = rect.height() * 0.21f
        textPaint.textSize *= minOf(1f, 0.87f * rect.width() / textPaint.measureText(label))
        textPaint.color = Color.WHITE
        canvas.drawText(label, cx, cy + textPaint.textSize * 0.35f, textPaint)
    }

    // =========================================================================
    // MENUS & OVERLAYS (Main Menu, Map Select, How-To-Play, Pause, Upgrades, Settings, GameOver)
    // =========================================================================
    private fun drawMainMenu(canvas: Canvas, engine: GameEngine) {
        val cx = menuPlayRect.centerX()
        val scale = screenH / 1080f
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 112f * scale
        textPaint.color = 0xffe7e2d3.toInt()
        canvas.drawText("VECTORFALL", cx, screenH * 0.255f, textPaint)
        textPaint.textSize = 38f * scale
        textPaint.color = 0xffffb452.toInt()
        canvas.drawText("O P E R A C I Ó N   C E N I Z A", cx, screenH * 0.315f, textPaint)
        textPaint.textSize = 23f * scale
        textPaint.color = Color.WHITE
        canvas.drawText("RÉCORD  ${engine.careerStats.highScore}     /     RONDA  ${engine.careerStats.bestWave}",
            cx, screenH * 0.385f, textPaint)

        drawTacticalButton(canvas, menuPlayRect, "ELEGIR MAPA Y JUGAR", 0xFFE7E2D3.toInt(), engine.menuFocusIndex == 0)
        drawTacticalButton(canvas, menuHowToRect, "CÓMO JUGAR", 0xFFA3B949.toInt(), engine.menuFocusIndex == 1)
        drawTacticalButton(canvas, menuSettingsRect, "AJUSTES", 0xFFE66B46.toInt(), engine.menuFocusIndex == 2)

        if (engine.gamepad.connected) {
            textPaint.textSize = 20f * scale
            textPaint.color = 0xFF88FFAA.toInt()
            canvas.drawText("MANDO DETECTADO • D-PAD / STICK + A", cx, screenH * 0.945f, textPaint)
        }
    }

    private fun drawMapSelect(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val cx = screenW * 0.5f
        val s = (screenH / 1080f).coerceIn(0.40f, 1.35f)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = (50f * s).coerceAtLeast(18f)
        textPaint.color = 0xFFE7E2D3.toInt()
        canvas.drawText("SELECCIONA SECTOR ZOMBIES", cx, screenH * 0.105f, textPaint)
        textPaint.textSize = (22f * s).coerceAtLeast(11f)
        textPaint.color = 0xFFAADDEE.toInt()
        canvas.drawText("CADA MAPA TIENE SU PROPIO DISEÑO, TRAMPAS Y BANDA SONORA", cx, screenH * 0.162f, textPaint)

        val maps = MapId.entries
        for (i in maps.indices) {
            val mapId = maps[i]
            val r = mapCardRects[i]
            val ch = r.height()
            val focused = engine.menuFocusIndex == i
            val col = mapId.primaryColor

            fillPaint.color = Color.argb(if (focused) 220 else 175, 10, 14, 26)
            canvas.drawRoundRect(r, 16f * s + 4f, 16f * s + 4f, fillPaint)
            strokePaint.color = col
            strokePaint.alpha = if (focused) 255 else 160
            strokePaint.strokeWidth = if (focused) 4.5f else 2.4f
            canvas.drawRoundRect(r, 16f * s + 4f, 16f * s + 4f, strokePaint)

            // Difficulty badge
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = (ch * 0.056f).coerceIn(10f, 22f)
            textPaint.color = mapId.accentColor
            canvas.drawText("[ ${mapId.difficulty} ]", r.centerX(), r.top + ch * 0.095f, textPaint)

            // Map Title
            textPaint.textSize = (ch * 0.082f).coerceIn(13f, 30f)
            textPaint.color = Color.WHITE
            canvas.drawText(mapId.title, r.centerX(), r.top + ch * 0.195f, textPaint)

            // Sector panorama fitted proportionally inside card height
            val prevMargin = (r.width() * 0.05f).coerceIn(6f, 18f)
            tmpRect.set(r.left + prevMargin, r.top + ch * 0.24f, r.right - prevMargin, r.top + ch * 0.59f)
            val panel = atlas.sectors.height / 3
            val sourceWidth = ((panel - 10) * tmpRect.width() / maxOf(1f, tmpRect.height())).toInt().coerceAtMost(atlas.sectors.width)
            val edge = (atlas.sectors.width - sourceWidth) / 2
            sectorSrc.set(edge, i * panel + 5, atlas.sectors.width - edge, (i + 1) * panel - 5)
            canvas.drawBitmap(atlas.sectors, sectorSrc, tmpRect, null)

            // Description
            val descSize = (ch * 0.055f).coerceIn(10f, 21f)
            textPaint.textSize = descSize
            textPaint.color = 0xFFCCE2FF.toInt()
            drawWrappedCenterText(canvas, mapId.subtitle, r.centerX(), tmpRect.bottom + ch * 0.075f, r.width() - prevMargin * 2f, descSize * 1.25f)

            // Best round on this map
            val bestW = engine.careerStats.bestWaveForMap(i)
            textPaint.textSize = (ch * 0.056f).coerceIn(10f, 21f)
            textPaint.color = 0xFFFFB452.toInt()
            canvas.drawText("MEJOR RONDA: $bestW", r.centerX(), r.bottom - ch * 0.125f, textPaint)

            textPaint.textSize = (ch * 0.052f).coerceIn(10f, 20f)
            textPaint.color = col
            canvas.drawText("[ TOCAR PARA DESPLEGAR ]", r.centerX(), r.bottom - ch * 0.045f, textPaint)
        }

        drawTacticalButton(canvas, backBtnRect, "VOLVER", 0xFFE66B46.toInt(), false)
    }

    private fun line(c: Canvas, value: String, y: Float, size: Float, color: Int = Color.WHITE) {
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = color
        textPaint.textSize = screenH * size
        textPaint.textSize *= minOf(1f,screenW*.78f/textPaint.measureText(value))
        c.drawText(value,screenW/2,screenH*y,textPaint)
    }

    private fun drawGrenade(c: Canvas, g: GameEngine.Grenade, aim: Boolean) {
        strokePaint.strokeWidth = 3f
        strokePaint.color = if (aim) 0xffffcf73.toInt() else 0xffff6232.toInt()
        if (aim) c.drawLine(g.originX,g.originY,g.x,g.y,strokePaint)
        c.drawCircle(g.x,g.y,g.radius,strokePaint)
        fillPaint.color = strokePaint.color
        val t = ((1.2f-g.fuse)*2.5f).coerceIn(0f,1f)
        c.drawCircle(g.originX+(g.x-g.originX)*t,g.originY+(g.y-g.originY)*t,10f,fillPaint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 24f
        textPaint.color = Color.WHITE
        c.drawText(if (aim) "SOLTAR" else (kotlin.math.ceil(g.fuse*10)/10).toString()+" s",g.x,g.y-20,textPaint)
    }

    private fun drawInstruction(c: Canvas, e: GameEngine) {
        val t = e.training
        if (t.step == 0 && (e.intermission <= 0f || e.waveDirector.currentWave != 1)) return
        val gold = 0xffffc165.toInt()
        fillPaint.color = 0xe1111513.toInt()
        c.drawRect(screenW*.18f,screenH*.71f,screenW*.71f,screenH*.79f,fillPaint)
        val msg = if (t.step == 0) "Busca la llave inglesa en el mapa para mejorar tu arma" else t.hint(e.gamepad.connected)
        textPaint.color = gold
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = screenH*.031f
        textPaint.textSize *= minOf(1f,screenW*.50f/textPaint.measureText(msg))
        c.drawText(msg,screenW*.445f,screenH*.76f,textPaint)
        if (t.step == 0) return
        strokePaint.color = gold
        strokePaint.strokeWidth = if (t.elapsed%8f < 1.5f) 6f else 3f
        val pulse = 1f + .12f*sin(t.elapsed*6f)
        if (t.x != e.player.pos.x || t.y != e.player.pos.y) {
            val cam3 = activeCam3D
            val rx: Float
            val ry: Float
            if (cam3 != null && cam3.project(t.x, 0.25f, t.y, screenW, screenH, tmpPt)) {
                rx = tmpPt[0].coerceIn(screenW * .06f, screenW * .94f)
                ry = tmpPt[1].coerceIn(screenH * .18f, screenH * .68f)
            } else {
                rx = (screenW/2+(t.x-cameraX)*zoom).coerceIn(screenW*.06f,screenW*.94f)
                ry = (screenH/2+(t.y-cameraY)*zoom).coerceIn(screenH*.18f,screenH*.68f)
            }
            c.drawCircle(rx,ry,38f*zoom*pulse,strokePaint)
            if (t.step == 1) c.drawText("DESTINO",rx,ry+70f*zoom,textPaint)
        }
        if (e.gamepad.connected) return
        val ctrl = when (t.step) {
            1,2 -> {
                val x = screenW*(if (t.step==1) .14f else .8f)
                val y = screenH*.65f
                strokePaint.color = 0xffb5c8bf.toInt()
                c.drawCircle(x,y,48f*zoom,strokePaint)
                fillPaint.color = 0x99b5c8bf.toInt()
                c.drawCircle(x+sin(t.elapsed*3f)*26f*zoom,y,20f*zoom,fillPaint)
                null
            }
            3 -> e.touch.reloadBtnRect
            4 -> e.touch.dashBtnRect
            5 -> e.touch.bombBtnRect
            6,7 -> if (e.nearbyAction != null) e.touch.interactBtnRect else if (e.player.activeWeapon.mods.isNotEmpty()) e.touch.reloadBtnRect else null
            8 -> if (e.player.activeWeaponIndex == 0) e.touch.swapWeaponBtnRect else null
            else -> null
        }
        if (ctrl != null) c.drawRoundRect(ctrl,12f,12f,strokePaint)
    }

    private fun drawShop(c: Canvas, e: GameEngine) {
        drawDimBackdrop(c)
        val gold = 0xffffb452.toInt()
        val w = e.player.activeWeapon
        when (e.shop.kind) {
            InteractableKind.WALL_WEAPON -> {
                atlas.weapon(c, requireNotNull(e.shop.weaponId).ordinal, screenW * 0.5f, screenH * 0.30f, minOf(screenW * 0.24f, screenH * 0.42f))
            }
            InteractableKind.WORKBENCH, InteractableKind.PACK_A_PUNCH -> {
                atlas.weapon(c, w.id.ordinal, screenW * 0.105f, screenH * 0.145f, minOf(screenW * 0.14f, screenH * 0.22f))
            }
            else -> {
                atlas.station3d(c, e.shop.kind.ordinal, screenW * 0.105f, screenH * 0.145f, screenH * 0.14f)
            }
        }
        val title = if (e.shop.perkType != null) "VENTAJAS  " + e.player.perkCount() + "/4" else e.shop.label
        line(c, title + "    /    " + e.player.essence + " PTS", .115f, .052f, gold)
        line(c, w.activeName + "   •   " + w.mods.joinToString("   /   ") { it.title }.ifEmpty { "Sin accesorios" }, .18f, .028f)
        for ((i, item) in e.offers.withIndex()) {
            val left = if (e.offers.size <= 4) .345f else .18f + (i / 4) * .33f
            val top = .235f + (i % 4) * .098f + maxOf(0, 4 - e.offers.size) * .049f
            rows[i].offsetTo(screenW * left, screenH * top)
            val color = if (item.blocked != null || item.cost > e.player.essence) 0xffb49a86.toInt() else gold
            drawTacticalButton(c, rows[i], item.name + "   " + item.cost, color, i == e.menuFocusIndex)
            val badge = when (e.shop.kind) {
                InteractableKind.PERK_MACHINE -> requireNotNull(e.shop.perkType).ordinal + 4 * i
                InteractableKind.SUPPLY -> when (i) { 0 -> 8; 1 -> 9; else -> 7 }
                else -> -1
            }
            if (badge >= 0) atlas.badge(c, badge, rows[i].left - screenH * .06f, rows[i].centerY(), screenH * .08f)
        }
        val item = e.offers[e.menuFocusIndex]
        line(c, item.detail, .68f, .033f)
        val left = e.player.essence - item.cost
        val reason = item.blocked ?: if (left < 0) "Faltan " + -left + " puntos" else null
        line(c, reason ?: "Saldo tras la compra   " + left + " PTS", .75f, .032f, if (reason == null) gold else 0xffff8866.toInt())
        drawTacticalButton(c, primary, if (reason == null) "CONFIRMAR" else "NO DISPONIBLE", gold, reason == null)
        drawTacticalButton(c, secondary, "VOLVER", Color.WHITE, false)
    }

    fun guideSelection(engine: GameEngine, x: Float, y: Float): Int {
        val map = engine.map
        return map.interactables.indices.minBy { i ->
            val st = map.interactables[i]
            hypot(guideMap.left + st.x / map.width * guideMap.width() - x,
                guideMap.top + st.y / map.height * guideMap.height() - y)
        }
    }

    private fun drawFieldGuide(c: Canvas, e: GameEngine) {
        val gold = 0xffffb452.toInt()
        val m = e.map
        val st = m.interactables[e.guidePage]
        val door = m.doors.firstOrNull { it.unlocksZoneB == st.zoneId }
        val zone = m.zones.first { it.id == st.zoneId }
        val width = minOf(screenW * .53f, screenH * .58f * m.width / m.height)
        val height = width * m.height / m.width
        val cx = screenW * .32f
        val cy = screenH * .45f
        guideMap.set(cx - width / 2, cy - height / 2, cx + width / 2, cy + height / 2)
        line(c, m.mapId.title + "   /   PLANO TÁCTICO", .1f, .048f, gold)
        drawTacticalMinimap(c, e, guideMap)
        if (st.kind == InteractableKind.WALL_WEAPON && st.weaponId != null) {
            atlas.weapon(c, st.weaponId.ordinal, screenW * .78f, screenH * .29f, minOf(screenW * .22f, screenH * .34f))
        } else {
            atlas.station3d(c, st.kind.ordinal, screenW * .78f, screenH * .29f, screenH * .25f)
        }
        fun note(text: String, y: Float, color: Int = Color.WHITE) {
            textPaint.color = color
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = screenH * .033f
            textPaint.textSize *= minOf(1f, screenW * .34f / textPaint.measureText(text))
            c.drawText(text, screenW * .78f, screenH * y, textPaint)
        }
        note(st.label, .455f, gold)
        note(zone.name, .51f)
        val info = when {
            !m.isZoneUnlocked(st.zoneId) && door != null -> "Abre " + door.label + " • " + door.cost + " PTS"
            st.requiresPower && !m.powerOn -> "Activa el generador"
            st.used -> if (st.kind == InteractableKind.SALVAGE) "Agotado" else "En línea"
            st.cooldownTimer > 0 -> "Recargando"
            st.perkType != null -> "También ofrece " + PerkType.entries[st.perkType.ordinal + 4].title
            st.kind == InteractableKind.BRAZIER -> "600 PTS • Incendia a los enemigos cercanos"
            st.kind == InteractableKind.CRYO -> "450 PTS • Congela durante 4 s"
            st.kind == InteractableKind.SALVAGE -> "Munición y placa • Un solo uso"
            st.kind == InteractableKind.SUPPLY -> "Munición, placas y granadas"
            st.kind == InteractableKind.WORKBENCH -> "Dos accesorios por arma"
            st.cost > 0 -> "Desde " + st.cost + " PTS"
            else -> "Sector abierto"
        }
        note(info, .59f, gold)
        note(if (e.gamepad.connected) "Usa la cruceta para explorar" else "Toca una estación para verla", .72f)
        drawTacticalButton(c, primary, "SIGUIENTE PUESTO", gold, true)
        drawTacticalButton(c, secondary, "VOLVER", Color.WHITE, false)
    }

    private fun drawHowToPlay(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val gold = 0xffffb452.toInt()
        val guide = engine.guide
        val intro = engine.state == GameState.TRAINING_PROMPT
        if (guide) {
            drawFieldGuide(canvas, engine)
            return
        }
        line(canvas, if (intro) "INSTRUCCIÓN   /   BÚNKER 17" else "GUÍA DE SUPERVIVENCIA", .15f, .054f, gold)
        val lines = listOf(
            "El stick izquierdo mueve al personaje. El derecho apunta y dispara.",
            "Toca la munición para recargar. Toca el arma para cambiar. En mando usa R3 e Y.",
            "Mantén GRANADA o L1, apunta y suelta. Esquiva con EVADIR o A.",
            "Acércate y toca el botón central o pulsa X. Compra accesorios en la llave inglesa.",
            "El entrenamiento usa puntos de práctica y no afecta a tus récords.")
        lines.forEachIndexed { i, v -> line(canvas, v, .285f + i * .099f, .032f) }
        drawTacticalButton(canvas, primary, "ENTRENAR", gold, engine.menuFocusIndex == 0)
        drawTacticalButton(canvas, secondary, if (intro) "IR A LA PARTIDA" else "VOLVER", Color.WHITE, engine.menuFocusIndex == 1)
    }

    private fun drawPauseOverlay(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val s = (screenH / 1080f).coerceIn(0.40f, 1.35f)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = (60f * s).coerceAtLeast(22f)
        textPaint.color = 0xFFE7E2D3.toInt()
        canvas.drawText("PAUSA", screenW * 0.5f, screenH * 0.16f, textPaint)

        drawTacticalButton(canvas, pauseResumeRect, "REANUDAR", 0xFFE7E2D3.toInt(), engine.menuFocusIndex == 0)
        drawTacticalButton(canvas, pauseRestartRect, "REINICIAR MAPA", 0xFFA3B949.toInt(), engine.menuFocusIndex == 1)
        drawTacticalButton(canvas, pauseSettingsRect, "AJUSTES", 0xFFFFB452.toInt(), engine.menuFocusIndex == 2)
        drawTacticalButton(canvas, guideBtn, "GUÍA", Color.WHITE, engine.menuFocusIndex == 4)
        drawTacticalButton(canvas, pauseMenuRect, if (engine.training.step > 0) "SALTAR TUTORIAL" else "MENÚ PRINCIPAL", 0xFFE66B46.toInt(), engine.menuFocusIndex == 3)
    }

    private fun drawGameOverOverlay(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val cx = screenW * 0.5f
        val s = (screenH / 1080f).coerceIn(0.40f, 1.35f)
        val completed = (engine.waveDirector.currentWave - 1).coerceAtLeast(0)
        val headline = when (completed) {
            0 -> "CAÍSTE EN LA RONDA 1"
            1 -> "COMPLETASTE 1 RONDA"
            else -> "COMPLETASTE $completed RONDAS"
        }

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = (64f * s).coerceAtLeast(22f)
        textPaint.color = 0xFFE66B46.toInt()
        canvas.drawText(headline, cx, screenH * 0.155f, textPaint)

        if (engine.isNewHighScore) {
            textPaint.textSize = (26f * s).coerceAtLeast(12f)
            textPaint.color = 0xFFFFB452.toInt()
            canvas.drawText("★ ¡NUEVO RÉCORD PERSONAL! ★", cx, screenH * 0.225f, textPaint)
        }

        val mins = engine.runElapsedSec.toInt() / 60
        val secs = engine.runElapsedSec.toInt() % 60
        val statsLines = arrayOf(
            "SECTOR: ${engine.map.mapId.title}   |   RONDA ALCANZADA: ${engine.waveDirector.currentWave}   |   PUERTAS: ${engine.doorsOpenedThisRun}",
            "PUNTUACIÓN: ${engine.score}   (RÉCORD: ${engine.careerStats.highScore})",
            "BAJAS: ${engine.killsThisRun}   |   MEJOR COMBO: x${engine.combo.bestStreak}   |   VENTAJAS: ${engine.player.perkCount()}/4",
            "ARMA FINAL: ${engine.player.activeWeapon.activeName}   |   TIEMPO: ${String.format("%02d:%02d", mins, secs)}"
        )
        var y = screenH * 0.33f
        val step = screenH * 0.095f
        for (stat in statsLines) {
            textPaint.color = Color.WHITE
            textPaint.textSize = (26f * s).coerceAtLeast(12f)
            textPaint.textSize *= minOf(1f, screenW * 0.88f / textPaint.measureText(stat))
            canvas.drawText(stat, cx, y, textPaint)
            y += step
        }

        drawTacticalButton(canvas, gameOverRetryRect, "REINTENTAR", 0xFFE7E2D3.toInt(), engine.menuFocusIndex == 0)
        drawTacticalButton(canvas, gameOverMenuRect, "MENÚ", 0xFFE66B46.toInt(), engine.menuFocusIndex == 1)
    }

    private fun drawSettingsOverlay(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val cx = screenW * 0.5f
        val s = (screenH / 1080f).coerceIn(0.40f, 1.35f)
        val st = engine.settings

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = (50f * s).coerceAtLeast(20f)
        textPaint.color = 0xFFE66B46.toInt()
        canvas.drawText("AJUSTES", cx, screenH * 0.13f, textPaint)

        drawSliderRow(canvas, setMusicBarRect, setMusicMuteRect, "MÚSICA", st.musicVolume, st.musicMuted, 0xFFE7E2D3.toInt(), s)
        drawSliderRow(canvas, setSfxBarRect, setSfxMuteRect, "EFECTOS", st.sfxVolume, st.sfxMuted, 0xFFA3B949.toInt(), s)

        drawTacticalButton(
            canvas, setVibRect,
            "VIBRACIÓN: ${if (st.vibrationEnabled) "ACTIVADA" else "DESACTIVADA"}",
            if (st.vibrationEnabled) 0xFFE7E2D3.toInt() else 0xFF667788.toInt(), false
        )
        drawTacticalButton(
            canvas, setShakeRect,
            "TEMBLOR: ${if (st.screenShakeEnabled) "ACTIVADO" else "DESACTIVADO"}",
            if (st.screenShakeEnabled) 0xFFA3B949.toInt() else 0xFF667788.toInt(), false
        )

        val level = when (st.quality) { 0 -> "BAJOS"; 1 -> "MEDIOS"; else -> "ALTOS" }
        drawTacticalButton(canvas, setQualityRect, "GRÁFICOS  $level", Color.WHITE, false)
        drawTacticalButton(canvas, setBloodRect, if (st.blood) "SANGRE  SÍ" else "SANGRE  NO", Color.WHITE, false)
        drawTacticalButton(canvas, backBtnRect, "VOLVER", 0xFFE7E2D3.toInt(), true)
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

        drawTacticalButton(
            canvas, muteRect,
            if (muted) "MUTE" else "ON",
            if (muted) 0xFFFF3355.toInt() else color,
            false
        )
    }

    private fun drawTacticalButton(canvas: Canvas, rect: RectF, label: String, color: Int, highlighted: Boolean) {
        fillPaint.color = if (highlighted) 0xffe8ab57.toInt() else 0xe1222825.toInt()
        canvas.drawRect(rect, fillPaint)
        fillPaint.color = if (highlighted) Color.WHITE else color
        canvas.drawRect(rect.left, rect.top, rect.left + 5f, rect.bottom, fillPaint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = rect.height() * 0.36f
        textPaint.textSize *= minOf(1f, (rect.width() - 24f) / textPaint.measureText(label))
        textPaint.color = if (highlighted) 0xff141615.toInt() else Color.WHITE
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
