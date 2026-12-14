package com.theskillapp.skillapp.domain.repository

import com.theskillapp.skillapp.domain.model.Id
import com.theskillapp.skillapp.domain.model.Record
import com.theskillapp.skillapp.domain.model.Statistic
import com.theskillapp.skillapp.domain.model.SkillStatistic
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

class StubStatsRepository(
    private val stats: Map<Int, List<Statistic>>,
) : StatsRepository {
    override fun getStatsBySkill(skillIds: List<Id>, dateRange: ClosedRange<LocalDate>) =
        flowOf(skillIds.flatMap { id ->
            stats[id].orEmpty().filter { it.date in dateRange }.map { SkillStatistic(id, it) }
        })


    override fun getStats(skillId: Id, dateRange: ClosedRange<LocalDate>): Flow<List<Statistic>> {
        return flowOf(stats[skillId]!!)
    }

    override fun getStats(skillIds: List<Id>, dateRange: ClosedRange<LocalDate>): Flow<List<Statistic>> {
        return flowOf(stats.filterKeys { skillIds.contains(it) }.flatMap { it.value })
    }

    override fun getCount(id: Id, range: ClosedRange<LocalDate>) = flowOf(2L)
    override fun getCount(ids: List<Id>, range: ClosedRange<LocalDate>) = flowOf(2L)

    override suspend fun addRecord(record: Record) {}
}
