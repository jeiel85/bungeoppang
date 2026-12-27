package com.jeiel85.bungeoppang.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.jeiel85.bungeoppang.core.Breaks
import com.jeiel85.bungeoppang.shop.NoAds
import com.jeiel85.bungeoppang.shop.PlayAds
import com.jeiel85.bungeoppang.shop.PlayShop

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    private lateinit var kept: Kept
    private lateinit var shop: PlayShop
    private val prefs by lazy { getSharedPreferences("play", Context.MODE_PRIVATE) }
    private var resumed = false
    private var focused = false
    private var asked = false
    /** Whether the game is in front: resumed, and its window the one that is touched (not under the notification shade, a system dialog or an ad). */
    private var awake by mutableStateOf(false)
    /** In a build that can be debugged, which screen is up and what the stall, the shop and the ads do is also written to the log (tag "bungeoppang"), for tools/play.py. */
    private val tell: ((String) -> Unit)? by lazy { if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) { words: String -> Log.d("bungeoppang", words); Unit } else null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        shop = PlayShop(this, prefs, tell)
        bars(true)
        // (A debug build can be started at the stall, for tools/play.py: --ez play true; with every new stall beginning in a state of its own: --es from "1;7;1;0;…", in the words of Stall.log;
        // without ads, so that none comes between its touches: --ez ads false; or with a full-screen ad due after the very first day, to see one: --ez eager true.)
        val play = tell != null && intent.getBooleanExtra("play", false)
        kept = Kept(prefs.getString("stall", "").orEmpty(), if (tell != null) intent.getStringExtra("from").orEmpty() else "") { log -> prefs.edit { putString("stall", log) } }
        val ads = if (tell != null && !intent.getBooleanExtra("ads", true)) NoAds else PlayAds(this, { shop.free }, if (tell != null && intent.getBooleanExtra("eager", false)) Breaks(1, 0) else Breaks(), tell)
        val taste = Taste(prefs.getBoolean("sound", true), prefs.getBoolean("feel", true)) { name, on -> prefs.edit { putBoolean(name, on) } }
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        setContent {
            sound.on = taste.sound
            MaterialTheme(lightColorScheme(primary = INK, onPrimary = KRAFT, surface = KRAFT, onSurface = PRINT)) {
                App(kept, sound, taste, shop, ads, buy = { shop.buy(this) }, version = version, awake = awake, first = if (play) Screen.Play else Screen.Logo, bars = ::bars, tell = tell)
            }
        }
    }
    /** The marks of the system's bars: light ones at the top, which is the evening sky or the awning; at the foot dark ones over the paper of the title, light ones over the stall. */
    private fun bars(dark: Boolean) = enableEdgeToEdge(SystemBarStyle.dark(0), if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0))
    // (Coming back, Play is asked again what is owned: a purchase may have been made, or given back, meanwhile.)
    override fun onResume() { super.onResume(); resumed = true; awake = focused; if (asked) shop.ask(); asked = true }
    /** The stall is written down as it stands, breads in the molds and all: time only goes on while it is in front. */
    override fun onPause() { resumed = false; awake = false; kept.save(); super.onPause() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); focused = hasFocus; awake = resumed && focused }
    override fun onDestroy() { shop.close(); sound.release(); super.onDestroy() }
}
