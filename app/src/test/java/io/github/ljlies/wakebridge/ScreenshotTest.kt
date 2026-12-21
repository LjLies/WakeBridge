package io.github.ljlies.wakebridge

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.TimeZone

/** Renders the panes to PNGs for a look; only when -Dscreenshots=DIR is given. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class ScreenshotTest {
    private fun shoot(name: String, before: (Settings) -> Unit = {}, prepare: (MainActivity) -> Unit) {
        val dir = System.getProperty("screenshots")
        assumeTrue(dir != null)
        before(Settings(org.robolectric.RuntimeEnvironment.getApplication()))
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        prepare(activity)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val root = activity.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(822, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1782, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 822, 1782)
        // Checked marks and switches, without their animations
        root.jumpDrawablesToCurrentState()
        val bitmap = Bitmap.createBitmap(822, 1782, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        val file = File(dir!!, "$name.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun dayLegend() = shoot("day-legend") {}

    @Test
    fun dayClosed() = shoot("day-closed", { it.setLegendSeen(false); it.setLegendSeen(true) }) {}

    @Test
    @Config(qualifiers = "it-w411dp-h891dp-xhdpi")
    fun shiftRight() = shoot("shift-right-it", {
        it.nightStart = java.time.LocalTime.of(7, 30)
        it.nightEnd = java.time.LocalTime.of(15, 30)
        it.prefs.edit().putString("timeline_side", "right").commit()
        android.provider.Settings.System.putString(
            org.robolectric.RuntimeEnvironment.getApplication().contentResolver,
            android.provider.Settings.System.TIME_12_24, "24"
        )
    }) {
        it.findViewById<View>(R.id.tab_night).performClick()
    }

    @Test
    fun nightLegend() = shoot("night-legend") {
        it.findViewById<View>(R.id.tab_night).performClick()
    }

    // The store screenshots: DIR/store/<locale>/N.png, to be copied to
    // fastlane/metadata/android/<locale>/images/phoneScreenshots/

    private fun at(time: String) {
        Session.clock = Clock.fixed(Instant.parse("${time}Z"), ZoneOffset.UTC)
    }

    private fun storeSettings(settings: Settings) {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        WatchConnection.override = WatchConnection.State.CONNECTED
        settings.setWatch("AA:BB:CC:DD:EE:FF", "Amazfit Bip 6")
        settings.napMinutes = 30
        settings.nightStart = LocalTime.of(22, 30)
        settings.nightEnd = LocalTime.of(8, 0)
        settings.setLegendSeen(false)
        settings.setLegendSeen(true)
    }

    private fun nap(locale: String, n: Int) = shoot("store/$locale/$n", {
        storeSettings(it)
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        at("2026-11-09T14:10:00")
        Session.start(app, Session.Kind.NAP, Duration.ofMinutes(30), WakeMode.SLEEP_ONLY)
        at("2026-11-09T14:18:00")
        Session.onFellAsleep(app)
        at("2026-11-09T14:32:00")
    }) {}

    private fun night(locale: String, n: Int) = shoot("store/$locale/$n", {
        storeSettings(it)
        it.nightEvery = true
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        at("2026-11-09T22:30:00")
        Session.start(
            app, Session.Kind.NIGHT, Duration.ofMinutes(450), WakeMode.SLEEP_ONLY, Instant.parse("2026-11-10T08:00:00Z")
        )
        at("2026-11-09T22:55:00")
        Session.onFellAsleep(app)
        at("2026-11-10T02:20:00")
    }) {
        it.findViewById<View>(R.id.tab_night).performClick()
    }

    private fun timeline(locale: String, n: Int) = shoot("store/$locale/$n", {
        storeSettings(it)
        it.prefs.edit().remove("legend_seen_night").commit()
        at("2026-11-09T18:40:00")
    }) {
        it.findViewById<View>(R.id.tab_night).performClick()
    }

    private fun settings(locale: String, n: Int) = shoot("store/$locale/$n", {
        storeSettings(it)
        at("2026-11-09T18:40:00")
    }) {
        it.findViewById<View>(R.id.tab_settings).performClick()
    }

    @After
    fun tearDown() {
        WatchConnection.override = null
        Session.clock = Clock.systemDefaultZone()
        TimeZone.setDefault(null)
    }

    @Test
    fun storeEnglish1() = night("en-US", 1)

    @Test
    fun storeEnglish2() = nap("en-US", 2)

    @Test
    fun storeEnglish3() = timeline("en-US", 3)

    @Test
    fun storeEnglish4() = settings("en-US", 4)

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xhdpi")
    fun storeEnglish5() = night("en-US", 5)

    @Test
    @Config(qualifiers = "it-w411dp-h891dp-xhdpi")
    fun storeItalian1() = night("it-IT", 1)

    @Test
    @Config(qualifiers = "it-w411dp-h891dp-xhdpi")
    fun storeItalian2() = nap("it-IT", 2)

    @Test
    @Config(qualifiers = "it-w411dp-h891dp-xhdpi")
    fun storeItalian3() = timeline("it-IT", 3)

    @Test
    @Config(qualifiers = "it-w411dp-h891dp-xhdpi")
    fun storeItalian4() = settings("it-IT", 4)

    @Test
    @Config(qualifiers = "it-w411dp-h891dp-night-xhdpi")
    fun storeItalian5() = night("it-IT", 5)
}
