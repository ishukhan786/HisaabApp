package com.ishtiaquddin.hisaab.data

import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * True End-to-End Encryption (E2EE) for user-to-user text chat using:
 * - ECDH (NIST P-256 / secp256r1) key agreement
 * - HKDF-SHA256 key derivation bound to both sorted usernames
 * - AES-256-GCM authenticated encryption with a fresh 12-byte SecureRandom IV per message
 *
 * The server/MongoDB only ever stores `"E2EE1:<ivB64>:<cipherB64>"` and never sees plaintext.
 */
object ChatE2EECrypto {
    private const val PREFIX = "E2EE1:"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private val secureRandom = SecureRandom()

    fun isEncryptedPayload(text: String): Boolean = text.startsWith(PREFIX)

    fun generateKeyPair(): Pair<String, String> {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val kp = kpg.generateKeyPair()
        val pubB64 = Base64.getEncoder().encodeToString(kp.public.encoded)
        val privB64 = Base64.getEncoder().encodeToString(kp.private.encoded)
        return pubB64 to privB64
    }

    private fun deriveSharedAesKey(
        myPrivBase64: String,
        peerPubBase64: String,
        userA: String,
        userB: String
    ): SecretKeySpec {
        val kf = KeyFactory.getInstance("EC")
        val privKey = kf.generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(myPrivBase64)))
        val pubKey = kf.generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(peerPubBase64)))

        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(privKey)
        ka.doPhase(pubKey, true)
        val sharedSecret = ka.generateSecret()

        // HKDF-Extract + Expand (SHA-256) with deterministic sorted participant salt
        val pair = listOf(userA.trim().lowercase(), userB.trim().lowercase()).sorted()
        val salt = MessageDigest.getInstance("SHA-256")
            .digest("${pair[0]}:${pair[1]}".toByteArray(Charsets.UTF_8))

        val extractMac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(salt, "HmacSHA256"))
        }
        val prk = extractMac.doFinal(sharedSecret)

        val expandMac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(prk, "HmacSHA256"))
        }
        val info = "HisaabChat-E2EE-v1".toByteArray(Charsets.UTF_8) + byteArrayOf(0x01)
        val okm = expandMac.doFinal(info)
        return SecretKeySpec(okm.copyOf(32), "AES")
    }

    fun encrypt(
        plaintext: String,
        myPrivBase64: String,
        peerPubBase64: String,
        userA: String,
        userB: String
    ): String = encryptBytes(
        plainBytes = plaintext.toByteArray(Charsets.UTF_8),
        myPrivBase64 = myPrivBase64,
        peerPubBase64 = peerPubBase64,
        userA = userA,
        userB = userB
    )

    fun encryptBytes(
        plainBytes: ByteArray,
        myPrivBase64: String,
        peerPubBase64: String,
        userA: String,
        userB: String
    ): String {
        val aesKey = deriveSharedAesKey(myPrivBase64, peerPubBase64, userA, userB)
        val iv = ByteArray(GCM_IV_LEN).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ct = cipher.doFinal(plainBytes)
        val enc = Base64.getEncoder()
        return "$PREFIX${enc.encodeToString(iv)}:${enc.encodeToString(ct)}"
    }

    fun decrypt(
        payload: String,
        myPrivBase64: String,
        peerPubBase64: String,
        userA: String,
        userB: String
    ): Result<String> = runCatching {
        if (!isEncryptedPayload(payload)) return@runCatching payload
        String(
            decryptBytes(payload, myPrivBase64, peerPubBase64, userA, userB).getOrThrow(),
            Charsets.UTF_8
        )
    }

    fun decryptBytes(
        payload: String,
        myPrivBase64: String,
        peerPubBase64: String,
        userA: String,
        userB: String
    ): Result<ByteArray> = runCatching {
        require(isEncryptedPayload(payload)) { "Payload is not encrypted" }
        val rest = payload.removePrefix(PREFIX)
        val parts = rest.split(':')
        require(parts.size == 2) { "Malformed encrypted payload" }
        val dec = Base64.getDecoder()
        val iv = dec.decode(parts[0])
        val ct = dec.decode(parts[1])
        require(iv.size == GCM_IV_LEN) { "Invalid GCM IV length" }
        val aesKey = deriveSharedAesKey(myPrivBase64, peerPubBase64, userA, userB)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.doFinal(ct)
    }
}
