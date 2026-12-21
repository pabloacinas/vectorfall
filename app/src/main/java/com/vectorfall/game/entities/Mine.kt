package com.vectorfall.game.entities

import com.vectorfall.game.math.Vec2

class Mine {
    val pos = Vec2()
    var radius: Float = 14f
    var blastRadius: Float = 115f
    var armTimer: Float = 0.65f
    var fuseTimer: Float = 6.5f
    var triggered: Boolean = false

    fun init(x: Float, y: Float) {
        pos.set(x, y)
        armTimer = 0.65f
        fuseTimer = 6.5f
        triggered = false
    }
}
