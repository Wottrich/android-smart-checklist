package wottrich.github.io.smartchecklist.backup.drive.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import wottrich.github.io.smartchecklist.backup.drive.endpoints.DriveEndpoints
import wottrich.github.io.smartchecklist.testtools.BaseUnitTest

@OptIn(ExperimentalCoroutinesApi::class)
class DriveBackupEndpointImplTest : BaseUnitTest() {

    private lateinit var sut: DriveBackupEndpointImpl

    private var capturedRequest: HttpRequestData? = null

    @Before
    override fun setUp() {
        capturedRequest = null
    }

    @Test
    fun `GIVEN a stored backup file WHEN findFileId is called THEN it must query the appDataFolder by name and return the id`() =
        runBlockingUnitTest {
            sut = sutWith {
                respond(
                    content = """{"files":[{"id":"file-id-1"}]}""",
                    headers = jsonHeaders()
                )
            }

            val fileId = sut.findFileId(ACCESS_TOKEN, BACKUP_FILE_NAME)

            assertEquals("file-id-1", fileId)
            val request = checkNotNull(capturedRequest)
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("/drive/v3/files", request.url.encodedPath)
            assertEquals(
                "name = '$BACKUP_FILE_NAME' and 'appDataFolder' in parents",
                request.url.parameters["q"]
            )
            assertEquals("appDataFolder", request.url.parameters["spaces"])
            assertEquals("files(id)", request.url.parameters["fields"])
            assertEquals("Bearer $ACCESS_TOKEN", request.headers[HttpHeaders.Authorization])
        }

    @Test
    fun `GIVEN no backup file on drive WHEN findFileId is called THEN it must return null`() =
        runBlockingUnitTest {
            sut = sutWith {
                respond(content = """{"files":[]}""", headers = jsonHeaders())
            }

            val fileId = sut.findFileId(ACCESS_TOKEN, BACKUP_FILE_NAME)

            assertNull(fileId)
        }

    @Test
    fun `GIVEN a new backup file WHEN createFile is called THEN it must send a multipart upload with metadata and content`() =
        runBlockingUnitTest {
            sut = sutWith {
                respond(
                    content = """{"id":"new-file-id","name":"$BACKUP_FILE_NAME"}""",
                    headers = jsonHeaders()
                )
            }

            sut.createFile(ACCESS_TOKEN, BACKUP_FILE_NAME, CONTENT)

            val request = checkNotNull(capturedRequest)
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/upload/drive/v3/files", request.url.encodedPath)
            assertEquals("multipart", request.url.parameters["uploadType"])
            assertEquals("Bearer $ACCESS_TOKEN", request.headers[HttpHeaders.Authorization])

            // Ktor moves Content-Type from the headers into the OutgoingContent.
            val contentType = checkNotNull(request.bodyContentType()).toString()
            assertTrue(contentType.startsWith("multipart/related; boundary=smart-checklist-backup-"))
            val boundary = contentType.substringAfter("boundary=")

            val body = request.bodyAsString()
            assertTrue(body.startsWith("--$boundary\r\n"))
            assertTrue(body.contains("Content-Type: application/json; charset=UTF-8"))
            assertTrue(body.contains("""{"name":"$BACKUP_FILE_NAME","parents":["appDataFolder"]}"""))
            assertTrue(body.contains("Content-Type: application/json\r\n\r\n$CONTENT_AS_STRING"))
            assertTrue(body.endsWith("--$boundary--"))
        }

    @Test
    fun `GIVEN an existing backup file WHEN updateFile is called THEN it must patch the media upload endpoint with the content`() =
        runBlockingUnitTest {
            sut = sutWith { respond(content = "") }

            sut.updateFile(ACCESS_TOKEN, FILE_ID, CONTENT)

            val request = checkNotNull(capturedRequest)
            assertEquals(HttpMethod.Patch, request.method)
            assertEquals("/upload/drive/v3/files/$FILE_ID", request.url.encodedPath)
            assertEquals("media", request.url.parameters["uploadType"])
            assertEquals("Bearer $ACCESS_TOKEN", request.headers[HttpHeaders.Authorization])
            assertEquals(ContentType.Application.Json, request.bodyContentType())
            assertEquals(CONTENT_AS_STRING, request.bodyAsString())
        }

    @Test
    fun `GIVEN a stored backup file WHEN downloadFile is called THEN it must request the raw media content`() =
        runBlockingUnitTest {
            sut = sutWith { respond(content = CONTENT) }

            val content = sut.downloadFile(ACCESS_TOKEN, FILE_ID)

            assertEquals(CONTENT_AS_STRING, content.toString(Charsets.UTF_8))
            val request = checkNotNull(capturedRequest)
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("/drive/v3/files/$FILE_ID", request.url.encodedPath)
            assertEquals("media", request.url.parameters["alt"])
            assertEquals("Bearer $ACCESS_TOKEN", request.headers[HttpHeaders.Authorization])
        }

    @Test
    fun `GIVEN an unauthorized drive answer WHEN findFileId is called THEN it must throw`() =
        runBlockingUnitTest {
            sut = sutWith { respondError(HttpStatusCode.Unauthorized) }

            val error = runCatching { sut.findFileId(ACCESS_TOKEN, BACKUP_FILE_NAME) }.exceptionOrNull()

            assertTrue(error is ClientRequestException)
        }

    /**
     * Mirrors [wottrich.github.io.smartchecklist.backup.drive.network.DriveNetwork] minus
     * the Android engine: base URL, JSON negotiation and `expectSuccess` behavior
     * are the pieces the endpoint relies on.
     */
    private fun sutWith(handler: MockRequestHandler): DriveBackupEndpointImpl {
        val engine = MockEngine { requestData ->
            capturedRequest = requestData
            handler(requestData)
        }
        val httpClient = HttpClient(engine) {
            expectSuccess = true
            install(DefaultRequest) {
                url(DriveEndpoints.DriveBaseUrl)
            }
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }
        return DriveBackupEndpointImpl(httpClient)
    }

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, "application/json")

    private fun HttpRequestData.bodyContentType(): ContentType? = body.contentType

    private fun HttpRequestData.bodyAsString(): String =
        (body as OutgoingContent.ByteArrayContent).bytes().toString(Charsets.UTF_8)

    private companion object {
        const val ACCESS_TOKEN = "token"
        const val BACKUP_FILE_NAME = "smart-checklist-backup.json"
        const val FILE_ID = "file-id-1"
        const val CONTENT_AS_STRING = """{"json":"content"}"""
        val CONTENT = CONTENT_AS_STRING.toByteArray()
    }
}
