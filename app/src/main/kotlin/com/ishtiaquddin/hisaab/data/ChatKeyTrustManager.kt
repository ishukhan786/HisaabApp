package com.ishtiaquddin.hisaab.data

import android.content.SharedPreferences
import java.security.MessageDigest
import java.util.Locale

/**
 * Collision-resistant deterministic account key encoder for local preference keys.
 * Prevents distinct usernames (e.g. `ali.khan`, `alikhan`, `ali_khan`, `ali-khan`)
 * from colliding while normalizing case and surrounding whitespace.
 */
object AccountKeyEncoder {
    private val LEGACY_STRIP_REGEX = Regex("[^a-z0-9_-]")

    fun encode(username: String): String {
        val canonical = username.trim().lowercase(Locale.ROOT)
        if (canonical.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        val hex = digest.take(12).joinToString("") { "%02x".format(it) }
        return "u_$hex"
    }

    fun legacySlug(username: String): String =
        username.trim().lowercase(Locale.ROOT).replace(LEGACY_STRIP_REGEX, "")
}

/**
 * Explicit encryption enforcement policy for a conversation.
 * - [STRICT_E2EE]: Default for all new and upgraded conversations. Rejects unencrypted plaintext.
 * - [LEGACY_COMPAT]: Explicit isolated compatibility mode for historical pre-E2EE messages only.
 *   Even in [LEGACY_COMPAT], malformed or tampered `E2EE*:` payloads are ALWAYS rejected.
 */
enum class ChatEncryptionMode {
    STRICT_E2EE,
    LEGACY_COMPAT
}

/**
 * Cryptographic trust state for a chat peer's ECDH public key.
 * Clearly distinguishes TOFU first-time trust, user-verified identity, key changes,
 * invalid keys, corrupted local pins, and secure storage failures.
 */
sealed class PeerKeyPinStatus {
    /** Peer key was pinned on first use (TOFU) or matched an unverified pin. Safe to encrypt, not yet out-of-band verified. */
    data class FirstTimeTrusted(
        val publicKey: String,
        val fingerprint: String
    ) : PeerKeyPinStatus()

    /** Peer key matches the stored pin AND the user explicitly verified the Safety Number out-of-band. */
    data class Verified(
        val publicKey: String,
        val fingerprint: String
    ) : PeerKeyPinStatus()

    /** Server returned a different valid public key than the locally pinned key. Sending MUST be blocked. */
    data class KeyChanged(
        val peerUsername: String,
        val oldFingerprint: String,
        val newFingerprint: String,
        val newPublicKey: String
    ) : PeerKeyPinStatus()

    /** Stored pin entry exists but could not be decrypted or parsed. Never silently overwritten. */
    data class CorruptedPin(
        val peerUsername: String,
        val newFingerprint: String,
        val newPublicKey: String,
        val reason: String
    ) : PeerKeyPinStatus()

    /** Server returned a malformed or non-P-256 public key. */
    data class InvalidKey(val reason: String) : PeerKeyPinStatus()

    /** Persisting the key pin to Keystore-backed storage failed. Never treated as trusted. */
    data class StorageFailure(val reason: String) : PeerKeyPinStatus()

    /** Explicit Safety Number verification failed (blank, malformed, or mismatched candidate). */
    data class VerificationFailed(val reason: String) : PeerKeyPinStatus()

    /** Peer has no public key registered yet. */
    object Missing : PeerKeyPinStatus()

    val isUsableForEncryption: Boolean
        get() = this is FirstTimeTrusted || this is Verified

    val verifiedPublicKeyOrNull: String?
        get() = when (this) {
            is FirstTimeTrusted -> publicKey
            is Verified -> publicKey
            else -> null
        }
}

/**
 * Minimal storage abstraction so peer-key pinning and storage-failure paths
 * are 100% deterministic and unit-testable without mocking Android Keystore.
 */
interface PinSecretStore {
    fun hasRawEntry(key: String): Boolean
    fun getSecret(key: String): String?
    fun putSecret(key: String, value: String): Result<Unit>
}

class KeystorePinSecretStore(private val prefs: SharedPreferences) : PinSecretStore {
    override fun hasRawEntry(key: String): Boolean =
        prefs.contains(key) && !prefs.getString(key, "").isNullOrBlank()

