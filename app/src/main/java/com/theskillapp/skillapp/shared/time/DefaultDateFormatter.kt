package com.theskillapp.skillapp.shared.time

import android.content.Context
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.domain.time.DateProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.format.TextStyle
import javax.inject.Inject

class DefaultDateFormatter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dateProvider: DateProvider,
) : DateFormatter {
    override fun format(date: LocalDate?): String {
        if (date == null) return ""
        val display = context.displayDateTime
        if (display.dateStyle != DateStyle.Original) return display.date(date)

        val today = dateProvider.getCurrentDateWithRespectToDayStartTime()
        if (date == today) return context.getString(R.string.today)
        if (date == today.minusDays(1)) return context.getString(R.string.yesterday)
        val weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, display.locale)
        val month = date.month.getDisplayName(TextStyle.SHORT, display.locale)
        return if (date.year == today.year) {
            context.getString(R.string.date, weekday, month, date.dayOfMonth)
        } else {
            context.getString(R.string.date_with_year, weekday, month, date.dayOfMonth, date.year)
        }
    }

    override fun formatRangeEndpoint(date: LocalDate): String {
        val display = context.displayDateTime
        return if (display.dateStyle == DateStyle.Original) {
            context.getString(R.string.date_month_and_day, display.monthLabel(date), date.dayOfMonth)
        } else display.date(date)
    }
}
