package com.vectorfall.game

import com.vectorfall.game.entities.EnemyType
import com.vectorfall.game.entities.PickupType
import com.vectorfall.game.maps.InteractableKind
import com.vectorfall.game.maps.MapId
import com.vectorfall.game.maps.ZombieMapState
import com.vectorfall.game.render3d.Camera3D
import com.vectorfall.game.render3d.GlbData
import com.vectorfall.game.render3d.MapScene3D
import com.vectorfall.game.weapons.WeaponId
import org.junit.Assert.*
import org.junit.Test
import java.io.File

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

    @Test fun allManifestGlbsExistMatchCountsAndParseCleanly() {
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

            if (item.kit == "enemies" && item.name != "elite_plate" ||
                item.name == "ceniza" || item.name == "zombie" || item.name == "helix_zombie"
            ) {
                assertTrue(
                    "Missing Idle/Walk/Attack clips in ${item.name}: ${parsed.animationNames}",
                    parsed.animationNames.containsAll(listOf("Idle", "Walk", "Attack"))
                )
            }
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

    @Test fun camera3DProjectsCenterAndCullsCorrectlyAcrossAspects() {
        val cam = Camera3D()
        val out = FloatArray(2)
        for ((w, h) in listOf(1280 to 720, 1600 to 720, 1024 to 768)) {
            cam.update(640f, 960f, 0f, 0f, w, h)
            assertTrue(cam.project(640f, 0.65f, 960f, w.toFloat(), h.toFloat(), out))
            assertEquals("Center X for ${w}x${h}", w * 0.5f, out[0], 1.5f)
            assertEquals("Center Y for ${w}x${h}", h * 0.5f, out[1], 1.5f)
            assertTrue(cam.isVisibleSim(640f, 960f))
            assertFalse(cam.isVisibleSim(5000f, 5000f))
        }
    }
}
