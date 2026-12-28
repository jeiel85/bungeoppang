package com.jeiel85.bungeoppang.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.Align
import com.jeiel85.bungeoppang.core.Bake
import com.jeiel85.bungeoppang.core.Event
import com.jeiel85.bungeoppang.core.Filling
import com.jeiel85.bungeoppang.core.Guest
import com.jeiel85.bungeoppang.core.Knack
import com.jeiel85.bungeoppang.core.Night
import com.jeiel85.bungeoppang.core.Phase
import com.jeiel85.bungeoppang.core.Rules
import com.jeiel85.bungeoppang.core.Run
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The stall as it is seen, heard and felt: the griddle under the fingers, the tray, and who waits behind the counter. A finger that sweeps over the moulds does in each what comes next there. */
class Stall(private val kit: Kit, private val ui: Ui, private val feel: Feel, val run: Run) {
    private val bits = Bits(kit); private val dice = Random(4)
    var time = 0f; private set
    /** Since the evening was over. */
    var done = 0f; private set
    private var over = 0f; private var shake = 0f; private var stop = 0f
    /** A fish on its way: out of a mould or off the tray, to the tray or into somebody's hands. */
    private class Fly(val filling: Filling, val bake: Bake, val x0: Float, val y0: Float, var place: Int, val late: Float) { var age = 0f }
    private val flies = ArrayList<Fly>()
    /** Somebody who goes: happy, cross, or chased off. */
    private class Gone(val guest: Guest, val place: Int, val face: String) { var age = 0f }
    private val gone = ArrayList<Gone>()
    private val came = FloatArray(Rules.PLACES); private val nod = FloatArray(Rules.PLACES)
    private val turn = FloatArray(12); private val pop = FloatArray(12); private val rung = BooleanArray(12)
    private var chainPop = 0f; private var gotPop = 0f; private var shown = 0f; private var shownScore = 0f; private var trayPop = 0f
    private var sign = ""; private var signFor = 0f; private var signColor = Ink.RED; private var hint = 0f
    var taught = true
    /** Without the score and the like at the top: something is being chosen there. */
    var bare = false
    /** How often each guest was served (a cat: chased off) in this run. */
    val met = IntArray(Guest.entries.size)
    /** What each finger has touched since it came down. */
    private val strokes = HashMap<Int, HashSet<Int>>()
    private var snow = List(40) { floatArrayOf(dice.nextFloat(), dice.nextFloat(), .5f + dice.nextFloat()) }

    init { meet() }
    fun meet() { flies.clear(); gone.clear(); strokes.clear(); came.fill(0f); nod.fill(0f); turn.fill(0f); pop.fill(0f); rung.fill(false); done = 0f; shown = run.earned.toFloat(); run.events.clear(); signFor = 0f }
    fun again() { done = 0f; say("조금만 더!", Ink.RED, 1.1f); feel.sound("open") }

    // ---- Where things are
    private val rows get() = run.moulds.size / Rules.COLUMNS
    private val mw get() = min(3.2f, (ui.w - .3f) / 3)
    private val mh get() = min(2.5f, (ui.h * .40f) / rows)
    private val low get() = ui.low + 2.35f
    fun mx(i: Int) = ui.w / 2 + (i % 3 - 1) * mw
    fun my(i: Int) = low + mh * (rows - 1 - i / 3 + .5f)
    private val top get() = low + mh * rows
    private val trayY get() = top + .85f
    private val floorY get() = trayY + .75f
    fun px(k: Int) = ui.w / 2 + (k - 1) * min(3.3f, ui.w / 3)
    private val tall get() = min(5.2f, ui.high - 3.2f - floorY - 1.3f)

