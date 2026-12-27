package com.neel.UpQueer.notifications

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.neel.UpQueer.R

/**
 * Receives push notifications via Firebase Cloud Messaging (FCM) even when the app
 * is backgrounded or closed/killed, and syncs the device's FCM token to Firestore.
 */
class QueerUpMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        persistFcmToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val peerUid = data["peerUid"] ?: data["senderUid"]

        // Do not show external system notification when the app or this chat is currently open
        if (NotificationHelper.isAppInForeground) return
        if (!peerUid.isNullOrBlank() && NotificationHelper.activeChatPeerUid == peerUid) return

        val uid = Firebase.auth.currentUser?.uid.orEmpty()

        val type = data["type"]?.lowercase().orEmpty()
        val category = when (type) {
            "call", "video_call" -> NotificationCategory.CALL
            "tap", "like" -> NotificationCategory.TAP
            "view", "profile_view" -> NotificationCategory.PROFILE_VIEW
            "report", "admin_report" -> NotificationCategory.ADMIN_REPORT
            else -> NotificationCategory.MESSAGE
        }

        val title = message.notification?.title
            ?: data["title"]
            ?: when (category) {
                NotificationCategory.CALL -> "Incoming Video Call"
                NotificationCategory.TAP -> "New Tap Received"
                NotificationCategory.PROFILE_VIEW -> "Profile Viewed"
                else -> "QueerUp"
            }

        val body = message.notification?.body
            ?: data["body"]
            ?: "You have a new update."

        val openRoute = data["route"] ?: when {
            !peerUid.isNullOrBlank() && category == NotificationCategory.MESSAGE -> "chat/$peerUid"
            category == NotificationCategory.TAP || category == NotificationCategory.PROFILE_VIEW -> "taps"
            else -> "chats"
        }

        NotificationHelper.showSystemNotification(
            context = applicationContext,
            userId = uid,
            title = title,
            body = body,
            category = category,
            openRoute = openRoute,
            peerUid = peerUid
        )
    }

    private fun persistFcmToken(token: String) {
        if (token.isBlank()) return
        val uid = Firebase.auth.currentUser?.uid ?: return
        try {
            val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
            db.collection("users").document(uid)
                .set(mapOf("fcmToken" to token), SetOptions.merge())
                .addOnFailureListener { err ->
                    Log.w("QueerUpFCM", "Could not persist FCM token: ${err.message}")
                }
        } catch (e: Exception) {
            Log.w("QueerUpFCM", "FCM token sync skipped: ${e.message}")
        }
    }
}
