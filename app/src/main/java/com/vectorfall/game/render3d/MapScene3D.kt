package com.vectorfall.game.render3d

import com.vectorfall.game.entities.EnemyType
import com.vectorfall.game.entities.PickupType
import com.vectorfall.game.maps.InteractableKind
import com.vectorfall.game.maps.MapId
import com.vectorfall.game.maps.ZombieMapState
import com.vectorfall.game.weapons.WeaponId

/**
 * Pure Kotlin mapping between game simulation types and procedural Blender GLB models.
 * Also precomputes static cell floor tiles and wall/void segments whenever a map loads.
 */
object MapScene3D {
    class FloorCell(
        val x3d: Float,
        val z3d: Float,
        val simX: Float,
        val simY: Float,
        val zoneId: Int,
        val model: String,
        val yawDeg: Float
    )

    class WallSegment(
        val x3d: Float,
        val z3d: Float,
        val simX: Float,
        val simY: Float,
        val yawDeg: Float,
        val model: String,
        val scaleX: Float,
        val scaleZ: Float,
        val isCover: Boolean
    )

    class VoidCell(
        val x3d: Float,
        val z3d: Float,
        val simX: Float,
        val simY: Float,
        val model: String
    )

    class BuiltMap(
        val mapId: MapId,
        val floors: Array<FloorCell>,
        val walls: Array<WallSegment>,
        val voids: Array<VoidCell>
    )

    fun floorModel(mapId: MapId, col: Int, row: Int): Pair<String, Float> {
        val prefix = mapPrefix(mapId)
        val lane = when (mapId) {
            MapId.BUNKER_NEON -> (col % 4 == 1) || (row == 4 && col % 2 == 0)
            MapId.HYPERION_LABYRINTH -> (col in 6..7) || (row == 4) || (row == 1) || (row == 8)
            MapId.VECTOR_CATACOMBS -> (col == 7) || (row == 6)
        }
        val yaw = when {
            !lane -> if ((col + row) % 2 == 0) 0f else 90f
            mapId == MapId.BUNKER_NEON -> if (row == 4) 90f else 0f
            mapId == MapId.HYPERION_LABYRINTH -> if (row in listOf(1, 4, 8) && col !in 6..7) 90f else 0f
            else -> if (row == 6 && col != 7) 90f else 0f
        }
        return (if (lane) "${prefix}_cell_b" else "${prefix}_cell_a") to yaw
    }

    fun mapPrefix(mapId: MapId): String = when (mapId) {
        MapId.BUNKER_NEON -> "bunker"
        MapId.HYPERION_LABYRINTH -> "helix"
        MapId.VECTOR_CATACOMBS -> "osario"
    }

    fun wallModel(mapId: MapId): String = "${mapPrefix(mapId)}_wall_long"
    fun gateModel(mapId: MapId): String = "${mapPrefix(mapId)}_gate_full"
    fun voidModel(mapId: MapId): String = "${mapPrefix(mapId)}_void"
    fun ventModel(mapId: MapId): String = "${mapPrefix(mapId)}_vent"

    fun coverModel(mapId: MapId, art: Int): String = when (mapId) {
        MapId.BUNKER_NEON -> if (art == 8) "bunker_vehicle" else "bunker_cover"
        MapId.HYPERION_LABYRINTH -> if (art == 10) "helix_capsule" else "helix_console"
        MapId.VECTOR_CATACOMBS -> when (art) {
            12 -> "osario_sarcophagus"
            13 -> "osario_statue"
            else -> "osario_ossuary"
        }
    }

    fun stationModel(kind: InteractableKind): String = when (kind) {
        InteractableKind.POWER_SWITCH -> "station_power"
        InteractableKind.SUPPLY -> "station_supply"
        InteractableKind.WORKBENCH -> "station_workbench"
        InteractableKind.PACK_A_PUNCH -> "station_pap"
        InteractableKind.PERK_MACHINE -> "station_perk"
        InteractableKind.MYSTERY_BOX -> "station_box"
        InteractableKind.WALL_WEAPON -> "station_wallgun"
        InteractableKind.LASER_TRAP -> "station_trap"
        InteractableKind.TELEPORTER -> "station_teleporter"
        InteractableKind.SALVAGE -> "station_salvage"
        InteractableKind.CRYO -> "helix_purge"
        InteractableKind.BRAZIER -> "station_brazier"
    }

