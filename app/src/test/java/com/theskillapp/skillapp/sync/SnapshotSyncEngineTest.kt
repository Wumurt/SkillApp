package com.theskillapp.skillapp.sync

import android.content.Context
import android.content.SharedPreferences
import com.theskillapp.skillapp.data.backup.DBBackupData
import com.theskillapp.skillapp.data.backup.DBSyncStore
import com.theskillapp.skillapp.data.backup.DBSyncStore.ApplyResult
import com.theskillapp.skillapp.data.group.DBGroup
import com.theskillapp.skillapp.data.records.DBRecord
import com.theskillapp.skillapp.data.skill.DBSkill
import com.theskillapp.skillapp.data.stats.DBStatistic
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class SnapshotSyncEngineTest : FunSpec({
    test("the last edit is queued before the screen closes and reaches the next device") {
        runTest {
            val drive = MemoryDrive()
            val first = MemoryDevice(initial)
            val second = MemoryDevice(initial)
            val common = drive.publish(SyncSnapshot(initial), emptySet()).fingerprint
            val changes = MutableSharedFlow<Set<String>>(replay = 1)
            changes.emit(setOf("skills", "records", "stats", "groups"))
            val preferences = mockk<SharedPreferences> {
                every { getString("account", null) } returns "user@example.com"
            }
            val context = mockk<Context> { every { getSharedPreferences(any(), any()) } returns preferences }
            val store = mockk<DBSyncStore> { every { changes() } returns changes }
            val sync = GoogleDriveSync(context, mockk(), store)
            val queue = mutableListOf<suspend () -> Unit>()
            val watcher = launch {
                sync.watchLocalChanges { queue.add { SnapshotSyncEngine(first, drive).sync(common) } }
            }
            runCurrent()
            queue.size shouldBe 0

            first.data = initial.withRecord(1, 1, 10)
            changes.emit(setOf("records", "stats", "skills"))
            runCurrent()
            watcher.cancelAndJoin()
            queue.size shouldBe 1
            queue.single().invoke()

            val downloaded = SnapshotSyncEngine(second, drive).sync(common)
            second.data shouldBe first.data
            second.data = second.data.withRecord(2, 2, 40)
            SnapshotSyncEngine(second, drive).sync(downloaded.history.localFingerprint).result shouldBe SyncResult.Synced
            SnapshotSyncEngine(first, drive).sync(downloaded.history.localFingerprint).result shouldBe SyncResult.Synced
            first.data shouldBe initial.withRecord(1, 1, 10).withRecord(2, 2, 40)
        }
    }

    test("a new device downloads the existing data and changes travel back to the first device") {
        val drive = MemoryDrive()
        val first = MemoryDevice(initial)
        val second = MemoryDevice(empty)

        SnapshotSyncEngine(first, drive).sync(null).result shouldBe SyncResult.Synced
        val joined = SnapshotSyncEngine(second, drive).sync(null)
        joined.result shouldBe SyncResult.Synced
        second.data shouldBe initial
        drive.list().size shouldBe 1

        second.data = initial.copy(groups = listOf(DBGroup(id = 1, name = "Practice")))
        SnapshotSyncEngine(second, drive).sync(joined.history.localFingerprint).result shouldBe SyncResult.Synced
        SnapshotSyncEngine(first, drive).sync(joined.history.localFingerprint).result shouldBe SyncResult.Synced
        first.data shouldBe second.data
        drive.list().size shouldBe 2
    }

    test("separate skill edits merge with their records, statistics and totals") {
        val base = initial
        val drive = MemoryDrive()
        val first = MemoryDevice(base)
        val second = MemoryDevice(base)
        val initialSync = SnapshotSyncEngine(first, drive).sync(null)
        val common = initialSync.history.localFingerprint
        first.data = base.withRecord(1, 1, 10)
        second.data = base.withRecord(2, 2, 40)

        SnapshotSyncEngine(first, drive).sync(common).result shouldBe SyncResult.Synced
        val merged = SnapshotSyncEngine(second, drive).sync(common)
        merged.result shouldBe SyncResult.Synced
        second.data shouldBe base.withRecord(1, 1, 10).withRecord(2, 2, 40)
        SnapshotSyncEngine(first, drive).sync(SyncSnapshot(base.withRecord(1, 1, 10)).fingerprint)
        first.data shouldBe second.data
    }

    test("incompatible histories are preserved when the user chooses the cloud version") {
        val drive = MemoryDrive()
        val localData = initial.withRecord(1, 1, 10)
        val cloudData = initial.withRecord(1, 2, 40)
        val device = MemoryDevice(localData)
        val first = drive.publish(SyncSnapshot(cloudData), emptySet())
        val engine = SnapshotSyncEngine(device, drive)
        val conflict = engine.sync(null)

        conflict.result shouldBe SyncResult.Conflict
        device.data shouldBe localData
        drive.list().size shouldBe 1

        val choseCloud = engine.select(conflict.history.select(first.id))
        choseCloud.result shouldBe SyncResult.Synced
        device.data shouldBe cloudData
        val localCopy = drive.list().single { it.fingerprint == SyncSnapshot(localData).fingerprint }
        drive.list().heads().single().parents shouldBe setOf(localCopy.id, first.id)

        engine.select(choseCloud.history.select(localCopy.id)).result shouldBe SyncResult.Synced
        device.data shouldBe localData
    }

    test("simultaneously uploaded changes are found as separate heads") {
        val drive = MemoryDrive()
        val base = drive.publish(SyncSnapshot(initial), emptySet())
        val local = initial.withRecord(1, 1, 10)
        val cloud = initial.withRecord(1, 1, 40)
        val first = drive.publish(SyncSnapshot(local), setOf(base.id))
        val second = drive.publish(SyncSnapshot(cloud), setOf(base.id))
        val device = MemoryDevice(local)
        val engine = SnapshotSyncEngine(device, drive)

        val conflict = engine.sync(first.fingerprint)
        conflict.result shouldBe SyncResult.Conflict
        conflict.history.headIds shouldBe setOf(first.id, second.id)
        engine.select(conflict.history.select(null)).result shouldBe SyncResult.Synced
        drive.list().heads().single().parents shouldBe setOf(first.id, second.id)
        device.data shouldBe local
    }

    test("duplicate record IDs from different skills require a choice") {
        val drive = MemoryDrive()
        val base = drive.publish(SyncSnapshot(initial), emptySet())
        drive.publish(SyncSnapshot(initial.withRecord(1, 1, 10)), setOf(base.id))
        val here = initial.withRecord(1, 2, 40)
        val device = MemoryDevice(here)

        SnapshotSyncEngine(device, drive).sync(base.fingerprint).result shouldBe SyncResult.Conflict
        device.data shouldBe here
        drive.list().size shouldBe 2
    }

    test("an intentional deletion propagates to an unchanged device") {
        val drive = MemoryDrive()
        val first = drive.publish(SyncSnapshot(initial), emptySet())
        val device = MemoryDevice(empty)
        SnapshotSyncEngine(device, drive).sync(first.fingerprint).result shouldBe SyncResult.Synced

        val second = MemoryDevice(initial)
        SnapshotSyncEngine(second, drive).sync(first.fingerprint).result shouldBe SyncResult.Synced
        second.data shouldBe empty
    }

    test("data edited during download stays on the device") {
        val drive = MemoryDrive()
        val remote = drive.publish(SyncSnapshot(initial), emptySet())
        val afterEdit = initial.withRecord(1, 1, 10)
        val device = MemoryDevice(empty)
        drive.onRead = { device.data = afterEdit }

        SnapshotSyncEngine(device, drive).sync(null).result shouldBe SyncResult.LocalChanged
        device.data shouldBe afterEdit
        drive.list() shouldBe listOf(remote)
    }

    test("a choice from stale version history leaves both sides untouched") {
        val drive = MemoryDrive()
        val original = drive.publish(SyncSnapshot(initial), emptySet())
        val device = MemoryDevice(empty)
        val engine = SnapshotSyncEngine(device, drive)
        val selection = engine.sync(null).history.select(original.id)
        drive.publish(SyncSnapshot(initial.withRecord(1, 1, 10)), setOf(original.id))

        engine.select(selection).result shouldBe SyncResult.RemoteChanged
        device.data shouldBe initial
        drive.list().size shouldBe 2
    }

    test("snapshot checksums detect corrupt downloads") {
        val snapshot = SyncSnapshot(initial)
        SyncSnapshot.read(snapshot.payload, snapshot.fingerprint).data shouldBe initial
        shouldThrow<IllegalArgumentException> { SyncSnapshot.read(snapshot.payload + " ", snapshot.fingerprint) }
    }

    test("old snapshots retain their fingerprint and explicitly chosen colors round trip") {
        val old = SyncSnapshot(initial)
        old.payload.contains("\"color\"") shouldBe false
        SyncSnapshot.read(old.payload, old.fingerprint).data shouldBe initial

        val red = 0xFFD84353.toInt()
        val changed = initial.copy(skills = initial.skills.map { it.copy(color = red) })
        val colored = SyncSnapshot(changed)
        SyncSnapshot.read(colored.payload, colored.fingerprint).data shouldBe changed
    }
}) {
    companion object {
        private val day = LocalDate.of(2026, 12, 12)
        private val empty = DBBackupData(emptyList(), emptyList(), emptyList(), emptyList())
        private val initial = empty.copy(skills = listOf(
            DBSkill(id = 1, name = "Piano", creationDate = day),
            DBSkill(id = 2, name = "Drawing", creationDate = day),
        ))

        private fun DBBackupData.withRecord(id: Int, skillId: Int, time: Long) = copy(
            skills = skills.map { if (it.id == skillId) it.copy(totalTime = it.totalTime + time) else it },
            records = records + DBRecord(id = id, skillId = skillId, time = time, date = day),
            stats = stats + DBStatistic(day, skillId, time),
        )

        private fun SyncHistory.select(id: String?) = DriveSelection(localFingerprint, headIds, id)
    }
}

private class MemoryDevice(var data: DBBackupData) : SyncLocal {
    override suspend fun read() = data

    override suspend fun apply(expected: DBBackupData, replacement: DBBackupData): ApplyResult {
        if (data != expected) return ApplyResult.LocalChanged
        data = replacement
        return ApplyResult.Applied
    }
}

private class MemoryDrive : SyncRemote {
    private val files = mutableMapOf<DriveRevision, SyncSnapshot>()
    var onRead: () -> Unit = {}

    override fun list() = files.keys.toList().asReversed()

    override fun read(revision: DriveRevision): SyncSnapshot {
        onRead()
        return files.getValue(revision)
    }

    override fun publish(snapshot: SyncSnapshot, parents: Set<String>): DriveRevision {
        val id = files.size + 1
        val revision = DriveRevision(id.toString(), snapshot.fingerprint, parents, Instant.ofEpochSecond(id.toLong()))
        files[revision] = snapshot
        return revision
    }
}
