package com.ishtiaquddin.hisaab.data

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class DriveAccountInfo(
    val email: String,
    val displayName: String
)

data class DriveBackupFile(
    val id: String,
    val name: String,
    val modifiedTime: String,
    val sizeBytes: Long
) {
    fun formattedDate(): String {
        return try {
            val instant = Instant.parse(modifiedTime)
            val ldt = LocalDateTime.ofInstant(instant, ZoneId.systemDefault())
            ldt.format(DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a"))
        } catch (_: Exception) {
            modifiedTime.take(16).replace("T", " ")
        }
    }

    fun formattedSize(): String {
        return when {
            sizeBytes < 1024 -> "${sizeBytes} B"
            sizeBytes < 1024 * 1024 -> "${(sizeBytes / 1024.0).let { String.format("%.1f", it) }} KB"
            else -> "${(sizeBytes / (1024.0 * 1024.0)).let { String.format("%.2f", it) }} MB"
        }
    }
}

class DriveRecoverableAuthException(val recoveryIntent: Intent?) : Exception("Google Drive permission required")

/**
 * Tracks Drive dirty state via monotonic edit generations so an upload that finishes
 * AFTER a newer edit occurred NEVER clears the dirty flag and triggers a retry instead.
 */
class DriveDirtyTracker(
    initialEditGen: Long = 0L,
    initialBackedUpGen: Long = 0L
) {
    @Volatile
    var editGeneration: Long = initialEditGen
        private set

    @Volatile
    var backedUpGeneration: Long = initialBackedUpGen
        private set

    @Synchronized
    fun markDirty(): Long {
        editGeneration++
        return editGeneration
    }

    @Synchronized
    fun captureGeneration(): Long = editGeneration

    /**
     * Marks [uploadedGeneration] as backed up.
     * Returns true if dirty was fully cleared (no edits happened during upload),
     * or false if a newer edit happened mid-upload (caller must retry).
     */
    @Synchronized
    fun markUploaded(uploadedGeneration: Long): Boolean {
        if (uploadedGeneration > backedUpGeneration) {
            backedUpGeneration = uploadedGeneration
        }
        return !isDirty()
    }

    @Synchronized
    fun clearAll() {
        backedUpGeneration = editGeneration
    }

    @Synchronized
    fun isDirty(): Boolean = editGeneration > backedUpGeneration
}

class GoogleDriveBackupManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("hisaab_drive_prefs", Context.MODE_PRIVATE)

    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        private const val OAUTH_SCOPE = "oauth2:$DRIVE_FILE_SCOPE"
        private const val BACKUP_FOLDER_NAME = "Hisaab App Backups"
        private const val DRIVE_FILES_API = "https://www.googleapis.com/drive/v3/files"
        private const val DRIVE_UPLOAD_API = "https://www.googleapis.com/upload/drive/v3/files"
        private const val MAX_BACKUPS_TO_KEEP = 15
        private const val AUTO_BACKUP_INTERVAL_MS = 24L * 60L * 60L * 1000L // 24 hours

        /** Counts total user records in a state snapshot for auto-backup regression protection. */
        internal fun countRecords(state: HisaabState): Int =
            state.parties.size +
                state.registerEntries.size +
                state.journalEntries.size +
                state.cashCounts.size +
                state.khataAccounts.size +
                state.khataEntries.size

        /**
         * Guards auto-backup against overwriting or superseding a good backup with older, empty, or shrunk data.
         * Manual backups bypass this guard because the user explicitly requested them.
         */
        internal fun shouldAllowAutoBackup(
            candidateRecordCount: Int,
            candidateSizeBytes: Long,
            candidateTimestampMs: Long,
            lastGoodRecordCount: Int,
            lastGoodSizeBytes: Long,
            lastGoodTimestampMs: Long
        ): Boolean {
            if (candidateRecordCount <= 0 && lastGoodRecordCount > 0) return false
            if (lastGoodTimestampMs > 0L && candidateTimestampMs < lastGoodTimestampMs) return false
            if (lastGoodRecordCount > 0 && candidateRecordCount < lastGoodRecordCount) return false
            if (lastGoodSizeBytes > 0L && candidateSizeBytes < (lastGoodSizeBytes * 8L) / 10L && candidateRecordCount <= lastGoodRecordCount) {
                return false
            }
            return true
        }

        /** Builds a unique, versioned filename per user and per device so copies never overwrite each other. */
        internal fun buildVersionedBackupFileName(
            username: String,
            deviceId: String,
            timestamp: String
        ): String {
            val safeUser = username.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
            val safeDev = deviceId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(12).ifBlank { "dev" }
            return if (safeUser.isNotEmpty()) {
                "Hisaab-$safeUser-$safeDev-$timestamp.json"
            } else {
                "Hisaab-Backup-$safeDev-$timestamp.json"
            }
        }
    }

    private val signInClient: GoogleSignInClient by lazy {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DRIVE_FILE_SCOPE))
            .build()
        GoogleSignIn.getClient(appContext, gso)
    }

    var autoBackupEnabled: Boolean
        get() = prefs.getBoolean("auto_backup_enabled", true)
        set(value) {
            prefs.edit().putBoolean("auto_backup_enabled", value).apply()
        }

    var lastDriveBackupAt: String
        get() = prefs.getString("last_drive_backup_at", "") ?: ""
        private set(value) {
            prefs.edit().putString("last_drive_backup_at", value).apply()
        }

    private val dirtyTracker = DriveDirtyTracker(
        initialEditGen = prefs.getLong("drive_edit_gen", if (prefs.getBoolean("drive_dirty", false)) 1L else 0L),
        initialBackedUpGen = prefs.getLong("drive_backed_up_gen", 0L)
    )

    private fun persistDirtyTracker() {
        prefs.edit()
            .putLong("drive_edit_gen", dirtyTracker.editGeneration)
            .putLong("drive_backed_up_gen", dirtyTracker.backedUpGeneration)
            .putBoolean("drive_dirty", dirtyTracker.isDirty())
            .apply()
    }

    val deviceId: String
        get() {
            val existing = prefs.getString("device_id", "").orEmpty()
            if (existing.isNotBlank()) return existing
            val created = java.util.UUID.randomUUID().toString().replace("-", "").take(6)
            prefs.edit().putString("device_id", created).apply()
            return created
        }

    var lastGoodRecordCount: Int
        get() = prefs.getInt("last_good_record_count", 0)
        private set(value) { prefs.edit().putInt("last_good_record_count", value).apply() }

    var lastGoodSizeBytes: Long
        get() = prefs.getLong("last_good_size_bytes", 0L)
        private set(value) { prefs.edit().putLong("last_good_size_bytes", value).apply() }

    var lastGoodTimestampMs: Long
        get() = prefs.getLong("last_good_timestamp_ms", 0L)
        private set(value) { prefs.edit().putLong("last_good_timestamp_ms", value).apply() }

    var lastDriveBackupMs: Long
        get() = prefs.getLong("last_drive_backup_ms", 0L)
        private set(value) {
            prefs.edit().putLong("last_drive_backup_ms", value).apply()
        }

    fun isAutoBackupReady(): Boolean = autoBackupEnabled && getSignedInAccount() != null

    fun markDriveDirty() {
        if (isAutoBackupReady()) {
            dirtyTracker.markDirty()
            persistDirtyTracker()
        }
    }

    fun clearDriveDirty() {
        dirtyTracker.clearAll()
        persistDirtyTracker()
    }

    fun captureDirtyGeneration(): Long = dirtyTracker.captureGeneration()

    fun hasPendingDriveBackup(): Boolean = isAutoBackupReady() && dirtyTracker.isDirty()

    fun shouldRunAutoBackup(): Boolean {
        if (!isAutoBackupReady()) return false
        if (dirtyTracker.isDirty()) return true
        val elapsed = System.currentTimeMillis() - lastDriveBackupMs
        return elapsed >= AUTO_BACKUP_INTERVAL_MS
    }

    fun getSignInIntent(): Intent = signInClient.signInIntent

    fun getSignedInAccount(): DriveAccountInfo? {
        val acct = GoogleSignIn.getLastSignedInAccount(appContext) ?: return null
        val email = acct.email?.trim().orEmpty()
        if (email.isEmpty()) return null
        return DriveAccountInfo(
            email = email,
            displayName = acct.displayName?.trim().orEmpty().ifBlank { email }
        )
    }

    fun handleSignInResult(data: Intent?): Result<DriveAccountInfo> {
        return try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val acct: GoogleSignInAccount = task.getResult(ApiException::class.java)
            val email = acct.email?.trim().orEmpty()
            if (email.isEmpty()) {
                Result.failure(IllegalStateException("Google account email could not be read"))
            } else {
                Result.success(
                    DriveAccountInfo(
                        email = email,
                        displayName = acct.displayName?.trim().orEmpty().ifBlank { email }
                    )
                )
            }
        } catch (e: ApiException) {
            val msg = when (e.statusCode) {
                CommonStatusCodes.DEVELOPER_ERROR ->
                    "Google Cloud OAuth setup required (Error 10). Add package name & SHA-1 in Google Cloud Console."
                CommonStatusCodes.NETWORK_ERROR ->
                    "Network error. Please check your internet connection."
                12501 -> // GoogleSignInStatusCodes.SIGN_IN_CANCELLED
                    "Sign-in cancelled."
                else ->
                    "Google Sign-In failed (code ${e.statusCode})."
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signOut(): Unit = withContext(Dispatchers.IO) {
        try {
            val acct = GoogleSignIn.getLastSignedInAccount(appContext)?.account
            if (acct != null) {
                runCatching {
                    val token = GoogleAuthUtil.getToken(appContext, acct, OAUTH_SCOPE)
                    GoogleAuthUtil.clearToken(appContext, token)
                }
            }
        } catch (_: Exception) {
        }
        signInClient.signOut()
    }

    private fun requireAndroidAccount(): Account {
        val gsa = GoogleSignIn.getLastSignedInAccount(appContext)
            ?: throw IllegalStateException("Please sign in with Google first.")
        return gsa.account
            ?: gsa.email?.let { Account(it, "com.google") }
            ?: throw IllegalStateException("Google account not available. Please sign in again.")
    }

    private fun acquireAccessToken(): String {
        val account = requireAndroidAccount()
        return try {
            GoogleAuthUtil.getToken(appContext, account, OAUTH_SCOPE)
        } catch (e: UserRecoverableAuthException) {
            throw DriveRecoverableAuthException(e.intent)
        }
    }

    private fun <T> withValidToken(block: (token: String) -> T): T {
        val token = acquireAccessToken()
        return try {
            block(token)
        } catch (e: HttpAuthExpiredException) {
            runCatching { GoogleAuthUtil.clearToken(appContext, token) }
            val freshToken = acquireAccessToken()
            block(freshToken)
        }
    }

    private class HttpAuthExpiredException : Exception("OAuth token expired")

    private fun findOrCreateBackupFolder(token: String): String {
        val query = "name='${BACKUP_FOLDER_NAME}' and mimeType='application/vnd.google-apps.folder' and trashed=false"
        val encodedQ = URLEncoder.encode(query, "UTF-8")
        val url = "$DRIVE_FILES_API?q=$encodedQ&fields=files(id,name)&spaces=drive"
        val resp = httpRequest("GET", url, token)
        val files = JSONObject(resp).optJSONArray("files")
        if (files != null && files.length() > 0) {
            val id = files.getJSONObject(0).optString("id", "")
            if (id.isNotBlank()) return id
        }

        // Create folder
        val meta = JSONObject().apply {
            put("name", BACKUP_FOLDER_NAME)
            put("mimeType", "application/vnd.google-apps.folder")
        }
        val createResp = httpRequest(
            method = "POST",
            urlStr = "$DRIVE_FILES_API?fields=id",
            token = token,
            contentType = "application/json; charset=UTF-8",
            body = meta.toString().toByteArray(Charsets.UTF_8)
        )
        return JSONObject(createResp).getString("id")
    }

    suspend fun uploadBackup(
        jsonContent: String,
        username: String = "",
        isAutoBackup: Boolean = false,
        recordCount: Int = -1,
        uploadedGeneration: Long = dirtyTracker.captureGeneration()
    ): Result<DriveBackupFile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val nowMs = System.currentTimeMillis()
                val byteSize = jsonContent.toByteArray(Charsets.UTF_8).size.toLong()
                if (isAutoBackup && recordCount >= 0) {
                    val allowed = shouldAllowAutoBackup(
                        candidateRecordCount = recordCount,
                        candidateSizeBytes = byteSize,
                        candidateTimestampMs = nowMs,
                        lastGoodRecordCount = lastGoodRecordCount,
                        lastGoodSizeBytes = lastGoodSizeBytes,
                        lastGoodTimestampMs = lastGoodTimestampMs
                    )
                    if (!allowed) {
                        throw IllegalStateException("Auto-backup skipped to protect newer/larger backup on Drive.")
                    }
                }

                val uploaded = withValidToken { token ->
                    val folderId = findOrCreateBackupFolder(token)
                    val fullStamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
                    // Always create a versioned copy per device (never overwrite an existing good file)
                    val fileName = buildVersionedBackupFileName(username, deviceId, fullStamp)

                    val boundary = "hisaab_drive_boundary_${System.currentTimeMillis()}"
                    val metaJson = JSONObject().apply {
                        put("name", fileName)
                        put("mimeType", "application/json")
                        put("parents", JSONArray().put(folderId))
                    }.toString()

                    val multipartBody = buildString {
                        append("--$boundary\r\n")
                        append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                        append(metaJson)
                        append("\r\n--$boundary\r\n")
                        append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                        append(jsonContent)
                        append("\r\n--$boundary--\r\n")
                    }.toByteArray(Charsets.UTF_8)

                    val resp = httpRequest(
                        method = "POST",
                        urlStr = "$DRIVE_UPLOAD_API?uploadType=multipart&fields=id,name,modifiedTime,size",
                        token = token,
                        contentType = "multipart/related; boundary=$boundary",
                        body = multipartBody
                    )
                    val obj = JSONObject(resp)
                    val file = DriveBackupFile(
                        id = obj.getString("id"),
                        name = obj.optString("name", fileName),
                        modifiedTime = obj.optString("modifiedTime", Instant.now().toString()),
                        sizeBytes = obj.optString("size", byteSize.toString()).toLongOrNull() ?: byteSize
                    )

                    // Prune only oldest copies beyond MAX_BACKUPS_TO_KEEP
                    runCatching { pruneOldBackups(token, folderId) }

                    file
                }

                val nowText = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a"))
                lastDriveBackupAt = nowText
                lastDriveBackupMs = nowMs
                if (recordCount >= 0) {
                    lastGoodRecordCount = maxOf(lastGoodRecordCount, recordCount)
                }
                lastGoodSizeBytes = maxOf(lastGoodSizeBytes, byteSize)
                lastGoodTimestampMs = maxOf(lastGoodTimestampMs, nowMs)
                // Only clears dirty if no edit occurred during the upload; otherwise stays dirty for retry!
                dirtyTracker.markUploaded(uploadedGeneration)
                persistDirtyTracker()
                uploaded
            }
        }

    private fun pruneOldBackups(token: String, folderId: String) {
        val list = listBackupsInternal(token, folderId)
        if (list.size > MAX_BACKUPS_TO_KEEP) {
            list.drop(MAX_BACKUPS_TO_KEEP).forEach { old ->
                runCatching {
                    httpRequest("DELETE", "$DRIVE_FILES_API/${old.id}", token)
                }
            }
        }
    }

    private fun listBackupsInternal(token: String, folderId: String): List<DriveBackupFile> {
        val query = "'$folderId' in parents and trashed=false and mimeType='application/json'"
        val encodedQ = URLEncoder.encode(query, "UTF-8")
        val encodedOrder = URLEncoder.encode("modifiedTime desc", "UTF-8")
        val url = "$DRIVE_FILES_API?q=$encodedQ&orderBy=$encodedOrder&pageSize=30&fields=files(id,name,modifiedTime,size)&spaces=drive"
        val resp = httpRequest("GET", url, token)
        val arr = JSONObject(resp).optJSONArray("files") ?: return emptyList()
        val result = mutableListOf<DriveBackupFile>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            result.add(
                DriveBackupFile(
                    id = o.optString("id", ""),
                    name = o.optString("name", "backup.json"),
                    modifiedTime = o.optString("modifiedTime", ""),
                    sizeBytes = o.optString("size", "0").toLongOrNull() ?: 0L
                )
            )
        }
        return result
    }

    suspend fun listBackups(): Result<List<DriveBackupFile>> = withContext(Dispatchers.IO) {
        runCatching {
            withValidToken { token ->
                val folderId = findOrCreateBackupFolder(token)
                listBackupsInternal(token, folderId)
            }
        }
    }

    suspend fun downloadBackup(fileId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            withValidToken { token ->
                httpRequest("GET", "$DRIVE_FILES_API/$fileId?alt=media", token)
            }
        }
    }

    suspend fun deleteBackup(fileId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            withValidToken { token ->
                httpRequest("DELETE", "$DRIVE_FILES_API/$fileId", token)
            }
            Unit
        }
    }

    private fun httpRequest(
        method: String,
        urlStr: String,
        token: String,
        contentType: String? = null,
        body: ByteArray? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Authorization", "Bearer $token")
            if (contentType != null) {
                setRequestProperty("Content-Type", contentType)
            }
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                setFixedLengthStreamingMode(body.size)
            }
        }
        try {
            if (body != null) {
                conn.outputStream.use { it.write(body) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } } ?: ""
            if (code == 401) {
                throw HttpAuthExpiredException()
            }
            if (code !in 200..299) {
                val errMsg = runCatching {
                    JSONObject(text).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                throw IllegalStateException(
                    if (errMsg.isNotBlank()) "Google Drive error ($code): $errMsg"
                    else "Google Drive request failed (HTTP $code)"
                )
            }
            return text
        } finally {
            conn.disconnect()
        }
    }
}
