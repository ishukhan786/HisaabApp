package com.ishtiaquddin.hisaab.data

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Receives instant FCM push notifications for incoming chat messages when the app is closed
 * or backgrounded, and keeps the server's device FCM token up to date.
 */
class HisaabFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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
        val fromUsername = message.data["fromUsername"].orEmpty().trim()
        val cloudSync = CloudSyncManager(applicationContext)
        if (cloudSync.isEnabled && fromUsername.isNotBlank()) {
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
        if (ChatE2EECrypto.isEncryptedPayload(rawBody) && fromUsername.isNotBlank() && cloudSync.isEnabled) {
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

        // 2. If server sent a generic placeholder ("New encrypted message") and we have an active session,
        //    fetch the unread thread briefly (<= 3s) and decrypt the actual message locally on-device.
        if (cloudSync.isEnabled && fromUsername.isNotBlank() &&
            (rawBody.isBlank() || rawBody.equals("New encrypted message", ignoreCase = true) || ChatE2EECrypto.isEncryptedPayload(rawBody))
        ) {
            serviceScope.launch {
                val threads = withTimeoutOrNull(3_000L) {
                    cloudSync.fetchChatThreads().getOrNull()?.first
                }
                val match = threads?.find { it.username.equals(fromUsername, ignoreCase = true) }
                if (match != null && match.unreadCount > 0) {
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
                } else {
                    ChatNotificationWorker.showNotification(applicationContext, notifTitle, "New encrypted message")
                }
            }
            return
        }

        val notifBody = rawBody.takeIf {
            it.isNotBlank() &&
                !ChatE2EECrypto.isEncryptedPayload(it) &&
                !ChatE2EECrypto.hasAnyVersionedEncryptionPrefix(it)
        } ?: "New encrypted message"
        ChatNotificationWorker.showNotification(applicationContext, notifTitle, notifBody)
    }
}
