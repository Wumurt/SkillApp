package com.theskillapp.skillapp.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.time.Instant

internal const val DRIVE_APP_DATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
private const val DRIVE_FILES = "https://www.googleapis.com/drive/v3/files"
private const val DRIVE_UPLOADS = "https://www.googleapis.com/upload/drive/v3/files"
private const val FILE_NAME = "skillapp-sync-v1.json"
private const val JSON_TYPE = "application/json; charset=UTF-8"
private val driveId = Regex("[A-Za-z0-9_-]+")
private val sha256 = Regex("[a-f0-9]{64}")

internal class DriveAuthorizationExpired : IOException()

internal interface SyncRemote {
    fun list(): List<DriveRevision>
    fun read(revision: DriveRevision): SyncSnapshot
    fun publish(snapshot: SyncSnapshot, parents: Set<String>): DriveRevision
}

internal class GoogleDriveRemote(private val token: String) : SyncRemote {
    override fun list(): List<DriveRevision> {
        val query = encode("name = '$FILE_NAME'")
        val fields = encode("nextPageToken,incompleteSearch,files(id,createdTime,description,appProperties)")
        val files = mutableMapOf<String, DriveRevision>()
        val seenPages = mutableSetOf<String>()
        var pageToken: String? = null
        do {
            val page = pageToken?.let { "&pageToken=${encode(it)}" }.orEmpty()
            val url = "$DRIVE_FILES?spaces=appDataFolder&pageSize=100&q=$query&fields=$fields$page"
            val response = Json.decodeFromString<DrivePage>(request(url))
            if (response.incompleteSearch) throw IOException("Incomplete Drive search")
            for (file in response.files) {
                val revision = file.revision()
                files[revision.id] = revision
            }
            pageToken = response.nextPageToken?.takeIf { it.isNotBlank() }
            if (pageToken != null && !seenPages.add(pageToken)) throw IOException("Repeated Drive page")
        } while (pageToken != null)
        return files.values.sortedWith(compareByDescending<DriveRevision> { it.createdAt }.thenByDescending { it.id })
    }

    override fun read(revision: DriveRevision): SyncSnapshot =
        SyncSnapshot.read(request("$DRIVE_FILES/${revision.id}?alt=media"), revision.fingerprint)

    override fun publish(snapshot: SyncSnapshot, parents: Set<String>): DriveRevision {
        val metadata = Json.encodeToString(DriveUpload(
            name = FILE_NAME,
            parents = listOf("appDataFolder"),
            description = Json.encodeToString(parents.sorted()),
            appProperties = mapOf("fingerprint" to snapshot.fingerprint),
        )).toByteArray(Charsets.UTF_8)
        val body = snapshot.payload.toByteArray(Charsets.UTF_8)
        val fields = encode("id,createdTime,description,appProperties")
        val location = request(
            "$DRIVE_UPLOADS?uploadType=resumable&fields=$fields",
            method = "POST",
            headers = mapOf(
                "Content-Type" to JSON_TYPE,
                "X-Upload-Content-Type" to "application/json",
                "X-Upload-Content-Length" to body.size.toString(),
            ),
            body = metadata,
            returnLocation = true,
        )
        val session = URI(location)
        if (session.scheme != "https" || session.host != "www.googleapis.com" || session.port != -1 ||
            session.rawUserInfo != null || session.rawFragment != null ||
            session.rawPath != "/upload/drive/v3/files" || session.rawQuery.isNullOrBlank()
        ) throw IOException("Invalid Drive upload session")

        val response = request(
            session.toString(),
            method = "PUT",
            headers = mapOf("Content-Type" to JSON_TYPE),
            body = body,
            authorize = false,
        )
        val revision = Json.decodeFromString<DriveFile>(response).revision()
        if (revision.fingerprint != snapshot.fingerprint || revision.parents != parents) {
            throw IOException("Drive returned different revision metadata")
        }
        return revision
    }

    private fun request(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null,
        returnLocation: Boolean = false,
        authorize: Boolean = true,
    ): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.requestMethod = method
            if (authorize) connection.setRequestProperty("Authorization", "Bearer $token")
            headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
            if (body != null) {
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            return when (val code = connection.responseCode) {
                in 200..299 -> if (returnLocation) {
                    connection.getHeaderField("Location") ?: throw IOException("Missing Drive upload session")
                } else {
                    connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
                401 -> throw DriveAuthorizationExpired()
                else -> throw IOException("Drive HTTP $code")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())

    @Serializable
    private data class DrivePage(
        val files: List<DriveFile> = emptyList(),
        val nextPageToken: String? = null,
        val incompleteSearch: Boolean = false,
    )

    @Serializable
    private data class DriveFile(
        val id: String,
        val createdTime: String,
        val description: String,
        val appProperties: Map<String, String>,
    ) {
        fun revision(): DriveRevision {
            val fingerprint = appProperties.getValue("fingerprint")
            val parents = Json.decodeFromString<List<String>>(description).toSet()
            require(driveId.matches(id) && sha256.matches(fingerprint))
            require(id !in parents && parents.all(driveId::matches))
            return DriveRevision(id, fingerprint, parents, Instant.parse(createdTime))
        }
    }

    @Serializable
    private data class DriveUpload(
        val name: String,
        val parents: List<String>,
        val description: String,
        val appProperties: Map<String, String>,
    )
}
