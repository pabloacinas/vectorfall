package com.vectorfall.game.lab

import com.vectorfall.game.math.Collisions
import com.vectorfall.game.math.Vec2
import kotlin.math.*

internal const val TILT_SIN = .7547096f // 49 degrees
internal const val TILT_COS = .656059f
private const val RADIUS = .34f

internal class Prop(row: List<String>) {
    val model = row[0]
    val x = row[1].toFloat()
    val z = row[2].toFloat()
    val yaw = row[3].toFloat()
    val width = row[4].toFloat()
    val depth = row[5].toFloat()
    val left = x - width / 2
    val top = z - depth / 2
}

internal class Actor(private val x: Float, private val z: Float, private val health: Int) {
    val pos = Vec2(x, z)
    var hp = health
    var yaw = 90f
    var flash = 0f
    var attack = 0f
    var walking = false

    fun reset() {
        pos.set(x, z)
        hp = health
        yaw = if (z > 0) 90f else -90f
        flash = 0f
        attack = 0f
        walking = false
    }

    fun tick(dt: Float) {
        flash = max(0f, flash - dt)
        attack = max(0f, attack - dt)
    }
}

// Plane coordinates use Vec2.y for world Z. Only the GL thread advances simulation.
internal class LabWorld(lines: List<String>) {
    val props = lines.filter { it.isNotBlank() && !it.startsWith("#") }
        .map { Prop(it.split(" ")) }.toTypedArray()
    val hero = Actor(0f, 2.1f, 100)
    val enemies = arrayOf(Actor(-6f,-2.5f,3), Actor(0f,-3.6f,3), Actor(6f,-2.5f,3))
    val move = Vec2()
    val aim = Vec2()
    val rayStart = Vec2()
    val rayEnd = Vec2()
    var time = 0f
    var kills = 0
    val over get() = hero.hp == 0 || kills == enemies.size

    fun reset() {
        hero.reset()
        for (e in enemies) e.reset()
        kills = 0
        time = 0f
        move.set(0f,0f)
        aim.set(0f,0f)
    }

    private fun clear(a: Vec2, b: Vec2, pad: Float): Boolean {
        for (p in props) {
            if (Collisions.segmentIntersectsRectAxis(a.x,a.y,b.x,b.y,p.left,p.top,p.width,p.depth,pad) != 0)
                return false
        }
        return true
    }

    // Static visibility graph. Precompute all corner-to-corner distances once.
    private val corners = buildList<Vec2> {
        for (p in props) for (i in 0..3) {
            val x = p.x + (p.width/2 + .41f) * (if (i < 2) 1 else -1)
            val z = p.z + (p.depth/2 + .41f) * (if (i%2 == 0) 1 else -1)
            val v = Vec2(x,z)
            if (abs(x) <= 7.4f && abs(z) <= 4.2f && clear(v,v,.32f)) add(v)
        }
    }.toTypedArray()
    private val distances = Array(corners.size) { i ->
        FloatArray(corners.size) { j ->
            if (clear(corners[i],corners[j],.32f)) corners[i].dist(corners[j]) else Float.POSITIVE_INFINITY
        }
    }
    private val toPlayer = FloatArray(corners.size)

    init {
        for (k in corners.indices) for (i in corners.indices) for (j in corners.indices)
            distances[i][j] = min(distances[i][j], distances[i][k] + distances[k][j])
        reset()
    }

    private fun route(from: Vec2): Vec2 {
        if (clear(from,hero.pos,.31f)) return hero.pos
        var best = Float.POSITIVE_INFINITY
        var next = hero.pos
        for (i in corners.indices) {
            val d = from.dist(corners[i])
            if (d < .04f || !clear(from,corners[i],.31f)) continue
            for (j in corners.indices) {
                val total = d + distances[i][j] + toPlayer[j]
                if (total < best) {
                    best = total
                    next = corners[i]
                }
            }
        }
        return next
    }

    private fun shift(pos: Vec2, dx: Float, dz: Float) {
        pos.add(dx,dz)
        for (p in props) Collisions.resolveCircleRect(pos,RADIUS,p.left,p.top,p.width,p.depth)
        pos.x = pos.x.coerceIn(-7.4f,7.4f)
        pos.y = pos.y.coerceIn(-4.2f,4.2f)
    }

    private fun fire(dx: Float, dz: Float) {
        hero.attack = .21f
        rayStart.set(hero.pos)
        var length = 20f
        var victim: Actor? = null
        for (e in enemies) {
            if (e.hp <= 0) continue
            val x = e.pos.x - rayStart.x
            val z = e.pos.y - rayStart.y
            val along = x*dx + z*dz
            if (along > 0 && along < length && abs(x*dz - z*dx) < .44f) {
                victim = e
                length = along
            }
        }
        rayEnd.set(rayStart).add(dx*length,dz*length)
        // Clip the tracer against the same cover that stops damage.
        if (!clear(rayStart,rayEnd,0f) || abs(rayEnd.x)>8 || abs(rayEnd.y)>5) {
            var low = 0f
            repeat(10) {
                val mid = (low + length)/2
                rayEnd.set(rayStart).add(dx*mid,dz*mid)
                if (abs(rayEnd.x)<=8 && abs(rayEnd.y)<=5 && clear(rayStart,rayEnd,0f)) low = mid
                else length = mid
            }
        } else if (victim != null) {
            victim.flash = .1f
            if (--victim.hp == 0) kills++
        }
    }

    fun step(dt: Float) {
        if (over) return
        time += dt
        hero.tick(dt)
        hero.walking = move.lenSq() > .001f
        if (hero.walking) {
            val speed = dt * 4f * min(1f,move.len()) / hypot(move.x,move.y/TILT_SIN)
            shift(hero.pos,move.x*speed,move.y/TILT_SIN*speed)
            hero.yaw = -atan2(move.y/TILT_SIN,move.x)*57.29578f
        }
        if (aim.lenSq() > .02f) {
            val a = atan2(aim.y/TILT_SIN,aim.x)
            hero.yaw = -a*57.29578f
            if (hero.attack <= 0f) fire(cos(a),sin(a))
        }
        for (i in corners.indices) {
            toPlayer[i] = if (clear(corners[i],hero.pos,.31f)) corners[i].dist(hero.pos) else Float.POSITIVE_INFINITY
        }
        for (e in enemies) {
            if (e.hp == 0) continue
            e.tick(dt)
            e.walking = e.pos.dist(hero.pos) > 1f || !clear(e.pos,hero.pos,0f)
            val target = if (e.walking) route(e.pos) else hero.pos
            val a = atan2(target.y-e.pos.y,target.x-e.pos.x)
            e.yaw = -a*57.29578f
            if (e.walking) {
                shift(e.pos,cos(a)*dt*1.35f,sin(a)*dt*1.35f)
            } else if (e.attack <= 0f) {
                e.attack = .62f
                hero.flash = .16f
                hero.hp = max(0,hero.hp-10)
            }
            for (other in enemies) {
                if (other === e || other.hp == 0) continue
                val d = e.pos.dist(other.pos)
                if (d < .72f) {
                    val push = (.72f-d)*.5f/max(.001f,d)
                    shift(e.pos,(e.pos.x-other.pos.x)*push,(e.pos.y-other.pos.y)*push)
                }
            }
            val gap = e.pos.dist(hero.pos)
            if (gap < .68f) shift(hero.pos, -cos(a)*(.68f-gap), -sin(a)*(.68f-gap))
        }
    }
}
