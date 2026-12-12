package com.theskillapp.skillapp.data.backup

import androidx.room.invalidationTrackerFlow
import androidx.room.withTransaction
import com.theskillapp.skillapp.data.db.AppDatabase
import javax.inject.Inject

class DBSyncStore @Inject constructor(private val db: AppDatabase) {
    enum class ApplyResult { Applied, LocalChanged, ActiveTimer }

    fun changes() = db.invalidationTrackerFlow("skills", "records", "stats", "groups")

    suspend fun read(): DBBackupData = db.withTransaction { db.readBackup() }

    suspend fun apply(expected: DBBackupData, replacement: DBBackupData): ApplyResult = db.withTransaction {
        when {
            db.readBackup() != expected -> ApplyResult.LocalChanged
            db.timerDao().hasActiveTimers() -> ApplyResult.ActiveTimer
            else -> {
                db.replaceBackup(replacement)
                ApplyResult.Applied
            }
        }
    }
}

internal suspend fun AppDatabase.readBackup() = DBBackupData(
    skills = skillDao().getAllSkills().sortedBy { it.id },
    records = recordsDao().getAllRecords().sortedBy { it.id },
    stats = statsDao().getAllStats().sortedWith(compareBy({ it.skillId }, { it.date })),
    groups = skillGroupDao().getAllGroups().sortedBy { it.id },
)

internal suspend fun AppDatabase.replaceBackup(backup: DBBackupData) {
    skillDao().deleteAll()
    skillDao().insert(backup.skills)

    recordsDao().deleteAll()
    recordsDao().insert(backup.records)

    skillGroupDao().deleteAll()
    skillGroupDao().insert(backup.groups)

    statsDao().deleteAll()
    statsDao().insert(backup.stats)
}
