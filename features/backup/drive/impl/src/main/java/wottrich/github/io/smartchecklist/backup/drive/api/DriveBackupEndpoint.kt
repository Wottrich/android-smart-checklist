package wottrich.github.io.smartchecklist.backup.drive.api

/**
 * The HTTP surface of the Google Drive provider: one method per Drive v3
 * request, scoped to the hidden `appDataFolder` (OAuth scope `drive.appdata` —
 * the user never sees these files in their Drive UI).
 *
 * Pure HTTP seam: any I/O or HTTP failure throws; mapping to the project's
 * `Result` is the datasource's job.
 */
internal interface DriveBackupEndpoint {

    /** Id of [fileName] inside `appDataFolder`, or `null` when it does not exist. */
    suspend fun findFileId(accessToken: String, fileName: String): String?

    /** Creates [fileName] in `appDataFolder` holding [content] (multipart upload). */
    suspend fun createFile(accessToken: String, fileName: String, content: ByteArray)

    /** Overwrites the content of the file [fileId] (media upload). */
    suspend fun updateFile(accessToken: String, fileId: String, content: ByteArray)

    /** Downloads the raw content of the file [fileId]. */
    suspend fun downloadFile(accessToken: String, fileId: String): ByteArray
}
