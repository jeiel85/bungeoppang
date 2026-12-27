package com.jeiel85.bungeoppang.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.jeiel85.bungeoppang.core.*
import com.jeiel85.bungeoppang.shop.Offer
import com.jeiel85.bungeoppang.shop.Shop
import com.jeiel85.bungeoppang.shop.Why

private const val POLICY = "https://jeiel85.github.io/bungeoppang/privacy.html"

/** A page over the title: a sheet of the paper the breads are sold in, clipped to a board of the stall that has the page's name on it. What is printed on the sheet scrolls. */
@Composable
private fun Page(name: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Box(
    // (A touch on the page goes no further: the title is under it.)
    Modifier.fillMaxSize().background(Color(0xFF5E3A21)).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = name },
) {
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.safeDrawing)); Spacer(Modifier.height(50.dp))
        Column(Modifier.align(Alignment.CenterHorizontally).weight(1f).windowInsetsPadding(sides).padding(horizontal = 9.dp).widthIn(max = 580.dp).fillMaxWidth().kraft().padding(top = 12.dp).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 12.dp)) {
            content(); Spacer(Modifier.height(22.dp)); Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.safeDrawing))
        }
    }
    Canvas(Modifier.fillMaxWidth().height(WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding() + 68.dp)) { board() }
    Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).height(56.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
        IconButton(close, Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "돌아가기", tint = PALE) }
        Text(name, Modifier.padding(start = 52.dp).semantics { heading() }, fontSize = 20.sp, fontWeight = FontWeight.Black, color = PALE)
    }
}
/** The board a sheet hangs from, with the two clips that hold it, low enough to leave the page's name alone. */
private fun DrawScope.board() {
    val d = density; val h = size.height - 12 * d
    drawRect(Brush.verticalGradient(listOf(Color(0x59000000), Color.Transparent), h, h + 9 * d), Offset(0f, h), Size(size.width, 9 * d))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF7A4A29), Color(0xFF8E5832), Color(0xFF6B3F22)), 0f, h), size = Size(size.width, h)); drawRect(Color(0xFF4A2A16), Offset(0f, h - 3 * d), Size(size.width, 3 * d))
    for ((k, y) in listOf(.3f, .52f, .8f).withIndex()) drawLine(Color(0x1F2A1408), Offset(0f, h * y), Offset(size.width, h * (y + .03f * (k - 1))), 1.2f * d)
    // (Where the sheet is: as wide as the screen, or in the middle of a wide one.)
    val half = minOf(size.width / 2 - 9 * d, 290 * d)
    for (side in listOf(-1, 1)) {
        val x = size.width / 2 + side * (half - 44 * d); val w = 38 * d
        drawRoundRect(Color(0x47000000), Offset(x - w / 2, h - 5 * d), Size(w, 17 * d), CornerRadius(3 * d)); drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFD9DEE4), Color(0xFF8D949D)), h - 7 * d, h + 9 * d), Offset(x - w / 2, h - 7 * d), Size(w, 16 * d), CornerRadius(3 * d))
        drawLine(Color(0x73484E57), Offset(x - w / 2 + 4 * d, h + 5 * d), Offset(x + w / 2 - 4 * d, h + 5 * d), 1.4f * d); drawCircle(Color(0xFF5D646D), 2.4f * d, Offset(x, h - 1 * d))
    }
}
/** The head of a part of the sheet, with the printers' two lines under it. */
@Composable
private fun Head(text: String, first: Boolean = false) = Column(Modifier.padding(top = if (first) 2.dp else 24.dp, bottom = 6.dp)) {
    Text(text, Modifier.semantics { heading() }, fontSize = 19.sp, fontWeight = FontWeight.Black, color = INK); Canvas(Modifier.padding(top = 5.dp).fillMaxWidth().height(6.dp)) { rule(INK) }
}
@Composable
private fun Thin() = HorizontalDivider(thickness = 1.dp, color = WORN.copy(alpha = .4f))
@Composable
private fun Said(text: String, modifier: Modifier = Modifier) = Text(text, modifier, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = PRINT)

// ---------------------------------------------------------------- how to play

/** The moments of the bread that is baked for showing, in seconds: the batter is poured, the bread turned, taken out, and all of it begun again. */
private const val POURS = 1f
private const val TURNS = 4f
private const val TAKES = 7f
private const val AGAIN = 8.4f
/** How many ticks it bakes in the one second there: slower than life would be too long to watch. */
private const val HASTE = 25f

