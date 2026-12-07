package com.popparty.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Moteur audio : un seul AudioTrack en streaming, alimenté par un thread qui mélange
 * la musique chiptune (synthétisée en temps réel) et les effets sonores (pré-calculés).
 */
class SoundEngine {
    companion object {
        const val SR = 44100
        private const val BLOCK = 512
        const val THEME_MENU = 4
    }

    @Volatile var musicOn = true
    @Volatile var sfxOn = true
    @Volatile var musicPaused = false
    @Volatile private var theme = THEME_MENU
    @Volatile private var themeDirty = true
    @Volatile private var running = false

    private val pending = ConcurrentLinkedQueue<Voice>()
    private var thread: Thread? = null

    val fx = SfxBank(SR)
    private val synth = MusicSynth(SR)

    private class Voice(val data: FloatArray, val vol: Float, val rate: Float) {
        var pos = 0f
    }

    fun start() {
        if (thread != null) return
        running = true
        thread = Thread({ loop() }, "PopAudio").also { it.start() }
    }

    fun stop() {
        running = false
        val t = thread ?: return
        try {
            t.join(1500)
        } catch (_: InterruptedException) {
        }
        thread = null
        pending.clear()
    }

    /** Joue un effet. rate > 1 = plus aigu. */
    fun play(data: FloatArray, vol: Float = 1f, rate: Float = 1f) {
        if (!sfxOn || !running) return
        if (pending.size < 24) pending.add(Voice(data, vol, rate))
    }

    /** Change la musique (0..3 = mondes, 4 = menu) et relance la lecture. */
    fun setTheme(t: Int) {
        if (t != theme) {
            theme = t
            themeDirty = true
        }
        musicPaused = false
    }

    private fun createTrack(): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SR)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(max(minBuf, BLOCK * 2 * 4))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
    }

    private fun loop() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO)
        val track: AudioTrack = try {
            createTrack()
        } catch (_: Exception) {
            running = false
            return
        }
        try {
            track.play()
        } catch (_: Exception) {
            track.release()
            running = false
            return
        }
        val mix = FloatArray(BLOCK)
        val out = ShortArray(BLOCK)
        val voices = ArrayList<Voice>()
        var gain = 0f
        while (running) {
            if (themeDirty) {
                themeDirty = false
                synth.setTheme(theme)
            }
            java.util.Arrays.fill(mix, 0f)

            // musique avec fondu
            val target = if (musicOn && !musicPaused) 1f else 0f
            if (target > 0f || gain > 0.001f) {
                synth.render(mix, BLOCK)
                val end = gain + (target - gain).coerceIn(-0.06f, 0.06f)
                for (i in 0 until BLOCK) {
                    val g = gain + (end - gain) * i / BLOCK
                    mix[i] *= g * 0.55f
                }
                gain = end
            }

            // effets
            while (true) {
                val v = pending.poll() ?: break
                if (voices.size < 16) voices.add(v)
            }
            var vi = voices.size - 1
            while (vi >= 0) {
                val v = voices[vi]
                val d = v.data
                val last = d.size - 1
                var pos = v.pos
                var done = false
                val vol = v.vol * 0.65f
                for (i in 0 until BLOCK) {
                    val ip = pos.toInt()
                    if (ip >= last) {
                        done = true
                        break
                    }
                    val fr = pos - ip
                    mix[i] += (d[ip] + (d[ip + 1] - d[ip]) * fr) * vol
                    pos += v.rate
                }
                v.pos = pos
                if (done) voices.removeAt(vi)
                vi--
            }

            // saturation douce
            for (i in 0 until BLOCK) {
                var s = mix[i]
                s = when {
                    s > 1f -> 1f
                    s < -1f -> -1f
                    else -> s * (1.5f - 0.5f * s * s)
                }
                out[i] = (s * 30000f).toInt().toShort()
            }
            try {
                track.write(out, 0, BLOCK)
            } catch (_: Exception) {
                break
            }
        }
        try {
            track.pause()
            track.flush()
            track.stop()
        } catch (_: Exception) {
        }
        track.release()
    }
}

/** Synthétiseur de musique chiptune : mélodie, basse, arpèges et batterie. */
class MusicSynth(private val sr: Int) {

    private class Theme(
        val bpm: Float,
        val chords: Array<IntArray>,
        val melody: IntArray,
        val leadWave: Int,
        val leadDuty: Float,
        val leadVol: Float,
        val bassStyle: Int,
        val drumStyle: Int,
        val arp: IntArray,
        val vibrato: Float
    )

