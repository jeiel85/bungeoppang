package com.jeiel85.bungeoppang.view

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Align
import com.jeiel85.bungeoppang.core.Cart
import com.jeiel85.bungeoppang.core.Filling
import com.jeiel85.bungeoppang.core.Gear
import com.jeiel85.bungeoppang.core.Goal
import com.jeiel85.bungeoppang.core.Goals
import com.jeiel85.bungeoppang.core.Guest
import com.jeiel85.bungeoppang.core.Knack
import com.jeiel85.bungeoppang.core.Phase
import com.jeiel85.bungeoppang.core.Rules
import com.jeiel85.bungeoppang.core.Run
import com.jeiel85.bungeoppang.core.Save
import com.jeiel85.bungeoppang.core.Watch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class Place { LOGO, TITLE, PLAY }
/** What lies over the place. */
enum class Over { NONE, PAUSE, LEARN, LOST, RESULT, GOALS, SHOP, BOOK, SETTINGS, HOW, CREDITS, WIPE }

/** The whole game: which screen is up, what its buttons do, and what is remembered. The same on a phone and in the window that its pictures are taken from. */
class Game(private val host: Host) : ApplicationAdapter() {
    lateinit var kit: Kit; private set
    lateinit var ui: Ui; private set
    private lateinit var ears: Ears
    private lateinit var save: Save
    private lateinit var goals: Goals
    private lateinit var tasks: Tasks
    var stall: Stall? = null; private set
    var place = Place.LOGO; private set
    var over = Over.NONE; private set
    private var since = 0f
    private var opened = 0f
    /** Set where time is given by hand (pictures): the length of a frame, and a size of its own. */
    var tick = 0f
    var wide = 0
    var tall = 0
    /** A seed for the next run (0: any). */
    var seed = 0
    private var revived = false
    /** Whether something was learned after this evening, what there is to learn, and whether other things were asked for. */
    private var counted = 0; private var fresh = false; private var offers = emptyList<Knack>()
    /** Guests who came for the first time in this run. */
    private val news = ArrayList<Guest>()
    private var page = 0
    private var beat = false
    private var earned = 0
    private var doubled = false
    private var shownCoins = 0f
    private var said = ""
    private var asked = 0
    private var still = 0f
    /** For so long a screen that came up by itself takes no touches: a finger still busy with the game would press what it never saw. */
    private var calm = 0f
    private var placed = ""
    /** The line of the run that was last written down. */
    private var put = ""
    private var told = ""
    /** Pictures still to be got ready while the studio's mark is up, so that nothing stutters later. */
    internal val waiting = ArrayDeque(listOf("title", "logo", "bar", "slab", "band", "mould", "tray", "coin", "clock", "hook") + List(5) { "fish$it" } + List(Filling.entries.size) { "fill$it" } + List(4) { "land$it" } + Guest.entries.flatMap { listOf("guest${it.ordinal}", "guest${it.ordinal}h", "guest${it.ordinal}a") } + List(Knack.entries.size) { "knack$it" } + List(Gear.entries.size) { "gear$it" } + List(Cart.entries.size) { "cart$it" })

