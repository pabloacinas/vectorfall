package com.vectorfall.game.render3d

import android.content.res.AssetManager
import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import com.vectorfall.game.engine.GameConfig
import com.vectorfall.game.engine.GameEngine
import com.vectorfall.game.entities.EnemyType
import com.vectorfall.game.entities.ParticleKind
import com.vectorfall.game.entities.PickupType
import com.vectorfall.game.maps.BoxPhase
import com.vectorfall.game.maps.InteractableKind
import com.vectorfall.game.maps.MapId
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*
import kotlin.random.Random

/**
 * Full-game OpenGL ES 2.0 renderer for VECTORFALL.
 * Steps [GameEngine] at a fixed 60 Hz timestep, captures a zero-GC [FrameSnapshot3D],
 * and renders all 3 maps, covers, 12 stations, 8 weapons, all enemies/bosses, and dynamic VFX in 3D.
 */
internal class WorldGlRenderer(
    private val assets: AssetManager,
    private val engine: GameEngine,
    private val onFrameReady: () -> Unit
) : GLSurfaceView.Renderer {

    val camera = Camera3D()
    private val snapshot = FrameSnapshot3D()
    private val meshes = HashMap<String, Mesh3D>()
    private val fx = FxBatch3D(16384)
    private var builtMap: MapScene3D.BuiltMap? = null
    private var builtMapVersion = -1
    private var builtSpawnPts: FloatArray = FloatArray(0)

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
    private var uTint = 0
    private var uEmissive = 0
    private var uFogCenter = 0
    private var uLights = 0
    private var uLightCols = 0
    private var uShadows = 0
    private var uShadowCount = 0

    private var fxProg = 0
    private var uFxCamera = 0

    private var viewW = 1280
    private var viewH = 720
    private var lastNs = 0L
    private var accumulator = 0f
    private val rng = Random(1337)

    private val lightPos = FloatArray(12)
    private val lightCol = FloatArray(12)
    private val shadowBuf = FloatArray(24)

    // Reusable buffers for sorting up to 11 nearest enemy shadows without allocating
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

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Release old references on EGL context loss/recreation
        meshes.clear()
        builtMap = null
        builtMapVersion = -1

        meshProg = linkProgram(MESH_VERT_SHADER, MESH_FRAG_SHADER, listOf("position", "normal", "color"))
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
        uTint = glGetUniformLocation(meshProg, "uTint")
        uEmissive = glGetUniformLocation(meshProg, "uEmissive")
        uFogCenter = glGetUniformLocation(meshProg, "uFogCenter")
        uLights = glGetUniformLocation(meshProg, "uLights[0]")
        uLightCols = glGetUniformLocation(meshProg, "uLightCols[0]")
        uShadows = glGetUniformLocation(meshProg, "uShadows[0]")
        uShadowCount = glGetUniformLocation(meshProg, "uShadowCount")

        fxProg = linkProgram(FX_VERT_SHADER, FX_FRAG_SHADER, listOf("position", "color"))
        uFxCamera = glGetUniformLocation(fxProg, "uCamera")

        glEnable(GL_DEPTH_TEST)
        glDepthFunc(GL_LEQUAL)
        glDisable(GL_CULL_FACE)

        // Preload every required gameplay GLB once so in-game transitions never hitch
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

        // Light 0: player flashlight / muzzle burst
        val muzzle = (snapshot.pMuzzle / 0.055f).coerceIn(0f, 1f)
        val aimX = cos(snapshot.pAimAngle)
        val aimZ = sin(snapshot.pAimAngle)
        lightPos[0] = px3 + aimX * (1.25f - muzzle * 0.55f)
        lightPos[1] = 1.45f
        lightPos[2] = pz3 + aimZ * (1.25f - muzzle * 0.55f)
        if (muzzle > 0.05f) {
            lightCol[0] = 0.95f * muzzle + 0.25f
            lightCol[1] = 0.72f * muzzle + 0.22f
            lightCol[2] = 0.35f * muzzle + 0.16f
        } else {
            lightCol[0] = 0.28f; lightCol[1] = 0.26f; lightCol[2] = 0.20f
        }

        // Default remaining 3 lights off
        for (k in 1..3) {
            lightPos[k * 3] = 999f; lightPos[k * 3 + 1] = 2f; lightPos[k * 3 + 2] = 999f
            lightCol[k * 3] = 0f; lightCol[k * 3 + 1] = 0f; lightCol[k * 3 + 2] = 0f
        }

        if (snapshot.quality > 0) {
            var nextLight = 1
            // Light 1: active hazard/trap or closest glowing grenade
            for (i in 0 until snapshot.stationCount) {
                val st = snapshot.stations[i]
                if (st.kind == InteractableKind.LASER_TRAP && st.activeTimer > 0f) {
                    lightPos[3] = (st.trapX + st.trapW * 0.5f) * s
                    lightPos[4] = 1.4f
                    lightPos[5] = (st.trapY + st.trapH * 0.5f) * s
                    lightCol[3] = 0.1f; lightCol[4] = 0.75f; lightCol[5] = 0.95f
                    nextLight = 2
                    break
                }
            }

            // Fill remaining lights with nearest visible glowing stations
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
                    lightPos[slot * 3 + 1] = 1.55f
                    lightPos[slot * 3 + 2] = st.y * s
                    if (!powered) {
                        lightCol[slot * 3] = 0.55f; lightCol[slot * 3 + 1] = 0.08f; lightCol[slot * 3 + 2] = 0.05f
                    } else when (st.kind) {
                        InteractableKind.CRYO -> { lightCol[slot * 3] = 0.10f; lightCol[slot * 3 + 1] = 0.55f; lightCol[slot * 3 + 2] = 0.72f }
                        InteractableKind.BRAZIER -> { lightCol[slot * 3] = 0.85f; lightCol[slot * 3 + 1] = 0.36f; lightCol[slot * 3 + 2] = 0.08f }
                        InteractableKind.PACK_A_PUNCH -> { lightCol[slot * 3] = 0.52f; lightCol[slot * 3 + 1] = 0.14f; lightCol[slot * 3 + 2] = 0.76f }
                        InteractableKind.PERK_MACHINE -> { lightCol[slot * 3] = 0.12f; lightCol[slot * 3 + 1] = 0.42f; lightCol[slot * 3 + 2] = 0.72f }
                        InteractableKind.TELEPORTER -> { lightCol[slot * 3] = 0.12f; lightCol[slot * 3 + 1] = 0.65f; lightCol[slot * 3 + 2] = 0.58f }
                        InteractableKind.SUPPLY -> { lightCol[slot * 3] = 0.16f; lightCol[slot * 3 + 1] = 0.52f; lightCol[slot * 3 + 2] = 0.24f }
                        InteractableKind.POWER_SWITCH -> { lightCol[slot * 3] = 0.65f; lightCol[slot * 3 + 1] = 0.56f; lightCol[slot * 3 + 2] = 0.12f }
                        else -> { lightCol[slot * 3] = 0.62f; lightCol[slot * 3 + 1] = 0.42f; lightCol[slot * 3 + 2] = 0.14f }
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
            snapshot.capture(engine, viewW, viewH)
        }

        if (!snapshot.isWorldActive) {
            glClearColor(0.02f, 0.027f, 0.055f, 1f)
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
        when (theme) {
            0 -> glClearColor(0.024f, 0.028f, 0.036f, 1f)
            1 -> glClearColor(0.015f, 0.034f, 0.052f, 1f)
            else -> glClearColor(0.032f, 0.020f, 0.018f, 1f)
        }
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)

        val s = Camera3D.WORLD_TO_3D
        val px3 = snapshot.px * s
        val pz3 = snapshot.py * s

        glUseProgram(meshProg)
        for (i in 0..2) glEnableVertexAttribArray(i)
        glUniformMatrix4fv(uCamera, 1, false, camera.vpSnapshot, 0)
        glUniform1f(uTheme, theme.toFloat())
        glUniform1f(uPower, if (snapshot.powerOn) 1f else 0f)
        glUniform1f(uHellhound, if (snapshot.hellhoundWave) 1f else 0f)
        glUniform2f(uPlayerPos, px3, pz3)
        glUniform2f(uFogCenter, camera.targetX, camera.targetZ)
        populateLightsAndShadows()

        // 1. Floor cells
        setInstance()
        for (cell in map.floors) {
            if (!camera.isVisibleSim(cell.simX, cell.simY, 260f)) continue
            val locked = !snapshot.unlockedZones[cell.zoneId.coerceIn(0, 7)]
            glUniform1f(uDarken, if (locked) 0.56f else 0f)
            meshes[cell.model]?.draw(uModel, cell.x3d, 0f, cell.z3d, cell.yawDeg)
        }

        // 2. Spawn vents
        setInstance(emissive = 0.6f)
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
        setInstance(darken = 0.15f)
        for (v in map.voids) {
            if (!camera.isVisibleSim(v.simX, v.simY, 260f)) continue
            meshes[v.model]?.draw(uModel, v.x3d, 0f, v.z3d)
        }

        // 4. Walls & map cover props (with smart south-wall cutaway dither on walls only)
        setInstance()
        for (w in map.walls) {
            if (!camera.isVisibleSim(w.simX, w.simY, 360f)) continue
            glUniform1f(uCutaway, if (w.isCover) 0f else 1f)
            meshes[w.model]?.draw(
                uModel, w.x3d, 0f, w.z3d, w.yawDeg,
                sx = w.scaleX, sy = if (w.isCover) w.scaleX else 1f, sz = w.scaleZ
            )
        }

        // 5. Closed / animating doors
        val gateMesh = meshes[MapScene3D.gateModel(snapshot.mapId)]
        if (gateMesh != null) {
            for (i in 0 until snapshot.doorCount) {
                val d = snapshot.doors[i]
                if (d.isOpen && d.openAnim <= 0.01f) continue
                val cx = d.x + d.w * 0.5f; val cy = d.y + d.h * 0.5f
                if (!camera.isVisibleSim(cx, cy, 320f)) continue
                val vertical = d.h > d.w
                val len3d = (if (vertical) d.h else d.w) * s
                val sink = if (d.isOpen) (1f - d.openAnim) * -2.3f else 0f
                setInstance(cutaway = if (d.isOpen) 0f else 1f, emissive = 1.2f)
                gateMesh.draw(
                    uModel, cx * s, sink, cy * s,
                    yawDeg = if (vertical) 90f else 0f,
                    sx = len3d / 4f, sy = 1f, sz = 1f
                )
            }
        }

        // 6. Stations & Interactables
        for (i in 0 until snapshot.stationCount) {
            val st = snapshot.stations[i]
            if (!snapshot.unlockedZones[st.zoneId.coerceIn(0, 7)]) continue
            if (!camera.isVisibleSim(st.x, st.y, 180f)) continue
            val powered = !st.requiresPower || snapshot.powerOn
            val alpha = if (st.used && st.kind == InteractableKind.SALVAGE) 0.52f else 1f
            val activeGlow = if (st.activeTimer > 0f) 1.8f else if (powered) 1.15f else 0.45f
            setInstance(darken = if (!powered) 0.45f else 0f, alpha = alpha, emissive = activeGlow)
            val mesh = meshes[MapScene3D.stationModel(st.kind)]
            mesh?.draw(uModel, st.x * s, 0f, st.y * s)

            // Floating rotating weapon above wall gun racks and rolling/ready mystery box
            if (st.kind == InteractableKind.WALL_WEAPON && st.weaponId != null) {
                val wm = meshes[MapScene3D.weaponModel(st.weaponId!!)]
                val bob = 1.08f + sin(snapshot.uiTime * 2.5f + i) * 0.06f
                setInstance(emissive = 1.3f)
                wm?.draw(uModel, st.x * s, bob, st.y * s, yawDeg = (snapshot.uiTime * 35f) % 360f, sx = 1.15f, sy = 1.15f, sz = 1.15f)
            } else if (st.kind == InteractableKind.MYSTERY_BOX && st.boxPhase != BoxPhase.IDLE) {
                val wpn = if (st.boxPhase == BoxPhase.ROLLING) st.boxDisplayWeapon else st.boxResultWeapon
                val wm = meshes[MapScene3D.weaponModel(wpn)]
                setInstance(emissive = 1.6f)
                wm?.draw(uModel, st.x * s, 1.48f + sin(snapshot.uiTime * 6f) * 0.09f, st.y * s,
                    yawDeg = (snapshot.uiTime * 140f) % 360f, sx = 1.25f, sy = 1.25f, sz = 1.25f)
            }
        }

        // 7. Pickups, mines & flying grenades
        for (i in 0 until snapshot.pickupCount) {
            val pk = snapshot.pickups[i]
            if (!camera.isVisibleSim(pk.x, pk.y, 120f)) continue
            val bob = 0.28f + sin(pk.age * 5.2f) * 0.09f
            val spin = (pk.age * if (pk.type.isZombiesDrop) 115f else 55f) % 360f
            val isDrop = pk.type.isZombiesDrop || pk.type == PickupType.RAPID_FIRE || pk.type == PickupType.OVERDRIVE
            if (isDrop) {
                setInstance(
                    tintR = FxBatch3D.red(pk.color),
                    tintG = FxBatch3D.green(pk.color),
                    tintB = FxBatch3D.blue(pk.color),
                    tintA = 0.65f,
                    emissive = 1.65f
                )
            } else {
                setInstance(emissive = 1.25f)
            }
            val sc = if (pk.type.isZombiesDrop) 1.05f else 0.92f
            meshes[MapScene3D.pickupModel(pk.type)]?.draw(uModel, pk.x * s, bob, pk.y * s, yawDeg = spin, sx = sc, sy = sc, sz = sc)
        }

        val mineMesh = meshes["prop_mine"]
        if (mineMesh != null) {
            for (i in 0 until snapshot.mineCount) {
                val mn = snapshot.mines[i]
                if (!camera.isVisibleSim(mn.x, mn.y, 100f)) continue
                setInstance(emissive = if (mn.armed) 1.6f else 0.8f)
                mineMesh.draw(uModel, mn.x * s, 0.02f, mn.y * s)
            }
        }

        val grenMesh = meshes["pickup_grenade"]
        if (grenMesh != null) {
            setInstance(emissive = 1.2f)
            for (i in 0 until snapshot.grenadeCount) {
                val g = snapshot.grenades[i]
                if (g.aiming) continue
                val t = ((1.2f - g.fuse) / 1.2f).coerceIn(0f, 1f)
                val gx = g.ox + (g.x - g.ox) * t
                val gy = g.oy + (g.y - g.oy) * t
                val arc = sin(t * PI.toFloat()) * 2.2f
                grenMesh.draw(uModel, gx * s, arc + 0.12f, gy * s, yawDeg = t * 540f, pitchDeg = t * 360f, sx = 0.85f, sy = 0.85f, sz = 0.85f)
            }
        }

        // 8. Fallen corpses (quality >= 1)
        if (snapshot.quality > 0) {
            for (i in 0 until snapshot.fallenCount) {
                val f = snapshot.fallen[i]
                if (!camera.isVisibleSim(f.x, f.y, 140f)) continue
                val prog = min(1f, f.age * 3f)
                val fade = (1f - f.age / 5f).coerceIn(0f, 1f)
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
                setInstance(darken = 0.45f, alpha = fade * 0.85f, emissive = 0.3f)
                meshes[mName]?.draw(
                    uModel, f.x * s, 0.10f, f.y * s,
                    yawDeg = -f.angle * 57.29578f,
                    sx = 0.9f, sy = 0.9f, sz = 0.9f,
                    pitchDeg = 82f * prog
                )
            }
        }

        // 9. Active enemies & bosses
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
                emissive = if (e.type == EnemyType.BOSS || e.elite) 1.35f else 1.05f
            )
            mesh.draw(uModel, e.x * s, 0f, e.y * s, yawDeg = yaw, sx = scale, sy = scale, sz = scale, clip = clip, time = animTime)

            if (e.elite && eliteMesh != null) {
                val h = if (e.type == EnemyType.BRUTE) 2.9f else 2.25f
                setInstance(emissive = 1.6f)
                eliteMesh.draw(uModel, e.x * s, h + sin(snapshot.uiTime * 5f + i) * 0.08f, e.y * s,
                    yawDeg = yaw, sx = 0.85f, sy = 0.85f, sz = 0.85f)
            }
        }

        // 10. Operator CENIZA-1 (split legs & torso aiming + active 3D weapon)
        val heroMesh = meshes["ceniza"]
        if (heroMesh != null) {
            val weaponMesh = meshes[MapScene3D.weaponModel(snapshot.pWeapon, snapshot.pNeedsKnife)]
            val moving = snapshot.pSpeedSq > 400f
            val legClip = if (moving) 1 else 0
            val upperClip = if (snapshot.pMuzzle > 0f) 2 else if (moving) 1 else 0
            val legTime = if (snapshot.pIsDashing) snapshot.time * 2.1f else snapshot.time
            val upperTime = if (upperClip == 2) (0.055f - snapshot.pMuzzle).coerceAtLeast(0f) * 3.8f else snapshot.time
            val recoil = (snapshot.pMuzzle / 0.055f).coerceIn(0f, 1f) * 0.14f
            val lean = if (snapshot.pIsDashing) -14f else 0f
            setInstance(
                flash = if (snapshot.pHurt > 0.6f) 0.9f else 0f,
                emissive = if (snapshot.pOverdrive) 1.55f else 1.15f
            )
            heroMesh.drawOperator(
                uModel, px3, pz3,
                moveYawDeg = -snapshot.pMoveAngle * 57.29578f,
                aimYawDeg = -snapshot.pAimAngle * 57.29578f,
                scale = 0.98f,
                legClip = legClip, upperClip = upperClip,
                legTime = legTime, upperTime = upperTime,
                weaponMesh = weaponMesh,
                recoilKick = recoil,
                dashLeanDeg = lean
            )
        }

        // 11. Translucent & Additive 3D FX passes
        drawFxPasses(s, px3, pz3)
    }

    private fun drawFxPasses(s: Float, px3: Float, pz3: Float) {
        glUseProgram(fxProg)
        glDisableVertexAttribArray(2)
        glEnableVertexAttribArray(0)
        glEnableVertexAttribArray(1)
        glUniformMatrix4fv(uFxCamera, 1, false, camera.vpSnapshot, 0)

        // --- Pass A: Alpha-blended ground decals, cones, warnings, blood, casings ---
        fx.begin()
        // Flashlight cone on the ground in front of operator
        fx.coneXZ(px3, pz3, snapshot.pAimAngle, 3.8f, 0.14f, 1.4f, 0.045f, 1f, 0.95f, 0.72f, 0.24f, 0.0f)

        // Blood stains
        if (snapshot.blood) {
            for (i in 0 until snapshot.stainCount) {
                val st = snapshot.stains[i]
                if (!camera.isVisibleSim(st.x, st.y, 120f)) continue
                val a = (0.58f * (1f - st.age / 25f)).coerceIn(0f, 0.58f)
                fx.discXZ(st.x * s, st.y * s, st.size * s * 1.15f, 0.03f, 0.36f, 0.06f, 0.05f, a, a * 0.4f, 10)
            }
        }

        // Brass shell casings
        if (snapshot.quality >= 2) {
            for (i in 0 until snapshot.casingCount) {
                val c = snapshot.casings[i]
                if (!camera.isVisibleSim(c.x, c.y, 80f)) continue
                val d = min(42f, c.age * 195f)
                val cx = (c.x - sin(c.angle) * d) * s
                val cz = (c.y + cos(c.angle) * d) * s
                fx.quadXZ(cx, cz, 0.05f, 0.025f, 0.04f, 0.85f, 0.70f, 0.38f, 0.88f)
            }
        }

        // Laser trap floor zone tint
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
                fx.quadXZ(cx, cz, hw, hd, 0.05f, 0f, 0.92f, 1f, pulse)
            } else {
                fx.quadXZ(cx, cz, hw, hd, 0.04f, 0f, 0.7f, 0.88f, 0.08f)
            }
        }

        // Hazards (toxic spills / slam warnings)
        for (i in 0 until snapshot.hazardCount) {
            val h = snapshot.hazards[i]
            val r = h.radius * s
            val a = if (h.warning) 0.20f + 0.12f * sin(snapshot.uiTime * 15f) else 0.44f
            if (h.toxic) fx.discXZ(h.x * s, h.y * s, r, 0.055f, 0.65f, 0.90f, 0.25f, a, a * 0.6f, 18)
            else fx.discXZ(h.x * s, h.y * s, r, 0.055f, 1f, 0.30f, 0.12f, a, a * 0.5f, 18)
            fx.ringXZ(h.x * s, h.y * s, r * 0.92f, r, 0.065f, if (h.toxic) 0.7f else 1f, if (h.toxic) 0.95f else 0.32f, 0.2f, 0.82f, 20)
        }

        // Enemy telegraphs (charger red lane & phantom/brute charge aura)
        for (i in 0 until snapshot.enemyCount) {
            val e = snapshot.enemies[i]
            if (e.isTelegraphing) {
                val r = e.radius * s
                fx.rotQuadXZ(e.x * s, e.y * s, e.facing, r, r + 3.75f, r * 0.62f, 0.06f, 0.95f, 0.20f, 0.12f, 0.44f)
            }
            if ((e.type == EnemyType.PHANTOM || e.type == EnemyType.BRUTE) && e.aiTimer < 0.45f) {
                fx.ringXZ(e.x * s, e.y * s, e.radius * s * 1.15f, e.radius * s * 1.55f, 0.07f, 1f, 0.68f, 0.18f, 0.55f, 14)
            }
        }

        // Mine blast radius indicators
        for (i in 0 until snapshot.mineCount) {
            val m = snapshot.mines[i]
            if (!camera.isVisibleSim(m.x, m.y, 160f)) continue
            val r = m.blastRadius * s
            val a = if (m.armed) 0.28f + 0.18f * sin(snapshot.uiTime * 14f) else 0.16f
            fx.ringXZ(m.x * s, m.y * s, r * 0.94f, r, 0.055f, 1f, if (m.armed) 0.30f else 0.80f, 0.15f, a, 16)
        }

        // Grenade landing zones
        for (i in 0 until snapshot.grenadeCount) {
            val g = snapshot.grenades[i]
            val r = g.radius * s
            val gr = if (g.aiming) 1f else 1f
            val gg = if (g.aiming) 0.82f else 0.38f
            val gb = if (g.aiming) 0.42f else 0.18f
            fx.ringXZ(g.x * s, g.y * s, r * 0.93f, r, 0.07f, gr, gg, gb, 0.78f, 22)
            if (g.aiming) {
                fx.beam3D(g.ox * s, 0.95f, g.oy * s, g.x * s, 0.15f, g.y * s, 0.045f, gr, gg, gb, 0.65f, 0.65f)
            }
        }

        // Training destination ring on floor
        if (snapshot.hasTrainingMark) {
            val pulse = 0.92f + 0.14f * sin(snapshot.uiTime * 6f)
            fx.ringXZ(snapshot.trainX * s, snapshot.trainY * s, 0.68f * pulse, 0.85f * pulse, 0.08f, 1f, 0.78f, 0.36f, 0.85f, 22)
        }

        fx.flush(additive = false)

        // --- Pass B: Additive glow beams, bullets, muzzle flash, lightning, portals, particles ---
        fx.begin()
        // Spawn portals
        for (i in 0 until snapshot.portalCount) {
            val pt = snapshot.portals[i]
            if (!camera.isVisibleSim(pt.x, pt.y, 120f)) continue
            val pulse = 0.55f + 0.45f * sin(pt.timer * 22f)
            fx.discXZ(pt.x * s, pt.y * s, 0.72f, 0.07f, 1f, 0.24f, 0.10f, 0.62f * pulse, 0f, 14)
            fx.ringXZ(pt.x * s, pt.y * s, 0.48f, 0.64f, 0.08f, 1f, 0.30f, 0.14f, 0.8f * pulse, 14)
        }

        // Subtle glowing beacon columns on key stations
        for (i in 0 until snapshot.stationCount) {
            val st = snapshot.stations[i]
            if (!snapshot.unlockedZones[st.zoneId.coerceIn(0, 7)]) continue
            if (!camera.isVisibleSim(st.x, st.y, 160f)) continue
            if (st.kind == InteractableKind.MYSTERY_BOX && st.boxPhase != BoxPhase.IDLE) {
                fx.beamColumn(st.x * s, st.y * s, 0.8f, 6.2f, 0.28f, 1f, 0.76f, 0.28f, 0.32f, 0f)
            } else if (st.kind == InteractableKind.PACK_A_PUNCH && snapshot.powerOn) {
                fx.beamColumn(st.x * s, st.y * s, 0.6f, 3.8f, 0.22f, 0.74f, 0.26f, 1f, 0.20f, 0f)
            } else if (st.kind == InteractableKind.BRAZIER) {
                val p = 0.85f + 0.2f * sin(snapshot.uiTime * 8f + i)
                fx.diamond3D(st.x * s, 1.35f, st.y * s, 0.24f * p, 1f, 0.56f, 0.14f, 0.48f)
            } else if (st.kind == InteractableKind.TELEPORTER && snapshot.powerOn) {
                fx.ringXZ(st.x * s, st.y * s, 0.82f, 0.94f, 0.30f, 0.2f, 1f, 0.82f, 0.62f, 18)
            }
        }

        // Tactical aim laser beam for crisp twin-stick aiming in 3D perspective
        val aimDx = cos(snapshot.pAimAngle)
        val aimDz = sin(snapshot.pAimAngle)
        val laserAlpha = if (snapshot.pFiring) 0.42f else 0.22f
        val lr = when {
            snapshot.pInstaKill -> 1.0f
            snapshot.pOverdrive -> 0.35f
            snapshot.mapId == MapId.HYPERION_LABYRINTH -> 0.36f
            else -> 1.0f
        }
        val lg = when {
            snapshot.pInstaKill -> 0.28f
            snapshot.pOverdrive -> 0.95f
            snapshot.mapId == MapId.HYPERION_LABYRINTH -> 0.90f
            snapshot.mapId == MapId.VECTOR_CATACOMBS -> 0.62f
            else -> 0.78f
        }
        val lb = when {
            snapshot.pInstaKill -> 0.22f
            snapshot.pOverdrive -> 1.0f
            snapshot.mapId == MapId.HYPERION_LABYRINTH -> 1.0f
            snapshot.mapId == MapId.VECTOR_CATACOMBS -> 0.28f
            else -> 0.42f
        }
        fx.beam3D(
            px3 + aimDx * 0.7f, 1.32f, pz3 + aimDz * 0.7f,
            px3 + aimDx * 5.7f, 1.32f, pz3 + aimDz * 5.7f,
            0.025f, lr, lg, lb, laserAlpha, laserAlpha * 0.18f
        )

        // Player muzzle flash
        if (snapshot.pMuzzle > 0f) {
            val kick = snapshot.pMuzzle / 0.055f
            val mx = px3 + aimDx * 1.15f
            val mz = pz3 + aimDz * 1.15f
            fx.diamond3D(mx, 1.38f, mz, 0.28f + 0.22f * kick, 1f, 0.82f, 0.38f, 0.88f * kick)
        }

        // Player projectiles
        for (i in 0 until snapshot.pBulletCount) {
            val b = snapshot.pBullets[i]
            val r = FxBatch3D.red(b.color); val g = FxBatch3D.green(b.color); val bl = FxBatch3D.blue(b.color)
            if (b.isWonder && b.isExplosive) {
                fx.diamond3D(b.x * s, 1.25f, b.y * s, b.radius * s * 1.55f, r, g, bl, 0.95f)
            } else {
                val w = (b.radius * s * 0.65f).coerceIn(0.055f, 0.16f)
                fx.beam3D(b.px * s, 1.28f, b.py * s, b.x * s, 1.28f, b.y * s, w * 1.5f, r, g, bl, 0.32f, 0.90f)
                fx.beam3D(b.px * s, 1.28f, b.py * s, b.x * s, 1.28f, b.y * s, w * 0.55f, 1f, 1f, 0.95f, 0.5f, 1f)
            }
        }

        // Enemy projectiles
        for (i in 0 until snapshot.eBulletCount) {
            val b = snapshot.eBullets[i]
            val r = FxBatch3D.red(b.color); val g = FxBatch3D.green(b.color); val bl = FxBatch3D.blue(b.color)
            fx.diamond3D(b.x * s, 1.18f, b.y * s, (b.radius * s * 1.45f).coerceAtLeast(0.14f), r, g, bl, 0.92f)
        }

        // Particles (sparks, rings, shards, lightning, ghosts)
        for (i in 0 until snapshot.particleCount) {
            val p = snapshot.particles[i]
            val u = p.lifeRatio
            val cr = FxBatch3D.red(p.color); val cg = FxBatch3D.green(p.color); val cb = FxBatch3D.blue(p.color)
            when (p.kind) {
                ParticleKind.SPARK -> {
                    val sz = (p.size * u * s * 1.45f).coerceAtLeast(0.04f)
                    fx.diamond3D(p.x * s, 0.85f, p.y * s, sz, cr, cg, cb, u * 0.85f)
                }
                ParticleKind.RING -> {
                    val rad = (p.size + (p.endSize - p.size) * (1f - u)) * s
                    fx.ringXZ(p.x * s, p.y * s, max(0.05f, rad - 0.16f), rad, 0.12f, cr, cg, cb, u * 0.85f, 20)
                }
                ParticleKind.SHARD -> {
                    val sz = p.size * (0.4f + 0.6f * u) * s * 1.5f
                    val dx = cos(p.angle) * sz; val dz = sin(p.angle) * sz
                    fx.beam3D(p.x * s - dx, 0.9f, p.y * s - dz, p.x * s + dx, 0.9f, p.y * s + dz, 0.045f, cr, cg, cb, u)
                }
                ParticleKind.GHOST -> {
                    fx.discXZ(p.x * s, p.y * s, p.size * s * 1.1f, 0.25f, cr, cg, cb, u * 0.35f, 0f, 10)
                }
                ParticleKind.LIGHTNING -> {
                    val x0 = p.x * s; val z0 = p.y * s
                    val x1 = p.ex * s; val z1 = p.ey * s
                    val dx = x1 - x0; val dz = z1 - z0
                    val len = max(0.01f, hypot(dx, dz))
                    val nx = -dz / len; val nz = dx / len
                    var px = x0; var pz = z0
                    for (seg in 1..4) {
                        val f = seg / 4f
                        val j = if (seg == 4) 0f else (rng.nextFloat() * 2f - 1f) * 0.26f
                        val tx = x0 + dx * f + nx * j
                        val tz = z0 + dz * f + nz * j
                        fx.beam3D(px, 1.15f, pz, tx, 1.15f, tz, 0.06f * u + 0.02f, cr, cg, cb, u, u)
                        px = tx; pz = tz
                    }
                }
            }
        }

        fx.flush(additive = true)
    }

    companion object {
        const val MESH_VERT_SHADER = """
            uniform mat4 uModel, uCamera;
            uniform mediump float uTheme, uPower;
            attribute vec3 position, normal, color;
            varying mediump vec3 vLit, vPos, vRawColor;
            varying mediump vec2 vNdc;
            void main() {
                vec4 p = uModel * vec4(position, 1.0);
                vPos = p.xyz;
                vec4 clip = uCamera * p;
                gl_Position = clip;
                vNdc = clip.xy / max(clip.w, 0.001);
                vRawColor = color;
                vec3 n = normalize(mat3(uModel) * normal);
                if (uTheme < 0.5) {
                    // Búnker 17: warm industrial concrete + cool steel rim
                    float key = max(dot(n, normalize(vec3(-0.55, 1.0, 0.42))), 0.0);
                    float rim = max(dot(n, normalize(vec3(0.45, 0.62, -0.92))), 0.0);
                    vec3 amb = mix(vec3(0.24, 0.23, 0.25), vec3(0.32, 0.34, 0.36), uPower);
                    vec3 keyC = mix(vec3(0.68, 0.58, 0.46), vec3(0.92, 0.85, 0.72), uPower);
                    vLit = color * (amb + key * keyC + rim * vec3(0.30, 0.36, 0.44));
                } else if (uTheme < 1.5) {
                    // Complejo Hélix: clinical cool blue/cyan + dark bounce
                    float key = max(dot(n, normalize(vec3(-0.52, 1.0, 0.42))), 0.0);
                    float rim = max(dot(n, normalize(vec3(0.55, 0.65, -0.88))), 0.0);
                    float bounce = max(dot(n, vec3(0.0, -1.0, 0.0)), 0.0);
                    vec3 amb = mix(vec3(0.16, 0.23, 0.30), vec3(0.22, 0.30, 0.38), uPower);
                    vec3 keyC = mix(vec3(0.58, 0.74, 0.88), vec3(0.78, 0.92, 1.0), uPower);
                    vLit = color * (amb + key * keyC + rim * vec3(0.22, 0.58, 0.82) + bounce * vec3(0.07, 0.16, 0.22));
                } else {
                    // Osario: warm torchlight key + cold moonlight rim
                    float key = max(dot(n, normalize(vec3(-0.48, 0.96, 0.48))), 0.0);
                    float rim = max(dot(n, normalize(vec3(0.50, 0.58, -0.92))), 0.0);
                    vec3 amb = mix(vec3(0.22, 0.18, 0.17), vec3(0.28, 0.24, 0.22), uPower);
                    vec3 keyC = mix(vec3(0.86, 0.62, 0.38), vec3(0.96, 0.76, 0.50), uPower);
                    vLit = color * (amb + key * keyC + rim * vec3(0.26, 0.30, 0.42));
                }
            }
        """

        const val MESH_FRAG_SHADER = """
            precision mediump float;
            varying vec3 vLit, vPos, vRawColor;
            varying vec2 vNdc;
            uniform mediump float uTheme, uPower, uHellhound;
            uniform float uFlash, uStun, uBurn, uDarken, uAlpha, uCutaway, uEmissive;
            uniform vec2 uPlayerPos, uFogCenter;
            uniform vec4 uTint;
            uniform vec3 uLights[4];
            uniform vec3 uLightCols[4];
            uniform vec2 uShadows[12];
            uniform int uShadowCount;

            void main() {
                if (uCutaway > 0.5 && vPos.y > 0.42) {
                    if (vPos.z > uPlayerPos.y + 0.35 && vPos.z < uPlayerPos.y + 4.4 && abs(vPos.x - uPlayerPos.x) < 2.15) {
                        float checker = mod(floor(gl_FragCoord.x * 0.5) + floor(gl_FragCoord.y * 0.5), 2.0);
                        if (checker < 0.5) discard;
                    }
                }
                vec3 c = vLit;
                // Auto-emissive glow for vivid cyan, alarm red, amber flame, toxic green & PaP violet
                float cyanM = smoothstep(0.32, 0.62, vRawColor.b) * smoothstep(0.28, 0.58, vRawColor.g) * (1.0 - smoothstep(0.20, 0.52, vRawColor.r));
                float redM = smoothstep(0.50, 0.80, vRawColor.r) * (1.0 - smoothstep(0.06, 0.24, vRawColor.g));
                float greenM = smoothstep(0.45, 0.78, vRawColor.g) * (1.0 - smoothstep(0.18, 0.45, vRawColor.b));
                float violetM = smoothstep(0.35, 0.68, vRawColor.b) * smoothstep(0.26, 0.58, vRawColor.r) * (1.0 - smoothstep(0.14, 0.35, vRawColor.g));
                float amberM = smoothstep(0.58, 0.88, vRawColor.r) * smoothstep(0.24, 0.55, vRawColor.g) * (1.0 - smoothstep(0.12, 0.28, vRawColor.b));
                c += (vRawColor * cyanM * 0.34 + vec3(0.52, 0.08, 0.05) * redM + vRawColor * greenM * 0.32 + vec3(0.48, 0.14, 0.68) * violetM + vec3(0.30, 0.16, 0.02) * amberM) * uEmissive;

                // 4 dynamic point lights
                for (int i = 0; i < 4; i++) {
                    float d = distance(vPos, uLights[i]);
                    float att = max(0.0, 1.0 - d * 0.24);
                    c += uLightCols[i] * (att * att) * 0.40;
                }

                // Actor contact shadows on floor
                if (vPos.y < 0.08) {
                    for (int i = 0; i < 12; i++) {
                        if (i >= uShadowCount) break;
                        vec2 sv = vPos.xz - uShadows[i] - vec2(0.12, -0.05);
                        c *= 0.42 + 0.58 * smoothstep(0.02, 0.58, dot(sv, sv));
                    }
                }

                c *= (1.0 - uDarken);
                if (uTint.a > 0.01) c = mix(c, uTint.rgb, uTint.a);
                if (uStun > 0.01) c = mix(c, vec3(0.35, 0.88, 1.0), uStun * 0.65);
                if (uBurn > 0.01) c = mix(c, vec3(1.0, 0.36, 0.08), uBurn * 0.60);

                // Subtle distance fog tuned per map theme + hellhound crimson mist
                vec3 fogCol = vec3(0.024, 0.030, 0.040);
                if (uTheme > 0.5 && uTheme < 1.5) fogCol = vec3(0.016, 0.042, 0.068);
                else if (uTheme >= 1.5) fogCol = vec3(0.042, 0.024, 0.020);
                fogCol = mix(fogCol, vec3(0.22, 0.025, 0.018), uHellhound * 0.55);
                float fog = smoothstep(8.5, 22.0, length(vPos.xz - uFogCenter));
                c = mix(c, fogCol, fog * 0.42);

                float vig = 1.0 - 0.16 * clamp(dot(vNdc, vNdc), 0.0, 1.6);
                c *= vig;

                vec3 outCol = pow(max(c, vec3(0.0)), vec3(0.4545)) + uFlash * vec3(0.82, 0.24, 0.12);
                gl_FragColor = vec4(outCol, uAlpha);
            }
        """

        const val FX_VERT_SHADER = """
            uniform mat4 uCamera;
            attribute vec3 position;
            attribute vec4 color;
            varying mediump vec4 vColor;
            void main() {
                gl_Position = uCamera * vec4(position, 1.0);
                vColor = color;
            }
        """

        const val FX_FRAG_SHADER = """
            precision mediump float;
            varying vec4 vColor;
            void main() {
                gl_FragColor = vColor;
            }
        """
    }
}
