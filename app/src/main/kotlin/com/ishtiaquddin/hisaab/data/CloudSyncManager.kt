package com.ishtiaquddin.hisaab.data

import android.content.Context
import com.ishtiaquddin.hisaab.BuildConfig
import com.ishtiaquddin.hisaab.util.UrduUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class AdminUserSummary(
    val username: String,
    val isAdmin: Boolean,
    val revision: Long,
    val partyCount: Int,
    val registerCount: Int,
    val journalCount: Int,
    val khataCount: Int
)

/**
 * Fully automatic, zero-UI background sync engine.
 * Authenticates directly with the backend via BuildConfig.HISAAB_SYNC_TOKEN (x-hisaab-sync-token header),
 * pushes local changes automatically, polls for remote Desktop changes, and auto-merges on 409 conflicts.
 */
class CloudSyncManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("hisaab_auto_sync", Context.MODE_PRIVATE)
    private val authPrefs = context.applicationContext.getSharedPreferences("hisaab_auth", Context.MODE_PRIVATE)
    private val syncMutex = Mutex()

    private val serverUrl: String = BuildConfig.HISAAB_SERVER_URL.trim().trimEnd('/')
    private val syncToken: String = BuildConfig.HISAAB_SYNC_TOKEN.trim()

    val isEnabled: Boolean
        get() = serverUrl.isNotEmpty() && syncToken.length >= 24

    val isLoggedIn: Boolean
        get() = authPrefs.getBoolean("is_logged_in", false)

    val loggedInUsername: String
        get() = authPrefs.getString("username", "").orEmpty()

    val isAdmin: Boolean
        get() = authPrefs.getBoolean("is_admin", false) || loggedInUsername.equals("admin", ignoreCase = true)

    suspend fun loginWithCredentials(username: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter both username and password."))
        }
        if (serverUrl.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Server URL is not configured."))
        }
        runCatching {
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
                put("password", password)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "Invalid username or password." })
            }
            val root = runCatching { JSONObject(body) }.getOrNull()
            val confirmedUser = root?.optString("username")
                ?.takeIf { it.isNotBlank() }
                ?: cleanUser
            val ownerKey = root?.optString("ownerKey", "").orEmpty()
            val adminFlag = ownerKey == "primary" || confirmedUser.equals("admin", ignoreCase = true)
            authPrefs.edit()
                .putBoolean("is_logged_in", true)
                .putString("username", confirmedUser)
                .putBoolean("is_admin", adminFlag)
                .apply()
            resetSyncPosition()
            confirmedUser
        }
    }

    fun logout() {
        authPrefs.edit()
            .putBoolean("is_logged_in", false)
            .putBoolean("is_admin", false)
            .remove("username")
            .apply()
        resetSyncPosition()
    }

    suspend fun changeCredentials(
        currentPassword: String,
        newUsername: String,
        newPassword: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isEnabled) {
            return@withContext Result.failure(IllegalStateException("کلاؤڈ سنک کنفیگر نہیں ہے"))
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
        if (passChanged && cleanNewPass.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("نیا پاس ورڈ کم از کم 4 ہندسوں/حروف کا ہونا چاہیے"))
        }
        runCatching {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/auth/change-password").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-hisaab-sync-token", syncToken)
                setRequestProperty("x-hisaab-username", loggedInUsername)
            }
            val payload = JSONObject().apply {
                put("currentPassword", currPass)
                if (userChanged) put("newUsername", cleanNewUser)
                if (passChanged) put("newPassword", cleanNewPass)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            val confirmedUser = runCatching { JSONObject(body).optString("username") }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: if (userChanged) cleanNewUser else loggedInUsername
            authPrefs.edit()
                .putString("username", confirmedUser)
                .apply()
            confirmedUser
        }
    }

    suspend fun fetchAdminUsers(): Result<List<AdminUserSummary>> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Sync not configured"))
        runCatching {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/admin/users").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 15000
                setRequestProperty("x-hisaab-sync-token", syncToken)
                setRequestProperty("x-hisaab-username", loggedInUsername)
            }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            val arr = JSONObject(body).optJSONArray("users") ?: return@runCatching emptyList()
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
                            khataCount = o.optInt("khataCount", 0)
                        )
                    )
                }
            }
        }
    }

    suspend fun createAdminUser(username: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Sync not configured"))
        runCatching {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/admin/users").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-hisaab-sync-token", syncToken)
                setRequestProperty("x-hisaab-username", loggedInUsername)
            }
            val payload = JSONObject().apply {
                put("username", username.trim())
                put("password", password)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            JSONObject(body).optString("username", username.trim())
        }
    }

    suspend fun fetchAdminUserState(username: String): Result<HisaabState?> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Sync not configured"))
        runCatching {
            val base = normalizeBaseUrl(serverUrl)
            // URLEncoder is for query strings, where a space is '+'; a path segment needs %20
            val encoded = URLEncoder.encode(username, "UTF-8").replace("+", "%20")
            val conn = (URL("$base/api/admin/user-state/$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 15000
                setRequestProperty("x-hisaab-sync-token", syncToken)
                setRequestProperty("x-hisaab-username", loggedInUsername)
            }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            val root = JSONObject(body)
            val stObj = root.optJSONObject("state") ?: return@runCatching null
            BackupManager.parseDesktopV4Json(stObj.toString(), AppSettings()).first
        }
    }

    suspend fun updateAdminUserCredentials(
        targetUsername: String,
        newUsername: String,
        newPassword: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Sync not configured"))
        val cleanNewUser = newUsername.trim()
        val cleanNewPass = newPassword.trim()
        if (cleanNewUser.isEmpty() && cleanNewPass.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a new username or password."))
        }
        if (cleanNewPass.isNotEmpty() && cleanNewPass.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("Password must be at least 4 characters."))
        }
        runCatching {
            val base = normalizeBaseUrl(serverUrl)
            val encoded = URLEncoder.encode(targetUsername, "UTF-8").replace("+", "%20")
            val conn = (URL("$base/api/admin/users/$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                doOutput = true
                connectTimeout = 8000
                readTimeout = 15000
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-hisaab-sync-token", syncToken)
                setRequestProperty("x-hisaab-username", loggedInUsername)
            }
            val payload = JSONObject().apply {
                if (cleanNewUser.isNotEmpty()) put("newUsername", cleanNewUser)
                if (cleanNewPass.isNotEmpty()) put("newPassword", cleanNewPass)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            runCatching { JSONObject(body).optString("username") }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: cleanNewUser.ifBlank { targetUsername }
        }
    }

    suspend fun deleteAdminUser(username: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext Result.failure(IllegalStateException("Sync not configured"))
        runCatching {
            val base = normalizeBaseUrl(serverUrl)
            val encoded = URLEncoder.encode(username, "UTF-8").replace("+", "%20")
            val conn = (URL("$base/api/admin/users/$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = 8000
                readTimeout = 15000
                setRequestProperty("x-hisaab-sync-token", syncToken)
                setRequestProperty("x-hisaab-username", loggedInUsername)
            }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
        }
    }

    suspend fun registerWithCredentials(username: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        if (cleanUser.length < 3) {
            return@withContext Result.failure(IllegalArgumentException("Username must be at least 3 characters."))
        }
        if (password.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("Password must be at least 4 characters."))
        }
        if (serverUrl.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Server URL is not configured."))
        }
        runCatching {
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
                put("password", password)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "Could not create account." })
            }
            val confirmedUser = runCatching { JSONObject(body).optString("username") }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: cleanUser
            authPrefs.edit()
                .putBoolean("is_logged_in", true)
                .putString("username", confirmedUser)
                .apply()
            resetSyncPosition()
            confirmedUser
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

    /** Cash count values (date -> amount) both sides had at the last successful sync, for accurate 3-way value merge. */
    private var syncedCashValues: Map<String, String>? = null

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
        syncedVersion = -1L
        sessionId++
    }

    fun markDirty() {
        if (isEnabled) {
            isDirty = true
        }
    }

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
     * Triggered by the 1-tap Sync button: guarantees a live roundtrip with MongoDB
     * and returns the confirmed MongoDB revision (or a clear error if unreachable).
     */
    suspend fun manualSyncToMongo(repository: HisaabRepository): Result<Long> {
        if (!isEnabled) {
            return Result.failure(IllegalStateException("بیک اینڈ سنک کنفیگر نہیں ہے"))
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
                // Signed out or switched account while a request was in flight: nothing that request learned still applies
                lastRevision = 0L
                if (failOnError) error(SESSION_CHANGED_MESSAGE)
                return@withContext PassResult.Done(lastRevision, reachedServer = false)
            }
            when (val pass = syncPass(repository, failOnError, session)) {
                is PassResult.Done -> return@withContext pass
                PassResult.Retry -> Unit
            }
        }
        PassResult.Done(lastRevision)
    }

    /**
     * One pull/push cycle from a fresh [HisaabRepository.snapshot]. Remote state is only applied while the local
     * version is still the snapshot's; if the user edited something mid-flight, [PassResult.Retry] asks for a new pass.
     * Every mutation point re-checks [session] so a sync started under one account never touches state that
     * belongs to another (logout can happen while a request is in flight).
     */
    private suspend fun syncPass(repository: HisaabRepository, failOnError: Boolean, session: Long): PassResult {
        val snap = repository.snapshot()
        val currentLocal = snap.state
        // An edit can land just before its dirty flag is written; the repository version still knows about it
        val dirty = isDirty || (syncedVersion >= 0 && snap.version != syncedVersion)
        val base = baseline(repository)
        val baseCashValues = baselineCashValues()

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
                    val merged = mergeStates(
                        server = pull.state,
                        local = currentLocal,
                        base = base,
                        baseCashValues = baseCashValues,
                        preferServerOnUnbasedConflict = !dirty
                    )
                    if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
                    if (!repository.applyRemote(snap.version, merged)) return PassResult.Retry
                    when (val push = executePush(merged, pull.revision)) {
                        is PushOutcome.Saved -> {
                            markSynced(repository, merged, push.revision, snap.version, session)
                            return PassResult.Done(push.revision)
                        }
                        is PushOutcome.Conflict -> {
                            lastRevision = push.serverRevision
                            return PassResult.Done(push.serverRevision)
                        }
                        is PushOutcome.Error -> {
                            if (failOnError) error(push.message)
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
                            is PushOutcome.Conflict -> lastRevision = push.serverRevision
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
                        val merged = mergeStates(
                            server = serverState,
                            local = currentLocal,
                            base = base,
                            baseCashValues = baseCashValues
                        )
                        if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
                        if (!repository.applyRemote(snap.version, merged)) return PassResult.Retry
                        when (val retry = executePush(merged, push.serverRevision)) {
                            is PushOutcome.Saved -> {
                                markSynced(repository, merged, retry.revision, snap.version, session)
                                return PassResult.Done(retry.revision)
                            }
                            is PushOutcome.Error -> {
                                lastRevision = push.serverRevision
                                if (failOnError) error(retry.message)
                                return PassResult.Done(lastRevision, reachedServer = false)
                            }
                            is PushOutcome.Conflict -> {
                                lastRevision = retry.serverRevision
                                return PassResult.Done(lastRevision)
                            }
                        }
                    } else {
                        lastRevision = 0L
                        if (failOnError) error("سرور پر نیا ڈیٹا موجود ہے، دوبارہ سنک دبائیں")
                        return PassResult.Done(lastRevision)
                    }
                }
                is PushOutcome.Error -> {
                    if (failOnError) error(push.message)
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
                        // Explicit manual button tap: also push current state if user wants guaranteed MongoDB write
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
                                    lastRevision = push.serverRevision
                                    return PassResult.Done(lastRevision)
                                }
                                if (sessionChanged()) return PassResult.Done(lastRevision, reachedServer = false)
                                if (!repository.applyRemote(snap.version, serverState)) return PassResult.Retry
                                markSynced(repository, serverState, push.serverRevision, snap.version, session)
                                return PassResult.Done(push.serverRevision)
                            }
                            is PushOutcome.Error -> error(push.message)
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
                            is PushOutcome.Conflict -> lastRevision = push.serverRevision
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

    /**
     * Records that local state now equals the server at [revision]. The position is written before the sync base,
     * so a sync cancelled in between keeps its revision and merely merges against a slightly older base next time.
     */
    private suspend fun markSynced(repository: HisaabRepository, synced: HisaabState, revision: Long, syncedAtVersion: Long, session: Long) {
        if (session != sessionId) return
        val ids = idsOf(synced)
        val cashSnapshot = LinkedHashMap(synced.cashCounts)
        lastRevision = revision
        syncedVersion = syncedAtVersion
        // Anything edited after the snapshot it pushed is still unpushed
        isDirty = repository.version != syncedAtVersion
        syncedIds = ids
        syncedCashValues = cashSnapshot
        val cashJson = JSONObject().apply {
            cashSnapshot.forEach { (d, amt) -> put(d, amt) }
        }.toString()
        prefs.edit()
            .putString("synced_ids_user", loggedInUsername)
            .putString("synced_cash_values", cashJson)
            .apply()
        repository.saveSyncedIds(ids)
    }

    /** Common base for merges; only the account whose sync recorded it may use it. */
    private suspend fun baseline(repository: HisaabRepository): Map<String, Set<String>> {
        syncedIds?.let { return it }
        val loaded = if (prefs.getString("synced_ids_user", "") == loggedInUsername) repository.loadSyncedIds() else emptyMap()
        syncedIds = loaded
        return loaded
    }

    /** Common baseline cashCount values from the last successful sync for this account. */
    private fun baselineCashValues(): Map<String, String> {
        syncedCashValues?.let { return it }
        val loaded = if (prefs.getString("synced_ids_user", "") == loggedInUsername) {
            val raw = prefs.getString("synced_cash_values", "").orEmpty()
            if (raw.isBlank()) {
                emptyMap()
            } else {
                runCatching {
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

    private fun hasAnyRecords(s: HisaabState): Boolean =
        s.parties.isNotEmpty() ||
            s.registerEntries.isNotEmpty() ||
            s.journalEntries.isNotEmpty() ||
            s.cashCounts.isNotEmpty() ||
            s.khataAccounts.isNotEmpty() ||
            s.khataEntries.isNotEmpty()

    private sealed class PullOutcome {
        data class Loaded(val revision: Long, val state: HisaabState) : PullOutcome()
        data object Empty : PullOutcome()
        data class Error(val message: String) : PullOutcome()
    }

    private sealed class PushOutcome {
        data class Saved(val revision: Long) : PushOutcome()
        data class Conflict(val serverRevision: Long, val serverState: HisaabState?) : PushOutcome()
        data class Error(val message: String) : PushOutcome()
    }

    private fun normalizeBaseUrl(raw: String): String =
        if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"

    private fun executePull(currentSettings: AppSettings): PullOutcome {
        return runCatching {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/state").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 15000
                setRequestProperty("x-hisaab-sync-token", syncToken)
                if (loggedInUsername.isNotBlank()) {
                    setRequestProperty("x-hisaab-username", loggedInUsername)
                }
            }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code !in 200..299) return PullOutcome.Error("HTTP $code")
            val root = JSONObject(body)
            if (root.optString("status") == "empty") return PullOutcome.Empty
            val rev = root.optLong("revision", 0L)
            val stateObj = root.optJSONObject("state") ?: return PullOutcome.Empty
            val (parsedState, _) = BackupManager.parseDesktopV4Json(stateObj.toString(), currentSettings)
            PullOutcome.Loaded(revision = rev, state = parsedState)
        }.getOrElse {
            PullOutcome.Error(it.message ?: "Network error")
        }
    }

    private fun executePush(state: HisaabState, expectedRevision: Long): PushOutcome {
        return runCatching {
            val base = normalizeBaseUrl(serverUrl)
            val conn = (URL("$base/api/save").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-hisaab-sync-token", syncToken)
                if (loggedInUsername.isNotBlank()) {
                    setRequestProperty("x-hisaab-username", loggedInUsername)
                }
            }
            val stateJson = JSONObject(BackupManager.exportToDesktopV4Json(state, UrduUtils.todayIso()))
            val payload = JSONObject().apply {
                put("revision", expectedRevision)
                put("force", false)
                put("state", stateJson)
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 409) {
                val root = JSONObject(body)
                val serverRev = root.optLong("serverRevision", 0L)
                val serverStateObj = root.optJSONObject("serverState")
                val parsedServer = serverStateObj?.let {
                    runCatching { BackupManager.parseDesktopV4Json(it.toString(), state.settings).first }.getOrNull()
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

    private fun readResponseBody(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }

    companion object {
        private const val MAX_SYNC_PASSES = 3
        private const val SESSION_CHANGED_MESSAGE = "لاگ اِن سیشن بدل گیا — دوبارہ سنک دبائیں"
        private const val PARTIES = "parties"
        private const val REGISTER = "register"
        private const val JOURNAL = "journal"
        private const val CASH = "cash"
        private const val KHATA_ACCOUNTS = "khataAccounts"
        private const val KHATA_ENTRIES = "khataEntries"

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
         * Three-way merge of server and local state against [base], the ids both sides had at the last successful
         * sync ([idsOf]): something deleted on either side since then stays deleted, new entries from either side
         * are kept, and local values win on same-id edits. Two devices can also hand out the same khata code, so a
         * local account that is new to the server but collides gets the next free code instead of being dropped.
         */
        internal fun mergeStates(
            server: HisaabState,
            local: HisaabState,
            base: Map<String, Set<String>>,
            baseCashValues: Map<String, String> = emptyMap(),
            preferServerOnUnbasedConflict: Boolean = false
        ): HisaabState {
            val mergedParties = mergeByKey(server.parties, local.parties, base[PARTIES].orEmpty()) { it.name }
                .mapIndexed { idx, p -> p.copy(position = idx) }

            val mergedReg = mergeByKey(server.registerEntries, local.registerEntries, base[REGISTER].orEmpty()) { it.id }
                .mapIndexed { idx, r -> r.copy(position = idx) }

            val mergedJournal = mergeByKey(server.journalEntries, local.journalEntries, base[JOURNAL].orEmpty()) { it.id }
                .mapIndexed { idx, j -> j.copy(position = idx) }

            val baseCash = base[CASH].orEmpty() + baseCashValues.keys
            val mergedCash = LinkedHashMap<String, String>()
            val allCashDates = LinkedHashSet<String>().apply {
                addAll(server.cashCounts.keys)
                addAll(local.cashCounts.keys)
            }
            allCashDates.forEach { d ->
                val srvAmt = server.cashCounts[d]
                val locAmt = local.cashCounts[d]
                val baseAmt = baseCashValues[d]
                val resolved: String? = when {
                    srvAmt != null && locAmt != null -> {
                        val srvNorm = UrduUtils.normalizeNumericInput(srvAmt)
                        val locNorm = UrduUtils.normalizeNumericInput(locAmt)
                        val baseNorm = baseAmt?.let { UrduUtils.normalizeNumericInput(it) }
                        when {
                            srvNorm == locNorm -> srvAmt
                            // Server changed since base while local still holds the stale base value -> keep server's update!
                            baseNorm != null && locNorm == baseNorm && srvNorm != baseNorm -> srvAmt
                            // Local changed since base while server still holds the base value -> keep local's update!
                            baseNorm != null && srvNorm == baseNorm && locNorm != baseNorm -> locAmt
                            // No base value recorded (e.g. first sync on an older device) -> honor server when local isn't dirty
                            baseNorm == null && preferServerOnUnbasedConflict -> srvAmt
                            else -> locAmt
                        }
                    }
                    srvAmt != null -> if (d !in baseCash) srvAmt else null // deleted locally if present in base
                    locAmt != null -> if (d !in baseCash) locAmt else null // deleted on server if present in base
                    else -> null
                }
                if (!resolved.isNullOrBlank()) {
                    mergedCash[d] = resolved
                }
            }

            val baseAccounts = base[KHATA_ACCOUNTS].orEmpty()
            val khataMap = LinkedHashMap<String, KhataAccount>()
            val codeOwners = HashMap<String, String>() // uppercase code -> account id
            server.khataAccounts.forEach { acc ->
                val rawCode = UrduUtils.normalizeDigits(acc.code).trim().uppercase()
                val safeCode = if (rawCode.isEmpty() || (codeOwners.containsKey(rawCode) && codeOwners[rawCode] != acc.id)) {
                    UrduUtils.nextKhataCode(codeOwners.keys.toList())
                } else {
                    rawCode
                }
                khataMap[acc.id] = acc.copy(code = safeCode)
                codeOwners[safeCode] = acc.id
            }
            local.khataAccounts.forEach { acc ->
                if (acc.id in baseAccounts && acc.id !in khataMap) return@forEach // deleted on the server
                val normCode = UrduUtils.normalizeDigits(acc.code).trim().uppercase()
                val collides = normCode.isEmpty() || codeOwners[normCode]?.let { it != acc.id } == true
                val code = when {
                    !collides -> normCode
                    // An existing account keeps its server code; one new to the server takes the next free code
                    khataMap.containsKey(acc.id) -> khataMap.getValue(acc.id).code
                    else -> UrduUtils.nextKhataCode(codeOwners.keys.toList())
                }
                khataMap[acc.id] = acc.copy(code = code)
                codeOwners[code.uppercase()] = acc.id
            }
            val validKhataIds = khataMap.keys
            val mergedKhatas = khataMap.values.mapIndexed { idx, k -> k.copy(position = idx) }

            val mergedKhataEntries = mergeByKey(server.khataEntries, local.khataEntries, base[KHATA_ENTRIES].orEmpty()) { it.id }
                .filter { it.khataId in validKhataIds }
                .mapIndexed { idx, e -> e.copy(position = idx) }

            val mergedSettings = local.settings.copy(
                title = if (local.settings.title != "Hisaab Register") local.settings.title else server.settings.title,
                lockedDates = server.settings.lockedDates + local.settings.lockedDates
            )

            return HisaabState(
                settings = mergedSettings,
                parties = mergedParties,
                registerEntries = mergedReg,
                journalEntries = mergedJournal,
                cashCounts = mergedCash,
                khataAccounts = mergedKhatas,
                khataEntries = mergedKhataEntries
            )
        }

        /**
         * Merge by key in server-then-local order. Missing on one side but present in [base] means deleted there, so
         * the other side's copy is dropped; missing from [base] means new on the side that has it, so it is kept.
         */
        private fun <T> mergeByKey(server: List<T>, local: List<T>, base: Set<String>, key: (T) -> String): List<T> {
            val localKeys = local.mapTo(HashSet()) { key(it) }
            val merged = LinkedHashMap<String, T>()
            server.forEach { if (key(it) !in base || key(it) in localKeys) merged[key(it)] = it }
            local.forEach { if (key(it) !in base || key(it) in merged) merged[key(it)] = it }
            return merged.values.toList()
        }
    }
}
