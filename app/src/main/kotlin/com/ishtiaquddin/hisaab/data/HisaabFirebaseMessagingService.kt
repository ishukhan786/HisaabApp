package com.ishtiaquddin.hisaab.data

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Receives instant FCM push notifications for incoming chat messages when the app is closed
 * or backgrounded, and keeps the server's device FCM token up to date.
 */
class HisaabFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        val cloudSync = CloudSyncManager(applicationContext)
        if (!cloudSync.isEnabled) return
        serviceScope.launch {
            cloudSync.registerFcmToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val cloudSync = CloudSyncManager(applicationContext)
        // Never post notifications or expose sender/body when no account is signed in
        if (!cloudSync.isEnabled) return

        val fromUsername = message.data["fromUsername"].orEmpty().trim()
        if (fromUsername.isNotBlank()) {
            serviceScope.launch { cloudSync.ackChatDelivered(fromUsername) }
        }
        // When app is already open in foreground, Pusher + ChatSoundPlayer handle incoming messages cleanly.
        if (ChatNotificationWorker.isAppInForeground) return

        val notifTitle = message.data["title"]?.takeIf { it.isNotBlank() }
            ?: message.notification?.title?.takeIf { it.isNotBlank() }
            ?: fromUsername.ifBlank { "Hisaab Chat" }
        val rawBody = (message.data["body"]?.takeIf { it.isNotBlank() }
            ?: message.notification?.body).orEmpty().trim()
        val senderPubKey = message.data["senderPublicKey"].orEmpty().trim()

        // 1. If the FCM data payload carries E2EE1 ciphertext + sender key, decrypt locally on-device.
        if (ChatE2EECrypto.isEncryptedPayload(rawBody) && fromUsername.isNotBlank()) {
            val dec = ChatNotificationWorker.decryptNotificationPayloadLocally(
                cloudSync = cloudSync,
                peerUsername = fromUsername,
                serverPeerPublicKey = senderPubKey,
                encryptedPayload = rawBody
            )
            if (!dec.isNullOrBlank()) {
                val display = when {
                    dec.startsWith("MEDIA1:image:") -> "📷 Sent a photo"
                    dec.startsWith("MEDIA1:voice:") -> "🎤 Sent a voice message"
                    else -> dec.take(120)
                }
                ChatNotificationWorker.showNotification(applicationContext, notifTitle, display)
                return
            }
        }

        // 2. If server sent a generic placeholder ("New encrypted message"), fetch unread threads
        //    synchronously within a bounded 3s timeout on this background FCM thread so Doze cannot drop it.
        if (fromUsername.isNotBlank() &&
            (rawBody.isBlank() || rawBody.equals("New encrypted message", ignoreCase = true) || ChatE2EECrypto.isEncryptedPayload(rawBody))
        ) {
            val threads = runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(3_000L) {
                    cloudSync.fetchChatThreads().getOrNull()?.first
                }
            }
            val unread = threads?.filter { it.unreadCount > 0 }.orEmpty()
            val match = unread.find { it.username.equals(fromUsername, ignoreCase = true) }
            if (match != null) {
                val (t, b) = ChatNotificationWorker.formatNotificationContent(
                    unreadThreads = listOf(match),
                    encryptionModeProvider = { peer ->
                        cloudSync.getConversationEncryptionMode(cloudSync.loggedInUsername, peer)
                    },
                    decryptPreview = { peer, peerPub, payload ->
                        ChatNotificationWorker.decryptNotificationPayloadLocally(cloudSync, peer, peerPub, payload)
                    }
                )
                ChatNotificationWorker.showNotification(applicationContext, t, b)
                ChatNotificationWorker.recordNotifiedUnreadThreads(applicationContext, unread)
            } else {
                ChatNotificationWorker.showNotification(applicationContext, notifTitle, "New encrypted message")
            }
            return
        }

        // 3. Fallback: only show non-E2EE plaintext in explicit LEGACY_COMPAT conversations
        val isLegacy = fromUsername.isNotBlank() &&
            cloudSync.getConversationEncryptionMode(cloudSync.loggedInUsername, fromUsername) == ChatEncryptionMode.LEGACY_COMPAT
        val notifBody = if (isLegacy) {
            rawBody.takeIf {
                it.isNotBlank() &&
                    !ChatE2EECrypto.isEncryptedPayload(it) &&
                    !ChatE2EECrypto.hasAnyVersionedEncryptionPrefix(it)
            } ?: "New encrypted message"
        } else {
            "New encrypted message"
        }
        ChatNotificationWorker.showNotification(applicationContext, notifTitle, notifBody)
    }
}
