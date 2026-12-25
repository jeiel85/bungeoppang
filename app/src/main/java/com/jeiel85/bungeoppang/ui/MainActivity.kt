package com.jeiel85.bungeoppang.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.jeiel85.bungeoppang.R
import com.jeiel85.bungeoppang.core.*
import java.util.Locale
import kotlin.math.exp
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    private lateinit var stall: Stall
    private val kept by lazy { getSharedPreferences("play", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        stall = Stall(kept.getString("stall", "").orEmpty())
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        setContent {
            var on by remember { mutableStateOf(kept.getBoolean("sound", true)) }
            sound.on = on
            MaterialTheme(darkColorScheme(primary = FIRE, onPrimary = PALE, surface = PANEL, onSurface = PALE)) {
                Table(stall, sound, on, setSound = { on = !on; kept.edit { putBoolean("sound", on) } }, save = ::save)
            }
        }
    }
    /** The stall is written down as it stands, breads in the molds and all: time only goes on while it is on the screen. */
    private fun save() = kept.edit { putString("stall", stall.log) }
    override fun onPause() { save(); super.onPause() }
    /** (Under a see-through window the stall is paused but still drawn, and time still goes: what happened since is written down when it goes out of sight.) */
    override fun onStop() { save(); super.onStop() }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

private const val RULES = "빈 틀을 누르면 반죽을 부어요.\n\n" +
    "틀 아래 막대의 동그라미가 초록 칸에 들어오면 아래쪽이 다 익은 거예요. 틀을 눌러 뒤집고, 다시 초록 칸에 들어오면 눌러서 선반으로 꺼내요.\n\n" +
    "주황 칸까지 두면 진하게 구워져서 300원을 덜 받아요. 막대 끝까지 두면 타서, 눌러서 버려야 해요.\n\n" +
    "손님을 누르면 말풍선에 적힌 만큼 선반에서 건네요. 선반에 다 있을 때만 건넬 수 있어요. 손님은 얼마든지 기다려요.\n\n" +
    "선반이 찼을 때는 선반의 붕어빵을 눌러 먹어서 자리를 내요.\n\n" +
    "그날 손님이 모두 다녀가면 하루가 끝나요. 번 돈으로 틀과 선반을 늘릴 수 있어요. 셋째 날부터는 슈크림을 찾는 손님도 와요.\n\n" +
    "앱을 닫아 둔 동안에는 시간이 가지 않아요."

private fun won(n: Int) = String.format(Locale.US, "%,d원", n)
private fun order(wants: IntArray) = KINDS.indices.filter { wants[it] > 0 }.joinToString(", ") { "${KINDS[it]} ${wants[it]}개" }

/**
 * The whole stall: guests at the counter, the shelf, the molds on the fire.
 * `open`, `paid` and `frozen` are asked for by the previews only: a sheet lying open, a guest who has just paid (seat and won), and time standing still.
 */
@Composable
fun Table(stall: Stall, sound: Sounds, soundOn: Boolean, setSound: () -> Unit, save: () -> Unit, open: String = "", paid: Pair<Int, Int>? = null, frozen: Boolean = false) {
    /** Counts the ticks and touches, which the screen cannot see by itself: read here so that everything below is looked at again after each. */
    var beat by remember { mutableIntStateOf(0) }
    beat
    /** The filling that is poured next. */
    var kind by rememberSaveable { mutableIntStateOf(RED) }
    if (!stall.pours(kind)) kind = RED
    var sheet by rememberSaveable { mutableStateOf(open) }
    /** The time of the frame being drawn, and when things last happened that are shown for a moment: a mold turned or touched too early, a guest who could not be served, the shelf found full, a guest paying. */
    var now by remember { mutableLongStateOf(0L) }
    val turned = remember { LongArray(MOLDS + MOLD_COSTS.size) }; val early = remember { LongArray(MOLDS + MOLD_COSTS.size) }; val refused = remember { LongArray(SEATS) }
    var full by remember { mutableLongStateOf(0L) }
    /** Seat, won and when, of the guests who have just paid. */
    val pays = remember { mutableStateListOf<Triple<Int, Int, Long>>().apply { paid?.let { add(Triple(it.first, it.second, -250_000_000L)) } } }
    var ended by remember { mutableStateOf(stall.over) }

    // Time: ten ticks a second while the stall is on the screen and nothing lies over it.
    val paused = sheet != "" || stall.over
    LaunchedEffect(paused) {
        if (frozen) return@LaunchedEffect
        var last = 0L; var owed = 0f
        while (true) withFrameNanos { t ->
            // (After being away the clock has run on: a frame counts for a quarter of a second at most.)
            if (last != 0L && !paused) { owed += ((t - last) / 1e9f).coerceAtMost(.25f); var went = false; while (owed >= 1f / TICKS) { stall.step(); owed -= 1f / TICKS; went = true }; if (went) beat++ }
            last = t; now = t; pays.removeAll { t - it.third > 1_400_000_000L }
        }
    }
    LaunchedEffect(stall.over) { if (stall.over && !ended) { ended = true; save(); sound.day() } else if (!stall.over) ended = false }

    fun touch(n: Int) {
        when (stall.touch(n, kind)) {
            Did.POURED -> sound.pour(); Did.TURNED -> { sound.turn(); turned[n] = now }; Did.TAKEN -> sound.take(); Did.TOSSED -> sound.toss()
            Did.EARLY -> early[n] = now; Did.FULL -> { full = now; sound.nope() }; Did.NOTHING -> Unit
        }
        beat++
    }
    fun serve(seat: Int) { val pay = stall.serve(seat); if (pay > 0) { sound.pay(); pays.add(Triple(seat, pay, now)); save() } else if (stall.guests.any { it.seat == seat }) { refused[seat] = now; sound.nope() }; beat++ }

    val art = Art(ImageBitmap.imageResource(R.drawable.bread), ImageBitmap.imageResource(R.drawable.mold), ImageBitmap.imageResource(R.drawable.bag),
        listOf(ImageBitmap.imageResource(R.drawable.guest_1), ImageBitmap.imageResource(R.drawable.guest_2), ImageBitmap.imageResource(R.drawable.guest_3)))
    val d = LocalDensity.current.density
    /** The size of the letters in a guest's bubble: they grow with the phone's letter size only so far, so that the count at the end is never cut off in a seat's width. */
    val order = with(LocalDensity.current) { (14 * fontScale.coerceAtMost(1.3f)).dp.toSp() }
    val roof = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxSize().background(NIGHT)) {
        Canvas(Modifier.fillMaxWidth().height(roof + 30.dp)) { awning(d) }
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val wide = maxWidth > maxHeight * 1.15f
            /** A low window: the shelf is made flatter, so that the guests keep their faces. */
            val low = maxHeight < 560.dp

            val top: @Composable () -> Unit = {
                Row(Modifier.fillMaxWidth().padding(top = 30.dp, start = 16.dp, end = 6.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                    // (The words give way before the buttons do: in a narrow window or with large letters they are cut short.)
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text("${stall.day}일째", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = PALE, maxLines = 1)
                        Text("손님 ${stall.served}/${guestsOn(stall.day)}", Modifier.padding(start = 10.dp), fontSize = 14.sp, color = PALE.copy(alpha = .75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(won(stall.coins), Modifier.padding(end = 4.dp).semantics { contentDescription = "가진 돈 ${won(stall.coins)}" }, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = FILLINGS[CREAM], maxLines = 1)
                    Act(Icons.AutoMirrored.Outlined.HelpOutline, "놀이 방법") { sheet = "rules" }
                    Act(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", setSound)
                }
            }
            val counter: @Composable (Modifier) -> Unit = { m ->
                Column(m) {
                    Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp)) {
                        for (seat in 0 until SEATS) {
                            val g = stall.guests.firstOrNull { it.seat == seat }; val can = stall.has(seat)
                            val says = if (g == null) "빈 자리 ${seat + 1}" else "손님 ${seat + 1}: ${order(g.wants)}" + if (can) ", 건넬 수 있음" else ""
                            Box(Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null, g != null, role = Role.Button) { serve(seat) }.semantics { contentDescription = says }, contentAlignment = Alignment.BottomCenter) {
                                if (g != null) Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    // What they want, in a bubble that shakes its head when the shelf does not hold it yet and lights up when it does.
                                    Column(Modifier.padding(top = 2.dp).graphicsLayer { val age = (now - refused[seat]) / 1e9f; if (refused[seat] != 0L && age < .4f) translationX = sin(age * 45f) * (1 - age / .4f) * 5f * d },
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        Column(Modifier.clip(RoundedCornerShape(10.dp)).background(PALE).border(2.dp, if (can) GOOD else PALE, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                                            for (k in KINDS.indices) if (g.wants[k] > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(Modifier.size(9.dp).background(FILLINGS[k], CircleShape).border(1.dp, PANEL.copy(alpha = .5f), CircleShape))
                                                Text("${KINDS[k]} ${g.wants[k]}", Modifier.padding(start = 5.dp), fontSize = order, fontWeight = FontWeight.SemiBold, color = PANEL, maxLines = 1)
                                            }
                                        }
                                        Canvas(Modifier.size(width = 14.dp, height = 6.dp)) { tail(PALE) }
                                    }
                                    Image(art.guests[g.who], null, Modifier.weight(1f).fillMaxWidth().padding(top = 2.dp), alignment = Alignment.BottomCenter, contentScale = ContentScale.Fit)
                                }
                                // A guest who has just paid: the bag they leave with, and what they paid, rising and fading.
                                pays.lastOrNull { it.first == seat }?.let { (_, pay, at) ->
                                    Column(Modifier.align(Alignment.Center).graphicsLayer { val age = ((now - at) / 1e9f).coerceIn(0f, 1.4f); translationY = -age * 26f * d; alpha = (1.4f - age).coerceIn(0f, 1f) },
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        Image(art.bag, null, Modifier.height(46.dp), contentScale = ContentScale.Fit)
                                        Text("+${won(pay)}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = FILLINGS[CREAM])
                                    }
                                }
                            }
                        }
                    }
                    Canvas(Modifier.fillMaxWidth().height(12.dp)) { plank(d) }
                    // The shelf: what is ready to hand over. A touch on a bread eats it.
                    // (Taken out here, as words and a number: a description that only held the stall itself would be taken for unchanged, and what is read out would stay as it was.)
                    val on = KINDS.indices.joinToString(", ") { k -> "${KINDS[k]} ${stall.tray.count { it.kind == k }}개" }; val places = stall.shelf
                    Row(Modifier.fillMaxWidth().height(if (low) 38.dp else 50.dp).background(WOOD_DARK.copy(alpha = .55f)).padding(horizontal = 8.dp)
                        .graphicsLayer { val age = (now - full) / 1e9f; if (full != 0L && age < .4f) translationX = sin(age * 45f) * (1 - age / .4f) * 6f * d }
                        .semantics { contentDescription = "선반: $on, 자리 $places" }, verticalAlignment = Alignment.CenterVertically) {
                        for (place in 0 until stall.shelf) {
                            val b = stall.tray.getOrNull(place)
                            val says = if (b == null) "선반 ${place + 1}: 빈 자리" else "선반 ${place + 1}: ${KINDS[b.kind]}" + if (b.dark) ", 진하게 구움" else ""
                            Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 1.dp).clickable(remember { MutableInteractionSource() }, null, b != null, role = Role.Button) { if (stall.eat(place)) { sound.take(); beat++ } }
                                .semantics { contentDescription = says }, contentAlignment = Alignment.Center) {
                                if (b == null) Box(Modifier.fillMaxWidth(.8f).height(4.dp).background(Color.Black.copy(alpha = .22f), CircleShape))
                                else {
                                    Image(art.bread, null, Modifier.fillMaxWidth().padding(vertical = 4.dp), contentScale = ContentScale.Fit, colorFilter = tint(if (b.dark) BROWN else GOLDEN))
                                    Box(Modifier.align(Alignment.TopStart).padding(top = 5.dp).size(9.dp).background(FILLINGS[b.kind], CircleShape).border(1.dp, PALE.copy(alpha = .8f), CircleShape))
                                }
                            }
                        }
                    }
                    Canvas(Modifier.fillMaxWidth().height(9.dp)) { plank(d) }
                }
            }
            val fire: @Composable (Modifier, Int) -> Unit = { m, across ->
                BoxWithConstraints(m.padding(horizontal = 10.dp, vertical = 6.dp).clip(RoundedCornerShape(16.dp)).background(IRON).padding(6.dp), contentAlignment = Alignment.Center) {
                    val rows = (stall.molds.size + across - 1) / across
                    // A mold with its bar is five wide and four tall: as large as fits.
                    val cell = minOf(maxWidth / across, maxHeight / rows * 1.25f)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        for (r in 0 until rows) Row {
                            for (n in r * across until minOf((r + 1) * across, stall.molds.size)) {
                                val mold = stall.molds[n]
                                Griddle(n, mold.stage, mold.kind, mold.under, mold.over, art, { now }, turned[n], early[n], Modifier.width(cell).height(cell / 1.25f)) { touch(n) }
                            }
                        }
                    }
                }
            }
            val pick: @Composable (Modifier) -> Unit = { m ->
                // What to do next, said only until the first bread has been sold; from the day cream is asked for, the choice of filling.
                val hint = if (stall.ever > 0 || stall.over) "" else if (stall.guests.any { stall.has(it.seat) }) "손님을 눌러 건네세요"
                    else if (stall.molds.any { it.stage != EMPTY && done(it.under) != RAW }) "동그라미가 초록 칸에 온 틀을 누르세요" else if (stall.molds.all { it.stage == EMPTY } && stall.tray.isEmpty()) "빈 틀을 눌러 반죽을 부으세요" else ""
                // (With nothing to say and nothing to choose, the row gives its room to the molds.)
                Row(m.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 8.dp).heightIn(min = if (hint == "" && !stall.pours(CREAM)) 0.dp else 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    if (stall.pours(CREAM)) {
                        Text("속", Modifier.padding(end = 10.dp), fontSize = 14.sp, color = PALE.copy(alpha = .75f))
                        for (k in KINDS.indices) Row(Modifier.padding(horizontal = 4.dp).height(40.dp).clip(RoundedCornerShape(20.dp)).background(if (k == kind) PALE else PALE.copy(alpha = .1f))
                            .selectable(k == kind, role = Role.RadioButton) { kind = k }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(11.dp).background(FILLINGS[k], CircleShape).border(1.dp, (if (k == kind) PANEL else PALE).copy(alpha = .6f), CircleShape))
                            Text(KINDS[k], Modifier.padding(start = 7.dp), fontSize = 15.sp, fontWeight = if (k == kind) FontWeight.SemiBold else FontWeight.Normal, color = if (k == kind) PANEL else PALE, maxLines = 1)
                        }
                    } else Text(hint, fontSize = 15.sp, color = PALE.copy(alpha = .85f), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }

            if (wide) Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxHeight()) { top(); counter(Modifier.weight(1f)) }
                Column(Modifier.weight(1.1f).fillMaxHeight().padding(top = 30.dp)) { fire(Modifier.weight(1f).fillMaxWidth(), 3); pick(Modifier) }
            } else Column(Modifier.fillMaxSize()) {
                top(); counter(Modifier.weight(1f)); fire(Modifier.weight(if (low) 1.05f else 1.25f).fillMaxWidth(), 2); pick(Modifier)
            }

            // The end of a day: what was sold and earned, what the money can buy, and the next day.
            if (stall.over && sheet == "") Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .45f)).pointerInput(Unit) { detectTapGestures { } }.padding(20.dp), contentAlignment = Alignment.Center) {
                Surface(Modifier.widthIn(max = 330.dp).semantics { paneTitle = "${stall.day}일째 끝" }, shape = RoundedCornerShape(22.dp), color = PANEL, shadowElevation = 8.dp) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(art.bag, null, Modifier.height(58.dp), contentScale = ContentScale.Fit)
                        Text("${stall.day}일째 끝", Modifier.padding(top = 6.dp), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = PALE)
                        Text("판 붕어빵 ${stall.sold}개 · 번 돈 ${won(stall.earned)}" + if (stall.burnt > 0) " · 태운 것 ${stall.burnt}개" else "", Modifier.padding(top = 6.dp), fontSize = 14.sp, color = PALE.copy(alpha = .8f), textAlign = TextAlign.Center)
                        Text("가진 돈 ${won(stall.coins)}", Modifier.padding(top = 10.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = FILLINGS[CREAM])
                        Buy("틀 하나 더", "지금 ${stall.molds.size}개", stall.moldCost, stall.coins) { if (stall.buyMold()) { sound.pay(); save(); beat++ } }
                        Buy("선반 넓히기", "지금 ${stall.shelf}자리", stall.shelfCost, stall.coins) { if (stall.buyShelf()) { sound.pay(); save(); beat++ } }
                        Button({ if (stall.next()) { save(); beat++ } }, Modifier.padding(top = 14.dp)) { Text("다음 날") }
                    }
                }
            }

            if (sheet != "") {
                BackHandler { sheet = "" }
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .5f)).pointerInput(Unit) { detectTapGestures { sheet = "" } }, contentAlignment = Alignment.Center) {
                    Surface(Modifier.padding(24.dp).widthIn(max = 360.dp).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = "놀이 방법" }, shape = RoundedCornerShape(22.dp), color = PANEL) {
                        Column(Modifier.padding(start = 22.dp, end = 14.dp, top = 20.dp, bottom = 8.dp)) {
                            Text("놀이 방법", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = PALE)
                            Text(RULES, Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 10.dp, end = 8.dp), fontSize = 14.sp, lineHeight = 21.sp, color = PALE.copy(alpha = .9f))
                            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) { TextButton({ sheet = "" }) { Text("닫기") } }
                        }
                    }
                }
            }
        }
    }
}

