package com.vectorfall.game.entities

import com.vectorfall.game.engine.GameConfig
import com.vectorfall.game.math.Vec2
import com.vectorfall.game.waves.Cooldown
import com.vectorfall.game.weapons.PerkType
import com.vectorfall.game.weapons.Mod
import com.vectorfall.game.weapons.WeaponId
import com.vectorfall.game.weapons.WeaponSlot

enum class DamageSource(val base: Int) {
    PARASITE(10), BITE(34), BULLET(15), CHARGE(45), MINE(35), BLAST(35), BRUTE(60), BOSS(45)
}

class Player {
    var hitFrom = 0f

    fun applyDamage(amount: Int, source: DamageSource): Boolean {
        if (isInvulnerable || health <= 0 || amount <= 0) return false
        lastDamage = source
        val absorbed = minOf(armor, amount)
        armor -= absorbed
        health = (health - (amount - absorbed)).coerceAtLeast(0)
        invulnTimer = GameConfig.PLAYER_HURT_INVULN
        sinceHit = 0f
        recovery = 0f
        if (health == 0 && hasPerk(PerkType.REVIVE) && !revived) {
            revived = true
            health = maxHealth
            invulnTimer = 3f
        }
        hurtFlash = 1f
        return true
    }

    var lastDamage: DamageSource? = null
        private set

    fun heal(amount: Int) {
        if (health > 0) health = (health + amount.coerceAtLeast(0)).coerceAtMost(maxHealth)
    }

    fun restorePlate() {
        armor = (armor + 25).coerceAtMost(maxArmor)
    }

    var revived = false
    private var recovery = 0f
    fun recover(dt: Float) {
        val medic = hasPerk(PerkType.MEDIC)
        sinceHit += dt
        val eligible = (sinceHit - if (medic) 4f else 6f).coerceIn(0f, dt)
        recovery += eligible * if (medic) 25 else 15
        heal(recovery.toInt())
        recovery -= recovery.toInt()
    }

    val pos = Vec2(GameConfig.ARENA_WIDTH * 0.5f, GameConfig.ARENA_HEIGHT * 0.5f)
    val vel = Vec2()
    val dashDir = Vec2(1f, 0f)

    var aimAngle: Float = 0f
    var moveAngle: Float = 0f
    var radius: Float = GameConfig.PLAYER_RADIUS

    // Survival & resources
    var health: Int = GameConfig.PLAYER_BASE_HEALTH
    var maxHealth: Int = GameConfig.PLAYER_BASE_HEALTH
    var armor = 0
    var maxArmor: Int = GameConfig.PLAYER_BASE_ARMOR
    var sinceHit: Float = 0f
    var bombs: Int = GameConfig.PLAYER_BASE_BOMBS
    var maxBombs = 4

    // Zombies Economy, Weapons & Perks
    var essence: Int = GameConfig.PLAYER_START_ESSENCE
    val weapons = arrayOf(WeaponSlot(WeaponId.PULSE_PISTOL), WeaponSlot(WeaponId.PULSE_PISTOL))
    var activeWeaponIndex: Int = 0
    var hasSecondaryWeapon: Boolean = false
    val perks = BooleanArray(PerkType.entries.size)

    val activeWeapon: WeaponSlot
        get() = weapons[activeWeaponIndex]

    // Combat & movement modifiers
    var moveSpeed: Float = GameConfig.PLAYER_BASE_SPEED
    var bombRadiusScale: Float = 1f
    var magnetRadius: Float = GameConfig.PLAYER_BASE_MAGNET

    // Cooldowns & timers
    val dashCooldown = Cooldown(GameConfig.PLAYER_DASH_COOLDOWN)
    val fireCooldown = Cooldown(GameConfig.PLAYER_BASE_FIRE_INTERVAL)
    var dashActiveTimer: Float = 0f
    var invulnTimer: Float = 0f
    var hurtFlash: Float = 0f
    var muzzleFlashTimer: Float = 0f

