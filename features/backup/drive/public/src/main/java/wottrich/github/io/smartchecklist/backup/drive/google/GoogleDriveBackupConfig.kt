package wottrich.github.io.smartchecklist.backup.drive.google

/**
 * Constants of the Google Drive backup provider.
 */
object GoogleDriveBackupConfig {

    /** Hidden file name inside the Drive `appDataFolder`. */
    const val BACKUP_FILE_NAME = "smart-checklist-backup.json"

    /**
     * OAuth scope granting access to the hidden `appDataFolder` space only
     * (the value of the removed `DriveScopes.DRIVE_APPDATA` constant).
     */
    const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
}
