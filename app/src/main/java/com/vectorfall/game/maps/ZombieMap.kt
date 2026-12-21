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
    val gridCols: Int,
    val gridRows: Int,
    val primaryColor: Int,
    val accentColor: Int,
    val gridBaseColor: Int,
    val gridStressColor: Int,
    val bgColor: Int,
    val musicTheme: Int
) {
    BUNKER_NEON(
        title = "BUNKER NEÓN",
        subtitle = "Estación de contención con 4 alas, Caja Misteriosa y Reactor",
        difficulty = "CLÁSICO",
        width = 3200f,
        height = 1920f,
        gridCols = 44,
        gridRows = 27,
        primaryColor = 0xFF00F0FF.toInt(),
        accentColor = 0xFFFF2A85.toInt(),
        gridBaseColor = 0x481A54A5,
        gridStressColor = 0xB000EBFF.toInt(),
        bgColor = 0xFF05070E.toInt(),
        musicTheme = 0
    ),
    HYPERION_LABYRINTH(
        title = "NÚCLEO HYPERION",
        subtitle = "Complejo industrial con anillo táctico y teletransportador",
        difficulty = "TÁCTICO",
        width = 3400f,
        height = 2040f,
        gridCols = 46,
        gridRows = 28,
        primaryColor = 0xFF44FFCC.toInt(),
        accentColor = 0xFFFFAA22.toInt(),
        gridBaseColor = 0x4814665A,
        gridStressColor = 0xB0FFBB33.toInt(),
        bgColor = 0xFF040A0D.toInt(),
        musicTheme = 1
    ),
    VECTOR_CATACOMBS(
        title = "CATACUMBAS VECTOR",
        subtitle = "Fosa abisal de pasillos estrechos, doble trampa y alto riesgo",
        difficulty = "EXTREMO",
        width = 3600f,
        height = 2160f,
        gridCols = 48,
        gridRows = 29,
        primaryColor = 0xFFFF3366.toInt(),
        accentColor = 0xFF39FF14.toInt(),
        gridBaseColor = 0x4866142A,
        gridStressColor = 0xB0FF3366.toInt(),
        bgColor = 0xFF0A0408.toInt(),
        musicTheme = 2
    )
}

