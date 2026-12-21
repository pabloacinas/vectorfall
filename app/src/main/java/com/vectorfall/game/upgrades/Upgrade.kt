package com.vectorfall.game.upgrades

import com.vectorfall.game.entities.Player
import com.vectorfall.game.waves.ComboSystem

enum class UpgradeId(
    val title: String,
    val description: String,
    val accentColor: Int,
    val maxStacks: Int
) {
    FIRE_RATE(
        "CADENCIA TURBO",
        "+18% velocidad de disparo de plasma",
        0xFFFFD500.toInt(),
        5
    ),
    MULTI_SHOT(
        "CAÑÓN EN ABANICO",
        "+1 proyectil paralelo por ráfaga",
        0xFF00F0FF.toInt(),
        4
    ),
    DAMAGE_UP(
        "NÚCLEO SOBRECARGADO",
        "+25% daño de plasma contra enemigos y jefes",
        0xFFFF3366.toInt(),
        5
    ),
    PIERCE(
        "PERFORACIÓN LÁSER",
        "Tus disparos atraviesan +1 enemigo",
        0xFFAA66FF.toInt(),
        4
    ),
    RICOCHET(
        "REBOTE VECTORIAL",
        "Los proyectiles rebotan +1 vez en los muros",
        0xFF00FFAA.toInt(),
        3
    ),
    DASH_BOOST(
        "IMPULSO FASE",
        "-20% cooldown de Dash + onda expansiva al activar",
        0xFF33CCFF.toInt(),
        4
    ),
    MOVE_SPEED(
        "PROPULSOR ÁGIL",
        "+12% velocidad de movimiento y mejor respuesta",
        0xFF66FF66.toInt(),
        4
    ),
    MAX_SHIELD(
        "BARRERA REACTIVA",
        "+1 Escudo máximo y recarga inmediata completa",
        0xFF4488FF.toInt(),
        4
    ),
    BOMB_MASTER(
        "PULSO EMP+",
        "+1 Bomba EMP ahora y +25% radio de detonación",
        0xFFFF6622.toInt(),
        4
    ),
    MAGNET_COMBO(
        "ATRACTOR DE FLUJO",
        "+40% radio de imán y +1.5s de duración del combo",
        0xFFFF44DD.toInt(),
        4
    )
}

class UpgradeManager {
    private val stacks = IntArray(UpgradeId.entries.size)
    val currentChoices: MutableList<UpgradeId> = ArrayList(3)

    fun reset() {
        stacks.fill(0)
        currentChoices.clear()
    }

    fun getStacks(id: UpgradeId): Int = stacks[id.ordinal]

    fun totalUpgradesPicked(): Int = stacks.sum()

    fun rollChoices(rng: kotlin.random.Random = kotlin.random.Random.Default): List<UpgradeId> {
        currentChoices.clear()
        val available = UpgradeId.entries.filter { stacks[it.ordinal] < it.maxStacks }.toMutableList()
        if (available.isEmpty()) {
            available.addAll(UpgradeId.entries)
        }
        available.shuffle(rng)
        val count = minOf(3, available.size)
        for (i in 0 until count) {
            currentChoices.add(available[i])
        }
        return currentChoices
    }

    fun applyUpgrade(id: UpgradeId, player: Player, combo: ComboSystem) {
        stacks[id.ordinal]++
        when (id) {
            UpgradeId.FIRE_RATE -> {
                player.fireInterval = (player.fireInterval * 0.82f).coerceAtLeast(0.05f)
            }
            UpgradeId.MULTI_SHOT -> {
                player.extraProjectiles += 1
            }
            UpgradeId.DAMAGE_UP -> {
                player.bulletDamage *= 1.25f
            }
            UpgradeId.PIERCE -> {
                player.pierceCount += 1
            }
            UpgradeId.RICOCHET -> {
                player.ricochetCount += 1
            }
            UpgradeId.DASH_BOOST -> {
                player.dashCooldown.duration = (player.dashCooldown.duration * 0.80f).coerceAtLeast(0.65f)
                player.dashShockwaveLevel += 1
            }
            UpgradeId.MOVE_SPEED -> {
                player.moveSpeed *= 1.12f
            }
            UpgradeId.MAX_SHIELD -> {
                player.maxShield += 1
                player.shield = player.maxShield
            }
            UpgradeId.BOMB_MASTER -> {
                player.bombs = (player.bombs + 1).coerceAtMost(player.maxBombs)
                player.bombRadiusScale += 0.25f
            }
            UpgradeId.MAGNET_COMBO -> {
                player.magnetRadius *= 1.40f
                combo.bonusDecaySeconds += 1.5f
            }
        }
    }
}
