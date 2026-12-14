package com.theskillapp.skillapp.shared.chart.valueformatter

import com.github.mikephil.charting.formatter.ValueFormatter
import com.theskillapp.skillapp.model.UiStatisticInterval
import com.theskillapp.skillapp.shared.time.DisplayDateTime

internal class DateRangeValueFormatter(
    private val interval: UiStatisticInterval,
    private val display: DisplayDateTime,
) : ValueFormatter() {
    override fun getFormattedValue(value: Float): String {
        val dateRange = interval.domainCounterpart.toDateRange(value.toLong())
        return interval.formatter.axisLabel(dateRange.start, display)
    }
}
