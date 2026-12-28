package com.jeiel85.bungeoppang

import com.jeiel85.bungeoppang.core.*
import com.jeiel85.bungeoppang.view.Words
import org.junit.Assert.*
import org.junit.Test

class SaveTest {
    @Test fun `what is written is read again`() {
        val s = Save(); s.earn(900); assertTrue(s.buy(Gear.IRON)); assertTrue(s.buy(Cart.TRICYCLE)); s.met(Guest.CAT); s.met(Guest.CAT); assertFalse("the first run is no record", s.note(900, 2)); assertTrue(s.note(1500, 1)); assertFalse(s.note(1000, 5))
        val r = Save(s.line); assertEquals(s.line, r.line); assertEquals(1500, r.best); assertEquals(5, r.nights); assertEquals(3, r.runs); assertEquals(1, r[Gear.IRON]); assertTrue(r.has(Cart.TRICYCLE)); assertEquals("what is bought is used", Cart.TRICYCLE, r.cart); assertFalse(r.has(Cart.TENT)); assertEquals(2, r.guests[Guest.CAT.ordinal]); assertEquals(900 - Gear.IRON.cost(0) - Cart.TRICYCLE.price, r.coins)
    }
    @Test fun `a line that makes no sense is not believed`() {
        val good = Save().also { it.earn(9); it.note(300, 3) }.line; assertEquals(9, Save(good).coins)
        for (bad in listOf("", "x", "1;2;3", good.replaceFirst("2;", "3;"), good.dropLast(1) + "-1", good + ";1", good.replaceFirst("0,0", "99,0"), good.replace(";9;", ";-9;"), good + ",3", good.replace("1,0,0,0,0,0", "0,0,0,0,0,0"))) { val s = Save(bad); assertEquals(bad, 0, s.coins); assertEquals(bad, 0, s.best); assertEquals(bad, Cart.PLAIN, s.cart) }
    }
    @Test fun `nothing is bought without coins or beyond its limit`() { val s = Save(); assertFalse(s.buy(Gear.LAMP)); assertFalse(s.buy(Cart.PALACE)); s.earn(9_000); var n = 0; while (s.buy(Gear.LAMP)) n++; assertEquals(Gear.LAMP.most, n); assertTrue(s.buy(Cart.PALACE)); val c = s.coins; assertFalse(s.buy(Cart.PALACE)); assertEquals(c, s.coins); s.use(Cart.TENT); assertEquals(Cart.PALACE, s.cart) }
    @Test fun `what is bought makes a difference`() {
        val r = Run(3, IntArray(Gear.entries.size) { 1 }); val p = Run(3); assertTrue(r.dark > p.dark); assertEquals(p.rest + 3f, r.rest, .01f); assertTrue(Rules.coins(5, 9000, 1) > Rules.coins(5, 9000, 0))
        fun wait(q: Run): Float { while (q.places.all { it == null }) q.step(.05f); return q.places.first { it != null }!!.whole }; assertTrue(wait(r) > wait(p))
        for (c in Cart.entries) c.knack?.let { assertEquals(1, Run(3, IntArray(Gear.entries.size), c)[it]) }; assertEquals(9, Run(3, IntArray(Gear.entries.size), Cart.PALACE).moulds.size)
    }
    @Test fun `wiping leaves the beginning`() { val s = Save(); s.earn(999); s.buy(Gear.PURSE); s.buy(Cart.TENT); s.met(Guest.KID); s.note(7, 1); s.wipe(); assertEquals(Save().line, s.line) }
    @Test fun `everything has words of its own`() { for (said in listOf(Filling.entries.map { Words.name(it) }, Guest.entries.map { Words.name(it) }, Guest.entries.map { Words.trait(it) }, Night.entries.map { Words.name(it) }, Night.entries.map { Words.effect(it) }, Knack.entries.map { Words.name(it) }, Knack.entries.map { Words.effect(it) }, Gear.entries.map { Words.name(it) }, Gear.entries.map { Words.effect(it, 1) }, Cart.entries.map { Words.name(it) }, Cart.entries.map { Words.effect(it) })) { assertEquals(said.size, said.toSet().size); assertTrue(said.none { it.isBlank() }) } }
    @Test fun `no ad before the second run is over nor soon after another`() { val b = Breaks(); assertFalse(b.due(1000)); b.finished(); assertFalse(b.due(1000)); b.finished(); assertTrue(b.due(1000)); b.shown(1000); assertFalse(b.due(1179)); assertTrue(b.due(1180)) }
    @Test fun `a run goes on from where its evening began or ended`() {
        var won = 0; var lost = 0
        for (seed in 1..12) {
            val r = Run(seed, IntArray(Gear.entries.size) { seed % 3 }, Cart.entries[seed % Cart.entries.size]); val hand = Baker(if (seed % 3 == 0) Bot.CASUAL else Bot.SKILLED, seed); var seen = ""; var t = 0f
            fun same() { val q = Run.read(r.mark)!!; assertEquals(r.mark, q.mark); assertEquals(r.night, q.night); assertEquals(r.kind, q.kind); assertEquals(r.goal, q.goal); assertEquals(r.score, q.score); assertEquals(r.moulds.size, q.moulds.size); assertEquals(r.side, q.side, 0f); assertEquals(r.coal, q.coal, 0f); assertEquals(if (r.phase == Phase.OPEN) Phase.READY else r.phase, q.phase); for (k in Knack.entries) assertEquals(r[k], q[k]); assertEquals(q.offers(), Run.read(r.mark)!!.offers()) }
            while (r.night < 9 && !r.lost && t < 900f) { if (r.mark != seen) { seen = r.mark; same() }; if (r.phase == Phase.WON) { won++; same(); r.offers().firstOrNull()?.let(r::add); r.next() } else { hand.step(r, .05f); r.step(.05f); t += .05f }; r.events.clear() }
            if (r.lost) { lost++; same(); val q = Run.read(r.mark)!!; q.revive(); assertEquals(Phase.OPEN, q.phase); assertEquals(r.earned, q.earned) }
            // What was read plays on to its end like any other.
            val q = Run.read(Run(seed).mark)!!; val other = Baker(Bot.CASUAL, seed); var s = 0f; while (q.phase == Phase.READY || q.phase == Phase.OPEN) { other.step(q, .05f); q.step(.05f); s += .05f; q.events.clear(); assertTrue(s < 300f) }
        }
        assertTrue("won $won", won > 12); assertTrue("lost $lost", lost > 0)
    }
    @Test fun `a gift at the start is kept too`() { val r = Run(4); val k = r.offers().first(); r.add(k); assertEquals(1, Run.read(r.mark)!![k]) }
    @Test fun `a line of a run that makes no sense is not believed`() {
        val good = Run(7).mark; assertNotNull(Run.read(good)); val p = good.split(";")
        fun with(i: Int, v: String) = p.toMutableList().also { it[i] = v }.joinToString(";")
        for (bad in listOf("", "x", "$good;1", with(0, "2"), with(1, "-4"), with(2, "0"), with(2, "x"), with(3, "77"), with(4, "3"), with(6, "-1"), with(11, "99"), with(12, "0,0"), with(12, p[12].replaceFirst("0", "99")), with(13, p[13].replaceFirst("0", "-1")), with(13, p[13] + ",0"))) assertNull(bad, Run.read(bad))
    }

