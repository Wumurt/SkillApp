package com.theskillapp.skillapp.ui.statistics.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.theskillapp.skillapp.domain.model.MeasurementUnit
import com.theskillapp.skillapp.domain.model.Record
import com.theskillapp.skillapp.domain.model.Skill
import com.theskillapp.skillapp.domain.repository.RecordsRepository
import com.theskillapp.skillapp.domain.repository.SkillRepository
import com.theskillapp.skillapp.domain.repository.StatsRepository
import com.theskillapp.skillapp.domain.time.DateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
internal class ActivityCalendarViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    skills: SkillRepository,
    stats: StatsRepository,
    records: RecordsRepository,
    dateProvider: DateProvider,
) : ViewModel() {
    val today = dateProvider.getCurrentDateWithRespectToDayStartTime()
    private val date = savedState.getStateFlow(DATE, today.toString())
    private val selection = combine(skills.getSkills(), savedState.getStateFlow<Int?>(SKILL, null), date) {
            available, selectedId, isoDate ->
        val skill = available.find { it.id == selectedId }
            ?: available.firstOrNull { it.unit == MeasurementUnit.Millis }
            ?: available.firstOrNull()
        Selection(available, skill, LocalDate.parse(isoDate))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Selection(emptyList(), null, today))

    private val monthStats = selection.map { it.monthRequest }.distinctUntilChanged().flatMapLatest { request ->
        val skillId = request.skillId
        if (skillId == null) flowOf(request to emptyMap())
        else stats.getStats(skillId, request.month.atDay(1)..request.month.atEndOfMonth()).map { rows ->
            request to rows.associate { it.date to it.count }
        }
    }

    private val dayRecords = selection.map { it.dayRequest }.distinctUntilChanged().flatMapLatest { request ->
        val skillId = request.skillId
        if (skillId == null) flowOf(request to emptyList())
        else records.getRecordsOnDay(skillId, request.date).map { request to it }
    }

    val state = combine(selection, monthStats, dayRecords) { current, month, day ->
        State(
            current.skills, current.skill, current.date,
            month.second.takeIf { current.monthRequest == month.first }.orEmpty(),
            day.second.takeIf { current.dayRequest == day.first }.orEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), State(emptyList(), null, today))

    fun selectSkill(id: Int) { savedState[SKILL] = id }

    fun selectDate(newDate: LocalDate) {
        savedState[DATE] = newDate.toString()
    }

    fun moveMonth(months: Long) = selectDate(LocalDate.parse(date.value).plusMonths(months))

    private data class Selection(val skills: List<Skill>, val skill: Skill?, val date: LocalDate) {
        val monthRequest = MonthRequest(skill?.id, YearMonth.from(date))
        val dayRequest = DayRequest(skill?.id, date)
    }

    private data class MonthRequest(val skillId: Int?, val month: YearMonth)
    private data class DayRequest(val skillId: Int?, val date: LocalDate)

    data class State(
        val skills: List<Skill>,
        val skill: Skill?,
        val date: LocalDate,
        val totals: Map<LocalDate, Long> = emptyMap(),
        val records: List<Record> = emptyList(),
    )

    private companion object {
        const val DATE = "activity_calendar_date"
        const val SKILL = "activity_calendar_skill"
    }
}