    // ---- The fingers
    fun down(p: Int, x: Float, y: Float) {
        if (run.phase != Phase.OPEN) return; strokes[p] = HashSet()
        if (y < ui.low + 2.2f) return
        if (y > floorY) { val k = (0 until Rules.PLACES).minBy { abs(px(it) - x) }; if (run.chase(k)) see() } else sweep(p, x, y)
    }
    private val last = HashMap<Int, Pair<Float, Float>>()
    fun drag(p: Int, x: Float, y: Float) { val from = last[p]; if (from == null) { sweep(p, x, y); return }; val n = max(1, (max(abs(x - from.first), abs(y - from.second)) / .5f).toInt()); for (k in 1..n) sweep(p, MathUtils.lerp(from.first, x, k / n.toFloat()), MathUtils.lerp(from.second, y, k / n.toFloat())) }
    fun up(p: Int) { strokes.remove(p); last.remove(p) }
    fun cancel() { strokes.clear(); last.clear() }
    private fun sweep(p: Int, x: Float, y: Float) {
        last[p] = x to y; val done = strokes[p] ?: return; if (run.phase != Phase.OPEN) return
        for (i in run.moulds.indices) if (abs(x - mx(i)) < mw * .47f && abs(y - my(i)) < mh * .47f && done.add(i)) { run.touch(i); see() }
    }

    fun step(dt: Float) {
        time += dt; if (stop > 0f) { stop -= dt; return }
        bits.step(dt); shake = max(0f, shake - dt * (1.6f + shake * 4f)); for (k in turn.indices) { turn[k] = max(0f, turn[k] - dt * 4.2f); pop[k] = max(0f, pop[k] - dt * 4f) }; for (k in came.indices) { came[k] = min(1f, came[k] + dt * 3.2f); nod[k] = max(0f, nod[k] - dt * 4f) }
        chainPop = max(0f, chainPop - dt * 5f); gotPop = max(0f, gotPop - dt * 4f); trayPop = max(0f, trayPop - dt * 5f); signFor = max(0f, signFor - dt); shown += (run.earned - shown) * min(1f, dt * 8f); shownScore += (run.score - shownScore) * min(1f, dt * 8f)
        gone.removeAll { it.age += dt; it.age > 1.5f }
        var i = 0; while (i < flies.size) { val f = flies[i]; f.age += dt; if (f.age >= f.late + LONG) { flies.removeAt(i); if (f.place >= 0) { nod[f.place] = 1f; feel.sound("take", .5f, 1.3f) } else trayPop = 1f } else i++ }
        val was = run.rest; val w = run.wait; over += dt; var n = 0; while (over >= 1f / 60 && n < 5) { over -= 1f / 60; n++; run.step(1f / 60); see() }; if (n == 5) over = 0f
        if (run.phase == Phase.READY && w.toInt() != run.wait.toInt()) feel.sound("tick", .6f); if (run.phase == Phase.OPEN && run.rest < 5f && was.toInt() != run.rest.toInt()) feel.sound("tick", 1f, 1.2f)
        // A side that has just turned golden says so.
        for ((k, m) in run.moulds.withIndex()) { val gold = m.filling != null && run.bake(m.time) == Bake.GOLDEN; if (gold && !rung[k]) { feel.sound("golden", .35f, .95f + .06f * k); pop[k] = max(pop[k], .5f) }; rung[k] = gold }
        if (dice.nextFloat() < dt * 5f) run.moulds.indices.random(dice).let { k -> val m = run.moulds[k]; if (m.filling != null) bits.steam(mx(k) + (dice.nextFloat() - .5f) * 1.4f, my(k) + .3f, if (m.time > run.dark) SMOKE else Ink.CREAM, if (m.time > run.dark) .8f else .35f) }
        if (run.phase == Phase.WON || run.phase == Phase.LOST) done += dt; hint += dt
    }
    private fun say(t: String, color: Color, long: Float) { sign = t; signFor = long; signColor = color }