/** How to play: what a mold does, with one that is being baked in; the bar under it; a guest; the shelf; and what a day comes to. */
@Composable
fun How(frozen: Boolean = false, close: () -> Unit) = Page("놀이 방법", close) {
    val art = art(); var t by remember { mutableFloatStateOf(TURNS - .25f) }
    if (!frozen) LaunchedEffect(Unit) { t = 0f; var last = 0L; while (true) withFrameNanos { n -> if (last != 0L) t = (t + ((n - last) / 1e9f).coerceAtMost(.1f)) % AGAIN; last = n } }
    Head("굽기", first = true)
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val stage = if (t < POURS || t >= TAKES) EMPTY else if (t < TURNS) FIRST else SECOND; val first = ((minOf(t, TURNS) - POURS) * HASTE).toInt().coerceAtLeast(0)
        val under = when (stage) { FIRST -> first; SECOND -> ((t - TURNS) * HASTE).toInt(); else -> 0 }
        Box(Modifier.weight(.92f).aspectRatio(1.2f).clip(RoundedCornerShape(12.dp)).background(IRON).padding(5.dp).clearAndSetSemantics { contentDescription = "틀에서 붕어빵을 굽는 모습" }, contentAlignment = Alignment.Center) {
            Griddle(0, stage, RED, under, if (stage == SECOND) first else 0, art, { (t * 1e9f).toLong() }, if (stage == SECOND) (TURNS * 1e9f).toLong() else 0L, 0L, Modifier.fillMaxSize()) { }
            // The bread that was taken out, and where the mold is touched: a ring that opens and goes.
            if (t >= TAKES) Image(art.bread, null, Modifier.fillMaxSize(.72f).graphicsLayer { val p = ((t - TAKES) / .9f).coerceIn(0f, 1f); translationY = -p * 26.dp.toPx(); alpha = 1f - p * p }, contentScale = ContentScale.Fit)
            Canvas(Modifier.matchParentSize()) { for (at in listOf(POURS, TURNS, TAKES)) { val p = (t - at + .3f) / .55f; if (p in 0f..1f) drawCircle(PALE.copy(alpha = 1f - p), (12 + 20 * p) * density, center.copy(y = center.y - 5 * density), style = Stroke(3 * density)) } }
        }
        Column(Modifier.padding(start = 14.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            val at = if (t < POURS || t >= AGAIN - .4f) 0 else if (t < TURNS + .2f) 1 else 2
            for ((k, what) in listOf("빈 틀을 누르면\n반죽을 부어요", "초록 칸에 오면\n눌러 뒤집어요", "다시 초록 칸에 오면\n눌러 꺼내요").withIndex())
                Row { Text("${k + 1}", Modifier.width(18.dp), fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Black, color = INK); Text(what, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Black, color = if (k == at) INK else WORN) }
        }
    }
    // The bar, larger than life, with what each part of it means.
    Column(Modifier.padding(top = 16.dp).clearAndSetSemantics { contentDescription = "막대: 굽는 중, 노릇해요, 진해요, 끝까지 가면 타요" }) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(IRON).padding(horizontal = 12.dp, vertical = 9.dp)) { Canvas(Modifier.fillMaxWidth().height(13.dp)) { bar(78) } }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            for ((what, n) in listOf("굽는 중" to READY, "노릇해요" to DARK - READY, "진해요" to BURNT - DARK)) Text(what, Modifier.weight(n.toFloat()), fontSize = 14.sp, fontWeight = FontWeight.Black, color = PRINT, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
    Said("진하게 구우면 300원을 덜 받아요.\n막대 끝까지 두면 타서 버려야 해요.", Modifier.padding(top = 2.dp))

    Head("손님")
    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(104.dp).clip(RoundedCornerShape(12.dp)).background(NIGHT).padding(top = 8.dp).clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally) { Bubble(2, 1, true, 13.sp); Image(art.guests[0], null, Modifier.height(74.dp).padding(top = 2.dp), contentScale = ContentScale.Fit) }
        Said("말풍선에 적힌 만큼 선반에 있으면\n테가 초록이 돼요.\n손님을 눌러 건네요.\n손님은 얼마든지 기다려요.", Modifier.padding(start = 14.dp))
    }

    Head("선반")
    Row(Modifier.padding(top = 4.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF6A5647)).padding(horizontal = 8.dp).clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
        for (k in listOf(RED, RED, CREAM, RED, CREAM, null)) Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 1.dp), contentAlignment = Alignment.Center) { Place(art.bread, k?.let { Bread(it, false) }) }
    }
    Said("꺼낸 붕어빵을 두는 곳이에요.\n다 차면 붕어빵을 눌러 먹어서 자리를 내요.", Modifier.padding(top = 8.dp))

    Head("하루")
    Entry("팥", won(PRICES[RED])); Entry("슈크림, 셋째 날부터", won(PRICES[CREAM]))
    Said("그날 손님이 모두 다녀가면 하루가 끝나요.\n번 돈으로 틀과 선반을 늘릴 수 있어요.", Modifier.padding(top = 4.dp))
}

// ---------------------------------------------------------------- settings

/**
 * The settings: sound and the shakes in the hand, what the stall has come to, which can be wiped (`wipe`), and taking the ads away for good (`buy` opens Play's sheet).
 * The record is the stall's own: wiping it is a new stall, and that is said and asked about first. What is shown about the ads is what the shop knows: a price to buy at only when Play named one.
 */
