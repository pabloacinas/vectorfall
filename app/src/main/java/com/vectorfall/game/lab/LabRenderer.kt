package com.vectorfall.game.lab

import android.content.res.AssetManager
import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

internal fun span(w: Int,h: Int) = max(19.2f,11.8f*w/h)

internal class LabRenderer(private val assets: AssetManager, private val world: LabWorld) : GLSurfaceView.Renderer {
    private val kit = mutableMapOf<String,KitMesh>()
    private val shadows = FloatArray(8)
    private var transform = 0
    private var camera = 0
    private var flash = 0
    private var freeze = 0
    private var mode = 0
    private var purgeWave = 0
    private var feet = 0
    private var last = 0L
    @Volatile var restart = false
    @Volatile var vpMatrix: FloatArray = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
        private set

    private val isHelix get() = world.sector == LabSector.HELIX

    fun project(wx: Float, wy: Float, wz: Float, viewW: Float, viewH: Float, out: FloatArray): Boolean {
        val m = vpMatrix
        val x = m[0]*wx + m[4]*wy + m[8]*wz + m[12]
        val y = m[1]*wx + m[5]*wy + m[9]*wz + m[13]
        val w = m[3]*wx + m[7]*wy + m[11]*wz + m[15]
        if (abs(w) < 1e-4f) return false
        out[0] = (x / w * 0.5f + 0.5f) * viewW
        out[1] = (0.5f - y / w * 0.5f) * viewH
        return true
    }

