package com.theskillapp.skillapp.data.records

import androidx.paging.PagingSource
import com.theskillapp.skillapp.data.createTestDatabase
import com.theskillapp.skillapp.data.db.AppDatabase
import com.theskillapp.skillapp.data.skill.DBSkill
import com.theskillapp.skillapp.data.skill.SkillDao
import io.kotest.matchers.should
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.beInstanceOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class RecordsDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var recordsDao: RecordsDao
    private lateinit var skillDao: SkillDao

    @Before
    fun beforeEach() {
        db = createTestDatabase()
        recordsDao = db.recordsDao()
        skillDao = db.skillDao()
    }

    @After
    fun afterEach() {
        db.close()
    }

    @Test
    fun getRecords_getsNameForRecordFromItsSkill() = runBlocking {
        skillDao.insert(skill)
        recordsDao.insert(record)
        val loadResult = recordsDao.getRecords().load(PagingSource.LoadParams.Refresh(0, 100, false))

        loadResult should beInstanceOf<PagingSource.LoadResult.Page<*, *>>()
        val data = (loadResult as PagingSource.LoadResult.Page).data
        data[0].recordName shouldBe "Skill name"
    }

    @Test
    fun getsOneDayOfRecordsForMultipleSkillsWithTheirNames() = runBlocking {
        val date = LocalDate.of(2026, 12, 14)
        skillDao.insert(listOf(skill.copy(id = 1), skill.copy(id = 2, name = "Reading"), skill.copy(id = 3)))
        recordsDao.insert(listOf(
            record.copy(id = 1, skillId = 1, date = date, startTime = LocalTime.of(10, 0)),
            record.copy(id = 2, skillId = 2, date = date, startTime = LocalTime.of(15, 0)),
            record.copy(id = 3, skillId = 1, date = date.plusDays(1)),
            record.copy(id = 4, skillId = 3, date = date),
        ))

        val matches = recordsDao.getRecordsOnDay(listOf(1, 2), date).first()
        matches.map { it.id } shouldBe listOf(2, 1)
        matches.map { it.recordName } shouldBe listOf("Reading", "Skill name")
    }

    companion object {
        val skill = DBSkill(name = "Skill name")
        val record = DBRecord(time = 1296, skillId = 1)
    }
}