/** A mold on the fire with what is in it, the bar that tells how far the side underneath is, and what a touch would do now. */
@Composable
private fun Griddle(n: Int, stage: Int, kind: Int, under: Int, over: Int, art: Art, now: () -> Long, turned: Long, early: Long, modifier: Modifier, touch: () -> Unit) {
    val d = LocalDensity.current.density
    val side = done(under); val burnt = stage != EMPTY && (side == BLACK || done(over) == BLACK)
    val says = "틀 ${n + 1}: " + when {
        stage == EMPTY -> "빈 틀"; burnt -> "${KINDS[kind]}, 탐"
        stage == FIRST -> KINDS[kind] + if (side == RAW) ", 굽는 중" else ", 뒤집을 때"
        else -> KINDS[kind] + ", 뒤집음" + if (side == RAW) ", 굽는 중" else ", 꺼낼 때"
    }
    Column(modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = touch).semantics { contentDescription = says }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // Touched too early, the mold shakes its head.
        Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer { val age = (now() - early) / 1e9f; if (early != 0L && age < .35f) translationX = sin(age * 50f) * (1 - age / .35f) * 4f * d }, contentAlignment = Alignment.Center) {
            Image(art.mold, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            if (stage != EMPTY) {
                // Batter is pale; turned over, the side that was underneath shows how it has come out. The turn itself is a quick flip.
                Image(art.bread, null, Modifier.fillMaxSize(.8f).graphicsLayer { val age = (now() - turned) / 1e9f; if (turned != 0L && age in 0f..0.22f) scaleY = kotlin.math.abs(1 - age / .11f).coerceAtLeast(.05f) },
                    contentScale = ContentScale.Fit, colorFilter = tint(if (stage == FIRST) RAW else done(over)))
                Box(Modifier.align(Alignment.TopStart).padding(start = 6.dp, top = 4.dp).size(12.dp).background(FILLINGS[kind], CircleShape).border(1.2.dp, PALE.copy(alpha = .85f), CircleShape))
                // What a touch does now, once it does something.
                if (burnt || side != RAW) Box(Modifier.size(30.dp).background(if (burnt) GONE else if (side == BROWN) LATE else GOOD, CircleShape).border(1.5.dp, Color.Black.copy(alpha = .25f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(if (burnt) Icons.Filled.Close else if (stage == FIRST) Icons.Filled.Autorenew else Icons.Filled.ArrowUpward, null, Modifier.size(20.dp), tint = PANEL)
                }
            }
        }
        Canvas(Modifier.fillMaxWidth(.84f).height(9.dp).graphicsLayer { alpha = if (stage == EMPTY) 0f else 1f }) { bar(under) }
    }
}

/** Something the money can buy at the end of a day, with what it costs; when there is no more of it to have, that is said instead. */
@Composable
private fun Buy(what: String, have: String, cost: Int?, coins: Int, buy: () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(what, fontSize = 15.sp, color = PALE); Text(have, fontSize = 12.sp, color = PALE.copy(alpha = .6f))
        }
        if (cost == null) Text("다 늘렸어요", fontSize = 13.sp, color = PALE.copy(alpha = .6f))
        else OutlinedButton(buy, enabled = coins >= cost, modifier = Modifier.semantics { contentDescription = "$what ${won(cost)}" }) { Text(won(cost), maxLines = 1) }
    }

@Composable
private fun Act(icon: ImageVector, name: String, act: () -> Unit) =
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = act).semantics { contentDescription = name }, contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(24.dp), tint = PALE.copy(alpha = .9f))
    }
