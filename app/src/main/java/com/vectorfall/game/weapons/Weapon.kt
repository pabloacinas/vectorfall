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
        wallCost = 1500,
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
        wallCost = 2000,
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
        wallCost = 3500,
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
        wallCost = 4000,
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
        fun rollMysteryBox(rng: Random, excludeCurrent: WeaponId? = null, other: WeaponId? = null): WeaponId {
            val pool = entries.filter { it != PULSE_PISTOL && it != excludeCurrent && it != other }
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

enum class Mod(val title: String, val cost: Int, val effect: String, val special: Boolean = false) {
    GRIP("Empuñadura",1250,"−35 % dispersión"),
    MAG("Cargador",1500,"+30 % capacidad"),
    FAST("Mecanismo rápido",2500,"+12 % cadencia"),
    PIERCE("Perforación",2500,"Atraviesa un objetivo más"),
    FIRE("Incendiaria",3000,"Quema durante 2 s • 24 de daño"),
    BLAST("Explosiva",4500,"Daño en un radio de 85",true),
    BOUNCE("Rebote",4000,"Un rebote al 50 % de daño",true),
    DOUBLE("Segundo proyectil",5000,"Una bala extra al 40 %",true)
}

class WeaponSlot(id: WeaponId = WeaponId.PULSE_PISTOL, packAPunched: Boolean = false) {
    var id = id
        private set
    var level = if (packAPunched) 1 else 0
    var packAPunched: Boolean
        get() = level > 0
        set(value) { level = if (value) maxOf(level, 1) else 0 }
    val mods = mutableListOf<Mod>()
    val capacity get() = capacityWith(Mod.MAG in mods)
    fun capacityWith(extended: Boolean): Int {
        val n = clips[id.ordinal]
        return if (extended) (n * 13 + 5) / 10 else n
    }
    val maxReserve get() = reserves[id.ordinal]
    val ammoPrice get() = if (level > 0) 500 + level * 500 else prices[id.ordinal]
    var magazine = capacity
    var reserve = maxReserve
    var reload = 0f
    var heat = 0f
    val activeName get() = if (packAPunched) id.papName + " " + level else id.displayName
    val activeColor get() = if (packAPunched) id.papColor else id.color

    fun set(newId: WeaponId, pap: Boolean = false) {
        id = newId
        level = if (pap) 1 else 0
        mods.clear()
        magazine = capacity
        reserve = maxReserve
        reload = 0f
        heat = 0f
    }

    fun tickReload(dt: Float, manual: Boolean, fast: Boolean): Boolean {
        heat = (heat - dt * 0.65f).coerceAtLeast(0f)
        if (reserve == 0 || magazine == capacity) return false
        val duration = seconds[id.ordinal] / if (fast) 1.35f else 1f
        if (reload <= 0f && (manual || magazine == 0)) reload = duration
        if (reload <= 0f) return false
        reload = (reload - dt).coerceAtLeast(0f)
        if (reload > 0f) return false
        val shell = id == WeaponId.FRACTAL_SHOTGUN
        val transfer = if (shell) 1 else minOf(capacity - magazine, reserve)
        magazine += transfer
        reserve -= transfer
        if (shell && magazine < capacity && reserve > 0) reload = duration
        return true
    }

    companion object {
        private val clips = intArrayOf(12,30,6,5,4,8,15)
        private val reserves = intArrayOf(72,150,42,35,20,32,60)
        private val seconds = floatArrayOf(1.4f,2.1f,0.55f,3.2f,3.5f,3.8f,2.8f)
        private val prices = intArrayOf(300,500,600,800,900,900,900)
        val power = floatArrayOf(1f,1.4f,1.9f,2.6f)
    }
}

enum class PerkType(val title: String, val shortCode: String, val description: String, val cost: Int, val color: Int) {
    JUGGER_CORE("Fortaleza","FOR","+50 HP",3000,0xFFFF6473.toInt()),
    SPEED_FLUX("Manos rápidas","RÁP","+35 % velocidad de recarga",2500,0xFF65FF86.toInt()),
    DOUBLE_PULSE("Doble impacto","2X","+20 % daño",4000,0xFFFFBB22.toInt()),
    STAMIN_DRIVE("Resistencia","STM","+15 % velocidad",2500,0xFFFF7722.toInt()),
    REVIVE("Última oportunidad","SOS","Una reanimación por partida",5000,0xFFFF6473.toInt()),
    SCAVENGER("Carroñero","MUN","Doble munición al recoger",3000,0xFF65FF86.toInt()),
    MEDIC("Médico","MED","Regenera 25 HP/s tras 4 s",2500,0xFF66CCFF.toInt()),
    ARTIFICER("Artificiero","ART","+30 % radio de granada",3000,0xFFFFBB22.toInt())
}
