package com.theskillapp.skillapp.data.backup

import com.theskillapp.skillapp.data.db.AppDatabase
import com.theskillapp.skillapp.data.skill.DBSkill
import com.theskillapp.skillapp.data.timer.DBTimer
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.ZonedDateTime
import javax.inject.Inject

@HiltAndroidTest
class DBSyncStoreTest {
    @get:Rule val hiltRule = HiltAndroidRule(this)
    @Inject lateinit var db: AppDatabase
    @Inject lateinit var store: DBSyncStore

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun appliesCloudDataOnlyWhenLocalDataMatches() = runBlocking {
        val skill = DBSkill(id = 1, name = "Piano")
        db.skillDao().insert(skill)
        val original = store.read()
        val changed = original.copy(skills = listOf(skill.copy(name = "Drawing")))
        store.apply(original, changed) shouldBe DBSyncStore.ApplyResult.Applied
        store.read() shouldBe changed
        store.apply(original, original) shouldBe DBSyncStore.ApplyResult.LocalChanged
        store.read() shouldBe changed
    }

    @Test
    fun cannotReplaceDataWhileATimerIsRunning() = runBlocking {
        val skill = DBSkill(id = 1, name = "Piano")
        db.skillDao().insert(skill)
        val original = store.read()
        val timer = DBTimer(skill.id, ZonedDateTime.now())
        db.timerDao().insert(timer)
        val replacement = original.copy(skills = emptyList())

        store.apply(original, replacement) shouldBe DBSyncStore.ApplyResult.ActiveTimer
        store.read() shouldBe original
        db.timerDao().hasActiveTimers() shouldBe true
        db.timerDao().delete(timer)
        store.apply(original, replacement) shouldBe DBSyncStore.ApplyResult.Applied
        store.read() shouldBe replacement
    }

    @Test
    fun observesEditsToSyncedTables() = runBlocking {
        val changes = Channel<Set<String>>(Channel.BUFFERED)
        val observer = launch { store.changes().collect { changes.send(it) } }
        try {
            withTimeout(5_000) {
                changes.receive() shouldBe setOf("skills", "records", "stats", "groups")
                db.skillDao().insert(DBSkill(name = "Piano"))
                changes.receive() shouldBe setOf("skills")
            }
        } finally {
            observer.cancel()
        }
    }
}
