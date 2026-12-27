package com.jeiel85.bungeoppang.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.bungeoppang.R
import com.jeiel85.bungeoppang.core.MOLDS
import com.jeiel85.bungeoppang.core.SHELF
import com.jeiel85.bungeoppang.core.Stall
import com.jeiel85.bungeoppang.core.TICKS
import com.jeiel85.bungeoppang.shop.*

private object Mute : Sounds { override fun pour() {}; override fun turn() {}; override fun take() {}; override fun toss() {}; override fun pay() {}; override fun nope() {}; override fun day() {}; override fun count() {} }
@Composable
private fun Look(content: @Composable () -> Unit) = MaterialTheme(lightColorScheme(primary = INK, onPrimary = KRAFT, surface = KRAFT, onSurface = PRINT), content = content)

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Nothing sounds and time stands still in all of them. */
@Composable
private fun Screen(stall: String, open: String = "", counting: Int = 0, paid: Pair<Int, Int>? = null) = Look { Booth(remember { Kept(stall) }, Mute, true, {}, open = open, counting = counting, paid = paid, frozen = true) }

/** A stall written down by hand: the day, the money, molds, shelf and guests as wanted. `molds` and `guests` are in the stall's own words (see Stall.log). */
private fun at(day: Int, coins: Int, molds: String, tray: String = "", guests: String = "", shelf: Int = SHELF, arrived: Int = 0, served: Int = 0, sold: Int = 0, earned: Int = 0, burnt: Int = 0, ever: Int = 0) =
    "1;7;$day;$coins;$shelf;$arrived;$served;${3 * TICKS};$sold;$earned;$burnt;$ever;$molds;$tray;$guests"
private val clean = List(MOLDS) { "0.0.0.0" }.joinToString(",")
// A busy moment on the first day: batter just poured, a side done, one turned and still baking, one ready to come out; two guests, one of whom can be served.
private val BUSY = at(1, 2100, "1.0.18.0,1.0.75.0,2.0.30.70,2.0.66.64", "0g0g", "0.0.2.0,1.1.1.0", arrived = 5, served = 3, sold = 3, earned = 2100, ever = 3)
// Later: six molds, cream, a long shelf; a dark one and a burnt one among them.
private val LATER = at(5, 15800, "2.1.70.80,1.0.130.0,2.0.170.70,1.1.40.0,0.0.0.0,2.1.20.125", "0g1g0d1g0g", "0.2.2.1,1.0.1.2,2.1.3.0", shelf = 10, arrived = 9, served = 6, sold = 14, earned = 10600, burnt = 1, ever = 80)
private val DONE = at(2, 9100, clean, arrived = 10, served = 10, sold = 15, earned = 10200, burnt = 1, ever = 26)

@Preview(widthDp = 360, heightDp = 760) @Composable fun First() = Screen(Stall(seed = 7).log)
@Preview(widthDp = 360, heightDp = 760) @Composable fun Baking() = Screen(BUSY)
@Preview(widthDp = 360, heightDp = 760) @Composable fun Cream() = Screen(LATER)
@Preview(widthDp = 360, heightDp = 760) @Composable fun Paid() = Screen(at(2, 5600, "1.0.40.0,0.0.0.0,2.0.50.61,0.0.0.0", "0g", "2.2.2.0", arrived = 4, served = 3, sold = 5, earned = 3500, ever = 12), paid = 0 to 1400)
@Preview(widthDp = 360, heightDp = 760) @Composable fun Over() = Screen(DONE)
@Preview(widthDp = 360, heightDp = 760) @Composable fun Rich() = Screen(at(9, 41500, clean + ",0.0.0.0,0.0.0.0", shelf = 10, arrived = 20, served = 20, sold = 47, earned = 35900, ever = 300))
@Preview(widthDp = 360, heightDp = 760) @Composable fun Rules() = Screen(BUSY, open = "rules")
@Preview(widthDp = 800, heightDp = 380) @Composable fun Wide() = Screen(LATER)
@Preview(widthDp = 320, heightDp = 480) @Composable fun Small() = Screen(BUSY)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Paused() = Screen(LATER, open = "pause")
@Preview(widthDp = 360, heightDp = 760) @Composable fun Counting() = Screen(LATER, counting = 2)
@Preview(widthDp = 320, heightDp = 480) @Composable fun OverSmall() = Screen(DONE)
@Preview(widthDp = 800, heightDp = 380) @Composable fun PausedWide() = Screen(LATER, open = "pause")

