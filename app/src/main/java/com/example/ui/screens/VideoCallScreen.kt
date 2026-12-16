package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.auth.VercelOtpService
import com.example.data.ChatMessage
import com.example.data.DiscoveryProfile
import com.example.data.UiState
import com.example.ui.components.ProfileAvatar
import io.livekit.android.LiveKit
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.renderer.SurfaceViewRenderer
import io.livekit.android.room.Room
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private suspend fun fetchLiveKitToken(roomName: String, identity: String): Pair<String, String>? =
    withContext(Dispatchers.IO) {
        try {
            val url = URL("${VercelOtpService.DEFAULT_BASE_URL}/api/livekit-token")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
            val body = JSONObject().apply {
                put("roomName", roomName)
                put("identity", identity)
            }.toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode in 200..299) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(text)
                if (json.optBoolean("success", false)) {
                    val lkUrl = json.optString("url", "")
                    val token = json.optString("token", "")
                    if (lkUrl.isNotBlank() && token.isNotBlank()) return@withContext lkUrl to token
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

@Composable
fun VideoCallScreen(
    peerProfile: DiscoveryProfile?,
    callId: String,
    isOutgoing: Boolean,
    currentUserId: String,
    messagesState: UiState<List<ChatMessage>>,
    onSendSignal: (String) -> Unit,
    onSendCallText: (String) -> Unit,
    onExitCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isConnected by remember(callId) { mutableStateOf(!isOutgoing) }
    var isRoomJoined by remember(callId) { mutableStateOf(false) }
    var callError by remember(callId) { mutableStateOf<String?>(null) }
    var isMicMuted by remember { mutableStateOf(false) }
    var isCameraOff by remember { mutableStateOf(false) }
    var callSeconds by remember(callId, isRoomJoined) { mutableIntStateOf(0) }

    var localVideoTrack by remember(callId) { mutableStateOf<VideoTrack?>(null) }
    var remoteVideoTrack by remember(callId) { mutableStateOf<VideoTrack?>(null) }
    var localRenderer by remember(callId) { mutableStateOf<SurfaceViewRenderer?>(null) }
    var remoteRenderer by remember(callId) { mutableStateOf<SurfaceViewRenderer?>(null) }

    val room: Room = remember(callId) { LiveKit.create(context.applicationContext) }

    DisposableEffect(room) {
        onDispose {
            try {
                localRenderer?.let { localVideoTrack?.removeRenderer(it) }
                remoteRenderer?.let { remoteVideoTrack?.removeRenderer(it) }
                localRenderer?.release()
                remoteRenderer?.release()
                room.disconnect()
                room.release()
            } catch (_: Exception) {}
        }
    }

    BackHandler {
        onSendCallText("CALL_END|$callId")
        onExitCall()
    }

    // Join LiveKit room immediately for low-latency connection
    LaunchedEffect(callId) {
        if (isRoomJoined) return@LaunchedEffect
        val creds = fetchLiveKitToken(roomName = callId, identity = currentUserId)
        if (creds == null) {
            callError = "Could not fetch LiveKit token. Check Vercel deployment."
            return@LaunchedEffect
        }
        try {
            launch {
                room.events.collect { event ->
                    when (event) {
                        is RoomEvent.TrackSubscribed -> {
                            val t = event.track
                            if (t is VideoTrack) {
                                remoteVideoTrack = t
                                remoteRenderer?.let { t.addRenderer(it) }
                            }
                        }
                        is RoomEvent.TrackUnsubscribed -> {
                            if (event.track == remoteVideoTrack) {
                                remoteRenderer?.let { remoteVideoTrack?.removeRenderer(it) }
                                remoteVideoTrack = null
                            }
                        }
                        is RoomEvent.TrackPublished -> {}
                        else -> {}
                    }
                }
            }
            room.connect(creds.first, creds.second)
            room.localParticipant.setCameraEnabled(true)
            room.localParticipant.setMicrophoneEnabled(true)
            val camTrack = room.localParticipant.getTrackPublication(io.livekit.android.room.track.Track.Source.CAMERA)?.track as? VideoTrack
            localVideoTrack = camTrack
            localRenderer?.let { r -> camTrack?.addRenderer(r) }
            // Check if remote participant already published video before we subscribed
            room.remoteParticipants.values.forEach { rp ->
                val existingRemote = rp.getTrackPublication(io.livekit.android.room.track.Track.Source.CAMERA)?.track as? VideoTrack
                if (existingRemote != null) {
                    remoteVideoTrack = existingRemote
                    remoteRenderer?.let { existingRemote.addRenderer(it) }
                }
            }
            isRoomJoined = true
        } catch (e: Exception) {
            callError = e.localizedMessage ?: "Failed to connect to LiveKit."
        }
    }

    LaunchedEffect(isRoomJoined) {
        if (isRoomJoined) {
            while (true) {
                delay(1000L)
                callSeconds += 1
            }
        }
    }

    val allMessages = (messagesState as? UiState.Success)?.data ?: emptyList()
    LaunchedEffect(allMessages) {
        allMessages.forEach { m ->
            val isMineMsg = m.senderUid.trim().equals(currentUserId.trim(), ignoreCase = true)
            if (!isMineMsg && m.text.startsWith("CALL_ACCEPT|$callId")) {
                isConnected = true
            }
            if (m.text.startsWith("CALL_REJECT|$callId") || m.text.startsWith("CALL_END|$callId")) {
                onExitCall()
                return@LaunchedEffect
            }
        }
    }

    Surface(
        color = Color(0xFF0E0B14),
        modifier = modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isRoomJoined && remoteVideoTrack != null) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).apply {
                            room.initVideoRenderer(this)
                            remoteRenderer = this
                            remoteVideoTrack?.addRenderer(this)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isRoomJoined && !isCameraOff && localVideoTrack != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 16.dp, end = 16.dp)
                        .size(width = 104.dp, height = 148.dp)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            SurfaceViewRenderer(ctx).apply {
                                room.initVideoRenderer(this)
                                setMirror(true)
                                setZOrderMediaOverlay(true)
                                localRenderer = this
                                localVideoTrack?.addRenderer(this)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 24.dp)
                ) {
                    if (!isRoomJoined || remoteVideoTrack == null) {
                        ProfileAvatar(
                            initials = peerProfile?.initials ?: "QU",
                            gradientIndex = peerProfile?.gradientIndex?.toInt() ?: 0,
                            avatarBase64 = peerProfile?.avatarBase64,
                            online = peerProfile?.online,
                            size = 110.dp,
                            cornerRadius = 99.dp
                        )
                    }
                    Text(
                        text = peerProfile?.displayName ?: "Member",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = when {
                            callError != null -> callError!!
                            isRoomJoined -> String.format(Locale.getDefault(), "%02d:%02d • LiveKit Video", callSeconds / 60, callSeconds % 60)
                            isConnected -> "Connecting to LiveKit..."
                            else -> "Calling..."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (callError != null) MaterialTheme.colorScheme.error else Color.White.copy(alpha = 0.8f)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledIconButton(
                        onClick = {
                            isMicMuted = !isMicMuted
                            scope.launch {
                                try { room.localParticipant.setMicrophoneEnabled(!isMicMuted) } catch (_: Exception) {}
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (isMicMuted) Color.White else Color.White.copy(alpha = 0.2f)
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
                        onClick = {
                            onSendCallText("CALL_END|$callId")
                            onExitCall()
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFE53935)),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White)
                    }

                    FilledIconButton(
                        onClick = {
                            isCameraOff = !isCameraOff
                            scope.launch {
                                try { room.localParticipant.setCameraEnabled(!isCameraOff) } catch (_: Exception) {}
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (isCameraOff) Color.White else Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            imageVector = if (isCameraOff) Icons.Default.VideocamOff else Icons.Default.Videocam,
                            contentDescription = "Camera",
                            tint = if (isCameraOff) Color.Black else Color.White
                        )
                    }
                }
            }
        }
    }
}