@Composable
fun Settings(taste: Taste, shop: Shop, books: Books?, version: String, buy: () -> Unit, wipe: () -> Unit, close: () -> Unit) = Box {
    var asking by remember { mutableStateOf(false) }
    // (While something is asked, only that is read and touched.)
    Box(if (asking) Modifier.clearAndSetSemantics { } else Modifier) {
        Page("설정", close) {
            Toggle("소리", taste.sound) { taste.sound(it) }; Thin(); Toggle("진동", taste.feel) { taste.feel(it) }

            Head("기록")
            if (books != null) { Entry("노점", "${books.day}일째"); Entry("판 붕어빵", "${"%,d".format(books.sold)}개"); Entry("번 돈", won(books.made)) } else Said("아직 기록이 없어요", Modifier.padding(top = 4.dp))
            Press("기록 지우기", enabled = books != null, high = 48.dp, modifier = Modifier.padding(top = 8.dp).fillMaxWidth()) { asking = true }

            Head("광고")
            val offer = shop.offer
            Text("광고 영구 제거", Modifier.padding(top = 2.dp), fontSize = 17.sp, fontWeight = FontWeight.Black, color = PRINT)
            Said("한 번 사면 이 게임의 광고가 모두 사라져요.", Modifier.padding(top = 2.dp))
            when (offer) {
                Offer.Owned -> Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.CheckCircle, null, Modifier.size(22.dp), tint = INK); Text("광고를 지웠어요", Modifier.padding(start = 6.dp), fontSize = 16.sp, fontWeight = FontWeight.Black, color = INK) }
                is Offer.Open -> Press("${offer.price}에 사기", first = true, modifier = Modifier.padding(top = 10.dp).fillMaxWidth(), onClick = buy)
                else -> Text(
                    when (offer) {
                        Offer.Waiting -> "결제가 끝나기를 기다리고 있어요."
                        is Offer.Closed -> when (offer.why) { Why.NoPlay -> "이 기기에서는 Play 결제를 쓸 수 없어요."; Why.NotOnSale -> "아직 판매를 시작하지 않았어요."; Why.NoAnswer -> "Play 스토어에 닿지 못했어요." }
                        else -> "Play 스토어에 물어보는 중이에요."
                    },
                    Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(Color(0x264B2716)).padding(horizontal = 12.dp, vertical = 11.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PRINT,
                )
            }
            // (Asked again, Play also finds a purchase that was made on another device.)
            if (offer != Offer.Owned) Press("구매 복원", high = 48.dp, modifier = Modifier.padding(top = 8.dp).fillMaxWidth()) { shop.ask() }
            Spacer(Modifier.height(18.dp)); Thin(); Policy()
            Text("버전 $version", Modifier.fillMaxWidth(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = WORN, textAlign = TextAlign.Center)
        }
    }
    if (asking && books != null) {
        BackHandler { asking = false }
        Ask("기록을 지울까요?", books.goes(), "기록은 노점에 적혀 있어요. 지우면 노점도 사라지고 1일째부터 다시 해요.", "지우기", no = { asking = false }) { asking = false; wipe() }
    }
}

/** The way to the privacy policy, which is a page on the web. Where nothing can open it, its address is written out to be read. */
@Composable
private fun Policy() {
    val context = LocalContext.current; var bare by remember { mutableStateOf(false) }
    Press("개인정보처리방침", plain = true, high = 48.dp, modifier = Modifier.padding(top = 6.dp).fillMaxWidth()) { try { context.startActivity(Intent(Intent.ACTION_VIEW, POLICY.toUri())) } catch (_: ActivityNotFoundException) { bare = true } }
    if (bare) Text(POLICY, Modifier.padding(bottom = 10.dp).fillMaxWidth(), fontSize = 14.sp, color = PRINT, textAlign = TextAlign.Center)
}
@Composable
private fun Toggle(name: String, on: Boolean, set: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Switch, onValueChange = set), verticalAlignment = Alignment.CenterVertically,
) { Text(name, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Black, color = PRINT); Switch(on, null, colors = switches()) }

// ---------------------------------------------------------------- credits

/** Who made the game, and what it is made with. */
@Composable
fun Credits(version: String, close: () -> Unit) = Page("만든 이들", close) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.printed()) { Name(66.dp) }
        Text("버전 $version", Modifier.padding(top = 6.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = WORN)
    }
    Head("만든 곳")
    Made("기획 · 개발", "EL Studio"); Thin(); Made("그림", "이미지 생성 AI로 그렸어요"); Thin(); Made("소리", "게임 안에서 만들어 내는 소리예요")
    Head("쓰인 것들")
    Made("Jetpack Compose · AndroidX", "Apache License 2.0"); Thin(); Made("Kotlin · kotlinx.coroutines", "Apache License 2.0"); Thin()
    Made("Google Mobile Ads SDK", "Google"); Thin(); Made("Google Play Billing Library", "Google")
    Text("© 2026 EL Studio", Modifier.padding(top = 20.dp).fillMaxWidth(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = WORN, textAlign = TextAlign.Center)
}
@Composable
private fun Made(what: String, who: String) = Column(Modifier.fillMaxWidth().padding(vertical = 9.dp).semantics(mergeDescendants = true) {}) {
    Text(what, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = WORN); Text(who, Modifier.padding(top = 2.dp), fontSize = 16.sp, fontWeight = FontWeight.Black, color = PRINT)
}
