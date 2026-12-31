package wottrich.github.io.smartchecklist.backup.data.repository

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import wottrich.github.io.smartchecklist.backup.data.BackupPreferencesDatasource
import wottrich.github.io.smartchecklist.backup.data.backupfile.BackupFileModel
import wottrich.github.io.smartchecklist.backup.data.backupfile.ChecklistBackupModel
import wottrich.github.io.smartchecklist.backup.data.mapper.toChecklistsWithTasks
import wottrich.github.io.smartchecklist.backup.data.serializer.BackupFileSerializer
import wottrich.github.io.smartchecklist.backup.data.serializer.BackupFileSerializerException
import wottrich.github.io.smartchecklist.backup.domain.BackupError
import wottrich.github.io.smartchecklist.backup.domain.BackupProvider
import wottrich.github.io.smartchecklist.backup.domain.BackupProviderOutcome
import wottrich.github.io.smartchecklist.backup.domain.FakeBackupProvider
import wottrich.github.io.smartchecklist.backup.worker.AutoBackupScheduler
import wottrich.github.io.smartchecklist.coroutines.dispatcher.DispatchersProviders
import wottrich.github.io.smartchecklist.datasource.data.datasource.ChecklistDatasource
import wottrich.github.io.smartchecklist.datasource.data.model.Checklist
import wottrich.github.io.smartchecklist.datasource.data.model.ChecklistWithTasks
import wottrich.github.io.smartchecklist.testtools.BaseUnitTest
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class BackupRepositoryImplTest : BaseUnitTest() {

    private lateinit var sut: BackupRepositoryImpl

    private val checklistDatasource: ChecklistDatasource = mockk()
    private val backupProvider = FakeBackupProvider()
    private val backupPreferencesDatasource: BackupPreferencesDatasource = mockk(relaxed = true)
    private val backupFileSerializer: BackupFileSerializer = mockk()
    private val autoBackupScheduler: AutoBackupScheduler = mockk(relaxed = true)

    @Before
    fun sutUp() {
        backupProvider.connectOutcome = BackupProviderOutcome.Completed(null)
        backupProvider.writeOutcome = BackupProviderOutcome.Completed(Unit)
        backupProvider.readOutcome = BackupProviderOutcome.Completed(null)
        sut = BackupRepositoryImpl(
            dispatchersProviders = coroutinesTestRule.dispatchers,
            checklistDatasource = checklistDatasource,
            backupProvider = backupProvider,
            backupPreferencesDatasource = backupPreferencesDatasource,
            backupFileSerializer = backupFileSerializer,
            autoBackupScheduler = autoBackupScheduler,
            backupWriteLock = BackupWriteLock()
        )
    }

    @Test
    fun `GIVEN stored preferences WHEN backup status is requested THEN it must return the persisted values`() =
        runBlockingUnitTest {
            coEvery { backupPreferencesDatasource.isConnected() } returns true
            coEvery { backupPreferencesDatasource.getConnectedAccountEmail() } returns "user@gmail.com"
            coEvery { backupPreferencesDatasource.getLastBackupDate() } returns 1000L
            coEvery { backupPreferencesDatasource.isAutoBackupEnabled() } returns true
            coEvery { backupPreferencesDatasource.isAutoBackupApproved() } returns true

            val status = sut.getBackupStatus()

            assertEquals(true, status.isConnected)
            assertEquals("user@gmail.com", status.connectedAccountEmail)
            assertEquals(1000L, status.lastBackupDate)
            assertEquals(true, status.isAutoBackupEnabled)
        }

    @Test
    fun `GIVEN a completed provider connect WHEN connect is called THEN the connection must be persisted and the account kept when available`() =
        runBlockingUnitTest {
            backupProvider.connectOutcome = BackupProviderOutcome.Completed("user@gmail.com")
            coEvery { backupPreferencesDatasource.isConnected() } returns true
            coEvery { backupPreferencesDatasource.getConnectedAccountEmail() } returns "user@gmail.com"
            coEvery { backupPreferencesDatasource.getLastBackupDate() } returns null

            val result = sut.connect()

            verify(exactly = 1) {
                backupPreferencesDatasource.setConnectionState(
                    connected = true,
                    connectedAccountEmail = "user@gmail.com",
                    lastBackupDate = null
                )
            }
            assertEquals(true, result.getOrNull()?.isConnected)
        }

    @Test
    fun `GIVEN a consent requirement WHEN connect is called THEN it must fail with NeedsConsent`() =
        runBlockingUnitTest {
            backupProvider.connectOutcome = BackupProviderOutcome.NeedsUserConsent

            val result = sut.connect()

            assertTrue(result.exceptionOrNull() is BackupError.NeedsConsent)
        }

    @Test
    fun `GIVEN a provider failure WHEN connect is called THEN it must fail with ProviderIoError`() =
        runBlockingUnitTest {
            backupProvider.connectOutcome =
                BackupProviderOutcome.Failed(IOException("offline"))

            val result = sut.connect()

            assertTrue(result.exceptionOrNull() is BackupError.ProviderIoError)
        }

    @Test
    fun `GIVEN an authorized provider WHEN createBackup is called THEN it must write the backup content and stamp the last backup date`() =
        runBlockingUnitTest {
            coEvery { checklistDatasource.getAllChecklistsWithTasks() } returns listOf(checklistWithTasks())
            coEvery { backupFileSerializer.serialize(any()) } returns validSerializedBackup()
            backupProvider.writeOutcome = BackupProviderOutcome.Completed(Unit)

            val result = sut.createBackup()

            assertTrue(result.isSuccess)
            assertEquals(1, backupProvider.writtenContent.size)
            assertArrayEquals(validSerializedBackup().toByteArray(), backupProvider.writtenContent.first())
            coVerify(exactly = 1) { backupPreferencesDatasource.setLastBackupDate(any()) }
        }

    @Test
    fun `GIVEN a provider write failure WHEN createBackup is called THEN it must fail with ProviderIoError and not stamp the last backup date`() =
        runBlockingUnitTest {
            coEvery { checklistDatasource.getAllChecklistsWithTasks() } returns listOf(checklistWithTasks())
            coEvery { backupFileSerializer.serialize(any()) } returns validSerializedBackup()
            backupProvider.writeOutcome = BackupProviderOutcome.Failed(IOException("provider down"))

            val result = sut.createBackup()

            assertTrue(result.exceptionOrNull() is BackupError.ProviderIoError)
            coVerify(inverse = true) { backupPreferencesDatasource.setLastBackupDate(any()) }
        }

    @Test
    fun `GIVEN serialization fails WHEN creating a backup THEN the failure must retain its category`() =
        runBlockingUnitTest {
            coEvery { checklistDatasource.getAllChecklistsWithTasks() } returns emptyList()
            every { backupFileSerializer.serialize(any()) } throws SerializationException("invalid data")

            val result = sut.createBackup()

            assertTrue(result.exceptionOrNull() is BackupError.SerializationError)
            assertTrue(backupProvider.writtenContent.isEmpty())
        }

    @Test
    fun `GIVEN two repositories share a write lock WHEN backups overlap THEN the newer snapshot must be written last`() =
        runBlockingUnitTest {
            val firstStarted = CompletableDeferred<Unit>()
            val releaseFirst = CompletableDeferred<Unit>()
            var writeCount = 0
            var remote = ""
            val provider = object : BackupProvider by backupProvider {
                override suspend fun write(content: ByteArray): BackupProviderOutcome<Unit> {
                    if (++writeCount == 1) {
                        firstStarted.complete(Unit)
                        releaseFirst.await()
                    }
                    remote = content.decodeToString()
                    return BackupProviderOutcome.Completed(Unit)
                }
            }
            coEvery { checklistDatasource.getAllChecklistsWithTasks() } returnsMany
                listOf(emptyList(), listOf(checklistWithTasks()))
            every { backupFileSerializer.serialize(any()) } answers {
                firstArg<BackupFileModel>().checklists.joinToString { it.name }
            }
            val lock = BackupWriteLock()
            fun repository() = BackupRepositoryImpl(
                dispatchersProviders = coroutinesTestRule.dispatchers,
                checklistDatasource = checklistDatasource,
                backupProvider = provider,
                backupPreferencesDatasource = backupPreferencesDatasource,
                backupFileSerializer = backupFileSerializer,
                autoBackupScheduler = autoBackupScheduler,
                backupWriteLock = lock
            )

            val first = async { repository().createBackup() }
            firstStarted.await()
            val second = async { repository().createBackup() }
            runCurrent()
            coVerify(exactly = 1) { checklistDatasource.getAllChecklistsWithTasks() }
            releaseFirst.complete(Unit)
            assertTrue(first.await().isSuccess)
            assertTrue(second.await().isSuccess)
            assertEquals("Checklist", remote)
        }

    @Test
    fun `GIVEN a consent requirement WHEN createBackup is called THEN it must fail with NeedsConsent`() =
        runBlockingUnitTest {
            coEvery { checklistDatasource.getAllChecklistsWithTasks() } returns listOf(checklistWithTasks())
            coEvery { backupFileSerializer.serialize(any()) } returns validSerializedBackup()
            backupProvider.writeOutcome = BackupProviderOutcome.NeedsUserConsent

            val result = sut.createBackup()

            assertTrue(result.exceptionOrNull() is BackupError.NeedsConsent)
            coVerify(inverse = true) { backupPreferencesDatasource.setLastBackupDate(any()) }
        }

    @Test
    fun `GIVEN an authorized provider WHEN restoreBackup is called THEN it must replace all checklists`() =
        runBlockingUnitTest {
            backupProvider.readOutcome =
                BackupProviderOutcome.Completed(validSerializedBackup().toByteArray())
            coEvery { backupFileSerializer.deserialize(any()) } returns validBackupFile()
            coEvery { checklistDatasource.replaceAllChecklists(any()) } returns Unit

            val result = sut.restoreBackup()

            assertTrue(result.isSuccess)
            coVerify(exactly = 1) {
                checklistDatasource.replaceAllChecklists(validBackupFile().toChecklistsWithTasks())
            }
        }

    @Test
    fun `GIVEN no backup at the provider WHEN restoreBackup is called THEN it must fail with NoBackupFound`() =
        runBlockingUnitTest {
            backupProvider.readOutcome = BackupProviderOutcome.Completed(null)

            val result = sut.restoreBackup()

            assertTrue(result.exceptionOrNull() is BackupError.NoBackupFound)
        }

    @Test
    fun `GIVEN a corrupted backup file WHEN restoreBackup is called THEN it must fail with CorruptedBackupFile`() =
        runBlockingUnitTest {
            backupProvider.readOutcome = BackupProviderOutcome.Completed("corrupted".toByteArray())
            coEvery { backupFileSerializer.deserialize(any()) } throws
                BackupFileSerializerException(SerializationException("invalid json"))

            val result = sut.restoreBackup()

            assertTrue(result.exceptionOrNull() is BackupError.CorruptedBackupFile)
            coVerify(inverse = true) { checklistDatasource.replaceAllChecklists(any()) }
        }

    @Test
    fun `GIVEN a provider read failure WHEN restoreBackup is called THEN it must fail with ProviderIoError`() =
        runBlockingUnitTest {
            backupProvider.readOutcome = BackupProviderOutcome.Failed(IOException("provider down"))

            val result = sut.restoreBackup()

            assertTrue(result.exceptionOrNull() is BackupError.ProviderIoError)
        }

    @Test
    fun `GIVEN a connected account WHEN disconnect is called THEN the provider must disconnect and preferences must be cleared`() =
        runBlockingUnitTest {
            val result = sut.disconnect()

            assertTrue(result.isSuccess)
            assertEquals(1, backupProvider.disconnectCalls)
            verify(exactly = 1) {
                backupPreferencesDatasource.setConnectionState(
                    connected = false,
                    connectedAccountEmail = null,
                    lastBackupDate = null
                )
            }
            verify(exactly = 1) { autoBackupScheduler.cancelAutoBackup() }
        }

    @Test
    fun `GIVEN auto backup enabled WHEN connect is called THEN approval must be required again`() =
        runBlockingUnitTest {
            backupProvider.connectOutcome = BackupProviderOutcome.Completed("user@gmail.com")
            coEvery { backupPreferencesDatasource.isConnected() } returns true
            coEvery { backupPreferencesDatasource.isAutoBackupEnabled() } returns true
            var approved = true
            every { backupPreferencesDatasource.isAutoBackupApproved() } answers { approved }
            every { backupPreferencesDatasource.setAutoBackupApproved(any()) } answers { approved = firstArg() }

            sut.connect()

            verify(exactly = 1) { backupPreferencesDatasource.setAutoBackupApproved(false) }
            verify(exactly = 0) { autoBackupScheduler.scheduleAutoBackup() }
        }

    @Test
    fun `GIVEN auto backup disabled WHEN connect is called THEN the periodic work must not be scheduled`() =
        runBlockingUnitTest {
            backupProvider.connectOutcome = BackupProviderOutcome.Completed("user@gmail.com")
            coEvery { backupPreferencesDatasource.isAutoBackupEnabled() } returns false

            sut.connect()

            verify(exactly = 0) { autoBackupScheduler.scheduleAutoBackup() }
        }

    @Test
    fun `GIVEN a connected account WHEN auto backup is enabled THEN the preference must be persisted and the periodic work scheduled`() =
        runBlockingUnitTest {
            coEvery { backupPreferencesDatasource.isConnected() } returns true
            // The stateless mock cannot reflect the write above, so the read is
            // stubbed to the persisted value:
            coEvery { backupPreferencesDatasource.isAutoBackupEnabled() } returns true
            coEvery { backupPreferencesDatasource.isAutoBackupApproved() } returns true

            val result = sut.setAutoBackupEnabled(enabled = true)

            assertTrue(result.isSuccess)
            verify(exactly = 1) { backupPreferencesDatasource.setAutoBackupEnabled(enabled = true) }
            verify(exactly = 1) { backupPreferencesDatasource.setAutoBackupApproved(true) }
            verify(exactly = 1) { autoBackupScheduler.scheduleAutoBackup() }
        }

    @Test
    fun `GIVEN a connected account WHEN auto backup is disabled THEN the preference must be persisted and the periodic work cancelled`() =
        runBlockingUnitTest {
            coEvery { backupPreferencesDatasource.isConnected() } returns true
            coEvery { backupPreferencesDatasource.isAutoBackupEnabled() } returns false

            val result = sut.setAutoBackupEnabled(enabled = false)

            assertTrue(result.isSuccess)
            verify(exactly = 1) { backupPreferencesDatasource.setAutoBackupEnabled(enabled = false) }
            verify(exactly = 1) { autoBackupScheduler.cancelAutoBackup() }
        }

    @Test
    fun `GIVEN no connected account WHEN auto backup is enabled THEN only the preference must be persisted`() =
        runBlockingUnitTest {
            coEvery { backupPreferencesDatasource.isConnected() } returns false

            val result = sut.setAutoBackupEnabled(enabled = true)

            assertTrue(result.isSuccess)
            verify(exactly = 1) { backupPreferencesDatasource.setAutoBackupEnabled(enabled = true) }
            verify(exactly = 0) { autoBackupScheduler.scheduleAutoBackup() }
        }

    private fun checklistWithTasks() = ChecklistWithTasks(
        checklist = Checklist(
            uuid = "checklist-uuid",
            parentUuid = null,
            name = "Checklist",
            isSelected = true,
            createdDate = 1000L,
            lastUpdate = 2000L,
        ),
        tasks = listOf(),
        checklistSectionEmbedded = listOf()
    )

    private fun validBackupFile() = BackupFileModel(
        createdAt = 1000L,
        checklists = listOf(
            ChecklistBackupModel(
                uuid = "checklist-uuid",
                parentUuid = null,
                name = "Checklist",
                isSelected = true,
                createdDate = 1000L,
                lastUpdate = 2000L,
                tasks = listOf()
            )
        )
    )

    private fun validSerializedBackup() =
        "{\"schemaVersion\":${BackupFileModel.CURRENT_SCHEMA_VERSION},\"createdAt\":1000,\"checklists\":[]}"
}
