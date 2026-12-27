package com.jeiel85.bungeoppang

import com.jeiel85.bungeoppang.core.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    /** How many evenings each of three hands gets through: care and planning help, and the first evening is nearly always won. */
    @Test fun balance() {
        val won = Bot.entries.associateWith { b ->
            val all = (1..40).map { play(b, it) }.sortedBy { it.nights }; val n = all.size
            println("bal $b nights ${all[n / 4].nights}/${all[n / 2].nights}/${all[n * 3 / 4].nights} minutes %.1f by night ".format(all.map { it.time }.average() / 60) + (0 until (all.maxOf { it.each.size })).joinToString(" ") { d -> val m = all.mapNotNull { it.each.getOrNull(d) }.sorted(); if (m.isEmpty()) "-" else "${d + 1}:%.1f(${m.size})".format(m[m.size / 2]) } + " score ${all.map { it.score }.sorted()[n / 2]} chain ${all.map { it.chain }.sorted()[n / 2]} golden %.2f served ${all.sumOf { it.served } / n}".format(all.map { it.golden }.average()))
            all[n / 2].nights
        }
        assertTrue("$won", won[Bot.MASH]!! <= 1 && won[Bot.CASUAL]!! in 3..7 && won[Bot.SKILLED]!! in 9..18)
    }
    /** An evening that is open. At the counter stand people who want what is not baked yet, for ever: nobody else can come. */
    private fun open(night: Int = 1, vararg learned: Knack): Run { val r = Run(4); for (k in learned) r.add(k); r.skip(night); while (r.phase != Phase.OPEN) r.step(.1f); for (k in r.places.indices) r.places[k] = Buyer(Guest.CLERK, 9999f).also { it.wants += Filling.PIZZA }; r.events.clear(); return r }
    private fun Run.pass(s: Float) { var t = 0f; while (t < s - .001f) { step(.05f); t += .05f } }
    private fun Run.bake(i: Int, first: Float = side + .3f, second: Float = side + .3f) { touch(i); pass(first); touch(i); pass(second); touch(i) }

    @Test fun `a fish is poured, turned and taken out`() { val r = open(); assertTrue(r.touch(0)); assertEquals(Filling.BEAN, r.moulds[0].filling); assertFalse("still dough", r.touch(0)); r.pass(r.side + .2f); assertTrue(r.touch(0)); assertTrue(r.moulds[0].second); r.pass(r.side + .2f); assertTrue(r.touch(0)); assertNull(r.moulds[0].filling); assertEquals(Bake.GOLDEN, r.tray.single().bake); assertEquals(2, r.chain) }
    @Test fun `too early is pale, too late is dark, and very late is charcoal`() {
        val r = open(); r.bake(0, r.side * .8f); assertEquals(Bake.PALE, r.tray.last().bake); assertEquals("golden again after the slip", 1, r.chain)
        r.bake(1, second = r.dark + .2f); assertEquals(Bake.DARK, r.tray.last().bake); assertEquals(0, r.chain)
        r.touch(2); r.events.clear(); r.pass(r.coal + .2f); assertTrue(r.events.any { it is Event.Coal }); val n = r.tray.size; assertTrue(r.touch(2)); assertEquals("only scraped out", n, r.tray.size); assertNull(r.moulds[2].filling)
    }
    @Test fun `whoever has the least time gets what lies ready`() {
        val r = open(); for ((k, left) in listOf(20f, 5f, 12f).withIndex()) r.places[k] = Buyer(Guest.STUDENT, 20f).also { it.wants += Filling.BEAN; it.wants += Filling.BEAN; it.left = left }
        r.tray += Fish(Filling.BEAN, Bake.GOLDEN); r.step(.01f); assertEquals(1, r.places[1]!!.wants.size); r.tray += Fish(Filling.CREAM, Bake.GOLDEN); r.step(.01f); assertEquals("nobody wants cream", 1, r.tray.size); r.tray += Fish(Filling.BEAN, Bake.GOLDEN); val e = r.earned; r.step(.01f); assertNull(r.places[1]); assertTrue(r.earned > e)
    }
    @Test fun `golden ones and a long chain are dearer, and quickness is tipped`() {
        fun worth(bake: Bake, chain: Int, left: Float): Int { val r = open(); repeat(chain / 2) { r.bake(it % 6) }; r.tray.clear(); r.places[0] = Buyer(Guest.STUDENT, 20f).also { it.wants += Filling.BEAN; it.left = left }; r.tray += Fish(Filling.BEAN, bake); val e = r.earned; r.step(.001f); return r.earned - e }
        assertTrue(worth(Bake.GOLDEN, 0, 1f) > worth(Bake.PALE, 0, 1f)); assertTrue(worth(Bake.GOLDEN, 10, 1f) > worth(Bake.GOLDEN, 0, 1f)); assertTrue(worth(Bake.GOLDEN, 0, 20f) > worth(Bake.GOLDEN, 0, 1f))
    }
    @Test fun `a critic takes only golden ones`() { val r = open(5); r.places[0] = Buyer(Guest.CRITIC, 20f).also { it.wants += Filling.BEAN }; r.tray += Fish(Filling.BEAN, Bake.PALE); r.step(.01f); assertNotNull(r.places[0]); r.tray += Fish(Filling.BEAN, Bake.GOLDEN); r.step(.01f); assertNull(r.places[0]); assertEquals(1, r.tray.size) }
    @Test fun `a cat takes fish until it is chased off`() { val r = open(3); r.places[0] = Buyer(Guest.CAT, 9f); repeat(3) { r.tray += Fish(Filling.SWEET, Bake.GOLDEN) }; r.pass(2f); assertEquals(2, r.tray.size); assertFalse(r.chase(1)); assertTrue(r.chase(0)); assertNull(r.places[0]); assertTrue(r.earned > 0) }
    @Test fun `who waits too long goes away`() { val r = open(); r.places[0] = Buyer(Guest.STUDENT, 1f).also { it.wants += Filling.BEAN }; r.events.clear(); repeat(25) { r.step(.05f) }; assertTrue(r.events.any { it is Event.Left && it.guest == Guest.STUDENT }) }
    @Test fun `a full tray takes no more`() { val r = open(); repeat(Rules.TRAY) { r.tray += Fish(Filling.CREAM, Bake.GOLDEN) }; r.touch(0); r.pass(r.side + .1f); r.touch(0); r.pass(r.side + .1f); assertFalse(r.touch(0)); assertNotNull("it stays in the mould", r.moulds[0].filling) }
    @Test fun `every knack does something`() {
        assertEquals(open().moulds.size + 3, open(1, Knack.ROW).moulds.size); assertTrue(open(1, Knack.FIRE).side < open().side); assertTrue(open(1, Knack.THICK).let { it.dark - it.side } > open().let { it.dark - it.side }); assertTrue(open(1, Knack.LOW).let { it.coal - it.dark } > open().let { it.coal - it.dark })
        open(1, Knack.EXTRA).let { r -> var n = 0; repeat(8) { r.bake(it % 6); n += r.tray.size; r.tray.clear() }; assertEquals(9, n) }
        open(1, Knack.GLOVE).let { r -> r.bake(0); r.touch(1); r.pass(r.side * .8f); r.touch(1); assertEquals("the first slip is forgiven", 2, r.chain); r.pass(r.side * .8f); r.touch(1); assertEquals(0, r.chain) }
        fun sold(bake: Bake, vararg k: Knack): Int { val r = open(1, *k); repeat(3) { r.bake(it) }; r.tray.clear(); r.places[0] = Buyer(Guest.STUDENT, 20f).also { it.wants += Filling.BEAN }; r.tray += Fish(Filling.BEAN, bake); val e = r.earned; r.step(.001f); return r.earned - e }
        assertTrue(sold(Bake.GOLDEN, Knack.STUFFED) > sold(Bake.GOLDEN)); assertTrue(sold(Bake.GOLDEN, Knack.REGULAR, Knack.REGULAR, Knack.REGULAR) > sold(Bake.GOLDEN)); assertTrue(sold(Bake.GOLDEN, Knack.RHYTHM, Knack.RHYTHM, Knack.RHYTHM) > sold(Bake.GOLDEN)); assertTrue(sold(Bake.DARK, Knack.SCRAPER) > sold(Bake.DARK))
        fun came(vararg k: Knack): Pair<Int, Float> { val r = Run(6); for (q in k) r.add(q); var n = 0; var w = 0f; while (r.phase == Phase.READY || r.phase == Phase.OPEN) { r.step(.05f); for (e in r.events) if (e is Event.Came) { n++; w += r.places[e.place]!!.whole; r.places[e.place] = null }; r.events.clear() }; return n to w / n }
        assertTrue(came(Knack.SIGN, Knack.SIGN).first > came().first); assertTrue(came(Knack.STOVE, Knack.STOVE).second > came().second)
    }
    @Test fun `an evening ends, and a lost one can go on a little`() { val r = open(); var t = 0f; while (r.phase == Phase.OPEN) { r.step(.1f); t += .1f }; assertEquals(Rules.LONG, t, .5f); assertTrue(r.lost); r.revive(); assertEquals(Phase.OPEN, r.phase); assertEquals(Rules.MORE, r.rest, .01f); r.pass(Rules.MORE + .2f); assertTrue(r.lost) }
    @Test fun `whatever is done, nothing goes wrong`() {
        for (seed in 1..40) { val rng = Random(seed); val r = Run(seed, IntArray(Gear.entries.size) { rng.nextInt(Gear.entries[it].most + 1) }, Cart.entries.random(rng)); r.skip(rng.nextInt(1, 20)); var n = 0
            while (!r.lost && n++ < 4000) { r.step(rng.nextFloat() * .1f); r.touch(rng.nextInt(-1, 14)); r.pick(Filling.entries.random(rng)); r.chase(rng.nextInt(-1, 4)); if (r.phase == Phase.WON) { r.offers().randomOrNull(rng)?.let(r::add); r.next() }; assertTrue(r.tray.size <= Rules.TRAY + 7 && r.filling in r.fillings && r.moulds.size % 3 == 0 && r.moulds.size <= 12 && r.score >= 0); assertTrue(r.places.filterNotNull().all { it.guest == Guest.CAT || it.wants.isNotEmpty() }); r.events.clear() } }
    }
    @Test fun `the same seed and the same hand give the same run`() { fun one() = play(Bot.CASUAL, 9).let { listOf(it.nights, it.score, it.served) }
        assertEquals(one(), one()) }
}
