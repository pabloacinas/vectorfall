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

    @Test fun helixPurgeFreezesNearbyEnemiesForFourSecondsAndRecharges() {
        val helix = LabWorld(File("src/main/assets/models3d/room_helix.txt").readLines(), com.vectorfall.game.lab.LabSector.HELIX)
        assertTrue(helix.hasPurge)
        assertFalse(helix.canTriggerPurge())

        // Move hero next to central purge station and bring an enemy within effect radius
        helix.hero.pos.set(0f, 1.3f)
        val enemy = helix.enemies[1]
        enemy.pos.set(0f, -3.5f)
        assertTrue(helix.canTriggerPurge())
        assertTrue(helix.triggerPurge())
        assertEquals(4.0f, helix.purgeActive, .001f)
        assertEquals(4.0f, enemy.frozen, .001f)
        assertFalse(helix.canTriggerPurge())

        // Measure movement while frozen over 1 second vs normal speed (1.35 u/s)
        val startPos = enemy.pos.y
        repeat(60) { helix.step(dt) }
        val movedWhileFrozen = kotlin.math.abs(enemy.pos.y - startPos)
        assertTrue("Expected frozen enemy to move slowly, moved $movedWhileFrozen", movedWhileFrozen < 0.35f)
        assertTrue(enemy.frozen > 2.9f)

        // Advance past 4 seconds: freeze ends, cooldown still active
        repeat(200) { helix.step(dt) }
        assertEquals(0f, enemy.frozen, .001f)
        assertEquals(0f, helix.purgeActive, .001f)
        assertTrue(helix.purgeCooldown > 0f)

        // Reset restores purge station to ready
        helix.reset()
        assertEquals(0f, helix.purgeCooldown, .001f)
        assertEquals(0f, helix.purgeActive, .001f)
        assertTrue(helix.enemies.all { it.frozen == 0f && it.hp == 3 })
    }

    @Test fun helixCollisionsAndRoomClear() {
        val helix = LabWorld(File("src/main/assets/models3d/room_helix.txt").readLines(), com.vectorfall.game.lab.LabSector.HELIX)
        // Walk into central purge station from below — collision must stop hero outside half-depth + radius (0.72 + 0.34 = 1.06)
        helix.hero.pos.set(0f, 1.5f)
        helix.move.set(0f, -1f)
        repeat(45) { helix.step(dt) }
        assertTrue("Hero should collide with purge station", helix.hero.pos.y >= 0.64f)

        // Clear all three lab zombies with twin-stick aiming
        helix.reset()
        repeat(720) {
            val p = helix.hero.pos
            val target = helix.enemies.filter { it.hp > 0 }.minByOrNull { it.pos.dist(p) }
            if (target != null) {
                val dx = target.pos.x - p.x
                val dz = (target.pos.y - p.y) * helix.sector.tiltSin
                helix.aim.set(dx, dz).normalize()
            }
            helix.step(dt)
        }
        assertEquals(3, helix.kills)
        assertTrue(helix.hero.hp > 0 && helix.over)
    }
}
