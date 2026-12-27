package com.jeiel85.bungeoppang.core

import kotlin.random.Random

/*
 * A stall that bakes bungeoppang. Batter is poured into a mold, the mold is turned when the side underneath is done, and the bread is taken out when the other side is done.
 * Guests come and say what they want; the breads on the shelf are handed to them. A day is so many guests. Nothing is lost by being slow: a guest waits, and only a bread
 * left on the fire too long is spoilt.
 * Time goes in ticks, ten a second, and only while the stall is on the screen.
 */
const val TICKS = 10
const val RED = 0
const val CREAM = 1
val KINDS = listOf("팥", "슈크림")
/** What a bread of each kind sells for, in won; a bread baked dark sells for LESS less. */
val PRICES = intArrayOf(700, 900)
const val LESS = 300
/** Ticks on one side until it is done, until it is dark, and until it is burnt. */
const val READY = 60
const val DARK = 120
const val BURNT = 170
/** How many guests stand at the counter at once. */
const val SEATS = 3
/** The day from which guests also ask for cream. */
const val CREAM_FROM = 3
/** The stall begins with so many molds and so much room on the shelf; what the next of each costs, as long as there is a next. */
const val MOLDS = 4
const val SHELF = 6
val MOLD_COSTS = intArrayOf(6000, 12000)
val SHELF_COSTS = intArrayOf(4000, 8000)
const val SHELF_STEP = 2
const val FACES = 3

const val EMPTY = 0
const val FIRST = 1
const val SECOND = 2

/** How a side is after so many ticks on the fire. */
const val RAW = 0
const val GOLDEN = 1
const val BROWN = 2
const val BLACK = 3
fun done(ticks: Int) = if (ticks < READY) RAW else if (ticks < DARK) GOLDEN else if (ticks < BURNT) BROWN else BLACK

/** A mold: what is in it, how long the side underneath has been on the fire, and how long the side now on top was (0 before it is turned). */
class Mold(var stage: Int = EMPTY, var kind: Int = RED, var under: Int = 0, var over: Int = 0)
class Bread(val kind: Int, val dark: Boolean)
/** A guest at a seat of the counter, with a face, and how many breads of each kind they want. */
class Guest(val seat: Int, val who: Int, val wants: IntArray) { val count get() = wants.sum() }
/** What a touch on a mold did. */
enum class Did { NOTHING, POURED, EARLY, TURNED, TAKEN, FULL, TOSSED }

/** How many guests come on a day, and how many breads one of them asks for at most. */
fun guestsOn(day: Int) = (6 + 2 * day).coerceIn(8, 20)
fun mostOn(day: Int) = (1 + (day + 1) / 2).coerceIn(2, 4)

class Stall(saved: String = "", seed: Int = Random.nextInt(1, 1_000_000)) {
    var seed = seed; private set
    var day = 1; private set
    var coins = 0; private set
    val molds = ArrayList<Mold>()
    var shelf = SHELF; private set
    val tray = ArrayList<Bread>()
    val guests = ArrayList<Guest>()
    /** How many guests have come today and how many have been served; ticks until the next one comes. */
    var arrived = 0; private set
    var served = 0; private set
    var wait = 2 * TICKS; private set
    /** Today's breads sold, won earned and breads burnt; and the breads sold on all days. */
    var sold = 0; private set
    var earned = 0; private set
    var burnt = 0; private set
    var ever = 0; private set
    /** The day is over when its last guest has been served: nothing bakes or comes until the next day is begun. */
    val over get() = served >= guestsOn(day)

    init {
        repeat(MOLDS) { molds.add(Mold()) }
        read(saved)
    }

