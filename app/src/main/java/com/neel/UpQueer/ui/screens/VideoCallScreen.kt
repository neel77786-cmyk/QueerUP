package com.neel.UpQueer.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Cameraswitch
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
import androidx.core.content.ContextCompat
import com.neel.UpQueer.BuildConfig
import com.neel.UpQueer.call.LiveKitTokenGenerator
import com.neel.UpQueer.data.ChatMessage
import com.neel.UpQueer.data.DiscoveryProfile
import com.neel.UpQueer.data.UiState
import com.neel.UpQueer.ui.components.ProfileAvatar
import io.livekit.android.ConnectOptions
import io.livekit.android.LiveKit
import io.livekit.android.RoomOptions
import io.livekit.android.events.RoomEvent
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.Room
import io.livekit.android.room.participant.VideoTrackPublishDefaults
import io.livekit.android.room.track.CameraPosition
import io.livekit.android.room.track.LocalVideoTrack
import io.livekit.android.room.track.LocalVideoTrackOptions
import io.livekit.android.room.track.Track
import io.livekit.android.room.track.VideoPreset169
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import livekit.org.webrtc.RendererCommon
import livekit.org.webrtc.RtpParameters
import java.util.Locale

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

    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermissions = (results[Manifest.permission.CAMERA] == true) &&
            (results[Manifest.permission.RECORD_AUDIO] == true)
    }

    LaunchedEffect(Unit) {
        if (!hasPermissions) {
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }

    var isCallConnected by remember(callId) { mutableStateOf(false) }
    var connectionError by remember(callId) { mutableStateOf<String?>(null) }
    var localVideoTrack by remember(callId) { mutableStateOf<VideoTrack?>(null) }
    var remoteVideoTrack by remember(callId) { mutableStateOf<VideoTrack?>(null) }
    var isMicMuted by remember(callId) { mutableStateOf(false) }
    var isCameraOff by remember(callId) { mutableStateOf(false) }
    var isFrontCamera by remember(callId) { mutableStateOf(true) }
    var callSeconds by remember(callId, isCallConnected) { mutableIntStateOf(0) }

    val room: Room = remember(callId) {
        LiveKit.create(
            appContext = context.applicationContext,
            options = RoomOptions(
                adaptiveStream = false,
                dynacast = false,
                videoTrackCaptureDefaults = LocalVideoTrackOptions(
                    position = CameraPosition.FRONT,
                    captureParams = VideoPreset169.H540.capture
                ),
                videoTrackPublishDefaults = VideoTrackPublishDefaults(
                    videoEncoding = VideoPreset169.H540.encoding,
                    simulcast = false,
                    degradationPreference = RtpParameters.DegradationPreference.MAINTAIN_FRAMERATE
                )
            )
        )
    }

    DisposableEffect(room) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val prevMode = am?.mode ?: AudioManager.MODE_NORMAL
        val prevSpeaker = am?.isSpeakerphoneOn ?: false
        try {
            am?.mode = AudioManager.MODE_IN_COMMUNICATION
            am?.isSpeakerphoneOn = true
        } catch (_: Exception) {}

        onDispose {
            try {
                room.disconnect()
                room.release()
            } catch (_: Exception) {}
            try {
                am?.isSpeakerphoneOn = prevSpeaker
                am?.mode = prevMode
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(room, hasPermissions, callId) {
        if (!hasPermissions) return@LaunchedEffect

        val eventJob = launch {
            room.events.events.collect { event ->
                when (event) {
                    is RoomEvent.ParticipantConnected -> {
                        isCallConnected = true
                    }
                    is RoomEvent.TrackPublished -> {
                        if (event.participant == room.localParticipant && event.publication.track is VideoTrack) {
                            localVideoTrack = event.publication.track as? VideoTrack
                        }
                    }
                    is RoomEvent.TrackSubscribed -> {
                        val track = event.track
                        if (track is VideoTrack) {
                            remoteVideoTrack = track
                            isCallConnected = true
                        }
                    }
                    is RoomEvent.TrackUnsubscribed -> {
                        if (event.track == remoteVideoTrack) {
                            remoteVideoTrack = null
                        }
                    }
                    is RoomEvent.ParticipantDisconnected -> {
                        if (room.remoteParticipants.isEmpty()) {
                            remoteVideoTrack = null
                        }
                    }
                    is RoomEvent.Disconnected -> {
                        remoteVideoTrack = null
                    }
                    else -> Unit
                }
            }
        }

        try {
            val roomName = "call_$callId"
            val token = LiveKitTokenGenerator.createToken(
                roomName = roomName,
                identity = currentUserId.ifBlank { "user_${System.currentTimeMillis()}" },
                participantName = currentUserId
            )
            room.connect(
                url = BuildConfig.LIVEKIT_URL,
                token = token,
                options = ConnectOptions(
                    autoSubscribe = true
                )
            )

            // Ensure mic and camera are enabled in parallel for minimal startup latency
            coroutineScope {
                launch {
                    try { room.localParticipant.setMicrophoneEnabled(!isMicMuted) } catch (_: Exception) {}
                }
                launch {
                    try {
                        room.localParticipant.setCameraEnabled(!isCameraOff)
                        localVideoTrack = room.localParticipant.getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack
                    } catch (_: Exception) {}
                }
            }

            // Check if the peer already joined and published a video track before us
            val existingRemoteVideo = room.remoteParticipants.values
                .firstOrNull()
                ?.getTrackPublication(Track.Source.CAMERA)
                ?.track as? VideoTrack
            if (existingRemoteVideo != null) {
                remoteVideoTrack = existingRemoteVideo
                isCallConnected = true
            } else if (room.remoteParticipants.isNotEmpty()) {
                isCallConnected = true
            }
        } catch (e: Exception) {
            Log.e("VideoCallScreen", "LiveKit connection failed", e)
            connectionError = e.localizedMessage ?: "Failed to connect video stream"
            eventJob.cancel()
        }
    }

    LaunchedEffect(room, hasPermissions, isMicMuted) {
        if (hasPermissions && room.state == Room.State.CONNECTED) {
            try {
                room.localParticipant.setMicrophoneEnabled(!isMicMuted)
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(room, hasPermissions, isCameraOff) {
        if (hasPermissions && room.state == Room.State.CONNECTED) {
            try {
                room.localParticipant.setCameraEnabled(!isCameraOff)
                localVideoTrack = if (isCameraOff) {
                    null
                } else {
                    room.localParticipant.getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack
                }
            } catch (_: Exception) {}
        }
    }

    BackHandler {
        onSendCallText("CALL_END|$callId")
        onExitCall()
    }

    LaunchedEffect(callId, isCallConnected) {
        if (isCallConnected) {
            while (true) {
                delay(1000L)
                callSeconds += 1
            }
        }
    }

    val allMessages = (messagesState as? UiState.Success<List<ChatMessage>>)?.data ?: emptyList()
    LaunchedEffect(allMessages) {
        allMessages.forEach { m ->
            val isMineMsg = m.senderUid.trim().equals(currentUserId.trim(), ignoreCase = true)
            if (!isMineMsg && m.text.startsWith("CALL_ACCEPT|$callId")) {
                isCallConnected = true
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
            // Full-screen Remote Video View (always mounted so TextureView surface is pre-warmed)
            LiveKitVideoView(
                room = room,
                videoTrack = remoteVideoTrack,
                mirror = false,
                modifier = Modifier.fillMaxSize()
            )

            // Local PiP View (Top-Right)
            if (!isCameraOff && localVideoTrack != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 16.dp, end = 16.dp)
                        .size(width = 104.dp, height = 148.dp)
                ) {
                    LiveKitVideoView(
                        room = room,
                        videoTrack = localVideoTrack,
                        mirror = isFrontCamera,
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
                // Header (Shows Avatar ONLY when remote video is not active yet)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 24.dp)
                ) {
                    if (remoteVideoTrack == null) {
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
                            connectionError != null -> connectionError ?: "Connection error"
                            !hasPermissions -> "Camera & Mic permission required"
                            remoteVideoTrack != null -> String.format(
                                Locale.getDefault(),
                                "%02d:%02d • Live Video Call",
                                callSeconds / 60,
                                callSeconds % 60
                            )
                            isCallConnected -> "Connecting Video Stream..."
                            isOutgoing -> "Calling..."
                            else -> "Connecting..."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                // Control Bar at Bottom: Mic, Switch Camera, Camera, End Call
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Mute/Unmute Mic
                    FilledIconButton(
                        onClick = { isMicMuted = !isMicMuted },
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

                    // Flip Camera (Front/Rear)
                    FilledIconButton(
                        onClick = {
                            scope.launch {
                                val track = room.localParticipant
                                    .getTrackPublication(Track.Source.CAMERA)
                                    ?.track as? LocalVideoTrack
                                val nextPos = if (isFrontCamera) CameraPosition.BACK else CameraPosition.FRONT
                                track?.switchCamera(position = nextPos)
                                isFrontCamera = !isFrontCamera
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Switch Camera",
                            tint = Color.White
                        )
                    }

                    // Camera On/Off
                    FilledIconButton(
                        onClick = { isCameraOff = !isCameraOff },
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

                    // End Call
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
                }
            }
        }
    }
}

@Composable
private fun LiveKitVideoView(
    room: Room,
    videoTrack: VideoTrack?,
    mirror: Boolean,
    modifier: Modifier = Modifier
) {
    var rendererRef by remember { mutableStateOf<TextureViewRenderer?>(null) }
    var attachedTrack by remember { mutableStateOf<VideoTrack?>(null) }

    DisposableEffect(videoTrack, rendererRef) {
        val renderer = rendererRef
        if (renderer != null && videoTrack != null) {
            if (attachedTrack != videoTrack) {
                attachedTrack?.removeRenderer(renderer)
                videoTrack.addRenderer(renderer)
                attachedTrack = videoTrack
            }
        }
        onDispose {
            val r = rendererRef
            val t = attachedTrack
            if (r != null && t != null) {
                try {
                    t.removeRenderer(r)
                } catch (_: Exception) {}
                attachedTrack = null
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureViewRenderer(ctx).apply {
                room.initVideoRenderer(this)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                setMirror(mirror)
                rendererRef = this
            }
        },
        update = { view ->
            view.setMirror(mirror)
        },
        onRelease = { view ->
            try {
                attachedTrack?.removeRenderer(view)
            } catch (_: Exception) {}
            attachedTrack = null
            rendererRef = null
            try {
                view.release()
            } catch (_: Exception) {}
        },
        modifier = modifier
    )
}
