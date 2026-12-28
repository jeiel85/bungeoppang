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
fun play(bot: Bot, seed: Int, most: Int = 25, see: (Run, Event) -> Unit = { _, _ -> }, learn: (Run, Random) -> Knack? = { r, rng -> r.offers().randomOrNull(rng) }): Played {
    val r = Run(seed); val h = Baker(bot, seed + 5); val rng = Random(seed + 9); val each = ArrayList<Float>(); val dt = 1f / 30
    while (r.phase != Phase.LOST && r.night <= most) { h.step(r, dt); r.step(dt); r.events.forEach { see(r, it) }; r.events.clear(); if (r.phase == Phase.WON) { each += r.earned.toFloat() / r.goal; learn(r, rng)?.let(r::add); r.next() } }
    return Played(r.night - 1, r.score, each, r.bestChain, r.golden / maxOf(1f, r.baked.toFloat()), r.served, r.time)
}

/** One who plays run after run and tries for the goals. `then` is told after each: the run, the goals and the minutes gone by. */
fun career(bot: Bot, seed: Int, runs: Int, then: (Int, Goals, Double) -> Unit) { val goals = Goals(); val save = Save(); var t = 0.0; repeat(runs) { t += one(bot, seed * 1009 + it, goals, save) / 60; goals.fresh.clear(); then(it, goals, t) } }
/** How many are done after each run, the minutes, and for how many runs each goal stood open. */
fun pace(runs: Int, who: Int = 5, bots: List<Pair<Bot, Int>> = listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4)) {
    for ((bot, many) in bots) {
        val done = Array(many) { IntArray(who) }; val min = DoubleArray(many); val open = IntArray(Goal.entries.size)
        (0 until who).toList().parallelStream().forEach { w -> val seen = IntArray(Goal.entries.size); career(bot, w + 1, many) { n, g, t -> done[n][w] = g.finished; synchronized(min) { min[n] += t / who }; for (i in 0 until Goals.OPEN) g[i]?.let { seen[it.ordinal]++ } }; synchronized(open) { seen.forEachIndexed { i, v -> open[i] += v } } }
        println("$bot, goals done after a run: " + done.indices.filter { it < 5 || it % 5 == 4 }.joinToString("  ") { "${it + 1}: ${done[it].sorted()[who / 2]} (%.0f min)".format(min[it]) }); println("   runs each stood open: " + Goal.entries.joinToString(" ") { "$it %.1f".format(open[it.ordinal].toFloat() / who) })
    }
}
/** One run of a bot that also tries for the goals; about how many seconds a person takes for it. */
private fun one(bot: Bot, seed: Int, goals: Goals, save: Save): Double { goals.begin(); goals.top(Goal.CARTS_3, 1 + save.runs / 8); var watch: Watch? = null; val p = play(bot, seed, 16, see = { r, e -> if (e is Event.Paid) save.met(e.guest); if (e is Event.Chased) save.met(Guest.CAT); (watch ?: Watch(goals, r) { save.guests.count { it > 0 } }.also { watch = it }).see(e) }); save.note(p.score, p.nights); return p.time + p.nights * 9.0 + 12 }

/** ./gradlew :game:balance -Pruns=20 */
fun main(args: Array<String>) {
    val runs = args.firstOrNull()?.toInt() ?: 20
    for (b in Bot.entries) { val p = (1..40).toList().parallelStream().map { play(b, it) }.toList(); println("$b: evenings ${p.map { it.nights }.sorted()[20]}, score ${p.map { it.score }.sorted()[20]}, chain ${p.map { it.chain }.sorted()[20]}") }
    pace(runs, 3, listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4))
}
