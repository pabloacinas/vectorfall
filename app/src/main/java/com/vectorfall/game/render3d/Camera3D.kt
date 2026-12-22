package com.vectorfall.game.render3d

import kotlin.math.*

/**
 * Pure Kotlin 2.5D perspective camera for VECTORFALL's full 3D renderer.
 * World scale: 1.0 3D unit = 80.0 simulation world units (so 1 SectorLayout cell of 320 units = 4.0 x 4.0 units).
 */
class Camera3D {
    companion object {
        const val WORLD_TO_3D = 1f / 80f
        const val UNITS_PER_CELL = 4f
        const val TILT_DEG = 43f
        const val TILT_RAD = TILT_DEG * (Math.PI / 180.0)
        val TILT_SIN = sin(TILT_RAD).toFloat()
        val TILT_COS = cos(TILT_RAD).toFloat()
        const val FOV_Y_DEG = 32f
        private const val NEAR = 1.5f
        private const val FAR = 95f
        private const val TARGET_Y = 0.65f
    }

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vpWork = FloatArray(16)

    @Volatile
    var vpSnapshot: FloatArray = FloatArray(16).also { setIdentity(it) }
        private set

    @Volatile var eyeX = 0f; private set
    @Volatile var eyeY = 14f; private set
    @Volatile var eyeZ = 14f; private set
    @Volatile var targetX = 0f; private set
    @Volatile var targetZ = 0f; private set

    // Conservative ground-plane visible bounds in simulation units (for frustum culling)
    @Volatile var minSimX = 0f; private set
    @Volatile var maxSimX = 0f; private set
    @Volatile var minSimY = 0f; private set
    @Volatile var maxSimY = 0f; private set

    fun update(targetSimX: Float, targetSimY: Float, shakeSimX: Float, shakeSimY: Float, viewW: Int, viewH: Int) {
        val w = max(1, viewW).toFloat()
        val h = max(1, viewH).toFloat()
        val aspect = w / h
        val halfTan = tan(Math.toRadians(FOV_Y_DEG * 0.5)).toFloat()
        // Keep ~16.8 3D units (1344 sim units) visible horizontally across phones and tablets.
        val dist = max(18.5f, 8.6f / (halfTan * aspect)).coerceAtMost(36f)

        val tx = (targetSimX + shakeSimX) * WORLD_TO_3D
        val tz = (targetSimY + shakeSimY) * WORLD_TO_3D
        val ex = tx
        val ey = TARGET_Y + dist * TILT_SIN
        val ez = tz + dist * TILT_COS

        perspectiveM(proj, FOV_Y_DEG, aspect, NEAR, FAR)
        lookAtM(view, ex, ey, ez, tx, TARGET_Y, tz, 0f, 1f, 0f)
        multiplyMM(vpWork, proj, view)

        eyeX = ex; eyeY = ey; eyeZ = ez
        targetX = tx; targetZ = tz
        // Publish a fresh immutable copy for lock-free UI thread projection
        vpSnapshot = vpWork.copyOf()

        // Conservative frustum footprint on y=0 plane (with generous margin for tall walls/far horizon)
        val halfSpan3DX = dist * halfTan * aspect * 1.45f + 5.5f
        val halfSpan3DZ = (dist * halfTan / TILT_SIN) * 1.45f + 6.5f
        minSimX = (tx - halfSpan3DX) / WORLD_TO_3D
        maxSimX = (tx + halfSpan3DX) / WORLD_TO_3D
        minSimY = (tz - halfSpan3DZ) / WORLD_TO_3D
        maxSimY = (tz + halfSpan3DZ) / WORLD_TO_3D
    }

    fun isVisibleSim(x: Float, y: Float, padSim: Float = 240f): Boolean =
        x + padSim >= minSimX && x - padSim <= maxSimX && y + padSim >= minSimY && y - padSim <= maxSimY

    fun isRectVisibleSim(x: Float, y: Float, w: Float, h: Float, padSim: Float = 180f): Boolean =
        x + w + padSim >= minSimX && x - padSim <= maxSimX && y + h + padSim >= minSimY && y - padSim <= maxSimY

    /** Projects a simulation world position at [heightMeters] above ground into view pixels [outXY]. */
    fun project(simX: Float, heightMeters: Float, simY: Float, viewW: Float, viewH: Float, outXY: FloatArray): Boolean =
        project3D(simX * WORLD_TO_3D, heightMeters, simY * WORLD_TO_3D, viewW, viewH, outXY)

    fun project3D(wx: Float, wy: Float, wz: Float, viewW: Float, viewH: Float, outXY: FloatArray): Boolean {
        val m = vpSnapshot
        val x = m[0] * wx + m[4] * wy + m[8] * wz + m[12]
        val y = m[1] * wx + m[5] * wy + m[9] * wz + m[13]
        val w = m[3] * wx + m[7] * wy + m[11] * wz + m[15]
        if (w <= 1e-4f) return false
        outXY[0] = (x / w * 0.5f + 0.5f) * viewW
        outXY[1] = (0.5f - y / w * 0.5f) * viewH
        return true
    }

    private fun setIdentity(m: FloatArray) {
        m.fill(0f)
        m[0] = 1f; m[5] = 1f; m[10] = 1f; m[15] = 1f
    }

    private fun perspectiveM(m: FloatArray, fovYDeg: Float, aspect: Float, near: Float, far: Float) {
        val f = 1f / tan(Math.toRadians(fovYDeg * 0.5)).toFloat()
        m.fill(0f)
        m[0] = f / aspect
        m[5] = f
        m[10] = (far + near) / (near - far)
        m[11] = -1f
        m[14] = (2f * far * near) / (near - far)
    }

    private fun lookAtM(
        m: FloatArray,
        ex: Float, ey: Float, ez: Float,
        cx: Float, cy: Float, cz: Float,
        ux: Float, uy: Float, uz: Float
    ) {
        var fx = cx - ex; var fy = cy - ey; var fz = cz - ez
        val fl = max(1e-6f, sqrt(fx * fx + fy * fy + fz * fz))
        fx /= fl; fy /= fl; fz /= fl

        var sx = fy * uz - fz * uy
        var sy = fz * ux - fx * uz
        var sz = fx * uy - fy * ux
        val sl = max(1e-6f, sqrt(sx * sx + sy * sy + sz * sz))
        sx /= sl; sy /= sl; sz /= sl

        val u2x = sy * fz - sz * fy
        val u2y = sz * fx - sx * fz
        val u2z = sx * fy - sy * fx

        m[0] = sx;  m[4] = sy;  m[8] = sz;   m[12] = -(sx * ex + sy * ey + sz * ez)
        m[1] = u2x; m[5] = u2y; m[9] = u2z;  m[13] = -(u2x * ex + u2y * ey + u2z * ez)
        m[2] = -fx; m[6] = -fy; m[10] = -fz; m[14] = (fx * ex + fy * ey + fz * ez)
        m[3] = 0f;  m[7] = 0f;  m[11] = 0f;  m[15] = 1f
    }

    private fun multiplyMM(out: FloatArray, a: FloatArray, b: FloatArray) {
        for (c in 0 until 4) {
            val c4 = c * 4
            for (r in 0 until 4) {
                out[c4 + r] =
                    a[r] * b[c4] +
                    a[4 + r] * b[c4 + 1] +
                    a[8 + r] * b[c4 + 2] +
                    a[12 + r] * b[c4 + 3]
            }
        }
    }
}
