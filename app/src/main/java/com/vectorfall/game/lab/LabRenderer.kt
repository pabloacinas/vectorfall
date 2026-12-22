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
    private var feet = 0
    private var last = 0L
    @Volatile var restart = false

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
            attribute vec3 position, normal, color;
            varying mediump vec3 lit, pos;
            void main() {
                vec4 p = model * vec4(position,1.);
                pos = p.xyz;
                gl_Position = camera * p;
                vec3 n = mat3(model) * normal;
                float key = max(dot(n,normalize(vec3(-.6,1.,.35))),0.);
                float rim = max(dot(n,normalize(vec3(.4,.6,-1.))),0.);
                lit = color * (vec3(.32,.36,.41) + key*vec3(.89,.82,.67) + rim*vec3(.33,.41,.49));
            }
        """)
        val fragment = shader(GL_FRAGMENT_SHADER, """
            precision mediump float;
            varying vec3 lit, pos;
            uniform float flash;
            uniform vec2 feet[4];
            void main() {
                vec3 c = lit;
                float red = max(0.,1.-distance(pos,vec3(0.,2.,-4.7))*.27);
                c += vec3(.6,.043,.012)*red*red;
                if (pos.y < .06) {
                    for (int i=0;i<4;i++) {
                        vec2 v = pos.xz - feet[i] - vec2(.15,-.06);
                        c *= .38 + .62*smoothstep(.02,.53,dot(v,v));
                    }
                }
                gl_FragColor = vec4(pow(c,vec3(.4545)) + flash*vec3(.8,.23,.11),1.);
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
        feet = glGetUniformLocation(program,"feet[0]")
        glEnable(GL_DEPTH_TEST)
        glClearColor(.048f,.064f,.072f,1f)
        for (name in listOf("floor","lane","gate","wall","barrel","terminal","crate","ceniza","zombie"))
            kit[name] = KitMesh(assets,name)
        last = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        glViewport(0,0,w,h)
        val x = span(w,h)/2
        val y = x*h/w
        val projection = FloatArray(16)
        val view = FloatArray(16)
        val vp = FloatArray(16)
        Matrix.orthoM(projection,0,-x,x,-y,y,.1f,60f)
        Matrix.setLookAtM(view,0,0f,.78f+25*TILT_SIN,25*TILT_COS,0f,.78f,0f,0f,1f,0f)
        Matrix.multiplyMM(vp,0,projection,0,view,0)
        glUniformMatrix4fv(camera,1,false,vp,0)
    }

    private fun draw(name: String,x: Float,z: Float,yaw: Float=0f) {
        kit.getValue(name).draw(transform,x,z,yaw,0,0f)
    }

    private fun actor(name: String,a: Actor,duration: Float) {
        if (a.hp == 0) return
        glUniform1f(flash,if (a.flash > 0) 1f else 0f)
        val clip = if (a.attack > 0) 2 else if (a.walking) 1 else 0
        kit.getValue(name).draw(transform,a.pos.x,a.pos.y,a.yaw,clip,
            if (clip == 2) duration-a.attack else world.time)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        var dt = min(.05f,(now-last)*1e-9f)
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
        glUniform1f(flash,0f)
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
