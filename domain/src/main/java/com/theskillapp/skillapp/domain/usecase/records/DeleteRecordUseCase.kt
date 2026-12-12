package com.theskillapp.skillapp.domain.usecase.records

fun interface DeleteRecordUseCase {
    suspend fun run(id: Int)
}