    private fun shader(kind: Int, source: String): Int {
        val id = glCreateShader(kind)
        glShaderSource(id,source)
        glCompileShader(id)
        val status = IntArray(1)
        glGetShaderiv(id,GL_COMPILE_STATUS,status,0)
        check(status[0] != 0) { glGetShaderInfoLog(id) }
        return id
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val program = glCreateProgram()
        val vertex = shader(GL_VERTEX_SHADER, """
            uniform mat4 model, camera;
            uniform mediump float mode;
            attribute vec3 position, normal, color;
            varying mediump vec3 lit, pos, rawColor;
            varying mediump vec2 ndc;
            void main() {
                vec4 p = model * vec4(position,1.);
                pos = p.xyz;
                vec4 clip = camera * p;
                gl_Position = clip;
                ndc = clip.xy / max(clip.w, .001);
                rawColor = color;
                vec3 n = normalize(mat3(model) * normal);
                if (mode < .5) {
                    float key = max(dot(n,normalize(vec3(-.6,1.,.35))),0.);
                    float rim = max(dot(n,normalize(vec3(.4,.6,-1.))),0.);
                    lit = color * (vec3(.32,.36,.41) + key*vec3(.89,.82,.67) + rim*vec3(.33,.41,.49));
                } else {
                    float key = max(dot(n,normalize(vec3(-.52,1.,.42))),0.);
                    float rim = max(dot(n,normalize(vec3(.55,.65,-.88))),0.);
                    float bounce = max(dot(n,vec3(0.,-1.,0.)),0.);
                    lit = color * (vec3(.20,.28,.36) + key*vec3(.76,.90,1.) + rim*vec3(.20,.58,.82) + bounce*vec3(.07,.16,.22));
                }
            }
        """)
        val fragment = shader(GL_FRAGMENT_SHADER, """
            precision mediump float;
            varying vec3 lit, pos, rawColor;
            varying vec2 ndc;
            uniform float flash, freeze, mode, purgeWave;
            uniform vec2 feet[4];
            void main() {
                vec3 c = lit;
                if (mode < .5) {
                    float red = max(0.,1.-distance(pos,vec3(0.,2.,-4.7))*.27);
                    c += vec3(.6,.043,.012)*red*red;
                    if (pos.y < .06) {
                        for (int i=0;i<4;i++) {
                            vec2 v = pos.xz - feet[i] - vec2(.15,-.06);
                            c *= .38 + .62*smoothstep(.02,.53,dot(v,v));
                        }
                    }
                    gl_FragColor = vec4(pow(c,vec3(.4545)) + flash*vec3(.8,.23,.11),1.);
                    return;
                }
                float cyanMask = smoothstep(.32,.62,rawColor.b) * smoothstep(.28,.58,rawColor.g) * (1.-smoothstep(.20,.52,rawColor.r));
                float redMask = smoothstep(.52,.82,rawColor.r) * (1.-smoothstep(.06,.22,rawColor.g));
                c += rawColor * cyanMask * .58 + vec3(.58,.06,.04) * redMask;
                float alarm = max(0.,1.-distance(pos,vec3(0.,2.6,-4.6))*.23);
                c += vec3(.48,.05,.04)*alarm*alarm;
                float core = max(0.,1.-distance(pos,vec3(0.,1.4,-.4))*.19);
                c += vec3(.05,.32,.44)*core*core*(1.+purgeWave*1.35);
                float capL = max(0.,1.-distance(pos,vec3(-3.8,1.2,0.))*.24);
                float capR = max(0.,1.-distance(pos,vec3(3.8,1.2,0.))*.24);
                c += vec3(.04,.20,.28)*(capL*capL + capR*capR);
                if (pos.y < .10) {
                    for (int i=0;i<4;i++) {
                        vec2 v = pos.xz - feet[i] - vec2(.12,-.05);
                        c *= .28 + .72*smoothstep(.02,.64,dot(v,v));
                    }
                    float wallAo = smoothstep(6.9,8.1,abs(pos.x)) + smoothstep(-4.1,-5.1,pos.z);
                    c *= 1. - .34*min(1.,wallAo);
                    if (purgeWave > .01) {
                        float dp = distance(pos.xz,vec2(0.,-.4));
                        float ring = exp(-pow((dp - (1.-purgeWave)*8.2)*1.6,2.));
                        float mist = smoothstep(7.6,1.2,dp) * purgeWave;
                        c += vec3(.14,.62,.82)*(ring*.95 + mist*.32);
                    }
                }
                float fog = smoothstep(4.5,14.5,length(pos.xz - vec2(0.,.5)));
                c = mix(c, vec3(.018,.048,.078), fog*.36);
                c = mix(c, vec3(.38,.88,1.), freeze*.58);
                float vig = 1. - .22*clamp(dot(ndc,ndc),0.,1.5);
                c *= vig;
                gl_FragColor = vec4(pow(max(c,vec3(0.)),vec3(.4545)) + flash*vec3(.8,.23,.11),1.);
            }
        """)
        glAttachShader(program,vertex)
        glAttachShader(program,fragment)
        glBindAttribLocation(program,0,"position")
        glBindAttribLocation(program,1,"normal")
        glBindAttribLocation(program,2,"color")
        glLinkProgram(program)
        val status = IntArray(1)
        glGetProgramiv(program,GL_LINK_STATUS,status,0)
        check(status[0] != 0) { glGetProgramInfoLog(program) }
        glUseProgram(program)
        for (i in 0..2) glEnableVertexAttribArray(i)
        transform = glGetUniformLocation(program,"model")
        camera = glGetUniformLocation(program,"camera")
        flash = glGetUniformLocation(program,"flash")
        freeze = glGetUniformLocation(program,"freeze")
        mode = glGetUniformLocation(program,"mode")
        purgeWave = glGetUniformLocation(program,"purgeWave")
        feet = glGetUniformLocation(program,"feet[0]")
        glEnable(GL_DEPTH_TEST)
        if (isHelix) {
            glClearColor(.016f,.038f,.058f,1f)
            for (name in listOf("helix_floor","helix_lane","helix_gate","helix_wall",
                "helix_capsule","helix_console","helix_purge","helix_crate","ceniza","helix_zombie"))
                kit[name] = KitMesh(assets,name)
        } else {
            glClearColor(.048f,.064f,.072f,1f)
            for (name in listOf("floor","lane","gate","wall","barrel","terminal","crate","ceniza","zombie"))
                kit[name] = KitMesh(assets,name)
        }
        last = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        glViewport(0,0,w,h)
        val projection = FloatArray(16)
        val view = FloatArray(16)
        val vp = FloatArray(16)
        if (isHelix) {
            val aspect = w.toFloat() / max(1, h).toFloat()
            val fov = if (aspect < 1.65f) 34f else 31f
            val dist = if (aspect < 1.65f) 24.5f else 22.8f
            Matrix.perspectiveM(projection,0,fov,aspect,1f,90f)
            Matrix.setLookAtM(
                view,0,
                0f, 1.05f + dist * HELIX_TILT_SIN, dist * HELIX_TILT_COS,
                0f, 1.05f, -0.10f,
                0f, 1f, 0f
            )
        } else {
            val x = span(w,h)/2
            val y = x*h/w
            Matrix.orthoM(projection,0,-x,x,-y,y,.1f,60f)
            Matrix.setLookAtM(view,0,0f,.78f+25*TILT_SIN,25*TILT_COS,0f,.78f,0f,0f,1f,0f)
        }
        Matrix.multiplyMM(vp,0,projection,0,view,0)
        vpMatrix = vp
        glUniformMatrix4fv(camera,1,false,vp,0)
    }

