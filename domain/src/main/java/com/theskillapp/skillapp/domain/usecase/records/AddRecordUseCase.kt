package com.theskillapp.skillapp.domain.usecase.records

import com.theskillapp.skillapp.domain.model.Record

fun interface AddRecordUseCase {
    suspend fun run(record: Record): Long
}