    fun weaponModel(id: WeaponId, needsKnife: Boolean = false): String {
        if (needsKnife) return "wpn_knife"
        return when (id) {
            WeaponId.PULSE_PISTOL -> "wpn_pistol"
            WeaponId.VORTEX_SMG -> "wpn_smg"
            WeaponId.FRACTAL_SHOTGUN -> "wpn_shotgun"
            WeaponId.HYPERION_RAILGUN -> "wpn_railgun"
            WeaponId.PLASMA_LAUNCHER -> "wpn_launcher"
            WeaponId.TESLA_ARC -> "wpn_tesla"
            WeaponId.RAY_VECTOR -> "wpn_ray"
        }
    }

    fun enemyModel(mapId: MapId, type: EnemyType, bossVariant: Int, isHellhound: Boolean): String = when (type) {
        EnemyType.CHASER -> when {
            isHellhound -> "enemy_hound"
            mapId == MapId.BUNKER_NEON -> "zombie"
            mapId == MapId.HYPERION_LABYRINTH -> "helix_zombie"
            else -> "enemy_crypt_zombie"
        }
        EnemyType.WANDERER -> "enemy_wanderer"
        EnemyType.SPLITTER -> "enemy_splitter"
        EnemyType.CHARGER -> "enemy_hound"
        EnemyType.ORBITER -> "enemy_orbiter"
        EnemyType.BOMBER -> "enemy_bomber"
        EnemyType.MINI_CHASER -> "enemy_parasite"
        EnemyType.BRUTE -> "enemy_brute"
        EnemyType.PHANTOM -> "enemy_phantom"
        EnemyType.BOSS -> when (bossVariant % 3) {
            0 -> "boss_verdugo"
            1 -> "boss_portador"
            else -> "boss_coronel"
        }
    }

    fun enemyScale(type: EnemyType, isHellhound: Boolean): Float = when (type) {
        EnemyType.BOSS -> 1.48f
        EnemyType.BRUTE -> 1.18f
        EnemyType.MINI_CHASER -> 0.92f
        EnemyType.CHARGER -> 1.05f
        EnemyType.CHASER -> if (isHellhound) 1.02f else 0.96f
        else -> 0.98f
    }

    fun pickupModel(type: PickupType): String = when (type) {
        PickupType.AMMO -> "pickup_ammo"
        PickupType.REPAIR_KIT -> "pickup_medkit"
        PickupType.SHIELD_ORB -> "pickup_plate"
        PickupType.BOMB_CHARGE -> "pickup_grenade"
        PickupType.RAPID_FIRE,
        PickupType.OVERDRIVE,
        PickupType.INSTA_KILL,
        PickupType.DOUBLE_POINTS,
        PickupType.NUKE,
        PickupType.MAX_CHARGE -> "pickup_drop"
    }

    /** Returns every GLB model key required to render all 3 full maps and gameplay entities. */
    fun requiredModels(): Set<String> = linkedSetOf(
        // Operator + reused lab assets
        "ceniza", "zombie", "helix_zombie", "helix_capsule", "helix_console", "helix_purge",
        // Map cells, walls, gates, voids, vents & covers
        "bunker_cell_a", "bunker_cell_b", "bunker_wall_long", "bunker_gate_full", "bunker_void",
        "bunker_vehicle", "bunker_cover", "bunker_vent",
        "helix_cell_a", "helix_cell_b", "helix_wall_long", "helix_gate_full", "helix_void", "helix_vent",
        "osario_cell_a", "osario_cell_b", "osario_wall_long", "osario_gate_full", "osario_void",
        "osario_sarcophagus", "osario_statue", "osario_ossuary", "osario_vent",
        // Stations
        "station_power", "station_supply", "station_workbench", "station_pap", "station_perk",
        "station_box", "station_wallgun", "station_trap", "station_teleporter", "station_salvage",
        "station_brazier",
        // Weapons & pickups
        "wpn_pistol", "wpn_smg", "wpn_shotgun", "wpn_railgun", "wpn_launcher", "wpn_tesla", "wpn_ray", "wpn_knife",
        "pickup_ammo", "pickup_medkit", "pickup_plate", "pickup_grenade", "pickup_drop", "prop_mine",
        // Enemies, bosses & elite marker
        "enemy_crypt_zombie", "enemy_wanderer", "enemy_splitter", "enemy_hound", "enemy_orbiter",
        "enemy_bomber", "enemy_parasite", "enemy_brute", "enemy_phantom",
        "boss_verdugo", "boss_portador", "boss_coronel", "elite_plate"
    )

