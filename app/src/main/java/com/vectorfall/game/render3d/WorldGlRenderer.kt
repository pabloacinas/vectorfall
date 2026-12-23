package com.vectorfall.game.render3d

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import com.vectorfall.game.engine.GameConfig
import com.vectorfall.game.engine.GameEngine
import com.vectorfall.game.entities.EnemyType
import com.vectorfall.game.entities.ParticleKind
import com.vectorfall.game.entities.PickupType
import com.vectorfall.game.maps.BoxPhase
import com.vectorfall.game.maps.InteractableKind
import com.vectorfall.game.maps.MapId
import com.vectorfall.game.weapons.WeaponId
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*
import kotlin.random.Random

/**
 * Full-game OpenGL ES 2.0 renderer for VECTORFALL.
 *
 * Features:
 * - High-angle tactical 2.5D perspective camera (72° elevation, 26° FOV, real frustum culling/clamping).
 * - UV + Albedo + Tangent-Space Normal Mapping PBR-lite shader for Búnker 17 (Poly Haven + ambientCG CC0).
 * - Deterministic Búnker 17 environmental ground decals (tire tracks, rubble, stencil arrows, casings).
 * - Textured CC0 Kenney Particle Pack 1.1 VFX (muzzle flashes anchored to barrel tip, smoke, fire, sparks, tracers).
 * - Fixed 60 Hz simulation step + zero-GC snapshot & batching.
 */