    override fun create() {
        kit = Kit(); ears = Ears(host); ui = Ui(kit, ears); save = Save(host.read("save")); goals = Goals(host.read("goals")); tasks = Tasks(ui, goals)
        ears.sounds = host.read("sound") != "off"; ears.music = host.read("music") != "off"; ears.shakes = host.read("feel") != "off"
        fit(); recall(); Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Gdx.input.inputProcessor = object : InputAdapter() {
            private val v = Vector3(); private val onStall = BooleanArray(8)
            private fun at(x: Int, y: Int): Vector3 { v.set(x.toFloat(), y.toFloat(), 0f); return ui.cam.unproject(v) }
            /** (Every finger may bake; the first alone presses buttons, but the bowls answer to any.) */
            override fun touchDown(x: Int, y: Int, pointer: Int, button: Int): Boolean {
                host.tell("touch $x,$y"); if (still > 0f || calm > 0f) return true
                if (pointer !in onStall.indices) return true; if (place == Place.LOGO) { if (pointer == 0 && waiting.isEmpty()) go(Place.TITLE); return true }
                val p = at(x, y); val playing = place == Place.PLAY && over == Over.NONE; onStall[pointer] = false
                if (playing && ui.at(p.x, p.y).startsWith("속 ")) { ui.tap(ui.at(p.x, p.y)); return true }
                if (pointer == 0 && ui.down(p.x, p.y)) return true; if (playing) { onStall[pointer] = true; stall?.down(pointer, p.x, p.y) }; return true
            }
            override fun touchDragged(x: Int, y: Int, pointer: Int): Boolean { if (pointer in onStall.indices && onStall[pointer]) at(x, y).let { stall?.drag(pointer, it.x, it.y) }; return true }
            // (The way to where the finger is lifted counts too: on a slow phone a quick sweep over three moulds may be told of only up to the second.)
            override fun touchUp(x: Int, y: Int, pointer: Int, button: Int): Boolean { if (pointer !in onStall.indices) return true; if (onStall[pointer]) { at(x, y).let { stall?.drag(pointer, it.x, it.y) }; stall?.up(pointer) } else if (pointer == 0) at(x, y).let { ui.up(it.x, it.y) }; onStall[pointer] = false; return true }
            override fun touchCancelled(x: Int, y: Int, pointer: Int, button: Int): Boolean { stall?.cancel(); onStall.fill(false); return true }
            override fun keyDown(key: Int): Boolean { if (key == Input.Keys.BACK || key == Input.Keys.ESCAPE) { if (still <= 0f) back(); return true }; return false }
        }
    }
    private fun fit() { val w = if (wide > 0) wide else Gdx.graphics.width; val h = if (tall > 0) tall else Gdx.graphics.height; if (w == 0 || h == 0) return; ui.resize(w, h, if (wide > 0) h / 20 else Gdx.graphics.safeInsetTop, if (wide > 0) h / 40 else Gdx.graphics.safeInsetBottom) }
    override fun resize(width: Int, height: Int) = fit()
    override fun pause() { stall?.cancel(); if (place == Place.PLAY && (over == Over.NONE || over == Over.LEARN)) show(Over.PAUSE); keep() }
    private fun keep() { host.write("save", save.line); host.write("goals", goals.line) }
    private fun open(run: Run) = Stall(kit, ui, ears, run).also { s -> s.taught = save.runs > 1; s.seen = Watch(goals, run) { Guest.entries.count { save.guests[it.ordinal] > 0 || s.met[it.ordinal] > 0 } }::see }
    /** Writes down the run that is going on, as it was when this evening began or ended: when the system closes the game, it goes on from there. (Nothing once its result has been shown.) */
    private fun jot() { val s = stall; put = s?.run?.mark ?: ""; host.write("run", if (s == null || over == Over.RESULT) "" else "$put|${if (revived) 1 else 0}|${s.met.joinToString(",")}"); host.write("goals", goals.line) }
    private fun recall() {
        val p = host.read("run").split("|"); if (p.size != 3) return; val run = Run.read(p[0]) ?: return; val met = p[2].split(",").map { it.toIntOrNull()?.takeIf { n -> n >= 0 } ?: return }; if (met.size != Guest.entries.size) return
        stall = open(run).also { met.forEachIndexed { i, n -> it.met[i] = n } }; revived = p[1] == "1"; put = run.mark
    }
    private fun go(to: Place) { place = to; since = 0f; show(Over.NONE) }
    fun show(o: Over) { calm = if (place == Place.PLAY && over == Over.NONE && o != Over.NONE && o != Over.PAUSE) .45f else 0f; over = o; opened = 0f }
    /** Back to playing: to learning, if that is what comes. */
    private fun onward() = show(if (stall?.run?.phase == Phase.WON && counted == stall?.run?.night) Over.LEARN else Over.NONE)
    /** The back key: closes what is open, stops the game, and from the title leaves. */
    fun back() { when {
        place == Place.LOGO -> go(Place.TITLE)
        over == Over.HOW && place == Place.PLAY -> show(Over.PAUSE)
        over == Over.WIPE -> show(Over.SETTINGS)
        over == Over.PAUSE -> onward()
        over == Over.LOST -> Unit
        over == Over.LEARN -> show(Over.PAUSE)
        over == Over.RESULT -> home()
        over != Over.NONE -> show(Over.NONE)
        place == Place.PLAY -> { stall?.cancel(); show(Over.PAUSE) }
        else -> host.leave()
    } }

    /** A new run, perhaps with something learned at once. */
    fun start(gift: Boolean = false) {
        val run = Run(if (seed != 0) seed else Random.nextInt(1, 1 shl 30), save.gear.copyOf(), save.cart); if (gift) run.offers().firstOrNull()?.let(run::add)
        goals.begin(); goals.top(Goal.CARTS_3, Cart.entries.count(save::has)); tasks.hush(); stall = open(run); revived = false; doubled = false; beat = false; news.clear(); counted = 0; fresh = false; go(Place.PLAY)
    }
    private fun home() { between { if (stall?.run?.lost == true) stall = null; go(Place.TITLE) } }

