package com.neel.UpQueer.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.neel.UpQueer.MainActivity
import com.neel.UpQueer.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger

data class NotificationPreferences(
    val masterEnabled: Boolean = true,
    val messagesEnabled: Boolean = true,
    val callsEnabled: Boolean = true,
    val tapsEnabled: Boolean = true,
    val viewsEnabled: Boolean = true,
    val popupEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val showPreviewText: Boolean = true
)

enum class NotificationCategory {
    MESSAGE,
    CALL,
    TAP,
    PROFILE_VIEW,
    ADMIN_REPORT,
    TEST
}

object NotificationHelper {

    const val CHANNEL_MESSAGES = "queerup_messages"
    const val CHANNEL_CALLS = "queerup_calls"
    const val CHANNEL_TAPS = "queerup_taps"
    const val CHANNEL_VIEWS = "queerup_views"

    const val EXTRA_OPEN_ROUTE = "extra_open_route"
    const val EXTRA_PEER_UID = "extra_peer_uid"

    private const val PREFS_PREFIX = "queerup_notif_prefs_"
    private const val KEY_MASTER = "master_enabled"
    private const val KEY_MESSAGES = "messages_enabled"
    private const val KEY_CALLS = "calls_enabled"
    private const val KEY_TAPS = "taps_enabled"
    private const val KEY_VIEWS = "views_enabled"
    private const val KEY_POPUP = "popup_enabled"
    private const val KEY_SOUND = "sound_enabled"
    private const val KEY_VIBRATION = "vibration_enabled"
    private const val KEY_PREVIEW = "show_preview_text"

    private val notificationIdSeq = AtomicInteger(2000)

    @Volatile
    var isAppInForeground: Boolean = false

    @Volatile
    var activeChatPeerUid: String? = null

    private val _prefsFlow = MutableStateFlow(NotificationPreferences())
    val prefsFlow: StateFlow<NotificationPreferences> = _prefsFlow.asStateFlow()

    private fun prefs(context: Context, userId: String) =
        context.applicationContext.getSharedPreferences(
            "$PREFS_PREFIX${userId.ifBlank { "default" }}",
            Context.MODE_PRIVATE
        )

    fun loadPreferences(context: Context, userId: String): NotificationPreferences {
        val p = prefs(context, userId)
        val loaded = NotificationPreferences(
            masterEnabled = p.getBoolean(KEY_MASTER, true),
            messagesEnabled = p.getBoolean(KEY_MESSAGES, true),
            callsEnabled = p.getBoolean(KEY_CALLS, true),
            tapsEnabled = p.getBoolean(KEY_TAPS, true),
            viewsEnabled = p.getBoolean(KEY_VIEWS, true),
            popupEnabled = p.getBoolean(KEY_POPUP, true),
            soundEnabled = p.getBoolean(KEY_SOUND, true),
            vibrationEnabled = p.getBoolean(KEY_VIBRATION, true),
            showPreviewText = p.getBoolean(KEY_PREVIEW, true)
        )
        _prefsFlow.value = loaded
        return loaded
    }

    fun savePreferences(context: Context, userId: String, updated: NotificationPreferences) {
        prefs(context, userId).edit()
            .putBoolean(KEY_MASTER, updated.masterEnabled)
            .putBoolean(KEY_MESSAGES, updated.messagesEnabled)
            .putBoolean(KEY_CALLS, updated.callsEnabled)
            .putBoolean(KEY_TAPS, updated.tapsEnabled)
            .putBoolean(KEY_VIEWS, updated.viewsEnabled)
            .putBoolean(KEY_POPUP, updated.popupEnabled)
            .putBoolean(KEY_SOUND, updated.soundEnabled)
            .putBoolean(KEY_VIBRATION, updated.vibrationEnabled)
            .putBoolean(KEY_PREVIEW, updated.showPreviewText)
            .apply()
        _prefsFlow.value = updated
    }

