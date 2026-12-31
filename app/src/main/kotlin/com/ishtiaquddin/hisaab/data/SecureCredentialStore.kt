package com.ishtiaquddin.hisaab.data

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore-backed AES-256-GCM credential protection for sensitive auth tokens.
 * - Uses hardware/TEE-backed AndroidKeyStore when available (API 26+).
 * - Never passes a caller-provided IV in ENCRYPT_MODE (required by AndroidKeyStore randomized encryption);
 *   uses cipher.init(ENCRYPT_MODE, key) and stores cipher.iv alongside the ciphertext.
 * - Transparently migrates legacy plaintext SharedPreferences tokens on first read without logging out users.
 * - Rejects tampered ciphertext via GCM authentication tag verification.
 */
object SecureCredentialStore {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "hisaab_auth_aes256_gcm_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12
    internal const val ENCRYPTED_PREFIX = "enc_v1:"

    @Synchronized
    private fun getOrCreateKeystoreKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    internal fun encryptWithKey(key: SecretKey, plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        // Do NOT pass a caller-provided IV in ENCRYPT_MODE: AndroidKeyStore enforces
        // randomizedEncryptionRequired=true and generates a secure random IV internally.
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        require(iv != null && iv.size == IV_BYTES) { "Cipher did not generate a valid $IV_BYTES-byte GCM IV" }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return ENCRYPTED_PREFIX + Base64.getEncoder().encodeToString(combined)
    }

    internal fun decryptWithKey(key: SecretKey, encoded: String): String? {
        if (!encoded.startsWith(ENCRYPTED_PREFIX)) return null
        return runCatching {
            val combined = Base64.getDecoder().decode(encoded.removePrefix(ENCRYPTED_PREFIX))
            if (combined.size <= IV_BYTES) return null
            val iv = combined.copyOfRange(0, IV_BYTES)
            val ciphertext = combined.copyOfRange(IV_BYTES, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    /**
     * Encrypts and stores [value] under [key] using Android Keystore AES-256-GCM.
     * Reports failure explicitly so callers never treat a failed token write as a successful login.
     */
    fun putSecret(prefs: SharedPreferences, key: String, value: String): Result<Unit> {
        if (value.isBlank()) {
            val ok = prefs.edit().remove(key).commit()
            return if (ok) Result.success(Unit)
            else Result.failure(IllegalStateException("Failed to clear stored credential"))
        }
        return runCatching {
            val stored = encryptWithKey(getOrCreateKeystoreKey(), value)
            val committed = prefs.edit().putString(key, stored).commit()
            check(committed) { "Failed to persist encrypted credential to SharedPreferences" }
        }
    }

    /**
     * Reads [key] from [prefs]. If a legacy plaintext value exists from an earlier version,
     * transparently re-encrypts it in-place using Android Keystore without dropping the session.
     */
    fun getSecret(prefs: SharedPreferences, key: String): String {
        val raw = prefs.getString(key, "").orEmpty()
        if (raw.isBlank()) return ""
        if (raw.startsWith(ENCRYPTED_PREFIX)) {
            return runCatching {
                decryptWithKey(getOrCreateKeystoreKey(), raw)
            }.getOrNull().orEmpty()
        }
        // Seamless one-time migration from legacy plaintext token -> encrypted Keystore token
        runCatching {
            val encrypted = encryptWithKey(getOrCreateKeystoreKey(), raw)
            prefs.edit().putString(key, encrypted).apply()
        }
        return raw
    }

    /** True if a raw (possibly encrypted) entry exists under [key], even if Keystore decryption later fails. */
    fun hasRawEntry(prefs: SharedPreferences, key: String): Boolean =
        !prefs.getString(key, "").isNullOrBlank()

    fun removeSecret(prefs: SharedPreferences, key: String) {
        prefs.edit().remove(key).apply()
    }
}