    override fun render() {
        val dt = if (tick > 0f) tick else Gdx.graphics.deltaTime.coerceAtMost(1f / 20)
        since += dt; opened += dt; if (still > 0f) still -= dt; if (calm > 0f) calm -= if (tick > 0f) tick else Gdx.graphics.deltaTime; if (place != Place.PLAY) kit.ahead(if (place == Place.LOGO) 20 else 6)
        val b = stall
        ears.play(when { place == Place.LOGO -> ""; place == Place.PLAY && over != Over.RESULT -> "stall"; else -> "alley" }, dt, over == Over.PAUSE || over == Over.LOST)
        Gdx.gl.glClearColor(Ink.NIGHT.r, Ink.NIGHT.g, Ink.NIGHT.b, 1f); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        ui.begin(dt); kit.batch.begin()
        if (place == Place.PLAY && b != null) {
            if (over == Over.NONE || over == Over.LOST || over == Over.LEARN) b.step(dt); if (b.run.mark !== put) jot()
            while (goals.fresh.isNotEmpty()) { val g = goals.fresh.removeFirst(); save.earn(g.pay); tasks.tell(g); ears.sound("part"); ears.knock(40, .6f); keep(); host.tell("goal $g") }
            b.bare = over == Over.LEARN; b.draw()
            if (over == Over.NONE && b.done > 1.5f) { if (!b.run.lost) { if (counted != b.run.night) { counted = b.run.night; fresh = false; offers = b.run.offers() }; show(Over.LEARN) } else if (revived) finish() else show(Over.LOST) }
        }
        when (place) { Place.LOGO -> logo(); Place.TITLE -> title(); Place.PLAY -> controls() }
        when (over) {
            Over.NONE -> Unit; Over.PAUSE -> paused(dt); Over.LEARN -> learn(); Over.LOST -> lost(); Over.RESULT -> result(dt); Over.SHOP -> shop(); Over.GOALS -> trying(); Over.BOOK -> book()
            Over.SETTINGS -> settings(); Over.HOW -> how(); Over.CREDITS -> credits(); Over.WIPE -> wipe()
        }
        if (place == Place.PLAY && (over == Over.NONE || over == Over.LEARN)) tasks.note(dt)
        kit.batch.end()
        val now = "screen $place $over"; if (now != said) { said = now; host.tell(now) }
        if (host.heard) b?.let { q -> val r = q.run; val how = "run ${r.night} ${r.phase} goal ${r.goal} earned ${r.earned} chain ${r.chain} tray ${r.tray.size} filling ${r.filling.ordinal} ${q.where}"; if (how != told) { told = how; host.tell(how) } }
        if (host.heard) { val spots = ui.places; if (spots != placed) { placed = spots; host.tell("places $spots") } }
    }
    private fun finish() { val s = stall!!; val r = s.run; val won = r.night - 1; for (g in Guest.entries) { if (save.guests[g.ordinal] == 0 && s.met[g.ordinal] > 0) news += g; repeat(s.met[g.ordinal]) { save.met(g) } }; earned = Rules.coins(won, r.score, save[Gear.PURSE]); save.earn(earned); beat = save.note(r.score, won); shownCoins = 0f; host.trade.finished(); keep(); show(Over.RESULT); jot(); ears.sound("over") }
    /** What an ad gives; whoever bought the ads off gets it at once. */
    /** An ad was asked for: until the answer comes nothing can be pressed (for some seconds at most), and it counts once, on the screen that asked. */
    private fun answer(then: (Boolean) -> Unit): (Boolean) -> Unit { val mine = ++asked; val from = place to over; still = 6f; return { if (mine == asked) { asked++; still = 0f; if (from == place to over) then(it) } } }
    private fun between(then: () -> Unit) { val done = answer { then() }; host.trade.between { done(true) } }
    private fun reward(give: () -> Unit) { if (host.trade.free) give() else host.trade.watch(answer { if (it) give() }) }
    private fun gift(free: String, ad: String) = if (host.trade.free) free else if (host.trade.ready) ad else "지금은 광고가 없어요"
    private val gifts get() = host.trade.free || host.trade.ready

    private fun controls() {
        ui.round("멈춤", ui.w - .85f, ui.high - .66f, .46f, { stall?.cancel(); show(Over.PAUSE) }) { x, y, r -> for (s in intArrayOf(-1, 1)) kit.box(x + s * r * .3f - r * .13f, y - r * .42f, r * .26f, r * .84f, Ink.PAPER) }
    }

