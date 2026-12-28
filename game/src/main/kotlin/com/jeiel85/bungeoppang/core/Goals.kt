package com.jeiel85.bungeoppang.core

import kotlin.math.max
import kotlin.math.min

/** How a goal is counted: over all runs, anew in every run, or as the most there was at a time. */
enum class Sort { ALL, RUN, ONCE }

/** Things to try, the easy ones first. Later ones ask for what one would not do by oneself. */
enum class Goal(val sort: Sort, val need: Int, val pay: Int) {
    /** Fish golden on both sides. */ GOLD_10(Sort.ALL, 10, 30), /** Guests who got all they wanted. */ SERVE_5(Sort.ALL, 5, 30), /** Golden sides in a row. */ CHAIN_10(Sort.ONCE, 10, 30),
    /** Evenings on which enough was earned. */ NIGHT_1(Sort.RUN, 1, 30), CREAM_10(Sort.ALL, 10, 30), /** From one guest. */ PAID_80(Sort.ONCE, 80, 40),
    CHAIN_15(Sort.ONCE, 15, 40), /** Children. */ KID_4(Sort.ALL, 4, 40), NIGHT_3(Sort.RUN, 3, 50),
    /** More for being quick. */ QUICK_10(Sort.ALL, 10, 50), /** Cats chased off. */ CAT_4(Sort.ALL, 4, 50), SCORE_1500(Sort.RUN, 1500, 50),
    /** Evenings on which nobody left with empty hands. */ CLEAN_1(Sort.ALL, 1, 60), /** Riders, who hardly wait. */ RIDER_5(Sort.ALL, 5, 60), CHAIN_25(Sort.ONCE, 25, 60),
    NIGHT_5(Sort.RUN, 5, 70), PAID_250(Sort.ONCE, 250, 70), /** Evenings with something special about them. */ SPECIAL_5(Sort.ALL, 5, 70),
    /** Critics. */ CRITIC_4(Sort.ALL, 4, 80), SERVE_50(Sort.RUN, 50, 80), PIZZA_20(Sort.ALL, 20, 80), GOLD_400(Sort.ALL, 400, 90),
    CHAIN_60(Sort.ONCE, 60, 90), /** Carts. */ CARTS_3(Sort.ONCE, 3, 90), NIGHT_8(Sort.RUN, 8, 100), /** Every guest there is. */ MET_8(Sort.ONCE, GUESTS, 100),
    /** Twice what was asked for. */ TWICE_1(Sort.ALL, 1, 110), CLEAN_3(Sort.RUN, 3, 120), NIGHT_11(Sort.RUN, 11, 150), CHAIN_100(Sort.ONCE, 100, 180)
}

