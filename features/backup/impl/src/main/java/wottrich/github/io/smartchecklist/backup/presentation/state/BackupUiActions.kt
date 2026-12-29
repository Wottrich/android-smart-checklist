package wottrich.github.io.smartchecklist.backup.presentation.state

import android.content.Intent

interface BackupUiActions {

    fun sendAction(action: Action)

    sealed class Action {
        data object ConnectAction : Action()
        data object DisconnectAction : Action()
        data object BackupNowAction : Action()
        data object RestoreAction : Action()

        /** New value for the auto-backup preference (the toggle on the Backup screen). */
        data class SetAutoBackupEnabledAction(val isEnabled: Boolean) : Action()

        /** Carries the `onActivityResult` data of the consent screen (null = canceled). */
        data class ConsentCompletedAction(val consentResultIntent: Intent?) : Action()

        /**
         * The consent screen was closed without completing (user back, or a
         * provider-side error). The result intent travels along so the provider
         * can diagnose the cancel (logging only).
         */
        data class ConsentCanceledAction(val consentResultIntent: Intent?) : Action()
    }
}
