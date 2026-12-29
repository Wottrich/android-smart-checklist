package wottrich.github.io.smartchecklist.backup.drive.google

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import wottrich.github.io.smartchecklist.backup.domain.BackupProviderOutcome
import wottrich.github.io.smartchecklist.backup.drive.google.GoogleDriveAuthorization.AuthorizationOutcome
import wottrich.github.io.smartchecklist.coroutines.base.Result
import wottrich.github.io.smartchecklist.testtools.BaseUnitTest
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class GoogleDriveProviderTest : BaseUnitTest() {

    private val driveBackupDatasource: DriveBackupDatasource = mockk()

    private val grantedOutcome =
        AuthorizationOutcome.Granted(accessToken = ACCESS_TOKEN, accountEmail = ACCOUNT_EMAIL)
    private val googleDriveAuthorization = FakeGoogleDriveAuthorization(grantedOutcome)

    private lateinit var sut: GoogleDriveProvider

    @Before
    override fun setUp() {
        googleDriveAuthorization.outcome = grantedOutcome
        sut = GoogleDriveProvider(
            googleDriveAuthorization = googleDriveAuthorization,
            driveBackupDatasource = driveBackupDatasource
        )
    }

    @Test
    fun `GIVEN a granted authorization WHEN connect is called THEN it must complete with the account email`() =
        runBlockingUnitTest {
            val outcome = sut.connect()

            assertEquals(BackupProviderOutcome.Completed(ACCOUNT_EMAIL), outcome)
        }

    @Test
    fun `GIVEN a consent requirement WHEN connect is called THEN it must complete with NeedsUserConsent`() =
        runBlockingUnitTest {
            googleDriveAuthorization.outcome = AuthorizationOutcome.NeedsConsent(mockk())

            val outcome = sut.connect()

            assertEquals(BackupProviderOutcome.NeedsUserConsent, outcome)
        }

    @Test
    fun `GIVEN an authorization failure WHEN connect is called THEN it must fail with the cause`() =
        runBlockingUnitTest {
            val cause = IOException("play services down")
            googleDriveAuthorization.outcome = AuthorizationOutcome.Failed(cause)

            val outcome = sut.connect()

            assertEquals(BackupProviderOutcome.Failed(cause), outcome)
        }

    @Test
    fun `GIVEN a granted authorization WHEN write is called THEN it must write the backup file with the provider file name`() =
        runBlockingUnitTest {
            coEvery { driveBackupDatasource.write(ACCESS_TOKEN, FILE_NAME, CONTENT) } returns
                Result.success(Unit)

            val outcome = sut.write(CONTENT)

            assertEquals(BackupProviderOutcome.Completed(Unit), outcome)
            coVerify(exactly = 1) { driveBackupDatasource.write(ACCESS_TOKEN, FILE_NAME, CONTENT) }
        }

    @Test
    fun `GIVEN a datasource write failure WHEN write is called THEN it must fail with the cause`() =
        runBlockingUnitTest {
            val cause = IOException("drive down")
            coEvery { driveBackupDatasource.write(ACCESS_TOKEN, FILE_NAME, CONTENT) } returns
                Result.failure(cause)

            val outcome = sut.write(CONTENT)

            assertEquals(BackupProviderOutcome.Failed(cause), outcome)
        }

    @Test
    fun `GIVEN a consent requirement WHEN write is called THEN it must not touch the datasource`() =
        runBlockingUnitTest {
            googleDriveAuthorization.outcome = AuthorizationOutcome.NeedsConsent(mockk())

            val outcome = sut.write(CONTENT)

            assertEquals(BackupProviderOutcome.NeedsUserConsent, outcome)
            coVerify(exactly = 0) { driveBackupDatasource.write(any(), any(), any()) }
        }

    @Test
    fun `GIVEN a granted authorization WHEN read is called THEN it must return the backup content`() =
        runBlockingUnitTest {
            coEvery { driveBackupDatasource.read(ACCESS_TOKEN, FILE_NAME) } returns
                Result.success(CONTENT)

            val outcome = sut.read()

            assertEquals(BackupProviderOutcome.Completed(CONTENT), outcome)
        }

    @Test
    fun `GIVEN no backup file on drive WHEN read is called THEN it must complete with null`() =
        runBlockingUnitTest {
            coEvery { driveBackupDatasource.read(ACCESS_TOKEN, FILE_NAME) } returns
                Result.success(null)

            val outcome = sut.read()

            assertTrue(outcome is BackupProviderOutcome.Completed && outcome.value == null)
        }

    @Test
    fun `GIVEN a datasource read failure WHEN read is called THEN it must fail with the cause`() =
        runBlockingUnitTest {
            val cause = IOException("drive down")
            coEvery { driveBackupDatasource.read(ACCESS_TOKEN, FILE_NAME) } returns
                Result.failure(cause)

            val outcome = sut.read()

            assertEquals(BackupProviderOutcome.Failed(cause), outcome)
        }

    @Test
    fun `GIVEN a disconnect WHEN disconnect is called THEN the provider grant must be revoked`() =
        runBlockingUnitTest {
            sut.disconnect()

            assertEquals(1, googleDriveAuthorization.revokeAccessCalls)
        }

    private companion object {
        const val ACCESS_TOKEN = "token"
        const val ACCOUNT_EMAIL = "user@gmail.com"
        const val FILE_NAME = GoogleDriveBackupConfig.BACKUP_FILE_NAME
        val CONTENT = """{"json":"content"}""".toByteArray()
    }
}