    fun build(map: ZombieMapState): BuiltMap {
        val s = Camera3D.WORLD_TO_3D
        val cell = 320f
        val floors = ArrayList<FloorCell>()
        for (z in map.zones) {
            val row = (z.y / cell).toInt()
            val startCol = (z.x / cell).toInt()
            val endCol = ((z.x + z.w) / cell).toInt()
            for (col in startCol until endCol) {
                val (model, yaw) = floorModel(map.mapId, col, row)
                val cx = (col + 0.5f) * cell
                val cy = (row + 0.5f) * cell
                floors.add(FloorCell(cx * s, cy * s, cx, cy, z.id, model, yaw))
            }
        }

        val voids = ArrayList<VoidCell>()
        val walls = ArrayList<WallSegment>()
        val wModel = wallModel(map.mapId)
        val vModel = voidModel(map.mapId)

        for (w in map.walls) {
            if (w.void) {
                var x = w.x
                while (x < w.x + w.w - 1f) {
                    val cx = x + cell * 0.5f
                    val cy = w.y + cell * 0.5f
                    voids.add(VoidCell(cx * s, cy * s, cx, cy, vModel))
                    x += cell
                }
            } else if (w.isPillar) {
                val cx = w.x + w.w * 0.5f
                val cy = w.y + w.h * 0.5f
                val model = coverModel(map.mapId, w.art)
                val scale = (w.w / 140f).coerceIn(0.82f, 1.32f)
                val yaw = if ((cx.toInt() + cy.toInt()) % 2 == 0) 0f else 90f
                walls.add(WallSegment(cx * s, cy * s, cx, cy, yaw, model, scale, scale, true))
            } else {
                val cx = w.x + w.w * 0.5f
                val cy = w.y + w.h * 0.5f
                val vertical = w.h > w.w
                val length3d = (if (vertical) w.h else w.w) * s
                val thick3d = (if (vertical) w.w else w.h) * s
                walls.add(
                    WallSegment(
                        x3d = cx * s,
                        z3d = cy * s,
                        simX = cx,
                        simY = cy,
                        yawDeg = if (vertical) 90f else 0f,
                        model = wModel,
                        scaleX = length3d / 4f,
                        scaleZ = (thick3d / 0.50f).coerceIn(0.85f, 1.25f),
                        isCover = false
                    )
                )
            }
        }

        val maxCol = (map.width / cell).toInt()
        val maxRow = (map.height / cell).toInt()
        val playable = HashSet<Int>(floors.size * 2)
        for (f in floors) {
            val col = (f.simX / cell).toInt()
            val row = (f.simY / cell).toInt()
            playable.add(row * maxCol + col)
        }
        // Exterior perimeter walls along north, west, and east edges (south stays open for camera sightline).
        for (f in floors) {
            val col = (f.simX / cell).toInt()
            val row = (f.simY / cell).toInt()
            if (row == 0 || !playable.contains((row - 1) * maxCol + col)) {
                walls.add(WallSegment(f.x3d, f.z3d - 2.0f, f.simX, f.simY - cell * 0.5f, 0f, wModel, 1f, 1f, false))
            }
            if (col == 0 || !playable.contains(row * maxCol + (col - 1))) {
                walls.add(WallSegment(f.x3d - 2.0f, f.z3d, f.simX - cell * 0.5f, f.simY, 90f, wModel, 1f, 1f, false))
            }
            if (col == maxCol - 1 || !playable.contains(row * maxCol + (col + 1))) {
                walls.add(WallSegment(f.x3d + 2.0f, f.z3d, f.simX + cell * 0.5f, f.simY, 90f, wModel, 1f, 1f, false))
            }
        }

        return BuiltMap(map.mapId, floors.toTypedArray(), walls.toTypedArray(), voids.toTypedArray())
    }
}