    // ---- What happens
    /** Whoever else wants to know what happens (the goals). */
    var seen: (Event) -> Unit = {}
    private fun see() { if (run.events.isEmpty()) return; val all = run.events.toList(); run.events.clear(); for (e in all) { seen(e); show(e) } }
    private fun show(e: Event) {
        when (e) {
            is Event.Opened -> { say("어서 오세요!", Ink.RED, .8f); feel.sound("open"); feel.knock(60, .6f) }
            is Event.Poured -> { pop[e.at] = 1f; feel.sound("pour", .7f, .95f + dice.nextFloat() * .12f); feel.knock(12, .3f); bits.dust(mx(e.at), my(e.at), 4, 2.4f, Ink.CREAM, .8f) }
            is Event.Turned -> { turn[e.at] = 1f; good(e.at, e.bake, e.chain, "turn") }
            is Event.Taken -> { pop[e.at] = 1f; good(e.at, e.bake, e.chain, "take"); repeat(if (e.two) 2 else 1) { flies += Fly(e.filling, e.bake, mx(e.at), my(e.at), -1, it * .10f) }; if (e.two) bits.word("덤!", mx(e.at), my(e.at) + 1.1f, .6f, Ink.GOLD, .8f) }
            is Event.Gave -> { val f = flies.firstOrNull { it.place < 0 && it.filling == e.filling && it.bake == e.bake && it.age == 0f }; if (f != null) f.place = e.place else { flies += Fly(e.filling, e.bake, ui.w / 2, trayY, e.place, 0f) } }
            is Event.Scraped -> { feel.sound("scrape"); feel.knock(40, .5f); bits.splinters(mx(e.at), my(e.at), 14, 7f, Ink.NIGHT, 1.6f); pop[e.at] = .6f }
            is Event.Dough -> { feel.sound("dough", .5f); pop[e.at] = .4f; bits.word("아직", mx(e.at), my(e.at) + .8f, .42f, Ink.CREAM, .5f) }
            is Event.Full -> { feel.sound("full"); trayPop = 1f; say("식힘망이 가득해요", Ink.DARK, .8f) }
            is Event.Slipped -> { if (e.saved) bits.word("한 번 봐줌", mx(e.at), my(e.at) + 1f, .5f, Ink.GOLD, .8f) else if (e.lost >= 5) { feel.sound("slip"); bits.word("연속 ${e.lost} 끊김", mx(e.at), my(e.at) + .2f, .5f, Ink.ASH, .9f) } }
            is Event.Coal -> { feel.sound("coal"); shake = max(shake, .35f); feel.knock(70, .6f); repeat(10) { bits.steam(mx(e.at) + (dice.nextFloat() - .5f) * 1.6f, my(e.at) + .2f, SMOKE, 1.2f) } }
            is Event.Came -> { came[e.place] = 0f; feel.sound(if (e.guest == Guest.CAT) "meow" else "came", .6f, .9f + .1f * e.place) }
            is Event.Paid -> { met[e.guest.ordinal]++; gone += Gone(e.guest, e.place, "h"); gotPop = 1f; val x = px(e.place); val y = floorY + tall * .75f; feel.sound("paid", .9f, min(1.5f, .9f + .012f * run.chain)); feel.knock(26, .5f); bits.coins(x, floorY + .6f, min(14, 3 + (e.coins + e.tip) / 12)); bits.word("+${e.coins + e.tip}", x, y, .7f + min(.4f, (e.coins + e.tip) / 400f), Ink.GOLD, 1f); if (e.tip > e.coins / 3) { feel.sound("tip", .7f); bits.word(if (e.guest == Guest.CRITIC) "완벽해!" else "빨라서 덤 ${e.tip}", x, y + .9f, .44f, Ink.PAPER, 1f) }; if (e.coins + e.tip > 120) { shake = max(shake, .4f); stop = .04f; bits.strips(x, y, 16, .8f, 8f) } }
            is Event.Left -> { gone += Gone(e.guest, e.place, if (e.guest == Guest.CAT) "n" else "a"); if (e.guest != Guest.CAT) { feel.sound("left"); bits.word("그냥 갈래요", px(e.place), floorY + tall * .8f, .46f, Ink.ASH, 1f) } }
            is Event.Stole -> { nod[e.place] = 1f; feel.sound("meow", 1f, 1.2f); feel.knock(50, .6f); bits.word("훔쳐 먹었어요!", px(e.place), floorY + tall * .8f, .5f, Ink.RED, .9f) }
            is Event.Chased -> { met[Guest.CAT.ordinal]++; gone += Gone(Guest.CAT, e.place, "a"); gotPop = 1f; feel.sound("chased"); feel.knock(60, .8f); shake = max(shake, .3f); bits.word("+${e.coins}", px(e.place), floorY + 2f, .55f, Ink.GOLD, .8f) }
            is Event.Enough -> { feel.sound("enough"); feel.knock(140, .9f); say("목표를 채웠어요!", Ink.GREEN, 1.1f); bits.strips(ui.w / 2, ui.high - 2.6f, 30, 4f, 3f) }
            is Event.Won -> { feel.sound("won"); feel.knock(200, 1f); say("오늘 장사 끝!", Ink.RED, 2f); bits.strips(ui.w / 2, floorY, 60, 4.5f, 15f); shake = .8f }
            is Event.Lost -> { feel.sound("lost"); feel.knock(220, .7f); say("${run.goal - run.earned}원이 모자라요", Ink.DARK, 2f) }
        }
    }
    private fun good(i: Int, b: Bake, chain: Int, sound: String) {
        val x = mx(i); val y = my(i); if (b == Bake.GOLDEN) { chainPop = 1f; feel.sound(sound, .9f, min(1.8f, .85f + .035f * min(chain, 26))); feel.knock(16, .45f); bits.dust(x, y, 5, 3.4f, Ink.GOLD, 1f); shake = max(shake, .10f); if (chain % 10 == 0) { feel.sound("tip"); bits.word("$chain 연속!", x, y + .25f, .62f + .01f * min(chain, 40), Ink.GOLD, .9f); shake = max(shake, .3f); bits.strips(x, y, 12, .8f, 7f) } }
        else { feel.sound(sound, .6f, .6f); bits.word(if (b == Bake.PALE) "덜 익음" else "좀 탔어요", x, y + .9f, .44f, if (b == Bake.PALE) Ink.CREAM else Ink.ASH, .7f) }
    }

