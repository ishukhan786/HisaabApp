package com.ishtiaquddin.hisaab.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ishtiaquddin.hisaab.MainActivity
import com.ishtiaquddin.hisaab.R
import java.util.concurrent.TimeUnit

/**
 * Periodically checks for unread chat messages via [CloudSyncManager] when the app is
 * backgrounded or closed, and posts a local Android notification without exposing raw E2EE
 * ciphertext.
 */
class ChatNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (isAppInForeground) {
            return Result.success()
        }
        val cloudSync = CloudSyncManager(applicationContext)
        if (!cloudSync.isEnabled) {
            return Result.success()
        }
        if (!hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val threadsResult = cloudSync.fetchChatThreads()
        val threads = threadsResult.getOrElse {
            return if (runAttemptCount < 3) Result.retry() else Result.success()
        }.first

        val unread = threads.filter { it.unreadCount > 0 }
        if (unread.isEmpty()) {
            saveFingerprint(applicationContext, "")
            clearNotification(applicationContext)
            return Result.success()
        }

        val fingerprint = computeUnreadFingerprint(unread)
        if (fingerprint == loadFingerprint(applicationContext)) {
            return Result.success()
        }

        val (title, body) = formatNotificationContent(
            unreadThreads = unread,
            encryptionModeProvider = { peer ->
                cloudSync.getConversationEncryptionMode(cloudSync.loggedInUsername, peer)
            },
            decryptPreview = { peer, peerPub, payload ->
                decryptNotificationPayloadLocally(cloudSync, peer, peerPub, payload)
            }
        )
        showNotification(applicationContext, title, body)
        saveFingerprint(applicationContext, fingerprint)
        return Result.success()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "hisaab_chat_unread_check"
        const val CHANNEL_ID = "hisaab_chat_messages_v4"
        const val NOTIFICATION_ID = 4102
        const val EXTRA_OPEN_CHAT = "extra_open_chat"
        private const val PREFS_NAME = "hisaab_chat_notif_prefs"
        private const val KEY_FINGERPRINT = "last_notified_fingerprint"

        @Volatile
        var isAppInForeground: Boolean = false

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<ChatNotificationWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
            saveFingerprint(context, "")
            clearNotification(context)
        }

        internal fun recordNotifiedUnreadThreads(context: Context, unread: List<ChatThreadSummary>) {
            if (unread.isNotEmpty()) {
                saveFingerprint(context, computeUnreadFingerprint(unread))
            }
        }

        fun clearNotification(context: Context) {
            runCatching {
                NotificationManagerCompat.from(context.applicationContext).cancel(NOTIFICATION_ID)
            }
        }

        fun hasNotificationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        fun computeUnreadFingerprint(unreadThreads: List<ChatThreadSummary>): String {
            if (unreadThreads.isEmpty()) return ""
            return unreadThreads
                .filter { it.unreadCount > 0 }
                .sortedBy { it.username.lowercase() }
                .joinToString("|") { "${it.username.lowercase()}:${it.unreadCount}:${it.lastMessageAtMs}" }
        }

        fun decryptNotificationPayloadLocally(
            cloudSync: CloudSyncManager,
            peerUsername: String,
            serverPeerPublicKey: String,
            encryptedPayload: String
        ): String? {
            if (!ChatE2EECrypto.isEncryptedPayload(encryptedPayload)) return null
            val me = cloudSync.loggedInUsername
            if (me.isBlank()) return null
            val myKeys = cloudSync.getOrCreateChatE2EEKeyPair(me) ?: return null
            val verifiedPub = if (serverPeerPublicKey.isNotBlank()) {
                cloudSync.verifyOrPinPeerPublicKey(me, peerUsername, serverPeerPublicKey).verifiedPublicKeyOrNull
            } else {
                null
            } ?: return null
            val res = ChatE2EECrypto.decryptWithStatus(
                payload = encryptedPayload,
                myPrivBase64 = myKeys.second,
                peerPubBase64 = verifiedPub,
                userA = me,
                userB = peerUsername,
                mode = cloudSync.getConversationEncryptionMode(me, peerUsername)
            )
            return when (res) {
                is ChatDecryptionResult.Encrypted -> ChatE2EECrypto.formatThreadPreview(res.plaintext)
                else -> null
            }
        }

        fun formatNotificationContent(
            unreadThreads: List<ChatThreadSummary>,
            encryptionModeProvider: (peerUsername: String) -> ChatEncryptionMode = { ChatEncryptionMode.STRICT_E2EE },
            decryptPreview: (peerUsername: String, peerPublicKey: String, encryptedPayload: String) -> String? = { _, _, _ -> null }
        ): Pair<String, String> {
            val unread = unreadThreads.filter { it.unreadCount > 0 }
            val totalUnread = unread.sumOf { it.unreadCount }
            if (unread.size == 1) {
                val single = unread.first()
                val title = single.username
                val rawPreview = single.lastMessage.trim()
                val mode = encryptionModeProvider(single.username)
                val isEncrypted = ChatE2EECrypto.isEncryptedPayload(rawPreview)
                val isVersioned = ChatE2EECrypto.hasAnyVersionedEncryptionPrefix(rawPreview)
                val decrypted = if (isEncrypted) {
                    decryptPreview(single.username, single.chatPublicKey, rawPreview)?.trim().orEmpty()
                } else ""
                val effective = decrypted.ifBlank { rawPreview }
                val body = when {
                    effective.startsWith("MEDIA1:image:") -> "📷 Sent a photo"
                    effective.startsWith("MEDIA1:voice:") -> "🎤 Sent a voice message"
                    decrypted.isNotBlank() -> {
                        if (single.unreadCount > 1) "${single.unreadCount} new messages · ${decrypted.take(90)}"
                        else decrypted.take(120)
                    }
                    single.unreadCount > 1 -> "${single.unreadCount} new encrypted messages"
                    mode == ChatEncryptionMode.LEGACY_COMPAT &&
                        rawPreview.isNotBlank() &&
                        !isEncrypted &&
                        !isVersioned -> rawPreview.take(120)
                    else -> "New encrypted message"
                }
                return title to body
            }
            val names = unread.take(3).joinToString(", ") { it.username }
            val title = "Hisaab Chat ($totalUnread)"
            val body = "Unread messages from $names"
            return title to body
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                val soundUri = Uri.parse("android.resource://${context.packageName}/${R.raw.tone_notification}")
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Chat Messages",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifications for new encrypted chat messages"
                    setSound(soundUri, audioAttrs)
                    enableVibration(true)
                }
                nm.createNotificationChannel(channel)
            }
        }

        fun showNotification(context: Context, title: String, body: String) {
            val appCtx = context.applicationContext
            ensureChannel(appCtx)
            val soundUri = Uri.parse("android.resource://${appCtx.packageName}/${R.raw.tone_notification}")
            val intent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_CHAT, true)
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pendingIntent = PendingIntent.getActivity(appCtx, NOTIFICATION_ID, intent, pendingFlags)

            val isMuted = ChatSoundPlayer.isMuted(appCtx)
            val notification = NotificationCompat.Builder(appCtx, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .apply {
                    if (isMuted) setSilent(true)
                    else setSound(soundUri)
                }
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            if (hasNotificationPermission(appCtx)) {
                try {
                    NotificationManagerCompat.from(appCtx).notify(NOTIFICATION_ID, notification)
                } catch (_: SecurityException) {
                    // Permission revoked concurrently on Android 13+; ignore safely.
                }
            }
        }

        private fun loadFingerprint(context: Context): String {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return prefs.getString(KEY_FINGERPRINT, "").orEmpty()
        }

        private fun saveFingerprint(context: Context, value: String) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_FINGERPRINT, value).apply()
        }
    }
}
