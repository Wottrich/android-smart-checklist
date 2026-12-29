package wottrich.github.io.smartchecklist.backup.drive.di

import android.content.Context
import android.content.pm.ApplicationInfo
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import wottrich.github.io.smartchecklist.backup.domain.BackupProvider
import wottrich.github.io.smartchecklist.backup.drive.api.DriveBackupEndpoint
import wottrich.github.io.smartchecklist.backup.drive.api.DriveBackupEndpointImpl
import wottrich.github.io.smartchecklist.backup.drive.google.DriveBackupDatasource
import wottrich.github.io.smartchecklist.backup.drive.google.DriveBackupDatasourceImpl
import wottrich.github.io.smartchecklist.backup.drive.google.GoogleDriveAuthorization
import wottrich.github.io.smartchecklist.backup.drive.google.GoogleDriveAuthorizationImpl
import wottrich.github.io.smartchecklist.backup.drive.google.GoogleDriveProvider
import wottrich.github.io.smartchecklist.backup.drive.network.DriveNetwork
import wottrich.github.io.smartchecklist.coroutines.dispatcher.DispatchersProviders

/**
 * Koin module of the Google Drive backup provider. Registered in
 * `AppModule.appModule` (`:app`) alongside the feature's own `backupModule`.
 */
val driveBackupModule = module {
    network()
    datasources()
    authorization()
    provider()
}

private fun Module.network() {
    single { DriveNetwork.buildHttpClient(debugLogging = isDebuggable(androidContext())) }
    single<DriveBackupEndpoint> { DriveBackupEndpointImpl(httpClient = get()) }
}

private fun Module.datasources() {
    single<DriveBackupDatasource> { DriveBackupDatasourceImpl(driveBackupEndpoint = get()) }
}

private fun Module.authorization() {
    single<GoogleDriveAuthorization> {
        GoogleDriveAuthorizationImpl(
            context = androidContext(),
            dispatchersProviders = get()
        )
    }
}

private fun Module.provider() {
    single {
        GoogleDriveProvider(
            googleDriveAuthorization = get(),
            driveBackupDatasource = get()
        )
    } bind BackupProvider::class
}

/**
 * Library modules have no `BuildConfig`; the debuggable flag of the installed
 * app decides whether the Drive HTTP client logs requests.
 */
private fun isDebuggable(context: Context): Boolean =
    (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
