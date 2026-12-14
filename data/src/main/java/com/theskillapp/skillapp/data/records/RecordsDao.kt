package com.theskillapp.skillapp.data.records

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import com.theskillapp.skillapp.data.db.BaseDao
import com.theskillapp.skillapp.domain.model.Id
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface RecordsDao : BaseDao<DBRecord> {
    @Transaction
    @Query(
        """SELECT records.*, skills.name as recordName FROM records
        LEFT JOIN skills ON skills.id = records.skillId 
        ORDER BY records.date DESC, records.id DESC"""
    )
    fun getRecords(): PagingSource<Int, DBRecord>

    @Query("""
        SELECT records.*, skills.name as recordName FROM records JOIN skills ON skills.id = records.skillId
        WHERE records.skillId IN (:skillIds) AND records.date = :date
        ORDER BY records.startTime DESC, records.id DESC
    """)
    fun getRecordsOnDay(skillIds: List<Id>, date: LocalDate): Flow<List<DBRecord>>

    fun getRecordsOnDay(skillId: Id, date: LocalDate): Flow<List<DBRecord>> =
        getRecordsOnDay(listOf(skillId), date)

    @Query("SELECT * FROM records WHERE id = :id")
    fun getRecordById(id: Int): Flow<DBRecord?>

    @Query("SELECT * FROM records")
    suspend fun getAllRecords(): List<DBRecord>

    @Query("SELECT * FROM records WHERE skillId = :skillId ORDER BY id DESC LIMIT 1")
    fun getLatestRecordForSkillWithId(skillId: Id): Flow<DBRecord?>

    @Query("DELETE FROM records")
    suspend fun deleteAll()
}
