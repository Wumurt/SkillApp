package com.theskillapp.skillapp.sync

import android.content.Context
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.theskillapp.skillapp.data.backup.DBBackupData
import com.theskillapp.skillapp.data.backup.DBSyncStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

internal enum class DriveSyncStatus {
    Idle, Working, Synced, Conflict, LocalChanged, ActiveTimer, RemoteChanged, NeedsAuthorization, Failed,
}

internal data class DriveSyncState(
    val account: String?,
    val status: DriveSyncStatus = DriveSyncStatus.Idle,
    val history: SyncHistory? = null,
)

@Singleton
internal class GoogleDriveSync @Inject constructor(
    @ApplicationContext context: Context,
    private val access: GoogleDriveAccess,
    private val store: DBSyncStore,
) {
    private val preferences = context.getSharedPreferences("google_drive_sync", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val local = object : SyncLocal {
        override suspend fun read() = store.read()
        override suspend fun apply(expected: DBBackupData, replacement: DBBackupData) = store.apply(expected, replacement)
    }

    private val mutableState = MutableStateFlow(DriveSyncState(preferences.getString(ACCOUNT, null)))
    val state = mutableState.asStateFlow()

    suspend fun watchLocalChanges(enqueue: () -> Unit) {
        state.map { it.account }.distinctUntilChanged().collectLatest { account ->
            if (account != null) {
                // Room emits all tables on subscription, including when a worker starts the app.
                store.changes().drop(1).collect { enqueue() }
            }
        }
    }

    suspend fun automatic(onlyIfLocalChanged: Boolean = false): DriveSyncStatus? = mutex.withLock {
        val email = state.value.account ?: return@withLock null
        runSync(onlyIfLocalChanged) {
            val result = access.authorize(email)
            val token = result.accessToken?.takeUnless { result.hasResolution() || it.isBlank() }
                ?: throw DriveAuthorizationExpired()
            syncWithToken(token)
        }
    }

    suspend fun run(email: String, token: String, selection: DriveSelection? = null) = mutex.withLock {
        val account = state.value.account
        if (account != null && account != email) return@withLock
        runSync {
            if (account == null) {
                if (!preferences.edit().putString(ACCOUNT, email).remove(BASE).commit()) throw IOException()
                mutableState.value = DriveSyncState(email, DriveSyncStatus.Working)
            }
            syncWithToken(token, selection)
        }
    }

    suspend fun disconnect() = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (preferences.edit().remove(ACCOUNT).remove(BASE).commit()) {
                mutableState.value = DriveSyncState(null)
            } else {
                setStatus(DriveSyncStatus.Failed)
            }
        }
    }

    private suspend fun syncWithToken(token: String, selection: DriveSelection? = null) {
        val engine = SnapshotSyncEngine(local, GoogleDriveRemote(token))
        val result = try {
            if (selection == null) engine.sync(preferences.getString(BASE, null))
            else engine.select(selection)
        } catch (expired: DriveAuthorizationExpired) {
            try {
                access.clearToken(token)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The next manual sync can request consent again.
            }
            throw expired
        }
        if (result.result == SyncResult.Synced &&
            !preferences.edit().putString(BASE, result.history.localFingerprint).commit()
        ) throw IOException()

        val status = when (result.result) {
            SyncResult.Synced -> DriveSyncStatus.Synced
            SyncResult.Conflict -> DriveSyncStatus.Conflict
            SyncResult.LocalChanged -> DriveSyncStatus.LocalChanged
            SyncResult.ActiveTimer -> DriveSyncStatus.ActiveTimer
            SyncResult.RemoteChanged -> DriveSyncStatus.RemoteChanged
        }
        mutableState.value = state.value.copy(status = status, history = result.history)
    }

    private suspend fun runSync(onlyIfLocalChanged: Boolean = false, operation: suspend () -> Unit): DriveSyncStatus? {
        val previous = state.value.status
        return try {
            withContext(Dispatchers.IO) {
                if (onlyIfLocalChanged && SyncSnapshot(store.read()).fingerprint == preferences.getString(BASE, null)) {
                    return@withContext null
                }
                setStatus(DriveSyncStatus.Working)
                operation()
                state.value.status
            }
        } catch (error: CancellationException) {
            if (state.value.status == DriveSyncStatus.Working) setStatus(previous)
            throw error
        } catch (_: DriveAuthorizationExpired) {
            setStatus(DriveSyncStatus.NeedsAuthorization)
        } catch (error: ApiException) {
            when (error.statusCode) {
                CommonStatusCodes.NETWORK_ERROR, CommonStatusCodes.TIMEOUT, CommonStatusCodes.INTERNAL_ERROR ->
                    setStatus(DriveSyncStatus.Failed)
                else -> setStatus(DriveSyncStatus.NeedsAuthorization)
            }
        } catch (_: Exception) {
            setStatus(DriveSyncStatus.Failed)
        }
    }

    private fun setStatus(status: DriveSyncStatus): DriveSyncStatus {
        mutableState.value = state.value.copy(status = status)
        return status
    }

    private companion object {
        const val ACCOUNT = "account"
        const val BASE = "baseline_fingerprint"
    }
}
