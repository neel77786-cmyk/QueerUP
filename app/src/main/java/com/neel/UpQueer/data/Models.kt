package com.neel.UpQueer.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UnitSystem(val wire: String, val label: String) {
    KM("km", "Kilometers (KM)"),
    M("m", "Meters (M)");

    companion object {
        fun fromWire(raw: String?): UnitSystem =
            entries.firstOrNull { it.wire == raw } ?: KM
    }
}

enum class ThemeMode(val wire: String, val label: String) {
    DARK("dark", "Dark Beetroot"),
    LIGHT("light", "Light Rose"),
    BW("bw", "Monochrome B&W");

    companion object {
        fun fromWire(raw: String?): ThemeMode =
            entries.firstOrNull { it.wire == raw } ?: DARK
    }
}

enum class AgeFilter(val label: String) {
    ALL("All Ages"),
    RANGE_18_25("18 – 25"),
    RANGE_26_30("26 – 30"),
    RANGE_31_PLUS("31+")
}

enum class DistanceFilter(val label: String, val maxMeters: Int?) {
    ALL("Any Distance", null),
    WITHIN_500M("Within 500m", 500),
    WITHIN_1KM("Within 1 km", 1000),
    WITHIN_5KM("Within 5 km", 5000)
}

object QueerUpConstants {
    val LOOKING_FOR_OPTIONS = listOf("Dates", "Friends & Chat", "Networking", "Right Now")
    val PLAY_ROLE_OPTIONS = listOf("", "Top", "Bottom", "Versatile", "Vers Top", "Vers Bottom")
    val BODY_TYPE_OPTIONS = listOf("", "Slim", "Average", "Athletic", "Muscular", "Bear", "Stocky", "Chubby")
    val GENDER_OPTIONS = listOf("", "Man", "Woman", "Transgender", "Non-Binary", "Lesbian", "Gay", "Bisexual", "Queer")
    val RELATIONSHIP_OPTIONS = listOf("", "Single", "Married", "Divorced", "In a Relationship", "Open Relationship")
}

@Keep
@IgnoreExtraProperties
data class DiscoveryProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userIdTag: String = "",
    val displayName: String = "",
    val age: Long = 22L,
    val bio: String = "",
    val lookingFor: String = "Dates",
    val playRole: String = "",
    val height: String = "",
    val bodyType: String = "",
    val gender: String = "",
    val relationshipStatus: String = "",
    val initials: String = "QU",
    val gradientIndex: Long = 0L,
    val avatarBase64: String? = null,
    val online: Boolean = true,
    val discoverable: Boolean = true,
    val showDistance: Boolean = true,
    val emailVerified: Boolean = false,
    val moderationStatus: String = "active",
    val latitude: Double? = null,
    val longitude: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserAccountSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val unitSystem: String = "km",
    val themeMode: String = "dark",
    val secretPin: String? = null,
    val hiddenUserIds: List<String> = emptyList(),
    val quickGalleryImages: List<String> = emptyList(),
    val verifiedEmail: String? = null,
    val emailVerified: Boolean = false,
    val otpEmail: String? = null,
    val otpSalt: String? = null,
    val otpHash: String? = null,
    val otpExpiresAt: Timestamp? = null,
    val otpAttempts: Long = 0L,
    val otpLastSentAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SecretPhoto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val imageData: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    val deliveredAt: Timestamp? = null,
    val readAt: Timestamp? = null,
    @get:com.google.firebase.firestore.Exclude val isPending: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class TapRecord(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val toUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    val deliveredAt: Timestamp? = null,
    val readAt: Timestamp? = null,
    @get:com.google.firebase.firestore.Exclude val isPending: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class ChatRoom(
    @DocumentId val id: String = "",
    val participants: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastSenderUid: String = "",
    val participantNames: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val lastUpdated: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val participants: List<String> = emptyList(),
    val senderUid: String = "",
    val recipientUid: String = "",
    val msgType: String = "text",
    val text: String = "",
    val imageData: String? = null,
    val locationDetail: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val deliveredAt: Timestamp? = null,
    val readAt: Timestamp? = null,
    @get:com.google.firebase.firestore.Exclude val isPending: Boolean = false
)

data class LocationCoords(
    val latitude: Double,
    val longitude: Double
)

data class InAppNotification(
    val id: Long,
    val title: String,
    val body: String
)

enum class ReportReason(val label: String) {
    SPAM_OR_SCAM("Spam or Scam"),
    HARASSMENT_OR_BULLYING("Harassment or Bullying"),
    FAKE_PROFILE("Fake Profile or Impersonation"),
    INAPPROPRIATE_PHOTO("Inappropriate or Nude Profile Photo"),
    HATE_SPEECH("Hate Speech or Abusive Language"),
    THREATS_OR_BLACKMAIL("Threats or Blackmail"),
    UNDERAGE_USER("Underage User or Suspected Minor"),
    OTHER("Other")
}

@Keep
@IgnoreExtraProperties
data class UserReport(
    @DocumentId val id: String = "",
    val reportId: String = "",
    val reporterUserId: String = "",
    val reportedUserId: String = "",
    val reportReason: String = "",
    val optionalDescription: String = "",
    val reportedProfileSnapshot: Map<String, Any?> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    val status: String = "pending",
    val adminAction: String = "none",
    val adminNotes: String = "",
    val reviewedAt: Timestamp? = null,
    val reviewedBy: String = ""
)

fun generateUserTag(uid: String): String {
    if (uid.isBlank()) return "@QU_MEMBER"
    val clean = uid.replace(Regex("[^a-zA-Z0-9]"), "").uppercase()
    val shortCode = if (clean.length >= 6) clean.takeLast(6) else clean.padEnd(6, 'X')
    return "@QU_$shortCode"
}

fun generateRandomUserTag(): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val rng = java.security.SecureRandom()
    val suffix = buildString {
        repeat(6) {
            append(alphabet[rng.nextInt(alphabet.length)])
        }
    }
    return "@QU_$suffix"
}

fun buildInitials(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "QU"
    val parts = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
    return if (parts.size >= 2) {
        "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
    } else {
        trimmed.take(2).uppercase()
    }
}

fun getChatRoomId(uid1: String, uid2: String): String {
    return listOf(uid1, uid2).sorted().joinToString("_")
}

fun computeDistanceMeters(
    myLocation: LocationCoords?,
    otherLat: Double?,
    otherLng: Double?
): Int {
    if (myLocation == null || otherLat == null || otherLng == null) return 500
    val earthRadiusMeters = 6371000.0
    val dLat = Math.toRadians(otherLat - myLocation.latitude)
    val dLon = Math.toRadians(otherLng - myLocation.longitude)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(myLocation.latitude)) * cos(Math.toRadians(otherLat)) *
        sin(dLon / 2) * sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return (earthRadiusMeters * c).roundToInt().coerceAtLeast(10)
}

fun formatDistance(meters: Int, unitSystem: UnitSystem): String {
    return when (unitSystem) {
        UnitSystem.M -> "$meters m away"
        UnitSystem.KM -> {
            if (meters < 1000) {
                val formatted = String.format(java.util.Locale.US, "%.2f", meters / 1000.0)
                    .trimEnd('0')
                    .trimEnd('.')
                "$formatted km away"
            } else {
                val formatted = String.format(java.util.Locale.US, "%.1f", meters / 1000.0)
                    .removeSuffix(".0")
                "$formatted km away"
            }
        }
    }
}
