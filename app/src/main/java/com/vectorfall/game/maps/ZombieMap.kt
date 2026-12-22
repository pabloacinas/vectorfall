package com.vectorfall.game.maps

import com.vectorfall.game.math.Collisions
import com.vectorfall.game.math.Vec2
import com.vectorfall.game.weapons.PerkType
import com.vectorfall.game.weapons.WeaponId
import kotlin.math.hypot
import kotlin.random.Random

enum class MapId(
    val title: String,
    val subtitle: String,
    val difficulty: String,
    val width: Float,
    val height: Float,
    val primaryColor: Int,
    val accentColor: Int,
    val bgColor: Int,
    val musicTheme: Int
) {
    BUNKER_NEON(
        title = "BÚNKER 17",
        subtitle = "Convoy, muelles y alijos militares",
        difficulty = "CLÁSICO",
        width = 5120f,
        height = 2880f,
        primaryColor = 0xFFE7E2D3.toInt(),
        accentColor = 0xFFE66B46.toInt(),
        bgColor = 0xFF05070E.toInt(),
        musicTheme = 0
    ),
    HYPERION_LABYRINTH(
        title = "COMPLEJO HÉLIX",
        subtitle = "Anillo de contención y purgas de frío",
        difficulty = "TÁCTICO",
        width = 4480f,
        height = 3200f,
        primaryColor = 0xFF91C5C6.toInt(),
        accentColor = 0xFFFFAA22.toInt(),
        bgColor = 0xFF040A0D.toInt(),
        musicTheme = 1
    ),
    VECTOR_CATACOMBS(
        title = "OSARIO",
        subtitle = "Criptas, atajos y braseros votivos",
        difficulty = "EXTREMO",
        width = 4800f,
        height = 4160f,
        primaryColor = 0xFFDB483B.toInt(),
        accentColor = 0xFFB7CA5A.toInt(),
        bgColor = 0xFF0A0408.toInt(),
        musicTheme = 2
    )
}

data class WallRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val isPillar: Boolean = false,
    val art: Int = -1,
    val void: Boolean = false
)

data class ZoneInfo(
    val id: Int,
    val name: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float
)

class DoorBarrier(
    val id: Int,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val cost: Int,
    val unlocksZoneA: Int,
    val unlocksZoneB: Int,
    val label: String,
    var isOpen: Boolean = false,
    var openAnim: Float = 0f
) {
    val centerX: Float get() = x + w * 0.5f
    val centerY: Float get() = y + h * 0.5f
}

enum class InteractableKind {
    POWER_SWITCH,
    MYSTERY_BOX,
    PACK_A_PUNCH,
    PERK_MACHINE,
    WALL_WEAPON,
    LASER_TRAP,
    TELEPORTER, SUPPLY, WORKBENCH, SALVAGE, CRYO, BRAZIER
}

enum class BoxPhase {
    IDLE,
    ROLLING,
    READY
}

class MapInteractable(
    val id: Int,
    val kind: InteractableKind,
    val x: Float,
    val y: Float,
    val radius: Float,
    val zoneId: Int,
    val cost: Int,
    val label: String,
    val requiresPower: Boolean = false,
    val perkType: PerkType? = null,
    val weaponId: WeaponId? = null,
    val trapX: Float = 0f,
    val trapY: Float = 0f,
    val trapW: Float = 0f,
    val trapH: Float = 0f,
    val destX: Float = 0f,
    val destY: Float = 0f
) {
    var activeTimer: Float = 0f
    var cooldownTimer: Float = 0f
    var used: Boolean = false

    // Mystery box animation state
    var boxPhase: BoxPhase = BoxPhase.IDLE
    var boxTimer: Float = 0f
    var boxDisplayWeapon: WeaponId = WeaponId.VORTEX_SMG
    var boxResultWeapon: WeaponId = WeaponId.VORTEX_SMG
}

data class SpawnPoint(
    val x: Float,
    val y: Float,
    val zoneId: Int
)

