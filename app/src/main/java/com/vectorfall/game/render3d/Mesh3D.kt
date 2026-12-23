package com.vectorfall.game.render3d

import android.content.res.AssetManager
import android.opengl.GLES20.*
import android.opengl.Matrix
import com.vectorfall.game.weapons.WeaponId
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * OpenGL ES 2.0 VBO wrapper over [GlbData] with unified 36-byte vertex layout:
 * position(float3) + normal(float3) + color(RGBA8) + texcoord(float2).
 *
 * Legacy stride-28 GLBs (such as shared lab meshes) are transparently upgraded to
 * stride-36 with world-space box-mapped UVs on upload so every mesh shares one shader layout.
 */
internal class Mesh3D(assets: AssetManager, val name: String) {
    val data: GlbData
    private val vbo = IntArray(1)
    private val model = FloatArray(16)
    private val jointOffsets: IntArray

    init {
        val bytes = assets.open("models3d/$name.glb").use { it.readBytes() }
        data = GlbData.parse(bytes)
        jointOffsets = IntArray(data.joints.size)

        val direct: ByteBuffer
        if (data.hasTexCoords) {
            for (i in data.joints.indices) jointOffsets[i] = data.joints[i].byteOffset
            direct = ByteBuffer.allocateDirect(data.binLength).order(ByteOrder.LITTLE_ENDIAN)
            direct.put(data.binBytes, data.binStart, data.binLength)
            direct.rewind()
        } else {
            // Upgrade stride-28 joints to stride-36 with box-projected UVs so TEXCOORD_0 is always valid
            var totalVerts = 0
            for (i in data.joints.indices) {
                jointOffsets[i] = totalVerts * STRIDE_36
                totalVerts += data.joints[i].vertexCount
            }
            val src = ByteBuffer.wrap(data.binBytes).order(ByteOrder.LITTLE_ENDIAN)
            direct = ByteBuffer.allocateDirect(totalVerts * STRIDE_36).order(ByteOrder.LITTLE_ENDIAN)
            val uvScale = 0.55f
            for (j in data.joints) {
                val base = data.binStart + j.byteOffset
                for (v in 0 until j.vertexCount) {
                    val p = base + v * 28
                    val x = src.getFloat(p)
                    val y = src.getFloat(p + 4)
                    val z = src.getFloat(p + 8)
                    val nx = src.getFloat(p + 12)
                    val ny = src.getFloat(p + 16)
                    val nz = src.getFloat(p + 20)
                    val col = src.getInt(p + 24)
                    val wx = x + j.pivotX
                    val wy = y + j.pivotY
                    val wz = z + j.pivotZ
                    val anx = abs(nx); val any = abs(ny); val anz = abs(nz)
                    val u: Float
                    val vt: Float
                    if (any >= anx && any >= anz) {
                        u = wx * uvScale + 0.5f; vt = wz * uvScale + 0.5f
                    } else if (anx >= anz) {
                        u = wz * uvScale + 0.5f; vt = wy * uvScale
                    } else {
                        u = wx * uvScale + 0.5f; vt = wy * uvScale
                    }
                    direct.putFloat(x); direct.putFloat(y); direct.putFloat(z)
                    direct.putFloat(nx); direct.putFloat(ny); direct.putFloat(nz)
                    direct.putInt(col)
                    direct.putFloat(u); direct.putFloat(vt)
                }
            }
            direct.rewind()
        }

        glGenBuffers(1, vbo, 0)
        glBindBuffer(GL_ARRAY_BUFFER, vbo[0])
        glBufferData(GL_ARRAY_BUFFER, direct.capacity(), direct, GL_STATIC_DRAW)
    }

