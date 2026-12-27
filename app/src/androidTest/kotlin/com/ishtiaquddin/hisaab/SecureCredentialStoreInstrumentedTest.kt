package com.ishtiaquddin.hisaab

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ishtiaquddin.hisaab.data.SecureCredentialStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented test exercising [SecureCredentialStore] against the real AndroidKeyStore provider.
 * Verifies that:
 * 1. `encryptWithKey` works with AndroidKeyStore randomized encryption (no caller-provided IV).
 * 2. `putSecret` returns Result.success and stores an `enc_v1:` ciphertext (never plaintext).
 * 3. `getSecret` decrypts the exact original token.
 * 4. Two encryptions of the same token produce different ciphertexts (fresh Keystore IV each time).
 * 5. Legacy plaintext tokens are transparently migrated to encrypted storage on first read.
 * 6. Tampered ciphertext fails GCM authentication and returns empty string.
 */
@RunWith(AndroidJUnit4::class)
class SecureCredentialStoreInstrumentedTest {

    private lateinit var context: Context
    private val prefsName = "hisaab_auth_instrumented_test"

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun realAndroidKeyStoreEncryptDecryptAndRandomIv() {
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val token = "hisaab_bearer_token_android_keystore_v243_987654321"

        val res1 = SecureCredentialStore.putSecret(prefs, "auth_token", token)
        assertTrue("putSecret must succeed with real AndroidKeyStore: ${res1.exceptionOrNull()}", res1.isSuccess)

        val stored1 = prefs.getString("auth_token", "").orEmpty()
        assertTrue("Stored value must be encrypted with enc_v1 prefix", stored1.startsWith(SecureCredentialStore.ENCRYPTED_PREFIX))
        assertNotEquals("Stored value must never be plaintext", token, stored1)
        assertEquals(token, SecureCredentialStore.getSecret(prefs, "auth_token"))

        // Re-encrypting the same token must produce a different Keystore-generated IV & ciphertext
        val res2 = SecureCredentialStore.putSecret(prefs, "auth_token", token)
        assertTrue(res2.isSuccess)
        val stored2 = prefs.getString("auth_token", "").orEmpty()
        assertNotEquals("AndroidKeyStore must generate a fresh random IV per encryption", stored1, stored2)
        assertEquals(token, SecureCredentialStore.getSecret(prefs, "auth_token"))
    }

    @Test
    fun realAndroidKeyStoreMigratesLegacyPlaintextAndRejectsTampering() {
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val legacyToken = "legacy_plaintext_token_before_v243"
        prefs.edit().putString("auth_token", legacyToken).commit()

        // First read returns the legacy token and transparently encrypts it in-place
        val read = SecureCredentialStore.getSecret(prefs, "auth_token")
        assertEquals(legacyToken, read)
        val migratedRaw = prefs.getString("auth_token", "").orEmpty()
        assertTrue("Legacy token must be migrated to encrypted storage", migratedRaw.startsWith(SecureCredentialStore.ENCRYPTED_PREFIX))
        assertEquals(legacyToken, SecureCredentialStore.getSecret(prefs, "auth_token"))

        // Tampering with ciphertext must fail GCM authentication
        val tampered = migratedRaw.dropLast(2) + if (migratedRaw.endsWith("AA")) "BB" else "AA"
        prefs.edit().putString("auth_token", tampered).commit()
        assertEquals("", SecureCredentialStore.getSecret(prefs, "auth_token"))
    }
}
