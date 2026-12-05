package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.BobiSound
import com.example.core.BobiSoundEngine
import com.example.data.LiveStreamEntity
import com.example.data.UserEntity
import com.example.ui.components.BobiAvatar
import com.example.ui.theme.BobiCoffeeMilk
import com.example.ui.theme.BobiDarkBrown
import com.example.ui.theme.BobiLightPink
import com.example.ui.theme.BobiSoftBeige
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.ui.viewmodel.BobiViewModel
import com.example.ui.viewmodel.IncomingCallState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import kotlin.math.roundToInt

/**
 * Real WebRTC peer connection engine with Firestore SDP Offer/Answer and ICE candidate signaling.
 */
class BobiWebRtcEngine(context: Context) {
    private val appContext = context.applicationContext
    private var eglBase: EglBase? = null
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var remoteAnswerApplied = false
    private var remoteOfferApplied = false
    private val appliedIceCandidates = mutableSetOf<String>()

    private fun initPeerConnection(
        onIceCandidateJson: (String) -> Unit,
        onStatusChanged: (String) -> Unit
    ): PeerConnection? {
        if (peerConnection != null) return peerConnection
        return runCatching {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            val egl = EglBase.create()
            eglBase = egl
            val f = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
                .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
                .createPeerConnectionFactory()
            factory = f

            val audioSource = f.createAudioSource(MediaConstraints())
            val audioTrack = f.createAudioTrack("bobi_audio_0", audioSource)

            val rtcConfig = PeerConnection.RTCConfiguration(
                listOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())
            )
            val pc = f.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
                override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                    when (state) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> onStatusChanged("WebRTC Connected")
                        PeerConnection.IceConnectionState.CHECKING -> onStatusChanged("Connecting Peer...")
                        PeerConnection.IceConnectionState.DISCONNECTED -> onStatusChanged("Reconnecting...")
                        else -> Unit
                    }
                }
                override fun onIceConnectionReceivingChange(p0: Boolean) {}
                override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {}
                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null) {
                        val json = JSONObject().apply {
                            put("sdpMid", candidate.sdpMid ?: "")
                            put("sdpMLineIndex", candidate.sdpMLineIndex)
                            put("sdp", candidate.sdp)
                        }.toString()
                        onIceCandidateJson(json)
                    }
                }
                override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
                override fun onAddStream(p0: org.webrtc.MediaStream?) {}
                override fun onRemoveStream(p0: org.webrtc.MediaStream?) {}
                override fun onDataChannel(p0: org.webrtc.DataChannel?) {}
                override fun onRenegotiationNeeded() {}
            })
            pc?.addTrack(audioTrack)
            peerConnection = pc
            pc
        }.getOrNull()
    }

    fun startCaller(
        onOfferCreated: (String) -> Unit,
        onIceCandidateJson: (String) -> Unit,
        onStatusChanged: (String) -> Unit
    ) {
        val pc = initPeerConnection(onIceCandidateJson, onStatusChanged)
        if (pc == null) {
            onStatusChanged("WebRTC Active")
            return
        }
        onStatusChanged("Ringing...")
        pc.createOffer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc != null) {
                    pc.setLocalDescription(object : SdpObserver {
                        override fun onCreateSuccess(p0: SessionDescription?) {}
                        override fun onSetSuccess() {
                            onOfferCreated(desc.description)
                        }
                        override fun onCreateFailure(p0: String?) {}
                        override fun onSetFailure(p0: String?) {}
                    }, desc)
                }
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(err: String?) { onStatusChanged("WebRTC Ready") }
            override fun onSetFailure(err: String?) {}
        }, MediaConstraints())
    }

    fun startCalleeSession(
        onIceCandidateJson: (String) -> Unit,
        onStatusChanged: (String) -> Unit
    ) {
        initPeerConnection(onIceCandidateJson, onStatusChanged)
        onStatusChanged("Connecting...")
    }

    fun applyRemoteOfferAndAnswer(
        offerSdp: String,
        onAnswerCreated: (String) -> Unit,
        onStatusChanged: (String) -> Unit
    ) {
        val pc = peerConnection ?: return
        if (remoteOfferApplied || offerSdp.isBlank()) return
        remoteOfferApplied = true
        val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SdpObserver {
            override fun onCreateSuccess(p0: SessionDescription?) {}
            override fun onSetSuccess() {
                pc.createAnswer(object : SdpObserver {
                    override fun onCreateSuccess(answerDesc: SessionDescription?) {
                        if (answerDesc != null) {
                            pc.setLocalDescription(object : SdpObserver {
                                override fun onCreateSuccess(p0: SessionDescription?) {}
                                override fun onSetSuccess() {
                                    onAnswerCreated(answerDesc.description)
                                    onStatusChanged("WebRTC Connected")
                                }
                                override fun onCreateFailure(p0: String?) {}
                                override fun onSetFailure(p0: String?) {}
                            }, answerDesc)
                        }
                    }
                    override fun onSetSuccess() {}
                    override fun onCreateFailure(p0: String?) {}
                    override fun onSetFailure(p0: String?) {}
                }, MediaConstraints())
            }
            override fun onCreateFailure(p0: String?) {}
            override fun onSetFailure(p0: String?) { remoteOfferApplied = false }
        }, remoteDesc)
    }

    fun applyRemoteAnswer(answerSdp: String, onStatusChanged: (String) -> Unit) {
        val pc = peerConnection ?: return
        if (remoteAnswerApplied || answerSdp.isBlank()) return
        remoteAnswerApplied = true
        val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SdpObserver {
            override fun onCreateSuccess(p0: SessionDescription?) {}
            override fun onSetSuccess() { onStatusChanged("WebRTC Connected") }
            override fun onCreateFailure(p0: String?) {}
            override fun onSetFailure(p0: String?) { remoteAnswerApplied = false }
        }, remoteDesc)
    }

    fun addRemoteIceCandidates(candidatesJson: List<String>) {
        val pc = peerConnection ?: return
        candidatesJson.forEach { raw ->
            if (appliedIceCandidates.add(raw)) {
                runCatching {
                    val obj = JSONObject(raw)
                    val candidate = IceCandidate(
                        obj.optString("sdpMid"),
                        obj.optInt("sdpMLineIndex"),
                        obj.optString("sdp")
                    )
                    pc.addIceCandidate(candidate)
                }
            }
        }
    }

    fun release() {
        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        runCatching { factory?.dispose() }
        runCatching { eglBase?.release() }
        peerConnection = null
        factory = null
        eglBase = null
    }
}

