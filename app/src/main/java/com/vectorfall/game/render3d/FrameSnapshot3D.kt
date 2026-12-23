package com.vectorfall.game.render3d

import com.vectorfall.game.engine.GameConfig
import com.vectorfall.game.engine.GameEngine
import com.vectorfall.game.engine.GameState
import com.vectorfall.game.entities.EnemyType
import com.vectorfall.game.entities.ParticleKind
import com.vectorfall.game.entities.PickupType
import com.vectorfall.game.maps.BoxPhase
import com.vectorfall.game.maps.InteractableKind
import com.vectorfall.game.maps.MapId
import com.vectorfall.game.weapons.WeaponId

/**
 * Zero-GC preallocated snapshot copied from [GameEngine] under its lock so the
 * OpenGL ES 2.0 renderer draws an entire frame without holding the simulation lock.
 */
internal class FrameSnapshot3D {
    class DoorSnap {
        var x = 0f; var y = 0f; var w = 0f; var h = 0f
        var isOpen = false; var openAnim = 0f
    }

    class StationSnap {
        var kind = InteractableKind.SUPPLY
        var x = 0f; var y = 0f; var zoneId = 0
        var requiresPower = false; var used = false
        var activeTimer = 0f; var cooldownTimer = 0f
        var trapX = 0f; var trapY = 0f; var trapW = 0f; var trapH = 0f
        var weaponId: WeaponId? = null
        var boxPhase = BoxPhase.IDLE
        var boxDisplayWeapon = WeaponId.VORTEX_SMG
        var boxResultWeapon = WeaponId.VORTEX_SMG
    }

    class EnemySnap {
        var type = EnemyType.CHASER
        var x = 0f; var y = 0f; var facing = 0f; var radius = 20f
        var speedSq = 0f; var age = 0f; var hitFlash = 0f
        var stun = 0f; var burn = 0f; var recovery = 0f
        var bossVariant = 0; var isHellhound = false; var elite = false
        var isTelegraphing = false; var isCharging = false
        var phaseBlinkAlpha = 1f; var aiTimer = 0f
    }

    class BulletSnap {
        var x = 0f; var y = 0f; var px = 0f; var py = 0f
        var vx = 0f; var vy = 0f
        var radius = 6f; var color = 0; var isWonder = false
        var isPap = false; var isExplosive = false
        var isLauncher = false; var lifeRatio = 1f
        var incendiary = false; var shotgun = false; var pierce = 0
    }

    class PickupSnap {
        var type = PickupType.AMMO
        var x = 0f; var y = 0f; var age = 0f; var color = 0
    }

    class MineSnap {
        var x = 0f; var y = 0f; var radius = 14f; var blastRadius = 115f; var armed = false
    }

    class HazardSnap {
        var x = 0f; var y = 0f; var radius = 104f; var warning = false; var toxic = false
    }

    class PortalSnap {
        var x = 0f; var y = 0f; var timer = 0f
    }

    class GrenadeSnap {
        var x = 0f; var y = 0f; var ox = 0f; var oy = 0f; var radius = 205f; var fuse = 1.2f; var aiming = false
    }

    class ParticleSnap {
        var kind = ParticleKind.SPARK
        var x = 0f; var y = 0f; var ex = 0f; var ey = 0f
        var color = 0; var lifeRatio = 1f; var size = 4f; var endSize = 1f; var angle = 0f
    }

    class TraceSnap {
        var x = 0f; var y = 0f; var angle = 0f; var age = 0f; var size = 0f; var row = 0
    }

    var isWorldActive = false
    var mapId = MapId.BUNKER_NEON
    var mapWidth = 5120f
    var mapHeight = 2880f
    var powerOn = false
    var hellhoundWave = false
    var quality = 2
    var blood = true
    var time = 0f
    var uiTime = 0f
    var camX = 0f
    var camY = 0f
    var shakeAmp = 0f
    var mapVersion = 0
    private var lastMapId: MapId? = null

    val unlockedZones = BooleanArray(8)

    // Player
    var px = 0f; var py = 0f
    var pMoveAngle = 0f; var pAimAngle = 0f
    var pSpeedSq = 0f; var pIsDashing = false
    var pWeapon = WeaponId.PULSE_PISTOL
    var pNeedsKnife = false; var pPap = false
    var pMuzzle = 0f; var pHurt = 0f; var pFiring = false
    var pColor = 0xFFE7E2D3.toInt()
    var pOverdrive = false; var pInstaKill = false

