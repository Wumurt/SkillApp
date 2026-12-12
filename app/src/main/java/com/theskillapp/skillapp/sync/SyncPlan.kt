package com.theskillapp.skillapp.sync

import com.theskillapp.skillapp.data.backup.DBBackupData
import com.theskillapp.skillapp.data.records.DBRecord
import com.theskillapp.skillapp.data.skill.DBSkill
import com.theskillapp.skillapp.data.stats.DBStatistic
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.time.Instant

internal data class DriveRevision(
    val id: String,
    val fingerprint: String,
    val parents: Set<String>,
    val createdAt: Instant,
)

internal fun List<DriveRevision>.heads(): List<DriveRevision> {
    val parents = flatMap { it.parents }.toSet()
    return filter { it.id !in parents }
}

internal sealed interface SyncPlan {
    object Current : SyncPlan
    object Publish : SyncPlan
    data class Download(val revision: DriveRevision) : SyncPlan
    data class Merge(val remote: DriveRevision) : SyncPlan
    object Conflict : SyncPlan
}

internal fun planSync(
    local: String,
    localEmpty: Boolean,
    base: String?,
    heads: List<DriveRevision>,
): SyncPlan {
    val remote = heads.firstOrNull() ?: return if (localEmpty && base == null) SyncPlan.Current else SyncPlan.Publish
    if (heads.any { it.fingerprint != remote.fingerprint }) return SyncPlan.Conflict
    return when {
        local == remote.fingerprint -> SyncPlan.Current
        local == base || (base == null && localEmpty) -> SyncPlan.Download(remote)
        remote.fingerprint == base -> SyncPlan.Publish
        base != null -> SyncPlan.Merge(remote)
        else -> SyncPlan.Conflict
    }
}

private val snapshotJson = Json { encodeDefaults = true }

internal class SyncSnapshot(val data: DBBackupData) {
    val payload = snapshotJson.encodeToString(data)
    val fingerprint = fingerprint(payload)
    val isEmpty = data.skills.isEmpty() && data.groups.isEmpty() && data.records.isEmpty() && data.stats.isEmpty()

    companion object {
        fun read(payload: String, expected: String): SyncSnapshot {
            require(fingerprint(payload) == expected) { "Invalid snapshot checksum" }
            val data = snapshotJson.decodeFromString<DBBackupData>(payload)
            require(data.hasValidReferences()) { "Invalid snapshot data" }
            return SyncSnapshot(data).also { require(it.fingerprint == expected) }
        }

        private fun fingerprint(payload: String): String = MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}

private data class SkillData(val skill: DBSkill, val records: List<DBRecord>, val stats: List<DBStatistic>)

private fun DBBackupData.skillsById(): Map<Int, SkillData> {
    val recordsBySkill = records.groupBy { it.skillId }
    val statsBySkill = stats.groupBy { it.skillId }
    return skills.associate { skill ->
        skill.id to SkillData(skill, recordsBySkill[skill.id].orEmpty(), statsBySkill[skill.id].orEmpty())
    }
}

internal fun mergeSnapshots(base: DBBackupData, local: DBBackupData, remote: DBBackupData): DBBackupData? {
    val skills = mergeRows(base.skillsById(), local.skillsById(), remote.skillsById()) ?: return null
    val groups = mergeRows(base.groups.associateBy { it.id }, local.groups.associateBy { it.id },
        remote.groups.associateBy { it.id }) ?: return null

    val groupIds = groups.map { it.id }.toSet()
    if (skills.any { it.skill.groupId != -1 && it.skill.groupId !in groupIds }) return null

    return DBBackupData(
        skills = skills.map { it.skill },
        records = skills.flatMap { it.records }.sortedBy { it.id },
        stats = skills.flatMap { it.stats },
        groups = groups,
    ).takeIf { it.hasValidReferences() }
}

private fun <T> mergeRows(base: Map<Int, T>, local: Map<Int, T>, remote: Map<Int, T>): List<T>? {
    val merged = mutableListOf<T>()
    for (id in (base.keys + local.keys + remote.keys).sorted()) {
        val before = base[id]
        val here = local[id]
        val there = remote[id]
        val value = when {
            here == there -> here
            here == before -> there
            there == before -> here
            else -> return null
        }
        if (value != null) merged.add(value)
    }
    return merged
}

private fun DBBackupData.hasValidReferences(): Boolean {
    val skillIds = skills.map { it.id }.toSet()
    return skillIds.size == skills.size &&
        groups.distinctBy { it.id }.size == groups.size &&
        records.distinctBy { it.id }.size == records.size &&
        stats.distinctBy { it.skillId to it.date }.size == stats.size &&
        records.all { it.skillId in skillIds } &&
        stats.all { it.skillId in skillIds }
}