    fun isCategoryAllowed(
        prefs: NotificationPreferences,
        category: NotificationCategory
    ): Boolean {
        if (!prefs.masterEnabled) return false
        return when (category) {
            NotificationCategory.MESSAGE -> prefs.messagesEnabled
            NotificationCategory.CALL -> prefs.callsEnabled
            NotificationCategory.TAP -> prefs.tapsEnabled
            NotificationCategory.PROFILE_VIEW -> prefs.viewsEnabled
            NotificationCategory.ADMIN_REPORT -> true
            NotificationCategory.TEST -> true
        }
    }

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val ringSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val soundAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val callSoundAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channels = listOf(
            NotificationChannel(
                CHANNEL_MESSAGES,
                "Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "New chat messages"
                enableVibration(true)
                enableLights(true)
                lightColor = 0xFFFF1744.toInt()
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setSound(defaultSound, soundAttrs)
            },
            NotificationChannel(
                CHANNEL_CALLS,
                "Video Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming video calls"
                enableVibration(true)
                enableLights(true)
                lightColor = 0xFFFF1744.toInt()
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setSound(ringSound, callSoundAttrs)
            },
            NotificationChannel(
                CHANNEL_TAPS,
                "Taps & Likes",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming taps and likes"
                enableVibration(true)
                enableLights(true)
                lightColor = 0xFFFF1744.toInt()
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setSound(defaultSound, soundAttrs)
            },
            NotificationChannel(
                CHANNEL_VIEWS,
                "Profile Views",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when someone views your profile"
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
        )

        manager.createNotificationChannels(channels)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showSystemNotification(
        context: Context,
        userId: String,
        title: String,
        body: String,
        category: NotificationCategory,
        openRoute: String? = null,
        peerUid: String? = null,
        notificationId: Int? = null
    ) {
        val currentPrefs = loadPreferences(context, userId)
        if (!isCategoryAllowed(currentPrefs, category)) return
        if (!hasNotificationPermission(context)) return

        createChannels(context)

        val channelId = when (category) {
            NotificationCategory.CALL -> CHANNEL_CALLS
            NotificationCategory.TAP -> CHANNEL_TAPS
            NotificationCategory.PROFILE_VIEW -> CHANNEL_VIEWS
            else -> CHANNEL_MESSAGES
        }

        val displayBody = if (category == NotificationCategory.MESSAGE && !currentPrefs.showPreviewText) {
            "New message received"
        } else {
            body
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!openRoute.isNullOrBlank()) putExtra(EXTRA_OPEN_ROUTE, openRoute)
            if (!peerUid.isNullOrBlank()) putExtra(EXTRA_PEER_UID, peerUid)
        }

        val id = notificationId ?: notificationIdSeq.incrementAndGet()
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val priority = when {
            category == NotificationCategory.CALL -> NotificationCompat.PRIORITY_MAX
            currentPrefs.popupEnabled && (category == NotificationCategory.MESSAGE || category == NotificationCategory.TAP || category == NotificationCategory.TEST) ->
                NotificationCompat.PRIORITY_HIGH
            else -> NotificationCompat.PRIORITY_DEFAULT
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setColor(0xFFFF1744.toInt())
            .setContentTitle(title)
            .setContentText(displayBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(displayBody))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(priority)
            .setCategory(
                when (category) {
                    NotificationCategory.CALL -> NotificationCompat.CATEGORY_CALL
                    NotificationCategory.MESSAGE -> NotificationCompat.CATEGORY_MESSAGE
                    else -> NotificationCompat.CATEGORY_SOCIAL
                }
            )
            .setVisibility(
                if (currentPrefs.showPreviewText) NotificationCompat.VISIBILITY_PUBLIC
                else NotificationCompat.VISIBILITY_PRIVATE
            )

        if (!currentPrefs.showPreviewText) {
            val publicVersion = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setColor(0xFFFF1744.toInt())
                .setContentTitle("QueerUp")
                .setContentText("New message received")
                .setAutoCancel(true)
                .build()
            builder.setPublicVersion(publicVersion)
        }

        if (!currentPrefs.soundEnabled) {
            builder.setSilent(true)
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            val soundUri = if (category == NotificationCategory.CALL) {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            } else {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }
            builder.setSound(soundUri)
        }

        if (!currentPrefs.vibrationEnabled) {
            builder.setVibrate(longArrayOf(0L))
        } else {
            builder.setDefaults(
                if (currentPrefs.soundEnabled) {
                    NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS
                } else {
                    NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS
                }
            )
        }

        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked mid-flight
        }
    }
}
