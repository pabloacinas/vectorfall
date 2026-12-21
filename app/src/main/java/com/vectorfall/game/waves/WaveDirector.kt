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
    val isHellhoundWave: Boolean,
    val bossVariant: Int,
    val damageScale: Float,
    val maxConcurrent: Int,
    val flankChance: Float,
    val eliteChance: Float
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
        val tier = when {
            wave <= 10 -> 0
            wave <= 15 -> 1
            wave <= 20 -> 2
            wave <= 30 -> 3
            else -> 4
        }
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
        val spawnInterval = (1.12f - wave * 0.055f).coerceAtLeast(if (wave >= 16) 0.24f else 0.28f)
        val hpScale = 1f + (wave - 1) * 0.15f + (wave / 5) * 0.16f
        val speedScale = (1f + (wave - 1) * 0.036f).coerceAtMost(1.70f)
        val bossVar = if (isBoss) ((wave / 5) - 1) % 3 else 0

        return WavePlan(
            waveNumber = wave,
            isBossWave = isBoss,
            totalBudget = baseBudget * (10 + tier) / 10,
            maxConcurrent = intArrayOf(16 + wave * 2, 48, 54, 60, 64)[tier],
            damageScale = floatArrayOf(1f, 1.10f, 1.20f, 1.35f, 1.50f)[tier],
            flankChance = if (wave >= 11) 0.20f else 0f,
            eliteChance = if (wave < 21) 0f else minOf(0.15f, 0.08f + (wave - 21) * 0.005f),
            spawnInterval = spawnInterval,
            hpScale = hpScale * floatArrayOf(1f, 1.05f, 1.10f, 1.18f, 1.25f)[tier],
            speedScale = speedScale,
            unlockedTypes = unlocked,
            isHellhoundWave = isHellhound,
            bossVariant = bossVar
        )
    }

    /**
     * An entrance can be unavailable. Only a true result reserves a slot and spends budget.
     */
    fun update(
        dt: Float,
        activeEnemyCount: Int,
        activePortalCount: Int,
        rng: Random = Random.Default,
        onSpawnRequest: (EnemyType, Float, Float) -> Boolean
    ) {
        var slots = currentPlan.maxConcurrent - activeEnemyCount - activePortalCount
        if (slots <= 0) return
        if (currentPlan.isBossWave && !bossSpawnedThisWave) {
            val bossHpScale = 1f + ((currentWave / 5) - 1) * 0.60f
            if (!onSpawnRequest(EnemyType.BOSS, bossHpScale, minOf(1.7f, 1f + currentWave * 0.016f))) return
            bossSpawnedThisWave = true
            slots--
        }

        if (budgetRemaining <= 0) return

        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            val batchSize = when {
                currentPlan.isHellhoundWave -> rng.nextInt(2, 4)
                currentWave >= 6 -> rng.nextInt(2, 5)
                else -> rng.nextInt(1, 3)
            }
            var spawned = 0
            while (spawned < minOf(batchSize, slots) && budgetRemaining > 0) {
                val pick = if (currentPlan.isHellhoundWave) {
                    if (budgetRemaining >= EnemyType.CHARGER.cost && rng.nextFloat() < 0.65f) {
                        EnemyType.CHARGER
                    } else {
                        EnemyType.CHASER
                    }
                } else {
                    val affordable = currentPlan.unlockedTypes.filter { it.cost <= budgetRemaining }
                    val squad = when ((currentWave + budgetRemaining / 12) % 3) {
                        0 -> EnemyType.CHARGER
                        1 -> EnemyType.ORBITER
                        else -> EnemyType.BRUTE
                    }
                    when {
                        currentWave >= 31 && spawned == 0 && squad in affordable -> squad
                        currentWave >= 16 && rng.nextFloat() < 0.35f -> affordable.last()
                        else -> affordable.random(rng)
                    }
                }
                val spdBonus = if (currentPlan.isHellhoundWave) 1.18f else 1.0f
                val hpMult = if (currentPlan.isHellhoundWave) 0.82f else 1.0f
                if (!onSpawnRequest(pick, currentPlan.hpScale * hpMult, currentPlan.speedScale * spdBonus)) break
                budgetRemaining -= pick.cost
                spawned++
            }
            val rest = currentWave >= 16 && rng.nextFloat() < 0.12f
            spawnTimer = if (rest) 0.85f else maxOf(0.24f, currentPlan.spawnInterval * (0.92f + rng.nextFloat() * 0.16f))
        }
    }

    fun isWaveCleared(activeEnemyCount: Int, activePortalCount: Int): Boolean {
        val bossDone = !currentPlan.isBossWave || bossSpawnedThisWave
        return bossDone && budgetRemaining <= 0 && activeEnemyCount == 0 && activePortalCount == 0
    }
}
