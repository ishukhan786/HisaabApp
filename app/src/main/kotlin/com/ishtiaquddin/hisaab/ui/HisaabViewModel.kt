package com.ishtiaquddin.hisaab.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.messaging.FirebaseMessaging
import com.ishtiaquddin.hisaab.data.AdminUserSummary
import com.ishtiaquddin.hisaab.data.AppSettings
import com.ishtiaquddin.hisaab.data.BackupManager
import com.ishtiaquddin.hisaab.data.BackupPreview
import com.ishtiaquddin.hisaab.data.ChatDecryptionResult
import com.ishtiaquddin.hisaab.data.ChatE2EECrypto
import com.ishtiaquddin.hisaab.data.ChatEncryptionMode
import com.ishtiaquddin.hisaab.data.ChatMessageItem
import com.ishtiaquddin.hisaab.data.ChatNotificationWorker
import com.ishtiaquddin.hisaab.data.ChatSoundPlayer
import com.ishtiaquddin.hisaab.data.ChatThreadSummary
import com.ishtiaquddin.hisaab.data.CloudSyncManager
import com.ishtiaquddin.hisaab.data.PeerKeyPinStatus
import com.ishtiaquddin.hisaab.data.DailySummaryRow
import com.ishtiaquddin.hisaab.data.DriveAccountInfo
import com.ishtiaquddin.hisaab.data.DriveBackupFile
import com.ishtiaquddin.hisaab.data.DriveRecoverableAuthException
import com.ishtiaquddin.hisaab.data.DriveRetryBackoff
import com.ishtiaquddin.hisaab.data.GoogleDriveBackupManager
import com.ishtiaquddin.hisaab.data.HisaabDbHelper
import com.ishtiaquddin.hisaab.data.HisaabRepository
import com.ishtiaquddin.hisaab.data.HisaabState
import com.ishtiaquddin.hisaab.data.JournalEntry
import com.ishtiaquddin.hisaab.data.KhataAccount
import com.ishtiaquddin.hisaab.data.KhataEntry
import com.ishtiaquddin.hisaab.data.PusherChatSocket
import com.ishtiaquddin.hisaab.data.RegisterEntry
import com.ishtiaquddin.hisaab.data.SecureCredentialStore
import com.ishtiaquddin.hisaab.data.UNASSIGNED_PARTY_KEY
import com.ishtiaquddin.hisaab.util.UrduUtils
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class MainTab { DASHBOARD, REGISTER, JOURNAL, KHATA, ADMIN, CHAT, SETTINGS }
enum class DateFilterMode { DAY, RANGE, ALL }
enum class KhataFilterTab { ALL, RECEIVABLES, PAYABLES, OVERDUE }

/**
 * Maintains an in-app tab history stack so hardware/gesture Back navigates to the previous
 * screen/tab instead of immediately minimizing the app.
 */
internal class TabBackStack(initialTab: MainTab = MainTab.DASHBOARD) {
    private val history = ArrayDeque<MainTab>()
    var currentTab: MainTab = initialTab
        private set

    fun navigateTo(tab: MainTab) {
        if (tab == currentTab) return
        if (history.lastOrNull() != currentTab) {
            history.addLast(currentTab)
            while (history.size > 20) history.removeFirst()
        }
        currentTab = tab
    }

    /** Pops the previous tab, or falls back to DASHBOARD if not already there. Returns null at root. */
    fun popBack(): MainTab? {
        if (history.isNotEmpty()) {
            val prev = history.removeLast()
            currentTab = prev
            return prev
        }
        if (currentTab != MainTab.DASHBOARD) {
            currentTab = MainTab.DASHBOARD
            return MainTab.DASHBOARD
        }
        return null
    }

    fun reset(tab: MainTab = MainTab.DASHBOARD) {
        history.clear()
        currentTab = tab
    }
}

data class UiFilters(
    val activeTab: MainTab = MainTab.DASHBOARD,
    val registerDate: String = UrduUtils.todayIso(),
    val dateFilterMode: DateFilterMode = DateFilterMode.DAY,
    val rangeFrom: String = UrduUtils.todayIso(),
    val rangeTo: String = UrduUtils.todayIso(),
    val registerSearch: String = "",
    val selectedParty: String? = null, // null = تمام پارٹیاں
    val journalDate: String = UrduUtils.todayIso(),
    val selectedKhataId: String? = null,
    val khataSearch: String = "",
    val khataFilterTab: KhataFilterTab = KhataFilterTab.ALL
)

/**
 * Capabilities available when a signed-in user's token is missing or expired (re-login state).
 */
internal data class ReLoginCapabilities(
    val requiresReLogin: Boolean,
    val lockUsernameToCurrentUser: Boolean,
    val allowOfflineReadOnly: Boolean,
    val allowOfflineJsonExport: Boolean
) {
    companion object {
        fun resolve(isLoggedIn: Boolean, hasValidToken: Boolean): ReLoginCapabilities {
            val expired = isLoggedIn && !hasValidToken
            return ReLoginCapabilities(
                requiresReLogin = expired,
                lockUsernameToCurrentUser = expired,
                allowOfflineReadOnly = expired,
                allowOfflineJsonExport = expired
            )
        }
    }
}

/**
 * Pure guard for offline read-only mode so every mutation in the ViewModel is blocked
 * consistently when the session token is missing/expired and the user chose offline view.
 */
internal object WriteGuard {
    const val READ_ONLY_ERROR_EN =
        "Offline read-only mode is active. Sign in again to add, edit, delete, restore, or import data."
    const val READ_ONLY_ERROR_UR =
        "آف لائن ریڈ اونلی موڈ فعال ہے۔ اندراج شامل، ترمیم، حذف، بحال یا امپورٹ کرنے کے لیے دوبارہ لاگ ان کریں۔"

    fun checkWritable(isOfflineReadOnly: Boolean, isEnglish: Boolean = true): Result<Unit> =
        if (isOfflineReadOnly) {
            Result.failure(IllegalStateException(if (isEnglish) READ_ONLY_ERROR_EN else READ_ONLY_ERROR_UR))
        } else {
            Result.success(Unit)
        }
}

internal class UnsyncedLogoutWarningRequiredException(message: String) : IllegalStateException(message)

/**
 * Coordinates safe logout: flushes pending inputs, syncs to Cloud, and backs up to Google Drive.
 * Never wipes local data if either Cloud sync or Google Drive backup fails,
 * OR if unsynced changes exist while cloud sync is unavailable (without re-login or 2nd warning),
 * OR if local data exists and NEITHER sync nor Drive backup succeeded without an exported backup.
 */
internal object LogoutCoordinator {
    /** Counts ALL user-created local data collections, including parties and cashCounts. */
    fun hasLocalData(state: HisaabState): Boolean =
        state.parties.isNotEmpty() ||
            state.registerEntries.isNotEmpty() ||
            state.journalEntries.isNotEmpty() ||
            state.cashCounts.isNotEmpty() ||
            state.khataAccounts.isNotEmpty() ||
            state.khataEntries.isNotEmpty()

    suspend fun executeSafeLogout(
        hasLocalData: Boolean = true,
        shouldSyncCloud: Boolean,
        shouldBackupDrive: Boolean,
        hasExportedBackup: Boolean = false,
        hasUnsyncedChanges: Boolean = false,
        cloudSyncAvailable: Boolean = shouldSyncCloud,
        acknowledgedUnsyncedRisk: Boolean = false,
        flushPendingInputs: suspend () -> Unit,
        syncCloud: suspend () -> Result<Unit>,
        backupDrive: suspend () -> Result<Unit>,
        clearLocalAndSignOut: suspend () -> Unit
    ): Result<Unit> {
        flushPendingInputs()
        if (hasUnsyncedChanges && !cloudSyncAvailable && !acknowledgedUnsyncedRisk) {
            return Result.failure(
                UnsyncedLogoutWarningRequiredException(
                    "You have unsynced local changes and cloud sync is unavailable. Sign in to sync first, or confirm the second warning to continue."
                )
            )
        }
        var cloudSynced = false
        var driveBackedUp = false

        if (shouldSyncCloud) {
            val syncRes = syncCloud()
            if (syncRes.isFailure) {
                return Result.failure(
                    syncRes.exceptionOrNull() ?: IllegalStateException("Cloud sync failed before logout")
                )
            }
            cloudSynced = true
        }
        if (shouldBackupDrive) {
            val driveRes = backupDrive()
            if (driveRes.isFailure) {
                return Result.failure(
                    driveRes.exceptionOrNull() ?: IllegalStateException("Google Drive backup failed before logout")
                )
            }
            driveBackedUp = true
        }
        if (hasLocalData && !cloudSynced && !driveBackedUp && !hasExportedBackup) {
            return Result.failure(
                IllegalStateException("Neither Cloud sync nor Google Drive backup is active. Please export a local JSON backup before logging out.")
            )
        }
        clearLocalAndSignOut()
        return Result.success(Unit)
    }

    /**
     * Awaits bounded FCM token unregister while the authenticated session is still valid,
     * then clears local credentials via [performLogout]. Network/unregister errors never block logout.
     */
    suspend fun unregisterFcmThenLogout(
        unregisterFcm: suspend () -> Result<Unit>,
        performLogout: () -> Unit
    ) {
        try {
            unregisterFcm()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Logout must still complete if FCM unregister fails or network is unavailable.
        } finally {
            performLogout()
        }
    }
}

/**
 * Debounces rapid per-key updates independently so editing key B never cancels key A's pending save.
 */
internal class PerDateDebouncer(
    private val scope: CoroutineScope,
    private val delayMs: Long
) {
    private val jobs = LinkedHashMap<String, Job>()
    private val pendingActions = LinkedHashMap<String, suspend () -> Unit>()

    @Synchronized
    fun schedule(key: String, action: suspend () -> Unit) {
        jobs[key]?.cancel()
        pendingActions[key] = action
        jobs[key] = scope.launch {
            delay(delayMs)
            val toRun = synchronized(this@PerDateDebouncer) {
                jobs.remove(key)
                pendingActions.remove(key)
            }
            toRun?.invoke()
        }
    }

    suspend fun flushAll() {
        val actions = synchronized(this) {
            jobs.values.forEach { it.cancel() }
            jobs.clear()
            val copy = pendingActions.values.toList()
            pendingActions.clear()
            copy
        }
        actions.forEach { it() }
    }

    @Synchronized
    fun cancelAll() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        pendingActions.clear()
    }
}

internal object OfflineAccessPolicy {
    /**
     * Determines whether the app is in read-only mode.
     * - Normal active session: writable (false)
     * - PIN-verified offline full mode or PIN-protected local offline mode: writable (false)
     * - Expired session in unverified read-only fallback: read-only (true)
     */
    fun isReadOnly(
        needsReLogin: Boolean,
        offlineReadOnlyMode: Boolean,
        offlinePinUnlocked: Boolean,
        isLocalOfflineMode: Boolean
    ): Boolean {
        if (isLocalOfflineMode || offlinePinUnlocked) return false
        return needsReLogin && offlineReadOnlyMode
    }

    /**
     * Determines whether LoginScreen should be shown instead of the main workspace.
     */
    fun shouldShowLoginScreen(
        isLoggedIn: Boolean,
        needsReLogin: Boolean,
        offlineReadOnlyMode: Boolean,
        offlinePinUnlocked: Boolean,
        isLocalOfflineMode: Boolean,
        promptingCloudSignIn: Boolean = false
    ): Boolean {
        if (promptingCloudSignIn) return true
        if (isLocalOfflineMode) return false
        if (!isLoggedIn) return true
        return needsReLogin && !offlineReadOnlyMode && !offlinePinUnlocked
    }
}

internal object AppLockPolicy {
    const val EXTERNAL_FLOW_GRACE_MS = 5 * 60 * 1000L
    const val DEFAULT_AUTO_LOCK_TIMEOUT_MS = 5 * 60 * 1000L // 5 minutes default

    fun shouldLockOnForegroundReturn(
        isLoggedIn: Boolean,
        appLockEnabled: Boolean,
        hasPin: Boolean,
        wasBackgrounded: Boolean,
        externalFlowSuppressed: Boolean,
        elapsedBackgroundMs: Long,
        autoLockTimeoutMs: Long = 0L
    ): Boolean {
        if (!isLoggedIn || !appLockEnabled || !hasPin || !wasBackgrounded) return false
        if (externalFlowSuppressed && elapsedBackgroundMs in 0L..EXTERNAL_FLOW_GRACE_MS) return false
        if (autoLockTimeoutMs > 0L && elapsedBackgroundMs in 0L until autoLockTimeoutMs) return false
        return true
    }

    fun shouldLockOnColdStart(
        isLoggedIn: Boolean,
        appLockEnabled: Boolean,
        autoLockTimeoutMs: Long,
        lastUnlockedActiveMs: Long,
        nowMs: Long
    ): Boolean {
        if (!isLoggedIn || !appLockEnabled) return false
        if (autoLockTimeoutMs <= 0L || lastUnlockedActiveMs <= 0L) return true
        val elapsed = nowMs - lastUnlockedActiveMs
        return elapsed < 0L || elapsed >= autoLockTimeoutMs
    }
}

internal object OfflinePasswordVerifier {
    private const val PREFIX = "PBKDF2_V1:"
    private const val ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    fun createHash(username: String, password: String): String {
        val salt = ByteArray(SALT_BYTES).also { java.security.SecureRandom().nextBytes(it) }
        val derived = deriveKey(username, password, salt)
        val b64Salt = java.util.Base64.getEncoder().encodeToString(salt)
        val b64Key = java.util.Base64.getEncoder().encodeToString(derived)
        return "$PREFIX$b64Salt:$b64Key"
    }

    fun verify(username: String, password: String, storedHash: String): Boolean {
        if (username.isBlank() || password.isEmpty() || !storedHash.startsWith(PREFIX)) return false
        val parts = storedHash.removePrefix(PREFIX).split(':')
        if (parts.size != 2) return false
        val salt = runCatching { java.util.Base64.getDecoder().decode(parts[0]) }.getOrNull() ?: return false
        val expected = runCatching { java.util.Base64.getDecoder().decode(parts[1]) }.getOrNull() ?: return false
        if (salt.size != SALT_BYTES || expected.size != KEY_BITS / 8) return false
        val actual = deriveKey(username, password, salt)
        return java.security.MessageDigest.isEqual(actual, expected)
    }

    private fun deriveKey(username: String, password: String, salt: ByteArray): ByteArray {
        val boundInput = "${username.trim().lowercase(java.util.Locale.ENGLISH)}:$password".toCharArray()
        val spec = javax.crypto.spec.PBEKeySpec(boundInput, salt, ITERATIONS, KEY_BITS)
        return try {
            javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
            boundInput.fill('\u0000')
        }
    }
}

internal object PinAttemptLimiter {
    fun lockoutDelayMsForFailures(failedAttempts: Int): Long = when {
        failedAttempts < 3 -> 0L
        failedAttempts == 3 -> 15_000L
        failedAttempts == 4 -> 30_000L
        failedAttempts == 5 -> 60_000L
        failedAttempts == 6 -> 300_000L
        else -> 900_000L
    }

    fun remainingLockoutMs(lockoutUntilMs: Long, nowMs: Long): Long =
        if (lockoutUntilMs > nowMs) lockoutUntilMs - nowMs else 0L

    fun recordFailure(currentFailures: Int, nowMs: Long): Pair<Int, Long> {
        val nextFailures = currentFailures + 1
        val delayMs = lockoutDelayMsForFailures(nextFailures)
        val lockoutUntil = if (delayMs > 0L) nowMs + delayMs else 0L
        return nextFailures to lockoutUntil
    }
}

class HisaabViewModel(application: Application) : AndroidViewModel(application) {

    val repository = HisaabRepository(application)
    private val cloudSync = CloudSyncManager(application)
    private val driveBackup = GoogleDriveBackupManager(application)
    val state: StateFlow<HisaabState> = repository.state

    private val _filters = MutableStateFlow(UiFilters())
    val filters: StateFlow<UiFilters> = _filters.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _pendingRestore = MutableStateFlow<Pair<HisaabState, BackupPreview>?>(null)
    val pendingRestore: StateFlow<Pair<HisaabState, BackupPreview>?> = _pendingRestore.asStateFlow()

    private val uiPrefs = application.getSharedPreferences("hisaab_ui_prefs", android.content.Context.MODE_PRIVATE)
    private val _isEnglish = MutableStateFlow(uiPrefs.getBoolean("is_english", false))
    val isEnglish: StateFlow<Boolean> = _isEnglish.asStateFlow()

    private val _usePakistaniCommas = MutableStateFlow(
        uiPrefs.getBoolean("use_pakistani_commas", true).also { UrduUtils.usePakistaniCommas = it }
    )
    val usePakistaniCommas: StateFlow<Boolean> = _usePakistaniCommas.asStateFlow()

    fun setUsePakistaniCommas(pakistani: Boolean) {
        UrduUtils.usePakistaniCommas = pakistani
        _usePakistaniCommas.value = pakistani
        uiPrefs.edit().putBoolean("use_pakistani_commas", pakistani).apply()
    }

    fun setEnglishLanguage(english: Boolean) {
        _isEnglish.value = english
        uiPrefs.edit().putBoolean("is_english", english).apply()
    }

    fun toggleLanguage() {
        setEnglishLanguage(!_isEnglish.value)
    }

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(cloudSync.isLoggedIn)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _needsReLogin = MutableStateFlow(cloudSync.needsReLogin)
    val needsReLogin: StateFlow<Boolean> = _needsReLogin.asStateFlow()

    private val _offlineReadOnlyMode = MutableStateFlow(false)
    val offlineReadOnlyMode: StateFlow<Boolean> = _offlineReadOnlyMode.asStateFlow()

    // Never kick an already-signed-in user out to a Session Expired wall; keep full offline access active
    private val _offlinePinUnlocked = MutableStateFlow(cloudSync.isLoggedIn && cloudSync.needsReLogin)
    val offlinePinUnlocked: StateFlow<Boolean> = _offlinePinUnlocked.asStateFlow()

    private val _promptingCloudSignIn = MutableStateFlow(false)
    val promptingCloudSignIn: StateFlow<Boolean> = _promptingCloudSignIn.asStateFlow()

    fun enterOfflineReadOnlyMode() {
        if (_isLoggedIn.value && _needsReLogin.value) {
            _offlineReadOnlyMode.value = true
            _offlinePinUnlocked.value = false
            _promptingCloudSignIn.value = false
        }
    }

    /**
     * Allows a previously signed-in user whose session expired (e.g. MongoDB server down)
     * to unlock FULL offline accounting access after verifying their App Lock PIN.
     */
    fun enterOfflineFullModeWithExistingPin() {
        if (!_appLockEnabled.value) return
        if (_isLoggedIn.value && _needsReLogin.value) {
            _offlineReadOnlyMode.value = false
            _offlinePinUnlocked.value = true
            _promptingCloudSignIn.value = false
            // Always require actual AppLockPinScreen verification before revealing workspace
            _isAppLocked.value = true
        }
    }

