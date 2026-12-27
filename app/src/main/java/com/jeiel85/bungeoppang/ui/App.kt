package com.jeiel85.bungeoppang.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.jeiel85.bungeoppang.shop.Ads
import com.jeiel85.bungeoppang.shop.Shop
import kotlinx.coroutines.launch

/** The screens of the game: the studio's mark, the title with its menu, and the stall. */
enum class Screen { Logo, Title, Play }

/** A little shake in the hand: a tick (a mold turned, a bread taken out), a good one (a guest pays, a day is over), a bad one (a burnt bread, a full shelf). */
enum class Shake { Tick, Good, Bad }
private fun View.shake(s: Shake) = performHapticFeedback(when (s) {
    Shake.Tick -> HapticFeedbackConstants.CLOCK_TICK
    Shake.Good -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    Shake.Bad -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
})

/** What the player set: sound, and the shakes in the hand. `keep` writes a setting down under its name. */
class Taste(sound: Boolean, feel: Boolean, private val keep: (String, Boolean) -> Unit) {
    var sound by mutableStateOf(sound); private set
    var feel by mutableStateOf(feel); private set
    fun sound(on: Boolean) { sound = on; keep("sound", on) }
    fun feel(on: Boolean) { feel = on; keep("feel", on) }
}

/**
 * The whole game: the studio's mark when it is opened, then the title, and from there to the stall: its striped awning is let down over the picture and rolled up again over the counter, where it stays.
 * From the title a stall is begun or gone on with, or how to play, the settings and the credits are opened; from the stall back to the title (it is kept as it stands). A new stall in place of one where something was done is asked about first.
 * `first` is the screen to begin on (the stall, when tools/play.py asks for it). `page` is for drawing the title with a page open ("how", "settings", "credits", or "new": the question before a new stall), `cloth` for drawing it with the awning so far down.
 * `bars` is told whether the marks of the system's bar at the foot lie on something dark. `tell`, if given, is told which screen is up: "screen title -", "screen title settings", "screen play -".
 */
@Composable
fun App(kept: Kept, sound: Sounds, taste: Taste, shop: Shop, ads: Ads, buy: () -> Unit, version: String, awake: Boolean = true, first: Screen = Screen.Logo,
        page: String = "", cloth: Float = 0f, frozen: Boolean = false, bars: (Boolean) -> Unit = {}, tell: ((String) -> Unit)? = null) {
    var screen by rememberSaveable { mutableStateOf(first) }
    var open by rememberSaveable { mutableStateOf(page) }
    val view = LocalView.current; val scope = rememberCoroutineScope()
    val feel = remember(view) { { s: Shake -> if (taste.feel) view.shake(s) } }
    // How far the awning is let down, from 0 (as it hangs on this screen) to 1 (down to the foot).
    val down = remember { Animatable(cloth) }
    fun go(to: Screen, meanwhile: () -> Unit = {}) {
        if (down.isRunning) return
        scope.launch { down.animateTo(1f, tween(340, easing = FastOutSlowInEasing)); meanwhile(); screen = to; down.animateTo(0f, tween(480, 60, FastOutSlowInEasing)) }
    }

    LaunchedEffect(screen) { bars(screen != Screen.Title) }
    if (tell != null) LaunchedEffect(screen, open) { tell("screen ${screen.name.lowercase()} ${if (screen == Screen.Title && open != "") open else "-"}") }

    Box(Modifier.fillMaxSize()) {
        when (screen) {
            Screen.Play -> Booth(kept, sound, taste.sound, setSound = { taste.sound(!taste.sound) }, awake = awake, ads = ads, feel = feel, leave = { go(Screen.Title) }, tell = tell)
            Screen.Title -> {
                val books = remember(kept.stall) { kept.books }
                // (Under an open page the title is not there for a screen reader: only the page is read and touched.)
                Box(if (open != "") Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()) {
                    Title(books, taste.sound, ads, moving = awake && open == "", frozen, start = { go(Screen.Play) { kept.fresh() } }, resume = { go(Screen.Play) { kept.counting(.4f) } }, again = { open = "new" }, show = { open = it })
                }
                // (The page that is going away is still drawn while it goes.)
                var last by remember { mutableStateOf(open) }
                if (open != "") last = open
                BackHandler(open != "") { open = "" }
                AnimatedVisibility(open != "" && last != "new", enter = slideInVertically(tween(360, easing = FastOutSlowInEasing)) { -it }, exit = slideOutVertically(tween(280)) { -it }) {
                    when (last) {
                        "how" -> How(frozen) { open = "" }
                        "settings" -> Settings(taste, shop, books, version, buy, wipe = { kept.fresh() }) { open = "" }
                        else -> Credits(version) { open = "" }
                    }
                }
                AnimatedVisibility(open == "new", enter = fadeIn(tween(160)), exit = fadeOut(tween(160))) {
                    // (As it fades out the stall may be a new one already.)
                    val gone = remember { books }
                    if (gone != null) Ask("새로 시작할까요?", gone.goes(), "모두 사라지고 1일째부터 다시 해요.", "새로 시작", no = { open = "" }) { if (open == "new") { open = ""; go(Screen.Play) { kept.fresh() } } }
                }
            }
            Screen.Logo -> Unit
        }
        // (While the awning moves nothing behind it can be touched. Over the stall it is rolled up as far as it always hangs there.)
        if (down.value > 0f) {
            val eaves = if (screen == Screen.Play) WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding() + EAVES else 0.dp
            Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) { val up = eaves.toPx(); awning(density, up + (size.height + 20 * density - up) * down.value) }
        }
        AnimatedVisibility(screen == Screen.Logo, enter = fadeIn(), exit = fadeOut(tween(360))) { Logo({ if (screen == Screen.Logo) screen = Screen.Title }, frozen) }
    }
}

/** What is lost with a stall, as lines of a list. */
internal fun Books.goes() = listOf("${day}일째 노점" to "", "가진 돈" to won(coins), "틀" to "${molds}개", "선반" to "${shelf}자리")
