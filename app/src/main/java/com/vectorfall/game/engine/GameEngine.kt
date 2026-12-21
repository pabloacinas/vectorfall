package com.vectorfall.game.engine

import android.content.Context
import android.graphics.Canvas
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
import com.vectorfall.game.entities.Pickup
import com.vectorfall.game.entities.PickupType
import com.vectorfall.game.entities.DamageSource
import com.vectorfall.game.entities.Player
import com.vectorfall.game.entities.Projectile
import com.vectorfall.game.entities.SpawnPortal
import com.vectorfall.game.input.GamepadController
import com.vectorfall.game.input.InputState
import com.vectorfall.game.input.TouchController
import com.vectorfall.game.maps.BoxPhase
import com.vectorfall.game.maps.InteractableKind
import com.vectorfall.game.maps.MapId
import com.vectorfall.game.maps.MapInteractable
import com.vectorfall.game.maps.NearbyAction
import com.vectorfall.game.maps.ZombieMapState
import com.vectorfall.game.math.Collisions
import com.vectorfall.game.math.Vec2
import com.vectorfall.game.persistence.CareerStats
import com.vectorfall.game.persistence.GameSettings
import com.vectorfall.game.persistence.PersistenceManager
import com.vectorfall.game.render.GameRenderer
import com.vectorfall.game.upgrades.UpgradeManager
import com.vectorfall.game.waves.ComboSystem
import com.vectorfall.game.waves.WaveDirector
import com.vectorfall.game.weapons.WeaponId
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Fixed-step survival combat, map interactions and local progression. */
class GameEngine(context: Context) {

    val persistence = PersistenceManager(context)
    val settings: GameSettings = persistence.loadSettings()
    var careerStats: CareerStats = persistence.loadStats()

    val aftermath = com.vectorfall.game.entities.Aftermath()
    private val field = com.vectorfall.game.audio.FieldAudio(context, settings)
    val audio = AudioSynthEngine()
    val haptics = HapticsManager(context)
    val touch = TouchController()
    val gamepad = GamepadController()
    val input = InputState()

    val map = ZombieMapState()
    private val flow = com.vectorfall.game.maps.FlowField()
    private val waypoint = Vec2()
    var selectedMap: MapId = MapId.BUNKER_NEON

    val player = Player()
    val waveDirector = WaveDirector()
    val combo = ComboSystem()
    val upgrades = UpgradeManager()
    val renderer = GameRenderer(context)

    // Zero-GC object pools
    val enemies = ObjectPool(GameConfig.MAX_ENEMIES) { Enemy() }
    val playerBullets = ObjectPool(GameConfig.MAX_PLAYER_BULLETS) { Projectile() }
    val enemyBullets = ObjectPool(GameConfig.MAX_ENEMY_BULLETS) { Projectile() }
    val particles = ObjectPool(GameConfig.MAX_PARTICLES) { Particle() }
    val pickups = ObjectPool(GameConfig.MAX_PICKUPS) { Pickup() }
    val hazards = ObjectPool(10) { com.vectorfall.game.entities.Hazard() }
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
    var doorsOpenedThisRun: Int = 0

    // Zombies Banners & Contextual Action
    var nearbyAction: NearbyAction? = null
    var waveBannerTimer: Float = 0f
    var waveBannerText: String = ""
    var waveBannerSub: String = ""
    var waveBannerAccent: Int = 0xFFE7E2D3.toInt()
    var powerUpBannerTimer: Float = 0f
    var powerUpBannerText: String = ""
    var powerUpBannerSub: String = ""
    var powerUpBannerColor: Int = 0xFFFFB452.toInt()
    var roundGraceTimer: Float = 0f
    private var lastComboMilestone: Int = 1

    // Camera & Dopamine Juice
    val camPos = Vec2(GameConfig.ARENA_WIDTH * 0.5f, GameConfig.ARENA_HEIGHT * 0.5f)
    var screenShake: Float = 0f
    var hitStopTimer: Float = 0f
    var slowMoTimer: Float = 0f
    var damageFlash: Float = 0f
    var bombFlash: Float = 0f
    var nukeFlash: Float = 0f
    var hitMarkerTimer: Float = 0f
    var hitMarkerKill: Boolean = false
    var hitMarkerX: Float = 0f
    var hitMarkerY: Float = 0f
    var feverGlow: Float = 0f
    var uiAnimTime: Float = 0f
    var menuFocusIndex: Int = 0
    var screenW: Float = 1920f
    var screenH: Float = 1080f

    private val rng = Random.Default
    private val chainVisited = BooleanArray(GameConfig.MAX_ENEMIES)
    private var trapTickAccum: Float = 0f

    // Active Boss reference (null if no boss on field)
    var activeBoss: Enemy? = null

    init {
        applySettings()
        configureMenuShowcase()
    }

