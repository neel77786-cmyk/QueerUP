@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package com.neel.UpQueer.ui.screens

import com.neel.UpQueer.R
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.neel.UpQueer.auth.findActivity
import com.neel.UpQueer.data.ChatMessage
import com.neel.UpQueer.data.DiscoveryProfile
import com.neel.UpQueer.data.LocationCoords
import com.neel.UpQueer.data.UiState
import com.neel.UpQueer.data.UnitSystem
import com.neel.UpQueer.data.computeDistanceMeters
import com.neel.UpQueer.data.formatDistance
import com.neel.UpQueer.ui.components.ProfileAvatar
import com.neel.UpQueer.util.ImageUtils
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ChatScreen(
    peerProfile: DiscoveryProfile?,
    peerUid: String,
    currentUserId: String,
    messagesState: UiState<List<ChatMessage>>,
    myLocation: LocationCoords?,
    unitSystem: UnitSystem,
    onBack: () -> Unit,
    onViewProfile: () -> Unit,
    onSendText: (String) -> Unit,
    onSendPhotoBase64: (String) -> Unit,
    onSendLocation: (String) -> Unit,
    onSendFromSecretSpace: () -> Unit = {},
    quickGalleryImages: List<String> = emptyList(),
    onSaveQuickGallery: (List<String>) -> Unit = {},
    onDeleteMessageForEveryone: (String) -> Unit = {},
    secretPhotos: List<com.neel.UpQueer.data.SecretPhoto> = emptyList(),
    onStartVideoCall: (String, Boolean) -> Unit = { _, _ -> },
    isBlocked: Boolean = false,
    onBlockUser: () -> Unit = {},
    hasMoreOlderMessages: Boolean = false,
    isLoadingOlderMessages: Boolean = false,
    onLoadOlderMessages: () -> Unit = {},
    serverTimer10sWindowStartMs: Long = 0L,
    serverTimer10sFreeUsed: Int = 0,
    serverTimer10sRewardCredits: Int = 0,
    onSyncTimer10sQuota: (windowStartMs: Long, freeUsed: Int, rewardCredits: Int) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var messageInput by remember { mutableStateOf("") }
    var previewImageBase64 by remember { mutableStateOf<String?>(null) }
    var previewMessageId by remember { mutableStateOf<String?>(null) }
    var previewIsTimer10s by remember { mutableStateOf(false) }
    var isTenSecTimerOn by remember { mutableStateOf(false) }
    val timer10sPrefs = remember {
        context.applicationContext.getSharedPreferences("queerup_timer10s_quota_v1", android.content.Context.MODE_PRIVATE)
    }
    var timer10sFreeUsed by remember {
        val now = System.currentTimeMillis()
        val windowStart = timer10sPrefs.getLong("window_start_ms", 0L)
        if (windowStart == 0L || (now - windowStart) >= 24L * 60L * 60L * 1000L) {
            // Check legacy per-user prefs once so existing usage in the current 24h window is preserved
            val legacyPrefs = context.applicationContext.getSharedPreferences("queerup_timer10s_quota_$currentUserId", android.content.Context.MODE_PRIVATE)
            val legacyStart = legacyPrefs.getLong("window_start_ms", 0L)
            if (legacyStart > 0L && (now - legacyStart) < 24L * 60L * 60L * 1000L) {
                val legacyUsed = legacyPrefs.getInt("free_used", 0).coerceIn(0, 5)
                timer10sPrefs.edit().putLong("window_start_ms", legacyStart).putInt("free_used", legacyUsed).apply()
                androidx.compose.runtime.mutableIntStateOf(legacyUsed)
            } else {
                timer10sPrefs.edit().putLong("window_start_ms", now).putInt("free_used", 0).apply()
                androidx.compose.runtime.mutableIntStateOf(0)
            }
        } else {
            androidx.compose.runtime.mutableIntStateOf(timer10sPrefs.getInt("free_used", 0).coerceIn(0, 5))
        }
    }
    var timer10sRewardCredits by remember {
        val legacyPrefs = context.applicationContext.getSharedPreferences("queerup_timer10s_quota_$currentUserId", android.content.Context.MODE_PRIVATE)
        val mergedCredits = maxOf(
            timer10sPrefs.getInt("reward_credits", 0),
            legacyPrefs.getInt("reward_credits", 0)
        ).coerceAtLeast(0)
        if (mergedCredits != timer10sPrefs.getInt("reward_credits", 0)) {
            timer10sPrefs.edit().putInt("reward_credits", mergedCredits).apply()
        }
        androidx.compose.runtime.mutableIntStateOf(mergedCredits)
    }
    var showTimer10sRewardDialog by remember { mutableStateOf(false) }
    var isLoadingTimer10sAd by remember { mutableStateOf(false) }
    var timer10sAdError by remember { mutableStateOf<String?>(null) }

    val syncTimer10sWindow: () -> Unit = {
        val now = System.currentTimeMillis()
        val windowStart = timer10sPrefs.getLong("window_start_ms", 0L)
        if (windowStart == 0L || (now - windowStart) >= 24L * 60L * 60L * 1000L) {
            timer10sFreeUsed = 0
            timer10sPrefs.edit().putLong("window_start_ms", now).putInt("free_used", 0).apply()
            onSyncTimer10sQuota(now, 0, timer10sRewardCredits)
        }
    }
    LaunchedEffect(serverTimer10sWindowStartMs, serverTimer10sFreeUsed, serverTimer10sRewardCredits) {
        val now = System.currentTimeMillis()
        val dayMs = 24L * 60L * 60L * 1000L
        if (serverTimer10sWindowStartMs > 0L && (now - serverTimer10sWindowStartMs) < dayMs) {
            val localStart = timer10sPrefs.getLong("window_start_ms", 0L)
            val localUsed = timer10sFreeUsed
            val serverUsed = serverTimer10sFreeUsed.coerceIn(0, 5)
            // Keep the stricter (higher) usage within the active 24h window so clearing app data cannot reset free sends
            val effectiveStart = if (localStart > 0L && (now - localStart) < dayMs) {
                minOf(localStart, serverTimer10sWindowStartMs)
            } else {
                serverTimer10sWindowStartMs
            }
            val effectiveUsed = maxOf(localUsed, serverUsed)
            val effectiveCredits = if (timer10sRewardCredits == 0 && serverTimer10sRewardCredits > 0) {
                serverTimer10sRewardCredits
            } else {
                timer10sRewardCredits
            }
            timer10sFreeUsed = effectiveUsed
            timer10sRewardCredits = effectiveCredits
            timer10sPrefs.edit()
                .putLong("window_start_ms", effectiveStart)
                .putInt("free_used", effectiveUsed)
                .putInt("reward_credits", effectiveCredits)
                .apply()
        }
    }
    val remainingTimer10sCount = (5 - timer10sFreeUsed).coerceAtLeast(0) + timer10sRewardCredits
    val consumeOneTimer10sCredit: () -> Boolean = {
        syncTimer10sWindow()
        val windowStart = timer10sPrefs.getLong("window_start_ms", System.currentTimeMillis())
        when {
            timer10sFreeUsed < 5 -> {
                timer10sFreeUsed += 1
                timer10sPrefs.edit().putInt("free_used", timer10sFreeUsed).apply()
                onSyncTimer10sQuota(windowStart, timer10sFreeUsed, timer10sRewardCredits)
                true
            }
            timer10sRewardCredits > 0 -> {
                timer10sRewardCredits -= 1
                timer10sPrefs.edit().putInt("reward_credits", timer10sRewardCredits).apply()
                onSyncTimer10sQuota(windowStart, timer10sFreeUsed, timer10sRewardCredits)
                true
            }
            else -> false
        }
    }
    var viewingAlbumPhotos by remember { mutableStateOf<List<String>?>(null) }

    var localPeerProfile by remember(peerUid, peerProfile) { mutableStateOf(peerProfile) }

    LaunchedEffect(peerUid, peerProfile) {
        if (peerProfile != null && peerProfile.displayName.isNotBlank()) {
            localPeerProfile = peerProfile
        } else if (peerUid.isNotBlank()) {
            val db = com.google.firebase.firestore.FirebaseFirestore.getInstance(
                context.getString(R.string.firestore_database_id)
            )
            db.collection("profiles").document(peerUid).get()
                .addOnSuccessListener { snap ->
                    snap.toObject(DiscoveryProfile::class.java)?.let { loaded ->
                        if (loaded.displayName.isNotBlank()) {
                            localPeerProfile = loaded
                        }
                    }
                }
        }
    }

    val effectivePeerProfile = localPeerProfile ?: peerProfile

    // Block screenshots & screen recording across the entire ChatScreen (all sent photos & albums)
    androidx.compose.runtime.DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    LaunchedEffect(currentUserId) {
        com.neel.UpQueer.ads.InterstitialAdHelper.preloadIfEligible(context, currentUserId)
    }
    val selectedQuickImages = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var showLocationDurationDialog by remember { mutableStateOf(false) }
    var showSecretAlbumPicker by remember { mutableStateOf(false) }
    var showAttachPanel by remember { mutableStateOf(false) }
    var messageToDelete by remember { mutableStateOf<ChatMessage?>(null) }
    var replyingToMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var activeCallId by remember { mutableStateOf<String?>(null) }
    var incomingCallId by remember { mutableStateOf<String?>(null) }
    var isOutgoingCall by remember { mutableStateOf(false) }
    var isCallConnected by remember { mutableStateOf(false) }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = (results[Manifest.permission.CAMERA] == true) &&
            (results[Manifest.permission.RECORD_AUDIO] == true)
        if (granted && effectivePeerProfile != null) {
            showAttachPanel = false
            val newCallId = "${currentUserId}_${System.currentTimeMillis()}"
            onSendText("CALL_INVITE|$newCallId|${effectivePeerProfile.displayName.ifBlank { "Member" }}|${System.currentTimeMillis()}")
            onStartVideoCall(newCallId, true)
        }
    }
    var isMicMuted by remember { mutableStateOf(false) }
    var isCameraOff by remember { mutableStateOf(false) }
    val dismissedCallIds = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    val deletedPrefs = remember(currentUserId) {
        context.getSharedPreferences("queerup_deleted_for_me_$currentUserId", android.content.Context.MODE_PRIVATE)
    }
    val deletedForMeIds = remember(currentUserId) {
        androidx.compose.runtime.mutableStateListOf<String>().apply {
            val saved = deletedPrefs.getStringSet("ids", emptySet()) ?: emptySet()
            addAll(saved)
        }
    }
    val quickGalleryPrefs = remember {
        context.getSharedPreferences("queerup_quick_gallery", android.content.Context.MODE_PRIVATE)
    }
    val quickGallery = remember {
        androidx.compose.runtime.mutableStateListOf<String>().apply {
            if (quickGalleryImages.isNotEmpty()) {
                addAll(quickGalleryImages.take(12))
            } else {
                val saved = quickGalleryPrefs.getString("images_json", null)
                if (!saved.isNullOrBlank()) {
                    try {
                        val arr = org.json.JSONArray(saved)
                        for (i in 0 until minOf(arr.length(), 12)) {
                            add(arr.getString(i))
                        }
                    } catch (_: Exception) {}
                }
            }
        }
    }
    LaunchedEffect(quickGalleryImages) {
        if (quickGalleryImages.isNotEmpty() && quickGallery.toList() != quickGalleryImages) {
            quickGallery.clear()
            quickGallery.addAll(quickGalleryImages.take(12))
            quickGalleryPrefs.edit()
                .putString("images_json", org.json.JSONArray(quickGallery).toString())
                .apply()
        }
    }
    val listState = rememberLazyListState()

    val quickGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && quickGallery.size < 12) {
            scope.launch {
                val encoded = ImageUtils.encodeUriToBase64Jpeg(
                    context = context,
                    uri = uri,
                    maxDimension = 720,
                    quality = 80,
                    maxBase64Length = 100_000
                )
                if (encoded != null && quickGallery.size < 12) {
                    quickGallery.add(encoded)
                    quickGalleryPrefs.edit()
                        .putString("images_json", org.json.JSONArray(quickGallery).toString())
                        .apply()
                    onSaveQuickGallery(quickGallery.toList())
                }
            }
        }
    }

    val distanceLabel = peerProfile?.let {
        if (it.showDistance) {
            formatDistance(computeDistanceMeters(myLocation, it.latitude, it.longitude), unitSystem)
        } else {
            "Distance hidden"
        }
    } ?: "Nearby"

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = ImageUtils.encodeUriToBase64Jpeg(
                    context = context,
                    uri = uri,
                    maxDimension = 720,
                    quality = 78,
                    maxBase64Length = 140_000
                )
                if (encoded != null) {
                    onSendPhotoBase64(encoded)
                }
            }
        }
    }

    val chatCachePrefs = remember(currentUserId, peerUid) {
        context.getSharedPreferences("queerup_chat_cache_${currentUserId}_$peerUid", android.content.Context.MODE_PRIVATE)
    }
    val cachedMessages = remember(currentUserId, peerUid) {
        val list = mutableListOf<ChatMessage>()
        val rawJson = chatCachePrefs.getString("msgs_json", null)
        if (!rawJson.isNullOrBlank()) {
            try {
                val arr = org.json.JSONArray(rawJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val sec = obj.optLong("sec", 0L)
                    list.add(
                        ChatMessage(
                            id = obj.optString("id", ""),
                            senderUid = obj.optString("senderUid", ""),
                            recipientUid = obj.optString("recipientUid", ""),
                            msgType = obj.optString("msgType", "text"),
                            text = obj.optString("text", ""),
                            locationDetail = obj.optString("locationDetail", "").ifBlank { null },
                            createdAt = if (sec > 0L) com.google.firebase.Timestamp(sec, 0) else null
                        )
                    )
                }
            } catch (_: Exception) {}
        }
        list
    }
    val allRawMessages = ((messagesState as? UiState.Success)?.data ?: cachedMessages)
        .filter { it.id !in deletedForMeIds }
    val messageList = remember(allRawMessages) {
        allRawMessages.filterNot { it.imageData?.startsWith("WEBRTC_") == true }
    }
    LaunchedEffect(messagesState) {
        if (messagesState is UiState.Success) {
            val snapshot = messagesState.data.takeLast(100)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val arr = org.json.JSONArray()
                    snapshot.forEach { m ->
                        if (m.imageData?.startsWith("WEBRTC_") != true) {
                            arr.put(
                                org.json.JSONObject().apply {
                                    put("id", m.id)
                                    put("senderUid", m.senderUid)
                                    put("recipientUid", m.recipientUid)
                                    put("msgType", m.msgType)
                                    put("text", m.text)
                                    put("locationDetail", m.locationDetail ?: "")
                                    put("sec", m.createdAt?.seconds ?: 0L)
                                }
                            )
                        }
                    }
                    chatCachePrefs.edit().putString("msgs_json", arr.toString()).apply()
                } catch (_: Exception) {}
            }
        }
    }
    LaunchedEffect(messageList.size) {
        if (messageList.isNotEmpty()) {
            listState.animateScrollToItem(messageList.lastIndex)
        }
    }

    LaunchedEffect(messageList) {
        val endedIds = messageList.mapNotNull { m ->
            when {
                m.text.startsWith("CALL_REJECT|") -> m.text.substringAfter("CALL_REJECT|")
                m.text.startsWith("CALL_END|") -> m.text.substringAfter("CALL_END|")
                else -> null
            }
        }.toSet()
        val acceptedIds = messageList.mapNotNull { m ->
            if (m.text.startsWith("CALL_ACCEPT|")) m.text.substringAfter("CALL_ACCEPT|") else null
        }.toSet()

        val curActive = activeCallId
        if (curActive != null && curActive in endedIds) {
            activeCallId = null
            incomingCallId = null
            isCallConnected = false
            isOutgoingCall = false
        } else if (curActive != null && curActive in acceptedIds) {
            isCallConnected = true
        }

        val curIncoming = incomingCallId
        if (curIncoming != null && curIncoming in endedIds) {
            incomingCallId = null
            isCallConnected = false
        }

        if (activeCallId == null && incomingCallId == null) {
            val latestCallMsg = messageList.lastOrNull { m ->
                if (!m.text.startsWith("CALL_INVITE|")) return@lastOrNull false
                val parts = m.text.split("|")
                val cId = parts.getOrNull(1) ?: return@lastOrNull false
                val ts = parts.getOrNull(3)?.toLongOrNull() ?: m.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                val isRecent = kotlin.math.abs(System.currentTimeMillis() - ts) <= 300_000L
                isRecent && cId !in endedIds && cId !in dismissedCallIds
            }
            if (latestCallMsg != null) {
                val parts = latestCallMsg.text.split("|")
                val cId = parts.getOrNull(1)
                val isMine = latestCallMsg.senderUid.trim().equals(currentUserId.trim(), ignoreCase = true)
                if (cId != null) {
                    if (cId in acceptedIds) {
                        activeCallId = cId
                        isCallConnected = true
                        isOutgoingCall = isMine
                    } else if (!isMine) {
                        incomingCallId = cId
                        isOutgoingCall = false
                    }
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileAvatar(
                            initials = effectivePeerProfile?.initials ?: "QU",
                            gradientIndex = effectivePeerProfile?.gradientIndex?.toInt() ?: 0,
                            avatarBase64 = effectivePeerProfile?.avatarBase64,
                            online = effectivePeerProfile?.online,
                            size = 40.dp,
                            cornerRadius = 12.dp
                        )
                        Column {
                            val headerNameText = effectivePeerProfile?.let { prof ->
                                if (prof.displayName.isNotBlank()) {
                                    if (prof.age > 0) "${prof.displayName}, ${prof.age}" else prof.displayName
                                } else "Member"
                            } ?: "Member"
                            Text(
                                text = headerNameText,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$distanceLabel • ${if (effectivePeerProfile?.online == true) "Online" else "Offline"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    if (effectivePeerProfile != null || peerUid.isNotBlank()) {
                        if (!isBlocked) {
                            IconButton(
                                onClick = {
                                    val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                    val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (hasCam && hasMic) {
                                        val newCallId = "${currentUserId}_${System.currentTimeMillis()}"
                                        onSendText("CALL_INVITE|$newCallId|${effectivePeerProfile?.displayName?.ifBlank { "Member" } ?: "Member"}|${System.currentTimeMillis()}")
                                        onStartVideoCall(newCallId, true)
                                    } else {
                                        callPermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                                    }
                                },
                                modifier = Modifier.testTag("chat_video_call_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = "Video Call",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        TextButton(
                            onClick = onViewProfile,
                            modifier = Modifier.testTag("chat_view_profile_button")
                        ) {
                            Text("Profile")
                        }
                        var showChatMoreMenu by remember { mutableStateOf(false) }
                        Box {
                            IconButton(
                                onClick = { showChatMoreMenu = true },
                                modifier = Modifier.testTag("chat_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Chat options"
                                )
                            }
                            DropdownMenu(
                                expanded = showChatMoreMenu,
                                onDismissRequest = { showChatMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isBlocked) "User Blocked" else "Block User",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Block,
                                            contentDescription = "Block User",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    enabled = !isBlocked,
                                    onClick = {
                                        showChatMoreMenu = false
                                        onBlockUser()
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 4.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                if (isBlocked) {
                    Text(
                        text = "You blocked this user. Unblock in Settings to send messages or start a call.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (replyingToMessage != null) {
                        val replyTarget = replyingToMessage!!
                        val replyPreview = when {
                            replyTarget.imageData?.startsWith("ALBUM_SHARE|") == true -> "📁 Secret Album"
                            replyTarget.msgType == "photo" -> "📷 Photo"
                            replyTarget.msgType == "location" -> "📍 Location"
                            else -> replyTarget.text.take(60)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Replying to",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = replyPreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { replyingToMessage = null },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Cancel reply",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { showAttachPanel = !showAttachPanel },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_attach_plus_button")
                        ) {
                            Icon(
                                imageVector = if (showAttachPanel) Icons.Default.Close else Icons.Default.Add,
                                contentDescription = "Attach",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }

                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { if (it.length <= 1000) messageInput = it },
                        placeholder = { Text("Type a message...") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )

                    FilledIconButton(
                        onClick = {
                            var sentAny = false
                            if (selectedQuickImages.isNotEmpty()) {
                                selectedQuickImages.forEach { img ->
                                    val useTimer = isTenSecTimerOn && consumeOneTimer10sCredit()
                                    val payload = if (useTimer) "TIMER10S:$img" else img
                                    onSendPhotoBase64(payload)
                                    sentAny = true
                                }
                                selectedQuickImages.clear()
                                val leftAfterSend = (5 - timer10sFreeUsed).coerceAtLeast(0) + timer10sRewardCredits
                                if (leftAfterSend <= 0) {
                                    isTenSecTimerOn = false
                                }
                            }
                            val trimmed = messageInput.trim()
                            if (trimmed.isNotEmpty()) {
                                val finalMsg = replyingToMessage?.let { target ->
                                    val quote = when {
                                        target.imageData?.startsWith("ALBUM_SHARE|") == true -> "📁 Secret Album"
                                        target.msgType == "photo" -> "📷 Photo"
                                        target.msgType == "location" -> "📍 Location"
                                        else -> target.text.take(60).replace("\n", " ")
                                    }
                                    "> $quote\n$trimmed"
                                } ?: trimmed
                                messageInput = ""
                                replyingToMessage = null
                                onSendText(finalMsg)
                                sentAny = true
                            }
                            if (sentAny) {
                                com.neel.UpQueer.ads.InterstitialAdHelper.onUserSentChatMessage(
                                    context = context,
                                    userId = currentUserId
                                )
                            }
                        },
                        enabled = messageInput.isNotBlank() || selectedQuickImages.isNotEmpty(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message"
                        )
                    }
                    }

                    if (showAttachPanel) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = false,
                                    onClick = { showLocationDurationDialog = true },
                                    label = { Text("Location") },
                                    leadingIcon = {
                                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { showSecretAlbumPicker = true },
                                    label = { Text("Secret") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                )
                                val callPermissionLauncher = rememberLauncherForActivityResult(
                                    contract = ActivityResultContracts.RequestMultiplePermissions()
                                ) { results ->
                                    val granted = (results[Manifest.permission.CAMERA] == true) &&
                                        (results[Manifest.permission.RECORD_AUDIO] == true)
                                    if (granted) {
                                        showAttachPanel = false
                                        val newCallId = "${currentUserId}_${System.currentTimeMillis()}"
                                        onSendText("CALL_INVITE|$newCallId|${peerProfile?.displayName ?: "Member"}|${System.currentTimeMillis()}")
                                        onStartVideoCall(newCallId, true)
                                    }
                                }

                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                        if (hasCam && hasMic) {
                                            showAttachPanel = false
                                            val newCallId = "${currentUserId}_${System.currentTimeMillis()}"
                                            onSendText("CALL_INVITE|$newCallId|${peerProfile?.displayName ?: "Member"}|${System.currentTimeMillis()}")
                                            onStartVideoCall(newCallId, true)
                                        } else {
                                            callPermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                                        }
                                    },
                                    label = { Text("Video Call") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (selectedQuickImages.isEmpty()) {
                                        "Quick Gallery (${quickGallery.size}/12) — Tap/Hold to select"
                                    } else {
                                        "${selectedQuickImages.size} selected — Press Send"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FilterChip(
                                    selected = isTenSecTimerOn && remainingTimer10sCount > 0,
                                    onClick = {
                                        syncTimer10sWindow()
                                        val left = (5 - timer10sFreeUsed).coerceAtLeast(0) + timer10sRewardCredits
                                        if (left > 0) {
                                            isTenSecTimerOn = !isTenSecTimerOn
                                        } else {
                                            isTenSecTimerOn = false
                                            timer10sAdError = null
                                            showTimer10sRewardDialog = true
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = if (remainingTimer10sCount > 0) {
                                                if (isTenSecTimerOn) "10s Timer: ON ($remainingTimer10sCount)" else "10s Timer: OFF ($remainingTimer10sCount)"
                                            } else {
                                                "🔒 10s Timer (Ad +10)"
                                            },
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                            }

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 170.dp)
                            ) {
                                items(
                                    items = quickGallery,
                                    key = { img -> "${img.length}_${img.take(16)}_${img.takeLast(16)}" },
                                    contentType = { "quick_gallery_thumb" }
                                ) { imgBase64 ->
                                    val thumb = ImageUtils.rememberDecodedImageBitmap(imgBase64, maxDimension = 160)
                                    val isSelected = imgBase64 in selectedQuickImages
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier
                                            .size(64.dp)
                                            .combinedClickable(
                                                onClick = {
                                                    if (isSelected) selectedQuickImages.remove(imgBase64)
                                                    else selectedQuickImages.add(imgBase64)
                                                },
                                                onLongClick = {
                                                    if (!isSelected) selectedQuickImages.add(imgBase64)
                                                }
                                            )
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            if (thumb != null) {
                                                Image(
                                                    bitmap = thumb,
                                                    contentDescription = "Quick send photo",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Surface(
                                                shape = androidx.compose.foundation.shape.CircleShape,
                                                color = Color.Black.copy(alpha = 0.7f),
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(3.dp)
                                                    .size(18.dp)
                                                    .clickable {
                                                        selectedQuickImages.remove(imgBase64)
                                                        quickGallery.remove(imgBase64)
                                                        quickGalleryPrefs.edit()
                                                            .putString("images_json", org.json.JSONArray(quickGallery).toString())
                                                            .apply()
                                                        onSaveQuickGallery(quickGallery.toList())
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Remove photo",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (quickGallery.size < 12) {
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clickable {
                                                    quickGalleryPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = "Add quick photo",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Slim AdMob Banner Ad at top of Chat Inbox (Test ID in Debug, Banner ID 2 in Release)
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx ->
                    com.google.android.gms.ads.AdView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setAdSize(com.google.android.gms.ads.AdSize.BANNER)
                        adUnitId = if (com.neel.UpQueer.BuildConfig.DEBUG) {
                            "ca-app-pub-3940256099942544/6300978111"
                        } else {
                            "ca-app-pub-3724761765386923/2529030064"
                        }
                        loadAd(com.google.android.gms.ads.AdRequest.Builder().build())
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
            when {
                messagesState is UiState.Loading && messageList.isEmpty() -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                messagesState is UiState.Error && messageList.isEmpty() -> {
                    Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                }
                else -> {
                    if (messageList.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Start chatting with ${effectivePeerProfile?.displayName?.takeIf { it.isNotBlank() } ?: "them"}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Send a text, share a photo, or drop your approximate location below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val albumAllowTimes = remember(messageList) {
                            buildMap<String, Long> {
                                messageList.forEach { m ->
                                    if (m.text.startsWith("ALBUM_VIEW_ALLOW|")) {
                                        val parts = m.text.split("|")
                                        if (parts.size >= 3) {
                                            val name = parts[1]
                                            val ts = parts[2].toLongOrNull() ?: 0L
                                            put(name, maxOf(get(name) ?: 0L, ts))
                                        }
                                    }
                                }
                            }
                        }
                        val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
                        val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
                        val todayStr = remember { dateFormatter.format(java.util.Date()) }
                        val yesterdayStr = remember { dateFormatter.format(java.util.Date(System.currentTimeMillis() - 86_400_000L)) }
                        val showScrollToBottom by remember(messageList.size) {
                            derivedStateOf {
                                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                messageList.isNotEmpty() && lastVisible < messageList.lastIndex - 2
                            }
                        }
                        val shouldLoadOlder by remember(messageList.size, hasMoreOlderMessages, isLoadingOlderMessages) {
                            derivedStateOf {
                                val firstVisible = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.index ?: Int.MAX_VALUE
                                messageList.size >= 30 && hasMoreOlderMessages && !isLoadingOlderMessages && firstVisible <= 2
                            }
                        }
                        LaunchedEffect(shouldLoadOlder) {
                            if (shouldLoadOlder) {
                                onLoadOlderMessages()
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (isLoadingOlderMessages) {
                                    item(key = "loading_older_messages") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            androidx.compose.material3.CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp
                                            )
                                        }
                                    }
                                }
                                items(
                                    count = messageList.size,
                                    key = { idx ->
                                        val msg = messageList[idx]
                                        msg.id.ifBlank { "${msg.senderUid}_${msg.text.hashCode()}_${msg.createdAt?.seconds}_$idx" }
                                    },
                                    contentType = { idx ->
                                        if (messageList[idx].imageData.isNullOrBlank()) "text_msg" else "media_msg"
                                    }
                                ) { idx ->
                                    val msg = messageList[idx]
                                    val msgDate = msg.createdAt?.toDate()?.let { dateFormatter.format(it) }
                                    val prevDate = if (idx > 0) messageList[idx - 1].createdAt?.toDate()?.let { dateFormatter.format(it) } else null
                                    if (msgDate != null && msgDate != prevDate) {
                                        val dateLabel = when (msgDate) {
                                            todayStr -> "Today"
                                            yesterdayStr -> "Yesterday"
                                            else -> msgDate
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(99.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                                            ) {
                                                Text(
                                                    text = dateLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                    val isMineMsg = msg.senderUid.trim().equals(currentUserId.trim(), ignoreCase = true)
                                    ChatMessageBubble(
                                        message = msg,
                                        isMine = isMineMsg,
                                        isPeerOnline = peerProfile?.online == true,
                                        albumAllowTimes = albumAllowTimes,
                                        timeFormatter = timeFormatter,
                                        onImageClick = { imgData ->
                                            previewImageBase64 = imgData
                                            previewMessageId = msg.id
                                            previewIsTimer10s = imgData.startsWith("TIMER10S:") && !isMineMsg
                                        },
                                        onOpenAlbum = { photos -> viewingAlbumPhotos = photos },
                                        onRequestAlbumView = { albumName -> onSendText("ALBUM_VIEW_REQ|$albumName") },
                                        onAllowAlbumView = { albumName -> onSendText("ALBUM_VIEW_ALLOW|$albumName|${System.currentTimeMillis()}") },
                                        onSwipeToReply = { replyingToMessage = msg },
                                        onLongClick = { messageToDelete = msg }
                                    )
                                }
                            }
                            if (showScrollToBottom) {
                                SmallFloatingActionButton(
                                    onClick = {
                                        scope.launch {
                                            if (messageList.isNotEmpty()) {
                                                listState.animateScrollToItem(messageList.lastIndex)
                                            }
                                        }
                                    },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Scroll to bottom"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (incomingCallId != null || activeCallId != null) {
        val currentId = incomingCallId ?: activeCallId!!
        val isIncomingRinging = incomingCallId != null && !isCallConnected
        val isCaller = isOutgoingCall
        var callSeconds by remember(currentId, isCallConnected) { androidx.compose.runtime.mutableIntStateOf(0) }
        val rtcManager = remember(currentId) {
            com.neel.UpQueer.call.WebRtcVideoCallManager(
                context = context,
                callId = currentId,
                onSendSignal = { signal -> onSendPhotoBase64(signal) }
            )
        }
        val processedSignalIds = remember(currentId) { androidx.compose.runtime.mutableStateListOf<String>() }

        androidx.compose.runtime.DisposableEffect(rtcManager) {
            onDispose {
                rtcManager.release()
            }
        }

        LaunchedEffect(rtcManager, isCaller) {
            if (isCaller) {
                rtcManager.createAndSendOffer()
            }
        }

        LaunchedEffect(rtcManager, isMicMuted) {
            rtcManager.setMuted(isMicMuted)
        }

        LaunchedEffect(rtcManager, isCameraOff) {
            rtcManager.setCameraEnabled(!isCameraOff)
        }

        LaunchedEffect(allRawMessages, rtcManager) {
            allRawMessages.forEach { m ->
                val isMineMsg = m.senderUid.trim().equals(currentUserId.trim(), ignoreCase = true)
                val sig = m.imageData ?: return@forEach
                if (!isMineMsg && m.id.isNotBlank() && m.id !in processedSignalIds) {
                    when {
                        sig.startsWith("WEBRTC_OFFER|$currentId|") -> {
                            processedSignalIds.add(m.id)
                            rtcManager.onRemoteOfferReceived(sig.substringAfter("WEBRTC_OFFER|$currentId|"))
                        }
                        sig.startsWith("WEBRTC_ANSWER|$currentId|") -> {
                            processedSignalIds.add(m.id)
                            rtcManager.onRemoteAnswerReceived(sig.substringAfter("WEBRTC_ANSWER|$currentId|"))
                        }
                        sig.startsWith("WEBRTC_ICE|$currentId|") -> {
                            processedSignalIds.add(m.id)
                            rtcManager.onRemoteIceReceived(sig.substringAfter("WEBRTC_ICE|$currentId|"))
                        }
                    }
                }
            }
        }

        LaunchedEffect(currentId, isCallConnected) {
            if (isCallConnected) {
                while (true) {
                    kotlinx.coroutines.delay(1000L)
                    callSeconds += 1
                }
            }
        }
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = Color(0xFF0E0B14),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (rtcManager != null) {
                        // Full-screen Remote Video
                        androidx.compose.ui.viewinterop.AndroidView(
                            factory = { ctx ->
                                org.webrtc.SurfaceViewRenderer(ctx).apply {
                                    init(rtcManager.eglBase.eglBaseContext, null)
                                    setScalingType(org.webrtc.RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                                    setMirror(false)
                                    setEnableHardwareScaler(true)
                                    rtcManager.attachRemoteRenderer(this)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        // Small Local Camera PiP (top-right)
                        if (!isCameraOff) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 48.dp, end = 16.dp)
                                    .size(width = 104.dp, height = 148.dp)
                            ) {
                                androidx.compose.ui.viewinterop.AndroidView(
                                    factory = { ctx ->
                                        org.webrtc.SurfaceViewRenderer(ctx).apply {
                                            init(rtcManager.eglBase.eglBaseContext, null)
                                            setScalingType(org.webrtc.RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                                            setMirror(true)
                                            setZOrderMediaOverlay(true)
                                            setEnableHardwareScaler(true)
                                            rtcManager.attachLocalRenderer(this)
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(top = 48.dp)
                    ) {
                        ProfileAvatar(
                            initials = effectivePeerProfile?.initials ?: "QU",
                            gradientIndex = effectivePeerProfile?.gradientIndex?.toInt() ?: 0,
                            avatarBase64 = effectivePeerProfile?.avatarBase64,
                            online = effectivePeerProfile?.online,
                            size = 110.dp,
                            cornerRadius = 99.dp
                        )
                        Text(
                            text = effectivePeerProfile?.displayName?.takeIf { it.isNotBlank() } ?: "Member",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = when {
                                isCallConnected -> String.format(Locale.getDefault(), "%02d:%02d • Video Call", callSeconds / 60, callSeconds % 60)
                                isIncomingRinging -> "Incoming Video Call..."
                                else -> "Calling..."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }

                    if (isIncomingRinging) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 36.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                FilledIconButton(
                                    onClick = {
                                        dismissedCallIds.add(currentId)
                                        onSendText("CALL_REJECT|$currentId")
                                        incomingCallId = null
                                        activeCallId = null
                                        isCallConnected = false
                                    },
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFE53935)),
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Icon(Icons.Default.CallEnd, contentDescription = "Reject", tint = Color.White)
                                }
                                Text("Reject", color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                FilledIconButton(
                                    onClick = {
                                        dismissedCallIds.add(currentId)
                                        onSendText("CALL_ACCEPT|$currentId")
                                        incomingCallId = null
                                        activeCallId = null
                                        onStartVideoCall(currentId, false)
                                    },
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF2E7D32)),
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = "Accept", tint = Color.White)
                                }
                                Text("Accept", color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 36.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledIconButton(
                                onClick = { isMicMuted = !isMicMuted },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = if (isMicMuted) Color.White else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    imageVector = if (isMicMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                    contentDescription = "Mute",
                                    tint = if (isMicMuted) Color.Black else Color.White
                                )
                            }
                            FilledIconButton(
                                onClick = { isCameraOff = !isCameraOff },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = if (isCameraOff) Color.White else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCameraOff) Icons.Default.VideocamOff else Icons.Default.Videocam,
                                    contentDescription = "Camera",
                                    tint = if (isCameraOff) Color.Black else Color.White
                                )
                            }
                            FilledIconButton(
                                onClick = {
                                    dismissedCallIds.add(currentId)
                                    onSendText("CALL_END|$currentId")
                                    activeCallId = null
                                    incomingCallId = null
                                    isCallConnected = false
                                    isOutgoingCall = false
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFE53935)),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White)
                            }
                        }
                    }
                }
                }
            }
        }
    }

    if (showSecretAlbumPicker) {
        val groupedAlbums = remember(secretPhotos) {
            secretPhotos.map { photo ->
                val raw = photo.imageData
                if (raw.startsWith("ALBUM:") && raw.contains("|")) {
                    raw.removePrefix("ALBUM:").substringBefore("|").ifBlank { "My Album" } to raw.substringAfter("|")
                } else {
                    "My Album" to raw
                }
            }.groupBy({ it.first }, { it.second })
        }
        AlertDialog(
            onDismissRequest = { showSecretAlbumPicker = false },
            title = { Text("Send Secret Album") },
            text = {
                if (groupedAlbums.isEmpty()) {
                    Text(
                        text = "No Secret Albums yet. Create an album in Secret Space first.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        groupedAlbums.forEach { (albumName, photos) ->
                            Surface(
                                onClick = {
                                    showSecretAlbumPicker = false
                                    val payload = "ALBUM_SHARE|$albumName|${System.currentTimeMillis()}|${photos.take(6).joinToString(",")}"
                                    onSendPhotoBase64(payload)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = albumName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "${photos.size} photos • 5m lock",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSecretAlbumPicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (viewingAlbumPhotos != null) {
        val albumList = viewingAlbumPhotos!!
        Dialog(
            onDismissRequest = { viewingAlbumPhotos = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val dialogWindow = (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            androidx.compose.runtime.SideEffect {
                dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Secret Album (${albumList.size} photos)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        IconButton(onClick = { viewingAlbumPhotos = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close album")
                        }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = albumList,
                            key = { b64 -> "${b64.length}_${b64.take(16)}_${b64.takeLast(16)}" },
                            contentType = { "album_photo" }
                        ) { b64 ->
                            val bmp = ImageUtils.rememberDecodedImageBitmap(b64, maxDimension = 320)
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Album photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 150.dp, max = 180.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(
                                            onClick = { previewImageBase64 = b64 },
                                            onLongClick = {
                                                onSendText("🔥 Hot Like on your album photo!")
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (messageToDelete != null) {
        val msg = messageToDelete!!
        val isMine = msg.senderUid.trim().equals(currentUserId.trim(), ignoreCase = true)
        val sentAtMs = msg.createdAt?.toDate()?.time ?: 0L
        val within30Min = sentAtMs == 0L || (System.currentTimeMillis() - sentAtMs) <= 30 * 60 * 1000L
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            title = { Text("Message Options") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            val quote = when {
                                msg.imageData?.startsWith("ALBUM_SHARE|") == true -> "📁 Secret Album"
                                msg.msgType == "photo" -> "📷 Photo"
                                msg.msgType == "location" -> "📍 Location"
                                else -> msg.text.take(40).replace("\n", " ")
                            }
                            onSendText("> $quote\n🔥 Hot Like!")
                            messageToDelete = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🔥 Send Hot Like")
                    }
                    if (msg.msgType == "text" && msg.text != "__DELETED__") {
                        val clipboard = LocalClipboardManager.current
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(msg.text))
                                messageToDelete = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("📋 Copy Message")
                        }
                    }
                    TextButton(
                        onClick = {
                            replyingToMessage = msg
                            messageToDelete = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("↩ Reply")
                    }
                    TextButton(
                        onClick = {
                            if (msg.id.isNotBlank()) {
                                deletedForMeIds.add(msg.id)
                                deletedPrefs.edit().putStringSet("ids", deletedForMeIds.toSet()).apply()
                            }
                            messageToDelete = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Delete for Me")
                    }
                    if (isMine && within30Min && msg.id.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onDeleteMessageForEveryone(msg.id)
                                messageToDelete = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Delete for Everyone", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { messageToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showLocationDurationDialog) {
        AlertDialog(
            onDismissRequest = { showLocationDurationDialog = false },
            title = { Text("Share Live Location") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Choose how long to share your approximate location ($distanceLabel):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(
                        "10 Minutes" to "Live for 10 min",
                        "1 Hour" to "Live for 1 hour",
                        "Until I turn it off" to "Live until stopped"
                    ).forEach { (label, detail) ->
                        Surface(
                            onClick = {
                                showLocationDurationDialog = false
                                val coordsSuffix = myLocation?.let { "|${it.latitude},${it.longitude}" } ?: ""
                                onSendLocation("$distanceLabel • $detail$coordsSuffix")
                                com.neel.UpQueer.ads.InterstitialAdHelper.onUserSentChatMessage(
                                    context = context,
                                    userId = currentUserId
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showLocationDurationDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showTimer10sRewardDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isLoadingTimer10sAd) showTimer10sRewardDialog = false
            },
            title = { Text("10s Secret Photo Locked") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "You have used your 5 free 10s Secret Photo sends for the last 24 hours. Watch 1 short rewarded ad to unlock 10 more 10s Secret Photo sends!"
                    )
                    if (timer10sAdError != null) {
                        Text(
                            text = timer10sAdError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.Button(
                    enabled = !isLoadingTimer10sAd,
                    onClick = {
                        val activity = context.let {
                            var ctx: android.content.Context = it
                            while (ctx is android.content.ContextWrapper && ctx !is android.app.Activity) {
                                ctx = ctx.baseContext
                            }
                            ctx as? android.app.Activity
                        }
                        if (activity == null) {
                            timer10sAdError = "Unable to open ad from this screen."
                            return@Button
                        }
                        isLoadingTimer10sAd = true
                        timer10sAdError = null
                        com.neel.UpQueer.ads.RewardedAdHelper.loadAndShowTimer10sAd(
                            activity = activity,
                            onAdReadyToShow = {
                                isLoadingTimer10sAd = false
                            },
                            onRewardEarned = {
                                timer10sRewardCredits += 10
                                timer10sPrefs.edit().putInt("reward_credits", timer10sRewardCredits).apply()
                                val windowStart = timer10sPrefs.getLong("window_start_ms", System.currentTimeMillis())
                                onSyncTimer10sQuota(windowStart, timer10sFreeUsed, timer10sRewardCredits)
                                isTenSecTimerOn = true
                                showTimer10sRewardDialog = false
                            },
                            onDismissedWithoutReward = {
                                timer10sAdError = "Watch the full ad to unlock 10 sends."
                            },
                            onFailed = { msg ->
                                isLoadingTimer10sAd = false
                                timer10sAdError = msg
                            }
                        )
                    }
                ) {
                    Text(if (isLoadingTimer10sAd) "Loading Ad..." else "Watch Ad (+10)")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isLoadingTimer10sAd,
                    onClick = { showTimer10sRewardDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (previewImageBase64 != null) {
        val closePreview: () -> Unit = {
            val idToDelete = previewMessageId
            val shouldDelete = previewIsTimer10s && !idToDelete.isNullOrBlank()
            previewImageBase64 = null
            previewMessageId = null
            previewIsTimer10s = false
            if (shouldDelete) {
                onDeleteMessageForEveryone(idToDelete!!)
            }
        }
        var remainingSeconds by remember(previewMessageId, previewIsTimer10s) {
            androidx.compose.runtime.mutableIntStateOf(if (previewIsTimer10s) 10 else 0)
        }
        LaunchedEffect(previewMessageId, previewIsTimer10s) {
            if (previewIsTimer10s && !previewMessageId.isNullOrBlank()) {
                for (sec in 10 downTo 1) {
                    remainingSeconds = sec
                    kotlinx.coroutines.delay(1000L)
                }
                closePreview()
            }
        }
        Dialog(
            onDismissRequest = closePreview,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val dialogWindow = (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            androidx.compose.runtime.SideEffect {
                dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f))
                    .clickable { closePreview() }
            ) {
                val cleanBase64 = previewImageBase64?.removePrefix("TIMER10S:")
                val fullBitmap = ImageUtils.rememberDecodedImageBitmap(cleanBase64, maxDimension = 640)
                if (fullBitmap != null) {
                    Image(
                        bitmap = fullBitmap,
                        contentDescription = "Full screen photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    )
                }
                if (previewIsTimer10s) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Deleting in ${remainingSeconds}s",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                IconButton(
                    onClick = closePreview,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close preview",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    isPeerOnline: Boolean = false,
    albumAllowTimes: Map<String, Long> = emptyMap(),
    timeFormatter: SimpleDateFormat,
    onImageClick: (String) -> Unit,
    onOpenAlbum: (List<String>) -> Unit = {},
    onRequestAlbumView: (String) -> Unit = {},
    onAllowAlbumView: (String) -> Unit = {},
    onSwipeToReply: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val timeLabel = message.createdAt?.toDate()?.let { timeFormatter.format(it) } ?: ""

    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val bubbleShape = if (isMine) {
        RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
    } else {
        RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(message.id) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        if (dragAmount > 0) totalDrag += dragAmount
                    },
                    onDragEnd = {
                        if (totalDrag > 70f) onSwipeToReply()
                    }
                )
            },
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = bubbleColor,
            shape = bubbleShape,
            border = if (isMine) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .widthIn(max = 290.dp)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongClick
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                when (message.msgType) {
                    "photo" -> {
                        if (message.imageData?.startsWith("ALBUM_SHARE|") == true) {
                            val parts = message.imageData.split("|", limit = 4)
                            val albumName = parts.getOrNull(1) ?: "Secret Album"
                            val sentAtMs = parts.getOrNull(2)?.toLongOrNull() ?: 0L
                            val photos = parts.getOrNull(3)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
                            val effectiveStartMs = maxOf(sentAtMs, albumAllowTimes[albumName] ?: 0L)
                            val isUnlocked = isMine || (System.currentTimeMillis() - effectiveStartMs) <= 5 * 60 * 1000L

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = textColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isUnlocked) "Secret Album (${photos.size} photos)" else "Album Locked (5 min expired)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = textColor
                                    )
                                }
                                if (isUnlocked) {
                                    TextButton(
                                        onClick = { onOpenAlbum(photos) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Open Album", color = textColor)
                                    }
                                } else {
                                    TextButton(
                                        onClick = { onRequestAlbumView(albumName) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Request View Permission", color = textColor)
                                    }
                                }
                            }
                        } else {
                            val isTimer10s = message.imageData?.startsWith("TIMER10S:") == true
                            if (isTimer10s) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isMine) textColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { message.imageData?.let(onImageClick) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = if (isMine) textColor else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "⏱ 10s Secret Photo",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = textColor
                                            )
                                            Text(
                                                text = if (isMine) "Sent • 10s auto-delete" else "Tap to view (10s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = textColor.copy(alpha = 0.78f)
                                            )
                                        }
                                    }
                                }
                            } else {
                                val cleanBase64 = message.imageData?.removePrefix("TIMER10S:")
                                val bitmap = ImageUtils.rememberDecodedImageBitmap(cleanBase64, maxDimension = 480)
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = "Shared photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 220.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { message.imageData?.let(onImageClick) }
                                    )
                                } else {
                                    Text(
                                        text = message.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = textColor
                                    )
                                }
                            }
                        }
                    }
                    "location" -> {
                        val rawDetail = message.locationDetail.orEmpty()
                        val displayDetail = rawDetail.substringBefore("|")
                        val coords = rawDetail.substringAfter("|", "").takeIf { it.contains(",") }
                        val context = LocalContext.current

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isMine) textColor.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (coords != null) {
                                        Modifier.clickable {
                                            val geoIntent = Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("geo:$coords?q=$coords")
                                            )
                                            try {
                                                context.startActivity(geoIntent)
                                            } catch (_: Exception) {
                                                val webIntent = Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse("https://maps.google.com/?q=$coords")
                                                )
                                                try { context.startActivity(webIntent) } catch (_: Exception) {}
                                            }
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = if (isMine) textColor else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column {
                                    Text(
                                        text = "Live Location",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = textColor
                                    )
                                    if (displayDetail.isNotBlank()) {
                                        Text(
                                            text = displayDetail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = textColor.copy(alpha = 0.85f)
                                        )
                                    }
                                    if (coords != null) {
                                        Text(
                                            text = "Tap to open in Maps",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = textColor.copy(alpha = 0.7f),
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (message.text == "__DELETED__") {
                            Text(
                                text = if (isMine) "🚫 You deleted this message" else "🚫 Sender deleted this message",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                                ),
                                color = textColor.copy(alpha = 0.7f)
                            )
                        } else if (message.text.startsWith("ALBUM_VIEW_REQ|")) {
                            val albumName = message.text.substringAfter("ALBUM_VIEW_REQ|")
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (isMine) "🔑 View permission requested" else "🔑 Requesting to view your Secret Album",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = textColor
                                )
                                if (!isMine) {
                                    TextButton(
                                        onClick = { onAllowAlbumView(albumName) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Allow 5 Min", color = textColor)
                                    }
                                }
                            }
                        } else if (message.text.startsWith("ALBUM_VIEW_ALLOW|")) {
                            Text(
                                text = "🔓 Album unlocked for 5 minutes",
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColor
                            )
                        } else if (message.text.startsWith("CALL_INVITE|")) {
                            Text(
                                text = "📹 Video Call",
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                                color = textColor
                            )
                        } else if (message.text.startsWith("CALL_ACCEPT|")) {
                            Text(
                                text = "✅ Video Call Accepted",
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColor
                            )
                        } else if (message.text.startsWith("CALL_REJECT|")) {
                            Text(
                                text = "❌ Video Call Declined",
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColor
                            )
                        } else if (message.text.startsWith("CALL_END|")) {
                            Text(
                                text = "📵 Video Call Ended",
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColor
                            )
                        } else if (message.text.startsWith("> ") && message.text.contains("\n")) {
                            val quoted = message.text.substringBefore("\n").removePrefix("> ")
                            val body = message.text.substringAfter("\n")
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isMine) textColor.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = quoted,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textColor.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = body,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                    color = textColor
                                )
                            }
                        } else {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                color = textColor
                            )
                        }
                    }
                }
                if (timeLabel.isNotEmpty() || isMine) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (timeLabel.isNotEmpty()) {
                            Text(
                                text = timeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp
                                ),
                                color = textColor.copy(alpha = 0.55f)
                            )
                        }
                        if (isMine) {
                            val isRead = message.readAt != null
                            val isDelivered = isRead || message.deliveredAt != null || (!message.isPending && message.createdAt != null && isPeerOnline)
                            Icon(
                                imageVector = if (isDelivered) Icons.Default.DoneAll else Icons.Default.Check,
                                contentDescription = when {
                                    isRead -> "Read"
                                    isDelivered -> "Delivered"
                                    else -> "Sent"
                                },
                                tint = when {
                                    isRead -> Color(0xFF00E676)
                                    isDelivered -> textColor.copy(alpha = 0.80f)
                                    else -> textColor.copy(alpha = 0.65f)
                                },
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