    private fun logo() {
        val a = min(1f, since * 2.4f) * min(1f, max(0f, (1.9f - since) * 3f)); val y = ui.h * .54f
        kit.draw(kit.picture("bar"), ui.w / 2, y, 6.2f, 1.75f, 0f, Ink.RED, a); ui.title("EL STUDIO", ui.w / 2, y, .8f, Ink.PAPER, alpha = a)
        repeat(3) { waiting.removeFirstOrNull()?.let(kit::picture) }
        if (since > 1.95f && waiting.isEmpty()) go(Place.TITLE)
    }
    private fun cover(name: String, alpha: Float) { val p = kit.picture(name); val k = max(ui.w / p.regionWidth, ui.h / p.regionHeight); kit.draw(p, ui.w / 2, ui.h / 2, p.regionWidth * k, p.regionHeight * k, 0f, Color.WHITE, alpha) }
    private fun title() {
        val p = kit.picture("title"); val broad = ui.w > ui.h * .72f; val k = max(ui.w / p.regionWidth, ui.h / p.regionHeight) * 1.02f; val pw = p.regionWidth * k; val ph = p.regionHeight * k
        kit.draw(p, ui.w / 2 + sin(since * .5f) * (pw - ui.w) * .3f, ui.h - ph / 2 + if (broad) (ph - ui.h) * .4f else 0f, pw, ph)
        kit.batch.setColor(Ink.NIGHT.r, Ink.NIGHT.g, Ink.NIGHT.b, .9f); kit.batch.draw(kit.fade, 0f, 7.4f, ui.w, -7.4f)
        val c = if (broad) ui.w * .72f else ui.w / 2; val drop = Interpolation.bounceOut.apply(min(1f, since / .7f)); val y = ui.high - 2.3f
        ui.fit("logo", ui.w / 2, y + (1 - drop) * 6f, 9f, 4.3f)
        val b = ui.low + .3f; val going = stall != null
        if (going) { val q = stall!!.run; ui.button("이어 하기", "이어 하기", c, b + 3.75f, 6.4f, 1.55f, small = "${q.night}번째 저녁") { go(Place.PLAY); onward() }; ui.button("새로 하기", "새로 하기", c, b + 5.35f, 4.4f, 1.05f, Ink.BLUE) { start() } }
        else ui.button("게임 시작", "게임 시작", c, b + 3.75f, 6.4f, 1.65f, small = if (save.runs > 0) "최고 %,d점 · ${save.nights}저녁".format(save.best) else "") { start() }
        ui.button("가게", "가게", c - 2.62f, b + 2.1f, 2.5f, 1.2f, Ink.GREEN, icon = "coin") { page = 0; show(Over.SHOP) }
        ui.button("과제", "과제", c, b + 2.1f, 2.5f, 1.2f, Ink.GREEN, icon = "knack5") { tasks.turn(); show(Over.GOALS) }
        ui.button("손님 장부", "장부", c + 2.62f, b + 2.1f, 2.5f, 1.2f, Ink.BLUE, icon = "guest2h") { page = 0; show(Over.BOOK) }
        if (Gear.entries.any { save[it] < it.most && save.coins >= it.cost(save[it]) } || Cart.entries.any { !save.has(it) && save.coins >= it.price }) kit.draw(kit.disc, c - 1.5f, b + 2.6f, .34f, .34f, 0f, Ink.GOLD)
        for ((n, o) in listOf("놀이 방법" to Over.HOW, "설정" to Over.SETTINGS, "만든 이들" to Over.CREDITS).withIndex()) ui.link(o.first, o.first, c + (n - 1) * 2.7f, b + .75f, .4f, Ink.PAPER) { show(o.second) }
    }

    private fun paused(dt: Float) {
        ui.cover(); val c = ui.w / 2; val m = ui.h / 2; ui.panel(c, m, 8.2f, 12.2f); ui.title("잠깐 멈춤", c, m + 5f, .85f, Ink.DARK)
        ui.button("계속하기", "계속하기", c, m + 3.45f, 5.8f, 1.5f) { onward() }
        tasks.rows(c, m + 1.95f, 6.9f, .84f, dt)
        toggles(c, m - 1.2f)
        ui.button("놀이 방법", "놀이 방법", c, m - 2.95f, 5.8f, 1.15f, Ink.BLUE) { show(Over.HOW) }
        ui.button("처음 화면으로", "처음 화면으로", c, m - 4.4f, 5.8f, 1.15f, Ink.DARK) { go(Place.TITLE) }
    }
    private fun toggles(c: Float, y: Float) {
        fun one(n: Int, label: String, on: Boolean, flip: () -> Unit) = ui.button(label, label, c + (n - 1) * 1.98f, y, 1.85f, 1.15f, if (on) Ink.GREEN else Ink.ASH, Ink.PAPER, small = if (on) "켜짐" else "꺼짐", act = flip)
        one(0, "소리", ears.sounds) { ears.sounds = !ears.sounds; host.write("sound", if (ears.sounds) "on" else "off") }
        one(1, "음악", ears.music) { ears.music = !ears.music; host.write("music", if (ears.music) "on" else "off") }
        one(2, "진동", ears.shakes) { ears.shakes = !ears.shakes; host.write("feel", if (ears.shakes) "on" else "off") }
    }

