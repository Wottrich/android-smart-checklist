package wottrich.github.io.smartchecklist.backup.domain

/**
 * Provider-neutral seam between the backup feature and any backup destination
 * (Google Drive today — see the `:features:backup:drive` module pair; another
 * service later). Everything above the repository talks to this contract only:
 * swapping or adding a provider is a new module implementing it plus a Koin
 * registration (`bind BackupProvider::class`), nothing else changes.
 *
 * Authorization is provider-owned: each call authorizes silently first. When
 * the user must grant access interactively the outcome is
 * [BackupProviderOutcome.NeedsUserConsent] — the interactive resolution is an
 * impl-level, provider-specific concern (never carried through this contract,
 * which stays pure Kotlin and free of SDK types).
 */
interface BackupProvider {

    /**
     * Silent-first connection attempt. Completes with a best-effort account
     * name (the grant itself — not the name — is what "connected" means).
     */
    suspend fun connect(): BackupProviderOutcome<String?>

    /**
     * Best-effort sign-out + grant revocation. Never reports failure — the
     * caller clears its own connection state regardless.
     */
    suspend fun disconnect()

    /** Creates or overwrites the backup content. */
    suspend fun write(content: ByteArray): BackupProviderOutcome<Unit>

    /**
     * Reads the backup content. Completes with `null` when no backup exists
     * yet — only real I/O failures are [BackupProviderOutcome.Failed].
     */
    suspend fun read(): BackupProviderOutcome<ByteArray?>
}

/**
 * Neutral outcome of every provider operation. [NeedsUserConsent] is a marker:
 * the interactive consent flow is resolved by the implementation layer
 * (screen <-> ViewModel), the same way `BackupError.NeedsConsent` travels the
 * repository contract.
 */
sealed interface BackupProviderOutcome<out T> {

    data class Completed<T>(val value: T) : BackupProviderOutcome<T>

    data object NeedsUserConsent : BackupProviderOutcome<Nothing>

    data class Failed(val exception: Exception) : BackupProviderOutcome<Nothing>
}
