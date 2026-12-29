package wottrich.github.io.smartchecklist.backup.drive.api

import kotlinx.serialization.Serializable

/**
 * Drive `files` resource subset used by the backup provider. Wire model only —
 * it never crosses the datasource boundary.
 */
@Serializable
data class DriveFileResponse(
    val id: String,
    val name: String? = null
)