    // -1 = silence, -2 = note tenue
    private val themes = arrayOf(
        // Monde 1 : Bonbons — Do majeur, sautillant
        Theme(
            140f,
            arrayOf(intArrayOf(48, 52, 55), intArrayOf(45, 48, 52), intArrayOf(41, 45, 48), intArrayOf(43, 47, 50)),
            intArrayOf(
                76, 79, 84, 79, 76, -2, 72, 74,
                76, -2, 72, 69, 72, -2, -1, -1,
                77, 81, 84, 81, 77, -2, 76, 74,
                74, -2, 79, 77, 76, 74, 71, -2
            ),
            0, 0.25f, 0.16f, 0, 0, intArrayOf(0, 1, 2, 1), 0f
        ),
        // Monde 2 : Océan — Fa majeur, balancé
        Theme(
            104f,
            arrayOf(intArrayOf(41, 45, 48), intArrayOf(38, 41, 45), intArrayOf(46, 50, 53), intArrayOf(48, 52, 55)),
            intArrayOf(
                72, -2, -2, 69, 72, -2, 77, -2,
                76, -2, 74, -2, 69, -2, -2, -1,
                74, -2, -2, 70, 74, -2, 77, -2,
                76, -2, 79, -2, 76, -2, 72, -2
            ),
            1, 0.5f, 0.3f, 1, 1, intArrayOf(0, 1, 2, 3), 0.004f
        ),
        // Monde 3 : Jungle — La mineur, percussions
        Theme(
            132f,
            arrayOf(intArrayOf(45, 48, 52), intArrayOf(43, 47, 50), intArrayOf(41, 45, 48), intArrayOf(40, 44, 47)),
            intArrayOf(
                69, 72, 76, -2, 74, 72, 69, -2,
                71, -2, 74, 71, 67, -2, -1, 67,
                69, 72, 77, -2, 76, 72, 69, -2,
                68, -2, 71, -2, 76, -2, -1, -1
            ),
            0, 0.5f, 0.12f, 2, 2, intArrayOf(0, 2, 1, 2), 0f
        ),
        // Monde 4 : Espace — Ré mineur, planant
        Theme(
            116f,
            arrayOf(intArrayOf(50, 53, 57), intArrayOf(46, 50, 53), intArrayOf(48, 52, 55), intArrayOf(45, 49, 52)),
            intArrayOf(
                74, -2, -2, 77, 81, -2, 79, 77,
                74, -2, -2, -2, 70, -2, 74, -2,
                72, -2, 76, 79, 84, -2, 81, 79,
                81, -2, -2, -2, 76, -2, 73, -2
            ),
            0, 0.125f, 0.15f, 3, 3, intArrayOf(0, 1, 2, 3, 2, 1), 0.006f
        ),
        // Menu — Sol majeur
        Theme(
            124f,
            arrayOf(intArrayOf(43, 47, 50), intArrayOf(40, 43, 47), intArrayOf(48, 52, 55), intArrayOf(50, 54, 57)),
            intArrayOf(
                74, -2, 71, 74, 79, -2, 78, 76,
                74, -2, 71, -2, 67, 69, 71, -2,
                72, -2, 76, 72, 79, -2, 76, 72,
                74, -2, 78, 81, 78, -2, -1, -1
            ),
            0, 0.25f, 0.16f, 0, 4, intArrayOf(0, 1, 2, 1), 0f
        )
    )

    private inner class Tone {
        var inc = 0f
        var phase = 0f
        var env = 0f
        var gate = false
        var attack = false
        var wave = 0
        var duty = 0.5f
        var sustain = 0.7f
        var decay = 0.9998f
        var release = 0.9985f
        var pluck = false
        var gateSteps = 0

        fun on(midi: Int) {
            inc = (440.0 * 2.0.pow((midi - 69) / 12.0) / sr).toFloat()
            gate = true
            attack = true
        }

        fun off() {
            gate = false
        }

        fun next(vib: Float): Float {
            if (attack) {
                env += 0.02f
                if (env >= 1f) {
                    env = 1f
                    attack = false
                }
            } else if (gate) {
                env = if (pluck) env * decay else sustain + (env - sustain) * decay
            } else {
                env *= release
                if (env < 0.0005f) {
                    env = 0f
                    return 0f
                }
            }
            phase += inc * vib
            if (phase >= 1f) phase -= 1f
            val w = when (wave) {
                0 -> if (phase < duty) 1f else -1f
                1 -> 4f * abs(phase - 0.5f) - 1f
                else -> 2f * phase - 1f
            }
            return w * env
        }
    }

