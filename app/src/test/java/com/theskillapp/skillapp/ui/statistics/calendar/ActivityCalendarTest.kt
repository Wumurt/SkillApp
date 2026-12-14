package com.theskillapp.skillapp.ui.statistics.calendar

import com.theskillapp.skillapp.domain.model.MeasurementUnit
import com.theskillapp.skillapp.domain.model.ActivityThresholds
import com.theskillapp.skillapp.domain.model.Skill
import com.theskillapp.skillapp.domain.model.SkillStatistic
import com.theskillapp.skillapp.domain.model.Statistic
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.DayOfWeek
import java.time.LocalDate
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

    test("rolling year includes today and 364 previous days even across a leap day") {
        val today = LocalDate.of(2024, 3, 10)
        val range = CalendarPeriod.Last365Days.dates(today.minusYears(3), today)
        range.start shouldBe LocalDate.of(2023, 3, 12)
        range.endInclusive shouldBe today
        val days = calendarWeeks(range, DayOfWeek.MONDAY).flatten().filterNotNull()
        days.first() shouldBe range.start
        days.last() shouldBe today
        days.toSet().size shouldBe 365
        (LocalDate.of(2024, 2, 29) in days) shouldBe true
    }

    test("this year starts on January 1 while the month uses the selected date") {
        val today = LocalDate.of(2024, 1, 3)
        val selected = LocalDate.of(2023, 12, 22)
        val range = CalendarPeriod.ThisYear.dates(selected, today)
        range.start shouldBe LocalDate.of(2024, 1, 1)
        range.endInclusive shouldBe today
        calendarWeeks(range, DayOfWeek.SUNDAY).single().map { it?.dayOfMonth } shouldBe
            listOf(null, 1, 2, 3, null, null, null)
        CalendarPeriod.Month.dates(selected, today) shouldBe
            (LocalDate.of(2023, 12, 1)..LocalDate.of(2023, 12, 31))
    }

    test("each skill can use distinct cutoffs without changing the zero level") {
        val reading = parseThresholds(listOf("5", "10", "15"), 60_000L)
        reading shouldBe ActivityThresholds(300_000, 600_000, 900_000)
        val language = parseThresholds(listOf("30", "60", "120"), 60_000L)!!
        val sample = 15 * 60_000L
        activityLevel(sample, reading!!.asList()) shouldBe 4
        activityLevel(sample, language.asList()) shouldBe 1
        activityLevel(0, reading.asList()) shouldBe 0
    }

    test("threshold editor rejects unordered, zero, missing, and overflowing values") {
        parseThresholds(listOf("5", "5", "15"), 60_000L) shouldBe null
        parseThresholds(listOf("0", "10", "15"), 60_000L) shouldBe null
        parseThresholds(listOf("5", "10", ""), 60_000L) shouldBe null
        parseThresholds(listOf("5", "10", Long.MAX_VALUE.toString()), 60_000L) shouldBe null
        parseThresholds(listOf("3", "7", "12"), 1L) shouldBe ActivityThresholds(3, 7, 12)
    }

    test("one day retains separate skill colors, units, and intensity levels") {
        val date = LocalDate.of(2026, 12, 14)
        val time = Skill("English", MeasurementUnit.Millis, 0, 0, id = 1, color = 0xFFEE7733.toInt())
        val pages = Skill("Reading", MeasurementUnit.Pages, 0, 0, id = 2,
            activityThresholds = ActivityThresholds(4, 8, 12))
        val zero = Skill("Drawing", MeasurementUnit.Millis, 0, 0, id = 3)
        val totals = activityByDate(listOf(
            SkillStatistic(2, Statistic(date, 9)),
            SkillStatistic(1, Statistic(date, 45 * 60_000L)),
            SkillStatistic(3, Statistic(date, 0)),
            SkillStatistic(1, Statistic(date.plusDays(1), 1000)),
        ))
        dailySkillActivity(listOf(time, pages, zero), totals.getValue(date)) shouldBe listOf(
            DailySkillActivity(time, 45 * 60_000L, 2),
            DailySkillActivity(pages, 9, 3),
        )
        dailySkillActivity(listOf(zero), totals.getValue(date)) shouldBe emptyList()
        totals[date.plusDays(1)] shouldBe mapOf(1 to 1000L)
    }
})
