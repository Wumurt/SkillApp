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

    test("ISO is the default even on a device with a 12-hour clock") {
        val style = DateStyle.fromPreference(null)
        val clock = ClockStyle.fromPreference(null)
        val display = DisplayDateTime(style, clock.uses24Hours(false), Locale.US)
        display.date(date) shouldBe "2026-12-14"
        display.shortDate(date) shouldBe "12-14"
        display.month(date) shouldBe "2026-12"
        MonthFormatter.axisLabel(date, display) shouldBe "2026-12"
        display.time(time) shouldBe "19:45"
        display.dateTime(date.atTime(time)) shouldBe "2026-12-14 19:45:28"
        display.dateInputFormat()!!.parse("2026-12-14") shouldBe Date.from(date.atStartOfDay().toInstant(ZoneOffset.UTC))
        DateStyle.fromPreference("invalid") shouldBe DateStyle.Iso
        ClockStyle.fromPreference("invalid") shouldBe ClockStyle.Iso
    }

    test("date ordering and 12-hour display are independent options") {
        val dayFirst = DisplayDateTime(DateStyle.DayFirst, false, Locale.US)
        dayFirst.date(date) shouldBe "14.12.2026"
        dayFirst.shortDate(date) shouldBe "14.12"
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
