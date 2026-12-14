package com.theskillapp.skillapp.model

import com.github.mikephil.charting.data.BarEntry
import com.theskillapp.skillapp.domain.model.Goal
import com.theskillapp.skillapp.domain.model.MeasurementUnit
import com.theskillapp.skillapp.domain.model.Skill
import com.theskillapp.skillapp.domain.model.SkillStatistic
import com.theskillapp.skillapp.domain.model.Statistic
import com.theskillapp.skillapp.domain.model.StatisticInterval
import com.theskillapp.skillapp.model.UiGoal.Companion.mapToUI
import com.theskillapp.skillapp.model.UiMeasurementUnit.Companion.mapToUI
import com.theskillapp.skillapp.model.UiStatisticInterval.Companion.mapToUI
import com.theskillapp.skillapp.shared.chart.toEntries
import com.theskillapp.skillapp.shared.chart.withMissingStats
import java.time.LocalDate

data class BarChartData(
    val interval: UiStatisticInterval,
    val entries: List<BarEntry>,
    val unit: UiMeasurementUnit,
    val goal: UiGoal?,
    val skills: List<Skill> = emptyList(),
) {
    val shouldDisplayGoal: Boolean
        get() {
            return goal != null && goal.type.interval == interval.domainCounterpart
        }

    fun getHighestYValue(): Float {
        return entries.maxByOrNull { it.y }?.y ?: 0f
    }

    companion object {
        fun fromSkills(
            interval: StatisticInterval,
            stats: List<SkillStatistic>,
            skills: List<Skill>,
            unit: MeasurementUnit<*>,
            goal: Goal?,
            dates: ClosedRange<LocalDate>,
        ): BarChartData? {
            val skillIds = skills.mapTo(mutableSetOf()) { it.id }
            val visibleStats = stats.filter { it.skillId in skillIds && it.statistic.date in dates && it.statistic.count > 0 }
            val activeIds = visibleStats.mapTo(mutableSetOf()) { it.skillId }
            val activeSkills = skills.filter { it.id in activeIds }.sortedBy { it.id }
            if (activeSkills.isEmpty()) return null

            val buckets = visibleStats.groupBy { interval.atStartOfInterval(it.statistic.date) }
                .mapValues { (_, rows) -> rows.groupingBy { it.skillId }.fold(0L) { total, row ->
                    total + row.statistic.count
                } }
            val totals = buckets.map { (date, counts) -> Statistic(date, counts.values.sum()) }
            val chart = from(interval, totals, unit, goal, dates) ?: return null
            if (activeSkills.size == 1) return chart.copy(skills = activeSkills)

            val stacks = totals.withMissingStats(interval, dates).map { (date, _) ->
                val counts = buckets[date].orEmpty()
                BarEntry(interval.toNumber(date).toFloat(), FloatArray(activeSkills.size) { index ->
                    counts[activeSkills[index].id]?.toFloat() ?: 0f
                })
            }
            return chart.copy(entries = stacks, skills = activeSkills)
        }

        fun from(
            interval: StatisticInterval,
            entries: List<Statistic>,
            unit: MeasurementUnit<*>,
            goal: Goal?,
            dates: ClosedRange<LocalDate>,
        ): BarChartData? {
            val mappedEntries = entries
                .withMissingStats(interval, dates)
                .toEntries(interval)
                ?: return null

            return BarChartData(
                interval.mapToUI(),
                mappedEntries,
                unit.mapToUI(),
                goal?.mapToUI(unit),
            )
        }
    }
}
