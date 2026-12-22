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
    companion object {
        const val EXTRA_LAB_SECTOR = "lab_sector"
    }

    private lateinit var sector: LabSector
    private lateinit var world: LabWorld
    private lateinit var surface: GLSurfaceView
    private lateinit var renderer: LabRenderer
    private val pad = GamepadController()
    private val touch = TouchController()
    private val input = InputState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sector = LabSector.fromId(intent.getStringExtra(EXTRA_LAB_SECTOR))
        world = LabWorld(assets.open(sector.roomAsset).bufferedReader().use { it.readLines() }, sector)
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
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_F ->
                synchronized(world) { world.triggerPurge() }
            else -> return super.onKeyDown(keyCode,event)
        }
        return true
    }

    private inner class Hud : View(this@LabActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        private val isHelix = sector == LabSector.HELIX
        private val accent = if (isHelix) 0xff4ceeff.toInt() else 0xffffbd51.toInt()
        private val panel = if (isHelix) 0xdc0b151e.toInt() else 0xdc101619.toInt()
        private val labels = Array(4) { "${sector.title}  /  ${3 - it} RESTANTES" }
        private val bunkerLabels = Array(4) { "BÚNKER 17    /    $it DE 3" }
        private val p0 = FloatArray(2)
        private val p1 = FloatArray(2)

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

        private fun inPurgeButton(x: Float, y: Float): Boolean {
            if (!isHelix) return false
            return x in (width * .36f)..(width * .64f) && y in (height * .82f)..(height * .95f)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
                val x = event.getX(event.actionIndex)
                val y = event.getY(event.actionIndex)
                if (x > width*.84f && y < height*.12f) {
                    finish()
                    return true
                }
                if (inPurgeButton(x, y)) {
                    val triggered = synchronized(world) { world.triggerPurge() }
                    if (triggered) return true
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
            paint.color = if (isHelix) 0x994ceeff.toInt() else 0x99ffce68.toInt()
            c.drawCircle(kx,ky,touch.stickRadius*.32f,paint)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val unit = min(h,w*.56f)
            synchronized(world) {
                val hero = world.hero
                if (hero.flash > 0) canvas.drawColor(0x33ff2100)
                if (isHelix && world.purgeActive > 3.65f) canvas.drawColor(0x224ceeff)
                if (hero.attack > .145f) {
                    val muzzleY = if (isHelix) 1.44f * 1.18f else 1.44f
                    if (renderer.project(world.rayStart.x, muzzleY, world.rayStart.y, w, h, p0) &&
                        renderer.project(world.rayEnd.x, muzzleY, world.rayEnd.y, w, h, p1)) {
                        paint.color = accent
                        paint.strokeWidth = unit * .0045f
                        canvas.drawLine(p0[0], p0[1], p1[0], p1[1], paint)
                    }
                }
                paint.color = panel
                val topW = if (isHelix) w * .34f else w * .24f
                val topH = if (isHelix) h * .155f else h * .12f
                canvas.drawRect(0f,0f,topW,topH,paint)
                canvas.drawRect(w*.84f,0f,w,h*.12f,paint)
                paint.textSize = unit * (if (isHelix) .030f else .034f)
                paint.color = accent
                val title = if (isHelix) labels[world.kills] else bunkerLabels[world.kills]
                canvas.drawText(title,topW * .5f,h*.054f,paint)
                paint.textSize = unit*.034f
                canvas.drawText("SALIR",w*.92f,h*.073f,paint)
                paint.color = if (hero.hp > 30) (if (isHelix) 0xff4ceeff.toInt() else 0xffaec765.toInt()) else 0xffef4831.toInt()
                canvas.drawRect(w*.025f,h*.076f,w*(.025f + (if (isHelix) .0029f else .0019f)*hero.hp),h*.092f,paint)
                if (isHelix) {
                    paint.textSize = unit * .025f
                    val purgeText = when {
                        world.purgeActive > 0f -> "PURGA: ACTIVA (${String.format("%.1f", world.purgeActive)}s)"
                        world.purgeCooldown > 0f -> "PURGA: RECARGA (${world.purgeCooldown.toInt() + 1}s)"
                        world.heroNearPurge() -> "PURGA: LISTA · PULSA ACTIVAR"
                        else -> "PURGA: LISTA (ACÉRCATE AL NÚCLEO)"
                    }
                    paint.color = when {
                        world.purgeActive > 0f -> 0xffb8f7ff.toInt()
                        world.purgeCooldown > 0f -> 0xff88a3b4.toInt()
                        else -> 0xff4ceeff.toInt()
                    }
                    canvas.drawText(purgeText, topW * .5f, h * .134f, paint)
                }
                if (world.over) {
                    paint.color = panel
                    canvas.drawRect(0f,h*.38f,w,h*.62f,paint)
                    paint.color = accent
                    paint.textSize = unit*.06f
                    canvas.drawText(if (hero.hp > 0) "SECTOR DESPEJADO" else "OPERADOR CAÍDO",w/2,h*.49f,paint)
                    paint.textSize = unit*.034f
                    canvas.drawText("TOCA O PULSA A PARA REPETIR",w/2,h*.56f,paint)
                } else {
                    if (isHelix) {
                        val ready = world.canTriggerPurge()
                        val active = world.purgeActive > 0f
                        if (ready || active) {
                            paint.color = if (active) 0xcc145c73.toInt() else 0xe6114d63.toInt()
                            canvas.drawRect(w * .36f, h * .83f, w * .64f, h * .93f, paint)
                            paint.color = if (active) 0xffc4f8ff.toInt() else 0xff4ceeff.toInt()
                            paint.textSize = unit * .031f
                            val label = if (active) "CRIO-PURGA ACTIVA ${String.format("%.1f", world.purgeActive)}s" else "ACTIVAR PURGA [X]"
                            canvas.drawText(label, w * .5f, h * .893f, paint)
                        }
                    }
                    if (world.time < 4f) {
                        paint.color = panel
                        canvas.drawRect(0f,h*.935f,w,h,paint)
                        paint.color = accent
                        paint.textSize = unit * .026f
                        canvas.drawText("IZQ  /  MOVER",w*.18f,h*.978f,paint)
                        canvas.drawText("DER  /  APUNTAR Y DISPARAR",w*.80f,h*.978f,paint)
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
