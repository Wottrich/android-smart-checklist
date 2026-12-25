package wottrich.github.io.smartchecklist.backup.drive.google

import android.app.PendingIntent
import android.content.Intent

/**
 * Authorization seam of the Google Drive provider — the only class allowed to
 * talk to `AuthorizationClient` (`play-services-auth`) for the `drive.appdata`
 * scope grant.
 *
 * Android-typed by nature (`PendingIntent`/`Intent`), so it lives in the
 * provider's contracts module (`:features:backup:drive:contracts`) — the same
 * pattern the repo uses for `SmartChecklistNavigation` in
 * `:infrastructure:components:android`. A pure Kotlin `public` module cannot
 * carry SDK types; the Drive contracts that stay pure (datasource, config)
 * live in `:features:backup:drive:public`.
 *
 * The backup feature consumes this only for the interactive consent resolution
 * (`BackupUiEffects.RequestConsent`); everything else goes through the neutral
 * `BackupProvider` contract.
 *
 * Flow: [authorize] silent-first. On [AuthorizationOutcome.NeedsConsent] the UI
 * launches the pending intent; when it returns OK, the result `data` intent MUST
 * be consumed through [completeConsent] (`getAuthorizationResultFromIntent`) —
 * skipping that step makes Play services keep answering `hasResolution() == true`
 * forever, even after the user granted the scope.
 *
 * Tokens are never persisted — they expire (~1h); call [authorize] before each
 * Drive operation (silent when the user already granted the scope).
 */
interface GoogleDriveAuthorization {

    /**
     * Silent-first authorization. Returns [AuthorizationOutcome.Granted] when a
     * token is available, [AuthorizationOutcome.NeedsConsent] when the user must
     * interactively grant the scope (launch the pending intent, then call
     * [completeConsent] with the activity result), or [AuthorizationOutcome.Failed].
     */
    suspend fun authorize(): AuthorizationOutcome

    /**
     * Consumes the consent activity result (`onActivityResult` data intent) and
     * extracts the authorization outcome — the access token comes from this
     * result, not from calling [authorize] again.
     */
    suspend fun completeConsent(consentResultIntent: Intent?): AuthorizationOutcome

    /** Revokes the `drive.appdata` grant (used on disconnect). */
    suspend fun revokeAccess()

    /**
     * Diagnostic of a canceled consent flow (logging only — the cancel path
     * never yields a token). Decoding the result intent surfaces the real GMS
     * `ApiException` status (e.g. `10` = `DEVELOPER_ERROR` from a wrong
     * SHA-1/package pair), which dumping `result.data.extras` cannot show.
     */
    suspend fun diagnoseCanceledConsent(consentResultIntent: Intent?)

    sealed class AuthorizationOutcome {
        data class Granted(val accessToken: String, val accountEmail: String?) : AuthorizationOutcome()
        data class NeedsConsent(val resolvablePendingIntent: PendingIntent) : AuthorizationOutcome()
        data class Failed(val exception: Exception) : AuthorizationOutcome()
    }
}
