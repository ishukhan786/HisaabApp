package com.ishtiaquddin.hisaab.data

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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
        // Immediately acknowledge delivery so the sender sees 2 gray ticks even while our app is closed
        val cloudSync = CloudSyncManager(applicationContext)
        if (cloudSync.isEnabled && fromUsername.isNotBlank()) {
            serviceScope.launch { cloudSync.ackChatDelivered(fromUsername) }
        }
        // When app is already open in foreground, Pusher + ChatSoundPlayer handle incoming messages cleanly.
        if (ChatNotificationWorker.isAppInForeground) return
        val notifTitle = message.data["title"]?.takeIf { it.isNotBlank() }
            ?: message.notification?.title?.takeIf { it.isNotBlank() }
            ?: fromUsername.ifBlank { "Hisaab Chat" }
        val rawBody = message.data["body"]?.takeIf { it.isNotBlank() }
            ?: message.notification?.body
        val notifBody = rawBody?.takeIf {
            it.isNotBlank() &&
                !ChatE2EECrypto.isEncryptedPayload(it) &&
                !ChatE2EECrypto.hasAnyVersionedEncryptionPrefix(it)
        } ?: "New encrypted message"
        ChatNotificationWorker.showNotification(applicationContext, notifTitle, notifBody)
    }
}