    /**
     * Sets an encrypted App Lock PIN (Android Keystore-backed) and activates PIN-protected
     * Offline Full Mode — works both when session expired and when starting fresh while MongoDB is down.
     */
    fun setupPinAndEnterOfflineFullMode(pin: String, localName: String = ""): Result<Unit> {
        val pinRes = setAppLockPin(pin)
        if (pinRes.isFailure) return pinRes
        _offlineReadOnlyMode.value = false
        _promptingCloudSignIn.value = false
        if (_isLoggedIn.value && _needsReLogin.value) {
            _offlinePinUnlocked.value = true
        } else if (!_isLoggedIn.value) {
            val cleanName = localName.trim().ifBlank { "Offline" }
            appLockPrefs.edit()
                .putBoolean("local_offline_mode", true)
                .putString("local_offline_username", cleanName)
                .apply()
            _isLocalOfflineMode.value = true
            if (_loggedInUsername.value.isBlank()) {
                _loggedInUsername.value = cleanName
            }
        }
        return Result.success(Unit)
    }

    fun openReLoginPrompt() {
        _offlineReadOnlyMode.value = false
        _offlinePinUnlocked.value = false
        _promptingCloudSignIn.value = true
    }

    fun cancelCloudSignInPrompt() {
        if (_isLocalOfflineMode.value || _isLoggedIn.value) {
            _promptingCloudSignIn.value = false
            if (_isLoggedIn.value && _needsReLogin.value) {
                _offlinePinUnlocked.value = true
            }
        }
    }

    private fun isOfflineReadOnlyActive(): Boolean = OfflineAccessPolicy.isReadOnly(
        needsReLogin = _needsReLogin.value,
        offlineReadOnlyMode = _offlineReadOnlyMode.value,
        offlinePinUnlocked = _offlinePinUnlocked.value,
        isLocalOfflineMode = _isLocalOfflineMode.value
    )

    private fun guardWritable(onError: ((String) -> Unit)? = null): Boolean {
        val err = WriteGuard.checkWritable(isOfflineReadOnlyActive(), _isEnglish.value).exceptionOrNull()
            ?: return true
        val message = err.message ?: WriteGuard.READ_ONLY_ERROR_EN
        showMessage(message)
        onError?.invoke(message)
        return false
    }

    private val _hasExportedBackup = MutableStateFlow(false)
    val hasExportedBackup: StateFlow<Boolean> = _hasExportedBackup.asStateFlow()

    private val _isAdmin = MutableStateFlow(cloudSync.isAdmin)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _loggedInUsername = MutableStateFlow(cloudSync.loggedInUsername)
    val loggedInUsername: StateFlow<String> = _loggedInUsername.asStateFlow()

    private val _adminUsers = MutableStateFlow<List<AdminUserSummary>>(emptyList())
    val adminUsers: StateFlow<List<AdminUserSummary>> = _adminUsers.asStateFlow()

    private val _adminLoading = MutableStateFlow(false)
    val adminLoading: StateFlow<Boolean> = _adminLoading.asStateFlow()

    private val _inspectedUser = MutableStateFlow<Pair<String, HisaabState?>?>(null)
    val inspectedUser: StateFlow<Pair<String, HisaabState?>?> = _inspectedUser.asStateFlow()

    private val _isLoggingIn = MutableStateFlow(false)
    val isLoggingIn: StateFlow<Boolean> = _isLoggingIn.asStateFlow()

    private val _isLoggingOut = MutableStateFlow(false)
    val isLoggingOut: StateFlow<Boolean> = _isLoggingOut.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    private val _syncConflicts = MutableStateFlow<List<String>>(emptyList())
    val syncConflicts: StateFlow<List<String>> = _syncConflicts.asStateFlow()

    fun dismissSyncConflicts() {
        _syncConflicts.value = emptyList()
    }

    // --- App Lock (PIN stored encrypted via AndroidKeyStore + persistent brute-force lockout) ---
    private val appLockPrefs = application.getSharedPreferences("hisaab_app_lock", android.content.Context.MODE_PRIVATE)
    private val _isLocalOfflineMode = MutableStateFlow(
        !cloudSync.isLoggedIn && appLockPrefs.getBoolean("local_offline_mode", false)
    )
    val isLocalOfflineMode: StateFlow<Boolean> = _isLocalOfflineMode.asStateFlow()

    private val _appLockEnabled = MutableStateFlow(appLockPrefs.getBoolean("enabled", false))
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()

    private val _appLockTimeoutMs = MutableStateFlow(
        appLockPrefs.getLong("auto_lock_timeout_ms", AppLockPolicy.DEFAULT_AUTO_LOCK_TIMEOUT_MS)
    )
    val appLockTimeoutMs: StateFlow<Long> = _appLockTimeoutMs.asStateFlow()

    fun setAppLockTimeoutMs(timeoutMs: Long) {
        val safe = timeoutMs.coerceIn(0L, 30 * 60 * 1000L)
        _appLockTimeoutMs.value = safe
        val editor = appLockPrefs.edit().putLong("auto_lock_timeout_ms", safe)
        if (safe == 0L) editor.putLong("last_unlocked_active_ms", 0L)
        editor.apply()
    }

    private fun recordUnlockedActivityTimestamp(nowMs: Long = System.currentTimeMillis()) {
        appLockPrefs.edit().putLong("last_unlocked_active_ms", nowMs).apply()
    }

    private fun clearUnlockedActivityTimestamp() {
        appLockPrefs.edit().putLong("last_unlocked_active_ms", 0L).apply()
    }

    // Fail-closed without blocking cold startup on Android Keystore IPC; honors auto-lock grace window
    private val _isAppLocked = MutableStateFlow(
        AppLockPolicy.shouldLockOnColdStart(
            isLoggedIn = cloudSync.isLoggedIn || _isLocalOfflineMode.value,
            appLockEnabled = appLockPrefs.getBoolean("enabled", false),
            autoLockTimeoutMs = _appLockTimeoutMs.value,
            lastUnlockedActiveMs = appLockPrefs.getLong("last_unlocked_active_ms", 0L),
            nowMs = System.currentTimeMillis()
        )
    )
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _appLockFailedAttempts = MutableStateFlow(appLockPrefs.getInt("pin_failed_attempts", 0))
    val appLockFailedAttempts: StateFlow<Int> = _appLockFailedAttempts.asStateFlow()

    private val _appLockoutUntilMs = MutableStateFlow(appLockPrefs.getLong("pin_lockout_until_ms", 0L))
    val appLockoutUntilMs: StateFlow<Long> = _appLockoutUntilMs.asStateFlow()

    private var wasBackgroundedForLock = false
    private var backgroundedAtMs = 0L
    private var suppressNextBackgroundLock = false

    /**
     * Call immediately before launching an in-app external flow (file picker, photo picker,
     * Google Sign-In, Drive consent, or runtime permission prompt) so returning from it does
     * not falsely re-lock the app.
     */
    fun suppressNextAppLockForExternalFlow() {
        suppressNextBackgroundLock = true
    }

    private fun resetPinAttempts() {
        appLockPrefs.edit()
            .putInt("pin_failed_attempts", 0)
            .putLong("pin_lockout_until_ms", 0L)
            .commit()
        _appLockFailedAttempts.value = 0
        _appLockoutUntilMs.value = 0L
    }