/** Three goals at a time. What is done stays in its place until the next run begins (or `turn`). It is written as one line: `1;done (0 or 1),…;the open ones (-1: none left);how far each is (-1: no more in this run)`. */
class Goals(line: String = "") {
    private val done = IntArray(Goal.entries.size)
    private val open = IntArray(OPEN) { it }
    private val count = IntArray(OPEN)
    /** Done since this was last looked at. */
    val fresh = ArrayDeque<Goal>()

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, within: IntRange) = s.split(",").map { it.toIntOrNull() ?: -9 }.takeIf { it.size == n && it.all { v -> v in within } }
        if (p.size == 4 && p[0] == "1") {
            val d = numbers(p[1], done.size, 0..1); val o = numbers(p[2], OPEN, -1 until done.size); val c = numbers(p[3], OPEN, -1..Int.MAX_VALUE)
            // (All or nothing: a line that makes no sense is not half believed.)
            if (d != null && o != null && c != null && o.filter { it >= 0 }.let { it.toSet().size == it.size }) { d.forEachIndexed { i, v -> done[i] = v }; o.forEachIndexed { i, v -> open[i] = v }; 
                // (What is asked for may have been more when this was written: one that is still open is never further than just before its end.)
                c.forEachIndexed { i, v -> count[i] = if (o[i] >= 0 && d[o[i]] == 0) min(v, Goal.entries[o[i]].need - 1) else v }; if (o.any { it < 0 }) turn() }
        }
    }
    val line get() = "1;${done.joinToString(",")};${open.joinToString(",")};${count.joinToString(",")}"
    operator fun get(slot: Int): Goal? = open[slot].takeIf { it >= 0 }?.let { Goal.entries[it] }
    /** How far the one in this place is; -1: no more in this run. */
    fun far(slot: Int) = count[slot]
    fun has(g: Goal) = done[g.ordinal] == 1
    val finished get() = done.sum()
    val all get() = finished == done.size

    private fun set(g: Goal, to: (Int) -> Int) {
        val i = open.indexOf(g.ordinal); if (i < 0 || has(g) || count[i] < 0) return
        count[i] = to(count[i]).coerceAtMost(g.need); if (count[i] >= g.need) { done[g.ordinal] = 1; fresh += g }
    }
    fun add(g: Goal, n: Int = 1) = set(g) { it + n }
    fun top(g: Goal, n: Int) = set(g) { max(it, n) }
    /** It cannot be done in this run any more. */
    fun fail(g: Goal) { val i = open.indexOf(g.ordinal); if (i >= 0 && !has(g)) count[i] = -1 }
    /** A run begins. */
    fun begin() { turn(); for (i in open.indices) if (this[i]?.sort == Sort.RUN) count[i] = 0 }
    /** The next ones take the place of those that are done. Says which places changed. */
    fun turn(): List<Int> = open.indices.filter { i -> open[i] < 0 || done[open[i]] == 1 }.filter { i -> val was = open[i]; open[i] = done.indices.firstOrNull { done[it] == 0 && it !in open } ?: -1; count[i] = 0; open[i] != was }
    /** Lets one be, without its coins. */
    fun skip(slot: Int) { val g = this[slot] ?: return; done[g.ordinal] = 1; turn() }
    fun wipe() { done.fill(0); count.fill(0); for (i in open.indices) open[i] = i; fresh.clear() }
    companion object { const val OPEN = 3 }
}

private const val GUESTS = 8

/** Looks on while a run goes on, and counts what the goals ask for. `met`: how many guests are in the book. */
class Watch(private val goals: Goals, private val run: Run, private val met: () -> Int) {
    private var left = false
    fun see(e: Event) {
        when (e) {
            is Event.Opened -> left = false
            is Event.Turned -> chain(e.chain)
            is Event.Taken -> { chain(e.chain); if (e.bake == Bake.GOLDEN) { goals.add(Goal.GOLD_10); goals.add(Goal.GOLD_400) }; if (e.filling == Filling.CREAM) goals.add(Goal.CREAM_10); if (e.filling == Filling.PIZZA) goals.add(Goal.PIZZA_20) }
            is Event.Paid -> {
                goals.add(Goal.SERVE_5); goals.top(Goal.SERVE_50, run.served); goals.top(Goal.PAID_80, e.coins + e.tip); goals.top(Goal.PAID_250, e.coins + e.tip); goals.top(Goal.SCORE_1500, run.score); if (e.tip > e.coins / 3) goals.add(Goal.QUICK_10); goals.top(Goal.MET_8, met())
                when (e.guest) { Guest.KID -> goals.add(Goal.KID_4); Guest.RIDER -> goals.add(Goal.RIDER_5); Guest.CRITIC -> goals.add(Goal.CRITIC_4); else -> Unit }
            }
            is Event.Chased -> { goals.add(Goal.CAT_4); goals.top(Goal.MET_8, met()) }
            is Event.Left -> if (e.guest != Guest.CAT) left = true
            is Event.Won -> {
                for (g in listOf(Goal.NIGHT_1, Goal.NIGHT_3, Goal.NIGHT_5, Goal.NIGHT_8, Goal.NIGHT_11)) goals.top(g, run.night); if (!left) { goals.add(Goal.CLEAN_1); goals.add(Goal.CLEAN_3) }; if (run.kind != Night.PLAIN) goals.add(Goal.SPECIAL_5); if (run.earned >= run.goal * 2) goals.add(Goal.TWICE_1)
            }
            else -> Unit
        }
    }
    private fun chain(n: Int) { for (g in listOf(Goal.CHAIN_10, Goal.CHAIN_15, Goal.CHAIN_25, Goal.CHAIN_60, Goal.CHAIN_100)) goals.top(g, n) }
}
