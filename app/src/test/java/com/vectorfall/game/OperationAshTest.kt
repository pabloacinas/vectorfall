package com.vectorfall.game

import com.vectorfall.game.entities.*
import com.vectorfall.game.maps.*
import com.vectorfall.game.math.Vec2
import com.vectorfall.game.upgrades.*
import com.vectorfall.game.waves.*
import com.vectorfall.game.weapons.PerkType
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class OperationAshTest {
    @Test fun armorAbsorbsBeforeHealthAndResetsRecharge() {
        val p = Player()
        assertTrue(p.applyDamage(35, DamageSource.MINE))
        assertEquals(15, p.armor)
        assertEquals(100, p.health)
        assertFalse(p.applyDamage(20, DamageSource.BITE))
        p.regenerateArmor(9.9f)
        p.invulnTimer = 0f
        assertTrue(p.applyDamage(20, DamageSource.BITE))
        assertEquals(95, p.health)
        p.regenerateArmor(1f)
        assertEquals(0, p.armor)
        p.regenerateArmor(9f)
        assertEquals(25, p.armor)
        p.heal(35)
        assertEquals(100, p.health)
        p.grantPerk(PerkType.JUGGER_CORE)
        assertEquals(150, p.health)
        assertEquals(75, p.armor)
        p.invulnTimer = 0f
        p.dashActiveTimer = 0.1f
        assertFalse(p.applyDamage(1000, DamageSource.BOSS))
        p.dashActiveTimer = 0f
        assertTrue(p.applyDamage(1000, DamageSource.BOSS))
        p.heal(35)
        assertEquals(0, p.health)
        p.reset()
        assertEquals(100, p.health)
        assertEquals(50, p.maxArmor)
        assertNull(p.lastDamage)
    }

    @Test fun lateRoundsEscalateWithoutExceedingCaps() {
        val director = WaveDirector()
        val waves = listOf(1, 5, 10, 11, 15, 16, 20, 21, 30, 31, 35, 50, 100)
        val plans = waves.map { director.buildPlan(it) }
        assertEquals(listOf(18, 26, 36, 48, 48, 54, 54, 60, 60, 64, 64, 64, 64), plans.map { it.maxConcurrent })
        assertEquals(0.08f, director.buildPlan(21).eliteChance, 0.001f)
        assertEquals(0.15f, plans.last().eliteChance, 0.001f)
        assertEquals(1.5f, plans.last().damageScale, 0.001f)
        for ((a, b) in plans.zipWithNext()) {
            assertTrue(a.hpScale < b.hpScale)
            assertTrue(a.damageScale <= b.damageScale)
            assertTrue(b.speedScale <= 1.7f)
        }
    }

    @Test fun rejectedSpawnsAreRetriedAndBatchesRespectFreeSlots() {
        val d = WaveDirector()
        repeat(5) { d.startNextWave() }
        val budget = d.budgetRemaining
        d.update(1f, 0, 0) { _, _, _ -> false }
        assertEquals(budget, d.budgetRemaining)
        assertFalse(d.bossSpawnedThisWave)
        var calls = 0
        d.update(1f, d.currentPlan.maxConcurrent - 2, 1) { type, _, _ ->
            assertEquals(EnemyType.BOSS, type)
            calls++
            true
        }
        assertEquals(1, calls)
        d.update(1f, 0, 0) { _, _, _ -> false }
        assertEquals(budget, d.budgetRemaining)
        d.update(1f, d.currentPlan.maxConcurrent - 1, 0) { _, _, _ -> calls++; true }
        assertEquals(2, calls)
        assertTrue(d.budgetRemaining < budget)
    }

    @Test fun allMapsProvideSafeEntrancesAndFlowAroundDoors() {
        val rng = Random(7)
        val map = ZombieMapState()
        for (id in MapId.entries) {
            map.load(id)
            val player = map.playerSpawn
            val field = FlowField()
            for (step in 0..map.doors.size) {
                if (step > 0) map.openDoor(map.doors[step - 1])
                field.update(map, player)
                for (type in EnemyType.entries) {
                    val sp = requireNotNull(map.pickSpawnPoint(player.x, player.y, rng, type.radius))
                    assertTrue(map.isZoneUnlocked(sp.zoneId))
                    assertTrue(Vec2.distSq(player.x, player.y, sp.x, sp.y) >= 90000f)
                    assertFalse(map.resolveCircleWalls(Vec2(sp.x, sp.y), type.radius))
                }
            }
            map.spawnPoints.clear()
            assertNull(map.pickSpawnPoint(player.x, player.y, rng))
        }
    }

    @Test fun exhaustedUpgradesOfferOnlySupplies() {
        val manager = UpgradeManager()
        val p = Player()
        val combo = ComboSystem()
        for (upgrade in UpgradeId.entries.filter { it.maxStacks > 0 }) {
            repeat(upgrade.maxStacks + 1) { manager.applyUpgrade(upgrade, p, combo) }
            assertEquals(upgrade.maxStacks, manager.getStacks(upgrade))
        }
        val options = manager.rollChoices(Random(42))
        assertEquals(setOf(UpgradeId.PAYOUT, UpgradeId.MEDKIT, UpgradeId.SUPPLIES), options.toSet())
        val initial = p.essence
        manager.applyUpgrade(UpgradeId.PAYOUT, p, combo)
        assertEquals(initial + 500, p.essence)
    }

    @Test fun pooledEnemyForgetsEliteAndRecoveryState() {
        val enemy = Enemy()
        enemy.elite = true
        enemy.recovery = 1f
        enemy.flank = -1f
        enemy.init(EnemyType.MINI_CHASER, 0f, 0f, 1f, 1f)
        assertFalse(enemy.elite)
        assertEquals(0f, enemy.recovery, 0f)
        assertEquals(0f, enemy.flank, 0f)
    }

    @Test fun flowChangesAfterOpeningDoor() {
        val map = ZombieMapState()
        val field = FlowField()
        val pos = Vec2(1460f, 480f)
        val next = Vec2()
        field.update(map, map.playerSpawn)
        assertFalse(field.waypoint(pos, next))
        map.openDoor(map.doors[0])
        field.update(map, map.playerSpawn)
        var steps = 0
        while (field.waypoint(pos, next)) {
            assertFalse(map.resolveCircleWalls(next, 19f))
            pos.set(next)
            assertTrue(++steps < 120)
        }
        assertTrue(steps > 0)
        assertTrue(Vec2.distSq(pos.x, pos.y, map.playerSpawn.x, map.playerSpawn.y) < 1600f)
    }

    @Test fun oneHundredWavesSpendTheirBudgetsAndRotateBosses() {
        val director = WaveDirector()
        val rng = Random(87)
        repeat(100) {
            val plan = director.startNextWave()
            var spent = 0
            var bosses = 0
            var ticks = 0
            while (!director.isWaveCleared(0, 0)) {
                director.update(1f, 0, 0, rng) { type, hp, speed ->
                    assertTrue(hp > 0f && speed > 0f)
                    if (type == EnemyType.BOSS) bosses++ else spent += type.cost
                    if (plan.isHellhoundWave) assertTrue(type == EnemyType.CHARGER || type == EnemyType.CHASER)
                    true
                }
                assertTrue(++ticks < 5000)
            }
            assertEquals(plan.totalBudget, spent)
            assertEquals(if (plan.isBossWave) 1 else 0, bosses)
            assertFalse(director.isWaveCleared(0, 1))
        }
    }
}
