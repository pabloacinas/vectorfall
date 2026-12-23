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
import kotlin.math.tanh
import kotlin.random.Random

enum class SfxType {
    SHOOT,
    SHOOT_HEAVY,
    HIT,
    KILL_CONFIRM,
    EXPLODE_SMALL,
    EXPLODE_BIG,
    PICKUP,
    DASH,
    DAMAGE,
    UPGRADE,
    BOSS_ALERT,
    BOMB,
    ROUND_START,
    DOOR_OPEN,
    BUY_SUCCESS,
    BUY_DENY,
    MYSTERY_BOX,
    POWER_ON,
    PACK_A_PUNCH,
    TESLA_ZAP,
    NUKE_DROP,
    TELEPORT,
    RELOAD_START,
    RELOAD_DONE,
    KNIFE_SLASH
}

/**
 * 100% copyright-free local procedural audio & adaptive soundtrack engine using Android AudioTrack.
 * Features 3 distinct Dark Synthwave / Industrial Zombies themes with vertical intensity layering
 * (ambient pad -> octaved bass + drums -> lead synth -> boss overdrive) plus crisp interpolated SFX.
 */
class AudioSynthEngine {
    private val sampleRate = 22050
    private val running = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private var thread: Thread? = null

    @Volatile var sfxVolume: Float = 0.82f
    @Volatile var musicVolume: Float = 0.62f
    @Volatile var sfxMuted: Boolean = false
    @Volatile var musicMuted: Boolean = false
    @Volatile var intensity: Float = 0.25f // 0..1 scales BGM drive & vertical layers
    @Volatile var themeIndex: Int = 0       // 0 = Búnker 17, 1 = Hélix, 2 = Osario
    @Volatile var isBossMusic: Boolean = false
    @Volatile var isHellhoundMusic: Boolean = false
    @Volatile var powerOn: Boolean = false

    private val sfxBank = HashMap<SfxType, FloatArray>()

    private class ActiveVoice(
        var samples: FloatArray,
        var posF: Float = 0f,
        var gain: Float = 1f,
        var step: Float = 1f
    )

    private val pendingVoices = ConcurrentLinkedQueue<ActiveVoice>()
    private val activeVoices = ArrayList<ActiveVoice>(28)

    // Precomputed MIDI frequency lookup table (0..127) for zero pow() overhead in audio thread
    private val midiFreq = DoubleArray(128) { m -> 440.0 * 2.0.pow((m - 69) / 12.0) }

    // Musical time & continuous phase accumulators (avoids phase clicks on tempo/intensity shifts)
    private var songTimeSec: Double = 0.0
    private var smoothedDrive: Float = 0.25f
    private var bassFilterState: Double = 0.0
    private var padFilterState: Double = 0.0
    private var snareNoiseSeed: Int = 0x51A7F00D

    // 3 distinct 8-bar bass progressions
    private val themeBass = arrayOf(
        intArrayOf(33, 33, 29, 29, 36, 31, 38, 40), // Theme 0: A minor Dark Synthwave (Am - F - C - G - Dm - E)
        intArrayOf(38, 38, 39, 38, 34, 36, 33, 33), // Theme 1: D Phrygian Cyber-Industrial
        intArrayOf(28, 28, 36, 35, 33, 31, 30, 35)  // Theme 2: E Harmonic Minor Gothic Darkwave
    )

    // Arpeggio intervals per theme (8 steps)
    private val themeArp = arrayOf(
        intArrayOf(0, 7, 12, 15, 19, 15, 12, 7),
        intArrayOf(0, 1, 7, 12, 13, 12, 7, 5),
        intArrayOf(0, 3, 7, 11, 12, 11, 7, 3)
    )

    // 32-step lead melody phrases (semitone offsets from root + 24, -99 = rest)
    private val themeLead = arrayOf(
        intArrayOf(
            12, -99, 15, -99, 19, 19, 17, 15,
            12, -99, 10, -99, 12, -99, -99, -99,
            15, -99, 19, -99, 24, 22, 19, 15,
            17, 15, 14, 12, 11, -99, 12, -99
        ),
        intArrayOf(
            12, 12, 13, -99, 19, -99, 13, 12,
            10, -99, 12, 13, 15, -99, -99, -99,
            19, 19, 20, -99, 19, 17, 15, 13,
            12, 13, 12, 10, 7, -99, 12, -99
        ),
        intArrayOf(
            12, -99, 15, 19, 18, -99, 15, -99,
            12, 11, 12, -99, 7, -99, -99, -99,
            19, -99, 23, 24, 23, 19, 18, 15,
            19, 18, 15, 12, 11, -99, 12, -99
        )
    )