    val doors = Array(16) { DoorSnap() }; var doorCount = 0
    val stations = Array(32) { StationSnap() }; var stationCount = 0
    val enemies = Array(GameConfig.MAX_ENEMIES) { EnemySnap() }; var enemyCount = 0
    val pBullets = Array(GameConfig.MAX_PLAYER_BULLETS) { BulletSnap() }; var pBulletCount = 0
    val eBullets = Array(GameConfig.MAX_ENEMY_BULLETS) { BulletSnap() }; var eBulletCount = 0
    val pickups = Array(GameConfig.MAX_PICKUPS) { PickupSnap() }; var pickupCount = 0
    val mines = Array(GameConfig.MAX_MINES) { MineSnap() }; var mineCount = 0
    val hazards = Array(12) { HazardSnap() }; var hazardCount = 0
    val portals = Array(GameConfig.MAX_SPAWN_PORTALS) { PortalSnap() }; var portalCount = 0
    val grenades = Array(12) { GrenadeSnap() }; var grenadeCount = 0
    val particles = Array(GameConfig.MAX_PARTICLES) { ParticleSnap() }; var particleCount = 0
    val stains = Array(80) { TraceSnap() }; var stainCount = 0
    val fallen = Array(30) { TraceSnap() }; var fallenCount = 0
    val casings = Array(48) { TraceSnap() }; var casingCount = 0

    // Training destination marker (if active)
    var hasTrainingMark = false
    var trainX = 0f; var trainY = 0f

    private val tmpClamp = FloatArray(2)

