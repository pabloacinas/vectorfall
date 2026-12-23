package com.vectorfall.game.render3d

import android.graphics.Color
import android.opengl.GLES20.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.*

/**
 * Zero-GC dynamic triangle batcher for 3D textured billboards, ground decals,
 * directional muzzle flashes, smoke/fire bursts, tracers, and tactical telegraphs.
 *
 * Vertex layout: x, y, z, u, v, r, g, b, a (9 floats = 36 bytes/vertex).
 */
internal class FxBatch3D(maxVertices: Int = 12288) {
    private val capacity = maxVertices
    private val backing = FloatArray(maxVertices * FLOATS_PER_VERT)
    private val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(maxVertices * FLOATS_PER_VERT * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var vertCount = 0

    fun begin() {
        vertCount = 0
    }

    private fun push(x: Float, y: Float, z: Float, u: Float, v: Float, r: Float, g: Float, b: Float, a: Float) {
        if (vertCount >= capacity) return
        val o = vertCount * FLOATS_PER_VERT
        backing[o] = x
        backing[o + 1] = y
        backing[o + 2] = z
        backing[o + 3] = u
        backing[o + 4] = v
        backing[o + 5] = r
        backing[o + 6] = g
        backing[o + 7] = b
        backing[o + 8] = a
        vertCount++
    }

    /** Camera-facing textured billboard quad from a [cols]x[rows] sprite atlas. */
    fun billboard3D(
        cx: Float, cy: Float, cz: Float,
        halfW: Float, halfH: Float,
        tile: Int, cols: Int, rows: Int,
        cam: Camera3D,
        r: Float, g: Float, b: Float, a: Float,
        rotRad: Float = 0f
    ) {
        if (vertCount + 6 > capacity) return
        val c = cos(rotRad); val s = sin(rotRad)
        val rx = (cam.rightX * c - cam.upX * s) * halfW
        val ry = (cam.rightY * c - cam.upY * s) * halfW
        val rz = (cam.rightZ * c - cam.upZ * s) * halfW
        val ux = (cam.rightX * s + cam.upX * c) * halfH
        val uy = (cam.rightY * s + cam.upY * c) * halfH
        val uz = (cam.rightZ * s + cam.upZ * c) * halfH

        val col = tile % cols
        val row = tile / cols
        val padU = 0.004f
        val padV = 0.004f
        val u0 = col.toFloat() / cols + padU
        val u1 = (col + 1).toFloat() / cols - padU
        val v0 = row.toFloat() / rows + padV
        val v1 = (row + 1).toFloat() / rows - padV

        val x0 = cx - rx - ux; val y0 = cy - ry - uy; val z0 = cz - rz - uz
        val x1 = cx + rx - ux; val y1 = cy + ry - uy; val z1 = cz + rz - uz
        val x2 = cx + rx + ux; val y2 = cy + ry + uy; val z2 = cz + rz + uz
        val x3 = cx - rx + ux; val y3 = cy - ry + uy; val z3 = cz - rz + uz

        push(x0, y0, z0, u0, v1, r, g, b, a)
        push(x1, y1, z1, u1, v1, r, g, b, a)
        push(x2, y2, z2, u1, v0, r, g, b, a)
        push(x0, y0, z0, u0, v1, r, g, b, a)
        push(x2, y2, z2, u1, v0, r, g, b, a)
        push(x3, y3, z3, u0, v0, r, g, b, a)
    }

    /** Rotated horizontal ground decal quad sampling a [cols]x[rows] atlas. */
    fun groundSpriteXZ(
        cx: Float, cz: Float,
        halfW: Float, halfD: Float, y: Float,
        angleRad: Float,
        tile: Int, cols: Int, rows: Int,
        r: Float, g: Float, b: Float, a: Float
    ) {
        if (vertCount + 6 > capacity) return
        val ca = cos(angleRad); val sa = sin(angleRad)
        val col = tile % cols
        val row = tile / cols
        val padU = 0.005f
        val padV = 0.005f
        val u0 = col.toFloat() / cols + padU
        val u1 = (col + 1).toFloat() / cols - padU
        val v0 = row.toFloat() / rows + padV
        val v1 = (row + 1).toFloat() / rows - padV

        val rx = halfW * ca; val rz = halfW * sa
        val dx = -halfD * sa; val dz = halfD * ca

        val x0 = cx - rx - dx; val z0 = cz - rz - dz
        val x1 = cx + rx - dx; val z1 = cz + rz - dz
        val x2 = cx + rx + dx; val z2 = cz + rz + dz
        val x3 = cx - rx + dx; val z3 = cz - rz + dz

        push(x0, y, z0, u0, v0, r, g, b, a)
        push(x3, y, z3, u0, v1, r, g, b, a)
        push(x2, y, z2, u1, v1, r, g, b, a)
        push(x0, y, z0, u0, v0, r, g, b, a)
        push(x2, y, z2, u1, v1, r, g, b, a)
        push(x1, y, z1, u1, v0, r, g, b, a)
    }

    /**
     * Directional textured muzzle flash anchored at the weapon barrel tip [mx, my, mz]
     * extending forward along [aimAngleRad] (crossed horizontal + upright quads for top-angle readability).
     */
    fun muzzleFlash3D(
        mx: Float, my: Float, mz: Float,
        aimAngleRad: Float,
        length: Float, halfW: Float,
        tile: Int,
        r: Float, g: Float, b: Float, a: Float
    ) {
        if (vertCount + 12 > capacity) return
        val ca = cos(aimAngleRad); val sa = sin(aimAngleRad)
        val sx = -sa * halfW; val sz = ca * halfW
        val ex = mx + ca * length; val ez = mz + sa * length

        val col = tile % 4
        val row = tile / 4
        val u0 = col * 0.25f + 0.004f
        val u1 = (col + 1) * 0.25f - 0.004f
        // Kenney muzzle textures point UP (-v); anchor base at v1 (bottom of tile) and tip at v0 (top)
        val v0 = row * 0.25f + 0.004f
        val v1 = (row + 1) * 0.25f - 0.004f

        // Horizontal quad (primary top-down view)
        push(mx - sx, my, mz - sz, u0, v1, r, g, b, a)
        push(mx + sx, my, mz + sz, u1, v1, r, g, b, a)
        push(ex + sx, my, ez + sz, u1, v0, r, g, b, a)
        push(mx - sx, my, mz - sz, u0, v1, r, g, b, a)
        push(ex + sx, my, ez + sz, u1, v0, r, g, b, a)
        push(ex - sx, my, ez - sz, u0, v0, r, g, b, a)

        // Upright crossed quad (gives side volume at 72° elevation)
        push(mx, my - halfW * 0.85f, mz, u0, v1, r, g, b, a * 0.85f)
        push(mx, my + halfW * 0.85f, mz, u1, v1, r, g, b, a * 0.85f)
        push(ex, my + halfW * 0.85f, ez, u1, v0, r, g, b, a * 0.85f)
        push(mx, my - halfW * 0.85f, mz, u0, v1, r, g, b, a * 0.85f)
        push(ex, my + halfW * 0.85f, ez, u1, v0, r, g, b, a * 0.85f)
        push(ex, my - halfW * 0.85f, ez, u0, v0, r, g, b, a * 0.85f)
    }

    /** Textured tracer / energy streak between two 3D points (samples vertical streak tile in 4x4 atlas). */
    fun texturedBeam3D(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        halfW: Float, tile: Int,
        r: Float, g: Float, b: Float, a0: Float, a1: Float = a0
    ) {
        if (vertCount + 6 > capacity) return
        val dx = x1 - x0; val dz = z1 - z0
        val len = max(1e-4f, hypot(dx, dz))
        val px = -dz / len * halfW
        val pz = dx / len * halfW
        val col = tile % 4
        val row = tile / 4
        val u0 = col * 0.25f + 0.004f
        val u1 = (col + 1) * 0.25f - 0.004f
        val v0 = row * 0.25f + 0.004f
        val v1 = (row + 1) * 0.25f - 0.004f

        push(x0 + px, y0, z0 + pz, u0, v1, r, g, b, a0)
        push(x0 - px, y0, z0 - pz, u1, v1, r, g, b, a0)
        push(x1 - px, y1, z1 - pz, u1, v0, r, g, b, a1)
        push(x0 + px, y0, z0 + pz, u0, v1, r, g, b, a0)
        push(x1 - px, y1, z1 - pz, u1, v0, r, g, b, a1)
        push(x1 + px, y1, z1 + pz, u0, v0, r, g, b, a1)
    }

    fun quadXZ(cx: Float, cz: Float, hw: Float, hd: Float, y: Float, r: Float, g: Float, b: Float, a: Float) {
        if (vertCount + 6 > capacity) return
        val l = cx - hw; val ri = cx + hw
        val t = cz - hd; val bo = cz + hd
        push(l, y, t, 0f, 0f, r, g, b, a)
        push(l, y, bo, 0f, 1f, r, g, b, a)
        push(ri, y, bo, 1f, 1f, r, g, b, a)
        push(l, y, t, 0f, 0f, r, g, b, a)
        push(ri, y, bo, 1f, 1f, r, g, b, a)
        push(ri, y, t, 1f, 0f, r, g, b, a)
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
        push(x0, y, z0, 0f, 0f, r, g, b, a)
        push(x1, y, z1, 0f, 1f, r, g, b, a)
        push(x2, y, z2, 1f, 1f, r, g, b, a)
        push(x0, y, z0, 0f, 0f, r, g, b, a)
        push(x2, y, z2, 1f, 1f, r, g, b, a)
        push(x3, y, z3, 1f, 0f, r, g, b, a)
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
        push(nx0, y, nz0, 0f, 0f, r, g, b, aNear)
        push(nx1, y, nz1, 0f, 1f, r, g, b, aNear)
        push(fx1, y, fz1, 1f, 1f, r, g, b, aFar)
        push(nx0, y, nz0, 0f, 0f, r, g, b, aNear)
        push(fx1, y, fz1, 1f, 1f, r, g, b, aFar)
        push(fx0, y, fz0, 1f, 0f, r, g, b, aFar)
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
            push(cx, y, cz, 0.5f, 0.5f, r, g, b, aCenter)
            push(px, y, pz, 1f, 0.5f, r, g, b, aEdge)
            push(nx, y, nz, 1f, 0.5f, r, g, b, aEdge)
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
            push(ix0, y, iz0, 0f, 0f, r, g, b, a)
            push(ox0, y, oz0, 1f, 0f, r, g, b, a)
            push(ox1, y, oz1, 1f, 1f, r, g, b, a)
            push(ix0, y, iz0, 0f, 0f, r, g, b, a)
            push(ox1, y, oz1, 1f, 1f, r, g, b, a)
            push(ix1, y, iz1, 0f, 1f, r, g, b, a)
            c0 = c1; s0 = s1
        }
    }