data class WallRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val isPillar: Boolean = false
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
    TELEPORTER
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
 * Pure simulation state for a multi-zone Call of Duty Zombies-style neon map.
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

        when (id) {
            MapId.BUNKER_NEON -> buildBunkerNeon()
            MapId.HYPERION_LABYRINTH -> buildHyperionLabyrinth()
            MapId.VECTOR_CATACOMBS -> buildVectorCatacombs()
        }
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

    fun pickSpawnPoint(px: Float, py: Float, rng: Random): SpawnPoint {
        var bestCount = 0
        // First try unlocked spawn points at comfortable distance (320..1450px)
        val ideal = ArrayList<SpawnPoint>(spawnPoints.size)
        val fallback = ArrayList<SpawnPoint>(spawnPoints.size)
        for (sp in spawnPoints) {
            if (!isZoneUnlocked(sp.zoneId)) continue
            val dSq = Vec2.distSq(px, py, sp.x, sp.y)
            if (dSq >= 300f * 300f && dSq <= 1500f * 1500f) {
                ideal.add(sp)
                bestCount++
            }
            if (dSq >= 220f * 220f) {
                fallback.add(sp)
            }
        }
        if (bestCount > 0) return ideal[rng.nextInt(bestCount)]
        if (fallback.isNotEmpty()) return fallback[rng.nextInt(fallback.size)]
        return spawnPoints.firstOrNull { isZoneUnlocked(it.zoneId) } ?: SpawnPoint(width * 0.5f, height * 0.5f, 0)
    }

    fun findNearestAction(
        px: Float,
        py: Float,
        essence: Int,
        ownedPerks: BooleanArray,
        activeWeaponPap: Boolean,
        activeWeaponId: WeaponId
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

            val action = describeStationAction(st, essence, ownedPerks, activeWeaponPap, activeWeaponId)
            if (action != null) {
                bestDist = dist
                best = action
            }
        }
        return best
    }

    private fun describeStationAction(
        st: MapInteractable,
        essence: Int,
        ownedPerks: BooleanArray,
        activeWeaponPap: Boolean,
        activeWeaponId: WeaponId
    ): NearbyAction.Station? {
        return when (st.kind) {
            InteractableKind.POWER_SWITCH -> {
                if (powerOn) return null
                NearbyAction.Station(
                    station = st,
                    label = "ACTIVAR ENERGÍA",
                    subLabel = "ENCIENDE PERKS Y PACK-A-PUNCH",
                    cost = 0,
                    color = 0xFFFFEE22.toInt(),
                    available = true
                )
            }
            InteractableKind.MYSTERY_BOX -> {
                when (st.boxPhase) {
                    BoxPhase.IDLE -> NearbyAction.Station(
                        station = st,
                        label = "CAJA MISTERIOSA",
                        subLabel = "${st.cost} PTS • ARMA ALEATORIA",
                        cost = st.cost,
                        color = 0xFFFFD500.toInt(),
                        available = essence >= st.cost
                    )
                    BoxPhase.ROLLING -> NearbyAction.Station(
                        station = st,
                        label = "GIRANDO CAJA...",
                        subLabel = st.boxDisplayWeapon.displayName,
                        cost = 0,
                        color = 0xFFFFD500.toInt(),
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
            InteractableKind.PACK_A_PUNCH -> {
                if (st.requiresPower && !powerOn) {
                    NearbyAction.Station(st, "PACK-A-PUNCH", "REQUIERE ENERGÍA", st.cost, 0xFFAA44FF.toInt(), false)
                } else if (activeWeaponPap) {
                    NearbyAction.Station(st, "ARMA YA OVERCLOCK", "CAMBIA DE ARMA PARA MEJORAR", 0, 0xFFAA44FF.toInt(), false)
                } else {
                    NearbyAction.Station(
                        st,
                        "PACK-A-PUNCH: ${activeWeaponId.papName}",
                        "${st.cost} PTS • +85% DAÑO Y OVERCLOCK",
                        st.cost,
                        0xFFCC44FF.toInt(),
                        essence >= st.cost
                    )
                }
            }
            InteractableKind.PERK_MACHINE -> {
                val perk = st.perkType ?: return null
                if (ownedPerks[perk.ordinal]) {
                    NearbyAction.Station(st, "${perk.title} ACTIVO", "YA EQUIPADO", 0, perk.color, false)
                } else if (st.requiresPower && !powerOn) {
                    NearbyAction.Station(st, perk.title, "REQUIERE ENERGÍA", perk.cost, perk.color, false)
                } else {
                    NearbyAction.Station(
                        st,
                        "COMPRAR ${perk.title}",
                        "${perk.cost} PTS • ${perk.description}",
                        perk.cost,
                        perk.color,
                        essence >= perk.cost
                    )
                }
            }
            InteractableKind.WALL_WEAPON -> {
                val w = st.weaponId ?: return null
                NearbyAction.Station(
                    st,
                    "COMPRAR ${w.displayName}",
                    "${st.cost} PTS • ${w.category}",
                    st.cost,
                    w.color,
                    essence >= st.cost
                )
            }
            InteractableKind.LASER_TRAP -> {
                if (st.requiresPower && !powerOn) {
                    NearbyAction.Station(st, st.label, "REQUIERE ENERGÍA", st.cost, 0xFF00F0FF.toInt(), false)
                } else if (st.activeTimer > 0f) {
                    NearbyAction.Station(st, "${st.label} ACTIVA", "${String.format("%.1fs", st.activeTimer)}", 0, 0xFF00F0FF.toInt(), false)
                } else if (st.cooldownTimer > 0f) {
                    NearbyAction.Station(st, "ENFRIANDO TRAMPA", "${String.format("%.0fs", st.cooldownTimer)}", 0, 0xFF6688AA.toInt(), false)
                } else {
                    NearbyAction.Station(st, "ACTIVAR ${st.label}", "${st.cost} PTS • FRÍE HORDAS 10s", st.cost, 0xFF00F0FF.toInt(), essence >= st.cost)
                }
            }
            InteractableKind.TELEPORTER -> {
                if (st.requiresPower && !powerOn) {
                    NearbyAction.Station(st, "TELETRANSPORTADOR", "REQUIERE ENERGÍA", st.cost, 0xFF33FFCC.toInt(), false)
                } else if (st.cooldownTimer > 0f) {
                    NearbyAction.Station(st, "RECARGANDO SALTO", "${String.format("%.0fs", st.cooldownTimer)}", 0, 0xFF6688AA.toInt(), false)
                } else {
                    NearbyAction.Station(st, "TELETRANSPORTAR", "${st.cost} PTS • SALTO + ONDA EMP", st.cost, 0xFF33FFCC.toInt(), essence >= st.cost)
                }
            }
        }
    }

    // =========================================================================
    // MAP 1: BUNKER NEÓN (3200 x 1920) — 4 interconnected wings
    //   Zone 0 (Left-Center): Hangar de Contención (Spawn)
    //   Zone 1 (Top-Right):   Armería & Laboratorio (Mystery Box + Jugger-Core + Trap)
    //   Zone 2 (Bottom-Right): Reactor de Plasma (Pack-a-Punch + Double-Pulse)
    //   Zone 3 (Far-Right):   Bóveda de Datos (Power Switch + Stamin-Drive + Open Kiting Hall)
    // =========================================================================
    private fun buildBunkerNeon() {
        playerSpawn.set(620f, 960f)

        zones.add(ZoneInfo(0, "HANGAR DE CONTENCIÓN", 0f, 0f, 1280f, 1920f))
        zones.add(ZoneInfo(1, "ARMERÍA NORTE", 1280f, 0f, 1080f, 960f))
        zones.add(ZoneInfo(2, "REACTOR DE PLASMA", 1280f, 960f, 1080f, 960f))
        zones.add(ZoneInfo(3, "BÓVEDA DE ENERGÍA", 2360f, 0f, 840f, 1920f))

        val t = 44f
        // Vertical partition between Zone 0 and Zones 1/2 (x = 1260), with 2 doorways (North y=360..600, South y=1320..1560)
        walls.add(WallRect(1260f, 0f, t, 360f))
        walls.add(WallRect(1260f, 600f, t, 720f))
        walls.add(WallRect(1260f, 1560f, t, 360f))

        // Horizontal partition between Zone 1 (North) and Zone 2 (South) (y = 940), with center doorway x=1700..1940
        walls.add(WallRect(1260f, 940f, 440f, t))
        walls.add(WallRect(1940f, 940f, 440f, t))

        // Vertical partition between Zones 1/2 and Zone 3 (x = 2340), with 2 doorways (North y=360..600, South y=1320..1560)
        walls.add(WallRect(2340f, 0f, t, 360f))
        walls.add(WallRect(2340f, 600f, t, 720f))
        walls.add(WallRect(2340f, 1560f, t, 360f))

        // Tactical kiting pillars inside rooms
        walls.add(WallRect(420f, 480f, 120f, 120f, isPillar = true))
        walls.add(WallRect(420f, 1320f, 120f, 120f, isPillar = true))
        walls.add(WallRect(880f, 900f, 110f, 120f, isPillar = true))
        walls.add(WallRect(1750f, 410f, 130f, 110f, isPillar = true))
        walls.add(WallRect(1750f, 1390f, 130f, 110f, isPillar = true))
        walls.add(WallRect(2720f, 880f, 140f, 160f, isPillar = true))

        // Buyable Laser Doors
        doors.add(DoorBarrier(0, 1260f, 360f, t, 240f, 750, 0, 1, "ARMERÍA NORTE"))
        doors.add(DoorBarrier(1, 1260f, 1320f, t, 240f, 1000, 0, 2, "REACTOR PLASMA"))
        doors.add(DoorBarrier(2, 1700f, 940f, 240f, t, 750, 1, 2, "COMPUERTA CENTRAL"))
        doors.add(DoorBarrier(3, 2340f, 360f, t, 240f, 1250, 1, 3, "BÓVEDA NORTE"))
        doors.add(DoorBarrier(4, 2340f, 1320f, t, 240f, 1250, 2, 3, "BÓVEDA SUR"))

        // Interactables
        var id = 0
        // Zone 0 (Spawn): Wall SMG, Wall Shotgun, Speed-Flux Perk (available immediately!)
        interactables.add(MapInteractable(id++, InteractableKind.WALL_WEAPON, 180f, 200f, 42f, 0, WeaponId.VORTEX_SMG.wallCost, "SUBFUSIL VORTEX", weaponId = WeaponId.VORTEX_SMG))
        interactables.add(MapInteractable(id++, InteractableKind.WALL_WEAPON, 180f, 1720f, 42f, 0, WeaponId.FRACTAL_SHOTGUN.wallCost, "ESCOPETA FRACTAL", weaponId = WeaponId.FRACTAL_SHOTGUN))
        interactables.add(MapInteractable(id++, InteractableKind.PERK_MACHINE, 1120f, 960f, 44f, 0, PerkType.SPEED_FLUX.cost, PerkType.SPEED_FLUX.title, requiresPower = false, perkType = PerkType.SPEED_FLUX))

        // Zone 1 (North Armory): Mystery Box, Jugger-Core Perk, Laser Trap on corridor
        interactables.add(MapInteractable(id++, InteractableKind.MYSTERY_BOX, 1815f, 150f, 54f, 1, 950, "CAJA MISTERIOSA"))
        interactables.add(MapInteractable(id++, InteractableKind.PERK_MACHINE, 2200f, 180f, 44f, 1, PerkType.JUGGER_CORE.cost, PerkType.JUGGER_CORE.title, requiresPower = true, perkType = PerkType.JUGGER_CORE))
        interactables.add(
            MapInteractable(
                id++, InteractableKind.LASER_TRAP, 1420f, 670f, 38f, 1, 500, "TRAMPA LÁSER",
                requiresPower = true,
                trapX = 1280f, trapY = 340f, trapW = 240f, trapH = 280f
            )
        )

        // Zone 2 (South Reactor): Pack-a-Punch, Double-Pulse Perk, Wall Railgun
        interactables.add(MapInteractable(id++, InteractableKind.PACK_A_PUNCH, 1815f, 1760f, 58f, 2, 3000, "PACK-A-PUNCH", requiresPower = true))
        interactables.add(MapInteractable(id++, InteractableKind.PERK_MACHINE, 1420f, 1760f, 44f, 2, PerkType.DOUBLE_PULSE.cost, PerkType.DOUBLE_PULSE.title, requiresPower = true, perkType = PerkType.DOUBLE_PULSE))
        interactables.add(MapInteractable(id++, InteractableKind.WALL_WEAPON, 2200f, 1140f, 42f, 2, WeaponId.HYPERION_RAILGUN.wallCost, "CAÑÓN RAILGUN", weaponId = WeaponId.HYPERION_RAILGUN))

        // Zone 3 (East Vault): Power Switch, Stamin-Drive Perk, Tesla Trap
        interactables.add(MapInteractable(id++, InteractableKind.POWER_SWITCH, 3030f, 960f, 54f, 3, 0, "INTERRUPTOR ENERGÍA"))
        interactables.add(MapInteractable(id++, InteractableKind.PERK_MACHINE, 2980f, 240f, 44f, 3, PerkType.STAMIN_DRIVE.cost, PerkType.STAMIN_DRIVE.title, requiresPower = true, perkType = PerkType.STAMIN_DRIVE))
        interactables.add(
            MapInteractable(
                id++, InteractableKind.LASER_TRAP, 2500f, 1220f, 38f, 3, 500, "ARCO TESLA",
                requiresPower = true,
                trapX = 2360f, trapY = 1290f, trapW = 260f, trapH = 300f
            )
        )

        // Breach Spawn Points per zone
        spawnPoints.addAll(
            listOf(
                SpawnPoint(140f, 520f, 0), SpawnPoint(140f, 1400f, 0),
                SpawnPoint(720f, 130f, 0), SpawnPoint(720f, 1790f, 0),
                SpawnPoint(1120f, 150f, 0), SpawnPoint(1120f, 1770f, 0),

                SpawnPoint(1500f, 130f, 1), SpawnPoint(2160f, 140f, 1),
                SpawnPoint(1500f, 820f, 1), SpawnPoint(2200f, 820f, 1),

                SpawnPoint(1500f, 1100f, 2), SpawnPoint(2180f, 1780f, 2),
                SpawnPoint(1500f, 1780f, 2), SpawnPoint(2200f, 1420f, 2),

                SpawnPoint(2560f, 150f, 3), SpawnPoint(3060f, 460f, 3),
                SpawnPoint(3060f, 1460f, 3), SpawnPoint(2560f, 1770f, 3)
            )
        )
    }

    // =========================================================================
    // MAP 2: NÚCLEO HYPERION (3400 x 2040) — Central reactor surrounded by 4 sectors + Teleporter
    // =========================================================================
    private fun buildHyperionLabyrinth() {
        playerSpawn.set(520f, 1020f)

        zones.add(ZoneInfo(0, "PLATAFORMA OESTE", 0f, 0f, 1040f, 2040f))
        zones.add(ZoneInfo(1, "PASARELA NORTE", 1040f, 0f, 1320f, 640f))
        zones.add(ZoneInfo(2, "PASARELA SUR", 1040f, 1400f, 1320f, 640f))
        zones.add(ZoneInfo(3, "CÁMARA DEL NÚCLEO", 1040f, 640f, 1320f, 760f))
        zones.add(ZoneInfo(4, "SECTOR TURBINA ESTE", 2360f, 0f, 1040f, 2040f))

        val t = 44f
        // West wall separating Zone 0 from 1/3/2
        walls.add(WallRect(1020f, 0f, t, 220f))
        walls.add(WallRect(1020f, 440f, t, 1160f))
        walls.add(WallRect(1020f, 1820f, t, 220f))

        // East wall separating 1/3/2 from Zone 4
        walls.add(WallRect(2340f, 0f, t, 220f))
        walls.add(WallRect(2340f, 440f, t, 1160f))
        walls.add(WallRect(2340f, 1820f, t, 220f))

        // North & South boundaries of Central Core (Zone 3)
        walls.add(WallRect(1020f, 620f, 540f, t))
        walls.add(WallRect(1840f, 620f, 544f, t))
        walls.add(WallRect(1020f, 1380f, 540f, t))
        walls.add(WallRect(1840f, 1380f, 544f, t))

        // Pillars for fluid kiting
        walls.add(WallRect(460f, 540f, 130f, 110f, isPillar = true))
        walls.add(WallRect(460f, 1390f, 130f, 110f, isPillar = true))
        walls.add(WallRect(1640f, 960f, 120f, 120f, isPillar = true))
        walls.add(WallRect(2820f, 540f, 130f, 110f, isPillar = true))
        walls.add(WallRect(2820f, 1390f, 130f, 110f, isPillar = true))

        // Doors
        doors.add(DoorBarrier(0, 1020f, 220f, t, 220f, 750, 0, 1, "PASARELA NORTE"))
        doors.add(DoorBarrier(1, 1020f, 1600f, t, 220f, 750, 0, 2, "PASARELA SUR"))
        doors.add(DoorBarrier(2, 1560f, 620f, 280f, t, 1250, 1, 3, "NÚCLEO CENTRAL"))
        doors.add(DoorBarrier(3, 1560f, 1380f, 280f, t, 1250, 2, 3, "NÚCLEO SUR"))
        doors.add(DoorBarrier(4, 2340f, 220f, t, 220f, 1000, 1, 4, "TURBINA NORTE"))
        doors.add(DoorBarrier(5, 2340f, 1600f, t, 220f, 1000, 2, 4, "TURBINA SUR"))

        var id = 0
        // Zone 0: Spawn
        interactables.add(MapInteractable(id++, InteractableKind.WALL_WEAPON, 180f, 1020f, 42f, 0, WeaponId.VORTEX_SMG.wallCost, "SUBFUSIL VORTEX", weaponId = WeaponId.VORTEX_SMG))
        interactables.add(MapInteractable(id++, InteractableKind.PERK_MACHINE, 860f, 1020f, 44f, 0, PerkType.STAMIN_DRIVE.cost, PerkType.STAMIN_DRIVE.title, requiresPower = false, perkType = PerkType.STAMIN_DRIVE))

        // Zone 1: North
        interactables.add(MapInteractable(id++, InteractableKind.MYSTERY_BOX, 1700f, 150f, 54f, 1, 950, "CAJA MISTERIOSA"))
        interactables.add(MapInteractable(id++, InteractableKind.WALL_WEAPON, 1240f, 160f, 42f, 1, WeaponId.FRACTAL_SHOTGUN.wallCost, "ESCOPETA FRACTAL", weaponId = WeaponId.FRACTAL_SHOTGUN))

        // Zone 2: South
        interactables.add(MapInteractable(id++, InteractableKind.PERK_MACHINE, 1240f, 1870f, 44f, 2, PerkType.JUGGER_CORE.cost, PerkType.JUGGER_CORE.title, requiresPower = true, perkType = PerkType.JUGGER_CORE))
        interactables.add(MapInteractable(id++, InteractableKind.WALL_WEAPON, 2140f, 1870f, 42f, 2, WeaponId.PLASMA_LAUNCHER.wallCost, "LANZAPLASMA", weaponId = WeaponId.PLASMA_LAUNCHER))

        // Zone 3: Central Core (Pack-a-Punch + Double-Pulse + Teleporter back to West!)
        interactables.add(MapInteractable(id++, InteractableKind.PACK_A_PUNCH, 1230f, 1020f, 58f, 3, 3000, "PACK-A-PUNCH", requiresPower = true))
        interactables.add(MapInteractable(id++, InteractableKind.PERK_MACHINE, 2160f, 1020f, 44f, 3, PerkType.DOUBLE_PULSE.cost, PerkType.DOUBLE_PULSE.title, requiresPower = true, perkType = PerkType.DOUBLE_PULSE))
        interactables.add(
            MapInteractable(
                id++, InteractableKind.TELEPORTER, 1700f, 780f, 48f, 3, 500, "TELEPORT OESTE",
                requiresPower = true, destX = 520f, destY = 1020f
            )
        )

        // Zone 4: East Turbine (Power Switch + Speed-Flux + Laser Trap + Teleporter to Core)
        interactables.add(MapInteractable(id++, InteractableKind.POWER_SWITCH, 3220f, 1020f, 54f, 4, 0, "INTERRUPTOR ENERGÍA"))
        interactables.add(MapInteractable(id++, InteractableKind.PERK_MACHINE, 2560f, 1020f, 44f, 4, PerkType.SPEED_FLUX.cost, PerkType.SPEED_FLUX.title, requiresPower = true, perkType = PerkType.SPEED_FLUX))
        interactables.add(
            MapInteractable(
                id++, InteractableKind.LASER_TRAP, 2520f, 470f, 38f, 4, 500, "BARRERA TESLA",
                requiresPower = true, trapX = 2380f, trapY = 180f, trapW = 280f, trapH = 300f
            )
        )
        interactables.add(
            MapInteractable(
                id++, InteractableKind.TELEPORTER, 3140f, 300f, 48f, 4, 500, "TELEPORT OESTE",
                requiresPower = true, destX = 520f, destY = 1020f
            )
        )

        spawnPoints.addAll(
            listOf(
                SpawnPoint(160f, 240f, 0), SpawnPoint(160f, 1800f, 0),
                SpawnPoint(840f, 160f, 0), SpawnPoint(840f, 1880f, 0),

                SpawnPoint(1400f, 130f, 1), SpawnPoint(2100f, 130f, 1), SpawnPoint(2150f, 500f, 1),
                SpawnPoint(1400f, 1900f, 2), SpawnPoint(2100f, 1900f, 2), SpawnPoint(2150f, 1520f, 2),

                SpawnPoint(1180f, 760f, 3), SpawnPoint(2200f, 760f, 3),
                SpawnPoint(1180f, 1280f, 3), SpawnPoint(2200f, 1280f, 3),

                SpawnPoint(2600f, 160f, 4), SpawnPoint(3240f, 560f, 4),
                SpawnPoint(3240f, 1480f, 4), SpawnPoint(2600f, 1880f, 4)
            )
        )
    }

    // =========================================================================
    // MAP 3: CATACUMBAS VECTOR (3600 x 2160) — Intense Abyssal Crypt with 5 Chambers
    // =========================================================================
    private fun buildVectorCatacombs() {
        playerSpawn.set(1800f, 1080f)

        zones.add(ZoneInfo(0, "CRIPTA CENTRAL", 1180f, 640f, 1240f, 880f))
        zones.add(ZoneInfo(1, "ALA ABISAL OESTE", 0f, 0f, 1180f, 2160f))
        zones.add(ZoneInfo(2, "ALA ABISAL ESTE", 2420f, 0f, 1180f, 2160f))
        zones.add(ZoneInfo(3, "SANTUARIO NORTE", 1180f, 0f, 1240f, 640f))
        zones.add(ZoneInfo(4, "FORJA SUBTERRÁNEA", 1180f, 1520f, 1240f, 640f))

        val t = 46f
        // Central Crypt walls with 4 directional gateways (N, S, W, E)
        // North wall (y = 620)
        walls.add(WallRect(1160f, 620f, 520f, t))
        walls.add(WallRect(1920f, 620f, 520f, t))
        // South wall (y = 1500)
        walls.add(WallRect(1160f, 1500f, 520f, t))
        walls.add(WallRect(1920f, 1500f, 520f, t))
        // West wall (x = 1160)
        walls.add(WallRect(1160f, 0f, t, 960f))
        walls.add(WallRect(1160f, 1200f, t, 960f))
        // East wall (x = 2400)
        walls.add(WallRect(2400f, 0f, t, 960f))
        walls.add(WallRect(2400f, 1200f, t, 960f))

        // Crypt columns
        walls.add(WallRect(1460f, 880f, 100f, 100f, isPillar = true))
        walls.add(WallRect(2040f, 880f, 100f, 100f, isPillar = true))
        walls.add(WallRect(1460f, 1200f, 100f, 100f, isPillar = true))
        walls.add(WallRect(2040f, 1200f, 100f, 100f, isPillar = true))

        // Outer wing pillars
        walls.add(WallRect(500f, 460f, 150f, 150f, isPillar = true))
        walls.add(WallRect(500f, 1540f, 150f, 150f, isPillar = true))
        walls.add(WallRect(2950f, 460f, 150f, 150f, isPillar = true))
        walls.add(WallRect(2950f, 1540f, 150f, 150f, isPillar = true))

        // 4 Central Doors
        doors.add(DoorBarrier(0, 1160f, 960f, t, 240f, 1000, 0, 1, "ALA OESTE"))
        doors.add(DoorBarrier(1, 2400f, 960f, t, 240f, 1000, 0, 2, "ALA ESTE"))
        doors.add(DoorBarrier(2, 1680f, 620f, 240f, t, 1250, 0, 3, "SANTUARIO NORTE"))
        doors.add(DoorBarrier(3, 1680f, 1500f, 240f, t, 1500, 0, 4, "FORJA PACK-A-PUNCH"))

        var id = 0
        // Zone 0: Central Crypt Spawn
        interactables.add(MapInteractable(id++, InteractableKind.WALL_WEAPON, 1340f, 750f, 42f, 0, WeaponId.FRACTAL_SHOTGUN.wallCost, "ESCOPETA FRACTAL", weaponId = WeaponId.FRACTAL_SHOTGUN))
        interactables.add(MapInteractable(id++, InteractableKind.WALL_WEAPON, 2260f, 1390f, 42f, 0, WeaponId.VORTEX_SMG.wallCost, "SUBFUSIL VORTEX", weaponId = WeaponId.VORTEX_SMG))

        // Zone 1: West Wing (Power Switch + Jugger-Core + Trap)
        interactables.add(MapInteractable(id++, InteractableKind.POWER_SWITCH, 190f, 1080f, 54f, 1, 0, "INTERRUPTOR ENERGÍA"))
        interactables.add(MapInteractable(id++, InteractableKind.PERK_MACHINE, 240f, 260f, 44f, 1, PerkType.JUGGER_CORE.cost, PerkType.JUGGER_CORE.title, requiresPower = true, perkType = PerkType.JUGGER_CORE))
        interactables.add(
            MapInteractable(
                id++, InteractableKind.LASER_TRAP, 980f, 820f, 38f, 1, 500, "ARCO ABISAL",
                requiresPower = true, trapX = 880f, trapY = 930f, trapW = 260f, trapH = 300f
            )
        )

        // Zone 2: East Wing (Mystery Box + Speed-Flux + Trap)
        interactables.add(MapInteractable(id++, InteractableKind.MYSTERY_BOX, 3400f, 1080f, 54f, 2, 950, "CAJA MISTERIOSA"))
        interactables.add(MapInteractable(id++, InteractableKind.PERK_MACHINE, 3340f, 1900f, 44f, 2, PerkType.SPEED_FLUX.cost, PerkType.SPEED_FLUX.title, requiresPower = true, perkType = PerkType.SPEED_FLUX))
        interactables.add(
            MapInteractable(
                id++, InteractableKind.LASER_TRAP, 2600f, 820f, 38f, 2, 500, "TRAMPA CARMESÍ",
                requiresPower = true, trapX = 2460f, trapY = 930f, trapW = 260f, trapH = 300f
            )
        )

        // Zone 3: North Sanctuary (Double-Pulse + Stamin-Drive + Railgun)
        interactables.add(MapInteractable(id++, InteractableKind.PERK_MACHINE, 1380f, 170f, 44f, 3, PerkType.DOUBLE_PULSE.cost, PerkType.DOUBLE_PULSE.title, requiresPower = true, perkType = PerkType.DOUBLE_PULSE))
        interactables.add(MapInteractable(id++, InteractableKind.PERK_MACHINE, 2220f, 170f, 44f, 3, PerkType.STAMIN_DRIVE.cost, PerkType.STAMIN_DRIVE.title, requiresPower = true, perkType = PerkType.STAMIN_DRIVE))
        interactables.add(MapInteractable(id++, InteractableKind.WALL_WEAPON, 1800f, 140f, 42f, 3, WeaponId.HYPERION_RAILGUN.wallCost, "CAÑÓN RAILGUN", weaponId = WeaponId.HYPERION_RAILGUN))

        // Zone 4: South Forge (Pack-a-Punch + Teleporter back to Crypt + Plasma Launcher)
        interactables.add(MapInteractable(id++, InteractableKind.PACK_A_PUNCH, 1800f, 1960f, 58f, 4, 3000, "PACK-A-PUNCH", requiresPower = true))
        interactables.add(MapInteractable(id++, InteractableKind.WALL_WEAPON, 1360f, 1960f, 42f, 4, WeaponId.PLASMA_LAUNCHER.wallCost, "LANZAPLASMA", weaponId = WeaponId.PLASMA_LAUNCHER))
        interactables.add(
            MapInteractable(
                id++, InteractableKind.TELEPORTER, 2240f, 1960f, 48f, 4, 500, "TELEPORT CRIPTA",
                requiresPower = true, destX = 1800f, destY = 1080f
            )
        )

        spawnPoints.addAll(
            listOf(
                SpawnPoint(1300f, 1080f, 0), SpawnPoint(2300f, 1080f, 0),
                SpawnPoint(1800f, 740f, 0), SpawnPoint(1800f, 1420f, 0),

                SpawnPoint(180f, 520f, 1), SpawnPoint(180f, 1680f, 1),
                SpawnPoint(960f, 180f, 1), SpawnPoint(960f, 1960f, 1),

                SpawnPoint(3420f, 520f, 2), SpawnPoint(3420f, 1680f, 2),
                SpawnPoint(2640f, 180f, 2), SpawnPoint(2640f, 1960f, 2),

                SpawnPoint(1320f, 440f, 3), SpawnPoint(2280f, 440f, 3),
                SpawnPoint(1320f, 1740f, 4), SpawnPoint(2280f, 1740f, 4)
            )
        )
    }
}
