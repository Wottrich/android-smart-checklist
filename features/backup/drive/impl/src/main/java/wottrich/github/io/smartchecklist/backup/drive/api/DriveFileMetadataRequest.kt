package wottrich.github.io.smartchecklist.backup.drive.api

import kotlinx.serialization.Serializable

/**
 * Metadata part of a multipart create — the file `name` plus its
 * `appDataFolder` parent.
 */
@Serializable
data class DriveFileMetadataRequest(
    val name: String,
    val parents: List<String>
)
