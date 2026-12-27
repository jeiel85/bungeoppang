package com.jeiel85.bungeoppang.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.jeiel85.bungeoppang.R
import com.jeiel85.bungeoppang.shop.Ads
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

// Where things are in the upright picture (res/drawable-nodpi/title.webp, 1024 wide, see tools/art.py), in its own points: the edge of the bag, and from where down there is nothing but plain paper, which can be as long as the screen needs.
private const val WIDTH = 1024f
private const val TALL = 1536
private const val RIM = 560
private const val PLAIN = 640
/** Of what lies in front of the sky there: the breads and their mouths, as rounds, each by the box it fills. (The bag's mouth goes from 66 to 952 at a height of 536, and 20 lower between its corners.) */
private val BREADS = listOf(Rect(100f, 330f, 352f, 800f), Rect(330f, 262f, 680f, 800f), Rect(660f, 326f, 928f, 800f), Rect(104f, 332f, 214f, 456f), Rect(374f, 260f, 480f, 388f), Rect(690f, 322f, 800f, 430f))
// And in the one for a screen on its side (title_wide.webp, 1536 wide): the bag's upper and lower edge, where its zigzag mouth ends, and the columns between which there is nothing but sky, paper and wood, which can be as wide as the screen needs.
private const val W_WIDTH = 1536
private const val W_TALL = 1024
private const val W_TOP = 125
private const val W_FOOT = 897
private const val W_MOUTH = 436
private const val W_FROM = 560
private const val W_TO = 1180
private val W_BREADS = listOf(Rect(156f, 162f, 620f, 460f), Rect(84f, 364f, 560f, 700f), Rect(66f, 594f, 560f, 890f))

/** Part `from` of a picture (in its points: left, top, right, foot) laid on `to` (whole pixels, so that no seam shows between two parts). */
private fun DrawScope.part(im: ImageBitmap, wide: Float, from: Rect, to: Rect) {
    val k = im.width / wide; val x0 = to.left.roundToInt(); val y0 = to.top.roundToInt(); val x1 = to.right.roundToInt(); val y1 = to.bottom.roundToInt(); if (x1 <= x0 || y1 <= y0) return
    val sx = (from.left * k).roundToInt(); val sy = (from.top * k).roundToInt()
    drawImage(im, IntOffset(sx, sy), IntSize(((from.right * k).roundToInt() - sx).coerceAtLeast(1), ((from.bottom * k).roundToInt() - sy).coerceAtLeast(1)), IntOffset(x0, y0), IntSize(x1 - x0, y1 - y0))
}

private class Flake(val x: Float, val y: Float, val fall: Float, val r: Float, val sway: Float)
private val SNOW = Random(11).let { r -> List(64) { Flake(r.nextFloat(), r.nextFloat(), .028f + r.nextFloat() * .03f, 1f + r.nextFloat() * 1.7f, r.nextFloat() * 6.28f) } }
/**
 * Snow falling slowly behind what is in front of the sky, and steam rising from the breads (`from` where they are hottest), at `time` seconds. What is in front are the `breads`, as rounds, and the bag: `under` is how far a place is below its edge.
 * (A flake is left out where one of them is before it, and grows faint close to it. Cutting them out of the whole screen, in every frame, cost far more than all the snow.)
 */
private fun DrawScope.weather(time: Float, breads: List<Rect>, under: (Offset) -> Float, from: List<Offset>) {
    for (f in SNOW) {
        val at = Offset(f.x * size.width + sin(time * .7f + f.sway) * 9 * density, ((f.y + time * f.fall) % 1f) * (size.height + 20 * density) - 10 * density)
        val far = minOf(-under(at), breads.minOf { b -> (hypot((at.x - b.center.x) / b.width, (at.y - b.center.y) / b.height) * 2 - 1) * minOf(b.width, b.height) / 2 }); val clear = (far / (6 * density)).coerceIn(0f, 1f)
        if (clear > 0f) drawCircle(Color.White.copy(alpha = (.35f + .2f * f.r).coerceAtMost(1f) * clear), f.r * density, at)
    }
    // (Each wisp is many soft puffs close to each other, along a line that sways: none of them is seen for itself.)
    for ((i, at) in from.withIndex()) for (k in 0 until 13) {
        val p = (time / 6.5f + k / 13f) % 1f; val r = (10 + 19 * p) * density; val c = Offset(at.x + sin(p * 6f - time * .8f + i * 2) * (2 + 12 * p) * density, at.y + (8 - 104 * p) * density); val a = .115f * sin(p * PI.toFloat()).coerceAtLeast(0f)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = a), Color.White.copy(alpha = a * .6f), Color.White.copy(alpha = a * .18f), Color.Transparent), c, r), r, c)
    }
}