    // ---- After an evening
    /** One of three things to learn. An ad brings three others. */
    private fun learn() {
        ui.cover(min(.78f, opened * 4f)); val s = stall!!; val r = s.run; val c = ui.w / 2; val w = min(9.6f, ui.w - .3f); val m = ui.h / 2
        ui.title("${r.night}번째 저녁 장사 끝", c, m + 6.6f, .8f, Ink.GOLD, within = w); ui.words("번 돈 ${r.earned}원 · 목표 ${r.goal}원", c, m + 5.7f, .44f, Ink.PAPER); ui.title("하나를 배워요", c, m + 4.6f, .56f, Ink.CREAM)
        val h = 2.35f
        for ((i, o) in offers.withIndex()) { val cy = m + 2.9f - h * i; val slide = Interpolation.pow3Out.apply(min(1f, max(0f, opened * 3f - i * .3f))); val x = c + (1 - slide) * 11f; val p = ui.spot("배우기 ${Words.name(o)}", x - w / 2, cy - h / 2 + .08f, w, h - .16f) { r.add(o); ears.sound("part"); keep(); r.next(); s.meet(); show(Over.NONE) }; val k = 1 - p * .03f
            kit.draw(kit.picture("bar"), x + .08f, cy - .13f, w * k, (h - .22f) * k, 0f, Color.BLACK, .6f); kit.draw(kit.picture("bar"), x, cy, w * k, (h - .22f) * k, 0f, Ink.CREAM); ui.fit("knack${o.ordinal}", x - w / 2 + 1.4f, cy + .02f, 1.75f, 1.75f); ui.title(Words.name(o), x - w / 2 + 2.6f, cy + .42f, .62f, Ink.DARK, Align.left); ui.words(Words.effect(o), x - w / 2 + 2.6f, cy - .30f, .38f, Ink.CARD, Align.left, within = w - 3.2f)
            if (o.most > 1) for (n in 0 until o.most) kit.draw(kit.disc, x + w / 2 - .55f - (o.most - 1 - n) * .32f, cy + .62f, .22f, .22f, 0f, if (n < r[o]) Ink.RED else Ink.ASH, if (n < r[o]) 1f else .6f) }
        if (!fresh && offers.isNotEmpty()) ui.button("다른 것", "다른 것 보기", c, m - 4.5f, 5.6f, 1.2f, Ink.GREEN, small = gift("광고 없이", "광고 보기"), on = gifts) { reward { fresh = true; opened = 0f; offers = r.offers() } }
        if (offers.isEmpty()) ui.button("다음 저녁", "다음 저녁", c, m, 6.6f, 1.6f) { r.next(); s.meet(); show(Over.NONE) }
        ui.words("다음 저녁 목표 ${Rules.goal(r.night + 1)}원", c, m - 5.75f, .38f, Ink.ASH)
    }

    private fun lost() {
        ui.cover(min(.6f, opened * 3f)); val r = stall!!.run; val c = ui.w / 2; val m = ui.h / 2; ui.panel(c, m, 7.8f, 9.2f); ui.title("${r.goal - r.earned}원이 모자랐어요", c, m + 3.4f, .74f, Ink.DARK, within = 7f)
        ui.fit("guest7a", c, m + 1.2f + sin(opened * 5f) * .08f, 3.4f, 3.2f); ui.words("${r.night}번째 저녁 · ${r.earned} / ${r.goal}원", c, m - .95f, .42f, Ink.CARD)
        ui.button("조금 더", "${Rules.MORE.toInt()}초 더 장사하기", c, m - 2.2f, 6.6f, 1.6f, small = gift("광고 없이", "광고 보기"), on = gifts) { reward { revived = true; r.revive(); stall!!.again(); show(Over.NONE); jot() } }
        ui.link("끝내기", "끝내기", c, m - 3.75f, .46f, Ink.DARK) { finish() }
    }

