package wottrich.github.io.smartchecklist.backup.domain

/**
 * Test fake for [BackupProvider] — MockK cannot stub methods whose return type
 * is the abstract sealed [BackupProviderOutcome] (same limitation that forces
 * `FakeGoogleDriveAuthorization` on the Drive side).
 */
class FakeBackupProvider(
    var connectOutcome: BackupProviderOutcome<String?> = BackupProviderOutcome.Completed(null),
    var writeOutcome: BackupProviderOutcome<Unit> = BackupProviderOutcome.Completed(Unit),
    var readOutcome: BackupProviderOutcome<ByteArray?> = BackupProviderOutcome.Completed(null),
) : BackupProvider {

    var disconnectCalls: Int = 0
        private set

    var writtenContent: MutableList<ByteArray> = mutableListOf()
        private set

    override suspend fun connect(): BackupProviderOutcome<String?> = connectOutcome

    override suspend fun disconnect() {
        disconnectCalls++
    }

    override suspend fun write(content: ByteArray): BackupProviderOutcome<Unit> {
        writtenContent.add(content)
        return writeOutcome
    }

    override suspend fun read(): BackupProviderOutcome<ByteArray?> = readOutcome
}
