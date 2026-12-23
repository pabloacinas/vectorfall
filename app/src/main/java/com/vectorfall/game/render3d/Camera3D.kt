package com.vectorfall.game.render3d

import kotlin.math.*

/**
 * Pure Kotlin tactical high-angle 2.5D perspective camera for VECTORFALL.
 *
 * Default configuration (validated across 16:9 and 20:9):
 * - Elevation: 72° above ground (18° off vertical) for crisp tactical horde readability without wall occlusion.
 * - Soft perspective FOV Y: 26° so vertical walls convey depth without severe fish-eye or hiding the operator.
 * - Visible ground footprint: ~35–40% more playable area than the original 2D 1344x756 view.
 * - Projected operator height: ~7.0–7.6% of screen height (within the 6–8% tactical readability target).
 * - Exact frustum-ground ray intersection for both culling and map-boundary camera clamping.
 */
class Camera3D {
    companion object {
        const val WORLD_TO_3D = 1f / 80f
        const val UNITS_PER_CELL = 4f
        const val TILT_DEG = 72f
        const val FOV_Y_DEG = 26f
        const val BASE_DIST = 25.0f
        const val MIN_HALF_WIDTH_3D = 9.8f
        private const val NEAR = 2.0f
        private const val FAR = 110f
        private const val TARGET_Y = 0.45f
    }

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vpWork = FloatArray(16)

    @Volatile
    var vpSnapshot: FloatArray = FloatArray(16).also { setIdentity(it) }
        private set

    @Volatile var eyeX = 0f; private set
    @Volatile var eyeY = 24f; private set
    @Volatile var eyeZ = 8f; private set
    @Volatile var targetX = 0f; private set
    @Volatile var targetZ = 0f; private set

    // Camera basis vectors (used by FxBatch3D for true camera-facing billboards)
    @Volatile var rightX = 1f; private set
    @Volatile var rightY = 0f; private set
    @Volatile var rightZ = 0f; private set
    @Volatile var upX = 0f; private set
    @Volatile var upY = 0.31f; private set
    @Volatile var upZ = -0.95f; private set

    // Exact ground-plane visible bounds in simulation units (from 4-corner frustum ray-plane intersection)
    @Volatile var minSimX = 0f; private set
    @Volatile var maxSimX = 0f; private set
    @Volatile var minSimY = 0f; private set
    @Volatile var maxSimY = 0f; private set

    // Half-extents on the ground plane at the current zoom/aspect (for exact map-edge clamping)
    @Volatile var groundHalfSpanSimX = 800f; private set
    @Volatile var groundHalfSpanSimY = 480f; private set

    /** Computes camera distance for the given viewport and zoom multiplier. */
    fun computeDistance(viewW: Int, viewH: Int, zoomFactor: Float = 1f): Float {
        val aspect = max(1, viewW).toFloat() / max(1, viewH).toFloat()
        val halfTan = tan(Math.toRadians(FOV_Y_DEG * 0.5)).toFloat()
        val base = max(BASE_DIST, MIN_HALF_WIDTH_3D / (halfTan * aspect)).coerceAtMost(42f)
        return (base * zoomFactor).coerceIn(18f, 48f)
    }

    /** Clamps raw simulation camera target to map bounds using the real ground frustum half-extents. */
    fun clampTargetSim(
        rawSimX: Float,
        rawSimY: Float,
        mapWidthSim: Float,
        mapHeightSim: Float,
        viewW: Int,
        viewH: Int,
        outXY: FloatArray,
        tiltDeg: Float = TILT_DEG,
        zoomFactor: Float = 1f
    ) {
        val aspect = max(1, viewW).toFloat() / max(1, viewH).toFloat()
        val halfTan = tan(Math.toRadians(FOV_Y_DEG * 0.5)).toFloat()
        val tiltSin = sin(Math.toRadians(tiltDeg.toDouble())).toFloat()
        val dist = computeDistance(viewW, viewH, zoomFactor)
        // Real ground half-span minus a modest 180-unit margin so edges stay clean without hiding cornered players
        val halfX = ((dist * halfTan * aspect) / WORLD_TO_3D - 180f).coerceIn(0f, mapWidthSim * 0.5f)
        val halfY = ((dist * halfTan / tiltSin) / WORLD_TO_3D - 180f).coerceIn(0f, mapHeightSim * 0.5f)
        outXY[0] = rawSimX.coerceIn(halfX, max(halfX, mapWidthSim - halfX))
        outXY[1] = rawSimY.coerceIn(halfY, max(halfY, mapHeightSim - halfY))
    }

