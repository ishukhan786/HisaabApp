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

sealed class ChatDecryptionResult {
    data class Encrypted(val plaintext: String) : ChatDecryptionResult()
    data class LegacyPlaintext(val plaintext: String) : ChatDecryptionResult()
    data class MediaMarker(val marker: String) : ChatDecryptionResult()
    data class Failed(val reason: String) : ChatDecryptionResult()
}

/**
 * True End-to-End Encryption (E2EE) for user-to-user chat using:
 * - ECDH (NIST P-256 / secp256r1) key agreement
 * - HKDF-SHA256 key derivation bound to both sorted usernames
 * - AES-256-GCM authenticated encryption with a fresh 12-byte SecureRandom IV per message
 * - Public-key fingerprints & deterministic 60-digit Safety Numbers for TOFU key verification
 *
 * The server/MongoDB only ever stores `"E2EE1:<ivB64>:<cipherB64>"` and never sees plaintext.
 */
object ChatE2EECrypto {
    const val PROTOCOL_VERSION = 1
    private const val PREFIX = "E2EE1:"
    private val VERSIONED_PREFIX_REGEX = Regex("^E2EE(\\d+):.*")
    private const val MEDIA_PREFIX = "MEDIA1:"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_LEN_BYTES = 16
    private const val GCM_TAG_BITS = 128
    const val MAX_MEDIA_BYTES = 2 * 1024 * 1024 // 2 MiB hard upper bound for encrypted chat media
    private val secureRandom = SecureRandom()

    fun isEncryptedPayload(text: String): Boolean = text.startsWith(PREFIX)

    fun hasAnyVersionedEncryptionPrefix(text: String): Boolean = VERSIONED_PREFIX_REGEX.matches(text)

