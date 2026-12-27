package com.jeiel85.bungeoppang.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.jeiel85.bungeoppang.core.BLACK
import com.jeiel85.bungeoppang.core.BROWN
import com.jeiel85.bungeoppang.core.BURNT
import com.jeiel85.bungeoppang.core.DARK
import com.jeiel85.bungeoppang.core.RAW
import com.jeiel85.bungeoppang.core.READY

/** The evening street, the letters, the wood of the stall, its iron, and the panels that lie over it. */
val NIGHT = Color(0xFF26303F)
val PALE = Color(0xFFF6EBD6)
val WOOD = Color(0xFFB77A45)
val WOOD_DARK = Color(0xFF7E4E2B)
val IRON = Color(0xFF30333A)
val PANEL = Color(0xFF33291F)
val FIRE = Color(0xFFD9603A)
/** The bar under a mold: done, dark, burnt. */
val GOOD = Color(0xFF7CC576)
val LATE = Color(0xFFF0A23C)
val GONE = Color(0xFFE0584B)
/** The colour that stands for each filling: red bean, cream. */
val FILLINGS = listOf(Color(0xFF9A3F4C), Color(0xFFF4D676))

class Art(val bread: ImageBitmap, val mold: ImageBitmap, val bag: ImageBitmap, val guests: List<ImageBitmap>)

/** The bread picture is a golden bread: batter is that picture made pale, a dark bread the picture made brown, a burnt one nearly black. */
fun tint(done: Int): ColorFilter? = when (done) {
    RAW -> ColorFilter.lighting(Color(.36f, .46f, .6f), Color(.62f, .54f, .41f))
    BROWN -> ColorFilter.lighting(Color(.6f, .5f, .44f), Color.Black)
    BLACK -> ColorFilter.lighting(Color(.2f, .18f, .18f), Color.Black)
    else -> null
}

/** The awning over the stall, let down as far as `down`: stripes, each ending in a round flap. */
fun DrawScope.awning(d: Float, down: Float = size.height) {
    val stripe = 34 * d; val body = down - stripe / 2; if (down <= 0f) return; var x = -stripe / 2; var n = 0
    while (x < size.width) {
        val color = if (n % 2 == 0) FIRE else PALE
        drawRect(color, Offset(x, 0f), Size(stripe + 1, body)); drawCircle(color, stripe / 2, Offset(x + stripe / 2, body))
        x += stripe; n++
    }
    drawRect(Color.Black.copy(alpha = .1f), Offset(0f, 0f), Size(size.width, body * .35f))
}

/**
 * The bar under a mold: how long the side underneath has been on the fire, along a track with a part for "not yet", one for "done", one for "dark";
 * at the end of the track it is burnt.
 */
fun DrawScope.bar(under: Int) {
    val h = size.height; val w = size.width; val r = CornerRadius(h / 2)
    drawRoundRect(Color.Black.copy(alpha = .35f), size = size, cornerRadius = r)
    fun part(from: Int, to: Int, color: Color) = drawRect(color, Offset(w * from / BURNT, h * .2f), Size(w * (to - from) / BURNT - 1.5f, h * .6f))
    part(0, READY, PALE.copy(alpha = .3f)); part(READY, DARK, GOOD.copy(alpha = .75f)); part(DARK, BURNT, LATE.copy(alpha = .75f))
    val at = w * under.coerceIn(0, BURNT) / BURNT
    drawCircle(Color.Black.copy(alpha = .5f), h * .78f, Offset(at.coerceIn(h * .5f, w - h * .5f), h / 2))
    drawCircle(if (under >= BURNT) GONE else if (under >= DARK) LATE else if (under >= READY) GOOD else PALE, h * .6f, Offset(at.coerceIn(h * .5f, w - h * .5f), h / 2))
}

/** A plank of the stall, with a darker edge underneath. */
fun DrawScope.plank(d: Float) {
    drawRect(WOOD); drawRect(WOOD_DARK, Offset(0f, size.height - 3 * d), Size(size.width, 3 * d)); drawRect(Color.White.copy(alpha = .12f), Offset(0f, 0f), Size(size.width, 1.5f * d))
}

/** The tail of a speech bubble, pointing down at who speaks. */
fun DrawScope.tail(color: Color) = drawPath(Path().apply { moveTo(size.width * .5f - size.height * .7f, 0f); lineTo(size.width * .5f + size.height * .7f, 0f); lineTo(size.width * .5f, size.height); close() }, color)
