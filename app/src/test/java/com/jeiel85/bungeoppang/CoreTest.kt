package com.jeiel85.bungeoppang

import com.jeiel85.bungeoppang.core.*
import com.jeiel85.bungeoppang.ui.Books
import com.jeiel85.bungeoppang.ui.Kept
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    private fun Stall.wait(ticks: Int) = repeat(ticks) { step() }
    /** Bakes one bread in a mold from empty, each side for so many ticks, and takes it out. */
    private fun Stall.bake(mold: Int, kind: Int = RED, first: Int = READY, second: Int = READY): Did {
        assertEquals(Did.POURED, touch(mold, kind)); wait(first); assertEquals(Did.TURNED, touch(mold, kind)); wait(second); return touch(mold, kind)
    }
    /** A stall on a given day with money, made by writing it down the way the stall does. */
    private fun on(day: Int, coins: Int = 0, seed: Int = 7) = Stall("1;$seed;$day;$coins;$SHELF;0;0;${2 * TICKS};0;0;0;0;" + List(MOLDS) { "0.0.0.0" }.joinToString(",") + ";;", 1)

    @Test fun `a new stall`() {
        val s = Stall(seed = 7)
        assertEquals(1, s.day); assertEquals(0, s.coins); assertEquals(MOLDS, s.molds.size); assertTrue(s.molds.all { it.stage == EMPTY }); assertEquals(SHELF, s.shelf); assertTrue(s.tray.isEmpty() && s.guests.isEmpty()); assertFalse(s.over)
        assertEquals(6000, s.moldCost); assertEquals(4000, s.shelfCost); assertTrue(s.pours(RED)); assertFalse(s.pours(CREAM))
        assertEquals(0, done(0)); assertEquals(RAW, done(READY - 1)); assertEquals(GOLDEN, done(READY)); assertEquals(GOLDEN, done(DARK - 1)); assertEquals(BROWN, done(DARK)); assertEquals(BROWN, done(BURNT - 1)); assertEquals(BLACK, done(BURNT))
        // Days grow: more guests, larger orders, up to a most.
        assertEquals(listOf(8, 10, 12, 14, 16, 18, 20, 20, 20), (1..9).map { guestsOn(it) }); assertEquals(listOf(2, 2, 3, 3, 4, 4, 4), (1..7).map { mostOn(it) })
    }

    @Test fun `a bread is poured, turned when the side underneath is done, and taken out when the other is`() {
        val s = Stall(seed = 7)
        assertEquals(Did.POURED, s.touch(0, RED)); assertEquals(FIRST, s.molds[0].stage)
        // Too early, a touch does nothing, however often.
        s.wait(READY - 1); assertEquals(Did.EARLY, s.touch(0, RED)); assertEquals(FIRST, s.molds[0].stage); assertEquals(READY - 1, s.molds[0].under)
        s.wait(1); assertEquals(Did.TURNED, s.touch(0, RED)); assertEquals(SECOND, s.molds[0].stage); assertEquals(READY, s.molds[0].over); assertEquals(0, s.molds[0].under)
        s.wait(READY - 1); assertEquals(Did.EARLY, s.touch(0, RED)); s.wait(1); assertEquals(Did.TAKEN, s.touch(0, RED))
        assertEquals(EMPTY, s.molds[0].stage); assertEquals(1, s.tray.size); assertEquals(RED, s.tray[0].kind); assertFalse(s.tray[0].dark); assertEquals(0, s.burnt)
        // Molds bake side by side, each by its own time; an empty one does not.
        s.touch(1, RED); s.wait(20); s.touch(2, RED); s.wait(40); assertEquals(60, s.molds[1].under); assertEquals(40, s.molds[2].under); assertEquals(0, s.molds[0].under); assertEquals(0, s.molds[3].under)
        assertEquals(Did.TURNED, s.touch(1, RED)); assertEquals(Did.EARLY, s.touch(2, RED))
        // A mold there is not, and cream before its day.
        assertEquals(Did.NOTHING, s.touch(MOLDS, RED)); assertEquals(Did.NOTHING, s.touch(-1, RED)); assertEquals(Did.NOTHING, s.touch(3, CREAM)); assertEquals(EMPTY, s.molds[3].stage)
    }

    @Test fun `left too long a side goes dark and then burns`() {
        // Dark on the first side or on the second: a dark bread. It still goes onto the shelf.
        for ((first, second) in listOf(DARK to READY, READY to DARK, BURNT - 1 to BURNT - 1, DARK to DARK - 1)) { val s = Stall(seed = 7); assertEquals(Did.TAKEN, s.bake(0, first = first, second = second)); assertTrue("$first $second", s.tray[0].dark) }
        for ((first, second) in listOf(DARK - 1 to DARK - 1, READY to READY)) { val s = Stall(seed = 7); s.bake(0, first = first, second = second); assertFalse(s.tray[0].dark) }
        // Burnt on the first side: the touch throws it away instead of turning it. Burnt on the second: thrown away instead of taken.
        val s = Stall(seed = 7); s.touch(0, RED); s.wait(BURNT); assertEquals(Did.TOSSED, s.touch(0, RED)); assertEquals(EMPTY, s.molds[0].stage); assertEquals(1, s.burnt); assertTrue(s.tray.isEmpty())
        s.touch(0, RED); s.wait(READY); s.touch(0, RED); s.wait(BURNT + 300); assertEquals(BURNT, s.molds[0].under); assertEquals(Did.TOSSED, s.touch(0, RED)); assertEquals(2, s.burnt); assertTrue(s.tray.isEmpty())
        // The mold is clean again.
        assertEquals(Did.TAKEN, s.bake(0)); assertFalse(s.tray[0].dark)
    }

    @Test fun `the shelf has only so much room, and a bread can be eaten to make some`() {
        val s = Stall(seed = 7)
        // (Guests come meanwhile and are not served: they only wait.)
        repeat(SHELF) { assertEquals(Did.TAKEN, s.bake(it % MOLDS)) }; assertEquals(SHELF, s.tray.size)
        assertEquals(Did.POURED, s.touch(0, RED)); s.wait(READY); s.touch(0, RED); s.wait(READY); assertEquals(Did.FULL, s.touch(0, RED)); assertEquals(SECOND, s.molds[0].stage); assertEquals(SHELF, s.tray.size)
        assertFalse(s.eat(SHELF)); assertFalse(s.eat(-1)); assertTrue(s.eat(2)); assertEquals(SHELF - 1, s.tray.size); assertEquals(Did.TAKEN, s.touch(0, RED)); assertEquals(SHELF, s.tray.size)
    }

    @Test fun `guests come one after another, wait at the counter, and pay for what they are handed`() {
        val s = Stall(seed = 7); assertTrue(s.guests.isEmpty()); s.wait(2 * TICKS - 1); assertTrue(s.guests.isEmpty()); s.wait(1); assertEquals(1, s.guests.size)
        val first = s.guests[0]; assertEquals(0, first.seat); assertTrue(first.who in 0 until FACES); assertTrue(first.count in 1..2); assertEquals(0, first.wants[CREAM])
        // Nobody is served: the counter fills to its seats and no further, and they wait as long as it takes.
        s.wait(60 * TICKS); assertEquals(SEATS, s.guests.size); assertEquals(setOf(0, 1, 2), s.guests.map { it.seat }.toSet()); assertEquals(SEATS, s.arrived); s.wait(600 * TICKS); assertEquals(SEATS, s.guests.size)
        // Nothing on the shelf: nothing is handed over.
        assertFalse(s.has(0)); assertEquals(0, s.serve(0)); assertEquals(SEATS, s.guests.size); assertEquals(0, s.serve(5))
        while (s.tray.size < first.count) s.bake(s.tray.size % MOLDS)
        assertTrue(s.has(0)); assertEquals(PRICES[RED] * first.count, s.serve(0)); assertEquals(PRICES[RED] * first.count, s.coins); assertEquals(first.count, s.sold); assertEquals(1, s.served); assertTrue(s.tray.isEmpty())
        // Their seat is free, and the next guest, who has been due for a long time, takes it at once.
        assertEquals(2, s.guests.size); s.wait(1); assertEquals(3, s.guests.size); assertEquals(0, s.guests.last().seat); assertEquals(4, s.arrived)
    }

    @Test fun `the same stall has the same guests, and another has others`() {
        // A day walked by serving everyone from a shelf filled by writing it down (this test is about who comes, not about baking), collecting what they wanted.
        fun day(seed: Int, day: Int): List<String> { var s = on(day, seed = seed); val seen = ArrayList<String>(); var ticks = 0
            while (!s.over) { assertTrue(ticks++ < 100000); s.step()
                s.guests.firstOrNull()?.let { g -> seen.add("${g.who}:${g.wants.toList()}"); s = Stall(s.log.split(";").toMutableList().also { it[13] = "0g".repeat(g.wants[RED]) + "1g".repeat(g.wants[CREAM]) }.joinToString(";"), 1); assertTrue(s.serve(g.seat) > 0) } }
            return seen }
        for (d in listOf(1, 3, 6)) { val a = day(7, d); assertEquals(guestsOn(d), a.size); assertEquals(a, day(7, d)); assertNotEquals(a, day(8, d)) }
        assertNotEquals(day(7, 1), day(7, 2).take(guestsOn(1)))
        // What they ask for is within the day's bounds; cream only from its day on, and then some of both over the days.
        val wants = (1..8).associateWith { d -> (1..30).flatMap { seed -> day(seed, d) } }
        for ((d, all) in wants) { val sizes = all.map { it.substringAfter(":").removeSurrounding("[", "]").split(", ").sumOf { n -> n.toInt() } }
            assertTrue("day $d", sizes.all { it in 1..mostOn(d) }); assertEquals(mostOn(d), sizes.max()); assertEquals(1, sizes.min())
            val cream = all.count { !it.endsWith(", 0]") }; if (d < CREAM_FROM) assertEquals(0, cream) else assertTrue("day $d: $cream of ${all.size}", cream in all.size / 5..all.size * 4 / 5) }
        assertEquals((0 until FACES).toSet(), wants.getValue(1).map { it.substringBefore(":").toInt() }.toSet())
    }

    @Test fun `golden breads are handed over first, and a dark one sells for less`() {
        val s = on(3); s.wait(2 * TICKS); val g = s.guests[0]
        // A shelf with a dark red, golden reds, a dark cream and a golden cream, written down.
        fun with(tray: String) = Stall(s.log.split(";").toMutableList().also { it[13] = tray }.joinToString(";"), 1)
        // Three golden reds and a dark one, a golden cream and a dark one: the golden ones go first, and a dark one only when the golden ones of its kind are gone.
        val golden = intArrayOf(3, 1); val a = with("0d0g0g0g1d1g"); assertEquals(SHELF, a.tray.size); assertTrue(a.has(g.seat)); val pay = a.serve(g.seat)
        val darks = KINDS.indices.sumOf { k -> (g.wants[k] - golden[k]).coerceAtLeast(0) }
        assertEquals(g.wants[RED] * PRICES[RED] + g.wants[CREAM] * PRICES[CREAM] - darks * LESS, pay); assertEquals(SHELF - g.count, a.tray.size); assertEquals(2 - darks, a.tray.count { it.dark }); assertEquals(pay, a.coins); assertEquals(pay, a.earned)
        // Only dark ones: they are handed over, each for LESS less.
        val b = with("0d0d0d1d1d1d"); assertEquals(g.wants[RED] * PRICES[RED] + g.wants[CREAM] * PRICES[CREAM] - LESS * g.count, b.serve(g.seat))
        // Enough breads but not of the kind that is wanted: nothing is handed over.
        val wrong = if (g.wants[RED] > 0) "1g1g1g1g" else "0g0g0g0g"; val c = with(wrong); assertFalse(c.has(g.seat)); assertEquals(0, c.serve(g.seat)); assertEquals(4, c.tray.size); assertEquals(1, c.guests.size)
    }

    @Test fun `a day is over when its last guest is served, and the next begins clean`() {
        val s = Stall(seed = 7); var ticks = 0
        // Played the plain way: every mold kept baking red, everyone served as soon as the shelf holds their order.
        while (!s.over) {
            assertTrue("a day can be played to its end", ticks++ < 3000 * TICKS); s.step()
            for (g in s.guests.toList()) s.serve(g.seat)
            for (i in s.molds.indices) s.touch(i, RED)
        }
        assertEquals(guestsOn(1), s.served); assertEquals(guestsOn(1), s.arrived); assertTrue(s.guests.isEmpty()); assertTrue(s.sold >= guestsOn(1)); assertEquals(s.sold * PRICES[RED], s.earned); assertEquals(s.earned, s.coins); assertEquals(0, s.burnt)
        // Guests come five to ten seconds apart, the first after two: served at once, the day lasts as long as they take to come.
        assertTrue("${ticks / TICKS} s", ticks in (2 + (guestsOn(1) - 1) * 5) * TICKS..(3 + (guestsOn(1) - 1) * 10 + 15) * TICKS)
        // Over: nothing bakes, nobody comes, nothing can be touched, until the next day is begun.
        val log = s.log; s.wait(500); assertEquals(Did.NOTHING, s.touch(0, RED)); assertEquals(0, s.serve(0)); assertFalse(s.eat(0)); assertEquals(log, s.log)
        val sold = s.sold; val coins = s.coins; assertTrue(s.next()); assertFalse(s.next())
        assertEquals(2, s.day); assertEquals(coins, s.coins); assertEquals(sold, s.ever); assertEquals(0, s.sold); assertEquals(0, s.earned); assertEquals(0, s.served); assertEquals(0, s.arrived)
        assertTrue(s.tray.isEmpty() && s.guests.isEmpty() && s.molds.all { it.stage == EMPTY }); assertFalse(s.over); s.wait(2 * TICKS); assertEquals(1, s.guests.size)
        assertFalse(Stall(seed = 7).next())
    }

    @Test fun `every later day can be played to its end too, cream and all`() {
        for (day in listOf(3, 5, 9)) for (seed in 1..5) {
            val s = on(day, seed = seed); var ticks = 0
            while (!s.over) {
                assertTrue("day $day, stall $seed", ticks++ < 6000 * TICKS); s.step()
                for (g in s.guests.toList()) s.serve(g.seat)
                // Bake what the guests at the counter still lack; a bread nobody wants is eaten when the shelf is full.
                val lack = IntArray(KINDS.size); for (g in s.guests) for (k in KINDS.indices) lack[k] += g.wants[k]
                for (b in s.tray) lack[b.kind]--; for (m in s.molds) if (m.stage != EMPTY) lack[m.kind]--
                for (i in s.molds.indices) { val kind = if (lack[CREAM] > 0) CREAM else RED; if (s.touch(i, kind) == Did.POURED) lack[kind]-- }
                if (s.tray.size == s.shelf && s.guests.none { s.has(it.seat) }) s.eat(0)
            }
            assertEquals(guestsOn(day), s.served); assertTrue(s.coins > 0)
        }
    }

    @Test fun `money buys more molds and a longer shelf, as far as they go`() {
        val poor = on(2, coins = 3999); assertFalse(poor.buyShelf()); assertFalse(poor.buyMold()); assertEquals(3999, poor.coins)
        val s = on(2, coins = 30000); assertTrue(s.buyShelf()); assertEquals(SHELF + 2, s.shelf); assertEquals(26000, s.coins); assertEquals(8000, s.shelfCost)
        assertTrue(s.buyShelf()); assertEquals(SHELF + 4, s.shelf); assertEquals(18000, s.coins); assertNull(s.shelfCost); assertFalse(s.buyShelf()); assertEquals(18000, s.coins)
        assertTrue(s.buyMold()); assertEquals(MOLDS + 1, s.molds.size); assertEquals(12000, s.coins); assertEquals(12000, s.moldCost); assertTrue(s.buyMold()); assertEquals(MOLDS + 2, s.molds.size); assertEquals(0, s.coins); assertNull(s.moldCost); assertFalse(s.buyMold())
        // The new molds bake like the others, and the longer shelf holds more.
        assertEquals(Did.TAKEN, s.bake(MOLDS + 1)); repeat(SHELF + 3) { s.bake(it % s.molds.size) }; assertEquals(SHELF + 4, s.tray.size)
        val back = Stall(s.log, 1); assertEquals(s.log, back.log); assertEquals(MOLDS + 2, back.molds.size); assertEquals(SHELF + 4, back.shelf)
    }

    @Test fun `the stall is written down and read back as it was, and nonsense is a new stall`() {
        val s = on(4, coins = 5000); s.wait(2 * TICKS); s.touch(0, RED); s.wait(70); s.touch(0, RED); s.touch(1, CREAM); s.wait(60); s.touch(0, RED); s.touch(2, RED); s.wait(15)
        assertEquals(1, s.tray.size); assertTrue(s.guests.isNotEmpty()); assertTrue(s.molds.any { it.stage == FIRST })
        val back = Stall(s.log, 1); assertEquals(s.log, back.log); assertEquals(4, back.day); assertEquals(5000, back.coins); assertEquals(s.seed, back.seed)
        // Both go on the same way.
        repeat(400) { s.step(); back.step(); if (it == 100) { s.touch(1, CREAM); back.touch(1, CREAM) } }; assertEquals(s.log, back.log)
        val fresh = Stall("", 5).log; assertEquals("1;5;1;0;$SHELF;0;0;${2 * TICKS};0;0;0;0;0.0.0.0,0.0.0.0,0.0.0.0,0.0.0.0;;", fresh)
        val good = s.log.split(";")
        fun bad(at: Int, part: String) = good.toMutableList().also { it[at] = part }.joinToString(";")
        for (wrong in listOf("", "x", "2;" + s.log.drop(2), s.log + ";1", s.log.dropLast(1).substringBeforeLast(";"), bad(1, "0"), bad(2, "0"), bad(3, "-5"), bad(4, "7"), bad(4, "12"), bad(5, "99"), bad(6, "99"), bad(7, "-1"), bad(11, "-1"),
            bad(12, "0.0.0.0"), bad(12, List(7) { "0.0.0.0" }.joinToString(",")), bad(12, "3.0.0.0,0.0.0.0,0.0.0.0,0.0.0.0"), bad(12, "1.2.0.0,0.0.0.0,0.0.0.0,0.0.0.0"), bad(12, "1.0.999.0,0.0.0.0,0.0.0.0,0.0.0.0"), bad(12, "0.0.5.0,0.0.0.0,0.0.0.0,0.0.0.0"),
            bad(12, "1.0.5.5,0.0.0.0,0.0.0.0,0.0.0.0"), bad(12, "1.0.5,0.0.0.0,0.0.0.0,0.0.0.0"), bad(13, "0x"), bad(13, "2g"), bad(13, "0"), bad(13, "0g".repeat(SHELF + 1)), bad(14, "0.0.1"), bad(14, "5.0.1.0"), bad(14, "0.9.1.0"), bad(14, "0.0.0.0"), bad(14, "0.0.3.3"),
            bad(14, "0.0.1.0,0.1.1.0"), bad(14, "")))
            assertEquals(wrong, fresh, Stall(wrong, 5).log)
    }

    @Test fun `a full-screen ad waits for two days to be over, and for two and a half minutes after the last one`() {
        val b = Breaks(); assertFalse(b.due(0)); b.finished(); assertFalse(b.due(500)); b.finished(); assertTrue(b.due(500)); b.shown(500); b.finished()
        assertFalse(b.due(501)); assertFalse(b.due(649)); assertTrue(b.due(650))
    }

    @Test fun `what was earned on all days is known from the money and what was bought with it`() {
        val s = on(2, coins = 30000); assertEquals(30000, s.made); s.buyShelf(); assertEquals(30000, s.made); s.buyMold(); s.buyShelf(); s.buyMold(); assertEquals(0, s.coins); assertEquals(30000, s.made)
        // A guest pays: it is more by that. The next day it is as much.
        val t = Stall(LAST, 1); assertEquals(6300, t.made); val pay = t.serve(1); assertEquals(1400, pay); assertEquals(7700, t.made); assertTrue(t.over); t.next(); assertEquals(7700, t.made)
        assertEquals(7700, Stall(t.log, 1).made)
    }

    @Test fun `a stall can be gone on with once something was done in it, not because time went by`() {
        val k = Kept(); assertFalse(k.under); assertNull(k.books)
        // Guests came and nobody did anything: that is a stall at its beginning still.
        k.stall.wait(40 * TICKS); assertEquals(SEATS, k.stall.guests.size); assertFalse(k.under)
        k.stall.touch(0, RED); assertTrue(k.under); k.stall.wait(BURNT); k.stall.touch(0, RED); assertTrue("a burnt bread is something that was done", k.under)
        assertEquals(Books(1, false, 0, 0, 0, MOLDS, SHELF), k.books)
        // One that was sold from, on its first day and on a later one, and one whose day is over: what was sold can still be spent, so it is not lost either.
        val last = Kept(LAST); assertTrue(last.under); last.stall.serve(1); assertTrue(last.stall.over); assertTrue(last.under); assertEquals(Books(1, true, 11, 7700, 7700, MOLDS, SHELF), last.books)
        last.stall.buyShelf(); last.stall.next(); assertTrue(last.under); assertEquals(Books(2, false, 11, 7700, 3700, MOLDS, SHELF + SHELF_STEP), last.books)
    }

    @Test fun `a new stall takes the place of the old one, and is written down`() {
        var log = "?"; val k = Kept(LAST) { log = it }; k.save(); assertEquals(LAST, log)
        k.counting(); assertEquals(3, k.count); assertTrue(k.left > 0f)
        k.fresh(); assertFalse(k.under); assertNull(k.books); assertEquals(0, k.count); assertEquals(0f, k.left); assertEquals(k.stall.log, log); assertFalse(Kept(log).under); assertEquals(1, k.stall.day); assertEquals(0, k.stall.coins); assertEquals(0, k.stall.ever)
        // Begun in a state of its own (tools/play.py): that is its beginning, and what comes after it is what was done.
        val own = Kept(from = LAST); assertFalse(own.under); own.stall.wait(100); assertFalse(own.under); own.stall.serve(1); assertTrue(own.under); own.fresh(); assertFalse(own.under); assertEquals(LAST, own.stall.log)
        // A day that is over has nothing on the fire: nothing is counted.
        val over = Kept(LAST); over.stall.serve(1); over.counting(); assertEquals(0, over.count)
    }

    @Test fun `a stall written down by the first version is read as it was`() {
        // (Written by 0.1.0: the fifth day, six molds, a long shelf, cream.)
        val old = "1;7;5;15800;10;9;6;30;14;10600;1;80;2.1.70.80,1.0.130.0,2.0.170.70,1.1.40.0,0.0.0.0,2.1.20.125;0g1g0d1g0g;0.2.2.1,1.0.1.2,2.1.3.0"
        val k = Kept(old); assertEquals(old, k.stall.log); assertTrue(k.under); assertEquals(Books(5, false, 80, 15800 + 6000 + 12000 + 4000 + 8000, 15800, 6, 10), k.books)
    }

    /** The first day, one guest from its end: they stand at the second seat and want the two breads that lie on the shelf. */
    private val LAST = "1;7;1;6300;$SHELF;8;7;0;9;6300;0;9;0.0.0.0,0.0.0.0,0.0.0.0,0.0.0.0;0g0g;1.1.2.0"
}