    /** `1;seed;day;coins;shelf;arrived;served;wait;sold;earned;burnt;ever;molds;tray;guests`: taken only if every part of it can be. */
    private fun read(saved: String) {
        val p = saved.split(";"); if (p.size != 15 || p[0] != "1") return
        val n = p.subList(1, 12).map { it.toIntOrNull() ?: return }
        val m = p[12].split(",").map { part -> part.split(".").map { it.toIntOrNull() ?: return }.takeIf { it.size == 4 } ?: return }
        val t = if (p[13].isEmpty()) emptyList() else p[13].chunked(2).map { if (it.length == 2 && it[0] in "01" && it[1] in "gd") Bread(it[0] - '0', it[1] == 'd') else return }
        val g = if (p[14].isEmpty()) emptyList() else p[14].split(",").map { part -> part.split(".").map { it.toIntOrNull() ?: return }.takeIf { it.size == 4 } ?: return }
        val (seed, day, coins, shelf, arrived) = n; val served = n[5]; val wait = n[6]
        if (seed < 1 || day < 1 || coins < 0 || shelf !in SHELF..SHELF + SHELF_STEP * SHELF_COSTS.size || (shelf - SHELF) % SHELF_STEP != 0 || m.size !in MOLDS..MOLDS + MOLD_COSTS.size) return
        if (served !in 0..guestsOn(day) || arrived !in served..guestsOn(day) || arrived - served != g.size || g.size > SEATS || wait !in 0..60 * TICKS || t.size > shelf || n.drop(7).any { it < 0 }) return
        if (m.any { (stage, kind, under, over) -> stage !in EMPTY..SECOND || kind !in KINDS.indices || under !in 0..BURNT || over !in 0..BURNT || (stage == EMPTY && under + over != 0) || (stage == FIRST && over != 0) }) return
        if (g.any { (seat, who, red, cream) -> seat !in 0 until SEATS || who !in 0 until FACES || red < 0 || cream < 0 || red + cream !in 1..4 } || g.map { it[0] }.toSet().size != g.size) return
        this.seed = seed; this.day = day; this.coins = coins; this.shelf = shelf; this.arrived = arrived; this.served = served; this.wait = wait
        sold = n[7]; earned = n[8]; burnt = n[9]; ever = n[10]
        molds.clear(); m.mapTo(molds) { Mold(it[0], it[1], it[2], it[3]) }; tray.addAll(t); g.mapTo(guests) { Guest(it[0], it[1], intArrayOf(it[2], it[3])) }
    }
    val log get() = "1;$seed;$day;$coins;$shelf;$arrived;$served;$wait;$sold;$earned;$burnt;$ever;" + molds.joinToString(",") { "${it.stage}.${it.kind}.${it.under}.${it.over}" } + ";" +
        tray.joinToString("") { "${it.kind}${if (it.dark) 'd' else 'g'}" } + ";" + guests.joinToString(",") { "${it.seat}.${it.who}.${it.wants[RED]}.${it.wants[CREAM]}" }

    /** The won earned on all days: what is there now, and what the molds and the shelf that were bought have cost. */
    val made get() = coins + MOLD_COSTS.take(molds.size - MOLDS).sum() + SHELF_COSTS.take((shelf - SHELF) / SHELF_STEP).sum()
    /** What was done at this stall, in the words of its log: all of it but the seed and what comes by itself as time goes by (who has come, when the next one does, who stands there). Two stalls at which nothing was done are alike in it. */
    val deeds get() = log.split(";").filterIndexed { n, _ -> n != 1 && n != 5 && n != 7 && n != 14 }

    /** The guest who comes `n`th on a day (from 0): always the same for the same stall, day and place in the line. Gives the face, what they want, and the ticks until the one after them. */
    private fun coming(n: Int): Triple<Int, IntArray, Int> {
        val r = Random(seed * 1_000_003L + day * 1009L + n); val wants = IntArray(KINDS.size)
        repeat(1 + r.nextInt(mostOn(day))) { wants[if (day >= CREAM_FROM && r.nextInt(5) < 2) CREAM else RED]++ }
        return Triple(r.nextInt(FACES), wants, (5 + r.nextInt(6)) * TICKS)
    }

