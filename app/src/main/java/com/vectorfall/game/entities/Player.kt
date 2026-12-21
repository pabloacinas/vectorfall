package com.vectorfall.game.entities

import com.vectorfall.game.engine.GameConfig
import com.vectorfall.game.math.Vec2
import com.vectorfall.game.waves.Cooldown
import com.vectorfall.game.weapons.PerkType
import com.vectorfall.game.weapons.WeaponId
import com.vectorfall.game.weapons.WeaponSlot

class Player {
    val pos = Vec2(GameConfig.ARENA_WIDTH * 0.5f, GameConfig.ARENA_HEIGHT * 0.5f)
    val vel = Vec2()
    val dashDir = Vec2(1f, 0f)

    // Ring buffer for crisp neon motion trail (zero allocation)
    val trailX = FloatArray(14)
    val trailY = FloatArray(14)
    var trailHead: Int = 0
    var trailCount: Int = 0

    var aimAngle: Float = 0f
    var moveAngle: Float = 0f
    var radius: Float = GameConfig.PLAYER_RADIUS

    // Survival & resources
    var lives: Int = GameConfig.PLAYER_BASE_LIVES
    var maxLives: Int = 5
    var shield: Int = GameConfig.PLAYER_BASE_SHIELD
    var maxShield: Int = GameConfig.PLAYER_BASE_SHIELD
    var shieldRegenTimer: Float = 0f
    var bombs: Int = GameConfig.PLAYER_BASE_BOMBS
    var maxBombs: Int = 5

    // Zombies Economy, Weapons & Perks
    var essence: Int = GameConfig.PLAYER_START_ESSENCE
    val weapons = arrayOf(WeaponSlot(WeaponId.PULSE_PISTOL), WeaponSlot(WeaponId.PULSE_PISTOL))
    var activeWeaponIndex: Int = 0
    var hasSecondaryWeapon: Boolean = false
    val perks = BooleanArray(PerkType.entries.size)

    val activeWeapon: WeaponSlot
        get() = weapons[activeWeaponIndex]

    // Combat & movement modifiers (accumulated from roguelite upgrades)
    var moveSpeed: Float = GameConfig.PLAYER_BASE_SPEED
    var fireInterval: Float = GameConfig.PLAYER_BASE_FIRE_INTERVAL
    var bulletDamage: Float = GameConfig.PLAYER_BASE_DAMAGE
    var extraProjectiles: Int = 0
    var pierceCount: Int = 0
    var ricochetCount: Int = 0
    var bombRadiusScale: Float = 1f
    var magnetRadius: Float = GameConfig.PLAYER_BASE_MAGNET
    var dashShockwaveLevel: Int = 0

    // Cooldowns & timers
    val dashCooldown = Cooldown(GameConfig.PLAYER_DASH_COOLDOWN)
    val fireCooldown = Cooldown(GameConfig.PLAYER_BASE_FIRE_INTERVAL)
    var dashActiveTimer: Float = 0f
    var invulnTimer: Float = 0f
    var hurtFlash: Float = 0f
    var muzzleFlashTimer: Float = 0f

    // Temporary power-up timers
    var rapidFireTimer: Float = 0f
    var tripleShotTimer: Float = 0f
    var overdriveTimer: Float = 0f
    var instaKillTimer: Float = 0f
    var doublePointsTimer: Float = 0f

    val isDashing: Boolean
        get() = dashActiveTimer > 0f

    val isInvulnerable: Boolean
        get() = invulnTimer > 0f || isDashing

    fun reset(spawnX: Float = GameConfig.ARENA_WIDTH * 0.5f, spawnY: Float = GameConfig.ARENA_HEIGHT * 0.5f) {
        pos.set(spawnX, spawnY)
        vel.set(0f, 0f)
        dashDir.set(1f, 0f)
        aimAngle = 0f
        moveAngle = 0f
        trailHead = 0
        trailCount = 0

        lives = GameConfig.PLAYER_BASE_LIVES
        maxLives = 5
        maxShield = GameConfig.PLAYER_BASE_SHIELD
        shield = maxShield
        shieldRegenTimer = 0f
        bombs = GameConfig.PLAYER_BASE_BOMBS
        maxBombs = 5

        essence = GameConfig.PLAYER_START_ESSENCE
        weapons[0].set(WeaponId.PULSE_PISTOL, false)
        weapons[1].set(WeaponId.PULSE_PISTOL, false)
        activeWeaponIndex = 0
        hasSecondaryWeapon = false
        perks.fill(false)

        moveSpeed = GameConfig.PLAYER_BASE_SPEED
        fireInterval = GameConfig.PLAYER_BASE_FIRE_INTERVAL
        bulletDamage = GameConfig.PLAYER_BASE_DAMAGE
        extraProjectiles = 0
        pierceCount = 0
        ricochetCount = 0
        bombRadiusScale = 1f
        magnetRadius = GameConfig.PLAYER_BASE_MAGNET
        dashShockwaveLevel = 0

        dashCooldown.duration = GameConfig.PLAYER_DASH_COOLDOWN
        dashCooldown.reset()
        fireCooldown.duration = GameConfig.PLAYER_BASE_FIRE_INTERVAL
        fireCooldown.reset()
        dashActiveTimer = 0f
        invulnTimer = 1.1f
        hurtFlash = 0f
        muzzleFlashTimer = 0f

        rapidFireTimer = 0f
        tripleShotTimer = 0f
        overdriveTimer = 0f
        instaKillTimer = 0f
        doublePointsTimer = 0f
    }