    private fun configureMenuShowcase() {
        audio.themeIndex = selectedMap.musicTheme
        audio.isBossMusic = false
        audio.isHellhoundMusic = false
        audio.powerOn = true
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
        field.release()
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
            GameState.MAP_SELECT, GameState.HOW_TO_PLAY, GameState.GAME_OVER -> {
                state = GameState.MAIN_MENU
                menuFocusIndex = 0
                configureMenuShowcase()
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

    fun startNewRun(mapId: MapId = selectedMap) {
        selectedMap = mapId
        map.load(mapId)
        flow.reset()
        aftermath.clear()

        player.reset(map.playerSpawn.x, map.playerSpawn.y)
        waveDirector.reset()
        combo.reset()
        upgrades.reset()

        enemies.clear()
        playerBullets.clear()
        enemyBullets.clear()
        particles.clear()
        pickups.clear()
        hazards.clear()
        mines.clear()
        floatTexts.clear()
        portals.clear()
        activeBoss = null
        nearbyAction = null

        score = 0L
        killsThisRun = 0
        runElapsedSec = 0f
        isNewHighScore = false
        doorsOpenedThisRun = 0
        lastComboMilestone = 1
        screenShake = 0f
        hitStopTimer = 0f
        slowMoTimer = 0f
        damageFlash = 0f
        bombFlash = 0f
        nukeFlash = 0f
        hitMarkerTimer = 0f
        powerUpBannerTimer = 0f
        feverGlow = 0f
        camPos.set(player.pos)

        audio.themeIndex = mapId.musicTheme
        audio.powerOn = false
        audio.isBossMusic = false
        audio.isHellhoundMusic = false

        state = GameState.PLAYING
        beginNextWave()
    }

    private fun beginNextWave() {
        val plan = waveDirector.startNextWave()
        field.play(if (plan.isBossWave || plan.isHellhoundWave) 10 else 15, 0.67f)
        roundGraceTimer = if (plan.waveNumber == 1) 1.0f else 2.4f
        waveBannerTimer = 2.8f

        audio.isBossMusic = plan.isBossWave
        audio.isHellhoundMusic = plan.isHellhoundWave

        when {
            plan.isBossWave -> {
                val bossName = when (plan.bossVariant % 3) {
                    0 -> "EL VERDUGO"
                    1 -> "EL PORTADOR"
                    else -> "EL CORONEL"
                }
                waveBannerText = "RONDA ${plan.waveNumber} // JEFE"
                waveBannerSub = "$bossName DETECTADO EN EL SECTOR"
                waveBannerAccent = 0xFFE66B46.toInt()
                audio.play(SfxType.BOSS_ALERT, 1.0f, 0.02f)
                haptics.bombPulse()
                addShake(0.45f)
            }
            plan.isHellhoundWave -> {
                waveBannerText = "RONDA ${plan.waveNumber} // SABUESOS"
                waveBannerSub = "EMBOSCADA VELOZ • PREMIO CARGA MAX AL SOBREVIVIR"
                waveBannerAccent = 0xFFFF3322.toInt()
                audio.play(SfxType.ROUND_START, 1.0f, 0.03f, 1.15f)
                haptics.dashPulse()
            }
            else -> {
                waveBannerText = "RONDA ${plan.waveNumber}"
                waveBannerAccent = map.mapId.primaryColor
                waveBannerSub = when (plan.waveNumber) {
                    1 -> "${map.mapId.title} • GANA ESENCIA Y ABRE PUERTAS"
                    2 -> "APARECE: INCUBADOR"
                    3 -> "APARECE: SABUESO INFECTADO"
                    6 -> "AMENAZA PESADA: COLOSO"
                    7 -> "FLANQUEO: ACECHADOR"
                    else -> if (!map.powerOn) "ENCUENTRA EL INTERRUPTOR DE ENERGÍA" else "SOBREVIVE A LA HORDA"
                }
                audio.play(SfxType.ROUND_START, 0.9f, 0.02f)
            }
        }
    }

    private fun announcePowerUp(title: String, sub: String, color: Int) {
        powerUpBannerText = title
        powerUpBannerSub = sub
        powerUpBannerColor = color
        powerUpBannerTimer = 2.4f
    }

    /**
     * Fixed-timestep update called at 60Hz from GameLoop.
     */
    fun update(rawDt: Float) {
        uiAnimTime += rawDt

        if (state != GameState.PLAYING) {
            updateNonPlaying()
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

        // Brief slow-mo on boss kill, nuke, or bomb detonation
        val dt = if (slowMoTimer > 0f) {
            slowMoTimer -= rawDt
            rawDt * 0.36f
        } else {
            rawDt
        }

        runElapsedSec += dt
        if (waveBannerTimer > 0f) waveBannerTimer = (waveBannerTimer - rawDt).coerceAtLeast(0f)
        if (powerUpBannerTimer > 0f) powerUpBannerTimer = (powerUpBannerTimer - rawDt).coerceAtLeast(0f)
        if (damageFlash > 0f) damageFlash = (damageFlash - rawDt * 2.4f).coerceAtLeast(0f)
        if (bombFlash > 0f) bombFlash = (bombFlash - rawDt * 2.1f).coerceAtLeast(0f)
        if (nukeFlash > 0f) nukeFlash = (nukeFlash - rawDt * 1.4f).coerceAtLeast(0f)
        if (screenShake > 0f) screenShake = (screenShake - rawDt * 2.5f).coerceAtLeast(0f)
        if (hitMarkerTimer > 0f) hitMarkerTimer = (hitMarkerTimer - rawDt).coerceAtLeast(0f)

        // Smooth combo fever glow
        val targetFever = ((combo.multiplier - 2f) / 12f).coerceIn(0f, 1f)
        feverGlow += (targetFever - feverGlow) * (rawDt * 4f).coerceAtMost(1f)

        // Update dynamic adaptive BGM intensity
        val combatDrive = 0.30f +
            (enemies.activeCount / 26f) * 0.42f +
            (combo.multiplier / 16f) * 0.18f +
            (if (activeBoss != null) 0.28f else 0f) +
            (if (waveDirector.currentPlan.isHellhoundWave) 0.22f else 0f)
        audio.intensity = combatDrive.coerceIn(0.28f, 1.0f)

        map.update(dt)
        updateInteractables(dt)
        updatePlayer(dt)
        field.tick(dt, player, selectedMap.ordinal)

        if (roundGraceTimer > 0f) {
            roundGraceTimer = (roundGraceTimer - dt).coerceAtLeast(0f)
        } else {
            updateWaveDirector(dt)
        }

        updatePortals(dt)
        updateEnemies(dt)
        updateMines(dt)
        updateHazards(dt)
        updateProjectiles(dt)
        updatePickups(dt)
        updateParticles(dt)
        updateFloatTexts(dt)
        combo.update(dt)
        if (combo.multiplier < lastComboMilestone) lastComboMilestone = combo.multiplier
        updateCamera(dt)

        // Refresh contextual Zombies nearby action
        nearbyAction = map.findNearestAction(
            player.pos.x, player.pos.y,
            player.essence, player.perks,
            player.activeWeapon.packAPunched, player.activeWeapon.id
        )
        touch.interactVisible = nearbyAction != null
        touch.swapVisible = player.hasSecondaryWeapon

        // Check wave clear -> Zombies round reward + roguelite upgrade draft
        if (state == GameState.PLAYING && roundGraceTimer <= 0f && waveDirector.isWaveCleared(enemies.activeCount, portals.activeCount)) {
            hazards.clear()
            player.heal(15)
            val wasHellhound = waveDirector.currentPlan.isHellhoundWave
            val waveBonus = 250 * waveDirector.currentWave
            val essenceBonus = 200 + waveDirector.currentWave * 50
            score += waveBonus
            player.essence += essenceBonus
            spawnFloatText(player.pos.x, player.pos.y - 45f, "RONDA SUPERADA +$essenceBonus PTS", 0xFFA3B949.toInt(), 1.3f, 1.25f)
            if (wasHellhound) {
                spawnPickup(player.pos.x + 55f, player.pos.y, PickupType.MAX_CHARGE)
            }
            audio.play(SfxType.UPGRADE, 0.85f, 0.03f)
            upgrades.rollChoices(rng)
            menuFocusIndex = 0
            touch.reset()
            state = GameState.UPGRADE_SELECT
        }

        input.clearLatches()
    }

    private fun updateNonPlaying() {
        audio.intensity = 0.20f
        audio.isBossMusic = false
        audio.isHellhoundMusic = false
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
                        0 -> { state = GameState.MAP_SELECT; menuFocusIndex = selectedMap.ordinal }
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
                            state = GameState.MAP_SELECT
                            menuFocusIndex = selectedMap.ordinal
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

            GameState.MAP_SELECT -> {
                val maps = MapId.entries
                if (input.uiNavDir != 0) {
                    menuFocusIndex = (menuFocusIndex + input.uiNavDir + maps.size) % maps.size
                    selectedMap = maps[menuFocusIndex]
                    audio.themeIndex = selectedMap.musicTheme
                    audio.play(SfxType.PICKUP, 0.55f)
                }
                if (input.uiBack || (tap && renderer.backBtnRect.contains(tx, ty))) {
                    audio.play(SfxType.PICKUP, 0.5f)
                    state = GameState.MAIN_MENU
                    menuFocusIndex = 0
                    return
                }
                if (input.uiConfirm) {
                    audio.play(SfxType.UPGRADE, 0.85f)
                    startNewRun(maps[menuFocusIndex.coerceIn(0, maps.lastIndex)])
                    return
                }
                if (tap) {
                    for (i in maps.indices) {
                        if (renderer.mapCardRects[i].contains(tx, ty)) {
                            audio.play(SfxType.UPGRADE, 0.85f)
                            startNewRun(maps[i])
                            return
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
                        1 -> startNewRun(selectedMap)
                        2 -> { previousStateForSettings = GameState.PAUSED; state = GameState.SETTINGS }
                        3 -> { state = GameState.MAIN_MENU; configureMenuShowcase() }
                    }
                    return
                }
                if (tap) {
                    when {
                        renderer.pauseResumeRect.contains(tx, ty) -> state = GameState.PLAYING
                        renderer.pauseRestartRect.contains(tx, ty) -> startNewRun(selectedMap)
                        renderer.pauseSettingsRect.contains(tx, ty) -> {
                            previousStateForSettings = GameState.PAUSED
                            state = GameState.SETTINGS
                        }
                        renderer.pauseMenuRect.contains(tx, ty) -> {
                            state = GameState.MAIN_MENU
                            configureMenuShowcase()
                        }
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
                    if (menuFocusIndex == 0) startNewRun(selectedMap) else {
                        state = GameState.MAIN_MENU
                        configureMenuShowcase()
                    }
                    return
                }
                if (input.uiBack) {
                    state = GameState.MAIN_MENU
                    configureMenuShowcase()
                    return
                }
                if (tap) {
                    when {
                        renderer.gameOverRetryRect.contains(tx, ty) -> startNewRun(selectedMap)
                        renderer.gameOverMenuRect.contains(tx, ty) -> {
                            state = GameState.MAIN_MENU
                            configureMenuShowcase()
                        }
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
        } else if (renderer.setQualityRect.contains(tx, ty)) {
            settings.quality = (settings.quality + 1) % 3
            changed = true
        } else if (renderer.setBloodRect.contains(tx, ty)) {
            settings.blood = !settings.blood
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
        state = GameState.PLAYING
        beginNextWave()
    }

    // =========================================================================
    // ZOMBIES INTERACTABLES (Mystery Box Roulette, Laser Traps, Doors, Perks, PaP)
    // =========================================================================
    private fun updateInteractables(dt: Float) {
        trapTickAccum += dt
        val runTrapTick = trapTickAccum >= 0.14f
        if (runTrapTick) trapTickAccum = 0f

        for (st in map.interactables) {
            // Mystery Box roulette animation
            if (st.kind == InteractableKind.MYSTERY_BOX) {
                when (st.boxPhase) {
                    BoxPhase.ROLLING -> {
                        st.boxTimer -= dt
                        val cycleSpeed = if (st.boxTimer > 0.7f) 14f else 6f
                        val idx = ((uiAnimTime * cycleSpeed).toInt()) % (WeaponId.entries.size - 1)
                        st.boxDisplayWeapon = WeaponId.entries[idx + 1]
                        if (rng.nextFloat() < 0.35f) {
                            val p = particles.obtain()
                            p?.initSpark(
                                st.x + (rng.nextFloat() - 0.5f) * 60f,
                                st.y + (rng.nextFloat() - 0.5f) * 26f,
                                (rng.nextFloat() - 0.5f) * 35f,
                                -120f - rng.nextFloat() * 140f,
                                0xFFFFB452.toInt(),
                                0.45f,
                                4f
                            )
                        }
                        if (st.boxTimer <= 0f) {
                            st.boxPhase = BoxPhase.READY
                            st.boxTimer = 9.0f
                            st.boxDisplayWeapon = st.boxResultWeapon
                            audio.play(SfxType.UPGRADE, 0.9f, 0.02f, 1.1f)
                            spawnRing(st.x, st.y, st.boxResultWeapon.color, 0.5f, 20f, 175f)
                            spawnBurst(st.x, st.y, st.boxResultWeapon.color, 18, 260f)
                        }
                    }
                    BoxPhase.READY -> {
                        st.boxTimer -= dt
                        if (st.boxTimer <= 0f) {
                            st.boxPhase = BoxPhase.IDLE
                        }
                    }
                    BoxPhase.IDLE -> Unit
                }
            }

            // Active Laser/Tesla Trap frying hordes
            if (st.kind == InteractableKind.LASER_TRAP && st.activeTimer > 0f && runTrapTick) {
                val x1 = st.trapX
                val y1 = st.trapY
                val x2 = st.trapX + st.trapW
                val y2 = st.trapY + st.trapH
                // Visual electric arcs inside trap zone
                val lx1 = x1 + rng.nextFloat() * st.trapW
                val ly1 = y1 + rng.nextFloat() * st.trapH
                val lx2 = x1 + rng.nextFloat() * st.trapW
                val ly2 = y1 + rng.nextFloat() * st.trapH
                spawnLightning(lx1, ly1, lx2, ly2, 0xFF33FFFF.toInt(), 0.16f, 4f)

                enemies.forEachActive { eIdx, e ->
                    if (e.pos.x in x1..x2 && e.pos.y in y1..y2) {
                        val trapDmg = if (e.type == EnemyType.BOSS) 42f else 999f
                        spawnLightning(st.trapX + st.trapW * 0.5f, st.trapY, e.pos.x, e.pos.y, 0xFF00FFFF.toInt(), 0.18f, 5f)
                        damageEnemy(eIdx, e, trapDmg, e.pos.x, e.pos.y, awardHitEssence = false)
                    }
                }
            }
        }
    }

    private fun executeNearbyAction() {
        val action = nearbyAction ?: return
        if (!action.available) {
            audio.play(SfxType.BUY_DENY, 0.7f, 0.04f)
            spawnFloatText(action.x, action.y - 36f, action.subLabel, 0xFFFF4455.toInt(), 0.9f, 1.0f)
            return
        }

        when (action) {
            is NearbyAction.Door -> {
                val door = action.door
                if (player.essence < door.cost) {
                    audio.play(SfxType.BUY_DENY, 0.7f)
                    return
                }
                player.essence -= door.cost
                map.openDoor(door)
                doorsOpenedThisRun++
                field.play(9, 0.95f)
                haptics.dashPulse()
                addShake(0.38f)
                spawnRing(door.centerX, door.centerY, 0xFFFFAA22.toInt(), 0.5f, 24f, 240f)
                spawnBurst(door.centerX, door.centerY, 0xFFFFCC44.toInt(), 24, 340f)
                announcePowerUp("SECTOR DESBLOQUEADO", door.label, 0xFFFFAA22.toInt())
            }

            is NearbyAction.Station -> {
                executeStationInteraction(action.station)
            }
        }
    }

    private fun executeStationInteraction(st: MapInteractable) {
        when (st.kind) {
            InteractableKind.POWER_SWITCH -> {
                if (map.activatePower()) {
                    audio.powerOn = true
                    audio.play(SfxType.POWER_ON, 1.0f, 0.01f)
                    haptics.bombPulse()
                    addShake(0.55f)
                    bombFlash = 0.45f
                    player.essence += 250
                    spawnRing(st.x, st.y, 0xFFFFEE22.toInt(), 0.7f, 24f, 520f)
                    spawnBurst(st.x, st.y, 0xFFFFEE22.toInt(), 36, 420f)
                    announcePowerUp("¡ENERGÍA RESTAURADA!", "VENTAJAS, TRAMPAS Y BANCO DE ARMAS ACTIVOS (+250 PTS)", 0xFFFFEE22.toInt())
                }
            }

            InteractableKind.MYSTERY_BOX -> {
                if (st.boxPhase == BoxPhase.IDLE && player.essence >= st.cost) {
                    player.essence -= st.cost
                    st.boxPhase = BoxPhase.ROLLING
                    st.boxTimer = 2.0f
                    st.boxResultWeapon = WeaponId.rollMysteryBox(rng, player.activeWeapon.id)
                    audio.play(SfxType.MYSTERY_BOX, 0.95f, 0.01f)
                    haptics.lightTap()
                    spawnRing(st.x, st.y, 0xFFFFB452.toInt(), 0.45f, 18f, 140f)
                } else if (st.boxPhase == BoxPhase.READY) {
                    val won = st.boxResultWeapon
                    player.equipWeapon(won, packAPunched = false)
                    st.boxPhase = BoxPhase.IDLE
                    audio.play(SfxType.BUY_SUCCESS, 0.9f, 0.02f)
                    haptics.dashPulse()
                    spawnRing(player.pos.x, player.pos.y, won.color, 0.45f, 20f, 180f)
                    val tag = if (won.isWonderWeapon) "¡EXPERIMENTAL!" else won.category
                    announcePowerUp(won.displayName, tag, won.color)
                }
            }

            InteractableKind.PACK_A_PUNCH -> {
                if (map.powerOn && !player.activeWeapon.packAPunched && player.essence >= st.cost) {
                    player.essence -= st.cost
                    player.activeWeapon.packAPunched = true
                    audio.play(SfxType.PACK_A_PUNCH, 1.0f, 0.01f)
                    haptics.bombPulse()
                    hitStopTimer = 0.06f
                    addShake(0.60f)
                    spawnRing(st.x, st.y, 0xFFDD44FF.toInt(), 0.65f, 24f, 340f)
                    spawnRing(st.x, st.y, 0xFFFFB452.toInt(), 0.50f, 16f, 240f)
                    spawnBurst(st.x, st.y, 0xFFFF44FF.toInt(), 32, 420f)
                    announcePowerUp("BANCO DE ARMAS: ${player.activeWeapon.activeName}", "MEJORA NIVEL MÁXIMO", 0xFFDD44FF.toInt())
                }
            }

            InteractableKind.PERK_MACHINE -> {
                val perk = st.perkType ?: return
                if ((!st.requiresPower || map.powerOn) && !player.hasPerk(perk) && player.essence >= perk.cost) {
                    player.essence -= perk.cost
                    player.grantPerk(perk)
                    audio.play(SfxType.BUY_SUCCESS, 0.95f, 0.02f, 1.06f)
                    haptics.dashPulse()
                    spawnRing(player.pos.x, player.pos.y, perk.color, 0.55f, 20f, 220f)
                    spawnBurst(player.pos.x, player.pos.y, perk.color, 24, 310f)
                    announcePowerUp("VENTAJA: ${perk.title}", perk.description, perk.color)
                }
            }

            InteractableKind.WALL_WEAPON -> {
                val w = st.weaponId ?: return
                if (player.essence >= st.cost) {
                    player.essence -= st.cost
                    player.equipWeapon(w, packAPunched = false)
                    audio.play(SfxType.BUY_SUCCESS, 0.85f, 0.02f)
                    haptics.lightTap()
                    spawnRing(st.x, st.y, w.color, 0.4f, 16f, 150f)
                    spawnFloatText(player.pos.x, player.pos.y - 36f, "EQUIPADO: ${w.displayName}", w.color, 1.1f, 1.15f)
                }
            }

            InteractableKind.LASER_TRAP -> {
                if ((!st.requiresPower || map.powerOn) && st.activeTimer <= 0f && st.cooldownTimer <= 0f && player.essence >= st.cost) {
                    player.essence -= st.cost
                    st.activeTimer = 10.0f
                    st.cooldownTimer = 22.0f
                    audio.play(SfxType.TESLA_ZAP, 0.95f, 0.04f)
                    haptics.dashPulse()
                    announcePowerUp("${st.label} ACTIVADA", "BARRERA ELÉCTRICA LETAL 10s", 0xFFE7E2D3.toInt())
                }
            }

            InteractableKind.TELEPORTER -> {
                if ((!st.requiresPower || map.powerOn) && st.cooldownTimer <= 0f && player.essence >= st.cost) {
                    player.essence -= st.cost
                    st.cooldownTimer = 18.0f
                    spawnRing(player.pos.x, player.pos.y, 0xFF33FFCC.toInt(), 0.45f, 20f, 200f)
                    player.pos.set(st.destX, st.destY)
                    player.invulnTimer = maxOf(player.invulnTimer, 1.35f)
                    camPos.set(player.pos)
                    audio.play(SfxType.TELEPORT, 1.0f, 0.02f)
                    haptics.bombPulse()
                    addShake(0.50f)
                    bombFlash = 0.45f
                    spawnRing(player.pos.x, player.pos.y, 0xFF33FFCC.toInt(), 0.55f, 24f, 340f)
                    // Arrival shockwave blasts nearby enemies
                    enemies.forEachActive { eIdx, e ->
                        if (Vec2.distSq(player.pos.x, player.pos.y, e.pos.x, e.pos.y) <= 320f * 320f) {
                            damageEnemy(eIdx, e, if (e.type == EnemyType.BOSS) 160f else 999f, player.pos.x, player.pos.y)
                        }
                    }
                    announcePowerUp("SALTO CUÁNTICO", "ONDA DE CHOQUE AL LLEGAR", 0xFF33FFCC.toInt())
                }
            }
        }
    }

    // =========================================================================
    // PLAYER UPDATE & ABILITIES
    // =========================================================================
    private fun updatePlayer(dt: Float) {
        player.dashCooldown.update(dt)
        player.fireCooldown.update(dt)
        if (player.invulnTimer > 0f) player.invulnTimer = (player.invulnTimer - dt).coerceAtLeast(0f)
        if (player.hurtFlash > 0f) player.hurtFlash = (player.hurtFlash - dt * 3f).coerceAtLeast(0f)
        if (player.muzzleFlashTimer > 0f) player.muzzleFlashTimer = (player.muzzleFlashTimer - dt).coerceAtLeast(0f)
        if (player.rapidFireTimer > 0f) player.rapidFireTimer = (player.rapidFireTimer - dt).coerceAtLeast(0f)
        if (player.tripleShotTimer > 0f) player.tripleShotTimer = (player.tripleShotTimer - dt).coerceAtLeast(0f)
        if (player.overdriveTimer > 0f) player.overdriveTimer = (player.overdriveTimer - dt).coerceAtLeast(0f)
        if (player.instaKillTimer > 0f) player.instaKillTimer = (player.instaKillTimer - dt).coerceAtLeast(0f)
        if (player.doublePointsTimer > 0f) player.doublePointsTimer = (player.doublePointsTimer - dt).coerceAtLeast(0f)

        player.regenerateArmor(dt)

        if (input.interactRequested) {
            executeNearbyAction()
        }

        // Weapon swap
        if (input.swapWeaponRequested && player.swapWeapon()) {
            audio.play(SfxType.PICKUP, 0.55f, 0.04f, 1.15f)
            haptics.lightTap()
            spawnFloatText(player.pos.x, player.pos.y - 34f, player.activeWeapon.activeName, player.activeWeapon.activeColor, 0.85f, 1.05f)
        }

        // Dash activation
        if (input.dashRequested && player.dashCooldown.trigger()) {
            val staminBonus = if (player.hasPerk(com.vectorfall.game.weapons.PerkType.STAMIN_DRIVE)) 1.25f else 1f
            player.dashActiveTimer = GameConfig.PLAYER_DASH_DURATION * staminBonus
            player.invulnTimer = maxOf(player.invulnTimer, player.dashActiveTimer + GameConfig.PLAYER_DASH_INVULN_EXTRA)
            if (hypot(input.moveX, input.moveY) > 0.1f) {
                player.dashDir.set(input.moveX, input.moveY).normalize()
            } else {
                player.dashDir.set(cos(player.aimAngle), sin(player.aimAngle))
            }
            audio.play(SfxType.DASH, 0.85f)
            haptics.dashPulse()
            spawnRing(player.pos.x, player.pos.y, player.activeWeapon.activeColor, 0.28f, 20f, 125f)

            if (player.dashShockwaveLevel > 0) {
                triggerDashShockwave()
            }
        }

        // EMP Smart Bomb activation
        if (input.bombRequested && player.bombs > 0) {
            triggerSmartBomb()
        }

        // Movement physics + smooth wall collision sliding
        if (player.isDashing) {
            player.dashActiveTimer -= dt
            val dashSpeed = player.moveSpeed * GameConfig.PLAYER_DASH_SPEED_MULT
            player.vel.set(player.dashDir.x * dashSpeed, player.dashDir.y * dashSpeed)
            val ghost = particles.obtain()
            ghost?.initGhost(player.pos.x, player.pos.y, player.aimAngle, player.activeWeapon.activeColor, 0.24f, player.radius)
        } else {
            val targetVx = input.moveX * player.moveSpeed
            val targetVy = input.moveY * player.moveSpeed
            val accel = (dt * 15.5f).coerceAtMost(1f)
            player.vel.x += (targetVx - player.vel.x) * accel
            player.vel.y += (targetVy - player.vel.y) * accel
        }

        player.pos.addScaled(player.vel, dt)
        map.resolveCircleWalls(player.pos, player.radius)

        if (player.vel.lenSq() > 400f) {
            player.moveAngle = player.vel.angle()
        }
        if (input.isFiring) {
            player.aimAngle = atan2(input.aimY, input.aimX)
        } else if (player.vel.lenSq() > 400f) {
            player.aimAngle = player.moveAngle
        }


        // Firing equipped weapon
        if (input.isFiring && player.fireCooldown.isReady) {
            firePlayerWeapon()
            player.fireCooldown.forceStart(player.effectiveFireInterval())
        }
    }

    private fun firePlayerWeapon() {
        val slot = player.activeWeapon
        val w = slot.id
        val count = player.effectiveProjectileCount()
        val spreadStep = w.spreadRad
        val startAngle = player.aimAngle - spreadStep * (count - 1) * 0.5f
        val speed = w.projectileSpeed * (if (slot.packAPunched) 1.12f else 1f)
        val dmg = player.effectiveDamage()
        val color = if (player.overdriveTimer > 0f) 0xFFFF44F0.toInt() else slot.activeColor
        val pierce = player.effectivePierce()
        val expRadius = player.effectiveExplosionRadius()
        val chains = player.effectiveChainTargets()
        val bulletR = w.bulletRadius * (if (slot.packAPunched) 1.18f else 1f)

        for (i in 0 until count) {
            val b = playerBullets.obtain() ?: break
            val jitter = if (w == WeaponId.VORTEX_SMG) (rng.nextFloat() - 0.5f) * 0.07f else 0f
            val ang = startAngle + i * spreadStep + jitter
            val muzzleX = player.pos.x + cos(ang) * (player.radius + 10f)
            val muzzleY = player.pos.y + sin(ang) * (player.radius + 10f)
            b.init(
                x = muzzleX, y = muzzleY,
                vx = cos(ang) * speed, vy = sin(ang) * speed,
                radius = bulletR, damage = dmg, life = 1.6f,
                color = color, isEnemy = false,
                pierce = pierce, ricochet = player.ricochetCount,
                explosionRadius = expRadius,
                chainTargets = chains,
                isWonder = w.isWonderWeapon,
                isPackAPunched = slot.packAPunched
            )
        }

        player.muzzleFlashTimer = 0.055f

        field.play(w.ordinal, 0.8f, rate = w.shootPitch * if (slot.packAPunched) 1.12f else 1f)
        if (!w.isWonderWeapon) aftermath.eject(player, runElapsedSec)
        if (w == WeaponId.HYPERION_RAILGUN || w == WeaponId.FRACTAL_SHOTGUN || w == WeaponId.PLASMA_LAUNCHER)
            addShake(if (w == WeaponId.HYPERION_RAILGUN) 0.14f else 0.09f)
    }

    private fun triggerDashShockwave() {
        val shockRadius = 155f + player.dashShockwaveLevel * 45f
        val shockDmg = 34f + player.dashShockwaveLevel * 20f
        spawnRing(player.pos.x, player.pos.y, 0xFF33EEFF.toInt(), 0.35f, 24f, shockRadius)
        enemies.forEachActive { idx, e ->
            if (Vec2.distSq(player.pos.x, player.pos.y, e.pos.x, e.pos.y) <= (shockRadius + e.radius) * (shockRadius + e.radius)) {
                damageEnemy(idx, e, shockDmg, player.pos.x, player.pos.y)
            }
        }
    }

    private fun triggerSmartBomb() {
        player.bombs--
        val radius = 600f * player.bombRadiusScale
        bombFlash = 0.85f
        slowMoTimer = 0.25f
        addShake(0.95f)
        audio.play(SfxType.BOMB, 1.0f, 0.02f)
        haptics.bombPulse()

        spawnRing(player.pos.x, player.pos.y, 0xFFFFFFFF.toInt(), 0.55f, 28f, radius)
        spawnRing(player.pos.x, player.pos.y, 0xFFFF5533.toInt(), 0.65f, 18f, radius * 0.85f)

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
        enemies.forEachActive { idx, e ->
            if (Vec2.distSq(player.pos.x, player.pos.y, e.pos.x, e.pos.y) <= (radius + e.radius) * (radius + e.radius)) {
                val dmg = if (e.type == EnemyType.BOSS) 320f else 9999f
                damageEnemy(idx, e, dmg, player.pos.x, player.pos.y, awardHitEssence = false)
            }
        }
    }

    private fun triggerNukePowerUp() {
        nukeFlash = 1.0f
        slowMoTimer = 0.38f
        addShake(1.0f)
        audio.play(SfxType.NUKE_DROP, 1.0f, 0.02f)
        haptics.bombPulse()
        spawnRing(player.pos.x, player.pos.y, 0xFFFFFFFF.toInt(), 0.75f, 30f, 950f)
        spawnRing(player.pos.x, player.pos.y, 0xFFFF6622.toInt(), 0.85f, 20f, 780f)

        enemyBullets.clear()
        hazards.clear()
        mines.clear()
        enemies.forEachActive { idx, e ->
            val dmg = if (e.type == EnemyType.BOSS) 360f else 9999f
            damageEnemy(idx, e, dmg, e.pos.x, e.pos.y, awardHitEssence = false)
        }
        val bonus = if (player.doublePointsTimer > 0f) 800 else 400
        player.essence += bonus
        score += bonus
        announcePowerUp("¡KABOOM!", "ANIQUILACIÓN TOTAL +$bonus PTS", 0xFFFF7722.toInt())
    }

    // =========================================================================
    // WAVE DIRECTOR & BREACH SPAWN PORTALS (Unlocked Zones Only!)
    // =========================================================================
    private fun updateWaveDirector(dt: Float) {
        val plan = waveDirector.currentPlan
        var last: com.vectorfall.game.maps.SpawnPoint? = null
        var reserved = 0
        enemies.forEachActive { _, it -> if (it.type == EnemyType.SPLITTER) reserved = 2 }
        waveDirector.update(dt, enemies.activeCount + reserved, portals.activeCount, rng) { type, hpScale, speedScale ->
            val sp = map.pickSpawnPoint(player.pos.x, player.pos.y, rng, type.radius,
                if (plan.waveNumber >= 16) last else null) ?: return@update false
            val portal = portals.obtain() ?: return@update false
            last = sp
            portal.elite = false
            portal.flank = 0f
            if (type != EnemyType.BOSS && !plan.isHellhoundWave) {
                if (rng.nextFloat() < plan.eliteChance) {
                    var count = 0
                    portals.forEachActive { _, it -> if (it.elite) count++ }
                    enemies.forEachActive { _, it -> if (it.elite) count++ }
                    portal.elite = count < 4
                }
                if ((type == EnemyType.CHASER || type == EnemyType.WANDERER) && rng.nextFloat() < plan.flankChance)
                    portal.flank = if (rng.nextBoolean()) 1f else -1f
            }
            portal.pos.set(sp.x, sp.y)
            portal.enemyType = type
            portal.duration = if (type == EnemyType.BOSS) 1.45f else 0.75f
            portal.timer = portal.duration
            portal.hpScale = hpScale
            portal.speedScale = speedScale
            portal.bossVariant = plan.bossVariant
            portal.isHellhound = plan.isHellhoundWave
            true
        }
    }

    private fun updatePortals(dt: Float) {
        portals.forEachActive { idx, portal ->
            portal.timer -= dt
            if (portal.timer <= 0f) {
                if (Vec2.distSq(portal.pos.x, portal.pos.y, player.pos.x, player.pos.y) < 90000f) {
                    val alternate = map.pickSpawnPoint(player.pos.x, player.pos.y, rng, portal.enemyType.radius)
                    if (alternate != null) portal.pos.set(alternate.x, alternate.y)
                    portal.timer = portal.duration
                    return@forEachActive
                }
                val e = enemies.obtain()
                if (e != null) {
                    e.init(
                        portal.enemyType, portal.pos.x, portal.pos.y,
                        portal.hpScale, portal.speedScale,
                        portal.bossVariant, portal.isHellhound
                    )
                    field.infected(e.pos.x - player.pos.x, if (e.type == EnemyType.BOSS) e.bossVariant else -1)
                    e.flank = portal.flank
                    e.elite = portal.elite
                    if (e.elite) {
                        e.maxHp *= 1.75f
                        e.hp = e.maxHp
                        e.speed *= 1.1f
                        e.scoreValue *= 2
                    }
                    if (e.type == EnemyType.BOSS) {
                        activeBoss = e
                        spawnRing(e.pos.x, e.pos.y, 0xFFE66B46.toInt(), 0.65f, 25f, 360f)
                        addShake(0.65f)
                    } else {
                        spawnRing(e.pos.x, e.pos.y, if (portal.isHellhound) 0xFFFF3322.toInt() else 0xFFFF963F.toInt(), 0.28f, 8f, 58f)
                    }
                }
                portals.releaseAt(idx)
            }
        }
    }

    // =========================================================================
    // ENEMY AI (All Zombies Archetypes + Wall-Sliding Navigation + 3 Boss Variants)
    // =========================================================================
    private fun updateEnemies(dt: Float) {
        activeBoss = null
        flow.update(map, player.pos)
        enemies.forEachActive { idx, e ->
            e.age += dt
            if (e.hitFlash > 0f) e.hitFlash = (e.hitFlash - dt * 5f).coerceAtLeast(0f)
            if (e.type == EnemyType.BOSS) activeBoss = e

            val dx = player.pos.x - e.pos.x
            val dy = player.pos.y - e.pos.y
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            var dirX = dx / dist
            var dirY = dy / dist
            val toPlayerAngle = atan2(dy, dx)

            if (e.recovery > 0f) {
                e.recovery = (e.recovery - dt).coerceAtLeast(0f)
                return@forEachActive
            }
            val routing = map.segmentHitsWallAxis(e.pos.x, e.pos.y, player.pos.x, player.pos.y, e.radius) != 0 &&
                flow.waypoint(e.pos, waypoint)
            if (routing) {
                waypoint.sub(e.pos).normalize()
                dirX = waypoint.x
                dirY = waypoint.y
                e.wallStuckTimer = 0f
            } else if (e.flank != 0f && dist > 180f) {
                waypoint.set(dx - dirY * e.flank * 135f + player.vel.x * 0.28f,
                    dy + dirX * e.flank * 135f + player.vel.y * 0.28f).normalize()
                dirX = waypoint.x
                dirY = waypoint.y
            }

            // If wall-blocked recently, blend tangential slide around corners/doorways
            if (e.wallStuckTimer > 0f) {
                e.wallStuckTimer = (e.wallStuckTimer - dt).coerceAtLeast(0f)
                val tx = -dirY * e.steerSign
                val ty = dirX * e.steerSign
                dirX = dirX * 0.35f + tx * 0.92f
                dirY = dirY * 0.35f + ty * 0.92f
                val l = hypot(dirX, dirY).coerceAtLeast(0.01f)
                dirX /= l
                dirY /= l
            }

            when (e.type) {
                EnemyType.CHASER, EnemyType.MINI_CHASER -> {
                    e.vel.x += (dirX * e.speed - e.vel.x) * (dt * 4.8f).coerceAtMost(1f)
                    e.vel.y += (dirY * e.speed - e.vel.y) * (dt * 4.8f).coerceAtMost(1f)
                    e.angle = e.vel.angle()
                }

                EnemyType.WANDERER -> {
                    val waveAng = atan2(dirY, dirX) + sin(e.age * 3.4f + idx) * 1.05f
                    e.vel.x += (cos(waveAng) * e.speed - e.vel.x) * (dt * 3f).coerceAtMost(1f)
                    e.vel.y += (sin(waveAng) * e.speed - e.vel.y) * (dt * 3f).coerceAtMost(1f)
                    e.angle += dt * 2.8f
                }

                EnemyType.SPLITTER -> {
                    e.vel.x += (dirX * e.speed - e.vel.x) * (dt * 3.4f).coerceAtMost(1f)
                    e.vel.y += (dirY * e.speed - e.vel.y) * (dt * 3.4f).coerceAtMost(1f)
                    e.angle -= dt * 2.2f
                }

                EnemyType.CHARGER -> {
                    e.aiTimer -= dt
                    if (!e.isTelegraphing && !e.isCharging) {
                        e.vel.set(dirX * e.speed * 0.78f, dirY * e.speed * 0.78f)
                        e.angle = toPlayerAngle
                        if (!routing && e.aiTimer <= 0f && dist < 700f) {
                            e.isTelegraphing = true
                            e.aiTimer = if (e.isHellhound) 0.44f else 0.56f
                            e.targetAngle = toPlayerAngle
                        }
                    } else if (e.isTelegraphing) {
                        e.vel.scale(0.86f)
                        e.angle = e.targetAngle
                        if (e.aiTimer <= 0f) {
                            e.isTelegraphing = false
                            e.isCharging = true
                            e.aiTimer = 0.50f
                            e.vel.set(cos(e.targetAngle) * e.speed * 3.7f, sin(e.targetAngle) * e.speed * 3.7f)
                            spawnRing(e.pos.x, e.pos.y, 0xFFFF3344.toInt(), 0.25f, 12f, 68f)
                        }
                    } else if (e.isCharging) {
                        e.vel.scale(0.97f)
                        if (e.aiTimer <= 0f) {
                            e.isCharging = false
                            e.aiTimer = if (e.isHellhound) 1.25f else 1.65f
                        }
                    }
                }

                EnemyType.ORBITER -> {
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
                        spawnEnemyBullet(e.pos.x, e.pos.y, cos(toPlayerAngle) * 395f, sin(toPlayerAngle) * 395f, 0xFFCC55FF.toInt())
                    }
                }

                EnemyType.BOMBER -> {
                    val pull = if (dist > 260f) 1f else -0.45f
                    e.vel.x += (dirX * e.speed * pull - e.vel.x) * (dt * 2.5f).coerceAtMost(1f)
                    e.vel.y += (dirY * e.speed * pull - e.vel.y) * (dt * 2.5f).coerceAtMost(1f)
                    e.angle += dt * 1.4f

                    e.aiTimer -= dt
                    if (e.aiTimer <= 0f) {
                        e.aiTimer = 2.85f
                        val m = mines.obtain()
                        m?.init(e.pos.x, e.pos.y)
                    }
                }

                EnemyType.BRUTE -> {
                    // Armored Panzer-style juggernaut: steady march + periodic radial shockwave slam
                    e.vel.x += (dirX * e.speed - e.vel.x) * (dt * 2.8f).coerceAtMost(1f)
                    e.vel.y += (dirY * e.speed - e.vel.y) * (dt * 2.8f).coerceAtMost(1f)
                    e.angle += dt * 0.9f
                    e.aiTimer -= dt
                    if (e.aiTimer <= 0f && dist < 560f) {
                        e.aiTimer = 3.2f
                        spawnRing(e.pos.x, e.pos.y, 0xFFFF6622.toInt(), 0.42f, 24f, 195f)
                        for (k in 0 until 6) {
                            val a = e.angle + k * (PI.toFloat() / 3f)
                            spawnEnemyBullet(e.pos.x, e.pos.y, cos(a) * 310f, sin(a) * 310f, 0xFFFF6622.toInt(), 8.5f)
                        }
                    }
                }

                EnemyType.PHANTOM -> {
                    // Spectral flanker that blinks short distances toward player flanks
                    e.vel.x += (dirX * e.speed - e.vel.x) * (dt * 4.5f).coerceAtMost(1f)
                    e.vel.y += (dirY * e.speed - e.vel.y) * (dt * 4.5f).coerceAtMost(1f)
                    e.angle = toPlayerAngle
                    e.phaseBlinkAlpha = 0.75f + 0.25f * sin(e.age * 11f)
                    e.aiTimer -= dt
                    if (e.aiTimer <= 0f && dist > 230f && dist < 760f) {
                        e.aiTimer = 2.75f
                        val flankAng = toPlayerAngle + (if (rng.nextBoolean()) 0.72f else -0.72f)
                        val jumpDist = minOf(220f, dist - 165f).coerceAtLeast(80f)
                        spawnRing(e.pos.x, e.pos.y, 0xFF44FFEE.toInt(), 0.25f, 10f, 45f)
                        waypoint.set(e.pos.x + cos(flankAng) * jumpDist, e.pos.y + sin(flankAng) * jumpDist)
                        if (map.segmentHitsWallAxis(e.pos.x, e.pos.y, waypoint.x, waypoint.y, e.radius) == 0 &&
                            !map.resolveCircleWalls(waypoint, e.radius)) e.pos.set(waypoint)
                        spawnRing(e.pos.x, e.pos.y, 0xFF44FFEE.toInt(), 0.30f, 10f, 65f)
                    }
                }

                EnemyType.BOSS -> {
                    updateBossAi(e, dt, dirX, dirY, dist, toPlayerAngle)
                }
            }

            if (routing && !e.isCharging && !e.isTelegraphing) {
                e.vel.set(dirX * e.speed, dirY * e.speed)
            }
            e.facing = when {
                e.isTelegraphing || e.isCharging -> e.targetAngle
                e.type == EnemyType.ORBITER || e.type == EnemyType.BOSS -> toPlayerAngle
                e.vel.lenSq() > 1f -> e.vel.angle()
                else -> e.facing
            }
            e.pos.addScaled(e.vel, dt)
            enemies.forEachActive { otherIndex, other ->
                if (idx != otherIndex) {
                    val ax = e.pos.x - other.pos.x
                    val ay = e.pos.y - other.pos.y
                    val gap = e.radius + other.radius
                    val sq = ax * ax + ay * ay
                    if (sq < gap * gap) {
                        val scale = (1f - sq / (gap * gap)) * 13f * dt
                        if (sq < 1f) e.pos.x += if (idx < otherIndex) -1f else 1f
                        else e.pos.add(ax * scale, ay * scale)
                    }
                }
            }
            val hitWall = map.resolveCircleWalls(e.pos, e.radius)
            if (hitWall) {
                if (e.type == EnemyType.WANDERER) {
                    e.vel.scale(-0.85f)
                } else if (e.type == EnemyType.CHARGER && e.isCharging) {
                    e.isCharging = false
                    e.aiTimer = 1.0f
                    spawnBurst(e.pos.x, e.pos.y, 0xFFFF3344.toInt(), 8, 220f)
                } else {
                    e.wallStuckTimer = 0.45f
                }
            }

            // Player collision check
            if (!player.isInvulnerable && Collisions.circleIntersectsCircle(
                    player.pos.x, player.pos.y, player.radius * 0.84f,
                    e.pos.x, e.pos.y, e.radius * 0.86f
                )
            ) {
                val source = when (e.type) {
                    EnemyType.MINI_CHASER -> DamageSource.PARASITE
                    EnemyType.CHARGER -> if (e.isCharging) DamageSource.CHARGE else DamageSource.BITE
                    EnemyType.BRUTE -> DamageSource.BRUTE
                    EnemyType.BOSS -> DamageSource.BOSS
                    else -> DamageSource.BITE
                }
                damagePlayer(source, e.pos.x, e.pos.y)
                e.recovery = 0.65f
                e.vel.set(0f, 0f)
                e.isCharging = false
            }
        }
    }

    private fun updateBossAi(boss: Enemy, dt: Float, dirX: Float, dirY: Float, dist: Float, toPlayerAngle: Float) {
        if (boss.isTelegraphing) {
            boss.isTelegraphing = false
            boss.isCharging = true
            boss.aiTimer = 0.38f
        }
        if (boss.isCharging) {
            boss.aiTimer -= dt
            boss.vel.set(cos(boss.targetAngle) * 780f, sin(boss.targetAngle) * 780f)
            if (boss.aiTimer <= 0f) {
                hazards.obtain()?.init(boss.pos.x, boss.pos.y, false)
                boss.isCharging = false
                boss.aiTimer = 1.2f
                boss.vel.set(0f, 0f)
            }
            return
        }
        boss.angle += dt * (0.85f + boss.bossVariant * 0.18f)
        boss.shieldAngle -= dt * 1.25f

        val hpRatio = boss.hp / boss.maxHp
        val phaseSpeed = if (hpRatio < 0.5f) 1.38f else 1.0f

        val desired = 360f
        val radial = ((dist - desired) / 220f).coerceIn(-0.7f, 1f)
        val vx = (dirX * radial + -dirY * 0.65f) * boss.speed * phaseSpeed
        val vy = (dirY * radial + dirX * 0.65f) * boss.speed * phaseSpeed
        boss.vel.x += (vx - boss.vel.x) * (dt * 2.2f).coerceAtMost(1f)
        boss.vel.y += (vy - boss.vel.y) * (dt * 2.2f).coerceAtMost(1f)

        boss.aiTimer -= dt
        if (boss.aiTimer <= 0f) {
            boss.aiPhase = (boss.aiPhase + 1) % 3
            val variant = boss.bossVariant % 3
            when (boss.aiPhase) {
                0 -> {
                    val spokes = (if (hpRatio < 0.5f) 14 else 10) + variant * 2
                    val base = boss.angle
                    val col = if (variant == 1) 0xFFB7CA5A.toInt() else if (variant == 2) 0xFFFF963F.toInt() else 0xFFE66B46.toInt()
                    for (i in 0 until spokes) {
                        val a = base + (i.toFloat() / spokes) * (2f * PI.toFloat())
                        spawnEnemyBullet(boss.pos.x, boss.pos.y, cos(a) * (340f + variant * 30f), sin(a) * (340f + variant * 30f), col, 9f)
                    }
                    audio.play(SfxType.SHOOT_HEAVY, 0.5f, 0.08f)
                    boss.aiTimer = if (hpRatio < 0.5f) 1.25f else 1.60f
                }
                1 -> {
                    val halfFan = if (variant == 2) 5 else 2
                    for (k in -halfFan..halfFan) {
                        val a = toPlayerAngle + k * 0.14f
                        spawnEnemyBullet(boss.pos.x, boss.pos.y, cos(a) * 465f, sin(a) * 465f, 0xFFFFAA00.toInt(), 8.5f)
                    }
                    audio.play(SfxType.SHOOT, 0.55f, 0.05f, 0.75f)
                    boss.aiTimer = 1.30f
                }
                2 -> {
                    spawnRing(boss.pos.x, boss.pos.y, 0xFFE66B46.toInt(), 0.45f, 40f, 230f)
                    if (variant == 1) {
                        hazards.obtain()?.init(player.pos.x, player.pos.y, true)
                    }
                    if (variant == 2 || waveDirector.currentWave >= 20) {
                        // El Coronel deploys mines. All variants gain this pattern in late rounds.
                        for (mAngle in 0 until 3) {
                            val a = boss.angle + mAngle * (2f * PI.toFloat() / 3f)
                            val mine = mines.obtain()
                            mine?.init(boss.pos.x + cos(a) * 95f, boss.pos.y + sin(a) * 95f)
                        }
                    }
                    if (variant == 0) {
                        boss.vel.set(0f, 0f)
                        boss.isTelegraphing = true
                        boss.targetAngle = toPlayerAngle
                        boss.recovery = 0.6f
                    }
                    boss.aiTimer = if (hpRatio < 0.5f) 1.55f else 2.10f
                }
            }
        }
    }

    private fun spawnEnemyBullet(x: Float, y: Float, vx: Float, vy: Float, color: Int, radius: Float = 7.5f) {
        val b = enemyBullets.obtain() ?: return
        b.init(x, y, vx, vy, radius, 1f, 3.8f, color, isEnemy = true)
    }

    // =========================================================================
    // MINES, PROJECTILES, EXPLOSIONS, TESLA CHAINING, PICKUPS
    // =========================================================================
    private fun updateHazards(dt: Float) {
        hazards.forEachActive { index, h ->
            h.warning -= dt
            if (h.warning > 0f) return@forEachActive
            if (Vec2.distSq(player.pos.x, player.pos.y, h.pos.x, h.pos.y) <= h.radius * h.radius &&
                map.segmentHitsWallAxis(h.pos.x, h.pos.y, player.pos.x, player.pos.y) == 0) {
                damagePlayer(if (h.toxic) DamageSource.BULLET else DamageSource.BOSS, h.pos.x, h.pos.y)
            }
            h.remaining -= dt
            if (h.remaining <= 0f) {
                if (!h.toxic) {
                    addShake(0.35f)
                    spawnBurst(h.pos.x, h.pos.y, 0xffffb452.toInt(), 30, 470f)
                    audio.play(SfxType.EXPLODE_SMALL, 0.8f)
                }
                hazards.releaseAt(index)
            }
        }
    }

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
        audio.play(SfxType.EXPLODE_SMALL, 0.7f)
        addShake(0.28f)

        if (!player.isInvulnerable && Vec2.distSq(player.pos.x, player.pos.y, m.pos.x, m.pos.y) <= m.blastRadius * m.blastRadius) {
            damagePlayer(DamageSource.MINE, m.pos.x, m.pos.y)
        }
        mines.releaseAt(idx)
    }

    private fun updateProjectiles(dt: Float) {
        // Player bullets
        playerBullets.forEachActive { bIdx, b ->
            b.prevPos.set(b.pos)
            b.pos.addScaled(b.vel, dt)
            b.life -= dt

            var destroyed = b.life <= 0f

            // Arena boundary & map wall collisions / ricochet
            if (!destroyed) {
                if (b.pos.x < b.radius || b.pos.x > map.width - b.radius) {
                    if (b.ricochetLeft > 0) {
                        b.ricochetLeft--
                        b.vel.x = -b.vel.x
                        b.pos.x = b.pos.x.coerceIn(b.radius, map.width - b.radius)
                        spawnBurst(b.pos.x, b.pos.y, b.color, 4, 160f)
                    } else {
                        if (b.explosionRadius > 0f) triggerProjectileExplosion(b)
                        destroyed = true
                    }
                }
                if (!destroyed && (b.pos.y < b.radius || b.pos.y > map.height - b.radius)) {
                    if (b.ricochetLeft > 0) {
                        b.ricochetLeft--
                        b.vel.y = -b.vel.y
                        b.pos.y = b.pos.y.coerceIn(b.radius, map.height - b.radius)
                        spawnBurst(b.pos.x, b.pos.y, b.color, 4, 160f)
                    } else {
                        if (b.explosionRadius > 0f) triggerProjectileExplosion(b)
                        destroyed = true
                    }
                }
            }

            if (!destroyed) {
                val wallAxis = map.segmentHitsWallAxis(b.prevPos.x, b.prevPos.y, b.pos.x, b.pos.y, b.radius * 0.5f)
                if (wallAxis != 0) {
                    if (b.ricochetLeft > 0) {
                        b.ricochetLeft--
                        if (wallAxis == 1) b.vel.x = -b.vel.x else b.vel.y = -b.vel.y
                        b.pos.set(b.prevPos)
                        spawnBurst(b.pos.x, b.pos.y, b.color, 5, 175f)
                    } else {
                        spawnBurst(b.pos.x, b.pos.y, b.color, 4, 150f)
                        if (b.explosionRadius > 0f) triggerProjectileExplosion(b)
                        destroyed = true
                    }
                }
            }

            // Enemy hit checks
            if (!destroyed) {
                enemies.forEachActive hit@{ eIdx, e ->
                    if (destroyed) return@hit
                    if (Collisions.circleIntersectsSegment(
                            e.pos.x, e.pos.y, e.radius + b.radius,
                            b.prevPos.x, b.prevPos.y, b.pos.x, b.pos.y
                        )
                    ) {
                        val hitAngle = atan2(b.pos.y - e.pos.y, b.pos.x - e.pos.x)
                        if (e.type == EnemyType.ORBITER && !b.isWonder && Collisions.isAngleWithinArc(hitAngle, e.shieldAngle, 0.95f)) {
                            spawnBurst(b.pos.x, b.pos.y, 0xFF88DDFF.toInt(), 5, 190f)
                            audio.play(SfxType.HIT, 0.35f, 0.15f)
                            destroyed = true
                        } else {
                            val finalDmg = if (player.instaKillTimer > 0f && e.type != EnemyType.BOSS) 9999f else b.damage
                            damageEnemy(eIdx, e, finalDmg, b.pos.x, b.pos.y, awardHitEssence = true)

                            if (b.explosionRadius > 0f) {
                                triggerProjectileExplosion(b, skipEnemyIdx = eIdx)
                            }
                            if (b.chainTargets > 0) {
                                triggerTeslaChain(eIdx, e.pos.x, e.pos.y, b.chainTargets, finalDmg * 0.85f, b.color)
                            }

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

        // Enemy bullets (blocked by map walls & closed doors!)
        enemyBullets.forEachActive { bIdx, b ->
            b.prevPos.set(b.pos)
            b.pos.addScaled(b.vel, dt)
            b.life -= dt

            val outOfBounds = b.pos.x < 0f || b.pos.x > map.width ||
                b.pos.y < 0f || b.pos.y > map.height ||
                map.segmentHitsWallAxis(b.prevPos.x, b.prevPos.y, b.pos.x, b.pos.y, b.radius * 0.5f) != 0
            if (b.life <= 0f || outOfBounds) {
                enemyBullets.releaseAt(bIdx)
                return@forEachActive
            }

            if (!player.isInvulnerable && Collisions.circleIntersectsCircle(
                    player.pos.x, player.pos.y, player.radius * 0.78f,
                    b.pos.x, b.pos.y, b.radius
                )
            ) {
                damagePlayer(DamageSource.BULLET, b.pos.x, b.pos.y)
                enemyBullets.releaseAt(bIdx)
            }
        }
    }

    private fun triggerProjectileExplosion(b: Projectile, skipEnemyIdx: Int = -1) {
        val r = b.explosionRadius
        spawnRing(b.pos.x, b.pos.y, b.color, 0.32f, 12f, r)
        spawnBurst(b.pos.x, b.pos.y, b.color, 14, 300f)
        audio.play(SfxType.EXPLODE_SMALL, 0.55f, 0.12f)
        addShake(0.18f)

        val splashDmg = if (player.instaKillTimer > 0f) 9999f else b.damage * 0.78f
        enemies.forEachActive { eIdx, e ->
            if (eIdx == skipEnemyIdx) return@forEachActive
            val maxD = r + e.radius
            if (Vec2.distSq(b.pos.x, b.pos.y, e.pos.x, e.pos.y) <= maxD * maxD) {
                val dmg = if (e.type == EnemyType.BOSS && player.instaKillTimer > 0f) b.damage * 0.78f else splashDmg
                damageEnemy(eIdx, e, dmg, e.pos.x, e.pos.y, awardHitEssence = false)
            }
        }
    }

    private fun triggerTeslaChain(startIdx: Int, startX: Float, startY: Float, maxJumps: Int, arcDmg: Float, color: Int) {
        chainVisited.fill(false)
        if (startIdx in chainVisited.indices) chainVisited[startIdx] = true

        var curX = startX
        var curY = startY
        var jumps = 0
        val maxRangeSq = 330f * 330f

        while (jumps < maxJumps) {
            var bestIdx = -1
            var bestEnemy: Enemy? = null
            var bestDistSq = maxRangeSq

            enemies.forEachActive { idx, candidate ->
                if (idx in chainVisited.indices && chainVisited[idx]) return@forEachActive
                val dSq = Vec2.distSq(curX, curY, candidate.pos.x, candidate.pos.y)
                if (dSq < bestDistSq) {
                    bestDistSq = dSq
                    bestIdx = idx
                    bestEnemy = candidate
                }
            }

            val target = bestEnemy ?: break
            if (bestIdx in chainVisited.indices) chainVisited[bestIdx] = true
            spawnLightning(curX, curY, target.pos.x, target.pos.y, color, 0.24f, 4.8f)
            spawnRing(target.pos.x, target.pos.y, color, 0.22f, 8f, 44f)
            curX = target.pos.x
            curY = target.pos.y
            val d = if (target.type == EnemyType.BOSS && player.instaKillTimer > 0f) player.effectiveDamage() else arcDmg
            damageEnemy(bestIdx, target, d, target.pos.x, target.pos.y, awardHitEssence = false)
            jumps++
        }
    }

    private fun damageEnemy(
        idx: Int,
        e: Enemy,
        dmg: Float,
        hitX: Float,
        hitY: Float,
        awardHitEssence: Boolean = true
    ) {
        e.hp -= dmg
        e.hitFlash = 1f
        spawnBurst(hitX, hitY, if (settings.blood) 0xff8e3023.toInt() else 0xff96866b.toInt(), 4, 185f)

        // CoD Zombies dopamine: +10 Essence per hit!
        if (awardHitEssence) {
            val hitPts = if (player.doublePointsTimer > 0f) 20 else 10
            player.essence += hitPts
            score += hitPts
            hitMarkerTimer = 0.13f
            hitMarkerKill = e.hp <= 0f
            hitMarkerX = hitX
            hitMarkerY = hitY
        }

        if (e.hp <= 0f) {
            killEnemy(idx, e)
        } else {
            audio.play(SfxType.HIT, 0.34f, 0.10f)
        }
    }

    private fun killEnemy(idx: Int, e: Enemy) {
        aftermath.down(e, runElapsedSec)
        val dpMult = if (player.doublePointsTimer > 0f) 2 else 1
        val pts = combo.registerKill(e.scoreValue) * dpMult
        val essenceGain = when (e.type) {
            EnemyType.BOSS -> 600
            EnemyType.BRUTE -> 220
            EnemyType.ORBITER, EnemyType.BOMBER, EnemyType.PHANTOM -> 110
            EnemyType.SPLITTER, EnemyType.CHARGER -> 90
            EnemyType.MINI_CHASER -> 40
            else -> 70
        } * dpMult * (if (e.elite) 2 else 1)

        score += pts
        player.essence += essenceGain
        killsThisRun++
        if (score > careerStats.highScore) isNewHighScore = true

        // Combo milestone dopamine celebrations
        if (combo.multiplier >= lastComboMilestone + 4 || (combo.multiplier == 4 && lastComboMilestone < 4)) {
            lastComboMilestone = combo.multiplier
            val shout = when {
                combo.multiplier >= 16 -> "¡MASACRE x16!"
                combo.multiplier >= 12 -> "¡IMPARABLE x${combo.multiplier}!"
                combo.multiplier >= 8 -> "¡FIEBRE LETAL x${combo.multiplier}!"
                else -> "¡RACHA x${combo.multiplier}!"
            }
            spawnFloatText(player.pos.x, player.pos.y - 54f, shout, 0xFFFFB452.toInt(), 1.15f, 1.32f)
        }

        val col = if (settings.blood) 0xff8e3023.toInt() else 0xff96866b.toInt()
        val isBoss = e.type == EnemyType.BOSS

        if (isBoss) {
            hitStopTimer = 0.095f
            slowMoTimer = 0.48f
            addShake(1.0f)
            audio.play(SfxType.EXPLODE_BIG, 1.0f, 0.03f)
            haptics.bombPulse()
            spawnRing(e.pos.x, e.pos.y, 0xFFFFFFFF.toInt(), 0.70f, 30f, 460f)
            spawnRing(e.pos.x, e.pos.y, col, 0.80f, 20f, 350f)
            spawnBurst(e.pos.x, e.pos.y, col, 54, 540f)
            announcePowerUp("${e.bossTitle()} DESTRUIDO", "+$essenceGain ESENCIA • BOTÍN LEGENDARIO", 0xFFFFB452.toInt())
            spawnPickup(e.pos.x - 42f, e.pos.y, PickupType.MAX_CHARGE)
            spawnPickup(e.pos.x + 42f, e.pos.y, PickupType.DOUBLE_POINTS)
            spawnPickup(e.pos.x, e.pos.y - 42f, PickupType.REPAIR_KIT)
        } else {
            val killPitch = (0.95f + combo.multiplier * 0.038f).coerceAtMost(1.55f)
            audio.play(SfxType.KILL_CONFIRM, 0.45f, 0.04f, killPitch)
            audio.play(SfxType.EXPLODE_SMALL, if (e.type == EnemyType.BRUTE) 0.8f else 0.48f, 0.12f)
            addShake(if (e.type == EnemyType.BRUTE) 0.34f else 0.14f)
            spawnRing(e.pos.x, e.pos.y, col, 0.30f, 10f, e.radius * 3.0f)
            spawnBurst(e.pos.x, e.pos.y, col, if (e.type == EnemyType.BRUTE) 28 else 15, 330f)
            val txt = if (player.doublePointsTimer > 0f) "+$essenceGain x2" else "+$essenceGain"
            spawnFloatText(e.pos.x, e.pos.y - 12f, txt, if (player.instaKillTimer > 0f) 0xFFB7CA5A.toInt() else col, 0.72f, if (combo.multiplier >= 4) 1.05f else 0.90f)
        }

        // Special death behaviors
        if (e.type == EnemyType.SPLITTER) {
            for (s in -1..1 step 2) {
                if (enemies.activeCount + portals.activeCount >= waveDirector.currentPlan.maxConcurrent) break
                val frag = enemies.obtain()
                frag?.init(EnemyType.MINI_CHASER, e.pos.x + s * 18f, e.pos.y + s * 10f, 1f, 1f)
                if (frag != null) map.resolveCircleWalls(frag.pos, frag.radius)
            }
        } else if (e.type == EnemyType.BOMBER) {
            val blast = 128f
            spawnRing(e.pos.x, e.pos.y, 0xFFFF8800.toInt(), 0.34f, 16f, blast)
            if (!player.isInvulnerable && Vec2.distSq(player.pos.x, player.pos.y, e.pos.x, e.pos.y) <= blast * blast) {
                damagePlayer(DamageSource.BLAST, e.pos.x, e.pos.y)
            }
        }

        // Loot & Zombies Power-Up Drops
        if (!isBoss) {
            val roll = rng.nextFloat()
            val bruteBoost = if (e.type == EnemyType.BRUTE) 0.30f else 0f
            when {
                roll < 0.018f + bruteBoost * 0.25f -> spawnPickup(e.pos.x, e.pos.y, PickupType.INSTA_KILL)
                roll < 0.036f + bruteBoost * 0.50f -> spawnPickup(e.pos.x, e.pos.y, PickupType.DOUBLE_POINTS)
                roll < 0.048f + bruteBoost * 0.65f -> spawnPickup(e.pos.x, e.pos.y, PickupType.NUKE)
                roll < 0.062f + bruteBoost * 0.85f -> spawnPickup(e.pos.x, e.pos.y, PickupType.MAX_CHARGE)
                roll < 0.36f -> spawnPickup(e.pos.x, e.pos.y, PickupType.SCORE_GEM, 50 * dpMult)
                roll < 0.40f -> spawnPickup(e.pos.x, e.pos.y, PickupType.RAPID_FIRE)
                roll < 0.43f -> spawnPickup(e.pos.x, e.pos.y, PickupType.TRIPLE_SHOT)
                roll < 0.455f -> spawnPickup(e.pos.x, e.pos.y, PickupType.OVERDRIVE)
                roll < 0.478f -> spawnPickup(e.pos.x, e.pos.y, PickupType.SHIELD_ORB)
                roll < 0.495f -> spawnPickup(e.pos.x, e.pos.y, PickupType.BOMB_CHARGE)
                roll < 0.506f -> spawnPickup(e.pos.x, e.pos.y, PickupType.REPAIR_KIT)
            }
        }

        enemies.releaseAt(idx)
    }

    private fun damagePlayer(source: DamageSource, x: Float, y: Float) {
        val amount = (source.base * waveDirector.currentPlan.damageScale + 0.5f).toInt()
        if (!player.applyDamage(amount, source)) return
        player.hitFrom = atan2(y - player.pos.y, x - player.pos.x)
        damageFlash = 0.85f
        hitStopTimer = 0.055f
        addShake(0.75f)
        combo.onPlayerDamaged()
        audio.play(SfxType.DAMAGE, 0.95f, 0.04f)
        haptics.hurtPulse()
        spawnRing(player.pos.x, player.pos.y, 0xFFFF2244.toInt(), 0.45f, 22f, 190f)
        spawnBurst(player.pos.x, player.pos.y, 0xFFFF4466.toInt(), 22, 360f)

        spawnFloatText(player.pos.x, player.pos.y - 34f, "-$amount", 0xFFFFB452.toInt(), 0.9f, 1.1f)
        if (player.health <= 0) triggerGameOver()
    }

    private fun triggerGameOver() {
        careerStats = persistence.recordRun(
            score = score,
            wave = waveDirector.currentWave,
            bestCombo = combo.bestStreak,
            kills = killsThisRun,
            durationSec = runElapsedSec.toInt(),
            mapOrdinal = selectedMap.ordinal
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
                val pull = 700f * (1f - d / player.magnetRadius).coerceAtLeast(0.25f)
                p.pos.x += (dx / d) * pull * dt
                p.pos.y += (dy / d) * pull * dt
            }
            if (dSq <= (player.radius + 22f) * (player.radius + 22f)) {
                collectPickup(p)
                pickups.releaseAt(idx)
            }
        }
    }

    private fun collectPickup(p: Pickup) {
        haptics.lightTap()
        spawnRing(p.pos.x, p.pos.y, p.type.color, 0.30f, 10f, if (p.type.isZombiesDrop) 120f else 54f)
        when (p.type) {
            PickupType.SCORE_GEM -> {
                audio.play(SfxType.PICKUP, 0.55f, 0.10f)
                score += p.value
                player.essence += p.value
            }
            PickupType.RAPID_FIRE -> {
                audio.play(SfxType.PICKUP, 0.7f, 0.06f)
                player.rapidFireTimer = 7.5f
                spawnFloatText(p.pos.x, p.pos.y, "CADENCIA TURBO!", p.type.color)
            }
            PickupType.TRIPLE_SHOT -> {
                audio.play(SfxType.PICKUP, 0.7f, 0.06f)
                player.tripleShotTimer = 8.0f
                spawnFloatText(p.pos.x, p.pos.y, "DISPARO TRIPLE!", p.type.color)
            }
            PickupType.OVERDRIVE -> {
                audio.play(SfxType.UPGRADE, 0.8f, 0.04f)
                player.overdriveTimer = 7.0f
                spawnFloatText(p.pos.x, p.pos.y, "¡ADRENALINA!", p.type.color, 1.0f, 1.2f)
            }
            PickupType.SHIELD_ORB -> {
                audio.play(SfxType.PICKUP, 0.7f, 0.06f)
                player.restorePlate()
                spawnFloatText(p.pos.x, p.pos.y, "+1 PLACA", p.type.color)
            }
            PickupType.BOMB_CHARGE -> {
                audio.play(SfxType.PICKUP, 0.75f, 0.05f)
                player.bombs = (player.bombs + 1).coerceAtMost(player.maxBombs)
                spawnFloatText(p.pos.x, p.pos.y, "+1 GRANADA", p.type.color)
            }
            PickupType.REPAIR_KIT -> {
                audio.play(SfxType.BUY_SUCCESS, 0.75f, 0.04f)
                player.heal(35)
                spawnFloatText(p.pos.x, p.pos.y, "+35 HP", p.type.color)
            }
            PickupType.INSTA_KILL -> {
                audio.play(SfxType.UPGRADE, 0.95f, 0.02f, 1.2f)
                haptics.dashPulse()
                player.instaKillTimer = 13.0f
                announcePowerUp("¡INSTA-KILL!", "1 IMPACTO = BAJA LETAL (13s)", p.type.color)
            }
            PickupType.DOUBLE_POINTS -> {
                audio.play(SfxType.BUY_SUCCESS, 0.95f, 0.02f, 1.15f)
                haptics.dashPulse()
                player.doublePointsTimer = 16.0f
                announcePowerUp("¡DOBLE PUNTOS x2!", "ESENCIA Y PUNTUACIÓN DUPLICADAS (16s)", p.type.color)
            }
            PickupType.NUKE -> {
                triggerNukePowerUp()
            }
            PickupType.MAX_CHARGE -> {
                audio.play(SfxType.POWER_ON, 0.9f, 0.02f)
                haptics.dashPulse()
                player.armor = player.maxArmor
                player.bombs = (player.bombs + 1).coerceAtMost(player.maxBombs)
                player.dashCooldown.reset()
                player.overdriveTimer = maxOf(player.overdriveTimer, 4.5f)
                announcePowerUp("¡CARGA MÁXIMA!", "BLINDAJE COMPLETO • GRANADA • ADRENALINA", p.type.color)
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
            ft.pos.y -= 44f * dt
            if (ft.life <= 0f) floatTexts.releaseAt(idx)
        }
    }

    private fun updateCamera(dt: Float) {
        val zoom = minOf(screenW / 1344f, screenH / 756f).coerceIn(0.50f, 1.95f)
        val leadX = player.pos.x + input.aimX * minOf(72f, screenW * 0.06f / zoom)
        val leadY = player.pos.y + input.aimY * minOf(48f, screenH * 0.06f / zoom)
        val smooth = (dt * 8.0f).coerceAtMost(1f)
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
        val visibleCount = count * (settings.quality + 1) / 3
        for (i in 0 until visibleCount) {
            val p = particles.obtain() ?: break
            val ang = rng.nextFloat() * 2f * PI.toFloat()
            val spd = (0.25f + rng.nextFloat() * 0.75f) * maxSpeed
            if (i % 3 == 0) {
                p.initShard(
                    x, y, cos(ang) * spd, sin(ang) * spd,
                    color, 0.35f + rng.nextFloat() * 0.35f,
                    6f + rng.nextFloat() * 6.5f, (rng.nextFloat() - 0.5f) * 14f
                )
            } else {
                p.initSpark(
                    x, y, cos(ang) * spd, sin(ang) * spd,
                    color, 0.25f + rng.nextFloat() * 0.35f,
                    3.5f + rng.nextFloat() * 3.8f
                )
            }
        }
    }

    private fun spawnRing(x: Float, y: Float, color: Int, life: Float, startR: Float, endR: Float) {
        val p = particles.obtain() ?: return
        p.initRing(x, y, color, life, startR, endR)
    }

    private fun spawnLightning(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, life: Float = 0.22f, width: Float = 4.5f) {
        val p = particles.obtain() ?: return
        p.initLightning(x1, y1, x2, y2, color, life, width)
    }

    private fun spawnFloatText(x: Float, y: Float, text: String, color: Int, life: Float = 0.85f, scale: Float = 1f) {
        val ft = floatTexts.obtain() ?: return
        ft.init(x, y, text, color, life, scale)
    }

    fun render(canvas: Canvas) {
        renderer.render(canvas, this)
    }
}
