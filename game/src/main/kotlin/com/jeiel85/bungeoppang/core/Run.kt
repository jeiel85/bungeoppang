package com.jeiel85.bungeoppang.core

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class Phase { READY, OPEN, WON, LOST }

sealed class Event {
    class Opened : Event()
    class Poured(val at: Int, val filling: Filling) : Event()
    class Turned(val at: Int, val bake: Bake, val chain: Int) : Event()
    /** Out of the mould and on the tray (`two`: an extra one with it). */
    class Taken(val at: Int, val filling: Filling, val bake: Bake, val chain: Int, val two: Boolean) : Event()
    /** Charcoal was scraped out. */
    class Scraped(val at: Int) : Event()
    class Dough(val at: Int) : Event()
    class Full(val at: Int) : Event()
    class Slipped(val at: Int, val lost: Int, val saved: Boolean) : Event()
    class Came(val place: Int, val guest: Guest) : Event()
    class Gave(val place: Int, val filling: Filling, val bake: Bake) : Event()
    class Paid(val place: Int, val coins: Int, val tip: Int, val guest: Guest) : Event()
    class Left(val place: Int, val guest: Guest) : Event()
    class Stole(val place: Int, val filling: Filling) : Event()
    class Chased(val place: Int, val coins: Int) : Event()
    class Coal(val at: Int) : Event()
    class Enough : Event()
    class Won(val rest: Int) : Event()
    class Lost : Event()
}
/** A mould: empty (`filling` is null), or baking its first or second side for `time` seconds. */
class Mould { var filling: Filling? = null; var second = false; var time = 0f; var first = Bake.GOLDEN; var smoked = false }
class Fish(val filling: Filling, val bake: Bake)
/** Somebody at the counter: what is still wanted, and how long they will wait. */
class Buyer(val guest: Guest, val whole: Float) { val wants = ArrayList<Filling>(); var left = whole; var worth = 0f; var had = 0; var stole = 0f }

/** One run: evening after evening at the griddle. Nothing here is drawn or heard: what happens is put into `events`. */
class Run(val seed: Int, private val gear: IntArray = IntArray(Gear.entries.size), val cart: Cart = Cart.PLAIN, private val rng: Random = Random(seed)) {
    private fun g(x: Gear) = gear[x.ordinal]
    val events = ArrayList<Event>()
    private val knacks = IntArray(Knack.entries.size)
    operator fun get(k: Knack) = knacks[k.ordinal]
    fun add(k: Knack) { if (this[k] < k.most) knacks[k.ordinal]++; fit(); if (phase == Phase.READY) note() }
    var night = 0; private set
    var kind = Night.PLAIN; private set
    var phase = Phase.READY; private set
    val moulds = ArrayList<Mould>()
    val tray = ArrayList<Fish>()
    val places = arrayOfNulls<Buyer>(Rules.PLACES)
    var filling = Filling.BEAN; private set
    var time = 0f; private set
    /** Seconds left of the evening; before it begins, seconds until then. */
    var rest = 0f; private set
    var wait = 0f; private set
    private var next = 0f
    var earned = 0; private set
    var score = 0; private set
    var enough = false; private set
    var chain = 0; private set
    var bestChain = 0; private set
    var baked = 0; private set
    var golden = 0; private set
    var served = 0; private set
    private var slips = 0
    private var toExtra = 0
    val goal get() = Rules.goal(night)
    val lost get() = phase == Phase.LOST
    val fillings get() = Filling.entries.filter { it.from <= night }
    /** Seconds until a side is golden, until it is too dark, and until it is charcoal. */
    val side get() = Rules.SIDE * (1 - .10f * this[Knack.FIRE])
    val dark get() = side + Rules.GOLDEN * (1 + .28f * this[Knack.THICK] + .12f * g(Gear.IRON))
    val coal get() = dark + Rules.BURN * (1 + .5f * this[Knack.LOW])
    /** How dear everything is now. */
    val times get() = 1 + min(chain, Rules.MOST_CHAIN) * Rules.CHAIN * (1 + .3f * this[Knack.RHYTHM])

    /** The run as one line, written where an evening begins and where it ends. It is what is left of it when the system closes the game: `1;seed;evening;what is special about it;0 begun, 1 won, 2 lost;earned;score;longest chain;baked;golden;served;cart;gear,…;knacks,…`. */
    var mark = ""; private set
    private fun note() { mark = listOf(1, seed, night, kind.ordinal, if (phase == Phase.WON) 1 else if (phase == Phase.LOST) 2 else 0, earned, score, bestChain, baked, golden, served, cart.ordinal, gear.joinToString(","), knacks.joinToString(",")).joinToString(";") }

