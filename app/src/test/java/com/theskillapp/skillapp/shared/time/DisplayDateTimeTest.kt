package com.theskillapp.skillapp.shared.time

import com.theskillapp.skillapp.model.formatter.daterange.DayFormatter
import com.theskillapp.skillapp.model.formatter.daterange.MonthFormatter
import com.theskillapp.skillapp.model.formatter.daterange.WeekFormatter
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

class DisplayDateTimeTest : FunSpec({
    val date = LocalDate.of(2026, 12, 14)
    val time = LocalTime.of(19, 45, 28)

    test("unset preferences restore the original date and clock conventions") {
        val style = DateStyle.fromPreference(null)
        val clock = ClockStyle.fromPreference(null)
        val display = DisplayDateTime(style, clock.uses24Hours(false), Locale.US)
        display.dateInputFormat() shouldBe null
        display.time(time) shouldBe "19:45"
        display.backupDateTime(date.atTime(time)) shouldBe "Dec 14, 2026  19:45:28"
        DayFormatter.axisLabel(date, display) shouldBe "14\nDec"
        MonthFormatter.axisLabel(date, display) shouldBe "Dec\n26"
        clock.pickerUses24Hours(false) shouldBe false
        clock.pickerUses24Hours(true) shouldBe true
        DateStyle.fromPreference("invalid") shouldBe style
        ClockStyle.fromPreference("invalid") shouldBe clock
    }

    test("explicit ISO preferences still use ISO dates and a 24-hour clock") {
        val display = DisplayDateTime(
            DateStyle.fromPreference("Iso"), ClockStyle.fromPreference("Iso").uses24Hours(false), Locale.US,
        )
        display.date(date) shouldBe "2026-12-14"
        display.month(date) shouldBe "2026-12"
        display.time(time) shouldBe "19:45"
        display.dateTime(date.atTime(time)) shouldBe "2026-12-14 19:45:28"
        display.dateInputFormat()!!.parse("2026-12-14") shouldBe Date.from(date.atStartOfDay().toInstant(ZoneOffset.UTC))
    }

    test("number-based date styles split every day, week and month axis label") {
        val expectedLines = mapOf(
            DateStyle.Iso to ("12\n14" to "2026\n12"),
            DateStyle.DayFirst to ("14\n12" to "12\n2026"),
            DateStyle.MonthFirst to ("12\n14" to "12\n2026"),
        )
        for ((style, labels) in expectedLines) {
            val display = DisplayDateTime(style, true, Locale.US)
            DayFormatter.axisLabel(date, display) shouldBe labels.first
            WeekFormatter.axisLabel(date, display) shouldBe labels.first
            MonthFormatter.axisLabel(date, display) shouldBe labels.second
        }
    }

    test("date ordering and 12-hour display are independent options") {
        val dayFirst = DisplayDateTime(DateStyle.DayFirst, false, Locale.US)
        dayFirst.date(date) shouldBe "14.12.2026"
        dayFirst.time(time) shouldBe "7:45 PM"
        dayFirst.dateTime(date.atTime(time)) shouldBe "14.12.2026 7:45:28 PM"
        val monthFirst = DisplayDateTime(DateStyle.MonthFirst, true, Locale.US)
        monthFirst.date(date) shouldBe "12/14/2026"
        monthFirst.time(LocalTime.MIDNIGHT) shouldBe "00:00"
    }

    test("the localized date and device clock use device conventions only when selected") {
        DisplayDateTime(DateStyle.Localized, false, Locale.US).date(date) shouldBe "Dec 14, 2026"
        ClockStyle.Device.uses24Hours(false) shouldBe false
        ClockStyle.Device.uses24Hours(true) shouldBe true
        ClockStyle.TwelveHour.uses24Hours(true) shouldBe false
    }

    test("localized chart dates put the day above the abbreviated month") {
        val display = DisplayDateTime(DateStyle.Localized, true, Locale.forLanguageTag("ru-RU"))
        val december = LocalDate.of(2026, 12, 12)
        DayFormatter.axisLabel(december, display) shouldBe "12\nдек."
        WeekFormatter.axisLabel(december, display) shouldBe "12\nдек."
        MonthFormatter.axisLabel(december, display) shouldBe "дек.\n26"
        display.date(december).contains('\n') shouldBe false
    }
})
