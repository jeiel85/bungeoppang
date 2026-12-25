package com.jeiel85.bungeoppang.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.jeiel85.bungeoppang.core.MOLDS
import com.jeiel85.bungeoppang.core.SHELF
import com.jeiel85.bungeoppang.core.Stall
import com.jeiel85.bungeoppang.core.TICKS

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Nothing sounds and time stands still in all of them. */
@Composable
private fun Screen(stall: () -> Stall, open: String = "", paid: Pair<Int, Int>? = null) {
    val sound = remember { object : Sounds { override fun pour() {}; override fun turn() {}; override fun take() {}; override fun toss() {}; override fun pay() {}; override fun nope() {}; override fun day() {} } }
    MaterialTheme(darkColorScheme(primary = FIRE, onPrimary = PALE, surface = PANEL, onSurface = PALE)) {
        Table(remember { stall() }, sound, true, {}, {}, open, paid, frozen = true)
    }
}

/** A stall written down by hand: the day, the money, molds, shelf and guests as wanted. `molds` and `guests` are in the stall's own words (see Stall.log). */
private fun at(day: Int, coins: Int, molds: String, tray: String = "", guests: String = "", shelf: Int = SHELF, arrived: Int = 0, served: Int = 0, sold: Int = 0, earned: Int = 0, burnt: Int = 0, ever: Int = 0) =
    Stall("1;7;$day;$coins;$shelf;$arrived;$served;${3 * TICKS};$sold;$earned;$burnt;$ever;$molds;$tray;$guests", 1)
private val clean = List(MOLDS) { "0.0.0.0" }.joinToString(",")

@Preview(name = "first", widthDp = 360, heightDp = 760) @Composable private fun First() = Screen({ Stall(seed = 7) })
// A busy moment on the first day: batter just poured, a side done, one turned and still baking, one ready to come out; two guests, one of whom can be served.
@Preview(name = "baking", widthDp = 360, heightDp = 760) @Composable private fun Baking() = Screen({ at(1, 2100, "1.0.18.0,1.0.75.0,2.0.30.70,2.0.66.64", "0g0g", "0.0.2.0,1.1.1.0", arrived = 5, served = 3, sold = 3, earned = 2100, ever = 3) })
// Later: six molds, cream, a long shelf; a dark one and a burnt one among them.
@Preview(name = "cream", widthDp = 360, heightDp = 760) @Composable private fun Cream() = Screen({ at(5, 15800, "2.1.70.80,1.0.130.0,2.0.170.70,1.1.40.0,0.0.0.0,2.1.20.125", "0g1g0d1g0g", "0.2.2.1,1.0.1.2,2.1.3.0", shelf = 10, arrived = 9, served = 6, sold = 14, earned = 10600, burnt = 1, ever = 80) })
@Preview(name = "paid", widthDp = 360, heightDp = 760) @Composable private fun Paid() = Screen({ at(2, 5600, "1.0.40.0,0.0.0.0,2.0.50.61,0.0.0.0", "0g", "2.2.2.0", arrived = 4, served = 3, sold = 5, earned = 3500, ever = 12) }, paid = 0 to 1400)
@Preview(name = "over", widthDp = 360, heightDp = 760) @Composable private fun Over() = Screen({ at(2, 9100, clean, arrived = 10, served = 10, sold = 15, earned = 10200, burnt = 1, ever = 26) })
@Preview(name = "rich", widthDp = 360, heightDp = 760) @Composable private fun Rich() = Screen({ at(9, 41500, clean + ",0.0.0.0,0.0.0.0", shelf = 10, arrived = 20, served = 20, sold = 47, earned = 35900, ever = 300) })
@Preview(name = "rules", widthDp = 360, heightDp = 760) @Composable private fun Rules() = Screen({ Stall(seed = 7) }, open = "rules")
@Preview(name = "wide", widthDp = 800, heightDp = 380) @Composable private fun Wide() = Screen({ at(5, 15800, "2.1.70.80,1.0.130.0,2.0.170.70,1.1.40.0,0.0.0.0,2.1.20.125", "0g1g0d1g0g", "0.2.2.1,1.0.1.2,2.1.3.0", shelf = 10, arrived = 9, served = 6, sold = 14, earned = 10600, burnt = 1, ever = 80) })
@Preview(name = "small", widthDp = 320, heightDp = 480) @Composable private fun Small() = Screen({ at(1, 2100, "1.0.18.0,1.0.75.0,2.0.30.70,2.0.66.64", "0g0g", "0.0.2.0,1.1.1.0", arrived = 5, served = 3, sold = 3, earned = 2100, ever = 3) })