    /** A tick goes by: what is in the molds bakes on, and a guest comes when it is their time and a seat is free. */
    fun step() {
        if (over) return
        for (m in molds) if (m.stage != EMPTY && m.under < BURNT) m.under++
        if (wait > 0) wait--
        if (wait == 0 && arrived < guestsOn(day) && guests.size < SEATS) {
            val (who, wants, gap) = coming(arrived)
            guests.add(Guest((0 until SEATS).first { seat -> guests.none { it.seat == seat } }, who, wants)); arrived++; wait = gap
        }
    }

    /** Whether batter of a kind can be poured today. */
    fun pours(kind: Int) = kind == RED || (kind == CREAM && day >= CREAM_FROM)

    /**
     * A touch on a mold. Empty, batter of `kind` is poured. With its first side down, it is turned once that side is done; turned, the bread is taken out onto the shelf once
     * the second side is done, if there is room. Too early, nothing happens. Burnt on either side, it is thrown away.
     */
    fun touch(mold: Int, kind: Int): Did {
        val m = molds.getOrNull(mold) ?: return Did.NOTHING
        if (over) return Did.NOTHING
        if (m.stage == EMPTY) { if (!pours(kind)) return Did.NOTHING; m.stage = FIRST; m.kind = kind; m.under = 0; m.over = 0; return Did.POURED }
        if (done(m.under) == BLACK || done(m.over) == BLACK) { m.stage = EMPTY; m.under = 0; m.over = 0; burnt++; return Did.TOSSED }
        if (done(m.under) == RAW) return Did.EARLY
        if (m.stage == FIRST) { m.stage = SECOND; m.over = m.under; m.under = 0; return Did.TURNED }
        if (tray.size >= shelf) return Did.FULL
        tray.add(Bread(m.kind, done(m.under) == BROWN || done(m.over) == BROWN)); m.stage = EMPTY; m.under = 0; m.over = 0
        return Did.TAKEN
    }

    /** Whether the shelf holds what the guest at a seat wants. */
    fun has(seat: Int): Boolean { val g = guests.firstOrNull { it.seat == seat } ?: return false; return KINDS.indices.all { k -> tray.count { it.kind == k } >= g.wants[k] } }

    /** The guest at a seat is handed what they want, the golden ones first. Gives the won they pay, or 0 if the shelf does not hold it all (then nothing is handed over). */
    fun serve(seat: Int): Int {
        if (over || !has(seat)) return 0
        val g = guests.first { it.seat == seat }; var pay = 0
        for (k in KINDS.indices) repeat(g.wants[k]) {
            val bread = tray.firstOrNull { it.kind == k && !it.dark } ?: tray.first { it.kind == k }
            tray.remove(bread); pay += PRICES[k] - if (bread.dark) LESS else 0
        }
        guests.remove(g); served++; sold += g.count; ever += g.count; earned += pay; coins += pay
        return pay
    }

    /** A bread is taken off the shelf and eaten: room for another. */
    fun eat(place: Int): Boolean { if (over || place !in tray.indices) return false; tray.removeAt(place); return true }

    /** What one more mold costs, or one more stretch of shelf; null when there is no more to have. */
    val moldCost get() = MOLD_COSTS.getOrNull(molds.size - MOLDS)
    val shelfCost get() = SHELF_COSTS.getOrNull((shelf - SHELF) / SHELF_STEP)
    fun buyMold(): Boolean { val cost = moldCost ?: return false; if (coins < cost) return false; coins -= cost; molds.add(Mold()); return true }
    fun buyShelf(): Boolean { val cost = shelfCost ?: return false; if (coins < cost) return false; coins -= cost; shelf += SHELF_STEP; return true }

    /** The next day begins: clean molds, an empty shelf, and the first guest on their way. */
    fun next(): Boolean {
        if (!over) return false
        day++; arrived = 0; served = 0; wait = 2 * TICKS; sold = 0; earned = 0; burnt = 0
        for (m in molds) { m.stage = EMPTY; m.under = 0; m.over = 0 }; tray.clear(); guests.clear()
        return true
    }
}