    fun beam3D(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        halfW: Float,
        r: Float, g: Float, b: Float, a0: Float, a1: Float = a0
    ) {
        if (vertCount + 6 > capacity) return
        val dx = x1 - x0; val dz = z1 - z0
        val len = max(1e-4f, hypot(dx, dz))
        val px = -dz / len * halfW
        val pz = dx / len * halfW
        push(x0 + px, y0, z0 + pz, 0f, 0f, r, g, b, a0)
        push(x0 - px, y0, z0 - pz, 1f, 0f, r, g, b, a0)
        push(x1 - px, y1, z1 - pz, 1f, 1f, r, g, b, a1)
        push(x0 + px, y0, z0 + pz, 0f, 0f, r, g, b, a0)
        push(x1 - px, y1, z1 - pz, 1f, 1f, r, g, b, a1)
        push(x1 + px, y1, z1 + pz, 0f, 1f, r, g, b, a1)
    }

    fun flush(additive: Boolean, uUseTexLoc: Int, texId: Int = 0) {
        if (vertCount == 0) return
        buffer.clear()
        buffer.put(backing, 0, vertCount * FLOATS_PER_VERT)
        buffer.rewind()

        glBindBuffer(GL_ARRAY_BUFFER, 0)
        glDepthMask(false)
        glEnable(GL_BLEND)
        if (additive) {
            glBlendFunc(GL_SRC_ALPHA, GL_ONE)
        } else {
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)
        }

