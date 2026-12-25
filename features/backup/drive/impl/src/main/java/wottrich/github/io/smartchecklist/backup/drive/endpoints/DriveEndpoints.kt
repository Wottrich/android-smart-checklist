package wottrich.github.io.smartchecklist.backup.drive.endpoints

/**
 * Google Drive API v3 addresses used by the backup provider — the single place
 * where a Drive URL is declared.
 */
object DriveEndpoints {

    /** Host of both the Drive JSON API and the Drive upload endpoint. */
    const val DriveBaseUrl = "https://www.googleapis.com/"

    /** `files` resource — list and download. */
    const val DriveFilesPath = "drive/v3/files"

    /** `files` upload endpoint — create and update content. */
    const val DriveUploadFilesPath = "upload/drive/v3/files"
}