    private val themeBaseBpm = doubleArrayOf(128.0, 132.0, 136.0)

    init {
        bakeAllSfx()
    }

    private fun bakeAllSfx() {
        sfxBank[SfxType.SHOOT] = synthLaser(0.078f, 940f, 250f, 0.28f)
        sfxBank[SfxType.SHOOT_HEAVY] = synthHeavyCannon(0.16f, 440f, 75f, 0.45f)
        sfxBank[SfxType.HIT] = synthPing(0.048f, 640f, 380f, 0.24f)
        sfxBank[SfxType.KILL_CONFIRM] = synthKillTick(0.095f, 0.40f)
        sfxBank[SfxType.EXPLODE_SMALL] = synthNoiseBurst(0.22f, 165f, 0.48f)
        sfxBank[SfxType.EXPLODE_BIG] = synthNoiseBurst(0.52f, 88f, 0.68f)
        sfxBank[SfxType.PICKUP] = synthArp(0.20f, floatArrayOf(659.25f, 880f, 1318.5f), 0.36f)
        sfxBank[SfxType.DASH] = synthSweep(0.16f, 230f, 1020f, 0.36f)
        sfxBank[SfxType.DAMAGE] = synthCrunch(0.30f, 125f, 0.62f)
        sfxBank[SfxType.UPGRADE] = synthArp(0.42f, floatArrayOf(440f, 554.37f, 659.25f, 880f, 1108.7f), 0.44f)
        sfxBank[SfxType.BOSS_ALERT] = synthSiren(0.75f, 210f, 520f, 0.56f)
        sfxBank[SfxType.BOMB] = synthBomb(0.72f, 0.76f)
        sfxBank[SfxType.ROUND_START] = synthRoundChime(1.15f, 0.58f)
        sfxBank[SfxType.DOOR_OPEN] = synthDoorOpen(0.42f, 0.50f)
        sfxBank[SfxType.BUY_SUCCESS] = synthArp(0.32f, floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f), 0.46f)
        sfxBank[SfxType.BUY_DENY] = synthCrunch(0.15f, 110f, 0.36f)
        sfxBank[SfxType.MYSTERY_BOX] = synthArp(
            0.78f,
            floatArrayOf(440f, 523.25f, 659.25f, 783.99f, 987.77f, 1174.66f, 1318.5f, 1567.98f),
            0.40f
        )
        sfxBank[SfxType.POWER_ON] = synthPowerOn(0.95f, 0.60f)
        sfxBank[SfxType.PACK_A_PUNCH] = synthPackAPunch(0.78f, 0.58f)
        sfxBank[SfxType.TESLA_ZAP] = synthTeslaZap(0.22f, 0.46f)
        sfxBank[SfxType.NUKE_DROP] = synthBomb(1.05f, 0.85f)
        sfxBank[SfxType.TELEPORT] = synthSweep(0.35f, 160f, 1850f, 0.50f)
        sfxBank[SfxType.RELOAD_START] = synthReloadStart(0.18f, 0.62f)
        sfxBank[SfxType.RELOAD_DONE] = synthReloadDone(0.24f, 0.72f)
        sfxBank[SfxType.KNIFE_SLASH] = synthKnifeSlash(0.14f, 0.58f)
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

    fun play(type: SfxType, volumeScale: Float = 1f, pitchJitter: Float = 0.06f, basePitch: Float = 1f) {
        if (sfxMuted || sfxVolume <= 0.001f || paused.get()) return
        val buf = sfxBank[type] ?: return
        if (pendingVoices.size > 20) return
        val pitch = basePitch + (Random.nextFloat() * 2f - 1f) * pitchJitter
        pendingVoices.offer(ActiveVoice(buf, 0f, volumeScale, pitch.coerceIn(0.55f, 1.75f)))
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
        val invSr = 1.0 / sampleRate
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
                    if (activeVoices.size < 24) activeVoices.add(v)
                }

