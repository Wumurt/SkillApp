package com.theskillapp.skillapp.shared.time

import android.content.Context
import android.text.format.DateFormat
import androidx.core.os.ConfigurationCompat
import com.theskillapp.skillapp.data.extensions.sharedPrefs
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import java.util.TimeZone

internal const val DATE_STYLE_KEY = "display_date_style"
internal const val CLOCK_STYLE_KEY = "display_clock_style"

internal enum class DateStyle {
    Iso, DayFirst, MonthFirst, Localized;

    companion object {
        fun fromPreference(value: String?) = entries.firstOrNull { it.name == value } ?: Iso
    }
}

internal enum class ClockStyle {
    Iso, TwelveHour, Device;

    fun uses24Hours(deviceUses24Hours: Boolean) = when (this) {
        Iso -> true
        TwelveHour -> false
        Device -> deviceUses24Hours
    }

    companion object {
        fun fromPreference(value: String?) = entries.firstOrNull { it.name == value } ?: Iso
    }
}

internal class DisplayDateTime(
    private val dateStyle: DateStyle,
    private val use24Hours: Boolean,
    private val locale: Locale,
) {
    private fun pattern(value: String) = DateTimeFormatter.ofPattern(value, locale)

    private val dateFormatter = when (dateStyle) {
        DateStyle.Iso -> DateTimeFormatter.ISO_LOCAL_DATE
        DateStyle.DayFirst -> pattern("dd.MM.uuuu")
        DateStyle.MonthFirst -> pattern("MM/dd/uuuu")
        DateStyle.Localized -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    }
    private val shortDateFormatter = when (dateStyle) {
        DateStyle.Iso -> pattern("MM-dd")
        DateStyle.DayFirst -> pattern("dd.MM")
        DateStyle.MonthFirst -> pattern("MM/dd")
        DateStyle.Localized -> pattern("d\nMMM")
    }
    private val monthFormatter = when (dateStyle) {
        DateStyle.Iso -> pattern("uuuu-MM")
        DateStyle.DayFirst -> pattern("MM.uuuu")
        DateStyle.MonthFirst -> pattern("MM/uuuu")
        DateStyle.Localized -> pattern("LLLL uuuu")
    }
    private val shortMonthFormatter = if (dateStyle == DateStyle.Localized) pattern("MMM\nuu") else monthFormatter
    private val timeFormatter = pattern(if (use24Hours) "HH:mm" else "h:mm a")
    private val timeWithSeconds = pattern(if (use24Hours) "HH:mm:ss" else "h:mm:ss a")

    fun date(value: LocalDate): String = dateFormatter.format(value)
    fun shortDate(value: LocalDate): String = shortDateFormatter.format(value)
    fun shortMonth(value: LocalDate): String = shortMonthFormatter.format(value)
    fun month(value: LocalDate): String = monthFormatter.format(value)
    fun time(value: LocalTime): String = timeFormatter.format(value)
    fun dateTime(value: LocalDateTime): String = "${date(value.toLocalDate())} ${timeWithSeconds.format(value.toLocalTime())}"

    fun monthLabel(value: LocalDate): String = if (dateStyle == DateStyle.Localized) {
        value.month.getDisplayName(TextStyle.SHORT, locale)
    } else value.monthValue.toString().padStart(2, '0')

    fun dateInputFormat(): SimpleDateFormat? {
        val format = when (dateStyle) {
            DateStyle.Iso -> "yyyy-MM-dd"
            DateStyle.DayFirst -> "dd.MM.yyyy"
            DateStyle.MonthFirst -> "MM/dd/yyyy"
            DateStyle.Localized -> return null
        }
        return SimpleDateFormat(format, Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
    }
}

internal val Context.clockStyle: ClockStyle
    get() = ClockStyle.fromPreference(sharedPrefs.getString(CLOCK_STYLE_KEY, null))

internal fun Context.uses24HourClock(): Boolean {
    val style = clockStyle
    return style.uses24Hours(style == ClockStyle.Device && DateFormat.is24HourFormat(this))
}

internal val Context.displayDateTime: DisplayDateTime
    get() = DisplayDateTime(
        DateStyle.fromPreference(sharedPrefs.getString(DATE_STYLE_KEY, null)),
        uses24HourClock(),
        ConfigurationCompat.getLocales(resources.configuration)[0] ?: Locale.getDefault(),
    )