    fun setAppLockPin(pin: String): Result<Unit> {
        val clean = UrduUtils.normalizeDigits(pin).trim()
        if (clean.length < 4 || clean.length > 8 || !clean.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException(msg("ایپ لاک پن 4 سے 8 ہندسوں کا ہونا چاہیے", "App Lock PIN must be 4 to 8 digits")))
        }
        return SecureCredentialStore.putSecret(appLockPrefs, "pin_sec", clean).map {
            appLockPrefs.edit().putBoolean("enabled", true).apply()
            resetPinAttempts()
            recordUnlockedActivityTimestamp()
            _appLockEnabled.value = true
            _isAppLocked.value = false
            showMessage(msg("✓ ایپ لاک پن فعال ہو گیا", "✓ App Lock PIN enabled"))
        }
    }

    fun disableAppLock() {
        SecureCredentialStore.removeSecret(appLockPrefs, "pin_sec")
        appLockPrefs.edit().putBoolean("enabled", false).apply()
        clearUnlockedActivityTimestamp()
        resetPinAttempts()
        _appLockEnabled.value = false
        _isAppLocked.value = false
        showMessage(msg("ایپ لاک بند کر دیا گیا", "App Lock disabled"))
    }

    /**
     * Forgot-PIN recovery:
     * 1. First attempts online password verification against the server.
     * 2. If the server is unreachable / down, falls back to the local Android Keystore-backed
     *    PBKDF2-SHA256 salted password hash saved at the last online login.
     * 3. Never falls back if the server explicitly rejected the password as invalid.
     * 4. Enforces [PinAttemptLimiter] lockout and never deletes any local accounting data.
     */
    fun resetAppLockPinWithAccountPassword(
        password: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        val nowMs = System.currentTimeMillis()
        val remaining = PinAttemptLimiter.remainingLockoutMs(_appLockoutUntilMs.value, nowMs)
        if (remaining > 0L) {
            val sec = (remaining + 999L) / 1000L
            onResult(Result.failure(IllegalStateException(msg("براہ کرم $sec سیکنڈ انتظار کریں", "Please wait ${sec}s before trying again"))))
            return
        }
        val currentUser = _loggedInUsername.value.trim()
        if (!_isLoggedIn.value || currentUser.isBlank()) {
            onResult(Result.failure(IllegalStateException(msg("کلاؤڈ اکاؤنٹ لاگ ان نہیں ہے", "No signed-in cloud account available"))))
            return
        }
        if (password.isBlank()) {
            onResult(Result.failure(IllegalArgumentException(msg("اپنا اکاؤنٹ پاس ورڈ درج کریں", "Please enter your account password"))))
            return
        }
        viewModelScope.launch {
            val res = cloudSync.loginWithCredentials(currentUser, password)
            res.fold(
                onSuccess = {
                    val freshHash = withContext(Dispatchers.Default) {
                        OfflinePasswordVerifier.createHash(currentUser, password)
                    }
                    SecureCredentialStore.putSecret(appLockPrefs, "offline_pwd_hash", freshHash)
                    SecureCredentialStore.removeSecret(appLockPrefs, "pin_sec")
                    appLockPrefs.edit().putBoolean("enabled", false).apply()
                    resetPinAttempts()
                    _appLockEnabled.value = false
                    _isAppLocked.value = false
                    _needsReLogin.value = false
                    _offlineReadOnlyMode.value = false
                    _offlinePinUnlocked.value = false
                    _promptingCloudSignIn.value = false
                    chatSounds.playPinUnlock()
                    showMessage(
                        msg(
                            "✓ اکاؤنٹ تصدیق ہو گیا — ایپ لاک پن ہٹا دیا گیا، ترتیبات سے نیا پن سیٹ کر سکتے ہیں",
                            "✓ Account verified — App Lock PIN cleared. You can set a new PIN in Settings."
                        )
                    )
                    onResult(Result.success(Unit))
                },
                onFailure = { err ->
                    val errText = err.message.orEmpty()
                    val explicitInvalidPassword = errText.contains("invalid", ignoreCase = true) ||
                        errText.contains("incorrect", ignoreCase = true) ||
                        errText.contains("wrong", ignoreCase = true) ||
                        errText.contains("401") ||
                        errText.contains("غلط")
                    if (!explicitInvalidPassword) {
                        // Server unreachable / offline -> verify against salted PBKDF2 hash stored in Keystore
                        val storedHash = SecureCredentialStore.getSecret(appLockPrefs, "offline_pwd_hash")
                        val offlineMatched = if (storedHash.isNotBlank()) {
                            withContext(Dispatchers.Default) {
                                OfflinePasswordVerifier.verify(currentUser, password, storedHash)
                            }
                        } else false
                        if (offlineMatched) {
                            SecureCredentialStore.removeSecret(appLockPrefs, "pin_sec")
                            appLockPrefs.edit().putBoolean("enabled", false).apply()
                            resetPinAttempts()
                            _appLockEnabled.value = false
                            _isAppLocked.value = false
                            if (_needsReLogin.value) {
                                _offlineReadOnlyMode.value = false
                                _offlinePinUnlocked.value = true
                            }
                            _promptingCloudSignIn.value = false
                            chatSounds.playPinUnlock()
                            showMessage(
                                msg(
                                    "✓ آف لائن پاس ورڈ تصدیق ہو گیا — ایپ لاک پن ہٹا دیا گیا، ترتیبات سے نیا پن سیٹ کریں",
                                    "✓ Verified offline — App Lock PIN cleared. You can set a new PIN in Settings."
                                )
                            )
                            onResult(Result.success(Unit))
                            return@launch
                        }
                    }
                    // Record failed attempt in persistent PinAttemptLimiter
                    val failNow = System.currentTimeMillis()
                    val (nextAttempts, nextLockoutUntil) = PinAttemptLimiter.recordFailure(_appLockFailedAttempts.value, failNow)
                    appLockPrefs.edit()
                        .putInt("pin_failed_attempts", nextAttempts)
                        .putLong("pin_lockout_until_ms", nextLockoutUntil)
                        .commit()
                    _appLockFailedAttempts.value = nextAttempts
                    _appLockoutUntilMs.value = nextLockoutUntil
                    onResult(
                        Result.failure(
                            IllegalArgumentException(
                                err.message ?: msg("غلط پاس ورڈ یا سرور دستیاب نہیں", "Invalid password or server unreachable")
                            )
                        )
                    )
                }
            )
        }
    }

    private val _todayIso = MutableStateFlow(UrduUtils.todayIso())
    val todayIso: StateFlow<String> = _todayIso.asStateFlow()

    @Volatile
    private var sessionGeneration: Long = 0L

    private fun isSafeMediaId(mediaId: String): Boolean =
        SAFE_MEDIA_ID_REGEX.matches(mediaId)

    /**
     * Silent auto-unlock check while typing on the PIN keypad:
     * unlocks immediately (with soft unlock tone) as soon as the entered digits exactly match
     * the saved PIN, without penalizing users with 5–8 digit PINs mid-entry.
     * When the candidate reaches the saved PIN length and mismatches, records a failed attempt
     * in [PinAttemptLimiter] so brute-force via Clear/Backspace cannot bypass lockout.
     */
    fun tryAutoUnlockAppLockPin(input: String): Boolean {
        val nowMs = System.currentTimeMillis()
        if (PinAttemptLimiter.remainingLockoutMs(_appLockoutUntilMs.value, nowMs) > 0L) return false
        val clean = UrduUtils.normalizeDigits(input).trim()
        if (clean.length < 4) return false
        val saved = SecureCredentialStore.getSecret(appLockPrefs, "pin_sec")
        if (saved.isBlank() || clean.length < saved.length) return false
        val matched = java.security.MessageDigest.isEqual(
            clean.toByteArray(Charsets.UTF_8),
            saved.toByteArray(Charsets.UTF_8)
        )
        if (!matched) {
            recordPinFailure(nowMs)
            return false
        }
        resetPinAttempts()
        recordUnlockedActivityTimestamp(nowMs)
        chatSounds.playPinUnlock()
        _isAppLocked.value = false
        return true
    }

    private fun recordPinFailure(nowMs: Long) {
        val (nextAttempts, nextLockoutUntil) = PinAttemptLimiter.recordFailure(_appLockFailedAttempts.value, nowMs)
        appLockPrefs.edit()
            .putInt("pin_failed_attempts", nextAttempts)
            .putLong("pin_lockout_until_ms", nextLockoutUntil)
            .commit()
        _appLockFailedAttempts.value = nextAttempts
        _appLockoutUntilMs.value = nextLockoutUntil
    }

    fun verifyAppLockPin(input: String): Boolean {
        val nowMs = System.currentTimeMillis()
        val remaining = PinAttemptLimiter.remainingLockoutMs(_appLockoutUntilMs.value, nowMs)
        if (remaining > 0L) return false
        val saved = SecureCredentialStore.getSecret(appLockPrefs, "pin_sec")
        val clean = UrduUtils.normalizeDigits(input).trim()
        val matched = saved.isNotBlank() && java.security.MessageDigest.isEqual(
            clean.toByteArray(Charsets.UTF_8),
            saved.toByteArray(Charsets.UTF_8)
        )
        if (matched) {
            resetPinAttempts()
            recordUnlockedActivityTimestamp(nowMs)
            chatSounds.playPinUnlock()
            _isAppLocked.value = false
            return true
        }
        recordPinFailure(nowMs)
        return false
    }

    // --- Google Drive Backup State ---
    private val _driveAccount = MutableStateFlow<DriveAccountInfo?>(null)
    val driveAccount: StateFlow<DriveAccountInfo?> = _driveAccount.asStateFlow()

    private val _driveAutoBackup = MutableStateFlow(true)
    val driveAutoBackup: StateFlow<Boolean> = _driveAutoBackup.asStateFlow()

    private val _driveLastBackupAt = MutableStateFlow("")
    val driveLastBackupAt: StateFlow<String> = _driveLastBackupAt.asStateFlow()

    private fun syncDriveUserState(username: String) {
        driveBackup.setActiveHisaabUser(username)
        _driveAccount.value = driveBackup.getSignedInAccount()
        _driveAutoBackup.value = driveBackup.autoBackupEnabled
        _driveLastBackupAt.value = driveBackup.lastDriveBackupAt
        _driveBackups.value = emptyList()
    }

    private val _driveBusy = MutableStateFlow(false)
    val driveBusy: StateFlow<Boolean> = _driveBusy.asStateFlow()

    private val _driveBackups = MutableStateFlow<List<DriveBackupFile>>(emptyList())
    val driveBackups: StateFlow<List<DriveBackupFile>> = _driveBackups.asStateFlow()

    private val _driveConsentIntent = MutableStateFlow<Intent?>(null)
    val driveConsentIntent: StateFlow<Intent?> = _driveConsentIntent.asStateFlow()

    // --- In-App User-to-User Text Chat State ---
    private val _chatThreads = MutableStateFlow<List<ChatThreadSummary>>(emptyList())
    val chatThreads: StateFlow<List<ChatThreadSummary>> = _chatThreads.asStateFlow()

    private val _chatUnreadTotal = MutableStateFlow(0)
    val chatUnreadTotal: StateFlow<Int> = _chatUnreadTotal.asStateFlow()

    private val _activeChatPeer = MutableStateFlow<String?>(null)
    val activeChatPeer: StateFlow<String?> = _activeChatPeer.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessageItem>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessageItem>> = _chatMessages.asStateFlow()

    private val _chatPeerOnline = MutableStateFlow(false)
    val chatPeerOnline: StateFlow<Boolean> = _chatPeerOnline.asStateFlow()

    private val _chatPeerLastSeenMs = MutableStateFlow(0L)
    val chatPeerLastSeenMs: StateFlow<Long> = _chatPeerLastSeenMs.asStateFlow()

    private val _chatPeerTyping = MutableStateFlow(false)
    val chatPeerTyping: StateFlow<Boolean> = _chatPeerTyping.asStateFlow()

    private val _chatLoading = MutableStateFlow(false)
    val chatLoading: StateFlow<Boolean> = _chatLoading.asStateFlow()

    private val _chatSending = MutableStateFlow(false)
    val chatSending: StateFlow<Boolean> = _chatSending.asStateFlow()

    private val chatMediaDb by lazy { HisaabDbHelper(getApplication()) }
    private val chatSounds by lazy { ChatSoundPlayer(getApplication()) }
    private val _chatSoundsMuted = MutableStateFlow(ChatSoundPlayer.isMuted(getApplication()))
    val chatSoundsMuted: StateFlow<Boolean> = _chatSoundsMuted.asStateFlow()
    private val _chatMediaPaths = MutableStateFlow<Map<String, String>>(emptyMap())
    val chatMediaPaths: StateFlow<Map<String, String>> = _chatMediaPaths.asStateFlow()

    private val _chatMediaUnavailable = MutableStateFlow<Set<String>>(emptySet())
    val chatMediaUnavailable: StateFlow<Set<String>> = _chatMediaUnavailable.asStateFlow()

    private var chatPollJob: Job? = null
    private var typingClearJob: Job? = null
    private var lastTypingHeartbeatMs = 0L
    private var chatKeyUploadedForUser: String = ""
    @Volatile
    private var cachedChatKeyPair: Pair<String, Pair<String, String>>? = null
    private val decryptedMsgCache = java.util.concurrent.ConcurrentHashMap<String, DecryptedChatPayload>()
    private val chatHistoryCache = java.util.concurrent.ConcurrentHashMap<String, List<ChatMessageItem>>()
    private val chatReactionsCache = java.util.concurrent.ConcurrentHashMap<String, Map<String, Map<String, String>>>()

    private fun chatCacheKey(peer: String): String =
        "${_loggedInUsername.value.trim().lowercase()}|${peer.trim().lowercase()}"
    private val _chatPeerPublicKey = MutableStateFlow("")
    private val _chatPeerTrustStatus = MutableStateFlow<PeerKeyPinStatus>(PeerKeyPinStatus.Missing)
    val chatPeerTrustStatus: StateFlow<PeerKeyPinStatus> = _chatPeerTrustStatus.asStateFlow()
    private val _chatPeerKeyWarning = MutableStateFlow<PeerKeyPinStatus.KeyChanged?>(null)
    val chatPeerKeyWarning: StateFlow<PeerKeyPinStatus.KeyChanged?> = _chatPeerKeyWarning.asStateFlow()
    private val _chatSafetyNumber = MutableStateFlow("")
    val chatSafetyNumber: StateFlow<String> = _chatSafetyNumber.asStateFlow()
    private val _chatSafetyNumberPayload = MutableStateFlow("")
    val chatSafetyNumberPayload: StateFlow<String> = _chatSafetyNumberPayload.asStateFlow()
    private val _chatEncryptionMode = MutableStateFlow(ChatEncryptionMode.STRICT_E2EE)
    val chatEncryptionMode: StateFlow<ChatEncryptionMode> = _chatEncryptionMode.asStateFlow()
    private val _chatReactions = MutableStateFlow<Map<String, Map<String, String>>>(emptyMap())
    val chatReactions: StateFlow<Map<String, Map<String, String>>> = _chatReactions.asStateFlow()
    private val _replyingToMessage = MutableStateFlow<ChatMessageItem?>(null)
    val replyingToMessage: StateFlow<ChatMessageItem?> = _replyingToMessage.asStateFlow()

    private val pusherSocket = PusherChatSocket(
        scope = viewModelScope,
        authenticateChannel = { socketId, channelName ->
            cloudSync.authenticatePusherChannel(socketId, channelName)
        },
        onNewMessage = { fromUsername, rawMsg ->
            handleRealtimeMessage(fromUsername, rawMsg)
        },
        onTyping = { fromUsername, isTyping ->
            handleRealtimeTyping(fromUsername, isTyping)
        },
        onMessagesRead = { byUsername ->
            handleRealtimeMessagesRead(byUsername)
        },
        onMessagesDelivered = { byUsername ->
            handleRealtimeMessagesDelivered(byUsername)
        },
        onMessageDeleted = { messageId ->
            _chatMessages.update { list -> list.filterNot { it.id == messageId } }
        }
    )

    private val chatHiddenPrefs = application.getSharedPreferences("hisaab_chat_hidden", android.content.Context.MODE_PRIVATE)
    private fun hiddenMsgKey(): String = "hidden_${_loggedInUsername.value.trim().lowercase()}"
    private fun getHiddenMessageIds(): Set<String> =
        chatHiddenPrefs.getStringSet(hiddenMsgKey(), emptySet())?.toSet() ?: emptySet()
    private fun addHiddenMessageId(id: String) {
        val updated = getHiddenMessageIds().toMutableSet().apply { add(id) }
        chatHiddenPrefs.edit().putStringSet(hiddenMsgKey(), updated).apply()
    }

    private var autoPushJob: Job? = null
    private var pollJob: Job? = null
    private val cashCountDebouncer = PerDateDebouncer(viewModelScope, CASH_COUNT_DEBOUNCE_MS)

    // Deleted entries that can still be brought back from their snackbar, by entry id
    private val pendingRegisterUndos = mutableMapOf<String, Pair<Int, RegisterEntry>>()
    private val pendingJournalUndos = mutableMapOf<String, Pair<Int, JournalEntry>>()
    private val pendingKhataUndos = mutableMapOf<String, Pair<Int, KhataEntry>>()

    // False while the app is in the background; the sync loop waits on it instead of polling
    private val inForeground = MutableStateFlow(false)
    private var autoDriveBackupJob: Job? = null
    private val detachedBackupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val driveUploadInFlight = java.util.concurrent.atomic.AtomicBoolean(false)
    private val driveRetryBackoff = DriveRetryBackoff()

    init {
        cloudSync.onTokenExpired = {
            if (_isLoggedIn.value) {
                _needsReLogin.value = true
                _offlinePinUnlocked.value = true
            }
        }
        cloudSync.onSyncNotices = { notices ->
            if (notices.isNotEmpty()) {
                _syncConflicts.value = notices
            }
        }
        launchSafely {
            // Defer non-critical Play Services / Keystore IPC off cold-start main thread
            withContext(Dispatchers.IO) {
                if (_isLocalOfflineMode.value && _loggedInUsername.value.isBlank()) {
                    val savedLocalName = appLockPrefs.getString("local_offline_username", "Offline").orEmpty().ifBlank { "Offline" }
                    _loggedInUsername.value = savedLocalName
                }
                // Fail-closed: only unlock if NO raw PIN entry exists; if an encrypted entry exists
                // and Keystore decryption fails transiently, remain locked so recovery uses account password.
                if (_isAppLocked.value && !SecureCredentialStore.hasRawEntry(appLockPrefs, "pin_sec")) {
                    _isAppLocked.value = false
                }
                // Preload SoundPool tones (including PIN unlock click) off the main thread
                chatSounds
                syncDriveUserState(_loggedInUsername.value)
            }
            repository.load()
            val expired = cloudSync.needsReLogin
            _needsReLogin.value = expired
            if (_isLoggedIn.value && expired) {
                _offlinePinUnlocked.value = true
            }
            if (_isLoggedIn.value && cloudSync.isEnabled) {
                startBackgroundSyncLoop()
                startChatPollingLoop()
            }
        }
    }

    /** Runs [block] on the main thread; a failure is reported with [errorPrefix] instead of crashing the app. */
    private fun launchSafely(errorPrefix: String = "خرابی", block: suspend () -> Unit): Job = viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            showMessage("$errorPrefix: ${e.message ?: "نامعلوم خرابی"}")
        }
    }

    private fun startBackgroundSyncLoop() {
        if (!cloudSync.isEnabled) return
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            var intervalMs = SYNC_INTERVAL_MS
            while (isActive) {
                inForeground.first { it }
                val reachedServer = cloudSync.syncNow(repository)
                // Retry slower and slower while the server is unreachable, normally once it answers again
                intervalMs = if (reachedServer) SYNC_INTERVAL_MS else (intervalMs * 2).coerceAtMost(SYNC_MAX_BACKOFF_MS)
                // Wait for the next poll, or wake early when the app leaves and comes back to the foreground
                withTimeoutOrNull(intervalMs) {
                    inForeground.first { !it }
                    inForeground.first { it }
                }
            }
        }
    }

    private data class DecryptedChatPayload(
        val text: String,
        val isLegacyPlaintext: Boolean = false,
        val decryptionFailed: Boolean = false
    )

    /**
     * Centralized peer public key verification gate.
     * Every public key received from the server MUST pass through this function.
     * Never assigns an unverified server key directly to [_chatPeerPublicKey].
     */
    private fun applyVerifiedPeerPublicKey(
        peer: String,
        serverPubKey: String,
        updateActiveState: Boolean = true
    ): PeerKeyPinStatus {
        val me = _loggedInUsername.value
        val status = cloudSync.verifyOrPinPeerPublicKey(me, peer, serverPubKey)
        if (updateActiveState && peer.equals(_activeChatPeer.value, ignoreCase = true)) {
            _chatPeerTrustStatus.value = status
            _chatEncryptionMode.value = cloudSync.getConversationEncryptionMode(me, peer)
            when (status) {
                is PeerKeyPinStatus.FirstTimeTrusted -> {
                    _chatPeerPublicKey.value = status.publicKey
                    _chatPeerKeyWarning.value = null
                    updateSafetyNumberState(me, peer, status.publicKey)
                }
                is PeerKeyPinStatus.Verified -> {
                    _chatPeerPublicKey.value = status.publicKey
                    _chatPeerKeyWarning.value = null
                    updateSafetyNumberState(me, peer, status.publicKey)
                }
                is PeerKeyPinStatus.KeyChanged -> {
                    // Never silently trust or keep using an unverified replacement key.
                    _chatPeerPublicKey.value = ""
                    _chatPeerKeyWarning.value = status
                    updateSafetyNumberState(me, peer, status.newPublicKey)
                }
                is PeerKeyPinStatus.CorruptedPin -> {
                    _chatPeerPublicKey.value = ""
                    _chatPeerKeyWarning.value = null
                    updateSafetyNumberState(me, peer, status.newPublicKey)
                }
                is PeerKeyPinStatus.InvalidKey,
                is PeerKeyPinStatus.StorageFailure,
                is PeerKeyPinStatus.VerificationFailed,
                PeerKeyPinStatus.Missing -> {
                    _chatPeerPublicKey.value = ""
                    _chatPeerKeyWarning.value = null
                    _chatSafetyNumber.value = ""
                    _chatSafetyNumberPayload.value = ""
                }
            }
        }
        return status
    }

    private fun updateSafetyNumberState(me: String, peer: String, peerPubKey: String) {
        val myKeys = cloudSync.getOrCreateChatE2EEKeyPair(me)
        if (myKeys != null && peerPubKey.isNotBlank()) {
            _chatSafetyNumber.value = ChatE2EECrypto.safetyNumber(myKeys.first, peerPubKey, me, peer)
            _chatSafetyNumberPayload.value = ChatE2EECrypto.safetyNumberSharePayload(myKeys.first, peerPubKey, me, peer)
        } else {
            _chatSafetyNumber.value = ""
            _chatSafetyNumberPayload.value = ""
        }
    }

    /**
     * Centralized pre-send verification gate used by BOTH text and media sending paths.
     * Ensures no fallback fetch can bypass [verifyOrPinPeerPublicKey].
     */
    private suspend fun resolveVerifiedPeerKeyForSending(peer: String): Result<String> {
        val currentStatus = _chatPeerTrustStatus.value
        when (currentStatus) {
            is PeerKeyPinStatus.KeyChanged -> return Result.failure(
                SecurityException(
                    msg(
                        "اس یوزر کی سیکیورٹی کی بدل گئی ہے — پہلے سیفٹی نمبر چیک کر کے نئی کی قبول کریں",
                        "Security key changed for $peer — compare Safety Number and confirm the new key first"
                    )
                )
            )
            is PeerKeyPinStatus.CorruptedPin -> return Result.failure(
                SecurityException(
                    msg(
                        "محفوظ کردہ سیکیورٹی کی خراب ہو گئی ہے — پہلے سیفٹی نمبر چیک کر کے دوبارہ محفوظ کریں",
                        "Stored security key pin is corrupted — verify Safety Number before sending"
                    )
                )
            )
            is PeerKeyPinStatus.StorageFailure -> return Result.failure(
                SecurityException(
                    msg(
                        "سیکیورٹی کی محفوظ نہیں ہو سکی — دوبارہ کوشش کریں",
                        "Could not persist peer security key (${currentStatus.reason})"
                    )
                )
            )
            is PeerKeyPinStatus.InvalidKey -> return Result.failure(
                SecurityException(
                    msg(
                        "دوسرے یوزر کی سیکیورٹی کی درست نہیں ہے",
                        "Peer public key is invalid (${currentStatus.reason})"
                    )
                )
            )
            else -> Unit
        }

        val verified = currentStatus.verifiedPublicKeyOrNull
        if (!verified.isNullOrBlank()) {
            return Result.success(verified)
        }

        // Fallback fetch from server MUST pass through applyVerifiedPeerPublicKey — never direct assignment.
        var fetchedStatus: PeerKeyPinStatus = PeerKeyPinStatus.Missing
        cloudSync.fetchChatMessages(peer, markRead = false).onSuccess { resp ->
            fetchedStatus = applyVerifiedPeerPublicKey(peer, resp.peerPublicKey, updateActiveState = true)
        }
        return when (val st = fetchedStatus) {
            is PeerKeyPinStatus.FirstTimeTrusted -> Result.success(st.publicKey)
            is PeerKeyPinStatus.Verified -> Result.success(st.publicKey)
            is PeerKeyPinStatus.KeyChanged -> Result.failure(
                SecurityException(
                    msg(
                        "اس یوزر کی سیکیورٹی کی بدل گئی ہے — پہلے سیفٹی نمبر چیک کر کے نئی کی قبول کریں",
                        "Security key changed for $peer — compare Safety Number and confirm the new key first"
                    )
                )
            )
            is PeerKeyPinStatus.CorruptedPin -> Result.failure(
                SecurityException(
                    msg(
                        "محفوظ کردہ سیکیورٹی کی خراب ہو گئی ہے — پہلے تصدیق کریں",
                        "Stored security key pin is corrupted — verify before sending"
                    )
                )
            )
            is PeerKeyPinStatus.StorageFailure -> Result.failure(
                SecurityException(
                    msg(
                        "سیکیورٹی کی محفوظ نہیں ہو سکی — پیغام نہیں بھیجا گیا",
                        "Secure key storage failed — message blocked (${st.reason})"
                    )
                )
            )
            is PeerKeyPinStatus.InvalidKey -> Result.failure(
                SecurityException(
                    msg(
                        "دوسرے یوزر کی سیکیورٹی کی درست نہیں ہے",
                        "Invalid peer public key received from server"
                    )
                )
            )
            is PeerKeyPinStatus.VerificationFailed -> Result.failure(
                SecurityException(
                    msg(
                        "سیکیورٹی کی کی تصدیق ناکام ہو گئی",
                        "Peer key verification failed"
                    )
                )
            )
            PeerKeyPinStatus.Missing -> Result.failure(
                IllegalStateException(
                    msg(
                        "اینڈ ٹو اینڈ انکرپشن کے لیے دوسرے یوزر کا نیا ورژن کھولنا ضروری ہے",
                        "Waiting for $peer to open the updated app to activate End-to-End Encryption"
                    )
                )
            )
        }
    }

    /**
     * Explicitly accepts a changed or corrupted peer public key WITHOUT Safety Number comparison.
     * Always persists as [PeerKeyPinStatus.FirstTimeTrusted] (never [PeerKeyPinStatus.Verified]).
     */
    fun acceptChangedPeerKeyUnverified(): Boolean {
        val me = _loggedInUsername.value
        val activePeer = _activeChatPeer.value ?: return false
        val (peer, newKey) = when (val st = _chatPeerTrustStatus.value) {
            is PeerKeyPinStatus.KeyChanged -> st.peerUsername to st.newPublicKey
            is PeerKeyPinStatus.CorruptedPin -> st.peerUsername to st.newPublicKey
            else -> {
                val warning = _chatPeerKeyWarning.value ?: return false
                warning.peerUsername to warning.newPublicKey
            }
        }
        if (!peer.equals(activePeer, ignoreCase = true)) return false
        val result = cloudSync.acceptChangedPeerPublicKeyUnverified(
            myUsername = me,
            peerUsername = peer,
            newPublicKey = newKey
        )
        return when (result) {
            is PeerKeyPinStatus.FirstTimeTrusted -> {
                _chatPeerTrustStatus.value = result
                _chatPeerPublicKey.value = result.publicKey
                _chatPeerKeyWarning.value = null
                updateSafetyNumberState(me, peer, result.publicKey)
                showMessage(msg("✓ نئی کی اس ڈیوائس پر قبول ہو گئی (ابھی غیر تصدیق شدہ ہے)", "✓ New key accepted on this device (Not yet verified)"))
                refreshActiveChat()
                true
            }
            is PeerKeyPinStatus.StorageFailure -> {
                _chatPeerTrustStatus.value = result
                showMessage(msg("سیکیورٹی کی محفوظ نہیں ہو سکی — دوبارہ کوشش کریں", "Failed to save key pin: ${result.reason}"))
                false
            }
            else -> {
                showMessage(msg("نئی کی قبول نہیں کی جا سکی", "Could not accept replacement key"))
                false
            }
        }
    }

    /**
     * Verifies a changed or corrupted peer key by independently recalculating the Safety Number
     * from the local public key and pending replacement key and comparing [candidateSafetyNumber]
     * in constant time. Fails closed on blank, invalid, or mismatched input without altering pins.
     */
    fun verifyAndAcceptChangedPeerKey(candidateSafetyNumber: String): Boolean {
        val me = _loggedInUsername.value
        val activePeer = _activeChatPeer.value ?: return false
        val myKeys = cloudSync.getOrCreateChatE2EEKeyPair(me)
        if (myKeys == null) {
            showMessage(msg("مقامی انکرپشن کی دستیاب نہیں ہے", "Local encryption key unavailable"))
            return false
        }
        val (peer, newKey) = when (val st = _chatPeerTrustStatus.value) {
            is PeerKeyPinStatus.KeyChanged -> st.peerUsername to st.newPublicKey
            is PeerKeyPinStatus.CorruptedPin -> st.peerUsername to st.newPublicKey
            else -> {
                val warning = _chatPeerKeyWarning.value ?: return false
                warning.peerUsername to warning.newPublicKey
            }
        }
        if (!peer.equals(activePeer, ignoreCase = true)) return false
        val result = cloudSync.verifyAndAcceptChangedPeerPublicKey(
            myUsername = me,
            peerUsername = peer,
            myPublicKey = myKeys.first,
            newPublicKey = newKey,
            candidateSafetyNumber = candidateSafetyNumber
        )
        return when (result) {
            is PeerKeyPinStatus.Verified -> {
                _chatPeerTrustStatus.value = result
                _chatPeerPublicKey.value = result.publicKey
                _chatPeerKeyWarning.value = null
                updateSafetyNumberState(me, peer, result.publicKey)
                showMessage(msg("✓ سیفٹی نمبر تصدیق شدہ — نئی کی محفوظ ہو گئی", "✓ Safety Number verified — new key trusted"))
                refreshActiveChat()
                true
            }
            is PeerKeyPinStatus.VerificationFailed -> {
                showMessage(
                    msg(
                        "✗ سیفٹی نمبر میچ نہیں ہوا — نئی کی قبول نہیں کی گئی!",
                        "✗ Safety Number does NOT match — replacement key was NOT accepted"
                    )
                )
                false
            }
            is PeerKeyPinStatus.StorageFailure -> {
                showMessage(msg("سیکیورٹی کی محفوظ نہیں ہو سکی — دوبارہ کوشش کریں", "Failed to save verified key: ${result.reason}"))
                false
            }
            else -> {
                showMessage(msg("تصدیق ناکام ہو گئی", "Verification failed"))
                false
            }
        }
    }

    /**
     * Marks the currently pinned peer key as Verified ONLY after independently recalculating the
     * Safety Number and confirming [candidateSafetyNumber] matches in constant time.
     * Blank, whitespace-only, malformed, or mismatched inputs are strictly rejected.
     */
    fun verifyCurrentPeerSafetyNumber(candidateSafetyNumber: String): Boolean {
        val peer = _activeChatPeer.value ?: return false
        val me = _loggedInUsername.value
        val activePub = _chatPeerPublicKey.value
        val myKeys = cloudSync.getOrCreateChatE2EEKeyPair(me)
        if (activePub.isBlank() || myKeys == null) {
            showMessage(msg("سیفٹی نمبر دستیاب نہیں ہے", "Safety Number unavailable"))
            return false
        }
        val status = cloudSync.verifyPinnedPeerKey(
            myUsername = me,
            peerUsername = peer,
            myPublicKey = myKeys.first,
            expectedPublicKey = activePub,
            candidateSafetyNumber = candidateSafetyNumber
        )
        return when (status) {
            is PeerKeyPinStatus.Verified -> {
                _chatPeerTrustStatus.value = status
                showMessage(msg("✓ شناخت کی تصدیق ہو گئی (Verified)", "✓ Identity verified"))
                true
            }
            is PeerKeyPinStatus.VerificationFailed -> {
                showMessage(
                    msg(
                        "✗ سیفٹی نمبر درست نہیں یا میچ نہیں ہوا — تصدیق ناکام!",
                        "✗ Safety Number is invalid or does NOT match — NOT verified"
                    )
                )
                false
            }
            is PeerKeyPinStatus.StorageFailure -> {
                showMessage(msg("تصدیق محفوظ نہیں ہو سکی", "Could not persist verification: ${status.reason}"))
                false
            }
            else -> {
                showMessage(msg("تصدیق ناکام ہو گئی", "Verification failed"))
                false
            }
        }
    }

    private fun getCachedChatKeyPair(me: String): Pair<String, String>? {
        if (me.isBlank()) return null
        val cached = cachedChatKeyPair
        if (cached != null && cached.first.equals(me, ignoreCase = true)) {
            return cached.second
        }
        val kp = cloudSync.getOrCreateChatE2EEKeyPair(me) ?: return null
        cachedChatKeyPair = me to kp
        return kp
    }

    private fun decryptChatPayload(raw: String, peerUsername: String, verifiedPeerPublicKey: String): DecryptedChatPayload {
        val me = _loggedInUsername.value
        val cacheKey = "$me|$peerUsername|$verifiedPeerPublicKey|${raw.hashCode()}|$raw"
        if (raw.startsWith("E2EE1:")) {
            decryptedMsgCache[cacheKey]?.let { return it }
        }
        val myKeys = getCachedChatKeyPair(me)
        val mode = cloudSync.getConversationEncryptionMode(me, peerUsername)
        val result = when (val res = ChatE2EECrypto.decryptWithStatus(
            payload = raw,
            myPrivBase64 = myKeys?.second.orEmpty(),
            peerPubBase64 = verifiedPeerPublicKey,
            userA = me,
            userB = peerUsername,
            mode = mode
        )) {
            is ChatDecryptionResult.Encrypted -> DecryptedChatPayload(text = res.plaintext)
            is ChatDecryptionResult.MediaMarker -> DecryptedChatPayload(text = res.marker)
            is ChatDecryptionResult.LegacyPlaintext -> DecryptedChatPayload(text = res.plaintext, isLegacyPlaintext = true)
            is ChatDecryptionResult.Failed -> {
                val label = when {
                    !ChatE2EECrypto.isEncryptedPayload(raw) && !ChatE2EECrypto.hasAnyVersionedEncryptionPrefix(raw) ->
                        msg("🔒 غیر انکرپٹڈ پیغام مسترد کر دیا گیا", "🔒 Unencrypted message rejected (Strict E2EE)")
                    ChatE2EECrypto.hasAnyVersionedEncryptionPrefix(raw) && !ChatE2EECrypto.isEncryptedPayload(raw) ->
                        msg("🔒 غیر معاون انکرپشن ورژن", "🔒 Unsupported encryption version")
                    verifiedPeerPublicKey.isBlank() || myKeys == null ->
                        msg("🔒 انکرپٹڈ پیغام (چابی غیر تصدیق شدہ)", "🔒 Encrypted message (peer key unverified)")
                    else ->
                        msg("🔒 پیغام کی تصدیق ناکام ہو گئی", "🔒 Encrypted message failed authentication")
                }
                DecryptedChatPayload(text = label, decryptionFailed = true)
            }
        }
        if (raw.startsWith("E2EE1:") && !result.decryptionFailed) {
            if (decryptedMsgCache.size > 500) decryptedMsgCache.clear()
            decryptedMsgCache[cacheKey] = result
        }
        return result
    }

    private suspend fun decryptThreadList(threads: List<ChatThreadSummary>): List<ChatThreadSummary> =
        withContext(Dispatchers.Default) {
            threads.map { t ->
                if (t.lastMessage.isBlank()) {
                    t
                } else {
                    val status = applyVerifiedPeerPublicKey(t.username, t.chatPublicKey, updateActiveState = false)
                    val verifiedPub = status.verifiedPublicKeyOrNull.orEmpty()
                    val decrypted = decryptChatPayload(t.lastMessage, t.username, verifiedPub)
                    t.copy(lastMessage = ChatE2EECrypto.formatThreadPreview(decrypted.text))
                }
            }
        }

    private suspend fun decryptMessageList(
        messages: List<ChatMessageItem>,
        peerUsername: String,
        verifiedPeerPublicKey: String
    ): List<ChatMessageItem> = withContext(Dispatchers.Default) {
        val reactionsMap = mutableMapOf<String, MutableMap<String, String>>()
        val visible = mutableListOf<ChatMessageItem>()
        for (m in messages) {
            val decrypted = decryptChatPayload(m.text, peerUsername, verifiedPeerPublicKey)
            val reactEv = if (!decrypted.decryptionFailed) {
                ChatE2EECrypto.parseReactionPayload(decrypted.text)
            } else null
            if (reactEv != null) {
                val who = reactEv.sender.ifBlank { if (m.fromMe) _loggedInUsername.value else peerUsername }
                val perMsg = reactionsMap.getOrPut(reactEv.targetId) { mutableMapOf() }
                if (reactEv.emoji.isBlank()) perMsg.remove(who) else perMsg[who] = reactEv.emoji
            } else {
                visible.add(
                    m.copy(
                        text = decrypted.text,
                        isLegacyPlaintext = decrypted.isLegacyPlaintext,
                        decryptionFailed = decrypted.decryptionFailed
                    )
                )
            }
        }
        if (peerUsername.equals(_activeChatPeer.value, ignoreCase = true)) {
            val nextReactions = reactionsMap.mapValues { it.value.toMap() }.filterValues { it.isNotEmpty() }
            if (_chatReactions.value != nextReactions) {
                _chatReactions.value = nextReactions
            }
        }
        visible
    }

    private suspend fun ensureAndUploadChatKey() {
        val me = _loggedInUsername.value
        if (me.isBlank() || !cloudSync.isEnabled) return
        if (chatKeyUploadedForUser.equals(me, ignoreCase = true)) return
        val kp = withContext(Dispatchers.IO) { cloudSync.getOrCreateChatE2EEKeyPair(me) } ?: return
        cloudSync.uploadChatPublicKey(kp.first).onSuccess {
            chatKeyUploadedForUser = me
        }
    }

    private fun handleRealtimeMessage(fromUsername: String, rawMsg: ChatMessageItem) {
        viewModelScope.launch {
            val activePeer = _activeChatPeer.value
            val isActivePeer = activePeer != null && activePeer.equals(fromUsername, ignoreCase = true)
            val peerPub = if (isActivePeer) {
                _chatPeerTrustStatus.value.verifiedPublicKeyOrNull.orEmpty()
            } else {
                val threadKey = _chatThreads.value
                    .find { it.username.equals(fromUsername, ignoreCase = true) }
                    ?.chatPublicKey.orEmpty()
                applyVerifiedPeerPublicKey(fromUsername, threadKey, updateActiveState = false)
                    .verifiedPublicKeyOrNull.orEmpty()
            }
            val decrypted = decryptChatPayload(rawMsg.text, fromUsername, peerPub)
            val me = _loggedInUsername.value
            val reactEv = if (!decrypted.decryptionFailed) ChatE2EECrypto.parseReactionPayload(decrypted.text) else null
            if (reactEv != null) {
                val who = reactEv.sender.ifBlank { fromUsername }
                withContext(Dispatchers.IO) {
                    chatMediaDb.upsertCachedChatReaction(me, fromUsername, reactEv.targetId, who, reactEv.emoji)
                }
                if (isActivePeer) {
                    _chatReactions.update { current ->
                        val next = current.toMutableMap()
                        val perMsg = next[reactEv.targetId]?.toMutableMap() ?: mutableMapOf()
                        if (reactEv.emoji.isBlank()) perMsg.remove(who) else perMsg[who] = reactEv.emoji
                        if (perMsg.isEmpty()) next.remove(reactEv.targetId) else next[reactEv.targetId] = perMsg
                        next
                    }
                    chatReactionsCache[chatCacheKey(fromUsername)] = _chatReactions.value
                    cloudSync.fetchChatMessages(activePeer, markRead = true)
                }
                return@launch
            }
            val decryptedMsg = rawMsg.copy(
                text = decrypted.text,
                fromMe = false,
                isLegacyPlaintext = decrypted.isLegacyPlaintext,
                decryptionFailed = decrypted.decryptionFailed
            )
            withContext(Dispatchers.IO) {
                chatMediaDb.upsertCachedChatMessage(me, fromUsername, decryptedMsg)
            }

            if (activePeer != null && activePeer.equals(fromUsername, ignoreCase = true) && _filters.value.activeTab == MainTab.CHAT) {
                _chatPeerTyping.value = false
                var isNew = false
                _chatMessages.update { list ->
                    if (list.any { it.id == decryptedMsg.id }) list else {
                        isNew = true
                        list + decryptedMsg
                    }
                }
                chatHistoryCache[chatCacheKey(fromUsername)] = _chatMessages.value
                if (isNew) chatSounds.playIncomingMessage()
                // Acknowledge read receipt on server immediately
                cloudSync.fetchChatMessages(activePeer, markRead = true)
            } else {
                chatSounds.playIncomingMessage()
                _chatUnreadTotal.update { it + 1 }
                cloudSync.ackChatDelivered(fromUsername)
                refreshChatThreads()
            }
        }
    }

    private fun handleRealtimeTyping(fromUsername: String, isTyping: Boolean) {
        val activePeer = _activeChatPeer.value
        if (activePeer != null && activePeer.equals(fromUsername, ignoreCase = true)) {
            _chatPeerTyping.value = isTyping
            typingClearJob?.cancel()
            if (isTyping) {
                typingClearJob = viewModelScope.launch {
                    delay(5_000L)
                    _chatPeerTyping.value = false
                }
            }
        }
        _chatThreads.update { list ->
            list.map { t ->
                if (t.username.equals(fromUsername, ignoreCase = true)) t.copy(isTyping = isTyping)
                else t
            }
        }
    }

    private fun handleRealtimeMessagesRead(byUsername: String) {
        val activePeer = _activeChatPeer.value
        if (activePeer != null && activePeer.equals(byUsername, ignoreCase = true)) {
            _chatMessages.update { list ->
                list.map { m -> if (m.fromMe && (!m.isRead || !m.isDelivered)) m.copy(isRead = true, isDelivered = true) else m }
            }
        }
    }

    private fun handleRealtimeMessagesDelivered(byUsername: String) {
        val activePeer = _activeChatPeer.value
        if (activePeer != null && activePeer.equals(byUsername, ignoreCase = true)) {
            _chatMessages.update { list ->
                list.map { m -> if (m.fromMe && !m.isDelivered) m.copy(isDelivered = true) else m }
            }
        }
    }

    private suspend fun connectPusherIfConfigured() {
        val me = _loggedInUsername.value
        if (me.isBlank() || !cloudSync.isEnabled || !inForeground.value) return
        cloudSync.fetchPusherConfig().onSuccess { (enabled, key, cluster) ->
            if (enabled && key.isNotBlank() && cluster.isNotBlank()) {
                pusherSocket.connect(
                    key = key,
                    cluster = cluster,
                    channelName = CloudSyncManager.pusherChannelNameFor(me)
                )
            }
        }
    }

    private fun syncFcmTokenToServer() {
        if (!cloudSync.isEnabled) return
        val expectedUser = _loggedInUsername.value
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank() &&
                    cloudSync.isEnabled &&
                    _isLoggedIn.value &&
                    _loggedInUsername.value.equals(expectedUser, ignoreCase = true)
                ) {
                    viewModelScope.launch {
                        if (_isLoggedIn.value && _loggedInUsername.value.equals(expectedUser, ignoreCase = true)) {
                            cloudSync.registerFcmToken(token)
                        }
                    }
                }
            }
        }
    }

    private fun startChatPollingLoop() {
        if (!cloudSync.isEnabled) return
        ChatNotificationWorker.schedule(getApplication())
        syncFcmTokenToServer()
        chatPollJob?.cancel()
        chatPollJob = viewModelScope.launch {
            ensureAndUploadChatKey()
            connectPusherIfConfigured()
            while (isActive) {
                inForeground.first { it }
                if (!_isLoggedIn.value || !cloudSync.isEnabled) break
                if (!pusherSocket.isConnected) {
                    connectPusherIfConfigured()
                }
                val tab = _filters.value.activeTab
                val peer = _activeChatPeer.value
                val wsLive = pusherSocket.isConnected
                val gen = sessionGeneration
                when {
                    tab == MainTab.CHAT && peer != null -> {
                        cloudSync.fetchChatMessages(peer, markRead = true).onSuccess { resp ->
                            if (gen != sessionGeneration || !_activeChatPeer.value.equals(peer, ignoreCase = true)) {
                                return@onSuccess
                            }
                            if (resp.peerPublicKey.isNotBlank() && resp.peerPublicKey != _chatPeerPublicKey.value) {
                                applyVerifiedPeerPublicKey(peer, resp.peerPublicKey)
                            }
                            val hidden = getHiddenMessageIds()
                            val prevIds = _chatMessages.value.mapTo(mutableSetOf()) { it.id }
                            val nextMsgs = decryptMessageList(resp.messages, peer, _chatPeerPublicKey.value)
                                .filterNot { it.id in hidden }
                            if (gen != sessionGeneration || !_activeChatPeer.value.equals(peer, ignoreCase = true)) {
                                return@onSuccess
                            }
                            if (_chatMessages.value != nextMsgs) {
                                if (prevIds.isNotEmpty() && nextMsgs.any { !it.fromMe && it.id !in prevIds }) {
                                    chatSounds.playIncomingMessage()
                                }
                                _chatMessages.value = nextMsgs
                                chatHistoryCache[chatCacheKey(peer)] = nextMsgs
                                chatReactionsCache[chatCacheKey(peer)] = _chatReactions.value
                                val me = _loggedInUsername.value
                                val currentReactions = _chatReactions.value
                                withContext(Dispatchers.IO) {
                                    chatMediaDb.saveChatConversationCache(me, peer, nextMsgs, currentReactions)
                                }
                            }
                            _chatPeerOnline.value = resp.isOnline
                            _chatPeerLastSeenMs.value = resp.lastSeenMs
                            _chatPeerTyping.value = resp.isTyping
                        }
                        delay(if (wsLive) 15_000L else 4_000L)
                    }
                    tab == MainTab.CHAT -> {
                        cloudSync.fetchChatThreads().onSuccess { (threads, unread) ->
                            if (gen != sessionGeneration || !_isLoggedIn.value) return@onSuccess
                            val nextThreads = decryptThreadList(threads)
                            if (gen != sessionGeneration || !_isLoggedIn.value) return@onSuccess
                            if (_chatThreads.value != nextThreads) {
                                _chatThreads.value = nextThreads
                                val me = _loggedInUsername.value
                                withContext(Dispatchers.IO) {
                                    chatMediaDb.saveChatThreadsCache(me, nextThreads)
                                }
                            }
                            _chatUnreadTotal.value = unread
                        }
                        delay(if (wsLive) 20_000L else 6_000L)
                    }
                    else -> {
                        cloudSync.sendChatHeartbeat().onSuccess { unread ->
                            _chatUnreadTotal.value = unread
                        }
                        delay(20_000L)
                    }
                }
            }
        }
    }

    fun openChatScreen() {
        selectTab(MainTab.CHAT)
        preloadCachedChatThreadsIfEmpty()
        refreshChatThreads()
    }

    private fun preloadCachedChatThreadsIfEmpty() {
        val me = _loggedInUsername.value
        if (me.isBlank() || _chatThreads.value.isNotEmpty()) return
        launchSafely {
            val cached = withContext(Dispatchers.IO) { chatMediaDb.loadChatThreadsCache(me) }
            if (cached.isNotEmpty() && _chatThreads.value.isEmpty()) {
                _chatThreads.value = cached
            }
        }
    }

    fun refreshChatThreads() {
        preloadCachedChatThreadsIfEmpty()
        if (!cloudSync.isEnabled) return
        val gen = sessionGeneration
        launchSafely {
            val showSpinner = _chatThreads.value.isEmpty()
            if (showSpinner) _chatLoading.value = true
            try {
                ensureAndUploadChatKey()
                cloudSync.fetchChatThreads().onSuccess { (threads, unread) ->
                    if (gen != sessionGeneration || !_isLoggedIn.value) return@onSuccess
                    val nextThreads = decryptThreadList(threads)
                    if (gen != sessionGeneration || !_isLoggedIn.value) return@onSuccess
                    _chatThreads.value = nextThreads
                    _chatUnreadTotal.value = unread
                    val me = _loggedInUsername.value
                    withContext(Dispatchers.IO) {
                        chatMediaDb.saveChatThreadsCache(me, nextThreads)
                    }
                }
            } finally {
                _chatLoading.value = false
            }
        }
    }

    fun openChatWith(username: String) {
        _activeChatPeer.value = username
        val thread = _chatThreads.value.find { it.username.equals(username, ignoreCase = true) }
        _chatPeerPublicKey.value = ""
        _chatPeerTrustStatus.value = PeerKeyPinStatus.Missing
        _chatPeerKeyWarning.value = null
        _chatSafetyNumber.value = ""
        _chatSafetyNumberPayload.value = ""
        val me = _loggedInUsername.value
        _chatEncryptionMode.value = cloudSync.getConversationEncryptionMode(me, username)
        thread?.chatPublicKey?.takeIf { it.isNotBlank() }?.let { peerKey ->
            applyVerifiedPeerPublicKey(username, peerKey, updateActiveState = true)
        }
        val cKey = chatCacheKey(username)
        val ramMsgs = chatHistoryCache[cKey].orEmpty()
        _chatPeerOnline.value = thread?.isOnline == true
        _chatPeerLastSeenMs.value = thread?.lastSeenMs ?: 0L
        _chatMessages.value = ramMsgs
        _chatReactions.value = chatReactionsCache[cKey].orEmpty()
        _replyingToMessage.value = null
        _chatPeerTyping.value = false

        if (ramMsgs.isNotEmpty()) {
            refreshActiveChat(showSpinner = false)
        } else {
            // Cold app launch / offline-first: load persisted SQLite cache immediately (~2-4ms)
            launchSafely {
                val (dbMsgs, dbReacts) = withContext(Dispatchers.IO) {
                    val hidden = getHiddenMessageIds()
                    val m = chatMediaDb.loadChatMessagesCache(me, username).filterNot { it.id in hidden }
                    val r = chatMediaDb.loadChatReactionsCache(me, username)
                    m to r
                }
                if (_activeChatPeer.value.equals(username, ignoreCase = true)) {
                    if (dbMsgs.isNotEmpty()) {
                        _chatMessages.value = dbMsgs
                        _chatReactions.value = dbReacts
                        chatHistoryCache[cKey] = dbMsgs
                        chatReactionsCache[cKey] = dbReacts
                    }
                    refreshActiveChat(showSpinner = dbMsgs.isEmpty())
                }
            }
        }
    }

    fun closeChatPeer() {
        val hadPeer = _activeChatPeer.value != null
        _activeChatPeer.value = null
        _chatPeerPublicKey.value = ""
        _chatPeerTrustStatus.value = PeerKeyPinStatus.Missing
        _chatPeerKeyWarning.value = null
        _chatSafetyNumber.value = ""
        _chatSafetyNumberPayload.value = ""
        _chatPeerLastSeenMs.value = 0L
        _chatPeerTyping.value = false
        _chatReactions.value = emptyMap()
        _replyingToMessage.value = null
        if (hadPeer) {
            lastTypingHeartbeatMs = 0L
            viewModelScope.launch { cloudSync.sendChatHeartbeat(typingTo = "") }
            refreshChatThreads()
        }
    }

    fun refreshActiveChat(showSpinner: Boolean = _chatMessages.value.isEmpty()) {
        val peer = _activeChatPeer.value ?: return
        if (!cloudSync.isEnabled) return
        val gen = sessionGeneration
        launchSafely {
            if (showSpinner) _chatLoading.value = true
            try {
                ensureAndUploadChatKey()
                cloudSync.fetchChatMessages(peer, markRead = true).onSuccess { resp ->
                    if (gen != sessionGeneration || !_activeChatPeer.value.equals(peer, ignoreCase = true)) {
                        return@onSuccess
                    }
                    if (resp.peerPublicKey.isNotBlank() && resp.peerPublicKey != _chatPeerPublicKey.value) {
                        applyVerifiedPeerPublicKey(peer, resp.peerPublicKey)
                    }
                    val hidden = getHiddenMessageIds()
                    val nextMsgs = decryptMessageList(resp.messages, peer, _chatPeerPublicKey.value)
                        .filterNot { it.id in hidden }
                    if (gen != sessionGeneration || !_activeChatPeer.value.equals(peer, ignoreCase = true)) {
                        return@onSuccess
                    }
                    if (_chatMessages.value != nextMsgs) {
                        _chatMessages.value = nextMsgs
                    }
                    chatHistoryCache[chatCacheKey(peer)] = nextMsgs
                    chatReactionsCache[chatCacheKey(peer)] = _chatReactions.value
                    val me = _loggedInUsername.value
                    val currentReactions = _chatReactions.value
                    withContext(Dispatchers.IO) {
                        chatMediaDb.saveChatConversationCache(me, peer, nextMsgs, currentReactions)
                    }
                    _chatPeerOnline.value = resp.isOnline
                    _chatPeerLastSeenMs.value = resp.lastSeenMs
                    _chatPeerTyping.value = resp.isTyping
                    _chatThreads.update { list ->
                        list.map {
                            if (it.username.equals(peer, ignoreCase = true)) it.copy(unreadCount = 0)
                            else it
                        }
                    }
                    _chatUnreadTotal.value = _chatThreads.value.sumOf { it.unreadCount }
                }
            } finally {
                _chatLoading.value = false
            }
        }
    }

    fun onChatInputChanged(text: String) {
        val peer = _activeChatPeer.value ?: return
        if (!cloudSync.isEnabled) return
        val now = System.currentTimeMillis()
        if (text.isBlank()) {
            lastTypingHeartbeatMs = 0L
            viewModelScope.launch { cloudSync.sendChatHeartbeat(typingTo = "") }
        } else if (now - lastTypingHeartbeatMs >= 2_500L) {
            lastTypingHeartbeatMs = now
            viewModelScope.launch { cloudSync.sendChatHeartbeat(typingTo = peer) }
        }
    }

    fun toggleChatSoundsMuted(muted: Boolean) {
        ChatSoundPlayer.setMuted(getApplication(), muted)
        _chatSoundsMuted.value = muted
        showMessage(
            if (muted) msg("✓ چیٹ اور نوٹیفیکیشن ساؤنڈ سائلنٹ ہو گئی", "✓ Chat & notification sounds muted")
            else msg("✓ چیٹ اور نوٹیفیکیشن ساؤنڈ آن ہو گئی", "✓ Chat & notification sounds enabled")
        )
    }

    fun playVoiceStartTone() {
        chatSounds.playVoiceStart()
    }

    fun playVoiceSendTone() {
        chatSounds.playVoiceSend()
    }

    override fun onCleared() {
        pusherSocket.shutdown()
        chatSounds.release()
        runCatching { chatMediaDb.close() }
        super.onCleared()
    }

    fun setReplyingTo(message: ChatMessageItem?) {
        _replyingToMessage.value = message
    }

    fun clearReplyingTo() {
        _replyingToMessage.value = null
    }

    fun reactToChatMessage(targetMsg: ChatMessageItem, emoji: String) {
        val peer = _activeChatPeer.value ?: return
        if (!cloudSync.isEnabled || targetMsg.id.isBlank()) return
        val me = _loggedInUsername.value
        val currentEmoji = _chatReactions.value[targetMsg.id]?.get(me).orEmpty()
        val nextEmoji = if (currentEmoji == emoji) "" else emoji

        // Optimistic update
        _chatReactions.update { current ->
            val next = current.toMutableMap()
            val perMsg = next[targetMsg.id]?.toMutableMap() ?: mutableMapOf()
            if (nextEmoji.isBlank()) perMsg.remove(me) else perMsg[me] = nextEmoji
            if (perMsg.isEmpty()) next.remove(targetMsg.id) else next[targetMsg.id] = perMsg
            next
        }

        launchSafely {
            withContext(Dispatchers.IO) {
                chatMediaDb.upsertCachedChatReaction(me, peer, targetMsg.id, me, nextEmoji)
            }
            ensureAndUploadChatKey()
            val myKeys = withContext(Dispatchers.IO) { cloudSync.getOrCreateChatE2EEKeyPair(me) }
            val peerPub = resolveVerifiedPeerKeyForSending(peer).getOrElse { err ->
                showMessage(err.message ?: msg("سیکیورٹی کی کی تصدیق ناکام", "Peer key verification failed"))
                return@launchSafely
            }
            if (myKeys == null) return@launchSafely
            val payloadPlain = ChatE2EECrypto.encodeReactionPayload(targetMsg.id, nextEmoji, me)
            val encryptedPayload = withContext(Dispatchers.Default) {
                ChatE2EECrypto.encrypt(
                    plaintext = payloadPlain,
                    myPrivBase64 = myKeys.second,
                    peerPubBase64 = peerPub,
                    userA = me,
                    userB = peer
                )
            }
            cloudSync.enforceStrictConversationMode(me, peer)
            _chatEncryptionMode.value = ChatEncryptionMode.STRICT_E2EE
            cloudSync.sendChatMessage(peer, encryptedPayload)
        }
    }

    fun sendChatMessage(rawText: String) {
        val peer = _activeChatPeer.value ?: return
        val clean = rawText.trim()
        if (clean.isEmpty()) return
        if (!cloudSync.isEnabled) {
            showMessage(msg("چیٹ کے لیے انٹرنیٹ اور لاگ ان ضروری ہے", "Internet & sign-in required for chat"))
            return
        }
        val me = _loggedInUsername.value
        val replyTarget = _replyingToMessage.value
        val plaintextToEncrypt = if (replyTarget != null) {
            val senderLabel = if (replyTarget.fromMe) me else peer
            val snippet = ChatE2EECrypto.formatQuoteSnippet(replyTarget.text)
            ChatE2EECrypto.encodeReplyPayload(
                targetId = replyTarget.id,
                sender = senderLabel,
                snippet = snippet,
                body = clean
            )
        } else {
            clean
        }
        _replyingToMessage.value = null

        // Optimistic WhatsApp-style instant insertion (0ms UI delay)
        val tempId = "local_${java.util.UUID.randomUUID()}"
        val optimisticMsg = ChatMessageItem(
            id = tempId,
            fromUsername = me,
            toUsername = peer,
            text = plaintextToEncrypt,
            fromMe = true,
            isRead = false,
            createdAtMs = System.currentTimeMillis(),
            isDelivered = false
        )
        _chatMessages.update { it + optimisticMsg }

        val gen = sessionGeneration
        launchSafely {
            ensureAndUploadChatKey()
            val myKeys = withContext(Dispatchers.Default) { getCachedChatKeyPair(me) }
            val peerPub = resolveVerifiedPeerKeyForSending(peer).getOrElse { err ->
                if (gen == sessionGeneration && _activeChatPeer.value.equals(peer, ignoreCase = true)) {
                    _chatMessages.update { list -> list.filterNot { it.id == tempId } }
                }
                showMessage(err.message ?: msg("سیکیورٹی کی کی تصدیق ناکام", "Peer key verification failed"))
                return@launchSafely
            }
            if (myKeys == null) {
                if (gen == sessionGeneration && _activeChatPeer.value.equals(peer, ignoreCase = true)) {
                    _chatMessages.update { list -> list.filterNot { it.id == tempId } }
                }
                showMessage(msg("انکرپشن کی دستیاب نہیں ہے", "Local encryption key unavailable"))
                return@launchSafely
            }
            val encryptedPayload = withContext(Dispatchers.Default) {
                ChatE2EECrypto.encrypt(
                    plaintext = plaintextToEncrypt,
                    myPrivBase64 = myKeys.second,
                    peerPubBase64 = peerPub,
                    userA = me,
                    userB = peer
                )
            }
            cloudSync.enforceStrictConversationMode(me, peer)
            if (gen == sessionGeneration && _activeChatPeer.value.equals(peer, ignoreCase = true)) {
                _chatEncryptionMode.value = ChatEncryptionMode.STRICT_E2EE
            }
            lastTypingHeartbeatMs = 0L
            cloudSync.sendChatMessage(peer, encryptedPayload).fold(
                onSuccess = { sent ->
                    val confirmed = sent.copy(text = plaintextToEncrypt)
                    if (gen == sessionGeneration && _loggedInUsername.value == me) {
                        if (_activeChatPeer.value.equals(peer, ignoreCase = true)) {
                            _chatMessages.update { list ->
                                val withoutTemp = list.filterNot { it.id == tempId }
                                if (withoutTemp.any { it.id == confirmed.id }) withoutTemp
                                else withoutTemp + confirmed
                            }
                            chatHistoryCache[chatCacheKey(peer)] = _chatMessages.value
                        }
                        withContext(Dispatchers.IO) {
                            chatMediaDb.upsertCachedChatMessage(me, peer, confirmed)
                        }
                    }
                },
                onFailure = { err ->
                    if (gen == sessionGeneration && _activeChatPeer.value.equals(peer, ignoreCase = true)) {
                        _chatMessages.update { list -> list.filterNot { it.id == tempId } }
                    }
                    showMessage(err.message ?: msg("پیغام نہیں بھیجا جا سکا", "Could not send message"))
                }
            )
        }
    }

    fun sendChatPhoto(uri: Uri) {
        val peer = _activeChatPeer.value ?: return
        if (_chatSending.value) return
        if (!cloudSync.isEnabled) {
            showMessage(msg("چیٹ کے لیے انٹرنیٹ اور لاگ ان ضروری ہے", "Internet & sign-in required for chat"))
            return
        }
        launchSafely {
            _chatSending.value = true
            try {
                // Verify peer key BEFORE reading or decoding user media
                val peerPubResult = resolveVerifiedPeerKeyForSending(peer)
                val verifiedPeerPub = peerPubResult.getOrElse { err ->
                    showMessage(err.message ?: msg("سیکیورٹی کی کی تصدیق ناکام", "Peer key verification failed"))
                    return@launchSafely
                }
                val compressedBytes = withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val maxRawPhotoBytes = 15 * 1024 * 1024
                    val rawBytes = resolver.openInputStream(uri)?.use { input ->
                        val buffer = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(16_384)
                        var total = 0
                        while (true) {
                            val n = input.read(chunk)
                            if (n < 0) break
                            total += n
                            if (total > maxRawPhotoBytes) error("Photo file is too large (max 15 MB)")
                            buffer.write(chunk, 0, n)
                        }
                        buffer.toByteArray()
                    } ?: error("Could not read photo")
                    val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                    val targetMaxDim = 2048
                    val maxDim = maxOf(opts.outWidth, opts.outHeight).coerceAtLeast(1)
                    var sample = 1
                    while (maxDim / (sample * 2) >= targetMaxDim) sample *= 2
                    val decodeOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                    val rawBmp = android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                        ?: error("Invalid image")
                    // Fix camera EXIF rotation so portrait photos never arrive sideways
                    val rotationDeg = runCatching {
                        val exif = android.media.ExifInterface(java.io.ByteArrayInputStream(rawBytes))
                        when (exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)) {
                            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                            else -> 0f
                        }
                    }.getOrDefault(0f)
                    val bmp = if (rotationDeg != 0f) {
                        val m = android.graphics.Matrix().apply { postRotate(rotationDeg) }
                        val rotated = android.graphics.Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, m, true)
                        if (rotated !== rawBmp) rawBmp.recycle()
                        rotated
                    } else rawBmp
                    val scale = if (maxOf(bmp.width, bmp.height) > targetMaxDim) {
                        targetMaxDim.toFloat() / maxOf(bmp.width, bmp.height).toFloat()
                    } else 1f
                    val scaled = if (scale < 1f) {
                        android.graphics.Bitmap.createScaledBitmap(
                            bmp,
                            (bmp.width * scale).toInt().coerceAtLeast(1),
                            (bmp.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else bmp
                    val out = java.io.ByteArrayOutputStream()
                    // Full HD+ quality (90% JPEG) bounded safely below ChatE2EECrypto.MAX_MEDIA_BYTES (2 MiB)
                    val maxCompressedBytes = 1_900_000
                    var quality = 90
                    scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, out)
                    while (out.size() > maxCompressedBytes && quality > 70) {
                        out.reset()
                        quality -= 6
                        scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, out)
                    }
                    if (scaled !== bmp) scaled.recycle()
                    bmp.recycle()
                    out.toByteArray()
                }
                sendEncryptedMediaBytes(
                    peer = peer,
                    verifiedPeerPub = verifiedPeerPub,
                    mediaType = "image",
                    durationMs = 0L,
                    plainBytes = compressedBytes,
                    fileExt = "jpg"
                )
            } finally {
                _chatSending.value = false
            }
        }
    }

    fun sendChatVoice(audioFile: java.io.File, durationMs: Long) {
        val peer = _activeChatPeer.value ?: return
        if (_chatSending.value) {
            runCatching { audioFile.delete() }
            return
        }
        if (!cloudSync.isEnabled) {
            runCatching { audioFile.delete() }
            showMessage(msg("چیٹ کے لیے انٹرنیٹ اور لاگ ان ضروری ہے", "Internet & sign-in required for chat"))
            return
        }
        launchSafely {
            _chatSending.value = true
            try {
                val peerPubResult = resolveVerifiedPeerKeyForSending(peer)
                val verifiedPeerPub = peerPubResult.getOrElse { err ->
                    runCatching { audioFile.delete() }
                    showMessage(err.message ?: msg("سیکیورٹی کی کی تصدیق ناکام", "Peer key verification failed"))
                    return@launchSafely
                }
                val bytes = withContext(Dispatchers.IO) {
                    val data = if (audioFile.exists() && audioFile.length() <= ChatE2EECrypto.MAX_MEDIA_BYTES) {
                        audioFile.readBytes()
                    } else ByteArray(0)
                    runCatching { audioFile.delete() }
                    data
                }
                if (bytes.isEmpty() || bytes.size > 950_000) {
                    showMessage(msg("وائس میسج خالی یا بہت بڑا ہے", "Voice message is empty or too long"))
                    return@launchSafely
                }
                sendEncryptedMediaBytes(
                    peer = peer,
                    verifiedPeerPub = verifiedPeerPub,
                    mediaType = "voice",
                    durationMs = durationMs,
                    plainBytes = bytes,
                    fileExt = "m4a"
                )
            } finally {
                _chatSending.value = false
            }
        }
    }

    private suspend fun sendEncryptedMediaBytes(
        peer: String,
        verifiedPeerPub: String,
        mediaType: String,
        durationMs: Long,
        plainBytes: ByteArray,
        fileExt: String
    ) {
        ensureAndUploadChatKey()
        val me = _loggedInUsername.value
        val myKeys = withContext(Dispatchers.IO) { cloudSync.getOrCreateChatE2EEKeyPair(me) }
        if (myKeys == null || !ChatE2EECrypto.isValidPublicKey(verifiedPeerPub)) {
            showMessage(
                msg(
                    "انکرپشن کی دستیاب نہیں ہے — میڈیا نہیں بھیجا گیا",
                    "Verified encryption key unavailable — media not sent"
                )
            )
            return
        }
        val encryptedPayload = withContext(Dispatchers.Default) {
            ChatE2EECrypto.encryptBytes(
                plainBytes = plainBytes,
                myPrivBase64 = myKeys.second,
                peerPubBase64 = verifiedPeerPub,
                userA = me,
                userB = peer
            )
        }
        cloudSync.enforceStrictConversationMode(me, peer)
        _chatEncryptionMode.value = ChatEncryptionMode.STRICT_E2EE
        lastTypingHeartbeatMs = 0L
        val gen = sessionGeneration
        cloudSync.sendChatMedia(peer, mediaType, durationMs, encryptedPayload).fold(
            onSuccess = { (mediaId, sentMsg) ->
                if (!isSafeMediaId(mediaId)) {
                    showMessage(msg("غلط میڈیا آئی ڈی", "Invalid media identifier"))
                    return@fold
                }
                val savedPath = withContext(Dispatchers.IO) {
                    val dir = java.io.File(getApplication<Application>().filesDir, "chat_media").apply { mkdirs() }
                    val file = java.io.File(dir, "$mediaId.$fileExt")
                    require(file.canonicalPath.startsWith(dir.canonicalPath + java.io.File.separator)) {
                        "Unsafe media file path"
                    }
                    file.writeBytes(plainBytes)
                    chatMediaDb.saveChatMedia(mediaId, peer, mediaType, durationMs, file.absolutePath)
                    file.absolutePath
                }
                if (gen == sessionGeneration && _loggedInUsername.value == me) {
                    _chatMediaPaths.update { it + (mediaId to savedPath) }
                    if (_activeChatPeer.value.equals(peer, ignoreCase = true)) {
                        _chatMessages.update { list ->
                            if (list.any { it.id == sentMsg.id }) list else list + sentMsg
                        }
                    }
                }
            },
            onFailure = { err ->
                showMessage(err.message ?: msg("میڈیا نہیں بھیجا جا سکا", "Could not send media"))
            }
        )
    }

    fun ensureChatMediaLoaded(
        mediaId: String,
        mediaType: String,
        durationMs: Long,
        peerUsername: String,
        isFromMe: Boolean
    ) {
        if (!isSafeMediaId(mediaId)) {
            _chatMediaUnavailable.update { it + mediaId }
            return
        }
        val existing = _chatMediaPaths.value[mediaId]
        if (!existing.isNullOrBlank() && java.io.File(existing).exists()) return
        viewModelScope.launch {
            val localCached = withContext(Dispatchers.IO) {
                val p = chatMediaDb.getChatMediaPath(mediaId)
                if (!p.isNullOrBlank() && java.io.File(p).exists()) p else null
            }
            if (localCached != null) {
                _chatMediaPaths.update { it + (mediaId to localCached) }
                return@launch
            }
            if (isFromMe || !cloudSync.isEnabled) {
                _chatMediaUnavailable.update { it + mediaId }
                return@launch
            }
            val me = _loggedInUsername.value
            val myKeys = withContext(Dispatchers.IO) { cloudSync.getOrCreateChatE2EEKeyPair(me) }
            if (myKeys == null) {
                _chatMediaUnavailable.update { it + mediaId }
                return@launch
            }
            // Media download MUST use a verified/pinned peer key — never an unverified server key.
            val peerPub = if (_activeChatPeer.value.equals(peerUsername, ignoreCase = true)) {
                _chatPeerTrustStatus.value.verifiedPublicKeyOrNull.orEmpty()
            } else {
                val candidateKey = _chatThreads.value
                    .find { it.username.equals(peerUsername, ignoreCase = true) }
                    ?.chatPublicKey.orEmpty()
                applyVerifiedPeerPublicKey(peerUsername, candidateKey, updateActiveState = false)
                    .verifiedPublicKeyOrNull.orEmpty()
            }
            if (peerPub.isBlank()) {
                _chatMediaUnavailable.update { it + mediaId }
                return@launch
            }
            val fetched = cloudSync.fetchChatMedia(mediaId).getOrNull()
            if (fetched == null) {
                _chatMediaUnavailable.update { it + mediaId }
                return@launch
            }
            val plainBytes = withContext(Dispatchers.Default) {
                ChatE2EECrypto.decryptBytes(
                    payload = fetched.third,
                    myPrivBase64 = myKeys.second,
                    peerPubBase64 = peerPub,
                    userA = me,
                    userB = peerUsername,
                    maxPlainBytes = ChatE2EECrypto.MAX_MEDIA_BYTES
                ).getOrNull()
            }
            if (plainBytes == null || plainBytes.isEmpty()) {
                _chatMediaUnavailable.update { it + mediaId }
                return@launch
            }
            val ext = if (mediaType == "voice") "m4a" else "jpg"
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = java.io.File(getApplication<Application>().filesDir, "chat_media").apply { mkdirs() }
                    val file = java.io.File(dir, "$mediaId.$ext")
                    require(file.canonicalPath.startsWith(dir.canonicalPath + java.io.File.separator)) {
                        "Unsafe media file path"
                    }
                    file.writeBytes(plainBytes)
                    chatMediaDb.saveChatMedia(mediaId, peerUsername, mediaType, durationMs, file.absolutePath)
                    file.absolutePath
                }.getOrNull()
            }
            if (savedPath == null) {
                _chatMediaUnavailable.update { it + mediaId }
                return@launch
            }
            _chatMediaPaths.update { it + (mediaId to savedPath) }
            // Delete from MongoDB only after authenticated decryption and durable local write succeed.
            cloudSync.ackDeleteChatMedia(mediaId)
        }
    }

    fun deleteChatMessage(message: ChatMessageItem, forEveryone: Boolean) {
        launchSafely {
            addHiddenMessageId(message.id)
            _chatMessages.update { list -> list.filterNot { it.id == message.id } }
            val activePeerNow = _activeChatPeer.value
            if (!activePeerNow.isNullOrBlank()) {
                chatHistoryCache[chatCacheKey(activePeerNow)] = _chatMessages.value
            }
            val me = _loggedInUsername.value
            withContext(Dispatchers.IO) { chatMediaDb.deleteCachedChatMessage(me, message.id) }
            if (message.text.startsWith("MEDIA1:")) {
                val parts = message.text.split(':')
                if (parts.size >= 3) {
                    val mediaId = parts[2]
                    withContext(Dispatchers.IO) { chatMediaDb.deleteChatMedia(mediaId) }
                    _chatMediaPaths.update { it - mediaId }
                }
            }
            if (forEveryone && message.fromMe && cloudSync.isEnabled) {
                cloudSync.deleteChatMessage(message.id).onFailure { err ->
                    showMessage(err.message ?: msg("سرور سے حذف نہیں ہو سکا", "Could not delete from server"))
                }
            } else {
                showMessage(msg("✓ پیغام حذف ہو گیا", "✓ Message deleted"))
            }
        }
    }

    fun saveChatPhotoToGallery(localPath: String) {
        launchSafely {
            val file = java.io.File(localPath)
            if (!file.exists()) {
                showMessage(msg("تصویر موجود نہیں ہے", "Photo file not found"))
                return@launchSafely
            }
            withContext(Dispatchers.IO) {
                val ctx = getApplication<Application>()
                val fileName = "HisaabChat_${System.currentTimeMillis()}.jpg"
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    val values = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(
                            android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                            "${android.os.Environment.DIRECTORY_PICTURES}/HisaabChat"
                        )
                        put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val uri = ctx.contentResolver.insert(
                        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        values
                    ) ?: error("Could not create MediaStore entry")
                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { it.copyTo(out) }
                    }
                    values.clear()
                    values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
                    ctx.contentResolver.update(uri, values, null, null)
                } else {
                    @Suppress("DEPRECATION")
                    val dir = java.io.File(
                        android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),
                        "HisaabChat"
                    ).apply { mkdirs() }
                    val dest = java.io.File(dir, fileName)
                    file.copyTo(dest, overwrite = true)
                    android.media.MediaScannerConnection.scanFile(ctx, arrayOf(dest.absolutePath), arrayOf("image/jpeg"), null)
                }
            }
            showMessage(msg("✓ تصویر گیلری میں محفوظ ہو گئی", "✓ Photo saved to Gallery"))
        }
    }

    /** Called from the activity's onStart/onStop. */
    fun onAppForeground(foreground: Boolean) {
        inForeground.value = foreground
        ChatNotificationWorker.isAppInForeground = foreground
        val nowMs = System.currentTimeMillis()
        if (foreground) {
            val freshToday = UrduUtils.todayIso()
            if (_todayIso.value != freshToday) {
                _todayIso.value = freshToday
            }
            if (wasBackgroundedForLock) {
                val elapsed = (nowMs - backgroundedAtMs).coerceAtLeast(0L)
                // Fail-closed: treat any persisted raw PIN entry as having a PIN even if Keystore is transiently unavailable
                val hasPin = SecureCredentialStore.hasRawEntry(appLockPrefs, "pin_sec")
                val shouldLock = AppLockPolicy.shouldLockOnForegroundReturn(
                    isLoggedIn = _isLoggedIn.value || _isLocalOfflineMode.value,
                    appLockEnabled = _appLockEnabled.value,
                    hasPin = hasPin,
                    wasBackgrounded = wasBackgroundedForLock,
                    externalFlowSuppressed = suppressNextBackgroundLock,
                    elapsedBackgroundMs = elapsed,
                    autoLockTimeoutMs = _appLockTimeoutMs.value
                )
                wasBackgroundedForLock = false
                suppressNextBackgroundLock = false
                if (shouldLock) {
                    clearUnlockedActivityTimestamp()
                    _isAppLocked.value = true
                } else if (!_isAppLocked.value && _appLockEnabled.value) {
                    recordUnlockedActivityTimestamp(nowMs)
                }
            }
            if (_isLoggedIn.value && cloudSync.needsReLogin) {
                _needsReLogin.value = true
                _offlinePinUnlocked.value = true
            }
            if (_isLoggedIn.value && cloudSync.isEnabled) {
                ChatNotificationWorker.clearNotification(getApplication())
                viewModelScope.launch { connectPusherIfConfigured() }
            }
            maybeRunAutoDriveBackup()
        } else {
            wasBackgroundedForLock = true
            backgroundedAtMs = nowMs
            if (!_isAppLocked.value && _appLockEnabled.value) {
                recordUnlockedActivityTimestamp(nowMs)
            } else if (_isAppLocked.value) {
                clearUnlockedActivityTimestamp()
            }
            pusherSocket.disconnect()
            flushPendingDriveBackupOnClose()
        }
    }

    fun login(username: String, password: String) {
        if (_isLoggingIn.value) return
        _loginError.value = null
        launchSafely {
            _isLoggingIn.value = true
            try {
                val previousUser = _loggedInUsername.value
                val wasReLogin = _needsReLogin.value
                CloudSyncManager.validateLoginUsername(_isLoggedIn.value, previousUser, username).getOrElse { err ->
                    _loginError.value = err.message ?: "Log out safely before switching accounts."
                    return@launchSafely
                }
                cloudSync.loginWithCredentials(username, password).fold(
                    onSuccess = { confirmedUser ->
                        val sameUser = !CloudSyncManager.shouldResetSyncPositionOnLogin(previousUser, confirmedUser)
                        _isLoggedIn.value = true
                        _needsReLogin.value = false
                        _offlineReadOnlyMode.value = false
                        _offlinePinUnlocked.value = false
                        _isLocalOfflineMode.value = false
                        _promptingCloudSignIn.value = false
                        appLockPrefs.edit().putBoolean("local_offline_mode", false).apply()
                        // Store salted PBKDF2-SHA256 hash in Android Keystore for offline Forgot-PIN recovery
                        val offlineHash = withContext(Dispatchers.Default) {
                            OfflinePasswordVerifier.createHash(confirmedUser, password)
                        }
                        SecureCredentialStore.putSecret(appLockPrefs, "offline_pwd_hash", offlineHash)
                        _isAdmin.value = cloudSync.isAdmin
                        _loggedInUsername.value = confirmedUser
                        _loginError.value = null
                        syncDriveUserState(confirmedUser)
                        if (wasReLogin && sameUser) {
                            showMessage(msg("سیشن بحال ہو گیا — مقامی ڈیٹا محفوظ ہے", "Session restored — local data preserved"))
                        }
                        if (cloudSync.isEnabled) {
                            startBackgroundSyncLoop()
                            startChatPollingLoop()
                            viewModelScope.launch { cloudSync.syncNow(repository) }
                        }
                    },
                    onFailure = { err ->
                        _loginError.value = err.message ?: "لاگ ان ناکام"
                    }
                )
            } finally {
                _isLoggingIn.value = false
            }
        }
    }

    fun register(username: String, password: String) {
        if (_isLoggingIn.value) return
        _loginError.value = null
        launchSafely {
            _isLoggingIn.value = true
            try {
                cloudSync.registerWithCredentials(username, password).fold(
                    onSuccess = { createdUser ->
                        repository.emptyKhataTrash(null, recordTombstones = false)
                        repository.emptyKhataAccountTrash(recordTombstones = false)
                        repository.restoreState(emptyLedger(state.value.settings))
                        _isLoggedIn.value = true
                        _isAdmin.value = false
                        _loggedInUsername.value = createdUser
                        _loginError.value = null
                        syncDriveUserState(createdUser)
                        if (cloudSync.isEnabled) {
                            startBackgroundSyncLoop()
                            startChatPollingLoop()
                        }
                    },
                    onFailure = { err ->
                        _loginError.value = err.message ?: "Registration failed."
                    }
                )
            } finally {
                _isLoggingIn.value = false
            }
        }
    }

    /** An empty ledger that keeps the settings belonging to this device rather than to the account. */
    private fun emptyLedger(keep: AppSettings) =
        HisaabState(settings = keep.copy(title = AppSettings().title, lockedDates = emptySet(), lastBackupAt = "", profilePhotoBase64 = ""))

    /**
     * Safe logout: flushes pending cash counts, syncs to Cloud, and backs up to Google Drive first.
     * NEVER wipes unsynced local data if either Cloud sync or Google Drive backup fails.
     */
    fun logout(
        acknowledgedUnsyncedRisk: Boolean = false,
        onSuccess: () -> Unit = {},
        onNeedsSecondWarning: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_isLoggingOut.value) return
        launchSafely {
            _isLoggingOut.value = true
            try {
                val hasData = LogoutCoordinator.hasLocalData(state.value)
                val hasUnsynced = cloudSync.hasUnsyncedChanges(repository)
                val cloudAvailable = cloudSync.isEnabled
                val result = LogoutCoordinator.executeSafeLogout(
                    hasLocalData = hasData,
                    shouldSyncCloud = cloudAvailable && (hasData || hasUnsynced),
                    shouldBackupDrive = driveBackup.isAutoBackupReady() && hasData,
                    hasExportedBackup = _hasExportedBackup.value,
                    hasUnsyncedChanges = hasUnsynced,
                    cloudSyncAvailable = cloudAvailable,
                    acknowledgedUnsyncedRisk = acknowledgedUnsyncedRisk,
                    flushPendingInputs = { cashCountDebouncer.flushAll() },
                    syncCloud = {
                        cloudSync.manualSyncToMongo(repository).map { Unit }
                    },
                    backupDrive = {
                        backupToGoogleDriveSyncForLogout()
                    },
                    clearLocalAndSignOut = {
                        sessionGeneration++
                        pollJob?.cancel()
                        chatPollJob?.cancel()
                        typingClearJob?.cancel()
                        pusherSocket.disconnect()
                        ChatNotificationWorker.cancel(getApplication())
                        _chatThreads.value = emptyList()
                        _chatMessages.value = emptyList()
                        _chatMediaPaths.value = emptyMap()
                        _chatMediaUnavailable.value = emptySet()
                        _activeChatPeer.value = null
                        _chatUnreadTotal.value = 0
                        _chatPeerOnline.value = false
                        _chatPeerLastSeenMs.value = 0L
                        _chatPeerTyping.value = false
                        chatMediaDb.clearAllChatMedia(getApplication<Application>().filesDir)
                        chatMediaDb.clearAllChatCache()
                        clearUnlockedActivityTimestamp()
                        com.ishtiaquddin.hisaab.util.BitmapMemoryCache.evictAll()
                        autoPushJob?.cancel()
                        autoDriveBackupJob?.cancel()
                        cashCountDebouncer.cancelAll()
                        driveRetryBackoff.reset()
                        driveBackup.clearDriveDirty()
                        LogoutCoordinator.unregisterFcmThenLogout(
                            unregisterFcm = { cloudSync.unregisterFcmToken() },
                            performLogout = { cloudSync.logout() }
                        )
                        val deviceSettings = state.value.settings
                        repository.emptyKhataTrash(null, recordTombstones = false)
                        repository.emptyKhataAccountTrash(recordTombstones = false)
                        repository.restoreState(emptyLedger(deviceSettings))
                        pendingRegisterUndos.clear()
                        pendingJournalUndos.clear()
                        pendingKhataUndos.clear()
                        _hasExportedBackup.value = false
                        _needsReLogin.value = false
                        _offlineReadOnlyMode.value = false
                        _offlinePinUnlocked.value = false
                        _isLocalOfflineMode.value = false
                        _promptingCloudSignIn.value = false
                        SecureCredentialStore.removeSecret(appLockPrefs, "offline_pwd_hash")
                        appLockPrefs.edit().putBoolean("local_offline_mode", false).apply()
                        _isLoggedIn.value = false
                        _isAdmin.value = false
                        _loggedInUsername.value = ""
                        syncDriveUserState("")
                        _adminUsers.value = emptyList()
                        _inspectedUser.value = null
                        _chatThreads.value = emptyList()
                        _chatUnreadTotal.value = 0
                        _activeChatPeer.value = null
                        _chatPeerPublicKey.value = ""
                        _chatPeerTrustStatus.value = PeerKeyPinStatus.Missing
                        _chatPeerKeyWarning.value = null
                        _chatSafetyNumber.value = ""
                        _chatSafetyNumberPayload.value = ""
                        _chatPeerTyping.value = false
                        _chatPeerOnline.value = false
                        _chatPeerLastSeenMs.value = 0L
                        _chatMediaPaths.value = emptyMap()
                        _chatMediaUnavailable.value = emptySet()
                        chatKeyUploadedForUser = ""
                        cachedChatKeyPair = null
                        decryptedMsgCache.clear()
                        chatHistoryCache.clear()
                        chatReactionsCache.clear()
                        _chatMessages.value = emptyList()
                        _loginError.value = null
                    }
                )
                result.fold(
                    onSuccess = { onSuccess() },
                    onFailure = { err ->
                        if (err is UnsyncedLogoutWarningRequiredException) {
                            val warning = msg(
                                "آپ کے پاس غیر سنک شدہ مقامی تبدیلیاں ہیں اور کلاؤڈ سنک دستیاب نہیں۔ پہلے دوبارہ لاگ ان کر کے سنک کریں، یا خطرے کی تصدیق کر کے آگے بڑھیں۔",
                                "You have unsynced local changes and cloud sync is unavailable. Please sign in to sync first, or confirm the second warning to continue."
                            )
                            onNeedsSecondWarning(warning)
                        } else {
                            val msg = err.message ?: msg(
                                "لاگ آؤٹ منسوخ: ڈیٹا سنک یا بیک اَپ نہیں ہو سکا، آپ کا ڈیٹا محفوظ ہے۔",
                                "Logout cancelled: sync or Drive backup failed. Your unsynced data was kept safe."
                            )
                            showMessage(msg)
                            onError(msg)
                        }
                    }
                )
            } finally {
                _isLoggingOut.value = false
            }
        }
    }

    private suspend fun backupToGoogleDriveSyncForLogout(): Result<Unit> {
        if (!driveUploadInFlight.compareAndSet(false, true)) {
            return Result.failure(IllegalStateException(msg("گوگل ڈرائیو بیک اَپ پہلے سے جاری ہے، چند سیکنڈ بعد کوشش کریں", "Google Drive backup is already in progress, please retry in a moment")))
        }
        _driveBusy.value = true
        return try {
            val snap = state.value
            val gen = driveBackup.captureDirtyGeneration()
            val json = withContext(Dispatchers.IO) {
                BackupManager.exportToDesktopV4Json(snap, _filters.value.registerDate)
            }
            driveBackup.uploadBackup(
                jsonContent = json,
                username = _loggedInUsername.value,
                isAutoBackup = false,
                recordCount = GoogleDriveBackupManager.countRecords(snap),
                uploadedGeneration = gen
            ).map {
                _driveLastBackupAt.value = driveBackup.lastDriveBackupAt
                repository.markBackupCompleted()
                Unit
            }
        } finally {
            driveUploadInFlight.set(false)
            _driveBusy.value = false
        }
    }

    fun loadAdminUsers() {
        launchSafely {
            _adminLoading.value = true
            try {
                cloudSync.fetchAdminUsers().fold(
                    onSuccess = { _adminUsers.value = it },
                    onFailure = { showMessage("یوزرز لوڈ نہ ہو سکے: ${it.message}") }
                )
            } finally {
                _adminLoading.value = false
            }
        }
    }

    fun createAdminUser(username: String, password: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        if (!guardWritable(onError)) return
        launchSafely {
            _adminLoading.value = true
            try {
                cloudSync.createAdminUser(username, password).fold(
                    onSuccess = { created ->
                        showMessage("نیا یوزر «$created» بن گیا")
                        onSuccess()
                        loadAdminUsers()
                    },
                    onFailure = { err -> onError(err.message ?: "خرابی") }
                )
            } finally {
                _adminLoading.value = false
            }
        }
    }

    fun inspectUserData(username: String) {
        launchSafely {
            _adminLoading.value = true
            try {
                cloudSync.fetchAdminUserState(username).fold(
                    onSuccess = { st -> _inspectedUser.value = username to st },
                    onFailure = { err -> showMessage("ڈیٹا لوڈ نہ ہو سکا: ${err.message}") }
                )
            } finally {
                _adminLoading.value = false
            }
        }
    }

    fun closeInspectedUser() {
        _inspectedUser.value = null
    }

    fun updateAdminUserCredentials(
        targetUsername: String,
        newUsername: String,
        newPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!guardWritable(onError)) return
        launchSafely {
            _adminLoading.value = true
            try {
                cloudSync.updateAdminUserCredentials(targetUsername, newUsername, newPassword).fold(
                    onSuccess = { updatedUser ->
                        showMessage(
                            msg(
                                "✓ یوزر «$updatedUser» کا یوزر نیم / پاس ورڈ اپ ڈیٹ ہو گیا",
                                "✓ Updated credentials for \"$updatedUser\""
                            )
                        )
                        onSuccess()
                        loadAdminUsers()
                    },
                    onFailure = { err ->
                        onError(err.message ?: msg("اپ ڈیٹ ناکام", "Update failed"))
                    }
                )
            } finally {
                _adminLoading.value = false
            }
        }
    }

    fun deleteAdminUser(username: String) {
        if (!guardWritable()) return
        launchSafely {
            _adminLoading.value = true
            try {
                cloudSync.deleteAdminUser(username).fold(
                    onSuccess = {
                        if (_inspectedUser.value?.first?.equals(username, ignoreCase = true) == true) {
                            _inspectedUser.value = null
                        }
                        showMessage("یوزر «$username» حذف ہو گیا")
                        loadAdminUsers()
                    },
                    onFailure = { err -> showMessage("یوزر حذف نہ ہو سکا: ${err.message}") }
                )
            } finally {
                _adminLoading.value = false
            }
        }
    }

    fun changeAccountCredentials(
        currentPassword: String,
        newUsername: String,
        newPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!guardWritable(onError)) return
        val prevUser = _loggedInUsername.value
        viewModelScope.launch {
            cloudSync.changeCredentials(currentPassword, newUsername, newPassword).fold(
                onSuccess = { updatedUser ->
                    val effectivePassword = newPassword.ifBlank { currentPassword }
                    withContext(Dispatchers.IO) {
                        val nextHash = OfflinePasswordVerifier.createHash(updatedUser, effectivePassword)
                        SecureCredentialStore.putSecret(appLockPrefs, "offline_pwd_hash", nextHash)
                    }
                    _loggedInUsername.value = updatedUser
                    if (!updatedUser.equals(prevUser, ignoreCase = true)) {
                        sessionGeneration++
                        cachedChatKeyPair = null
                        chatKeyUploadedForUser = ""
                        syncDriveUserState(updatedUser)
                        pusherSocket.disconnect()
                        connectPusherIfConfigured()
                    }
                    showMessage(msg("✓ اکاؤنٹ (یوزر نیم / پاس ورڈ) کامیابی سے تبدیل ہو گیا", "✓ Account credentials updated successfully"))
                    onSuccess()
                },
                onFailure = { err ->
                    onError(err.message ?: "خرابی")
                }
            )
        }
    }

    private fun scheduleAutoPush() {
        _hasExportedBackup.value = false
        driveRetryBackoff.reset()
        scheduleAutoDriveBackup()
        // Always record dirty edits when logged in, even if the Bearer token is missing or expired!
        cloudSync.markDirty()
        if (!cloudSync.isEnabled) return
        autoPushJob?.cancel()
        autoPushJob = viewModelScope.launch {
            delay(450)
            cloudSync.syncNow(repository)
        }
    }

    private fun scheduleAutoDriveBackup(delayMs: Long = 6_000L, markDirty: Boolean = true) {
        if (!_isLoggedIn.value || !driveBackup.isAutoBackupReady()) return
        if (markDirty) driveBackup.markDriveDirty()
        autoDriveBackupJob?.cancel()
        autoDriveBackupJob = viewModelScope.launch {
            delay(delayMs)
            if (driveBackup.hasPendingDriveBackup() && !_driveBusy.value) {
                backupToGoogleDriveNow(silent = true, isAutoBackup = true)
            }
        }
    }

    private fun flushPendingDriveBackupOnClose() {
        autoDriveBackupJob?.cancel()
        if (!_isLoggedIn.value || !driveBackup.hasPendingDriveBackup() || _driveBusy.value) return
        val snapshot = state.value
        val recordCount = GoogleDriveBackupManager.countRecords(snapshot)
        if (recordCount == 0) return
        if (!driveUploadInFlight.compareAndSet(false, true)) return
        _driveBusy.value = true
        val gen = driveBackup.captureDirtyGeneration()
        val regDate = _filters.value.registerDate
        val user = _loggedInUsername.value
        detachedBackupScope.launch {
            try {
                try {
                    val json = BackupManager.exportToDesktopV4Json(snapshot, regDate)
                    driveBackup.uploadBackup(
                        jsonContent = json,
                        username = user,
                        isAutoBackup = true,
                        recordCount = recordCount,
                        uploadedGeneration = gen
                    ).onSuccess {
                        _driveLastBackupAt.value = driveBackup.lastDriveBackupAt
                        repository.markBackupCompleted()
                    }
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // Best-effort close flush; dirty flag remains set for next retry
                }
            } finally {
                driveUploadInFlight.set(false)
                _driveBusy.value = false
                if (driveBackup.hasPendingDriveBackup() && inForeground.value) {
                    scheduleAutoDriveBackup()
                }
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    private fun msg(ur: String, en: String): String = if (_isEnglish.value) en else ur

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    // --- Navigation & Filters ---

    private val tabBackStack = TabBackStack(MainTab.DASHBOARD)

    fun selectTab(tab: MainTab) {
        tabBackStack.navigateTo(tab)
        _filters.update { it.copy(activeTab = tab) }
    }

    /**
     * Handles system Back press across sub-screens and tabs.
     * Returns true if navigated back inside the app, false if already at Dashboard root.
     */
    fun navigateBack(): Boolean {
        val f = _filters.value
        if (f.activeTab == MainTab.KHATA && f.selectedKhataId != null) {
            _filters.update { it.copy(selectedKhataId = null) }
            return true
        }
        if (f.activeTab == MainTab.CHAT && _activeChatPeer.value != null) {
            closeChatPeer()
            return true
        }
        val prevTab = tabBackStack.popBack() ?: return false
        _filters.update { it.copy(activeTab = prevTab) }
        return true
    }

    fun setRegisterDate(iso: String) {
        if (UrduUtils.isValidIsoDate(iso)) {
            _filters.update { it.copy(registerDate = iso, dateFilterMode = DateFilterMode.DAY) }
        }
    }

    fun shiftRegisterDate(delta: Long) = _filters.update {
        it.copy(registerDate = UrduUtils.shiftDate(it.registerDate, delta), dateFilterMode = DateFilterMode.DAY)
    }

    fun setDateFilterMode(mode: DateFilterMode) = _filters.update { it.copy(dateFilterMode = mode) }

    fun setDateRange(from: String, to: String) = _filters.update {
        it.copy(rangeFrom = from, rangeTo = to, dateFilterMode = DateFilterMode.RANGE)
    }

    fun setRegisterSearch(q: String) = _filters.update { it.copy(registerSearch = q) }

    fun selectParty(partyName: String?) = _filters.update { it.copy(selectedParty = partyName) }

    fun setJournalDate(iso: String) {
        if (UrduUtils.isValidIsoDate(iso)) _filters.update { it.copy(journalDate = iso) }
    }

    fun shiftJournalDate(delta: Long) = _filters.update {
        it.copy(journalDate = UrduUtils.shiftDate(it.journalDate, delta))
    }

    fun openKhata(khataId: String?) = _filters.update { it.copy(selectedKhataId = khataId) }
    fun setKhataSearch(q: String) = _filters.update { it.copy(khataSearch = q) }
    fun setKhataFilterTab(tab: KhataFilterTab) = _filters.update { it.copy(khataFilterTab = tab) }

    // --- Register helpers ---

    fun filteredRegisterEntries(s: HisaabState, f: UiFilters): List<RegisterEntry> {
        val knownParties = s.parties.map { it.name }.toSet()
        val hasUnassigned = s.registerEntries.any { it.branch.isBlank() || it.branch !in knownParties }
        val activeParty = when {
            f.selectedParty == UNASSIGNED_PARTY_KEY && hasUnassigned -> UNASSIGNED_PARTY_KEY
            f.selectedParty != null && f.selectedParty in knownParties -> f.selectedParty
            s.parties.isNotEmpty() -> s.parties.first().name
            hasUnassigned -> UNASSIGNED_PARTY_KEY
            else -> return emptyList()
        }
        val q = f.registerSearch.trim().lowercase()
        return s.registerEntries.filter { r ->
            val partyOk = if (activeParty == UNASSIGNED_PARTY_KEY) {
                r.branch.isBlank() || r.branch !in knownParties
            } else {
                r.branch == activeParty
            }
            val dateOk = when (f.dateFilterMode) {
                DateFilterMode.ALL -> true
                DateFilterMode.DAY -> r.entryDate == f.registerDate
                DateFilterMode.RANGE -> r.entryDate >= f.rangeFrom && r.entryDate <= f.rangeTo
            }
            val searchOk = q.isEmpty() ||
                r.sender.lowercase().contains(q) ||
                r.receiver.lowercase().contains(q) ||
                r.mobile.lowercase().contains(q) ||
                r.place.lowercase().contains(q) ||
                r.branch.lowercase().contains(q) ||
                r.balanceType.lowercase().contains(q)
            partyOk && dateOk && searchOk
        }
    }

    fun activeCurrencyCode(s: HisaabState, selectedParty: String?): String {
        if (selectedParty == UNASSIGNED_PARTY_KEY) return "pkr"
        val activeParty = selectedParty?.takeIf { name -> s.parties.any { it.name == name } }
            ?: s.parties.firstOrNull()?.name
            ?: return "pkr"
        return s.parties.find { it.name == activeParty }?.currency ?: "pkr"
    }

    fun computeDailySummary(s: HisaabState, selectedParty: String?): List<DailySummaryRow> {
        val knownParties = s.parties.map { it.name }.toSet()
        val list = if (selectedParty == UNASSIGNED_PARTY_KEY) {
            s.registerEntries.filter { it.branch.isBlank() || it.branch !in knownParties }
        } else {
            val activeParty = selectedParty?.takeIf { it in knownParties }
                ?: s.parties.firstOrNull()?.name
                ?: return emptyList()
            s.registerEntries.filter { it.branch == activeParty }
        }
        return list.groupBy { it.entryDate }
            .entries
            .sortedByDescending { it.key }
            .map { (date, rows) ->
                DailySummaryRow(
                    date = date,
                    count = rows.size,
                    totalBalance = UrduUtils.sumAmounts(rows.map { it.balance }).toDouble(),
                    totalAed = UrduUtils.sumAmounts(rows.map { it.aed }).toDouble(),
                    totalPkr = UrduUtils.sumAmounts(rows.map { it.pkr }).toDouble()
                )
            }
    }

    // --- Mutations ---

    fun addParty(name: String, currency: String, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        if (!guardWritable(onError)) return
        launchSafely {
            repository.addParty(name, currency).fold(
                onSuccess = {
                    val trimmed = name.trim()
                    _filters.update { it.copy(selectedParty = trimmed) }
                    showMessage(msg("پارٹی «$trimmed» شامل کر دی گئی", "Party \"$trimmed\" added"))
                    onSuccess()
                    scheduleAutoPush()
                },
                onFailure = { onError(it.message ?: "خرابی") }
            )
        }
    }

    fun updateParty(oldName: String, newName: String, currency: String, onError: (String) -> Unit = {}) {
        if (!guardWritable(onError)) return
        launchSafely {
            repository.updateParty(oldName, newName, currency).fold(
                onSuccess = {
                    if (_filters.value.selectedParty == oldName) {
                        _filters.update { it.copy(selectedParty = newName.trim()) }
                    }
                    showMessage(msg("پارٹی اپ ڈیٹ ہو گئی", "Party updated"))
                    scheduleAutoPush()
                },
                onFailure = { onError(it.message ?: "خرابی") }
            )
        }
    }

    fun deleteParty(name: String) {
        if (!guardWritable()) return
        launchSafely {
            repository.deleteParty(name).fold(
                onSuccess = {
                    if (_filters.value.selectedParty == name) {
                        val fallback = state.value.parties.firstOrNull()?.name
                        _filters.update { it.copy(selectedParty = fallback) }
                    }
                    showMessage(msg("پارٹی حذف کر دی گئی", "Party deleted"))
                    scheduleAutoPush()
                },
                onFailure = { err ->
                    showMessage(err.message ?: msg("پارٹی حذف نہیں کی جا سکی", "Cannot delete party"))
                }
            )
        }
    }

    private val registerSaveInFlight = java.util.concurrent.atomic.AtomicBoolean(false)
    private val journalSaveInFlight = java.util.concurrent.atomic.AtomicBoolean(false)
    private val khataAccountSaveInFlight = java.util.concurrent.atomic.AtomicBoolean(false)
    private val khataEntrySaveInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    fun saveRegisterEntry(
        entry: RegisterEntry,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {},
        onDuplicate: (RegisterEntry) -> Unit = {}
    ) {
        if (!guardWritable(onError)) return
        if (!registerSaveInFlight.compareAndSet(false, true)) {
            onError(msg("محفوظ کیا جا رہا ہے، براہِ کرم انتظار کریں", "Save already in progress, please wait"))
            return
        }
        launchSafely {
            try {
                repository.upsertRegisterEntry(entry).fold(
                    onSuccess = {
                        onSuccess()
                        scheduleAutoPush()
                    },
                    onFailure = { err ->
                        if (err is com.ishtiaquddin.hisaab.data.DuplicateRegisterOrderException) {
                            onDuplicate(err.existing)
                        } else {
                            onError(err.message ?: "خرابی")
                        }
                    }
                )
            } finally {
                registerSaveInFlight.set(false)
            }
        }
    }

    fun deleteRegisterEntry(id: String) {
        if (!guardWritable()) return
        val list = state.value.registerEntries
        val idx = list.indexOfFirst { it.id == id }
        if (idx >= 0) pendingRegisterUndos[id] = idx to list[idx]
        launchSafely {
            repository.deleteRegisterEntry(id).fold(
                onSuccess = { scheduleAutoPush() },
                onFailure = {
                    pendingRegisterUndos.remove(id)
                    showMessage(it.message ?: "خرابی")
                }
            )
        }
    }

    /** Brings back the entry deleted under [id], if its snackbar undo was tapped in time. */
    fun undoRegisterDelete(id: String) {
        if (!guardWritable()) return
        val (index, entry) = pendingRegisterUndos.remove(id) ?: return
        launchSafely {
            if (repository.restoreRegisterEntry(index, entry)) {
                showMessage(msg("حذف شدہ اندراج واپس آ گیا", "Deleted entry restored"))
                scheduleAutoPush()
            } else if (entry.entryDate in state.value.settings.lockedDates) {
                showMessage(HisaabRepository.LOCKED_DAY_MESSAGE)
            }
        }
    }

    /** Called when the undo snackbar for [id] goes away untouched. */
    fun discardRegisterUndo(id: String) {
        pendingRegisterUndos.remove(id)
    }

    fun toggleLockDate(isoDate: String) {
        if (!guardWritable()) return
        launchSafely {
            repository.toggleLockDate(isoDate)
            scheduleAutoPush()
        }
    }

    fun saveJournalEntry(entry: JournalEntry, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        if (!guardWritable(onError)) return
        if (!journalSaveInFlight.compareAndSet(false, true)) return
        launchSafely {
            try {
                repository.upsertJournalEntry(entry).fold(
                    onSuccess = {
                        onSuccess()
                        scheduleAutoPush()
                    },
                    onFailure = {
                        val err = it.message ?: "غلط رقم"
                        showMessage(err)
                        onError(err)
                    }
                )
            } finally {
                journalSaveInFlight.set(false)
            }
        }
    }

    fun deleteJournalEntry(id: String) {
        if (!guardWritable()) return
        val list = state.value.journalEntries
        val idx = list.indexOfFirst { it.id == id }
        if (idx >= 0) pendingJournalUndos[id] = idx to list[idx]
        launchSafely {
            repository.deleteJournalEntry(id).fold(
                onSuccess = { scheduleAutoPush() },
                onFailure = {
                    pendingJournalUndos.remove(id)
                    showMessage(it.message ?: "خرابی")
                }
            )
        }
    }

    fun undoJournalDelete(id: String) {
        if (!guardWritable()) return
        val (index, entry) = pendingJournalUndos.remove(id) ?: return
        launchSafely {
            if (repository.restoreJournalEntry(index, entry)) {
                showMessage(msg("روزنامچہ اندراج واپس آ گیا", "Journal entry restored"))
                scheduleAutoPush()
            } else if (entry.date in state.value.settings.lockedDates) {
                showMessage(HisaabRepository.LOCKED_DAY_MESSAGE)
            }
        }
    }

    fun discardJournalUndo(id: String) {
        pendingJournalUndos.remove(id)
    }

    fun setCashCount(isoDate: String, amount: String) {
        if (!guardWritable()) return
        // Validate strict financial format before scheduling persistence or cloud sync (non-negative!)
        val validation = UrduUtils.validateAndNormalizeAmount(amount, fieldLabelUr = "نقدی رقم", allowNegative = false)
        if (validation.isFailure) {
            showMessage(validation.exceptionOrNull()?.message ?: "غلط نقدی رقم")
            return
        }
        // Debounce independently per date so switching dates never cancels an earlier date's save
        cashCountDebouncer.schedule(isoDate) {
            repository.setCashCount(isoDate, amount).fold(
                onSuccess = { scheduleAutoPush() },
                onFailure = { showMessage(it.message ?: "غلط نقدی رقم") }
            )
        }
    }

    fun saveKhataAccount(account: KhataAccount, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        if (!guardWritable(onError)) return
        if (!khataAccountSaveInFlight.compareAndSet(false, true)) {
            onError(msg("محفوظ کیا جا رہا ہے، براہِ کرم انتظار کریں", "Save already in progress, please wait"))
            return
        }
        launchSafely {
            try {
                repository.upsertKhataAccount(account).fold(
                    onSuccess = {
                        onSuccess()
                        scheduleAutoPush()
                    },
                    onFailure = { onError(it.message ?: "خرابی") }
                )
            } finally {
                khataAccountSaveInFlight.set(false)
            }
        }
    }

    fun deleteKhataAccount(id: String) {
        if (!guardWritable()) return
        launchSafely {
            repository.deleteKhataAccount(id)
            if (_filters.value.selectedKhataId == id) {
                _filters.update { it.copy(selectedKhataId = null) }
            }
            showMessage(
                msg(
                    "کھاتہ ری سائیکل بن میں منتقل ہو گیا (30 دن تک محفوظ)",
                    "Account moved to Recycle Bin (kept for 30 days)"
                )
            )
            scheduleAutoPush()
        }
    }

    fun restoreKhataAccountFromTrash(trashId: String) {
        if (!guardWritable()) return
        launchSafely {
            repository.restoreKhataAccountFromTrash(trashId).fold(
                onSuccess = { name ->
                    showMessage(
                        msg(
                            "کھاتہ «$name» بحال ہو گیا",
                            "Account \"$name\" restored"
                        )
                    )
                    scheduleAutoPush()
                },
                onFailure = { err ->
                    showMessage(err.message ?: msg("بحالی ناکام", "Restore failed"))
                }
            )
        }
    }

    fun permanentlyDeleteKhataAccountTrash(trashId: String) {
        if (!guardWritable()) return
        launchSafely {
            repository.permanentlyDeleteKhataAccountTrash(trashId)
            scheduleAutoPush()
        }
    }

    fun emptyKhataAccountTrash() {
        if (!guardWritable()) return
        launchSafely {
            repository.emptyKhataAccountTrash()
            scheduleAutoPush()
            showMessage(
                msg(
                    "حذف شدہ کھاتوں کا ری سائیکل بن خالی کر دیا گیا",
                    "Deleted accounts Recycle Bin emptied"
                )
            )
        }
    }

    fun saveKhataEntry(entry: KhataEntry, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        if (!guardWritable(onError)) return
        if (!khataEntrySaveInFlight.compareAndSet(false, true)) return
        launchSafely {
            try {
                repository.upsertKhataEntry(entry).fold(
                    onSuccess = {
                        onSuccess()
                        scheduleAutoPush()
                    },
                    onFailure = { onError(it.message ?: "خرابی") }
                )
            } finally {
                khataEntrySaveInFlight.set(false)
            }
        }
    }

    fun deleteKhataEntry(id: String) {
        if (!guardWritable()) return
        val list = state.value.khataEntries
        val idx = list.indexOfFirst { it.id == id }
        if (idx >= 0) pendingKhataUndos[id] = idx to list[idx]
        launchSafely {
            repository.deleteKhataEntry(id)
            scheduleAutoPush()
        }
    }

    fun undoKhataDelete(id: String) {
        if (!guardWritable()) return
        val (index, entry) = pendingKhataUndos.remove(id) ?: return
        launchSafely {
            if (repository.restoreKhataEntry(index, entry)) {
                showMessage(msg("کھاتہ اندراج واپس آ گیا", "Khata entry restored"))
                scheduleAutoPush()
            }
        }
    }

    fun discardKhataUndo(id: String) {
        pendingKhataUndos.remove(id)
    }

    fun restoreKhataFromTrash(trashId: String) {
        if (!guardWritable()) return
        launchSafely {
            repository.restoreKhataFromTrash(trashId).fold(
                onSuccess = {
                    showMessage(
                        if (_isEnglish.value) "Entry restored from Recycle Bin"
                        else "اندراج ری سائیکل بن سے بحال ہو گیا"
                    )
                    scheduleAutoPush()
                },
                onFailure = { err ->
                    showMessage(err.message ?: "Restore failed")
                }
            )
        }
    }

    fun permanentlyDeleteKhataTrash(trashId: String) {
        if (!guardWritable()) return
        launchSafely {
            repository.permanentlyDeleteKhataTrash(trashId)
            scheduleAutoPush()
        }
    }

    fun emptyKhataTrash(khataId: String? = null) {
        if (!guardWritable()) return
        launchSafely {
            repository.emptyKhataTrash(khataId)
            scheduleAutoPush()
            showMessage(
                if (_isEnglish.value) "Recycle Bin emptied"
                else "ری سائیکل بن خالی کر دیا گیا"
            )
        }
    }

    fun updateTitle(title: String) {
        if (!guardWritable()) return
        launchSafely {
            repository.updateTitle(title)
            showMessage(msg("رجسٹر کا عنوان محفوظ ہو گیا", "Register title saved"))
            scheduleAutoPush()
        }
    }

    fun toggleDarkTheme() {
        launchSafely { repository.toggleDarkTheme() }
    }

    fun setProfilePhoto(uri: Uri) {
        if (!guardWritable()) return
        launchSafely {
            val encoded = withContext(Dispatchers.IO) {
                encodeProfilePhotoBase64(uri)
            }
            if (encoded.isNullOrBlank()) {
                showMessage(msg("فوٹو لوڈ نہیں ہو سکا", "Could not load photo"))
                return@launchSafely
            }
            repository.updateProfilePhoto(encoded)
            scheduleAutoPush()
            showMessage(msg("پروفائل فوٹو محفوظ اور سنک ہو گیا", "Profile photo saved & synced"))
        }
    }

    fun clearProfilePhoto() {
        if (!guardWritable()) return
        launchSafely {
            repository.updateProfilePhoto("")
            scheduleAutoPush()
            showMessage(msg("پروفائل فوٹو ہٹا دیا گیا", "Profile photo removed"))
        }
    }

    private fun encodeProfilePhotoBase64(uri: Uri): String? = runCatching {
        val resolver = getApplication<Application>().contentResolver
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > 512) sample *= 2

        val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        val rawBmp = resolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val size = minOf(rawBmp.width, rawBmp.height)
        val x = (rawBmp.width - size) / 2
        val y = (rawBmp.height - size) / 2
        val square = android.graphics.Bitmap.createBitmap(rawBmp, x, y, size, size)
        if (square != rawBmp) rawBmp.recycle()

        val scaled = android.graphics.Bitmap.createScaledBitmap(square, 192, 192, true)
        if (scaled != square) square.recycle()

        val out = java.io.ByteArrayOutputStream()
        scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out)
        scaled.recycle()
        android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
    }.getOrNull()

    fun updateAuditParams(rate: String, fee: String) {
        if (!guardWritable()) return
        launchSafely {
            repository.updateAuditParams(rate, fee).fold(
                onSuccess = { scheduleAutoPush() },
                onFailure = { showMessage(it.message ?: "غلط آڈٹ رقم") }
            )
        }
    }

    // --- Backup & Restore ---

    fun exportBackupJson(uri: Uri) {
        launchSafely("بیک اَپ محفوظ کرنے میں خرابی") {
            withContext(Dispatchers.IO) {
                val json = BackupManager.exportToDesktopV4Json(state.value, _filters.value.registerDate)
                writeTextTo(uri, json)
            }
            repository.markBackupCompleted()
            _hasExportedBackup.value = true
            showMessage("بیک اَپ کامیابی سے محفوظ ہو گیا")
        }
    }

    fun importBackupJson(uri: Uri) {
        if (!guardWritable()) return
        launchSafely("فائل پڑھنے میں خرابی") {
            val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "local-backup.json"
            val raw = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("فائل نہیں کھل سکی")
            }
            prepareRestoreFromJson(raw, sourceFileName = fileName, sourceUsername = "")
        }
    }

    fun prepareRestoreFromJson(rawJson: String, sourceFileName: String = "", sourceUsername: String = "") {
        if (!guardWritable()) return
        launchSafely("بیک اَپ فائل درست نہیں") {
            val (newState, preview) = withContext(Dispatchers.IO) {
                BackupManager.parseDesktopV4Json(
                    rawJson = rawJson,
                    currentSettings = state.value.settings,
                    sourceFileName = sourceFileName,
                    sourceUsername = sourceUsername
                )
            }
            _pendingRestore.value = newState to preview
        }
    }

    fun cancelRestore() {
        _pendingRestore.value = null
    }

    fun confirmRestore() {
        if (!guardWritable()) return
        val target = _pendingRestore.value?.first ?: return
        _pendingRestore.value = null
        launchSafely {
            // Always replace trash to match the backup (if backup has empty trash, local trash is cleared!)
            repository.restoreState(target, replaceTrash = true)
            _filters.update { it.copy(selectedParty = null, selectedKhataId = null) }
            showMessage(msg("بیک اَپ کامیابی سے بحال ہو گیا", "Backup restored successfully"))
            scheduleAutoPush()
        }
    }

    fun exportRegisterCsv(uri: Uri) {
        launchSafely("ایکسپورٹ میں خرابی") {
            withContext(Dispatchers.IO) {
                val s = state.value
                val csv = BackupManager.exportRegisterCsv(
                    filteredRegisterEntries(s, _filters.value),
                    activeCurrencyCode(s, _filters.value.selectedParty)
                )
                writeTextTo(uri, csv)
            }
            showMessage("رجسٹر CSV ایکسپورٹ ہو گیا")
        }
    }

    fun exportJournalCsv(uri: Uri) {
        launchSafely("ایکسپورٹ میں خرابی") {
            withContext(Dispatchers.IO) {
                val s = state.value
                val date = _filters.value.journalDate
                val csv = BackupManager.exportJournalCsv(
                    s.journalEntries.filter { it.date == date },
                    repository.computeOpeningCash(s, date)
                )
                writeTextTo(uri, csv)
            }
            showMessage("روزنامچہ CSV ایکسپورٹ ہو گیا")
        }
    }

    /** Content-provider streams must be opened off the main thread; a null one means the target refused to open. */
    private fun writeTextTo(uri: Uri, text: String) {
        val out = getApplication<Application>().contentResolver.openOutputStream(uri) ?: error("فائل نہیں کھل سکی")
        out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    fun syncToMongoNow() {
        if (_isSyncing.value) return
        launchSafely {
            _isSyncing.value = true
            try {
                cloudSync.manualSyncToMongo(repository).fold(
                    onSuccess = { rev ->
                        showMessage(msg("✓ ڈیٹا MongoDB میں کامیابی سے محفوظ و سنک ہو گیا (Rev #$rev)", "✓ Synced to cloud successfully (Rev #$rev)"))
                    },
                    onFailure = { err ->
                        showMessage(msg("سنک ناکام — سرور یا Wi-Fi کنیکشن چیک کریں (${err.message})", "Sync failed — check connection (${err.message})"))
                    }
                )
            } finally {
                _isSyncing.value = false
            }
        }
    }

    // --- Google Drive Backup & Restore ---

    fun getGoogleDriveSignInIntent(): Intent = driveBackup.getSignInIntent()

    fun launchGoogleDriveSignIn(onReady: (Intent) -> Unit) {
        launchSafely {
            val intent = driveBackup.prepareSignInIntent()
            onReady(intent)
        }
    }

    fun onGoogleDriveSignInResult(data: Intent?) {
        driveBackup.handleSignInResult(data).fold(
            onSuccess = { info ->
                _driveAccount.value = info
                showMessage(
                    if (_isEnglish.value) "Connected Google Drive: ${info.email}"
                    else "گوگل ڈرائیو کنیکٹ ہو گیا: ${info.email}"
                )
                loadGoogleDriveBackups()
            },
            onFailure = { err ->
                showMessage(err.message ?: "Google Sign-In failed")
            }
        )
    }

    fun consumeDriveConsentIntent() {
        _driveConsentIntent.value = null
    }

    fun signOutGoogleDrive() {
        launchSafely {
            driveBackup.signOut()
            _driveAccount.value = null
            _driveBackups.value = emptyList()
            showMessage(
                if (_isEnglish.value) "Disconnected Google Drive"
                else "گوگل ڈرائیو ڈس کنیکٹ کر دیا گیا"
            )
        }
    }

    fun setDriveAutoBackup(enabled: Boolean) {
        driveBackup.autoBackupEnabled = enabled
        _driveAutoBackup.value = enabled
    }

    private fun maybeRunAutoDriveBackup() {
        if (!_isLoggedIn.value || _driveBusy.value) return
        if (!driveBackup.shouldRunAutoBackup()) return
        val s = state.value
        if (GoogleDriveBackupManager.countRecords(s) == 0) return
        backupToGoogleDriveNow(silent = true, isAutoBackup = true)
    }

    fun backupToGoogleDriveNow(silent: Boolean = false, isAutoBackup: Boolean = false) {
        if (_driveBusy.value || !driveUploadInFlight.compareAndSet(false, true)) return
        launchSafely {
            _driveBusy.value = true
            var succeeded = false
            try {
                val snap = state.value
                val gen = driveBackup.captureDirtyGeneration()
                val recordCount = GoogleDriveBackupManager.countRecords(snap)
                val json = withContext(Dispatchers.IO) {
                    BackupManager.exportToDesktopV4Json(snap, _filters.value.registerDate)
                }
                driveBackup.uploadBackup(
                    jsonContent = json,
                    username = _loggedInUsername.value,
                    isAutoBackup = isAutoBackup,
                    recordCount = recordCount,
                    uploadedGeneration = gen
                ).fold(
                    onSuccess = { file ->
                        succeeded = true
                        driveRetryBackoff.recordSuccess()
                        _driveLastBackupAt.value = driveBackup.lastDriveBackupAt
                        repository.markBackupCompleted()
                        if (!silent) {
                            showMessage(
                                if (_isEnglish.value) "✓ Backup saved to Google Drive (${file.name})"
                                else "✓ بیک اَپ گوگل ڈرائیو میں محفوظ ہو گیا"
                            )
                        }
                        // Refresh list quietly
                        driveBackup.listBackups().onSuccess { _driveBackups.value = it }
                    },
                    onFailure = { err ->
                        if (err is DriveRecoverableAuthException && err.recoveryIntent != null) {
                            if (!silent) _driveConsentIntent.value = err.recoveryIntent
                        } else if (!silent) {
                            showMessage(
                                if (_isEnglish.value) "Google Drive backup failed: ${err.message}"
                                else "گوگل ڈرائیو بیک اَپ ناکام: ${err.message}"
                            )
                        }
                    }
                )
            } finally {
                driveUploadInFlight.set(false)
                _driveBusy.value = false
                if (driveBackup.hasPendingDriveBackup()) {
                    if (succeeded) {
                        // A new edit occurred mid-upload -> schedule fresh backup cleanly
                        scheduleAutoDriveBackup(delayMs = 6_000L, markDirty = false)
                    } else if (isAutoBackup) {
                        // Failed auto-backup -> exponential backoff with retry cap (no 6s infinite loop!)
                        val nextDelay = driveRetryBackoff.recordFailure()
                        if (nextDelay != null) {
                            scheduleAutoDriveBackup(delayMs = nextDelay, markDirty = false)
                        }
                    }
                }
            }
        }
    }

    fun loadGoogleDriveBackups() {
        if (_driveAccount.value == null) return
        launchSafely {
            _driveBusy.value = true
            try {
                driveBackup.listBackups().fold(
                    onSuccess = { list -> _driveBackups.value = list },
                    onFailure = { err ->
                        if (err is DriveRecoverableAuthException && err.recoveryIntent != null) {
                            _driveConsentIntent.value = err.recoveryIntent
                        } else {
                            showMessage(
                                if (_isEnglish.value) "Could not load Drive backups: ${err.message}"
                                else "گوگل ڈرائیو بیک اَپ لسٹ لوڈ نہیں ہو سکی: ${err.message}"
                            )
                        }
                    }
                )
            } finally {
                _driveBusy.value = false
            }
        }
    }

    fun restoreLatestFromGoogleDrive() {
        if (!guardWritable()) return
        if (_driveBusy.value || _driveAccount.value == null) return
        launchSafely {
            _driveBusy.value = true
            try {
                driveBackup.listBackups().fold(
                    onSuccess = { list ->
                        _driveBackups.value = list
                        if (list.isEmpty()) {
                            showMessage(
                                if (_isEnglish.value) "No backup found in Google Drive yet."
                                else "گوگل ڈرائیو میں ابھی کوئی بیک اَپ موجود نہیں۔"
                            )
                            return@fold
                        }
                        // Strictly match current logged-in user's backup — NEVER fall back to another user's backup!
                        val latest = GoogleDriveBackupManager.selectLatestBackupForUser(list, _loggedInUsername.value)
                        if (latest == null) {
                            showMessage(
                                if (_isEnglish.value) "No Google Drive backup found for user \"${_loggedInUsername.value}\". Restore stopped to prevent loading another user's data."
                                else "یوزر «${_loggedInUsername.value}» کا کوئی گوگل ڈرائیو بیک اَپ نہیں ملا — کسی اور یوزر کا ڈیٹا لوڈ ہونے سے روک دیا گیا۔"
                            )
                            return@fold
                        }
                        val ownerUser = GoogleDriveBackupManager.extractUsernameFromBackupName(latest.name)
                        driveBackup.downloadBackup(latest.id).fold(
                            onSuccess = { raw ->
                                prepareRestoreFromJson(
                                    rawJson = raw,
                                    sourceFileName = latest.name,
                                    sourceUsername = ownerUser
                                )
                            },
                            onFailure = { err ->
                                if (err is DriveRecoverableAuthException && err.recoveryIntent != null) {
                                    _driveConsentIntent.value = err.recoveryIntent
                                } else {
                                    showMessage(
                                        if (_isEnglish.value) "Failed to download latest backup: ${err.message}"
                                        else "تازہ ترین بیک اَپ ڈاؤن لوڈ ناکام: ${err.message}"
                                    )
                                }
                            }
                        )
                    },
                    onFailure = { err ->
                        if (err is DriveRecoverableAuthException && err.recoveryIntent != null) {
                            _driveConsentIntent.value = err.recoveryIntent
                        } else {
                            showMessage(
                                if (_isEnglish.value) "Could not fetch Drive backup: ${err.message}"
                                else "گوگل ڈرائیو بیک اَپ نہیں مل سکا: ${err.message}"
                            )
                        }
                    }
                )
            } finally {
                _driveBusy.value = false
            }
        }
    }

    fun restoreFromGoogleDrive(file: DriveBackupFile) {
        if (!guardWritable()) return
        if (_driveBusy.value) return
        launchSafely {
            _driveBusy.value = true
            try {
                val ownerUser = GoogleDriveBackupManager.extractUsernameFromBackupName(file.name)
                driveBackup.downloadBackup(file.id).fold(
                    onSuccess = { raw ->
                        prepareRestoreFromJson(
                            rawJson = raw,
                            sourceFileName = file.name,
                            sourceUsername = ownerUser
                        )
                    },
                    onFailure = { err ->
                        if (err is DriveRecoverableAuthException && err.recoveryIntent != null) {
                            _driveConsentIntent.value = err.recoveryIntent
                        } else {
                            showMessage(
                                if (_isEnglish.value) "Failed to download backup: ${err.message}"
                                else "بیک اَپ ڈاؤن لوڈ ناکام: ${err.message}"
                            )
                        }
                    }
                )
            } finally {
                _driveBusy.value = false
            }
        }
    }

    fun deleteGoogleDriveBackup(file: DriveBackupFile) {
        if (!guardWritable()) return
        if (_driveBusy.value) return
        launchSafely {
            _driveBusy.value = true
            try {
                driveBackup.deleteBackup(file.id).fold(
                    onSuccess = {
                        _driveBackups.value = _driveBackups.value.filterNot { it.id == file.id }
                        showMessage(
                            if (_isEnglish.value) "Backup deleted from Google Drive"
                            else "بیک اَپ گوگل ڈرائیو سے حذف کر دیا گیا"
                        )
                    },
                    onFailure = { err ->
                        showMessage(
                            if (_isEnglish.value) "Delete failed: ${err.message}"
                            else "حذف ناکام: ${err.message}"
                        )
                    }
                )
            } finally {
                _driveBusy.value = false
            }
        }
    }

    companion object {
        private val SAFE_MEDIA_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,128}$")
        private const val SYNC_INTERVAL_MS = 15_000L
        private const val SYNC_MAX_BACKOFF_MS = 5 * 60_000L
        private const val CASH_COUNT_DEBOUNCE_MS = 600L
    }
}
