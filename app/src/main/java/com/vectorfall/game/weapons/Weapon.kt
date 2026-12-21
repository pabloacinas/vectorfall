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
        displayName = "PISTOLA P-9",
        papName = "EJECUTORA",
        category = "PISTOLA",
        baseFireInterval = 0.145f,
        baseDamage = 20f,
        projectileSpeed = 1220f,
        basePellets = 1,
        spreadRad = 0.08f,
        basePierce = 0,
        explosionRadius = 0f,
        chainTargets = 0,
        bulletRadius = 7f,
        color = 0xFFE7E2D3.toInt(),
        papColor = 0xFFFFB452.toInt(),
        wallCost = 500,
        boxWeight = 6,
        shootPitch = 1.0f
    ),
    VORTEX_SMG(
        displayName = "SUBFUSIL K-45",
        papName = "TORMENTA",
        category = "SUBFUSIL",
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
        displayName = "ESCOPETA R-12",
        papName = "TRITURADORA",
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
        displayName = "FUSIL ANTIMATERIAL",
        papName = "PERFORADOR",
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
        displayName = "LANZAGRANADAS M-6",
        papName = "ARTILLERÍA",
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
        displayName = "PROTOTIPO TESLA",
        papName = "TORMENTA ELÉCTRICA",
        category = "EXPERIMENTAL",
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
        displayName = "PROYECTOR EXPERIMENTAL",
        papName = "REACTOR OMEGA",
        category = "EXPERIMENTAL",
        baseFireInterval = 0.27f,
        baseDamage = 76f,
        projectileSpeed = 1350f,
        basePellets = 1,
        spreadRad = 0.06f,
        basePierce = 0,
        explosionRadius = 110f,
        chainTargets = 0,
        bulletRadius = 9.5f,
        color = 0xFFB7CA5A.toInt(),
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
        title = "FORTALEZA",
        shortCode = "FOR",
        description = "+50 HP máx, cura total y una placa extra",
        cost = 2000,
        color = 0xFFFF2A55.toInt()
    ),
    SPEED_FLUX(
        title = "MANOS RÁPIDAS",
        shortCode = "RÁP",
        description = "+28% cadencia y recarga de Dash más rápida",
        cost = 1500,
        color = 0xFF39FF66.toInt()
    ),
    DOUBLE_PULSE(
        title = "DOBLE IMPACTO",
        shortCode = "2X",
        description = "+1 proyectil por ráfaga y +35% daño",
        cost = 2000,
        color = 0xFFFFBB22.toInt()
    ),
    STAMIN_DRIVE(
        title = "RESISTENCIA",
        shortCode = "STM",
        description = "+22% velocidad de nave y Dash extendido",
        cost = 1500,
        color = 0xFFFF7722.toInt()
    )
}
