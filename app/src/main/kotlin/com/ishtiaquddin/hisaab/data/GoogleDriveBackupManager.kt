package com.ishtiaquddin.hisaab.data

import android.accounts.Account
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Immutable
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
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Immutable
data class DriveAccountInfo(
    val email: String,
    val displayName: String
)

@Immutable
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

/**
 * Exponential backoff with a hard retry cap for failed Google Drive auto-backups
 * so offline/quota errors never spin in a 6-second infinite loop.
 */
class DriveRetryBackoff(
    private val baseDelayMs: Long = 6_000L,
    private val maxRetries: Int = 4,
    private val maxDelayMs: Long = 120_000L
) {
    var consecutiveFailures: Int = 0
        private set

    @Synchronized
    fun recordFailure(): Long? {
        consecutiveFailures++
        if (consecutiveFailures > maxRetries) return null
        val shift = (consecutiveFailures - 1).coerceAtMost(10)
        return (baseDelayMs * (1L shl shift)).coerceAtMost(maxDelayMs)
    }

    @Synchronized
    fun recordSuccess() {
        consecutiveFailures = 0
    }

    @Synchronized
    fun reset() {
        consecutiveFailures = 0
    }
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
        private const val RETENTION_DAYS = 30
        internal const val MAX_COPIES_PER_DAY = 3
        internal const val MAX_TOTAL_COPIES = 3
        private const val AUTO_BACKUP_INTERVAL_MS = 24L * 60L * 60L * 1000L // 24 hours
        internal const val MAX_BACKUP_BYTES = 32L * 1024L * 1024L // 32 MiB safety cap
        internal const val MAX_API_JSON_BYTES = 4L * 1024L * 1024L

        /** Computes exact UTF-8 byte length in O(1) extra memory without allocating a ByteArray. */
        internal fun utf8ByteLength(text: String): Long {
            var bytes = 0L
            var i = 0
            val len = text.length
            while (i < len) {
                val c = text[i].code
                when {
                    c < 0x80 -> bytes += 1L
                    c < 0x800 -> bytes += 2L
                    c in 0xD800..0xDBFF && i + 1 < len && text[i + 1].code in 0xDC00..0xDFFF -> {
                        bytes += 4L
                        i++
                    }
                    else -> bytes += 3L
                }
                i++
            }
            return bytes
        }

        internal fun multipartHeaderBytes(boundary: String, metaJson: String): ByteArray =
            ("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metaJson\r\n" +
                "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n")
                .toByteArray(Charsets.UTF_8)

        internal fun multipartFooterBytes(boundary: String): ByteArray =
            "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)

        /**
         * Streams a multipart/related JSON upload directly to [output] in 16 KB chunks,
         * avoiding duplicate full-JSON String or ByteArray copies in memory.
         */
        internal fun streamMultipartBackup(
            output: OutputStream,
            boundary: String,
            metaJson: String,
            jsonContent: String
        ) {
            output.write(multipartHeaderBytes(boundary, metaJson))
            val writer = OutputStreamWriter(output, Charsets.UTF_8)
            val chunkSize = 16_384
            var offset = 0
            val totalChars = jsonContent.length
            while (offset < totalChars) {
                val end = minOf(offset + chunkSize, totalChars)
                writer.write(jsonContent, offset, end - offset)
                offset = end
            }
            writer.flush()
            output.write(multipartFooterBytes(boundary))
            output.flush()
        }

        /**
         * Reads a bounded UTF-8 response stream, rejecting oversized payloads and incomplete downloads
         * when [expectedContentLength] is known.
         */
        internal fun readBoundedStreamText(
            stream: InputStream,
            maxBytes: Long,
            expectedContentLength: Long = -1L
        ): String {
            if (expectedContentLength > maxBytes) {
                throw IllegalStateException("Backup file exceeds maximum supported size (${maxBytes / (1024 * 1024)} MB)")
            }
            val buffer = ByteArray(16_384)
            val out = ByteArrayOutputStream(
                if (expectedContentLength in 1L..262_144L) expectedContentLength.toInt() else 16_384
            )
            var total = 0L
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) {
                    throw IllegalStateException("Backup file exceeds maximum supported size (${maxBytes / (1024 * 1024)} MB)")
                }
                out.write(buffer, 0, read)
            }
            if (expectedContentLength > 0L && total < expectedContentLength) {
                throw IllegalStateException("Incomplete backup download ($total of $expectedContentLength bytes)")
            }
            return out.toString(Charsets.UTF_8.name())
        }

        /**
         * Validates downloaded backup JSON structure and SHA-256 integrity (when present)
         * before returning it to the restore pipeline.
         */
        internal fun validateDownloadedBackupJson(rawText: String) {
            if (rawText.isBlank()) {
                throw IllegalStateException("Downloaded backup is empty")
            }
            BackupManager.parseDesktopV4Json(rawText)
        }

        /** Counts total user records in a state snapshot for auto-backup protection. */
        internal fun countRecords(state: HisaabState): Int =
            state.parties.size +
                state.registerEntries.size +
                state.journalEntries.size +
                state.cashCounts.size +
                state.khataAccounts.size +
                state.khataEntries.size

        internal fun normalizeAccountKey(username: String): String =
            AccountKeyEncoder.encode(username).ifBlank { "default" }

        internal fun legacyAccountKey(username: String): String =
            AccountKeyEncoder.legacySlug(username).ifBlank { "default" }

        internal fun emailPrefKey(username: String): String = "drive_email_${normalizeAccountKey(username)}"
        internal fun namePrefKey(username: String): String = "drive_name_${normalizeAccountKey(username)}"

        internal fun migrateLegacyMapPrefs(store: MutableMap<String, String>, username: String) {
            if (username.isBlank()) return
            val newKey = normalizeAccountKey(username)
            val oldKey = legacyAccountKey(username)
            if (oldKey == newKey) return
            val newEmailKey = "drive_email_$newKey"
            val oldEmailKey = "drive_email_$oldKey"
            if (store.containsKey(newEmailKey) || !store.containsKey(oldEmailKey)) return
            val ownerKey = "drive_legacy_owner_$oldKey"
            val currentOwner = store[ownerKey].orEmpty()
            if (currentOwner.isNotBlank() && currentOwner != newKey) return
            store[newEmailKey] = store[oldEmailKey].orEmpty()
            store["drive_name_$newKey"] = store["drive_name_$oldKey"].orEmpty()
            store[ownerKey] = newKey
        }

        internal fun bindAccountToMap(
            store: MutableMap<String, String>,
            username: String,
            email: String,
            displayName: String
        ) {
            if (username.isBlank()) return
            store[emailPrefKey(username)] = email.trim()
            store[namePrefKey(username)] = displayName.trim().ifBlank { email.trim() }
        }

        internal fun getAccountFromMap(store: Map<String, String>, username: String): DriveAccountInfo? {
            if (username.isBlank()) return null
            val email = store[emailPrefKey(username)]?.trim().orEmpty()
            if (email.isEmpty()) return null
            val name = store[namePrefKey(username)]?.trim().orEmpty().ifBlank { email }
            return DriveAccountInfo(email = email, displayName = name)
        }

        private const val MAX_LIST_PAGES = 20

        internal fun parseDriveListPage(respJson: String): Pair<List<DriveBackupFile>, String?> {
            val root = JSONObject(respJson)
            val arr = root.optJSONArray("files")
            val items = mutableListOf<DriveBackupFile>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    items.add(
                        DriveBackupFile(
                            id = o.optString("id", ""),
                            name = o.optString("name", "backup.json"),
                            modifiedTime = o.optString("modifiedTime", ""),
                            sizeBytes = o.optString("size", "0").toLongOrNull() ?: 0L
                        )
                    )
                }
            }
            val next = root.optString("nextPageToken", "").takeIf { it.isNotBlank() }
            return items to next
        }

        internal fun collectPaginatedBackups(
            maxPages: Int = MAX_LIST_PAGES,
            fetchPage: (pageToken: String?) -> Pair<List<DriveBackupFile>, String?>
        ): List<DriveBackupFile> {
            val all = mutableListOf<DriveBackupFile>()
            var token: String? = null
            var pages = 0
            while (pages < maxPages) {
                val (items, nextToken) = fetchPage(token)
                all.addAll(items)
                pages++
                if (nextToken.isNullOrBlank() || nextToken == token) break
                token = nextToken
            }
            return all
        }

        private val VERSIONED_BACKUP_REGEX =
            Regex("^Hisaab-(.+)-([a-zA-Z0-9_]+)-(\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2})\\.json$", RegexOption.IGNORE_CASE)

        /** Extracts the account username segment from `Hisaab-<username>-...json` filenames. */
        internal fun extractUsernameFromBackupName(fileName: String): String {
            if (!fileName.startsWith("Hisaab-", ignoreCase = true)) return ""
            VERSIONED_BACKUP_REGEX.matchEntire(fileName)?.let { m ->
                val userSeg = m.groupValues[1]
                return if (userSeg.equals("Backup", ignoreCase = true)) "" else userSeg
            }
            val rest = fileName.substringAfter("Hisaab-", "")
            val firstPart = rest.substringBefore('-', "")
            if (firstPart.length == 4 && firstPart.all { it.isDigit() }) return ""
            return firstPart
        }

        /**
         * Selects the latest backup strictly matching [username].
         * NEVER falls back to another user's backup when [username] is non-blank!
         */
        internal fun selectLatestBackupForUser(files: List<DriveBackupFile>, username: String): DriveBackupFile? {
            val safeUser = username.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
            if (safeUser.isEmpty()) return files.firstOrNull()
            return files.firstOrNull { file ->
                val extracted = extractUsernameFromBackupName(file.name)
                if (extracted.isNotEmpty()) {
                    extracted.equals(safeUser, ignoreCase = true)
                } else {
                    file.name.startsWith("Hisaab-$safeUser-", ignoreCase = true)
                }
            }
        }

        /**
         * Per-account auto-backup guard:
         * - Blocks strictly older timestamps or an accidental empty snapshot (0 records) when this SAME account had data.
         * - Allows legitimate deletions (smaller >0 record counts) and account switches (separate per-account limits).
         */
        internal fun shouldAllowAutoBackup(
            candidateRecordCount: Int,
            candidateTimestampMs: Long,
            lastAccountRecordCount: Int,
            lastAccountTimestampMs: Long
        ): Boolean {
            if (candidateRecordCount <= 0 && lastAccountRecordCount > 0) return false
            if (lastAccountTimestampMs > 0L && candidateTimestampMs < lastAccountTimestampMs) return false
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

        internal fun backupPrefixFor(username: String, deviceId: String): String {
            val safeUser = username.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
            val safeDev = deviceId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(12).ifBlank { "dev" }
            return if (safeUser.isNotEmpty()) "Hisaab-$safeUser-$safeDev-" else "Hisaab-Backup-$safeDev-"
        }

        /**
         * Retention policy: keeps strictly the latest [maxTotalCopies] (default 3) backups
         * (also bounded by [maxCopiesPerDay] per day and [retentionDays] age), pruned strictly per
         * (account, device). Other accounts and other devices are NEVER touched.
         * Always preserves at least the newest backup for this (account, device).
         */
        internal fun selectFilesToPrune(
            allFiles: List<DriveBackupFile>,
            username: String,
            deviceId: String,
            nowMs: Long,
            retentionDays: Int = RETENTION_DAYS,
            maxCopiesPerDay: Int = MAX_COPIES_PER_DAY,
            maxTotalCopies: Int = MAX_TOTAL_COPIES
        ): List<DriveBackupFile> {
            val prefix = backupPrefixFor(username, deviceId)
            val matching = allFiles
                .filter { it.name.startsWith(prefix) }
                .sortedByDescending { parseFileTimeMs(it) }
            if (matching.size <= 1) return emptyList()

            val effectiveMaxTotal = maxTotalCopies.coerceAtLeast(1)
            val cutoffMs = nowMs - retentionDays.toLong() * 24L * 60L * 60L * 1000L
            val newestId = matching.first().id
            val dayCounts = HashMap<String, Int>()
            val toDelete = mutableListOf<DriveBackupFile>()
            var keptCount = 0

            for (file in matching) {
                val dayKey = extractDayKey(file)
                if (file.id == newestId) {
                    if (dayKey != null) dayCounts[dayKey] = (dayCounts[dayKey] ?: 0) + 1
                    keptCount++
                    continue
                }
                if (keptCount >= effectiveMaxTotal) {
                    toDelete.add(file)
                    continue
                }
                val ts = parseFileTimeMs(file)
                if (ts < cutoffMs) {
                    toDelete.add(file)
                    continue
                }
                if (dayKey != null) {
                    val count = dayCounts[dayKey] ?: 0
                    if (count >= maxCopiesPerDay) {
                        toDelete.add(file) // Keep up to maxCopiesPerDay newest copies for each day
                        continue
                    } else {
                        dayCounts[dayKey] = count + 1
                    }
                }
                keptCount++
            }
            return toDelete
        }

        private fun parseFileTimeMs(file: DriveBackupFile): Long =
            runCatching { Instant.parse(file.modifiedTime).toEpochMilli() }.getOrDefault(0L)

        private fun extractDayKey(file: DriveBackupFile): String? {
            val match = Regex("(\\d{4}-\\d{2}-\\d{2})").find(file.name)
            if (match != null) return match.groupValues[1]
            return file.modifiedTime.takeIf { it.length >= 10 }?.substring(0, 10)
        }
    }

    private val signInClient: GoogleSignInClient by lazy {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DRIVE_FILE_SCOPE))
            .build()
        GoogleSignIn.getClient(appContext, gso)
    }

    @Volatile
    private var activeHisaabUser: String = prefs.getString("active_hisaab_user", "") ?: ""

    private fun activeUserKey(): String = normalizeAccountKey(activeHisaabUser)

    /**
     * Switches the active Hisaab user so each user ID has its own independent Gmail binding,
     * auto-backup toggle, and last-backup timestamp on shared devices.
     */
    fun setActiveHisaabUser(username: String) {
        val clean = username.trim()
        activeHisaabUser = clean
        prefs.edit().putString("active_hisaab_user", clean).apply()
        if (clean.isNotBlank()) {
            migrateLegacyPerUserPrefsIfNeeded(clean)
            migrateLegacySignInIfNeeded(clean)
        }
        reloadDirtyTrackerForActiveUser()
    }

    private fun migrateLegacyPerUserPrefsIfNeeded(username: String) {
        val newKey = normalizeAccountKey(username)
        val oldKey = legacyAccountKey(username)
        if (oldKey == newKey) return
        if (prefs.contains("drive_email_$newKey") || !prefs.contains("drive_email_$oldKey")) return
        val ownerKey = "drive_legacy_owner_$oldKey"
        val currentOwner = prefs.getString(ownerKey, "").orEmpty()
        if (currentOwner.isNotBlank() && currentOwner != newKey) return
        val editor = prefs.edit().putString(ownerKey, newKey)
        prefs.getString("drive_email_$oldKey", null)?.let { editor.putString("drive_email_$newKey", it) }
        prefs.getString("drive_name_$oldKey", null)?.let { editor.putString("drive_name_$newKey", it) }
        if (prefs.contains("drive_auto_$oldKey")) {
            editor.putBoolean("drive_auto_$newKey", prefs.getBoolean("drive_auto_$oldKey", true))
        }
        prefs.getString("drive_last_at_$oldKey", null)?.let { editor.putString("drive_last_at_$newKey", it) }
        if (prefs.contains("drive_last_ms_$oldKey")) {
            editor.putLong("drive_last_ms_$newKey", prefs.getLong("drive_last_ms_$oldKey", 0L))
        }
        if (prefs.contains("last_count_$oldKey")) {
            editor.putInt("last_count_$newKey", prefs.getInt("last_count_$oldKey", 0))
        }
        if (prefs.contains("last_ts_$oldKey")) {
            editor.putLong("last_ts_$newKey", prefs.getLong("last_ts_$oldKey", 0L))
        }
        editor.apply()
    }

    private fun migrateLegacySignInIfNeeded(username: String) {
        if (prefs.getBoolean("drive_legacy_migrated", false)) return
        val key = normalizeAccountKey(username)
        if (prefs.contains("drive_email_$key")) {
            prefs.edit().putBoolean("drive_legacy_migrated", true).apply()
            return
        }
        val legacyAcct = runCatching { GoogleSignIn.getLastSignedInAccount(appContext) }.getOrNull()
        val email = legacyAcct?.email?.trim().orEmpty()
        val editor = prefs.edit().putBoolean("drive_legacy_migrated", true)
        if (email.isNotEmpty()) {
            editor.putString("drive_email_$key", email)
            editor.putString("drive_name_$key", legacyAcct?.displayName?.trim().orEmpty().ifBlank { email })
        }
        editor.apply()
    }

    var autoBackupEnabled: Boolean
        get() {
            val k = activeUserKey()
            return if (prefs.contains("drive_auto_$k")) prefs.getBoolean("drive_auto_$k", true)
            else prefs.getBoolean("auto_backup_enabled", true)
        }
        set(value) {
            prefs.edit().putBoolean("drive_auto_${activeUserKey()}", value).apply()
        }

    var lastDriveBackupAt: String
        get() = prefs.getString("drive_last_at_${activeUserKey()}", "") ?: ""
        private set(value) {
            prefs.edit().putString("drive_last_at_${activeUserKey()}", value).apply()
        }

    private var dirtyTracker: DriveDirtyTracker = loadDirtyTrackerForKey(activeUserKey())

    private fun loadDirtyTrackerForKey(userKey: String): DriveDirtyTracker {
        val editKey = "drive_edit_gen_$userKey"
        val backedKey = "drive_backed_up_gen_$userKey"
        val dirtyKey = "drive_dirty_$userKey"
        val initialEdit = if (prefs.contains(editKey)) {
            prefs.getLong(editKey, 0L)
        } else if (prefs.getBoolean(dirtyKey, false)) {
            1L
        } else {
            0L
        }
        return DriveDirtyTracker(
            initialEditGen = initialEdit,
            initialBackedUpGen = prefs.getLong(backedKey, 0L)
        )
    }

    private fun reloadDirtyTrackerForActiveUser() {
        dirtyTracker = loadDirtyTrackerForKey(activeUserKey())
    }

    private fun persistDirtyTracker() {
        val k = activeUserKey()
        prefs.edit()
            .putLong("drive_edit_gen_$k", dirtyTracker.editGeneration)
            .putLong("drive_backed_up_gen_$k", dirtyTracker.backedUpGeneration)
            .putBoolean("drive_dirty_$k", dirtyTracker.isDirty())
            .apply()
    }

    private inline fun <T> runCatchingNonFatal(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (ce: kotlinx.coroutines.CancellationException) {
        throw ce
    } catch (t: Throwable) {
        Result.failure(t)
    }

    val deviceId: String
        get() {
            val existing = prefs.getString("device_id", "").orEmpty()
            if (existing.isNotBlank()) return existing
            val created = java.util.UUID.randomUUID().toString().replace("-", "").take(6)
            prefs.edit().putString("device_id", created).apply()
            return created
        }

    private fun getLastAccountRecordCount(username: String): Int =
        prefs.getInt("last_count_${normalizeAccountKey(username)}", 0)

    private fun getLastAccountTimestampMs(username: String): Long =
        prefs.getLong("last_ts_${normalizeAccountKey(username)}", 0L)

    private fun saveAccountBackupMeta(username: String, recordCount: Int, timestampMs: Long) {
        val key = normalizeAccountKey(username)
        prefs.edit()
            .putInt("last_count_$key", recordCount)
            .putLong("last_ts_$key", timestampMs)
            .apply()
    }

    var lastDriveBackupMs: Long
        get() = prefs.getLong("drive_last_ms_${activeUserKey()}", 0L)
        private set(value) {
            prefs.edit().putLong("drive_last_ms_${activeUserKey()}", value).apply()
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

    /**
     * Clears any cached GoogleSignInAccount from another Hisaab user before launching the picker
     * so the new user can choose their own Gmail account.
     */
    suspend fun prepareSignInIntent(): Intent = withContext(Dispatchers.IO) {
        val currentBound = getSignedInAccount()?.email.orEmpty()
        val lastGsa = runCatching { GoogleSignIn.getLastSignedInAccount(appContext) }.getOrNull()
        val lastEmail = lastGsa?.email?.trim().orEmpty()
        if (lastEmail.isNotEmpty() && !lastEmail.equals(currentBound, ignoreCase = true)) {
            runCatchingNonFatal { com.google.android.gms.tasks.Tasks.await(signInClient.signOut()) }
        }
        signInClient.signInIntent
    }

    fun getSignedInAccount(): DriveAccountInfo? {
        if (activeHisaabUser.isBlank()) return null
        val key = activeUserKey()
        val email = prefs.getString("drive_email_$key", "")?.trim().orEmpty()
        if (email.isEmpty()) return null
        val name = prefs.getString("drive_name_$key", "")?.trim().orEmpty().ifBlank { email }
        return DriveAccountInfo(email = email, displayName = name)
    }

    /** Pure per-user binding helpers for unit testing and state management. */
    internal fun bindAccountForUser(username: String, email: String, displayName: String) {
        val key = normalizeAccountKey(username)
        prefs.edit()
            .putBoolean("drive_legacy_migrated", true)
            .putString("drive_email_$key", email.trim())
            .putString("drive_name_$key", displayName.trim().ifBlank { email.trim() })
            .apply()
    }

    fun handleSignInResult(data: Intent?): Result<DriveAccountInfo> {
        return try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val acct: GoogleSignInAccount = task.getResult(ApiException::class.java)
            val email = acct.email?.trim().orEmpty()
            if (email.isEmpty()) {
                Result.failure(IllegalStateException("Google account email could not be read"))
            } else {
                val displayName = acct.displayName?.trim().orEmpty().ifBlank { email }
                if (activeHisaabUser.isNotBlank()) {
                    bindAccountForUser(activeHisaabUser, email, displayName)
                }
                Result.success(
                    DriveAccountInfo(
                        email = email,
                        displayName = displayName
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
        val bound = getSignedInAccount()
        if (activeHisaabUser.isNotBlank()) {
            val key = activeUserKey()
            prefs.edit()
                .putString("drive_email_$key", "")
                .putString("drive_name_$key", "")
                .apply()
        }
        try {
            val acct = bound?.email?.let { Account(it, "com.google") }
                ?: GoogleSignIn.getLastSignedInAccount(appContext)?.account
            if (acct != null) {
                runCatching {
                    val token = GoogleAuthUtil.getToken(appContext, acct, OAUTH_SCOPE)
                    GoogleAuthUtil.clearToken(appContext, token)
                }
            }
        } catch (_: Exception) {
        }
        runCatchingNonFatal { com.google.android.gms.tasks.Tasks.await(signInClient.signOut()) }
    }

    private fun requireAndroidAccount(): Account {
        val bound = getSignedInAccount()
            ?: throw IllegalStateException("Please sign in with Google first.")
        val gsa = runCatching { GoogleSignIn.getLastSignedInAccount(appContext) }.getOrNull()
        if (gsa != null && gsa.email.equals(bound.email, ignoreCase = true) && gsa.account != null) {
            return gsa.account!!
        }
        return Account(bound.email, "com.google")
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
            runCatchingNonFatal {
                val nowMs = System.currentTimeMillis()
                val byteSize = utf8ByteLength(jsonContent)
                if (byteSize > MAX_BACKUP_BYTES) {
                    throw IllegalStateException("Backup exceeds maximum supported size (${MAX_BACKUP_BYTES / (1024 * 1024)} MB)")
                }
                if (isAutoBackup && recordCount >= 0) {
                    val allowed = shouldAllowAutoBackup(
                        candidateRecordCount = recordCount,
                        candidateTimestampMs = nowMs,
                        lastAccountRecordCount = getLastAccountRecordCount(username),
                        lastAccountTimestampMs = getLastAccountTimestampMs(username)
                    )
                    if (!allowed) {
                        throw IllegalStateException("Auto-backup skipped to protect existing backup for this account.")
                    }
                }

                val uploaded = withValidToken { token ->
                    val folderId = findOrCreateBackupFolder(token)
                    val fullStamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
                    // Always create a versioned copy per account and device
                    val fileName = buildVersionedBackupFileName(username, deviceId, fullStamp)

                    val boundary = "hisaab_drive_boundary_${System.currentTimeMillis()}"
                    val metaJson = JSONObject().apply {
                        put("name", fileName)
                        put("mimeType", "application/json")
                        put("parents", JSONArray().put(folderId))
                    }.toString()

                    val headerLen = multipartHeaderBytes(boundary, metaJson).size.toLong()
                    val footerLen = multipartFooterBytes(boundary).size.toLong()
                    val totalBytes = headerLen + byteSize + footerLen

                    val resp = httpStreamRequest(
                        method = "POST",
                        urlStr = "$DRIVE_UPLOAD_API?uploadType=multipart&fields=id,name,modifiedTime,size",
                        token = token,
                        contentType = "multipart/related; boundary=$boundary",
                        fixedContentLength = totalBytes,
                        maxResponseBytes = MAX_API_JSON_BYTES
                    ) { out ->
                        streamMultipartBackup(out, boundary, metaJson, jsonContent)
                    }
                    val obj = JSONObject(resp)
                    val file = DriveBackupFile(
                        id = obj.getString("id"),
                        name = obj.optString("name", fileName),
                        modifiedTime = obj.optString("modifiedTime", Instant.now().toString()),
                        sizeBytes = obj.optString("size", byteSize.toString()).toLongOrNull() ?: byteSize
                    )

                    // Auto-delete older backups, keeping only the latest 3 copies for this (account, device)
                    runCatching { pruneOldBackups(token, folderId, username, deviceId, nowMs) }

                    file
                }

                val nowText = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a"))
                lastDriveBackupAt = nowText
                lastDriveBackupMs = nowMs
                if (recordCount >= 0) {
                    // Store latest per-account count (NOT all-time max) so deletions never block future backups
                    saveAccountBackupMeta(username, recordCount, nowMs)
                }
                // Only clears dirty if no edit occurred during the upload; otherwise stays dirty for retry!
                dirtyTracker.markUploaded(uploadedGeneration)
                persistDirtyTracker()
                uploaded
            }
        }

    private fun pruneOldBackups(token: String, folderId: String, username: String, devId: String, nowMs: Long) {
        val list = listBackupsInternal(token, folderId)
        val stale = selectFilesToPrune(list, username, devId, nowMs, RETENTION_DAYS)
        stale.forEach { old ->
            runCatching {
                httpRequest("DELETE", "$DRIVE_FILES_API/${old.id}", token)
            }
        }
    }

    private fun listBackupsInternal(token: String, folderId: String): List<DriveBackupFile> {
        val query = "'$folderId' in parents and trashed=false and mimeType='application/json'"
        val encodedQ = URLEncoder.encode(query, "UTF-8")
        val encodedOrder = URLEncoder.encode("modifiedTime desc", "UTF-8")
        val baseUrl = "$DRIVE_FILES_API?q=$encodedQ&orderBy=$encodedOrder&pageSize=100&fields=nextPageToken,files(id,name,modifiedTime,size)&spaces=drive"
        return collectPaginatedBackups { pageToken ->
            val url = if (pageToken.isNullOrBlank()) baseUrl else "$baseUrl&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}"
            val resp = httpRequest("GET", url, token)
            parseDriveListPage(resp)
        }
    }

    suspend fun listBackups(): Result<List<DriveBackupFile>> = withContext(Dispatchers.IO) {
        runCatchingNonFatal {
            withValidToken { token ->
                val folderId = findOrCreateBackupFolder(token)
                listBackupsInternal(token, folderId)
            }
        }
    }

    suspend fun downloadBackup(fileId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatchingNonFatal {
            withValidToken { token ->
                val raw = httpRequest(
                    method = "GET",
                    urlStr = "$DRIVE_FILES_API/$fileId?alt=media",
                    token = token,
                    maxResponseBytes = MAX_BACKUP_BYTES
                )
                validateDownloadedBackupJson(raw)
                raw
            }
        }
    }

    suspend fun deleteBackup(fileId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatchingNonFatal {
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
        extraHeaders: Map<String, String> = emptyMap(),
        maxResponseBytes: Long = MAX_API_JSON_BYTES
    ): String = httpStreamRequest(
        method = method,
        urlStr = urlStr,
        token = token,
        contentType = contentType,
        fixedContentLength = body?.size?.toLong() ?: -1L,
        extraHeaders = extraHeaders,
        maxResponseBytes = maxResponseBytes,
        writer = body?.let { bytes -> { out -> out.write(bytes) } }
    )

    private fun httpStreamRequest(
        method: String,
        urlStr: String,
        token: String,
        contentType: String? = null,
        fixedContentLength: Long = -1L,
        extraHeaders: Map<String, String> = emptyMap(),
        maxResponseBytes: Long = MAX_API_JSON_BYTES,
        writer: ((OutputStream) -> Unit)? = null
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
            if (writer != null) {
                doOutput = true
                if (fixedContentLength >= 0L) {
                    setFixedLengthStreamingMode(fixedContentLength)
                } else {
                    setChunkedStreamingMode(16_384)
                }
            }
        }
        try {
            if (writer != null) {
                conn.outputStream.use { writer(it) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val expectedLen = if (code in 200..299) conn.contentLengthLong else -1L
            val cap = if (code in 200..299) maxResponseBytes else MAX_API_JSON_BYTES
            val text = stream?.use { readBoundedStreamText(it, maxBytes = cap, expectedContentLength = expectedLen) } ?: ""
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
