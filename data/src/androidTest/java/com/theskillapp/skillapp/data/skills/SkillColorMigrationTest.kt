package com.theskillapp.skillapp.data.skills

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.theskillapp.skillapp.data.db.AppDatabase
import com.theskillapp.skillapp.data.skill.DBSkillRepository
import com.theskillapp.skillapp.domain.model.ActivityThresholds
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class SkillColorMigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val name = "skill-color-migration"
    private val date = LocalDate.of(2026, 12, 12)

    @get:Rule val helper = MigrationTestHelper(instrumentation, AppDatabase::class.java)

    @After
    fun cleanup() { context.deleteDatabase(name) }

    @Test
    fun old_skills_and_history_survive_migration_and_the_user_can_set_a_color() = runBlocking {
        helper.createDatabase(name, 8).use { db ->
            db.execSQL("""
                INSERT INTO skills (id, name, unit, totalTime, initialTime, lastWeekTime, creationDate, groupId, goalType, goalTime, `order`)
                VALUES (1, 'English', 'Millis', 7200000, 0, 0, '2026-12-12', -1, 'Daily', 0, 0)
            """.trimIndent())
            db.execSQL("""
                INSERT INTO records (id, time, skillId, recordName, unit, date)
                VALUES (1, 7200000, 1, '', 'Millis', '2026-12-12')
            """.trimIndent())
            db.execSQL("INSERT INTO stats (date, skillId, time) VALUES ('2026-12-12', 1, 7200000)")
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        try {
            db.skillDao().getSkill(1)?.color shouldBe null
            db.recordsDao().getRecordsOnDay(1, date).first().single().time shouldBe 7_200_000L
            db.recordsDao().getRecordsOnDay(1, date.plusDays(1)).first().isEmpty() shouldBe true
            db.statsDao().getStatsBySkill(listOf(1), date, date).first().single().time shouldBe 7_200_000L
            val red = 0xFFD84353.toInt()
            db.skillDao().updateColor(1, red)
            db.skillDao().getSkill(1)?.color shouldBe red
            db.skillDao().getSkill(1)?.totalTime shouldBe 7_200_000L
            val repository = DBSkillRepository(db.skillDao())
            repository.getSkillById(1)?.activityThresholds shouldBe null
            val thresholds = ActivityThresholds(300_000, 600_000, 900_000)
            repository.updateActivityThresholds(1, thresholds)
            repository.getSkillFlowById(1).first().activityThresholds shouldBe thresholds
            repository.getSkillById(1)?.color shouldBe red
            repository.updateActivityThresholds(1, null)
            repository.getSkillById(1)?.activityThresholds shouldBe null
        } finally {
            db.close()
        }
    }
}
