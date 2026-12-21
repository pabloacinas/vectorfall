package com.vectorfall.game.entities

import com.vectorfall.game.math.Vec2

class Projectile {
    private val hits = IntArray(12)
    private var count = 0
    var incendiary = false
    var shotgun = false
    var dangerous = false
    var distance = 0f

    fun register(serial: Int): Boolean {
        for (i in 0 until count) if (hits[i] == serial) return false
        if (count == hits.size) return false
        hits[count++] = serial
        return true
    }

    val pos = Vec2()
    val prevPos = Vec2()
    val vel = Vec2()
    var radius: Float = 6f
    var damage: Float = 18f
    var life: Float = 1.5f
    var pierceLeft: Int = 0
    var ricochetLeft: Int = 0
    var explosionRadius: Float = 0f
    var chainTargets: Int = 0
    var isWonder: Boolean = false
    var isPackAPunched: Boolean = false
    var color: Int = 0xFFE7E2D3.toInt()
    var isEnemy: Boolean = false

    fun init(
        x: Float, y: Float,
        vx: Float, vy: Float,
        radius: Float, damage: Float, life: Float,
        color: Int, isEnemy: Boolean,
        pierce: Int = 0, ricochet: Int = 0,
        explosionRadius: Float = 0f,
        chainTargets: Int = 0,
        isWonder: Boolean = false,
        isPackAPunched: Boolean = false
    ) {
        count = 0
        distance = 0f
        incendiary = false
        shotgun = false
        dangerous = false
        pos.set(x, y)
        prevPos.set(x, y)
        vel.set(vx, vy)
        this.radius = radius
        this.damage = damage
        this.life = life
        this.color = color
        this.isEnemy = isEnemy
        this.pierceLeft = pierce
        this.ricochetLeft = ricochet
        this.explosionRadius = explosionRadius
        this.chainTargets = chainTargets
        this.isWonder = isWonder
        this.isPackAPunched = isPackAPunched
    }
}
