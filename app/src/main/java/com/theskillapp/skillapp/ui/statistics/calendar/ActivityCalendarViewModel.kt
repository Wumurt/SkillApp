package com.theskillapp.skillapp.ui.statistics.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.theskillapp.skillapp.domain.model.ActivityThresholds
import com.theskillapp.skillapp.domain.model.MeasurementUnit
import com.theskillapp.skillapp.domain.model.Record
import com.theskillapp.skillapp.domain.model.Skill
import com.theskillapp.skillapp.domain.repository.RecordsRepository
import com.theskillapp.skillapp.domain.repository.SkillRepository
import com.theskillapp.skillapp.domain.repository.StatsRepository
import com.theskillapp.skillapp.domain.time.DateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
internal class ActivityCalendarViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val skills: SkillRepository,
    stats: StatsRepository,
    records: RecordsRepository,
    private val dateProvider: DateProvider,
) : ViewModel() {
    private val currentDay = MutableStateFlow(dateProvider.getCurrentDateWithRespectToDayStartTime())
    val today get() = currentDay.value
    private val date = savedState.getStateFlow(DATE, today.toString())
    private val period = savedState.getStateFlow(PERIOD, CalendarPeriod.Month.name)
    private val selection = combine(skills.getSkills(), savedState.getStateFlow<Int?>(SKILL, null), date, period, currentDay) {
            available, selectedId, isoDate, periodName, today ->
        val skill = available.find { it.id == selectedId }
            ?: available.firstOrNull { it.unit == MeasurementUnit.Millis }
            ?: available.firstOrNull()
        val mode = CalendarPeriod.valueOf(periodName)
        val selected = LocalDate.parse(isoDate)
        val range = mode.dates(selected, today)
        Selection(available, skill, selected.coerceIn(range.start, range.endInclusive), mode, range)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000),
        Selection(emptyList(), null, today, CalendarPeriod.Month, CalendarPeriod.Month.dates(today, today)))

    private val periodStats = selection.map { it.periodRequest }.distinctUntilChanged().flatMapLatest { request ->
        val skillId = request.skillId
        if (skillId == null) flowOf(request to emptyMap())
        else stats.getStats(skillId, request.range).map { rows ->
            request to rows.associate { it.date to it.count }
        }
    }

    private val dayRecords = selection.map { it.dayRequest }.distinctUntilChanged().flatMapLatest { request ->
        val skillId = request.skillId
        if (skillId == null) flowOf(request to emptyList())
        else records.getRecordsOnDay(skillId, request.date).map { request to it }
    }

    val state = combine(selection, periodStats, dayRecords) { current, period, day ->
        State(
            current.skills, current.skill, current.date,
            current.period, current.range,
            period.second.takeIf { current.periodRequest == period.first }.orEmpty(),
            day.second.takeIf { current.dayRequest == day.first }.orEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000),
        State(emptyList(), null, today, CalendarPeriod.Month, CalendarPeriod.Month.dates(today, today)))

    fun selectSkill(id: Int) { savedState[SKILL] = id }

    fun refreshToday() {
        val previous = today
        val current = dateProvider.getCurrentDateWithRespectToDayStartTime()
        currentDay.value = current
        if (previous != current && date.value == previous.toString()) selectDate(current)
    }

    fun selectPeriod(mode: CalendarPeriod) {
        val selected = LocalDate.parse(date.value)
        if (selected !in mode.dates(selected, today)) selectDate(today)
        savedState[PERIOD] = mode.name
    }

    fun updateThresholds(skillId: Int, thresholds: ActivityThresholds?) {
        viewModelScope.launch { skills.updateActivityThresholds(skillId, thresholds) }
    }

    fun selectDate(newDate: LocalDate) {
        savedState[DATE] = newDate.toString()
    }

    fun moveMonth(months: Long) = selectDate(LocalDate.parse(date.value).plusMonths(months))

    private data class Selection(
        val skills: List<Skill>, val skill: Skill?, val date: LocalDate,
        val period: CalendarPeriod, val range: ClosedRange<LocalDate>,
    ) {
        val periodRequest = PeriodRequest(skill?.id, range)
        val dayRequest = DayRequest(skill?.id, date)
    }

    private data class PeriodRequest(val skillId: Int?, val range: ClosedRange<LocalDate>)
    private data class DayRequest(val skillId: Int?, val date: LocalDate)

    data class State(
        val skills: List<Skill>,
        val skill: Skill?,
        val date: LocalDate,
        val period: CalendarPeriod,
        val range: ClosedRange<LocalDate>,
        val totals: Map<LocalDate, Long> = emptyMap(),
        val records: List<Record> = emptyList(),
    )

    private companion object {
        const val DATE = "activity_calendar_date"
        const val SKILL = "activity_calendar_skill"
        const val PERIOD = "activity_calendar_period"
    }
}
