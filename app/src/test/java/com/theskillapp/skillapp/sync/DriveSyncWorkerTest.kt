package com.theskillapp.skillapp.sync

import android.content.Context
import android.content.SharedPreferences
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerParameters
import com.theskillapp.skillapp.data.backup.DBBackupData
import com.theskillapp.skillapp.data.backup.DBSyncStore
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.io.IOException

class DriveSyncWorkerTest : FunSpec({
    val data = DBBackupData(emptyList(), emptyList(), emptyList(), emptyList())
    val preferences = mockk<SharedPreferences>()
    val context = mockk<Context> { every { getSharedPreferences(any(), any()) } returns preferences }
    val store = mockk<DBSyncStore> { coEvery { read() } returns data }
    val access = mockk<GoogleDriveAccess> { coEvery { authorize(any()) } throws IOException("Offline") }

    fun worker(sync: GoogleDriveSync, attempt: Int = 0): DriveSyncWorker {
        val params = mockk<WorkerParameters> { every { runAttemptCount } returns attempt }
        return DriveSyncWorker(context, params, sync)
    }

    test("a temporary failure retries the pending edit with a limit") {
        every { preferences.getString("account", null) } returns "user@example.com"
        every { preferences.getString("baseline_fingerprint", null) } returns "before"
        val sync = GoogleDriveSync(context, access, store)
        worker(sync).doWork() shouldBe Result.retry()
        sync.state.value.status shouldBe DriveSyncStatus.Failed
        worker(sync, attempt = 20).doWork() shouldBe Result.failure()
    }

    test("a queued edit already synced manually needs no network or new authorization") {
        every { preferences.getString("account", null) } returns "user@example.com"
        every { preferences.getString("baseline_fingerprint", null) } returns SyncSnapshot(data).fingerprint
        val sync = GoogleDriveSync(context, access, store)
        worker(sync).doWork() shouldBe Result.success()
        sync.state.value.status shouldBe DriveSyncStatus.Idle
    }

    test("pending work stops after disconnect") {
        every { preferences.getString("account", null) } returns null
        val sync = GoogleDriveSync(context, access, store)
        worker(sync).doWork() shouldBe Result.success()
        sync.state.value.account shouldBe null
    }

    test("conflicts and consent prompts wait for the user instead of retrying") {
        for (status in listOf(DriveSyncStatus.Conflict, DriveSyncStatus.NeedsAuthorization)) {
            val sync = mockk<GoogleDriveSync> { coEvery { automatic(onlyIfLocalChanged = true) } returns status }
            worker(sync).doWork() shouldBe Result.success()
        }
    }
})
