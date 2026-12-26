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
import com.neel.UpQueer.data.getChatRoomId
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

    private val _nearbyRefreshTrigger = MutableStateFlow(0L)
    private val _isRefreshingNearby = MutableStateFlow(false)
    val isRefreshingNearby: StateFlow<Boolean> = _isRefreshingNearby.asStateFlow()

    val allProfilesState: StateFlow<UiState<List<DiscoveryProfile>>> =
        _nearbyRefreshTrigger.flatMapLatest {
            repository.observeDiscoverableProfiles()
        }.toUiStateFlow("observeDiscoverableProfiles")

    val userSettingsState: StateFlow<UiState<UserAccountSettings?>> =
        repository.observeUserSettings(currentUserId)
            .toUiStateFlow("observeUserSettings")

    val bwUnlockedUntilMs: StateFlow<Long> =
        repository.observeBwUnlockedUntilMs()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), -1L)

    val sentTapsState: StateFlow<UiState<List<TapRecord>>> =
        repository.observeSentTaps(currentUserId)
            .toUiStateFlow("observeSentTaps")

    val incomingTapsState: StateFlow<UiState<List<TapRecord>>> =
        repository.observeIncomingTaps(currentUserId)
            .toUiStateFlow("observeIncomingTaps")

    val chatRoomsState: StateFlow<UiState<List<ChatRoom>>> =
        repository.observeChatRooms(currentUserId)
            .toUiStateFlow("observeChatRooms")

    val secretPhotosState: StateFlow<UiState<List<SecretPhoto>>> =
        repository.observeSecretPhotos(currentUserId)
            .toUiStateFlow("observeSecretPhotos")

    // --- Active Chat Stream ---

    private val _activeChatPeerId = MutableStateFlow<String?>(null)
    val activeChatPeerId: StateFlow<String?> = _activeChatPeerId.asStateFlow()

    val activeChatMessages: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatPeerId.flatMapLatest { peerId ->
            if (peerId.isNullOrBlank()) {
                flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
            } else {
                val chatId = getChatRoomId(currentUserId, peerId)
                repository.observeChatMessages(chatId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { msgs ->
                        val unreadIds = msgs.filter {
                            it.senderUid != currentUserId && it.readAt == null && it.id.isNotBlank()
                        }.map { it.id }
                        if (unreadIds.isNotEmpty()) {
                            viewModelScope.launch {
                                repository.markMessagesRead(chatId, unreadIds)
                            }
                        }
                        if (msgs.size > 100) {
                            val toDelete = msgs.take(msgs.size - 100)
                            viewModelScope.launch {
                                toDelete.forEach { oldMsg ->
                                    if (oldMsg.id.isNotBlank()) {
                                        repository.hardDeleteMessage(chatId, oldMsg.id)
                                    }
                                }
                            }
                        }
                        UiState.Success(msgs.takeLast(100))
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

    init {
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
                            showNotification(
                                "New Report Received",
                                "$reportedName reported: ${addedPending.reportReason}"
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
                                showNotification("Profile Viewed", "You viewed by $viewerName ($viewerId)")
                            } else {
                                showNotification("New Tap Received", "${tap.fromName} sent you a Tap ♥")
                            }
                        }
                    }
                }
            }
        }

        // Real-time incoming message toast alerts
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
                            val lastReadTs = if (peerUid != null) {
                                repository.getReadChatTimestamp(currentUserId, peerUid)
                            } else 0L
                            val lastNotifiedTs = repository.getNotifiedChatTimestamp(currentUserId, updatedRoom.id)
                            if (
                                peerUid != null &&
                                _activeChatPeerId.value != peerUid &&
                                roomTs > lastReadTs &&
                                roomTs > lastNotifiedTs
                            ) {
                                val peerName = (allProfilesState.value as? UiState.Success)
                                    ?.data?.firstOrNull { it.userId == peerUid }?.displayName ?: "Member"
                                val body = when {
                                    updatedRoom.lastMessage.startsWith("CALL_INVITE|") -> "📹 Incoming Video Call"
                                    updatedRoom.lastMessage.startsWith("CALL_") -> null
                                    else -> updatedRoom.lastMessage
                                }
                                if (body != null) {
                                    repository.saveNotifiedChatTimestamp(currentUserId, updatedRoom.id, roomTs)
                                    showNotification("Message from $peerName", body)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Derived Filtered Nearby Profiles ---

    data class NearbyItem(
        val profile: DiscoveryProfile,
        val distanceMeters: Int,
        val tapped: Boolean
    )

    val filteredNearbyProfiles: StateFlow<UiState<List<NearbyItem>>> = combine(
        allProfilesState,
        userSettingsState,
        sentTapsState,
        _searchQuery,
        _onlineOnly,
        _ageFilter,
        _distanceFilter,
        _myLocation
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val profilesState = values[0] as UiState<List<DiscoveryProfile>>
        @Suppress("UNCHECKED_CAST")
        val settingsState = values[1] as UiState<UserAccountSettings?>
        @Suppress("UNCHECKED_CAST")
        val tapsState = values[2] as UiState<List<TapRecord>>
        val query = (values[3] as String).trim().lowercase()
        val onlyOnline = values[4] as Boolean
        val ageF = values[5] as AgeFilter
        val distF = values[6] as DistanceFilter
        val loc = values[7] as LocationCoords?

        when (profilesState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(profilesState.message)
            is UiState.Success -> {
                val hiddenIds = (settingsState as? UiState.Success)?.data?.hiddenUserIds?.toSet() ?: emptySet()
                val tappedUids = (tapsState as? UiState.Success)?.data
                    ?.filter { !it.fromName.endsWith("|VIEW") }
                    ?.map { it.toUid }
                    ?.toSet() ?: emptySet()

                val nowMs = System.currentTimeMillis()
                val twelveHoursMs = 12L * 60L * 60L * 1000L

                val filtered = profilesState.data
                    .filter { p ->
                        val lastSeenMs = p.updatedAt?.toDate()?.time
                            ?: p.createdAt?.toDate()?.time
                            ?: 0L
                        val isWithin12Hours = p.online || (lastSeenMs > 0L && (nowMs - lastSeenMs) <= twelveHoursMs)
                        p.userId != currentUserId &&
                            p.userId !in hiddenIds &&
                            p.moderationStatus !in listOf("suspended", "banned") &&
                            isWithin12Hours
                    }
                    .map { profile ->
                        val dist = computeDistanceMeters(loc, profile.latitude, profile.longitude)
                        NearbyItem(
                            profile = profile,
                            distanceMeters = dist,
                            tapped = profile.userId in tappedUids
                        )
                    }
                    .filter { item ->
                        val p = item.profile
                        val matchesOnline = !onlyOnline || p.online
                        val matchesQuery = query.isEmpty() ||
                            p.displayName.lowercase().contains(query) ||
                            p.userIdTag.lowercase().contains(query) ||
                            p.lookingFor.lowercase().contains(query)
                        val age = p.age.toInt()
                        val matchesAge = when (ageF) {
                            AgeFilter.ALL -> true
                            AgeFilter.RANGE_18_25 -> age in 18..25
                            AgeFilter.RANGE_26_30 -> age in 26..30
                            AgeFilter.RANGE_31_PLUS -> age >= 31
                        }
                        val maxM = distF.maxMeters
                        val matchesDist = maxM == null || item.distanceMeters <= maxM
                        matchesOnline && matchesQuery && matchesAge && matchesDist
                    }
                    .sortedWith(
                        compareBy<NearbyItem> { item ->
                            val p = item.profile
                            if (loc != null && p.latitude != null && p.longitude != null) {
                                item.distanceMeters
                            } else {
                                Int.MAX_VALUE
                            }
                        }
                            .thenByDescending { it.profile.online }
                            .thenByDescending { it.profile.updatedAt?.toDate()?.time ?: 0L }
                    )

                UiState.Success(filtered)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    // --- UI Actions ---

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun toggleOnlineOnly() {
        _onlineOnly.value = !_onlineOnly.value
    }

    fun setAgeFilter(filter: AgeFilter) {
        _ageFilter.value = filter
    }

    fun setDistanceFilter(filter: DistanceFilter) {
        _distanceFilter.value = filter
    }

    fun resetFilters() {
        _searchQuery.value = ""
        _onlineOnly.value = false
        _ageFilter.value = AgeFilter.ALL
        _distanceFilter.value = DistanceFilter.ALL
    }

    fun refreshNearby() {
        if (_isRefreshingNearby.value) return
        _isRefreshingNearby.value = true
        _nearbyRefreshTrigger.value = System.currentTimeMillis()
        viewModelScope.launch {
            delay(700L)
            _isRefreshingNearby.value = false
        }
    }

    fun selectProfile(userId: String?) {
        _selectedProfileId.value = userId
        if (!userId.isNullOrBlank() && userId != currentUserId) {
            val myName = (myProfileState.value as? UiState.Success)?.data?.displayName ?: "Member"
            viewModelScope.launch {
                repository.recordProfileView(userId, myName)
            }
        }
    }

    fun openChatWith(peerUid: String?) {
        _activeChatPeerId.value = peerUid
    }

    fun dismissNotification() {
        _notification.value = null
    }

    fun clearError() {
        _actionError.value = null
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
                discoverable = discoverable,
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
        viewModelScope.launch {
            repository.blockUser(targetUid, updated).onSuccess {
                showNotification("User Blocked", "User has been added to your block list.")
            }.onFailure {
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
        val existingHidden = (userSettingsState.value as? UiState.Success)?.data?.hiddenUserIds ?: emptyList()
        if (targetUid !in existingHidden) return
        val updated = existingHidden.filterNot { it == targetUid }
        viewModelScope.launch {
            repository.unblockUser(targetUid, updated).onSuccess {
                showNotification("User Unblocked", "User has been removed from your block list.")
            }.onFailure {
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
            val (isSafe, reason) = com.neel.UpQueer.auth.VercelOtpService.checkProfileAvatar(avatarBase64)
            if (!isSafe) {
                _actionError.value = reason ?: "Nude or explicit photos are not allowed. Please upload another photo."
                return@launch
            }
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

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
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
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private companion object {
        const val TAG = "QueerUpVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
