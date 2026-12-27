package com.jeiel85.bungeoppang.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** What the stall asks to hear. The screen knows only this, so that it can be drawn where nothing can sound (the previews). */
interface Sounds {
    /** Batter onto the hot iron. */
    fun pour()
    /** A mold is turned over. */
    fun turn()
    /** A bread comes out onto the shelf, or is eaten off it. */
    fun take()
    /** A burnt one is thrown away. */
    fun toss()
    /** A guest pays. */
    fun pay()
    /** A touch that could not do anything: nothing to hand over, or no room on the shelf. */
    fun nope()
    /** The day is over. */
    fun day()
    /** A number is counted before the stopped stall goes on. */
    fun count()
}

/** Sizzle, iron and coins, made here instead of shipped as files. */
class Sound(context: Context) : Sounds {
    var on = true
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val dir = context.cacheDir
    @Volatile private var sizzle: Int? = null
    @Volatile private var clack: Int? = null
    @Volatile private var pop: Int? = null
    @Volatile private var thud: Int? = null
    @Volatile private var coins: Int? = null
    @Volatile private var tick: Int? = null
    @Volatile private var up: Int? = null

    init {
        // Making the waves takes a moment on a slow phone, so the stall opens without waiting for them.
        thread(name = "sound", priority = Thread.MIN_PRIORITY) {
            /** A hiss that is the same every time: a number between -1 and 1 for each sample. */
            fun hiss(t: Double) = (sin((t * RATE).toInt() * 12.9898) * 43758.5453).let { it - Math.floor(it) } * 2 - 1
            // Batter on hot iron: a hiss that swells at once and dies away, crackling a little.
            sizzle = load("sizzle-v1", .7) { t -> hiss(t) * exp(-5.5 * t) * (t / .015).coerceAtMost(1.0) * (.75 + .25 * sin(2 * PI * 31 * t)) * .32 }
            // The iron mold turned over on its hinge.
            clack = load("clack-v1", .2) { t -> (sin(2 * PI * 410 * t) * exp(-48 * t) + .5 * sin(2 * PI * 1730 * t) * exp(-90 * t) + .25 * hiss(t) * exp(-160 * t)) * (t / .001).coerceAtMost(1.0) * .55 }
            pop = load("pop-v1", .16) { t -> sin(2 * PI * (520 + 900 * t) * t) * exp(-34 * t) * (t / .002).coerceAtMost(1.0) * .5 }
            thud = load("thud-v1", .3) { t -> sin(2 * PI * (150 - 180 * t) * t) * exp(-18 * t) * (t / .003).coerceAtMost(1.0) * .65 }
            /** A coin on a coin: high and ringing. */
            fun coin(t: Double, at: Double, pitch: Double) = if (t < at) 0.0 else (t - at).let { d -> (sin(2 * PI * pitch * d) + .45 * sin(2 * PI * pitch * 2.76 * d)) * exp(-13 * d) * (d / .001).coerceAtMost(1.0) }
            coins = load("coins-v1", .7) { t -> (coin(t, 0.0, 2093.0) + coin(t, .09, 2637.0)) * .2 }
            tick = load("tick-v1", .1) { t -> sin(2 * PI * 240 * t) * exp(-60 * t) * (t / .002).coerceAtMost(1.0) * .5 }
            /** A soft struck note. */
            fun note(t: Double, at: Double, pitch: Double) = if (t < at) 0.0 else (t - at).let { d -> (sin(2 * PI * pitch * d) + .3 * sin(4 * PI * pitch * d)) * exp(-4.5 * d) * (d / .004).coerceAtMost(1.0) }
            up = load("up-v1", 1.6) { t -> (note(t, 0.0, 523.3) + note(t, .16, 659.3) + note(t, .32, 784.0)) * .26 }
        }
    }

    override fun pour() = play(sizzle, .6f)
    override fun turn() = play(clack, .55f)
    override fun take() = play(pop, .5f)
    override fun toss() = play(thud, .55f)
    override fun pay() = play(coins, .55f)
    override fun nope() = play(tick, .4f)
    override fun day() = play(up, .55f)
    override fun count() = play(tick, .5f)
    fun release() = pool.release()

    private fun play(id: Int?, volume: Float) { if (on && id != null) pool.play(id, volume, volume, 1, 0, 1f) }

    private fun load(name: String, seconds: Double, wave: (Double) -> Double): Int? = try {
        val file = File(dir, "$name.wav"); val n = (RATE * seconds).toInt()
        // Written once and kept; a half-written file from a killed app never gets the final name.
        if (!file.exists()) {
            val part = File.createTempFile(name, ".part", dir)
            DataOutputStream(part.outputStream().buffered()).use { o ->
                fun le(v: Int, bytes: Int) = repeat(bytes) { o.write(v shr (8 * it)) }
                o.writeBytes("RIFF"); le(36 + n * 2, 4); o.writeBytes("WAVEfmt "); le(16, 4); le(1, 2); le(1, 2); le(RATE, 4); le(RATE * 2, 4); le(2, 2); le(16, 2); o.writeBytes("data"); le(n * 2, 4)
                for (i in 0 until n) le((wave(i / RATE.toDouble()).coerceIn(-1.0, 1.0) * ((n - i) / 1500.0).coerceAtMost(1.0) * 32000).toInt(), 2)
            }
            if (!part.renameTo(file)) throw IOException("cannot rename $part")
        }
        pool.load(file.path, 1)
    } catch (e: IOException) { Log.w("Bungeoppang", "no sound: $name could not be written", e); null }

    private companion object { const val RATE = 22050 }
}
