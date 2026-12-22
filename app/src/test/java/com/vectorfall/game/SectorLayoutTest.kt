package com.vectorfall.game

import com.vectorfall.game.maps.*
import com.vectorfall.game.math.Vec2
import org.junit.Assert.*
import org.junit.Test

class SectorLayoutTest {
    @Test fun allEntrancesAndStationsAreConnectedWhenExposed() {
        for (id in MapId.entries) {
            val m = ZombieMapState().apply { load(id) }
            val field = FlowField()
            val out = Vec2()
            fun reachable(zone: Int, x: Float, y: Float) {
                val pos = Vec2(x,y)
                assertFalse("$id overlap $x $y",m.resolveCircleWalls(pos,25f))
                val route = field.waypoint(pos,out) || Vec2.distSq(x,y,m.playerSpawn.x,m.playerSpawn.y)<1600f
                assertEquals("$id zone $zone at $x $y",m.isZoneUnlocked(zone),route)
            }
            val pending = m.doors.toMutableList()
            while (true) {
                field.update(m,m.playerSpawn)
                for (st in m.interactables) reachable(st.zoneId,st.x,st.y)
                for (sp in m.spawnPoints) reachable(sp.zoneId,sp.x,sp.y)
                if (pending.isEmpty()) break
                val door = pending.first { m.isZoneUnlocked(it.unlocksZoneA) || m.isZoneUnlocked(it.unlocksZoneB) }
                assertTrue(m.openDoor(door))
                pending.remove(door)
            }
            m.activatePower()
            for (st in m.interactables) {
                if (st.used) continue
                val action = m.findNearestAction(st.x,st.y,50000) as NearbyAction.Station
                assertSame(st,action.station)
            }
        }
    }

    @Test fun eachMapHasItsOwnInteractionAndMoreUsableArea() {
        val previous = listOf(3200*1920,3400*2040,3600*2160)
        val kinds = listOf(InteractableKind.SALVAGE,InteractableKind.CRYO,InteractableKind.BRAZIER)
        for (id in MapId.entries) {
            val map = ZombieMapState().apply { load(id) }
            val usable = map.zones.sumOf { (it.w * it.h).toInt() } -
                map.walls.filterNot { it.void }.sumOf { (it.w*it.h).toInt() }
            assertTrue("$id $usable",usable > previous[id.ordinal]*1.3)
            assertTrue(map.interactables.any { it.zoneId == 0 && it.kind == kinds[id.ordinal] })
            assertEquals(2,map.interactables.count { it.kind == InteractableKind.SUPPLY })
            assertTrue(map.zones.map { it.id }.distinct().size >= 6)
        }
    }
}