sealed class NearbyAction {
    abstract val x: Float
    abstract val y: Float
    abstract val label: String
    abstract val subLabel: String
    abstract val cost: Int
    abstract val color: Int
    abstract val available: Boolean

    class Door(
        val door: DoorBarrier,
        override val available: Boolean
    ) : NearbyAction() {
        override val x: Float get() = door.centerX
        override val y: Float get() = door.centerY
        override val label: String get() = "ABRIR ${door.label}"
        override val subLabel: String get() = "${door.cost} PTS"
        override val cost: Int get() = door.cost
        override val color: Int get() = 0xFFFFAA22.toInt()
    }

    class Station(
        val station: MapInteractable,
        override val label: String,
        override val subLabel: String,
        override val cost: Int,
        override val color: Int,
        override val available: Boolean
    ) : NearbyAction() {
        override val x: Float get() = station.x
        override val y: Float get() = station.y
    }
}

/**
 * Pure simulation state for a multi-zone survival map.
 * Handles rooms, buyable laser doors, power switch, Mystery Box, Pack-a-Punch,
 * Perk-a-Core machines, wall weapons, laser traps, teleporters, and wall collisions.
 */
class ZombieMapState {
    var mapId: MapId = MapId.BUNKER_NEON
        private set
    var width: Float = MapId.BUNKER_NEON.width
        private set
    var height: Float = MapId.BUNKER_NEON.height
        private set
    val playerSpawn = Vec2(800f, 960f)

    val zones = ArrayList<ZoneInfo>()
    val walls = ArrayList<WallRect>()
    val doors = ArrayList<DoorBarrier>()
    val interactables = ArrayList<MapInteractable>()
    val spawnPoints = ArrayList<SpawnPoint>()

    var unlockedZones = BooleanArray(8)
        private set
    var powerOn: Boolean = false
    var powerOnFlash: Float = 0f

    init {
        load(MapId.BUNKER_NEON)
    }

    fun load(id: MapId) {
        mapId = id
        width = id.width
        height = id.height
        zones.clear()
        walls.clear()
        doors.clear()
        interactables.clear()
        spawnPoints.clear()
        unlockedZones = BooleanArray(8)
        unlockedZones[0] = true
        powerOn = false
        powerOnFlash = 0f

        SectorLayout(this).build()
    }

    fun isZoneUnlocked(zoneId: Int): Boolean {
        if (zoneId < 0 || zoneId >= unlockedZones.size) return false
        return unlockedZones[zoneId]
    }

    fun unlockedZoneCount(): Int {
        var c = 0
        for (u in unlockedZones) if (u) c++
        return c
    }

    fun openDoor(door: DoorBarrier): Boolean {
        if (door.isOpen) return false
        door.isOpen = true
        door.openAnim = 1f
        if (door.unlocksZoneA in unlockedZones.indices) unlockedZones[door.unlocksZoneA] = true
        if (door.unlocksZoneB in unlockedZones.indices) unlockedZones[door.unlocksZoneB] = true
        return true
    }

    fun activatePower(): Boolean {
        if (powerOn) return false
        powerOn = true
        powerOnFlash = 1f
        for (it in interactables) {
            if (it.kind == InteractableKind.POWER_SWITCH) {
                it.used = true
            }
        }
        return true
    }

    fun update(dt: Float) {
        if (powerOnFlash > 0f) {
            powerOnFlash = (powerOnFlash - dt * 1.4f).coerceAtLeast(0f)
        }
        for (d in doors) {
            if (d.openAnim > 0f) {
                d.openAnim = (d.openAnim - dt * 2.2f).coerceAtLeast(0f)
            }
        }
        for (it in interactables) {
            if (it.activeTimer > 0f) it.activeTimer = (it.activeTimer - dt).coerceAtLeast(0f)
            if (it.cooldownTimer > 0f) it.cooldownTimer = (it.cooldownTimer - dt).coerceAtLeast(0f)
        }
    }

    fun currentZoneName(px: Float, py: Float): String {
        for (z in zones) {
            if (px >= z.x && px <= z.x + z.w && py >= z.y && py <= z.y + z.h) {
                return z.name
            }
        }
        return mapId.title
    }

