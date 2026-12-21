package com.vectorfall.game.entities

import com.vectorfall.game.math.Vec2

enum class PickupType(val label: String, val color: Int, val isZombiesDrop: Boolean = false) {
    SCORE_GEM("+PTS", 0xFF00FFAA.toInt()),
    RAPID_FIRE("CADENCIA+", 0xFFFFD500.toInt()),
    TRIPLE_SHOT("TRIPLE", 0xFF00E5FF.toInt()),
    OVERDRIVE("OVERDRIVE", 0xFFFF3DF0.toInt()),
    SHIELD_ORB("+ESCUDO", 0xFF44AAFF.toInt()),
    BOMB_CHARGE("+BOMBA", 0xFFFF5533.toInt()),
    REPAIR_KIT("+VIDA", 0xFF55FF55.toInt()),
    INSTA_KILL("INSTA-KILL", 0xFF39FF14.toInt(), true),
    DOUBLE_POINTS("PUNTOS x2", 0xFFFFD700.toInt(), true),
    NUKE("KABOOM!", 0xFFFF6622.toInt(), true),
    MAX_CHARGE("CARGA MAX", 0xFF00FFFF.toInt(), true)
}

class Pickup {
    val pos = Vec2()
    val vel = Vec2()
    var type: PickupType = PickupType.SCORE_GEM
    var life: Float = 12f
    var age: Float = 0f
    var value: Int = 50

    fun init(x: Float, y: Float, type: PickupType, value: Int = 50) {
        pos.set(x, y)
        vel.set(0f, 0f)
        this.type = type
        this.life = when {
            type.isZombiesDrop -> 18f
            type == PickupType.SCORE_GEM -> 11f
            else -> 14f
        }
        this.age = 0f
        this.value = value
    }
}
