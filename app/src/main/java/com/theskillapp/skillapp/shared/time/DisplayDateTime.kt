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
    Original, Iso, DayFirst, MonthFirst, Localized;

    companion object {
        fun fromPreference(value: String?) = entries.firstOrNull { it.name == value } ?: Original
    }
}

internal enum class ClockStyle {
    Original, Iso, TwelveHour, Device;

    fun uses24Hours(deviceUses24Hours: Boolean) = when (this) {
        Original, Iso -> true
        TwelveHour -> false
        Device -> deviceUses24Hours
    }

    fun pickerUses24Hours(deviceUses24Hours: Boolean) =
        if (this == Original) deviceUses24Hours else uses24Hours(deviceUses24Hours)

    companion object {
        fun fromPreference(value: String?) = entries.firstOrNull { it.name == value } ?: Original
    }
}

internal class DisplayDateTime(
    val dateStyle: DateStyle,
    private val use24Hours: Boolean,
    val locale: Locale,
) {
    private fun pattern(value: String) = DateTimeFormatter.ofPattern(value, locale)

    private val dateFormatter = when (dateStyle) {
        DateStyle.Iso -> DateTimeFormatter.ISO_LOCAL_DATE
        DateStyle.DayFirst -> pattern("dd.MM.uuuu")
        DateStyle.MonthFirst -> pattern("MM/dd/uuuu")
        DateStyle.Original, DateStyle.Localized -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    }
    private val dayAxisFormatter = when (dateStyle) {
        DateStyle.Iso -> pattern("MM\ndd")
        DateStyle.DayFirst -> pattern("dd\nMM")
        DateStyle.MonthFirst -> pattern("MM\ndd")
        DateStyle.Original, DateStyle.Localized -> pattern("d\nMMM")
    }
    private val monthFormatter = when (dateStyle) {
        DateStyle.Iso -> pattern("uuuu-MM")
        DateStyle.DayFirst -> pattern("MM.uuuu")
        DateStyle.MonthFirst -> pattern("MM/uuuu")
        DateStyle.Original, DateStyle.Localized -> pattern("LLLL uuuu")
    }
    private val monthAxisFormatter = when (dateStyle) {
        DateStyle.Iso -> pattern("uuuu\nMM")
        DateStyle.DayFirst, DateStyle.MonthFirst -> pattern("MM\nuuuu")
        DateStyle.Original, DateStyle.Localized -> pattern("MMM\nuu")
    }
    private val originalBackupDateFormatter = pattern("MMM dd, uuuu")
    private val timeFormatter = pattern(if (use24Hours) "HH:mm" else "h:mm a")
    private val timeWithSeconds = pattern(if (use24Hours) "HH:mm:ss" else "h:mm:ss a")

    fun date(value: LocalDate): String = dateFormatter.format(value)
    fun dayAxisLabel(value: LocalDate): String = dayAxisFormatter.format(value)
    fun monthAxisLabel(value: LocalDate): String = monthAxisFormatter.format(value)
    fun month(value: LocalDate): String = monthFormatter.format(value).let { formatted ->
        if (dateStyle == DateStyle.Original) formatted.replaceFirstChar { it.titlecase(locale) } else formatted
    }
    fun time(value: LocalTime): String = timeFormatter.format(value)
    fun dateTime(value: LocalDateTime): String = "${date(value.toLocalDate())} ${timeWithSeconds.format(value.toLocalTime())}"

    fun backupDateTime(value: LocalDateTime): String =
        if (dateStyle == DateStyle.Original) {
            "${originalBackupDateFormatter.format(value)}  ${timeWithSeconds.format(value)}"
        } else dateTime(value)

    fun monthLabel(value: LocalDate): String = if (dateStyle in listOf(DateStyle.Original, DateStyle.Localized)) {
        value.month.getDisplayName(TextStyle.SHORT, locale)
    } else value.monthValue.toString().padStart(2, '0')

    fun dateInputFormat(): SimpleDateFormat? {
        val format = when (dateStyle) {
            DateStyle.Iso -> "yyyy-MM-dd"
            DateStyle.DayFirst -> "dd.MM.yyyy"
            DateStyle.MonthFirst -> "MM/dd/yyyy"
            DateStyle.Original, DateStyle.Localized -> return null
        }
        return SimpleDateFormat(format, Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
    }
}

private val Context.clockStyle: ClockStyle
    get() = ClockStyle.fromPreference(sharedPrefs.getString(CLOCK_STYLE_KEY, null))

internal fun Context.uses24HourPicker() = clockStyle.pickerUses24Hours(DateFormat.is24HourFormat(this))

internal val Context.displayDateTime: DisplayDateTime
    get() = DisplayDateTime(
        DateStyle.fromPreference(sharedPrefs.getString(DATE_STYLE_KEY, null)),
        clockStyle.uses24Hours(DateFormat.is24HourFormat(this)),
        ConfigurationCompat.getLocales(resources.configuration)[0] ?: Locale.getDefault(),
    )