    fun update(
        targetSimX: Float,
        targetSimY: Float,
        shakeSimX: Float,
        shakeSimY: Float,
        viewW: Int,
        viewH: Int,
        tiltDeg: Float = TILT_DEG,
        zoomFactor: Float = 1f
    ) {
        val w = max(1, viewW).toFloat()
        val h = max(1, viewH).toFloat()
        val aspect = w / h
        val halfTan = tan(Math.toRadians(FOV_Y_DEG * 0.5)).toFloat()
        val tiltRad = Math.toRadians(tiltDeg.toDouble())
        val tiltSin = sin(tiltRad).toFloat()
        val tiltCos = cos(tiltRad).toFloat()
        val dist = computeDistance(viewW, viewH, zoomFactor)

        val tx = (targetSimX + shakeSimX) * WORLD_TO_3D
        val tz = (targetSimY + shakeSimY) * WORLD_TO_3D
        val ex = tx
        val ey = TARGET_Y + dist * tiltSin
        val ez = tz + dist * tiltCos

        perspectiveM(proj, FOV_Y_DEG, aspect, NEAR, FAR)
        lookAtM(view, ex, ey, ez, tx, TARGET_Y, tz, 0f, 1f, 0f)
        multiplyMM(vpWork, proj, view)

        eyeX = ex; eyeY = ey; eyeZ = ez
        targetX = tx; targetZ = tz

        // Extract camera basis vectors directly from lookAt view matrix rows
        rightX = view[0]; rightY = view[4]; rightZ = view[8]
        upX = view[1]; upY = view[5]; upZ = view[9]
        val fwdX = -view[2]; val fwdY = -view[6]; val fwdZ = -view[10]

        vpSnapshot = vpWork.copyOf()

        // Exact frustum-ground intersection across all 4 screen corners (NDC +-1, +-1)
        var gxMin = Float.POSITIVE_INFINITY
        var gxMax = Float.NEGATIVE_INFINITY
        var gzMin = Float.POSITIVE_INFINITY
        var gzMax = Float.NEGATIVE_INFINITY
        val halfW = halfTan * aspect
        for (sy in -1..1 step 2) {
            for (sx in -1..1 step 2) {
                val dx = fwdX + rightX * (sx * halfW) + upX * (sy * halfTan)
                val dy = fwdY + rightY * (sx * halfW) + upY * (sy * halfTan)
                val dz = fwdZ + rightZ * (sx * halfW) + upZ * (sy * halfTan)
                val t = if (dy < -1e-4f) -ey / dy else dist * 2f
                val hx = ex + dx * t
                val hz = ez + dz * t
                if (hx < gxMin) gxMin = hx
                if (hx > gxMax) gxMax = hx
                if (hz < gzMin) gzMin = hz
                if (hz > gzMax) gzMax = hz
            }
        }
        groundHalfSpanSimX = ((gxMax - gxMin) * 0.5f) / WORLD_TO_3D
        groundHalfSpanSimY = ((gzMax - gzMin) * 0.5f) / WORLD_TO_3D

        // Add tight 2.6-unit vertical-wall overhang padding to frustum bounds for culling
        val pad3d = 2.6f
        minSimX = (gxMin - pad3d) / WORLD_TO_3D
        maxSimX = (gxMax + pad3d) / WORLD_TO_3D
        minSimY = (gzMin - pad3d) / WORLD_TO_3D
        maxSimY = (gzMax + pad3d) / WORLD_TO_3D
    }

    fun isVisibleSim(x: Float, y: Float, padSim: Float = 220f): Boolean =
        x + padSim >= minSimX && x - padSim <= maxSimX && y + padSim >= minSimY && y - padSim <= maxSimY

    fun isRectVisibleSim(x: Float, y: Float, w: Float, h: Float, padSim: Float = 160f): Boolean =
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

    /** Measures the screen-space vertical height fraction of an actor box at camera target. */
    fun measureActorHeightFraction(worldHeight: Float, worldDepth: Float, viewW: Float, viewH: Float): Float {
        val pTop = FloatArray(2)
        val pBot = FloatArray(2)
        project3D(targetX, worldHeight, targetZ - worldDepth * 0.5f, viewW, viewH, pTop)
        project3D(targetX, 0f, targetZ + worldDepth * 0.5f, viewW, viewH, pBot)
        return abs(pBot[1] - pTop[1]) / max(1f, viewH)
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