    // Temporary power-up timers
    var rapidFireTimer: Float = 0f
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

        health = GameConfig.PLAYER_BASE_HEALTH
        maxHealth = GameConfig.PLAYER_BASE_HEALTH
        maxArmor = GameConfig.PLAYER_BASE_ARMOR
        armor = 0
        revived = false
        sinceHit = 0f
        recovery = 0f
        bombs = GameConfig.PLAYER_BASE_BOMBS
        maxBombs = 4

        essence = GameConfig.PLAYER_START_ESSENCE
        weapons[0].set(WeaponId.PULSE_PISTOL, false)
        weapons[1].set(WeaponId.PULSE_PISTOL, false)
        activeWeaponIndex = 0
        hasSecondaryWeapon = false
        perks.fill(false)

        moveSpeed = GameConfig.PLAYER_BASE_SPEED
        bombRadiusScale = 1f
        magnetRadius = GameConfig.PLAYER_BASE_MAGNET

        dashCooldown.duration = GameConfig.PLAYER_DASH_COOLDOWN
        dashCooldown.reset()
        fireCooldown.duration = GameConfig.PLAYER_BASE_FIRE_INTERVAL
        fireCooldown.reset()
        dashActiveTimer = 0f
        invulnTimer = 1.1f
        lastDamage = null
        hitFrom = 0f
        hurtFlash = 0f
        muzzleFlashTimer = 0f

        rapidFireTimer = 0f
        overdriveTimer = 0f
        instaKillTimer = 0f
        doublePointsTimer = 0f
    }

    fun equipWeapon(newId: WeaponId, packAPunched: Boolean = false) {
        activeWeapon.reload = 0f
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
        activeWeapon.reload = 0f
        activeWeaponIndex = 1 - activeWeaponIndex
        return true
    }

    fun hasPerk(perk: PerkType): Boolean = perks[perk.ordinal]

    fun grantPerk(perk: PerkType): Boolean {
        if (perkCount() >= 4 || perks[perk.ordinal]) return false
        perks[perk.ordinal] = true
        when (perk) {
            PerkType.JUGGER_CORE -> {
                maxHealth = 150
                heal(50)
            }
            PerkType.STAMIN_DRIVE -> moveSpeed *= 1.15f
            PerkType.ARTIFICER -> bombRadiusScale = 1.3f
            else -> Unit
        }
        return true
    }

    fun perkCount(): Int {
        var c = 0
        for (p in perks) if (p) c++
        return c
    }

    fun effectiveFireInterval(): Float {
        var interval = activeWeapon.id.baseFireInterval
        if (Mod.FAST in activeWeapon.mods) interval /= 1.12f
        if (rapidFireTimer > 0f) interval *= 0.62f
        if (overdriveTimer > 0f) interval *= 0.72f
        return interval.coerceAtLeast(0.038f)
    }

    fun effectiveProjectileCount() = activeWeapon.id.basePellets +
        (if (Mod.DOUBLE in activeWeapon.mods) 1 else 0)

    fun effectiveDamage() = activeWeapon.id.baseDamage * WeaponSlot.power[activeWeapon.level] *
        (if (hasPerk(PerkType.DOUBLE_PULSE)) 1.2f else 1f) * (if (overdriveTimer > 0f) 1.45f else 1f)

    fun effectivePierce() = activeWeapon.id.basePierce + if (Mod.PIERCE in activeWeapon.mods) 1 else 0
    fun effectiveChainTargets() = activeWeapon.id.chainTargets
    fun effectiveExplosionRadius() = if (Mod.BLAST in activeWeapon.mods) 85f else activeWeapon.id.explosionRadius
    val needsKnife get() = weapons[0].magazine + weapons[0].reserve == 0 &&
        (!hasSecondaryWeapon || weapons[1].magazine + weapons[1].reserve == 0)
}
