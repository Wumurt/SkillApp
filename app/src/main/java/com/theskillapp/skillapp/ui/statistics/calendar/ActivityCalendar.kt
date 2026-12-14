package com.theskillapp.skillapp.ui.statistics.calendar

import com.theskillapp.skillapp.domain.model.ActivityThresholds
import com.theskillapp.skillapp.domain.model.MeasurementUnit
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

internal enum class CalendarPeriod {
    Month, Last365Days, ThisYear;

    fun dates(selected: LocalDate, today: LocalDate): ClosedRange<LocalDate> = when (this) {
        Month -> YearMonth.from(selected).let { it.atDay(1)..it.atEndOfMonth() }
        Last365Days -> today.minusDays(364)..today
        ThisYear -> today.withDayOfYear(1)..today
    }
}

internal fun calendarDays(month: YearMonth, firstDay: DayOfWeek): List<LocalDate?> {
    val start = month.atDay(1)
    val offset = (start.dayOfWeek.value - firstDay.value).mod(7)
    return List(42) { index ->
        val day = index - offset + 1
        if (day in 1..month.lengthOfMonth()) month.atDay(day) else null
    }
}

internal fun activityThresholds(unit: MeasurementUnit<*>): List<Long> = when (unit) {
    MeasurementUnit.Millis -> listOf(30L, 60L, 120L).map { it * 60_000 }
    MeasurementUnit.Meters -> listOf(1_000, 3_000, 6_000)
    MeasurementUnit.Times -> listOf(2, 5, 10)
    MeasurementUnit.Pages -> listOf(10, 25, 50)
    MeasurementUnit.Steps -> listOf(1_000, 3_000, 7_000)
    MeasurementUnit.Reps -> listOf(10, 25, 50)
    MeasurementUnit.Kilograms -> listOf(10, 25, 50)
    MeasurementUnit.Calories -> listOf(100, 250, 500)
}

internal fun activityLevel(count: Long, thresholds: List<Long>): Int =
    if (count <= 0) 0 else 1 + thresholds.count { count >= it }

internal fun calendarWeeks(range: ClosedRange<LocalDate>, firstDay: DayOfWeek): List<List<LocalDate?>> {
    val start = range.start.minusDays((range.start.dayOfWeek.value - firstDay.value).mod(7).toLong())
    val weekCount = ChronoUnit.DAYS.between(start, range.endInclusive).toInt() / 7 + 1
    return List(weekCount) { week ->
        List(7) { weekday -> start.plusDays(week * 7L + weekday).takeIf { it in range } }
    }
}

internal fun parseThresholds(values: List<String>, multiplier: Long): ActivityThresholds? {
    if (values.size != 3) return null
    val counts = values.map { value ->
        val amount = value.trim().toLongOrNull() ?: return null
        if (amount !in 1..Long.MAX_VALUE / multiplier) return null
        amount * multiplier
    }
    val (medium, high, highest) = counts
    if (medium >= high || high >= highest) return null
    return ActivityThresholds(medium, high, highest)
}
