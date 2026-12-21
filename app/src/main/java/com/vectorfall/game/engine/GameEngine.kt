package com.vectorfall.game.engine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.view.KeyEvent
import android.view.MotionEvent
import com.vectorfall.game.audio.AudioSynthEngine
import com.vectorfall.game.audio.HapticsManager
import com.vectorfall.game.audio.SfxType
import com.vectorfall.game.entities.Enemy
import com.vectorfall.game.entities.EnemyType
import com.vectorfall.game.entities.FloatingText
import com.vectorfall.game.entities.Mine
import com.vectorfall.game.entities.Particle
import com.vectorfall.game.entities.ParticleKind
import com.vectorfall.game.entities.Pickup
import com.vectorfall.game.entities.PickupType
import com.vectorfall.game.entities.Player
import com.vectorfall.game.entities.Projectile
import com.vectorfall.game.entities.SpawnPortal
import com.vectorfall.game.input.GamepadController
import com.vectorfall.game.input.InputState
import com.vectorfall.game.input.TouchController
import com.vectorfall.game.math.Collisions
import com.vectorfall.game.math.Vec2
import com.vectorfall.game.persistence.CareerStats
import com.vectorfall.game.persistence.GameSettings
import com.vectorfall.game.persistence.PersistenceManager
import com.vectorfall.game.render.NeonGrid
import com.vectorfall.game.render.NeonRenderer
import com.vectorfall.game.upgrades.UpgradeManager
import com.vectorfall.game.waves.ComboSystem
import com.vectorfall.game.waves.WaveDirector
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Main game simulation & state orchestrator for VECTORFALL.
 * Separates fixed-timestep physics/AI from rendering, input, audio, and persistence.
 */
class GameEngine(context: Context) {

    val persistence = PersistenceManager(context)
    val settings: GameSettings = persistence.loadSettings()
    var careerStats: CareerStats = persistence.loadStats()

    val audio = AudioSynthEngine()
    val haptics = HapticsManager(context)
    val touch = TouchController()
    val gamepad = GamepadController()
    val input = InputState()

    val grid = NeonGrid()
    val player = Player()
    val waveDirector = WaveDirector()
    val combo = ComboSystem()
    val upgrades = UpgradeManager()
    val renderer = NeonRenderer()

    // Zero-GC object pools
    val enemies = ObjectPool(GameConfig.MAX_ENEMIES) { Enemy() }
    val playerBullets = ObjectPool(GameConfig.MAX_PLAYER_BULLETS) { Projectile() }
    val enemyBullets = ObjectPool(GameConfig.MAX_ENEMY_BULLETS) { Projectile() }
    val particles = ObjectPool(GameConfig.MAX_PARTICLES) { Particle() }
    val pickups = ObjectPool(GameConfig.MAX_PICKUPS) { Pickup() }
    val mines = ObjectPool(GameConfig.MAX_MINES) { Mine() }
    val floatTexts = ObjectPool(GameConfig.MAX_FLOAT_TEXTS) { FloatingText() }
    val portals = ObjectPool(GameConfig.MAX_SPAWN_PORTALS) { SpawnPortal() }

    // State & Run Metrics
    @Volatile var state: GameState = GameState.MAIN_MENU
    var previousStateForSettings: GameState = GameState.MAIN_MENU
    var score: Long = 0L
    var killsThisRun: Int = 0
    var runElapsedSec: Float = 0f
    var isNewHighScore: Boolean = false
    var waveBannerTimer: Float = 0f
    var waveBannerText: String = ""
    var waveBannerSub: String = ""

    // Camera & Juice
    val camPos = Vec2(GameConfig.ARENA_WIDTH * 0.5f, GameConfig.ARENA_HEIGHT * 0.5f)
    var screenShake: Float = 0f
    var hitStopTimer: Float = 0f
    var slowMoTimer: Float = 0f
    var damageFlash: Float = 0f
    var bombFlash: Float = 0f
    var uiAnimTime: Float = 0f
    var menuFocusIndex: Int = 0
    var screenW: Float = 1920f
    var screenH: Float = 1080f

    // Reusable temp vectors
    private val tmpVec = Vec2()
    private val rng = Random.Default

    // Active Boss reference (null if no boss on field)
    var activeBoss: Enemy? = null

    init {
        applySettings()
        seedMenuAmbientParticles()
    }

    fun applySettings() {
        audio.musicVolume = settings.musicVolume
        audio.sfxVolume = settings.sfxVolume
        audio.musicMuted = settings.musicMuted
        audio.sfxMuted = settings.sfxMuted
        haptics.enabled = settings.vibrationEnabled
        gamepad.deadzone = settings.gamepadDeadzone
        persistence.saveSettings(settings)
    }

    fun onStart() {
        audio.start()
    }

    fun onResume() {
        audio.resume()
    }

    fun onPause() {
        if (state == GameState.PLAYING) {
            state = GameState.PAUSED
            menuFocusIndex = 0
        }
        touch.reset()
        audio.pause()
    }

    fun onDestroy() {
        audio.stop()
    }

    fun onResize(w: Int, h: Int) {
        screenW = w.toFloat().coerceAtLeast(1f)
        screenH = h.toFloat().coerceAtLeast(1f)
        touch.resize(screenW, screenH)
        renderer.onResize(screenW, screenH)
    }

    fun onTouchEvent(event: MotionEvent): Boolean {
        return touch.onTouchEvent(event, state == GameState.PLAYING, input)
    }

    fun onGenericMotionEvent(event: MotionEvent): Boolean {
        return gamepad.onGenericMotionEvent(event, state == GameState.PLAYING, input)
    }

    fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        return gamepad.onKeyDown(keyCode, event, state == GameState.PLAYING, input)
    }

    fun onBackPressed(): Boolean {
        return when (state) {
            GameState.PLAYING -> {
                state = GameState.PAUSED
                menuFocusIndex = 0
                true
            }
            GameState.PAUSED -> {
                state = GameState.PLAYING
                true
            }
            GameState.HOW_TO_PLAY, GameState.GAME_OVER -> {
                state = GameState.MAIN_MENU
                menuFocusIndex = 0
                true
            }
            GameState.SETTINGS -> {
                state = previousStateForSettings
                menuFocusIndex = 0
                true
            }
            else -> false
        }
    }

    fun startNewRun() {
        player.reset()
        waveDirector.reset()
        combo.reset()
        upgrades.reset()
        grid.reset()

        enemies.clear()
        playerBullets.clear()
        enemyBullets.clear()
        particles.clear()
        pickups.clear()
        mines.clear()
        floatTexts.clear()
        portals.clear()
        activeBoss = null

        score = 0L
        killsThisRun = 0
        runElapsedSec = 0f
        isNewHighScore = false
        screenShake = 0f
        hitStopTimer = 0f
        slowMoTimer = 0f
        damageFlash = 0f
        bombFlash = 0f
        camPos.set(player.pos)

        state = GameState.PLAYING
        beginNextWave()
    }

    private fun beginNextWave() {
        val plan = waveDirector.startNextWave()
        waveBannerTimer = 2.4f
        if (plan.isBossWave) {
            waveBannerText = "OLEADA ${plan.waveNumber} // JEFE"
            waveBannerSub = "ARCONTE VECTORIAL DETECTADO"
            audio.play(SfxType.BOSS_ALERT, 1.0f, 0.02f)
            haptics.bombPulse()
        } else {
            waveBannerText = "OLEADA ${plan.waveNumber}"
            waveBannerSub = when (plan.waveNumber) {
                1 -> "DESTRUYE LA AMENAZA VECTORIAL"
                2 -> "NUEVO ENEMIGO: DIVISOR"
                3 -> "NUEVO ENEMIGO: CARGADOR"
                4 -> "NUEVO ENEMIGO: ORBITADOR CON ESCUDO"
                else -> "OLEADA HOSTIL EN TRANSPORTE"
            }
        }
    }

    /**
     * Fixed-timestep update called at 60Hz from GameLoop.
     */
    fun update(rawDt: Float) {
        uiAnimTime += rawDt

        // Handle UI taps / gamepad nav outside PLAYING
        if (state != GameState.PLAYING) {
            updateNonPlaying(rawDt)
            input.clearLatches()
            return
        }

        // Merge touch + gamepad axes
        val mx = if (hypot(touch.leftAxisX, touch.leftAxisY) > 0.05f) touch.leftAxisX else gamepad.leftX
        val my = if (hypot(touch.leftAxisX, touch.leftAxisY) > 0.05f) touch.leftAxisY else gamepad.leftY
        val ax = if (hypot(touch.rightAxisX, touch.rightAxisY) > 0.05f) touch.rightAxisX else gamepad.rightX
        val ay = if (hypot(touch.rightAxisX, touch.rightAxisY) > 0.05f) touch.rightAxisY else gamepad.rightY

        input.moveX = mx
        input.moveY = my
        input.aimX = ax
        input.aimY = ay
        input.isFiring = hypot(ax, ay) > 0.16f

        if (input.pauseRequested) {
            state = GameState.PAUSED
            menuFocusIndex = 0
            touch.reset()
            input.clearLatches()
            return
        }

        // Hit-stop freezes simulation briefly for heavy impact feel
        if (hitStopTimer > 0f) {
            hitStopTimer -= rawDt
            screenShake = (screenShake - rawDt * 1.4f).coerceAtLeast(0f)
            input.clearLatches()
            return
        }

        // Brief slow-mo on boss kill or bomb detonation
        val dt = if (slowMoTimer > 0f) {
            slowMoTimer -= rawDt
            rawDt * 0.38f
        } else {
            rawDt
        }

        runElapsedSec += dt
        if (waveBannerTimer > 0f) waveBannerTimer = (waveBannerTimer - rawDt).coerceAtLeast(0f)
        if (damageFlash > 0f) damageFlash = (damageFlash - rawDt * 2.4f).coerceAtLeast(0f)
        if (bombFlash > 0f) bombFlash = (bombFlash - rawDt * 2.1f).coerceAtLeast(0f)
        if (screenShake > 0f) screenShake = (screenShake - rawDt * 2.6f).coerceAtLeast(0f)

        // Update BGM intensity dynamically
        audio.intensity = (0.35f + (enemies.activeCount / 32f) * 0.45f + if (activeBoss != null) 0.25f else 0f)
            .coerceIn(0.25f, 1.0f)

        updatePlayer(dt)
        updateWaveDirector(dt)
        updatePortals(dt)
        updateEnemies(dt)
        updateMines(dt)
        updateProjectiles(dt)
        updatePickups(dt)
        updateParticles(dt)
        updateFloatTexts(dt)
        combo.update(dt)
        grid.update(dt)
        updateCamera(dt)

        // Check wave clear -> roguelite upgrade draft
        if (waveDirector.isWaveCleared(enemies.activeCount, portals.activeCount)) {
            val waveBonus = 250 * waveDirector.currentWave
            score += waveBonus
            spawnFloatText(player.pos.x, player.pos.y - 45f, "OLEADA SUPERADA +$waveBonus", 0xFF00FFAA.toInt(), 1.2f, 1.25f)
            upgrades.rollChoices(rng)
            menuFocusIndex = 0
            touch.reset()
            state = GameState.UPGRADE_SELECT
        }

        input.clearLatches()
    }

    private fun updateNonPlaying(dt: Float) {
        audio.intensity = 0.20f
        // Live animated neon grid & ambient sparks on menu
        if (state == GameState.MAIN_MENU || state == GameState.HOW_TO_PLAY || state == GameState.SETTINGS) {
            if ((uiAnimTime * 60f).toInt() % 110 == 0) {
                grid.applyExplosiveForce(
                    rng.nextFloat() * GameConfig.ARENA_WIDTH,
                    rng.nextFloat() * GameConfig.ARENA_HEIGHT,
                    320f,
                    220f
                )
            }
            grid.update(dt)
            updateParticles(dt)
            if (particles.activeCount < 35) {
                val p = particles.obtain()
                p?.initSpark(
                    rng.nextFloat() * GameConfig.ARENA_WIDTH,
                    rng.nextFloat() * GameConfig.ARENA_HEIGHT,
                    (rng.nextFloat() - 0.5f) * 70f,
                    (rng.nextFloat() - 0.5f) * 70f,
                    if (rng.nextBoolean()) 0xFF00F0FF.toInt() else 0xFFFF2A85.toInt(),
                    2.8f,
                    3.5f
                )
            }
        }

        handleUiNavigation()
    }

    private fun handleUiNavigation() {
        val tap = input.uiTapPending
        val tx = input.uiTapX
        val ty = input.uiTapY

        when (state) {
            GameState.MAIN_MENU -> {
                if (input.uiNavDir != 0) menuFocusIndex = (menuFocusIndex + input.uiNavDir + 3) % 3
                if (input.uiConfirm) {
                    when (menuFocusIndex) {
                        0 -> startNewRun()
                        1 -> { state = GameState.HOW_TO_PLAY; menuFocusIndex = 0 }
                        2 -> { previousStateForSettings = GameState.MAIN_MENU; state = GameState.SETTINGS; menuFocusIndex = 0 }
                    }
                    audio.play(SfxType.PICKUP, 0.7f)
                    return
                }
                if (tap) {
                    when {
                        renderer.menuPlayRect.contains(tx, ty) -> {
                            audio.play(SfxType.UPGRADE, 0.7f)
                            startNewRun()
                        }
                        renderer.menuHowToRect.contains(tx, ty) -> {
                            audio.play(SfxType.PICKUP, 0.6f)
                            state = GameState.HOW_TO_PLAY
                        }
                        renderer.menuSettingsRect.contains(tx, ty) -> {
                            audio.play(SfxType.PICKUP, 0.6f)
                            previousStateForSettings = GameState.MAIN_MENU
                            state = GameState.SETTINGS
                        }
                    }
                }
            }

            GameState.HOW_TO_PLAY -> {
                if (input.uiBack || input.uiConfirm || (tap && renderer.backBtnRect.contains(tx, ty))) {
                    audio.play(SfxType.PICKUP, 0.5f)
                    state = GameState.MAIN_MENU
                }
            }

            GameState.PAUSED -> {
                if (input.uiNavDir != 0) menuFocusIndex = (menuFocusIndex + input.uiNavDir + 4) % 4
                if (input.uiBack) {
                    state = GameState.PLAYING
                    return
                }
                if (input.uiConfirm) {
                    when (menuFocusIndex) {
                        0 -> state = GameState.PLAYING
                        1 -> startNewRun()
                        2 -> { previousStateForSettings = GameState.PAUSED; state = GameState.SETTINGS }
                        3 -> state = GameState.MAIN_MENU
                    }
                    return
                }
                if (tap) {
                    when {
                        renderer.pauseResumeRect.contains(tx, ty) -> state = GameState.PLAYING
                        renderer.pauseRestartRect.contains(tx, ty) -> startNewRun()
                        renderer.pauseSettingsRect.contains(tx, ty) -> {
                            previousStateForSettings = GameState.PAUSED
                            state = GameState.SETTINGS
                        }
                        renderer.pauseMenuRect.contains(tx, ty) -> state = GameState.MAIN_MENU
                    }
                }
            }

            GameState.UPGRADE_SELECT -> {
                val count = upgrades.currentChoices.size
                if (count == 0) {
                    state = GameState.PLAYING
                    beginNextWave()
                    return
                }
                if (input.uiNavDir != 0) menuFocusIndex = (menuFocusIndex + input.uiNavDir + count) % count
                if (input.uiConfirm) {
                    selectUpgrade(menuFocusIndex)
                    return
                }
                if (tap) {
                    for (i in 0 until count) {
                        if (renderer.upgradeCardRects[i].contains(tx, ty)) {
                            selectUpgrade(i)
                            return
                        }
                    }
                }
            }

            GameState.GAME_OVER -> {
                if (input.uiNavDir != 0) menuFocusIndex = (menuFocusIndex + input.uiNavDir + 2) % 2
                if (input.uiConfirm) {
                    if (menuFocusIndex == 0) startNewRun() else state = GameState.MAIN_MENU
                    return
                }
                if (input.uiBack) {
                    state = GameState.MAIN_MENU
                    return
                }
                if (tap) {
                    when {
                        renderer.gameOverRetryRect.contains(tx, ty) -> startNewRun()
                        renderer.gameOverMenuRect.contains(tx, ty) -> state = GameState.MAIN_MENU
                    }
                }
            }

            GameState.SETTINGS -> {
                if (input.uiBack || (tap && renderer.backBtnRect.contains(tx, ty))) {
                    audio.play(SfxType.PICKUP, 0.5f)
                    state = previousStateForSettings
                    return
                }
                if (tap) {
                    handleSettingsTap(tx, ty)
                }
            }

            GameState.PLAYING -> Unit
        }
    }

    private fun handleSettingsTap(tx: Float, ty: Float) {
        var changed = false
        if (renderer.setMusicBarRect.contains(tx, ty)) {
            settings.musicVolume = ((tx - renderer.setMusicBarRect.left) / renderer.setMusicBarRect.width()).coerceIn(0f, 1f)
            settings.musicMuted = false
            changed = true
        } else if (renderer.setMusicMuteRect.contains(tx, ty)) {
            settings.musicMuted = !settings.musicMuted
            changed = true
        } else if (renderer.setSfxBarRect.contains(tx, ty)) {
            settings.sfxVolume = ((tx - renderer.setSfxBarRect.left) / renderer.setSfxBarRect.width()).coerceIn(0f, 1f)
            settings.sfxMuted = false
            changed = true
        } else if (renderer.setSfxMuteRect.contains(tx, ty)) {
            settings.sfxMuted = !settings.sfxMuted
            changed = true
        } else if (renderer.setVibRect.contains(tx, ty)) {
            settings.vibrationEnabled = !settings.vibrationEnabled
            changed = true
        } else if (renderer.setShakeRect.contains(tx, ty)) {
            settings.screenShakeEnabled = !settings.screenShakeEnabled
            changed = true
        }
        if (changed) {
            applySettings()
            audio.play(SfxType.PICKUP, 0.6f)
            haptics.lightTap()
        }
    }

    private fun selectUpgrade(index: Int) {
        val chosen = upgrades.currentChoices.getOrNull(index) ?: return
        upgrades.applyUpgrade(chosen, player, combo)
        audio.play(SfxType.UPGRADE, 0.9f, 0.02f)
        haptics.dashPulse()
        spawnRing(player.pos.x, player.pos.y, chosen.accentColor, 0.45f, 18f, 220f)
        grid.applyExplosiveForce(player.pos.x, player.pos.y, 340f, 340f)
        state = GameState.PLAYING
        beginNextWave()
    }

    // =========================================================================
    // PLAYER UPDATE & ABILITIES
    // =========================================================================
    private fun updatePlayer(dt: Float) {
        player.dashCooldown.update(dt)
        player.fireCooldown.update(dt)
        if (player.invulnTimer > 0f) player.invulnTimer = (player.invulnTimer - dt).coerceAtLeast(0f)
        if (player.hurtFlash > 0f) player.hurtFlash = (player.hurtFlash - dt * 3f).coerceAtLeast(0f)
        if (player.rapidFireTimer > 0f) player.rapidFireTimer = (player.rapidFireTimer - dt).coerceAtLeast(0f)
        if (player.tripleShotTimer > 0f) player.tripleShotTimer = (player.tripleShotTimer - dt).coerceAtLeast(0f)
        if (player.overdriveTimer > 0f) player.overdriveTimer = (player.overdriveTimer - dt).coerceAtLeast(0f)

        // Shield passive regeneration after 8s without damage
        if (player.shield < player.maxShield) {
            player.shieldRegenTimer += dt
            if (player.shieldRegenTimer >= 8.5f) {
                player.shield++
                player.shieldRegenTimer = 0f
                spawnRing(player.pos.x, player.pos.y, 0xFF44AAFF.toInt(), 0.35f, 18f, 70f)
            }
        } else {
            player.shieldRegenTimer = 0f
        }

        // Dash activation
        if (input.dashRequested && player.dashCooldown.trigger()) {
            player.dashActiveTimer = GameConfig.PLAYER_DASH_DURATION
            player.invulnTimer = maxOf(player.invulnTimer, GameConfig.PLAYER_DASH_DURATION + GameConfig.PLAYER_DASH_INVULN_EXTRA)
            if (hypot(input.moveX, input.moveY) > 0.1f) {
                player.dashDir.set(input.moveX, input.moveY).normalize()
            } else {
                player.dashDir.set(cos(player.aimAngle), sin(player.aimAngle))
            }
            audio.play(SfxType.DASH, 0.85f)
            haptics.dashPulse()
            grid.applyExplosiveForce(player.pos.x, player.pos.y, 240f, 380f)
            spawnRing(player.pos.x, player.pos.y, 0xFF00F0FF.toInt(), 0.28f, 20f, 120f)

            if (player.dashShockwaveLevel > 0) {
                triggerDashShockwave()
            }
        }

        // EMP Smart Bomb activation
        if (input.bombRequested && player.bombs > 0) {
            triggerSmartBomb()
        }

        // Movement physics
        if (player.isDashing) {
            player.dashActiveTimer -= dt
            val dashSpeed = player.moveSpeed * GameConfig.PLAYER_DASH_SPEED_MULT
            player.vel.set(player.dashDir.x * dashSpeed, player.dashDir.y * dashSpeed)
            val ghost = particles.obtain()
            ghost?.initGhost(player.pos.x, player.pos.y, player.aimAngle, 0xFF00F0FF.toInt(), 0.22f, player.radius)
        } else {
            val targetVx = input.moveX * player.moveSpeed
            val targetVy = input.moveY * player.moveSpeed
            val accel = (dt * 15f).coerceAtMost(1f)
            player.vel.x += (targetVx - player.vel.x) * accel
            player.vel.y += (targetVy - player.vel.y) * accel
        }

        player.pos.addScaled(player.vel, dt)
        Collisions.clampToArena(player.pos, player.radius + 6f, GameConfig.ARENA_WIDTH, GameConfig.ARENA_HEIGHT)

        if (player.vel.lenSq() > 400f) {
            player.moveAngle = player.vel.angle()
        }
        if (input.isFiring) {
            player.aimAngle = atan2(input.aimY, input.aimX)
        } else if (player.vel.lenSq() > 400f) {
            player.aimAngle = player.moveAngle
        }

        player.recordTrail()

        // Firing
        if (input.isFiring && player.fireCooldown.isReady) {
            firePlayerWeapon()
            player.fireCooldown.forceStart(player.effectiveFireInterval())
        }
    }

    private fun firePlayerWeapon() {
        val count = player.effectiveProjectileCount()
        val spreadStep = 0.115f
        val startAngle = player.aimAngle - spreadStep * (count - 1) * 0.5f
        val speed = 1180f
        val dmg = player.effectiveDamage()
        val color = if (player.overdriveTimer > 0f) 0xFFFF44F0.toInt() else 0xFF00F0FF.toInt()

        for (i in 0 until count) {
            val b = playerBullets.obtain() ?: break
            val ang = startAngle + i * spreadStep
            val muzzleX = player.pos.x + cos(ang) * (player.radius + 8f)
            val muzzleY = player.pos.y + sin(ang) * (player.radius + 8f)
            b.init(
                x = muzzleX, y = muzzleY,
                vx = cos(ang) * speed, vy = sin(ang) * speed,
                radius = 7f, damage = dmg, life = 1.45f,
                color = color, isEnemy = false,
                pierce = player.pierceCount, ricochet = player.ricochetCount
            )
        }
        audio.play(SfxType.SHOOT, 0.35f, 0.08f)
    }

    private fun triggerDashShockwave() {
        val shockRadius = 150f + player.dashShockwaveLevel * 45f
        val shockDmg = 32f + player.dashShockwaveLevel * 18f
        spawnRing(player.pos.x, player.pos.y, 0xFF33EEFF.toInt(), 0.35f, 24f, shockRadius)
        enemies.forEachActive { idx, e ->
            if (Vec2.distSq(player.pos.x, player.pos.y, e.pos.x, e.pos.y) <= (shockRadius + e.radius) * (shockRadius + e.radius)) {
                damageEnemy(idx, e, shockDmg, player.pos.x, player.pos.y)
            }
        }
    }

    private fun triggerSmartBomb() {
        player.bombs--
        val radius = 560f * player.bombRadiusScale
        bombFlash = 0.85f
        slowMoTimer = 0.25f
        addShake(0.95f)
        audio.play(SfxType.BOMB, 1.0f, 0.02f)
        haptics.bombPulse()

        grid.applyExplosiveForce(player.pos.x, player.pos.y, radius * 1.15f, 950f)
        spawnRing(player.pos.x, player.pos.y, 0xFFFFFFFF.toInt(), 0.55f, 28f, radius)
        spawnRing(player.pos.x, player.pos.y, 0xFFFF5533.toInt(), 0.65f, 18f, radius * 0.85f)

        // Vaporize enemy bullets & mines inside blast
        enemyBullets.forEachActive { idx, b ->
            if (Vec2.distSq(player.pos.x, player.pos.y, b.pos.x, b.pos.y) <= radius * radius) {
                spawnBurst(b.pos.x, b.pos.y, b.color, 3, 140f)
                enemyBullets.releaseAt(idx)
            }
        }
        mines.forEachActive { idx, m ->
            if (Vec2.distSq(player.pos.x, player.pos.y, m.pos.x, m.pos.y) <= radius * radius) {
                spawnBurst(m.pos.x, m.pos.y, 0xFFFFCC00.toInt(), 6, 180f)
                mines.releaseAt(idx)
            }
        }
        // Massive damage to enemies
        enemies.forEachActive { idx, e ->
            if (Vec2.distSq(player.pos.x, player.pos.y, e.pos.x, e.pos.y) <= (radius + e.radius) * (radius + e.radius)) {
                val dmg = if (e.type == EnemyType.BOSS) 280f else 9999f
                damageEnemy(idx, e, dmg, player.pos.x, player.pos.y)
            }
        }
    }

    // =========================================================================
    // WAVE DIRECTOR & SPAWN PORTALS
    // =========================================================================
    private fun updateWaveDirector(dt: Float) {
        waveDirector.update(dt, enemies.activeCount, portals.activeCount, rng) { type, hpScale, speedScale ->
            val portal = portals.obtain() ?: return@update
            // Pick a safe spawn location away from the player
            var sx = 120f
            var sy = 120f
            for (attempt in 0 until 8) {
                sx = 90f + rng.nextFloat() * (GameConfig.ARENA_WIDTH - 180f)
                sy = 90f + rng.nextFloat() * (GameConfig.ARENA_HEIGHT - 180f)
                if (Vec2.distSq(sx, sy, player.pos.x, player.pos.y) > 360f * 360f) break
            }
            if (type == EnemyType.BOSS) {
                sx = if (player.pos.x < GameConfig.ARENA_WIDTH * 0.5f) GameConfig.ARENA_WIDTH * 0.78f else GameConfig.ARENA_WIDTH * 0.22f
                sy = GameConfig.ARENA_HEIGHT * 0.5f
            }
            portal.pos.set(sx, sy)
            portal.enemyType = type
            portal.duration = if (type == EnemyType.BOSS) 1.35f else 0.75f
            portal.timer = portal.duration
            portal.hpScale = hpScale
            portal.speedScale = speedScale
            grid.applyImplosiveForce(sx, sy, 180f, 180f)
        }
    }

    private fun updatePortals(dt: Float) {
        portals.forEachActive { idx, portal ->
            portal.timer -= dt
            if (portal.timer <= 0f) {
                val e = enemies.obtain()
                if (e != null) {
                    e.init(portal.enemyType, portal.pos.x, portal.pos.y, portal.hpScale, portal.speedScale)
                    if (e.type == EnemyType.BOSS) {
                        activeBoss = e
                        grid.applyExplosiveForce(e.pos.x, e.pos.y, 460f, 650f)
                        spawnRing(e.pos.x, e.pos.y, 0xFFFF2A85.toInt(), 0.6f, 25f, 340f)
                        addShake(0.6f)
                    } else {
                        spawnRing(e.pos.x, e.pos.y, 0xFFAA44FF.toInt(), 0.25f, 8f, 55f)
                    }
                }
                portals.releaseAt(idx)
            }
        }
    }

    // =========================================================================
    // ENEMY AI (6 Distinct Archetypes + Boss Patterns)
    // =========================================================================
    private fun updateEnemies(dt: Float) {
        activeBoss = null
        enemies.forEachActive { idx, e ->
            e.age += dt
            if (e.hitFlash > 0f) e.hitFlash = (e.hitFlash - dt * 5f).coerceAtLeast(0f)
            if (e.type == EnemyType.BOSS) activeBoss = e

            val dx = player.pos.x - e.pos.x
            val dy = player.pos.y - e.pos.y
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val dirX = dx / dist
            val dirY = dy / dist
            val toPlayerAngle = atan2(dy, dx)

            when (e.type) {
                EnemyType.CHASER, EnemyType.MINI_CHASER -> {
                    e.vel.x += (dirX * e.speed - e.vel.x) * (dt * 4.5f).coerceAtMost(1f)
                    e.vel.y += (dirY * e.speed - e.vel.y) * (dt * 4.5f).coerceAtMost(1f)
                    e.angle = e.vel.angle()
                }

                EnemyType.WANDERER -> {
                    val waveAng = toPlayerAngle + sin(e.age * 3.4f + idx) * 1.15f
                    e.vel.x += (cos(waveAng) * e.speed - e.vel.x) * (dt * 3f).coerceAtMost(1f)
                    e.vel.y += (sin(waveAng) * e.speed - e.vel.y) * (dt * 3f).coerceAtMost(1f)
                    e.angle += dt * 2.8f
                }

                EnemyType.SPLITTER -> {
                    e.vel.x += (dirX * e.speed - e.vel.x) * (dt * 3.2f).coerceAtMost(1f)
                    e.vel.y += (dirY * e.speed - e.vel.y) * (dt * 3.2f).coerceAtMost(1f)
                    e.angle -= dt * 2.2f
                }

                EnemyType.CHARGER -> {
                    e.aiTimer -= dt
                    if (!e.isTelegraphing && !e.isCharging) {
                        e.vel.set(dirX * e.speed * 0.7f, dirY * e.speed * 0.7f)
                        e.angle = toPlayerAngle
                        if (e.aiTimer <= 0f && dist < 680f) {
                            e.isTelegraphing = true
                            e.aiTimer = 0.58f
                            e.targetAngle = toPlayerAngle
                        }
                    } else if (e.isTelegraphing) {
                        e.vel.scale(0.86f)
                        e.angle = e.targetAngle
                        if (e.aiTimer <= 0f) {
                            e.isTelegraphing = false
                            e.isCharging = true
                            e.aiTimer = 0.52f
                            e.vel.set(cos(e.targetAngle) * e.speed * 3.7f, sin(e.targetAngle) * e.speed * 3.7f)
                            spawnRing(e.pos.x, e.pos.y, 0xFFFF3344.toInt(), 0.25f, 12f, 65f)
                        }
                    } else if (e.isCharging) {
                        e.vel.scale(0.97f)
                        if (e.aiTimer <= 0f) {
                            e.isCharging = false
                            e.aiTimer = 1.65f
                        }
                    }
                }

                EnemyType.ORBITER -> {
                    // Orbits player at ~310px and keeps front shield facing player; fires aimed plasma orbs
                    val desiredDist = 310f
                    val radialPush = ((dist - desiredDist) / 140f).coerceIn(-1f, 1f)
                    val tangentX = -dirY * e.orbitDir
                    val tangentY = dirX * e.orbitDir
                    val vx = (dirX * radialPush * 0.65f + tangentX * 0.9f) * e.speed
                    val vy = (dirY * radialPush * 0.65f + tangentY * 0.9f) * e.speed
                    e.vel.x += (vx - e.vel.x) * (dt * 4f).coerceAtMost(1f)
                    e.vel.y += (vy - e.vel.y) * (dt * 4f).coerceAtMost(1f)
                    e.shieldAngle = toPlayerAngle
                    e.angle += dt * 1.8f

                    e.aiTimer -= dt
                    if (e.aiTimer <= 0f) {
                        e.aiTimer = 2.1f
                        spawnEnemyBullet(e.pos.x, e.pos.y, cos(toPlayerAngle) * 390f, sin(toPlayerAngle) * 390f, 0xFFCC55FF.toInt())
                    }
                }

                EnemyType.BOMBER -> {
                    // Drifts toward mid-range and drops proximity mines
                    val pull = if (dist > 260f) 1f else -0.45f
                    e.vel.x += (dirX * e.speed * pull - e.vel.x) * (dt * 2.5f).coerceAtMost(1f)
                    e.vel.y += (dirY * e.speed * pull - e.vel.y) * (dt * 2.5f).coerceAtMost(1f)
                    e.angle += dt * 1.4f

                    e.aiTimer -= dt
                    if (e.aiTimer <= 0f) {
                        e.aiTimer = 2.75f
                        val m = mines.obtain()
                        m?.init(e.pos.x, e.pos.y)
                    }
                }

                EnemyType.BOSS -> {
                    updateBossAi(e, dt, dirX, dirY, dist, toPlayerAngle)
                }
            }

            e.pos.addScaled(e.vel, dt)
            val hitWall = Collisions.clampToArena(e.pos, e.radius + 4f, GameConfig.ARENA_WIDTH, GameConfig.ARENA_HEIGHT)
            if (hitWall && e.type == EnemyType.WANDERER) {
                e.vel.scale(-0.85f)
            }

            // Player collision check
            if (!player.isInvulnerable && Collisions.circleIntersectsCircle(
                    player.pos.x, player.pos.y, player.radius * 0.85f,
                    e.pos.x, e.pos.y, e.radius * 0.88f
                )
            ) {
                damagePlayer()
                if (e.type != EnemyType.BOSS) {
                    damageEnemy(idx, e, 999f, player.pos.x, player.pos.y)
                }
            }
        }
    }

    private fun updateBossAi(boss: Enemy, dt: Float, dirX: Float, dirY: Float, dist: Float, toPlayerAngle: Float) {
        boss.angle += dt * 0.85f
        boss.shieldAngle -= dt * 1.25f

        val hpRatio = boss.hp / boss.maxHp
        val phaseSpeed = if (hpRatio < 0.5f) 1.35f else 1.0f

        // Smooth stalking movement
        val desired = 360f
        val radial = ((dist - desired) / 220f).coerceIn(-0.7f, 1f)
        val vx = (dirX * radial + -dirY * 0.65f) * boss.speed * phaseSpeed
        val vy = (dirY * radial + dirX * 0.65f) * boss.speed * phaseSpeed
        boss.vel.x += (vx - boss.vel.x) * (dt * 2.2f).coerceAtMost(1f)
        boss.vel.y += (vy - boss.vel.y) * (dt * 2.2f).coerceAtMost(1f)

        boss.aiTimer -= dt
        if (boss.aiTimer <= 0f) {
            boss.aiPhase = (boss.aiPhase + 1) % 3
            when (boss.aiPhase) {
                0 -> {
                    // Radial neon spiral burst
                    val spokes = if (hpRatio < 0.5f) 14 else 10
                    val base = boss.angle
                    for (i in 0 until spokes) {
                        val a = base + (i.toFloat() / spokes) * (2f * PI.toFloat())
                        spawnEnemyBullet(boss.pos.x, boss.pos.y, cos(a) * 340f, sin(a) * 340f, 0xFFFF2A85.toInt(), 9f)
                    }
                    audio.play(SfxType.SHOOT, 0.5f, 0.1f)
                    boss.aiTimer = if (hpRatio < 0.5f) 1.25f else 1.65f
                }
                1 -> {
                    // Aimed 5-way fan toward player
                    for (k in -2..2) {
                        val a = toPlayerAngle + k * 0.16f
                        spawnEnemyBullet(boss.pos.x, boss.pos.y, cos(a) * 450f, sin(a) * 450f, 0xFFFFAA00.toInt(), 8f)
                    }
                    audio.play(SfxType.SHOOT, 0.55f, 0.05f)
                    boss.aiTimer = 1.35f
                }
                2 -> {
                    // Summon 2 fast chasers + shockwave pulse
                    spawnRing(boss.pos.x, boss.pos.y, 0xFFFF2A85.toInt(), 0.4f, 40f, 210f)
                    grid.applyExplosiveForce(boss.pos.x, boss.pos.y, 320f, 340f)
                    for (s in -1..1 step 2) {
                        val minion = enemies.obtain()
                        minion?.init(EnemyType.MINI_CHASER, boss.pos.x + s * 75f, boss.pos.y, 1f, 1.05f)
                    }
                    boss.aiTimer = if (hpRatio < 0.5f) 1.6f else 2.2f
                }
            }
        }
    }

    private fun spawnEnemyBullet(x: Float, y: Float, vx: Float, vy: Float, color: Int, radius: Float = 7.5f) {
        val b = enemyBullets.obtain() ?: return
        b.init(x, y, vx, vy, radius, 1f, 3.8f, color, isEnemy = true)
    }

    // =========================================================================
    // MINES, PROJECTILES, PICKUPS, PARTICLES
    // =========================================================================
    private fun updateMines(dt: Float) {
        mines.forEachActive { idx, m ->
            if (m.armTimer > 0f) {
                m.armTimer -= dt
            } else {
                m.fuseTimer -= dt
                val distSq = Vec2.distSq(player.pos.x, player.pos.y, m.pos.x, m.pos.y)
                if (distSq <= m.blastRadius * m.blastRadius * 0.65f || m.fuseTimer <= 0f) {
                    detonateMine(idx, m)
                }
            }
        }
    }

    private fun detonateMine(idx: Int, m: Mine) {
        spawnRing(m.pos.x, m.pos.y, 0xFFFFAA00.toInt(), 0.35f, 14f, m.blastRadius)
        spawnBurst(m.pos.x, m.pos.y, 0xFFFF6622.toInt(), 14, 280f)
        grid.applyExplosiveForce(m.pos.x, m.pos.y, m.blastRadius * 1.4f, 380f)
        audio.play(SfxType.EXPLODE_SMALL, 0.7f)
        addShake(0.28f)

        if (!player.isInvulnerable && Vec2.distSq(player.pos.x, player.pos.y, m.pos.x, m.pos.y) <= m.blastRadius * m.blastRadius) {
            damagePlayer()
        }
        mines.releaseAt(idx)
    }

    private fun updateProjectiles(dt: Float) {
        // Player bullets
        playerBullets.forEachActive { bIdx, b ->
            b.prevPos.set(b.pos)
            b.pos.addScaled(b.vel, dt)
            b.life -= dt

            // Wall collision / ricochet
            var destroyed = b.life <= 0f
            if (!destroyed) {
                if (b.pos.x < b.radius || b.pos.x > GameConfig.ARENA_WIDTH - b.radius) {
                    if (b.ricochetLeft > 0) {
                        b.ricochetLeft--
                        b.vel.x = -b.vel.x
                        b.pos.x = b.pos.x.coerceIn(b.radius, GameConfig.ARENA_WIDTH - b.radius)
                        spawnBurst(b.pos.x, b.pos.y, b.color, 4, 150f)
                    } else {
                        destroyed = true
                    }
                }
                if (b.pos.y < b.radius || b.pos.y > GameConfig.ARENA_HEIGHT - b.radius) {
                    if (b.ricochetLeft > 0) {
                        b.ricochetLeft--
                        b.vel.y = -b.vel.y
                        b.pos.y = b.pos.y.coerceIn(b.radius, GameConfig.ARENA_HEIGHT - b.radius)
                        spawnBurst(b.pos.x, b.pos.y, b.color, 4, 150f)
                    } else {
                        destroyed = true
                    }
                }
            }

            // Enemy hit checks
            if (!destroyed) {
                enemies.forEachActive { eIdx, e ->
                    if (destroyed) return@forEachActive
                    if (Collisions.circleIntersectsSegment(
                            e.pos.x, e.pos.y, e.radius + b.radius,
                            b.prevPos.x, b.prevPos.y, b.pos.x, b.pos.y
                        )
                    ) {
                        // Orbiter frontal shield blocks shots from front arc
                        val hitAngle = atan2(b.pos.y - e.pos.y, b.pos.x - e.pos.x)
                        if (e.type == EnemyType.ORBITER && Collisions.isAngleWithinArc(hitAngle, e.shieldAngle, 0.95f)) {
                            spawnBurst(b.pos.x, b.pos.y, 0xFF88DDFF.toInt(), 5, 190f)
                            audio.play(SfxType.HIT, 0.35f, 0.15f)
                            destroyed = true
                        } else {
                            damageEnemy(eIdx, e, b.damage, b.pos.x, b.pos.y)
                            if (b.pierceLeft > 0) {
                                b.pierceLeft--
                            } else {
                                destroyed = true
                            }
                        }
                    }
                }
            }

            if (destroyed) {
                playerBullets.releaseAt(bIdx)
            }
        }

        // Enemy bullets
        enemyBullets.forEachActive { bIdx, b ->
            b.prevPos.set(b.pos)
            b.pos.addScaled(b.vel, dt)
            b.life -= dt

            val outOfBounds = b.pos.x < 0f || b.pos.x > GameConfig.ARENA_WIDTH ||
                b.pos.y < 0f || b.pos.y > GameConfig.ARENA_HEIGHT
            if (b.life <= 0f || outOfBounds) {
                enemyBullets.releaseAt(bIdx)
                return@forEachActive
            }

            if (!player.isInvulnerable && Collisions.circleIntersectsCircle(
                    player.pos.x, player.pos.y, player.radius * 0.78f,
                    b.pos.x, b.pos.y, b.radius
                )
            ) {
                damagePlayer()
                enemyBullets.releaseAt(bIdx)
            }
        }
    }

    private fun damageEnemy(idx: Int, e: Enemy, dmg: Float, hitX: Float, hitY: Float) {
        e.hp -= dmg
        e.hitFlash = 1f
        spawnBurst(hitX, hitY, enemyColor(e.type), 4, 180f)

        if (e.hp <= 0f) {
            killEnemy(idx, e)
        } else {
            audio.play(SfxType.HIT, 0.35f, 0.1f)
        }
    }

    private fun killEnemy(idx: Int, e: Enemy) {
        val pts = combo.registerKill(e.scoreValue)
        score += pts
        killsThisRun++
        if (score > careerStats.highScore) isNewHighScore = true

        val col = enemyColor(e.type)
        val isBoss = e.type == EnemyType.BOSS

        if (isBoss) {
            hitStopTimer = 0.09f
            slowMoTimer = 0.45f
            addShake(1.0f)
            audio.play(SfxType.EXPLODE_BIG, 1.0f, 0.03f)
            haptics.bombPulse()
            grid.applyExplosiveForce(e.pos.x, e.pos.y, 620f, 980f)
            spawnRing(e.pos.x, e.pos.y, 0xFFFFFFFF.toInt(), 0.65f, 30f, 420f)
            spawnRing(e.pos.x, e.pos.y, col, 0.75f, 20f, 320f)
            spawnBurst(e.pos.x, e.pos.y, col, 48, 520f)
            spawnFloatText(e.pos.x, e.pos.y, "JEFE DESTRUIDO +$pts", 0xFFFFD500.toInt(), 1.5f, 1.4f)
            // Guaranteed rich boss loot
            spawnPickup(e.pos.x - 35f, e.pos.y, PickupType.REPAIR_KIT)
            spawnPickup(e.pos.x + 35f, e.pos.y, PickupType.BOMB_CHARGE)
            spawnPickup(e.pos.x, e.pos.y - 35f, PickupType.OVERDRIVE)
        } else {
            audio.play(SfxType.EXPLODE_SMALL, 0.55f, 0.12f)
            addShake(0.14f)
            grid.applyExplosiveForce(e.pos.x, e.pos.y, 190f, 260f)
            spawnRing(e.pos.x, e.pos.y, col, 0.28f, 10f, e.radius * 2.8f)
            spawnBurst(e.pos.x, e.pos.y, col, 14, 310f)
            if (combo.multiplier >= 3) {
                spawnFloatText(e.pos.x, e.pos.y - 12f, "+$pts x${combo.multiplier}", col, 0.75f, 0.95f)
            }
        }

        // Special death behaviors
        if (e.type == EnemyType.SPLITTER) {
            for (s in -1..1 step 2) {
                val frag = enemies.obtain()
                frag?.init(EnemyType.MINI_CHASER, e.pos.x + s * 18f, e.pos.y + s * 10f, 1f, 1f)
            }
        } else if (e.type == EnemyType.BOMBER) {
            // Explosive death AoE ring
            val blast = 125f
            spawnRing(e.pos.x, e.pos.y, 0xFFFF8800.toInt(), 0.32f, 16f, blast)
            if (!player.isInvulnerable && Vec2.distSq(player.pos.x, player.pos.y, e.pos.x, e.pos.y) <= blast * blast) {
                damagePlayer()
            }
        }

        // Loot drops
        if (!isBoss) {
            val roll = rng.nextFloat()
            when {
                roll < 0.42f -> spawnPickup(e.pos.x, e.pos.y, PickupType.SCORE_GEM, 60 * combo.multiplier)
                roll < 0.465f -> spawnPickup(e.pos.x, e.pos.y, PickupType.RAPID_FIRE)
                roll < 0.505f -> spawnPickup(e.pos.x, e.pos.y, PickupType.TRIPLE_SHOT)
                roll < 0.535f -> spawnPickup(e.pos.x, e.pos.y, PickupType.OVERDRIVE)
                roll < 0.560f -> spawnPickup(e.pos.x, e.pos.y, PickupType.SHIELD_ORB)
                roll < 0.578f -> spawnPickup(e.pos.x, e.pos.y, PickupType.BOMB_CHARGE)
                roll < 0.588f -> spawnPickup(e.pos.x, e.pos.y, PickupType.REPAIR_KIT)
            }
        }

        enemies.releaseAt(idx)
    }

    private fun damagePlayer() {
        if (player.isInvulnerable) return
        player.invulnTimer = GameConfig.PLAYER_HURT_INVULN
        player.hurtFlash = 1f
        player.shieldRegenTimer = 0f
        damageFlash = 0.85f
        hitStopTimer = 0.055f
        addShake(0.75f)
        combo.onPlayerDamaged()
        audio.play(SfxType.DAMAGE, 0.95f, 0.04f)
        haptics.hurtPulse()
        grid.applyExplosiveForce(player.pos.x, player.pos.y, 350f, 520f)
        spawnRing(player.pos.x, player.pos.y, 0xFFFF2244.toInt(), 0.45f, 22f, 190f)
        spawnBurst(player.pos.x, player.pos.y, 0xFFFF4466.toInt(), 22, 360f)

        if (player.shield > 0) {
            player.shield--
            spawnFloatText(player.pos.x, player.pos.y - 34f, "ESCUDO -1", 0xFF44AAFF.toInt(), 0.9f, 1.1f)
        } else {
            player.lives--
            spawnFloatText(player.pos.x, player.pos.y - 34f, "DAÑO CRÍTICO", 0xFFFF3355.toInt(), 1.0f, 1.2f)
            if (player.lives <= 0) {
                triggerGameOver()
            }
        }
    }

    private fun triggerGameOver() {
        careerStats = persistence.recordRun(
            score = score,
            wave = waveDirector.currentWave,
            bestCombo = combo.bestStreak,
            kills = killsThisRun,
            durationSec = runElapsedSec.toInt()
        )
        touch.reset()
        menuFocusIndex = 0
        state = GameState.GAME_OVER
    }

    private fun spawnPickup(x: Float, y: Float, type: PickupType, value: Int = 50) {
        val p = pickups.obtain() ?: return
        p.init(x, y, type, value)
    }

    private fun updatePickups(dt: Float) {
        val magnetSq = player.magnetRadius * player.magnetRadius
        pickups.forEachActive { idx, p ->
            p.age += dt
            p.life -= dt
            if (p.life <= 0f) {
                pickups.releaseAt(idx)
                return@forEachActive
            }
            val dx = player.pos.x - p.pos.x
            val dy = player.pos.y - p.pos.y
            val dSq = dx * dx + dy * dy
            if (dSq < magnetSq && dSq > 1f) {
                val d = hypot(dx, dy)
                val pull = 680f * (1f - d / player.magnetRadius).coerceAtLeast(0.25f)
                p.pos.x += (dx / d) * pull * dt
                p.pos.y += (dy / d) * pull * dt
            }
            if (dSq <= (player.radius + 18f) * (player.radius + 18f)) {
                collectPickup(p)
                pickups.releaseAt(idx)
            }
        }
    }

    private fun collectPickup(p: Pickup) {
        audio.play(SfxType.PICKUP, 0.65f, 0.08f)
        haptics.lightTap()
        spawnRing(p.pos.x, p.pos.y, p.type.color, 0.25f, 8f, 52f)
        when (p.type) {
            PickupType.SCORE_GEM -> {
                score += p.value
            }
            PickupType.RAPID_FIRE -> {
                player.rapidFireTimer = 7.5f
                spawnFloatText(p.pos.x, p.pos.y, "CADENCIA TURBO!", p.type.color)
            }
            PickupType.TRIPLE_SHOT -> {
                player.tripleShotTimer = 8.0f
                spawnFloatText(p.pos.x, p.pos.y, "DISPARO TRIPLE!", p.type.color)
            }
            PickupType.OVERDRIVE -> {
                player.overdriveTimer = 6.5f
                spawnFloatText(p.pos.x, p.pos.y, "OVERDRIVE!", p.type.color, 1.0f, 1.2f)
            }
            PickupType.SHIELD_ORB -> {
                player.shield = (player.shield + 1).coerceAtMost(player.maxShield)
                spawnFloatText(p.pos.x, p.pos.y, "+1 ESCUDO", p.type.color)
            }
            PickupType.BOMB_CHARGE -> {
                player.bombs = (player.bombs + 1).coerceAtMost(player.maxBombs)
                spawnFloatText(p.pos.x, p.pos.y, "+1 BOMBA EMP", p.type.color)
            }
            PickupType.REPAIR_KIT -> {
                player.lives = (player.lives + 1).coerceAtMost(player.maxLives)
                spawnFloatText(p.pos.x, p.pos.y, "+1 VIDA", p.type.color)
            }
        }
    }

    private fun updateParticles(dt: Float) {
        particles.forEachActive { idx, p ->
            p.life -= dt
            if (p.life <= 0f) {
                particles.releaseAt(idx)
                return@forEachActive
            }
            p.pos.addScaled(p.vel, dt)
            if (p.drag < 1f) {
                p.vel.scale(p.drag)
            }
            p.angle += p.spin * dt
        }
    }

    private fun updateFloatTexts(dt: Float) {
        floatTexts.forEachActive { idx, ft ->
            ft.life -= dt
            ft.pos.y -= 42f * dt
            if (ft.life <= 0f) floatTexts.releaseAt(idx)
        }
    }

    private fun updateCamera(dt: Float) {
        val leadX = player.pos.x + input.aimX * 65f
        val leadY = player.pos.y + input.aimY * 45f
        val smooth = (dt * 7.5f).coerceAtMost(1f)
        camPos.x += (leadX - camPos.x) * smooth
        camPos.y += (leadY - camPos.y) * smooth
    }

    // =========================================================================
    // VISUAL FX HELPERS
    // =========================================================================
    fun addShake(amount: Float) {
        if (!settings.screenShakeEnabled) return
        screenShake = (screenShake + amount).coerceAtMost(1f)
    }

    private fun spawnBurst(x: Float, y: Float, color: Int, count: Int, maxSpeed: Float) {
        for (i in 0 until count) {
            val p = particles.obtain() ?: break
            val ang = rng.nextFloat() * 2f * PI.toFloat()
            val spd = (0.25f + rng.nextFloat() * 0.75f) * maxSpeed
            if (i % 3 == 0) {
                p.initShard(
                    x, y, cos(ang) * spd, sin(ang) * spd,
                    color, 0.35f + rng.nextFloat() * 0.35f,
                    6f + rng.nextFloat() * 6f, (rng.nextFloat() - 0.5f) * 14f
                )
            } else {
                p.initSpark(
                    x, y, cos(ang) * spd, sin(ang) * spd,
                    color, 0.25f + rng.nextFloat() * 0.35f,
                    3.5f + rng.nextFloat() * 3.5f
                )
            }
        }
    }

    private fun spawnRing(x: Float, y: Float, color: Int, life: Float, startR: Float, endR: Float) {
        val p = particles.obtain() ?: return
        p.initRing(x, y, color, life, startR, endR)
    }

    private fun spawnFloatText(x: Float, y: Float, text: String, color: Int, life: Float = 0.85f, scale: Float = 1f) {
        val ft = floatTexts.obtain() ?: return
        ft.init(x, y, text, color, life, scale)
    }

    private fun seedMenuAmbientParticles() {
        for (i in 0 until 28) {
            val p = particles.obtain() ?: break
            p.initSpark(
                rng.nextFloat() * GameConfig.ARENA_WIDTH,
                rng.nextFloat() * GameConfig.ARENA_HEIGHT,
                (rng.nextFloat() - 0.5f) * 60f,
                (rng.nextFloat() - 0.5f) * 60f,
                if (i % 2 == 0) 0xFF00F0FF.toInt() else 0xFFFF2A85.toInt(),
                2.5f + rng.nextFloat() * 2f,
                3.5f
            )
        }
    }

    fun enemyColor(type: EnemyType): Int = when (type) {
        EnemyType.CHASER -> 0xFFFF2A85.toInt()
        EnemyType.WANDERER -> 0xFF55FF44.toInt()
        EnemyType.SPLITTER -> 0xFFFF8822.toInt()
        EnemyType.CHARGER -> 0xFFFF2233.toInt()
        EnemyType.ORBITER -> 0xFFBB55FF.toInt()
        EnemyType.BOMBER -> 0xFFFFDD22.toInt()
        EnemyType.MINI_CHASER -> 0xFFFFAA44.toInt()
        EnemyType.BOSS -> 0xFFFF1177.toInt()
    }

    fun render(canvas: Canvas) {
        renderer.render(canvas, this)
    }
}