/** The picture for a screen on its side, with the bag from `top` to `foot`: the breads at the left keep their shape, and the bag is as wide as the screen leaves it. */
internal fun DrawScope.lying(picture: ImageBitmap, top: Float, foot: Float) {
    val k = (foot - top) / (W_FOOT - W_TOP); val y0 = top - W_TOP * k; val y1 = y0 + W_TALL * k; val a = W_FROM * k; val b = maxOf(a, size.width - (W_WIDTH - W_TO) * k); val w = W_WIDTH.toFloat()
    // (Where the screen goes on under the picture's last row, or over its first, that row goes on with it.)
    for ((from, to) in listOf((0f to W_TALL.toFloat()) to (y0 to y1), (W_TALL - 3f to W_TALL.toFloat()) to (y1 to size.height), (0f to 3f) to (0f to y0))) {
        part(picture, w, Rect(0f, from.first, W_FROM.toFloat(), from.second), Rect(0f, to.first, a, to.second)); part(picture, w, Rect(W_FROM.toFloat(), from.first, W_TO.toFloat(), from.second), Rect(a, to.first, b, to.second))
        part(picture, w, Rect(W_TO.toFloat(), from.first, w, from.second), Rect(b, to.first, b + (W_WIDTH - W_TO) * k, to.second))
    }
}
/** The snow and the steam of that picture. */
internal fun DrawScope.overLying(time: Float, top: Float, foot: Float) {
    val k = (foot - top) / (W_FOOT - W_TOP); val y0 = top - W_TOP * k
    val breads = W_BREADS.map { b -> Rect(b.left * k, b.top * k + y0, b.right * k, b.bottom * k + y0) }
    weather(time, breads, { maxOf(minOf(it.y - top, it.x - 360 * k), it.y - y0 - 815 * k) }, listOf(Offset(222 * k, y0 + 196 * k), Offset(322 * k, y0 + 166 * k)))
}

/**
 * The title: a bag of bungeoppang on a winter evening, with the game's name and its menu printed on the paper like a stall's price list. The bag is as long as the screen needs; on a screen that lies on its side it lies on its side too.
 * `books` is what the stall has come to, if anything was done there: then it can be gone on with, and `again` begins a new one (after asking). A touched line is ringed with a pencil. `ads` has the foot of the screen.
 * `moving` is whether anything moves: not under an open page. `frozen` draws it as it stands, for a picture, and `ringed` with that line touched.
 */