    private var th = themes[SoundEngine.THEME_MENU]
    private var samplesPerStep = 1
    private var counter = 0
    private var step = 0
    private var loopCount = 0
    private val lead = Tone()
    private val bass = Tone().apply { wave = 1; sustain = 0.8f; decay = 0.9995f; release = 0.997f }
    private val arp = Tone().apply { pluck = true; decay = 0.9992f; release = 0.995f; duty = 0.125f }

    private var kickOn = false
    private var kickT = 0f
    private var kickPh = 0f
    private var tomOn = false
    private var tomT = 0f
    private var tomPh = 0f
    private var tomF = 160f
    private var snareEnv = 0f
    private var snarePh = 0f
    private var hatEnv = 0f
    private var hatVol = 0.06f
    private var lastNoise = 0f
    private var seed = 22222
    private var vibPh = 0f

    init {
        setTheme(SoundEngine.THEME_MENU)
    }

    fun setTheme(i: Int) {
        th = themes[i.coerceIn(0, themes.size - 1)]
        samplesPerStep = (sr * 60f / th.bpm / 4f).toInt()
        counter = 0
        step = 0
        loopCount = 0
        lead.wave = th.leadWave
        lead.duty = th.leadDuty
        lead.off()
        bass.off()
    }

    private fun noise(): Float {
        seed = seed xor (seed shl 13)
        seed = seed xor (seed ushr 17)
        seed = seed xor (seed shl 5)
        return seed / 2147483648f
    }

    private fun midiOk(n: Int) = n in 20..110

    private fun onStep() {
        val bar = step / 16
        val s16 = step % 16
        val chord = th.chords[bar % th.chords.size]

        // mélodie (croches)
        if (s16 % 2 == 0) {
            val idx = (bar * 8 + s16 / 2) % th.melody.size
            val n = th.melody[idx]
            if (n >= 0) {
                val octave = if (loopCount % 2 == 1 && th.leadWave == 0 && n < 80) 12 else 0
                lead.duty = if (loopCount % 2 == 1) 0.5f else th.leadDuty
                if (midiOk(n + octave)) lead.on(n + octave)
            } else if (n == -1) {
                lead.off()
            }
        }

        // arpège (doubles croches)
        val a = th.arp[s16 % th.arp.size]
        val an = chord[a % 3] + 24 + if (a >= 3) 12 else 0
        if (midiOk(an)) arp.on(an)

        // basse
        if (bass.gateSteps > 0) {
            bass.gateSteps--
            if (bass.gateSteps == 0) bass.off()
        }
        val root = chord[0] - 12
        when (th.bassStyle) {
            0 -> if (s16 % 4 == 0) bassNote(root + if (s16 % 8 == 4) 12 else 0, 3)
            1 -> {
                if (s16 == 0) bassNote(root, 7)
                if (s16 == 8) bassNote(chord[2] - 12, 6)
            }
            2 -> if (s16 % 2 == 0) bassNote(root + if (s16 % 4 == 2) 12 else 0, 1)
            else -> {
                if (s16 == 0) bassNote(root, 11)
                if (s16 == 12) bassNote(chord[2] - 12, 3)
            }
        }

        // batterie
        when (th.drumStyle) {
            0, 4 -> {
                if (s16 == 0 || s16 == 8 || (th.drumStyle == 0 && s16 == 10)) kick()
                if (s16 == 4 || s16 == 12) snare()
                if (s16 % 4 == 2) hat(0.07f)
            }
            1 -> {
                if (s16 == 0 || s16 == 10) kick()
                if (s16 == 8) snare()
                if (s16 % 2 == 0) hat(0.035f)
            }
            2 -> {
                if (s16 == 0 || s16 == 6 || s16 == 8) kick()
                if (s16 == 12) snare()
                if (s16 == 3 || s16 == 7) tom(190f)
                if (s16 == 11 || s16 == 15) tom(140f)
                if (s16 % 2 == 0) hat(0.05f)
            }
            else -> {
                if (s16 == 0 || s16 == 8) kick()
                if (s16 == 12) snare()
                hat(0.03f)
            }
        }

        step = (step + 1) % 64
        if (step == 0) loopCount++
    }

