package com.theskillapp.skillapp.shared.chart

import android.content.Context
import androidx.lifecycle.asLiveData
import com.github.mikephil.charting.highlight.Highlight
import com.theskillapp.skillapp.domain.model.Goal
import com.theskillapp.skillapp.domain.model.MeasurementUnit
import com.theskillapp.skillapp.domain.model.Skill
import com.theskillapp.skillapp.domain.model.StatisticInterval
import com.theskillapp.skillapp.domain.repository.SkillRepository
import com.theskillapp.skillapp.domain.repository.StatsRepository
import com.theskillapp.skillapp.domain.time.DateProvider
import com.theskillapp.skillapp.domain.usecase.skill.GetSkillsAndSkillGroupsUseCase
import com.theskillapp.skillapp.model.BarChartData
import com.theskillapp.skillapp.model.PieChartData
import com.theskillapp.skillapp.model.UiStatisticInterval
import com.theskillapp.skillapp.model.UiStatisticInterval.Companion.mapToUI
import com.theskillapp.skillapp.shared.chart.SkillPieEntry.Companion.toSkillPieEntries
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import com.theskillapp.skillapp.domain.model.SkillSelectionCriteria as Criteria

class ChartDataImpl @AssistedInject constructor(
    private val statsRepository: StatsRepository,
    private val skillRepository: SkillRepository,
    private val getSkillsAndSkillGroups: GetSkillsAndSkillGroupsUseCase,
    private val dateProvider: DateProvider,
    @ApplicationContext
    private val context: Context,
    @Assisted
    private val criteria: Flow<Criteria>,
    @Assisted
    private val unit: Flow<MeasurementUnit<*>>,
    @Assisted
    private val goal: Flow<Goal?>,
) : ChartData {
    private val _interval = MutableStateFlow(StatisticInterval.Daily)
    override val interval = _interval.map { it.mapToUI() }.asLiveData()

    override val barChartHighlight = MutableStateFlow<Highlight?>(null)
    override val pieChartHighlight = MutableStateFlow<Highlight?>(null)

    private val _selectedDateRange = barChartHighlight.combine(_interval) { highlight, interval ->
        highlight?.x?.toLong()?.let(interval::toDateRange)
    }

    override val selectedDateRange = _selectedDateRange.asLiveData()

    private val state = combine(criteria, unit, _interval, goal) { criteria, unit, interval, goal ->
        State(criteria, unit, interval, goal, interval.getDateRangeForStatistics())
    }

    override val pieChartData = state
        .combine(_selectedDateRange, this::getPieEntries)
        .flatMapLatest { it }
        .map { entries ->
            entries
                .organize()
                ?.let(::PieChartData)
        }
        .asLiveData()

    override val barChartData = state.flatMapLatest { state ->
        skillRepository.getSkills(state.criteria).flatMapLatest { skills ->
            if (skills.isEmpty()) flowOf(null)
            else statsRepository.getStatsBySkill(skills.map { it.id }, state.dateRangeForStatistics).map { stats ->
                BarChartData.fromSkills(
                    state.interval, stats, skills, state.unit, state.goal, state.dateRangeForStatistics,
                )
            }
        }
    }.asLiveData()

    override fun setInterval(interval: UiStatisticInterval) {
        _interval.value = interval.domainCounterpart
        barChartHighlight.value = null
        pieChartHighlight.value = null
    }

    private fun List<SkillPieEntry>.organize(): List<SkillPieEntry>? {
        return takeIf(List<SkillPieEntry>::isNotEmpty)
            ?.filter(SkillPieEntry::hasPositiveValue)
            ?.sortedByDescending(SkillPieEntry::count)
            ?.take(5)
    }

    private fun getPieEntries(state: State, selectedDateRange: ClosedRange<LocalDate>?): Flow<List<SkillPieEntry>> {
        return if (selectedDateRange == null) {
            getPieEntriesForTotalCount(state)
        } else {
            getPieEntries(state.criteria, selectedDateRange)
        }
    }

    private fun getPieEntriesForTotalCount(state: State): Flow<List<SkillPieEntry>> {
        return getSkillsAndSkillGroups.getSkills(state.criteria).map { skills ->
            skills.toSkillPieEntries(context)
        }
    }

    private fun getPieEntries(criteria: Criteria, dateRange: ClosedRange<LocalDate>): Flow<List<SkillPieEntry>> {
        return skillRepository.getSkills(criteria).flatMapLatest { skills ->
            getPieEntries(skills, dateRange)
        }
    }

    private fun getPieEntries(skills: List<Skill>, dateRange: ClosedRange<LocalDate>): Flow<List<SkillPieEntry>> {
        if (skills.isEmpty()) return flowOf(emptyList())
        return statsRepository.getStatsBySkill(skills.map { it.id }, dateRange).map { stats ->
            val totals = stats.groupingBy { it.skillId }.fold(0L) { total, row -> total + row.statistic.count }
            skills.toSkillPieEntries(context) { totals[it.id] ?: 0L }
        }
    }

    private fun StatisticInterval.getDateRangeForStatistics(): ClosedRange<LocalDate> {
        val currentDate = dateProvider.getCurrentDateWithRespectToDayStartTime()
        return getDateRangeOfNIntervalsUpUntilIntervalContaining(currentDate, numberOfValues.toLong())
    }

    data class State(
        val criteria: Criteria,
        val unit: MeasurementUnit<*>,
        val interval: StatisticInterval,
        val goal: Goal?,
        val dateRangeForStatistics: ClosedRange<LocalDate>,
    )

    @AssistedFactory
    interface Factory {
        fun create(
            criteria: Flow<Criteria>,
            unit: Flow<MeasurementUnit<*>>,
            goal: Flow<Goal?>,
        ): ChartDataImpl
    }
}
