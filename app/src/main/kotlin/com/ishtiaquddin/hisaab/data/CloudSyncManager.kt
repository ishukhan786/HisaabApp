package com.ishtiaquddin.hisaab.data

import android.content.Context
import androidx.compose.runtime.Immutable
import com.ishtiaquddin.hisaab.BuildConfig
import com.ishtiaquddin.hisaab.util.UrduUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.util.zip.GZIPOutputStream

@Immutable
data class AdminUserSummary(
    val username: String,
    val isAdmin: Boolean,
    val revision: Long,
    val partyCount: Int,
    val registerCount: Int,
    val journalCount: Int,
    val khataCount: Int,
    val profilePhotoBase64: String = ""
)

@Immutable
data class ChatThreadSummary(
    val username: String,
    val isAdmin: Boolean,
    val profilePhotoBase64: String = "",
    val chatPublicKey: String = "",
    val isOnline: Boolean = false,
    val lastSeenMs: Long = 0L,
    val isTyping: Boolean = false,
    val unreadCount: Int = 0,
    val lastMessage: String = "",
    val lastMessageFromMe: Boolean = false,
    val lastMessageAtMs: Long = 0L
)

@Immutable
data class ChatMessageItem(
    val id: String,
    val fromUsername: String,
    val toUsername: String,
    val text: String,
    val fromMe: Boolean,
    val isRead: Boolean,
    val createdAtMs: Long,
    val isDelivered: Boolean = isRead,
    val isLegacyPlaintext: Boolean = false,
    val decryptionFailed: Boolean = false
)

data class ChatMessagesResponse(
    val peerUsername: String,
    val peerPublicKey: String = "",
    val isOnline: Boolean,
    val lastSeenMs: Long,
    val isTyping: Boolean,
    val messages: List<ChatMessageItem>
)

/** Parsed server authentication session returned by /api/auth/login or /api/auth/register. */
data class ParsedAuthSession(
    val username: String,
    val isAdmin: Boolean,
    val token: String,
    val expiresAtMs: Long,
    val maxExpiresAtMs: Long = 0L
) {
    /** Missing or non-positive expiry is ALWAYS treated as expired (never "never expires"). */
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        token.isBlank() ||
            expiresAtMs <= 0L ||
            nowMs >= expiresAtMs ||
            (maxExpiresAtMs > 0L && nowMs >= maxExpiresAtMs)
}

/** Result of a 3-way sync merge including any visible conflict or orphan notices. */
data class SyncMergeReport(
    val mergedState: HisaabState,
    val conflicts: List<String> = emptyList(),
    val orphanedEntries: List<String> = emptyList()
) {
    val allNotices: List<String> get() = conflicts + orphanedEntries
}

/**
 * Automatic background sync engine authenticated with per-user expiring Bearer tokens.
 * - Uses Authorization: Bearer <token> (no shared sync token or spoofable username header).
 * - Takes admin role strictly from the server's explicit `isAdmin` response field.
 * - Performs full 3-way value merge on conflicts for all collections, settings, and lockedDates.
 * - Never advances lastRevision unless the corresponding server state was merged and applied.
 */
class CloudSyncManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("hisaab_auto_sync", Context.MODE_PRIVATE)
    private val authPrefs = context.applicationContext.getSharedPreferences("hisaab_auth", Context.MODE_PRIVATE)
    private val syncMutex = Mutex()

    private val serverUrl: String = BuildConfig.HISAAB_SERVER_URL.trim().trimEnd('/')

    private val authToken: String
        get() = SecureCredentialStore.getSecret(authPrefs, "auth_token")

    private val authTokenExpiresAtMs: Long
        get() = authPrefs.getLong("auth_token_expires_at_ms", 0L)

    private val authTokenMaxExpiresAtMs: Long
        get() = authPrefs.getLong("auth_token_max_expires_at_ms", 0L)

    fun hasValidToken(nowMs: Long = System.currentTimeMillis()): Boolean {
        val t = authToken
        if (t.isBlank()) return false
        val exp = authTokenExpiresAtMs
        // Missing expiry (<= 0) MUST be treated as expired, never "never expires"!
        if (exp <= 0L) return false
        val maxExp = authTokenMaxExpiresAtMs
        if (maxExp > 0L && nowMs >= maxExp) return false
        return nowMs < exp
    }

    val isEnabled: Boolean
        get() = serverUrl.isNotEmpty() && isLoggedIn && hasValidToken()

    /** True when the user is signed in locally but their Bearer token is missing or expired. */
    val needsReLogin: Boolean
        get() = isLoggedIn && !hasValidToken()

    val isLoggedIn: Boolean
        get() = authPrefs.getBoolean("is_logged_in", false)

    val loggedInUsername: String
        get() = authPrefs.getString("username", "").orEmpty()

    /**
     * Strictly driven by the server's explicit `isAdmin` field and stored encrypted via
     * AndroidKeyStore ([SecureCredentialStore]) rather than plain SharedPreferences.
     */
    val isAdmin: Boolean
        get() {
            val enc = SecureCredentialStore.getSecret(authPrefs, "is_admin_sec")
            if (enc == "1" || enc == "0") return enc == "1"
            // One-time seamless migration from legacy plain SharedPreferences boolean
            if (authPrefs.contains("is_admin")) {
                val legacy = authPrefs.getBoolean("is_admin", false)
                SecureCredentialStore.putSecret(authPrefs, "is_admin_sec", if (legacy) "1" else "0")
                authPrefs.edit().remove("is_admin").apply()
                return legacy
            }
            return false
        }

    @Volatile
    var onTokenExpired: (() -> Unit)? = null

    @Volatile
    var onSyncNotices: ((List<String>) -> Unit)? = null

    private fun applyAuthHeader(conn: HttpURLConnection) {
        val token = authToken
        if (token.isBlank() || !hasValidToken()) {
            onTokenExpired?.invoke()
            throw IllegalStateException("Session expired. Please sign in again.")
        }
        conn.setRequestProperty("Authorization", "Bearer $token")
    }

    private fun clearAuthSession() {
        SecureCredentialStore.removeSecret(authPrefs, "auth_token")
        authPrefs.edit()
            .putLong("auth_token_expires_at_ms", 0L)
            .putLong("auth_token_max_expires_at_ms", 0L)
            .apply()
        onTokenExpired?.invoke()
    }

    private fun handleHttpUnauthorized() {
        val nowMs = System.currentTimeMillis()
        if (!hasValidToken(nowMs)) {
            clearAuthSession()
            return
        }
        val capturedSessionGen = sessionId
        val confirmedInvalid = runCatching {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/auth/refresh").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                applyAuthHeader(this)
            }
            conn.outputStream.use { it.write("{}".toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (!shouldCommitRefresh(capturedSessionGen, sessionId, isLoggedIn)) return@runCatching false
            if (code in 200..299) {
                val refreshed = parseAuthSession(body, fallbackUsername = loggedInUsername, nowMs = nowMs)
                if (!refreshed.isExpired(nowMs)) {
                    persistSessionAtomically(
                        storeToken = { SecureCredentialStore.putSecret(authPrefs, "auth_token", refreshed.token) },
                        commitMetadata = {
                            if (!shouldCommitRefresh(capturedSessionGen, sessionId, isLoggedIn)) return@persistSessionAtomically false
                            authPrefs.edit()
                                .putLong("auth_token_expires_at_ms", refreshed.expiresAtMs)
                                .apply {
                                    if (refreshed.maxExpiresAtMs > 0L) {
                                        putLong("auth_token_max_expires_at_ms", refreshed.maxExpiresAtMs)
                                    }
                                }
                                .commit()
                        }
                    )
                }
                false
            } else {
                code == 401
            }
        }.getOrDefault(false)
        if (confirmedInvalid) {
            clearAuthSession()
        }
    }

    /**
     * Proactively refreshes the sliding Bearer token via POST /api/auth/refresh when nearing
     * its 24h expiry, guarded by [sessionId] so a logout or new login while refresh is in flight
     * can NEVER be overwritten by the stale refresh response.
     */
    private fun refreshTokenIfNeeded(nowMs: Long = System.currentTimeMillis()) {
        if (!isEnabled) return
        if (!shouldRefreshToken(nowMs, authTokenExpiresAtMs, authTokenMaxExpiresAtMs)) return
        val capturedSessionGen = sessionId
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/auth/refresh").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                applyAuthHeader(this)
            }
            conn.outputStream.use { it.write("{}".toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (!shouldCommitRefresh(capturedSessionGen, sessionId, isLoggedIn)) return
            if (code == 401) {
                clearAuthSession()
                return
            }
            if (code !in 200..299) return
            val refreshed = parseAuthSession(body, fallbackUsername = loggedInUsername, nowMs = nowMs)
            // Reject refresh responses with missing token or missing/expired expiry
            if (refreshed.isExpired(nowMs)) return
            if (!shouldCommitRefresh(capturedSessionGen, sessionId, isLoggedIn)) return
            persistSessionAtomically(
                storeToken = { SecureCredentialStore.putSecret(authPrefs, "auth_token", refreshed.token) },
                commitMetadata = {
                    if (!shouldCommitRefresh(capturedSessionGen, sessionId, isLoggedIn)) return@persistSessionAtomically false
                    authPrefs.edit()
                        .putLong("auth_token_expires_at_ms", refreshed.expiresAtMs)
                        .apply {
                            if (refreshed.maxExpiresAtMs > 0L) {
                                putLong("auth_token_max_expires_at_ms", refreshed.maxExpiresAtMs)
                            }
                        }
                        .commit()
                }
            )
        }
    }

    suspend fun loginWithCredentials(username: String, password: String): Result<String> = withContext(Dispatchers.IO) {
            val cleanUser = username.trim()
            val cleanPass = password.trim()
            if (cleanUser.isEmpty() || cleanPass.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Please enter both username and password."))
            }
            validateLoginUsername(isLoggedIn, loggedInUsername, cleanUser).getOrElse {
                return@withContext Result.failure(it)
            }
            if (serverUrl.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Server URL is not configured."))
            }
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/auth/login").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val payload = JSONObject().apply {
                put("username", cleanUser)
                put("password", cleanPass)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "Invalid username or password." })
            }
            val session = parseAuthSession(body, fallbackUsername = cleanUser)
            if (session.isExpired()) {
                error("Server did not issue a valid expiring session token. Please update the backend.")
            }
            val previousUsername = loggedInUsername
            val shouldReset = shouldResetSyncPositionOnLogin(previousUsername, session.username)
            sessionId++
            // Persist encrypted token & encrypted is_admin flag FIRST; if Keystore/storage fails,
            // login MUST fail cleanly rather than succeeding without a token!
            persistSessionAtomically(
                storeToken = {
                    SecureCredentialStore.putSecret(authPrefs, "auth_token", session.token).getOrElse {
                        return@persistSessionAtomically Result.failure(it)
                    }
                    SecureCredentialStore.putSecret(authPrefs, "is_admin_sec", if (session.isAdmin) "1" else "0")
                },
                commitMetadata = {
                    authPrefs.edit()
                        .putBoolean("is_logged_in", true)
                        .putString("username", session.username)
                        .remove("is_admin")
                        .putLong("auth_token_expires_at_ms", session.expiresAtMs)
                        .putLong("auth_token_max_expires_at_ms", session.maxExpiresAtMs)
                        .commit()
                }
            ).getOrElse { err ->
                error("Could not securely store session token: ${err.message ?: "Keystore error"}")
            }
            // Same user re-authenticating after token expiry MUST keep sync base & dirty flag intact!
            if (shouldReset) {
                resetSyncPosition()
            }
            session.username
        }
    }

    fun logout() {
        sessionId++
        SecureCredentialStore.removeSecret(authPrefs, "auth_token")
        SecureCredentialStore.removeSecret(authPrefs, "is_admin_sec")
        authPrefs.edit()
            .putBoolean("is_logged_in", false)
            .remove("is_admin")
            .remove("username")
            .remove("auth_token_expires_at_ms")
            .remove("auth_token_max_expires_at_ms")
            .apply()
        resetSyncPosition()
    }

    suspend fun changeCredentials(
        currentPassword: String,
        newUsername: String,
        newPassword: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isEnabled) {
            return@withContext Result.failure(IllegalStateException("سیشن ختم ہو گیا ہے — دوبارہ لاگ اِن کریں"))
        }
        val currPass = currentPassword.trim()
        val cleanNewUser = newUsername.trim()
        val cleanNewPass = newPassword.trim()
        if (currPass.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("موجودہ پاس ورڈ درج کریں"))
        }
        val userChanged = cleanNewUser.isNotEmpty() && cleanNewUser != loggedInUsername
        val passChanged = cleanNewPass.isNotEmpty()
        if (!userChanged && !passChanged) {
            return@withContext Result.failure(IllegalArgumentException("تبدیلی کے لیے نیا یوزر نیم یا نیا پاس ورڈ درج کریں"))
        }
        if (userChanged && cleanNewUser.length < 3) {
            return@withContext Result.failure(IllegalArgumentException("نیا یوزر نیم کم از کم 3 حروف کا ہونا چاہیے"))
        }
        if (passChanged && cleanNewPass.length < MIN_NEW_PASSWORD_LENGTH) {
            return@withContext Result.failure(
                IllegalArgumentException("نیا پاس ورڈ کم از کم $MIN_NEW_PASSWORD_LENGTH حروف/ہندسوں کا ہونا چاہیے (حروف اور ہندسے دونوں استعمال کر سکتے ہیں)")
            )
        }
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/auth/change-password").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                applyAuthHeader(this)
            }
            val payload = JSONObject().apply {
                put("currentPassword", currPass)
                if (userChanged) put("newUsername", cleanNewUser)
                if (passChanged) put("newPassword", cleanNewPass)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            val root = runCatching { JSONObject(body) }.getOrNull()
            val confirmedUser = root?.optString("username")
                ?.takeIf { it.isNotBlank() }
                ?: if (userChanged) cleanNewUser else loggedInUsername
            val refreshedToken = root?.optString("token")?.takeIf { it.isNotBlank() }
                ?: root?.optString("accessToken")?.takeIf { it.isNotBlank() }
            if (refreshedToken != null) {
                SecureCredentialStore.putSecret(authPrefs, "auth_token", refreshedToken).getOrElse { err ->
                    error("Could not securely store refreshed token: ${err.message ?: "Keystore error"}")
                }
            }
            authPrefs.edit().apply {
                putString("username", confirmedUser)
                if (refreshedToken != null) {
                    val exp = parseExpiryMs(root, System.currentTimeMillis())
                    if (exp > 0L) putLong("auth_token_expires_at_ms", exp)
                }
            }.apply()
            if (userChanged) {
                prefs.edit().putString("synced_ids_user", confirmedUser).apply()
            }
            confirmedUser
        }
    }

    suspend fun fetchAdminUsers(): Result<List<AdminUserSummary>> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Session expired or sync not configured"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/admin/users").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 15000
                applyAuthHeader(this)
            }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            val arr = JSONObject(body).optJSONArray("users") ?: return@runCatchingNonFatal emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        AdminUserSummary(
                            username = o.optString("username", ""),
                            isAdmin = o.optBoolean("isAdmin", false),
                            revision = o.optLong("revision", 0L),
                            partyCount = o.optInt("partyCount", 0),
                            registerCount = o.optInt("registerCount", 0),
                            journalCount = o.optInt("journalCount", 0),
                            khataCount = o.optInt("khataCount", 0),
                            profilePhotoBase64 = o.optString("profilePhotoBase64", "").take(120_000)
                        )
                    )
                }
            }
        }
    }

    suspend fun createAdminUser(username: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Session expired or sync not configured"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/admin/users").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                applyAuthHeader(this)
            }
            val payload = JSONObject().apply {
                put("username", username.trim())
                put("password", password)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            JSONObject(body).optString("username", username.trim())
        }
    }

    suspend fun fetchAdminUserState(username: String): Result<HisaabState?> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Session expired or sync not configured"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val encoded = URLEncoder.encode(username, "UTF-8").replace("+", "%20")
            val conn = (URL("$base/api/admin/user-state/$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 15000
                applyAuthHeader(this)
            }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            val root = JSONObject(body)
            val stObj = root.optJSONObject("state") ?: return@runCatchingNonFatal null
            BackupManager.parseDesktopV4Json(stObj.toString(), AppSettings()).first
        }
    }

    suspend fun updateAdminUserCredentials(
        targetUsername: String,
        newUsername: String,
        newPassword: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Session expired or sync not configured"))
        val cleanNewUser = newUsername.trim()
        val cleanNewPass = newPassword.trim()
        if (cleanNewUser.isEmpty() && cleanNewPass.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a new username or password."))
        }
        if (cleanNewPass.isNotEmpty() && cleanNewPass.length < MIN_NEW_PASSWORD_LENGTH) {
            return@withContext Result.failure(IllegalArgumentException("Password must be at least $MIN_NEW_PASSWORD_LENGTH characters."))
        }
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val encoded = URLEncoder.encode(targetUsername, "UTF-8").replace("+", "%20")
            val conn = (URL("$base/api/admin/users/$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                doOutput = true
                connectTimeout = 8000
                readTimeout = 15000
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                applyAuthHeader(this)
            }
            val payload = JSONObject().apply {
                if (cleanNewUser.isNotEmpty()) put("newUsername", cleanNewUser)
                if (cleanNewPass.isNotEmpty()) put("newPassword", cleanNewPass)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            runCatchingNonFatal { JSONObject(body).optString("username") }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: cleanNewUser.ifBlank { targetUsername }
        }
    }

    suspend fun deleteAdminUser(username: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Session expired or sync not configured"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val encoded = URLEncoder.encode(username, "UTF-8").replace("+", "%20")
            val conn = (URL("$base/api/admin/users/$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = 8000
                readTimeout = 15000
                applyAuthHeader(this)
            }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
        }
    }

    // ==================== IN-APP TEXT CHAT, PRESENCE & TYPING ====================

    fun getOrCreateChatE2EEKeyPair(username: String): Pair<String, String>? {
        val key = AccountKeyEncoder.encode(username)
        if (key.isEmpty()) return null
        val pubPref = "chat_e2ee_pub_$key"
        val privPref = "chat_e2ee_priv_$key"
        var existingPub = SecureCredentialStore.getSecret(authPrefs, pubPref)
        var existingPriv = SecureCredentialStore.getSecret(authPrefs, privPref)
        if (existingPub.isNotBlank() && existingPriv.isNotBlank()) {
            return existingPub to existingPriv
        }
        // Safe non-destructive migration from legacy slugged keys without deleting legacy entries
        val legacy = AccountKeyEncoder.legacySlug(username)
        if (legacy.isNotEmpty() && legacy != key) {
            val ownerKey = "chat_e2ee_legacy_owner_$legacy"
            val currentOwner = SecureCredentialStore.getSecret(authPrefs, ownerKey).trim()
            if (currentOwner.isEmpty() || currentOwner == key) {
                val legPub = SecureCredentialStore.getSecret(authPrefs, "chat_e2ee_pub_$legacy")
                val legPriv = SecureCredentialStore.getSecret(authPrefs, "chat_e2ee_priv_$legacy")
                if (legPub.isNotBlank() && legPriv.isNotBlank()) {
                    val savedPub = SecureCredentialStore.putSecret(authPrefs, pubPref, legPub).isSuccess
                    val savedPriv = SecureCredentialStore.putSecret(authPrefs, privPref, legPriv).isSuccess
                    if (savedPub && savedPriv) {
                        SecureCredentialStore.putSecret(authPrefs, ownerKey, key)
                        existingPub = legPub
                        existingPriv = legPriv
                        return existingPub to existingPriv
                    }
                }
            }
        }
        val (pub, priv) = ChatE2EECrypto.generateKeyPair()
        val ok1 = SecureCredentialStore.putSecret(authPrefs, pubPref, pub).isSuccess
        val ok2 = SecureCredentialStore.putSecret(authPrefs, privPref, priv).isSuccess
        return if (ok1 && ok2) pub to priv else null
    }

    private val chatKeyTrust: ChatKeyTrustManager by lazy {
        ChatKeyTrustManager(KeystorePinSecretStore(authPrefs))
    }

    /**
     * Centralized Trust-On-First-Use (TOFU) peer public key pinning backed by [SecureCredentialStore].
     * Never silently replaces an already-pinned or corrupted peer key, and never returns trusted if storage fails.
     */
    fun verifyOrPinPeerPublicKey(
        myUsername: String,
        peerUsername: String,
        serverPeerPublicKey: String
    ): PeerKeyPinStatus = chatKeyTrust.verifyOrPinPeerPublicKey(myUsername, peerUsername, serverPeerPublicKey)

    /** Explicitly accepts a rotated/changed (or corrupted) peer key WITHOUT Safety Number verification (results in FirstTimeTrusted). */
    fun acceptChangedPeerPublicKeyUnverified(
        myUsername: String,
        peerUsername: String,
        newPublicKey: String
    ): PeerKeyPinStatus = chatKeyTrust.acceptChangedPeerPublicKeyUnverified(myUsername, peerUsername, newPublicKey)

    /** Independently verifies [candidateSafetyNumber] against the recalculated Safety Number before accepting a replacement key as Verified. */
    fun verifyAndAcceptChangedPeerPublicKey(
        myUsername: String,
        peerUsername: String,
        myPublicKey: String,
        newPublicKey: String,
        candidateSafetyNumber: String
    ): PeerKeyPinStatus = chatKeyTrust.verifyAndAcceptChangedPeerPublicKey(
        myUsername = myUsername,
        peerUsername = peerUsername,
        myPublicKey = myPublicKey,
        newPublicKey = newPublicKey,
        candidateSafetyNumber = candidateSafetyNumber
    )

    /** Independently verifies [candidateSafetyNumber] against the recalculated Safety Number for the currently pinned peer key. */
    fun verifyPinnedPeerKey(
        myUsername: String,
        peerUsername: String,
        myPublicKey: String,
        expectedPublicKey: String,
        candidateSafetyNumber: String
    ): PeerKeyPinStatus = chatKeyTrust.verifyPinnedPeerKey(
        myUsername = myUsername,
        peerUsername = peerUsername,
        myPublicKey = myPublicKey,
        expectedPublicKey = expectedPublicKey,
        candidateSafetyNumber = candidateSafetyNumber
    )

    fun getConversationEncryptionMode(myUsername: String, peerUsername: String): ChatEncryptionMode =
        chatKeyTrust.getConversationMode(myUsername, peerUsername)

    fun enforceStrictConversationMode(myUsername: String, peerUsername: String): Result<Unit> =
        chatKeyTrust.enforceStrictMode(myUsername, peerUsername)

    fun enableLegacyCompatMode(myUsername: String, peerUsername: String): Result<ChatEncryptionMode> =
        chatKeyTrust.enableLegacyCompatForHistoricalConversation(myUsername, peerUsername)

    /**
     * Unregisters this device's FCM token on the server while the authenticated session is still valid.
     * Bounded by [timeoutMs] so logout never hangs when the network is slow or unavailable.
     */
    suspend fun unregisterFcmToken(timeoutMs: Long = 3_000L): Result<Unit> {
        if (!isEnabled) return Result.success(Unit)
        return kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
            registerFcmToken("")
        } ?: Result.failure(IllegalStateException("FCM token unregister timed out"))
    }

    suspend fun registerFcmToken(fcmToken: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Not logged in"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/chat/fcm-token").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                applyAuthHeader(this)
            }
            val payload = JSONObject().put("fcmToken", fcmToken.trim().take(512)).toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
        }
    }

    suspend fun uploadChatPublicKey(publicKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isEnabled || publicKey.isBlank()) return@withContext Result.failure(IllegalStateException("Not ready"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/chat/public-key").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6000
                readTimeout = 8000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                applyAuthHeader(this)
            }
            val payload = JSONObject().put("publicKey", publicKey).toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) error("HTTP $code")
        }
    }

    suspend fun fetchPusherConfig(): Result<Triple<Boolean, String, String>> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Not logged in"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/chat/pusher-config").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 8000
                applyAuthHeader(this)
            }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) error("HTTP $code")
            val obj = JSONObject(body)
            Triple(
                obj.optBoolean("enabled", false),
                obj.optString("key", ""),
                obj.optString("cluster", "")
            )
        }
    }

    suspend fun authenticatePusherChannel(socketId: String, channelName: String): Result<String> =
        withContext(Dispatchers.IO) {
            if (!isEnabled) return@withContext Result.failure(IllegalStateException("Not logged in"))
            runCatchingNonFatal {
                val base = normalizeBaseUrl(serverUrl)
                val conn = (URL("$base/api/chat/pusher-auth").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 6000
                    readTimeout = 8000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    applyAuthHeader(this)
                }
                val payload = JSONObject().apply {
                    put("socket_id", socketId)
                    put("channel_name", channelName)
                }.toString()
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val body = readResponseBody(conn)
                if (code == 401) handleHttpUnauthorized()
                if (code !in 200..299) error("HTTP $code")
                JSONObject(body).getString("auth")
            }
        }

    suspend fun sendChatHeartbeat(typingTo: String? = null): Result<Int> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Not logged in"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/chat/heartbeat").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6000
                readTimeout = 8000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                applyAuthHeader(this)
            }
            val payload = JSONObject().apply {
                if (typingTo != null) put("typingTo", typingTo)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) error("HTTP $code")
            JSONObject(body).optInt("unreadTotal", 0)
        }
    }

    suspend fun fetchChatThreads(): Result<Pair<List<ChatThreadSummary>, Int>> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Not logged in"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/chat/threads").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 12000
                applyAuthHeader(this)
            }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            parseChatThreadsJson(body)
        }
    }

    suspend fun fetchChatMessages(withUsername: String, markRead: Boolean = true): Result<ChatMessagesResponse> =
        withContext(Dispatchers.IO) {
            if (!isEnabled) return@withContext Result.failure(IllegalStateException("Not logged in"))
            runCatchingNonFatal {
                val base = normalizeBaseUrl(serverUrl)
                val encoded = URLEncoder.encode(withUsername, "UTF-8").replace("+", "%20")
                val markParam = if (markRead) "1" else "0"
                val conn = (URL("$base/api/chat/messages?with=$encoded&markRead=$markParam").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 12000
                    applyAuthHeader(this)
                }
                val code = conn.responseCode
                val body = readResponseBody(conn)
                if (code == 401) handleHttpUnauthorized()
                if (code !in 200..299) {
                    val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                    error(msg.ifBlank { "HTTP $code" })
                }
                parseChatMessagesJson(body)
            }
        }

    suspend fun sendChatMessage(toUsername: String, text: String): Result<ChatMessageItem> =
        withContext(Dispatchers.IO) {
            if (!isEnabled) return@withContext Result.failure(IllegalStateException("Not logged in"))
            val cleanText = text.trim()
            if (cleanText.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Empty message"))
            runCatchingNonFatal {
                val base = normalizeBaseUrl(serverUrl)
                val conn = (URL("$base/api/chat/send").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 12000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    applyAuthHeader(this)
                }
                val payload = JSONObject().apply {
                    put("toUsername", toUsername)
                    put("text", cleanText.take(2000))
                }.toString()
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val body = readResponseBody(conn)
                if (code == 401) handleHttpUnauthorized()
                if (code !in 200..299) {
                    val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                    error(msg.ifBlank { "HTTP $code" })
                }
                val m = JSONObject(body).getJSONObject("message")
                ChatMessageItem(
                    id = m.optString("id"),
                    fromUsername = m.optString("fromUsername"),
                    toUsername = m.optString("toUsername"),
                    text = m.optString("text"),
                    fromMe = m.optBoolean("fromMe", true),
                    isRead = m.optBoolean("isRead", false),
                    createdAtMs = m.optLong("createdAtMs", System.currentTimeMillis())
                )
            }
        }

    suspend fun sendChatMedia(
        toUsername: String,
        mediaType: String,
        durationMs: Long,
        encryptedPayload: String
    ): Result<Pair<String, ChatMessageItem>> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Not logged in"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/chat/send-media").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12000
                readTimeout = 25000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                applyAuthHeader(this)
            }
            val payload = JSONObject().apply {
                put("toUsername", toUsername)
                put("mediaType", mediaType)
                put("durationMs", durationMs)
                put("encryptedPayload", encryptedPayload)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            val root = JSONObject(body)
            val mediaId = root.optString("mediaId")
            val m = root.getJSONObject("message")
            val msgItem = ChatMessageItem(
                id = m.optString("id"),
                fromUsername = m.optString("fromUsername"),
                toUsername = m.optString("toUsername"),
                text = m.optString("text"),
                fromMe = m.optBoolean("fromMe", true),
                isRead = m.optBoolean("isRead", false),
                createdAtMs = m.optLong("createdAtMs", System.currentTimeMillis())
            )
            mediaId to msgItem
        }
    }

    suspend fun fetchChatMedia(mediaId: String): Result<Triple<String, Long, String>> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Not logged in"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val encoded = URLEncoder.encode(mediaId, "UTF-8")
            val conn = (URL("$base/api/chat/media/$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 20000
                applyAuthHeader(this)
            }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            val root = JSONObject(body)
            Triple(
                root.optString("mediaType"),
                root.optLong("durationMs", 0L),
                root.optString("encryptedPayload")
            )
        }
    }

    suspend fun ackDeleteChatMedia(mediaId: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Not logged in"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val encoded = URLEncoder.encode(mediaId, "UTF-8")
            val conn = (URL("$base/api/chat/media/$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = 8000
                readTimeout = 10000
                applyAuthHeader(this)
            }
            val code = conn.responseCode
            readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            Unit
        }
    }

    suspend fun ackChatDelivered(fromUsername: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Not logged in"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/chat/delivered").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                applyAuthHeader(this)
            }
            val payload = JSONObject().apply {
                if (!fromUsername.isNullOrBlank()) put("fromUsername", fromUsername.trim())
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            Unit
        }
    }

    suspend fun deleteChatMessage(messageId: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Not logged in"))
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val encoded = URLEncoder.encode(messageId, "UTF-8")
            val conn = (URL("$base/api/chat/message/$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = 8000
                readTimeout = 10000
                applyAuthHeader(this)
            }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) handleHttpUnauthorized()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
        }
    }

    suspend fun registerWithCredentials(username: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        val cleanPass = password.trim()
        if (cleanUser.length < 3) {
            return@withContext Result.failure(IllegalArgumentException("Username must be at least 3 characters."))
        }
        if (cleanPass.length < MIN_NEW_PASSWORD_LENGTH) {
            return@withContext Result.failure(IllegalArgumentException("Password must be at least $MIN_NEW_PASSWORD_LENGTH characters."))
        }
        if (serverUrl.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Server URL is not configured."))
        }
        runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/auth/register").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val payload = JSONObject().apply {
                put("username", cleanUser)
                put("password", cleanPass)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "Could not create account." })
            }
            val session = parseAuthSession(body, fallbackUsername = cleanUser)
            if (session.isExpired()) {
                error("Server did not issue a valid expiring session token. Please update the backend.")
            }
            val previousUsername = loggedInUsername
            val shouldReset = shouldResetSyncPositionOnLogin(previousUsername, session.username)
            sessionId++
            // Persist the encrypted token & encrypted is_admin flag FIRST; if Keystore/storage fails,
            // register MUST fail cleanly rather than succeeding without a token!
            persistSessionAtomically(
                storeToken = {
                    SecureCredentialStore.putSecret(authPrefs, "auth_token", session.token).getOrElse {
                        return@persistSessionAtomically Result.failure(it)
                    }
                    SecureCredentialStore.putSecret(authPrefs, "is_admin_sec", if (session.isAdmin) "1" else "0")
                },
                commitMetadata = {
                    authPrefs.edit()
                        .putBoolean("is_logged_in", true)
                        .putString("username", session.username)
                        .remove("is_admin")
                        .putLong("auth_token_expires_at_ms", session.expiresAtMs)
                        .putLong("auth_token_max_expires_at_ms", session.maxExpiresAtMs)
                        .commit()
                }
            ).getOrElse { err ->
                error("Could not securely store session token: ${err.message ?: "Keystore error"}")
            }
            // Same user re-authenticating after token expiry MUST keep sync base & dirty flag intact!
            if (shouldReset) {
                resetSyncPosition()
            }
            session.username
        }
    }

    private var lastRevision: Long
        get() = prefs.getLong("last_revision", 0L)
        set(value) = prefs.edit().putLong("last_revision", value).apply()

    private var isDirty: Boolean
        get() = prefs.getBoolean("is_dirty", false)
        set(value) = prefs.edit().putBoolean("is_dirty", value).apply()

    /** Ids of everything the server and this device had in common at the last successful sync, for the signed-in account. */
    private var syncedIds: Map<String, Set<String>>? = null

    /** Cash count values (date -> amount) both sides had at the last successful sync. */
    private var syncedCashValues: Map<String, String>? = null

    /** Full baseline state from the last successful sync, enabling true 3-way value merge for all records, settings & lockedDates. */
    private var syncedBaseState: HisaabState? = null

    /** Repository version at the last successful sync; -1 until the first one in this process. */
    private var syncedVersion = -1L

    /** Bumped whenever the signed-in account changes, so a sync that started under an earlier account is discarded. */
    @Volatile private var sessionId = 0L

    /** Forgets the sync position of whichever account was signed in before. */
    private fun resetSyncPosition() {
        lastRevision = 0L
        isDirty = false
        syncedIds = null
        syncedCashValues = null
        syncedBaseState = null
        syncedVersion = -1L
        prefs.edit().remove("synced_base_state").remove("synced_cash_values").apply()
        sessionId++
    }

    fun markDirty() {
        if (shouldRecordDirty(isLoggedIn)) {
            isDirty = true
        }
    }

    fun hasUnsyncedChanges(repository: HisaabRepository): Boolean =
        isDirty || (syncedVersion >= 0 && repository.version != syncedVersion)

    /** Best-effort sync for the background loop. Returns true when the server answered, false when it could not be reached. */
    suspend fun syncNow(repository: HisaabRepository): Boolean {
        if (!isEnabled) return false
        return syncMutex.withLock {
            try {
                performSyncLocked(repository, failOnError = false).reachedServer
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
        }
    }

    /**
     * Triggered by the 1-tap Sync button or Safe Logout: guarantees a live roundtrip with MongoDB
     * and returns the confirmed MongoDB revision (or a clear error if unreachable).
     */
    suspend fun manualSyncToMongo(repository: HisaabRepository): Result<Long> {
        if (!isEnabled) {
            return Result.failure(IllegalStateException("بیک اینڈ سنک کنفیگر نہیں ہے یا سیشن ختم ہو چکا ہے"))
        }
        return syncMutex.withLock {
            try {
                Result.success(performSyncLocked(repository, failOnError = true).revision)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private sealed class PassResult {
        data class Done(val revision: Long, val reachedServer: Boolean = true) : PassResult()
        data object Retry : PassResult()
    }

    private suspend fun performSyncLocked(repository: HisaabRepository, failOnError: Boolean): PassResult.Done = withContext(Dispatchers.IO) {
        val session = sessionId
        repeat(MAX_SYNC_PASSES) {
            if (session != sessionId) {
                lastRevision = 0L
                if (failOnError) error(SESSION_CHANGED_MESSAGE)
                return@withContext PassResult.Done(lastRevision, reachedServer = false)
            }
            when (val pass = syncPass(repository, failOnError, session)) {
                is PassResult.Done -> return@withContext pass
                PassResult.Retry -> Unit
            }
        }
        if (failOnError && (isDirty || (syncedVersion >= 0 && repository.version != syncedVersion))) {
            error("سرور پر مسلسل تبدیلیاں ہو رہی ہیں — دوبارہ سنک کریں")
        }
        PassResult.Done(lastRevision)
    }

    /**
     * One pull/push cycle from a fresh [HisaabRepository.snapshot].
     * INVARIANT: `lastRevision` is NEVER updated to a server revision unless that revision's state
     * was actually merged and applied via `repository.applyRemote(...)` (or saved cleanly via `executePush`).
     */
    private suspend fun syncPass(repository: HisaabRepository, failOnError: Boolean, session: Long): PassResult {
        refreshTokenIfNeeded()
        val snap = repository.snapshot()
        val currentLocal = snap.state
        val dirty = isDirty || (syncedVersion >= 0 && snap.version != syncedVersion)
        val base = baseline(repository)
        val baseCashValues = baselineCashValues()
        val baseState = baselineState(currentLocal.settings)

        fun sessionChanged() = session != sessionId

        // First-time sync before we know server revision
        if (lastRevision == 0L) {
            val pull = executePull(currentLocal.settings)
            if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
            when (pull) {
                is PullOutcome.Loaded -> {
                    if (!hasAnyRecords(currentLocal)) {
                        if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
                        if (!repository.applyRemote(snap.version, pull.state)) return PassResult.Retry
                        markSynced(repository, pull.state, pull.revision, snap.version, session)
                        return PassResult.Done(pull.revision)
                    }
                    val mergeReport = mergeStatesWithReport(
                        server = pull.state,
                        local = currentLocal,
                        base = base,
                        baseCashValues = baseCashValues,
                        baseState = baseState,
                        preferServerOnUnbasedConflict = !dirty
                    )
                    val merged = mergeReport.mergedState
                    if (mergeReport.allNotices.isNotEmpty()) onSyncNotices?.invoke(mergeReport.allNotices)
                    if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
                    if (!repository.applyRemote(snap.version, merged)) return PassResult.Retry
                    when (val push = executePush(merged, pull.revision)) {
                        is PushOutcome.Saved -> {
                            markSynced(repository, merged, push.revision, snap.version, session)
                            return PassResult.Done(push.revision)
                        }
                        is PushOutcome.Conflict -> {
                            // Never advance lastRevision to push.serverRevision without merging & applying its state!
                            lastRevision = resolveRevisionAfterConflict(
                                currentRevision = lastRevision,
                                serverRevision = push.serverRevision,
                                serverStateMergedAndApplied = false
                            )
                            return PassResult.Retry
                        }
                        is PushOutcome.Error -> {
                            if (failOnError) error(push.message)
                            return PassResult.Done(lastRevision, reachedServer = false)
                        }
                        is PushOutcome.GzipRejected -> {
                            if (failOnError) error("HTTP ${push.code}")
                            return PassResult.Done(lastRevision, reachedServer = false)
                        }
                    }
                }
                PullOutcome.Empty -> {
                    if (hasAnyRecords(currentLocal) || dirty || failOnError) {
                        val push = executePush(currentLocal, 0L)
                        if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
                        when (push) {
                            is PushOutcome.Saved -> {
                                markSynced(repository, currentLocal, push.revision, snap.version, session)
                                return PassResult.Done(push.revision)
                            }
                            is PushOutcome.Error -> if (failOnError) error(push.message)
                            is PushOutcome.GzipRejected -> if (failOnError) error("HTTP ${push.code}")
                            is PushOutcome.Conflict -> {
                                // Do NOT save push.serverRevision — its state hasn't been pulled/merged/applied yet!
                                lastRevision = resolveRevisionAfterConflict(
                                    currentRevision = lastRevision,
                                    serverRevision = push.serverRevision,
                                    serverStateMergedAndApplied = false
                                )
                                return PassResult.Retry
                            }
                        }
                    }
                    return PassResult.Done(lastRevision)
                }
                is PullOutcome.Error -> {
                    if (failOnError) error(pull.message)
                    return PassResult.Done(lastRevision, reachedServer = false)
                }
            }
        }

        // Normal cycle when we already have a baseline revision
        if (dirty) {
            val push = executePush(currentLocal, lastRevision)
            if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
            when (push) {
                is PushOutcome.Saved -> {
                    markSynced(repository, currentLocal, push.revision, snap.version, session)
                    return PassResult.Done(push.revision)
                }
                is PushOutcome.Conflict -> {
                    val serverState = push.serverState
                    if (serverState != null) {
                        val mergeReport = mergeStatesWithReport(
                            server = serverState,
                            local = currentLocal,
                            base = base,
                            baseCashValues = baseCashValues,
                            baseState = baseState
                        )
                        val merged = mergeReport.mergedState
                        if (mergeReport.allNotices.isNotEmpty()) onSyncNotices?.invoke(mergeReport.allNotices)
                        if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
                        if (!repository.applyRemote(snap.version, merged)) return PassResult.Retry
                        // serverState at push.serverRevision IS now merged and applied locally
                        lastRevision = resolveRevisionAfterConflict(
                            currentRevision = lastRevision,
                            serverRevision = push.serverRevision,
                            serverStateMergedAndApplied = true
                        )
                        when (val retry = executePush(merged, push.serverRevision)) {
                            is PushOutcome.Saved -> {
                                markSynced(repository, merged, retry.revision, snap.version, session)
                                return PassResult.Done(retry.revision)
                            }
                            is PushOutcome.Error -> {
                                if (failOnError) error(retry.message)
                                return PassResult.Done(lastRevision, reachedServer = false)
                            }
                            is PushOutcome.GzipRejected -> {
                                if (failOnError) error("HTTP ${retry.code}")
                                return PassResult.Done(lastRevision, reachedServer = false)
                            }
                            is PushOutcome.Conflict -> {
                                // retry.serverRevision was NOT merged/applied; keep lastRevision as push.serverRevision & retry
                                lastRevision = resolveRevisionAfterConflict(
                                    currentRevision = lastRevision,
                                    serverRevision = retry.serverRevision,
                                    serverStateMergedAndApplied = false
                                )
                                return PassResult.Retry
                            }
                        }
                    } else {
                        // Server did not return serverState -> reset to 0L so next pass pulls & merges cleanly
                        lastRevision = 0L
                        return PassResult.Retry
                    }
                }
                is PushOutcome.Error -> {
                    if (failOnError) error(push.message)
                    return PassResult.Done(lastRevision, reachedServer = false)
                }
                is PushOutcome.GzipRejected -> {
                    if (failOnError) error("HTTP ${push.code}")
                    return PassResult.Done(lastRevision, reachedServer = false)
                }
            }
        } else {
            val pull = executePull(currentLocal.settings)
            if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
            when (pull) {
                is PullOutcome.Loaded -> {
                    if (pull.revision != lastRevision) {
                        if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
                        if (!repository.applyRemote(snap.version, pull.state)) return PassResult.Retry
                        markSynced(repository, pull.state, pull.revision, snap.version, session)
                    } else if (failOnError && hasAnyRecords(currentLocal)) {
                        val push = executePush(currentLocal, lastRevision)
                        if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
                        when (push) {
                            is PushOutcome.Saved -> {
                                markSynced(repository, currentLocal, push.revision, snap.version, session)
                                return PassResult.Done(push.revision)
                            }
                            is PushOutcome.Conflict -> {
                                val serverState = push.serverState
                                if (serverState == null) {
                                    // Never save unapplied push.serverRevision!
                                    lastRevision = resolveRevisionAfterConflict(
                                        currentRevision = lastRevision,
                                        serverRevision = push.serverRevision,
                                        serverStateMergedAndApplied = false
                                    )
                                    return PassResult.Retry
                                }
                                if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
                                if (!repository.applyRemote(snap.version, serverState)) return PassResult.Retry
                                markSynced(repository, serverState, push.serverRevision, snap.version, session)
                                return PassResult.Done(push.serverRevision)
                            }
                            is PushOutcome.Error -> error(push.message)
                            is PushOutcome.GzipRejected -> error("HTTP ${push.code}")
                        }
                    }
                    return PassResult.Done(lastRevision)
                }
                PullOutcome.Empty -> {
                    if (hasAnyRecords(currentLocal) || failOnError) {
                        val push = executePush(currentLocal, 0L)
                        if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
                        when (push) {
                            is PushOutcome.Saved -> {
                                markSynced(repository, currentLocal, push.revision, snap.version, session)
                                return PassResult.Done(push.revision)
                            }
                            is PushOutcome.Error -> if (failOnError) error(push.message)
                            is PushOutcome.GzipRejected -> if (failOnError) error("HTTP ${push.code}")
                            is PushOutcome.Conflict -> {
                                lastRevision = resolveRevisionAfterConflict(
                                    currentRevision = lastRevision,
                                    serverRevision = push.serverRevision,
                                    serverStateMergedAndApplied = false
                                )
                                return PassResult.Retry
                            }
                        }
                    }
                    return PassResult.Done(lastRevision)
                }
                is PullOutcome.Error -> {
                    if (failOnError) error(pull.message)
                    return PassResult.Done(lastRevision, reachedServer = false)
                }
            }
        }
    }

    private suspend fun markSynced(repository: HisaabRepository, synced: HisaabState, revision: Long, syncedAtVersion: Long, session: Long) {
        if (session != sessionId) return
        val ids = idsOf(synced)
        val cashSnapshot = LinkedHashMap(synced.cashCounts)
        lastRevision = revision
        syncedVersion = syncedAtVersion
        isDirty = repository.version != syncedAtVersion
        syncedIds = ids
        syncedCashValues = cashSnapshot
        syncedBaseState = synced
        val cashJson = JSONObject().apply {
            cashSnapshot.forEach { (d, amt) -> put(d, amt) }
        }.toString()
        val baseStateJson = BackupManager.exportToDesktopV4Json(synced, UrduUtils.todayIso())
        prefs.edit()
            .putString("synced_ids_user", loggedInUsername)
            .putString("synced_cash_values", cashJson)
            .putString("synced_base_state", baseStateJson)
            .apply()
        repository.saveSyncedIds(ids)
    }

    private suspend fun baseline(repository: HisaabRepository): Map<String, Set<String>> {
        syncedIds?.let { return it }
        val loaded = if (prefs.getString("synced_ids_user", "") == loggedInUsername) repository.loadSyncedIds() else emptyMap()
        syncedIds = loaded
        return loaded
    }

    private fun baselineCashValues(): Map<String, String> {
        syncedCashValues?.let { return it }
        val loaded = if (prefs.getString("synced_ids_user", "") == loggedInUsername) {
            val raw = prefs.getString("synced_cash_values", "").orEmpty()
            if (raw.isBlank()) {
                emptyMap()
            } else {
                runCatchingNonFatal {
                    val obj = JSONObject(raw)
                    val map = LinkedHashMap<String, String>()
                    obj.keys().forEach { k -> map[k] = obj.optString(k, "") }
                    map
                }.getOrDefault(emptyMap())
            }
        } else {
            emptyMap()
        }
        syncedCashValues = loaded
        return loaded
    }

    private fun baselineState(currentSettings: AppSettings): HisaabState? {
        syncedBaseState?.let { return it }
        if (prefs.getString("synced_ids_user", "") != loggedInUsername) return null
        val raw = prefs.getString("synced_base_state", "").orEmpty()
        if (raw.isBlank()) return null
        val loaded = runCatching {
            BackupManager.parseDesktopV4Json(raw, currentSettings).first
        }.getOrNull()
        syncedBaseState = loaded
        return loaded
    }

    private fun hasAnyRecords(s: HisaabState): Boolean =
        s.parties.isNotEmpty() ||
            s.registerEntries.isNotEmpty() ||
            s.journalEntries.isNotEmpty() ||
            s.cashCounts.isNotEmpty() ||
            s.khataAccounts.isNotEmpty() ||
            s.khataEntries.isNotEmpty() ||
            hasCustomSettings(s.settings)

    private fun hasCustomSettings(settings: AppSettings): Boolean =
        settings.title.trim().let { it.isNotEmpty() && it != "Hisaab Register" } ||
            settings.lockedDates.isNotEmpty() ||
            settings.auditRate.isNotBlank() ||
            (settings.auditFee.isNotBlank() && settings.auditFee != "10")

    private var gzipDisabled: Boolean
        get() = prefs.getBoolean("gzip_disabled", false)
        set(value) = prefs.edit().putBoolean("gzip_disabled", value).apply()

    private sealed class PullOutcome {
        data class Loaded(val revision: Long, val state: HisaabState) : PullOutcome()
        data object Empty : PullOutcome()
        data class Error(val message: String) : PullOutcome()
    }

    private sealed class PushOutcome {
        data class Saved(val revision: Long) : PushOutcome()
        data class Conflict(val serverRevision: Long, val serverState: HisaabState?) : PushOutcome()
        data class GzipRejected(val code: Int) : PushOutcome()
        data class Error(val message: String) : PushOutcome()
    }

    private fun normalizeBaseUrl(raw: String): String = validateAndNormalizeBaseUrl(raw)

    private fun executePull(currentSettings: AppSettings): PullOutcome {
        return runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/state").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 15000
                applyAuthHeader(this)
            }
            try {
                val code = conn.responseCode
                val body = readResponseBody(conn)
                if (code == 401) {
                    handleHttpUnauthorized()
                    return PullOutcome.Error("Session expired. Please sign in again.")
                }
                if (code !in 200..299) return PullOutcome.Error("HTTP $code")
                val root = JSONObject(body)
                if (root.optString("status") == "empty") return PullOutcome.Empty
                val rev = root.optLong("revision", 0L)
                val stateObj = root.optJSONObject("state") ?: return PullOutcome.Empty
                val (parsedState, _) = BackupManager.parseDesktopV4Json(stateObj.toString(), currentSettings)
                PullOutcome.Loaded(revision = rev, state = parsedState)
            } finally {
                runCatchingNonFatal { conn.disconnect() }
            }
        }.getOrElse {
            PullOutcome.Error(it.message ?: "Network error")
        }
    }

    private fun executePush(state: HisaabState, expectedRevision: Long): PushOutcome {
        val stateJson = JSONObject(BackupManager.exportToDesktopV4Json(state, UrduUtils.todayIso()))
        val payloadBytes = JSONObject().apply {
            put("revision", expectedRevision)
            put("force", false)
            put("state", stateJson)
        }.toString().toByteArray(Charsets.UTF_8)
        val wantGzip = !gzipDisabled && payloadBytes.size >= GZIP_THRESHOLD_BYTES
        val firstAttempt = executePushOnce(state.settings, payloadBytes, expectedRevision, useGzip = wantGzip)
        if (wantGzip && firstAttempt is PushOutcome.GzipRejected) {
            gzipDisabled = true
            return executePushOnce(state.settings, payloadBytes, expectedRevision, useGzip = false)
        }
        return if (firstAttempt is PushOutcome.GzipRejected) {
            PushOutcome.Error("HTTP ${firstAttempt.code}")
        } else {
            firstAttempt
        }
    }

    private fun executePushOnce(
        settings: AppSettings,
        payloadBytes: ByteArray,
        expectedRevision: Long,
        useGzip: Boolean
    ): PushOutcome {
        return runCatchingNonFatal {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/save").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                if (useGzip) setRequestProperty("Content-Encoding", "gzip")
                applyAuthHeader(this)
            }
            val code: Int
            val body: String
            try {
                val wireBytes = if (useGzip) gzipPayload(payloadBytes) else payloadBytes
                conn.outputStream.use { it.write(wireBytes) }
                code = conn.responseCode
                body = readResponseBody(conn)
            } finally {
                runCatchingNonFatal { conn.disconnect() }
            }
            if (code == 401) {
                handleHttpUnauthorized()
                return PushOutcome.Error("Session expired. Please sign in again.")
            }
            if (useGzip && shouldFallbackFromGzip(code)) {
                return PushOutcome.GzipRejected(code)
            }
            if (code == 409) {
                val root = JSONObject(body)
                val serverRev = root.optLong("serverRevision", 0L)
                val serverStateObj = root.optJSONObject("serverState")
                val parsedServer = serverStateObj?.let {
                    runCatchingNonFatal { BackupManager.parseDesktopV4Json(it.toString(), settings).first }.getOrNull()
                }
                return PushOutcome.Conflict(serverRevision = serverRev, serverState = parsedServer)
            }
            if (code !in 200..299) return PushOutcome.Error("HTTP $code")
            val root = JSONObject(body)
            val nextRev = root.optLong("revision", expectedRevision + 1)
            PushOutcome.Saved(nextRev)
        }.getOrElse {
            PushOutcome.Error(it.message ?: "Network error")
        }
    }

    /**
     * Reads an HTTP response body with a strict upper bound ([MAX_RESPONSE_BYTES]) to prevent OOM
     * from oversized/malformed responses, and always disconnects the underlying [HttpURLConnection].
     */
    private fun readResponseBody(conn: HttpURLConnection): String {
        return try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            if (stream == null) return ""
            stream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_RESPONSE_BYTES) {
                        throw IllegalStateException("Server response exceeded maximum allowed size")
                    }
                    out.write(buf, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            }
        } finally {
            runCatchingNonFatal { conn.disconnect() }
        }
    }

    /** Coroutine-safe equivalent of [runCatching] that never swallows [CancellationException]. */
    private inline fun <T> runCatchingNonFatal(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        Result.failure(t)
    }

    companion object {
        private const val MAX_RESPONSE_BYTES = 16 * 1024 * 1024 // 16 MB safety ceiling
        private const val MAX_SYNC_PASSES = 3
        private const val SESSION_CHANGED_MESSAGE = "لاگ اِن سیشن بدل گیا — دوبارہ سنک دبائیں"
        private const val PARTIES = "parties"
        private const val REGISTER = "register"
        private const val JOURNAL = "journal"
        private const val CASH = "cash"
        private const val KHATA_ACCOUNTS = "khataAccounts"
        private const val KHATA_ENTRIES = "khataEntries"

        /**
         * While a user is still logged in (e.g., token expired), re-login MUST use the same username.
         * Switching to a different account requires safe logout first so local data is never merged across accounts.
         */
        internal fun validateLoginUsername(
            currentlyLoggedIn: Boolean,
            currentUsername: String,
            requestedUsername: String
        ): Result<Unit> {
            val curr = currentUsername.trim()
            val req = requestedUsername.trim()
            if (currentlyLoggedIn && curr.isNotEmpty() && !curr.equals(req, ignoreCase = true)) {
                return Result.failure(
                    IllegalStateException("Signed in as \"$curr\". Log out safely before switching accounts so local data is never merged into another account.")
                )
            }
            return Result.success(Unit)
        }

        /**
         * Dirty edits MUST always be recorded whenever a user is logged in,
         * even if their Bearer token is missing or expired.
         */
        internal fun shouldRecordDirty(isLoggedIn: Boolean): Boolean = isLoggedIn

        /**
         * Pure rule for re-login: when the SAME user signs back in after a missing/expired token,
         * do NOT reset sync position, sync base, or dirty flag so unsynced changes are preserved.
         */
        internal fun shouldResetSyncPositionOnLogin(previousUsername: String, newUsername: String): Boolean {
            val prev = previousUsername.trim()
            val next = newUsername.trim()
            if (prev.isEmpty()) return true
            return !prev.equals(next, ignoreCase = true)
        }

        /**
         * Parses server login/register JSON into a [ParsedAuthSession].
         * Security invariant: `isAdmin` is taken strictly from the server's explicit boolean `isAdmin` field
         * (never inferred from username == "admin").
         */
        internal fun parseAuthSession(
            body: String,
            fallbackUsername: String,
            nowMs: Long = System.currentTimeMillis()
        ): ParsedAuthSession {
            val root = runCatching { JSONObject(body) }.getOrNull()
            val confirmedUser = root?.optString("username")
                ?.takeIf { it.isNotBlank() }
                ?: fallbackUsername
            val serverAdmin = root?.optBoolean("isAdmin", false) ?: false
            val token = root?.optString("token")?.takeIf { it.isNotBlank() }
                ?: root?.optString("accessToken")?.takeIf { it.isNotBlank() }
                ?: ""
            val expiresAtMs = parseExpiryMs(root, nowMs)
            val maxExpiresAtMs = parseMaxExpiryMs(root)
            return ParsedAuthSession(
                username = confirmedUser,
                isAdmin = serverAdmin,
                token = token,
                expiresAtMs = expiresAtMs,
                maxExpiresAtMs = maxExpiresAtMs
            )
        }

        private fun parseMaxExpiryMs(root: JSONObject?): Long {
            if (root == null) return 0L
            val raw = root.optLong("maxExpiresAt", 0L)
            if (raw > 0L) return if (raw < 10_000_000_000L) raw * 1000L else raw
            return 0L
        }

        internal const val TOKEN_REFRESH_WINDOW_MS = 4L * 60L * 60L * 1000L // refresh within 4h of expiry
        internal const val GZIP_THRESHOLD_BYTES = 8 * 1024 // compress /api/save payloads >= 8 KB
        internal const val MIN_NEW_PASSWORD_LENGTH = 6

        /** True when a gzipped push receives a rejection status and should retry with plain JSON. */
        internal fun shouldFallbackFromGzip(httpCode: Int): Boolean =
            httpCode == 400 || httpCode == 415 || httpCode == 501

        /** Guards token refresh against logout or account switch races while refresh is in flight. */
        internal fun shouldCommitRefresh(
            capturedSessionGen: Long,
            currentSessionGen: Long,
            isStillLoggedIn: Boolean
        ): Boolean = isStillLoggedIn && capturedSessionGen == currentSessionGen

        /** True when token is nearing sliding expiry but still within hard max lifetime. */
        internal fun shouldRefreshToken(
            nowMs: Long,
            expiresAtMs: Long,
            maxExpiresAtMs: Long,
            refreshWindowMs: Long = TOKEN_REFRESH_WINDOW_MS
        ): Boolean {
            if (expiresAtMs <= 0L) return false
            if (nowMs >= expiresAtMs) return false
            if (maxExpiresAtMs > 0L && nowMs >= maxExpiresAtMs) return false
            val remainingMs = expiresAtMs - nowMs
            // Avoid refreshing if sliding expiry is already capped at maxExpiresAtMs
            if (maxExpiresAtMs > 0L && expiresAtMs >= maxExpiresAtMs) return false
            return remainingMs <= refreshWindowMs
        }

        internal fun gzipPayload(rawBytes: ByteArray): ByteArray {
            val out = ByteArrayOutputStream(rawBytes.size / 2)
            GZIPOutputStream(out).use { it.write(rawBytes) }
            return out.toByteArray()
        }

        private fun parseExpiryMs(root: JSONObject?, nowMs: Long): Long {
            if (root == null) return 0L
            val rawExpLong = root.optLong("expiresAtMs", 0L)
            if (rawExpLong > 0L) return rawExpLong
            val rawExpNum = root.optLong("expiresAt", 0L)
            if (rawExpNum > 0L) return if (rawExpNum < 10_000_000_000L) rawExpNum * 1000L else rawExpNum
            val rawExpIso = root.optString("expiresAt", "").trim()
            if (rawExpIso.isNotEmpty()) {
                runCatching { Instant.parse(rawExpIso).toEpochMilli() }.getOrNull()?.let { return it }
            }
            val expiresInSec = root.optLong("expiresIn", 0L)
            if (expiresInSec > 0L) return nowMs + expiresInSec * 1000L
            return 0L
        }

        /**
         * Pure revision guard used by [syncPass]: never advances [currentRevision] to [serverRevision]
         * unless the server's state for [serverRevision] was actually merged and applied locally.
         */
        internal fun resolveRevisionAfterConflict(
            currentRevision: Long,
            serverRevision: Long,
            serverStateMergedAndApplied: Boolean
        ): Long = if (serverStateMergedAndApplied) serverRevision else currentRevision

        /** Ids of everything in [state], keyed by collection; saved as the common base for the next merge. */
        internal fun idsOf(state: HisaabState): Map<String, Set<String>> = mapOf(
            PARTIES to state.parties.mapTo(mutableSetOf()) { it.name },
            REGISTER to state.registerEntries.mapTo(mutableSetOf()) { it.id },
            JOURNAL to state.journalEntries.mapTo(mutableSetOf()) { it.id },
            CASH to state.cashCounts.keys.toSet(),
            KHATA_ACCOUNTS to state.khataAccounts.mapTo(mutableSetOf()) { it.id },
            KHATA_ENTRIES to state.khataEntries.mapTo(mutableSetOf()) { it.id }
        )

        /**
         * Full 3-way value merge of [server] and [local] state against [base] / [baseState]:
         * - Records deleted on either side since base stay deleted.
         * - Records added on either side are kept.
         * - Records edited on server while local still matches base keep server's update!
         * - Records edited on local while server still matches base keep local's update!
         * - Same 3-way value merge applies to `parties`, `registerEntries`, `journalEntries`, `cashCounts`,
         *   `khataAccounts`, `khataEntries`, `settings` (`title`, `auditRate`, `auditFee`), and `lockedDates`.
         */
        internal fun mergeStates(
            server: HisaabState,
            local: HisaabState,
            base: Map<String, Set<String>>,
            baseCashValues: Map<String, String> = emptyMap(),
            baseState: HisaabState? = null,
            preferServerOnUnbasedConflict: Boolean = false
        ): HisaabState = mergeStatesWithReport(
            server = server,
            local = local,
            base = base,
            baseCashValues = baseCashValues,
            baseState = baseState,
            preferServerOnUnbasedConflict = preferServerOnUnbasedConflict
        ).mergedState

        /**
         * Full 3-way merge that NEVER silently drops orphaned entries and produces a visible
         * [SyncMergeReport] listing any edit conflicts or orphaned records moved to recovery views.
         */
        internal fun mergeStatesWithReport(
            server: HisaabState,
            local: HisaabState,
            base: Map<String, Set<String>>,
            baseCashValues: Map<String, String> = emptyMap(),
            baseState: HisaabState? = null,
            preferServerOnUnbasedConflict: Boolean = false
        ): SyncMergeReport {
            val conflicts = mutableListOf<String>()
            val orphans = mutableListOf<String>()

            val basePartyIds = base[PARTIES].orEmpty() + baseState?.parties.orEmpty().map { it.name }
            val basePartiesByKey = baseState?.parties.orEmpty().associateBy { it.name }
            val mergedParties = mergeByKey3Way(
                server = server.parties,
                local = local.parties,
                baseIds = basePartyIds,
                baseByKey = basePartiesByKey,
                key = { it.name },
                canonical = { it.copy(position = 0) },
                preferServerOnUnbasedConflict = preferServerOnUnbasedConflict,
                onConflict = { k -> conflicts.add("پارٹی «$k» دو ڈیوائسز پر بیک وقت تبدیل ہوئی — مقامی تبدیلی رکھی گئی") }
            ).mapIndexed { idx, p -> p.copy(position = idx) }

            val baseRegIds = base[REGISTER].orEmpty() + baseState?.registerEntries.orEmpty().map { it.id }
            val baseRegByKey = baseState?.registerEntries.orEmpty().associateBy { it.id }
            val mergedReg = mergeByKey3Way(
                server = server.registerEntries,
                local = local.registerEntries,
                baseIds = baseRegIds,
                baseByKey = baseRegByKey,
                key = { it.id },
                canonical = { it.copy(position = 0) },
                preferServerOnUnbasedConflict = preferServerOnUnbasedConflict,
                onConflict = { k -> conflicts.add("رجسٹر اندراج ($k) دو ڈیوائسز پر تبدیل ہوا — مقامی ورژن رکھا گیا") }
            ).mapIndexed { idx, r -> r.copy(position = idx) }

            val mergedPartyNames = mergedParties.map { it.name }.toSet()
            val orphanRegCount = mergedReg.count { it.branch.isNotBlank() && it.branch !in mergedPartyNames }
            if (orphanRegCount > 0) {
                orphans.add("پارٹی تبدیل/حذف ہونے کی وجہ سے $orphanRegCount رجسٹر اندراجات «بغیر پارٹی» سیکشن میں محفوظ ہیں")
            }

            val baseJournalIds = base[JOURNAL].orEmpty() + baseState?.journalEntries.orEmpty().map { it.id }
            val baseJournalByKey = baseState?.journalEntries.orEmpty().associateBy { it.id }
            val mergedJournal = mergeByKey3Way(
                server = server.journalEntries,
                local = local.journalEntries,
                baseIds = baseJournalIds,
                baseByKey = baseJournalByKey,
                key = { it.id },
                canonical = { it.copy(position = 0) },
                preferServerOnUnbasedConflict = preferServerOnUnbasedConflict,
                onConflict = { k -> conflicts.add("روزنامچہ اندراج ($k) دو ڈیوائسز پر تبدیل ہوا — مقامی ورژن رکھا گیا") }
            ).mapIndexed { idx, j -> j.copy(position = idx) }

            val effectiveBaseCash = LinkedHashMap<String, String>().apply {
                baseState?.cashCounts?.let { putAll(it) }
                putAll(baseCashValues)
            }
            val baseCash = base[CASH].orEmpty() + effectiveBaseCash.keys
            val mergedCash = LinkedHashMap<String, String>()
            val allCashDates = LinkedHashSet<String>().apply {
                addAll(server.cashCounts.keys)
                addAll(local.cashCounts.keys)
            }
            allCashDates.forEach { d ->
                val srvAmt = server.cashCounts[d]
                val locAmt = local.cashCounts[d]
                val baseAmt = effectiveBaseCash[d]
                val resolved: String? = when {
                    srvAmt != null && locAmt != null -> {
                        val srvNorm = UrduUtils.normalizeNumericInput(srvAmt)
                        val locNorm = UrduUtils.normalizeNumericInput(locAmt)
                        val baseNorm = baseAmt?.let { UrduUtils.normalizeNumericInput(it) }
                        when {
                            srvNorm == locNorm -> srvAmt
                            baseNorm != null && locNorm == baseNorm && srvNorm != baseNorm -> srvAmt
                            baseNorm != null && srvNorm == baseNorm && locNorm != baseNorm -> locAmt
                            baseNorm == null && preferServerOnUnbasedConflict -> srvAmt
                            else -> {
                                if (baseNorm != null) {
                                    conflicts.add("تاریخ $d کا کیش کاؤنٹ دو ڈیوائسز پر تبدیل ہوا — مقامی رقم رکھی گئی")
                                }
                                locAmt
                            }
                        }
                    }
                    srvAmt != null -> if (d !in baseCash) srvAmt else null
                    locAmt != null -> if (d !in baseCash) locAmt else null
                    else -> null
                }
                if (!resolved.isNullOrBlank()) {
                    mergedCash[d] = resolved
                }
            }

            // 3-way merge for KhataAccounts (value merge + code-collision safety)
            val baseAccounts = base[KHATA_ACCOUNTS].orEmpty() + baseState?.khataAccounts.orEmpty().map { it.id }
            val baseAccountsByKey = baseState?.khataAccounts.orEmpty().associateBy { it.id }
            val mergedAccountsRaw = mergeByKey3Way(
                server = server.khataAccounts,
                local = local.khataAccounts,
                baseIds = baseAccounts,
                baseByKey = baseAccountsByKey,
                key = { it.id },
                canonical = { it.copy(position = 0) },
                preferServerOnUnbasedConflict = preferServerOnUnbasedConflict,
                onConflict = { k -> conflicts.add("کھاتہ اکاؤنٹ ($k) دو ڈیوائسز پر تبدیل ہوا — مقامی ورژن رکھا گیا") }
            )
            val khataMap = LinkedHashMap<String, KhataAccount>()
            val codeOwners = HashMap<String, String>()
            val assignedCodes = HashMap<String, String>()
            val serverAccountIds = server.khataAccounts.mapTo(mutableSetOf()) { it.id }
            // Prioritize already-synced accounts (in base, then on server) so newly-created local/unsynced
            // accounts never steal an existing synced account's code on collision.
            val prioritizedAccounts = mergedAccountsRaw.sortedBy { acc ->
                when {
                    acc.id in baseAccounts -> 0
                    acc.id in serverAccountIds -> 1
                    else -> 2
                }
            }
            prioritizedAccounts.forEach { acc ->
                val normCode = UrduUtils.normalizeDigits(acc.code).trim().uppercase()
                val existingOwner = if (normCode.isNotEmpty()) codeOwners[normCode] else null
                val collides = normCode.isEmpty() || (existingOwner != null && existingOwner != acc.id)
                val safeCode = if (!collides) normCode else UrduUtils.nextKhataCode(codeOwners.keys.toList())
                if (normCode.isNotEmpty() && collides) {
                    conflicts.add("کھاتہ «${acc.name}» کا کوڈ $normCode پہلے سے استعمال میں تھا — نیا کوڈ $safeCode تفویض کیا گیا")
                }
                assignedCodes[acc.id] = safeCode
                codeOwners[safeCode] = acc.id
            }
            mergedAccountsRaw.forEach { acc ->
                khataMap[acc.id] = acc.copy(code = assignedCodes[acc.id] ?: acc.code)
            }

            val baseKhataEntryIds = base[KHATA_ENTRIES].orEmpty() + baseState?.khataEntries.orEmpty().map { it.id }
            val baseKhataEntriesByKey = baseState?.khataEntries.orEmpty().associateBy { it.id }
            val rawMergedKhataEntries = mergeByKey3Way(
                server = server.khataEntries,
                local = local.khataEntries,
                baseIds = baseKhataEntryIds,
                baseByKey = baseKhataEntriesByKey,
                key = { it.id },
                canonical = { it.copy(position = 0) },
                preferServerOnUnbasedConflict = preferServerOnUnbasedConflict,
                onConflict = { k -> conflicts.add("کھاتہ اندراج ($k) دو ڈیوائسز پر تبدیل ہوا — مقامی ورژن رکھا گیا") }
            )

            // NEVER silently drop orphaned Khata entries whose parent account was deleted on another device!
            // Keep orphans separated per original account and preserve their original name and currency.
            val orphanEntries = rawMergedKhataEntries.filter { it.khataId !in khataMap.keys }
            val orphanTargetIds = HashMap<String, String>()
            if (orphanEntries.isNotEmpty()) {
                val localAccById = local.khataAccounts.associateBy { it.id }
                val serverAccById = server.khataAccounts.associateBy { it.id }
                val trashAccById = (server.khataAccountTrash + local.khataAccountTrash).associateBy { it.id }
                val groupedOrphans = orphanEntries.groupBy { it.khataId }
                var orphanSeq = 1
                groupedOrphans.forEach { (origKhataId, entriesForAccount) ->
                    val recoveryId = when {
                        origKhataId.isBlank() -> ORPHAN_KHATA_ID
                        origKhataId.startsWith("${ORPHAN_KHATA_ID}_") -> origKhataId
                        else -> "${ORPHAN_KHATA_ID}_$origKhataId"
                    }
                    orphanTargetIds[origKhataId] = recoveryId
                    if (recoveryId !in khataMap) {
                        val origAcc = baseAccountsByKey[origKhataId]
                            ?: localAccById[origKhataId]
                            ?: serverAccById[origKhataId]
                        val origTrash = trashAccById[origKhataId]
                        val rawName = (origAcc?.name ?: origTrash?.name).orEmpty().trim()
                        val recoveredName = when {
                            rawName.isBlank() -> "بغیر کھاتہ (سنک ریکوری)"
                            rawName.contains("(سنک ریکوری)") -> rawName
                            else -> "$rawName (سنک ریکوری)"
                        }
                        val recoveredCurrency = (origAcc?.currency ?: origTrash?.currency)
                            .orEmpty()
                            .trim()
                            .lowercase()
                            .ifBlank { "pkr" }
                        val origCodeNorm = UrduUtils.normalizeDigits((origAcc?.code ?: origTrash?.code).orEmpty())
                            .trim()
                            .uppercase()
                        val safeOrphanCode = when {
                            origCodeNorm.isNotEmpty() && origCodeNorm !in codeOwners -> origCodeNorm
                            else -> {
                                var candidate = "ORPHAN-${orphanSeq.toString().padStart(3, '0')}"
                                while (candidate in codeOwners) {
                                    orphanSeq++
                                    candidate = "ORPHAN-${orphanSeq.toString().padStart(3, '0')}"
                                }
                                orphanSeq++
                                candidate
                            }
                        }
                        khataMap[recoveryId] = KhataAccount(
                            id = recoveryId,
                            position = khataMap.size,
                            code = safeOrphanCode,
                            name = recoveredName,
                            mobile = origAcc?.mobile ?: origTrash?.mobile.orEmpty(),
                            address = origAcc?.address ?: origTrash?.address.orEmpty(),
                            currency = recoveredCurrency,
                            openedDate = origAcc?.openedDate ?: origTrash?.openedDate.orEmpty(),
                            openedTime = origAcc?.openedTime ?: origTrash?.openedTime.orEmpty()
                        )
                        codeOwners[safeOrphanCode] = recoveryId
                    }
                    val targetAcc = khataMap[recoveryId]!!
                    orphans.add(
                        "دوسری ڈیوائس پر کھاتہ حذف ہونے کی وجہ سے ${entriesForAccount.size} اندراجات «${targetAcc.name}» (${targetAcc.currency.uppercase()}) میں محفوظ کر دیے گئے"
                    )
                }
            }
            val mergedKhatas = khataMap.values.mapIndexed { idx, k -> k.copy(position = idx) }
            val mergedKhataEntries = rawMergedKhataEntries.mapIndexed { idx, e ->
                val targetKhataId = if (e.khataId in khataMap.keys) e.khataId else (orphanTargetIds[e.khataId] ?: ORPHAN_KHATA_ID)
                e.copy(khataId = targetKhataId, position = idx)
            }

            // Merge permanent-delete tombstones across devices (max timestamp per id wins)
            val mergedKhataTrashTombstones = LinkedHashMap<String, Long>().apply {
                server.deletedKhataTrashIds.forEach { (id, ts) -> put(id, maxOf(this[id] ?: 0L, ts)) }
                local.deletedKhataTrashIds.forEach { (id, ts) -> put(id, maxOf(this[id] ?: 0L, ts)) }
            }
            val mergedAccountTrashTombstones = LinkedHashMap<String, Long>().apply {
                server.deletedKhataAccountTrashIds.forEach { (id, ts) -> put(id, maxOf(this[id] ?: 0L, ts)) }
                local.deletedKhataAccountTrashIds.forEach { (id, ts) -> put(id, maxOf(this[id] ?: 0L, ts)) }
            }

            // Sync recycle-bin items across devices (union by id, newest deletedAtMs wins),
            // excluding any item permanently deleted via a synced tombstone (>= item.deletedAtMs).
            val mergedKhataTrash = (server.khataTrash + local.khataTrash)
                .groupBy { it.id }
                .values
                .map { group -> group.maxBy { it.deletedAtMs } }
                .filter { item ->
                    val tombTs = mergedKhataTrashTombstones[item.id] ?: 0L
                    tombTs < item.deletedAtMs
                }
                .sortedByDescending { it.deletedAtMs }
            val mergedKhataAccountTrash = (server.khataAccountTrash + local.khataAccountTrash)
                .groupBy { it.id }
                .values
                .map { group -> group.maxBy { it.deletedAtMs } }
                .filter { item ->
                    val tombTs = mergedAccountTrashTombstones[item.id] ?: 0L
                    tombTs < item.deletedAtMs
                }
                .sortedByDescending { it.deletedAtMs }

            // 3-way merge for settings (title, auditRate, auditFee) & lockedDates
            val baseSettings = baseState?.settings
            val mergedTitle = resolveScalar3Way(
                server = server.settings.title,
                local = local.settings.title,
                base = baseSettings?.title,
                preferServerOnUnbasedConflict = preferServerOnUnbasedConflict,
                fallbackDefault = "Hisaab Register"
            )
            val mergedAuditRate = resolveScalar3Way(
                server = server.settings.auditRate,
                local = local.settings.auditRate,
                base = baseSettings?.auditRate,
                preferServerOnUnbasedConflict = preferServerOnUnbasedConflict,
                fallbackDefault = ""
            )
            val mergedAuditFee = resolveScalar3Way(
                server = server.settings.auditFee,
                local = local.settings.auditFee,
                base = baseSettings?.auditFee,
                preferServerOnUnbasedConflict = preferServerOnUnbasedConflict,
                fallbackDefault = "10"
            )
            val mergedProfilePhoto = resolveScalar3Way(
                server = server.settings.profilePhotoBase64,
                local = local.settings.profilePhotoBase64,
                base = baseSettings?.profilePhotoBase64,
                preferServerOnUnbasedConflict = preferServerOnUnbasedConflict,
                fallbackDefault = ""
            )
            val baseLocked = baseSettings?.lockedDates.orEmpty()
            val mergedLockedDates = LinkedHashSet<String>().apply {
                val allDates = server.settings.lockedDates + local.settings.lockedDates
                allDates.forEach { d ->
                    val inServer = d in server.settings.lockedDates
                    val inLocal = d in local.settings.lockedDates
                    when {
                        inServer && inLocal -> add(d)
                        inServer -> if (d !in baseLocked) add(d)
                        inLocal -> if (d !in baseLocked) add(d)
                    }
                }
            }

            val mergedSettings = local.settings.copy(
                title = mergedTitle,
                auditRate = mergedAuditRate,
                auditFee = mergedAuditFee,
                lockedDates = mergedLockedDates,
                profilePhotoBase64 = mergedProfilePhoto
            )

            return SyncMergeReport(
                mergedState = HisaabState(
                    settings = mergedSettings,
                    parties = mergedParties,
                    registerEntries = mergedReg,
                    journalEntries = mergedJournal,
                    cashCounts = mergedCash,
                    khataAccounts = mergedKhatas,
                    khataEntries = mergedKhataEntries,
                    khataTrash = mergedKhataTrash,
                    khataAccountTrash = mergedKhataAccountTrash,
                    deletedKhataTrashIds = mergedKhataTrashTombstones,
                    deletedKhataAccountTrashIds = mergedAccountTrashTombstones
                ),
                conflicts = conflicts,
                orphanedEntries = orphans
            )
        }

        private fun resolveScalar3Way(
            server: String,
            local: String,
            base: String?,
            preferServerOnUnbasedConflict: Boolean,
            fallbackDefault: String
        ): String = when {
            server == local -> server
            base != null && local == base && server != base -> server
            base != null && server == base && local != base -> local
            base == null && preferServerOnUnbasedConflict -> server
            base == null && local == fallbackDefault && server != fallbackDefault -> server
            else -> local
        }

        private fun <T> mergeByKey3Way(
            server: List<T>,
            local: List<T>,
            baseIds: Set<String>,
            baseByKey: Map<String, T>,
            key: (T) -> String,
            canonical: (T) -> T,
            preferServerOnUnbasedConflict: Boolean,
            onConflict: ((String) -> Unit)? = null
        ): List<T> {
            val serverByKey = server.associateBy(key)
            val localByKey = local.associateBy(key)
            val allKeys = LinkedHashSet<String>().apply {
                server.forEach { add(key(it)) }
                local.forEach { add(key(it)) }
            }
            val result = ArrayList<T>(allKeys.size)
            allKeys.forEach { k ->
                val srv = serverByKey[k]
                val loc = localByKey[k]
                val baseItem = baseByKey[k]
                val resolved: T? = when {
                    srv != null && loc != null -> {
                        val srvCanon = canonical(srv)
                        val locCanon = canonical(loc)
                        val baseCanon = baseItem?.let(canonical)
                        when {
                            srvCanon == locCanon -> srv
                            baseCanon != null && locCanon == baseCanon && srvCanon != baseCanon -> srv
                            baseCanon != null && srvCanon == baseCanon && locCanon != baseCanon -> loc
                            baseCanon == null && preferServerOnUnbasedConflict -> srv
                            else -> {
                                if (baseCanon != null) onConflict?.invoke(k)
                                loc
                            }
                        }
                    }
                    srv != null -> if (k !in baseIds) srv else null
                    loc != null -> if (k !in baseIds) loc else null
                    else -> null
                }
                if (resolved != null) result.add(resolved)
            }
            return result
        }

        /**
         * Enforces HTTPS for all remote servers while still allowing local loopback/emulator URLs
         * during development. Prevents accidental cleartext transmission of credentials or ledgers.
         */
        internal fun validateAndNormalizeBaseUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            require(trimmed.isNotEmpty()) { "Server URL is not configured." }
            val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) trimmed else "https://$trimmed"
            val parsed = URL(withScheme)
            if (parsed.protocol.equals("http", ignoreCase = true)) {
                val host = parsed.host.lowercase()
                val isLocal = host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2" || host == "::1"
                require(isLocal) { "Insecure HTTP server URL is not allowed for remote sync. Use HTTPS." }
            }
            return withScheme
        }

        /**
         * Stores the encrypted token first and only commits logged-in metadata if token storage succeeds.
         * Guarantees login/register never succeed without a persisted Bearer token.
         */
        internal fun persistSessionAtomically(
            storeToken: () -> Result<Unit>,
            commitMetadata: () -> Boolean
        ): Result<Unit> {
            storeToken().getOrElse { return Result.failure(it) }
            if (!commitMetadata()) {
                return Result.failure(IllegalStateException("Failed to save session metadata"))
            }
            return Result.success(Unit)
        }

        internal fun pusherChannelNameFor(username: String): String =
            "private-user-${username.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "_")}"

        internal fun parseChatThreadsJson(rawJson: String): Pair<List<ChatThreadSummary>, Int> {
            val root = JSONObject(rawJson)
            val unreadTotal = root.optInt("unreadTotal", 0)
            val arr = root.optJSONArray("threads") ?: return emptyList<ChatThreadSummary>() to unreadTotal
            val threads = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        ChatThreadSummary(
                            username = o.optString("username", ""),
                            isAdmin = o.optBoolean("isAdmin", false),
                            profilePhotoBase64 = o.optString("profilePhotoBase64", "").take(120_000),
                            chatPublicKey = o.optString("chatPublicKey", ""),
                            isOnline = o.optBoolean("isOnline", false),
                            lastSeenMs = o.optLong("lastSeenMs", 0L),
                            isTyping = o.optBoolean("isTyping", false),
                            unreadCount = o.optInt("unreadCount", 0),
                            lastMessage = o.optString("lastMessage", ""),
                            lastMessageFromMe = o.optBoolean("lastMessageFromMe", false),
                            lastMessageAtMs = o.optLong("lastMessageAtMs", 0L)
                        )
                    )
                }
            }
            return threads to unreadTotal
        }

        internal fun parseChatMessagesJson(rawJson: String): ChatMessagesResponse {
            val root = JSONObject(rawJson)
            val peerObj = root.optJSONObject("peer")
            val arr = root.optJSONArray("messages")
            val msgs = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            ChatMessageItem(
                                id = o.optString("id"),
                                fromUsername = o.optString("fromUsername"),
                                toUsername = o.optString("toUsername"),
                                text = o.optString("text"),
                                fromMe = o.optBoolean("fromMe", false),
                                isRead = o.optBoolean("isRead", false),
                                createdAtMs = o.optLong("createdAtMs", 0L),
                                isDelivered = o.optBoolean("isDelivered", o.optBoolean("isRead", false))
                            )
                        )
                    }
                }
            }
            return ChatMessagesResponse(
                peerUsername = peerObj?.optString("username", "").orEmpty(),
                peerPublicKey = peerObj?.optString("chatPublicKey", "").orEmpty(),
                isOnline = peerObj?.optBoolean("isOnline", false) == true,
                lastSeenMs = peerObj?.optLong("lastSeenMs", 0L) ?: 0L,
                isTyping = peerObj?.optBoolean("isTyping", false) == true,
                messages = msgs
            )
        }
    }
}
