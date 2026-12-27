package com.jeiel85.bungeoppang.core

/** What is bought with coins, for every run to come. */
enum class Gear(val most: Int, private val price: Int, private val dearer: Int) {
    /** Stays golden longer. */ IRON(3, 60, 60), /** The evening lasts longer. */ LAMP(3, 80, 80), /** They wait longer. */ STOOL(4, 45, 45), /** More room for finished fish. */ TRAY(3, 40, 40), /** More coins. */ PURSE(5, 60, 60);
    fun cost(level: Int) = price + dearer * level
}
/** The cart; each but the first begins with something learned. */
enum class Cart(val price: Int, val knack: Knack?) { PLAIN(0, null), TRICYCLE(150, Knack.SIGN), TENT(240, Knack.STOVE), TRUCK(360, Knack.FIRE), TRAIN(500, Knack.EXTRA), PALACE(700, Knack.ROW) }

/** What is kept between runs. It is written as one line: `2;best score;farthest evening;runs;coins;gear,…;carts (0 or 1),…;the one in use;met guests (0 or 1),…`. */
class Save(line: String = "") {
    var best = 0; private set
    var nights = 0; private set
    var runs = 0; private set
    var coins = 0; private set
    val gear = IntArray(Gear.entries.size)
    private val carts = IntArray(Cart.entries.size) { if (it == 0) 1 else 0 }
    var cart = Cart.PLAIN; private set
    /** How often each guest was served. */
    val guests = IntArray(Guest.entries.size)

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, most: (Int) -> Int) = s.split(",").map { it.toIntOrNull() ?: -1 }.takeIf { it.size == n && it.withIndex().all { (i, v) -> v in 0..most(i) } }
        if (p.size == 9 && p[0] == "2") {
            val whole = p.subList(1, 5).map { it.toIntOrNull() ?: -1 }; val g = numbers(p[5], gear.size) { Gear.entries[it].most }; val b = numbers(p[6], carts.size) { 1 }; val u = p[7].toIntOrNull() ?: -1; val m = numbers(p[8], guests.size) { Int.MAX_VALUE }
            // (All or nothing: a line that makes no sense is not half believed.)
            if (whole.all { it >= 0 } && g != null && b != null && m != null && b[0] == 1 && u in b.indices && b[u] == 1) { best = whole[0]; nights = whole[1]; runs = whole[2]; coins = whole[3]; g.forEachIndexed { i, v -> gear[i] = v }; b.forEachIndexed { i, v -> carts[i] = v }; m.forEachIndexed { i, v -> guests[i] = v }; cart = Cart.entries[u] }
        }
    }
    operator fun get(g: Gear) = gear[g.ordinal]
    fun has(c: Cart) = carts[c.ordinal] == 1
    val line get() = "2;$best;$nights;$runs;$coins;${gear.joinToString(",")};${carts.joinToString(",")};${cart.ordinal};${guests.joinToString(",")}"

    fun buy(g: Gear): Boolean { val l = this[g]; if (l >= g.most || coins < g.cost(l)) return false; coins -= g.cost(l); gear[g.ordinal]++; return true }
    fun buy(c: Cart): Boolean { if (has(c) || coins < c.price) return false; coins -= c.price; carts[c.ordinal] = 1; cart = c; return true }
    fun use(c: Cart) { if (has(c)) cart = c }
    fun earn(n: Int) { coins = (coins + n).coerceAtMost(9_999_999) }
    fun met(g: Guest) { if (guests[g.ordinal] < 9_999_999) guests[g.ordinal]++ }
    /** A run is over. Says whether it brought more than any before. */
    fun note(score: Int, won: Int): Boolean { val more = runs > 0 && score > best; runs++; best = maxOf(best, score); nights = maxOf(nights, won); return more }
    fun wipe() { best = 0; nights = 0; runs = 0; coins = 0; gear.fill(0); carts.fill(0); carts[0] = 1; cart = Cart.PLAIN; guests.fill(0) }
}
