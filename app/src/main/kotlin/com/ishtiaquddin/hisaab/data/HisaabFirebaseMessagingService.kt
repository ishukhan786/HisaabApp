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
        val notifTitle = message.notification?.title?.takeIf { it.isNotBlank() }
            ?: fromUsername.ifBlank { "Hisaab Chat" }
        val notifBody = message.notification?.body?.takeIf { it.isNotBlank() && !it.startsWith("E2EE1:") }
            ?: "New encrypted message"
        ChatNotificationWorker.showNotification(applicationContext, notifTitle, notifBody)
    }
}
