package io.github.ljlies.wakebridge

import android.app.Application
import android.content.DialogInterface
import android.content.Intent
import android.widget.Button
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    /** The intent inside the share sheet that [which] of the Share dialog's buttons opens. */
    private fun share(which: Int): Intent {
        val activity = Robolectric.buildActivity(SetupActivity::class.java).setup().get()
        activity.findViewById<Button>(R.id.share_log).performClick()
        val dialog = ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
        dialog.getButton(which).performClick()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val chooser = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        return chooser.getParcelableExtra(Intent.EXTRA_INTENT)!!
    }

    @Test
    fun sharesAsText() {
        EventLog.add(app) { getString(R.string.log_woke_up) }
        val send = share(DialogInterface.BUTTON_POSITIVE)
        assertFalse(send.hasExtra(Intent.EXTRA_STREAM))
        val lines = send.getStringExtra(Intent.EXTRA_TEXT)!!.lines()
        assertTrue(lines[0].startsWith("WakeBridge ") && lines[0].contains(", Android 15, "))
        assertEquals("2026-11-10 03:20:05  Gadgetbridge: woke up", lines[2])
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

        val send = share(DialogInterface.BUTTON_NEGATIVE)
        assertEquals("text/plain", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertFalse(send.hasExtra(Intent.EXTRA_TEXT))
        val uri = send.clipData!!.getItemAt(0).uri
        assertEquals("content", uri.scheme)
        assertEquals("wakebridge-events-2026-11-10-032005.txt", uri.lastPathSegment)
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
            listOf("2026-11-10 03:20:05  Gadgetbridge: woke up", "2026-11-09 23:10:00  Gadgetbridge: inizio del sonno"),
            LogShare.text(app).trim().lines().drop(2)
        )
    }

    @Test
    fun offeredOnlyWithEvents() {
        val enabled = {
            Robolectric.buildActivity(SetupActivity::class.java).setup().get()
                .findViewById<Button>(R.id.share_log).isEnabled
        }
        assertFalse(enabled())
        EventLog.add(app) { "event" }
        assertTrue(enabled())
    }
}
