package com.neel.UpQueer.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neel.UpQueer.data.AgeFilter
import com.neel.UpQueer.data.ChatMessage
import com.neel.UpQueer.data.ChatRoom
import com.neel.UpQueer.data.DiscoveryProfile
import com.neel.UpQueer.data.DistanceFilter
import com.neel.UpQueer.data.InAppNotification
import com.neel.UpQueer.data.LocationCoords
import com.neel.UpQueer.data.NearbyProfileStub
import com.neel.UpQueer.data.QueerUpRepository
import com.neel.UpQueer.data.ReportReason
import com.neel.UpQueer.data.SecretPhoto
import com.neel.UpQueer.data.TapRecord
import com.neel.UpQueer.data.ThemeMode
import com.neel.UpQueer.data.UiState
import com.neel.UpQueer.data.UnitSystem
import com.neel.UpQueer.data.UserAccountSettings
import com.neel.UpQueer.data.UserReport
import com.neel.UpQueer.data.computeDistanceMeters
import com.neel.UpQueer.data.computeDistanceMetersOrNull
import com.neel.UpQueer.data.getChatRoomId
import com.neel.UpQueer.data.isProfileEligibleForNearby
import com.neel.UpQueer.data.nearbyStubComparator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class QueerUpViewModel(
    private val repository: QueerUpRepository,
    val currentUserId: String
) : ViewModel() {

    // --- Core Firestore Streams (Two-Tier Unwrapping) ---

    val myProfileState: StateFlow<UiState<DiscoveryProfile?>> =
        repository.observeMyProfile(currentUserId)
            .toUiStateFlow("observeMyProfile")

    private val _isRefreshingNearby = MutableStateFlow(false)
    val isRefreshingNearby: StateFlow<Boolean> = _isRefreshingNearby.asStateFlow()

    private val _nearbyStubsState = MutableStateFlow<UiState<List<NearbyProfileStub>>>(UiState.Loading)
    private val _nearbyRefreshTimestampMs = MutableStateFlow(System.currentTimeMillis())
    private val _hydratedProfilesMap = MutableStateFlow<Map<String, DiscoveryProfile>>(emptyMap())

    private val _nearbyTargetCount = MutableStateFlow(NEARBY_PAGE_SIZE)
    private val _isLoadingMoreNearby = MutableStateFlow(false)
    val isLoadingMoreNearby: StateFlow<Boolean> = _isLoadingMoreNearby.asStateFlow()

    private val _nearbyLoadMoreError = MutableStateFlow<String?>(null)
    val nearbyLoadMoreError: StateFlow<String?> = _nearbyLoadMoreError.asStateFlow()

    val blockedByMeState: StateFlow<Set<String>> =
        repository.observeBlockedByUsers(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val myBlockDocsState: StateFlow<Set<String>> =
        repository.observeMyBlockedUserIds(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val allProfilesState: StateFlow<UiState<List<DiscoveryProfile>>> =
        combine(_nearbyStubsState, _hydratedProfilesMap) { stubsState, hydrated ->
            when (stubsState) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> if (hydrated.isNotEmpty()) {
                    UiState.Success(hydrated.values.toList())
                } else {
                    UiState.Error(stubsState.message)
                }
                is UiState.Success -> UiState.Success(hydrated.values.toList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val userSettingsState: StateFlow<UiState<UserAccountSettings?>> =
        repository.observeUserSettings(currentUserId)
            .toUiStateFlow("observeUserSettings")

    private val _optimisticBlockedIds = MutableStateFlow<Set<String>>(emptySet())
    private val _optimisticUnblockedIds = MutableStateFlow<Set<String>>(emptySet())

    val allBlockedByMeIds: StateFlow<Set<String>> =
        combine(
            userSettingsState,
            myBlockDocsState,
            _optimisticBlockedIds,
            _optimisticUnblockedIds
        ) { settingsState, blockDocs, optBlocked, optUnblocked ->
            val hidden = (settingsState as? UiState.Success)?.data?.hiddenUserIds?.toSet() ?: emptySet()
            ((hidden + blockDocs + optBlocked) - optUnblocked)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val bwUnlockedUntilMs: StateFlow<Long> =
        repository.observeBwUnlockedUntilMs()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), -1L)

    val sentTapsState: StateFlow<UiState<List<TapRecord>>> =
        repository.observeSentTaps(currentUserId)
            .toUiStateFlow("observeSentTaps")

    val incomingTapsState: StateFlow<UiState<List<TapRecord>>> =
        repository.observeIncomingTaps(currentUserId)
            .toUiStateFlow("observeIncomingTaps", started = SharingStarted.Eagerly)

    val chatRoomsState: StateFlow<UiState<List<ChatRoom>>> =
        repository.observeChatRooms(currentUserId)
            .toUiStateFlow("observeChatRooms", started = SharingStarted.Eagerly)

    val secretPhotosState: StateFlow<UiState<List<SecretPhoto>>> =
        repository.observeSecretPhotos(currentUserId)
            .toUiStateFlow("observeSecretPhotos")

    // --- Active Chat Stream ---

    private val _activeChatPeerId = MutableStateFlow<String?>(null)
    val activeChatPeerId: StateFlow<String?> = _activeChatPeerId.asStateFlow()

    private val _olderChatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    private val _hasMoreOlderMessages = MutableStateFlow(true)
    val hasMoreOlderMessages: StateFlow<Boolean> = _hasMoreOlderMessages.asStateFlow()
    private val _isLoadingOlderMessages = MutableStateFlow(false)
    val isLoadingOlderMessages: StateFlow<Boolean> = _isLoadingOlderMessages.asStateFlow()

    val activeChatMessages: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatPeerId.flatMapLatest { peerId ->
            if (peerId.isNullOrBlank()) {
                flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
            } else {
                val chatId = getChatRoomId(currentUserId, peerId)
                combine(
                    repository.observeChatMessages(chatId, currentUserId),
                    _olderChatMessages
                ) { latestMsgs, olderMsgs ->
                    val unreadIds = latestMsgs.filter {
                        it.senderUid != currentUserId && it.readAt == null && it.id.isNotBlank()
                    }.map { it.id }
                    if (unreadIds.isNotEmpty()) {
                        viewModelScope.launch {
                            repository.markMessagesRead(chatId, unreadIds)
                        }
                    }
                    val merged = (olderMsgs + latestMsgs)
                        .distinctBy { it.id.ifBlank { "${it.senderUid}_${it.createdAt?.seconds}_${it.text.hashCode()}" } }
                        .sortedBy {
                            val ts = it.createdAt
                            (ts?.seconds ?: 0L) * 1_000_000_000L + (ts?.nanoseconds ?: 0)
                        }
                    UiState.Success(merged) as UiState<List<ChatMessage>>
                }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing chat messages", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load messages"))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    // --- Filters, Location & UI Controls ---

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _onlineOnly = MutableStateFlow(false)
    val onlineOnly: StateFlow<Boolean> = _onlineOnly.asStateFlow()

    private val _ageFilter = MutableStateFlow(AgeFilter.ALL)
    val ageFilter: StateFlow<AgeFilter> = _ageFilter.asStateFlow()

    private val _distanceFilter = MutableStateFlow(DistanceFilter.ALL)
    val distanceFilter: StateFlow<DistanceFilter> = _distanceFilter.asStateFlow()

    private val _roleFilter = MutableStateFlow("All")
    val roleFilter: StateFlow<String> = _roleFilter.asStateFlow()

    private val _statusFilter = MutableStateFlow("All")
    val statusFilter: StateFlow<String> = _statusFilter.asStateFlow()

    private val _myLocation = MutableStateFlow<LocationCoords?>(null)
    val myLocation: StateFlow<LocationCoords?> = _myLocation.asStateFlow()

    private val _selectedProfileId = MutableStateFlow<String?>(null)
    val selectedProfileId: StateFlow<String?> = _selectedProfileId.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _notification = MutableStateFlow<InAppNotification?>(null)
    val notification: StateFlow<InAppNotification?> = _notification.asStateFlow()

    // --- Secret Space Lock & 60s Countdown ---

    private val _isSecretUnlocked = MutableStateFlow(false)
    val isSecretUnlocked: StateFlow<Boolean> = _isSecretUnlocked.asStateFlow()

    private val _secretSecondsLeft = MutableStateFlow(60)
    val secretSecondsLeft: StateFlow<Int> = _secretSecondsLeft.asStateFlow()

    // --- Firebase Email Verification State ---

    data class EmailVerificationUiState(
        val targetEmail: String = "",
        val cooldownSeconds: Int = 0,
        val isBusy: Boolean = false,
        val verificationSent: Boolean = false,
        val errorMessage: String? = null,
        val successMessage: String? = null
    )

    private val _adminStatusRefreshTrigger = MutableStateFlow(0)

    val isAdmin: StateFlow<Boolean> =
        _adminStatusRefreshTrigger
            .flatMapLatest { attempt ->
                repository.observeIsAdmin(
                    userId = currentUserId,
                    forceTokenRefresh = attempt > 0
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = false
            )

    private val _adminRefreshTrigger = MutableStateFlow(0L)

    val adminReportsState: StateFlow<UiState<List<UserReport>>> =
        combine(isAdmin, _adminRefreshTrigger) { admin, _ -> admin }
            .flatMapLatest { admin ->
                if (admin) repository.observeAdminReports()
                else flowOf(emptyList())
            }.toUiStateFlow("observeAdminReports")

    fun refreshAdminStatus() {
        _adminStatusRefreshTrigger.value += 1
        _adminRefreshTrigger.value = System.currentTimeMillis()
    }

    fun refreshAdminReports() {
        _adminRefreshTrigger.value = System.currentTimeMillis()
    }

    private val _isSubmittingReport = MutableStateFlow(false)
    val isSubmittingReport: StateFlow<Boolean> = _isSubmittingReport.asStateFlow()

    private val recentReportedUids = mutableSetOf<String>()

    private val _emailVerificationState = MutableStateFlow(EmailVerificationUiState())
    val emailVerificationState: StateFlow<EmailVerificationUiState> = _emailVerificationState.asStateFlow()

    private var verificationCooldownJob: Job? = null
    private var secretLockTimerJob: Job? = null
    private var knownIncomingTapIds: Set<String>? = null
    private var knownChatUpdates: Map<String, Pair<Long, String>>? = null
    private var knownAdminReportIds: Set<String>? = null
    private val inFlightProfileUids = mutableSetOf<String>()
    private val missingProfileUids = mutableSetOf<String>()

    // --- Derived Filtered Nearby Profiles ---

    data class NearbyItem(
        val profile: DiscoveryProfile,
        val distanceMeters: Int,
        val tapped: Boolean
    )

    private val sortedMatchingStubs: StateFlow<UiState<List<NearbyProfileStub>>> = combine(
        _nearbyStubsState,
        allBlockedByMeIds,
        blockedByMeState,
        _searchQuery,
        _onlineOnly,
        _ageFilter,
        _distanceFilter,
        _roleFilter,
        _statusFilter,
        _myLocation,
        _nearbyRefreshTimestampMs
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val stubsState = values[0] as UiState<List<NearbyProfileStub>>
        @Suppress("UNCHECKED_CAST")
        val blockedByMe = values[1] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val blockedMe = values[2] as Set<String>
        val query = (values[3] as String).trim().lowercase()
        val onlyOnline = values[4] as Boolean
        val ageF = values[5] as AgeFilter
        val distF = values[6] as DistanceFilter
        val roleF = values[7] as String
        val statusF = values[8] as String
        val loc = values[9] as LocationCoords?
        val refreshNowMs = values[10] as Long

        when (stubsState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(stubsState.message)
            is UiState.Success -> {
                val sorted = stubsState.data
                    .asSequence()
                    .filter { stub ->
                        isProfileEligibleForNearby(
                            stub = stub,
                            currentUserId = currentUserId,
                            blockedByMe = blockedByMe,
                            blockedMe = blockedMe,
                            nowMs = refreshNowMs
                        )
                    }
                    .filter { stub ->
                        val matchesOnline = !onlyOnline || stub.online
                        val normalizedQuery = query.removePrefix("@").trim()
                        val matchesQuery = query.isEmpty() ||
                            stub.displayName.lowercase().contains(query) ||
                            stub.userIdTag.lowercase().contains(query) ||
                            (normalizedQuery.isNotEmpty() && (
                                stub.userIdTag.removePrefix("@").lowercase().contains(normalizedQuery) ||
                                    stub.userId.lowercase().contains(normalizedQuery) ||
                                    stub.displayName.lowercase().contains(normalizedQuery)
                                )) ||
                            stub.lookingFor.lowercase().contains(query) ||
                            stub.playRole.lowercase().contains(query)
                        val age = stub.age.toInt()
                        val matchesAge = when (ageF) {
                            AgeFilter.ALL -> true
                            AgeFilter.RANGE_18_25 -> age in 18..25
                            AgeFilter.RANGE_26_30 -> age in 26..30
                            AgeFilter.RANGE_31_PLUS -> age >= 31
                        }
                        val role = stub.playRole.trim()
                        val matchesRole = when (roleF) {
                            "All" -> true
                            "Top" -> role.equals("Top", ignoreCase = true) || role.equals("Vers Top", ignoreCase = true)
                            "Bottom" -> role.equals("Bottom", ignoreCase = true) || role.equals("Vers Bottom", ignoreCase = true)
                            "Vers" -> role.contains("Vers", ignoreCase = true)
                            else -> true
                        }
                        val matchesStatus = when (statusF) {
                            "Online" -> stub.online
                            "Offline" -> !stub.online
                            else -> true
                        }
                        // Worldwide discovery: no distance limit applied anywhere
                        matchesOnline && matchesQuery && matchesAge && matchesRole && matchesStatus
                    }
                    .sortedWith(nearbyStubComparator(loc, refreshNowMs))
                    .toList()

                UiState.Success(sorted)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    val hasMoreNearbyProfiles: StateFlow<Boolean> = combine(
        sortedMatchingStubs,
        _nearbyTargetCount
    ) { stubsState, targetCount ->
        stubsState is UiState.Success && targetCount < stubsState.data.size
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = false
    )

    val filteredNearbyProfiles: StateFlow<UiState<List<NearbyItem>>> = combine(
        sortedMatchingStubs,
        _hydratedProfilesMap,
        _nearbyTargetCount,
        sentTapsState,
        _myLocation
    ) { stubsState, hydratedMap, targetCount, tapsState, loc ->
        when (stubsState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(stubsState.message)
            is UiState.Success -> {
                val tappedUids = (tapsState as? UiState.Success)?.data
                    ?.filter { !it.fromName.endsWith("|VIEW") }
                    ?.map { it.toUid }
                    ?.toSet() ?: emptySet()

                val windowStubs = stubsState.data.take(targetCount)
                val items = windowStubs.mapNotNull { stub ->
                    val cachedProfile = hydratedMap[stub.userId] ?: return@mapNotNull null
                    val profile = cachedProfile.copy(
                        online = stub.online,
                        latitude = stub.latitude ?: cachedProfile.latitude,
                        longitude = stub.longitude ?: cachedProfile.longitude
                    )
                    val dist = computeDistanceMeters(loc, profile.latitude, profile.longitude)
                    NearbyItem(
                        profile = profile,
                        distanceMeters = dist,
                        tapped = profile.userId in tappedUids
                    )
                }.distinctBy { it.profile.userId }

                if (windowStubs.isNotEmpty() && items.isEmpty() && _nearbyLoadMoreError.value == null) {
                    val hasPending = windowStubs.any { it.userId in inFlightProfileUids }
                    if (hydratedMap.isEmpty() || hasPending) UiState.Loading else UiState.Success(items)
                } else {
                    UiState.Success(items)
                }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    init {
        // Silently record IP + safe device metadata in restricted security_logs (non-blocking)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            repository.recordSecurityAuditLog()
        }

        // Real-time online/offline status listener for whichever peer chat or profile is currently open
        viewModelScope.launch {
            combine(_activeChatPeerId, _selectedProfileId) { chatPeer, selectedPeer ->
                (chatPeer?.takeIf { it.isNotBlank() && it != currentUserId }
                    ?: selectedPeer?.takeIf { it.isNotBlank() && it != currentUserId })
            }.flatMapLatest { targetUid ->
                if (targetUid == null) flowOf(null)
                else repository.observeProfile(targetUid)
            }.collect { liveProfile ->
                if (liveProfile != null && liveProfile.userId.isNotBlank()) {
                    _hydratedProfilesMap.value = _hydratedProfilesMap.value + (liveProfile.userId to liveProfile)
                }
            }
        }

        // Automatically hide Admin profile from Nearby discovery for all users
        viewModelScope.launch {
            combine(isAdmin, myProfileState) { admin, profState ->
                admin to (profState as? UiState.Success)?.data
            }.collect { (admin, profile) ->
                if (admin && profile != null && profile.discoverable) {
                    repository.setDiscoverable(false)
                }
            }
        }

        // Cache-first startup: display last known Nearby profiles immediately, then silently refresh from server
        viewModelScope.launch {
            repository.fetchDiscoverableProfileStubs(source = com.google.firebase.firestore.Source.CACHE)
                .onSuccess { cachedStubs ->
                    if (cachedStubs.isNotEmpty() && _nearbyStubsState.value is UiState.Loading) {
                        _nearbyRefreshTimestampMs.value = System.currentTimeMillis()
                        _nearbyStubsState.value = UiState.Success(cachedStubs)
                    }
                }
            fetchNearbyStubs(isManualRefresh = false, resetTargetCount = true)
        }

        // Hydrate only the currently requested page window (20 items at a time)
        viewModelScope.launch {
            combine(sortedMatchingStubs, _nearbyTargetCount) { stubsState, targetCount ->
                stubsState to targetCount
            }.collect { (stubsState, targetCount) ->
                if (stubsState is UiState.Success) {
                    val window = stubsState.data.take(targetCount)
                    val toFetch = window.map { it.userId }
                        .filter { it !in _hydratedProfilesMap.value && it !in inFlightProfileUids && it !in missingProfileUids }
                    if (toFetch.isNotEmpty()) {
                        inFlightProfileUids.addAll(toFetch)
                        try {
                            val res = repository.fetchProfilesByIds(toFetch)
                            res.onSuccess { fetched ->
                                if (fetched.isNotEmpty()) {
                                    _hydratedProfilesMap.value = _hydratedProfilesMap.value + fetched
                                }
                                toFetch.forEach { uid ->
                                    if (uid !in fetched) missingProfileUids.add(uid)
                                }
                                _nearbyLoadMoreError.value = null
                            }.onFailure { err ->
                                _nearbyLoadMoreError.value = err.localizedMessage ?: "Failed to load more profiles"
                            }
                        } finally {
                            inFlightProfileUids.removeAll(toFetch.toSet())
                        }
                    }
                    _isLoadingMoreNearby.value = false
                }
            }
        }

        // Ensure profiles referenced in Taps or Blocked list are hydrated on demand
        viewModelScope.launch {
            combine(sentTapsState, incomingTapsState, allBlockedByMeIds) { sent, incoming, blockedIds ->
                val uids = mutableSetOf<String>()
                (sent as? UiState.Success)?.data?.forEach { uids.add(it.toUid) }
                (incoming as? UiState.Success)?.data?.forEach { uids.add(it.fromUid) }
                uids.addAll(blockedIds)
                uids.filter {
                    it.isNotBlank() &&
                        it != currentUserId &&
                        it !in _hydratedProfilesMap.value &&
                        it !in inFlightProfileUids &&
                        it !in missingProfileUids
                }
            }.collect { missing ->
                if (missing.isNotEmpty()) {
                    inFlightProfileUids.addAll(missing)
                    try {
                        repository.fetchProfilesByIds(missing).onSuccess { fetched ->
                            if (fetched.isNotEmpty()) {
                                _hydratedProfilesMap.value = _hydratedProfilesMap.value + fetched
                            }
                            missing.forEach { uid ->
                                if (uid !in fetched) missingProfileUids.add(uid)
                            }
                        }
                    } finally {
                        inFlightProfileUids.removeAll(missing.toSet())
                    }
                }
            }
        }

        // Real-time admin alert when a new user report arrives
        viewModelScope.launch {
            adminReportsState.collect { state ->
                if (isAdmin.value && state is UiState.Success) {
                    val currentIds = state.data.map { it.reportId.ifBlank { it.id } }.toSet()
                    val prev = knownAdminReportIds
                    if (prev == null) {
                        knownAdminReportIds = currentIds
                    } else {
                        val addedPending = state.data.firstOrNull {
                            val rId = it.reportId.ifBlank { it.id }
                            rId !in prev && it.status == "pending"
                        }
                        knownAdminReportIds = currentIds
                        if (addedPending != null) {
                            val reportedName = (addedPending.reportedProfileSnapshot["displayName"] as? String)
                                ?.ifBlank { "Member" } ?: "Member"
                            dispatchNotification(
                                title = "New Report Received",
                                body = "$reportedName reported: ${addedPending.reportReason}",
                                category = com.neel.UpQueer.notifications.NotificationCategory.ADMIN_REPORT,
                                openRoute = "admin_reports"
                            )
                        }
                    }
                }
            }
        }
        // Real-time incoming tap toast alerts
        viewModelScope.launch {
            incomingTapsState.collect { state ->
                if (state is UiState.Success) {
                    val currentIds = state.data.map { it.id }.toSet()
                    val prev = knownIncomingTapIds
                    if (prev == null) {
                        knownIncomingTapIds = currentIds
                    } else {
                        val added = state.data.filter { it.id !in prev }
                        knownIncomingTapIds = currentIds
                        added.firstOrNull()?.let { tap ->
                            if (tap.fromName.endsWith("|VIEW")) {
                                val viewerName = tap.fromName.removeSuffix("|VIEW").trim().ifEmpty { "Someone" }
                                val viewerProfile = (allProfilesState.value as? UiState.Success)
                                    ?.data?.firstOrNull { it.userId == tap.fromUid }
                                val viewerId = viewerProfile?.userIdTag?.takeIf { it.isNotBlank() } ?: tap.fromUid.take(8)
                                dispatchNotification(
                                    title = "Profile Viewed",
                                    body = "You viewed by $viewerName ($viewerId)",
                                    category = com.neel.UpQueer.notifications.NotificationCategory.PROFILE_VIEW,
                                    openRoute = "taps"
                                )
                            } else {
                                dispatchNotification(
                                    title = "New Tap Received",
                                    body = "${tap.fromName} sent you a Tap ♥",
                                    category = com.neel.UpQueer.notifications.NotificationCategory.TAP,
                                    openRoute = "taps"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Real-time incoming message toast & heads-up notifications
        viewModelScope.launch {
            chatRoomsState.collect { state ->
                if (state is UiState.Success) {
                    val currentMap = state.data.associate {
                        it.id to ((it.lastUpdated?.toDate()?.time ?: 0L) to it.lastMessage)
                    }
                    val prev = knownChatUpdates
                    if (prev == null) {
                        knownChatUpdates = currentMap
                    } else {
                        val updatedRoom = state.data.firstOrNull { room ->
                            val prevEntry = prev[room.id]
                            val newMs = room.lastUpdated?.toDate()?.time ?: 0L
                            room.lastSenderUid.isNotBlank() &&
                                room.lastSenderUid != currentUserId && (
                                prevEntry == null ||
                                    newMs > prevEntry.first ||
                                    (newMs == prevEntry.first && room.lastMessage != prevEntry.second)
                                )
                        }
                        knownChatUpdates = currentMap
                        if (updatedRoom != null) {
                            viewModelScope.launch {
                                repository.markRoomMessagesDelivered(updatedRoom.id, currentUserId)
                            }
                            val peerUid = updatedRoom.participants.firstOrNull { it != currentUserId }
                            val roomTs = updatedRoom.lastUpdated?.toDate()?.time ?: 0L
                            val roomSig = "$roomTs|${updatedRoom.lastMessage}|${updatedRoom.lastSenderUid}"
                            val savedSig = repository.getReadRoomSignature(currentUserId, updatedRoom.id)
                            val lastReadTs = if (peerUid != null) {
                                repository.getReadChatTimestamp(currentUserId, peerUid)
                            } else 0L
                            val lastNotifiedTs = repository.getNotifiedChatTimestamp(currentUserId, updatedRoom.id)
                            if (
                                peerUid != null &&
                                _activeChatPeerId.value != peerUid &&
                                savedSig != roomSig &&
                                roomTs > lastReadTs &&
                                roomTs > lastNotifiedTs
                            ) {
                                val peerName = (allProfilesState.value as? UiState.Success)
                                    ?.data?.firstOrNull { it.userId == peerUid }?.displayName
                                    ?: updatedRoom.participantNames[peerUid]?.takeIf { it.isNotBlank() }
                                    ?: "Member"
                                val isCall = updatedRoom.lastMessage.startsWith("CALL_INVITE|")
                                val body = when {
                                    isCall -> "Incoming Video Call"
                                    updatedRoom.lastMessage.startsWith("CALL_") -> null
                                    else -> updatedRoom.lastMessage
                                }
                                if (body != null) {
                                    repository.saveNotifiedChatTimestamp(currentUserId, updatedRoom.id, roomTs)
                                    dispatchNotification(
                                        title = if (isCall) "Video Call from $peerName" else "Message from $peerName",
                                        body = body,
                                        category = if (isCall) {
                                            com.neel.UpQueer.notifications.NotificationCategory.CALL
                                        } else {
                                            com.neel.UpQueer.notifications.NotificationCategory.MESSAGE
                                        },
                                        openRoute = "chat/$peerUid",
                                        peerUid = peerUid
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun dispatchNotification(
        title: String,
        body: String,
        category: com.neel.UpQueer.notifications.NotificationCategory,
        openRoute: String? = null,
        peerUid: String? = null
    ) {
        val prefs = repository.getNotificationPreferences(currentUserId)
        if (!com.neel.UpQueer.notifications.NotificationHelper.isCategoryAllowed(prefs, category)) {
            return
        }
        val displayBody = if (
            category == com.neel.UpQueer.notifications.NotificationCategory.MESSAGE &&
            !prefs.showPreviewText
        ) {
            "New message received"
        } else {
            body
        }
        if (prefs.popupEnabled) {
            showNotification(title, displayBody)
        }
        if (!com.neel.UpQueer.notifications.NotificationHelper.isAppInForeground) {
            repository.emitSystemNotification(
                uid = currentUserId,
                title = title,
                body = displayBody,
                category = category,
                openRoute = openRoute,
                peerUid = peerUid
            )
        }
    }

    // --- UI Actions ---

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
        _nearbyTargetCount.value = NEARBY_PAGE_SIZE
    }

    fun toggleOnlineOnly() {
        _onlineOnly.value = !_onlineOnly.value
        _nearbyTargetCount.value = NEARBY_PAGE_SIZE
    }

    fun setAgeFilter(filter: AgeFilter) {
        _ageFilter.value = filter
        _nearbyTargetCount.value = NEARBY_PAGE_SIZE
    }

    fun setDistanceFilter(filter: DistanceFilter) {
        _distanceFilter.value = filter
        _nearbyTargetCount.value = NEARBY_PAGE_SIZE
    }

    fun setRoleFilter(role: String) {
        _roleFilter.value = role
        _nearbyTargetCount.value = NEARBY_PAGE_SIZE
    }

    fun setStatusFilter(status: String) {
        _statusFilter.value = status
        _nearbyTargetCount.value = NEARBY_PAGE_SIZE
    }

    fun resetFilters() {
        _searchQuery.value = ""
        _onlineOnly.value = false
        _ageFilter.value = AgeFilter.ALL
        _distanceFilter.value = DistanceFilter.ALL
        _roleFilter.value = "All"
        _statusFilter.value = "All"
        _nearbyTargetCount.value = NEARBY_PAGE_SIZE
    }

    fun loadNextNearbyPage() {
        val stubs = (sortedMatchingStubs.value as? UiState.Success)?.data ?: return
        if (_isLoadingMoreNearby.value) return
        if (_nearbyTargetCount.value >= stubs.size && _nearbyLoadMoreError.value == null) return
        _isLoadingMoreNearby.value = true
        _nearbyLoadMoreError.value = null
        if (_nearbyTargetCount.value < stubs.size) {
            _nearbyTargetCount.value = (_nearbyTargetCount.value + NEARBY_PAGE_SIZE).coerceAtMost(stubs.size)
        } else {
            _isLoadingMoreNearby.value = false
        }
    }

    fun refreshNearby(isAutoRefresh: Boolean = false) {
        fetchNearbyStubs(isManualRefresh = !isAutoRefresh, resetTargetCount = false)
    }

    private fun fetchNearbyStubs(isManualRefresh: Boolean, resetTargetCount: Boolean) {
        if (_isRefreshingNearby.value) return
        if (isManualRefresh) {
            _isRefreshingNearby.value = true
        }
        viewModelScope.launch {
            try {
                if (isManualRefresh) {
                    missingProfileUids.clear()
                }
                val res = repository.fetchDiscoverableProfileStubs()
                res.onSuccess { stubs ->
                    val now = System.currentTimeMillis()
                    _nearbyRefreshTimestampMs.value = now
                    _nearbyStubsState.value = UiState.Success(stubs)
                    if (resetTargetCount) {
                        _nearbyTargetCount.value = NEARBY_PAGE_SIZE
                    }
                    // Refresh only already-hydrated visible profiles; missing ones are fetched once by the collector
                    val alreadyHydratedVisible = stubs.take(_nearbyTargetCount.value)
                        .map { it.userId }
                        .filter { it in _hydratedProfilesMap.value && it !in inFlightProfileUids }
                    if (alreadyHydratedVisible.isNotEmpty()) {
                        inFlightProfileUids.addAll(alreadyHydratedVisible)
                        try {
                            repository.fetchProfilesByIds(alreadyHydratedVisible).onSuccess { refreshed ->
                                if (refreshed.isNotEmpty()) {
                                    _hydratedProfilesMap.value = _hydratedProfilesMap.value + refreshed
                                }
                            }
                        } finally {
                            inFlightProfileUids.removeAll(alreadyHydratedVisible.toSet())
                        }
                    }
                }.onFailure { err ->
                    if (_nearbyStubsState.value is UiState.Loading) {
                        _nearbyStubsState.value = UiState.Error(err.localizedMessage ?: "Failed to load nearby profiles")
                    }
                }
            } finally {
                _isRefreshingNearby.value = false
            }
        }
    }

    fun selectProfile(userId: String?) {
        _selectedProfileId.value = userId
        if (!userId.isNullOrBlank() && userId != currentUserId) {
            if (userId !in _hydratedProfilesMap.value) {
                viewModelScope.launch {
                    val fetched = repository.fetchProfileById(userId)
                    if (fetched != null) {
                        _hydratedProfilesMap.value = _hydratedProfilesMap.value + (userId to fetched)
                    }
                }
            }
            val myName = (myProfileState.value as? UiState.Success)?.data?.displayName ?: "Member"
            viewModelScope.launch {
                repository.recordProfileView(userId, myName)
            }
        }
    }

    fun openChatWith(peerUid: String?) {
        if (_activeChatPeerId.value != peerUid) {
            _olderChatMessages.value = emptyList()
            _hasMoreOlderMessages.value = true
            _isLoadingOlderMessages.value = false
        }
        _activeChatPeerId.value = peerUid
        com.neel.UpQueer.notifications.NotificationHelper.activeChatPeerUid = peerUid
    }

    fun loadOlderChatMessages() {
        val peerId = _activeChatPeerId.value?.takeIf { it.isNotBlank() } ?: return
        if (_isLoadingOlderMessages.value || !_hasMoreOlderMessages.value) return
        val currentMsgs = (activeChatMessages.value as? UiState.Success)?.data ?: return
        val oldestTs = currentMsgs.firstOrNull()?.createdAt ?: return

        _isLoadingOlderMessages.value = true
        val chatId = getChatRoomId(currentUserId, peerId)
        viewModelScope.launch {
            try {
                repository.fetchOlderChatMessages(
                    chatId = chatId,
                    userId = currentUserId,
                    beforeTimestamp = oldestTs,
                    pageSize = 30L
                ).onSuccess { older ->
                    if (older.size < 30) {
                        _hasMoreOlderMessages.value = false
                    }
                    if (older.isNotEmpty()) {
                        _olderChatMessages.value = (older + _olderChatMessages.value)
                            .distinctBy { it.id }
                    }
                }
            } finally {
                _isLoadingOlderMessages.value = false
            }
        }
    }

    fun dismissNotification() {
        _notification.value = null
    }

    fun clearError() {
        _actionError.value = null
    }

    fun syncFcmToken(token: String) {
        viewModelScope.launch {
            repository.saveFcmToken(currentUserId, token)
        }
    }

    fun syncReadChatState(roomId: String, peerUid: String, readTs: Long, roomSig: String?) {
        repository.syncReadChatState(currentUserId, roomId, peerUid, readTs, roomSig)
    }

    fun syncTapsSeenState(seenTapIds: Set<String>, lastSeenAt: Long) {
        repository.syncTapsSeenState(currentUserId, seenTapIds, lastSeenAt)
    }

    fun syncTimer10sQuota(windowStartMs: Long, freeUsed: Int, rewardCredits: Int) {
        viewModelScope.launch {
            repository.syncTimer10sQuota(currentUserId, windowStartMs, freeUsed, rewardCredits)
        }
    }

    fun deleteChatPermanently(roomId: String, peerUid: String, deletedTs: Long) {
        viewModelScope.launch {
            repository.deleteChatPermanently(roomId, peerUid, deletedTs)
                .onSuccess {
                    showNotification("Chat Deleted", "Chat history permanently deleted.")
                }
                .onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Failed to delete chat history from server."
                }
        }
    }

    fun showNotification(title: String, body: String) {
        val id = System.currentTimeMillis()
        _notification.value = InAppNotification(id, title, body)
        viewModelScope.launch {
            delay(4000L)
            if (_notification.value?.id == id) {
                _notification.value = null
            }
        }
    }

    fun updateDeviceLocation(coords: LocationCoords) {
        _myLocation.value = coords
        viewModelScope.launch {
            repository.updatePresenceAndLocation(
                online = (myProfileState.value as? UiState.Success)?.data?.online ?: true,
                location = coords
            )
        }
    }

    fun setOnlinePresence(online: Boolean) {
        viewModelScope.launch {
            repository.updatePresenceAndLocation(online = online, location = _myLocation.value)
        }
    }

    fun saveProfile(
        displayName: String,
        age: Int,
        bio: String,
        lookingFor: String,
        playRole: String,
        online: Boolean,
        discoverable: Boolean = true,
        avatarBase64: String? = null,
        userIdTag: String? = null,
        height: String = "",
        bodyType: String = "",
        gender: String = "",
        relationshipStatus: String = "",
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (!avatarBase64.isNullOrBlank()) {
                val (isSafe, reason) = com.neel.UpQueer.auth.VercelOtpService.checkProfileAvatar(avatarBase64)
                if (!isSafe) {
                    _actionError.value = reason ?: "Nude or explicit photos are not allowed. Please upload another photo."
                    onComplete(false)
                    return@launch
                }
            }
            val result = repository.saveProfile(
                displayName = displayName,
                age = age,
                bio = bio,
                lookingFor = lookingFor,
                playRole = playRole,
                online = online,
                discoverable = if (isAdmin.value) false else discoverable,
                avatarBase64 = avatarBase64,
                location = _myLocation.value,
                userIdTag = userIdTag,
                height = height,
                bodyType = bodyType,
                gender = gender,
                relationshipStatus = relationshipStatus
            )
            result.onFailure {
                _actionError.value = it.localizedMessage ?: "Failed to save profile."
                onComplete(false)
            }.onSuccess {
                onComplete(true)
            }
        }
    }

    fun toggleTap(targetUid: String, currentlyTapped: Boolean) {
        val myName = (myProfileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        viewModelScope.launch {
            repository.toggleTap(targetUid, myName, currentlyTapped).onFailure {
                _actionError.value = it.localizedMessage ?: "Failed to update tap."
            }
        }
    }

    fun clearTapsHistory(isViewTab: Boolean) {
        viewModelScope.launch {
            repository.clearTapsOrViews(isViewTab).onSuccess {
                val label = if (isViewTab) "Viewed history cleared." else "Taps history cleared."
                showNotification("History Cleared", label)
            }.onFailure {
                _actionError.value = it.localizedMessage ?: "Failed to clear history."
            }
        }
    }

    fun hideProfile(targetUid: String) {
        if (targetUid.isBlank() || targetUid == currentUserId) return
        val existingHidden = (userSettingsState.value as? UiState.Success)?.data?.hiddenUserIds ?: emptyList()
        val updated = (existingHidden + targetUid).distinct()
        _optimisticUnblockedIds.value = _optimisticUnblockedIds.value - targetUid
        _optimisticBlockedIds.value = _optimisticBlockedIds.value + targetUid
        viewModelScope.launch {
            repository.blockUser(targetUid, updated).onSuccess {
                showNotification("User Blocked", "User has been added to your block list.")
            }.onFailure {
                _optimisticBlockedIds.value = _optimisticBlockedIds.value - targetUid
                _actionError.value = it.localizedMessage ?: "Failed to block user."
            }
        }
        if (_selectedProfileId.value == targetUid) {
            _selectedProfileId.value = null
        }
        if (_activeChatPeerId.value == targetUid) {
            _activeChatPeerId.value = null
        }
    }

    fun unblockProfile(targetUid: String) {
        if (targetUid.isBlank() || targetUid == currentUserId) return
        val existingHidden = (userSettingsState.value as? UiState.Success)?.data?.hiddenUserIds ?: emptyList()
        val updated = existingHidden.filterNot { it == targetUid }
        _optimisticBlockedIds.value = _optimisticBlockedIds.value - targetUid
        _optimisticUnblockedIds.value = _optimisticUnblockedIds.value + targetUid
        viewModelScope.launch {
            repository.unblockUser(targetUid, updated).onSuccess {
                missingProfileUids.remove(targetUid)
                // Hydrate fresh profile immediately so the unblocked user shows up in Nearby & Search right away
                try {
                    val fresh = repository.fetchProfileById(targetUid, forceServer = true)
                    if (fresh != null) {
                        _hydratedProfilesMap.value = _hydratedProfilesMap.value + (targetUid to fresh)
                    }
                } catch (_: Exception) {}
                _nearbyRefreshTimestampMs.value = System.currentTimeMillis()
                fetchNearbyStubs(isManualRefresh = false, resetTargetCount = false)
                showNotification("User Unblocked", "User has been removed from your block list.")
            }.onFailure {
                _optimisticUnblockedIds.value = _optimisticUnblockedIds.value - targetUid
                _actionError.value = it.localizedMessage ?: "Failed to unblock user."
            }
        }
    }

    fun submitUserReport(
        reportedProfile: DiscoveryProfile,
        reason: ReportReason,
        optionalDescription: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val targetUid = reportedProfile.userId
        if (targetUid.isBlank() || targetUid == currentUserId) {
            onComplete(false, "You cannot report yourself.")
            return
        }
        if (_isSubmittingReport.value) return
        if (targetUid in recentReportedUids) {
            onComplete(false, "You already submitted a report for this user.")
            return
        }
        _isSubmittingReport.value = true
        viewModelScope.launch {
            repository.submitReport(reportedProfile, reason, optionalDescription)
                .onSuccess { reportId ->
                    recentReportedUids.add(targetUid)
                    _isSubmittingReport.value = false
                    showNotification("Report Submitted", "Thank you. Our moderation team will review this report.")
                    viewModelScope.launch {
                        com.neel.UpQueer.auth.VercelOtpService.sendReportAlert(
                            reportId = reportId,
                            reportedUserId = reportedProfile.userId,
                            reportedDisplayName = reportedProfile.displayName,
                            reportedUserTag = reportedProfile.userIdTag,
                            reportReason = reason.label,
                            optionalDescription = optionalDescription
                        )
                    }
                    onComplete(true, null)
                }
                .onFailure { err ->
                    _isSubmittingReport.value = false
                    onComplete(false, err.localizedMessage ?: "Failed to submit report. Please try again.")
                }
        }
    }

    fun moderateReport(
        reportId: String,
        status: String,
        adminAction: String,
        adminNotes: String,
        reportedUserId: String?,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isAdmin.value) {
            onComplete(false)
            return
        }
        viewModelScope.launch {
            repository.updateReportModeration(reportId, status, adminAction, adminNotes, reportedUserId)
                .onSuccess {
                    showNotification("Report Updated", "Status set to $status ($adminAction).")
                    onComplete(true)
                }
                .onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Failed to update report."
                    onComplete(false)
                }
        }
    }

    fun updateShowDistance(showDistance: Boolean) {
        viewModelScope.launch {
            repository.updateShowDistance(showDistance)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to update distance visibility." }
        }
    }

    fun updateProfileAvatar(avatarBase64: String) {
        viewModelScope.launch {
            repository.updateAvatarBase64(avatarBase64)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to update profile photo." }
        }
    }

    fun saveQuickGallery(images: List<String>) {
        viewModelScope.launch {
            repository.saveQuickGallery(images)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to save quick gallery." }
        }
    }

    fun deleteMessageForEveryone(recipientUid: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessageForEveryone(recipientUid, messageId)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to delete message." }
        }
    }

    fun sendTextMessage(recipientUid: String, text: String) {
        viewModelScope.launch {
            repository.sendMessage(recipientUid = recipientUid, msgType = "text", text = text)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to send message." }
        }
    }

    fun sendPhotoMessage(recipientUid: String, imageBase64: String) {
        viewModelScope.launch {
            repository.sendMessage(
                recipientUid = recipientUid,
                msgType = "photo",
                text = "Photo",
                imageData = imageBase64
            ).onFailure { _actionError.value = it.localizedMessage ?: "Failed to send photo." }
        }
    }

    fun sendLocationMessage(recipientUid: String, peerDistanceFormatted: String) {
        val loc = _myLocation.value
        val detail = if (loc != null) {
            String.format(java.util.Locale.US, "GPS: %.4f, %.4f (%s)", loc.latitude, loc.longitude, peerDistanceFormatted)
        } else {
            "Approximate distance: $peerDistanceFormatted"
        }
        viewModelScope.launch {
            repository.sendMessage(
                recipientUid = recipientUid,
                msgType = "location",
                text = "Location Shared",
                locationDetail = detail
            ).onFailure { _actionError.value = it.localizedMessage ?: "Failed to share location." }
        }
    }

    fun updateUnitSystem(unit: UnitSystem) {
        viewModelScope.launch {
            repository.updateSettings(unitSystem = unit)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to update unit system." }
        }
    }

    fun updateThemeMode(theme: ThemeMode) {
        viewModelScope.launch {
            if (theme != ThemeMode.BW) {
                repository.clearBwThemeUnlock()
            }
            repository.updateSettings(themeMode = theme)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to update theme." }
        }
    }

    fun unlockBwThemeAndApply() {
        viewModelScope.launch {
            repository.unlockBwThemeFor7Days()
            repository.updateSettings(themeMode = ThemeMode.BW)
                .onSuccess {
                    showNotification(
                        "B&W Theme Unlocked",
                        "Premium Monochrome B&W theme is active for 7 days."
                    )
                }
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to activate B&W theme." }
        }
    }

    // --- Secret Space PIN & Vault ---

    fun unlockSecretSpace(enteredPin: String): String? {
        if (!enteredPin.matches(Regex("^[0-9]{4}$"))) {
            return "Please enter a 4-digit numeric PIN."
        }
        val existingPin = (userSettingsState.value as? UiState.Success)?.data?.secretPin
        if (existingPin.isNullOrBlank()) {
            viewModelScope.launch {
                repository.updateSettings(secretPin = enteredPin)
                    .onFailure { _actionError.value = it.localizedMessage ?: "Failed to save PIN." }
                    .onSuccess {
                        showNotification("Secret Vault PIN Set", "Your 4-digit PIN is now active.")
                    }
            }
            _isSecretUnlocked.value = true
            startSecretAutoLockCountdown()
            return null
        }
        return if (enteredPin == existingPin) {
            _isSecretUnlocked.value = true
            startSecretAutoLockCountdown()
            null
        } else {
            "Incorrect PIN. Try again."
        }
    }

    fun lockSecretSpace() {
        secretLockTimerJob?.cancel()
        secretLockTimerJob = null
        _isSecretUnlocked.value = false
        _secretSecondsLeft.value = 60
    }

    fun uploadSecretPhoto(imageBase64: String) {
        viewModelScope.launch {
            repository.addSecretPhoto(imageBase64)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to store private photo." }
                .onSuccess {
                    if (_isSecretUnlocked.value) startSecretAutoLockCountdown()
                }
        }
    }

    fun deleteSecretPhoto(photoId: String) {
        viewModelScope.launch {
            repository.deleteSecretPhoto(photoId)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to delete photo." }
        }
    }

    // --- Firebase Email Verification Actions ---

    fun prepareEmailVerification(defaultEmail: String) {
        val current = _emailVerificationState.value
        val settings = (userSettingsState.value as? UiState.Success)?.data
        val resolvedEmail = settings?.verifiedEmail?.takeIf { it.isNotBlank() }
            ?: defaultEmail.trim()
        _emailVerificationState.value = current.copy(
            targetEmail = resolvedEmail,
            errorMessage = null,
            successMessage = null
        )
    }

    fun sendOrSyncEmailVerification(onVerified: () -> Unit = {}) {
        val current = _emailVerificationState.value
        if (current.cooldownSeconds > 0 || current.isBusy) return

        viewModelScope.launch {
            _emailVerificationState.value = current.copy(
                isBusy = true,
                errorMessage = null,
                successMessage = null
            )
            repository.sendOrSyncEmailVerification()
                .onSuccess { verifiedNow ->
                    if (verifiedNow) {
                        _emailVerificationState.value = _emailVerificationState.value.copy(
                            isBusy = false,
                            verificationSent = false,
                            errorMessage = null,
                            successMessage = "Email verified via Google / Firebase!"
                        )
                        showNotification("Email Verified", "Your QueerUp verified badge is now active.")
                        onVerified()
                    } else {
                        _emailVerificationState.value = _emailVerificationState.value.copy(
                            isBusy = false,
                            verificationSent = true,
                            errorMessage = null,
                            successMessage = "Verification email sent to ${_emailVerificationState.value.targetEmail}. Open the link, then tap Check Status."
                        )
                        startVerificationCooldown(45)
                    }
                }
                .onFailure { err ->
                    _emailVerificationState.value = _emailVerificationState.value.copy(
                        isBusy = false,
                        errorMessage = err.localizedMessage ?: "Failed to verify email.",
                        successMessage = null
                    )
                }
        }
    }

    fun checkEmailVerificationStatus(onVerified: () -> Unit = {}) {
        if (_emailVerificationState.value.isBusy) return
        viewModelScope.launch {
            _emailVerificationState.value = _emailVerificationState.value.copy(
                isBusy = true,
                errorMessage = null,
                successMessage = null
            )
            repository.checkEmailVerificationStatus()
                .onSuccess { verified ->
                    if (verified) {
                        _emailVerificationState.value = _emailVerificationState.value.copy(
                            isBusy = false,
                            errorMessage = null,
                            successMessage = "Email verified successfully!"
                        )
                        showNotification("Email Verified", "Your QueerUp verified badge is now active.")
                        onVerified()
                    } else {
                        _emailVerificationState.value = _emailVerificationState.value.copy(
                            isBusy = false,
                            errorMessage = "Not verified yet. Open the verification link in your inbox, then tap Check Status.",
                            successMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _emailVerificationState.value = _emailVerificationState.value.copy(
                        isBusy = false,
                        errorMessage = err.localizedMessage ?: "Could not check verification status.",
                        successMessage = null
                    )
                }
        }
    }

    private fun startVerificationCooldown(seconds: Int = 45) {
        verificationCooldownJob?.cancel()
        _emailVerificationState.value = _emailVerificationState.value.copy(cooldownSeconds = seconds)
        verificationCooldownJob = viewModelScope.launch {
            for (sec in (seconds - 1) downTo 0) {
                delay(1000L)
                _emailVerificationState.value = _emailVerificationState.value.copy(cooldownSeconds = sec)
            }
        }
    }

    fun scheduleAccountDeletion(onScheduled: (String) -> Unit) {
        if (_isDeletingAccount.value) return
        _isDeletingAccount.value = true
        viewModelScope.launch {
            repository.scheduleAccountDeletion()
                .onSuccess { scheduledMs ->
                    _isDeletingAccount.value = false
                    val fmt = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
                    onScheduled(fmt.format(java.util.Date(scheduledMs)))
                }
                .onFailure { err ->
                    _isDeletingAccount.value = false
                    _actionError.value = err.localizedMessage ?: "Failed to schedule account deletion."
                }
        }
    }

    fun reactivateAccount() {
        viewModelScope.launch {
            repository.reactivateAccount()
                .onSuccess {
                    showNotification(
                        "Account Reactivated",
                        "Welcome back! Your scheduled account deletion has been cancelled."
                    )
                }
        }
    }

    fun deleteMyAccount(onDeleted: () -> Unit) {
        if (_isDeletingAccount.value) return
        _isDeletingAccount.value = true
        viewModelScope.launch {
            repository.deleteMyAccount()
                .onSuccess {
                    _isDeletingAccount.value = false
                    onDeleted()
                }
                .onFailure { err ->
                    _isDeletingAccount.value = false
                    _actionError.value = err.localizedMessage ?: "Failed to delete account."
                }
        }
    }

    private fun startSecretAutoLockCountdown() {
        secretLockTimerJob?.cancel()
        _secretSecondsLeft.value = 60
        secretLockTimerJob = viewModelScope.launch {
            for (sec in 59 downTo 0) {
                delay(1000L)
                _secretSecondsLeft.value = sec
            }
            lockSecretSpace()
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(
        label: String,
        started: SharingStarted = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS)
    ): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error in $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load data"))
            }
            .stateIn(
                scope = viewModelScope,
                started = started,
                initialValue = UiState.Loading
            )

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private companion object {
        const val TAG = "QueerUpVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val NEARBY_PAGE_SIZE = 20
    }
}