    private fun draw(name: String,x: Float,z: Float,yaw: Float=0f) {
        kit.getValue(name).draw(transform,x,z,yaw,0,0f)
    }

    private fun actor(name: String,a: Actor,duration: Float,scale: Float=1f) {
        if (a.hp == 0) return
        glUniform1f(flash,if (a.flash > 0) 1f else 0f)
        glUniform1f(freeze,if (a.frozen > 0f) min(1f, a.frozen * .8f + .35f) else 0f)
        val clip = if (a.attack > 0) 2 else if (a.walking) 1 else 0
        val animTime = if (clip == 2) duration-a.attack else if (a.frozen > 0f) world.time * .2f else world.time
        kit.getValue(name).draw(transform,a.pos.x,a.pos.y,a.yaw,clip,animTime,scale)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        var dt = if (last == 0L) 0f else min(.05f,(now-last)*1e-9f)
        last = now
        synchronized(world) {
            if (restart) {
                world.reset()
                restart = false
            }
            while (dt > 0) {
                val step = min(dt,1f/60)
                world.step(step)
                dt -= step
            }
        }
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        for (i in 0..3) {
            val a = if (i==0) world.hero else world.enemies[i-1]
            shadows[2*i] = if (a.hp == 0) 50f else a.pos.x
            shadows[2*i+1] = a.pos.y
        }
        glUniform2fv(feet,4,shadows,0)
        glUniform1f(mode,if (isHelix) 1f else 0f)
        glUniform1f(purgeWave,if (isHelix && world.purgeActive > 0f) world.purgeActive / PURGE_DURATION else 0f)
        glUniform1f(flash,0f)
        glUniform1f(freeze,0f)
        if (isHelix) {
            for (x in -7..7 step 2) {
                for (z in -4..4 step 2) {
                    val isLane = abs(x) == 1 || z == 0
                    val yaw = if (z == 0 && abs(x) != 1) 90f else 0f
                    draw(if (isLane) "helix_lane" else "helix_floor",x.toFloat(),z.toFloat(),yaw)
                }
                if (abs(x)>1) draw("helix_wall",x.toFloat(),-5f)
            }
            for (z in -4..4 step 2) {
                draw("helix_wall",-8f,z.toFloat(),90f)
                draw("helix_wall",8f,z.toFloat(),-90f)
            }
            draw("helix_gate",0f,-5f)
            for (p in world.props) draw(p.model,p.x,p.z,p.yaw)
            actor("ceniza",world.hero,.21f,1.18f)
            for (e in world.enemies) actor("helix_zombie",e,.62f,1.18f)
        } else {
            for (x in -7..7 step 2) {
                for (z in -4..4 step 2)
                    draw(if (abs(x)==1) "lane" else "floor",x.toFloat(),z.toFloat())
                if (abs(x)>1) draw("wall",x.toFloat(),-5f)
            }
            for (z in -4..4 step 2) {
                draw("wall",-8f,z.toFloat(),90f)
                draw("wall",8f,z.toFloat(),-90f)
            }
            draw("gate",0f,-5f)
            for (p in world.props) draw(p.model,p.x,p.z,p.yaw)
            actor("ceniza",world.hero,.21f)
            for (e in world.enemies) actor("zombie",e,.62f)
        }
    }
}
