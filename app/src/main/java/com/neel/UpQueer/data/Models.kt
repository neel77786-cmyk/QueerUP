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
    val fcmToken: String? = null,
    val readChats: Map<String, Long> = emptyMap(),
    val readRoomSigs: Map<String, String> = emptyMap(),
    val deletedChats: Map<String, Long> = emptyMap(),
    val seenTapIds: List<String> = emptyList(),
    val tapsLastSeenAt: Long = 0L,
    val deletionRequestedAt: Timestamp? = null,
    val deletionScheduledFor: Timestamp? = null,
    val birthYear: Long? = null,
    val timer10sWindowStartMs: Long = 0L,
    val timer10sFreeUsed: Int = 0,
    val timer10sRewardCredits: Int = 0,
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
    return computeDistanceMetersOrNull(myLocation, otherLat, otherLng) ?: 500
}

fun computeDistanceMetersOrNull(
    myLocation: LocationCoords?,
    otherLat: Double?,
    otherLng: Double?
): Int? {
    if (myLocation == null || otherLat == null || otherLng == null) return null
    val earthRadiusMeters = 6371000.0
    val dLat = Math.toRadians(otherLat - myLocation.latitude)
    val dLon = Math.toRadians(otherLng - myLocation.longitude)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(myLocation.latitude)) * cos(Math.toRadians(otherLat)) *
        sin(dLon / 2) * sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return (earthRadiusMeters * c).roundToInt().coerceAtLeast(10)
}

const val OFFLINE_VISIBILITY_WINDOW_MS: Long = 2L * 60L * 60L * 1000L
const val RECENT_OFFLINE_WINDOW_MS: Long = 24L * 60L * 60L * 1000L
const val HIDE_STALE_OFFLINE_PROFILES: Boolean = false
const val NEARBY_DISTANCE_SIMILARITY_BAND_METERS: Int = 500

data class NearbyProfileStub(
    val userId: String,
    val userIdTag: String = "",
    val displayName: String = "",
    val age: Long = 22L,
    val lookingFor: String = "Dates",
    val playRole: String = "",
    val online: Boolean = false,
    val discoverable: Boolean = true,
    val showDistance: Boolean = true,
    val moderationStatus: String = "active",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val lastActiveMs: Long = 0L,
    val hasAvatar: Boolean = false
)

fun isProfileActiveForNearby(
    online: Boolean,
    lastActiveMs: Long,
    nowMs: Long,
    offlineWindowMs: Long = OFFLINE_VISIBILITY_WINDOW_MS,
    hideStaleOffline: Boolean = HIDE_STALE_OFFLINE_PROFILES
): Boolean {
    if (online) return true
    if (!hideStaleOffline) return true
    if (lastActiveMs <= 0L) return false
    return (nowMs - lastActiveMs) <= offlineWindowMs
}

fun isProfileEligibleForNearby(
    stub: NearbyProfileStub,
    currentUserId: String,
    blockedByMe: Set<String>,
    blockedMe: Set<String>,
    nowMs: Long,
    offlineWindowMs: Long = OFFLINE_VISIBILITY_WINDOW_MS,
    hideStaleOffline: Boolean = HIDE_STALE_OFFLINE_PROFILES
): Boolean {
    if (stub.userId.isBlank() || stub.userId == currentUserId) return false
    if (!stub.discoverable) return false
    if (stub.userId in blockedByMe || stub.userId in blockedMe) return false
    if (stub.moderationStatus.lowercase() in setOf("suspended", "banned", "deleted")) return false
    return isProfileActiveForNearby(
        online = stub.online,
        lastActiveMs = stub.lastActiveMs,
        nowMs = nowMs,
        offlineWindowMs = offlineWindowMs,
        hideStaleOffline = hideStaleOffline
    )
}

/**
 * Early-stage worldwide Nearby ranking:
 * 1) Tier 0: Online users
 * 2) Tier 1: Recently active offline users (<= 24 hours)
 * 3) Tier 2: Older offline users (still shown so Nearby is never empty)
 * Within each tier: nearest 500m band -> profiles with photos first -> exact distance -> most recent active.
 */
fun nearbyStubComparator(
    myLocation: LocationCoords?,
    nowMs: Long = System.currentTimeMillis()
): Comparator<NearbyProfileStub> {
    return Comparator { a, b ->
        fun tierOf(stub: NearbyProfileStub): Int = when {
            stub.online -> 0
            stub.lastActiveMs > 0L && (nowMs - stub.lastActiveMs) <= RECENT_OFFLINE_WINDOW_MS -> 1
            else -> 2
        }

        val tierA = tierOf(a)
        val tierB = tierOf(b)
        if (tierA != tierB) return@Comparator tierA.compareTo(tierB)

        val distA = computeDistanceMetersOrNull(myLocation, a.latitude, a.longitude)
        val distB = computeDistanceMetersOrNull(myLocation, b.latitude, b.longitude)

        val bandA = distA?.div(NEARBY_DISTANCE_SIMILARITY_BAND_METERS) ?: Int.MAX_VALUE
        val bandB = distB?.div(NEARBY_DISTANCE_SIMILARITY_BAND_METERS) ?: Int.MAX_VALUE
        if (bandA != bandB) return@Comparator bandA.compareTo(bandB)

        if (a.hasAvatar != b.hasAvatar) return@Comparator if (a.hasAvatar) -1 else 1

        val exactA = distA ?: Int.MAX_VALUE
        val exactB = distB ?: Int.MAX_VALUE
        if (exactA != exactB) return@Comparator exactA.compareTo(exactB)

        val activeCmp = b.lastActiveMs.compareTo(a.lastActiveMs)
        if (activeCmp != 0) return@Comparator activeCmp

        a.userId.compareTo(b.userId)
    }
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
