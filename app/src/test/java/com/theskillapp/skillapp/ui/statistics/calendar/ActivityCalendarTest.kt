package com.theskillapp.skillapp.ui.statistics.calendar

import com.theskillapp.skillapp.domain.model.MeasurementUnit
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.DayOfWeek
import java.time.YearMonth

class ActivityCalendarTest : FunSpec({
    test("a leap month starts in the locale's correct weekday column") {
        val february = YearMonth.of(2024, 2)
        val mondayGrid = calendarDays(february, DayOfWeek.MONDAY)
        mondayGrid.size shouldBe 42
        mondayGrid.take(4) shouldBe listOf(null, null, null, february.atDay(1))
        mondayGrid.filterNotNull().last() shouldBe february.atDay(29)
        calendarDays(february, DayOfWeek.SUNDAY).indexOf(february.atDay(1)) shouldBe 4
    }

    test("intensity increases at fixed thresholds and uses the selected skill's unit") {
        val time = activityThresholds(MeasurementUnit.Millis)
        listOf(0L, 1_799_999L, 1_800_000L, 3_600_000L, 7_200_000L).map {
            activityLevel(it, time)
        } shouldBe listOf(0, 1, 2, 3, 4)
        val pages = activityThresholds(MeasurementUnit.Pages)
        listOf(0L, 9L, 10L, 25L, 50L).map { activityLevel(it, pages) } shouldBe listOf(0, 1, 2, 3, 4)
    }
})
