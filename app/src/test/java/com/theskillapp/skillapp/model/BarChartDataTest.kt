package com.theskillapp.skillapp.model

import com.theskillapp.skillapp.domain.model.MeasurementUnit
import com.theskillapp.skillapp.domain.model.Skill
import com.theskillapp.skillapp.domain.model.SkillStatistic
import com.theskillapp.skillapp.domain.model.Statistic
import com.theskillapp.skillapp.domain.model.StatisticInterval
import com.theskillapp.skillapp.model.UiGoal.Type
import com.theskillapp.skillapp.model.UiMeasurementUnit.Millis
import com.theskillapp.skillapp.model.UiStatisticInterval.Daily
import com.theskillapp.skillapp.model.UiStatisticInterval.Weekly
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class BarChartDataTest : FunSpec({
    test("two hours of English and three of reading form a five-hour bar with two ordered segments") {
        val date = LocalDate.of(2026, 12, 12)
        val english = Skill("English", MeasurementUnit.Millis, 0, 0, id = 1, color = 0xFFD84353.toInt())
        val reading = Skill("Reading", MeasurementUnit.Millis, 0, 0, id = 2, color = 0xFF298756.toInt())
        val result = checkNotNull(BarChartData.fromSkills(
            StatisticInterval.Daily,
            listOf(
                SkillStatistic(reading.id, Statistic(date, 10_800_000)),
                SkillStatistic(english.id, Statistic(date, 7_200_000)),
                SkillStatistic(reading.id, Statistic(date.minusDays(2), 3_600_000)),
            ),
            listOf(reading, english), MeasurementUnit.Millis, null, date.minusDays(2)..date,
        ))

        result.skills.map { it.color } shouldBe listOf(english.color, reading.color)
        result.entries.map { it.yVals.toList() } shouldBe listOf(
            listOf(0f, 3_600_000f), listOf(0f, 0f), listOf(7_200_000f, 10_800_000f),
        )
        result.entries.last().y shouldBe 18_000_000f
        result.getHighestYValue() shouldBe 18_000_000f
    }

    test("weekly bars add each skill only within its own interval") {
        val weekStart = StatisticInterval.Weekly.atStartOfInterval(LocalDate.of(2026, 12, 7))
        val skill = Skill("English", MeasurementUnit.Millis, 0, 0, id = 1)
        val secondSkill = skill.copy(id = 2)
        val chart = checkNotNull(BarChartData.fromSkills(
            StatisticInterval.Weekly,
            listOf(
                SkillStatistic(1, Statistic(weekStart, 12)),
                SkillStatistic(1, Statistic(weekStart.plusDays(2), 5)),
                SkillStatistic(2, Statistic(weekStart.plusDays(3), 9)),
                SkillStatistic(2, Statistic(weekStart.plusWeeks(1), 3)),
                SkillStatistic(1, Statistic(weekStart.minusDays(1), 99)),
            ),
            listOf(skill, secondSkill), MeasurementUnit.Millis, null, weekStart..weekStart.plusDays(13),
        ))
        chart.entries.map { it.yVals.toList() } shouldBe listOf(listOf(17f, 9f), listOf(0f, 3f))
    }

    context("shouldDisplayGoal") {
        withData(
            BarChartData(Daily, listOf(), Millis, null) to false,
            BarChartData(Daily, listOf(), Millis, UiGoal(10, Type.Weekly, Millis)) to false,
            BarChartData(Weekly, listOf(), Millis, UiGoal(10, Type.Daily, Millis)) to false,
            BarChartData(Daily, listOf(), Millis, UiGoal(10, Type.Daily, Millis)) to true,
            BarChartData(Weekly, listOf(), Millis, UiGoal(10, Type.Weekly, Millis)) to true,
        ) { (chartData, shouldDisplay) ->
            chartData.shouldDisplayGoal shouldBe shouldDisplay
        }
    }
})