    fun capture(engine: GameEngine, viewW: Int, viewH: Int, camera: Camera3D) {
        val state = engine.state
        isWorldActive = state == GameState.PLAYING || state == GameState.PAUSED ||
            state == GameState.SHOP || state == GameState.GAME_OVER
        if (!isWorldActive) return

        val m = engine.map
        mapId = m.mapId
        if (lastMapId != mapId) {
            lastMapId = mapId
            mapVersion++
        }
        mapWidth = m.width
        mapHeight = m.height
        powerOn = m.powerOn
        hellhoundWave = engine.waveDirector.currentPlan.isHellhoundWave
        quality = engine.settings.quality
        blood = engine.settings.blood
        time = engine.runElapsedSec
        uiTime = engine.uiAnimTime
        shakeAmp = engine.screenShake * engine.screenShake * 30f

        camera.clampTargetSim(engine.camPos.x, engine.camPos.y, m.width, m.height, viewW, viewH, tmpClamp)
        camX = tmpClamp[0]
        camY = tmpClamp[1]

        for (i in unlockedZones.indices) {
            unlockedZones[i] = m.isZoneUnlocked(i)
        }

        val p = engine.player
        px = p.pos.x; py = p.pos.y
        pMoveAngle = p.moveAngle; pAimAngle = p.aimAngle
        pSpeedSq = p.vel.lenSq(); pIsDashing = p.isDashing
        pWeapon = p.activeWeapon.id
        pNeedsKnife = p.needsKnife
        pPap = p.activeWeapon.packAPunched
        pMuzzle = p.muzzleFlashTimer
        pHurt = p.hurtFlash
        pFiring = engine.input.isFiring
        pColor = p.activeWeapon.activeColor
        pOverdrive = p.overdriveTimer > 0f
        pInstaKill = p.instaKillTimer > 0f

        hasTrainingMark = engine.training.step > 0 &&
            (engine.training.x != p.pos.x || engine.training.y != p.pos.y)
        trainX = engine.training.x; trainY = engine.training.y

        doorCount = minOf(m.doors.size, doors.size)
        for (i in 0 until doorCount) {
            val s = m.doors[i]; val d = doors[i]
            d.x = s.x; d.y = s.y; d.w = s.w; d.h = s.h
            d.isOpen = s.isOpen; d.openAnim = s.openAnim
        }

        stationCount = minOf(m.interactables.size, stations.size)
        for (i in 0 until stationCount) {
            val s = m.interactables[i]; val d = stations[i]
            d.kind = s.kind; d.x = s.x; d.y = s.y; d.zoneId = s.zoneId
            d.requiresPower = s.requiresPower; d.used = s.used
            d.activeTimer = s.activeTimer; d.cooldownTimer = s.cooldownTimer
            d.trapX = s.trapX; d.trapY = s.trapY; d.trapW = s.trapW; d.trapH = s.trapH
            d.weaponId = s.weaponId
            d.boxPhase = s.boxPhase
            d.boxDisplayWeapon = s.boxDisplayWeapon
            d.boxResultWeapon = s.boxResultWeapon
        }

        enemyCount = 0
        engine.enemies.forEachActive { _, e ->
            if (enemyCount < enemies.size) {
                val d = enemies[enemyCount++]
                d.type = e.type; d.x = e.pos.x; d.y = e.pos.y
                d.facing = e.facing; d.radius = e.radius
                d.speedSq = e.vel.lenSq(); d.age = e.age
                d.hitFlash = e.hitFlash; d.stun = e.stun; d.burn = e.burn; d.recovery = e.recovery
                d.bossVariant = e.bossVariant; d.isHellhound = e.isHellhound; d.elite = e.elite
                d.isTelegraphing = e.isTelegraphing; d.isCharging = e.isCharging
                d.phaseBlinkAlpha = e.phaseBlinkAlpha; d.aiTimer = e.aiTimer
            }
        }

        pBulletCount = 0
        engine.playerBullets.forEachActive { _, b ->
            if (pBulletCount < pBullets.size) {
                val d = pBullets[pBulletCount++]
                d.x = b.pos.x; d.y = b.pos.y; d.px = b.prevPos.x; d.py = b.prevPos.y
                d.vx = b.vel.x; d.vy = b.vel.y
                d.radius = b.radius; d.color = b.color; d.isWonder = b.isWonder
                d.isPap = b.isPackAPunched; d.isExplosive = b.explosionRadius > 0f
                d.isLauncher = b.dangerous
                d.lifeRatio = (b.life / 1.6f).coerceIn(0f, 1f)
                d.incendiary = b.incendiary; d.shotgun = b.shotgun; d.pierce = b.pierceLeft
            }
        }

        eBulletCount = 0
        engine.enemyBullets.forEachActive { _, b ->
            if (eBulletCount < eBullets.size) {
                val d = eBullets[eBulletCount++]
                d.x = b.pos.x; d.y = b.pos.y; d.px = b.prevPos.x; d.py = b.prevPos.y
                d.vx = b.vel.x; d.vy = b.vel.y
                d.radius = b.radius; d.color = b.color
            }
        }

        pickupCount = 0
        engine.pickups.forEachActive { _, pk ->
            if (pickupCount < pickups.size) {
                val d = pickups[pickupCount++]
                d.type = pk.type; d.x = pk.pos.x; d.y = pk.pos.y
                d.age = pk.age; d.color = pk.type.color
            }
        }

        mineCount = 0
        engine.mines.forEachActive { _, mn ->
            if (mineCount < mines.size) {
                val d = mines[mineCount++]
                d.x = mn.pos.x; d.y = mn.pos.y; d.radius = mn.radius
                d.blastRadius = mn.blastRadius; d.armed = mn.armTimer <= 0f
            }
        }

        hazardCount = 0
        engine.hazards.forEachActive { _, hz ->
            if (hazardCount < hazards.size) {
                val d = hazards[hazardCount++]
                d.x = hz.pos.x; d.y = hz.pos.y; d.radius = hz.radius
                d.warning = hz.warning > 0f; d.toxic = hz.toxic
            }
        }

        portalCount = 0
        engine.portals.forEachActive { _, pt ->
            if (portalCount < portals.size) {
                val d = portals[portalCount++]
                d.x = pt.pos.x; d.y = pt.pos.y; d.timer = pt.timer
            }
        }

        grenadeCount = 0
        if (engine.input.aiming && grenadeCount < grenades.size) {
            val g = engine.grenadeTarget()
            val d = grenades[grenadeCount++]
            d.x = g.x; d.y = g.y; d.ox = g.originX; d.oy = g.originY
            d.radius = g.radius; d.fuse = g.fuse; d.aiming = true
        }
        for (g in engine.grenades) {
            if (grenadeCount >= grenades.size) break
            val d = grenades[grenadeCount++]
            d.x = g.x; d.y = g.y; d.ox = g.originX; d.oy = g.originY
            d.radius = g.radius; d.fuse = g.fuse; d.aiming = false
        }

        particleCount = 0
        engine.particles.forEachActive { _, pt ->
            if (particleCount < particles.size) {
                val d = particles[particleCount++]
                d.kind = pt.kind; d.x = pt.pos.x; d.y = pt.pos.y
                d.ex = pt.endX; d.ey = pt.endY; d.color = pt.color
                d.lifeRatio = (pt.life / pt.maxLife).coerceIn(0f, 1f)
                d.size = pt.size; d.endSize = pt.endSize; d.angle = pt.angle
            }
        }

        stainCount = 0
        if (blood) {
            for (t in engine.aftermath.stains) {
                val age = time - t.start
                if (age in 0f..25f && stainCount < stains.size) {
                    val d = stains[stainCount++]
                    d.x = t.pos.x; d.y = t.pos.y; d.angle = t.angle; d.age = age; d.size = t.size
                }
            }
        }

        fallenCount = 0
        val maxFallenAge = if (quality == 0) 3.0f else 5.0f
        for (t in engine.aftermath.fallen) {
            val age = time - t.start
            if (age in 0f..maxFallenAge && fallenCount < fallen.size) {
                val d = fallen[fallenCount++]
                d.x = t.pos.x; d.y = t.pos.y; d.angle = t.angle; d.age = age; d.size = t.size; d.row = t.row
            }
        }

        casingCount = 0
        if (quality >= 2) {
            for (t in engine.aftermath.casings) {
                val age = time - t.start
                if (age in 0f..4f && casingCount < casings.size) {
                    val d = casings[casingCount++]
                    d.x = t.pos.x; d.y = t.pos.y; d.angle = t.angle; d.age = age
                }
            }
        }
    }
}
