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
}