    // ---- What is seen
    fun draw() {
        val j = shake * shake * .3f; val dx = sin(time * 83f) * j; val dy = sin(time * 97f) * j; kit.batch.projectionMatrix = kit.batch.projectionMatrix.translate(dx, dy, 0f)
        ground(); people(); counter(); griddle(); if (run.kind == Night.BLACKOUT) dark(); for (f in flies) fly(f); bits.draw(); kit.batch.projectionMatrix = kit.batch.projectionMatrix.translate(-dx, -dy, 0f)
        bowls(); if (!bare) head(); bits.words(ui.px); if (run.phase == Phase.READY) ready() else if (signFor > 0f) sign(); if (!taught && run.phase == Phase.OPEN && signFor <= 0f) teach()
    }
    /** The lights are out: only the coals under the moulds give light (it is added to what is there), most where something has just turned golden. */
    private fun dark() {
        val a = min(1f, if (run.phase == Phase.READY) (2.4f - run.wait) * 1.2f else 1f).coerceAtLeast(0f); kit.box(-1f, -1f, ui.w + 2f, ui.h + 2f, Ink.NIGHT, .64f * a)
        kit.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        for ((i, m) in run.moulds.withIndex()) { val b = if (m.filling == null) null else run.bake(m.time); val flicker = .9f + .1f * sin(time * 9f + i * 2.3f); val z = mw * if (b == Bake.GOLDEN) 1.75f else 1.45f
            kit.draw(kit.soft, mx(i), my(i), z, z * .85f, 0f, when (b) { Bake.GOLDEN -> Ink.GOLD; Bake.DARK, Bake.COAL -> Ink.RED; else -> EMBER }, a * flicker * when (b) { null -> .16f; Bake.GOLDEN -> .62f; Bake.DARK, Bake.COAL -> .5f; else -> .30f }) }
        kit.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }
    private fun ground() {
        val p = kit.picture("land${(run.night - 1) / 2 % 4}"); val k = max(ui.w / p.regionWidth, ui.h / p.regionHeight) * 1.03f; kit.draw(p, ui.w / 2, ui.h - p.regionHeight * k / 2 + .1f, p.regionWidth * k, p.regionHeight * k); val many = if (run.kind == Night.SNOW) 40 else if (run.kind == Night.COLD) 24 else 12
        for ((n, s) in snow.withIndex()) if (n < many) { val y = ui.h - ((s[1] + time * .035f * s[2] * 2) % 1f) * (ui.h - floorY); val x = ((s[0] + sin(time * s[2] + n) * .02f) % 1f) * ui.w; kit.draw(kit.soft, x, y, .24f * s[2], .24f * s[2], 0f, Ink.PAPER, .8f) }
    }
    private fun face(g: Guest, state: String) = "guest${g.ordinal}" + when { state == "n" -> ""; else -> state }
    private fun person(g: Guest, face: String, x: Float, y: Float, alpha: Float = 1f, lean: Float = 0f) { val p = kit.picture(face(g, face)); val h = tall * (if (g == Guest.CAT) .74f else if (g == Guest.KID) .84f else 1f); val w = h * p.regionWidth / p.regionHeight; val z = min(1f, 3.4f / w); kit.draw(p, x, y + h * z / 2, w * z, h * z, lean, Color.WHITE, alpha) }
    private fun people() {
        for (g in gone) { val t = g.age / 1.5f; val out = Interpolation.pow2In.apply(max(0f, (g.age - if (g.face == "h") .75f else .3f) / .75f).coerceAtMost(1f)); person(g.guest, g.face, px(g.place) + out * (if (g.place == 0) -4.5f else if (g.place == 2) 4.5f else 0f), floorY - .1f - (if (g.place == 1) out * 4.5f else 0f) + if (g.face == "h") abs(sin(g.age * 9f)) * .18f * (1 - out) else 0f, 1 - out * .4f, if (g.guest == Guest.CAT) -t * 20f else 0f) }
        for ((k, b) in run.places.withIndex()) { if (b == null) continue; val part = (b.left / b.whole).coerceIn(0f, 1f); val c = Interpolation.swingOut.apply(came[k]); val cross = part < .34f && b.guest != Guest.CAT; val x = px(k) + if (cross) sin(time * 22f) * .04f else 0f
            person(b.guest, if (b.guest == Guest.CAT) (if (nod[k] > 0f) "h" else "n") else if (cross) "a" else "n", x, floorY - .1f - (1 - c) * 4f + sin(time * 2f + k) * .04f + nod[k] * .15f) }
    }
    /** What somebody wants, above the head, with the time that is left. */
    private fun wants() {
        for ((k, b) in run.places.withIndex()) { if (b == null || came[k] < .6f) continue; val part = (b.left / b.whole).coerceIn(0f, 1f); val y = floorY + tall + .55f; val x = px(k)
            if (b.guest == Guest.CAT) { kit.draw(kit.picture("bar"), x, y - .4f, 2.5f, .85f, 0f, Ink.RED); ui.title("눌러서 쫓기", x, y - .4f, .38f, Ink.PAPER, within = 2.2f); continue }
            val kinds = b.wants.groupBy { it }.toList(); val w = min(3.1f, .35f + kinds.size * 1.4f); kit.draw(kit.picture("bar"), x + .05f, y - .08f, w, 1.12f, 0f, Ink.NIGHT, .7f); kit.draw(kit.picture("bar"), x, y, w, 1.12f, 0f, if (part < .34f) CROSS else Ink.CREAM)
            for ((n, e) in kinds.withIndex()) { val cx = x + (n - (kinds.size - 1) / 2f) * 1.4f * min(1f, 2.8f / (kinds.size * 1.4f)); ui.fit("fill${e.first.ordinal}", cx - .28f, y + .08f, .8f, .8f); ui.title("${e.second.size}", cx + .36f, y + .06f, .56f, Ink.DARK) }
            kit.box(x - w / 2 + .18f, y - .5f, w - .36f, .13f, Ink.NIGHT, .5f); kit.box(x - w / 2 + .18f, y - .5f, (w - .36f) * part, .13f, if (part < .34f) Ink.RED else Ink.GREEN) }
    }
    private fun counter() {
        wants(); kit.draw(kit.picture("band"), ui.w / 2, trayY - .05f, ui.w + .8f, 1.75f, 0f, WOOD); val z = 1 + trayPop * .03f; ui.fit("tray", ui.w / 2, trayY, 7.8f * z, 1.5f * z)
        val n = run.tray.size; for ((k, f) in run.tray.withIndex()) fish(f.filling, f.bake, ui.w / 2 + (k - (n - 1) / 2f) * min(.95f, 7f / max(1, n)), trayY + .06f, 1.25f)
    }
    private fun fish(f: Filling, b: Bake, x: Float, y: Float, wide: Float, turn: Float = 0f, tag: Boolean = true) { val p = kit.picture(when (b) { Bake.DOUGH -> "fish0"; Bake.PALE -> "fish1"; Bake.GOLDEN -> "fish2"; Bake.DARK -> "fish3"; Bake.COAL -> "fish4" }); val h = wide * p.regionHeight / p.regionWidth; kit.draw(p, x + .05f, y - .07f, wide, h, turn, Color.BLACK, .4f); kit.draw(p, x, y, wide, h, turn); if (tag) kit.draw(kit.disc, x, y, wide * .2f, wide * .2f, 0f, TINT[f.ordinal]) }
    private fun griddle() {
        val w = mw * 3; kit.plate(ui.w / 2 - w / 2 - .12f, low - .16f, w + .24f, mh * rows + .3f, .3f, Color.BLACK); kit.draw(kit.soft, ui.w / 2, low + mh * rows / 2, w * 1.25f, mh * rows * 1.5f, 0f, Color.valueOf("F0762B"), .16f + .03f * sin(time * 5f))
        for ((i, m) in run.moulds.withIndex()) {
            val x = mx(i); val y = my(i); val s = 1 + pop[i] * .06f; val iron = kit.picture("mould"); kit.draw(iron, x, y, mw * .97f, mh * .97f); val f = m.filling
            if (f == null) { if (run.phase == Phase.OPEN && !taught && hint % 1f < .5f) kit.draw(kit.soft, x, y, 1.6f, 1f, 0f, Ink.GOLD, .25f); continue }
            val b = run.bake(m.time); val lift = sin(turn[i] * MathUtils.PI) ; val wide = min(mw * .86f, mh * .8f * 1.72f) * s; val flat = if (turn[i] > 0f) abs(MathUtils.cos(turn[i] * MathUtils.PI)) else 1f
            // Dough browns little by little: the next colour comes through the one before.
            val stages = floatArrayOf(0f, run.side * Rules.DOUGH, run.side, run.dark, run.coal); val now = b.ordinal; val next = min(4, now + 1); val into = if (now == 4) 0f else ((m.time - stages[now]) / (stages[next] - stages[now])).coerceIn(0f, 1f); val fade = if (now == 2) max(0f, (into - .75f) * 2f) else into * into * .75f
            val gold = b == Bake.GOLDEN; if (gold) kit.draw(kit.soft, x, y + lift * .5f, wide * 1.35f, wide * .95f, 0f, Ink.GOLD, .55f + .2f * sin(time * 14f)); val mirror = if (m.second) -1f else 1f
            for ((n, a) in listOf(now to 1f, next to fade)) if (a > .01f) { val p = kit.picture("fish$n"); val h = wide * p.regionHeight / p.regionWidth; kit.draw(p, x, y + lift * .9f, wide * mirror, h * flat, 0f, Color.WHITE, a) }
            kit.draw(kit.disc, x + .02f, y + lift * .9f - .03f, .5f, .5f * flat, 0f, Ink.NIGHT, .6f); ui.fit("fill${f.ordinal}", x, y + lift * .9f, .62f, .62f * flat)
            bar(m.time, x, y - mh * .40f, mw * .74f, gold)
            if (m.second) ui.words("뒤", x + mw * .39f, y + mh * .31f, .26f, Ink.CREAM, alpha = .8f)
        }
    }
    /** How far a side is: dough, golden (the bright part), charcoal. */
    private fun bar(t: Float, x: Float, y: Float, w: Float, gold: Boolean) { val all = run.coal; val a = run.side / all; val b = run.dark / all; kit.box(x - w / 2 - .04f, y - .09f, w + .08f, .18f, Ink.NIGHT, .85f); kit.box(x - w / 2 + w * a, y - .06f, w * (b - a), .12f, Ink.GOLD); kit.box(x - w / 2 + w * b, y - .06f, w * (1 - b), .12f, Ink.RED, .7f); val m = x - w / 2 + w * min(1f, t / all); kit.box(m - .05f, y - .15f, .10f, .30f, if (gold) Ink.PAPER else Ink.CREAM) }
    private fun fly(f: Fly) { if (f.age < f.late) return; val t = ((f.age - f.late) / LONG).coerceIn(0f, 1f); val e = Interpolation.pow2Out.apply(t); val x1 = if (f.place >= 0) px(f.place) else ui.w / 2; val y1 = if (f.place >= 0) floorY + tall * .42f else trayY; fish(f.filling, f.bake, MathUtils.lerp(f.x0, x1, e), MathUtils.lerp(f.y0, y1, e) + sin(t * MathUtils.PI) * 1.6f, 1.9f - .5f * t, t * 360f) }
    /** The fillings to choose from, under the thumbs. */
    private fun bowls() {
        val all = run.fillings; val step = min(2.4f, (ui.w - .4f) / all.size); for ((n, f) in all.withIndex()) { val x = ui.w / 2 + (n - (all.size - 1) / 2f) * step; val on = run.filling == f; val y = ui.low + 1.12f; val z = if (on) 1.55f else 1.25f
            ui.spot("속 ${Words.name(f)}", x - step / 2, ui.low + .05f, step, 2.1f) { run.pick(f); feel.sound("tick", .8f, 1f + .1f * n) }; if (on) { kit.draw(kit.soft, x, y + .1f, 2.8f, 2.4f, 0f, Ink.GOLD, .55f) }; ui.fit("fill${f.ordinal}", x, y + .22f, z, z, alpha = if (on) 1f else .75f); ui.title(Words.name(f), x, y - .78f, if (on) .46f else .38f, if (on) Ink.GOLD else Ink.CREAM, shade = Ink.NIGHT) }
    }
    private fun head() {
        val h = ui.h - ui.high + 2.3f; kit.draw(kit.picture("band"), ui.w / 2, ui.h - h / 2, ui.w + .6f, h, 0f, Ink.DARK); val y = ui.high - .66f; ui.title("${run.night}번째 저녁", .4f, y, .52f, Ink.GOLD, Align.left, within = 2.5f)
        val x0 = 3.05f; val w = ui.w - 4.9f; val f = min(1f, shown / run.goal); kit.plate(x0, y - .37f, w, .74f, .2f, Ink.NIGHT); if (f > .04f) kit.plate(x0 + .07f, y - .30f, (w - .14f) * f, .60f, .16f, if (run.enough) Ink.GREEN else Ink.RED); ui.title("${(shown + .5f).toInt()} / ${run.goal}원", x0 + w / 2, y, .46f * (1 + gotPop * .2f), Ink.PAPER)
        val z = y - 1.02f; val late = run.rest < 8f && run.phase == Phase.OPEN; ui.fit("clock", .75f, z, .66f, .66f, turn = if (late) sin(time * 30f) * 12f else 0f); ui.title("%.0f".format(java.util.Locale.ROOT, max(0f, kotlin.math.ceil(run.rest))), 1.2f, z, .56f * if (late) 1.1f + .1f * sin(time * 12f) else 1f, if (late) Ink.RED else Ink.PAPER, Align.left)
        if (run.chain >= 2) ui.title("연속 ${run.chain}  ×%.1f".format(java.util.Locale.ROOT, run.times), ui.w / 2, z, .5f * (1 + chainPop * .25f), if (run.chain >= 20) Ink.GOLD else Ink.CREAM); ui.title("%,d점".format((shownScore + .5f).toInt()), ui.w - .4f, z, .4f, Ink.CREAM, Align.right, within = 2.4f)
        val had = Knack.entries.filter { run[it] > 0 }; for ((n, k) in had.withIndex()) if (n < 12) ui.fit("knack${k.ordinal}", .45f + n * .6f, z - .98f, .54f, .54f)
    }
    private fun ready() { val c = ui.w / 2; val y = top + 2.2f; ui.panel(c, y, 8.8f, 3.1f, Ink.CREAM); ui.title("${run.night}번째 저녁, ${Words.name(run.kind)}", c, y + .85f, .66f, Ink.DARK, within = 7.8f); ui.words(Words.effect(run.kind), c, y + .02f, .42f, Ink.CARD, within = 7.8f); ui.title("목표 ${run.goal}원", c, y - .8f, .56f, Ink.RED) ; run.fillings.lastOrNull { it.from == run.night && run.night > 1 }?.let { ui.title("새 속: ${Words.name(it)}", c, y + 2.1f, .56f, Ink.GOLD, shade = Ink.NIGHT) } }
    private fun sign() { val y = top + 2.2f; val a = min(1f, signFor * 5f); kit.draw(kit.picture("bar"), ui.w / 2 + .1f, y - .16f, 8.4f, 1.6f, -1.5f, Ink.NIGHT, .6f * a); kit.draw(kit.picture("bar"), ui.w / 2, y, 8.4f, 1.6f, -1.5f, signColor, a); ui.title(sign, ui.w / 2, y, .8f, Ink.PAPER, alpha = a, within = 7.4f) }
    /** What the first evening has to say. */
    private fun teach() {
        if (run.night > 1) return; val m = run.moulds; val t = when { m.all { it.filling == null } && run.baked == 0 -> "빈 틀을 쓸어 반죽을 부어요"; m.any { it.filling != null && run.bake(it.time) == Bake.GOLDEN && !it.second } -> "노릇해졌어요! 쓸어서 뒤집어요"; m.any { it.filling != null && run.bake(it.time) == Bake.GOLDEN } -> "노릇해졌어요! 쓸어서 꺼내요"; run.baked == 0 && m.any { it.filling != null } -> "막대가 금빛에 올 때까지 기다려요"; run.rest < 30f && run.rest > 24f -> "아래 그릇을 눌러 속을 바꿔요"; else -> return }
        val y = top + 1.95f; ui.panel(ui.w / 2, y, 8.2f, .95f, Ink.PAPER); ui.words(t, ui.w / 2, y, .42f, Ink.DARK, within = 7.4f)
    }
    /** For tools/play.py: every mould with its place in parts of the screen and how it is, and where the guests stand. */
    val where: String get() { val r = java.util.Locale.ROOT; return "moulds " + run.moulds.withIndex().joinToString(",") { (i, m) -> "%.3f:%.3f:%s".format(r, mx(i) / ui.w, 1 - my(i) / ui.h, if (m.filling == null) "EMPTY" else run.bake(m.time).name) } + " guests " + run.places.withIndex().joinToString(",") { (k, b) -> "%.3f:%.3f:%s:%s".format(r, px(k) / ui.w, 1 - (floorY + 1.5f) / ui.h, b?.guest?.name ?: "NONE", b?.wants?.joinToString("") { it.ordinal.toString() }.orEmpty()) } }
    private companion object { const val LONG = .34f; val SMOKE: Color = Color.valueOf("5A5058"); val EMBER: Color = Color.valueOf("E0661E"); val WOOD: Color = Color.valueOf("6E4A30"); val CROSS: Color = Color.valueOf("FFB59A"); val TINT = listOf(Color.valueOf("6E2320"), Color.valueOf("FFE27A"), Color.valueOf("F08A2C"), Color.valueOf("D2402F")) }
}
