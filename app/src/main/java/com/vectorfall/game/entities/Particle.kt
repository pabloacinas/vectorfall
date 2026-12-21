package com.vectorfall.game.entities

import com.vectorfall.game.math.Vec2

enum class ParticleKind {
    SPARK,
    RING,
    SHARD,
    GHOST,
    LIGHTNING
}

class Particle {
    val pos = Vec2()
    val vel = Vec2()
    var endX: Float = 0f
    var endY: Float = 0f
    var kind: ParticleKind = ParticleKind.SPARK
    var color: Int = 0xFFFFFFFF.toInt()
    var life: Float = 0.4f
    var maxLife: Float = 0.4f
    var size: Float = 4f
    var endSize: Float = 1f
    var angle: Float = 0f
    var spin: Float = 0f
    var drag: Float = 0.94f

    fun initSpark(x: Float, y: Float, vx: Float, vy: Float, color: Int, life: Float, size: Float) {
        pos.set(x, y)
        vel.set(vx, vy)
        kind = ParticleKind.SPARK
        this.color = color
        this.life = life
        this.maxLife = life
        this.size = size
        this.endSize = 1f
        this.drag = 0.93f
    }

    fun initRing(x: Float, y: Float, color: Int, life: Float, startRadius: Float, endRadius: Float) {
        pos.set(x, y)
        vel.set(0f, 0f)
        kind = ParticleKind.RING
        this.color = color
        this.life = life
        this.maxLife = life
        this.size = startRadius
        this.endSize = endRadius
        this.drag = 1f
    }

    fun initShard(x: Float, y: Float, vx: Float, vy: Float, color: Int, life: Float, size: Float, spin: Float) {
        pos.set(x, y)
        vel.set(vx, vy)
        kind = ParticleKind.SHARD
        this.color = color
        this.life = life
        this.maxLife = life
        this.size = size
        this.endSize = size * 0.4f
        this.angle = 0f
        this.spin = spin
        this.drag = 0.95f
    }

    fun initGhost(x: Float, y: Float, angle: Float, color: Int, life: Float, size: Float) {
        pos.set(x, y)
        vel.set(0f, 0f)
        kind = ParticleKind.GHOST
        this.color = color
        this.life = life
        this.maxLife = life
        this.size = size
        this.endSize = size
        this.angle = angle
        this.drag = 1f
    }

    fun initLightning(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, life: Float = 0.24f, width: Float = 4.5f) {
        pos.set(x1, y1)
        vel.set(0f, 0f)
        endX = x2
        endY = y2
        kind = ParticleKind.LIGHTNING
        this.color = color
        this.life = life
        this.maxLife = life
        this.size = width
        this.endSize = 1f
        this.drag = 1f
    }
}

class FloatingText {
    val pos = Vec2()
    var text: String = ""
    var color: Int = 0xFFFFFFFF.toInt()
    var life: Float = 0.8f
    var maxLife: Float = 0.8f
    var scale: Float = 1f

    fun init(x: Float, y: Float, text: String, color: Int, life: Float = 0.85f, scale: Float = 1f) {
        pos.set(x, y)
        this.text = text
        this.color = color
        this.life = life
        this.maxLife = life
        this.scale = scale
    }
}
