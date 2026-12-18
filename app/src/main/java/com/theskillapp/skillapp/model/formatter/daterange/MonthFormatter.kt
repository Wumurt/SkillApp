package com.theskillapp.skillapp.model.formatter.daterange

import android.content.Context
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.domain.model.StatisticInterval
import com.theskillapp.skillapp.shared.time.DateFormatter
import com.theskillapp.skillapp.shared.time.DisplayDateTime
import com.theskillapp.skillapp.shared.time.displayDateTime
import java.time.LocalDate

object MonthFormatter : DateRangeFormatter() {
    override val interval = StatisticInterval.Monthly
    override val currentDateRangeStringResId = R.string.this_month

    override fun axisLabel(date: LocalDate, display: DisplayDateTime) = display.monthAxisLabel(date)

    override fun _format(range: ClosedRange<LocalDate>, dateFormatter: DateFormatter, context: Context): String {
        return context.displayDateTime.month(range.start)
    }
}
