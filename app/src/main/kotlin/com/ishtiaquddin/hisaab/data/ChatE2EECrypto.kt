package com.ishtiaquddin.hisaab.data

import org.json.JSONObject
import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECFieldFp
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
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
    private val VERSIONED_PREFIX_REGEX = Regex("^E2EE(\\d+):")
    private const val MEDIA_PREFIX = "MEDIA1:"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_LEN_BYTES = 16
    private const val GCM_TAG_BITS = 128
    const val MAX_MEDIA_BYTES = 2 * 1024 * 1024 // 2 MiB hard upper bound for encrypted chat media
    const val SAFETY_NUMBER_DIGITS = 60
    private val secureRandom = SecureRandom()
    private val p256ParameterSpec: ECParameterSpec by lazy {
        AlgorithmParameters.getInstance("EC")
            .apply { init(ECGenParameterSpec("secp256r1")) }
            .getParameterSpec(ECParameterSpec::class.java)
    }

    fun isEncryptedPayload(text: String): Boolean = text.startsWith(PREFIX)

    fun hasAnyVersionedEncryptionPrefix(text: String): Boolean = VERSIONED_PREFIX_REGEX.containsMatchIn(text)

    /**
     * Validates that [pubBase64] is a well-formed X.509 EC public key using the exact
     * NIST P-256 (`secp256r1`) curve parameters and that its affine point lies on the curve.
     * Rejects other 256-bit curves (e.g. secp256k1, brainpoolP256r1), larger/smaller curves,
     * point-at-infinity, invalid points, and malformed encodings.
     */
    fun isValidPublicKey(pubBase64: String): Boolean {
        if (pubBase64.isBlank()) return false
        return runCatching {
            val decoded = Base64.getDecoder().decode(pubBase64.trim())
            val pub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(decoded))
            val ecPub = pub as? ECPublicKey ?: return@runCatching false
            val params = ecPub.params ?: return@runCatching false
            val expected = p256ParameterSpec

            // Exact NIST P-256 (secp256r1) curve parameter equality
            if (params.curve != expected.curve ||
                params.generator != expected.generator ||
                params.order != expected.order ||
                params.cofactor != expected.cofactor
            ) {
                return@runCatching false
            }

            // Point must be a valid non-infinity affine point lying on y^2 = x^3 + ax + b (mod p)
            val point = ecPub.w ?: return@runCatching false
            if (point == ECPoint.POINT_INFINITY) return@runCatching false
            val x = point.affineX ?: return@runCatching false
            val y = point.affineY ?: return@runCatching false
            val field = expected.curve.field as? ECFieldFp ?: return@runCatching false
            val p = field.p
            if (x < BigInteger.ZERO || x >= p || y < BigInteger.ZERO || y >= p) {
                return@runCatching false
            }
            val lhs = y.multiply(y).mod(p)
            val rhs = x.modPow(BigInteger.valueOf(3), p)
                .add(expected.curve.a.multiply(x))
                .add(expected.curve.b)
                .mod(p)
            lhs == rhs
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
        val compactDigits = sn.filter { it in '0'..'9' }
        return "HISAAB-E2EE-SN1:${pair[0]}:${pair[1]}:$compactDigits"
    }

    /**
     * Strictly normalizes a Safety Number candidate (either 60 ASCII digits with optional whitespace,
     * or a `HISAAB-E2EE-SN1:<user1>:<user2>:<60digits>` share payload).
     * Returns null for blank, whitespace-only, non-digit, malformed, or wrong-length inputs.
     */
    fun normalizeSafetyNumberCandidate(candidateInput: String): String? {
        val trimmed = candidateInput.trim()
        if (trimmed.isEmpty()) return null
        val digitPortion = if (trimmed.startsWith("HISAAB-E2EE-SN1:")) {
            val parts = trimmed.split(':')
            if (parts.size != 4 || parts[1].isBlank() || parts[2].isBlank() || parts[3].isBlank()) {
                return null
            }
            parts[3]
        } else {
            trimmed
        }
        val sb = StringBuilder(SAFETY_NUMBER_DIGITS)
        for (ch in digitPortion) {
            when {
                ch in '0'..'9' -> sb.append(ch)
                ch.isWhitespace() -> Unit
                else -> return null // Strictly reject any letters, punctuation, or non-ASCII digits
            }
        }
        return if (sb.length == SAFETY_NUMBER_DIGITS) sb.toString() else null
    }

    fun isSyntacticallyValidSafetyNumberInput(candidateInput: String): Boolean =
        normalizeSafetyNumberCandidate(candidateInput) != null

    /**
     * Compares a user-entered or pasted/scanned Safety Number (or share payload) against
     * the locally computed Safety Number using constant-time [MessageDigest.isEqual].
     * Rejects blank, whitespace-only, non-digit, malformed, and wrong-length inputs.
     */
    fun matchesSafetyNumber(expectedSafetyNumber: String, candidateInput: String): Boolean {
        val expectedDigits = normalizeSafetyNumberCandidate(expectedSafetyNumber) ?: return false
        val candidateDigits = normalizeSafetyNumberCandidate(candidateInput) ?: return false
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

    private const val REPLY_PREFIX = "REPLY1:"
    private const val REACT_PREFIX = "REACT1:"

    data class QuotedChatReply(
        val targetId: String,
        val sender: String,
        val snippet: String,
        val body: String
    )

    data class ChatReactionEvent(
        val targetId: String,
        val emoji: String,
        val sender: String
    )

    fun formatQuoteSnippet(decryptedText: String): String {
        val clean = decryptedText.trim()
        return when {
            clean.startsWith("MEDIA1:image:") -> "📷 Photo"
            clean.startsWith("MEDIA1:voice:") -> "🎤 Voice message"
            clean.startsWith(REPLY_PREFIX) -> parseReplyPayload(clean)?.body.orEmpty().take(120)
            else -> clean.replace('\n', ' ').take(120)
        }.ifBlank { "Message" }
    }

    fun encodeReplyPayload(
        targetId: String,
        sender: String,
        snippet: String,
        body: String
    ): String {
        val obj = JSONObject().apply {
            put("id", targetId)
            put("sender", sender.take(64))
            put("snippet", snippet.take(120))
            put("body", body)
        }
        return "$REPLY_PREFIX$obj"
    }

    fun parseReplyPayload(decryptedText: String): QuotedChatReply? {
        if (!decryptedText.startsWith(REPLY_PREFIX)) return null
        return runCatching {
            val obj = JSONObject(decryptedText.removePrefix(REPLY_PREFIX))
            val body = obj.optString("body", "")
            if (body.isBlank()) return@runCatching null
            QuotedChatReply(
                targetId = obj.optString("id", ""),
                sender = obj.optString("sender", ""),
                snippet = obj.optString("snippet", ""),
                body = body
            )
        }.getOrNull()
    }

    fun encodeReactionPayload(targetId: String, emoji: String, sender: String): String {
        val obj = JSONObject().apply {
            put("targetId", targetId)
            put("emoji", emoji.take(16))
            put("sender", sender.take(64))
        }
        return "$REACT_PREFIX$obj"
    }

    fun parseReactionPayload(decryptedText: String): ChatReactionEvent? {
        if (!decryptedText.startsWith(REACT_PREFIX)) return null
        return runCatching {
            val obj = JSONObject(decryptedText.removePrefix(REACT_PREFIX))
            val targetId = obj.optString("targetId", "")
            if (targetId.isBlank()) return@runCatching null
            ChatReactionEvent(
                targetId = targetId,
                emoji = obj.optString("emoji", ""),
                sender = obj.optString("sender", "")
            )
        }.getOrNull()
    }

    fun formatThreadPreview(decryptedText: String): String {
        parseReplyPayload(decryptedText)?.let { return it.body }
        parseReactionPayload(decryptedText)?.let { ev ->
            return if (ev.emoji.isNotBlank()) "Reacted ${ev.emoji}" else "Reaction removed"
        }
        return decryptedText
    }
}
