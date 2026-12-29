package wottrich.github.io.smartchecklist.backup.drive.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import wottrich.github.io.smartchecklist.backup.drive.endpoints.DriveEndpoints
import java.io.ByteArrayOutputStream
import java.util.UUID

/**
 * Executes the Google Drive v3 REST calls through Ktor — the only place where
 * request URLs, query parameters, headers and bodies are built. The bearer
 * access token is sent per call (tokens expire ~1h and are never persisted
 * by design).
 *
 * Any I/O or HTTP failure throws (`expectSuccess` is set in [DriveNetwork]);
 * the datasource translates exceptions into the project's `Result`.
 */
internal class DriveBackupEndpointImpl(
    private val httpClient: HttpClient
) : DriveBackupEndpoint {

    private val json = Json

    override suspend fun findFileId(accessToken: String, fileName: String): String? {
        val response = httpClient.get(DriveEndpoints.DriveFilesPath) {
            authorize(accessToken)
            parameter("q", "name = '$fileName' and '$APP_DATA_FOLDER' in parents")
            parameter("spaces", APP_DATA_FOLDER)
            parameter("fields", "files(id)")
        }
        // An appDataFolder listing without matches answers HTTP 200 with an
        // empty file list; real HTTP errors throw and surface as provider I/O
        // failures, never as "no backup found".
        return response.body<DriveFileListResponse>().files.firstOrNull()?.id
    }

    override suspend fun createFile(accessToken: String, fileName: String, content: ByteArray) {
        val boundary = "$BOUNDARY_PREFIX-${UUID.randomUUID()}"
        val metadata = json.encodeToString(
            DriveFileMetadataRequest.serializer(),
            DriveFileMetadataRequest(name = fileName, parents = listOf(APP_DATA_FOLDER))
        )
        httpClient.post(DriveEndpoints.DriveUploadFilesPath) {
            authorize(accessToken)
            parameter("uploadType", "multipart")
            // Raw header (not `contentType(...)`) so the boundary travels with
            // the value exactly as the multipart/related body uses it.
            header(HttpHeaders.ContentType, "$MULTIPART_RELATED; boundary=$boundary")
            setBody(buildMultipartRelatedBody(boundary, metadata, content))
        }
    }

    override suspend fun updateFile(accessToken: String, fileId: String, content: ByteArray) {
        httpClient.patch("${DriveEndpoints.DriveUploadFilesPath}/$fileId") {
            authorize(accessToken)
            parameter("uploadType", "media")
            contentType(ContentType.Application.Json)
            setBody(content)
        }
    }

    override suspend fun downloadFile(accessToken: String, fileId: String): ByteArray {
        val response = httpClient.get("${DriveEndpoints.DriveFilesPath}/$fileId") {
            authorize(accessToken)
            parameter("alt", "media")
        }
        return response.bodyAsBytes()
    }

    /**
     * `multipart/related` body per the Drive upload guide: the JSON metadata
     * part must come first, the media part second. Ktor has no
     * `multipart/related` support, so the body is assembled by hand.
     */
    private fun buildMultipartRelatedBody(
        boundary: String,
        metadataJson: String,
        content: ByteArray
    ): ByteArray {
        return ByteArrayOutputStream()
            .apply {
                writePart(boundary, METADATA_CONTENT_TYPE, metadataJson.toByteArray(Charsets.UTF_8))
                writePart(boundary, BACKUP_CONTENT_TYPE, content)
                write("--$boundary--".toByteArray())
            }
            .toByteArray()
    }

    private fun ByteArrayOutputStream.writePart(boundary: String, contentType: String, payload: ByteArray) {
        write("--$boundary\r\n".toByteArray())
        write("Content-Type: $contentType\r\n\r\n".toByteArray())
        write(payload)
        write("\r\n".toByteArray())
    }

    private fun HttpRequestBuilder.authorize(accessToken: String) {
        header(HttpHeaders.Authorization, "Bearer $accessToken")
    }

    private companion object {
        const val APP_DATA_FOLDER = "appDataFolder"
        const val MULTIPART_RELATED = "multipart/related"
        const val BOUNDARY_PREFIX = "smart-checklist-backup"
        const val METADATA_CONTENT_TYPE = "application/json; charset=UTF-8"
        const val BACKUP_CONTENT_TYPE = "application/json"
    }
}
