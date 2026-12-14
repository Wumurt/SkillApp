package com.theskillapp.skillapp.domain.model

import java.time.LocalDate

data class Statistic(
    val date: LocalDate,
    val count: Long,
)

data class SkillStatistic(val skillId: Id, val statistic: Statistic)
