package com.vectorfall.game.engine

import android.view.SurfaceHolder
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Dedicated fixed-timestep 60 FPS game loop thread with spiral-of-death clamping
 * and safe pause/resume across Android surface lifecycle events.
 */
class GameLoop(
    private val holder: SurfaceHolder,
    private val engine: GameEngine
) : Runnable {

    private val running = AtomicBoolean(false)
    private var thread: Thread? = null

    fun startLoop() {
        if (running.getAndSet(true)) return
        thread = Thread(this, "VectorfallLoop").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stopLoop() {
        running.set(false)
        try {
            thread?.join(400)
        } catch (_: InterruptedException) {
        }
        thread = null
    }

    override fun run() {
        var lastNs = System.nanoTime()
        var accumulator = 0f
        val fixedDt = GameConfig.FIXED_DT
        val targetFrameNs = 1_000_000_000L / GameConfig.TARGET_FPS

        while (running.get()) {
            val nowNs = System.nanoTime()
            val frameDt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, GameConfig.MAX_FRAME_DT)
            lastNs = nowNs
            accumulator += frameDt

            var steps = 0
            while (accumulator >= fixedDt && steps < 4) {
                engine.update(fixedDt)
                accumulator -= fixedDt
                steps++
            }

            if (holder.surface.isValid) {
                val canvas = try {
                    holder.lockHardwareCanvas()
                } catch (_: Throwable) {
                    try {
                        holder.lockCanvas()
                    } catch (_: Throwable) {
                        null
                    }
                }
                if (canvas != null) {
                    try {
                        engine.render(canvas)
                    } finally {
                        try {
                            holder.unlockCanvasAndPost(canvas)
                        } catch (_: Throwable) {
                        }
                    }
                }
            }

            val elapsedNs = System.nanoTime() - nowNs
            val sleepNs = targetFrameNs - elapsedNs
            if (sleepNs > 1_000_000L) {
                try {
                    Thread.sleep(sleepNs / 1_000_000L, (sleepNs % 1_000_000L).toInt())
                } catch (_: InterruptedException) {
                }
            }
        }
    }
}