    private fun result(dt: Float) {
        ui.cover(.6f); val r = stall!!.run; val c = ui.w / 2; val m = ui.h / 2 + .2f; ui.panel(c, m, 8.4f, 14.7f); if (opened > 1.9f) tasks.turn()
        ui.title("점수", c, m + 6.3f, .5f, Ink.BLUE); val t = Interpolation.pow3Out.apply(min(1f, opened / .9f)); ui.title(commas((r.score * t + .01f).toInt()), c, m + 5.2f, 1.3f, Ink.DARK, within = 7.4f)
        if (beat) { kit.draw(kit.picture("bar"), c, m + 4.15f, 3f, .8f, 0f, Ink.RED); ui.title("새 기록", c, m + 4.15f, .44f) } else ui.words("최고 %,d".format(save.best), c, m + 4.15f, .38f, Ink.BLUE)
        ui.words("지나온 저녁 ${r.night - 1}  ·  가장 긴 연속 ${r.bestChain}", c, m + 3.4f, .36f, Ink.BLUE, within = 7f)
        if (news.isNotEmpty()) { val w = 2.1f + min(6, news.size) * .85f; ui.words("처음 온 손님", c - w / 2, m + 2.5f, .32f, Ink.RED, Align.left); for ((n, g) in news.take(6).withIndex()) ui.fit("guest${g.ordinal}h", c - w / 2 + 2.5f + n * .85f, m + 2.55f, .85f, .9f) }
        else { val had = Knack.entries.filter { r[it] > 0 }; for ((n, k) in had.take(8).withIndex()) ui.fit("knack${k.ordinal}", c + (n - (min(8, had.size) - 1) / 2f) * .95f, m + 2.55f, .8f, .8f) }
        tasks.rows(c, m + 1.6f, 6.9f, .82f, dt)
        val all = earned * (if (doubled) 2 else 1); shownCoins += (all - shownCoins) * min(1f, dt * 6f); ui.fit("coin", c - 1f, m - 1.1f, .75f, .75f); ui.title("+${(shownCoins + .5f).toInt()}", c - .35f, m - 1.1f, .64f, Ink.RED, Align.left)
        if (!doubled) ui.button("두 배로 받기", "두 배로 받기", c, m - 2.25f, 5.6f, 1.15f, Ink.GREEN, small = gift("광고 없이", "광고 보기"), on = gifts) { reward { doubled = true; save.earn(earned); keep(); ears.sound("paid", 1f, 1.2f) } }
        ui.button("다시 하기", "다시 하기", c, m - 3.7f, 6.6f, 1.4f) { between { start() } }
        ui.button("배우고 시작", "하나 배우고 시작하기", c, m - 5.05f, 6.6f, 1.1f, Ink.BLUE, small = gift("기술 하나를 더 가지고 시작해요", "광고 보고 기술 하나 더"), on = gifts) { reward { start(true) } }
        ui.link("가게", "가게", c - 1.7f, m - 6.2f, .42f, Ink.DARK) { between { stall = null; page = 0; go(Place.TITLE); show(Over.SHOP) } }
        ui.link("처음으로", "처음으로", c + 1.7f, m - 6.2f, .42f, Ink.DARK) { home() }
    }