        if (texId != 0) {
            glActiveTexture(GL_TEXTURE0)
            glBindTexture(GL_TEXTURE_2D, texId)
            glUniform1f(uUseTexLoc, 1f)
        } else {
            glUniform1f(uUseTexLoc, 0f)
        }

        buffer.position(0)
        glVertexAttribPointer(0, 3, GL_FLOAT, false, STRIDE_BYTES, buffer)
        buffer.position(3)
        glVertexAttribPointer(1, 2, GL_FLOAT, false, STRIDE_BYTES, buffer)
        buffer.position(5)
        glVertexAttribPointer(2, 4, GL_FLOAT, false, STRIDE_BYTES, buffer)
        glDrawArrays(GL_TRIANGLES, 0, vertCount)

        glDisable(GL_BLEND)
        glDepthMask(true)
        vertCount = 0
    }

    companion object {
        private const val FLOATS_PER_VERT = 9
        private const val STRIDE_BYTES = FLOATS_PER_VERT * 4

        // 4x4 CC0 Kenney Particle Pack 1.1 atlas indices (textures3d/vfx_atlas.png)
        const val TILE_MUZZLE_1 = 0
        const val TILE_MUZZLE_2 = 1
        const val TILE_MUZZLE_3 = 2
        const val TILE_FLARE = 3
        const val TILE_SMOKE_1 = 4
        const val TILE_SMOKE_2 = 5
        const val TILE_SMOKE_3 = 6
        const val TILE_DIRT = 7
        const val TILE_FIRE_1 = 8
        const val TILE_FIRE_2 = 9
        const val TILE_FLAME = 10
        const val TILE_SCORCH = 11
        const val TILE_SPARK_1 = 12
        const val TILE_SPARK_2 = 13
        const val TILE_TRACE = 14
        const val TILE_RING = 15

        fun red(color: Int) = Color.red(color) / 255f
        fun green(color: Int) = Color.green(color) / 255f
        fun blue(color: Int) = Color.blue(color) / 255f
    }
}