                val mVol = if (musicMuted) 0f else musicVolume * 0.34f
                val sVol = if (sfxMuted) 0f else sfxVolume
                val targetDrive = intensity.coerceIn(0f, 1f)
                val theme = themeIndex.coerceIn(0, 2)
                val boss = isBossMusic
                val hounds = isHellhoundMusic
                val pwr = powerOn

                // Smooth drive per chunk to avoid abrupt volume jumps
                smoothedDrive += (targetDrive - smoothedDrive) * 0.08f
                val drive = smoothedDrive

                for (i in 0 until chunkFrames) {
                    var mix = 0f

                    // Adaptive Dark Synthwave / Zombies BGM
                    if (mVol > 0.001f) {
                        mix += sampleAdaptiveMusic(songTimeSec, drive, theme, boss, hounds, pwr) * mVol
                    }
                    songTimeSec += invSr

                    // Mix active SFX voices with smooth linear interpolation
                    var vIdx = activeVoices.size - 1
                    while (vIdx >= 0) {
                        val v = activeVoices[vIdx]
                        val idx0 = v.posF.toInt()
                        if (idx0 >= v.samples.size - 1) {
                            activeVoices.removeAt(vIdx)
                        } else {
                            val frac = v.posF - idx0
                            val s0 = v.samples[idx0]
                            val s1 = v.samples[idx0 + 1]
                            mix += (s0 + (s1 - s0) * frac) * v.gain * sVol
                            v.posF += v.step
                        }
                        vIdx--
                    }

                    // Warm analog-style soft saturation limiter
                    val limited = tanh(mix.toDouble() * 1.08).toFloat().coerceIn(-0.98f, 0.98f)
                    pcm[i] = (limited * 32767f).toInt().toShort()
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

    private fun fastNoise(): Double {
        var x = snareNoiseSeed
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        snareNoiseSeed = x
        return (x and 0xFFFF) / 32768.0 - 1.0
    }

    private fun sampleAdaptiveMusic(
        t: Double,
        drive: Float,
        theme: Int,
        boss: Boolean,
        hounds: Boolean,
        powerActive: Boolean
    ): Float {
        val bpm = themeBaseBpm[theme] + (if (boss) 10.0 else 0.0) + (if (hounds) 12.0 else 0.0)
        val stepDur = 60.0 / bpm / 4.0 // 16th note
        val totalStep = (t / stepDur).toLong()
        val stepPhase = (t % stepDur) / stepDur

        val bassProg = themeBass[theme]
        val arpPattern = themeArp[theme]
        val leadPattern = themeLead[theme]

        val barIndex = ((totalStep / 16L) % bassProg.size).toInt()
        val stepInBar = (totalStep % 16L).toInt()
        val rootMidi = bassProg[barIndex]

        // 1. Atmospheric Dark Synth Pad (root + minor 3rd + fifth, slow breathing filter)
        val padRoot = midiFreq[rootMidi + 12]
        val padFifth = midiFreq[rootMidi + 19]
        val padThird = midiFreq[rootMidi + 15]
        val rawPad = sin(2.0 * PI * t * padRoot) * 0.45 +
            sin(2.0 * PI * t * padFifth * 1.002) * 0.32 +
            sin(2.0 * PI * t * padThird * 0.998) * 0.23
        padFilterState += (rawPad - padFilterState) * (0.04 + if (powerActive) 0.03 else 0.0)
        val padBreath = 0.72 + 0.28 * sin(t * 0.65)
        val pad = padFilterState * padBreath * (0.24 - drive * 0.05)

        // 2. Driving Octaved Dark Synthwave Bass (16th notes with alternating octaves)
        val octaveJump = if ((stepInBar % 2) == 1 && (drive > 0.32f || boss)) 12 else 0
        val bassFreq = midiFreq[rootMidi + octaveJump]
        val bassPh = (t * bassFreq) % 1.0
        val bassSaw = (2.0 * bassPh - 1.0) * 0.62 + sin(2.0 * PI * t * bassFreq) * 0.38
        val lpCut = (0.09 + drive * 0.22 + (if (boss) 0.10 else 0.0)).coerceAtMost(0.55)
        bassFilterState += (bassSaw - bassFilterState) * lpCut
        val bassEnv = exp(-stepPhase * (if (drive > 0.4f) 3.4 else 2.6))
        val bass = bassFilterState * bassEnv * (0.34 + drive * 0.26)

        // 3. Punchy Kick (four-on-the-floor + syncopated double kick during boss/hounds)
        var kick = 0.0
        val isKickStep = (stepInBar % 4 == 0) || ((boss || hounds) && (stepInBar == 14 || stepInBar == 6))
        if (isKickStep && drive > 0.22f) {
            val kFreq = 138.0 * exp(-stepPhase * 15.0) + 40.0
            val kEnv = exp(-stepPhase * 8.5)
            kick = sin(2.0 * PI * stepPhase * stepDur * kFreq) * kEnv * (0.35 + drive * 0.30)
        }

        // 4. Crisp Retro Snare on beats 2 & 4 (steps 4 & 12)
        var snare = 0.0
        if ((stepInBar == 4 || stepInBar == 12) && drive > 0.36f) {
            val sEnv = exp(-stepPhase * 11.0)
            val sTone = sin(2.0 * PI * t * (190.0 * exp(-stepPhase * 6.0) + 110.0)) * 0.45
            val sNoise = fastNoise() * 0.55
            snare = (sTone + sNoise) * sEnv * ((drive - 0.30f).coerceAtMost(0.7f) * 0.52)
        }

        // 5. Driving 16th-note Hi-Hats
        var hat = 0.0
        if (drive > 0.30f && (stepInBar % 2 == 0 || drive > 0.58f)) {
            val accent = if (stepInBar % 4 == 2) 1.0 else 0.48
            val hEnv = exp(-stepPhase * 24.0)
            hat = fastNoise() * hEnv * accent * 0.14 * drive
        }

        // 6. Alarm arpeggio
        val arpIdx = (totalStep % arpPattern.size).toInt()
        val arpMidi = (rootMidi + 24 + arpPattern[arpIdx]).coerceIn(24, 108)
        val arpFreq = midiFreq[arpMidi]
        val arpWave = sin(2.0 * PI * t * arpFreq) * 0.68 + sin(4.0 * PI * t * arpFreq) * 0.22 +
            (if ((t * arpFreq) % 1.0 < 0.5) 0.10 else -0.10)
        val arpEnv = exp(-stepPhase * 5.8)
        val arpGain = 0.11 + drive * 0.14 + (if (powerActive) 0.04 else 0.0)
        val arp = arpWave * arpEnv * arpGain

        // 7. Expressive Dark Lead Melody (enters during combat/horde/boss, 32-step phrasing)
        var lead = 0.0
        val leadWeight = when {
            boss -> 0.28
            hounds -> 0.24
            drive > 0.46f -> ((drive - 0.46f) / 0.54f) * 0.23
            else -> 0.0
        }
        if (leadWeight > 0.005) {
            val leadStep = ((totalStep / 2L) % leadPattern.size).toInt()
            val offset = leadPattern[leadStep]
            if (offset > -50) {
                val lift = if (boss) 12 else 0
                val leadMidi = (rootMidi + 24 + offset + lift).coerceIn(36, 112)
                val vibrato = 1.0 + sin(2.0 * PI * t * 5.5) * 0.006
                val lf = midiFreq[leadMidi] * vibrato
                val lPh = (t * lf) % 1.0
                val lWave = (2.0 * lPh - 1.0) * 0.48 + sin(2.0 * PI * t * lf) * 0.52
                val twoStepPhase = ((t % (stepDur * 2.0)) / (stepDur * 2.0))
                val lEnv = (twoStepPhase * 12.0).coerceAtMost(1.0) * exp(-twoStepPhase * 2.8)
                lead = lWave * lEnv * leadWeight
            }
        }

        return (pad + bass + kick + snare + hat + arp + lead).toFloat()
    }

    // =========================================================================
    // PROCEDURAL SFX WAVEFORM BUILDERS
    // =========================================================================
    private fun synthLaser(durSec: Float, fStart: Float, fEnd: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val freq = fStart + (fEnd - fStart) * u
            phase += 2.0 * PI * freq / sampleRate
            val env = (1f - u) * (1f - u)
            val sq = if (sin(phase) >= 0) 0.65f else -0.65f
            out[i] = (sq * 0.45f + sin(phase).toFloat() * 0.55f) * env * amp
        }
        return out
    }

