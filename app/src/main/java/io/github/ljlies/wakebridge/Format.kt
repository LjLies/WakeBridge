package io.github.ljlies.wakebridge

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Format {
    fun time(context: Context, instant: Instant): String =
        DateFormat.getTimeFormat(context).format(Date.from(instant))

    fun time(context: Context, time: LocalTime): String =
        DateFormat.getTimeFormat(context).format(
            Date.from(time.atDate(java.time.LocalDate.now()).atZone(java.time.ZoneId.systemDefault()).toInstant())
        )

    fun dateTime(context: Context, instant: Instant): String =
        DateUtils.formatDateTime(
            context, instant.toEpochMilli(),
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH
        )

    /** The same whatever the language, with the seconds, to compare the event log with others. */
    fun logTime(instant: Instant, pattern: String = "yyyy-MM-dd HH:mm:ss"): String =
        SimpleDateFormat(pattern, Locale.ROOT).apply { timeZone = TimeZone.getTimeZone(Session.clock.zone) }
            .format(Date.from(instant))

    /** Date and time in [context]'s own language ([dateTime] always uses the phone's), for the event log. */
    fun loggedDateTime(context: Context, instant: Instant): String {
        val locale = context.resources.configuration.locales[0]
        val skeleton = if (DateFormat.is24HourFormat(context)) "MMMdHm" else "MMMdhma"
        return SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(Date.from(instant))
    }

    /** "45 min", "7 h", "7 h 30 min". */
    fun duration(context: Context, duration: Duration): String = minutes(context, duration.toMinutes().toInt())

    fun minutes(context: Context, total: Int): String {
        val hours = total / 60
        val minutes = total % 60
        return when {
            hours == 0 -> context.getString(R.string.format_minutes, minutes)
            minutes == 0 -> context.getString(R.string.format_hours, hours)
            else -> context.getString(R.string.format_hours_minutes, hours, minutes)
        }
    }

    /** A short status line, shared by the main screen and the tile's subtitle. */
    fun status(context: Context, state: Session.State?, now: Instant = Session.now()): String {
        if (state == null) return context.getString(R.string.status_idle)
        val slept = state.sleptAt(now).toMinutes().toInt()
        val alarm = state.wakeAt?.let { time(context, it) }
        return when {
            !state.counting || (state.mode == WakeMode.FROM_FIRST_SLEEP && state.firstSleepAt != null) ->
                context.getString(R.string.status_alarm_at, alarm)
            state.asleepSince != null -> context.getString(R.string.status_asleep, alarm)
            slept == 0 && alarm != null -> context.getString(R.string.status_waiting_alarm, alarm)
            slept == 0 -> context.getString(R.string.status_waiting)
            alarm != null -> context.getString(
                R.string.status_awake_slept_alarm, minutes(context, slept), duration(context, state.target), alarm
            )
            else -> context.getString(
                R.string.status_awake_slept, minutes(context, slept), duration(context, state.target)
            )
        }
    }
}
