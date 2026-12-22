package com.vectorfall.game

import com.vectorfall.game.lab.LabWorld
import com.vectorfall.game.lab.TILT_SIN
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class LabWorldTest {
    private val world = LabWorld(File("src/main/assets/models3d/room.txt").readLines())
    private val dt = 1f/60

    @Test fun coverStopsShotsAndWalking() {
        world.hero.pos.set(-3.4f,3.8f)
        val enemy = world.enemies[0]
        enemy.pos.set(-3.4f,0f)
        world.aim.set(0f,-1f)
        world.move.set(0f,-1f)
        repeat(30) { world.step(dt) }
        assertEquals(3,enemy.hp)
        assertTrue(world.rayEnd.y >= 2.36f)
        assertEquals(2.71f,world.hero.pos.y,.01f)
    }

    @Test fun boundedMovement() {
        world.move.set(1f,0f)
        world.hero.pos.set(0f,3.6f)
        repeat(135) { world.step(dt) }
        assertEquals(7.4f,world.hero.pos.x,.001f)
    }

    @Test fun pursuitAroundBothCratesAndReset() {
        world.hero.pos.set(3.4f,3.9f)
        world.enemies[0].pos.set(3.4f,-3.9f)
        world.enemies[1].hp = 0
        world.enemies[2].hp = 0
        repeat(900) { world.step(dt) }
        assertTrue(world.over)
        assertEquals(0,world.hero.hp)
        world.reset()
        assertFalse(world.over)
        assertEquals(100,world.hero.hp)
        assertTrue(world.enemies.all { it.hp == 3 })
    }

    @Test fun twinStickCanClearTheRoom() {
        repeat(600) {
            val p = world.hero.pos
            val target = world.enemies.filter { it.hp > 0 }.minByOrNull { it.pos.dist(p) }
            if (target != null) {
                val dx = target.pos.x-p.x
                val dz = (target.pos.y-p.y)*TILT_SIN
                world.aim.set(dx,dz).normalize()
            }
            world.step(dt)
        }
        assertEquals(3,world.kills)
        assertTrue(world.hero.hp > 0 && world.over)
        world.reset()
        assertEquals(0,world.kills)
        assertEquals(0f,world.aim.lenSq(),0f)
    }
}