internal class WorldGlRenderer(
    private val assets: AssetManager,
    private val engine: GameEngine,
    private val onFrameReady: () -> Unit
) : GLSurfaceView.Renderer {

    val camera = Camera3D()
    private val snapshot = FrameSnapshot3D()
    private val meshes = HashMap<String, Mesh3D>()
    private val fx = FxBatch3D(12288)
    private var builtMap: MapScene3D.BuiltMap? = null
    private var builtMapVersion = -1
    private var builtSpawnPts: FloatArray = FloatArray(0)

    // Material textures (loaded from assets/textures3d/)
    private var texFloorAlbedo = 0
    private var texFloorNrm = 0
    private var texWallAlbedo = 0
    private var texWallNrm = 0
    private var texMetalAlbedo = 0
    private var texMetalNrm = 0
    private var texDecals = 0
    private var texVfx = 0

    private var meshProg = 0
    private var uModel = 0
    private var uCamera = 0
    private var uTheme = 0
    private var uPower = 0
    private var uHellhound = 0
    private var uFlash = 0
    private var uStun = 0
    private var uBurn = 0
    private var uDarken = 0
    private var uAlpha = 0
    private var uCutaway = 0
    private var uPlayerPos = 0
    private var uPlayerAim = 0
    private var uEyePos = 0
    private var uTint = 0
    private var uEmissive = 0
    private var uFogCenter = 0
    private var uTexMix = 0
    private var uNormStr = 0
    private var uAlbedoTex = 0
    private var uNormalTex = 0
    private var uLights = 0
    private var uLightCols = 0
    private var uShadows = 0
    private var uShadowCount = 0

    private var fxProg = 0
    private var uFxCamera = 0
    private var uFxTex = 0
    private var uFxUseTex = 0

    private var viewW = 1280
    private var viewH = 720
    private var lastNs = 0L
    private var accumulator = 0f
    private val rng = Random(1337)

    private val lightPos = FloatArray(12)
    private val lightCol = FloatArray(12)
    private val shadowBuf = FloatArray(24)
    private val muzzlePos = FloatArray(3)

    private val shadowIdx = IntArray(GameConfig.MAX_ENEMIES)
    private val shadowDist = FloatArray(GameConfig.MAX_ENEMIES)

    private fun compileShader(type: Int, source: String): Int {
        val id = glCreateShader(type)
        glShaderSource(id, source)
        glCompileShader(id)
        val ok = IntArray(1)
        glGetShaderiv(id, GL_COMPILE_STATUS, ok, 0)
        check(ok[0] != 0) { "Shader compile failed:\n${glGetShaderInfoLog(id)}" }
        return id
    }

    private fun linkProgram(vs: String, fs: String, attribs: List<String>): Int {
        val prog = glCreateProgram()
        val v = compileShader(GL_VERTEX_SHADER, vs)
        val f = compileShader(GL_FRAGMENT_SHADER, fs)
        glAttachShader(prog, v)
        glAttachShader(prog, f)
        for (i in attribs.indices) glBindAttribLocation(prog, i, attribs[i])
        glLinkProgram(prog)
        val ok = IntArray(1)
        glGetProgramiv(prog, GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { "Program link failed:\n${glGetProgramInfoLog(prog)}" }
        glDeleteShader(v)
        glDeleteShader(f)
        return prog
    }

    private fun loadTexture(assetPath: String, repeat: Boolean, useMipmaps: Boolean = true): Int {
        val id = IntArray(1)
        glGenTextures(1, id, 0)
        glBindTexture(GL_TEXTURE_2D, id[0])
        val wrap = if (repeat) GL_REPEAT else GL_CLAMP_TO_EDGE
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, wrap)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, wrap)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, if (useMipmaps) GL_LINEAR_MIPMAP_LINEAR else GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        val bmp = assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
        check(bmp != null) { "Missing texture asset: $assetPath" }
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, bmp, 0)
        if (useMipmaps) glGenerateMipmap(GL_TEXTURE_2D)
        bmp.recycle()
        return id[0]
    }

    private fun bindMaterial(albedoTex: Int, nrmTex: Int, texMix: Float, normStr: Float) {
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D, albedoTex)
        glActiveTexture(GL_TEXTURE1)
        glBindTexture(GL_TEXTURE_2D, nrmTex)
        glUniform1f(uTexMix, texMix)
        glUniform1f(uNormStr, if (snapshot.quality == 0) 0f else normStr)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        meshes.clear()
        builtMap = null
        builtMapVersion = -1

        meshProg = linkProgram(MESH_VERT_SHADER, MESH_FRAG_SHADER, listOf("position", "normal", "color", "texcoord"))
        uModel = glGetUniformLocation(meshProg, "uModel")
        uCamera = glGetUniformLocation(meshProg, "uCamera")
        uTheme = glGetUniformLocation(meshProg, "uTheme")
        uPower = glGetUniformLocation(meshProg, "uPower")
        uHellhound = glGetUniformLocation(meshProg, "uHellhound")
        uFlash = glGetUniformLocation(meshProg, "uFlash")
        uStun = glGetUniformLocation(meshProg, "uStun")
        uBurn = glGetUniformLocation(meshProg, "uBurn")
        uDarken = glGetUniformLocation(meshProg, "uDarken")
        uAlpha = glGetUniformLocation(meshProg, "uAlpha")
        uCutaway = glGetUniformLocation(meshProg, "uCutaway")
        uPlayerPos = glGetUniformLocation(meshProg, "uPlayerPos")
        uPlayerAim = glGetUniformLocation(meshProg, "uPlayerAim")
        uEyePos = glGetUniformLocation(meshProg, "uEyePos")
        uTint = glGetUniformLocation(meshProg, "uTint")
        uEmissive = glGetUniformLocation(meshProg, "uEmissive")
        uFogCenter = glGetUniformLocation(meshProg, "uFogCenter")
        uTexMix = glGetUniformLocation(meshProg, "uTexMix")
        uNormStr = glGetUniformLocation(meshProg, "uNormStr")
        uAlbedoTex = glGetUniformLocation(meshProg, "uAlbedoTex")
        uNormalTex = glGetUniformLocation(meshProg, "uNormalTex")
        uLights = glGetUniformLocation(meshProg, "uLights[0]")
        uLightCols = glGetUniformLocation(meshProg, "uLightCols[0]")
        uShadows = glGetUniformLocation(meshProg, "uShadows[0]")
        uShadowCount = glGetUniformLocation(meshProg, "uShadowCount")

        fxProg = linkProgram(FX_VERT_SHADER, FX_FRAG_SHADER, listOf("position", "texcoord", "color"))
        uFxCamera = glGetUniformLocation(fxProg, "uCamera")
        uFxTex = glGetUniformLocation(fxProg, "uFxTex")
        uFxUseTex = glGetUniformLocation(fxProg, "uUseTex")

        texFloorAlbedo = loadTexture("textures3d/bunker_floor_albedo.jpg", repeat = true)
        texFloorNrm = loadTexture("textures3d/bunker_floor_nrm.jpg", repeat = true)
        texWallAlbedo = loadTexture("textures3d/bunker_wall_albedo.jpg", repeat = true)
        texWallNrm = loadTexture("textures3d/bunker_wall_nrm.jpg", repeat = true)
        texMetalAlbedo = loadTexture("textures3d/bunker_metal_albedo.jpg", repeat = true)
        texMetalNrm = loadTexture("textures3d/bunker_metal_nrm.jpg", repeat = true)
        texDecals = loadTexture("textures3d/bunker_decals.png", repeat = false)
        texVfx = loadTexture("textures3d/vfx_atlas.png", repeat = false, useMipmaps = false)

        glEnable(GL_DEPTH_TEST)
        glDepthFunc(GL_LEQUAL)
        glDisable(GL_CULL_FACE)

        for (name in MapScene3D.requiredModels()) {
            meshes[name] = Mesh3D(assets, name)
        }
        lastNs = 0L
        accumulator = 0f
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        viewW = max(1, w)
        viewH = max(1, h)
        glViewport(0, 0, viewW, viewH)
        engine.onResize(viewW, viewH)
    }

    private fun ensureBuiltMap() {
        if (builtMap != null && builtMapVersion == snapshot.mapVersion) return
        synchronized(engine) {
            builtMap = MapScene3D.build(engine.map)
            val sps = engine.map.spawnPoints
            builtSpawnPts = FloatArray(sps.size * 2)
            for (i in sps.indices) {
                builtSpawnPts[i * 2] = sps[i].x
                builtSpawnPts[i * 2 + 1] = sps[i].y
            }
            builtMapVersion = snapshot.mapVersion
        }
    }

    private fun setInstance(
        flash: Float = 0f,
        stun: Float = 0f,
        burn: Float = 0f,
        darken: Float = 0f,
        alpha: Float = 1f,
        cutaway: Float = 0f,
        tintR: Float = 0f, tintG: Float = 0f, tintB: Float = 0f, tintA: Float = 0f,
        emissive: Float = 1f
    ) {
        glUniform1f(uFlash, flash)
        glUniform1f(uStun, stun)
        glUniform1f(uBurn, burn)
        glUniform1f(uDarken, darken)
        glUniform1f(uAlpha, alpha)
        glUniform1f(uCutaway, cutaway)
        glUniform4f(uTint, tintR, tintG, tintB, tintA)
        glUniform1f(uEmissive, emissive)
        if (alpha < 0.99f) {
            glEnable(GL_BLEND)
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)
        } else {
            glDisable(GL_BLEND)
        }
    }

    private fun populateLightsAndShadows() {
        val s = Camera3D.WORLD_TO_3D
        val px3 = snapshot.px * s
        val pz3 = snapshot.py * s

        // Light 0: warm muzzle burst / tactical weapon light
        val muzzle = (snapshot.pMuzzle / 0.055f).coerceIn(0f, 1f)
        val aimX = cos(snapshot.pAimAngle)
        val aimZ = sin(snapshot.pAimAngle)
        lightPos[0] = px3 + aimX * (1.15f - muzzle * 0.35f)
        lightPos[1] = 1.25f
        lightPos[2] = pz3 + aimZ * (1.15f - muzzle * 0.35f)
        if (muzzle > 0.05f) {
            lightCol[0] = 0.95f * muzzle + 0.18f
            lightCol[1] = 0.65f * muzzle + 0.16f
            lightCol[2] = 0.28f * muzzle + 0.10f
        } else {
            lightCol[0] = 0.22f; lightCol[1] = 0.20f; lightCol[2] = 0.14f
        }

        for (k in 1..3) {
            lightPos[k * 3] = 999f; lightPos[k * 3 + 1] = 2f; lightPos[k * 3 + 2] = 999f
            lightCol[k * 3] = 0f; lightCol[k * 3 + 1] = 0f; lightCol[k * 3 + 2] = 0f
        }

        if (snapshot.quality > 0) {
            var nextLight = 1
            for (i in 0 until snapshot.stationCount) {
                val st = snapshot.stations[i]
                if (st.kind == InteractableKind.LASER_TRAP && st.activeTimer > 0f) {
                    lightPos[3] = (st.trapX + st.trapW * 0.5f) * s
                    lightPos[4] = 1.4f
                    lightPos[5] = (st.trapY + st.trapH * 0.5f) * s
                    lightCol[3] = 0.1f; lightCol[4] = 0.72f; lightCol[5] = 0.92f
                    nextLight = 2
                    break
                }
            }

            for (slot in nextLight..3) {
                var bestIdx = -1
                var bestDist = Float.MAX_VALUE
                for (i in 0 until snapshot.stationCount) {
                    val st = snapshot.stations[i]
                    if (!snapshot.unlockedZones[st.zoneId.coerceIn(0, 7)]) continue
                    if (!camera.isVisibleSim(st.x, st.y, 180f)) continue
                    val sx = st.x * s; val sz = st.y * s
                    var used = false
                    for (prev in 1 until slot) {
                        if (abs(lightPos[prev * 3] - sx) < 0.05f && abs(lightPos[prev * 3 + 2] - sz) < 0.05f) used = true
                    }
                    if (used) continue
                    val d = (sx - px3) * (sx - px3) + (sz - pz3) * (sz - pz3)
                    if (d < bestDist) {
                        bestDist = d
                        bestIdx = i
                    }
                }
                if (bestIdx >= 0) {
                    val st = snapshot.stations[bestIdx]
                    val powered = !st.requiresPower || snapshot.powerOn
                    lightPos[slot * 3] = st.x * s
                    lightPos[slot * 3 + 1] = 1.45f
                    lightPos[slot * 3 + 2] = st.y * s
                    if (!powered) {
                        lightCol[slot * 3] = 0.42f; lightCol[slot * 3 + 1] = 0.08f; lightCol[slot * 3 + 2] = 0.05f
                    } else when (st.kind) {
                        InteractableKind.CRYO -> { lightCol[slot * 3] = 0.10f; lightCol[slot * 3 + 1] = 0.48f; lightCol[slot * 3 + 2] = 0.64f }
                        InteractableKind.BRAZIER -> { lightCol[slot * 3] = 0.78f; lightCol[slot * 3 + 1] = 0.34f; lightCol[slot * 3 + 2] = 0.08f }
                        InteractableKind.PACK_A_PUNCH -> { lightCol[slot * 3] = 0.46f; lightCol[slot * 3 + 1] = 0.14f; lightCol[slot * 3 + 2] = 0.66f }
                        InteractableKind.PERK_MACHINE -> { lightCol[slot * 3] = 0.14f; lightCol[slot * 3 + 1] = 0.44f; lightCol[slot * 3 + 2] = 0.22f }
                        InteractableKind.TELEPORTER -> { lightCol[slot * 3] = 0.12f; lightCol[slot * 3 + 1] = 0.56f; lightCol[slot * 3 + 2] = 0.52f }
                        InteractableKind.SUPPLY -> { lightCol[slot * 3] = 0.24f; lightCol[slot * 3 + 1] = 0.38f; lightCol[slot * 3 + 2] = 0.18f }
                        InteractableKind.POWER_SWITCH -> { lightCol[slot * 3] = 0.58f; lightCol[slot * 3 + 1] = 0.44f; lightCol[slot * 3 + 2] = 0.12f }
                        else -> { lightCol[slot * 3] = 0.48f; lightCol[slot * 3 + 1] = 0.34f; lightCol[slot * 3 + 2] = 0.12f }
                    }
                }
            }
        }

        // Contact shadows: slot 0 = player, remaining slots = nearest visible enemies (max 3 on Low, 11 otherwise)
        shadowBuf[0] = px3
        shadowBuf[1] = pz3
        var count = 1
        var cand = 0
        for (i in 0 until snapshot.enemyCount) {
            val e = snapshot.enemies[i]
            if (!camera.isVisibleSim(e.x, e.y, 120f)) continue
            shadowIdx[cand] = i
            shadowDist[cand] = (e.x - snapshot.px) * (e.x - snapshot.px) + (e.y - snapshot.py) * (e.y - snapshot.py)
            cand++
        }
        val take = min(if (snapshot.quality == 0) 3 else 11, cand)
        for (k in 0 until take) {
            var minPos = k
            for (j in k + 1 until cand) {
                if (shadowDist[j] < shadowDist[minPos]) minPos = j
            }
            val ti = shadowIdx[k]; shadowIdx[k] = shadowIdx[minPos]; shadowIdx[minPos] = ti
            val td = shadowDist[k]; shadowDist[k] = shadowDist[minPos]; shadowDist[minPos] = td
            val e = snapshot.enemies[shadowIdx[k]]
            shadowBuf[count * 2] = e.x * s
            shadowBuf[count * 2 + 1] = e.y * s
            count++
        }
        for (k in count until 12) {
            shadowBuf[k * 2] = 999f
            shadowBuf[k * 2 + 1] = 999f
        }

        glUniform3fv(uLights, 4, lightPos, 0)
        glUniform3fv(uLightCols, 4, lightCol, 0)
        glUniform2fv(uShadows, 12, shadowBuf, 0)
        glUniform1i(uShadowCount, count)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val rawDt = if (lastNs == 0L) 0f else ((nowNs - lastNs) * 1e-9f).coerceIn(0f, GameConfig.MAX_FRAME_DT)
        lastNs = nowNs
        accumulator += rawDt

        val fixedDt = GameConfig.FIXED_DT
        synchronized(engine) {
            var steps = 0
            while (accumulator >= fixedDt && steps < 4) {
                engine.update(fixedDt)
                accumulator -= fixedDt
                steps++
            }
            snapshot.capture(engine, viewW, viewH, camera)
        }

        if (!snapshot.isWorldActive) {
            glClearColor(0.02f, 0.024f, 0.032f, 1f)
            glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
            onFrameReady()
            return
        }

        ensureBuiltMap()
        val map = builtMap ?: return

        val shakeX = if (snapshot.shakeAmp > 0.2f) (rng.nextFloat() * 2f - 1f) * snapshot.shakeAmp else 0f
        val shakeY = if (snapshot.shakeAmp > 0.2f) (rng.nextFloat() * 2f - 1f) * snapshot.shakeAmp else 0f
        camera.update(snapshot.camX, snapshot.camY, shakeX, shakeY, viewW, viewH)
        onFrameReady()

        val theme = snapshot.mapId.ordinal
        val isBunker = theme == 0
        when (theme) {
            0 -> glClearColor(0.038f, 0.040f, 0.036f, 1f)
            1 -> glClearColor(0.015f, 0.034f, 0.052f, 1f)
            else -> glClearColor(0.032f, 0.020f, 0.018f, 1f)
        }
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)

        val s = Camera3D.WORLD_TO_3D
        val px3 = snapshot.px * s
        val pz3 = snapshot.py * s

        glUseProgram(meshProg)
        for (i in 0..3) glEnableVertexAttribArray(i)
        glUniform1i(uAlbedoTex, 0)
        glUniform1i(uNormalTex, 1)
        glUniformMatrix4fv(uCamera, 1, false, camera.vpSnapshot, 0)
        glUniform1f(uTheme, theme.toFloat())
        glUniform1f(uPower, if (snapshot.powerOn) 1f else 0f)
        glUniform1f(uHellhound, if (snapshot.hellhoundWave) 1f else 0f)
        glUniform2f(uPlayerPos, px3, pz3)
        glUniform2f(uPlayerAim, cos(snapshot.pAimAngle), sin(snapshot.pAimAngle))
        glUniform3f(uEyePos, camera.eyeX, camera.eyeY, camera.eyeZ)
        glUniform2f(uFogCenter, camera.targetX, camera.targetZ)
        populateLightsAndShadows()

        // 1. Floor cells
        setInstance()
        bindMaterial(texFloorAlbedo, texFloorNrm, if (isBunker) 0.90f else 0f, if (isBunker) 0.72f else 0f)
        for (cell in map.floors) {
            if (!camera.isVisibleSim(cell.simX, cell.simY, 220f)) continue
            val locked = !snapshot.unlockedZones[cell.zoneId.coerceIn(0, 7)]
            glUniform1f(uDarken, if (locked) 0.54f else 0f)
            meshes[cell.model]?.draw(uModel, cell.x3d, 0f, cell.z3d, cell.yawDeg)
        }

        // 2. Spawn vents
        setInstance(emissive = 0.5f)
        bindMaterial(texMetalAlbedo, texMetalNrm, if (isBunker) 0.80f else 0f, if (isBunker) 0.55f else 0f)
        val ventMesh = meshes[MapScene3D.ventModel(snapshot.mapId)]
        if (ventMesh != null) {
            var i = 0
            while (i < builtSpawnPts.size) {
                val sx = builtSpawnPts[i]; val sy = builtSpawnPts[i + 1]
                if (camera.isVisibleSim(sx, sy, 120f)) {
                    ventMesh.draw(uModel, sx * s, 0.02f, sy * s)
                }
                i += 2
            }
        }

        // 3. Recessed void bays
        setInstance(darken = 0.18f)
        bindMaterial(texWallAlbedo, texWallNrm, if (isBunker) 0.85f else 0f, if (isBunker) 0.65f else 0f)
        for (v in map.voids) {
            if (!camera.isVisibleSim(v.simX, v.simY, 220f)) continue
            meshes[v.model]?.draw(uModel, v.x3d, 0f, v.z3d)
        }

        // 4. Walls (concrete texture + cutaway) & cover props (metal/wood wear, solid)
        setInstance()
        var boundCoverMat = false
        bindMaterial(texWallAlbedo, texWallNrm, if (isBunker) 0.88f else 0f, if (isBunker) 0.70f else 0f)
        for (w in map.walls) {
            if (!camera.isVisibleSim(w.simX, w.simY, 300f)) continue
            if (w.isCover && !boundCoverMat) {
                bindMaterial(texMetalAlbedo, texMetalNrm, if (isBunker) 0.72f else 0f, if (isBunker) 0.52f else 0f)
                boundCoverMat = true
            } else if (!w.isCover && boundCoverMat) {
                bindMaterial(texWallAlbedo, texWallNrm, if (isBunker) 0.88f else 0f, if (isBunker) 0.70f else 0f)
                boundCoverMat = false
            }
            glUniform1f(uCutaway, if (w.isCover) 0f else 1f)
            meshes[w.model]?.draw(
                uModel, w.x3d, 0f, w.z3d, w.yawDeg,
                sx = w.scaleX, sy = w.scaleY, sz = w.scaleZ
            )
        }

        // 5. Closed / animating blast doors
        bindMaterial(texMetalAlbedo, texMetalNrm, if (isBunker) 0.82f else 0f, if (isBunker) 0.60f else 0f)
        val gateMesh = meshes[MapScene3D.gateModel(snapshot.mapId)]
        if (gateMesh != null) {
            for (i in 0 until snapshot.doorCount) {
                val d = snapshot.doors[i]
                if (d.isOpen && d.openAnim <= 0.01f) continue
                val cx = d.x + d.w * 0.5f; val cy = d.y + d.h * 0.5f
                if (!camera.isVisibleSim(cx, cy, 280f)) continue
                val vertical = d.h > d.w
                val len3d = (if (vertical) d.h else d.w) * s
                val sink = if (d.isOpen) (1f - d.openAnim) * -2.75f else 0f
                setInstance(cutaway = if (d.isOpen) 0f else 1f, emissive = 1.0f)
                gateMesh.draw(
                    uModel, cx * s, sink, cy * s,
                    yawDeg = if (vertical) 90f else 0f,
                    sx = len3d / 4f, sy = 1f, sz = 1f
                )
            }
        }

        // 6. Stations & Interactables
        bindMaterial(texMetalAlbedo, texMetalNrm, if (isBunker) 0.66f else 0f, if (isBunker) 0.44f else 0f)
        val stSc = MapScene3D.STATION_SCALE
        for (i in 0 until snapshot.stationCount) {
            val st = snapshot.stations[i]
            if (!snapshot.unlockedZones[st.zoneId.coerceIn(0, 7)]) continue
            if (!camera.isVisibleSim(st.x, st.y, 180f)) continue
            val powered = !st.requiresPower || snapshot.powerOn
            val alpha = if (st.used && st.kind == InteractableKind.SALVAGE) 0.52f else 1f
            val activeGlow = if (st.activeTimer > 0f) 1.55f else if (powered) 0.95f else 0.35f
            setInstance(darken = if (!powered) 0.42f else 0f, alpha = alpha, emissive = activeGlow)
            val mesh = meshes[MapScene3D.stationModel(st.kind)]
            mesh?.draw(uModel, st.x * s, 0f, st.y * s, sx = stSc, sy = stSc, sz = stSc)

            if (st.kind == InteractableKind.WALL_WEAPON && st.weaponId != null) {
                val wm = meshes[MapScene3D.weaponModel(st.weaponId!!)]
                val bob = 1.02f + sin(snapshot.uiTime * 2.5f + i) * 0.05f
                setInstance(emissive = 1.0f)
                wm?.draw(uModel, st.x * s, bob, st.y * s, yawDeg = (snapshot.uiTime * 35f) % 360f, sx = 1.05f, sy = 1.05f, sz = 1.05f)
            } else if (st.kind == InteractableKind.MYSTERY_BOX && st.boxPhase != BoxPhase.IDLE) {
                val wpn = if (st.boxPhase == BoxPhase.ROLLING) st.boxDisplayWeapon else st.boxResultWeapon
                val wm = meshes[MapScene3D.weaponModel(wpn)]
                setInstance(emissive = 1.35f)
                wm?.draw(uModel, st.x * s, 1.38f + sin(snapshot.uiTime * 6f) * 0.08f, st.y * s,
                    yawDeg = (snapshot.uiTime * 140f) % 360f, sx = 1.15f, sy = 1.15f, sz = 1.15f)
            }
        }

        // 7. Pickups, mines & flying grenades
        bindMaterial(texMetalAlbedo, texMetalNrm, if (isBunker) 0.45f else 0f, if (isBunker) 0.25f else 0f)
        for (i in 0 until snapshot.pickupCount) {
            val pk = snapshot.pickups[i]
            if (!camera.isVisibleSim(pk.x, pk.y, 120f)) continue
            val bob = 0.24f + sin(pk.age * 5.2f) * 0.08f
            val spin = (pk.age * if (pk.type.isZombiesDrop) 115f else 55f) % 360f
            val isDrop = pk.type.isZombiesDrop || pk.type == PickupType.RAPID_FIRE || pk.type == PickupType.OVERDRIVE
            if (isDrop) {
                setInstance(
                    tintR = FxBatch3D.red(pk.color),
                    tintG = FxBatch3D.green(pk.color),
                    tintB = FxBatch3D.blue(pk.color),
                    tintA = 0.60f,
                    emissive = 1.45f
                )
            } else {
                setInstance(emissive = 1.0f)
            }
            val sc = if (pk.type.isZombiesDrop) 0.90f else 0.80f
            meshes[MapScene3D.pickupModel(pk.type)]?.draw(uModel, pk.x * s, bob, pk.y * s, yawDeg = spin, sx = sc, sy = sc, sz = sc)
        }

        val mineMesh = meshes["prop_mine"]
        if (mineMesh != null) {
            for (i in 0 until snapshot.mineCount) {
                val mn = snapshot.mines[i]
                if (!camera.isVisibleSim(mn.x, mn.y, 100f)) continue
                setInstance(emissive = if (mn.armed) 1.5f else 0.7f)
                mineMesh.draw(uModel, mn.x * s, 0.02f, mn.y * s, sx = 0.85f, sy = 0.85f, sz = 0.85f)
            }
        }

        val grenMesh = meshes["pickup_grenade"]
        if (grenMesh != null) {
            setInstance(emissive = 1.0f)
            for (i in 0 until snapshot.grenadeCount) {
                val g = snapshot.grenades[i]
                if (g.aiming) continue
                val t = ((1.2f - g.fuse) / 1.2f).coerceIn(0f, 1f)
                val gx = g.ox + (g.x - g.ox) * t
                val gy = g.oy + (g.y - g.oy) * t
                val arc = sin(t * PI.toFloat()) * 2.0f
                grenMesh.draw(uModel, gx * s, arc + 0.10f, gy * s, yawDeg = t * 540f, pitchDeg = t * 360f, sx = 0.75f, sy = 0.75f, sz = 0.75f)
            }
            // M-6 Grenade Launcher rounds: real spinning 3D grenade shells flying in a tactical parabolic arc
            setInstance(tintR = 1f, tintG = 0.42f, tintB = 0.14f, tintA = 0.30f, emissive = 1.35f)
            for (i in 0 until snapshot.pBulletCount) {
                val b = snapshot.pBullets[i]
                if (!b.isLauncher) continue
                val flightT = ((1f - b.lifeRatio) * 2.4f).coerceIn(0f, 1f)
                val arcY = 0.96f + sin(flightT * PI.toFloat()) * 1.15f
                val spin = (1f - b.lifeRatio) * 1450f + i * 70f
                grenMesh.draw(
                    uModel, b.x * s, arcY, b.y * s,
                    yawDeg = spin, pitchDeg = spin * 0.72f, rollDeg = spin * 0.45f,
                    sx = 1.05f, sy = 1.05f, sz = 1.05f
                )
            }
        }

        // 8. Fallen corpses: directional knockback ragdoll tumble + ground bounce + ash sink dissolve
        bindMaterial(texMetalAlbedo, texMetalNrm, if (isBunker) 0.34f else 0f, if (isBunker) 0.25f else 0f)
        val maxFallenAge = if (snapshot.quality == 0) 3.0f else 5.0f
        for (i in 0 until snapshot.fallenCount) {
            val f = snapshot.fallen[i]
            if (!camera.isVisibleSim(f.x, f.y, 160f)) continue
            val mName = when (f.row) {
                3 -> "enemy_wanderer"
                4 -> "enemy_splitter"
                5 -> "enemy_hound"
                6 -> "enemy_orbiter"
                7 -> "enemy_bomber"
                8 -> "enemy_brute"
                9 -> "enemy_phantom"
                10 -> "boss_verdugo"
                11 -> "boss_portador"
                12 -> "boss_coronel"
                13 -> "enemy_parasite"
                else -> if (theme == 1) "helix_zombie" else if (theme == 2) "enemy_crypt_zombie" else "zombie"
            }
            val baseScale = when (f.row) {
                10, 11, 12 -> 1.16f
                8 -> 1.02f
                5 -> 0.80f
                13 -> 0.62f
                else -> (f.size / 26f).coerceIn(0.64f, 0.94f)
            }
            // Phase 1 (0..0.42s): backward knockback launch & tumble; Phase 2 (0.42..0.58s): ground bounce
            val tFall = (f.age / 0.42f).coerceIn(0f, 1f)
            val easeOut = 1f - (1f - tFall) * (1f - tFall)
            val kbDist = (if (f.row in 10..12) 0.48f else 0.88f) * easeOut
            val fx3 = f.x * s - cos(f.angle) * kbDist
            val fz3 = f.y * s - sin(f.angle) * kbDist
            val hop = sin(tFall * PI.toFloat()) * (if (f.row in 10..12) 0.22f else 0.42f)
            val bounce = if (f.age in 0.42f..0.58f) sin(((f.age - 0.42f) / 0.16f) * PI.toFloat()) * 0.10f else 0f
            val dissolveStart = maxFallenAge - 1.35f
            val dissolveT = ((f.age - dissolveStart) / 1.35f).coerceIn(0f, 1f)
            val sinkY = dissolveT * 0.32f
            val y3 = (0.10f + hop + bounce - sinkY).coerceAtLeast(-0.22f)
            val sideSign = if ((i and 1) == 0) 1f else -1f
            val pitch = -90f * easeOut
            val roll = sideSign * 26f * easeOut
            val flashHit = (1f - f.age * 7.5f).coerceIn(0f, 0.70f)
            val alpha = ((1f - dissolveT) * 0.90f).coerceIn(0f, 0.90f)

            setInstance(flash = flashHit, darken = 0.28f + 0.32f * easeOut, alpha = alpha, emissive = 0.18f)
            meshes[mName]?.draw(
                uModel, fx3, y3, fz3,
                yawDeg = -f.angle * 57.29578f + sideSign * 18f * easeOut,
                sx = baseScale, sy = baseScale, sz = baseScale,
                pitchDeg = pitch, rollDeg = roll
            )
        }

        // 9. Active enemies & bosses (subtle armor/cloth wear so silhouettes pop against concrete)
        val eliteMesh = meshes["elite_plate"]
        for (i in 0 until snapshot.enemyCount) {
            val e = snapshot.enemies[i]
            if (!camera.isVisibleSim(e.x, e.y, 180f)) continue
            val mName = MapScene3D.enemyModel(snapshot.mapId, e.type, e.bossVariant, e.isHellhound)
            val mesh = meshes[mName] ?: continue
            val scale = MapScene3D.enemyScale(e.type, e.isHellhound)
            val yaw = -e.facing * 57.29578f
            val clip = when {
                e.recovery > 0.25f || e.isCharging -> 2
                e.speedSq > 250f -> 1
                else -> 0
            }
            val animTime = if (e.stun > 0f) e.age * 0.15f else e.age
            val isPhantom = e.type == EnemyType.PHANTOM
            val blink = if (isPhantom) e.phaseBlinkAlpha.coerceIn(0.25f, 1f) else 1f
            setInstance(
                flash = if (e.hitFlash > 0.45f) 1f else 0f,
                stun = if (e.stun > 0f) 0.72f else 0f,
                burn = if (e.burn > 0f) 0.65f else 0f,
                alpha = blink,
                emissive = if (e.type == EnemyType.BOSS || e.elite) 1.20f else 0.85f
            )
            mesh.draw(uModel, e.x * s, 0f, e.y * s, yawDeg = yaw, sx = scale, sy = scale, sz = scale, clip = clip, time = animTime)

            if (e.elite && eliteMesh != null) {
                val h = if (e.type == EnemyType.BRUTE) 2.55f else 1.85f
                setInstance(emissive = 1.45f)
                eliteMesh.draw(uModel, e.x * s, h + sin(snapshot.uiTime * 5f + i) * 0.06f, e.y * s,
                    yawDeg = yaw, sx = 0.72f, sy = 0.72f, sz = 0.72f)
            }
        }

        // 10. Operator CENIZA-1 (scale 0.74 -> 1.49m tall, exact weapon muzzle anchor)
        val recoil = (snapshot.pMuzzle / 0.055f).coerceIn(0f, 1f) * 0.12f
        val heroMesh = meshes["ceniza"]
        if (heroMesh != null) {
            val weaponMesh = meshes[MapScene3D.weaponModel(snapshot.pWeapon, snapshot.pNeedsKnife)]
            val moving = snapshot.pSpeedSq > 400f
            val legClip = if (moving) 1 else 0
            val upperClip = if (snapshot.pMuzzle > 0f) 2 else if (moving) 1 else 0
            val legTime = if (snapshot.pIsDashing) snapshot.time * 2.1f else snapshot.time
            val upperTime = if (upperClip == 2) (0.055f - snapshot.pMuzzle).coerceAtLeast(0f) * 3.8f else snapshot.time
            val lean = if (snapshot.pIsDashing) -14f else 0f
            setInstance(
                flash = if (snapshot.pHurt > 0.6f) 0.9f else 0f,
                emissive = if (snapshot.pOverdrive) 1.35f else 0.95f
            )
            heroMesh.drawOperator(
                uModel, px3, pz3,
                moveYawDeg = -snapshot.pMoveAngle * 57.29578f,
                aimYawDeg = -snapshot.pAimAngle * 57.29578f,
                scale = MapScene3D.HERO_SCALE,
                legClip = legClip, upperClip = upperClip,
                legTime = legTime, upperTime = upperTime,
                weaponMesh = weaponMesh,
                recoilKick = recoil,
                dashLeanDeg = lean
            )
        }

        Mesh3D.computeMuzzleWorldPos(px3, pz3, snapshot.pAimAngle, MapScene3D.HERO_SCALE, snapshot.pWeapon, recoil, muzzlePos)

        // 11. Decals & Textured CC0 VFX passes
        drawFxPasses(map, s, px3, pz3)
    }

    private fun drawFxPasses(map: MapScene3D.BuiltMap, s: Float, px3: Float, pz3: Float) {
        glUseProgram(fxProg)
        glDisableVertexAttribArray(3)
        glEnableVertexAttribArray(0)
        glEnableVertexAttribArray(1)
        glEnableVertexAttribArray(2)
        glUniformMatrix4fv(uFxCamera, 1, false, camera.vpSnapshot, 0)
        glUniform1i(uFxTex, 0)

        // --- Pass 0: Búnker 17 environmental ground decals (tire tracks, rubble, arrows, casings) ---
        if (map.decals.isNotEmpty()) {
            fx.begin()
            for (d in map.decals) {
                if (!camera.isVisibleSim(d.simX, d.simY, 180f)) continue
                val locked = !snapshot.unlockedZones[d.zoneId.coerceIn(0, 7)]
                val lum = if (locked) 0.36f else 0.86f
                fx.groundSpriteXZ(d.x3d, d.z3d, d.halfSize, d.halfSize, 0.022f, d.angleRad, d.tile, 2, 2, lum, lum, lum, d.alpha)
            }
            fx.flush(additive = false, uUseTexLoc = uFxUseTex, texId = texDecals)
        }

        // --- Pass A1: Untextured tactical ground overlays (prop AO shadows, flashlight cone, blood, telegraphs) ---
        fx.begin()
        // Soft ambient-occlusion shadow discs grounding jeeps, cargo covers & stations into the concrete
        for (w in map.walls) {
            if (!w.isCover || !camera.isVisibleSim(w.simX, w.simY, 220f)) continue
            val rad = if (w.model == "bunker_vehicle") 1.52f * w.scaleX else 1.18f * w.scaleX
            fx.discXZ(w.x3d + 0.10f, w.z3d - 0.06f, rad, 0.025f, 0.02f, 0.02f, 0.02f, 0.52f, 0.0f, 16)
        }
        for (i in 0 until snapshot.stationCount) {
            val st = snapshot.stations[i]
            if (!snapshot.unlockedZones[st.zoneId.coerceIn(0, 7)]) continue
            if (!camera.isVisibleSim(st.x, st.y, 160f)) continue
            fx.discXZ(st.x * s + 0.08f, st.y * s - 0.05f, 1.05f, 0.025f, 0.02f, 0.02f, 0.02f, 0.48f, 0.0f, 14)
        }

        // Soft directional flashlight beam on the concrete floor (matches 2D tactical reference)
        fx.coneXZ(px3, pz3, snapshot.pAimAngle, 4.8f, 0.12f, 1.70f, 0.036f, 0.98f, 0.91f, 0.68f, 0.21f, 0.0f)

        if (snapshot.blood) {
            for (i in 0 until snapshot.stainCount) {
                val st = snapshot.stains[i]
                if (!camera.isVisibleSim(st.x, st.y, 120f)) continue
                val a = (0.56f * (1f - st.age / 25f)).coerceIn(0f, 0.56f)
                fx.discXZ(st.x * s, st.y * s, st.size * s * 1.15f, 0.028f, 0.30f, 0.05f, 0.04f, a, a * 0.35f, 10)
            }
        }

        if (snapshot.quality >= 1) {
            for (i in 0 until snapshot.casingCount) {
                val c = snapshot.casings[i]
                if (!camera.isVisibleSim(c.x, c.y, 80f)) continue
                val d = min(42f, c.age * 195f)
                val cx = (c.x - sin(c.angle) * d) * s
                val cz = (c.y + cos(c.angle) * d) * s
                fx.quadXZ(cx, cz, 0.048f, 0.022f, 0.035f, 0.86f, 0.72f, 0.36f, 0.88f)
            }
        }

        for (i in 0 until snapshot.stationCount) {
            val st = snapshot.stations[i]
            if (st.kind != InteractableKind.LASER_TRAP) continue
            if (!snapshot.unlockedZones[st.zoneId.coerceIn(0, 7)]) continue
            val cx = (st.trapX + st.trapW * 0.5f) * s
            val cz = (st.trapY + st.trapH * 0.5f) * s
            val hw = st.trapW * 0.5f * s
            val hd = st.trapH * 0.5f * s
            if (st.activeTimer > 0f) {
                val pulse = 0.22f + 0.14f * sin(snapshot.uiTime * 22f)
                fx.quadXZ(cx, cz, hw, hd, 0.048f, 0f, 0.90f, 1f, pulse)
            } else {
                fx.quadXZ(cx, cz, hw, hd, 0.040f, 0f, 0.65f, 0.82f, 0.07f)
            }
        }

        for (i in 0 until snapshot.hazardCount) {
            val h = snapshot.hazards[i]
            val r = h.radius * s
            val a = if (h.warning) 0.18f + 0.12f * sin(snapshot.uiTime * 15f) else 0.36f
            if (h.toxic) fx.discXZ(h.x * s, h.y * s, r, 0.050f, 0.50f, 0.78f, 0.20f, a, a * 0.40f, 18)
            else fx.discXZ(h.x * s, h.y * s, r, 0.050f, 0.92f, 0.26f, 0.10f, a, a * 0.40f, 18)
            fx.ringXZ(h.x * s, h.y * s, r * 0.93f, r, 0.060f, if (h.toxic) 0.68f else 0.98f, if (h.toxic) 0.92f else 0.32f, 0.18f, 0.82f, 20)
        }

        // Enemy telegraphs (CHARGER red lane, ORBITER riot-shield bash cone, PHANTOM/BRUTE ring)
        for (i in 0 until snapshot.enemyCount) {
            val e = snapshot.enemies[i]
            if (e.isTelegraphing) {
                val r = e.radius * s
                if (e.type == EnemyType.ORBITER) {
                    fx.coneXZ(e.x * s, e.y * s, e.facing, 2.85f, r * 0.7f, r * 1.85f, 0.062f, 0.98f, 0.58f, 0.16f, 0.46f, 0.12f)
                } else {
                    fx.rotQuadXZ(e.x * s, e.y * s, e.facing, r, r + 3.65f, r * 0.60f, 0.060f, 0.95f, 0.20f, 0.12f, 0.44f)
                }
            }
            if ((e.type == EnemyType.PHANTOM || e.type == EnemyType.BRUTE) && e.aiTimer < 0.45f) {
                fx.ringXZ(e.x * s, e.y * s, e.radius * s * 1.12f, e.radius * s * 1.48f, 0.065f, 1f, 0.64f, 0.18f, 0.52f, 14)
            }
        }

        for (i in 0 until snapshot.mineCount) {
            val m = snapshot.mines[i]
            if (!camera.isVisibleSim(m.x, m.y, 160f)) continue
            val r = m.blastRadius * s
            val a = if (m.armed) 0.28f + 0.18f * sin(snapshot.uiTime * 14f) else 0.15f
            fx.ringXZ(m.x * s, m.y * s, r * 0.94f, r, 0.052f, 1f, if (m.armed) 0.28f else 0.78f, 0.14f, a, 16)
        }

        // Grenade danger boundary rings (crisp without covering the screen)
        for (i in 0 until snapshot.grenadeCount) {
            val g = snapshot.grenades[i]
            val r = g.radius * s
            val gg = if (g.aiming) 0.80f else 0.34f
            val gb = if (g.aiming) 0.38f else 0.16f
            fx.ringXZ(g.x * s, g.y * s, r * 0.94f, r, 0.065f, 1f, gg, gb, 0.76f, 22)
            if (g.aiming) {
                fx.beam3D(g.ox * s, 0.80f, g.oy * s, g.x * s, 0.15f, g.y * s, 0.032f, 1f, gg, gb, 0.52f, 0.52f)
            }
        }

        if (snapshot.hasTrainingMark) {
            val pulse = 0.92f + 0.14f * sin(snapshot.uiTime * 6f)
            fx.ringXZ(snapshot.trainX * s, snapshot.trainY * s, 0.65f * pulse, 0.82f * pulse, 0.075f, 1f, 0.78f, 0.34f, 0.85f, 22)
        }

        fx.flush(additive = false, uUseTexLoc = uFxUseTex, texId = 0)

        // --- Pass A2: Alpha-blended textured CC0 smoke, dust, scorch, toxic mist & debris puffs ---
        fx.begin()
        // Weapon-scaled gunsmoke puff drifting from barrel mouth
        if (snapshot.pMuzzle > 0.004f && !snapshot.pNeedsKnife) {
            val k = (snapshot.pMuzzle / 0.055f).coerceIn(0f, 1f)
            val heavy = snapshot.pWeapon == WeaponId.FRACTAL_SHOTGUN ||
                snapshot.pWeapon == WeaponId.PLASMA_LAUNCHER ||
                snapshot.pWeapon == WeaponId.HYPERION_RAILGUN
            val puffScale = if (heavy) 1.45f else 1.0f
            val mx = muzzlePos[0] + cos(snapshot.pAimAngle) * (0.34f * (1f - k) * puffScale)
            val mz = muzzlePos[2] + sin(snapshot.pAimAngle) * (0.34f * (1f - k) * puffScale)
            val sz = (0.24f + 0.24f * (1f - k)) * puffScale
            val smokeTile = FxBatch3D.TILE_SMOKE_1 + ((snapshot.uiTime * 18f).toInt() % 3)
            fx.billboard3D(mx, muzzlePos[1] + 0.08f, mz, sz, sz,
                smokeTile, 4, 4, camera, 0.72f, 0.70f, 0.65f, 0.42f * k, snapshot.uiTime * 3f)
        }

        // Dash boot dust & gravel kickup
        if (snapshot.pIsDashing) {
            val bx = px3 - cos(snapshot.pMoveAngle) * 0.42f
            val bz = pz3 - sin(snapshot.pMoveAngle) * 0.42f
            fx.billboard3D(bx, 0.24f, bz, 0.42f, 0.42f, FxBatch3D.TILE_SMOKE_1, 4, 4, camera,
                0.62f, 0.58f, 0.52f, 0.45f, snapshot.uiTime * 6f)
            fx.billboard3D(bx, 0.28f, bz, 0.32f, 0.32f, FxBatch3D.TILE_DIRT, 4, 4, camera,
                0.56f, 0.50f, 0.42f, 0.55f, -snapshot.uiTime * 8f)
        }

        // Trailing smoke behind explosive warheads (parabolic M-6 Launcher grenades & Mod.BLAST)
        val shotY = muzzlePos[1].coerceIn(0.85f, 1.18f)
        for (i in 0 until snapshot.pBulletCount) {
            val b = snapshot.pBullets[i]
            if (!b.isExplosive) continue
            val vLen = hypot(b.vx, b.vy)
            val dx = if (vLen > 1f) b.vx / vLen else cos(snapshot.pAimAngle)
            val dz = if (vLen > 1f) b.vy / vLen else sin(snapshot.pAimAngle)
            val flightT = ((1f - b.lifeRatio) * 2.4f).coerceIn(0f, 1f)
            val py = if (b.isLauncher) 0.96f + sin(flightT * PI.toFloat()) * 1.15f else shotY + 0.04f
            fx.billboard3D(b.x * s - dx * 0.36f, py, b.y * s - dz * 0.36f, if (b.isLauncher) 0.42f else 0.32f, if (b.isLauncher) 0.42f else 0.32f,
                FxBatch3D.TILE_SMOKE_2, 4, 4, camera, 0.48f, 0.46f, 0.42f, if (b.isLauncher) 0.56f else 0.46f, snapshot.uiTime * 5f + i)
            if (b.isLauncher) {
                fx.billboard3D(b.x * s - dx * 0.72f, py - 0.06f, b.y * s - dz * 0.72f, 0.52f, 0.52f,
                    FxBatch3D.TILE_SMOKE_1, 4, 4, camera, 0.38f, 0.36f, 0.34f, 0.34f, -snapshot.uiTime * 3f + i)
            }
        }

        // Ground-impact dust puff when a knocked-back corpse hits the concrete floor
        for (i in 0 until snapshot.fallenCount) {
            val f = snapshot.fallen[i]
            if (f.age !in 0.34f..0.72f) continue
            if (!camera.isVisibleSim(f.x, f.y, 140f)) continue
            val u = 1f - ((f.age - 0.34f) / 0.38f).coerceIn(0f, 1f)
            val kbDist = if (f.row in 10..12) 0.48f else 0.88f
            val fx3 = f.x * s - cos(f.angle) * kbDist
            val fz3 = f.y * s - sin(f.angle) * kbDist
            val sz = 0.36f + (1f - u) * 0.38f
            fx.billboard3D(fx3, 0.24f + (1f - u) * 0.22f, fz3, sz, sz,
                FxBatch3D.TILE_SMOKE_1, 4, 4, camera, 0.50f, 0.46f, 0.40f, u * 0.42f, i * 1.1f)
        }

        // Swirling toxic mist / smoke haze inside active floor hazards
        for (i in 0 until snapshot.hazardCount) {
            val h = snapshot.hazards[i]
            if (h.warning) continue
            val r = h.radius * s
            val hx = h.x * s; val hz = h.y * s
            if (h.toxic) {
                fx.billboard3D(hx, 0.38f, hz, r * 0.82f, r * 0.65f, FxBatch3D.TILE_SMOKE_3, 4, 4, camera,
                    0.56f, 0.88f, 0.24f, 0.42f, snapshot.uiTime * 0.7f + i)
                fx.billboard3D(hx + cos(snapshot.uiTime + i) * r * 0.25f, 0.48f, hz + sin(snapshot.uiTime + i) * r * 0.25f,
                    r * 0.55f, r * 0.50f, FxBatch3D.TILE_SMOKE_1, 4, 4, camera,
                    0.46f, 0.76f, 0.20f, 0.34f, -snapshot.uiTime * 0.9f)
            } else {
                fx.billboard3D(hx, 0.58f, hz, r * 0.75f, r * 0.70f, FxBatch3D.TILE_SMOKE_2, 4, 4, camera,
                    0.24f, 0.22f, 0.20f, 0.36f, snapshot.uiTime * 0.8f + i)
            }
        }

        // Rising smoke wisps on burning enemies & subtle steam over nearby spawn vents (quality >= 1)
        if (snapshot.quality >= 1) {
            for (i in 0 until snapshot.enemyCount) {
                val e = snapshot.enemies[i]
                if (e.burn <= 0f || !camera.isVisibleSim(e.x, e.y, 120f)) continue
                fx.billboard3D(e.x * s, 1.38f + (sin(snapshot.uiTime * 5f + i) * 0.14f), e.y * s, 0.42f, 0.42f,
                    FxBatch3D.TILE_SMOKE_1, 4, 4, camera, 0.22f, 0.20f, 0.18f, 0.40f, snapshot.uiTime * 2f + i)
            }
            var vIdx = 0
            while (vIdx < builtSpawnPts.size) {
                val vx = builtSpawnPts[vIdx]; val vy = builtSpawnPts[vIdx + 1]
                if (camera.isVisibleSim(vx, vy, 80f)) {
                    val phase = (snapshot.uiTime * 0.55f + vIdx * 0.37f) % 1f
                    val fade = sin(phase * PI.toFloat()) * 0.18f
                    fx.billboard3D(vx * s, 0.16f + phase * 0.62f, vy * s, 0.45f + phase * 0.30f, 0.45f + phase * 0.30f,
                        FxBatch3D.TILE_SMOKE_1, 4, 4, camera, 0.55f, 0.58f, 0.54f, fade, phase * 1.4f)
                }
                vIdx += 2
            }
        }

        // Soft textured smoke, scorch marks & debris puffs from explosions / ghosts / shards
        for (i in 0 until snapshot.particleCount) {
            val p = snapshot.particles[i]
            val u = p.lifeRatio
            when (p.kind) {
                ParticleKind.GHOST -> {
                    val sz = (p.size * s * 1.25f).coerceIn(0.20f, 0.90f)
                    fx.billboard3D(p.x * s, 0.55f + (1f - u) * 0.50f, p.y * s, sz, sz,
                        FxBatch3D.TILE_SMOKE_1 + (i % 3), 4, 4, camera, 0.52f, 0.50f, 0.46f, u * 0.45f, p.angle)
                }
                ParticleKind.RING -> {
                    val rad = (p.size + (p.endSize - p.size) * (1f - u)) * s
                    if (rad > 0.55f) {
                        val scorchR = (rad * 0.65f).coerceAtMost(1.45f)
                        fx.groundSpriteXZ(p.x * s, p.y * s, scorchR, scorchR, 0.045f, i * 0.9f,
                            FxBatch3D.TILE_SCORCH, 4, 4, 0.10f, 0.09f, 0.08f, u * 0.52f)
                        val smokeR = (rad * 0.62f).coerceAtMost(1.50f)
                        fx.billboard3D(p.x * s, 0.45f + (1f - u) * 0.85f, p.y * s, smokeR, smokeR,
                            FxBatch3D.TILE_SMOKE_2 + (i and 1), 4, 4, camera, 0.26f, 0.24f, 0.22f, u * 0.54f, i * 0.7f)
                        if (u > 0.35f) {
                            val debR = (rad * 0.52f).coerceAtMost(1.15f)
                            fx.billboard3D(p.x * s, 0.38f + (1f - u) * 0.55f, p.y * s, debR, debR,
                                FxBatch3D.TILE_DIRT, 4, 4, camera, 0.58f, 0.52f, 0.44f, (u - 0.35f) * 0.95f, i * 1.3f)
                        }
                    }
                }
                ParticleKind.SHARD -> {
                    val sz = (p.size * (0.55f + 0.55f * u) * s * 1.45f).coerceIn(0.10f, 0.44f)
                    fx.billboard3D(p.x * s, 0.65f, p.y * s, sz, sz,
                        FxBatch3D.TILE_DIRT, 4, 4, camera, 0.68f, 0.62f, 0.52f, u * 0.78f, p.angle)
                }
                else -> Unit
            }
        }
        fx.flush(additive = false, uUseTexLoc = uFxUseTex, texId = texVfx)

        // --- Pass B: Additive textured CC0 combat VFX (muzzle flashes, tracers, fire, flames, sparks, rings) ---
        fx.begin()

        // Spawn portals (textured ring + ember scorch + dancing flame tongue)
        for (i in 0 until snapshot.portalCount) {
            val pt = snapshot.portals[i]
            if (!camera.isVisibleSim(pt.x, pt.y, 120f)) continue
            val pulse = 0.55f + 0.45f * sin(pt.timer * 20f)
            fx.groundSpriteXZ(pt.x * s, pt.y * s, 0.76f, 0.76f, 0.065f, pt.timer * 2f,
                FxBatch3D.TILE_RING, 4, 4, 0.96f, 0.28f, 0.12f, 0.68f * pulse)
            fx.billboard3D(pt.x * s, 0.35f, pt.y * s, 0.44f, 0.44f,
                FxBatch3D.TILE_SCORCH, 4, 4, camera, 0.95f, 0.32f, 0.14f, 0.54f * pulse, pt.timer * 3f)
            fx.billboard3D(pt.x * s, 0.52f, pt.y * s, 0.34f, 0.48f,
                FxBatch3D.TILE_FLAME, 4, 4, camera, 1.0f, 0.42f, 0.12f, 0.50f * pulse, sin(pt.timer * 6f) * 0.25f)
        }

        // Restrained station active accents + electric laser trap arcs
        for (i in 0 until snapshot.stationCount) {
            val st = snapshot.stations[i]
            if (!snapshot.unlockedZones[st.zoneId.coerceIn(0, 7)]) continue
            if (!camera.isVisibleSim(st.x, st.y, 160f)) continue
            when {
                st.kind == InteractableKind.BRAZIER -> {
                    val p = 0.85f + 0.2f * sin(snapshot.uiTime * 8f + i)
                    fx.billboard3D(st.x * s, 1.28f, st.y * s, 0.36f * p, 0.44f * p,
                        FxBatch3D.TILE_FIRE_1, 4, 4, camera, 1f, 0.58f, 0.16f, 0.74f, sin(snapshot.uiTime * 4f) * 0.2f)
                    fx.billboard3D(st.x * s, 1.44f, st.y * s, 0.26f * p, 0.38f * p,
                        FxBatch3D.TILE_FLAME, 4, 4, camera, 1f, 0.78f, 0.26f, 0.62f, -sin(snapshot.uiTime * 5f) * 0.18f)
                }
                st.kind == InteractableKind.LASER_TRAP && st.activeTimer > 0f -> {
                    val x0 = st.trapX * s; val z0 = st.trapY * s
                    val x1 = (st.trapX + st.trapW) * s; val z1 = (st.trapY + st.trapH) * s
                    val midZ = (z0 + z1) * 0.5f
                    fx.texturedBeam3D(x0, 0.75f, midZ, x1, 0.75f, midZ, 0.24f,
                        FxBatch3D.TILE_SPARK_1 + ((snapshot.uiTime * 24f).toInt() and 1), 0.18f, 0.92f, 1.0f, 0.85f, 0.85f)
                }
                st.kind == InteractableKind.TELEPORTER && snapshot.powerOn -> {
                    fx.groundSpriteXZ(st.x * s, st.y * s, 0.92f, 0.92f, 0.26f, snapshot.uiTime,
                        FxBatch3D.TILE_RING, 4, 4, 0.22f, 0.95f, 0.82f, 0.55f)
                }
                st.kind == InteractableKind.MYSTERY_BOX && st.boxPhase != BoxPhase.IDLE -> {
                    fx.billboard3D(st.x * s, 1.35f, st.y * s, 0.65f, 0.65f,
                        FxBatch3D.TILE_FLARE, 4, 4, camera, 1f, 0.78f, 0.32f, 0.55f, snapshot.uiTime)
                }
                st.kind == InteractableKind.PACK_A_PUNCH && snapshot.powerOn -> {
                    fx.billboard3D(st.x * s, 1.05f, st.y * s, 0.45f, 0.45f,
                        FxBatch3D.TILE_FLARE, 4, 4, camera, 0.72f, 0.28f, 1f, 0.42f, 0f)
                }
            }
        }

        // Active fire pool flames
        for (i in 0 until snapshot.hazardCount) {
            val h = snapshot.hazards[i]
            if (h.warning || h.toxic) continue
            val r = h.radius * s * 0.52f
            val hx = h.x * s; val hz = h.y * s
            val f = 0.85f + 0.22f * sin(snapshot.uiTime * 11f + i)
            fx.billboard3D(hx, 0.42f, hz, r * f, r * 1.15f * f, FxBatch3D.TILE_FIRE_2, 4, 4, camera,
                1f, 0.50f, 0.12f, 0.75f, sin(snapshot.uiTime * 4f + i) * 0.2f)
            fx.billboard3D(hx + r * 0.32f, 0.36f, hz - r * 0.22f, r * 0.65f, r * 0.85f, FxBatch3D.TILE_FLAME, 4, 4, camera,
                1f, 0.72f, 0.20f, 0.65f, -0.15f)
        }

        // Burning & cryo-stunned enemy status VFX
        for (i in 0 until snapshot.enemyCount) {
            val e = snapshot.enemies[i]
            if (e.burn <= 0f && e.stun <= 0f) continue
            if (!camera.isVisibleSim(e.x, e.y, 120f)) continue
            val ex = e.x * s; val ez = e.y * s
            if (e.burn > 0f) {
                val flick = 0.82f + 0.25f * sin(snapshot.uiTime * 14f + i * 2f)
                fx.billboard3D(ex, 0.95f, ez, 0.38f * flick, 0.50f * flick,
                    FxBatch3D.TILE_FLAME, 4, 4, camera, 1.0f, 0.58f, 0.14f, 0.74f, sin(snapshot.uiTime * 6f + i) * 0.2f)
                fx.billboard3D(ex, 0.72f, ez, 0.32f * flick, 0.32f * flick,
                    FxBatch3D.TILE_FIRE_1, 4, 4, camera, 1.0f, 0.38f, 0.08f, 0.56f, i.toFloat())
            }
            if (e.stun > 0f) {
                fx.billboard3D(ex, 0.98f, ez, 0.46f, 0.46f,
                    FxBatch3D.TILE_SPARK_2, 4, 4, camera, 0.36f, 0.92f, 1.0f, 0.72f, snapshot.uiTime * 5f + i)
            }
        }

        // Weapon-distinct textured CC0 muzzle flashes anchored strictly at animated weapon barrel tip
        if (snapshot.pMuzzle > 0f && !snapshot.pNeedsKnife) {
            val kick = (snapshot.pMuzzle / 0.055f).coerceIn(0f, 1f)
            val mTile = FxBatch3D.TILE_MUZZLE_1 + ((snapshot.uiTime * 45f).toInt() % 3)
            val w = snapshot.pWeapon
            val len = when (w) {
                WeaponId.FRACTAL_SHOTGUN -> 0.74f + 0.42f * kick
                WeaponId.HYPERION_RAILGUN -> 0.88f + 0.46f * kick
                WeaponId.PLASMA_LAUNCHER -> 0.68f + 0.38f * kick
                else -> 0.52f + 0.36f * kick
            }
            val hw = when (w) {
                WeaponId.FRACTAL_SHOTGUN, WeaponId.PLASMA_LAUNCHER -> 0.34f + 0.18f * kick
                WeaponId.HYPERION_RAILGUN -> 0.24f + 0.12f * kick
                else -> 0.24f + 0.14f * kick
            }
            val fr: Float; val fg: Float; val fb: Float
            when (w) {
                WeaponId.TESLA_ARC -> { fr = 0.35f; fg = 0.95f; fb = 1.0f }
                WeaponId.RAY_VECTOR -> { fr = 0.72f; fg = 0.96f; fb = 0.36f }
                WeaponId.HYPERION_RAILGUN -> { fr = 0.55f; fg = 0.82f; fb = 1.0f }
                WeaponId.VORTEX_SMG -> { fr = 0.85f; fg = 0.96f; fb = 0.76f }
                else -> { fr = 1.0f; fg = 0.82f; fb = 0.42f }
            }
            fx.muzzleFlash3D(
                muzzlePos[0], muzzlePos[1], muzzlePos[2],
                snapshot.pAimAngle, len, hw, mTile,
                fr, fg, fb, 0.96f * kick
            )
            // Bright core flare + extra blast/spark for heavy or energy weapons
            fx.billboard3D(muzzlePos[0], muzzlePos[1], muzzlePos[2], 0.26f * kick, 0.26f * kick,
                FxBatch3D.TILE_FLARE, 4, 4, camera, 1f, 0.96f, 0.82f, 0.92f * kick)
            if (w == WeaponId.FRACTAL_SHOTGUN || w == WeaponId.PLASMA_LAUNCHER) {
                fx.billboard3D(muzzlePos[0], muzzlePos[1], muzzlePos[2], 0.40f * kick, 0.40f * kick,
                    FxBatch3D.TILE_SCORCH, 4, 4, camera, 1.0f, 0.64f, 0.22f, 0.75f * kick, snapshot.uiTime * 12f)
            } else if (w == WeaponId.TESLA_ARC || w == WeaponId.HYPERION_RAILGUN) {
                fx.billboard3D(muzzlePos[0], muzzlePos[1], muzzlePos[2], 0.36f * kick, 0.36f * kick,
                    FxBatch3D.TILE_SPARK_1, 4, 4, camera, fr, fg, fb, 0.85f * kick, snapshot.uiTime * 15f)
            }
        }

        // Crisp 3D steel-gold knife slash arc when out of ammo
        if (snapshot.pNeedsKnife && snapshot.pMuzzle > 0f) {
            val u = (snapshot.pMuzzle / 0.14f).coerceIn(0f, 1f)
            val sweep = snapshot.pAimAngle + (0.5f - u) * 1.45f
            val sx0 = px3 + cos(sweep - 0.55f) * 0.85f
            val sz0 = pz3 + sin(sweep - 0.55f) * 0.85f
            val sx1 = px3 + cos(sweep + 0.55f) * 1.15f
            val sz1 = pz3 + sin(sweep + 0.55f) * 1.15f
            fx.texturedBeam3D(sx0, 1.02f, sz0, sx1, 1.02f, sz1, 0.34f,
                FxBatch3D.TILE_TRACE, 1.0f, 0.92f, 0.68f, 0.25f * u, 0.96f * u)
            fx.billboard3D(sx1, 1.02f, sz1, 0.36f * u, 0.36f * u,
                FxBatch3D.TILE_SPARK_1, 4, 4, camera, 1.0f, 0.90f, 0.60f, 0.90f * u, sweep)
        }

        // Player projectiles: crisp, readable ballistic tracers & distinct special warheads for ALL weapons
        for (i in 0 until snapshot.pBulletCount) {
            val b = snapshot.pBullets[i]
            var r = FxBatch3D.red(b.color); var g = FxBatch3D.green(b.color); var bl = FxBatch3D.blue(b.color)
            val x1 = b.x * s; val z1 = b.y * s
            // Compute exact normalized travel direction (works even on frame 0 when prevPos == pos)
            var dirX = b.vx; var dirZ = b.vy
            var dLen = hypot(dirX, dirZ)
            if (dLen < 1f) {
                dirX = b.x - b.px; dirZ = b.y - b.py
                dLen = hypot(dirX, dirZ)
            }
            if (dLen > 1e-4f) {
                dirX /= dLen; dirZ /= dLen
            } else {
                dirX = cos(snapshot.pAimAngle); dirZ = sin(snapshot.pAimAngle)
            }

            if (b.isLauncher) {
                // 3D grenade shell is drawn in mesh pass; attach bright fuse spark + flame tail along parabolic arc
                val flightT = ((1f - b.lifeRatio) * 2.4f).coerceIn(0f, 1f)
                val arcY = 0.96f + sin(flightT * PI.toFloat()) * 1.15f
                fx.billboard3D(x1, arcY + 0.08f, z1, 0.34f, 0.34f, FxBatch3D.TILE_FLARE, 4, 4, camera, 1f, 0.72f, 0.24f, 0.94f)
                fx.billboard3D(x1 - dirX * 0.24f, arcY, z1 - dirZ * 0.24f, 0.28f, 0.28f,
                    FxBatch3D.TILE_FIRE_1, 4, 4, camera, 1f, 0.52f, 0.14f, 0.82f, snapshot.uiTime * 14f + i)
            } else if (b.isExplosive) {
                // Ray Vector & Mod.BLAST: fiery warhead + flare + flame wake
                val sz = (b.radius * s * 2.45f).coerceIn(0.24f, 0.54f)
                fx.billboard3D(x1, shotY, z1, sz, sz, FxBatch3D.TILE_FIRE_2, 4, 4, camera, r, g, bl, 0.96f, snapshot.uiTime * 10f + i)
                fx.billboard3D(x1, shotY, z1, sz * 0.78f, sz * 0.78f, FxBatch3D.TILE_FLARE, 4, 4, camera, 1f, 0.96f, 0.84f, 0.94f)
                fx.texturedBeam3D(x1 - dirX * 0.75f, shotY, z1 - dirZ * 0.75f, x1, shotY, z1, 0.24f,
                    FxBatch3D.TILE_TRACE, r, g, bl, 0.15f, 0.90f)
            } else if (b.isWonder) {
                // Tesla Arc: crackling electric bolt + glowing core
                val tail = 1.25f
                val tile = FxBatch3D.TILE_SPARK_1 + ((snapshot.uiTime * 30f).toInt() + i and 1)
                fx.texturedBeam3D(x1 - dirX * tail, shotY, z1 - dirZ * tail, x1, shotY, z1, 0.28f,
                    tile, r, g, bl, 0.35f, 1.0f)
                fx.billboard3D(x1, shotY, z1, 0.30f, 0.30f, FxBatch3D.TILE_FLARE, 4, 4, camera, 0.85f, 1.0f, 1.0f, 0.96f)
            } else {
                // Ballistic rounds (Pistol P-9, SMG K-45, Shotgun R-12, Railgun):
                // Warm up muted off-white pistol tracer so it reads cleanly against grey concrete
                if (r > 0.82f && g > 0.80f && bl > 0.75f) {
                    r = 1.0f; g = 0.88f; bl = 0.52f
                }
                val isRail = b.pierce >= 3 || b.radius >= 8.5f
                val tailLen = when {
                    isRail -> 1.40f
                    b.shotgun -> 0.54f
                    else -> 0.72f
                }
                // TILE_TRACE bright needle occupies ~10% of tile width -> halfW 0.26..0.38 yields crisp 2-4px ballistic streak
                val traceW = when {
                    isRail -> 0.38f
                    b.shotgun -> 0.22f
                    else -> 0.28f
                }
                val tipSz = when {
                    isRail -> 0.34f
                    b.shotgun -> 0.20f
                    else -> 0.25f
                }
                fx.texturedBeam3D(
                    x1 - dirX * tailLen, shotY, z1 - dirZ * tailLen,
                    x1, shotY, z1, traceW, FxBatch3D.TILE_TRACE, r, g, bl, 0.30f, 1.0f
                )
                // Bright hot leading tip so every single pistol round is unmistakable in flight
                fx.billboard3D(x1, shotY, z1, tipSz, tipSz, FxBatch3D.TILE_FLARE, 4, 4, camera, 1f, 0.94f, 0.74f, 0.96f)
                fx.billboard3D(x1, shotY, z1, tipSz * 0.55f, tipSz * 0.55f, FxBatch3D.TILE_SCORCH, 4, 4, camera, r, g, bl, 0.82f, i.toFloat())
                if (b.incendiary) {
                    fx.billboard3D(x1 - dirX * 0.22f, shotY, z1 - dirZ * 0.22f, 0.22f, 0.22f,
                        FxBatch3D.TILE_FLAME, 4, 4, camera, 1.0f, 0.54f, 0.14f, 0.85f, snapshot.uiTime * 10f)
                }
            }
        }

        // Enemy special projectiles (textured ember/acid flares — no geometric diamonds)
        for (i in 0 until snapshot.eBulletCount) {
            val b = snapshot.eBullets[i]
            val r = FxBatch3D.red(b.color); val g = FxBatch3D.green(b.color); val bl = FxBatch3D.blue(b.color)
            val sz = (b.radius * s * 2.5f).coerceIn(0.22f, 0.50f)
            fx.billboard3D(b.x * s, 0.95f, b.y * s, sz, sz, FxBatch3D.TILE_FIRE_2, 4, 4, camera, r, g, bl, 0.92f, snapshot.uiTime * 8f + i)
            fx.billboard3D(b.x * s, 0.95f, b.y * s, sz * 0.65f, sz * 0.65f, FxBatch3D.TILE_FLARE, 4, 4, camera, 1f, 0.92f, 0.80f, 0.88f)
        }

        // Textured combat particles (sparks, fire bursts, flames, shockwave rings, lightning arcs)
        for (i in 0 until snapshot.particleCount) {
            val p = snapshot.particles[i]
            val u = p.lifeRatio
            val cr = FxBatch3D.red(p.color); val cg = FxBatch3D.green(p.color); val cb = FxBatch3D.blue(p.color)
            when (p.kind) {
                ParticleKind.SPARK -> {
                    val sz = (p.size * (0.50f + 0.55f * u) * s * 2.5f).coerceIn(0.12f, 0.42f)
                    val tile = when (i % 3) {
                        0 -> FxBatch3D.TILE_SCORCH
                        1 -> FxBatch3D.TILE_FLARE
                        else -> FxBatch3D.TILE_SPARK_1
                    }
                    fx.billboard3D(p.x * s, 0.72f, p.y * s, sz, sz, tile, 4, 4, camera, cr, cg, cb, u * 0.92f, p.angle)
                }
                ParticleKind.RING -> {
                    val rad = (p.size + (p.endSize - p.size) * (1f - u)) * s
                    fx.groundSpriteXZ(p.x * s, p.y * s, rad, rad, 0.08f, p.angle,
                        FxBatch3D.TILE_RING, 4, 4, cr, cg, cb, u * 0.82f)
                    if (rad > 0.55f && u > 0.28f) {
                        val fireR = (rad * 0.58f).coerceAtMost(1.30f)
                        val fu = ((u - 0.28f) / 0.72f).coerceIn(0f, 1f)
                        fx.billboard3D(p.x * s, 0.55f, p.y * s, fireR, fireR,
                            FxBatch3D.TILE_FIRE_1 + (i and 1), 4, 4, camera, 1f, 0.62f, 0.20f, fu * 0.95f, i * 1.1f)
                        fx.billboard3D(p.x * s, 0.68f, p.y * s, fireR * 0.72f, fireR * 0.88f,
                            FxBatch3D.TILE_FLAME, 4, 4, camera, 1f, 0.82f, 0.30f, fu * 0.82f, -i * 0.7f)
                    }
                }
                ParticleKind.LIGHTNING -> {
                    val x0 = p.x * s; val z0 = p.y * s
                    val x1 = p.ex * s; val z1 = p.ey * s
                    val dx = x1 - x0; val dz = z1 - z0
                    val len = max(0.01f, hypot(dx, dz))
                    val nx = -dz / len; val nz = dx / len
                    var px = x0; var pz = z0
                    for (seg in 1..3) {
                        val f = seg / 3f
                        val j = if (seg == 3) 0f else (rng.nextFloat() * 2f - 1f) * 0.22f
                        val tx = x0 + dx * f + nx * j
                        val tz = z0 + dz * f + nz * j
                        fx.texturedBeam3D(px, 0.95f, pz, tx, 0.95f, tz, 0.20f * u + 0.06f,
                            FxBatch3D.TILE_SPARK_1 + (seg and 1), cr, cg, cb, u, u)
                        px = tx; pz = tz
                    }
                }
                else -> Unit
            }
        }

        fx.flush(additive = true, uUseTexLoc = uFxUseTex, texId = texVfx)
    }

    companion object {
        const val MESH_VERT_SHADER = """
            uniform mat4 uModel, uCamera;
            attribute vec3 position, normal, color;
            attribute vec2 texcoord;
            varying mediump vec3 vPos, vNormal, vRawColor;
            varying mediump vec2 vUv, vNdc;
            void main() {
                vec4 p = uModel * vec4(position, 1.0);
                vPos = p.xyz;
                vec4 clip = uCamera * p;
                gl_Position = clip;
                vNdc = clip.xy / max(clip.w, 0.001);
                vNormal = normalize(mat3(uModel) * normal);
                vRawColor = color;
                vUv = texcoord;
            }
        """

        const val MESH_FRAG_SHADER = """
            precision mediump float;
            varying vec3 vPos, vNormal, vRawColor;
            varying vec2 vUv, vNdc;
            uniform mediump float uTheme, uPower, uHellhound;
            uniform float uFlash, uStun, uBurn, uDarken, uAlpha, uCutaway, uEmissive;
            uniform float uTexMix, uNormStr;
            uniform vec2 uPlayerPos, uPlayerAim, uFogCenter;
            uniform vec3 uEyePos;
            uniform vec4 uTint;
            uniform sampler2D uAlbedoTex, uNormalTex;
            uniform vec3 uLights[4];
            uniform vec3 uLightCols[4];
            uniform vec2 uShadows[12];
            uniform int uShadowCount;

            void main() {
                if (uCutaway > 0.5 && vPos.y > 0.55) {
                    if (vPos.z > uPlayerPos.y + 0.40 && vPos.z < uPlayerPos.y + 3.2 && abs(vPos.x - uPlayerPos.x) < 1.85) {
                        float checker = mod(floor(gl_FragCoord.x * 0.5) + floor(gl_FragCoord.y * 0.5), 2.0);
                        if (checker < 0.5) discard;
                    }
                }

                // Material albedo: linearize texture sample and multiply with vertex color
                vec3 baseCol = vRawColor;
                vec3 n = normalize(vNormal);
                if (uTexMix > 0.01) {
                    vec3 texS = texture2D(uAlbedoTex, vUv).rgb;
                    vec3 texLin = texS * texS;
                    // Normalize around gritty military mid-dark concrete/metal without crushing silhouettes
                    vec3 modulated = vRawColor * (texLin * 1.72);
                    baseCol = mix(vRawColor, modulated, uTexMix);

                    if (uNormStr > 0.01) {
                        vec3 mapN = texture2D(uNormalTex, vUv).rgb * 2.0 - 1.0;
                        vec3 tAxis;
                        vec3 bAxis;
                        if (abs(n.y) > 0.70) {
                            tAxis = vec3(1.0, 0.0, 0.0);
                            bAxis = vec3(0.0, 0.0, 1.0);
                        } else if (abs(n.x) > 0.70) {
                            tAxis = vec3(0.0, 0.0, 1.0);
                            bAxis = vec3(0.0, 1.0, 0.0);
                        } else {
                            tAxis = vec3(1.0, 0.0, 0.0);
                            bAxis = vec3(0.0, 1.0, 0.0);
                        }
                        n = normalize(n + (tAxis * mapN.x + bAxis * mapN.y) * uNormStr);
                    }
                }

                vec3 viewDir = normalize(uEyePos - vPos);
                vec3 c;
                if (uTheme < 0.5) {
                    // Búnker 17: contrasted post-apocalyptic military lighting + cool rim + subtle roughness specular
                    vec3 keyDir = normalize(vec3(-0.52, 0.80, 0.36));
                    vec3 rimDir = normalize(vec3(0.54, 0.52, -0.82));
                    float key = max(dot(n, keyDir), 0.0);
                    float rim = max(dot(n, rimDir), 0.0);
                    vec3 halfV = normalize(keyDir + viewDir);
                    float spec = pow(max(dot(n, halfV), 0.0001), 20.0) * 0.16 * (0.35 + 0.65 * uTexMix);
                    vec3 amb = mix(vec3(0.11, 0.115, 0.12), vec3(0.155, 0.16, 0.155), uPower);
                    vec3 keyC = mix(vec3(0.72, 0.65, 0.54), vec3(0.90, 0.84, 0.72), uPower);
                    c = baseCol * (amb + key * keyC + rim * vec3(0.18, 0.23, 0.28)) + vec3(spec) * keyC;

                    // Warm directional operator flashlight spotlight illuminating concrete & nearby hostiles
                    vec2 toFrag = vPos.xz - uPlayerPos;
                    float fDist = length(toFrag);
                    vec2 fDir = toFrag / max(fDist, 0.001);
                    float cone = smoothstep(0.66, 0.94, dot(fDir, uPlayerAim));
                    float fAtt = max(0.0, 1.0 - fDist * 0.17);
                    float fNdl = max(dot(n, normalize(vec3(-fDir.x, 0.62, -fDir.y))), 0.28);
                    c += baseCol * vec3(0.66, 0.56, 0.36) * cone * (fAtt * fAtt) * fNdl;
                } else if (uTheme < 1.5) {
                    // Complejo Hélix: clinical cool blue/cyan + dark bounce
                    float key = max(dot(n, normalize(vec3(-0.52, 1.0, 0.42))), 0.0);
                    float rim = max(dot(n, normalize(vec3(0.55, 0.65, -0.88))), 0.0);
                    float bounce = max(dot(n, vec3(0.0, -1.0, 0.0)), 0.0);
                    vec3 amb = mix(vec3(0.16, 0.23, 0.30), vec3(0.22, 0.30, 0.38), uPower);
                    vec3 keyC = mix(vec3(0.58, 0.74, 0.88), vec3(0.78, 0.92, 1.0), uPower);
                    c = baseCol * (amb + key * keyC + rim * vec3(0.22, 0.58, 0.82) + bounce * vec3(0.07, 0.16, 0.22));
                } else {
                    // Osario: warm torchlight key + cold moonlight rim
                    float key = max(dot(n, normalize(vec3(-0.48, 0.96, 0.48))), 0.0);
                    float rim = max(dot(n, normalize(vec3(0.50, 0.58, -0.92))), 0.0);
                    vec3 amb = mix(vec3(0.22, 0.18, 0.17), vec3(0.28, 0.24, 0.22), uPower);
                    vec3 keyC = mix(vec3(0.86, 0.62, 0.38), vec3(0.96, 0.76, 0.50), uPower);
                    c = baseCol * (amb + key * keyC + rim * vec3(0.26, 0.30, 0.42));
                }

                // Selective emissives for alarm red, focused display greens, PaP violet & cryo cyan
                float cyanM = smoothstep(0.38, 0.68, vRawColor.b) * smoothstep(0.34, 0.64, vRawColor.g) * (1.0 - smoothstep(0.18, 0.44, vRawColor.r));
                float redM = smoothstep(0.54, 0.84, vRawColor.r) * (1.0 - smoothstep(0.06, 0.22, vRawColor.g));
                float greenM = smoothstep(0.48, 0.80, vRawColor.g) * (1.0 - smoothstep(0.18, 0.42, vRawColor.b));
                float violetM = smoothstep(0.38, 0.70, vRawColor.b) * smoothstep(0.28, 0.60, vRawColor.r) * (1.0 - smoothstep(0.14, 0.32, vRawColor.g));
                c += (vRawColor * cyanM * 0.28 + vec3(0.55, 0.08, 0.05) * redM + vRawColor * greenM * 0.26 + vec3(0.45, 0.14, 0.65) * violetM) * uEmissive;

                // 4 dynamic point lights (restrained intensity so textures stay crisp)
                for (int i = 0; i < 4; i++) {
                    float d = distance(vPos, uLights[i]);
                    float att = max(0.0, 1.0 - d * 0.25);
                    c += uLightCols[i] * (att * att) * 0.32;
                }

                // Soft grounded contact shadows on floor
                if (vPos.y < 0.08) {
                    for (int i = 0; i < 12; i++) {
                        if (i >= uShadowCount) break;
                        vec2 sv = vPos.xz - uShadows[i] - vec2(0.10, -0.06);
                        c *= 0.44 + 0.56 * smoothstep(0.02, 0.42, dot(sv, sv));
                    }
                }

                c *= (1.0 - uDarken);
                if (uTint.a > 0.01) c = mix(c, uTint.rgb, uTint.a);
                if (uStun > 0.01) c = mix(c, vec3(0.35, 0.88, 1.0), uStun * 0.65);
                if (uBurn > 0.01) c = mix(c, vec3(1.0, 0.36, 0.08), uBurn * 0.60);

                // Subtle localized atmospheric haze tuned per theme
                vec3 fogCol = vec3(0.036, 0.038, 0.034);
                if (uTheme > 0.5 && uTheme < 1.5) fogCol = vec3(0.016, 0.042, 0.068);
                else if (uTheme >= 1.5) fogCol = vec3(0.042, 0.024, 0.020);
                fogCol = mix(fogCol, vec3(0.22, 0.025, 0.018), uHellhound * 0.55);
                float fog = smoothstep(10.5, 25.0, length(vPos.xz - uFogCenter));
                c = mix(c, fogCol, fog * 0.36);

                float vig = 1.0 - 0.14 * clamp(dot(vNdc, vNdc), 0.0, 1.6);
                c *= vig;

                vec3 outCol = pow(max(c, vec3(0.0)), vec3(0.4545)) + uFlash * vec3(0.82, 0.24, 0.12);
                gl_FragColor = vec4(outCol, uAlpha);
            }
        """

        const val FX_VERT_SHADER = """
            uniform mat4 uCamera;
            attribute vec3 position;
            attribute vec2 texcoord;
            attribute vec4 color;
            varying mediump vec2 vUv;
            varying mediump vec4 vColor;
            void main() {
                gl_Position = uCamera * vec4(position, 1.0);
                vUv = texcoord;
                vColor = color;
            }
        """

        const val FX_FRAG_SHADER = """
            precision mediump float;
            varying vec2 vUv;
            varying vec4 vColor;
            uniform sampler2D uFxTex;
            uniform float uUseTex;
            void main() {
                vec4 col = vColor;
                if (uUseTex > 0.5) {
                    col *= texture2D(uFxTex, vUv);
                }
                if (col.a < 0.01) discard;
                gl_FragColor = col;
            }
        """
    }
}
