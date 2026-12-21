package com.vectorfall.game.weapons

import kotlin.random.Random

enum class WeaponId(
    val displayName: String,
    val papName: String,
    val category: String,
    val baseFireInterval: Float,
    val baseDamage: Float,
    val projectileSpeed: Float,
    val basePellets: Int,
    val spreadRad: Float,
    val basePierce: Int,
    val explosionRadius: Float,
    val chainTargets: Int,
    val bulletRadius: Float,
    val color: Int,
    val papColor: Int,
    val wallCost: Int,
    val boxWeight: Int,
    val shootPitch: Float,
    val isWonderWeapon: Boolean = false
) {
    PULSE_PISTOL(
        displayName = "PULSO MK-I",
        papName = "SOLARIS OMEGA",
        category = "PISTOLA PLASMA",
        baseFireInterval = 0.145f,
        baseDamage = 20f,
        projectileSpeed = 1220f,
        basePellets = 1,
        spreadRad = 0.08f,
        basePierce = 0,
        explosionRadius = 0f,
        chainTargets = 0,
        bulletRadius = 7f,
        color = 0xFF00F0FF.toInt(),
        papColor = 0xFFFFD500.toInt(),
        wallCost = 500,
        boxWeight = 6,
        shootPitch = 1.0f
    ),
    VORTEX_SMG(
        displayName = "SUBFUSIL VORTEX",
        papName = "TEMPESTAD VECTOR",
        category = "SUBFUSIL RAPID",
        baseFireInterval = 0.072f,
        baseDamage = 15f,
        projectileSpeed = 1320f,
        basePellets = 1,
        spreadRad = 0.13f,
        basePierce = 0,
        explosionRadius = 0f,
        chainTargets = 0,
        bulletRadius = 5.5f,
        color = 0xFF33FFCC.toInt(),
        papColor = 0xFFFF44FF.toInt(),
        wallCost = 1000,
        boxWeight = 16,
        shootPitch = 1.24f
    ),
    FRACTAL_SHOTGUN(
        displayName = "ESCOPETA FRACTAL",
        papName = "NOVA DISRUPTOR",
        category = "ESCOPETA CERCANA",
        baseFireInterval = 0.44f,
        baseDamage = 24f,
        projectileSpeed = 1120f,
        basePellets = 5,
        spreadRad = 0.095f,
        basePierce = 1,
        explosionRadius = 0f,
        chainTargets = 0,
        bulletRadius = 6.5f,
        color = 0xFFFF9922.toInt(),
        papColor = 0xFFFF3355.toInt(),
        wallCost = 1250,
        boxWeight = 16,
        shootPitch = 0.72f
    ),
    HYPERION_RAILGUN(
        displayName = "CAÑÓN RAILGUN",
        papName = "LANZA HYPERION",
        category = "RIFLE PERFORANTE",
        baseFireInterval = 0.52f,
        baseDamage = 105f,
        projectileSpeed = 2050f,
        basePellets = 1,
        spreadRad = 0.04f,
        basePierce = 5,
        explosionRadius = 0f,
        chainTargets = 0,
        bulletRadius = 9f,
        color = 0xFF66AAFF.toInt(),
        papColor = 0xFFAA55FF.toInt(),
        wallCost = 1800,
        boxWeight = 14,
        shootPitch = 0.65f
    ),
    PLASMA_LAUNCHER(
        displayName = "LANZAPLASMA",
        papName = "SUPERCOLAPSO",
        category = "EXPLOSIVO AOE",
        baseFireInterval = 0.62f,
        baseDamage = 78f,
        projectileSpeed = 860f,
        basePellets = 1,
        spreadRad = 0.07f,
        basePierce = 0,
        explosionRadius = 145f,
        chainTargets = 0,
        bulletRadius = 11.5f,
        color = 0xFFFF5533.toInt(),
        papColor = 0xFFFF22AA.toInt(),
        wallCost = 2200,
        boxWeight = 13,
        shootPitch = 0.58f
    ),
    TESLA_ARC(
        displayName = "ARCO TESLA",
        papName = "WUNDERWAFFE-V",
        category = "ARMA MARAVILLA",
        baseFireInterval = 0.42f,
        baseDamage = 64f,
        projectileSpeed = 1480f,
        basePellets = 1,
        spreadRad = 0.05f,
        basePierce = 0,
        explosionRadius = 0f,
        chainTargets = 4,
        bulletRadius = 9f,
        color = 0xFF44FFFF.toInt(),
        papColor = 0xFFCC88FF.toInt(),
        wallCost = 3500,
        boxWeight = 9,
        shootPitch = 1.32f,
        isWonderWeapon = true
    ),
    RAY_VECTOR(
        displayName = "RAY-VECTOR X",
        papName = "RAY-VECTOR MK-II",
        category = "ARMA MARAVILLA",
        baseFireInterval = 0.27f,
        baseDamage = 76f,
        projectileSpeed = 1350f,
        basePellets = 1,
        spreadRad = 0.06f,
        basePierce = 0,
        explosionRadius = 110f,
        chainTargets = 0,
        bulletRadius = 9.5f,
        color = 0xFF39FF14.toInt(),
        papColor = 0xFFFF2266.toInt(),
        wallCost = 3500,
        boxWeight = 9,
        shootPitch = 1.15f,
        isWonderWeapon = true
    );

    companion object {
        fun rollMysteryBox(rng: Random, excludeCurrent: WeaponId? = null): WeaponId {
            val pool = entries.filter { it != PULSE_PISTOL && it != excludeCurrent }
            val totalWeight = pool.sumOf { it.boxWeight }
            var r = rng.nextInt(totalWeight)
            for (w in pool) {
                r -= w.boxWeight
                if (r < 0) return w
            }
            return pool.last()
        }
    }
}

class WeaponSlot(
    var id: WeaponId = WeaponId.PULSE_PISTOL,
    var packAPunched: Boolean = false
) {
    val activeName: String
        get() = if (packAPunched) id.papName else id.displayName

    val activeColor: Int
        get() = if (packAPunched) id.papColor else id.color

    fun set(newId: WeaponId, pap: Boolean = false) {
        id = newId
        packAPunched = pap
    }
}

enum class PerkType(
    val title: String,
    val shortCode: String,
    val description: String,
    val cost: Int,
    val color: Int
) {
    JUGGER_CORE(
        title = "JUGGER-CORE",
        shortCode = "JUG",
        description = "+2 Vidas máx, cura total y +1 Escudo máx",
        cost = 2000,
        color = 0xFFFF2A55.toInt()
    ),
    SPEED_FLUX(
        title = "SPEED-FLUX",
        shortCode = "SPD",
        description = "+28% cadencia y recarga de Dash más rápida",
        cost = 1500,
        color = 0xFF39FF66.toInt()
    ),
    DOUBLE_PULSE(
        title = "DOUBLE-PULSE",
        shortCode = "2X",
        description = "+1 proyectil por ráfaga y +35% daño",
        cost = 2000,
        color = 0xFFFFBB22.toInt()
    ),
    STAMIN_DRIVE(
        title = "STAMIN-DRIVE",
        shortCode = "STM",
        description = "+22% velocidad de nave y Dash extendido",
        cost = 1500,
        color = 0xFFFF7722.toInt()
    )
}
