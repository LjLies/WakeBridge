package io.github.ljlies.wakebridge

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.time.Duration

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
            // Oldest first, unlike on screen
            EventLog.entries(context).asReversed().forEach { appendLine("${Format.logTime(it.at)}  ${it.english}") }
        }
    }

    fun shareText(context: Context, text: String) {
        choose(context, Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text))
    }

    fun shareFile(context: Context, text: String) {
        val now = Session.now()
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.filter { it.lastModified() < now.minus(KEEP).toEpochMilli() }?.forEach { it.delete() }
        val stamp = Format.logTime(now, "yyyy-MM-dd-HHmmss")
        val file = File(dir, "wakebridge-diagnostics-$stamp.txt")
        file.writeText(text)
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri) // carries the permission through the chooser
        choose(context, send)
    }

    private fun choose(context: Context, send: Intent) = context.startActivity(Intent.createChooser(send, null))
}
