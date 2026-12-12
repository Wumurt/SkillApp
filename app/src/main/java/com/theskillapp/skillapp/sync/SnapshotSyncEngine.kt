package com.theskillapp.skillapp.sync

import com.theskillapp.skillapp.data.backup.DBBackupData
import com.theskillapp.skillapp.data.backup.DBSyncStore.ApplyResult
import java.io.IOException

internal data class SyncHistory(
    val localFingerprint: String,
    val revisions: List<DriveRevision>,
) {
    val heads = revisions.heads()
    val headIds = heads.map { it.id }.toSet()

    init {
        if (revisions.isNotEmpty() && heads.isEmpty()) throw IOException("Invalid Drive revision history")
    }

    fun withRevision(revision: DriveRevision) = copy(revisions = listOf(revision) + revisions)
}

internal enum class SyncResult { Synced, Conflict, LocalChanged, ActiveTimer, RemoteChanged }

internal data class SyncOutcome(val result: SyncResult, val history: SyncHistory)

internal data class DriveSelection(val localFingerprint: String, val headIds: Set<String>, val revisionId: String?)

internal interface SyncLocal {
    suspend fun read(): DBBackupData
    suspend fun apply(expected: DBBackupData, replacement: DBBackupData): ApplyResult
}

internal class SnapshotSyncEngine(private val local: SyncLocal, private val remote: SyncRemote) {
    suspend fun sync(base: String?): SyncOutcome {
        val here = SyncSnapshot(local.read())
        val history = SyncHistory(here.fingerprint, remote.list())
        return when (val plan = planSync(here.fingerprint, here.isEmpty, base, history.heads)) {
            SyncPlan.Current -> SyncOutcome(SyncResult.Synced, history)
            SyncPlan.Publish -> publish(history, here)
            is SyncPlan.Download -> apply(history, here, remote.read(plan.revision))
            SyncPlan.Conflict -> SyncOutcome(SyncResult.Conflict, history)
            is SyncPlan.Merge -> merge(history, here, base, plan.remote)
        }
    }

    suspend fun select(expected: DriveSelection): SyncOutcome {
        val here = SyncSnapshot(local.read())
        var history = SyncHistory(here.fingerprint, remote.list())
        if (expected.headIds != history.headIds) return SyncOutcome(SyncResult.RemoteChanged, history)
        if (expected.localFingerprint != here.fingerprint) return SyncOutcome(SyncResult.LocalChanged, history)
        if (expected.revisionId == null) return publish(history, here)
        val selected = history.revisions.find { it.id == expected.revisionId }
            ?: return SyncOutcome(SyncResult.RemoteChanged, history)
        val snapshot = remote.read(selected)
        if (here.fingerprint != snapshot.fingerprint && history.revisions.none { it.fingerprint == here.fingerprint }) {
            // Save the device version before replacing it. The next revision links both versions.
            history = history.withRevision(remote.publish(here, emptySet()))
        }
        val applied = apply(history, here, snapshot)
        if (applied.result != SyncResult.Synced) return applied
        return publish(applied.history, snapshot)
    }

    private suspend fun merge(
        history: SyncHistory,
        here: SyncSnapshot,
        baseFingerprint: String?,
        revision: DriveRevision,
    ): SyncOutcome {
        val base = history.revisions.find { it.fingerprint == baseFingerprint }
            ?: return SyncOutcome(SyncResult.Conflict, history)
        val there = remote.read(revision)
        val merged = mergeSnapshots(remote.read(base).data, here.data, there.data)
            ?: return SyncOutcome(SyncResult.Conflict, history)
        val snapshot = SyncSnapshot(merged)
        val applied = apply(history, here, snapshot)
        if (applied.result != SyncResult.Synced) return applied
        return publish(applied.history, snapshot)
    }

    private fun publish(history: SyncHistory, snapshot: SyncSnapshot): SyncOutcome {
        if (history.heads.isNotEmpty() && history.heads.all { it.fingerprint == snapshot.fingerprint }) {
            return SyncOutcome(SyncResult.Synced, history)
        }
        val revision = remote.publish(snapshot, history.headIds)
        return SyncOutcome(SyncResult.Synced, history.withRevision(revision))
    }

    private suspend fun apply(history: SyncHistory, here: SyncSnapshot, replacement: SyncSnapshot): SyncOutcome {
        if (here.fingerprint == replacement.fingerprint) return SyncOutcome(SyncResult.Synced, history)
        return when (local.apply(here.data, replacement.data)) {
            ApplyResult.Applied -> SyncOutcome(SyncResult.Synced, history.copy(localFingerprint = replacement.fingerprint))
            ApplyResult.ActiveTimer -> SyncOutcome(SyncResult.ActiveTimer, history)
            ApplyResult.LocalChanged -> SyncOutcome(SyncResult.LocalChanged, history)
        }
    }
}