    @Test fun `goals are counted, paid once, and make room for the next`() {
        val g = Goals(); val all = Goal.entries; assertEquals(all.take(Goals.OPEN), (0 until Goals.OPEN).map { g[it] })
        fun open(s: Sort): Int { while (true) { val i = (0 until Goals.OPEN).firstOrNull { g[it]?.sort == s && g[it]!!.need > 2 }; if (i != null) return i; g.skip((0 until Goals.OPEN).first { g[it] != null }) } }
        val i = open(Sort.ALL); val a = g[i]!!; g.add(a, a.need - 1); assertEquals(a.need - 1, g.far(i)); assertTrue("skipping pays nothing", g.fresh.isEmpty()); g.add(a); assertEquals(listOf(a), g.fresh.toList()); g.add(a, 50); assertEquals("only once", 1, g.fresh.size); assertEquals("stays until the run is over", a, g[i])
        val closed = all.last(); g.top(closed, closed.need); assertFalse("one that is not open does not count", g.has(closed)); g.begin(); assertNotEquals(a, g[i]); assertEquals(0, g.far(i)); assertTrue(g.turn().isEmpty())
        val j = open(Sort.RUN); val b = g[j]!!; g.top(b, 2); g.top(b, 1); assertEquals(2, g.far(j)); g.begin(); assertEquals("anew in every run", 0, g.far(j)); g.fail(b); g.top(b, b.need); assertFalse("given away in this run", g.has(b)); assertEquals(-1, Goals(g.line).far(j)); g.begin(); g.top(b, b.need); assertTrue(g.has(b))
        val k = open(Sort.ONCE); val c = g[k]!!; g.top(c, c.need - 1); g.begin(); assertEquals("the most at a time stays", c.need - 1, g.far(k))
    }
    @Test fun `goals are kept, and a line of them that makes no sense is not believed`() {
        val g = Goals(); val a = g[0]!!; val b = g[1]!!; g.top(a, a.need - 1); g.top(b, b.need); val again = Goals(g.line); assertEquals(g.line, again.line); assertTrue(again.has(b)); assertEquals(a.need - 1, again.far(0)); assertEquals(1, again.finished)
        val none = Goals().line; val p = g.line.split(";"); for (bad in listOf("", "x", "2;" + p.drop(1).joinToString(";"), g.line + ";1", "1;1,1;${p[2]};${p[3]}", "1;${p[1]};0,0,1;${p[3]}", "1;${p[1]};0,1,99;${p[3]}", "1;${p[1]};${p[2]};0,-2,0", "1;${p[1]};${p[2]};0,0")) assertEquals("read: $bad", none, Goals(bad).line)
        val more = Goals("1;${p[1]};${p[2]};999999,${p[3].split(",").drop(1).joinToString(",")}"); assertEquals("asked for less than it was", a.need - 1, more.far(0)); assertFalse(more.has(a))
        while (!g.all) g.skip((0 until Goals.OPEN).first { g[it] != null }); val end = Goals(g.line); assertTrue(end.all); assertNull(end[0]); assertEquals(Goal.entries.size, end.finished); end.begin(); assertNull(end[0]); g.wipe(); assertEquals(none, g.line)
        assertEquals("each has words of its own", Goal.entries.size, Goal.entries.map(Words::goal).toSet().size)
    }

