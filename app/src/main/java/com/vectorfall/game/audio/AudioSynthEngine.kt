package com.vectorfall.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

enum class SfxType {
    SHOOT,
    HIT,
    EXPLODE_SMALL,
    EXPLODE_BIG,
    PICKUP,
    DASH,
    DAMAGE,
    UPGRADE,
    BOSS_ALERT,
    BOMB
}

/**
 * 100% copyright-free local procedural audio engine using Android AudioTrack.
 * Mixes pre-synthesized zero-latency SFX voices + real-time procedural synthwave BGM
 * in a single dedicated audio mixing thread (avoids AudioTrack instance limits).
 */
class AudioSynthEngine {
    private val sampleRate = 22050
    private val running = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private var thread: Thread? = null

    @Volatile var sfxVolume: Float = 0.80f
    @Volatile var musicVolume: Float = 0.55f
    @Volatile var sfxMuted: Boolean = false
    @Volatile var musicMuted: Boolean = false
    @Volatile var intensity: Float = 0.25f // 0..1 scales BGM drive during combat/boss

    private val sfxBank = HashMap<SfxType, FloatArray>()

    private class ActiveVoice(
        var samples: FloatArray,
        var pos: Int = 0,
        var gain: Float = 1f,
        var step: Float = 1f
    )

    private val pendingVoices = ConcurrentLinkedQueue<ActiveVoice>()
    private val activeVoices = ArrayList<ActiveVoice>(24)

    // Synthwave sequencer state (A minor / D minor / F / E progression at 124 BPM)
    private var musicSampleIndex: Long = 0L
    private val bassMidi = intArrayOf(33, 33, 33, 33, 38, 38, 41, 40) // A1, D2, F2, E2
    private val arpOffsets = intArrayOf(0, 7, 12, 15, 19, 15, 12, 7)

    init {
        bakeAllSfx()
    }

    private fun bakeAllSfx() {
        sfxBank[SfxType.SHOOT] = synthLaser(0.075f, 920f, 260f, 0.28f)
        sfxBank[SfxType.HIT] = synthPing(0.055f, 540f, 320f, 0.25f)
        sfxBank[SfxType.EXPLODE_SMALL] = synthNoiseBurst(0.20f, 160f, 0.45f)
        sfxBank[SfxType.EXPLODE_BIG] = synthNoiseBurst(0.45f, 95f, 0.65f)
        sfxBank[SfxType.PICKUP] = synthArp(0.18f, floatArrayOf(660f, 880f, 1320f), 0.34f)
        sfxBank[SfxType.DASH] = synthSweep(0.16f, 220f, 980f, 0.36f)
        sfxBank[SfxType.DAMAGE] = synthCrunch(0.28f, 130f, 0.60f)
        sfxBank[SfxType.UPGRADE] = synthArp(0.38f, floatArrayOf(440f, 554.37f, 659.25f, 880f), 0.42f)
        sfxBank[SfxType.BOSS_ALERT] = synthSiren(0.65f, 240f, 520f, 0.55f)
        sfxBank[SfxType.BOMB] = synthBomb(0.65f, 0.72f)
    }

