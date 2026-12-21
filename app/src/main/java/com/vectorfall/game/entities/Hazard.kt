package com.vectorfall.game.entities

import com.vectorfall.game.math.Vec2

/** World-space attack warning. A slam expires on impact, a spill persists for four seconds. */
class Hazard {
    val pos = Vec2()
    var warning = 0f
    var remaining = 0f
    var radius = 0f
    var toxic = false

    fun init(x: Float, y: Float, spill: Boolean) {
        pos.set(x, y)
        toxic = spill
        radius = if (spill) 104f else 185f
        warning = if (spill) 1f else 0.75f
        remaining = if (spill) 4f else 0f
    }
}