    /**
     * Resolves a circle against arena outer boundaries, solid walls/pillars, and closed laser doors.
     */
    fun resolveCircleWalls(pos: Vec2, radius: Float): Boolean {
        var hit = Collisions.clampToArena(pos, radius + 6f, width, height)
        for (i in 0 until walls.size) {
            val w = walls[i]
            if (Collisions.resolveCircleRect(pos, radius, w.x, w.y, w.w, w.h)) {
                hit = true
            }
        }
        for (i in 0 until doors.size) {
            val d = doors[i]
            if (!d.isOpen && Collisions.resolveCircleRect(pos, radius, d.x, d.y, d.w, d.h)) {
                hit = true
            }
        }
        return hit
    }

    /**
     * Checks whether a bullet movement segment hits any solid wall or closed door.
     * Returns 0 = no hit, 1 = vertical face (reflect X), 2 = horizontal face (reflect Y).
     */
    fun segmentHitsWallAxis(x1: Float, y1: Float, x2: Float, y2: Float, pad: Float = 4f): Int {
        for (i in 0 until walls.size) {
            val w = walls[i]
            val axis = Collisions.segmentIntersectsRectAxis(x1, y1, x2, y2, w.x, w.y, w.w, w.h, pad)
            if (axis != 0) return axis
        }
        for (i in 0 until doors.size) {
            val d = doors[i]
            if (!d.isOpen) {
                val axis = Collisions.segmentIntersectsRectAxis(x1, y1, x2, y2, d.x, d.y, d.w, d.h, pad)
                if (axis != 0) return axis
            }
        }
        return 0
    }

    private val probe = Vec2()

    fun pickSpawnPoint(px: Float, py: Float, rng: Random, radius: Float = 22f,
                       previous: SpawnPoint? = null): SpawnPoint? {
        var best: SpawnPoint? = null
        var rank = -1
        var count = 0
        for (sp in spawnPoints) {
            if (!isZoneUnlocked(sp.zoneId)) continue
            val distance = Vec2.distSq(px, py, sp.x, sp.y)
            if (distance < 300f * 300f || resolveCircleWalls(probe.set(sp.x, sp.y), radius)) continue
            val priority = (if (sp !== previous) 2 else 0) + (if (distance <= 1500f * 1500f) 1 else 0)
            if (priority < rank) continue
            if (priority > rank) {
                count = 0
                rank = priority
            }
            if (rng.nextInt(++count) == 0) best = sp
        }
        return best
    }

    fun findNearestAction(
        px: Float,
        py: Float,
        essence: Int
    ): NearbyAction? {
        var bestDist = 138f
        var best: NearbyAction? = null

        // Check closed doors
        for (d in doors) {
            if (d.isOpen) continue
            val dist = hypot(px - d.centerX, py - d.centerY)
            val reach = maxOf(d.w, d.h) * 0.5f + 78f
            if (dist < reach && dist < bestDist + 40f) {
                bestDist = dist
                best = NearbyAction.Door(d, essence >= d.cost)
            }
        }

        // Check stations/interactables in unlocked zones
        for (st in interactables) {
            if (!isZoneUnlocked(st.zoneId)) continue
            val dist = hypot(px - st.x, py - st.y)
            if (dist > st.radius + 76f || dist >= bestDist) continue

            if (segmentHitsWallAxis(px, py, st.x, st.y, 0f) != 0) continue
            val action = describeStationAction(st, essence)
            if (action != null) {
                bestDist = dist
                best = action
            }
        }
        return best
    }