    private fun synthHeavyCannon(durSec: Float, fStart: Float, fEnd: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        val rng = Random(17)
        var phase = 0.0
        var lp = 0f
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val freq = fEnd + (fStart - fEnd) * exp(-u * 6.0).toFloat()
            phase += 2.0 * PI * freq / sampleRate
            val white = rng.nextFloat() * 2f - 1f
            lp += (white - lp) * 0.25f
            val env = exp(-u * 4.5).toFloat()
            out[i] = (sin(phase).toFloat() * 0.68f + lp * 0.42f) * env * amp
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

    private fun synthKillTick(durSec: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            p1 += 2.0 * PI * (1280.0 + u * 520.0) / sampleRate
            p2 += 2.0 * PI * (1920.0 + u * 640.0) / sampleRate
            val env = exp(-u * 7.5).toFloat()
            out[i] = (sin(p1).toFloat() * 0.6f + sin(p2).toFloat() * 0.4f) * env * amp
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
            val env = (1f - localU * 0.50f) * (1f - i.toFloat() / n * 0.35f)
            out[i] = (sin(phase).toFloat() * 0.72f + sin(phase * 2.0).toFloat() * 0.28f) * env * amp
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
            val freq = 185.0 * exp(-u * 5.0) + 32.0
            phase += 2.0 * PI * freq / sampleRate
            val white = rng.nextFloat() * 2f - 1f
            lp += (white - lp) * 0.16f
            val env = exp(-u * 2.6).toFloat()
            out[i] = (sin(phase).toFloat() * 0.72f + lp * 0.62f) * env * amp
        }
        return out
    }

