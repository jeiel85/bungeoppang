package com.jeiel85.bungeoppang

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.jeiel85.bungeoppang.core.Baker
import com.jeiel85.bungeoppang.core.Bot
import com.jeiel85.bungeoppang.core.Phase
import com.jeiel85.bungeoppang.view.Bare
import com.jeiel85.bungeoppang.view.Game
import com.jeiel85.bungeoppang.view.Over
import java.util.zip.Deflater
import kotlin.math.min

private val SIZE = (System.getenv("SIZE") ?: "540x1200").split("x").map { it.toInt() }
private val WIDE = SIZE[0]
private val TALL = SIZE[1]

/**
 * No words: the game in a window. "film <folder> <seed> <from> <until> <every> [evening]": the game plays itself without a window,
 * and what is seen between two moments (in seconds) is saved every so many seconds, 540x1200 each (or as large as SIZE=1080x1920 in the environment says). With an evening (1, 2, ...), the moments count from its beginning, and something was learned in each before.
 * "pages <folder>": every screen once, as after some runs.
 * "monkey <seed> <minutes>": everything is pressed at random, to see whether something breaks (Monkey.kt).
 */
fun main(args: Array<String>) {
    val config = Lwjgl3ApplicationConfiguration(); config.setTitle("붕어빵")
    if (args.isEmpty()) { config.setWindowedMode(486, 1080); config.setForegroundFPS(60); Lwjgl3Application(Game(Bare("desktop", false)), config); return }
    config.setInitialVisible(false); config.setWindowedMode(270, 600); config.disableAudio(true)
    if (args[0] == "monkey") monkey(args[1].toInt(), args[2].toFloat(), "2;4870;6;9;99999;0,1,2,0,1;1,1,0,0,0,0;1;18,9,6,0,4,7,1,3", WIDE, TALL, config) else if (args[0] == "pages") pages(args[1], config) else film(args[1], args[2].toInt(), args[3].toFloat(), args[4].toFloat(), args[5].toFloat(), args.getOrNull(6)?.toInt() ?: 1, config)
}
/** The hand that plays: the skilled baker, who learns the first thing offered. */
private class Hand(val game: Game, seed: Int) {
    private val baker = Baker(Bot.SKILLED, seed); private var held = 0f
    fun step(dt: Float) {
        val s = game.stall ?: return; val r = s.run; held += dt
        if (game.over == Over.LEARN) { if (held > 1.2f) { held = 0f; game.ui.places.split("|").firstOrNull { it.startsWith("배우기") }?.let { game.ui.tap(it.substringBefore(":")) } }; return }
        held = 0f; if (game.over == Over.NONE) baker.step(r, dt)
    }
    fun reach(evening: Int) { val s = game.stall!!; val r = s.run; if (evening > 1) { repeat(min(evening - 1, 12)) { r.offers().firstOrNull()?.let(r::add) }; r.skip(evening) }; s.meet() }
}
private fun shoot(buffer: FrameBuffer, path: String) { buffer.begin(); val p = Pixmap.createFromFrameBuffer(0, 0, WIDE, TALL); buffer.end(); PixmapIO.writePNG(FileHandle(path), p, Deflater.BEST_SPEED, true); p.dispose() }

private fun film(out: String, seed: Int, from: Float, until: Float, every: Float, evening: Int, config: Lwjgl3ApplicationConfiguration) {
    val game = Game(Bare()).also { it.seed = seed; it.tick = 1f / 60; it.wide = WIDE; it.tall = TALL }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            game.start(); game.stall!!.taught = evening > 1; val hand = Hand(game, seed); hand.reach(evening); val buffer = FrameBuffer(Pixmap.Format.RGBA8888, WIDE, TALL, false); var n = 0; var next = from; var t = 0f; val run = game.stall!!.run
            while (t < until) { hand.step(1f / 60); buffer.begin(); game.render(); buffer.end(); if (t >= next) { next += every; shoot(buffer, "$out/%03d.png".format(n++)) }; t += 1f / 60 }
            println("$n pictures, evening ${run.night}, ${run.phase}, earned ${run.earned} of ${run.goal}, score ${run.score}, longest chain ${run.bestChain}, golden ${run.golden} of ${run.baked}"); buffer.dispose(); Gdx.app.exit()
        }
    }, config)
}

private fun pages(out: String, config: Lwjgl3ApplicationConfiguration) {
    val host = Bare("0.3.0").also { it.write("save", "2;4870;6;9;214;0,1,2,0,1;1,1,0,0,0,0;1;18,9,6,0,4,7,1,3"); it.write("goals", "1;1,1,1,1,1,0,1,0,0" + ",0".repeat(21) + ";5,7,8;64,3,0") }
    val game = Game(host).also { it.tick = 1f / 60; it.wide = WIDE; it.tall = TALL; it.seed = 11 }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            val buffer = FrameBuffer(Pixmap.Format.RGBA8888, WIDE, TALL, false); var n = 0; val hand = Hand(game, 3)
            fun wait(s: Float, play: Boolean = false) { var t = 0f; while (t < s) { if (play) hand.step(1f / 60); buffer.begin(); game.render(); buffer.end(); t += 1f / 60 } }
            fun shot(name: String, after: Float = 1f) { wait(after); shoot(buffer, "$out/%02d-$name.png".format(n++)) }
            shot("logo", .7f); wait(2.4f); shot("title"); game.show(Over.SHOP); shot("gear", .3f); game.ui.tap("수레"); shot("carts", .3f)
            for (o in listOf(Over.GOALS, Over.BOOK, Over.SETTINGS, Over.HOW, Over.CREDITS, Over.WIPE)) { game.show(o); shot(o.name.lowercase(), .3f) }
            game.show(Over.NONE); wait(.1f); game.ui.tap("게임 시작"); wait(5f, true); game.show(Over.PAUSE); shot("pause", .3f); game.show(Over.NONE)
            val run = game.stall!!.run; var t = 0f; while (game.over != Over.LEARN && !run.lost && t < 120f) { wait(.25f, true); t += .25f }; shot("learn", .8f)
            if (run.phase == Phase.WON) run.next(); while (!run.lost) { run.step(.1f); if (run.phase == Phase.WON) run.next() }; game.stall!!.meet(); game.show(Over.NONE); wait(3f); shot("lost", .8f); game.ui.tap("끝내기"); shot("result", 1.6f)
            // An evening without light.
            game.seed = 0; do { game.seed++; game.start(); hand.reach(7) } while (game.stall!!.run.kind != com.jeiel85.bungeoppang.core.Night.BLACKOUT && game.seed < 300); shot("night", 1.2f); wait(5f, true); shot("dark", .1f); println("$n pages"); buffer.dispose(); Gdx.app.exit()
        }
    }, config)
}