    override fun getSecret(key: String): String? {
        val raw = prefs.getString(key, "").orEmpty()
        if (raw.isBlank()) return ""
        val decoded = SecureCredentialStore.getSecret(prefs, key)
        // If an encrypted entry existed on disk but decryption returned blank, signal corruption (null).
        if (raw.startsWith(SecureCredentialStore.ENCRYPTED_PREFIX) && decoded.isBlank()) {
            return null
        }
        return decoded
    }

    override fun putSecret(key: String, value: String): Result<Unit> =
        SecureCredentialStore.putSecret(prefs, key, value)
}

/**
 * Centralized E2EE peer-key pinning, Safety Number verification tracking,
 * and per-conversation strict/legacy encryption mode manager.
 */
class ChatKeyTrustManager(private val store: PinSecretStore) {

    private fun encodeKey(value: String): String = AccountKeyEncoder.encode(value)
    private fun legacySlug(value: String): String = AccountKeyEncoder.legacySlug(value)

    private fun pinKey(meKey: String, peerKey: String): String = "chat_pin_${meKey}_$peerKey"
    private fun verifiedKey(meKey: String, peerKey: String): String = "chat_verified_${meKey}_$peerKey"
    private fun modeKey(meKey: String, peerKey: String): String = "chat_mode_${meKey}_$peerKey"

    /**
     * Non-destructively migrates a legacy slug-based preference key into [newPrefKey]
     * if [newPrefKey] is not yet populated and the legacy key has not been claimed by another account.
     * Legacy keys are NEVER deleted during migration.
     */
    private fun migrateLegacyKeyIfNeeded(newPrefKey: String, legacyPrefKey: String, ownerKey: String) {
        if (legacyPrefKey == newPrefKey) return
        if (store.hasRawEntry(newPrefKey) || !store.hasRawEntry(legacyPrefKey)) return
        val ownerPref = "chat_legacy_owner_$legacyPrefKey"
        val currentOwner = store.getSecret(ownerPref).orEmpty().trim()
        if (currentOwner.isNotEmpty() && currentOwner != ownerKey) return
        val legacyValue = store.getSecret(legacyPrefKey) ?: return
        if (legacyValue.isBlank()) return
        if (store.putSecret(newPrefKey, legacyValue).isSuccess) {
            store.putSecret(ownerPref, ownerKey)
        }
    }

    private fun migrateAllForPairIfNeeded(myUsername: String, peerUsername: String, meKey: String, peerKey: String) {
        val legMe = legacySlug(myUsername)
        val legPeer = legacySlug(peerUsername)
        if (legMe.isEmpty() || legPeer.isEmpty()) return
        val ownerTag = "${meKey}_$peerKey"
        migrateLegacyKeyIfNeeded(pinKey(meKey, peerKey), pinKey(legMe, legPeer), ownerTag)
        migrateLegacyKeyIfNeeded(verifiedKey(meKey, peerKey), verifiedKey(legMe, legPeer), ownerTag)
        migrateLegacyKeyIfNeeded(modeKey(meKey, peerKey), modeKey(legMe, legPeer), ownerTag)
    }

