package io.github.ljlies.wakebridge

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import java.time.Instant
import java.util.Locale

/** The most recent events, shown on the setup screen to check that Gadgetbridge's events arrive. */
object EventLog {
    private const val MAX_ENTRIES = 30
    private const val KEY = "entries"

    /** [message] is in the app's language, for the screen; [english] is for sharing. */
    data class Entry(val at: Instant, val message: String, val english: String)

    /** [message] is called twice, on a context in the app's language and on one in English. */
    @SuppressLint("AppBundleLocaleChanges") // Published as an APK, with all its languages
    fun add(context: Context, message: Context.() -> String) {
        val english = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val fields = listOf(
            "${Session.now().toEpochMilli()}", context.message(), context.createConfigurationContext(english).message()
        )
        val entries = listOf(fields.joinToString("\t")) + load(context)
        prefs(context).edit().putString(KEY, entries.take(MAX_ENTRIES).joinToString("\n")).apply()
    }

    /** Newest first. Those saved before 0.6.0 have no English: they stay as they were written. */
    fun entries(context: Context): List<Entry> = load(context).map { line ->
        val fields = line.split("\t")
        val message = fields.getOrElse(1) { "" }
        Entry(Instant.ofEpochMilli(fields[0].toLongOrNull() ?: 0), message, fields.getOrElse(2) { message })
    }

    /** Newest first, as "timestamp\tmessage\tEnglish message". */
    private fun load(context: Context): List<String> =
        prefs(context).getString(KEY, null)?.split("\n")?.filter { it.isNotEmpty() } ?: emptyList()

    fun format(context: Context): String =
        entries(context).joinToString("\n") { "${Format.dateTime(context, it.at)}  ${it.message}" }

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }

    // Device-protected, so the phone alarm can log while the phone is still locked after a restart
    private fun prefs(context: Context) = Storage.deviceProtected(context, "event_log")
}
