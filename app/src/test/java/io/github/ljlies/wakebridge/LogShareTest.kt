package io.github.ljlies.wakebridge

import android.app.Application
import android.content.DialogInterface
import android.content.Intent
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.appbar.MaterialToolbar
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LogShareTest {
    private lateinit var app: Application

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        at("2026-11-10T03:20:05")
    }

    @After
    fun tearDown() {
        Session.clock = Clock.systemDefaultZone()
    }

    private fun at(time: String) {
        Session.clock = Clock.fixed(Instant.parse("${time}Z"), ZoneOffset.UTC)
    }

    /** The intent inside the share sheet that [button] on the Share screen opens. */
    private fun share(button: Int): Intent {
        val activity = Robolectric.buildActivity(ShareActivity::class.java).setup().get()
        activity.findViewById<Button>(button).performClick()
        val chooser = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        return chooser.getParcelableExtra(Intent.EXTRA_INTENT)!!
    }

    @Test
    fun sharesAsText() {
        EventLog.add(app) { getString(R.string.log_woke_up) }
        val send = share(R.id.share_text)
        assertFalse(send.hasExtra(Intent.EXTRA_STREAM))
        val lines = send.getStringExtra(Intent.EXTRA_TEXT)!!.lines()
        assertTrue(lines[0].startsWith("WakeBridge "))
        assertEquals("Android 15", lines[1])
        assertEquals("", lines[3])
        assertEquals("2026-11-10 03:20:05  Gadgetbridge: woke up", lines[4])
    }

    // One test for all about files: FileProvider remembers the first test's cache folder
    @Test
    fun sharesAFileOthersCanRead() {
        EventLog.add(app) { "perché no" }
        val dir = File(app.cacheDir, "shared").apply { mkdirs() }
        fun file(name: String, hours: Long) = File(dir, name).apply {
            writeText("x")
            setLastModified(Session.now().minus(Duration.ofHours(hours)).toEpochMilli())
        }
        val old = file("old.txt", 25)
        val recent = file("recent.txt", 1)

        val send = share(R.id.share_file)
        assertEquals("text/plain", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertFalse(send.hasExtra(Intent.EXTRA_TEXT))
        val uri = send.clipData!!.getItemAt(0).uri
        assertEquals("content", uri.scheme)
        assertEquals("wakebridge-diagnostics-2026-11-10-032005.txt", uri.lastPathSegment)
        assertEquals(LogShare.text(app), app.contentResolver.openInputStream(uri)!!.use { it.reader().readText() })
        assertTrue(LogShare.text(app).contains("perché no"))
        assertFalse(old.exists())
        assertTrue(recent.exists())
    }

    @Test
    @Config(qualifiers = "it")
    fun shownInItalianSharedInEnglish() {
        WatchConnection.override = WatchConnection.State.CONNECTED
        try {
            Settings(app).setWatch("AA:BB:CC:DD:EE:FF", "Amazfit Bip 6")
            Session.start(app, Session.Kind.NAP, Duration.ofMinutes(90), WakeMode.SLEEP_ONLY)
        } finally {
            WatchConnection.override = null
        }
        val at = Instant.parse("2026-01-09T14:10:00Z")
        EventLog.add(app) { getString(R.string.log_force_stopped, Format.loggedDateTime(this, at)) }
        assertTrue(EventLog.format(app).contains("Avviata: "))
        assertTrue(EventLog.format(app).contains("9 gen"))
        val shared = LogShare.text(app)
        assertTrue(shared, shared.contains("Started: Nap, 1 h 30 min"))
        assertTrue(shared, shared.contains("force-stopped (Jan 9"))
        assertFalse(shared, shared.contains("Avviata"))
    }

    @Test
    fun eventsFromEarlierVersionsStayReadable() {
        val saved = "${Instant.parse("2026-11-09T23:10:00Z").toEpochMilli()}\tGadgetbridge: inizio del sonno"
        Storage.deviceProtected(app, "event_log").edit().putString("entries", saved).commit()
        EventLog.add(app) { getString(R.string.log_woke_up) }
        assertTrue(EventLog.format(app).endsWith("Gadgetbridge: inizio del sonno"))
        assertEquals(
            listOf("2026-11-09 23:10:00  Gadgetbridge: inizio del sonno", "2026-11-10 03:20:05  Gadgetbridge: woke up"),
            LogShare.text(app).trim().lines().drop(4)
        )
    }

    @Test
    fun clearAsksFirst() {
        EventLog.add(app) { "event" }
        val activity = Robolectric.buildActivity(DiagnosticsActivity::class.java).setup().get()
        fun answer(button: Int) {
            activity.findViewById<Button>(R.id.clear_log).performClick()
            (ShadowDialog.getLatestDialog() as AlertDialog).getButton(button).performClick()
            ShadowLooper.idleMainLooper()
        }
        answer(DialogInterface.BUTTON_NEGATIVE)
        assertEquals(1, EventLog.entries(app).size)
        answer(DialogInterface.BUTTON_POSITIVE)
        assertEquals(0, EventLog.entries(app).size)
        assertEquals("Nothing yet", activity.findViewById<TextView>(R.id.event_log).text.toString())
        assertFalse(activity.findViewById<Button>(R.id.clear_log).isEnabled)
    }

    @Test
    fun shareIconOnlyWithEvents() {
        val activity = { Robolectric.buildActivity(DiagnosticsActivity::class.java).setup().get() }
        fun icon(activity: DiagnosticsActivity) =
            activity.findViewById<MaterialToolbar>(R.id.toolbar).menu.findItem(R.id.share)
        assertFalse(icon(activity()).isEnabled)
        EventLog.add(app) { "event" }
        val withEvents = activity()
        assertNotNull(withEvents.findViewById<MaterialToolbar>(R.id.toolbar).navigationIcon)
        assertTrue(icon(withEvents).isEnabled)
        withEvents.findViewById<MaterialToolbar>(R.id.toolbar).menu.performIdentifierAction(R.id.share, 0)
        assertEquals(ShareActivity::class.java.name, shadowOf(withEvents).nextStartedActivity.component!!.className)
    }
}