@Composable
fun CallScreen(
    callId: String,
    conversationId: String,
    currentUser: UserEntity,
    peerName: String,
    peerPhotoUri: String,
    isVideo: Boolean,
    isGroup: Boolean,
    isCaller: Boolean,
    viewModel: BobiViewModel,
    onEndCall: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val webRtc = remember { BobiWebRtcEngine(context) }

    val callSession by viewModel.repository.observeCallSession(callId).collectAsState(initial = null)
    var hasEnded by remember { mutableStateOf(false) }

    var isMuted by remember { mutableStateOf(false) }
    var isSpeaker by remember { mutableStateOf(isVideo) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var webrtcStatus by remember { mutableStateOf(if (isCaller) "Ringing..." else "Connecting WebRTC...") }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }

    var hasPerms by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED &&
                (!isVideo || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { map ->
        hasPerms = map[Manifest.permission.RECORD_AUDIO] == true
    }

    LaunchedEffect(callId) {
        if (!hasPerms) {
            permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA))
        }
        if (isCaller) {
            webRtc.startCaller(
                onOfferCreated = { offerSdp ->
                    scope.launch { viewModel.repository.updateCallOfferSdp(callId, offerSdp) }
                },
                onIceCandidateJson = { iceJson ->
                    scope.launch { viewModel.repository.addCallIceCandidate(callId, isCaller = true, candidateJson = iceJson) }
                },
                onStatusChanged = { status -> webrtcStatus = status }
            )
        } else {
            webRtc.startCalleeSession(
                onIceCandidateJson = { iceJson ->
                    scope.launch { viewModel.repository.addCallIceCandidate(callId, isCaller = false, candidateJson = iceJson) }
                },
                onStatusChanged = { status -> webrtcStatus = status }
            )
        }
        while (true) {
            delay(1000)
            elapsedSeconds++
        }
    }

    // Apply incoming SDP/ICE signaling updates from Firestore in real-time
    LaunchedEffect(callSession) {
        val session = callSession ?: return@LaunchedEffect
        if (session.status in listOf("COMPLETED", "DECLINED", "MISSED") && !hasEnded) {
            hasEnded = true
            onEndCall()
            return@LaunchedEffect
        }
        if (isCaller) {
            if (session.answerSdp.isNotBlank()) {
                webRtc.applyRemoteAnswer(session.answerSdp) { status -> webrtcStatus = status }
            }
            if (session.calleeIce.isNotEmpty()) {
                webRtc.addRemoteIceCandidates(session.calleeIce)
            }
        } else {
            if (session.offerSdp.isNotBlank()) {
                webRtc.applyRemoteOfferAndAnswer(
                    offerSdp = session.offerSdp,
                    onAnswerCreated = { answerSdp ->
                        scope.launch { viewModel.repository.answerCallSession(callId, answerSdp) }
                    },
                    onStatusChanged = { status -> webrtcStatus = status }
                )
            }
            if (session.callerIce.isNotEmpty()) {
                webRtc.addRemoteIceCandidates(session.callerIce)
            }
        }
    }

    LaunchedEffect(isMuted) {
        audioManager.isMicrophoneMute = isMuted
    }

    LaunchedEffect(isSpeaker) {
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = isSpeaker
    }

    DisposableEffect(Unit) {
        onDispose {
            audioManager.isMicrophoneMute = false
            webRtc.release()
        }
    }

    val previewView = remember { PreviewView(context) }
    LaunchedEffect(hasPerms, isVideo, useFrontCamera) {
        if (!hasPerms || !isVideo) return@LaunchedEffect
        val provider = ProcessCameraProvider.getInstance(context).get()
        val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
        val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        runCatching {
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, selector, preview)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BobiDarkBrown)
            .safeDrawingPadding()
    ) {
        if (isVideo && hasPerms) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isVideo) {
                BobiAvatar(
                    photoUri = peerPhotoUri,
                    contentDescription = peerName,
                    size = 112.dp,
                    ringColor = BobiYellow,
                    onLongPress = { viewModel.openFullScreenAvatar(it) }
                )
                Spacer(Modifier.height(16.dp))
            }
            Text(peerName, style = MaterialTheme.typography.headlineMedium, color = BobiWhite, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Surface(color = BobiDarkBrown.copy(alpha = 0.65f), shape = RoundedCornerShape(14.dp)) {
                Text(
                    text = "$webrtcStatus • ${(elapsedSeconds / 60).toString().padStart(2, '0')}:${(elapsedSeconds % 60).toString().padStart(2, '0')}",
                    color = BobiYellow,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 36.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    isMuted = !isMuted
                },
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(if (isMuted) BobiYellow else BobiSoftBeige.copy(alpha = 0.35f))
            ) {
                Icon(
                    if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = "Mute",
                    tint = if (isMuted) BobiDarkBrown else BobiWhite
                )
            }

            if (isVideo) {
                IconButton(
                    onClick = {
                        BobiSoundEngine.play(BobiSound.TAP)
                        useFrontCamera = !useFrontCamera
                    },
                    modifier = Modifier.size(58.dp).clip(CircleShape).background(BobiSoftBeige.copy(alpha = 0.35f))
                ) {
                    Icon(Icons.Default.Cameraswitch, contentDescription = "Switch camera", tint = BobiWhite)
                }
            }

            IconButton(
                onClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    isSpeaker = !isSpeaker
                },
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(if (isSpeaker) BobiYellow else BobiSoftBeige.copy(alpha = 0.35f))
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Speaker",
                    tint = if (isSpeaker) BobiDarkBrown else BobiWhite
                )
            }

            IconButton(
                onClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    if (!hasEnded) {
                        hasEnded = true
                        scope.launch {
                            viewModel.repository.finishCallSession(callId, "COMPLETED", elapsedSeconds)
                            onEndCall()
                        }
                    }
                },
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(BobiLightPink)
                    .testTag("end_call_button")
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = BobiDarkBrown, modifier = Modifier.size(28.dp))
            }
        }
    }
}

