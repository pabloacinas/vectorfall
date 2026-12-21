package com.vectorfall.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.vectorfall.game.entities.Player
import com.vectorfall.game.persistence.GameSettings
import kotlin.math.*

/** Short samples are independent of the continuous adaptive score. */
class FieldAudio(context: Context, private val settings: GameSettings) {
    private val pool = SoundPool.Builder().setMaxStreams(10).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val samples = IntArray(16) {
        context.assets.openFd("field$it.wav").use { fd -> pool.load(fd, 1) }
    }
    private var beat = 0f
    private var step = 0f
    private var growl = 0f

    fun play(index: Int, gain: Float, pan: Float = 0f, rate: Float = 1f) {
        if (settings.sfxMuted) return
        val volume = settings.sfxVolume * gain
        pool.play(samples[index], volume * (1f - max(0f, pan)), volume * (1f + min(0f, pan)), 1, 0, rate)
    }

    fun tick(dt: Float, p: Player, theme: Int) {
        beat -= dt
        step -= dt
        growl -= dt
        if (p.health < p.maxHealth * 0.3f && beat <= 0f) {
            beat = 0.71f
            play(7, 0.92f)
        }
        if (p.vel.lenSq() > 9000f && step <= 0f) {
            step = 0.22f
            play(8, 0.35f, rate = 0.88f + theme * 0.18f)
        }
    }

    fun infected(deltaX: Float, variant: Int) {
        if (variant < 0 && growl > 0f) return
        growl = 2.8f
        play(12 + variant, if (variant < 0) 0.56f else 1f, (deltaX / 750f).coerceIn(-1f, 1f))
    }

    fun release() = pool.release()
}
