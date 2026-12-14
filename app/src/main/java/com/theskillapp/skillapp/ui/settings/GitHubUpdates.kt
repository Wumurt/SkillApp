package com.theskillapp.skillapp.ui.settings

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal sealed interface UpdateResult {
    data class Available(val version: String) : UpdateResult
    object UpToDate : UpdateResult
    object NoPublicRelease : UpdateResult
}

internal object GitHubUpdates {
    const val releasesPage = "https://github.com/Wumurt/SkillApp/releases/latest"
    private const val endpoint = "https://api.github.com/repos/Wumurt/SkillApp/releases/latest"
    private val json = Json { ignoreUnknownKeys = true }
    private val versionPattern = Regex("v?([0-9]+)\\.([0-9]+)\\.([0-9]+)", RegexOption.IGNORE_CASE)

    suspend fun check(installed: String): UpdateResult = withContext(Dispatchers.IO) {
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "SkillApp/$installed")
            evaluate(installed, connection.responseCode) {
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        } finally {
            connection.disconnect()
        }
    }

    internal fun evaluate(installed: String, status: Int, body: () -> String): UpdateResult {
        if (status == HttpURLConnection.HTTP_NOT_FOUND) return UpdateResult.NoPublicRelease
        if (status != HttpURLConnection.HTTP_OK) throw IOException("GitHub returned HTTP $status")

        val release = json.decodeFromString<Release>(body())
        if (release.draft || release.prerelease) return UpdateResult.NoPublicRelease
        val current = versionParts(installed)
        val available = versionParts(release.tag)
        val firstDifference = available.zip(current).firstOrNull { (remote, local) -> remote != local }
        return if (firstDifference != null && firstDifference.first > firstDifference.second) {
            UpdateResult.Available(available.joinToString("."))
        } else UpdateResult.UpToDate
    }

    private fun versionParts(value: String): List<Int> =
        versionPattern.matchEntire(value)?.groupValues?.drop(1)?.map {
            it.toIntOrNull() ?: throw IOException("Invalid release version")
        } ?: throw IOException("Invalid release version")

    @Serializable
    private data class Release(
        @SerialName("tag_name") val tag: String,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
    )
}
