package com.theskillapp.skillapp.model.formatter.daterange

import android.content.Context
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.domain.model.StatisticInterval
import com.theskillapp.skillapp.shared.time.DateFormatter
import com.theskillapp.skillapp.shared.time.DisplayDateTime
import java.time.LocalDate

object DayFormatter : DateRangeFormatter() {
    override val interval = StatisticInterval.Daily
    override val currentDateRangeStringResId = R.string.today

    override fun axisLabel(date: LocalDate, display: DisplayDateTime) = display.dayAxisLabel(date)

    override fun _format(range: ClosedRange<LocalDate>, dateFormatter: DateFormatter, context: Context) : String{
        return dateFormatter.format(range.start)
    }
}
