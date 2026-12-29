package wottrich.github.io.smartchecklist.backup.drive.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import wottrich.github.io.smartchecklist.backup.drive.endpoints.DriveEndpoints

/**
 * Builds the Ktor [HttpClient] used for the Google Drive REST API — the single
 * place where the Drive HTTP client is configured (base URL, timeouts, JSON,
 * logging).
 *
 * `expectSuccess` makes every non-2xx Drive answer throw, so an HTTP failure
 * surfaces as an exception instead of a silently wrong body.
 */
object DriveNetwork {

    fun buildHttpClient(
        baseUrl: String = DriveEndpoints.DriveBaseUrl,
        debugLogging: Boolean = false
    ): HttpClient = HttpClient(Android) {
        expectSuccess = true
        install(DefaultRequest) {
            url(baseUrl)
        }
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(Logging) {
            level = if (debugLogging) LogLevel.ALL else LogLevel.NONE
        }
        install(HttpTimeout) {
            requestTimeoutMillis = REQUEST_TIMEOUT
            connectTimeoutMillis = REQUEST_TIMEOUT
            socketTimeoutMillis = REQUEST_TIMEOUT
        }
    }

    private const val REQUEST_TIMEOUT = 60_000L
}
