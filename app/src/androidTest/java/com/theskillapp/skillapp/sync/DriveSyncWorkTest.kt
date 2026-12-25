package com.theskillapp.skillapp.sync

import android.content.Context
import androidx.hilt.work.HiltWorkerFactory
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class DriveSyncWorkTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Inject lateinit var factory: HiltWorkerFactory

    @Test
    fun rapidEditsLeaveOneNetworkRequestThatCanFinishAfterDisconnect() = runBlocking {
        hilt.inject()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = Configuration.Builder().setWorkerFactory(factory).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
        try {
            val manager = WorkManager.getInstance(context)
            val driver = requireNotNull(WorkManagerTestInitHelper.getTestDriver(context))
            val requests = manager.getWorkInfosByTagFlow(DriveSyncWorker::class.java.name)
            withTimeout(10_000) {
                DriveSyncWorker.enqueue(manager)
                val first = requests.first { it.isNotEmpty() }.single()
                DriveSyncWorker.enqueue(manager)
                val pending = requests.first { jobs -> jobs.any { it.id != first.id } }
                    .single { !it.state.isFinished }
                assertEquals(NetworkType.CONNECTED, pending.constraints.requiredNetworkType)
                assertTrue(pending.initialDelayMillis > 0)
                driver.setInitialDelayMet(pending.id)
                driver.setAllConstraintsMet(pending.id)
                val finished = manager.getWorkInfoByIdFlow(pending.id).first { it?.state?.isFinished == true }
                assertEquals(WorkInfo.State.SUCCEEDED, finished?.state)
            }
        } finally {
            WorkManagerTestInitHelper.closeWorkDatabase()
        }
    }
}