    // ---- Pages over the title
    private fun page(name: String): Float { ui.cover(1f); cover("land0", .28f); val y = ui.high - .95f; ui.title(name, ui.w / 2, y, .8f); ui.round("돌아가기", .95f, y, .55f, { back() }) { x, y0, r -> kit.line(x + r * .22f, y0 + r * .42f, x - r * .24f, y0, r * .2f, Ink.PAPER); kit.line(x - r * .24f, y0, x + r * .22f, y0 - r * .42f, r * .2f, Ink.PAPER) }; return y }
    /** What there is to try, and how much of it is done. */
    private fun trying() {
        val top = page("과제"); ui.fit("coin", ui.w - 2.3f, top, .8f, .8f); ui.title(commas(save.coins), ui.w - 1.8f, top, .5f, Ink.GOLD, Align.left, within = 1.6f); val c = ui.w / 2; val w = min(9.4f, ui.w - .5f); val tall = min(3.2f, (top - ui.low - 4.6f) / Goals.OPEN)
        if (goals.all) { ui.panel(c, top - 3.4f, w, 3.4f); ui.title("과제를 모두 끝냈어요", c, top - 3.4f, .62f, Ink.DARK, within = w - 1f) }
        for (i in 0 until Goals.OPEN) {
            val g = goals[i] ?: continue; val y = top - 1.2f - tall * (i + .5f); val x = c - w / 2 + .75f; val far = max(0, goals.far(i)); val long = w - 4.2f; ui.panel(c, y, w, tall - .22f)
            ui.title(Words.goal(g), x, y + tall * .2f, .45f, Ink.DARK, Align.left, within = long); kit.box(x, y - tall * .06f, long, .16f, Ink.ASH, .45f); if (far > 0) kit.box(x, y - tall * .06f, long * far / g.need, .16f, Ink.GREEN)
            if (g.need > 1) ui.words("${commas(far)} / ${commas(g.need)}", x, y - tall * .22f, .33f, Ink.BLUE, Align.left)
            ui.fit("coin", c + w / 2 - 2.35f, y + tall * .2f, .62f, .62f); ui.title("+${g.pay}", c + w / 2 - 1.95f, y + tall * .2f, .44f, Ink.RED, Align.left)
            ui.button("넘기기 ${i + 1}", "넘기기", c + w / 2 - 1.75f, y - tall * .17f, 2.4f, .95f, Ink.GREEN, small = gift("보상 없이", "광고 보기"), on = gifts) { reward { goals.skip(i); keep(); ears.sound("part") } }
        }
        val y = top - 1.2f - tall * Goals.OPEN - .9f; val each = Goal.entries.size; val cols = 10; ui.words("끝낸 과제 ${goals.finished} / $each", c, y, .42f, Ink.PAPER)
        for (i in 0 until each) kit.draw(kit.disc, c + (i % cols - (cols - 1) / 2f) * .74f, y - .95f - (i / cols) * .74f, .5f, .5f, 0f, if (i < goals.finished) Ink.GOLD else Ink.ASH, if (i < goals.finished) 1f else .4f)
    }
    private fun shop() {
        val top = page("가게"); ui.fit("coin", ui.w - 2.3f, top, .8f, .8f); ui.title(commas(save.coins), ui.w - 1.8f, top, .5f, Ink.GOLD, Align.left, within = 1.6f); val c = ui.w / 2; val w = min(9.4f, ui.w - .5f)
        for ((n, s) in listOf("도구", "수레").withIndex()) ui.button(s, s, c + (n - .5f) * w / 2, top - 1.45f, w / 2 - .15f, 1f, if (page == n) Ink.RED else Ink.DARK) { page = n }
        val high = top - 2.15f
        if (page == 1) {
            val h = min(5.2f, (high - ui.low - .2f) / 3)
            for (t in Cart.entries) { val x = c + (t.ordinal % 2 - .5f) * w / 2; val y = high - h * (t.ordinal / 2 + .5f); val own = save.has(t); val used = save.cart == t; ui.panel(x, y, w / 2 - .14f, h - .2f, if (used) Ink.PAPER else if (own) Ink.CREAM else Ink.ASH); ui.fit("cart${t.ordinal}", x, y + h * .205f + if (used) kotlin.math.abs(sin(since * 4f)) * .1f else 0f, w / 2 - .9f, h * .44f)
                ui.title(Words.name(t), x, y - h * .085f, .48f, Ink.DARK, within = w / 2 - .7f); ui.words(Words.effect(t), x, y - h * .18f, .29f, Ink.CARD, within = w / 2 - .6f)
                if (used) ui.title("쓰는 중", x, y - h * .345f, .44f, Ink.RED) else if (own) ui.button("쓰기 ${Words.name(t)}", "쓰기", x, y - h * .345f, 2.6f, min(.95f, h * .19f), Ink.GREEN) { save.use(t); ears.sound("came", .6f); keep() } else ui.button("사기 ${Words.name(t)}", "${t.price}", x, y - h * .345f, 2.6f, min(.95f, h * .19f), if (save.coins >= t.price) Ink.RED else Ink.DARK, icon = "coin") { if (save.buy(t)) { ears.sound("won"); keep() } else ears.sound("wrong", .5f) } }
        } else { val tall = min(3.1f, (high - ui.low - .2f) / Gear.entries.size)
            for ((n, g) in Gear.entries.withIndex()) { val l = save[g]; val y = high - tall * (n + .5f); ui.panel(c, y, w, tall - .2f); ui.fit("gear$n", c - w / 2 + 1.25f, y, 1.7f, tall - .7f); val x = c - w / 2 + 2.3f; ui.title(Words.name(g), x, y + tall * .22f, .56f, Ink.DARK, Align.left); ui.words(Words.effect(g, max(1, l)), x, y - .06f, .38f, Ink.CARD, Align.left, within = w - 5.3f)
                for (i in 0 until g.most) kit.draw(kit.disc, x + .1f + i * .32f, y - tall * .26f, .22f, .22f, 0f, if (i < l) Ink.RED else Ink.ASH, if (i < l) 1f else .6f)
                if (l < g.most) ui.button("사기 ${Words.name(g)}", "${g.cost(l)}", c + w / 2 - 1.4f, y, 2.15f, 1.15f, if (save.coins >= g.cost(l)) Ink.RED else Ink.DARK, icon = "coin") { if (save.buy(g)) { ears.sound("part"); keep() } else ears.sound("wrong", .5f) } else ui.title("다 갖춤", c + w / 2 - 1.35f, y, .4f, Ink.BLUE) } }
    }
    /** Who has been served, and what they are like. */
    private fun book() {
        val top = page("손님 장부"); val c = ui.w / 2; val w = min(9.6f, ui.w - .3f); val h = min(2.35f, (top - ui.low - 1.1f) / Guest.entries.size)
        for (g in Guest.entries) { val y = top - 1f - h * (g.ordinal + .5f); val n = save.guests[g.ordinal]; val known = n > 0; kit.draw(kit.picture("bar"), c, y, w, h - .14f, 0f, if (known) Ink.CREAM else Ink.ASH); val x = c - w / 2
            ui.fit("guest${g.ordinal}" + if (known) "h" else "", x + 1.35f, y + .02f, 1.8f, h - .3f, if (known) Color.WHITE else Ink.NIGHT); ui.title(if (known) Words.name(g) else "?", x + 2.6f, y + h * .16f, .52f, Ink.DARK, Align.left); ui.words(if (known) Words.trait(g) else "${g.from}번째 저녁부터 와요", x + 2.6f, y - h * .17f, .36f, if (known) Ink.CARD else Ink.DARK, Align.left, within = w - 4.9f); if (known) ui.title("%,d번".format(n), x + w - .5f, y, .44f, Ink.RED, Align.right, within = 1.8f) }
    }
    private fun settings() {
        val top = page("설정"); val c = ui.w / 2; ui.panel(c, top - 6.8f, min(8.8f, ui.w - .5f), 11.6f); toggles(c, top - 2.4f)
        ui.title("광고 영구 제거", c, top - 4.35f, .62f, Ink.DARK); ui.words("판 사이 광고가 사라지고, 더 장사하기와", c, top - 5.1f, .37f, Ink.BLUE, within = 7.8f); ui.words("다른 것 보기를 광고 없이 바로 쓸 수 있어요", c, top - 5.6f, .37f, Ink.BLUE, within = 7.8f)
        if (host.trade.free) ui.title("광고가 없는 상태예요", c, top - 6.75f, .5f, Ink.RED) else ui.button("광고 없애기", host.trade.offer, c, top - 6.75f, 6.4f, 1.2f, if (host.trade.open) Ink.RED else Ink.ASH, on = host.trade.open) { host.trade.buy() }
        ui.link("구매 복원", "구매 복원", c, top - 7.8f, .38f, Ink.BLUE) { host.trade.restore() }
        ui.button("개인정보처리방침", "개인정보처리방침", c, top - 9.4f, 6.4f, 1.15f, Ink.BLUE) { host.open("https://jeiel85.github.io/bungeoppang/privacy.html") }
        ui.button("기록 지우기", "기록 지우기", c, top - 10.8f, 6.4f, 1.15f, Ink.DARK) { show(Over.WIPE) }
        ui.words("붕어빵 ${host.version}", c, top - 12f, .34f, Ink.ASH)
    }
    private fun wipe() {
        ui.cover(1f); cover("land0", .28f); val c = ui.w / 2; val m = ui.h / 2; ui.panel(c, m, 8f, 6.4f); ui.title("기록을 지울까요?", c, m + 2f, .66f, Ink.DARK); ui.words("기록, 동전, 과제, 가게에서 산 것이 모두 처음으로 돌아가요", c, m + 1.15f, .36f, Ink.BLUE, within = 7f)
        ui.button("지우기", "지우기", c, m - .1f, 5.6f, 1.25f) { save.wipe(); goals.wipe(); tasks.hush(); stall = null; keep(); jot(); show(Over.SETTINGS) }; ui.button("그만두기", "그만두기", c, m - 1.7f, 5.6f, 1.25f, Ink.BLUE) { show(Over.SETTINGS) }
    }
    private fun how() {
        val top = page("놀이 방법"); val c = ui.w / 2; val rows = listOf(
            Triple("fish0", "굽기", listOf("빈 틀을 쓸면 반죽을 붓고, 노릇해지면", "다시 쓸어 뒤집고, 또 노릇해지면 꺼내요")),
            Triple("fish2", "노릇한 때", listOf("막대가 금빛에 있을 때 쓸어요", "이르면 덜 익고, 늦으면 까맣게 타요")),
            Triple("guest1h", "손님", listOf("원하는 맛이 식힘망에 있으면 저절로 가져가요", "빨리 줄수록 덤을 더 받아요")),
            Triple("coin", "연속", listOf("노릇하게 할 때마다 연속이 쌓여 비싸져요", "한 번 놓치면 처음부터 다시 쌓아요")),
            Triple("guest7", "길고양이", listOf("식힘망의 붕어빵을 훔쳐 먹어요", "고양이를 누르면 쫓아요")))
        val h = min(3.3f, (top - ui.low - 1.3f) / rows.size); val w = min(9.4f, ui.w - .5f)
        for ((n, r) in rows.withIndex()) { val y = top - 1.1f - h * (n + .5f); ui.panel(c, y, w, h - .24f); val x = c - w / 2; ui.fit(r.first, x + 1.45f, y, 1.9f, h - .9f); ui.title(r.second, x + 2.75f, y + h * .2f, .52f, Ink.DARK, Align.left, within = 5.9f); r.third.forEachIndexed { k, s -> ui.words(s, x + 2.75f, y - h * (if (rows.size > 5) .01f else .05f) - k * min(.54f, h * .24f), .36f, Ink.BLUE, Align.left, within = 5.9f) } }
    }
    private fun credits() {
        val top = page("만든 이들"); val c = ui.w / 2; ui.panel(c, top - 6.1f, min(9.2f, ui.w - .5f), 9.8f); var y = top - 2f
        for ((a, b) in listOf("만든 곳" to listOf("EL Studio"), "그림" to listOf("이미지 생성 도구로 그리고 손질함"), "소리와 음악" to listOf("게임을 위해 직접 합성함"), "글꼴" to listOf("Black Han Sans, Pretendard (SIL OFL 1.1)"), "만드는 데 쓴 것" to listOf("libGDX (Apache 2.0)", "Google Mobile Ads, Google Play Billing"))) { ui.title(a, c, y, .46f, Ink.DARK); y -= .62f; for (s in b) { ui.words(s, c, y, .34f, Ink.BLUE, within = 8.2f); y -= .52f }; y -= .5f }
    }
    override fun dispose() { ears.dispose(); kit.dispose() }
}