    fun isValidPublicKey(pubBase64: String): Boolean {
        if (pubBase64.isBlank()) return false
        return runCatching {
            val decoded = Base64.getDecoder().decode(pubBase64.trim())
            val pub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(decoded))
            val ecPub = pub as? java.security.interfaces.ECPublicKey ?: return@runCatching false
            // Enforce NIST P-256 (secp256r1): 256-bit prime field & non-identity affine point
            val fieldBits = ecPub.params?.curve?.field?.fieldSize ?: return@runCatching false
            val point = ecPub.w ?: return@runCatching false
            fieldBits == 256 && point.affineX != null && point.affineY != null
        }.getOrDefault(false)
    }

    /**
     * Compact QR / shareable verification payload encoding both sorted participants and their
     * 60-digit Safety Number.
     */
    fun safetyNumberSharePayload(
        myPubBase64: String,
        peerPubBase64: String,
        userA: String,
        userB: String
    ): String {
        val sn = safetyNumber(myPubBase64, peerPubBase64, userA, userB)
        if (sn.isBlank()) return ""
        val pair = listOf(userA.trim().lowercase(), userB.trim().lowercase()).sorted()
        val compactDigits = sn.filter { it.isDigit() }
        return "HISAAB-E2EE-SN1:${pair[0]}:${pair[1]}:$compactDigits"
    }

    /**
     * Compares a user-entered or pasted/scanned Safety Number (or share payload) against
     * the locally computed Safety Number using constant-time byte comparison.
     */
    fun matchesSafetyNumber(expectedSafetyNumber: String, candidateInput: String): Boolean {
        val expectedDigits = expectedSafetyNumber.filter { it.isDigit() }
        if (expectedDigits.length != 60) return false
        val rawCandidate = candidateInput.trim()
        val candidateDigits = if (rawCandidate.startsWith("HISAAB-E2EE-SN1:")) {
            rawCandidate.substringAfterLast(':').filter { it.isDigit() }
        } else {
            rawCandidate.filter { it.isDigit() }
        }
        if (candidateDigits.length != 60) return false
        return MessageDigest.isEqual(
            expectedDigits.toByteArray(Charsets.UTF_8),
            candidateDigits.toByteArray(Charsets.UTF_8)
        )
    }

    /**
     * Human-verifiable SHA-256 fingerprint of a peer's X.509 EC public key (8 groups of 4 hex chars).
     */
    fun publicKeyFingerprint(pubBase64: String): String {
        val raw = runCatching { Base64.getDecoder().decode(pubBase64.trim()) }.getOrNull() ?: return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(raw)
        val hex = digest.take(16).joinToString("") { "%02X".format(it) }
        return hex.chunked(4).joinToString(" ")
    }

    /**
     * Deterministic 60-digit Safety Number (12 groups of 5 digits) identical on both participants'
     * devices when neither party's public key has been substituted.
     */
    fun safetyNumber(
        myPubBase64: String,
        peerPubBase64: String,
        userA: String,
        userB: String
    ): String {
        if (myPubBase64.isBlank() || peerPubBase64.isBlank()) return ""
        val pair = listOf(
            userA.trim().lowercase() to myPubBase64.trim(),
            userB.trim().lowercase() to peerPubBase64.trim()
        ).sortedBy { it.first }
        val md = MessageDigest.getInstance("SHA-256")
        md.update("HisaabChat-SafetyNumber-v1".toByteArray(Charsets.UTF_8))
        pair.forEach { (u, k) ->
            md.update(0x00)
            md.update(u.toByteArray(Charsets.UTF_8))
            md.update(0x00)
            md.update(k.toByteArray(Charsets.UTF_8))
        }
        val hash = md.digest()
        // Convert 30 bytes into 12 groups of 5 digits (00000..99999)
        val sb = StringBuilder()
        for (g in 0 until 12) {
            val b0 = hash[(g * 2) % hash.size].toInt() and 0xFF
            val b1 = hash[(g * 2 + 1) % hash.size].toInt() and 0xFF
            val b2 = hash[(g * 2 + 2) % hash.size].toInt() and 0xFF
            val num = ((b0 shl 16) or (b1 shl 8) or b2) % 100_000
            if (g > 0) sb.append(if (g % 4 == 0) "\n" else " ")
            sb.append(String.format("%05d", num))
        }
        return sb.toString()
    }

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
        require(plainBytes.size <= MAX_MEDIA_BYTES) { "Payload exceeds maximum allowed size (${MAX_MEDIA_BYTES} bytes)" }
        require(isValidPublicKey(peerPubBase64)) { "Invalid peer public key" }
        val aesKey = deriveSharedAesKey(myPrivBase64, peerPubBase64, userA, userB)
        val iv = ByteArray(GCM_IV_LEN).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ct = cipher.doFinal(plainBytes)
        val enc = Base64.getEncoder()
        return "$PREFIX${enc.encodeToString(iv)}:${enc.encodeToString(ct)}"
    }

    fun decryptWithStatus(
        payload: String,
        myPrivBase64: String,
        peerPubBase64: String,
        userA: String,
        userB: String,
        mode: ChatEncryptionMode = ChatEncryptionMode.STRICT_E2EE
    ): ChatDecryptionResult {
        if (payload.startsWith(MEDIA_PREFIX)) {
            return ChatDecryptionResult.MediaMarker(payload)
        }
        // Reject unsupported encryption protocol versions (e.g. E2EE2:...) in ALL modes — never fall back to plaintext.
        if (hasAnyVersionedEncryptionPrefix(payload) && !isEncryptedPayload(payload)) {
            return ChatDecryptionResult.Failed("Unsupported encryption version")
        }
        if (!isEncryptedPayload(payload)) {
            return when (mode) {
                ChatEncryptionMode.LEGACY_COMPAT -> ChatDecryptionResult.LegacyPlaintext(payload)
                ChatEncryptionMode.STRICT_E2EE -> ChatDecryptionResult.Failed("Unencrypted message rejected in strict E2EE mode")
            }
        }
        if (myPrivBase64.isBlank() || peerPubBase64.isBlank()) {
            return ChatDecryptionResult.Failed("Peer encryption key unavailable")
        }
        if (!isValidPublicKey(peerPubBase64)) {
            return ChatDecryptionResult.Failed("Invalid peer public key")
        }
        return decryptBytes(payload, myPrivBase64, peerPubBase64, userA, userB).fold(
            onSuccess = { bytes -> ChatDecryptionResult.Encrypted(String(bytes, Charsets.UTF_8)) },
            onFailure = { err -> ChatDecryptionResult.Failed(err.message ?: "Encrypted message could not be verified") }
        )
    }

    fun decryptWithStatus(
        payload: String,
        myPrivBase64: String,
        peerPubBase64: String,
        userA: String,
        userB: String,
        allowLegacyPlaintext: Boolean
    ): ChatDecryptionResult = decryptWithStatus(
        payload = payload,
        myPrivBase64 = myPrivBase64,
        peerPubBase64 = peerPubBase64,
        userA = userA,
        userB = userB,
        mode = if (allowLegacyPlaintext) ChatEncryptionMode.LEGACY_COMPAT else ChatEncryptionMode.STRICT_E2EE
    )

    fun decrypt(
        payload: String,
        myPrivBase64: String,
        peerPubBase64: String,
        userA: String,
        userB: String,
        mode: ChatEncryptionMode = ChatEncryptionMode.STRICT_E2EE
    ): Result<String> = when (val res = decryptWithStatus(payload, myPrivBase64, peerPubBase64, userA, userB, mode)) {
        is ChatDecryptionResult.Encrypted -> Result.success(res.plaintext)
        is ChatDecryptionResult.LegacyPlaintext -> Result.success(res.plaintext)
        is ChatDecryptionResult.MediaMarker -> Result.success(res.marker)
        is ChatDecryptionResult.Failed -> Result.failure(SecurityException(res.reason))
    }

    fun decrypt(
        payload: String,
        myPrivBase64: String,
        peerPubBase64: String,
        userA: String,
        userB: String,
        allowLegacyPlaintext: Boolean
    ): Result<String> = decrypt(
        payload = payload,
        myPrivBase64 = myPrivBase64,
        peerPubBase64 = peerPubBase64,
        userA = userA,
        userB = userB,
        mode = if (allowLegacyPlaintext) ChatEncryptionMode.LEGACY_COMPAT else ChatEncryptionMode.STRICT_E2EE
    )

    fun decryptBytes(
        payload: String,
        myPrivBase64: String,
        peerPubBase64: String,
        userA: String,
        userB: String,
        maxPlainBytes: Int = MAX_MEDIA_BYTES
    ): Result<ByteArray> = runCatching {
        if (hasAnyVersionedEncryptionPrefix(payload) && !isEncryptedPayload(payload)) {
            throw SecurityException("Unsupported encryption version")
        }
        require(isEncryptedPayload(payload)) { "Payload is not encrypted" }
        require(myPrivBase64.isNotBlank() && peerPubBase64.isNotBlank()) { "Encryption keys unavailable" }
        require(isValidPublicKey(peerPubBase64)) { "Invalid peer public key" }
        val rest = payload.removePrefix(PREFIX)
        val parts = rest.split(':')
        require(parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) { "Malformed encrypted payload" }
        val dec = Base64.getDecoder()
        val iv = dec.decode(parts[0])
        val ct = dec.decode(parts[1])
        require(iv.size == GCM_IV_LEN) { "Invalid GCM IV length" }
        require(ct.size >= GCM_TAG_LEN_BYTES) { "Truncated GCM authentication tag" }
        require(ct.size - GCM_TAG_LEN_BYTES <= maxPlainBytes) { "Encrypted payload exceeds maximum allowed size" }
        val aesKey = deriveSharedAesKey(myPrivBase64, peerPubBase64, userA, userB)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.doFinal(ct)
    }
}