    /**
     * Centralized peer public key verification & TOFU pinning.
     * Every public key received from the server MUST pass through this function.
     *
     * Guarantees:
     * - Rejects blank keys as [PeerKeyPinStatus.Missing] and malformed/non-P-256 keys as [PeerKeyPinStatus.InvalidKey].
     * - Detects corrupted local pins and refuses to silently overwrite them ([PeerKeyPinStatus.CorruptedPin]).
     * - Checks `store.putSecret()` on first-time pinning; returns [PeerKeyPinStatus.StorageFailure] on write error.
     * - Never silently replaces an existing pinned key ([PeerKeyPinStatus.KeyChanged]).
     */
    fun verifyOrPinPeerPublicKey(
        myUsername: String,
        peerUsername: String,
        serverPeerPublicKey: String
    ): PeerKeyPinStatus {
        val cleanKey = serverPeerPublicKey.trim()
        if (cleanKey.isBlank()) return PeerKeyPinStatus.Missing
        if (!ChatE2EECrypto.isValidPublicKey(cleanKey)) {
            return PeerKeyPinStatus.InvalidKey("Invalid or unsupported ECDH P-256 public key")
        }
        val meSlug = encodeKey(myUsername)
        val peerSlug = encodeKey(peerUsername)
        if (meSlug.isEmpty() || peerSlug.isEmpty()) {
            return PeerKeyPinStatus.InvalidKey("Invalid participant username")
        }
        migrateAllForPairIfNeeded(myUsername, peerUsername, meSlug, peerSlug)

        val pKey = pinKey(meSlug, peerSlug)
        val vKey = verifiedKey(meSlug, peerSlug)
        val newFp = ChatE2EECrypto.publicKeyFingerprint(cleanKey)
        if (newFp.isBlank()) {
            return PeerKeyPinStatus.InvalidKey("Unable to compute key fingerprint")
        }

        val hadExistingEntry = store.hasRawEntry(pKey)
        val storedRaw = store.getSecret(pKey)

        if (hadExistingEntry && storedRaw == null) {
            return PeerKeyPinStatus.CorruptedPin(
                peerUsername = peerUsername,
                newFingerprint = newFp,
                newPublicKey = cleanKey,
                reason = "Stored peer key pin could not be decrypted"
            )
        }

        val pinned = storedRaw.orEmpty().trim()
        if (pinned.isBlank()) {
            val persist = store.putSecret(pKey, cleanKey)
            if (persist.isFailure) {
                return PeerKeyPinStatus.StorageFailure(
                    persist.exceptionOrNull()?.message ?: "Failed to persist peer key pin"
                )
            }
            // Pinning a new key activates strict E2EE for this conversation (best-effort; default is already STRICT_E2EE).
            ensureStrictModeRecorded(meSlug, peerSlug)
            return PeerKeyPinStatus.FirstTimeTrusted(publicKey = cleanKey, fingerprint = newFp)
        }

        if (!ChatE2EECrypto.isValidPublicKey(pinned)) {
            return PeerKeyPinStatus.CorruptedPin(
                peerUsername = peerUsername,
                newFingerprint = newFp,
                newPublicKey = cleanKey,
                reason = "Stored peer key pin is malformed"
            )
        }

        if (pinned == cleanKey) {
            val verifiedFp = store.getSecret(vKey).orEmpty().trim()
            return if (verifiedFp.isNotBlank() && verifiedFp == newFp) {
                PeerKeyPinStatus.Verified(publicKey = cleanKey, fingerprint = newFp)
            } else {
                PeerKeyPinStatus.FirstTimeTrusted(publicKey = cleanKey, fingerprint = newFp)
            }
        }

        val oldFp = ChatE2EECrypto.publicKeyFingerprint(pinned)
        return PeerKeyPinStatus.KeyChanged(
            peerUsername = peerUsername,
            oldFingerprint = oldFp,
            newFingerprint = newFp,
            newPublicKey = cleanKey
        )
    }

    /**
     * Explicitly accepts a rotated/changed (or corrupted) peer public key WITHOUT Safety Number verification.
     * Always clears any prior Verified state and results in [PeerKeyPinStatus.FirstTimeTrusted]
     * (never [PeerKeyPinStatus.Verified]). Fails closed with [PeerKeyPinStatus.StorageFailure] on write error.
     */
    fun acceptChangedPeerPublicKeyUnverified(
        myUsername: String,
        peerUsername: String,
        newPublicKey: String
    ): PeerKeyPinStatus {
        val cleanKey = newPublicKey.trim()
        if (cleanKey.isBlank()) return PeerKeyPinStatus.Missing
        if (!ChatE2EECrypto.isValidPublicKey(cleanKey)) {
            return PeerKeyPinStatus.InvalidKey("Invalid replacement public key")
        }
        val meSlug = encodeKey(myUsername)
        val peerSlug = encodeKey(peerUsername)
        if (meSlug.isEmpty() || peerSlug.isEmpty()) {
            return PeerKeyPinStatus.InvalidKey("Invalid participant username")
        }
        migrateAllForPairIfNeeded(myUsername, peerUsername, meSlug, peerSlug)
        val newFp = ChatE2EECrypto.publicKeyFingerprint(cleanKey)
        val pKey = pinKey(meSlug, peerSlug)
        val vKey = verifiedKey(meSlug, peerSlug)

        val savePin = store.putSecret(pKey, cleanKey)
        if (savePin.isFailure) {
            return PeerKeyPinStatus.StorageFailure(
                savePin.exceptionOrNull()?.message ?: "Failed to save updated peer key pin"
            )
        }

        // Accepting without comparison MUST clear any prior verification flag.
        val clearVerify = store.putSecret(vKey, "")
        if (clearVerify.isFailure) {
            return PeerKeyPinStatus.StorageFailure(
                clearVerify.exceptionOrNull()?.message ?: "Failed to clear prior verification state"
            )
        }

        ensureStrictModeRecorded(meSlug, peerSlug)
        return PeerKeyPinStatus.FirstTimeTrusted(publicKey = cleanKey, fingerprint = newFp)
    }

