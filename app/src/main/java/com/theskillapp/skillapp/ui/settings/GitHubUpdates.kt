package com.theskillapp.skillapp.ui.settings

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

internal sealed interface UpdateResult {
    data class Available(val version: String, val apk: ReleaseAsset?, val checksums: ReleaseAsset?) : UpdateResult
    object UpToDate : UpdateResult
    object NoPublicRelease : UpdateResult
}

@Serializable
internal data class ReleaseAsset(
    val name: String,
    @SerialName("browser_download_url") val url: String,
    val size: Long,
    val digest: String? = null,
)

internal object GitHubUpdates {
    private const val repository = "Wumurt/SkillApp"
    private const val endpoint = "https://api.github.com/repos/$repository/releases/latest"
    private val json = Json { ignoreUnknownKeys = true }
    private val versionPattern = Regex("v?([0-9]+)\\.([0-9]+)\\.([0-9]+)", RegexOption.IGNORE_CASE)
    private val assetNamePattern = Regex("[a-zA-Z0-9_.-]+")
    private val sha256Pattern = Regex("[0-9a-f]{64}", RegexOption.IGNORE_CASE)
    private val assetHosts = setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")

    suspend fun check(installed: String): UpdateResult = withContext(Dispatchers.IO) {
        val connection = connect(URI(endpoint), "application/vnd.github+json")
        try {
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
        if (firstDifference == null || firstDifference.first < firstDifference.second) return UpdateResult.UpToDate

        val assets = release.assets.filter { isReleaseAsset(it, release.tag) }
        val version = available.joinToString(".")
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        val apk = apks.firstOrNull { it.name.equals("skillapp-$version.apk", ignoreCase = true) }
            ?: apks.firstOrNull { it.name == "app-release.apk" }
            ?: apks.singleOrNull()
        return UpdateResult.Available(version, apk, assets.firstOrNull { it.name == "SHA256SUMS.txt" })
    }

    private fun isReleaseAsset(asset: ReleaseAsset, tag: String): Boolean = runCatching {
        val uri = URI(asset.url)
        asset.size > 0 && asset.name.matches(assetNamePattern) && uri.scheme == "https" &&
            uri.host == "github.com" && uri.port == -1 && uri.userInfo == null &&
            uri.query == null && uri.fragment == null &&
            uri.path == "/$repository/releases/download/$tag/${asset.name}"
    }.getOrDefault(false)

    suspend fun download(release: UpdateResult.Available, file: File, onProgress: (Int) -> Unit) =
        withContext(Dispatchers.IO) {
            val apk = release.apk ?: throw IOException("The release has no APK")
            val expected = apk.digest?.removePrefix("sha256:")?.takeIf { it.matches(sha256Pattern) }
                ?: release.checksums?.let { asset ->
                    readAsset(asset) { connection ->
                        connection.inputStream.bufferedReader().useLines { lines -> expectedSha256(lines, apk.name) }
                    }
                } ?: throw IOException("The release has no APK checksum")

            readAsset(apk) { connection ->
                connection.inputStream.use { writeVerifiedApk(it, file, apk.size, expected, onProgress) }
            }
        }

    internal suspend fun writeVerifiedApk(
        input: InputStream, file: File, size: Long, expected: String, onProgress: (Int) -> Unit,
    ) {
        val digest = MessageDigest.getInstance("SHA-256")
        var received = 0L
        var progress = -1
        var complete = false
        try {
            file.outputStream().buffered().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    received += read
                    if (received > size) throw IOException("APK exceeds its release size")
                    output.write(buffer, 0, read)
                    digest.update(buffer, 0, read)
                    val percent = (received.toDouble() / size * 100).toInt()
                    if (percent != progress) {
                        onProgress(percent)
                        progress = percent
                    }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (received != size || !actual.equals(expected, ignoreCase = true)) {
                throw IOException("APK size or checksum does not match the release")
            }
            complete = true
        } finally {
            if (!complete) file.delete()
        }
    }

    private suspend fun <T> readAsset(asset: ReleaseAsset, read: suspend (HttpURLConnection) -> T): T {
        var uri = URI(asset.url)
        repeat(5) {
            currentCoroutineContext().ensureActive()
            if (uri.scheme != "https" || uri.host !in assetHosts || uri.port != -1 || uri.userInfo != null) {
                throw IOException("Unexpected GitHub download host")
            }
            val connection = connect(uri, "application/octet-stream")
            try {
                val status = connection.responseCode
                if (status == HttpURLConnection.HTTP_OK) return read(connection)
                if (status !in setOf(301, 302, 303, 307, 308)) throw IOException("GitHub returned HTTP $status")
                val location = connection.getHeaderField("Location") ?: throw IOException("Missing GitHub download URL")
                uri = uri.resolve(location)
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many GitHub download redirects")
    }

    private fun connect(uri: URI, accept: String) = (uri.toURL().openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 10_000
        readTimeout = 15_000
        useCaches = false
        setRequestProperty("Accept", accept)
        setRequestProperty("User-Agent", "SkillApp Android")
    }

    internal fun expectedSha256(lines: Sequence<String>, apkName: String): String? = lines.firstNotNullOfOrNull { line ->
        val hash = line.trim().takeWhile { !it.isWhitespace() }
        val name = line.trim().drop(hash.length).trimStart().removePrefix("*").removePrefix("./")
        hash.takeIf { it.matches(sha256Pattern) && name == apkName }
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
        val assets: List<ReleaseAsset> = emptyList(),
    )
}
