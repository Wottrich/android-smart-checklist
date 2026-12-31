package wottrich.github.io.smartchecklist.backup.worker

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import wottrich.github.io.smartchecklist.backup.data.BackupPreferencesDatasource
import wottrich.github.io.smartchecklist.backup.domain.BackupError
import wottrich.github.io.smartchecklist.backup.domain.CreateBackupUseCase
import wottrich.github.io.smartchecklist.coroutines.base.Result
import wottrich.github.io.smartchecklist.coroutines.successEmptyResult
import wottrich.github.io.smartchecklist.testtools.BaseUnitTest

@OptIn(ExperimentalCoroutinesApi::class)
class AutoBackupRunnerTest : BaseUnitTest() {

    private lateinit var sut: AutoBackupRunner

    private val backupPreferencesDatasource: BackupPreferencesDatasource = mockk()
    private val createBackupUseCase: CreateBackupUseCase = mockk()

    @Before
    fun sutUp() {
        sut = AutoBackupRunner(
            backupPreferencesDatasource = backupPreferencesDatasource,
            createBackupUseCase = createBackupUseCase
        )
    }

    @Test
    fun `GIVEN no connected account WHEN an attempt runs THEN it must be skipped without calling the backup`() =
        runBlockingUnitTest {
            every { backupPreferencesDatasource.isConnected() } returns false
            every { backupPreferencesDatasource.isAutoBackupEnabled() } returns true

            val attempt = sut.runAttempt()

            assertEquals(AutoBackupAttempt.Skipped, attempt)
            coVerify(inverse = true) { createBackupUseCase() }
        }

    @Test
    fun `GIVEN auto backup disabled WHEN an attempt runs THEN it must be skipped without calling the backup`() =
        runBlockingUnitTest {
            every { backupPreferencesDatasource.isConnected() } returns true
            every { backupPreferencesDatasource.isAutoBackupEnabled() } returns false

            val attempt = sut.runAttempt()

            assertEquals(AutoBackupAttempt.Skipped, attempt)
            coVerify(inverse = true) { createBackupUseCase() }
        }

    @Test
    fun `GIVEN connected with auto backup enabled WHEN the backup succeeds THEN the attempt must be backed up`() =
        runBlockingUnitTest {
            every { backupPreferencesDatasource.isConnected() } returns true
            every { backupPreferencesDatasource.isAutoBackupEnabled() } returns true
            every { backupPreferencesDatasource.isAutoBackupApproved() } returns true
            coEvery { createBackupUseCase() } returns successEmptyResult()

            val attempt = sut.runAttempt()

            assertEquals(AutoBackupAttempt.BackedUp, attempt)
        }

    @Test
    fun `GIVEN a network timeout WHEN the backup fails THEN the attempt must ask for a retry`() =
        runBlockingUnitTest {
            every { backupPreferencesDatasource.isConnected() } returns true
            every { backupPreferencesDatasource.isAutoBackupEnabled() } returns true
            every { backupPreferencesDatasource.isAutoBackupApproved() } returns true
            coEvery { createBackupUseCase() } returns Result.failure(
                BackupError.ProviderIoError(java.net.SocketTimeoutException("offline"))
            )

            val attempt = sut.runAttempt()

            assertEquals(AutoBackupAttempt.Retry, attempt)
        }

    @Test
    fun `GIVEN the consent was revoked outside the app WHEN the backup fails THEN the attempt must be skipped`() =
        runBlockingUnitTest {
            every { backupPreferencesDatasource.isConnected() } returns true
            every { backupPreferencesDatasource.isAutoBackupEnabled() } returns true
            every { backupPreferencesDatasource.isAutoBackupApproved() } returns true
            coEvery { createBackupUseCase() } returns Result.failure(BackupError.NeedsConsent())

            val attempt = sut.runAttempt()

            assertEquals(AutoBackupAttempt.Skipped, attempt)
        }

    @Test
    fun `GIVEN approval was removed WHEN an attempt runs THEN no backup is written`() =
        runBlockingUnitTest {
            every { backupPreferencesDatasource.isConnected() } returns true
            every { backupPreferencesDatasource.isAutoBackupEnabled() } returns true
            every { backupPreferencesDatasource.isAutoBackupApproved() } returns false

            assertEquals(AutoBackupAttempt.Skipped, sut.runAttempt())
            coVerify(inverse = true) { createBackupUseCase() }
        }

    @Test
    fun `GIVEN a serialization or provider configuration failure WHEN an attempt runs THEN it is skipped`() =
        runBlockingUnitTest {
            every { backupPreferencesDatasource.isConnected() } returns true
            every { backupPreferencesDatasource.isAutoBackupEnabled() } returns true
            every { backupPreferencesDatasource.isAutoBackupApproved() } returns true
            coEvery { createBackupUseCase() } returnsMany listOf(
                Result.failure(BackupError.SerializationError(IllegalArgumentException())),
                Result.failure(BackupError.ProviderIoError(IllegalStateException()))
            )

            assertEquals(AutoBackupAttempt.Skipped, sut.runAttempt())
            assertEquals(AutoBackupAttempt.Skipped, sut.runAttempt())
        }

    @Test
    fun `GIVEN network retries are exhausted WHEN an attempt runs THEN it is skipped`() =
        runBlockingUnitTest {
            every { backupPreferencesDatasource.isConnected() } returns true
            every { backupPreferencesDatasource.isAutoBackupEnabled() } returns true
            every { backupPreferencesDatasource.isAutoBackupApproved() } returns true
            coEvery { createBackupUseCase() } returns Result.failure(
                BackupError.ProviderIoError(java.net.SocketTimeoutException())
            )

            assertEquals(AutoBackupAttempt.Skipped, sut.runAttempt(runAttemptCount = 3))
        }
}