    /**
     * Independently recalculates the 60-digit Safety Number for ([myPublicKey], [newPublicKey]),
     * compares [candidateSafetyNumber] in constant time, and ONLY on exact match persists the
     * replacement key as [PeerKeyPinStatus.Verified].
     * On blank, invalid, or mismatched input, returns [PeerKeyPinStatus.VerificationFailed]
     * and leaves existing pin & verification storage untouched.
     */
    fun verifyAndAcceptChangedPeerPublicKey(
        myUsername: String,
        peerUsername: String,
        myPublicKey: String,
        newPublicKey: String,
        candidateSafetyNumber: String
    ): PeerKeyPinStatus {
        val cleanMyKey = myPublicKey.trim()
        val cleanNewKey = newPublicKey.trim()
        if (cleanMyKey.isBlank() || cleanNewKey.isBlank()) {
            return PeerKeyPinStatus.VerificationFailed("Missing local or peer public key")
        }
        if (!ChatE2EECrypto.isValidPublicKey(cleanMyKey) || !ChatE2EECrypto.isValidPublicKey(cleanNewKey)) {
            return PeerKeyPinStatus.InvalidKey("Invalid P-256 public key")
        }
        val meSlug = encodeKey(myUsername)
        val peerSlug = encodeKey(peerUsername)
        if (meSlug.isEmpty() || peerSlug.isEmpty()) {
            return PeerKeyPinStatus.InvalidKey("Invalid participant username")
        }
        migrateAllForPairIfNeeded(myUsername, peerUsername, meSlug, peerSlug)
        val expectedSn = ChatE2EECrypto.safetyNumber(cleanMyKey, cleanNewKey, myUsername, peerUsername)
        if (!ChatE2EECrypto.matchesSafetyNumber(expectedSn, candidateSafetyNumber)) {
            return PeerKeyPinStatus.VerificationFailed("Safety Number is blank, malformed, or does not match")
        }

        val newFp = ChatE2EECrypto.publicKeyFingerprint(cleanNewKey)
        val savePin = store.putSecret(pinKey(meSlug, peerSlug), cleanNewKey)
        if (savePin.isFailure) {
            return PeerKeyPinStatus.StorageFailure(
                savePin.exceptionOrNull()?.message ?: "Failed to save updated peer key pin"
            )
        }
        val saveVerify = store.putSecret(verifiedKey(meSlug, peerSlug), newFp)
        if (saveVerify.isFailure) {
            return PeerKeyPinStatus.StorageFailure(
                saveVerify.exceptionOrNull()?.message ?: "Failed to persist verification state"
            )
        }
        ensureStrictModeRecorded(meSlug, peerSlug)
        return PeerKeyPinStatus.Verified(publicKey = cleanNewKey, fingerprint = newFp)
    }

