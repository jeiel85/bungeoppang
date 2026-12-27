package com.jeiel85.bungeoppang.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

/*
 * The paper the breads are sold in, and the one ink that is printed on it: the title's menu, the pages behind it, and the slips that lie over the stall.
 */
val KRAFT = Color(0xFFF4CC93)
/** The ink of the stamp, a deep brick red; the brown that smaller words are printed in, and that brown worn thin; the pencil a thing is ringed with. */
val INK = Color(0xFF8A2A17)
val PRINT = Color(0xFF4B2716)
val WORN = Color(0xFF75482C)
val PENCIL = Color(0xFFC8291B)

/** A small patch that can be laid side by side without a seam, dark where `dark` (told how it is with soft hills and hollows so many across, from 0 to 1) says so. Always the same one. */
private fun patch(n: Int, seed: Int, vararg cells: Int, dark: (FloatArray) -> Float): ShaderBrush {
    val r = Random(seed); val hills = cells.map { c -> c to Array(c) { FloatArray(c) { r.nextFloat() } } }; val at = FloatArray(cells.size)
    val points = IntArray(n * n) { q ->
        for ((w, hill) in hills.withIndex()) {
            val (c, h) = hill
            val u = (q % n) * c / n.toFloat(); val v = (q / n) * c / n.toFloat(); val i = u.toInt(); val j = v.toInt(); val a = (u - i).let { it * it * (3 - 2 * it) }; val b = (v - j).let { it * it * (3 - 2 * it) }
            val here = h[j]; val next = h[(j + 1) % c]; val k = (i + 1) % c
            at[w] = (here[i] * (1 - a) + here[k] * a) * (1 - b) + (next[i] * (1 - a) + next[k] * a) * b
        }
        (dark(at).coerceIn(0f, 1f) * 255).toInt() shl 24
    }
    return ShaderBrush(ImageShader(android.graphics.Bitmap.createBitmap(points, n, n, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}
/** How unevenly paper takes ink: mostly a slight paleness here and there; now and then a grain where the ink did not hold at all. */
private val gaps by lazy { patch(320, 5, 10, 32, 128) { (wide, mid, fine) -> ((wide * .45f + mid * .3f + fine * .25f - .42f) * 2.4f).coerceIn(0f, .8f) + if (fine * mid > .62f) .5f else 0f } }
/** The grain of the paper: nothing but specks, so that it does not show that it is laid side by side. */
private val grain by lazy { patch(200, 9, 200, 90) { (speck, fine) -> (speck * .6f + fine * .4f - .4f) * 1.7f } }
/** Lays a patch over all there is, `coarse` dp to each of its points. */
private fun DrawScope.lay(patch: ShaderBrush, alpha: Float, how: BlendMode, coarse: Float) { val k = density * coarse; val all = Size(size.width / k, size.height / k); scale(k, k, Offset.Zero) { drawRect(patch, size = all, alpha = alpha, blendMode = how) } }

/**
 * Prints what it holds onto what lies under it: the ink takes on the colour of the paper as if it darkened it, and holds a little less here and there (`uneven`, from 0 to 1; in patches so `coarse`).
 * What is printed is kept as a picture until it changes: the snow that falls beside it does not have it printed anew in every frame.
 */
fun Modifier.printed(uneven: Float = .42f, coarse: Float = .55f) = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent(); lay(gaps, uneven, BlendMode.DstOut, coarse); drawRect(KRAFT, blendMode = BlendMode.Modulate)
}

/** A sheet of the paper: its grain, a little darker towards its edges. */
fun Modifier.kraft() = drawBehind {
    drawRect(Brush.linearGradient(listOf(Color(0xFFF7D29C), KRAFT, Color(0xFFEFC38A)), Offset.Zero, Offset(size.width, size.height)))
    val edge = minOf(46 * density, size.width / 4); val shade = Color(0x21844F1E); val none = Color(0x00844F1E)
    drawRect(Brush.horizontalGradient(listOf(shade, none), 0f, edge), size = Size(edge, size.height)); drawRect(Brush.horizontalGradient(listOf(none, shade), size.width - edge, size.width), Offset(size.width - edge, 0f), Size(edge, size.height))
    lay(grain, .085f, BlendMode.SrcOver, .5f)
}

/** A thick line and a thin one under it, as printers set them. */
fun DrawScope.rule(color: Color) { val d = density; drawRect(color, Offset(0f, 0f), Size(size.width, 2.6f * d)); drawRect(color, Offset(0f, 5f * d), Size(size.width, 1f * d)) }
/** The dots that lead from a word to what stands at the other end of its line. They stand at the foot. */
fun DrawScope.dots(color: Color) { val step = 6.5f * density; val r = 1.15f * density; var x = size.width - r - 1; while (x > r) { drawCircle(color, r, Offset(x, size.height - r)); x -= step } }

/** A ring drawn by hand round a line, as far as `along` (0: not begun, 1: closed, and a little over). */
fun DrawScope.ring(along: Float, color: Color = PENCIL) {
    if (along <= 0f) return
    val rx = size.width / 2 - 2.5f * density; val ry = size.height / 2 - 2.5f * density; val steps = 90; val path = Path()
    for (k in 0..(steps * along.coerceAtMost(1f)).toInt()) {
        // (Begun at the upper left, clockwise, somewhat more than once round, drifting inwards: nobody closes a ring exactly.)
        val a = (-2.5 + 2.12 * PI * k / steps).toFloat(); val c = cos(a); val s = sin(a); val drift = 1f - .1f * k / steps + .018f * sin(a * 3 + 1)
        val x = size.width / 2 + sign(c) * abs(c).pow(.42f) * rx * (1f - .02f * k / steps); val y = size.height / 2 + sign(s) * abs(s).pow(.72f) * ry * drift
        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, color.copy(alpha = color.alpha * .9f), style = Stroke(2.6f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A piece of the paper torn off along a zigzag at its top and foot. */
val TORN: Shape = GenericShape { size, _ ->
    val n = (size.width / 34f).toInt().coerceIn(9, 40); val step = size.width / n; val deep = step * .5f
    moveTo(0f, deep); for (k in 0 until n) { lineTo((k + .5f) * step, 0f); lineTo((k + 1) * step, deep) }
    lineTo(size.width, size.height - deep); for (k in n downTo 1) { lineTo((k - .5f) * step, size.height); lineTo((k - 1) * step, size.height - deep) }; close()
}

/** A slip of the paper lying over a screen, with its name printed on top. A touch beside it closes it, if it can be closed that way. What it holds scrolls. */
@Composable
fun Slip(name: String, close: (() -> Unit)?, foot: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) = Box(
    Modifier.fillMaxSize().background(Color(0xA6141A24)).pointerInput(close) { detectTapGestures { close?.invoke() } }.safeDrawingPadding().padding(horizontal = 22.dp, vertical = 12.dp), contentAlignment = Alignment.Center,
) {
    Column(Modifier.widthIn(max = 340.dp).fillMaxWidth().clip(TORN).kraft().pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = name }.padding(horizontal = 22.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(name, Modifier.padding(top = 4.dp).printed(.28f).semantics { heading() }, fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.Black, color = INK, textAlign = TextAlign.Center)
        Canvas(Modifier.padding(top = 8.dp, bottom = 8.dp).fillMaxWidth().height(6.dp).printed(.28f)) { rule(INK) }
        Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, content = content)
        if (foot != null) foot()
    }
}

/** A line of a price list: a word, dots, and what it comes to, if anything. It is read out as one. */
@Composable
fun Entry(word: String, comes: String, strong: Boolean = false, size: TextUnit = 16.sp) = Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clearAndSetSemantics { contentDescription = if (comes == "") word else "$word $comes" }) {
    Text(word, Modifier.alignByBaseline(), fontSize = size, fontWeight = if (strong) FontWeight.Black else FontWeight.SemiBold, color = if (strong) INK else PRINT, maxLines = 1)
    if (comes == "") return@Row
    Canvas(Modifier.alignBy { it.measuredHeight }.weight(1f).padding(horizontal = 7.dp).height(4.dp)) { dots(if (strong) INK else WORN) }
    Text(comes, Modifier.alignByBaseline(), fontSize = size, fontWeight = FontWeight.Black, color = if (strong) INK else PRINT, maxLines = 1)
}

/** What can be touched on a slip or a page: the thing that is meant to be touched is a block of ink with the paper showing through as letters, the rest is a printed frame, or (`plain`) nothing but its word. */
@Composable
fun Press(text: String, first: Boolean = false, plain: Boolean = false, enabled: Boolean = true, says: String? = null, high: Dp = 52.dp, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    val round = RoundedCornerShape(5.dp); val ink = if (enabled) INK else WORN.copy(alpha = .55f)
    Box(
        modifier.heightIn(min = high).clip(round).then(if (first) Modifier.background(ink) else if (plain) Modifier else Modifier.border(1.6.dp, ink, round)).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (says != null) Modifier.semantics { contentDescription = says } else Modifier).padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, if (says != null) Modifier.clearAndSetSemantics { } else Modifier, fontSize = if (first) 18.sp else 16.sp, fontWeight = FontWeight.Black, color = if (first) Color(0xFFFFE9C9) else if (plain && enabled) PRINT else ink, textAlign = TextAlign.Center) }
}

/** A question about something that cannot be had back: what goes, and the word that lets it go. */
@Composable
fun Ask(question: String, goes: List<Pair<String, String>>, after: String, yes: String, no: () -> Unit, go: () -> Unit) = Slip(question, no, foot = {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Press("닫기", modifier = Modifier.weight(1f), onClick = no); Press(yes, first = true, modifier = Modifier.weight(1f), onClick = go)
    }
}) {
    for ((what, much) in goes) Entry(what, much)
    Text(after, Modifier.padding(top = 8.dp).fillMaxWidth(), fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = PRINT)
}
