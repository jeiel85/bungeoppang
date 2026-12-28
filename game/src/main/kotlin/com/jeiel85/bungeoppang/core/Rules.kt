package com.jeiel85.bungeoppang.core

/** Every number that decides how an evening goes. */
object Rules {
    const val COLUMNS = 3
    const val ROWS = 2
    const val MOST_ROWS = 4
    /** Seconds from pouring (or turning) until a side is golden, how long it stays so, and after how many more it is charcoal. */
    const val SIDE = 2.3f
    const val GOLDEN = .95f
    const val BURN = 1.5f
    /** Before this part of the time a side is still dough and nothing can be done with it. */
    const val DOUGH = .55f
    const val LONG = 45f
    const val PLACES = 3
    const val TRAY = 9
    /** Golden sides in a row: each makes everything dearer by this part, up to so many. */
    const val CHAIN = .03f
    const val MOST_CHAIN = 40
    const val PALE = .5f
    fun goal(night: Int): Int { var g = 140.0; repeat(night - 1) { g = g * 1.17 + 25 }; return (g / 10).toInt() * 10 }
    /** Seconds between two guests. */
    fun gap(night: Int) = (4.6f - .16f * night).coerceAtLeast(2.2f)
    fun patience(night: Int) = (1f - .02f * (night - 1)).coerceAtLeast(.62f)
    const val OFFERS = 3
    const val MORE = 20f
    fun coins(nights: Int, score: Int, purse: Int) = ((nights * 8 + score / 220) * (1 + .2f * purse)).toInt()
}
enum class Filling(val price: Int, val from: Int) { BEAN(10, 1), CREAM(12, 1), SWEET(15, 3), PIZZA(19, 6) }
/** How a side, or a whole fish, came out. */
enum class Bake { DOUGH, PALE, GOLDEN, DARK, COAL }
/** Who comes. `wait`: seconds of patience; `size`: how many fish; `tip`: how much more for being quick. */
enum class Guest(val wait: Float, val size: IntRange, val tip: Float, val from: Int) {
    STUDENT(17f, 1..2, .3f, 1), CLERK(24f, 3..5, .3f, 1), GRANNY(34f, 2..3, .8f, 1), /** Only cream. */ KID(15f, 1..2, .2f, 2), /** Two kinds, as many of each. */ COUPLE(22f, 2..4, .5f, 2), /** Hardly any time, and generous. */ RIDER(10f, 1..2, 1.6f, 3),
    /** Takes golden ones only, and pays for it. */ CRITIC(28f, 2..3, 2f, 4), /** Wants nothing but takes: has to be chased off. */ CAT(9f, 0..0, 0f, 3)
}
/** What an evening is like. */
enum class Night(val from: Int = 1) { PLAIN, /** School is over: many, small orders. */ SCHOOL, /** Bitter cold: dearer, but nobody likes to wait. */ COLD, /** Snow: few, with large orders. */ SNOW, /** A fair: critics and couples. */ FAIR, /** The cats of the quarter meet. */ CATS(4),
    /** Everything goes well: a golden side counts for two in the chain. */ FEVER(5), /** The lights are out, only the coals glow; whoever comes all the same pays more. */ BLACKOUT(5), /** The last days of the year: many, and one more for each. */ YEAREND(7) }
/** What is learned after an evening. */
enum class Knack(val most: Int) {
    /** One row of moulds more. */ ROW(2), /** Hotter: a side is done sooner. */ FIRE(3), /** Stays golden longer. */ THICK(3), /** Burns later. */ LOW(2), /** Every eighth golden fish is two. */ EXTRA(3), /** More guests. */ SIGN(3),
    /** They wait longer. */ STOVE(3), /** Dearer. */ STUFFED(4), /** More for being quick. */ REGULAR(3), /** The chain counts for more. */ RHYTHM(3), /** The first slips of an evening do not break the chain. */ GLOVE(2), /** Too dark ones sell as well as golden ones. */ SCRAPER(1)
}
