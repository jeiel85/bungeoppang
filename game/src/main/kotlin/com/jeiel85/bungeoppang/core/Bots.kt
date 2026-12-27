package com.jeiel85.bungeoppang.core

import kotlin.math.abs
import kotlin.random.Random

/** Bakes by itself, to see how hard the evenings are and whether care and planning matter. `every`: seconds between two touches; `off`: by how much it misses the right moment; `plans`: whether it pours what will be wanted. */
enum class Bot(val every: Float, val off: Float, val plans: Boolean) { /** Touches anything at any time. */ MASH(.18f, 9f, false), CASUAL(.34f, .55f, false), SKILLED(.22f, .34f, true) }

class Baker(private val bot: Bot, seed: Int) {
    private val rng = Random(seed); private var wait = 0f; private var last = -1; private val aims = HashMap<Int, Float>()
    fun step(r: Run, dt: Float) {
        if (r.phase != Phase.OPEN) { wait = .3f; return }; wait -= dt; if (wait > 0f) return
        if (bot == Bot.MASH) { wait = bot.every; r.touch(rng.nextInt(r.moulds.size)); if (rng.nextInt(12) == 0) r.pick(r.fillings.random(rng)); return }
        r.places.indices.firstOrNull { r.places[it]?.guest == Guest.CAT }?.let { wait = bot.every * 1.4f; r.chase(it); return }
        // A side that is just right (as well as this hand can tell), or one that has gone black.
        val i = r.moulds.indices.filter { r.moulds[it].filling != null }.map { it to r.moulds[it] }.filter { (k, m) -> m.time >= aims.getOrPut(k * 2 + if (m.second) 1 else 0) { aim(r) } || m.time > r.coal }.maxByOrNull { it.second.time }?.first
        if (i != null) { wait = if (near(i)) bot.every * .5f else bot.every; val m = r.moulds[i]; aims.remove(i * 2 + if (m.second) 1 else 0); if (r.touch(i)) last = i; return }
        val e = r.moulds.indices.filter { r.moulds[it].filling == null }.minByOrNull { if (near(it)) 0 else 1 } ?: return; if (r.places.all { it == null || it.guest == Guest.CAT } && !bot.plans) return
        want(r)?.let { if (it != r.filling) { r.pick(it); wait = bot.every; return } } ?: run { if (bot.plans) return }; wait = if (near(e)) bot.every * .5f else bot.every; if (r.touch(e)) last = e
    }
    private fun near(i: Int) = last >= 0 && abs(i % 3 - last % 3) + abs(i / 3 - last / 3) == 1
    private fun aim(r: Run) = (r.side + r.dark) / 2 + (rng.nextFloat() + rng.nextFloat() - 1) * bot.off * 2
    /** What is wanted and not baking yet. */
    private fun want(r: Run): Filling? {
        val b = r.places.filterNotNull().filter { it.wants.isNotEmpty() }.sortedBy { it.left }; if (!bot.plans) return b.firstOrNull()?.wants?.first()
        val have = HashMap<Filling, Int>(); for (f in r.tray) have.merge(f.filling, 1, Int::plus); for (m in r.moulds) m.filling?.let { have.merge(it, 1, Int::plus) }
        for (x in b) for (f in x.wants) { val n = have[f] ?: 0; if (n > 0) have[f] = n - 1 else return f }
        return if (r.tray.size < 4 && r.rest > 8f) r.fillings.minBy { have[it] ?: 0 } else null
    }
}
class Played(val nights: Int, val score: Int, val each: List<Float>, val chain: Int, val golden: Float, val served: Int, val time: Float)
fun play(bot: Bot, seed: Int, most: Int = 25, learn: (Run, Random) -> Knack? = { r, rng -> r.offers().randomOrNull(rng) }): Played {
    val r = Run(seed); val h = Baker(bot, seed + 5); val rng = Random(seed + 9); val each = ArrayList<Float>(); val dt = 1f / 30
    while (r.phase != Phase.LOST && r.night <= most) { h.step(r, dt); r.step(dt); r.events.clear(); if (r.phase == Phase.WON) { each += r.earned.toFloat() / r.goal; learn(r, rng)?.let(r::add); r.next() } }
    return Played(r.night - 1, r.score, each, r.bestChain, r.golden / maxOf(1f, r.baked.toFloat()), r.served, r.time)
}
