package com.theskillapp.skillapp.model.formatter.daterange

import android.content.Context
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.domain.model.StatisticInterval
import com.theskillapp.skillapp.shared.time.DateFormatter
import com.theskillapp.skillapp.shared.time.DisplayDateTime
import java.time.LocalDate

object WeekFormatter : DateRangeFormatter() {
    override val interval = StatisticInterval.Weekly
    override val currentDateRangeStringResId = R.string.this_week

    override fun axisLabel(date: LocalDate, display: DisplayDateTime) = display.dayAxisLabel(date)

    override fun _format(range: ClosedRange<LocalDate>, dateFormatter: DateFormatter, context: Context): String {
        return context.getString(
            R.string.date_range,
            dateFormatter.formatRangeEndpoint(range.start),
            dateFormatter.formatRangeEndpoint(range.endInclusive),
        )
    }
}
