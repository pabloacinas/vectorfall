package com.vectorfall.game

import android.content.Context
import android.graphics.Canvas
import android.opengl.GLSurfaceView
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import com.vectorfall.game.engine.GameEngine
import com.vectorfall.game.render3d.WorldGlRenderer

class GameView(context: Context) : FrameLayout(context) {

    val engine = GameEngine(context.applicationContext)
    private lateinit var overlayView: View
    private val glRenderer: WorldGlRenderer
    private val glView: GLSurfaceView

    init {
        engine.openLab = { sector ->
            post {
                if (hasWindowFocus()) {
                    val intent = android.content.Intent(context, com.vectorfall.game.lab.LabActivity::class.java)
                    intent.putExtra(com.vectorfall.game.lab.LabActivity.EXTRA_LAB_SECTOR, sector)
                    context.startActivity(intent)
                }
            }
        }
        glRenderer = WorldGlRenderer(context.assets, engine) {
            if (::overlayView.isInitialized) overlayView.postInvalidateOnAnimation()
        }
        overlayView = object : View(context) {
            override fun onDraw(canvas: Canvas) {
                engine.render3DOverlay(canvas, glRenderer.camera)
            }

            override fun onTouchEvent(event: MotionEvent): Boolean {
                return engine.onTouchEvent(event)
            }
        }
        glView = GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(glRenderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            keepScreenOn = true
        }
        addView(glView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(overlayView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        isFocusable = true
        isFocusableInTouchMode = true
        keepScreenOn = true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        engine.onStart()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) engine.onResize(w, h)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return engine.onTouchEvent(event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        return engine.onGenericMotionEvent(event) || super.onGenericMotionEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        return engine.onKeyDown(keyCode, event) || super.onKeyDown(keyCode, event)
    }

    fun onHostResume() {
        glView.onResume()
        engine.onResume()
    }

    fun onHostPause() {
        glView.onPause()
        engine.onPause()
    }

    fun onHostDestroy() {
        engine.onDestroy()
    }
}