    fun recordTrail() {
        trailX[trailHead] = pos.x
        trailY[trailHead] = pos.y
        trailHead = (trailHead + 1) % trailX.size
        if (trailCount < trailX.size) trailCount++
    }

    fun equipWeapon(newId: WeaponId, packAPunched: Boolean = false) {
        // If already owning this weapon in either slot, switch to it (and upgrade if PaP)
        if (weapons[0].id == newId) {
            activeWeaponIndex = 0
            if (packAPunched) weapons[0].packAPunched = true
            return
        }
        if (hasSecondaryWeapon && weapons[1].id == newId) {
            activeWeaponIndex = 1
            if (packAPunched) weapons[1].packAPunched = true
            return
        }
        if (!hasSecondaryWeapon) {
            weapons[1].set(newId, packAPunched)
            hasSecondaryWeapon = true
            activeWeaponIndex = 1
        } else {
            weapons[activeWeaponIndex].set(newId, packAPunched)
        }
    }

    fun swapWeapon(): Boolean {
        if (!hasSecondaryWeapon) return false
        activeWeaponIndex = 1 - activeWeaponIndex
        return true
    }

    fun hasPerk(perk: PerkType): Boolean = perks[perk.ordinal]

    fun grantPerk(perk: PerkType): Boolean {
        if (perks[perk.ordinal]) return false
        perks[perk.ordinal] = true
        when (perk) {
            PerkType.JUGGER_CORE -> {
                maxLives = (maxLives + 2).coerceAtMost(8)
                lives = maxLives
                maxShield = (maxShield + 1).coerceAtMost(6)
                shield = maxShield
            }
            PerkType.SPEED_FLUX -> {
                dashCooldown.duration = (dashCooldown.duration * 0.78f).coerceAtLeast(0.55f)
            }
            PerkType.DOUBLE_PULSE -> {
                // Handled dynamically in effectiveDamage() and effectiveProjectileCount()
            }
            PerkType.STAMIN_DRIVE -> {
                moveSpeed *= 1.22f
            }
        }
        return true
    }

    fun perkCount(): Int {
        var c = 0
        for (p in perks) if (p) c++
        return c
    }

    fun effectiveFireInterval(): Float {
        val weaponScale = activeWeapon.id.baseFireInterval / GameConfig.PLAYER_BASE_FIRE_INTERVAL
        var interval = fireInterval * weaponScale
        if (activeWeapon.packAPunched) interval *= 0.80f
        if (hasPerk(PerkType.SPEED_FLUX)) interval *= 0.72f
        if (rapidFireTimer > 0f) interval *= 0.62f
        if (overdriveTimer > 0f) interval *= 0.72f
        return interval.coerceAtLeast(0.038f)
    }

    fun effectiveProjectileCount(): Int {
        var count = activeWeapon.id.basePellets + extraProjectiles
        if (activeWeapon.packAPunched && activeWeapon.id.basePellets == 1 && activeWeapon.id.explosionRadius <= 0f) {
            count += 1
        } else if (activeWeapon.packAPunched && activeWeapon.id.basePellets > 1) {
            count += 2
        }
        if (hasPerk(PerkType.DOUBLE_PULSE)) count += 1
        if (tripleShotTimer > 0f) count += 2
        return count.coerceAtMost(9)
    }

    fun effectiveDamage(): Float {
        val upgradeMult = bulletDamage / GameConfig.PLAYER_BASE_DAMAGE
        var dmg = activeWeapon.id.baseDamage * upgradeMult
        if (activeWeapon.packAPunched) dmg *= 1.85f
        if (hasPerk(PerkType.DOUBLE_PULSE)) dmg *= 1.35f
        if (overdriveTimer > 0f) dmg *= 1.45f
        return dmg
    }

    fun effectivePierce(): Int {
        var p = activeWeapon.id.basePierce + pierceCount
        if (activeWeapon.packAPunched) p += 1
        return p
    }

    fun effectiveChainTargets(): Int {
        val base = activeWeapon.id.chainTargets
        if (base <= 0) return 0
        return if (activeWeapon.packAPunched) base + 3 else base
    }

    fun effectiveExplosionRadius(): Float {
        val base = activeWeapon.id.explosionRadius
        if (base <= 0f) return 0f
        return if (activeWeapon.packAPunched) base * 1.35f else base
    }
}
