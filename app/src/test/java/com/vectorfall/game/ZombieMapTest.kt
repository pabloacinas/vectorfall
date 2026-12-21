package com.vectorfall.game

import com.vectorfall.game.maps.InteractableKind
import com.vectorfall.game.maps.MapId
import com.vectorfall.game.maps.NearbyAction
import com.vectorfall.game.maps.ZombieMapState
import com.vectorfall.game.math.Vec2
import com.vectorfall.game.weapons.PerkType
import com.vectorfall.game.weapons.WeaponId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ZombieMapTest {

    @Test
    fun allThreeMaps_haveCoreZombiesStationsAndSafePlayerSpawn() {
        val state = ZombieMapState()
        for (mapId in MapId.entries) {
            state.load(mapId)
            assertTrue("Map $mapId needs walls", state.walls.isNotEmpty())
            assertTrue("Map $mapId needs doors", state.doors.size >= 4)
            assertTrue("Map $mapId needs spawn points", state.spawnPoints.size >= 12)

            val kinds = state.interactables.map { it.kind }.toSet()
            assertTrue("$mapId missing POWER_SWITCH", kinds.contains(InteractableKind.POWER_SWITCH))
            assertTrue("$mapId missing MYSTERY_BOX", kinds.contains(InteractableKind.MYSTERY_BOX))
            assertTrue("$mapId missing PACK_A_PUNCH", kinds.contains(InteractableKind.PACK_A_PUNCH))
            assertTrue("$mapId missing PERK_MACHINE", kinds.contains(InteractableKind.PERK_MACHINE))
            assertTrue("$mapId missing WALL_WEAPON", kinds.contains(InteractableKind.WALL_WEAPON))
            assertTrue("$mapId missing LASER_TRAP", kinds.contains(InteractableKind.LASER_TRAP))

            val perksPresent = state.interactables.mapNotNull { it.perkType }.toSet()
            assertEquals("$mapId should offer all 4 Perks", PerkType.entries.size, perksPresent.size)

            // Player spawn must not be stuck inside any wall or closed door
            val spawnCheck = Vec2(state.playerSpawn.x, state.playerSpawn.y)
            val collided = state.resolveCircleWalls(spawnCheck, 22f)
            assertFalse("$mapId player spawn overlaps solid geometry", collided)
        }
    }

    @Test
    fun doors_blockMovementAndBulletsUntilOpened_andUnlockTargetZones() {
        val state = ZombieMapState()
        state.load(MapId.BUNKER_NEON)

        assertTrue(state.isZoneUnlocked(0))
        assertFalse(state.isZoneUnlocked(1))

        val door0 = state.doors.first()
        // Spawn points only pick unlocked zone 0 initially
        val rng = Random(42)
        repeat(20) {
            val sp = state.pickSpawnPoint(state.playerSpawn.x, state.playerSpawn.y, rng)
            assertEquals(0, requireNotNull(sp).zoneId)
        }

        // Closed door blocks bullet segment passing through its center
        val axisBlocked = state.segmentHitsWallAxis(
            door0.centerX - 100f, door0.centerY,
            door0.centerX + 100f, door0.centerY,
            4f
        )
        assertTrue(axisBlocked != 0)

        // Open door -> unlocks zone 1 and lets bullets pass
        assertTrue(state.openDoor(door0))
        assertTrue(state.isZoneUnlocked(1))
        val axisAfterOpen = state.segmentHitsWallAxis(
            door0.centerX - 100f, door0.centerY,
            door0.centerX + 100f, door0.centerY,
            4f
        )
        assertEquals(0, axisAfterOpen)
    }

    @Test
    fun powerSwitch_enablesPackAPunchAfterActivation() {
        val state = ZombieMapState()
        state.load(MapId.BUNKER_NEON)
        // Open path to Reactor (Zone 2) where Pack-a-Punch sits
        state.openDoor(state.doors[1])
        val pap = state.interactables.first { it.kind == InteractableKind.PACK_A_PUNCH }
        val perks = BooleanArray(PerkType.entries.size)

        // Before power is on, Pack-a-Punch is unavailable even with plenty of Essence
        val before = state.findNearestAction(pap.x, pap.y, 9000, perks, false, WeaponId.PULSE_PISTOL)
        assertNotNull(before)
        assertTrue(before is NearbyAction.Station)
        assertFalse(before!!.available)

        // Activate power -> Pack-a-Punch becomes available
        assertTrue(state.activatePower())
        val after = state.findNearestAction(pap.x, pap.y, 9000, perks, false, WeaponId.PULSE_PISTOL)
        assertNotNull(after)
        assertTrue(after!!.available)
    }
}
