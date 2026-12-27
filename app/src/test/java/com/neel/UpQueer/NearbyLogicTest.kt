package com.neel.UpQueer

import com.neel.UpQueer.data.LocationCoords
import com.neel.UpQueer.data.NearbyProfileStub
import com.neel.UpQueer.data.OFFLINE_VISIBILITY_WINDOW_MS
import com.neel.UpQueer.data.computeDistanceMetersOrNull
import com.neel.UpQueer.data.isProfileActiveForNearby
import com.neel.UpQueer.data.isProfileEligibleForNearby
import com.neel.UpQueer.data.nearbyStubComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyLogicTest {

    private val delhi = LocationCoords(28.6139, 77.2090)
    private val nowMs = 1_700_000_000_000L

    @Test
    fun globalDistances_noMaximumDistanceLimit_sortedNearestFirst() {
        // 1 km, 500 km (Jaipur/Chandigarh range), 5000+ km (London, Tokyo, New York, Sydney)
        val profiles = listOf(
            NearbyProfileStub(userId = "ny", latitude = 40.7128, longitude = -74.0060, online = true, lastActiveMs = nowMs),
            NearbyProfileStub(userId = "tokyo", latitude = 35.6762, longitude = 139.6503, online = true, lastActiveMs = nowMs),
            NearbyProfileStub(userId = "london", latitude = 51.5072, longitude = -0.1276, online = true, lastActiveMs = nowMs),
            NearbyProfileStub(userId = "mumbai", latitude = 19.0760, longitude = 72.8777, online = true, lastActiveMs = nowMs), // ~1148 km
            NearbyProfileStub(userId = "jaipur", latitude = 26.9124, longitude = 75.7873, online = true, lastActiveMs = nowMs), // ~235 km
            NearbyProfileStub(userId = "near1km", latitude = 28.6229, longitude = 77.2090, online = true, lastActiveMs = nowMs), // ~1 km
            NearbyProfileStub(userId = "unknown", latitude = null, longitude = null, online = true, lastActiveMs = nowMs)
        )

        val sortedIds = profiles.sortedWith(nearbyStubComparator(delhi)).map { it.userId }
        assertEquals(
            listOf("near1km", "jaipur", "mumbai", "tokyo", "london", "ny", "unknown"),
            sortedIds
        )
    }

    @Test
    fun similarDistance_onlineUserPrioritizedOverOffline() {
        // Both within 500m similarity band of Delhi center
        val offlineCloser = NearbyProfileStub(
            userId = "offline_100m",
            latitude = 28.6148,
            longitude = 77.2090,
            online = false,
            lastActiveMs = nowMs - 10 * 60_000L
        )
        val onlineSlightlyFarther = NearbyProfileStub(
            userId = "online_350m",
            latitude = 28.6170,
            longitude = 77.2090,
            online = true,
            lastActiveMs = nowMs
        )
        val sorted = listOf(offlineCloser, onlineSlightlyFarther)
            .sortedWith(nearbyStubComparator(delhi))
            .map { it.userId }
        assertEquals(listOf("online_350m", "offline_100m"), sorted)
    }

    @Test
    fun offlineVisibilityWindow_isTwoHoursWhenStrictEnabled_andAlwaysShownInEarlyStage() {
        // Early-stage default: never hide real offline users so Nearby stays populated
        assertTrue(isProfileActiveForNearby(online = false, lastActiveMs = nowMs - OFFLINE_VISIBILITY_WINDOW_MS - 1L, nowMs = nowMs))
        assertTrue(isProfileActiveForNearby(online = false, lastActiveMs = 0L, nowMs = nowMs))

        // Strict mode still enforces the 2-hour window cleanly when re-enabled later
        assertTrue(isProfileActiveForNearby(online = true, lastActiveMs = 0L, nowMs = nowMs, hideStaleOffline = true))
        assertTrue(isProfileActiveForNearby(online = false, lastActiveMs = nowMs - (119 * 60_000L), nowMs = nowMs, hideStaleOffline = true))
        assertTrue(isProfileActiveForNearby(online = false, lastActiveMs = nowMs - OFFLINE_VISIBILITY_WINDOW_MS, nowMs = nowMs, hideStaleOffline = true))
        assertFalse(isProfileActiveForNearby(online = false, lastActiveMs = nowMs - OFFLINE_VISIBILITY_WINDOW_MS - 1L, nowMs = nowMs, hideStaleOffline = true))
        assertFalse(isProfileActiveForNearby(online = false, lastActiveMs = 0L, nowMs = nowMs, hideStaleOffline = true))
    }

    @Test
    fun earlyStageRanking_onlineThenRecentOfflineThenOlderOffline_andPhotoBoost() {
        val onlineNoPhoto = NearbyProfileStub(userId = "online_no_photo", online = true, hasAvatar = false, lastActiveMs = nowMs)
        val onlineWithPhoto = NearbyProfileStub(userId = "online_photo", online = true, hasAvatar = true, lastActiveMs = nowMs)
        val recentOffline = NearbyProfileStub(userId = "recent_offline", online = false, hasAvatar = true, lastActiveMs = nowMs - 6 * 60 * 60_000L)
        val olderOffline = NearbyProfileStub(userId = "older_offline", online = false, hasAvatar = true, lastActiveMs = nowMs - 72 * 60 * 60_000L)

        val sorted = listOf(olderOffline, recentOffline, onlineNoPhoto, onlineWithPhoto)
            .sortedWith(nearbyStubComparator(delhi, nowMs))
            .map { it.userId }

        assertEquals(listOf("online_photo", "online_no_photo", "recent_offline", "older_offline"), sorted)
    }

    @Test
    fun privacyAndModerationRestrictions_excludeIneligibleProfiles() {
        val myUid = "me"
        val blockedByMe = setOf("blocked_by_me")
        val blockedMe = setOf("blocked_me")

        val candidates = listOf(
            NearbyProfileStub(userId = myUid, online = true, lastActiveMs = nowMs),
            NearbyProfileStub(userId = "hidden", discoverable = false, online = true, lastActiveMs = nowMs),
            NearbyProfileStub(userId = "blocked_by_me", online = true, lastActiveMs = nowMs),
            NearbyProfileStub(userId = "blocked_me", online = true, lastActiveMs = nowMs),
            NearbyProfileStub(userId = "banned", moderationStatus = "banned", online = true, lastActiveMs = nowMs),
            NearbyProfileStub(userId = "suspended", moderationStatus = "suspended", online = true, lastActiveMs = nowMs),
            NearbyProfileStub(userId = "deleted", moderationStatus = "deleted", online = true, lastActiveMs = nowMs),
            NearbyProfileStub(userId = "stale_offline", online = false, lastActiveMs = nowMs - OFFLINE_VISIBILITY_WINDOW_MS - 60_000L),
            NearbyProfileStub(userId = "eligible_online", online = true, lastActiveMs = nowMs),
            NearbyProfileStub(userId = "eligible_offline", online = false, lastActiveMs = nowMs - 60 * 60_000L)
        )

        // Early-stage default includes stale_offline while still blocking hidden/blocked/moderated users
        val eligibleEarlyStage = candidates.filter {
            isProfileEligibleForNearby(it, myUid, blockedByMe, blockedMe, nowMs)
        }.map { it.userId }
        assertEquals(listOf("stale_offline", "eligible_online", "eligible_offline"), eligibleEarlyStage)

        // Strict mode excludes stale_offline
        val eligibleStrict = candidates.filter {
            isProfileEligibleForNearby(it, myUid, blockedByMe, blockedMe, nowMs, hideStaleOffline = true)
        }.map { it.userId }
        assertEquals(listOf("eligible_online", "eligible_offline"), eligibleStrict)
    }

    @Test
    fun paginationBatchesOf20_preserveOrderAndPreventDuplicates() {
        val allStubs = (1..55).map { idx ->
            NearbyProfileStub(
                userId = "user_$idx",
                latitude = 28.6139 + (idx * 0.05),
                longitude = 77.2090,
                online = true,
                lastActiveMs = nowMs
            )
        }.shuffled()

        val sorted = allStubs.sortedWith(nearbyStubComparator(delhi))
        val batch1 = sorted.take(20)
        val batch2 = sorted.take(40)
        val batch3 = sorted.take(60)

        assertEquals(20, batch1.size)
        assertEquals(40, batch2.size)
        assertEquals(55, batch3.size)
        assertEquals(55, batch3.distinctBy { it.userId }.size)

        val distances = batch3.mapNotNull { computeDistanceMetersOrNull(delhi, it.latitude, it.longitude) }
        assertEquals(distances.sorted(), distances)
    }

    @Test
    fun locationPermissionDeniedFallback_returnsNullDistanceWithoutCrash() {
        assertNull(computeDistanceMetersOrNull(null, 28.6139, 77.2090))
        val profiles = listOf(
            NearbyProfileStub(userId = "offline_old", online = false, lastActiveMs = nowMs - 30_000L),
            NearbyProfileStub(userId = "online_now", online = true, lastActiveMs = nowMs - 60_000L)
        )
        val sorted = profiles.sortedWith(nearbyStubComparator(null)).map { it.userId }
        assertEquals(listOf("online_now", "offline_old"), sorted)
    }
}
