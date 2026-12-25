package com.theskillapp.skillapp.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
internal class DriveSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val sync: GoogleDriveSync,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (sync.automatic(onlyIfLocalChanged = true)) {
        DriveSyncStatus.Failed, DriveSyncStatus.LocalChanged, DriveSyncStatus.ActiveTimer ->
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        else -> Result.success()
    }

    companion object {
        private const val WORK_NAME = "google_drive_local_changes"
        private const val MAX_RETRIES = 6

        fun enqueue(workManager: WorkManager) {
            // Persist the request before waiting for a burst of edits to settle.
            val request = OneTimeWorkRequestBuilder<DriveSyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInitialDelay(1_500, TimeUnit.MILLISECONDS)
                .build()
            workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
