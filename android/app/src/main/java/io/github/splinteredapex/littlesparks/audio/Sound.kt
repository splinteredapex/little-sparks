package io.github.splinteredapex.littlesparks.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import io.github.splinteredapex.littlesparks.data.Store
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin

/** One sine note: frequency, start, length (seconds), loudness, and the time it takes to reach full loudness. */
data class Tone(val f: Double, val t0: Double, val d: Double, val vol: Double = 0.18, val attack: Double = 0.02, val wave: Char = 's', val hold: Double = 0.0, val f1: Double = 0.0)

/**
 * Small synthesiser, matching the web app's Web Audio tones: each sound is rendered once to a
 * WAV file and played through SoundPool, so taps get sound with no delay.
 */
object Sound {
    private const val RATE = 22050
    private lateinit var dir: File
    private lateinit var pool: SoundPool
    private val ids = ConcurrentHashMap<String, Int>()
    private val loaded: MutableSet<Int> = java.util.Collections.synchronizedSet(HashSet())
    private val waiting = ConcurrentHashMap<Int, Boolean>()
    private val worker = Executors.newSingleThreadExecutor()

    /** Xylophone notes C4..C5 (the web app's NOTES). */
    val NOTES = doubleArrayOf(261.63, 293.66, 329.63, 349.23, 392.0, 440.0, 493.88, 523.25)

    private val SFX = mapOf(
        "good" to listOf(Tone(660.0, 0.0, .18), Tone(880.0, .12, .26)),
        "tick" to listOf(Tone(700.0, 0.0, .1)),
        "soft" to listOf(Tone(220.0, 0.0, .16, .07)),
        "win" to listOf(523.0, 659.0, 784.0, 1047.0).mapIndexed { i, f -> Tone(f, i * .13, .3) },
    )

    fun init(ctx: Context) {
        dir = File(ctx.cacheDir, "sfx").apply { mkdirs() }
        pool = SoundPool.Builder().setMaxStreams(8)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
        pool.setOnLoadCompleteListener { p, id, status ->
            if (status == 0) { loaded.add(id); if (waiting.remove(id) != null) p.play(id, 1f, 1f, 1, 0, 1f) }
        }
        worker.execute {
            SFX.forEach { (k, t) -> prepare("sfx-$k", t) }
            for (i in NOTES.indices) { prepare(pingKey(i, false), pingTones(i, false)); prepare(pingKey(i, true), pingTones(i, true)) }
        }
    }

    /** Game sound effects; silent when a grown-up turns effects off. */
    fun sfx(k: String) { if (Store.sfx) SFX[k]?.let { play("sfx-$k", it) } }

    /** The "oops" buzz. */
    fun buzz() = play("buzz", listOf(Tone(110.0, 0.0, .35, .08, .02, 'w')))

    /** A xylophone bar: always sounds, even with effects off. */
    fun ping(i: Int, long: Boolean = false) { play(pingKey(i, long), pingTones(i, long)) }
    private fun pingKey(i: Int, long: Boolean) = "ping-$i-$long"
    private fun pingTones(i: Int, long: Boolean): List<Tone> {
        val d = if (long) 1.1 else .7
        return listOf(Tone(NOTES[i], 0.0, d, .3, .012), Tone(NOTES[i] * 4, 0.0, .18, .05, .012))
    }

    /** Any other sound: rendered the first time it is asked for, then kept. */
    fun play(key: String, tones: List<Tone>, honourSfx: Boolean = false) {
        if (honourSfx && !Store.sfx) return
        val id = ids[key]
        if (id != null) {
            if (id in loaded) pool.play(id, 1f, 1f, 1, 0, 1f) else waiting[id] = true
            return
        }
        worker.execute {
            val nid = prepare(key, tones)
            if (nid in loaded) pool.play(nid, 1f, 1f, 1, 0, 1f) else waiting[nid] = true
        }
    }

    private fun prepare(key: String, tones: List<Tone>): Int {
        ids[key]?.let { return it }
        val f = File(dir, "$key.wav")
        if (!f.exists()) writeWav(f, render(tones))
        val id = pool.load(f.path, 1)
        ids[key] = id
        return id
    }

    /** Exponential attack and decay, like Web Audio's exponentialRampToValueAtTime. */
    private fun render(tones: List<Tone>): ShortArray {
        val len = tones.maxOf { it.t0 + it.d } + 0.05
        val n = (len * RATE).toInt()
        val buf = DoubleArray(n)
        val floor = 0.0001
        for (t in tones) {
            val s0 = (t.t0 * RATE).toInt(); val sa = (t.attack * RATE).coerceAtLeast(1.0); val sd = t.d * RATE
            val sh = maxOf(sa, t.hold * sd)
            val up = ln(t.vol / floor) / sa; val down = ln(floor / t.vol) / (sd - sh)
            var k = 0
            var ph = 0.0
            while (k < sd + 0.05 * RATE && s0 + k < n) {
                val env = when {
                    k < sa -> floor * exp(up * k)
                    k < sh -> t.vol
                    k < sd -> t.vol * exp(down * (k - sh))
                    else -> 0.0
                }
                // optional slide from f to f1 (exponential, like Web Audio's frequency ramps)
                val f = if (t.f1 > 0) t.f * Math.pow(t.f1 / t.f, minOf(1.0, k / sd)) else t.f
                ph += 2 * PI * f / RATE
                val w = when (t.wave) {
                    'q' -> if (sin(ph) >= 0) 0.6 else -0.6
                    't' -> 2 / PI * kotlin.math.asin(sin(ph))
                    'w' -> ((ph / (2 * PI)) % 1.0) * 2 - 1
                    else -> sin(ph)
                }
                buf[s0 + k] += env * w
                k++
            }
        }
        return ShortArray(n) { (buf[it].coerceIn(-1.0, 1.0) * 32000).toInt().toShort() }
    }

    private fun writeWav(f: File, pcm: ShortArray) {
        val data = pcm.size * 2
        val b = ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + data).put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
        b.put("data".toByteArray()).putInt(data)
        pcm.forEach { b.putShort(it) }
        FileOutputStream(f).use { it.write(b.array()) }
    }
}
