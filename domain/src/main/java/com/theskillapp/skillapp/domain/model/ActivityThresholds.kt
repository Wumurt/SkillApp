package com.theskillapp.skillapp.domain.model

data class ActivityThresholds(val medium: Long, val high: Long, val highest: Long) {
    init {
        require(medium > 0 && medium < high && high < highest)
    }

    fun asList() = listOf(medium, high, highest)
}
