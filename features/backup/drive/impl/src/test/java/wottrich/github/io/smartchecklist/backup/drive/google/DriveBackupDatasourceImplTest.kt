package wottrich.github.io.smartchecklist.backup.drive.google

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import wottrich.github.io.smartchecklist.backup.drive.api.DriveBackupEndpoint
import wottrich.github.io.smartchecklist.testtools.BaseUnitTest
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class DriveBackupDatasourceImplTest : BaseUnitTest() {

    private val driveBackupEndpoint: DriveBackupEndpoint = mockk()

    private lateinit var sut: DriveBackupDatasourceImpl

    @Before
    override fun setUp() {
        sut = DriveBackupDatasourceImpl(driveBackupEndpoint)
    }

    @Test
    fun `GIVEN no existing backup file WHEN write is called THEN it must create the file`() =
        runBlockingUnitTest {
            coEvery { driveBackupEndpoint.findFileId(ACCESS_TOKEN, BACKUP_FILE_NAME) } returns null
            coEvery { driveBackupEndpoint.createFile(ACCESS_TOKEN, BACKUP_FILE_NAME, CONTENT) } returns Unit

            val result = sut.write(ACCESS_TOKEN, BACKUP_FILE_NAME, CONTENT)

            assertTrue(result.isSuccess)
            coVerify(exactly = 1) { driveBackupEndpoint.createFile(ACCESS_TOKEN, BACKUP_FILE_NAME, CONTENT) }
            coVerify(exactly = 0) { driveBackupEndpoint.updateFile(any(), any(), any()) }
        }

    @Test
    fun `GIVEN an existing backup file WHEN write is called THEN it must update the file`() =
        runBlockingUnitTest {
            coEvery { driveBackupEndpoint.findFileId(ACCESS_TOKEN, BACKUP_FILE_NAME) } returns FILE_ID
            coEvery { driveBackupEndpoint.updateFile(ACCESS_TOKEN, FILE_ID, CONTENT) } returns Unit

            val result = sut.write(ACCESS_TOKEN, BACKUP_FILE_NAME, CONTENT)

            assertTrue(result.isSuccess)
            coVerify(exactly = 1) { driveBackupEndpoint.updateFile(ACCESS_TOKEN, FILE_ID, CONTENT) }
            coVerify(exactly = 0) { driveBackupEndpoint.createFile(any(), any(), any()) }
        }

    @Test
    fun `GIVEN an endpoint failure WHEN write is called THEN it must return failure`() =
        runBlockingUnitTest {
            coEvery { driveBackupEndpoint.findFileId(ACCESS_TOKEN, BACKUP_FILE_NAME) } throws
                IOException("drive down")

            val result = sut.write(ACCESS_TOKEN, BACKUP_FILE_NAME, CONTENT)

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IOException)
        }

    @Test
    fun `GIVEN no backup file on drive WHEN read is called THEN it must return success with null`() =
        runBlockingUnitTest {
            coEvery { driveBackupEndpoint.findFileId(ACCESS_TOKEN, BACKUP_FILE_NAME) } returns null

            val result = sut.read(ACCESS_TOKEN, BACKUP_FILE_NAME)

            assertTrue(result.isSuccess)
            assertNull(result.getOrNull())
            coVerify(exactly = 0) { driveBackupEndpoint.downloadFile(any(), any()) }
        }

    @Test
    fun `GIVEN an existing backup file WHEN read is called THEN it must return the downloaded content`() =
        runBlockingUnitTest {
            coEvery { driveBackupEndpoint.findFileId(ACCESS_TOKEN, BACKUP_FILE_NAME) } returns FILE_ID
            coEvery { driveBackupEndpoint.downloadFile(ACCESS_TOKEN, FILE_ID) } returns CONTENT

            val result = sut.read(ACCESS_TOKEN, BACKUP_FILE_NAME)

            assertTrue(result.isSuccess)
            assertArrayEquals(CONTENT, result.getOrNull())
        }

    @Test
    fun `GIVEN an endpoint failure WHEN read is called THEN it must return failure`() =
        runBlockingUnitTest {
            coEvery { driveBackupEndpoint.findFileId(ACCESS_TOKEN, BACKUP_FILE_NAME) } returns FILE_ID
            coEvery { driveBackupEndpoint.downloadFile(ACCESS_TOKEN, FILE_ID) } throws
                IOException("drive down")

            val result = sut.read(ACCESS_TOKEN, BACKUP_FILE_NAME)

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IOException)
        }

    private companion object {
        const val ACCESS_TOKEN = "token"
        const val BACKUP_FILE_NAME = "smart-checklist-backup.json"
        const val FILE_ID = "file-id-1"
        val CONTENT = """{"json":"content"}""".toByteArray()
    }
}