    private fun bassNote(n: Int, steps: Int) {
        if (!midiOk(n)) return
        bass.on(n)
        bass.gateSteps = steps
    }

    private fun kick() {
        kickOn = true
        kickT = 0f
        kickPh = 0f
    }

    private fun tom(f: Float) {
        tomOn = true
        tomT = 0f
        tomF = f
    }

    private fun snare() {
        snareEnv = 1f
    }

    private fun hat(v: Float) {
        hatEnv = 1f
        hatVol = v
    }

    fun render(buf: FloatArray, n: Int) {
        val dt = 1f / sr
        for (i in 0 until n) {
            if (counter <= 0) {
                onStep()
                counter += samplesPerStep
            }
            counter--
            var vib = 1f
            if (th.vibrato > 0f) {
                vibPh += 5.5f * dt
                if (vibPh > 1f) vibPh -= 1f
                vib = 1f + th.vibrato * sin(2f * PI.toFloat() * vibPh)
            }
            var s = lead.next(vib) * th.leadVol + bass.next(1f) * 0.3f + arp.next(1f) * 0.06f
            if (kickOn) {
                val f = 45f + 120f * exp(-kickT * 35f)
                kickPh += f * dt
                s += sin(2f * PI.toFloat() * kickPh) * exp(-kickT * 13f) * 0.5f
                kickT += dt
                if (kickT > 0.35f) kickOn = false
            }
            if (tomOn) {
                val f = tomF * (0.65f + 0.35f * exp(-tomT * 20f))
                tomPh += f * dt
                s += sin(2f * PI.toFloat() * tomPh) * exp(-tomT * 14f) * 0.3f
                tomT += dt
                if (tomT > 0.3f) tomOn = false
            }
            val nz = noise()
            if (snareEnv > 0.001f) {
                snarePh += 190f * dt
                if (snarePh > 1f) snarePh -= 1f
                s += (nz * 0.55f + (4f * abs(snarePh - 0.5f) - 1f) * 0.3f) * snareEnv * 0.26f
                snareEnv *= 0.99925f
            }
            if (hatEnv > 0.001f) {
                s += (nz - lastNoise) * hatEnv * hatVol
                hatEnv *= 0.9965f
            }
            lastNoise = nz
            buf[i] += s
        }
    }
}

/** Banque d'effets sonores générés en code au démarrage. */
class SfxBank(private val sr: Int) {
    private val rnd = java.util.Random(1234)

    val pop: FloatArray = makePop()
    val combo: FloatArray = notes(doubleArrayOf(880.0, 1108.7, 1318.5, 1760.0), 0.05, 0, 0.5)
    val bonus: FloatArray = notes(doubleArrayOf(1046.5, 1318.5, 1568.0, 2093.0, 2637.0, 3136.0), 0.045, 1, 0.5)
    val bomb: FloatArray = makeBomb()
    val victory: FloatArray = melody(
        doubleArrayOf(523.25, 659.25, 783.99, 1046.5, 783.99, 1046.5),
        doubleArrayOf(0.12, 0.12, 0.12, 0.28, 0.12, 0.6)
    )
    val defeat: FloatArray = melody(
        doubleArrayOf(392.0, 369.99, 349.23, 329.63),
        doubleArrayOf(0.26, 0.26, 0.26, 0.7)
    )
    val click: FloatArray = makeClick()
    val miss: FloatArray = makeMiss()
    val ding: FloatArray = makeDing()
    val crack: FloatArray = makeCrack()
    val tick: FloatArray = notes(doubleArrayOf(1568.0), 0.05, 1, 0.5)

    private fun buf(sec: Double) = FloatArray((sec * sr).toInt())

    private fun nz() = rnd.nextFloat() * 2f - 1f

    private fun normalize(a: FloatArray, peak: Float = 0.9f): FloatArray {
        var m = 0f
        for (v in a) m = max(m, abs(v))
        if (m > 0f) for (i in a.indices) a[i] *= peak / m
        return a
    }

    private fun wave(type: Int, ph: Double, duty: Double): Double {
        val p = ph - kotlin.math.floor(ph)
        return when (type) {
            0 -> if (p < duty) 1.0 else -1.0
            else -> 4.0 * abs(p - 0.5) - 1.0
        }
    }