    init { cart.knack?.let(::add); next() }
    private fun fit() { val n = Rules.COLUMNS * min(Rules.MOST_ROWS, Rules.ROWS + this[Knack.ROW]); while (moulds.size < n) moulds += Mould() }
    fun next() {
        night++; fit(); kind = if (night < 3 || night % 2 == 0) Night.PLAIN else Night.entries.drop(1).filter { it.from <= night }.random(rng); phase = Phase.READY; wait = 2.4f; rest = Rules.LONG + 3f * g(Gear.LAMP); next = .2f; earned = 0; enough = false; slips = this[Knack.GLOVE]; chain = 0; tray.clear(); places.fill(null); moulds.forEach { it.filling = null; it.time = 0f; it.second = false }; if (filling !in fillings) filling = Filling.BEAN; note()
    }
    /** The fillings to pour from now on. */
    fun pick(f: Filling) { if (f in fillings) filling = f }

    fun step(dt: Float) {
        if (phase == Phase.READY) { wait -= dt; if (wait <= 0f) { phase = Phase.OPEN; events += Event.Opened() }; return }
        if (phase != Phase.OPEN) return
        time += dt; rest -= dt
        for ((i, m) in moulds.withIndex()) if (m.filling != null) { m.time += dt; if (!m.smoked && m.time >= coal) { m.smoked = true; events += Event.Coal(i); slip(i) } }
        next -= dt; if (next <= 0f) { val k = places.indexOfFirst { it == null }; if (k >= 0) { come(k); next = Rules.gap(night) * (1 - .10f * this[Knack.SIGN]) * (if (kind == Night.SCHOOL) .62f else if (kind == Night.SNOW) 1.5f else if (kind == Night.YEAREND) .75f else 1f) * (.75f + rng.nextFloat() * .5f) } }
        for (k in places.indices) { val b = places[k] ?: continue; b.left -= dt
            if (b.guest == Guest.CAT) { b.stole += dt; if (b.stole > 1.6f && tray.isNotEmpty()) { b.stole = 0f; events += Event.Stole(k, tray.removeAt(tray.lastIndex).filling) } }
            if (b.left <= 0f) { places[k] = null; events += Event.Left(k, b.guest) } }
        give(); if (rest <= 0f) close()
    }
    private fun close() { rest = 0f; if (earned >= goal) { phase = Phase.WON; val more = (earned - goal) / 4; score += more; events += Event.Won(more) } else { phase = Phase.LOST; events += Event.Lost() }; note() }
    private fun come(k: Int) {
        val all = Guest.entries.filter { it.from <= night && !(it == Guest.CAT && places.any { p -> p?.guest == Guest.CAT }) }
        val g = when (kind) { Night.SCHOOL -> if (rng.nextInt(4) > 0) listOf(Guest.STUDENT, Guest.KID).random(rng) else all.random(rng); Night.FAIR -> if (rng.nextInt(2) == 0) listOf(Guest.COUPLE, Guest.CRITIC).random(rng) else all.random(rng); Night.CATS -> if (rng.nextInt(3) == 0 && Guest.CAT in all) Guest.CAT else all.random(rng); else -> all.filter { it != Guest.CAT || rng.nextInt(2) == 0 }.random(rng) }
        val b = Buyer(g, g.wait * Rules.patience(night) * (1 + .15f * this[Knack.STOVE] + .06f * g(Gear.STOOL)) * if (kind == Night.COLD) .8f else 1f); var n = if (g.size.last == 0) 0 else g.size.random(rng) + if (kind == Night.SNOW) 2 else if (kind == Night.YEAREND) 1 else 0
        if (night > 8 && n > 0) n++
        val f = fillings; when (g) { Guest.KID -> repeat(n) { b.wants += Filling.CREAM }; Guest.COUPLE -> { val a = f.random(rng); val c = f.filter { it != a }.random(rng); repeat((n + 1) / 2) { b.wants += a; b.wants += c } }; else -> { val a = f.random(rng); val c = f.random(rng); repeat(n) { b.wants += if (rng.nextInt(3) > 0) a else c } } }
        b.wants.sortBy { it.ordinal }; places[k] = b; events += Event.Came(k, g)
    }
    /** What lies on the tray goes to whoever wants it: to the one with the least time first. */
    private fun give() {
        var go = true
        while (go) { go = false
            for (k in places.indices.filter { places[it] != null }.sortedBy { places[it]!!.left }) { val b = places[k]!!; val i = tray.indexOfFirst { it.filling in b.wants && (b.guest != Guest.CRITIC || it.bake == Bake.GOLDEN) }; if (i < 0) continue
                val f = tray.removeAt(i); b.wants.remove(f.filling); b.had++; b.worth += (f.filling.price + 2 * this[Knack.STUFFED]) * when (f.bake) { Bake.GOLDEN -> times; Bake.DARK -> if (this[Knack.SCRAPER] > 0) times else Rules.PALE; else -> Rules.PALE } * (if (kind == Night.COLD) 1.3f else if (kind == Night.BLACKOUT) 1.25f else 1f); events += Event.Gave(k, f.filling, f.bake)
                if (b.wants.isEmpty()) { val tip = b.worth * b.guest.tip * (b.left / b.whole) * (1 + .35f * this[Knack.REGULAR]) + if (b.guest == Guest.CRITIC) b.worth else 0f; places[k] = null; served++; pay(k, b.worth.toInt(), tip.toInt(), b.guest) }; go = true; break } }
    }
    private fun pay(k: Int, coins: Int, tip: Int, g: Guest) { earned += coins + tip; score += coins + tip; events += Event.Paid(k, coins, tip, g); if (!enough && earned >= goal) { enough = true; events += Event.Enough() } }

