package com.vectorfall.game.render3d

import android.content.res.AssetManager
import android.opengl.GLES20.*
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * OpenGL ES 2.0 VBO wrapper over [GlbData] supporting non-uniform scaling,
 * pitch/yaw transforms, and split lower/upper body aiming for CENIZA-1.
 */
internal class Mesh3D(assets: AssetManager, val name: String) {
    val data: GlbData
    private val vbo = IntArray(1)
    private val model = FloatArray(16)

    init {
        val bytes = assets.open("models3d/$name.glb").use { it.readBytes() }
        data = GlbData.parse(bytes)
        val direct = ByteBuffer.allocateDirect(data.binLength).order(ByteOrder.LITTLE_ENDIAN)
        direct.put(data.binBytes, data.binStart, data.binLength)
        direct.rewind()
        glGenBuffers(1, vbo, 0)
        glBindBuffer(GL_ARRAY_BUFFER, vbo[0])
        glBufferData(GL_ARRAY_BUFFER, direct.capacity(), direct, GL_STATIC_DRAW)
    }

    private fun bindJointAttribs(j: GlbJoint) {
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 28, j.byteOffset)
        glVertexAttribPointer(1, 3, GL_FLOAT, false, 28, j.byteOffset + 12)
        glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, 28, j.byteOffset + 24)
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
        for (j in data.joints) {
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
            bindJointAttribs(j)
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

        for (j in data.joints) {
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
            bindJointAttribs(j)
        }

        if (weaponMesh != null) {
            glBindBuffer(GL_ARRAY_BUFFER, weaponMesh.vbo[0])
            val wj = weaponMesh.data.joints[0]
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, 0f, z)
            if (aimYawDeg != 0f) Matrix.rotateM(model, 0, aimYawDeg, 0f, 1f, 0f)
            if (scale != 1f) Matrix.scaleM(model, 0, scale, scale, scale)
            if (dashLeanDeg != 0f) Matrix.rotateM(model, 0, dashLeanDeg, 0f, 0f, 1f)
            // Exact rifle pivot from ceniza.glb in Y-up glTF space: (0.14, 1.444, 0.095)
            Matrix.translateM(model, 0, 0.14f - recoilKick, 1.444f, 0.095f)
            if (rifleDeg != 0f) Matrix.rotateM(model, 0, rifleDeg, 0f, 0f, 1f)
            glUniformMatrix4fv(uModel, 1, false, model, 0)
            bindJointAttribs(wj)
        }
    }

    fun release() {
        if (vbo[0] != 0) {
            glDeleteBuffers(1, vbo, 0)
            vbo[0] = 0
        }
    }
}
