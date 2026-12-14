package com.theskillapp.skillapp.model.formatter.daterange

import android.content.Context
import com.theskillapp.skillapp.domain.model.StatisticInterval
import com.theskillapp.skillapp.shared.time.DateFormatter
import com.theskillapp.skillapp.shared.time.DisplayDateTime
import java.time.LocalDate

abstract class DateRangeFormatter {
    abstract val currentDateRangeStringResId: Int
    abstract val interval: StatisticInterval

    fun format(range: ClosedRange<LocalDate>, dateFormatter: DateFormatter, context: Context): String {
       if (range == interval.getCurrentDateRange()) {
            return context.getString(currentDateRangeStringResId)
        }

        return _format(range, dateFormatter, context)
    }

    internal abstract fun axisLabel(date: LocalDate, display: DisplayDateTime): String
    protected abstract fun _format(range: ClosedRange<LocalDate>, dateFormatter: DateFormatter, context: Context): String
}