    @Test fun `the first goals come at once, the last ones only to who has learned to play`() {
        val new = (1..3).toList().parallelStream().map { w -> ArrayList<Int>().also { career(Bot.CASUAL, w, 4) { _, g, _ -> it += g.finished } } }.toList(); assertTrue("something in the first run: $new", new.all { it[0] >= 1 }); assertTrue("$new", new.sumOf { it.last() } >= 12); assertTrue("not all at once $new", new.all { it.last() < Goal.entries.size / 2 })
    }

    @Test fun `every kind of evening comes when it may, and does what it says`() {
        val met = HashSet<Night>(); for (seed in 1..80) { val r = Run(seed); while (r.night < 11) { r.next(); assertTrue("${r.kind} on evening ${r.night}", r.kind.from <= r.night); if (r.night % 2 == 0) assertEquals(Night.PLAIN, r.kind); met += r.kind } }; assertEquals(Night.entries.toSet(), met)
        fun on(k: Night): Run { for (seed in 1..999) { val r = Run(seed); r.skip(7); if (r.kind == k) return r }; error("none") }
        fun bake(r: Run): Int { while (r.phase == Phase.READY) r.step(.05f); r.touch(0); var t = 0f; while (t < r.side + .1f) { r.step(.01f); t += .01f }; r.touch(0); return r.chain }
        assertEquals(1, bake(on(Night.SCHOOL))); assertEquals("counts for two", 2, bake(on(Night.FEVER)))
    }
}
