package com.vectorfall.game.entities

import com.vectorfall.game.math.Vec2

enum class EnemyType(
    val displayName: String,
    val baseHp: Float,
    val baseSpeed: Float,
    val radius: Float,
    val scoreValue: Int,
    val cost: Int
) {
    CHASER("Perseguidor", 32f, 235f, 19f, 100, 1),
    WANDERER("Errante", 40f, 195f, 22f, 120, 1),
    SPLITTER("Divisor", 54f, 175f, 25f, 180, 2),
    CHARGER("Cargador", 58f, 180f, 22f, 210, 2),
    ORBITER("Orbitador", 78f, 205f, 25f, 260, 3),
    BOMBER("Minero", 68f, 145f, 24f, 240, 3),
    MINI_CHASER("Fragmento", 18f, 305f, 13f, 60, 0),
    BOSS("ARCONTE VECTORIAL", 1450f, 130f, 64f, 2500, 0)
}

/**
 * Pooled enemy entity supporting all 6 arcade archetypes, split fragments, and Bosses.
 */
class Enemy {
    var type: EnemyType = EnemyType.CHASER
    val pos = Vec2()
    val vel = Vec2()
    var angle: Float = 0f
    var radius: Float = 20f
    var hp: Float = 30f
    var maxHp: Float = 30f
    var speed: Float = 200f
    var scoreValue: Int = 100

    // State timers & AI fields
    var age: Float = 0f
    var hitFlash: Float = 0f
    var aiTimer: Float = 0f
    var aiPhase: Int = 0
    var targetAngle: Float = 0f
    var shieldAngle: Float = 0f
    var orbitDir: Float = 1f
    var isCharging: Boolean = false
    var isTelegraphing: Boolean = false

    fun init(type: EnemyType, x: Float, y: Float, hpScale: Float, speedScale: Float) {
        this.type = type
        pos.set(x, y)
        vel.set(0f, 0f)
        angle = 0f
        radius = type.radius
        maxHp = type.baseHp * hpScale
        hp = maxHp
        speed = type.baseSpeed * speedScale
        scoreValue = type.scoreValue
        age = 0f
        hitFlash = 0f
        aiTimer = 0.8f
        aiPhase = 0
        targetAngle = 0f
        shieldAngle = 0f
        orbitDir = if ((x.toInt() + y.toInt()) % 2 == 0) 1f else -1f
        isCharging = false
        isTelegraphing = false
    }
}

class SpawnPortal {
    val pos = Vec2()
    var enemyType: EnemyType = EnemyType.CHASER
    var timer: Float = 0f
    var duration: Float = 0.75f
    var hpScale: Float = 1f
    var speedScale: Float = 1f
}