    private fun makePop(): FloatArray {
        val a = buf(0.12)
        var ph = 0.0
        for (i in a.indices) {
            val t = i.toDouble() / sr
            val f = 260 + 950 * exp(-t * 28)
            ph += f / sr
            val env = min(1.0, t / 0.0015) * exp(-t * 32)
            var s = sin(2 * PI * ph) * env
            s += nz() * exp(-t * 250) * 0.35
            a[i] = s.toFloat()
        }
        return normalize(a, 0.8f)
    }

    private fun notes(freqs: DoubleArray, dur: Double, type: Int, duty: Double): FloatArray {
        val tail = 0.12
        val a = buf(freqs.size * dur + tail)
        var ph = 0.0
        for (i in a.indices) {
            val t = i.toDouble() / sr
            val idx = min(freqs.size - 1, (t / dur).toInt())
            val lt = t - idx * dur
            ph += freqs[idx] / sr
            val env = min(1.0, lt / 0.003) * exp(-lt * (if (idx == freqs.size - 1) 14 else 22))
            a[i] = (wave(type, ph, duty) * env * 0.7 + sin(2 * PI * ph * 2) * env * 0.15).toFloat()
        }
        return normalize(a, 0.7f)
    }

    private fun melody(freqs: DoubleArray, durs: DoubleArray): FloatArray {
        val total = durs.sum() + 0.2
        val a = buf(total)
        var start = 0.0
        for (k in freqs.indices) {
            val s0 = (start * sr).toInt()
            val len = ((durs[k] + 0.18) * sr).toInt()
            var ph = 0.0
            var ph2 = 0.0
            for (j in 0 until len) {
                val idx = s0 + j
                if (idx >= a.size) break
                val t = j.toDouble() / sr
                val vib = if (durs[k] > 0.4) 1 + 0.01 * sin(2 * PI * 6 * t) else 1.0
                ph += freqs[k] * vib / sr
                ph2 += freqs[k] * 0.5 / sr
                val env = min(1.0, t / 0.005) * (if (t < durs[k]) exp(-t * 2.5) else exp(-durs[k] * 2.5) * exp(-(t - durs[k]) * 30))
                a[idx] += (wave(0, ph, 0.25) * 0.5 + wave(1, ph2, 0.5) * 0.4).toFloat() * env.toFloat()
            }
            start += durs[k]
        }
        return normalize(a, 0.75f)
    }

    private fun makeBomb(): FloatArray {
        val a = buf(0.75)
        var y = 0.0
        var ph = 0.0
        for (i in a.indices) {
            val t = i.toDouble() / sr
            val k = 0.02 + 0.35 * exp(-t * 7)
            y += (nz() - y) * k
            val env = min(1.0, t / 0.002) * exp(-t * 4.5)
            ph += (45 + 90 * exp(-t * 18)) / sr
            val thump = sin(2 * PI * ph) * exp(-t * 7) * 0.9
            a[i] = (y * env * 1.6 + thump).toFloat()
        }
        return normalize(a, 0.95f)
    }

    private fun makeClick(): FloatArray {
        val a = buf(0.045)
        for (i in a.indices) {
            val t = i.toDouble() / sr
            a[i] = (sin(2 * PI * 1300 * t) * exp(-t * 90) + sin(2 * PI * 2600 * t) * exp(-t * 140) * 0.3).toFloat()
        }
        return normalize(a, 0.55f)
    }

    private fun makeMiss(): FloatArray {
        val a = buf(0.2)
        var ph = 0.0
        for (i in a.indices) {
            val t = i.toDouble() / sr
            ph += (220 + 300 * exp(-t * 12)) / sr
            a[i] = (wave(1, ph, 0.5) * min(1.0, t / 0.004) * exp(-t * 14)).toFloat()
        }
        return normalize(a, 0.5f)
    }

    private fun makeDing(): FloatArray {
        val a = buf(0.6)
        for (i in a.indices) {
            val t = i.toDouble() / sr
            val env = min(1.0, t / 0.002) * exp(-t * 6)
            a[i] = ((sin(2 * PI * 1568 * t) + 0.5 * sin(2 * PI * 3136 * t) + 0.25 * sin(2 * PI * 4704 * t)) * env).toFloat()
        }
        return normalize(a, 0.75f)
    }

    private fun makeCrack(): FloatArray {
        val a = buf(0.1)
        var ph = 0.0
        for (i in a.indices) {
            val t = i.toDouble() / sr
            ph += 1700.0 / sr
            a[i] = ((nz() * 0.7 + wave(0, ph, 0.5) * 0.3) * exp(-t * 55)).toFloat()
        }
        return normalize(a, 0.7f)
    }
}
