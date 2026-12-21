package com.vectorfall.game.waves

import com.vectorfall.game.entities.EnemyType
import kotlin.math.pow
import kotlin.random.Random

data class WavePlan(
    val waveNumber: Int,
    val isBossWave: Boolean,
    val totalBudget: Int,
    val spawnInterval: Float,
    val hpScale: Float,
    val speedScale: Float,
    val unlockedTypes: List<EnemyType>
)

/**
 * Escalates wave intensity for crisp 2-6 minute arcade sessions.
 * Introduces all 6 enemy archetypes progressively and spawns a Boss every 5 waves.
 */
class WaveDirector {
    var currentWave: Int = 0
        private set
    var budgetRemaining: Int = 0
        private set
    var spawnTimer: Float = 0f
        private set
    var bossSpawnedThisWave: Boolean = false
        private set
    var currentPlan: WavePlan = buildPlan(1)
        private set

    fun reset() {
        currentWave = 0
        budgetRemaining = 0
        spawnTimer = 0f
        bossSpawnedThisWave = false
        currentPlan = buildPlan(1)
    }

    fun startNextWave(): WavePlan {
        currentWave++
        currentPlan = buildPlan(currentWave)
        budgetRemaining = currentPlan.totalBudget
        spawnTimer = 0.65f
        bossSpawnedThisWave = false
        return currentPlan
    }

    fun buildPlan(wave: Int): WavePlan {
        val isBoss = wave > 0 && (wave % 5 == 0)
        val unlocked = mutableListOf(EnemyType.CHASER, EnemyType.WANDERER)
        if (wave >= 2) unlocked.add(EnemyType.SPLITTER)
        if (wave >= 3) unlocked.add(EnemyType.CHARGER)
        if (wave >= 4) unlocked.add(EnemyType.ORBITER)
        if (wave >= 5) unlocked.add(EnemyType.BOMBER)

        val baseBudget = if (isBoss) {
            8 + wave * 2
        } else {
            10 + wave * 5 + (wave * wave) / 4
        }
        val spawnInterval = (1.15f - wave * 0.055f).coerceAtLeast(0.32f)
        val hpScale = 1f + (wave - 1) * 0.14f + (wave / 5) * 0.15f
        val speedScale = (1f + (wave - 1) * 0.032f).coerceAtMost(1.65f)

        return WavePlan(
            waveNumber = wave,
            isBossWave = isBoss,
            totalBudget = baseBudget,
            spawnInterval = spawnInterval,
            hpScale = hpScale,
            speedScale = speedScale,
            unlockedTypes = unlocked
        )
    }

    /**
     * Advances wave spawn director. Invokes [onSpawnRequest] when an enemy or boss should appear.
     */
    fun update(
        dt: Float,
        activeEnemyCount: Int,
        activePortalCount: Int,
        rng: Random = Random.Default,
        onSpawnRequest: (EnemyType, Float, Float) -> Unit
    ) {
        if (currentPlan.isBossWave && !bossSpawnedThisWave) {
            bossSpawnedThisWave = true
            val bossHpScale = 1f + ((currentWave / 5) - 1) * 0.55f
            onSpawnRequest(EnemyType.BOSS, bossHpScale, 1f + (currentWave * 0.015f))
        }

        if (budgetRemaining <= 0) return

        // Cap simultaneous enemies to keep readability & 60 FPS silky smooth
        val maxConcurrent = (14 + currentWave * 2).coerceAtMost(48)
        if (activeEnemyCount + activePortalCount >= maxConcurrent) return

        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            val batchSize = if (currentWave >= 6) rng.nextInt(2, 4) else rng.nextInt(1, 3)
            var spawned = 0
            while (spawned < batchSize && budgetRemaining > 0) {
                val affordable = currentPlan.unlockedTypes.filter { it.cost <= budgetRemaining }
                val pick = if (affordable.isEmpty()) EnemyType.CHASER else affordable[rng.nextInt(affordable.size)]
                budgetRemaining -= pick.cost.coerceAtLeast(1)
                onSpawnRequest(pick, currentPlan.hpScale, currentPlan.speedScale)
                spawned++
            }
            spawnTimer = currentPlan.spawnInterval * (0.85f + rng.nextFloat() * 0.3f)
        }
    }

    fun isWaveCleared(activeEnemyCount: Int, activePortalCount: Int): Boolean {
        val bossDone = !currentPlan.isBossWave || bossSpawnedThisWave
        return bossDone && budgetRemaining <= 0 && activeEnemyCount == 0 && activePortalCount == 0
    }
}