@Composable
fun Title(books: Books?, soundOn: Boolean, ads: Ads, moving: Boolean = true, frozen: Boolean = false, ringed: String = "", start: () -> Unit, resume: () -> Unit, again: () -> Unit, show: (String) -> Unit) {
    val density = LocalDensity.current; val time = remember { mutableFloatStateOf(2.6f) }
    if (moving && !frozen) LaunchedEffect(Unit) { var last = 0L; while (true) withFrameNanos { t -> if (last != 0L) time.floatValue += ((t - last) / 1e9f).coerceAtMost(.1f); last = t } }
    Box(Modifier.fillMaxSize().background(Color(0xFF0E1D48))) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val band = if (ads.on) 58.dp else 0.dp; val inset = WindowInsets.safeDrawing.asPaddingValues(); val floor = maxHeight - band - inset.calculateBottomPadding(); val roof = inset.calculateTopPadding(); val across = maxWidth
            val wide = across > maxHeight * 1.15f; val lines = if (books != null) 5 else 4
            // How roomy it is, from 0 (a small window) to 1 (a phone and larger): everything that is printed grows with it.
            val f = if (wide) ((floor - 270.dp) / 260.dp).coerceIn(0f, 1f) else ((floor - 430.dp) / 380.dp).coerceIn(0f, 1f)
            val first = if (wide) lerp(50.dp, 72.dp, f) else lerp(50.dp, 66.dp, f); val other = if (wide) lerp(48.dp, 60.dp, f) else lerp(45.dp, 55.dp, f)
            val list: @Composable (Modifier) -> Unit = { m ->
                Column(m) {
                    val line: @Composable (String, String, Boolean, () -> Unit) -> Unit = { word, says, main, act -> Line(word, says, if (main) first else other, main, ringed == word, act) }
                    if (books != null) { line("이어 하기", "${books.day}일째" + if (books.over) " 끝" else "", true, resume); line("새로 하기", "1일째", false, again) } else line("게임 시작", "1일째", true, start)
                    line("놀이 방법", "", false) { show("how") }; line("설정", if (soundOn) "소리 켬" else "소리 끔", false) { show("settings") }; line("만든 이들", "EL Studio", false) { show("credits") }
                }
            }
            val record: @Composable () -> Unit = { if (books != null) Text("판 붕어빵 ${"%,d".format(books.sold)}개", Modifier.height(28.dp).wrapContentHeight(Alignment.Bottom), fontSize = with(density) { minOf(15.sp.toDp(), 17.dp).toSp() }, lineHeight = with(density) { 22.dp.toSp() }, fontWeight = FontWeight.Bold, color = INK, maxLines = 1) }

            if (wide) {
                // The bag from under the sky down to the counter; the ad, if there is one, stands before the counter.
                val top = lerp(16.dp, 34.dp, f) + roof * .5f; val foot = floor - lerp(6.dp, 26.dp, f); val u = (foot - top) / (W_FOOT - W_TOP)
                val picture = ImageBitmap.imageResource(R.drawable.title_wide)
                Canvas(Modifier.fillMaxSize()) { lying(picture, top.toPx(), foot.toPx()) }
                Canvas(Modifier.fillMaxSize().graphicsLayer { }) { overLying(time.floatValue, top.toPx(), foot.toPx()) }
                val left = u * W_MOUTH + 16.dp; val end = inset.calculateRightPadding(LayoutDirection.Ltr) + 22.dp; val room = across - left - end
                Row(Modifier.offset(left, maxOf(top + 6.dp, roof)).size(room, foot - maxOf(top + 6.dp, roof) - 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val beside = room * .4f
                    Column(Modifier.width(beside).printed(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Name(minOf(beside * .315f, lerp(76.dp, 130.dp, f))); Canvas(Modifier.padding(top = 10.dp).width(beside * .94f).height(6.dp)) { rule(INK) }; record()
                    }
                    Spacer(Modifier.width(room * .06f)); list(Modifier.weight(1f).printed(.34f))
                }
            } else {
                val u = across / WIDTH; val glyph = minOf(lerp(54.dp, 100.dp, f), across * .235f); val gap = lerp(4.dp, 12.dp, f)
                val needs = glyph * 1.1f + gap * 2 + 6.dp + (if (books != null) 28.dp else 0.dp) + first + other * (lines - 1)
                // The edge of the bag is as low as what is printed on it leaves it; with more room than that the evening over it is higher.
                val rim = minOf(floor - needs - u * 34 - lerp(4.dp, 26.dp, f), u * RIM + 96.dp + roof * .5f)
                val picture = ImageBitmap.imageResource(R.drawable.title)
                Canvas(Modifier.fillMaxSize()) {
                    val k = u.toPx(); val r = rim.toPx(); val w = size.width; fun rows(from: Int, to: Int, a: Float, b: Float) = part(picture, WIDTH, Rect(0f, from.toFloat(), WIDTH, to.toFloat()), Rect(0f, a, w, b))
                    val y0 = r - RIM * k; if (y0 > 0f) { rows(0, 120, 0f, y0 + 120 * k); rows(120, PLAIN, y0 + 120 * k, r + (PLAIN - RIM) * k) } else rows(0, PLAIN, y0, r + (PLAIN - RIM) * k)
                    val from = r + (PLAIN - RIM) * k; rows(PLAIN, TALL, from, maxOf(size.height, from + (TALL - PLAIN) * k))
                }
                Canvas(Modifier.fillMaxSize().graphicsLayer { }) {
                    val k = u.toPx(); val y0 = rim.toPx() - RIM * k
                    val breads = BREADS.map { b -> Rect(b.left * k, b.top * k + y0, b.right * k, b.bottom * k + y0) }
                    // (The bag grows a little wider from its mouth to its foot.)
                    fun under(at: Offset): Float { val top = 536 * k + y0; val out = 46 * k * ((at.y - top) / (size.height - top)).coerceIn(0f, 1f); return minOf(at.y - top - 20 * k * (minOf(at.x / k - 66f, 952f - at.x / k) / 68f).coerceIn(0f, 1f), at.x - 66 * k + out, 952 * k + out - at.x) }
                    weather(time.floatValue, breads, ::under, listOf(Offset(230 * k, y0 + 340 * k), Offset(520 * k, y0 + 275 * k), Offset(815 * k, y0 + 350 * k)))
                }
                val under = rim + u * 34
                Column(Modifier.offset(y = under).fillMaxWidth().height(floor - under).padding(horizontal = across * .105f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.weight(1f))
                    Column(Modifier.fillMaxWidth().printed(), horizontalAlignment = Alignment.CenterHorizontally) { Name(glyph); Canvas(Modifier.padding(start = 12.dp, end = 12.dp, top = gap).fillMaxWidth().height(6.dp)) { rule(INK) }; record() }
                    Spacer(Modifier.height(gap)); list(Modifier.fillMaxWidth().printed(.34f)); Spacer(Modifier.weight(1.4f))
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))) { ads.Banner(Modifier) }
    }
}

