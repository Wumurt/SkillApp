package com.theskillapp.skillapp.data.skill

import com.theskillapp.skillapp.domain.model.ActivityThresholds
import kotlinx.serialization.Serializable

@Serializable
data class DBActivityThresholds(val medium: Long, val high: Long, val highest: Long) {
    fun toDomain() = ActivityThresholds(medium, high, highest)
}

internal fun ActivityThresholds.toDB() = DBActivityThresholds(medium, high, highest)