    fun start() {
        if (running.getAndSet(true)) return
        paused.set(false)
        thread = Thread(::audioLoop, "VectorfallAudio").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun pause() {
        paused.set(true)
    }

    fun resume() {
        paused.set(false)
    }

    fun stop() {
        running.set(false)
        try {
            thread?.join(250)
        } catch (_: InterruptedException) {
        }
        thread = null
    }

    fun play(type: SfxType, volumeScale: Float = 1f, pitchJitter: Float = 0.06f) {
        if (sfxMuted || sfxVolume <= 0.001f || paused.get()) return
        val buf = sfxBank[type] ?: return
        if (pendingVoices.size > 16) return
        val pitch = 1f + (Random.nextFloat() * 2f - 1f) * pitchJitter
        pendingVoices.offer(ActiveVoice(buf, 0, volumeScale, pitch.coerceIn(0.75f, 1.35f)))
    }

    private fun audioLoop() {
        val chunkFrames = 512
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(chunkFrames * 4)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            running.set(false)
            return
        }

        val pcm = ShortArray(chunkFrames)
        try {
            track.play()
            while (running.get()) {
                if (paused.get()) {
                    pcm.fill(0)
                    track.write(pcm, 0, pcm.size)
                    Thread.sleep(20)
                    continue
                }

                // Drain newly triggered SFX
                while (true) {
                    val v = pendingVoices.poll() ?: break
                    if (activeVoices.size < 20) activeVoices.add(v)
                }

                val mVol = if (musicMuted) 0f else musicVolume * 0.28f
                val sVol = if (sfxMuted) 0f else sfxVolume
                val drive = intensity

                for (i in 0 until chunkFrames) {
                    var mix = 0f

                    // Procedural Synthwave BGM
                    if (mVol > 0.001f) {
                        mix += sampleSynthwave(musicSampleIndex, drive) * mVol
                    }
                    musicSampleIndex++

                    // Mix active SFX voices
                    var vIdx = activeVoices.size - 1
                    while (vIdx >= 0) {
                        val v = activeVoices[vIdx]
                        val sampleIdx = v.pos
                        if (sampleIdx >= v.samples.size) {
                            activeVoices.removeAt(vIdx)
                        } else {
                            mix += v.samples[sampleIdx] * v.gain * sVol
                            v.pos += if (v.step >= 1.15f && (i and 3) == 0) 2 else 1
                        }
                        vIdx--
                    }

                    // Soft clip tanh-like limiter
                    val clipped = when {
                        mix > 0.95f -> 0.95f
                        mix < -0.95f -> -0.95f
                        else -> mix
                    }
                    pcm[i] = (clipped * 32767f).toInt().toShort()
                }

                track.write(pcm, 0, pcm.size)
            }
        } catch (_: Throwable) {
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private fun sampleSynthwave(sampleIdx: Long, drive: Float): Float {
        val t = sampleIdx.toDouble() / sampleRate
        val stepDur = 60.0 / 124.0 / 4.0 // 16th note at 124 BPM
        val stepIndex = (t / stepDur).toLong()
        val stepPhase = (t % stepDur) / stepDur

        val barIndex = ((stepIndex / 16L) % bassMidi.size).toInt()
        val rootMidi = bassMidi[barIndex]

        // Pulsing sawtooth-like bass on 8th notes
        val bassFreq = midiToHz(rootMidi)
        val bassPhase = (t * bassFreq) % 1.0
        val bassSaw = (2.0 * bassPhase - 1.0) * 0.55 + sin(2.0 * PI * t * bassFreq) * 0.45
        val bassEnv = exp(-stepPhase * 3.8)
        val bass = bassSaw * bassEnv * 0.50

        // Neon arpeggio lead (brighter as combat intensity rises)
        val arpNote = rootMidi + 24 + arpOffsets[(stepIndex % arpOffsets.size).toInt()]
        val arpFreq = midiToHz(arpNote)
        val arpWave = sin(2.0 * PI * t * arpFreq) * 0.7 + sin(4.0 * PI * t * arpFreq) * 0.3
        val arpEnv = exp(-stepPhase * 6.0)
        val arp = arpWave * arpEnv * (0.18 + drive * 0.22)

        // Four-on-the-floor electronic kick
        var kick = 0.0
        if ((stepIndex % 4L) == 0L) {
            val kickFreq = 125.0 * exp(-stepPhase * 14.0) + 42.0
            kick = sin(2.0 * PI * stepPhase * stepDur * kickFreq) * exp(-stepPhase * 9.0) * 0.55
        }

        return (bass + arp + kick).toFloat()
    }

    // --- Procedural SFX waveform builders ---

    private fun synthLaser(durSec: Float, fStart: Float, fEnd: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val freq = fStart + (fEnd - fStart) * u
            phase += 2.0 * PI * freq / sampleRate
            val env = (1f - u) * (1f - u)
            val wave = if (sin(phase) >= 0) 0.65f else -0.65f
            out[i] = (wave * 0.5f + sin(phase).toFloat() * 0.5f) * env * amp
        }
        return out
    }

    private fun synthPing(durSec: Float, fStart: Float, fEnd: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val freq = fStart + (fEnd - fStart) * u
            phase += 2.0 * PI * freq / sampleRate
            out[i] = sin(phase).toFloat() * (1f - u) * amp
        }
        return out
    }

    private fun synthNoiseBurst(durSec: Float, lowFreq: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        val rng = Random(42)
        var lp = 0f
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val white = rng.nextFloat() * 2f - 1f
            lp += (white - lp) * (0.28f * (1f - u * 0.7f))
            phase += 2.0 * PI * (lowFreq * (1f - u * 0.65f)) / sampleRate
            val thump = sin(phase).toFloat() * exp(-u * 6.0).toFloat()
            val env = exp(-u * 4.2).toFloat()
            out[i] = (lp * 0.72f + thump * 0.55f) * env * amp
        }
        return out
    }

    private fun synthArp(durSec: Float, freqs: FloatArray, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        val seg = (n / freqs.size).coerceAtLeast(1)
        var phase = 0.0
        for (i in 0 until n) {
            val idx = (i / seg).coerceAtMost(freqs.size - 1)
            val localU = (i % seg).toFloat() / seg
            phase += 2.0 * PI * freqs[idx] / sampleRate
            val env = (1f - localU * 0.55f) * (1f - i.toFloat() / n * 0.4f)
            out[i] = (sin(phase).toFloat() * 0.75f + sin(phase * 2.0).toFloat() * 0.25f) * env * amp
        }
        return out
    }

    private fun synthSweep(durSec: Float, fStart: Float, fEnd: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val freq = fStart + (fEnd - fStart) * u * u
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(u * PI).toFloat()
            out[i] = sin(phase).toFloat() * env * amp
        }
        return out
    }

    private fun synthCrunch(durSec: Float, freq: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        val rng = Random(99)
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            phase += 2.0 * PI * (freq * (1f - u * 0.5f)) / sampleRate
            val raw = sin(phase).toFloat() + (rng.nextFloat() * 2f - 1f) * 0.45f
            val env = exp(-u * 4.5).toFloat()
            out[i] = raw.coerceIn(-1f, 1f) * env * amp
        }
        return out
    }

    private fun synthSiren(durSec: Float, fLow: Float, fHigh: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val mod = (sin(u * PI * 4.0).toFloat() * 0.5f + 0.5f)
            val freq = fLow + (fHigh - fLow) * mod
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(u * PI).toFloat()
            out[i] = (sin(phase).toFloat() * 0.65f + (if (sin(phase) > 0) 0.35f else -0.35f)) * env * amp
        }
        return out
    }

    private fun synthBomb(durSec: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        val rng = Random(7)
        var phase = 0.0
        var lp = 0f
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val freq = 180.0 * exp(-u * 5.0) + 34.0
            phase += 2.0 * PI * freq / sampleRate
            val white = rng.nextFloat() * 2f - 1f
            lp += (white - lp) * 0.16f
            val env = exp(-u * 2.8).toFloat()
            out[i] = (sin(phase).toFloat() * 0.7f + lp * 0.65f) * env * amp
        }
        return out
    }
}