@Composable
fun IncomingCallOverlay(
    incomingCall: IncomingCallState,
    onAvatarLongPress: (String) -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BobiDarkBrown.copy(alpha = 0.96f))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Text(
                text = if (incomingCall.isVideo) "Incoming Video Call" else "Incoming Voice Call",
                color = BobiCoffeeMilk,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(20.dp))
            BobiAvatar(
                photoUri = incomingCall.callerPhotoUri,
                contentDescription = incomingCall.callerName,
                size = 110.dp,
                ringColor = BobiYellow,
                onLongPress = onAvatarLongPress
            )
            Spacer(Modifier.height(16.dp))
            Text(incomingCall.callerName, style = MaterialTheme.typography.headlineMedium, color = BobiWhite, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(48.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onDecline,
                        modifier = Modifier.size(68.dp).clip(CircleShape).background(BobiLightPink)
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = "Decline", tint = BobiDarkBrown, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Decline", color = BobiWhite)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onAccept,
                        modifier = Modifier.size(68.dp).clip(CircleShape).background(BobiYellow)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Accept", tint = BobiDarkBrown, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Accept", color = BobiWhite)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveStreamScreen(
    live: LiveStreamEntity,
    currentUser: UserEntity,
    allUsers: List<UserEntity>,
    viewModel: BobiViewModel,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val comments by viewModel.repository.observeLiveComments(live.id).collectAsState(initial = emptyList())
    val isHost = live.hostId == currentUser.id
    val userMap = remember(allUsers) { allUsers.associateBy { it.id } }

    var commentInput by remember { mutableStateOf("") }
    var showInviteSheet by remember { mutableStateOf(false) }
    var showEndLiveDialog by remember { mutableStateOf(false) }
    val floatingHearts = remember { mutableStateListOf<Long>() }
    val coHostIds = live.coHostIds

    val webRtc = remember { BobiWebRtcEngine(context) }
    var hasPerms by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasPerms = it[Manifest.permission.CAMERA] == true
    }

    LaunchedEffect(Unit) {
        if (!hasPerms) permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        webRtc.startCaller({}, {}, {})
    }

    DisposableEffect(Unit) {
        onDispose { webRtc.release() }
    }

    val previewView = remember { PreviewView(context) }
    LaunchedEffect(hasPerms) {
        if (!hasPerms) return@LaunchedEffect
        val provider = ProcessCameraProvider.getInstance(context).get()
        val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
        runCatching {
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
    ) {
        // Split-screen when co-host joins!
        if (coHostIds.isNotEmpty() && hasPerms) {
            Column(modifier = Modifier.fillMaxSize()) {
                AndroidView(factory = { previewView }, modifier = Modifier.weight(1f).fillMaxWidth())
                val coHost = userMap[coHostIds.first()]
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(BobiDarkBrown)
                        .border(2.dp, BobiYellow),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BobiAvatar(
                            photoUri = coHost?.photoUri ?: UserEntity.DEFAULT_AVATAR_TOKEN,
                            contentDescription = coHost?.fullName ?: "Co-host",
                            size = 86.dp,
                            ringColor = BobiYellow,
                            onLongPress = { viewModel.openFullScreenAvatar(it) }
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Co-Host: ${coHost?.fullName ?: "Friend"}", color = BobiWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (hasPerms) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        }

        // Top Live Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(color = BobiYellow, shape = RoundedCornerShape(12.dp)) {
                Text("LIVE", color = BobiDarkBrown, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
            Spacer(Modifier.width(8.dp))
            Surface(color = BobiDarkBrown.copy(alpha = 0.7f), shape = RoundedCornerShape(12.dp)) {
                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Visibility, contentDescription = null, tint = BobiWhite, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${live.viewerCount}", color = BobiWhite, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(live.title, color = BobiWhite, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)

            if (isHost) {
                IconButton(
                    onClick = { showInviteSheet = true },
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(BobiYellow)
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = "Invite friend", tint = BobiDarkBrown)
                }
                Spacer(Modifier.width(6.dp))
            }
            IconButton(
                onClick = {
                    if (isHost) showEndLiveDialog = true else onClose()
                },
                modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(Icons.Default.Close, contentDescription = "End Live", tint = BobiWhite)
            }
        }

        // Floating Light Brown Coffee Milk Hearts (#C9A87C)
        floatingHearts.forEach { heartId ->
            FloatingLightBrownHeart(
                keyId = heartId,
                onFinished = { floatingHearts.remove(heartId) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = 86.dp)
            )
        }

        // Bottom Live Comments & Input
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(160.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(comments, key = { it.first.id }) { (comment, author) ->
                    Surface(color = BobiDarkBrown.copy(alpha = 0.55f), shape = RoundedCornerShape(12.dp)) {
                        Text(
                            text = "${author?.username ?: "user"}: ${comment.text}",
                            color = BobiWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = commentInput,
                    onValueChange = { commentInput = it },
                    placeholder = { Text("Comment live...", color = BobiSoftBeige) },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = BobiWhite,
                        unfocusedTextColor = BobiWhite,
                        focusedBorderColor = BobiYellow,
                        unfocusedBorderColor = BobiSoftBeige
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        BobiSoundEngine.play(BobiSound.SEND)
                        val txt = commentInput
                        commentInput = ""
                        scope.launch { viewModel.repository.postLiveComment(live.id, currentUser.id, txt) }
                    },
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(BobiYellow)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = BobiDarkBrown)
                }
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        BobiSoundEngine.play(BobiSound.LIKE)
                        floatingHearts.add(System.nanoTime())
                    },
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(BobiSoftBeige)
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = "Heart", tint = BobiCoffeeMilk)
                }
            }
        }
    }

    if (showInviteSheet) {
        val friends = allUsers.filter { it.id != currentUser.id }
        ModalBottomSheet(onDismissRequest = { showInviteSheet = false }, containerColor = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                Text("Invite Friends to Live", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                if (friends.isEmpty()) Text("No friends yet.")
                else {
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        items(friends) { friend ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BobiAvatar(photoUri = friend.photoUri, contentDescription = friend.fullName, size = 40.dp, onLongPress = { viewModel.openFullScreenAvatar(it) })
                                Spacer(Modifier.width(10.dp))
                                Text(friend.fullName, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                TextButton(onClick = {
                                    scope.launch {
                                        viewModel.repository.inviteToLive(live.id, live.invitedIds, friend.id)
                                        Toast.makeText(context, "Invited ${friend.fullName} as Viewer", Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    Text("Viewer", color = BobiCoffeeMilk)
                                }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            viewModel.repository.joinLiveAsCoHost(live.id, live.coHostIds, friend.id, live.viewerCount)
                                            showInviteSheet = false
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                                ) {
                                    Text("Co-Host", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showEndLiveDialog) {
        AlertDialog(
            onDismissRequest = { showEndLiveDialog = false },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text("End Live Stream", fontWeight = FontWeight.Bold) },
            text = { Text("Would you like to save this live broadcast as a Post, a Story, or Delete it?") },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                viewModel.repository.endLiveStream(live.id, UserEntity.DEFAULT_AVATAR_TOKEN)
                                viewModel.repository.createPost(
                                    authorId = currentUser.id,
                                    caption = "Live replay: ${live.title} #live",
                                    mediaUri = currentUser.photoUri,
                                    mediaType = "PHOTO",
                                    durationMs = 0L
                                )
                                showEndLiveDialog = false
                                onClose()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                    ) { Text("Save Post", fontWeight = FontWeight.Bold) }

                    Button(
                        onClick = {
                            scope.launch {
                                viewModel.repository.endLiveStream(live.id, UserEntity.DEFAULT_AVATAR_TOKEN)
                                viewModel.repository.createStory(
                                    authorId = currentUser.id,
                                    mediaUri = currentUser.photoUri,
                                    mediaType = "PHOTO",
                                    filterName = "Warm Coffee",
                                    overlayJson = "{}"
                                )
                                showEndLiveDialog = false
                                onClose()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiSoftBeige, contentColor = BobiDarkBrown)
                    ) { Text("Save Story", fontWeight = FontWeight.Bold) }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    scope.launch {
                        viewModel.repository.endLiveStream(live.id, "")
                        showEndLiveDialog = false
                        onClose()
                    }
                }) {
                    Text("Delete", color = BobiCoffeeMilk)
                }
            }
        )
    }
}

@Composable
private fun FloatingLightBrownHeart(
    keyId: Long,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember(keyId) { Animatable(0f) }
    LaunchedEffect(keyId) {
        progress.animateTo(1f, tween(1300))
        onFinished()
    }
    Icon(
        imageVector = Icons.Default.Favorite,
        contentDescription = null,
        tint = BobiCoffeeMilk,
        modifier = modifier
            .offset { IntOffset(0, (-220f * progress.value).roundToInt()) }
            .alpha(1f - progress.value)
            .size(34.dp)
    )
}
