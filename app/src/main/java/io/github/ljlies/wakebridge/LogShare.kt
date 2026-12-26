package io.github.ljlies.wakebridge

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.Instant
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Shares the event log, as text or as a text file. */
object LogShare {
    /** How long a shared file is kept: the app that gets it may take a while to read it. */
    private val KEEP = Duration.ofDays(1)

    /** The log in English, whatever the app's language, so that whoever gets it can read it. */
    fun text(context: Context): String {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        return buildString {
            appendLine("WakeBridge $version")
            appendLine("Android ${Build.VERSION.RELEASE}")
            appendLine("${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine()
            // Oldest first, with the full date and seconds, unlike on screen,
            // to compare with other clocks and logs
            EventLog.entries(context).asReversed().forEach { appendLine("${format("yyyy-MM-dd HH:mm:ss", it.at)}  ${it.english}") }
        }
    }

    fun shareText(context: Context, text: String) {
        choose(context, Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text))
    }

    fun shareFile(context: Context, text: String) {
        val now = Session.now()
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.filter { it.lastModified() < now.minus(KEEP).toEpochMilli() }?.forEach { it.delete() }
        val stamp = format("yyyy-MM-dd-HHmmss", now)
        val file = File(dir, "wakebridge-diagnostics-$stamp.txt")
        file.writeText(text)
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri) // carries the permission through the chooser
        choose(context, send)
    }

    private fun format(pattern: String, instant: Instant): String =
        SimpleDateFormat(pattern, Locale.ROOT).apply { timeZone = TimeZone.getTimeZone(Session.clock.zone) }
            .format(Date.from(instant))

    private fun choose(context: Context, send: Intent) = context.startActivity(Intent.createChooser(send, null))
}