    /** What a side is like after so many seconds. */
    fun bake(t: Float) = when { t < side * Rules.DOUGH -> Bake.DOUGH; t < side -> Bake.PALE; t < dark -> Bake.GOLDEN; t < coal -> Bake.DARK; else -> Bake.COAL }
    /** A finger on a mould does whatever comes next there: pour, turn, take out, or scrape out. */
    fun touch(i: Int): Boolean {
        if (phase != Phase.OPEN || i !in moulds.indices) return false; val m = moulds[i]; val f = m.filling
        if (f == null) { m.filling = filling; m.second = false; m.time = 0f; m.first = Bake.GOLDEN; m.smoked = false; events += Event.Poured(i, filling); return true }
        when (val b = bake(m.time)) {
            Bake.DOUGH -> { events += Event.Dough(i); return false }
            Bake.COAL -> { m.filling = null; events += Event.Scraped(i); return true }
            else -> if (!m.second) { mark(i, b); m.first = b; m.second = true; m.time = 0f; m.smoked = false; events += Event.Turned(i, b, chain) } else {
                if (tray.size >= Rules.TRAY + g(Gear.TRAY) * 2) { events += Event.Full(i); return false }
                mark(i, b); val whole = if (b == Bake.GOLDEN && m.first == Bake.GOLDEN) Bake.GOLDEN else if (b == Bake.DARK || m.first == Bake.DARK) Bake.DARK else Bake.PALE; baked++; if (whole == Bake.GOLDEN) golden++
                var two = false; if (whole == Bake.GOLDEN && this[Knack.EXTRA] > 0) { toExtra++; if (toExtra >= 10 - 2 * this[Knack.EXTRA]) { toExtra = 0; two = true } }
                tray += Fish(f, whole); if (two) tray += Fish(f, whole); m.filling = null; events += Event.Taken(i, f, whole, chain, two); give() }
        }
        return true
    }
    private fun mark(i: Int, b: Bake) { if (b == Bake.GOLDEN) { chain += if (kind == Night.FEVER) 2 else 1; bestChain = max(bestChain, chain) } else slip(i) }
    private fun slip(i: Int) { if (slips > 0) { slips--; events += Event.Slipped(i, 0, true); return }; if (chain > 0) events += Event.Slipped(i, chain, false); chain = 0 }
    /** Chases a cat off. */
    fun chase(k: Int): Boolean { val b = places.getOrNull(k) ?: return false; if (phase != Phase.OPEN || b.guest != Guest.CAT) return false; places[k] = null; val c = (6 * times).toInt(); earned += c; score += c; events += Event.Chased(k, c); if (!enough && earned >= goal) { enough = true; events += Event.Enough() }; return true }
    fun offers(): List<Knack> = Knack.entries.filter { this[it] < it.most }.shuffled(rng).take(Rules.OFFERS)
    /** Lost, and going on all the same: the evening lasts a little longer. */
    fun revive() { check(lost); rest = Rules.MORE; phase = Phase.OPEN; next = 0f }
    /** (For tests and pictures.) */
    fun skip(to: Int) { night = to - 1; next() }

    companion object {
        /** The run that wrote this line, standing where it stood then: an evening from its beginning, or at its end. Null where the line makes no sense. */
        fun read(line: String): Run? {
            val p = line.split(";"); if (p.size != 14 || p[0] != "1") return null
            val n = p.subList(1, 12).map { it.toIntOrNull()?.takeIf { v -> v >= 0 } ?: return null }
            fun numbers(s: String, most: List<Int>) = s.split(",").map { it.toIntOrNull() ?: -1 }.takeIf { it.size == most.size && it.indices.all { i -> it[i] in 0..most[i] } }
            val gear = numbers(p[12], Gear.entries.map { it.most }) ?: return null; val knacks = numbers(p[13], Knack.entries.map { it.most }) ?: return null
            val kind = Night.entries.getOrNull(n[2]) ?: return null; val cart = Cart.entries.getOrNull(n[10]) ?: return null; if (n[1] !in 1..9999 || n[3] > 2) return null
            // (The same dice every time it is read: closing the game brings no other guests and no other knacks to choose from.)
            val r = Run(n[0], gear.toIntArray(), cart, Random(n[0] * 31 + n[1])); knacks.forEachIndexed { i, v -> r.knacks[i] = v }; r.night = n[1] - 1; r.next(); r.kind = kind
            r.score = n[5]; r.bestChain = n[6]; r.baked = n[7]; r.golden = n[8]; r.served = n[9]
            if (n[3] > 0) { r.phase = if (n[3] == 1) Phase.WON else Phase.LOST; r.earned = n[4]; r.enough = n[3] == 1; r.rest = 0f }
            r.note(); return r
        }
    }
}
