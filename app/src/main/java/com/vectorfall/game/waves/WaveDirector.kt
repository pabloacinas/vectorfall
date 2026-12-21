package com.vectorfall.game.waves

import com.vectorfall.game.entities.EnemyType
import kotlin.random.Random

data class WavePlan(
    val waveNumber: Int,
    val isBossWave: Boolean,
    val totalBudget: Int,
    val spawnInterval: Float,
    val hpScale: Float,
    val speedScale: Float,
    val unlockedTypes: List<EnemyType>,
    val isHellhoundWave: Boolean = false,
    val bossVariant: Int = 0
)

/**
 * Escalates Zombies-style rounds with progressive enemy unlocks, Hellhound ambush waves
 * (every 5n-1: 4, 9, 14...), Armored Brutes (6+), Phase Phantoms (7+), and rotating Bosses every 5 rounds.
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
        spawnTimer = 0.9f
        bossSpawnedThisWave = false
        return currentPlan
    }

    fun buildPlan(wave: Int): WavePlan {
        val isBoss = wave > 0 && (wave % 5 == 0)
        val isHellhound = wave >= 4 && (wave % 5 == 4)
        val unlocked = mutableListOf(EnemyType.CHASER, EnemyType.WANDERER)
        if (wave >= 2) unlocked.add(EnemyType.SPLITTER)
        if (wave >= 3) unlocked.add(EnemyType.CHARGER)
        if (wave >= 4) unlocked.add(EnemyType.ORBITER)
        if (wave >= 5) unlocked.add(EnemyType.BOMBER)
        if (wave >= 6) unlocked.add(EnemyType.BRUTE)
        if (wave >= 7) unlocked.add(EnemyType.PHANTOM)

        val baseBudget = when {
            isBoss -> 10 + wave * 2
            isHellhound -> 14 + wave * 5
            else -> 11 + wave * 5 + (wave * wave) / 4
        }
        val spawnInterval = (1.12f - wave * 0.055f).coerceAtLeast(0.28f)
        val hpScale = 1f + (wave - 1) * 0.15f + (wave / 5) * 0.16f
        val speedScale = (1f + (wave - 1) * 0.036f).coerceAtMost(1.70f)
        val bossVar = if (isBoss) ((wave / 5) - 1) % 3 else 0

        return WavePlan(
            waveNumber = wave,
            isBossWave = isBoss,
            totalBudget = baseBudget,
            spawnInterval = spawnInterval,
            hpScale = hpScale,
            speedScale = speedScale,
            unlockedTypes = unlocked,
            isHellhoundWave = isHellhound,
            bossVariant = bossVar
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
            val bossHpScale = 1f + ((currentWave / 5) - 1) * 0.60f
            onSpawnRequest(EnemyType.BOSS, bossHpScale, 1f + (currentWave * 0.016f))
        }

        if (budgetRemaining <= 0) return

        // Cap simultaneous enemies to keep readability & 60 FPS silky smooth
        val maxConcurrent = (16 + currentWave * 2).coerceAtMost(54)
        if (activeEnemyCount + activePortalCount >= maxConcurrent) return

        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            val batchSize = when {
                currentPlan.isHellhoundWave -> rng.nextInt(2, 4)
                currentWave >= 6 -> rng.nextInt(2, 5)
                else -> rng.nextInt(1, 3)
            }
            var spawned = 0
            while (spawned < batchSize && budgetRemaining > 0) {
                val pick = if (currentPlan.isHellhoundWave) {
                    if (budgetRemaining >= EnemyType.CHARGER.cost && rng.nextFloat() < 0.65f) {
                        EnemyType.CHARGER
                    } else {
                        EnemyType.CHASER
                    }
                } else {
                    val affordable = currentPlan.unlockedTypes.filter { it.cost <= budgetRemaining }
                    if (affordable.isEmpty()) EnemyType.CHASER else affordable[rng.nextInt(affordable.size)]
                }
                budgetRemaining -= pick.cost.coerceAtLeast(1)
                val spdBonus = if (currentPlan.isHellhoundWave) 1.18f else 1.0f
                val hpMult = if (currentPlan.isHellhoundWave) 0.82f else 1.0f
                onSpawnRequest(pick, currentPlan.hpScale * hpMult, currentPlan.speedScale * spdBonus)
                spawned++
            }
            spawnTimer = currentPlan.spawnInterval * (0.82f + rng.nextFloat() * 0.30f)
        }
    }

    fun isWaveCleared(activeEnemyCount: Int, activePortalCount: Int): Boolean {
        val bossDone = !currentPlan.isBossWave || bossSpawnedThisWave
        return bossDone && budgetRemaining <= 0 && activeEnemyCount == 0 && activePortalCount == 0
    }
}
