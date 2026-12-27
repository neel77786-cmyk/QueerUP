package com.neel.UpQueer.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.neel.UpQueer.R
import com.neel.UpQueer.data.ChatRoom
import com.neel.UpQueer.data.DiscoveryProfile
import com.neel.UpQueer.data.LocationCoords
import com.neel.UpQueer.data.UiState
import com.neel.UpQueer.data.UnitSystem
import com.neel.UpQueer.data.computeDistanceMeters
import com.neel.UpQueer.data.formatDistance
import com.neel.UpQueer.ui.components.BeetrootCard
import com.neel.UpQueer.ui.components.EmptyStateCard
import com.neel.UpQueer.ui.components.ProfileAvatar

@Composable
fun ChatsScreen(
    chatRoomsState: UiState<List<ChatRoom>>,
    currentUserId: String,
    profilesByUid: Map<String, DiscoveryProfile>,
    hiddenUserIds: Set<String>,
    myLocation: LocationCoords?,
    unitSystem: UnitSystem,
    onOpenChat: (String) -> Unit,
    unreadPeerUids: Set<String> = emptySet(),
    deletedChatsFromServer: Map<String, Long> = emptyMap(),
    onChatDeleted: (roomId: String, peerUid: String, deletedTs: Long) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val deletedChatsPrefs = remember(currentUserId) {
        context.getSharedPreferences("queerup_deleted_chats_$currentUserId", android.content.Context.MODE_PRIVATE)
    }
    val deletedChatTimestamps = remember(currentUserId) {
        mutableStateMapOf<String, Long>().apply {
            deletedChatsPrefs.all.forEach { (k, v) -> if (v is Long) put(k, v) }
        }
    }
    val savedChatsPrefs = remember(currentUserId) {
        context.getSharedPreferences("queerup_saved_chat_list_$currentUserId", android.content.Context.MODE_PRIVATE)
    }
    var savedRoomsMap by remember(currentUserId) {
        mutableStateOf(
            buildMap<String, Pair<ChatRoom, DiscoveryProfile?>> {
                savedChatsPrefs.all.forEach { (roomId, raw) ->
                    val jsonStr = raw as? String ?: return@forEach
                    try {
                        val obj = org.json.JSONObject(jsonStr)
                        val peerUid = obj.optString("peerUid")
                        if (peerUid.isNotBlank()) {
                            val tsMs = obj.optLong("lastUpdatedMs", 0L)
                            val room = ChatRoom(
                                id = roomId,
                                participants = listOf(currentUserId, peerUid).sorted(),
                                lastMessage = obj.optString("lastMessage", ""),
                                lastSenderUid = obj.optString("lastSenderUid", ""),
                                lastUpdated = if (tsMs > 0L) com.google.firebase.Timestamp(java.util.Date(tsMs)) else null
                            )
                            val cachedName = obj.optString("peerName", "")
                            val cachedProfile = if (cachedName.isNotBlank()) {
                                DiscoveryProfile(
                                    userId = peerUid,
                                    displayName = cachedName,
                                    age = obj.optLong("peerAge", 18L),
                                    initials = obj.optString("peerInitials", "QU"),
                                    gradientIndex = obj.optLong("peerGradientIndex", 0L)
                                )
                            } else null
                            put(roomId, room to cachedProfile)
                        }
                    } catch (_: Exception) {}
                }
            }
        )
    }
    var chatToDelete by remember { mutableStateOf<Pair<String, String>?>(null) } // roomId, peerUid

    val fetchedProfiles = remember { mutableStateMapOf<String, DiscoveryProfile>() }
    val decryptedLastMessages = remember(currentUserId) {
        mutableStateMapOf<String, String>().apply {
            savedChatsPrefs.all.forEach { (roomId, raw) ->
                val jsonStr = raw as? String ?: return@forEach
                try {
                    val obj = org.json.JSONObject(jsonStr)
                    val preview = obj.optString("decryptedPreview", "")
                    if (preview.isNotBlank()) put(roomId, preview)
                } catch (_: Exception) {}
            }
        }
    }

    val liveRooms = (chatRoomsState as? UiState.Success)?.data
    LaunchedEffect(liveRooms, profilesByUid) {
        if (liveRooms != null) {
            val editor = savedChatsPrefs.edit()
            val updated = savedRoomsMap.toMutableMap()
            liveRooms.forEach { room ->
                val peerUid = room.participants.firstOrNull { it != currentUserId } ?: return@forEach
                val profile = profilesByUid[peerUid] ?: updated[room.id]?.second
                updated[room.id] = room to profile
                val cachedPreview = decryptedLastMessages[room.id].orEmpty()
                val obj = org.json.JSONObject().apply {
                    put("peerUid", peerUid)
                    put("lastMessage", room.lastMessage)
                    put("lastSenderUid", room.lastSenderUid)
                    put("lastUpdatedMs", room.lastUpdated?.toDate()?.time ?: System.currentTimeMillis())
                    if (cachedPreview.isNotBlank()) {
                        put("decryptedPreview", cachedPreview)
                    }
                    if (profile != null) {
                        put("peerName", profile.displayName)
                        put("peerAge", profile.age)
                        put("peerInitials", profile.initials)
                        put("peerGradientIndex", profile.gradientIndex)
                    }
                }
                editor.putString(room.id, obj.toString())
            }
            editor.apply()
            savedRoomsMap = updated
        }
    }

    val mergedRooms = remember(liveRooms, savedRoomsMap, profilesByUid, fetchedProfiles.size) {
        val byId = LinkedHashMap<String, Pair<ChatRoom, DiscoveryProfile?>>()
        liveRooms?.forEach { room ->
            val peerUid = room.participants.firstOrNull { it != currentUserId } ?: return@forEach
            byId[room.id] = room to (profilesByUid[peerUid] ?: fetchedProfiles[peerUid] ?: savedRoomsMap[room.id]?.second)
        }
        savedRoomsMap.forEach { (roomId, pair) ->
            if (!byId.containsKey(roomId)) {
                val peerUid = pair.first.participants.firstOrNull { it != currentUserId }
                val profile = if (peerUid != null) {
                    profilesByUid[peerUid] ?: fetchedProfiles[peerUid] ?: pair.second
                } else pair.second
                byId[roomId] = pair.first to profile
            }
        }
        byId.values.sortedByDescending { (room, _) -> room.lastUpdated?.toDate()?.time ?: System.currentTimeMillis() }
    }

    LaunchedEffect(mergedRooms) {
        val db = com.google.firebase.firestore.FirebaseFirestore.getInstance(
            context.getString(R.string.firestore_database_id)
        )
        val encryptedRooms = mergedRooms.map { it.first }.filter { room ->
            (room.lastMessage == "🔒 Encrypted message" || room.lastMessage.isBlank()) &&
                !decryptedLastMessages.containsKey(room.id)
        }
        encryptedRooms.forEach { room ->
            val msgQuery = db.collection("chats").document(room.id).collection("messages")
                .whereArrayContains("participants", currentUserId)
            val applyLatestDoc: (com.google.firebase.firestore.QuerySnapshot) -> Boolean = { snap ->
                val latestDoc = snap.documents.maxByOrNull {
                    it.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                }
                if (latestDoc != null) {
                    val msgType = latestDoc.getString("msgType") ?: "text"
                    val rawText = latestDoc.getString("text") ?: ""
                    val plain = com.neel.UpQueer.util.ChatCrypto.decrypt(room.id, rawText).trim()
                    val previewText = when {
                        plain == "__DELETED__" -> "Message deleted"
                        msgType == "photo" -> "📷 Photo"
                        msgType == "location" -> "📍 Location"
                        plain.startsWith("CALL_") -> "📹 Video Call"
                        plain.startsWith("ALBUM_VIEW_REQ|") -> "🔑 Album Request"
                        plain.startsWith("ALBUM_VIEW_ALLOW|") -> "🔓 Album Unlocked"
                        plain.startsWith("> ") && plain.contains("\n") ->
                            plain.substringAfter("\n").trim().replace("\n", " ").take(120)
                        plain.isNotBlank() -> plain.replace("\n", " ").take(120)
                        else -> "💬 Message"
                    }
                    decryptedLastMessages[room.id] = previewText
                    val rawExisting = savedChatsPrefs.getString(room.id, null)
                    try {
                        val obj = if (rawExisting != null) org.json.JSONObject(rawExisting) else org.json.JSONObject()
                        obj.put("decryptedPreview", previewText)
                        savedChatsPrefs.edit().putString(room.id, obj.toString()).apply()
                    } catch (_: Exception) {}
                    true
                } else false
            }
            msgQuery.get(com.google.firebase.firestore.Source.CACHE)
                .addOnSuccessListener { cacheSnap ->
                    if (!applyLatestDoc(cacheSnap)) {
                        msgQuery.get(com.google.firebase.firestore.Source.DEFAULT)
                            .addOnSuccessListener { applyLatestDoc(it) }
                    }
                }
                .addOnFailureListener {
                    msgQuery.get(com.google.firebase.firestore.Source.DEFAULT)
                        .addOnSuccessListener { applyLatestDoc(it) }
                }
        }

        val missingUids = mergedRooms.mapNotNull { (room, prof) ->
            val pUid = room.participants.firstOrNull { it != currentUserId }
            val currentFetched = fetchedProfiles[pUid]
            val needsFetch = (prof == null || prof.displayName.isBlank()) && (currentFetched == null || currentFetched.displayName.isBlank())
            if (pUid != null && needsFetch) pUid else null
        }.distinct()
        if (missingUids.isNotEmpty()) {
            missingUids.forEach { pUid ->
                val profRef = db.collection("profiles").document(pUid)
                val applyProfileSnap: (com.google.firebase.firestore.DocumentSnapshot) -> Boolean = { snap ->
                    val loaded = snap.toObject(DiscoveryProfile::class.java)
                    if (loaded != null && loaded.displayName.isNotBlank()) {
                        fetchedProfiles[pUid] = loaded
                        val roomId = com.neel.UpQueer.data.getChatRoomId(currentUserId, pUid)
                        val existingRoom = mergedRooms.firstOrNull { it.first.id == roomId }?.first
                        if (existingRoom != null) {
                            val obj = org.json.JSONObject().apply {
                                put("peerUid", pUid)
                                put("lastMessage", existingRoom.lastMessage)
                                put("lastSenderUid", existingRoom.lastSenderUid)
                                put("lastUpdatedMs", existingRoom.lastUpdated?.toDate()?.time ?: System.currentTimeMillis())
                                decryptedLastMessages[roomId]?.takeIf { it.isNotBlank() }?.let {
                                    put("decryptedPreview", it)
                                }
                                put("peerName", loaded.displayName)
                                put("peerAge", loaded.age)
                                put("peerInitials", loaded.initials)
                                put("peerGradientIndex", loaded.gradientIndex)
                            }
                            savedChatsPrefs.edit().putString(roomId, obj.toString()).apply()
                        }
                        true
                    } else false
                }
                profRef.get(com.google.firebase.firestore.Source.CACHE)
                    .addOnSuccessListener { cacheSnap ->
                        if (!applyProfileSnap(cacheSnap)) {
                            profRef.get(com.google.firebase.firestore.Source.DEFAULT)
                                .addOnSuccessListener { applyProfileSnap(it) }
                        }
                    }
                    .addOnFailureListener {
                        profRef.get(com.google.firebase.firestore.Source.DEFAULT)
                            .addOnSuccessListener { applyProfileSnap(it) }
                    }
            }
        }
    }

    val visibleRooms = mergedRooms.mapNotNull { (room, cachedProfile) ->
        val peerUid = room.participants.firstOrNull { it != currentUserId } ?: return@mapNotNull null
        if (peerUid in hiddenUserIds) return@mapNotNull null
        val deletedAt = maxOf(
            deletedChatTimestamps[room.id] ?: 0L,
            deletedChatsFromServer[room.id] ?: 0L
        )
        val lastUpdatedMs = room.lastUpdated?.toDate()?.time ?: 0L
        if (deletedAt > 0L && room.lastUpdated != null && lastUpdatedMs <= deletedAt) return@mapNotNull null
        room to (profilesByUid[peerUid] ?: fetchedProfiles[peerUid] ?: cachedProfile)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item(key = "chats_top_banner_ad") {
            BeetrootCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx ->
                        com.google.android.gms.ads.AdView(ctx).apply {
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            setAdSize(com.google.android.gms.ads.AdSize.BANNER)
                            adUnitId = if (com.neel.UpQueer.BuildConfig.DEBUG) {
                                "ca-app-pub-3940256099942544/6300978111"
                            } else {
                                "ca-app-pub-3724761765386923/4667099089"
                            }
                            loadAd(com.google.android.gms.ads.AdRequest.Builder().build())
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
        if (visibleRooms.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.Chat,
                    title = "No Recent Chats",
                    subtitle = stringResource(R.string.empty_chats)
                )
            }
        } else {
            item {
                Text(
                    text = "Recent Chats (${visibleRooms.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
            items(
                items = visibleRooms,
                key = { it.first.id },
                contentType = { "chat_room" }
            ) { (room, peerProfile) ->
                val peerUid = room.participants.first { it != currentUserId }
                val roomSavedName = room.participantNames[peerUid]?.takeIf { it.isNotBlank() }
                val profileName = peerProfile?.displayName?.takeIf { it.isNotBlank() }
                val peerName = when {
                    !profileName.isNullOrBlank() -> if (peerProfile.age > 0) "${profileName}, ${peerProfile.age}" else profileName
                    !roomSavedName.isNullOrBlank() -> roomSavedName
                    else -> "Member"
                }
                val distanceText = peerProfile?.let {
                    formatDistance(computeDistanceMeters(myLocation, it.latitude, it.longitude), unitSystem)
                } ?: "Nearby"
                val rawLastMsg = decryptedLastMessages[room.id] ?: room.lastMessage
                val formattedLastMsg = when {
                    rawLastMsg.startsWith("CALL_") -> "📹 Video Call"
                    rawLastMsg == "🔒 Photo" -> "📷 Photo"
                    rawLastMsg == "🔒 Location" -> "📍 Location"
                    rawLastMsg == "🔒 Encrypted message" -> "💬 Message"
                    rawLastMsg.startsWith("ALBUM_VIEW_REQ|") -> "🔑 Album Request"
                    rawLastMsg.startsWith("ALBUM_VIEW_ALLOW|") -> "🔓 Album Unlocked"
                    else -> rawLastMsg.ifBlank { "💬 Message" }
                }
                val preview = if (room.lastSenderUid == currentUserId) {
                    "You: $formattedLastMsg"
                } else {
                    formattedLastMsg
                }
                val isUnread = peerUid in unreadPeerUids

                @OptIn(ExperimentalFoundationApi::class)
                BeetrootCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onOpenChat(peerUid) },
                            onLongClick = { chatToDelete = room.id to peerUid }
                        )
                        .testTag("chat_row_$peerUid")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProfileAvatar(
                            initials = peerProfile?.initials ?: "QU",
                            gradientIndex = peerProfile?.gradientIndex?.toInt() ?: 0,
                            avatarBase64 = peerProfile?.avatarBase64,
                            online = peerProfile?.online,
                            size = 52.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = peerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = distanceText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = preview,
                                    style = if (isUnread) {
                                        MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    } else {
                                        MaterialTheme.typography.bodyMedium
                                    },
                                    color = if (isUnread) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isUnread) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(com.neel.UpQueer.ui.theme.UnreadBadgeBrightRed)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (chatToDelete != null) {
        val (roomId, peerUid) = chatToDelete!!
        val peerName = profilesByUid[peerUid]?.displayName ?: "this user"
        AlertDialog(
            onDismissRequest = { chatToDelete = null },
            title = { Text("Delete Chat") },
            text = { Text("Remove chat with $peerName from your chats list?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val now = System.currentTimeMillis()
                        deletedChatTimestamps[roomId] = now
                        deletedChatsPrefs.edit().putLong(roomId, now).apply()
                        savedChatsPrefs.edit().remove(roomId).apply()
                        savedRoomsMap = savedRoomsMap - roomId
                        context.getSharedPreferences("queerup_chat_cache_${currentUserId}_$peerUid", android.content.Context.MODE_PRIVATE)
                            .edit().clear().apply()
                        onChatDeleted(roomId, peerUid, now)
                        chatToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { chatToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
