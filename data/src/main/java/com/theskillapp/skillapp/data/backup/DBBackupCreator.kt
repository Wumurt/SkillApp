package com.theskillapp.skillapp.data.backup

import com.theskillapp.skillapp.data.db.AppDatabase
import com.theskillapp.skillapp.domain.model.BackupData
import com.theskillapp.skillapp.domain.repository.BackupCreator
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

class DBBackupCreator @Inject constructor(
    private val db: AppDatabase,
    private val json: Json,
) : BackupCreator {
    override suspend fun create(): BackupCreator.Result {
        try {
            val data = createBackup()
            return BackupCreator.Result.Success(data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            return BackupCreator.Result.Failure(e)
        }
    }

    private suspend fun createBackup() = BackupData(json.encodeToString(db.withTransaction { db.readBackup() }))
}
