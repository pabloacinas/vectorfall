package com.vectorfall.game

import android.content.Context
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.vectorfall.game.engine.GameEngine
import com.vectorfall.game.engine.GameLoop

class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback {

    val engine = GameEngine(context.applicationContext)
    private var loop: GameLoop? = null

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
        holder.addCallback(this)
        isFocusable = true
        isFocusableInTouchMode = true
        keepScreenOn = true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        engine.onResize(width, height)
        engine.onStart()
        loop = GameLoop(holder, engine).also { it.startLoop() }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        engine.onResize(width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        loop?.stopLoop()
        loop = null
        engine.onPause()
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
        engine.onResume()
    }

    fun onHostPause() {
        engine.onPause()
    }

    fun onHostDestroy() {
        loop?.stopLoop()
        loop = null
        engine.onDestroy()
    }
}
