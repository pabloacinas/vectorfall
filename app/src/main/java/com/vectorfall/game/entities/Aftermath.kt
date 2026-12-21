package com.vectorfall.game.entities

import com.vectorfall.game.math.Vec2

/** Bounded circular buffers. These cosmetic traces never affect collisions or the combat RNG. */
class Aftermath {
    class Trace {
        val pos = Vec2()
        var angle = 0f
        var start = -100f
        var size = 0f
        var row = 0
        fun set(position: Vec2, rotation: Float, time: Float, scale: Float, sprite: Int) {
            pos.set(position)
            angle = rotation
            start = time
            size = scale
            row = sprite
        }
    }
    val fallen = Array(30) { Trace() }
    val stains = Array(80) { Trace() }
    val casings = Array(48) { Trace() }
    private var kills = 0
    private var shots = 0

    fun clear() {
        for (pool in arrayOf(fallen, stains, casings)) for (t in pool) t.start = -100f
        kills = 0
        shots = 0
    }

    fun down(e: Enemy, time: Float) {
        fallen[kills % fallen.size].set(e.pos, e.facing, time, e.radius, e.spriteRow)
        stains[kills % stains.size].set(e.pos, e.facing, time, e.radius, 0)
        kills++
    }

    fun eject(p: Player, time: Float) {
        casings[shots % casings.size].set(p.pos, p.aimAngle + (shots % 7 - 3) * 0.16f, time, 1f, 0)
        shots++
    }
}