/** The game's name as it is stamped on the bag: letters `size` high, each set down by hand. */
@Composable
internal fun Name(size: Dp) = Row(Modifier.clearAndSetSemantics { contentDescription = "붕어빵"; heading() }.height(size * 1.1f).wrapContentHeight(unbounded = true), horizontalArrangement = Arrangement.spacedBy(size * .05f)) {
    val letter = with(LocalDensity.current) { size.toSp() }
    for ((k, c) in "붕어빵".withIndex()) Text(c.toString(), Modifier.graphicsLayer { rotationZ = floatArrayOf(-2.2f, 1.4f, -1.2f)[k]; translationY = floatArrayOf(0f, -.018f, .012f)[k] * size.toPx() }, fontSize = letter, lineHeight = letter * 1.1f, fontWeight = FontWeight.Black, color = INK, maxLines = 1, softWrap = false)
}

/** A line of the printed menu, `high` and as wide as there is room, all of it to be touched: what it does, and dots to what there is to say of it, if anything. While it is touched the ink is darker, and a ring is drawn round it by hand. */
@Composable
private fun Line(word: String, says: String, high: Dp, main: Boolean = false, ringed: Boolean = false, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }; val held by touch.collectIsPressedAsState(); val pressed = held || ringed; val ring = remember { Animatable(if (ringed) 1f else 0f) }; val pale = remember { Animatable(1f) }
    if (!ringed) LaunchedEffect(pressed) {
        if (pressed) { pale.snapTo(1f); ring.snapTo(0f); ring.animateTo(1f, tween(190)) }
        // (After a short touch it is still drawn to its end, stays for a moment, and fades.)
        else if (ring.value > 0f) { ring.animateTo(1f, tween(150)); delay(320); pale.animateTo(0f, tween(220)); ring.snapTo(0f) }
    }
    val ink = if (pressed) Color(INK.red * .62f, INK.green * .5f, INK.blue * .5f) else INK
    // (The line keeps its height: letters set larger grow only as far as it has room for them.)
    val density = LocalDensity.current; fun letters(wish: TextUnit, most: Float) = with(density) { minOf(wish.toDp(), high * most).toSp() }
    val size = if (main) letters(27.sp, .44f) else letters(21.sp, .4f); val small = if (main) letters(20.sp, .34f) else letters(17.sp, .33f)
    Box(
        Modifier.fillMaxWidth().height(high).clickable(touch, null, role = Role.Button, onClick = onClick).semantics { contentDescription = word; if (says != "") stateDescription = says }.drawBehind { ring(ring.value, PENCIL.copy(alpha = pale.value)) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).clearAndSetSemantics { }) {
            Text(word, Modifier.alignByBaseline(), fontSize = size, lineHeight = size * 1.2f, fontWeight = FontWeight.Black, color = ink, maxLines = 1, softWrap = false)
            if (says != "") {
                Canvas(Modifier.alignBy { it.measuredHeight }.weight(1f).padding(horizontal = 8.dp).height(4.dp)) { dots(ink.copy(alpha = .75f)) }
                Text(says, Modifier.alignByBaseline(), fontSize = small, lineHeight = small * 1.2f, fontWeight = if (main) FontWeight.Black else FontWeight.Bold, color = ink, maxLines = 1, softWrap = false)
            }
        }
    }
}
