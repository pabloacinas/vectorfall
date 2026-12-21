package com.vectorfall.game.upgrades

import com.vectorfall.game.entities.Player
import com.vectorfall.game.waves.ComboSystem

enum class UpgradeId(
    val title: String,
    val description: String,
    val accentColor: Int,
    val maxStacks: Int
) {
    MEDKIT("BOTIQUÍN", "Recupera 35 HP", 0xFFA3B949.toInt(), 0),
    SUPPLIES("SUMINISTROS", "Una placa y una granada", 0xFF65CFFF.toInt(), 0),
    PAYOUT("RESERVA", "+500 puntos", 0xFFFFB452.toInt(), 0),
    FIRE_RATE(
        "CADENCIA TURBO",
        "+18% velocidad de disparo",
        0xFFFFB452.toInt(),
        5
    ),
    MULTI_SHOT(
        "CAÑÓN EN ABANICO",
        "+1 proyectil paralelo por ráfaga",
        0xFFE7E2D3.toInt(),
        4
    ),
    DAMAGE_UP(
        "PUNTA HUECA",
        "+25% daño contra enemigos y jefes",
        0xFFDB483B.toInt(),
        5
    ),
    PIERCE(
        "MUNICIÓN PERFORANTE",
        "Tus disparos atraviesan +1 enemigo",
        0xFFAA66FF.toInt(),
        4
    ),
    RICOCHET(
        "REBOTE",
        "Los proyectiles rebotan +1 vez en los muros",
        0xFFA3B949.toInt(),
        3
    ),
    DASH_BOOST(
        "ESQUIVA TÁCTICA",
        "-20% cooldown de Dash + onda expansiva al activar",
        0xFF33CCFF.toInt(),
        4
    ),
    MOVE_SPEED(
        "BOTAS LIGERAS",
        "+12% velocidad de movimiento y mejor respuesta",
        0xFF66FF66.toInt(),
        4
    ),
    MAX_SHIELD(
        "PLACAS ADICIONALES",
        "+1 placa máxima y recarga inmediata completa",
        0xFF4488FF.toInt(),
        4
    ),
    BOMB_MASTER(
        "GRANADA+",
        "+1 granada ahora y +25% radio de detonación",
        0xFFFF6622.toInt(),
        4
    ),
    MAGNET_COMBO(
        "RECOLECCIÓN TÁCTICA",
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
            available.addAll(UpgradeId.entries.filter { it.maxStacks == 0 })
        }
        available.shuffle(rng)
        val count = minOf(3, available.size)
        for (i in 0 until count) {
            currentChoices.add(available[i])
        }
        return currentChoices
    }

    fun applyUpgrade(id: UpgradeId, player: Player, combo: ComboSystem) {
        when (id) {
            UpgradeId.MEDKIT -> return player.heal(35)
            UpgradeId.SUPPLIES -> {
                player.restorePlate()
                player.bombs = minOf(player.maxBombs, player.bombs + 1)
                return
            }
            UpgradeId.PAYOUT -> { player.essence += 500; return }
            else -> if (stacks[id.ordinal] >= id.maxStacks) return
        }
        stacks[id.ordinal]++
        when (id) {
            UpgradeId.MEDKIT, UpgradeId.SUPPLIES, UpgradeId.PAYOUT -> return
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
                player.maxArmor += 25
                player.armor = player.maxArmor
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
