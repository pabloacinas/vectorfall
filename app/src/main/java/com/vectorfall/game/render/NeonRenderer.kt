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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-contrast layered-glow neon renderer for VECTORFALL.
 * Uses pre-allocated Paint/Path/RectF objects for smooth 60 FPS with zero GC churn.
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
    private val rng = Random(1337)

    // Interactive UI button hitboxes (read by GameEngine)
    val menuPlayRect = RectF()
    val menuHowToRect = RectF()
    val menuSettingsRect = RectF()
    val backBtnRect = RectF()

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
            intArrayOf(Color.TRANSPARENT, Color.argb(40, 0, 0, 12), Color.argb(175, 2, 4, 10)),
            floatArrayOf(0.55f, 0.82f, 1.0f),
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
        menuPlayRect.set(cx - btnW * 0.5f, cy + btnH * 0.15f, cx + btnW * 0.5f, cy + btnH * 1.15f)
        menuHowToRect.set(cx - btnW * 0.5f, menuPlayRect.bottom + gap, cx + btnW * 0.5f, menuPlayRect.bottom + gap + btnH)
        menuSettingsRect.set(cx - btnW * 0.5f, menuHowToRect.bottom + gap, cx + btnW * 0.5f, menuHowToRect.bottom + gap + btnH)

        // Shared back button
        val backW = (screenW * 0.18f).coerceIn(220f, 320f)
        val backH = (screenH * 0.085f).coerceIn(60f, 88f)
        backBtnRect.set(cx - backW * 0.5f, screenH - backH - screenH * 0.055f, cx + backW * 0.5f, screenH - screenH * 0.055f)

        // Pause buttons
        val pTop = cy - btnH * 1.6f
        pauseResumeRect.set(cx - btnW * 0.5f, pTop, cx + btnW * 0.5f, pTop + btnH)
        pauseRestartRect.set(cx - btnW * 0.5f, pauseResumeRect.bottom + gap, cx + btnW * 0.5f, pauseResumeRect.bottom + gap + btnH)
        pauseSettingsRect.set(cx - btnW * 0.5f, pauseRestartRect.bottom + gap, cx + btnW * 0.5f, pauseRestartRect.bottom + gap + btnH)
        pauseMenuRect.set(cx - btnW * 0.5f, pauseSettingsRect.bottom + gap, cx + btnW * 0.5f, pauseSettingsRect.bottom + gap + btnH)

        // Game Over buttons
        val goY = screenH * 0.76f
        val goW = btnW * 0.85f
        gameOverRetryRect.set(cx - goW - 24f, goY, cx - 24f, goY + btnH)
        gameOverMenuRect.set(cx + 24f, goY, cx + goW + 24f, goY + btnH)

        // Upgrade cards (3 side-by-side)
        val cardW = (screenW * 0.255f).coerceIn(260f, 460f)
        val cardH = (screenH * 0.52f).coerceIn(320f, 540f)
        val cardGap = screenW * 0.03f
        val totalW = cardW * 3f + cardGap * 2f
        val startX = cx - totalW * 0.5f
        val cardTop = cy - cardH * 0.44f
        for (i in 0 until 3) {
            val l = startX + i * (cardW + cardGap)
            upgradeCardRects[i].set(l, cardTop, l + cardW, cardTop + cardH)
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
    }

    fun render(canvas: Canvas, engine: GameEngine) {
        // 1. Deep space AMOLED black-blue base
        canvas.drawColor(Color.rgb(5, 7, 14))

        // 2. World space camera transform
        val viewScale = minOf(screenW / 1420f, screenH / 800f).coerceIn(0.65f, 1.45f)
        val shakeAmp = engine.screenShake * engine.screenShake * 28f
        val shakeX = if (shakeAmp > 0.2f) (rng.nextFloat() * 2f - 1f) * shakeAmp else 0f
        val shakeY = if (shakeAmp > 0.2f) (rng.nextFloat() * 2f - 1f) * shakeAmp else 0f

        canvas.save()
        canvas.translate(screenW * 0.5f + shakeX, screenH * 0.5f + shakeY)
        canvas.scale(viewScale, viewScale)
        if (engine.state == GameState.MAIN_MENU || engine.state == GameState.HOW_TO_PLAY || engine.state == GameState.SETTINGS) {
            canvas.translate(-GameConfig.ARENA_WIDTH * 0.5f, -GameConfig.ARENA_HEIGHT * 0.5f)
        } else {
            canvas.translate(-engine.camPos.x, -engine.camPos.y)
        }

        // Draw deformable neon grid + arena border
        engine.grid.draw(canvas)
        drawArenaBorder(canvas, engine.uiAnimTime)

        if (engine.state == GameState.PLAYING || engine.state == GameState.PAUSED ||
            engine.state == GameState.UPGRADE_SELECT || engine.state == GameState.GAME_OVER
        ) {
            drawPortals(canvas, engine)
            drawMines(canvas, engine)
            drawPickups(canvas, engine)
            drawParticles(canvas, engine)
            drawProjectiles(canvas, engine)
            drawEnemies(canvas, engine)
            drawPlayer(canvas, engine)
            drawFloatTexts(canvas, engine)
        } else {
            drawParticles(canvas, engine)
        }
        canvas.restore()

        // 3. Screen-space post-processing: vignette + damage/bomb flashes
        canvas.drawRect(0f, 0f, screenW, screenH, vignettePaint)

        if (engine.damageFlash > 0.01f) {
            fillPaint.color = Color.argb((engine.damageFlash * 115f).toInt().coerceIn(0, 150), 255, 24, 58)
            canvas.drawRect(0f, 0f, screenW, screenH, fillPaint)
        }
        if (engine.bombFlash > 0.01f) {
            fillPaint.color = Color.argb((engine.bombFlash * 155f).toInt().coerceIn(0, 180), 210, 245, 255)
            canvas.drawRect(0f, 0f, screenW, screenH, fillPaint)
        }

        // 4. HUD / Overlays
        when (engine.state) {
            GameState.MAIN_MENU -> drawMainMenu(canvas, engine)
            GameState.HOW_TO_PLAY -> drawHowToPlay(canvas, engine)
            GameState.PLAYING -> drawGameplayHud(canvas, engine)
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
    // WORLD OBJECT RENDERING (Layered Neon Glow)
    // =========================================================================
    private fun drawArenaBorder(canvas: Canvas, t: Float) {
        val pulse = (sin(t * 2.5f) * 20f).toInt()
        drawNeonRect(canvas, 0f, 0f, GameConfig.ARENA_WIDTH, GameConfig.ARENA_HEIGHT, Color.rgb(0, 210 + pulse, 255), 4f)
    }

    private fun drawPortals(canvas: Canvas, engine: GameEngine) {
        engine.portals.forEachActive { _, portal ->
            val u = 1f - (portal.timer / portal.duration).coerceIn(0f, 1f)
            val r = (1f - u) * 54f + 12f
            val col = if (portal.enemyType == EnemyType.BOSS) 0xFFFF2A85.toInt() else 0xFFAA44FF.toInt()
            drawNeonCircle(canvas, portal.pos.x, portal.pos.y, r, col, 3f, 0.7f + u * 0.3f)
            // Crosshair X
            strokePaint.color = col
            strokePaint.alpha = (180 * u).toInt().coerceIn(40, 220)
            strokePaint.strokeWidth = 2.5f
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
            // Subtle danger radius ring
            strokePaint.color = col
            strokePaint.alpha = (42 + pulse * 55).toInt()
            strokePaint.strokeWidth = 2f
            canvas.drawCircle(m.pos.x, m.pos.y, m.blastRadius * 0.8f, strokePaint)
            drawNeonCircle(canvas, m.pos.x, m.pos.y, m.radius, col, 3.2f)
        }
    }

    private fun drawPickups(canvas: Canvas, engine: GameEngine) {
        engine.pickups.forEachActive { _, p ->
            val bob = sin(p.age * 6f) * 3.5f
            val r = if (p.type == PickupType.SCORE_GEM) 9f else 15f
            val alpha = if (p.life < 2.2f) (0.4f + 0.6f * sin(p.age * 18f)).coerceIn(0.2f, 1f) else 1f
            canvas.save()
            canvas.translate(p.pos.x, p.pos.y + bob)
            canvas.rotate((p.age * 90f) % 360f)
            drawNeonDiamond(canvas, 0f, 0f, r, p.type.color, 2.8f, alpha)
            canvas.restore()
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
                    fillPaint.alpha = (a * 0.35f).toInt()
                    canvas.drawCircle(p.pos.x, p.pos.y, r * 2.4f, fillPaint)
                    fillPaint.color = Color.WHITE
                    fillPaint.alpha = a
                    canvas.drawCircle(p.pos.x, p.pos.y, r, fillPaint)
                }
                ParticleKind.RING -> {
                    val radius = p.size + (p.endSize - p.size) * (1f - u)
                    drawNeonCircle(canvas, p.pos.x, p.pos.y, radius, p.color, 3.5f * u + 1f, u)
                }
                ParticleKind.SHARD -> {
                    val s = p.size * (0.4f + 0.6f * u)
                    val dx = cos(p.angle) * s
                    val dy = sin(p.angle) * s
                    strokePaint.color = p.color
                    strokePaint.alpha = a
                    strokePaint.strokeWidth = 3f
                    canvas.drawLine(p.pos.x - dx, p.pos.y - dy, p.pos.x + dx, p.pos.y + dy, strokePaint)
                }
                ParticleKind.GHOST -> {
                    canvas.save()
                    canvas.translate(p.pos.x, p.pos.y)
                    canvas.rotate(Math.toDegrees(p.angle.toDouble()).toFloat())
                    drawShipSilhouette(canvas, p.size, p.color, u * 0.55f)
                    canvas.restore()
                }
            }
        }
    }

    private fun drawProjectiles(canvas: Canvas, engine: GameEngine) {
        engine.playerBullets.forEachActive { _, b ->
            // Glowing laser streak from prevPos to pos
            strokePaint.color = b.color
            strokePaint.alpha = 80
            strokePaint.strokeWidth = b.radius * 2.5f
            canvas.drawLine(b.prevPos.x, b.prevPos.y, b.pos.x, b.pos.y, strokePaint)

            strokePaint.alpha = 235
            strokePaint.strokeWidth = b.radius * 1.1f
            canvas.drawLine(b.prevPos.x, b.prevPos.y, b.pos.x, b.pos.y, strokePaint)

            fillPaint.color = Color.WHITE
            fillPaint.alpha = 255
            canvas.drawCircle(b.pos.x, b.pos.y, b.radius * 0.55f, fillPaint)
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

            // Charger telegraph laser line
            if (e.type == EnemyType.CHARGER && e.isTelegraphing) {
                strokePaint.color = 0xFFFF2244.toInt()
                strokePaint.alpha = 165
                strokePaint.strokeWidth = 3f
                canvas.drawLine(
                    e.pos.x, e.pos.y,
                    e.pos.x + cos(e.targetAngle) * 420f,
                    e.pos.y + sin(e.targetAngle) * 420f,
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
                EnemyType.BOSS -> {
                    drawBossGeometry(canvas, e, baseCol)
                }
            }
            canvas.restore()

            // Orbiter directional frontal energy shield arc (world-space angle)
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
        drawNeonPolygon(canvas, 6, boss.radius, col, 4.8f)
        canvas.save()
        canvas.rotate(-Math.toDegrees(boss.angle.toDouble()).toFloat() * 1.8f)
        drawNeonPolygon(canvas, 3, boss.radius * 0.72f, 0xFFFFAA00.toInt(), 3.6f)
        canvas.restore()
        drawNeonCircle(canvas, 0f, 0f, boss.radius * 0.30f, Color.WHITE, 3.2f)
    }

    private fun drawPlayer(canvas: Canvas, engine: GameEngine) {
        val p = engine.player

        // Neon motion ribbon trail
        if (p.trailCount >= 2) {
            val size = p.trailX.size
            for (i in 0 until p.trailCount - 1) {
                val i1 = (p.trailHead - p.trailCount + i + size) % size
                val i2 = (i1 + 1) % size
                val frac = (i + 1f) / p.trailCount
                strokePaint.color = if (p.overdriveTimer > 0f) 0xFFFF44F0.toInt() else 0xFF00F0FF.toInt()
                strokePaint.alpha = (frac * 150f).toInt()
                strokePaint.strokeWidth = frac * 11f
                canvas.drawLine(p.trailX[i1], p.trailY[i1], p.trailX[i2], p.trailY[i2], strokePaint)
            }
        }

        // Shield aura ring
        if (p.shield > 0) {
            val pulse = 0.75f + 0.25f * sin(engine.uiAnimTime * 5f)
            drawNeonCircle(canvas, p.pos.x, p.pos.y, p.radius + 11f, 0xFF44AAFF.toInt(), 2.4f, pulse * 0.75f)
        }

        // Invulnerability blink
        val blinkAlpha = if (p.invulnTimer > 0f && !p.isDashing) {
            if (((engine.uiAnimTime * 20f).toInt() % 2) == 0) 0.45f else 1f
        } else 1f

        val shipCol = when {
            p.hurtFlash > 0.2f -> 0xFFFF3355.toInt()
            p.overdriveTimer > 0f -> 0xFFFF44F0.toInt()
            else -> 0xFF00F0FF.toInt()
        }

        canvas.save()
        canvas.translate(p.pos.x, p.pos.y)
        canvas.rotate(Math.toDegrees(p.aimAngle.toDouble()).toFloat())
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

    private fun drawFloatTexts(canvas: Canvas, engine: GameEngine) {
        engine.floatTexts.forEachActive { _, ft ->
            val u = (ft.life / ft.maxLife).coerceIn(0f, 1f)
            textPaint.textSize = 24f * ft.scale
            textPaint.color = ft.color
            textPaint.alpha = (u * 255f).toInt()
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(ft.text, ft.pos.x, ft.pos.y, textPaint)
        }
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
    // GAMEPLAY HUD + VIRTUAL TWIN-STICKS + BOSS BAR
    // =========================================================================
    private fun drawGameplayHud(canvas: Canvas, engine: GameEngine) {
        val margin = screenH * 0.038f
        val hudScale = (screenH / 1080f).coerceIn(0.65f, 1.35f)

        // Top-Left: Score, Combo Multiplier, Lives & Shield
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = 44f * hudScale
        textPaint.color = Color.WHITE
        canvas.drawText(String.format("%07d", engine.score), margin, margin + 40f * hudScale, textPaint)

        // Combo badge + decay bar
        if (engine.combo.streak > 0) {
            textPaint.textSize = 26f * hudScale
            textPaint.color = 0xFFFFD500.toInt()
            canvas.drawText("COMBO x${engine.combo.multiplier} (${engine.combo.streak})", margin, margin + 74f * hudScale, textPaint)
            val barW = 210f * hudScale
            val barY = margin + 84f * hudScale
            fillPaint.color = Color.argb(90, 255, 255, 255)
            canvas.drawRect(margin, barY, margin + barW, barY + 6f * hudScale, fillPaint)
            fillPaint.color = 0xFFFFD500.toInt()
            canvas.drawRect(margin, barY, margin + barW * engine.combo.timerProgress, barY + 6f * hudScale, fillPaint)
        }

        // Lives (magenta diamonds) & Shields (cyan circles)
        val pipY = margin + 118f * hudScale
        var pipX = margin + 12f * hudScale
        for (i in 0 until engine.player.lives) {
            drawNeonDiamond(canvas, pipX, pipY, 11f * hudScale, 0xFFFF2A85.toInt(), 2.2f)
            pipX += 30f * hudScale
        }
        pipX += 14f * hudScale
        for (i in 0 until engine.player.maxShield) {
            val active = i < engine.player.shield
            drawNeonCircle(canvas, pipX, pipY, 10f * hudScale, if (active) 0xFF44AAFF.toInt() else 0xFF334466.toInt(), 2f, if (active) 1f else 0.4f)
            pipX += 28f * hudScale
        }

        // Top-Center: Wave indicator or Boss Health Bar
        val boss = engine.activeBoss
        if (boss != null) {
            val bw = screenW * 0.42f
            val bh = 22f * hudScale
            val bx = (screenW - bw) * 0.5f
            val by = margin + 30f * hudScale
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 24f * hudScale
            textPaint.color = 0xFFFF2A85.toInt()
            canvas.drawText("JEFE // ARCONTE VECTORIAL", screenW * 0.5f, by - 8f * hudScale, textPaint)
            fillPaint.color = Color.argb(130, 30, 8, 22)
            canvas.drawRect(bx, by, bx + bw, by + bh, fillPaint)
            val hpFrac = (boss.hp / boss.maxHp).coerceIn(0f, 1f)
            fillPaint.color = 0xFFFF2A85.toInt()
            canvas.drawRect(bx, by, bx + bw * hpFrac, by + bh, fillPaint)
            drawNeonRect(canvas, bx, by, bx + bw, by + bh, 0xFFFF2A85.toInt(), 2f)
        } else {
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 30f * hudScale
            textPaint.color = 0xFF00F0FF.toInt()
            canvas.drawText("OLEADA ${engine.waveDirector.currentWave}", screenW * 0.5f, margin + 36f * hudScale, textPaint)
        }

        // Active temporary power-up pills
        var pPillY = margin + 72f * hudScale
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 20f * hudScale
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

        // Wave announcement banner
        if (engine.waveBannerTimer > 0f) {
            val a = (engine.waveBannerTimer / 0.6f).coerceIn(0f, 1f)
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 54f * hudScale
            textPaint.color = Color.WHITE
            textPaint.alpha = (a * 255).toInt()
            canvas.drawText(engine.waveBannerText, screenW * 0.5f, screenH * 0.30f, textPaint)
            textPaint.textSize = 24f * hudScale
            textPaint.color = 0xFF00F0FF.toInt()
            textPaint.alpha = (a * 230).toInt()
            canvas.drawText(engine.waveBannerSub, screenW * 0.5f, screenH * 0.30f + 38f * hudScale, textPaint)
            textPaint.alpha = 255
        }

        // Pause Button (top-right)
        drawHudButton(canvas, engine.touch.pauseBtnRect, "||", 0xFF00F0FF.toInt(), 1f, false)

        // Dash Button (bottom-right) with radial cooldown arc
        val dashProg = engine.player.dashCooldown.progress
        drawHudButton(canvas, engine.touch.dashBtnRect, "DASH", 0xFF00F0FF.toInt(), dashProg, engine.touch.dashPressedVisual)

        // Bomb Button (above Dash) with remaining charge count
        val hasBomb = engine.player.bombs > 0
        drawHudButton(
            canvas,
            engine.touch.bombBtnRect,
            "EMP:${engine.player.bombs}",
            if (hasBomb) 0xFFFF5533.toInt() else 0xFF444455.toInt(),
            if (hasBomb) 1f else 0.25f,
            engine.touch.bombPressedVisual
        )

        // Virtual Twin-Sticks
        val t = engine.touch
        if (t.leftPointerId != -1) {
            drawVirtualStick(canvas, t.leftOriginX, t.leftOriginY, t.leftKnobX, t.leftKnobY, t.stickRadius, 0xFF00F0FF.toInt())
        }
        if (t.rightPointerId != -1) {
            drawVirtualStick(canvas, t.rightOriginX, t.rightOriginY, t.rightKnobX, t.rightKnobY, t.stickRadius, 0xFFFF2A85.toInt())
        }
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
    // MENUS & OVERLAYS (Main Menu, How-To-Play, Pause, Upgrades, Settings, GameOver)
    // =========================================================================
    private fun drawMainMenu(canvas: Canvas, engine: GameEngine) {
        val cx = screenW * 0.5f
        val scale = (screenH / 1080f).coerceIn(0.65f, 1.35f)
        val pulse = sin(engine.uiAnimTime * 3.2f) * 6f

        // Title with neon double-layer glow
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 112f * scale
        textPaint.color = 0x66FF2A85
        canvas.drawText("VECTORFALL", cx + 4f, screenH * 0.28f + 4f + pulse, textPaint)
        textPaint.color = 0xFF00F0FF.toInt()
        canvas.drawText("VECTORFALL", cx, screenH * 0.28f + pulse, textPaint)

        textPaint.textSize = 26f * scale
        textPaint.color = 0xFFAACCFF.toInt()
        canvas.drawText("TWIN-STICK NEON ARCADE // OFFLINE", cx, screenH * 0.355f, textPaint)

        // Persistent High Score strip
        textPaint.textSize = 24f * scale
        textPaint.color = 0xFFFFD500.toInt()
        canvas.drawText(
            "RÉCORD: ${engine.careerStats.highScore}   |   MEJOR OLEADA: ${engine.careerStats.bestWave}   |   MEJOR COMBO: ${engine.careerStats.bestCombo}",
            cx, screenH * 0.43f, textPaint
        )

        drawNeonButton(canvas, menuPlayRect, "JUGAR", 0xFF00F0FF.toInt(), engine.menuFocusIndex == 0)
        drawNeonButton(canvas, menuHowToRect, "CÓMO JUGAR", 0xFF00FFAA.toInt(), engine.menuFocusIndex == 1)
        drawNeonButton(canvas, menuSettingsRect, "AJUSTES", 0xFFFF2A85.toInt(), engine.menuFocusIndex == 2)

        if (engine.gamepad.connected) {
            textPaint.textSize = 20f * scale
            textPaint.color = 0xFF88FFAA.toInt()
            canvas.drawText("MANDO DETECTADO • USA D-PAD / STICK + A", cx, screenH * 0.955f, textPaint)
        }
    }

    private fun drawHowToPlay(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val cx = screenW * 0.5f
        val s = (screenH / 1080f).coerceIn(0.65f, 1.35f)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 52f * s
        textPaint.color = 0xFF00F0FF.toInt()
        canvas.drawText("CÓMO JUGAR", cx, screenH * 0.12f, textPaint)

        val lines = arrayOf(
            "TÁCTIL: Mitad izquierda = Mover  |  Mitad derecha = Apuntar y disparar",
            "BOTONES: DASH (invulnerabilidad breve)  •  EMP (bomba radial)  •  || (Pausa)",
            "MANDO: Stick Izq = Mover  |  Stick Der = Disparar  |  R1/A/L2 = Dash  |  L1/B/R2 = EMP",
            "ENEMIGOS: Perseguidor, Errante, Divisor, Cargador, Orbitador (escudo frontal), Minero",
            "JEFES: Aparecen cada 5 oleadas con patrones de ataque y barra de vida",
            "PROGRESIÓN: Al limpiar cada oleada elige 1 de 3 mejoras roguelite acumulables"
        )
        textPaint.textSize = 25f * s
        var y = screenH * 0.25f
        for (i in lines.indices) {
            textPaint.color = if (i % 2 == 0) Color.WHITE else 0xFFAADDEE.toInt()
            canvas.drawText(lines[i], cx, y, textPaint)
            y += 66f * s
        }

        drawNeonButton(canvas, backBtnRect, "VOLVER", 0xFF00F0FF.toInt(), true)
    }

    private fun drawPauseOverlay(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val s = (screenH / 1080f).coerceIn(0.65f, 1.35f)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 62f * s
        textPaint.color = 0xFF00F0FF.toInt()
        canvas.drawText("PAUSA", screenW * 0.5f, screenH * 0.19f, textPaint)

        drawNeonButton(canvas, pauseResumeRect, "REANUDAR", 0xFF00F0FF.toInt(), engine.menuFocusIndex == 0)
        drawNeonButton(canvas, pauseRestartRect, "REINICIAR", 0xFF00FFAA.toInt(), engine.menuFocusIndex == 1)
        drawNeonButton(canvas, pauseSettingsRect, "AJUSTES", 0xFFFFD500.toInt(), engine.menuFocusIndex == 2)
        drawNeonButton(canvas, pauseMenuRect, "MENÚ PRINCIPAL", 0xFFFF2A85.toInt(), engine.menuFocusIndex == 3)
    }

    private fun drawUpgradeOverlay(canvas: Canvas, engine: GameEngine) {
        drawDimBackdrop(canvas)
        val s = (screenH / 1080f).coerceIn(0.65f, 1.35f)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 50f * s
        textPaint.color = 0xFF00FFAA.toInt()
        canvas.drawText("OLEADA ${engine.waveDirector.currentWave} COMPLETADA", screenW * 0.5f, screenH * 0.13f, textPaint)
        textPaint.textSize = 25f * s
        textPaint.color = Color.WHITE
        canvas.drawText("ELIGE 1 MEJORA ROGUELITE", screenW * 0.5f, screenH * 0.19f, textPaint)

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

            // Word-wrap description neatly in 2 lines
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
        textPaint.textSize = 72f * s
        textPaint.color = 0xFFFF2A85.toInt()
        canvas.drawText("GAME OVER", cx, screenH * 0.17f, textPaint)

        if (engine.isNewHighScore) {
            textPaint.textSize = 28f * s
            textPaint.color = 0xFFFFD500.toInt()
            canvas.drawText("★ ¡NUEVO RÉCORD PERSONAL! ★", cx, screenH * 0.24f, textPaint)
        }

        val mins = engine.runElapsedSec.toInt() / 60
        val secs = engine.runElapsedSec.toInt() % 60
        val statsLines = arrayOf(
            "PUNTUACIÓN: ${engine.score}   (RÉCORD: ${engine.careerStats.highScore})",
            "OLEADA ALCANZADA: ${engine.waveDirector.currentWave}   |   MEJORES OLEADAS: ${engine.careerStats.bestWave}",
            "ENEMIGOS ELIMINADOS: ${engine.killsThisRun}   |   MEJOR COMBO: x${engine.combo.bestStreak}",
            "MEJORAS ACUMULADAS: ${engine.upgrades.totalUpgradesPicked()}   |   DURACIÓN: ${String.format("%02d:%02d", mins, secs)}"
        )
        textPaint.textSize = 27f * s
        var y = screenH * 0.35f
        for (line in statsLines) {
            textPaint.color = Color.WHITE
            canvas.drawText(line, cx, y, textPaint)
            y += 64f * s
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
        canvas.drawRoundRect(RectF(bar.left, bar.top, bar.left + fillW, bar.bottom), 10f, 10f, fillPaint)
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
        textPaint.textSize = rect.height() * 0.38f
        textPaint.color = Color.WHITE
        canvas.drawText(label, rect.centerX(), rect.centerY() + textPaint.textSize * 0.35f, textPaint)
    }

    private fun drawDimBackdrop(canvas: Canvas) {
        fillPaint.color = Color.argb(195, 4, 6, 14)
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
}
