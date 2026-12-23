package com.vectorfall.game

import com.vectorfall.game.entities.EnemyType
import com.vectorfall.game.entities.PickupType
import com.vectorfall.game.maps.InteractableKind
import com.vectorfall.game.maps.MapId
import com.vectorfall.game.maps.ZombieMapState
import com.vectorfall.game.render3d.Camera3D
import com.vectorfall.game.render3d.GlbData
import com.vectorfall.game.render3d.MapScene3D
import com.vectorfall.game.render3d.Mesh3D
import com.vectorfall.game.weapons.WeaponId
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

class Render3DTest {
    private val repoRoot = File("..").canonicalFile
    private val manifestFile = File(repoRoot, "tools/blender/asset_manifest.json")

    private data class ManifestItem(val name: String, val kit: String, val path: String, val bytes: Int, val triangles: Int)

    private fun loadManifest(): List<ManifestItem> {
        val text = manifestFile.readText()
        val objRegex = Regex("""\{[^}]+\}""")
        val strField = { block: String, key: String ->
            Regex(""""$key"\s*:\s*"([^"]+)"""").find(block)?.groupValues?.get(1) ?: ""
        }
        val intField = { block: String, key: String ->
            Regex(""""$key"\s*:\s*(\d+)""").find(block)?.groupValues?.get(1)?.toInt() ?: -1
        }
        return objRegex.findAll(text).map { m ->
            val b = m.value
            ManifestItem(
                name = strField(b, "name"),
                kit = strField(b, "kit"),
                path = strField(b, "path"),
                bytes = intField(b, "bytes"),
                triangles = intField(b, "triangles")
            )
        }.toList()
    }

    @Test fun allManifestGlbsAndTexturesExistMatchCountsAndParseCleanly() {
        val items = loadManifest()
        assertTrue("Expected full asset kit (>= 60 models), found ${items.size}", items.size >= 60)

        for (item in items) {
            val file = File(repoRoot, item.path)
            assertTrue("Missing GLB: ${item.path}", file.exists())
            val raw = file.readBytes()
            assertEquals("Size mismatch for ${item.name}", item.bytes, raw.size)
            val parsed = GlbData.parse(raw)
            assertEquals("Triangle mismatch for ${item.name}", item.triangles, parsed.totalTriangles)
            assertTrue("Empty joints for ${item.name}", parsed.joints.isNotEmpty())

            if (item.kit !in listOf("bunker", "helix")) {
                assertTrue("Expected TEXCOORD_0 UVs in full-game GLB ${item.name}", parsed.hasTexCoords)
            }
            if (item.kit == "enemies" && item.name != "elite_plate" ||
                item.name == "ceniza" || item.name == "zombie" || item.name == "helix_zombie"
            ) {
                assertTrue(
                    "Missing Idle/Walk/Attack clips in ${item.name}: ${parsed.animationNames}",
                    parsed.animationNames.containsAll(listOf("Idle", "Walk", "Attack"))
                )
            }
        }

        // Verify PBR textures, Búnker decals, CC0 Kenney VFX atlas, and 3D UI atlases
        val requiredAssets = listOf(
            "app/src/main/assets/textures3d/bunker_floor_albedo.jpg",
            "app/src/main/assets/textures3d/bunker_floor_nrm.jpg",
            "app/src/main/assets/textures3d/bunker_wall_albedo.jpg",
            "app/src/main/assets/textures3d/bunker_wall_nrm.jpg",
            "app/src/main/assets/textures3d/bunker_metal_albedo.jpg",
            "app/src/main/assets/textures3d/bunker_metal_nrm.jpg",
            "app/src/main/assets/textures3d/bunker_decals.png",
            "app/src/main/assets/textures3d/vfx_atlas.png",
            "app/src/main/assets/ui_weapons_3d.png",
            "app/src/main/assets/ui_stations_3d.png"
        )
        for (rel in requiredAssets) {
            val f = File(repoRoot, rel)
            assertTrue("Missing required texture/UI asset: $rel", f.exists() && f.length() > 1000L)
        }
    }

    @Test fun mapSceneRequiredModelsAllExistInManifest() {
        val manifestNames = loadManifest().map { it.name }.toSet()
        val required = MapScene3D.requiredModels()
        val missing = required - manifestNames
        assertTrue("Missing required 3D models: $missing", missing.isEmpty())

        for (id in MapId.entries) {
            assertTrue(MapScene3D.wallModel(id) in required)
            assertTrue(MapScene3D.gateModel(id) in required)
            assertTrue(MapScene3D.voidModel(id) in required)
            assertTrue(MapScene3D.ventModel(id) in required)
            val state = ZombieMapState().apply { load(id) }
            val built = MapScene3D.build(state)
            assertTrue("No floors built for $id", built.floors.isNotEmpty())
            assertTrue("No walls built for $id", built.walls.isNotEmpty())
            assertTrue("No voids built for $id", built.voids.isNotEmpty())
            if (id == MapId.BUNKER_NEON) {
                assertTrue("Expected Búnker 17 environmental decals", built.decals.isNotEmpty())
            }
            for (f in built.floors) assertTrue(f.model in required)
            for (w in built.walls) assertTrue(w.model in required)
            for (v in built.voids) assertTrue(v.model in required)
        }

        for (kind in InteractableKind.entries) {
            assertTrue("Missing station for $kind", MapScene3D.stationModel(kind) in required)
        }
        for (w in WeaponId.entries) {
            assertTrue("Missing weapon for $w", MapScene3D.weaponModel(w) in required)
        }
        assertTrue(MapScene3D.weaponModel(WeaponId.PULSE_PISTOL, needsKnife = true) in required)
        for (pk in PickupType.entries) {
            assertTrue("Missing pickup for $pk", MapScene3D.pickupModel(pk) in required)
        }
        for (mapId in MapId.entries) {
            for (et in EnemyType.entries) {
                for (bv in 0..2) {
                    assertTrue(MapScene3D.enemyModel(mapId, et, bv, false) in required)
                    assertTrue(MapScene3D.enemyModel(mapId, et, bv, true) in required)
                }
            }
        }
    }

    @Test fun camera3DTacticalFramingClampingAndActorScaleAcrossAspects() {
        val cam = Camera3D()
        val out = FloatArray(2)
        val clamped = FloatArray(2)
        val base2DAreaSim = 1344f * 756f

        for ((w, h) in listOf(1280 to 720, 960 to 432, 1600 to 720, 1024 to 768)) {
            cam.update(640f, 960f, 0f, 0f, w, h)
            assertTrue(cam.project(640f, 0.45f, 960f, w.toFloat(), h.toFloat(), out))
            assertEquals("Center X for ${w}x${h}", w * 0.5f, out[0], 1.5f)
            assertEquals("Center Y for ${w}x${h}", h * 0.5f, out[1], 1.5f)
            assertTrue(cam.isVisibleSim(640f, 960f))
            assertFalse(cam.isVisibleSim(5000f, 5000f))

            // Verify projected operator height stays inside 5.5%..8.5% on 16:9 and 20:9
            if (w * 10 / h >= 16) {
                val heroFrac = cam.measureActorHeightFraction(1.49f, 0.44f, w.toFloat(), h.toFloat())
                assertTrue("Operator height fraction $heroFrac out of 6..8.5% band on ${w}x${h}", heroFrac in 0.058f..0.085f)
                val visibleAreaSim = (cam.groundHalfSpanSimX * 2f) * (cam.groundHalfSpanSimY * 2f)
                assertTrue("Expected >= 30% more visible ground area than 2D on ${w}x${h}", visibleAreaSim >= base2DAreaSim * 1.30f)
            }

            // Clamping prevents excessive edge void while keeping coordinates strictly inside map
            cam.clampTargetSim(120f, 120f, 5120f, 2880f, w, h, clamped)
            assertTrue("Clamped X should pull inward from map edge on ${w}x${h}", clamped[0] >= 120f && clamped[0] < 2560f)
            assertTrue("Clamped Y should pull inward from map edge on ${w}x${h}", clamped[1] >= 120f && clamped[1] < 1440f)
        }
    }

    @Test fun muzzleAnchorProjectsForwardAlongAimForAllWeapons() {
        val pos = FloatArray(3)
        val angle = 0.65f
        for (w in WeaponId.entries) {
            Mesh3D.computeMuzzleWorldPos(10f, 12f, angle, MapScene3D.HERO_SCALE, w, 0f, pos)
            val dx = pos[0] - 10f
            val dz = pos[2] - 12f
            val forwardDot = dx * cos(angle) + dz * sin(angle)
            assertTrue("Weapon $w muzzle must project forward ($forwardDot)", forwardDot > 0.35f)
            assertTrue("Weapon $w muzzle Y must be above waist (${pos[1]})", pos[1] in 0.85f..1.25f)
        }
    }

    @Test fun touchControllerAndCameraHandleFlagshipAndExtremeResolutionsWithoutCrash() {
        val touch = com.vectorfall.game.input.TouchController()
        val cam = Camera3D()
        val clamped = FloatArray(2)
        val resolutions = listOf(
            480 to 320,
            960 to 432,
            1280 to 720,
            1920 to 1080,
            2340 to 1080,   // Galaxy S25 landscape
            3120 to 1440,   // Galaxy S25 Ultra QHD+ landscape
            2560 to 1600,   // Tablet landscape
            3840 to 2160    // 4K display
        )
        for ((w, h) in resolutions) {
            touch.resize(w.toFloat(), h.toFloat())
            assertTrue("stickRadius invalid on ${w}x${h}", touch.stickRadius > 0f)
            cam.clampTargetSim(640f, 960f, 5120f, 2880f, w, h, clamped)
            cam.update(clamped[0], clamped[1], 0f, 0f, w, h)
            assertTrue("groundHalfSpanSimX invalid on ${w}x${h}", cam.groundHalfSpanSimX > 0f)
        }
    }
}
