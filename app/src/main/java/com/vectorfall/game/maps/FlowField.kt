package com.vectorfall.game.maps

import com.vectorfall.game.math.Vec2

/** Shared breadth-first route to the operator. Rebuild solids only when the layout changes. */
class FlowField {
    private val step = 40f
    private val stride = (MapId.entries.maxOf { it.width } / step).toInt() + 2
    private val solid = BooleanArray(stride * ((MapId.entries.maxOf { it.height } / step).toInt() + 2))
    private val next = IntArray(solid.size)
    private val queue = IntArray(solid.size)
    private val offsets = intArrayOf(-stride, stride, -1, 1)
    private var target = -1
    private var opened = -1
    private val probe = Vec2()
    private fun cell(pos: Vec2) = ((pos.y / step).toInt() + 1) * stride + (pos.x / step).toInt() + 1
    private fun x(i: Int) = (i % stride - 0.5f) * step
    private fun y(i: Int) = (i / stride - 0.5f) * step

    fun reset() { opened = -1 }

    fun update(map: ZombieMapState, player: Vec2) {
        val count = map.doors.count { it.isOpen }
        if (opened != count) {
            opened = count
            target = -1
            for (i in solid.indices) solid[i] = map.resolveCircleWalls(probe.set(x(i), y(i)), 25f)
        }
        val goal = cell(player)
        if (target == goal) return
        target = goal
        next.fill(-1)
        next[goal] = goal
        queue[0] = goal
        var head = 0
        var tail = 1
        while (head < tail) {
            val current = queue[head++]
            for (d in offsets) {
                val neighbor = current + d
                if (!solid[neighbor] && next[neighbor] < 0) {
                    next[neighbor] = current
                    queue[tail++] = neighbor
                }
            }
        }
    }

    fun waypoint(pos: Vec2, out: Vec2): Boolean {
        val i = cell(pos)
        val route = next[i]
        if (route < 0 || route == i) return false
        out.set(x(route), y(route))
        return true
    }
}
