package com.neel.UpQueer.call

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import org.json.JSONArray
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
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SoftwareVideoDecoderFactory
import org.webrtc.SoftwareVideoEncoderFactory
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoCodecInfo
import org.webrtc.VideoDecoder
import org.webrtc.VideoDecoderFactory
import org.webrtc.VideoEncoder
import org.webrtc.VideoEncoderFactory
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

class WebRtcVideoCallManager(
    private val context: Context,
    private val callId: String,
    private val onSendSignal: (String) -> Unit
) {
    companion object {
        private const val TAG = "WebRtcVideoCallManager"
    }

    val eglBase: EglBase = EglBase.create()

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var cameraCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var remoteVideoTrack: VideoTrack? = null

    private var hasSetRemoteDescription = false
    private val pendingIce = mutableListOf<IceCandidate>()
    private val outgoingIceQueue = mutableListOf<IceCandidate>()
    private var iceBatchRunnable: Runnable? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    var onIceStateChanged: ((PeerConnection.IceConnectionState) -> Unit)? = null
    var onRemoteVideoTrackReceived: ((VideoTrack) -> Unit)? = null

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

            val hwEncoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
            val swEncoderFactory = SoftwareVideoEncoderFactory()
            val encoderFactory = object : VideoEncoderFactory {
                override fun createEncoder(info: VideoCodecInfo?): VideoEncoder? {
                    return hwEncoderFactory.createEncoder(info) ?: swEncoderFactory.createEncoder(info)
                }

                override fun getSupportedCodecs(): Array<VideoCodecInfo> {
                    val list = mutableListOf<VideoCodecInfo>()
                    list.addAll(hwEncoderFactory.supportedCodecs)
                    for (c in swEncoderFactory.supportedCodecs) {
                        if (list.none { it.name.equals(c.name, ignoreCase = true) }) {
                            list.add(c)
                        }
                    }
                    return list.toTypedArray()
                }
            }

            val hwDecoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
            val swDecoderFactory = SoftwareVideoDecoderFactory()
            val decoderFactory = object : VideoDecoderFactory {
                override fun createDecoder(info: VideoCodecInfo?): VideoDecoder? {
                    return hwDecoderFactory.createDecoder(info) ?: swDecoderFactory.createDecoder(info)
                }

                override fun getSupportedCodecs(): Array<VideoCodecInfo> {
                    val list = mutableListOf<VideoCodecInfo>()
                    list.addAll(hwDecoderFactory.supportedCodecs)
                    for (c in swDecoderFactory.supportedCodecs) {
                        if (list.none { it.name.equals(c.name, ignoreCase = true) }) {
                            list.add(c)
                        }
                    }
                    return list.toTypedArray()
                }
            }

            factory = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize PeerConnectionFactory", e)
        }
    }

    private fun createPeerConnection() {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun3.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun4.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:global.stun.twilio.com:3478").createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:80")
                .setUsername("openrelay")
                .setPassword("openrelay")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443")
                .setUsername("openrelay")
                .setPassword("openrelay")
                .createIceServer(),
            PeerConnection.IceServer.builder("turns:openrelay.metered.ca:443?transport=tcp")
                .setUsername("openrelay")
                .setPassword("openrelay")
                .createIceServer()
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
                    queueOutgoingIce(candidate)
                }

                override fun onTrack(transceiver: RtpTransceiver) {
                    val track = transceiver.receiver.track()
                    if (track is VideoTrack) {
                        track.setEnabled(true)
                        remoteVideoTrack = track
                        mainHandler.post {
                            remoteRenderer?.let { renderer ->
                                try { track.removeSink(renderer) } catch (_: Exception) {}
                                track.addSink(renderer)
                            }
                            onRemoteVideoTrackReceived?.invoke(track)
                        }
                    }
                }

                override fun onAddTrack(receiver: RtpReceiver, mediaStreams: Array<out MediaStream>) {
                    val track = receiver.track()
                    if (track is VideoTrack) {
                        track.setEnabled(true)
                        remoteVideoTrack = track
                        mainHandler.post {
                            remoteRenderer?.let { renderer ->
                                try { track.removeSink(renderer) } catch (_: Exception) {}
                                track.addSink(renderer)
                            }
                            onRemoteVideoTrackReceived?.invoke(track)
                        }
                    }
                }

                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                    Log.d(TAG, "onIceConnectionChange: $state")
                    if (state != null) {
                        mainHandler.post {
                            onIceStateChanged?.invoke(state)
                        }
                    }
                }

                override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
                override fun onIceConnectionReceivingChange(p0: Boolean) {}
                override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {}
                override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
                override fun onAddStream(p0: MediaStream?) {}
                override fun onRemoveStream(p0: MediaStream?) {}
                override fun onDataChannel(p0: DataChannel?) {}
                override fun onRenegotiationNeeded() {}
            })
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create PeerConnection", e)
        }

        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.mode = AudioManager.MODE_IN_COMMUNICATION
            am?.isSpeakerphoneOn = true
        } catch (_: Exception) {}

        startLocalMedia()
    }

    private fun queueOutgoingIce(candidate: IceCandidate) {
        synchronized(outgoingIceQueue) {
            outgoingIceQueue.add(candidate)
        }
        iceBatchRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable {
            val listToSend = synchronized(outgoingIceQueue) {
                val copy = ArrayList(outgoingIceQueue)
                outgoingIceQueue.clear()
                copy
            }
            if (listToSend.isNotEmpty()) {
                val array = JSONArray()
                for (c in listToSend) {
                    array.put(JSONObject().apply {
                        put("sdpMid", c.sdpMid)
                        put("sdpMLineIndex", c.sdpMLineIndex)
                        put("sdp", c.sdp)
                    })
                }
                val b64 = Base64.encodeToString(array.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                onSendSignal("WEBRTC_ICE_BATCH|$callId|$b64")
            }
        }
        iceBatchRunnable = runnable
        mainHandler.postDelayed(runnable, 150L)
    }

    private fun startLocalMedia() {
        try {
            val f = factory ?: return
            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            }
            audioSource = f.createAudioSource(audioConstraints)
            localAudioTrack = f.createAudioTrack("ARDAMSa0", audioSource).apply { setEnabled(true) }
            localAudioTrack?.let { peerConnection?.addTrack(it, listOf("ARDAMS")) }

            cameraCapturer = createFrontCapturer()
            val capturer = cameraCapturer
            if (capturer != null) {
                surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
                videoSource = f.createVideoSource(capturer.isScreencast)
                capturer.initialize(surfaceTextureHelper, context.applicationContext, videoSource?.capturerObserver)
                try {
                    capturer.startCapture(640, 480, 30)
                } catch (_: Exception) {
                    try { capturer.startCapture(320, 240, 15) } catch (_: Exception) {}
                }

                localVideoTrack = f.createVideoTrack("ARDAMSv0", videoSource).apply { setEnabled(true) }
                localVideoTrack?.let { track ->
                    peerConnection?.addTrack(track, listOf("ARDAMS"))
                    localRenderer?.let { renderer -> track.addSink(renderer) }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start local media", e)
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

    fun switchCamera() {
        try {
            cameraCapturer?.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
                override fun onCameraSwitchDone(isFrontCamera: Boolean) {}
                override fun onCameraSwitchError(error: String?) {}
            })
        } catch (_: Exception) {}
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        localRenderer = renderer
        localVideoTrack?.let { track ->
            try { track.removeSink(renderer) } catch (_: Exception) {}
            track.addSink(renderer)
        }
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        remoteRenderer = renderer
        remoteVideoTrack?.let { track ->
            try { track.removeSink(renderer) } catch (_: Exception) {}
            track.addSink(renderer)
        }
    }

    fun createAndSendOffer() {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
        }
        peerConnection?.createOffer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription) {
                peerConnection?.setLocalDescription(object : SdpObserver {
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onSetSuccess() {
                        val b64 = Base64.encodeToString(desc.description.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                        mainHandler.post { onSendSignal("WEBRTC_OFFER|$callId|$b64") }
                    }
                    override fun onCreateFailure(err: String?) { Log.e(TAG, "setLocalDescription failure: $err") }
                    override fun onSetFailure(err: String?) { Log.e(TAG, "setLocalDescription set failure: $err") }
                }, desc)
            }

            override fun onSetSuccess() {}
            override fun onCreateFailure(err: String?) { Log.e(TAG, "createOffer failure: $err") }
            override fun onSetFailure(err: String?) { Log.e(TAG, "createOffer set failure: $err") }
        }, constraints)
    }

    fun onRemoteOfferReceived(sdpBase64: String) {
        try {
            val sdp = String(Base64.decode(sdpBase64, Base64.NO_WRAP), Charsets.UTF_8)
            val desc = SessionDescription(SessionDescription.Type.OFFER, sdp)
            peerConnection?.setRemoteDescription(object : SdpObserver {
                override fun onCreateSuccess(p0: SessionDescription?) {}
                override fun onSetSuccess() {
                    hasSetRemoteDescription = true
                    flushPendingIce()
                    val constraints = MediaConstraints().apply {
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                    }
                    peerConnection?.createAnswer(object : SdpObserver {
                        override fun onCreateSuccess(ans: SessionDescription) {
                            peerConnection?.setLocalDescription(object : SdpObserver {
                                override fun onCreateSuccess(p0: SessionDescription?) {}
                                override fun onSetSuccess() {
                                    val b64 = Base64.encodeToString(ans.description.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                                    mainHandler.post { onSendSignal("WEBRTC_ANSWER|$callId|$b64") }
                                }
                                override fun onCreateFailure(err: String?) { Log.e(TAG, "Answer setLocalDescription failure: $err") }
                                override fun onSetFailure(err: String?) { Log.e(TAG, "Answer setLocalDescription set failure: $err") }
                            }, ans)
                        }

                        override fun onSetSuccess() {}
                        override fun onCreateFailure(err: String?) { Log.e(TAG, "createAnswer failure: $err") }
                        override fun onSetFailure(err: String?) { Log.e(TAG, "createAnswer set failure: $err") }
                    }, constraints)
                }

                override fun onCreateFailure(err: String?) { Log.e(TAG, "setRemoteDescription failure: $err") }
                override fun onSetFailure(err: String?) { Log.e(TAG, "setRemoteDescription set failure: $err") }
            }, desc)
        } catch (e: Exception) {
            Log.e(TAG, "onRemoteOfferReceived error", e)
        }
    }

    fun onRemoteAnswerReceived(sdpBase64: String) {
        try {
            val sdp = String(Base64.decode(sdpBase64, Base64.NO_WRAP), Charsets.UTF_8)
            val desc = SessionDescription(SessionDescription.Type.ANSWER, sdp)
            peerConnection?.setRemoteDescription(object : SdpObserver {
                override fun onCreateSuccess(p0: SessionDescription?) {}
                override fun onSetSuccess() {
                    hasSetRemoteDescription = true
                    flushPendingIce()
                }

                override fun onCreateFailure(err: String?) { Log.e(TAG, "setRemoteDescription Answer failure: $err") }
                override fun onSetFailure(err: String?) { Log.e(TAG, "setRemoteDescription Answer set failure: $err") }
            }, desc)
        } catch (e: Exception) {
            Log.e(TAG, "onRemoteAnswerReceived error", e)
        }
    }

    fun onRemoteIceReceived(candidateBase64: String) {
        try {
            val raw = String(Base64.decode(candidateBase64, Base64.NO_WRAP), Charsets.UTF_8)
            if (raw.startsWith("[")) {
                val array = JSONArray(raw)
                for (i in 0 until array.length()) {
                    val json = array.getJSONObject(i)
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
                }
            } else {
                val json = JSONObject(raw)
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
            }
        } catch (e: Exception) {
            Log.e(TAG, "onRemoteIceReceived error", e)
        }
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
            iceBatchRunnable?.let { mainHandler.removeCallbacks(it) }
            iceBatchRunnable = null
            localRenderer?.let { r ->
                try { localVideoTrack?.removeSink(r) } catch (_: Exception) {}
            }
            localRenderer = null
            remoteRenderer?.let { r ->
                try { remoteVideoTrack?.removeSink(r) } catch (_: Exception) {}
            }
            remoteRenderer = null
            try { cameraCapturer?.stopCapture() } catch (_: Exception) {}
            try { cameraCapturer?.dispose() } catch (_: Exception) {}
            cameraCapturer = null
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
        } catch (e: Exception) {
            Log.e(TAG, "Error in release", e)
        }
    }
}