    /**
     * Independently verifies [candidateSafetyNumber] against the locally recalculated Safety Number
     * for the currently pinned [expectedPublicKey]. Never accepts blank, malformed, or mismatched input.
     */
    fun verifyPinnedPeerKey(
        myUsername: String,
        peerUsername: String,
        myPublicKey: String,
        expectedPublicKey: String,
        candidateSafetyNumber: String
    ): PeerKeyPinStatus {
        val cleanMyKey = myPublicKey.trim()
        val cleanExpectedKey = expectedPublicKey.trim()
        if (cleanMyKey.isBlank() || cleanExpectedKey.isBlank()) {
            return PeerKeyPinStatus.VerificationFailed("Missing local or peer public key")
        }
        if (!ChatE2EECrypto.isValidPublicKey(cleanMyKey) || !ChatE2EECrypto.isValidPublicKey(cleanExpectedKey)) {
            return PeerKeyPinStatus.InvalidKey("Cannot verify invalid public key")
        }
        val meSlug = encodeKey(myUsername)
        val peerSlug = encodeKey(peerUsername)
        if (meSlug.isEmpty() || peerSlug.isEmpty()) {
            return PeerKeyPinStatus.InvalidKey("Invalid participant username")
        }
        migrateAllForPairIfNeeded(myUsername, peerUsername, meSlug, peerSlug)
        val pKey = pinKey(meSlug, peerSlug)
        val stored = store.getSecret(pKey)
        if (stored == null || stored.trim() != cleanExpectedKey) {
            return PeerKeyPinStatus.VerificationFailed("Pinned key does not match key being verified")
        }
        val expectedSn = ChatE2EECrypto.safetyNumber(cleanMyKey, cleanExpectedKey, myUsername, peerUsername)
        if (!ChatE2EECrypto.matchesSafetyNumber(expectedSn, candidateSafetyNumber)) {
            return PeerKeyPinStatus.VerificationFailed("Safety Number is blank, malformed, or does not match")
        }
        val fp = ChatE2EECrypto.publicKeyFingerprint(cleanExpectedKey)
        val save = store.putSecret(verifiedKey(meSlug, peerSlug), fp)
        if (save.isFailure) {
            return PeerKeyPinStatus.StorageFailure(
                save.exceptionOrNull()?.message ?: "Failed to persist verification state"
            )
        }
        return PeerKeyPinStatus.Verified(publicKey = cleanExpectedKey, fingerprint = fp)
    }

    /**
     * Returns the encryption enforcement mode for a conversation.
     * Defaults to [ChatEncryptionMode.STRICT_E2EE] for all new conversations.
     */
    fun getConversationMode(myUsername: String, peerUsername: String): ChatEncryptionMode {
        val meSlug = encodeKey(myUsername)
        val peerSlug = encodeKey(peerUsername)
        if (meSlug.isEmpty() || peerSlug.isEmpty()) return ChatEncryptionMode.STRICT_E2EE
        migrateAllForPairIfNeeded(myUsername, peerUsername, meSlug, peerSlug)
        val raw = store.getSecret(modeKey(meSlug, peerSlug)).orEmpty().trim()
        return when (raw) {
            "LEGACY_COMPAT" -> ChatEncryptionMode.LEGACY_COMPAT
            else -> ChatEncryptionMode.STRICT_E2EE
        }
    }

    /**
     * Explicitly upgrades a conversation to [ChatEncryptionMode.STRICT_E2EE].
     * Once upgraded, silent downgrade is prevented.
     */
    fun enforceStrictMode(myUsername: String, peerUsername: String): Result<Unit> {
        val meSlug = encodeKey(myUsername)
        val peerSlug = encodeKey(peerUsername)
        if (meSlug.isEmpty() || peerSlug.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid participant username"))
        }
        return store.putSecret(modeKey(meSlug, peerSlug), "STRICT_E2EE")
    }

    /**
     * Explicitly enables isolated [ChatEncryptionMode.LEGACY_COMPAT] for reading historical
     * pre-E2EE messages ONLY if the conversation has not already been locked to STRICT_E2EE.
     */
    fun enableLegacyCompatForHistoricalConversation(
        myUsername: String,
        peerUsername: String,
        allowOverrideStrict: Boolean = false
    ): Result<ChatEncryptionMode> {
        val meSlug = encodeKey(myUsername)
        val peerSlug = encodeKey(peerUsername)
        if (meSlug.isEmpty() || peerSlug.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid participant username"))
        }
        migrateAllForPairIfNeeded(myUsername, peerUsername, meSlug, peerSlug)
        val current = store.getSecret(modeKey(meSlug, peerSlug)).orEmpty().trim()
        if (current == "STRICT_E2EE" && !allowOverrideStrict) {
            return Result.failure(SecurityException("Cannot downgrade a strict E2EE conversation to legacy mode"))
        }
        val save = store.putSecret(modeKey(meSlug, peerSlug), "LEGACY_COMPAT")
        return if (save.isSuccess) Result.success(ChatEncryptionMode.LEGACY_COMPAT)
        else Result.failure(save.exceptionOrNull() ?: IllegalStateException("Failed to save mode"))
    }

    private fun ensureStrictModeRecorded(meSlug: String, peerSlug: String) {
        val mKey = modeKey(meSlug, peerSlug)
        val current = store.getSecret(mKey).orEmpty().trim()
        if (current.isBlank()) {
            store.putSecret(mKey, "STRICT_E2EE")
        }
    }
}