    private fun describeStationAction(
        st: MapInteractable,
        essence: Int
    ): NearbyAction.Station? {
        return when (st.kind) {
            InteractableKind.POWER_SWITCH -> {
                if (powerOn) return null
                NearbyAction.Station(
                    station = st,
                    label = "ACTIVAR ENERGÍA",
                    subLabel = "ENCIENDE VENTAJAS Y BANCO DE ARMAS",
                    cost = 0,
                    color = 0xFFFFEE22.toInt(),
                    available = true
                )
            }
            InteractableKind.MYSTERY_BOX -> {
                when (st.boxPhase) {
                    BoxPhase.IDLE -> NearbyAction.Station(
                        station = st,
                        label = "CAJÓN",
                        subLabel = "${st.cost} PTS • ARMA ALEATORIA",
                        cost = st.cost,
                        color = 0xFFFFB452.toInt(),
                        available = essence >= st.cost
                    )
                    BoxPhase.ROLLING -> NearbyAction.Station(
                        station = st,
                        label = "ABRIENDO CAJÓN...",
                        subLabel = st.boxDisplayWeapon.displayName,
                        cost = 0,
                        color = 0xFFFFB452.toInt(),
                        available = false
                    )
                    BoxPhase.READY -> NearbyAction.Station(
                        station = st,
                        label = "RECOGER ${st.boxResultWeapon.displayName}",
                        subLabel = "GRATIS • EQUIPA EL ARMA",
                        cost = 0,
                        color = st.boxResultWeapon.color,
                        available = true
                    )
                }
            }
            InteractableKind.SALVAGE, InteractableKind.CRYO, InteractableKind.BRAZIER -> {
                val status = when {
                    st.used -> "AGOTADO"
                    st.cooldownTimer > 0 -> "RECARGANDO"
                    st.kind == InteractableKind.SALVAGE -> "GRATIS • MUNICIÓN Y PLACA"
                    st.kind == InteractableKind.CRYO -> "450 PTS • CONGELA 4 S"
                    else -> "600 PTS • ONDA DE FUEGO"
                }
                NearbyAction.Station(st,st.label,status,st.cost,0xffffba55.toInt(),
                    !st.used && st.cooldownTimer <= 0f && essence >= st.cost)
            }
            InteractableKind.SUPPLY, InteractableKind.WORKBENCH, InteractableKind.PERK_MACHINE,
            InteractableKind.PACK_A_PUNCH, InteractableKind.WALL_WEAPON -> {
                val powered = !st.requiresPower || powerOn
                val name = if (st.perkType != null) "VENTAJAS" else st.label
                NearbyAction.Station(st, name, if (powered) "VER CATÁLOGO" else "REQUIERE ENERGÍA",
                    0, 0xFFFFB452.toInt(), powered)
            }
            InteractableKind.LASER_TRAP -> {
                if (st.requiresPower && !powerOn) {
                    NearbyAction.Station(st, st.label, "REQUIERE ENERGÍA", st.cost, 0xFFE7E2D3.toInt(), false)
                } else if (st.activeTimer > 0f) {
                    NearbyAction.Station(st, "${st.label} ACTIVA", "${String.format("%.1fs", st.activeTimer)}", 0, 0xFFE7E2D3.toInt(), false)
                } else if (st.cooldownTimer > 0f) {
                    NearbyAction.Station(st, "ENFRIANDO TRAMPA", "${String.format("%.0fs", st.cooldownTimer)}", 0, 0xFF6688AA.toInt(), false)
                } else {
                    NearbyAction.Station(st, "ACTIVAR ${st.label}", "${st.cost} PTS • FRÍE HORDAS 10s", st.cost, 0xFFE7E2D3.toInt(), essence >= st.cost)
                }
            }
            InteractableKind.TELEPORTER -> {
                if (st.requiresPower && !powerOn) {
                    NearbyAction.Station(st, "PLATAFORMA", "REQUIERE ENERGÍA", st.cost, 0xFF33FFCC.toInt(), false)
                } else if (st.cooldownTimer > 0f) {
                    NearbyAction.Station(st, "RECARGANDO SALTO", "${String.format("%.0fs", st.cooldownTimer)}", 0, 0xFF6688AA.toInt(), false)
                } else {
                    NearbyAction.Station(st, "TRANSFERIR", "${st.cost} PTS • SALTO + ONDA EMP", st.cost, 0xFF33FFCC.toInt(), essence >= st.cost)
                }
            }
        }
    }
}