    // Iconic eerie Zombies round-start metallic toll + dark fifth drone
    private fun synthRoundChime(durSec: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        var p1 = 0.0
        var p2 = 0.0
        var p3 = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            p1 += 2.0 * PI * 110.0 / sampleRate
            p2 += 2.0 * PI * 164.81 / sampleRate // E3
            p3 += 2.0 * PI * 466.16 / sampleRate // Bb4 metallic dissonance bell
            val bellEnv = exp(-u * 3.8).toFloat()
            val droneEnv = (u * 8f).coerceAtMost(1f) * exp(-u * 2.2).toFloat()
            val bell = sin(p3).toFloat() * 0.45f * bellEnv
            val drone = (sin(p1).toFloat() * 0.55f + sin(p2).toFloat() * 0.45f) * droneEnv
            out[i] = (bell + drone * 0.75f) * amp
        }
        return out
    }

    private fun synthDoorOpen(durSec: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        val rng = Random(31)
        var phase = 0.0
        var lp = 0f
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val freq = 140.0 + u * 480.0
            phase += 2.0 * PI * freq / sampleRate
            val white = rng.nextFloat() * 2f - 1f
            lp += (white - lp) * 0.12f
            val env = sin(u * PI).toFloat()
            out[i] = (sin(phase).toFloat() * 0.55f + lp * 0.55f) * env * amp
        }
        return out
    }

    private fun synthPowerOn(durSec: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        var pTurb = 0.0
        var pChord1 = 0.0
        var pChord2 = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val fTurb = 65.0 + u * u * 540.0
            pTurb += 2.0 * PI * fTurb / sampleRate
            pChord1 += 2.0 * PI * 440.0 / sampleRate
            pChord2 += 2.0 * PI * 659.25 / sampleRate
            val chordGate = ((u - 0.55f) / 0.45f).coerceIn(0f, 1f)
            val env = (1f - u * 0.25f) * sin(u * PI).toFloat().coerceAtLeast(0.15f)
            val chord = (sin(pChord1).toFloat() + sin(pChord2).toFloat()) * 0.4f * chordGate
            out[i] = (sin(pTurb).toFloat() * 0.55f + chord) * env * amp
        }
        return out
    }

    private fun synthPackAPunch(durSec: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        val freqs = floatArrayOf(220f, 330f, 440f, 659.25f, 880f, 1318.5f)
        val seg = (n / freqs.size).coerceAtLeast(1)
        var phase = 0.0
        var sub = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val idx = (i / seg).coerceAtMost(freqs.size - 1)
            phase += 2.0 * PI * freqs[idx] / sampleRate
            sub += 2.0 * PI * (110.0 + u * 220.0) / sampleRate
            val env = (1f - u * 0.45f)
            out[i] = (sin(phase).toFloat() * 0.55f + sin(phase * 2.0).toFloat() * 0.25f + sin(sub).toFloat() * 0.35f) * env * amp
        }
        return out
    }

    private fun synthTeslaZap(durSec: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        val rng = Random(77)
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val jitter = 950.0 + rng.nextFloat() * 1450.0
            phase += 2.0 * PI * jitter / sampleRate
            val env = exp(-u * 5.2).toFloat()
            val crackle = if (sin(phase) > 0) 0.6f else -0.6f
            out[i] = (crackle * 0.6f + (rng.nextFloat() * 2f - 1f) * 0.4f) * env * amp
        }
        return out
    }

    /** Crisp mechanical mag-release click + magazine slide-out. */
    private fun synthReloadStart(durSec: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        val rng = Random(141)
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val click1 = if (u < 0.22f) exp(-u * 28.0).toFloat() else 0f
            val slide = if (u in 0.25f..0.92f) sin(((u - 0.25f) / 0.67f) * PI).toFloat() * 0.48f else 0f
            p1 += 2.0 * PI * (1850.0 - u * 420.0) / sampleRate
            p2 += 2.0 * PI * (620.0 - u * 260.0) / sampleRate
            val noise = (rng.nextFloat() * 2f - 1f)
            val s = (sin(p1).toFloat() * 0.55f + noise * 0.45f) * click1 +
                (sin(p2).toFloat() * 0.45f + noise * 0.55f) * slide
            out[i] = s.coerceIn(-1f, 1f) * amp
        }
        return out
    }

    /** Tactile magazine seat thud + metallic bolt/slide rack clack. */
    private fun synthReloadDone(durSec: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        val rng = Random(253)
        var pLow = 0.0
        var pHi = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            // Mag seat thud (0.00..0.32)
            val thudEnv = if (u < 0.32f) exp(-u * 18.0).toFloat() else 0f
            // Bolt/slide metallic clack (0.42..0.95)
            val clackU = (u - 0.42f).coerceAtLeast(0f)
            val clackEnv = if (u >= 0.42f) exp(-clackU * 14.0).toFloat() else 0f
            pLow += 2.0 * PI * (240.0 + u * 80.0) / sampleRate
            pHi += 2.0 * PI * (2150.0 + clackU * 900.0) / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            val thud = (sin(pLow).toFloat() * 0.72f + noise * 0.28f) * thudEnv
            val clack = (sin(pHi).toFloat() * 0.48f + sin(pHi * 1.62).toFloat() * 0.28f + noise * 0.42f) * clackEnv
            out[i] = (thud * 0.85f + clack).coerceIn(-1f, 1f) * amp
        }
        return out
    }

    /** Crisp melee blade whoosh + metallic steel ring. */
    private fun synthKnifeSlash(durSec: Float, amp: Float): FloatArray {
        val n = (sampleRate * durSec).toInt()
        val out = FloatArray(n)
        val rng = Random(317)
        var pSteel = 0.0
        var lp = 0f
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val env = sin(u * PI).toFloat() * exp(-u * 2.2).toFloat()
            val white = rng.nextFloat() * 2f - 1f
            lp += (white - lp) * (0.22f + u * 0.48f)
            pSteel += 2.0 * PI * (2400.0 - u * 1100.0) / sampleRate
            val s = (white - lp) * 0.75f + sin(pSteel).toFloat() * 0.30f * exp(-u * 5.0).toFloat()
            out[i] = s.coerceIn(-1f, 1f) * env * amp
        }
        return out
    }
}
