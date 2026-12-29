package wottrich.github.io.smartchecklist.backup.drive.api

import kotlinx.serialization.Serializable

/** Body of `GET drive/v3/files` — the list is empty when nothing matches. */
@Serializable
data class DriveFileListResponse(
    val files: List<DriveFileResponse> = emptyList()
)
