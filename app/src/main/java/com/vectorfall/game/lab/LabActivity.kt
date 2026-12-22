package com.vectorfall.game.lab

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import com.vectorfall.game.input.GamepadController
import com.vectorfall.game.input.InputState
import com.vectorfall.game.input.TouchController
import kotlin.math.min

class LabActivity : Activity() {
    private lateinit var world: LabWorld
    private lateinit var surface: GLSurfaceView
    private lateinit var renderer: LabRenderer
    private val pad = GamepadController()
    private val touch = TouchController()
    private val input = InputState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        world = LabWorld(assets.open("models3d/room.txt").bufferedReader().use { it.readLines() })
        renderer = LabRenderer(assets,world)
        surface = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            keepScreenOn = true
        }
        setContentView(FrameLayout(this).apply {
            addView(surface)
            addView(Hud())
        })
    }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    override fun onResume() {
        super.onResume()
        surface.onResume()
    }

    override fun onPause() {
        surface.onPause()
        touch.reset()
        controls(0f,0f,0f,0f)
        super.onPause()
    }

    private fun controls(x: Float,y: Float,ax: Float,ay: Float) = synchronized(world) {
        world.move.set(x,y)
        world.aim.set(ax,ay)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (!pad.onGenericMotionEvent(event,true,input)) return super.onGenericMotionEvent(event)
        controls(pad.leftX,pad.leftY,pad.rightX,pad.rightY)
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_B -> finish()
            KeyEvent.KEYCODE_BUTTON_A -> if (synchronized(world) { world.over }) renderer.restart = true
            else -> return super.onKeyDown(keyCode,event)
        }
        return true
    }

    private inner class Hud : View(this@LabActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        private val amber = 0xffffbd51.toInt()
        private val panel = 0xdc101619.toInt()
        private val labels = Array(4) { "BÚNKER 17    /    $it DE 3" }

        override fun onSizeChanged(w: Int,h: Int,oldw: Int,oldh: Int) {
            touch.resize(w.toFloat(),h.toFloat())
            with(touch) {
                dashBtnRect.setEmpty()
                bombBtnRect.setEmpty()
                reloadBtnRect.setEmpty()
                swapWeaponBtnRect.setEmpty()
                interactBtnRect.setEmpty()
                pauseBtnRect.setEmpty()
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
                val x = event.getX(event.actionIndex)
                val y = event.getY(event.actionIndex)
                if (x > width*.84f && y < height*.12f) {
                    finish()
                    return true
                }
                if (synchronized(world) { world.over }) {
                    touch.reset()
                    renderer.restart = true
                    return true
                }
            }
            touch.onTouchEvent(event,true,input)
            controls(touch.leftAxisX,touch.leftAxisY,touch.rightAxisX,touch.rightAxisY)
            return true
        }

        private fun stick(c: Canvas,x: Float,y: Float,kx: Float,ky: Float) {
            paint.color = 0x44000000
            c.drawCircle(x,y,touch.stickRadius,paint)
            paint.color = 0x99ffce68.toInt()
            c.drawCircle(kx,ky,touch.stickRadius*.32f,paint)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val unit = min(h,w*.56f)
            synchronized(world) {
                val hero = world.hero
                if (hero.flash > 0) canvas.drawColor(0x33ff2100)
                if (hero.attack > .145f) {
                    val scale = w/span(width,height)
                    val mid = h/2 - scale*(1.44f-.78f)*TILT_COS
                    paint.color = amber
                    paint.strokeWidth = unit*.004f
                    canvas.drawLine(w/2+scale*world.rayStart.x,mid+scale*TILT_SIN*world.rayStart.y,
                        w/2+scale*world.rayEnd.x,mid+scale*TILT_SIN*world.rayEnd.y,paint)
                }
                paint.color = panel
                canvas.drawRect(0f,0f,w*.24f,h*.12f,paint)
                canvas.drawRect(w*.84f,0f,w,h*.12f,paint)
                paint.textSize = unit*.034f
                paint.color = amber
                canvas.drawText(labels[world.kills],w*.12f,h*.056f,paint)
                canvas.drawText("SALIR",w*.92f,h*.073f,paint)
                paint.color = if (hero.hp > 30) 0xffaec765.toInt() else 0xffef4831.toInt()
                canvas.drawRect(w*.025f,h*.078f,w*(.025f+.0019f*hero.hp),h*.094f,paint)
                if (world.over) {
                    paint.color = panel
                    canvas.drawRect(0f,h*.38f,w,h*.62f,paint)
                    paint.color = amber
                    paint.textSize = unit*.06f
                    canvas.drawText(if (hero.hp > 0) "SECTOR DESPEJADO" else "OPERADOR CAÍDO",w/2,h*.49f,paint)
                    paint.textSize = unit*.034f
                    canvas.drawText("TOCA O PULSA A PARA REPETIR",w/2,h*.56f,paint)
                } else {
                    if (world.time < 4f) {
                        paint.color = panel
                        canvas.drawRect(0f,h*.91f,w,h,paint)
                        paint.color = amber
                        canvas.drawText("IZQ  /  MOVER",w*.2f,h*.97f,paint)
                        canvas.drawText("DER  /  APUNTAR Y DISPARAR",w*.78f,h*.97f,paint)
                    }
                    with(touch) {
                        if (leftPointerId != -1) stick(canvas,leftOriginX,leftOriginY,leftKnobX,leftKnobY)
                        if (rightPointerId != -1) stick(canvas,rightOriginX,rightOriginY,rightKnobX,rightKnobY)
                    }
                }
            }
            postInvalidateOnAnimation()
        }
    }
}
