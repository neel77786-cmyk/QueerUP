package com.example.call

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.util.Base64
import org.json.JSONObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.ScreenCapturerAndroid
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

class WebRtcVideoCallManager(
    private val context: Context,
    private val callId: String,
    private val onSendSignal: (String) -> Unit
) {
    val eglBase: EglBase = EglBase.create()

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoCapturer: VideoCapturer? = null
    private var screenCapturer: ScreenCapturerAndroid? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var hasSetRemoteDescription = false
    private val pendingIce = mutableListOf<IceCandidate>()
    private val mainHandler = Handler(Looper.getMainLooper())

    var isScreenSharing: Boolean = false
        private set

    init {
        initFactory()
        createPeerConnection()
    }

    private fun initFactory() {
        try {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                    .createInitializationOptions()
            )
            factory = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true))
                .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase.eglBaseContext))
                .createPeerConnectionFactory()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun createPeerConnection() {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun3.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun4.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:global.stun.twilio.com:3478").createIceServer()
        )
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
            tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.DISABLED
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        try {
            peerConnection = factory?.createPeerConnection(config, object : PeerConnection.Observer {
                override fun onIceCandidate(candidate: IceCandidate) {
                    val json = JSONObject().apply {
                        put("sdpMid", candidate.sdpMid)
                        put("sdpMLineIndex", candidate.sdpMLineIndex)
                        put("sdp", candidate.sdp)
                    }
                    val b64 = Base64.encodeToString(json.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                    mainHandler.post { onSendSignal("WEBRTC_ICE|$callId|$b64") }
                }

                override fun onTrack(transceiver: RtpTransceiver) {
                    val track = transceiver.receiver.track()
                    if (track is VideoTrack) {
                        remoteVideoTrack = track
                        mainHandler.post {
                            remoteRenderer?.let { renderer -> track.addSink(renderer) }
                        }
                    }
                }

                override fun onAddTrack(receiver: RtpReceiver, mediaStreams: Array<out MediaStream>) {
                    val track = receiver.track()
                    if (track is VideoTrack) {
                        remoteVideoTrack = track
                        mainHandler.post {
                            remoteRenderer?.let { renderer -> track.addSink(renderer) }
                        }
                    }
                }

                override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
                override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {}
                override fun onIceConnectionReceivingChange(p0: Boolean) {}
                override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {}
                override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
                override fun onAddStream(p0: MediaStream?) {}
                override fun onRemoveStream(p0: MediaStream?) {}
                override fun onDataChannel(p0: DataChannel?) {}
                override fun onRenegotiationNeeded() {}
            })
        } catch (e: Exception) {
            e.printStackTrace()
        }

        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.mode = AudioManager.MODE_IN_COMMUNICATION
            am?.isSpeakerphoneOn = true
        } catch (_: Exception) {}
        startLocalMedia()
    }

    private fun startLocalMedia() {
        try {
            val f = factory ?: return
            val audioConstraints = MediaConstraints()
            audioSource = f.createAudioSource(audioConstraints)
            localAudioTrack = f.createAudioTrack("ARDAMSa0", audioSource).apply { setEnabled(true) }
            localAudioTrack?.let { peerConnection?.addTrack(it, listOf("ARDAMS")) }

            videoCapturer = createFrontCapturer()
            val capturer = videoCapturer
            if (capturer != null) {
                surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
                videoSource = f.createVideoSource(capturer.isScreencast)
                capturer.initialize(surfaceTextureHelper, context.applicationContext, videoSource?.capturerObserver)
                try {
                    capturer.startCapture(640, 480, 24)
                } catch (_: Exception) {}

                localVideoTrack = f.createVideoTrack("ARDAMSv0", videoSource).apply { setEnabled(true) }
                localVideoTrack?.let { track ->
                    peerConnection?.addTrack(track, listOf("ARDAMS"))
                    localRenderer?.let { renderer -> track.addSink(renderer) }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun createFrontCapturer(): CameraVideoCapturer? {
        return try {
            val enumerator = if (Camera2Enumerator.isSupported(context)) {
                Camera2Enumerator(context)
            } else {
                Camera1Enumerator(true)
            }
            val front = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
                ?: enumerator.deviceNames.firstOrNull()
            front?.let {
                enumerator.createCapturer(it, object : CameraVideoCapturer.CameraEventsHandler {
                    override fun onCameraError(p0: String?) {}
                    override fun onCameraDisconnected() {}
                    override fun onCameraFreezed(p0: String?) {}
                    override fun onCameraOpening(p0: String?) {}
                    override fun onFirstFrameAvailable() {}
                    override fun onCameraClosed() {}
                })
            }
        } catch (_: Exception) {
            null
        }
    }

    fun startScreenShare(permissionResultData: Intent): Boolean {
        return try {
            try { videoCapturer?.stopCapture() } catch (_: Exception) {}
            try { videoCapturer?.dispose() } catch (_: Exception) {}
            videoCapturer = null

            val capturer = ScreenCapturerAndroid(permissionResultData, object : MediaProjection.Callback() {
                override fun onStop() {
                    mainHandler.post { stopScreenShare() }
                }
            })
            screenCapturer = capturer
            videoCapturer = capturer

            if (surfaceTextureHelper == null) {
                surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
            }
            videoSource?.adaptOutputFormat(720, 1280, 15)
            capturer.initialize(surfaceTextureHelper, context.applicationContext, videoSource?.capturerObserver)
            capturer.startCapture(720, 1280, 15)
            isScreenSharing = true
            true
        } catch (e: Exception) {
            e.printStackTrace()
            stopScreenShare()
            false
        }
    }

    fun stopScreenShare() {
        try {
            if (!isScreenSharing && screenCapturer == null) return
            try { screenCapturer?.stopCapture() } catch (_: Exception) {}
            try { screenCapturer?.dispose() } catch (_: Exception) {}
            screenCapturer = null
            videoCapturer = null
            isScreenSharing = false

            val capturer = createFrontCapturer()
            if (capturer != null) {
                videoCapturer = capturer
                videoSource?.adaptOutputFormat(640, 480, 24)
                capturer.initialize(surfaceTextureHelper, context.applicationContext, videoSource?.capturerObserver)
                try {
                    capturer.startCapture(640, 480, 24)
                } catch (_: Exception) {}
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        localRenderer = renderer
        localVideoTrack?.addSink(renderer)
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        remoteRenderer = renderer
        remoteVideoTrack?.addSink(renderer)
    }

    fun createAndSendOffer() {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
        }
        peerConnection?.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription) {
                peerConnection?.setLocalDescription(SimpleSdpObserver(), desc)
                val b64 = Base64.encodeToString(desc.description.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                mainHandler.post { onSendSignal("WEBRTC_OFFER|$callId|$b64") }
            }
        }, constraints)
    }

    fun onRemoteOfferReceived(sdpBase64: String) {
        try {
            val sdp = String(Base64.decode(sdpBase64, Base64.NO_WRAP), Charsets.UTF_8)
            val desc = SessionDescription(SessionDescription.Type.OFFER, sdp)
            peerConnection?.setRemoteDescription(object : SimpleSdpObserver() {
                override fun onSetSuccess() {
                    hasSetRemoteDescription = true
                    flushPendingIce()
                    val constraints = MediaConstraints().apply {
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                    }
                    peerConnection?.createAnswer(object : SimpleSdpObserver() {
                        override fun onCreateSuccess(ans: SessionDescription) {
                            peerConnection?.setLocalDescription(SimpleSdpObserver(), ans)
                            val b64 = Base64.encodeToString(ans.description.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                            mainHandler.post { onSendSignal("WEBRTC_ANSWER|$callId|$b64") }
                        }
                    }, constraints)
                }
            }, desc)
        } catch (_: Exception) {}
    }

    fun onRemoteAnswerReceived(sdpBase64: String) {
        try {
            val sdp = String(Base64.decode(sdpBase64, Base64.NO_WRAP), Charsets.UTF_8)
            val desc = SessionDescription(SessionDescription.Type.ANSWER, sdp)
            peerConnection?.setRemoteDescription(object : SimpleSdpObserver() {
                override fun onSetSuccess() {
                    hasSetRemoteDescription = true
                    flushPendingIce()
                }
            }, desc)
        } catch (_: Exception) {}
    }

    fun onRemoteIceReceived(candidateBase64: String) {
        try {
            val json = JSONObject(String(Base64.decode(candidateBase64, Base64.NO_WRAP), Charsets.UTF_8))
            val candidate = IceCandidate(
                json.getString("sdpMid"),
                json.getInt("sdpMLineIndex"),
                json.getString("sdp")
            )
            if (hasSetRemoteDescription) {
                peerConnection?.addIceCandidate(candidate)
            } else {
                pendingIce.add(candidate)
            }
        } catch (_: Exception) {}
    }

    private fun flushPendingIce() {
        pendingIce.forEach { peerConnection?.addIceCandidate(it) }
        pendingIce.clear()
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun setCameraEnabled(enabled: Boolean) {
        localVideoTrack?.setEnabled(enabled)
    }

    fun release() {
        try {
            localRenderer?.let { r ->
                try { localVideoTrack?.removeSink(r) } catch (_: Exception) {}
            }
            localRenderer = null
            remoteRenderer?.let { r ->
                try { remoteVideoTrack?.removeSink(r) } catch (_: Exception) {}
            }
            remoteRenderer = null
            try { screenCapturer?.stopCapture() } catch (_: Exception) {}
            try { screenCapturer?.dispose() } catch (_: Exception) {}
            screenCapturer = null
            try { videoCapturer?.stopCapture() } catch (_: Exception) {}
            try { videoCapturer?.dispose() } catch (_: Exception) {}
            videoCapturer = null
            try { surfaceTextureHelper?.dispose() } catch (_: Exception) {}
            surfaceTextureHelper = null
            try { peerConnection?.close() } catch (_: Exception) {}
            try { peerConnection?.dispose() } catch (_: Exception) {}
            peerConnection = null
            try { localVideoTrack?.dispose() } catch (_: Exception) {}
            localVideoTrack = null
            try { localAudioTrack?.dispose() } catch (_: Exception) {}
            localAudioTrack = null
            try { videoSource?.dispose() } catch (_: Exception) {}
            videoSource = null
            try { audioSource?.dispose() } catch (_: Exception) {}
            audioSource = null
            try { factory?.dispose() } catch (_: Exception) {}
            factory = null
            try { eglBase.release() } catch (_: Exception) {}
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.isSpeakerphoneOn = false
            am?.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {}
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(p0: SessionDescription) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(p0: String?) {}
        override fun onSetFailure(p0: String?) {}
    }
}