/** The screens around the stall. A shop that says what it is told to, and no ads: neither can be had where the pictures are drawn. */
@Composable
private fun Shell(first: Screen = Screen.Title, page: String = "", stall: String = "", offer: Offer = Offer.Closed(Why.NotOnSale), ads: Ads = NoAds, cloth: Float = 0f) {
    val shop = remember { object : Shop { override val offer = offer; override fun buy(activity: android.app.Activity) {}; override fun ask() {} } }
    Look { App(remember { Kept(stall) }, Mute, remember { Taste(true, true) { _, _ -> } }, shop, ads, {}, "0.2.1", first = first, page = page, cloth = cloth, frozen = true) }
}
/** A band where the ad would be, drawn grey. */
private object Band : Ads {
    override val on = true
    @Composable override fun Banner(modifier: Modifier) = Box(modifier.fillMaxWidth().height(58.dp).background(Color(0x8C000000)), contentAlignment = Alignment.Center) { Text("광고 자리", color = Color.White, fontSize = 13.sp) }
    override fun finished() {}
    override fun between(then: () -> Unit) = then()
}
@Preview(widthDp = 411, heightDp = 914) @Composable fun Mark() = Shell(Screen.Logo)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Menu() = Shell()
@Preview(widthDp = 411, heightDp = 914) @Composable fun MenuGoing() = Shell(stall = LATER, ads = Band)
@Preview(widthDp = 411, heightDp = 914) @Composable fun MenuNew() = Shell(stall = LATER, page = "new")
@Preview(widthDp = 411, heightDp = 914) @Composable fun MenuTouched() = Look { Title(null, true, NoAds, frozen = true, ringed = "게임 시작", start = {}, resume = {}, again = {}, show = {}) }
@Preview(widthDp = 411, heightDp = 914) @Composable fun Awning() = Shell(cloth = .62f)
@Preview(widthDp = 411, heightDp = 1080) @Composable fun HowTo() = Shell(page = "how")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Setting() = Shell(page = "settings", stall = LATER)
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingSale() = Shell(page = "settings", offer = Offer.Open("₩2,500"))
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingOwned() = Shell(page = "settings", stall = LATER, offer = Offer.Owned)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Credit() = Shell(page = "credits")
@Preview(widthDp = 914, heightDp = 411) @Composable fun MenuWide() = Shell(stall = LATER, ads = Band)
@Preview(widthDp = 320, heightDp = 480) @Composable fun MenuSmall() = Shell(stall = LATER, ads = Band)
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.6f) @Composable fun MenuLarge() = Shell(stall = DONE, ads = Band)
@Preview(widthDp = 600, heightDp = 960) @Composable fun MenuTablet() = Shell(stall = DONE, ads = Band)
@Preview(widthDp = 914, heightDp = 411) @Composable fun HowWide() = Shell(page = "how")

// ---------------------------------------------------------------- the store's pictures (tools/store.sh)
private const val PHONE = "spec:width=1080px,height=1920px,dpi=420"
private const val COVER = "spec:width=1024px,height=500px,dpi=160"
/** The wide picture at the head of the store page: the bag as it lies on the title of a screen on its side, with nothing but the name on it. */
@Preview(device = COVER) @Composable fun StoreCover() = Box(Modifier.fillMaxSize()) {
    val picture = ImageBitmap.imageResource(R.drawable.title_wide)
    Canvas(Modifier.fillMaxSize()) { lying(picture, 62 * density, 446 * density); overLying(2.6f, 62 * density, 446 * density) }
    Column(Modifier.align(Alignment.CenterEnd).padding(end = 62.dp).offset(y = 6.dp).printed(.36f, 1.7f), horizontalAlignment = Alignment.CenterHorizontally) { Name(196.dp); Canvas(Modifier.padding(top = 14.dp).size(610.dp, 9.dp)) { rule(INK) } }
}
@Preview(device = PHONE) @Composable fun Store1() = Shell(stall = LATER)
@Preview(device = PHONE) @Composable fun Store2() = Screen(BUSY)
@Preview(device = PHONE) @Composable fun Store3() = Screen(LATER)
@Preview(device = PHONE) @Composable fun Store4() = Screen(DONE)
@Preview(device = PHONE) @Composable fun Store5() = Shell(page = "how")
