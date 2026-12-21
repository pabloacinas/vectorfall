package com.vectorfall.game.entities

import com.vectorfall.game.engine.GameConfig
import com.vectorfall.game.math.Vec2
import com.vectorfall.game.waves.Cooldown

class Player {
    val pos = Vec2(GameConfig.ARENA_WIDTH * 0.5f, GameConfig.ARENA_HEIGHT * 0.5f)
    val vel = Vec2()
    val dashDir = Vec2(1f, 0f)

    // Ring buffer for crisp neon motion trail (zero allocation)
    val trailX = FloatArray(12)
    val trailY = FloatArray(12)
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

    // Temporary power-up timers
    var rapidFireTimer: Float = 0f
    var tripleShotTimer: Float = 0f
    var overdriveTimer: Float = 0f

    val isDashing: Boolean
        get() = dashActiveTimer > 0f

    val isInvulnerable: Boolean
        get() = invulnTimer > 0f || isDashing

    fun reset() {
        pos.set(GameConfig.ARENA_WIDTH * 0.5f, GameConfig.ARENA_HEIGHT * 0.5f)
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
        invulnTimer = 1.0f
        hurtFlash = 0f

        rapidFireTimer = 0f
        tripleShotTimer = 0f
        overdriveTimer = 0f
    }

    fun recordTrail() {
        trailX[trailHead] = pos.x
        trailY[trailHead] = pos.y
        trailHead = (trailHead + 1) % trailX.size
        if (trailCount < trailX.size) trailCount++
    }

    fun effectiveFireInterval(): Float {
        var interval = fireInterval
        if (rapidFireTimer > 0f) interval *= 0.62f
        if (overdriveTimer > 0f) interval *= 0.72f
        return interval.coerceAtLeast(0.042f)
    }

    fun effectiveProjectileCount(): Int {
        var count = 1 + extraProjectiles
        if (tripleShotTimer > 0f) count += 2
        return count.coerceAtMost(7)
    }

    fun effectiveDamage(): Float {
        return if (overdriveTimer > 0f) bulletDamage * 1.45f else bulletDamage
    }
}