    private fun bindJointAttribs(index: Int, j: GlbJoint) {
        val off = jointOffsets[index]
        glVertexAttribPointer(0, 3, GL_FLOAT, false, STRIDE_36, off)
        glVertexAttribPointer(1, 3, GL_FLOAT, false, STRIDE_36, off + 12)
        glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, STRIDE_36, off + 24)
        glVertexAttribPointer(3, 2, GL_FLOAT, false, STRIDE_36, off + 28)
        glDrawArrays(GL_TRIANGLES, 0, j.vertexCount)
    }

    fun draw(
        uModel: Int,
        x: Float,
        y: Float,
        z: Float,
        yawDeg: Float = 0f,
        sx: Float = 1f,
        sy: Float = 1f,
        sz: Float = 1f,
        clip: Int = 0,
        time: Float = 0f,
        pitchDeg: Float = 0f,
        rollDeg: Float = 0f
    ) {
        glBindBuffer(GL_ARRAY_BUFFER, vbo[0])
        val duration = data.durations.getOrElse(clip) { 0f }
        for (idx in data.joints.indices) {
            val j = data.joints[idx]
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, y, z)
            if (yawDeg != 0f) Matrix.rotateM(model, 0, yawDeg, 0f, 1f, 0f)
            if (pitchDeg != 0f) Matrix.rotateM(model, 0, pitchDeg, 1f, 0f, 0f)
            if (rollDeg != 0f) Matrix.rotateM(model, 0, rollDeg, 0f, 0f, 1f)
            if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(model, 0, sx, sy, sz)
            Matrix.translateM(model, 0, j.pivotX, j.pivotY, j.pivotZ)
            if (j.tracks[clip] != null) {
                val deg = j.sampleDegrees(clip, duration, time)
                if (deg != 0f) Matrix.rotateM(model, 0, deg, 0f, 0f, 1f)
            }
            glUniformMatrix4fv(uModel, 1, false, model, 0)
            bindJointAttribs(idx, j)
        }
    }

    /**
     * Draws the articulated operator with independent leg orientation ([moveYawDeg]) and
     * upper-body aim orientation ([aimYawDeg]), swapping in the active 3D weapon mesh.
     */
    fun drawOperator(
        uModel: Int,
        x: Float,
        z: Float,
        moveYawDeg: Float,
        aimYawDeg: Float,
        scale: Float,
        legClip: Int,
        upperClip: Int,
        legTime: Float,
        upperTime: Float,
        weaponMesh: Mesh3D?,
        recoilKick: Float,
        dashLeanDeg: Float
    ) {
        glBindBuffer(GL_ARRAY_BUFFER, vbo[0])
        val legDur = data.durations.getOrElse(legClip) { 0f }
        val upperDur = data.durations.getOrElse(upperClip) { 0f }
        var rifleDeg = 0f

        for (idx in data.joints.indices) {
            val j = data.joints[idx]
            if (j.name == "Rifle") {
                if (j.tracks[upperClip] != null) {
                    rifleDeg = j.sampleDegrees(upperClip, upperDur, upperTime)
                }
                if (weaponMesh != null) continue
            }
            val isLeg = j.name.startsWith("Leg")
            val yaw = if (isLeg) moveYawDeg else aimYawDeg
            val clip = if (isLeg) legClip else upperClip
            val dur = if (isLeg) legDur else upperDur
            val t = if (isLeg) legTime else upperTime

            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, 0f, z)
            if (yaw != 0f) Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f)
            if (scale != 1f) Matrix.scaleM(model, 0, scale, scale, scale)
            if (!isLeg && dashLeanDeg != 0f) Matrix.rotateM(model, 0, dashLeanDeg, 0f, 0f, 1f)
            Matrix.translateM(model, 0, j.pivotX, j.pivotY, j.pivotZ)
            if (j.tracks[clip] != null) {
                val deg = j.sampleDegrees(clip, dur, t)
                if (deg != 0f) Matrix.rotateM(model, 0, deg, 0f, 0f, 1f)
            }
            glUniformMatrix4fv(uModel, 1, false, model, 0)
            bindJointAttribs(idx, j)
        }

        if (weaponMesh != null) {
            glBindBuffer(GL_ARRAY_BUFFER, weaponMesh.vbo[0])
            val wj = weaponMesh.data.joints[0]
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, 0f, z)
            if (aimYawDeg != 0f) Matrix.rotateM(model, 0, aimYawDeg, 0f, 1f, 0f)
            if (scale != 1f) Matrix.scaleM(model, 0, scale, scale, scale)
            if (dashLeanDeg != 0f) Matrix.rotateM(model, 0, dashLeanDeg, 0f, 0f, 1f)
            Matrix.translateM(model, 0, RIFLE_PIVOT_X - recoilKick, RIFLE_PIVOT_Y, RIFLE_PIVOT_Z)
            if (rifleDeg != 0f) Matrix.rotateM(model, 0, rifleDeg, 0f, 0f, 1f)
            glUniformMatrix4fv(uModel, 1, false, model, 0)
            weaponMesh.bindJointAttribs(0, wj)
        }
    }

    fun release() {
        if (vbo[0] != 0) {
            glDeleteBuffers(1, vbo, 0)
            vbo[0] = 0
        }
    }

    companion object {
        const val STRIDE_36 = 36
        // Exact rifle pivot from ceniza.glb in Y-up glTF space
        const val RIFLE_PIVOT_X = 0.14f
        const val RIFLE_PIVOT_Y = 1.444f
        const val RIFLE_PIVOT_Z = 0.095f

        /** Forward barrel tip offset (+X) in weapon local space for consistent muzzle VFX anchoring. */
        fun weaponBarrelTipX(weaponId: WeaponId): Float = when (weaponId) {
            WeaponId.PULSE_PISTOL -> 0.44f
            WeaponId.VORTEX_SMG -> 0.58f
            WeaponId.FRACTAL_SHOTGUN -> 0.74f
            WeaponId.HYPERION_RAILGUN -> 0.94f
            WeaponId.PLASMA_LAUNCHER -> 0.78f
            WeaponId.TESLA_ARC -> 0.88f
            WeaponId.RAY_VECTOR -> 0.74f
        }

        /** Computes the exact 3D world-space muzzle tip [outXYZ] consistent with [drawOperator]. */
        fun computeMuzzleWorldPos(
            px3: Float,
            pz3: Float,
            aimAngleRad: Float,
            scale: Float,
            weaponId: WeaponId,
            recoilKick: Float,
            outXYZ: FloatArray
        ) {
            val lx = (RIFLE_PIVOT_X - recoilKick + weaponBarrelTipX(weaponId)) * scale
            val ly = (RIFLE_PIVOT_Y + 0.03f) * scale
            val lz = RIFLE_PIVOT_Z * scale
            // Ry(-aimAngleRad) maps local +X to (+cos(a), 0, +sin(a)) and local +Z to (-sin(a), 0, +cos(a))
            val c = cos(aimAngleRad)
            val s = sin(aimAngleRad)
            outXYZ[0] = px3 + lx * c - lz * s
            outXYZ[1] = ly
            outXYZ[2] = pz3 + lx * s + lz * c
        }
    }
}
