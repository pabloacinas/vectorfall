package com.vectorfall.game.render3d

import android.graphics.Color
import android.opengl.GLES20.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.*

/**
 * Zero-GC dynamic triangle batcher for 3D ground decals, shadows, cones, rings,
 * laser beams, lightning arcs, projectiles, muzzle flashes, and particles.
 *
 * Vertex layout: x, y, z, r, g, b, a (7 floats = 28 bytes/vertex).
 */
internal class FxBatch3D(maxVertices: Int = 12288) {
    private val capacity = maxVertices
    private val backing = FloatArray(maxVertices * 7)
    private val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(maxVertices * 7 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var vertCount = 0

    fun begin() {
        vertCount = 0
    }

    private fun push(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float) {
        if (vertCount >= capacity) return
        val o = vertCount * 7
        backing[o] = x
        backing[o + 1] = y
        backing[o + 2] = z
        backing[o + 3] = r
        backing[o + 4] = g
        backing[o + 5] = b
        backing[o + 6] = a
        vertCount++
    }

    fun tri(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        if (vertCount + 3 > capacity) return
        push(x0, y0, z0, r, g, b, a)
        push(x1, y1, z1, r, g, b, a)
        push(x2, y2, z2, r, g, b, a)
    }

    fun quadXZ(cx: Float, cz: Float, hw: Float, hd: Float, y: Float, r: Float, g: Float, b: Float, a: Float) {
        if (vertCount + 6 > capacity) return
        val l = cx - hw; val ri = cx + hw
        val t = cz - hd; val bo = cz + hd
        push(l, y, t, r, g, b, a)
        push(l, y, bo, r, g, b, a)
        push(ri, y, bo, r, g, b, a)
        push(l, y, t, r, g, b, a)
        push(ri, y, bo, r, g, b, a)
        push(ri, y, t, r, g, b, a)
    }

    fun rotQuadXZ(
        cx: Float, cz: Float, angleRad: Float,
        localMinX: Float, localMaxX: Float, localHalfW: Float, y: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        if (vertCount + 6 > capacity) return
        val ca = cos(angleRad); val sa = sin(angleRad)
        val x0 = cx + localMinX * ca + localHalfW * sa
        val z0 = cz + localMinX * sa - localHalfW * ca
        val x1 = cx + localMinX * ca - localHalfW * sa
        val z1 = cz + localMinX * sa + localHalfW * ca
        val x2 = cx + localMaxX * ca - localHalfW * sa
        val z2 = cz + localMaxX * sa + localHalfW * ca
        val x3 = cx + localMaxX * ca + localHalfW * sa
        val z3 = cz + localMaxX * sa - localHalfW * ca
        push(x0, y, z0, r, g, b, a)
        push(x1, y, z1, r, g, b, a)
        push(x2, y, z2, r, g, b, a)
        push(x0, y, z0, r, g, b, a)
        push(x2, y, z2, r, g, b, a)
        push(x3, y, z3, r, g, b, a)
    }

    fun coneXZ(
        ox: Float, oz: Float, angleRad: Float, length: Float,
        nearHalf: Float, farHalf: Float, y: Float,
        r: Float, g: Float, b: Float, aNear: Float, aFar: Float
    ) {
        if (vertCount + 6 > capacity) return
        val ca = cos(angleRad); val sa = sin(angleRad)
        val nx0 = ox + nearHalf * sa; val nz0 = oz - nearHalf * ca
        val nx1 = ox - nearHalf * sa; val nz1 = oz + nearHalf * ca
        val fx0 = ox + length * ca + farHalf * sa; val fz0 = oz + length * sa - farHalf * ca
        val fx1 = ox + length * ca - farHalf * sa; val fz1 = oz + length * sa + farHalf * ca
        push(nx0, y, nz0, r, g, b, aNear)
        push(nx1, y, nz1, r, g, b, aNear)
        push(fx1, y, fz1, r, g, b, aFar)
        push(nx0, y, nz0, r, g, b, aNear)
        push(fx1, y, fz1, r, g, b, aFar)
        push(fx0, y, fz0, r, g, b, aFar)
    }

    fun discXZ(
        cx: Float, cz: Float, radius: Float, y: Float,
        r: Float, g: Float, b: Float, aCenter: Float, aEdge: Float = aCenter,
        segments: Int = 16
    ) {
        if (vertCount + segments * 3 > capacity) return
        val step = (Math.PI * 2.0 / segments).toFloat()
        var px = cx + radius
        var pz = cz
        for (i in 1..segments) {
            val ang = i * step
            val nx = cx + cos(ang) * radius
            val nz = cz + sin(ang) * radius
            push(cx, y, cz, r, g, b, aCenter)
            push(px, y, pz, r, g, b, aEdge)
            push(nx, y, nz, r, g, b, aEdge)
            px = nx; pz = nz
        }
    }

    fun ringXZ(
        cx: Float, cz: Float, innerR: Float, outerR: Float, y: Float,
        r: Float, g: Float, b: Float, a: Float, segments: Int = 20
    ) {
        if (vertCount + segments * 6 > capacity) return
        val step = (Math.PI * 2.0 / segments).toFloat()
        var c0 = 1f; var s0 = 0f
        for (i in 1..segments) {
            val ang = i * step
            val c1 = cos(ang); val s1 = sin(ang)
            val ix0 = cx + c0 * innerR; val iz0 = cz + s0 * innerR
            val ox0 = cx + c0 * outerR; val oz0 = cz + s0 * outerR
            val ix1 = cx + c1 * innerR; val iz1 = cz + s1 * innerR
            val ox1 = cx + c1 * outerR; val oz1 = cz + s1 * outerR
            push(ix0, y, iz0, r, g, b, a)
            push(ox0, y, oz0, r, g, b, a)
            push(ox1, y, oz1, r, g, b, a)
            push(ix0, y, iz0, r, g, b, a)
            push(ox1, y, oz1, r, g, b, a)
            push(ix1, y, iz1, r, g, b, a)
            c0 = c1; s0 = s1
        }
    }

    /** Horizontal + crossed vertical ribbon beam in 3D space (reads well from any camera tilt). */
    fun beam3D(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        halfW: Float,
        r: Float, g: Float, b: Float, a0: Float, a1: Float = a0
    ) {
        if (vertCount + 12 > capacity) return
        val dx = x1 - x0; val dz = z1 - z0
        val len = max(1e-4f, hypot(dx, dz))
        val px = -dz / len * halfW
        val pz = dx / len * halfW
        // Flat ribbon
        push(x0 + px, y0, z0 + pz, r, g, b, a0)
        push(x0 - px, y0, z0 - pz, r, g, b, a0)
        push(x1 - px, y1, z1 - pz, r, g, b, a1)
        push(x0 + px, y0, z0 + pz, r, g, b, a0)
        push(x1 - px, y1, z1 - pz, r, g, b, a1)
        push(x1 + px, y1, z1 + pz, r, g, b, a1)
        // Upright ribbon
        push(x0, y0 + halfW, z0, r, g, b, a0)
        push(x0, y0 - halfW, z0, r, g, b, a0)
        push(x1, y1 - halfW, z1, r, g, b, a1)
        push(x0, y0 + halfW, z0, r, g, b, a0)
        push(x1, y1 - halfW, z1, r, g, b, a1)
        push(x1, y1 + halfW, z1, r, g, b, a1)
    }

    fun diamond3D(cx: Float, cy: Float, cz: Float, r3: Float, r: Float, g: Float, b: Float, a: Float) {
        if (vertCount + 12 > capacity) return
        // Crossed billboard-ish horizontal + vertical quads
        push(cx - r3, cy, cz - r3, r, g, b, a)
        push(cx - r3, cy, cz + r3, r, g, b, a)
        push(cx + r3, cy, cz + r3, r, g, b, a)
        push(cx - r3, cy, cz - r3, r, g, b, a)
        push(cx + r3, cy, cz + r3, r, g, b, a)
        push(cx + r3, cy, cz - r3, r, g, b, a)

        push(cx - r3, cy + r3, cz, r, g, b, a)
        push(cx - r3, cy - r3, cz, r, g, b, a)
        push(cx + r3, cy - r3, cz, r, g, b, a)
        push(cx - r3, cy + r3, cz, r, g, b, a)
        push(cx + r3, cy - r3, cz, r, g, b, a)
        push(cx + r3, cy + r3, cz, r, g, b, a)
    }

    fun beamColumn(cx: Float, cz: Float, y0: Float, y1: Float, halfW: Float, r: Float, g: Float, b: Float, aBot: Float, aTop: Float) {
        if (vertCount + 12 > capacity) return
        push(cx - halfW, y0, cz, r, g, b, aBot)
        push(cx + halfW, y0, cz, r, g, b, aBot)
        push(cx + halfW, y1, cz, r, g, b, aTop)
        push(cx - halfW, y0, cz, r, g, b, aBot)
        push(cx + halfW, y1, cz, r, g, b, aTop)
        push(cx - halfW, y1, cz, r, g, b, aTop)

        push(cx, y0, cz - halfW, r, g, b, aBot)
        push(cx, y0, cz + halfW, r, g, b, aBot)
        push(cx, y1, cz + halfW, r, g, b, aTop)
        push(cx, y0, cz - halfW, r, g, b, aBot)
        push(cx, y1, cz + halfW, r, g, b, aTop)
        push(cx, y1, cz - halfW, r, g, b, aTop)
    }

    fun flush(additive: Boolean) {
        if (vertCount == 0) return
        buffer.clear()
        buffer.put(backing, 0, vertCount * 7)
        buffer.rewind()

        glBindBuffer(GL_ARRAY_BUFFER, 0)
        glDepthMask(false)
        glEnable(GL_BLEND)
        if (additive) {
            glBlendFunc(GL_SRC_ALPHA, GL_ONE)
        } else {
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)
        }

        buffer.position(0)
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 28, buffer)
        buffer.position(3)
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 28, buffer)
        glDrawArrays(GL_TRIANGLES, 0, vertCount)

        glDisable(GL_BLEND)
        glDepthMask(true)
        vertCount = 0
    }

    companion object {
        fun red(color: Int) = Color.red(color) / 255f
        fun green(color: Int) = Color.green(color) / 255f
        fun blue(color: Int) = Color.blue(color) / 255f
    }
}
