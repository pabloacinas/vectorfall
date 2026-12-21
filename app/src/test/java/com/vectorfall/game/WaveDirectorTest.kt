package com.vectorfall.game

import com.vectorfall.game.entities.EnemyType
import com.vectorfall.game.waves.WaveDirector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveDirectorTest {

    @Test
    fun waveScaling_increasesBudgetAndHpAndSpawnsBossEvery5Waves() {
        val director = WaveDirector()
        val w1 = director.buildPlan(1)
        val w4 = director.buildPlan(4)
        val w5 = director.buildPlan(5)
        val w10 = director.buildPlan(10)

        assertFalse(w1.isBossWave)
        assertTrue(w5.isBossWave)
        assertTrue(w10.isBossWave)
        assertTrue(w4.totalBudget > w1.totalBudget)
        assertTrue(w4.hpScale > w1.hpScale)
        assertTrue(w4.spawnInterval < w1.spawnInterval)
    }

    @Test
    fun waveProgression_unlocksAllSixCoreEnemyTypesByWave5() {
        val director = WaveDirector()
        val w5 = director.buildPlan(5)
        assertTrue(w5.unlockedTypes.contains(EnemyType.CHASER))
        assertTrue(w5.unlockedTypes.contains(EnemyType.WANDERER))
        assertTrue(w5.unlockedTypes.contains(EnemyType.SPLITTER))
        assertTrue(w5.unlockedTypes.contains(EnemyType.CHARGER))
        assertTrue(w5.unlockedTypes.contains(EnemyType.ORBITER))
        assertTrue(w5.unlockedTypes.contains(EnemyType.BOMBER))
        assertEquals(6, w5.unlockedTypes.size)
    }

    @Test
    fun bossWave_requestsBossOnFirstUpdate() {
        val director = WaveDirector()
        repeat(5) { director.startNextWave() }
        val spawned = mutableListOf<EnemyType>()
        director.update(0.1f, 0, 0) { type, _, _ -> spawned.add(type) }
        assertTrue(spawned.contains(EnemyType.BOSS))
    }
}
