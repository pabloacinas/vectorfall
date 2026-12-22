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
    CHASER("Infectado", 41f, 235f, 19f, 100, 1),
    WANDERER("Contaminado", 42f, 195f, 22f, 120, 1),
    SPLITTER("Incubador", 56f, 175f, 25f, 180, 2),
    CHARGER("Sabueso infectado", 58f, 190f, 22f, 210, 2),
    ORBITER("Antidisturbios", 80f, 205f, 25f, 260, 3),
    BOMBER("Demolicionista", 70f, 150f, 24f, 240, 3),
    MINI_CHASER("Parásito", 18f, 305f, 13f, 60, 0),
    BOSS("EL VERDUGO", 1550f, 135f, 62f, 2500, 0),
    BRUTE("Coloso", 260f, 125f, 34f, 450, 5),
    PHANTOM("Acechador", 66f, 245f, 20f, 300, 4)
}

/**
 * Pooled enemy entity supporting all arcade/Zombies archetypes, split fragments,
 * armored Brutes, teleporting Phantoms, and multi-variant Bosses.
 */
class Enemy {
    companion object { private var sequence = 0 }
    var serial = 0
    var paid = 0
    var stun = 0f
    var burn = 0f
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
    var recovery = 0f
    var facing = 0f
    var age: Float = 0f
    var hitFlash: Float = 0f
    var aiTimer: Float = 0f
    var aiPhase: Int = 0
    var targetAngle: Float = 0f
    var shieldAngle: Float = 0f
    var orbitDir: Float = 1f
    var isCharging: Boolean = false
    var isTelegraphing: Boolean = false
    var bossVariant: Int = 0
    var steerSign: Float = 1f
    var wallStuckTimer: Float = 0f
    var phaseBlinkAlpha: Float = 1f
    var elite = false
    var flank = 0f
    var isHellhound: Boolean = false

    fun init(
        type: EnemyType,
        x: Float,
        y: Float,
        hpScale: Float,
        speedScale: Float,
        bossVariant: Int = 0,
        hellhound: Boolean = false
    ) {
        this.type = type
        elite = false
        flank = 0f
        recovery = 0f
        facing = 0f
        pos.set(x, y)
        vel.set(0f, 0f)
        angle = 0f
        radius = type.radius
        serial = ++sequence
        paid = 0
        stun = 0f
        burn = 0f
        maxHp = type.baseHp * hpScale
        hp = maxHp
        speed = type.baseSpeed * speedScale
        scoreValue = type.scoreValue
        age = 0f
        hitFlash = 0f
        aiTimer = if (type == EnemyType.PHANTOM) 2.2f else 0.8f
        aiPhase = 0
        targetAngle = 0f
        shieldAngle = 0f
        orbitDir = if ((x.toInt() + y.toInt()) % 2 == 0) 1f else -1f
        steerSign = orbitDir
        isCharging = false
        isTelegraphing = false
        this.bossVariant = bossVariant
        wallStuckTimer = 0f
        phaseBlinkAlpha = 1f
        isHellhound = hellhound
    }

    val spriteRow: Int get() = when (type) {
            EnemyType.CHASER -> if (isHellhound) 5 else 2
            EnemyType.WANDERER -> 3
            EnemyType.SPLITTER -> 4
            EnemyType.CHARGER -> 5
            EnemyType.ORBITER -> 6
            EnemyType.BOMBER -> 7
            EnemyType.BRUTE -> 8
            EnemyType.PHANTOM -> 9
            EnemyType.BOSS -> 10 + bossVariant
            EnemyType.MINI_CHASER -> 13
        }

    fun bossTitle(): String = when (bossVariant % 3) {
        0 -> "EL VERDUGO"
        1 -> "EL PORTADOR"
        else -> "EL CORONEL"
    }
}

class SpawnPortal {
    val pos = Vec2()
    var enemyType: EnemyType = EnemyType.CHASER
    var timer: Float = 0f
    var duration: Float = 0.75f
    var hpScale: Float = 1f
    var speedScale: Float = 1f
    var bossVariant: Int = 0
    var elite = false
    var flank = 0f
    var isHellhound: Boolean = false
}
