package wottrich.github.io.smartchecklist.backup.drive.google

import android.content.Intent

/**
 * Test fake for [GoogleDriveAuthorization] — MockK cannot stub methods whose
 * return type is the abstract sealed [GoogleDriveAuthorization.AuthorizationOutcome].
 *
 * (Duplicated on purpose in `:features:backup:impl`'s test sources: this repo
 * shares no test fixtures across modules.)
 */
class FakeGoogleDriveAuthorization(
    var outcome: GoogleDriveAuthorization.AuthorizationOutcome
) : GoogleDriveAuthorization {

    var consentOutcome: GoogleDriveAuthorization.AuthorizationOutcome = outcome

    var completeConsentIntents: MutableList<Intent?> = mutableListOf()
        private set

    var revokeAccessCalls: Int = 0
        private set

    var diagnosedCanceledConsentIntents: MutableList<Intent?> = mutableListOf()
        private set

    override suspend fun authorize(): GoogleDriveAuthorization.AuthorizationOutcome = outcome

    override suspend fun completeConsent(consentResultIntent: Intent?): GoogleDriveAuthorization.AuthorizationOutcome {
        completeConsentIntents.add(consentResultIntent)
        return consentOutcome
    }

    override suspend fun revokeAccess() {
        revokeAccessCalls++
    }

    override suspend fun diagnoseCanceledConsent(consentResultIntent: Intent?) {
        diagnosedCanceledConsentIntents.add(consentResultIntent)
    }
}
