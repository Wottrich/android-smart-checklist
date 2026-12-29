package wottrich.github.io.smartchecklist.backup.drive.google

import wottrich.github.io.smartchecklist.backup.drive.api.DriveBackupEndpoint
import wottrich.github.io.smartchecklist.coroutines.base.Result

/**
 * Google Drive `appDataFolder` file operations over [DriveBackupEndpoint].
 * Pure orchestration: HTTP concerns live in the endpoint layer; this class
 * decides create-vs-update and maps any failure into the project's [Result].
 */
internal class DriveBackupDatasourceImpl(
    private val driveBackupEndpoint: DriveBackupEndpoint
) : DriveBackupDatasource {

    override suspend fun write(
        accessToken: String,
        fileName: String,
        content: ByteArray
    ): Result<Unit> = try {
        val existingFileId = driveBackupEndpoint.findFileId(accessToken, fileName)
        if (existingFileId == null) {
            driveBackupEndpoint.createFile(accessToken, fileName, content)
        } else {
            driveBackupEndpoint.updateFile(accessToken, existingFileId, content)
        }
        Result.success(Unit)
    } catch (exception: Exception) {
        Result.failure(exception)
    }

    override suspend fun read(accessToken: String, fileName: String): Result<ByteArray?> =
        try {
            val fileId = driveBackupEndpoint.findFileId(accessToken, fileName)
                ?: return Result.success(null)
            Result.success(driveBackupEndpoint.downloadFile(accessToken, fileId))
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
