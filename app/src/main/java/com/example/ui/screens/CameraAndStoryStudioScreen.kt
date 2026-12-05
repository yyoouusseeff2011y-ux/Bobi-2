package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.effect.Crop
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.example.core.BobiFilters
import com.example.core.BobiSound
import com.example.core.BobiSoundEngine
import com.example.core.MediaStorageHelper
import com.example.data.StoryDrawPath
import com.example.data.StoryMontageMetadata
import com.example.data.StoryPollOverlay
import com.example.data.StoryQuestionOverlay
import com.example.data.StoryStickerOverlay
import com.example.data.StoryTextOverlay
import com.example.data.UserEntity
import com.example.ui.components.BobiMediaImage
import com.example.ui.components.BobiVideoPlayer
import com.example.ui.theme.BobiCoffeeMilk
import com.example.ui.theme.BobiDarkBrown
import com.example.ui.theme.BobiLightPink
import com.example.ui.theme.BobiSoftBeige
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.ui.viewmodel.BobiViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun CameraCaptureScreen(
    initialStoryMode: Boolean,
    onMediaCaptured: (path: String, isVideo: Boolean, isStory: Boolean) -> Unit,
    onGoLive: (title: String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var isStoryMode by remember { mutableStateOf(initialStoryMode) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var showGoLiveDialog by remember { mutableStateOf(false) }

    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { map ->
        hasPermissions = map[Manifest.permission.CAMERA] == true
    }

    LaunchedEffect(Unit) {
        if (!hasPermissions) {
            permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0
            while (isRecording && recordSeconds < 60) {
                delay(1000)
                recordSeconds++
            }
            if (isRecording && recordSeconds >= 60) {
                activeRecording?.stop()
                isRecording = false
            }
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val mime = context.contentResolver.getType(uri).orEmpty()
                val isVideo = mime.startsWith("video")
                val copied = MediaStorageHelper.copyUriToInternalFile(
                    context,
                    uri,
                    if (isVideo) "vid" else "img",
                    if (isVideo) "mp4" else "jpg"
                )
                copied.onSuccess { file ->
                    onMediaCaptured(file.absolutePath, isVideo, isStoryMode)
                }
            }
        }
    }

    val imageCapture = remember { ImageCapture.Builder().build() }
    val recorder = remember {
        Recorder.Builder().setQualitySelector(QualitySelector.from(Quality.HD)).build()
    }
    val videoCapture = remember { VideoCapture.withOutput(recorder) }
    val previewView = remember { PreviewView(context) }

    LaunchedEffect(hasPermissions, useFrontCamera) {
        if (!hasPermissions) return@LaunchedEffect
        val provider = ProcessCameraProvider.getInstance(context).get()
        val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
        val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        runCatching {
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, videoCapture)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
    ) {
        if (hasPermissions) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Camera & Audio permissions let you shoot photos, 60s videos & Go Live.", color = BobiWhite)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                ) {
                    Text("Grant Camera Permission", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = BobiWhite)
            }

            if (isRecording) {
                Surface(color = BobiYellow, shape = RoundedCornerShape(16.dp)) {
                    Text(
                        "REC 00:${recordSeconds.toString().padStart(2, '0')} / 01:00",
                        color = BobiDarkBrown,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            } else {
                Surface(
                    color = BobiYellow,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .clickable {
                            BobiSoundEngine.play(BobiSound.TAP)
                            showGoLiveDialog = true
                        }
                        .testTag("camera_go_live_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LiveTv, contentDescription = null, tint = BobiDarkBrown, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Go Live", color = BobiDarkBrown, fontWeight = FontWeight.Bold)
                    }
                }
            }

            IconButton(
                onClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    useFrontCamera = !useFrontCamera
                },
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Default.Cameraswitch, contentDescription = "Switch camera", tint = BobiWhite)
            }
        }

        // Bottom Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Post vs Story Studio toggle
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(4.dp)
            ) {
                listOf(false to "Post", true to "Story Studio").forEach { (story, label) ->
                    val active = isStoryMode == story
                    Text(
                        text = label,
                        color = if (active) BobiDarkBrown else BobiWhite,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (active) BobiYellow else Color.Transparent)
                            .clickable {
                                BobiSoundEngine.play(BobiSound.TAP)
                                isStoryMode = story
                            }
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        BobiSoundEngine.play(BobiSound.TAP)
                        galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    },
                    modifier = Modifier.size(54.dp).clip(CircleShape).background(BobiSoftBeige)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", tint = BobiDarkBrown)
                }

                // Shutter (Photo)
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(BobiYellow)
                        .border(4.dp, BobiWhite, CircleShape)
                        .clickable(enabled = hasPermissions && !isRecording) {
                            BobiSoundEngine.play(BobiSound.CAMERA)
                            val file = File(MediaStorageHelper.mediaDir(context), "cam_${UUID.randomUUID()}.jpg")
                            val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
                            imageCapture.takePicture(
                                outputOptions,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        onMediaCaptured(file.absolutePath, false, isStoryMode)
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        Toast.makeText(context, "Capture failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                        .testTag("camera_shutter_button")
                )

                // Video Record Button (up to 60s)
                IconButton(
                    onClick = {
                        if (!hasPermissions) return@IconButton
                        BobiSoundEngine.play(BobiSound.CAMERA)
                        if (isRecording) {
                            activeRecording?.stop()
                            isRecording = false
                        } else {
                            val file = File(MediaStorageHelper.mediaDir(context), "vid_${UUID.randomUUID()}.mp4")
                            val opts = FileOutputOptions.Builder(file).build()
                            val pending = videoCapture.output.prepareRecording(context, opts)
                            val withAudio = if (
                                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            ) {
                                pending.withAudioEnabled()
                            } else pending

                            isRecording = true
                            activeRecording = withAudio.start(ContextCompat.getMainExecutor(context)) { event ->
                                if (event is VideoRecordEvent.Finalize && !event.hasError()) {
                                    isRecording = false
                                    onMediaCaptured(file.absolutePath, true, isStoryMode)
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(if (isRecording) BobiLightPink else BobiCoffeeMilk)
                ) {
                    Icon(
                        if (isRecording) Icons.Default.Stop else Icons.Default.Videocam,
                        contentDescription = "Record video",
                        tint = BobiDarkBrown
                    )
                }
            }
        }
    }

    if (showGoLiveDialog) {
        var liveTitle by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showGoLiveDialog = false },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text("Go Live on Bobi", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = liveTitle,
                    onValueChange = { liveTitle = it },
                    label = { Text("Live Title") },
                    placeholder = { Text("Coffee & Chat with friends") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showGoLiveDialog = false
                        onGoLive(liveTitle.ifBlank { "Live on Bobi" })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                ) {
                    Text("Start Live", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoLiveDialog = false }) { Text("Cancel", color = BobiCoffeeMilk) }
            }
        )
    }
}

@Composable
fun PostComposerScreen(
    mediaPath: String,
    isVideo: Boolean,
    currentUser: UserEntity,
    viewModel: BobiViewModel,
    onPublished: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var caption by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("Original") }
    var isPublishing by remember { mutableStateOf(false) }
    val preset = remember(selectedFilter) { BobiFilters.byName(selectedFilter) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack, enabled = !isPublishing) { Icon(Icons.Default.Close, contentDescription = "Close") }
            Text("New Post", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    BobiSoundEngine.play(BobiSound.SEND)
                    isPublishing = true
                    scope.launch {
                        val duration = if (isVideo) MediaStorageHelper.getVideoDurationMs(context, mediaPath) else 0L
                        viewModel.repository.createPost(
                            authorId = currentUser.id,
                            caption = caption,
                            mediaUri = mediaPath,
                            mediaType = if (isVideo) "VIDEO" else "PHOTO",
                            durationMs = duration.coerceAtMost(60_000L),
                            filterName = selectedFilter
                        ).onSuccess {
                            isPublishing = false
                            onPublished()
                        }.onFailure { err ->
                            isPublishing = false
                            Toast.makeText(context, err.message ?: "Upload failed", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                enabled = !isPublishing,
                colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("publish_post_button")
            ) {
                if (isPublishing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = BobiDarkBrown, strokeWidth = 2.dp)
                } else {
                    Text("Share", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(BobiSoftBeige)
        ) {
            if (isVideo) {
                BobiVideoPlayer(mediaUri = mediaPath, modifier = Modifier.fillMaxSize(), autoPlayMuted = false)
            } else {
                BobiMediaImage(
                    pathOrToken = mediaPath,
                    contentDescription = "Preview",
                    colorFilter = preset.toColorFilter(),
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (preset.blurRadius > 0.dp) Modifier.blur(preset.blurRadius) else Modifier)
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BobiFilters.all) { filter ->
                val active = filter.name == selectedFilter
                Surface(
                    color = if (active) BobiYellow else BobiSoftBeige,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.clickable {
                        BobiSoundEngine.play(BobiSound.TAP)
                        selectedFilter = filter.name
                    }
                ) {
                    Text(
                        filter.name,
                        fontWeight = FontWeight.Bold,
                        color = BobiDarkBrown,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = caption,
            onValueChange = { caption = it },
            label = { Text("Write a caption... (#hashtags)") },
            maxLines = 3,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().testTag("post_caption_input")
        )
    }
}

private enum class StudioToolTab {
    FILTERS, MUSIC, TEXT, STICKERS, DRAW, MONTAGE
}

@Composable
fun StoryMontageStudioScreen(
    initialMediaPath: String,
    initialIsVideo: Boolean,
    currentUser: UserEntity,
    viewModel: BobiViewModel,
    onPosted: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val clipPaths = remember { mutableStateListOf(initialMediaPath) }
    var isVideo by remember { mutableStateOf(initialIsVideo) }
    var activeTab by remember { mutableStateOf(StudioToolTab.FILTERS) }
    var isPreviewMode by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var saveAsHighlight by remember { mutableStateOf(false) }
    var highlightTitle by remember { mutableStateOf("Memories") }

    // Filters & Visual
    var selectedFilter by remember { mutableStateOf("Original") }
    val filterPreset = remember(selectedFilter) { BobiFilters.byName(selectedFilter) }

    // Montage state
    val totalDurationMs = remember(clipPaths.firstOrNull(), isVideo) {
        if (isVideo) MediaStorageHelper.getVideoDurationMs(context, clipPaths.first()).coerceIn(1000L, 60_000L)
        else 15_000L
    }
    var trimRange by remember(totalDurationMs) { mutableStateOf(0f..totalDurationMs.toFloat()) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var rotationDegrees by remember { mutableFloatStateOf(0f) }
    var cropRatio by remember { mutableStateOf("Original") }

    // Music state
    var musicTitle by remember { mutableStateOf("") }
    var musicUri by remember { mutableStateOf("") }
    var musicTrimRange by remember { mutableStateOf(0f..15000f) }
    var musicVolume by remember { mutableFloatStateOf(0.8f) }
    var videoVolume by remember { mutableFloatStateOf(1.0f) }
    var musicPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    // Overlays
    val textOverlays = remember { mutableStateListOf<StoryTextOverlay>() }
    val stickerOverlays = remember { mutableStateListOf<StoryStickerOverlay>() }
    val drawPaths = remember { mutableStateListOf<StoryDrawPath>() }
    var pollOverlay by remember { mutableStateOf<StoryPollOverlay?>(null) }
    var questionOverlay by remember { mutableStateOf<StoryQuestionOverlay?>(null) }

    // Drawing active state
    var drawColorHex by remember { mutableLongStateOf(0xFFFFD400L) }
    var drawStroke by remember { mutableFloatStateOf(10f) }
    var currentStrokePoints by remember { mutableStateOf<List<Float>>(emptyList()) }

    // Dialog states
    var showAddTextDialog by remember { mutableStateOf(false) }
    var showAddPollDialog by remember { mutableStateOf(false) }
    var showAddQuestionDialog by remember { mutableStateOf(false) }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val title = MediaStorageHelper.getFileDisplayName(context, uri)
                MediaStorageHelper.copyUriToInternalFile(context, uri, "music", "mp3").onSuccess { file ->
                    musicTitle = title
                    musicUri = file.absolutePath
                    musicPlayer?.release()
                    musicPlayer = MediaPlayer().apply {
                        setDataSource(file.absolutePath)
                        isLooping = true
                        setVolume(musicVolume, musicVolume)
                        prepare()
                        start()
                    }
                }
            }
        }
    }

    val mergeClipPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                MediaStorageHelper.copyUriToInternalFile(context, uri, "clip", "mp4").onSuccess { file ->
                    clipPaths.add(file.absolutePath)
                    Toast.makeText(context, "Added clip (${clipPaths.size} clips ready to merge)", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(musicVolume) {
        musicPlayer?.setVolume(musicVolume, musicVolume)
    }

    DisposableEffect(Unit) {
        onDispose {
            musicPlayer?.release()
            musicPlayer = null
        }
    }

    fun exportAndPostStory() {
        isExporting = true
        val metadata = StoryMontageMetadata(
            musicTitle = musicTitle,
            musicUri = musicUri,
            musicStartMs = musicTrimRange.start.toLong(),
            musicEndMs = musicTrimRange.endInclusive.toLong(),
            musicVolume = musicVolume,
            videoVolume = videoVolume,
            playbackSpeed = playbackSpeed,
            rotationDegrees = rotationDegrees,
            cropRatio = cropRatio,
            trimStartMs = trimRange.start.toLong(),
            trimEndMs = trimRange.endInclusive.toLong(),
            textOverlays = textOverlays.toList(),
            stickers = stickerOverlays.toList(),
            drawPaths = drawPaths.toList(),
            poll = pollOverlay,
            questionBox = questionOverlay
        )
        val json = Json.encodeToString(metadata)

        val needsVideoTransform = isVideo && (
            clipPaths.size > 1 ||
                rotationDegrees != 0f ||
                cropRatio != "Original" ||
                trimRange.start > 200f ||
                trimRange.endInclusive < totalDurationMs - 200f ||
                videoVolume < 0.99f
            )

        if (needsVideoTransform) {
            val outFile = File(MediaStorageHelper.mediaDir(context), "story_export_${UUID.randomUUID()}.mp4")
            val videoEffects = buildList {
                if (rotationDegrees != 0f) {
                    add(ScaleAndRotateTransformation.Builder().setRotationDegrees(rotationDegrees).build())
                }
                when (cropRatio) {
                    "1:1" -> add(Crop(-0.7f, 0.7f, -0.7f, 0.7f))
                    "9:16" -> add(Crop(-0.56f, 0.56f, -1f, 1f))
                    "4:5" -> add(Crop(-0.8f, 0.8f, -1f, 1f))
                }
            }
            val audioMixer = ChannelMixingAudioProcessor().apply {
                putChannelMixingMatrix(
                    ChannelMixingMatrix(2, 2, floatArrayOf(videoVolume, 0f, 0f, videoVolume))
                )
            }
            val effects = Effects(listOf(audioMixer), videoEffects)
            val editedItems = clipPaths.mapIndexed { idx, path ->
                val baseItem = if (idx == 0) {
                    MediaItem.Builder()
                        .setUri(File(path).toURI().toString())
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(trimRange.start.toLong())
                                .setEndPositionMs(trimRange.endInclusive.toLong())
                                .build()
                        )
                        .build()
                } else {
                    MediaItem.fromUri(File(path).toURI().toString())
                }
                EditedMediaItem.Builder(baseItem).setEffects(effects).build()
            }
            val composition = Composition.Builder(listOf(EditedMediaItemSequence(editedItems))).build()
            val transformer = Transformer.Builder(context)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        scope.launch {
                            viewModel.repository.createStory(
                                authorId = currentUser.id,
                                mediaUri = outFile.absolutePath,
                                mediaType = "VIDEO",
                                filterName = selectedFilter,
                                overlayJson = json,
                                highlight = saveAsHighlight,
                                highlightTitle = if (saveAsHighlight) highlightTitle else ""
                            ).onSuccess {
                                isExporting = false
                                onPosted()
                            }.onFailure { err ->
                                isExporting = false
                                Toast.makeText(context, err.message ?: "Story upload failed", Toast.LENGTH_LONG).show()
                            }
                        }
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        scope.launch {
                            viewModel.repository.createStory(
                                authorId = currentUser.id,
                                mediaUri = clipPaths.first(),
                                mediaType = "VIDEO",
                                filterName = selectedFilter,
                                overlayJson = json,
                                highlight = saveAsHighlight,
                                highlightTitle = if (saveAsHighlight) highlightTitle else ""
                            ).onSuccess {
                                isExporting = false
                                onPosted()
                            }.onFailure { err ->
                                isExporting = false
                                Toast.makeText(context, err.message ?: "Story upload failed", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                })
                .build()
            transformer.start(composition, outFile.absolutePath)
        } else {
            scope.launch {
                viewModel.repository.createStory(
                    authorId = currentUser.id,
                    mediaUri = clipPaths.first(),
                    mediaType = if (isVideo) "VIDEO" else "PHOTO",
                    filterName = selectedFilter,
                    overlayJson = json,
                    highlight = saveAsHighlight,
                    highlightTitle = if (saveAsHighlight) highlightTitle else ""
                ).onSuccess {
                    isExporting = false
                    onPosted()
                }.onFailure { err ->
                    isExporting = false
                    Toast.makeText(context, err.message ?: "Story upload failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Toolbar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = BobiWhite)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = if (isPreviewMode) BobiYellow else Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.clickable {
                            BobiSoundEngine.play(BobiSound.TAP)
                            isPreviewMode = !isPreviewMode
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Preview, contentDescription = null, tint = if (isPreviewMode) BobiDarkBrown else BobiWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isPreviewMode) "Edit" else "Preview", color = if (isPreviewMode) BobiDarkBrown else BobiWhite, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Button(
                        onClick = {
                            BobiSoundEngine.play(BobiSound.SEND)
                            exportAndPostStory()
                        },
                        enabled = !isExporting,
                        colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("post_story_button")
                    ) {
                        if (isExporting) CircularProgressIndicator(Modifier.size(18.dp), color = BobiDarkBrown, strokeWidth = 2.dp)
                        else {
                            Text("Post Story", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Story Canvas Preview
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color.Black)
                    .graphicsLayer(rotationZ = rotationDegrees)
            ) {
                val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                if (isVideo) {
                    BobiVideoPlayer(
                        mediaUri = clipPaths.first(),
                        modifier = Modifier.fillMaxSize(),
                        autoPlayMuted = false,
                        playbackSpeed = playbackSpeed
                    )
                } else {
                    BobiMediaImage(
                        pathOrToken = clipPaths.first(),
                        contentDescription = "Story preview",
                        colorFilter = filterPreset.toColorFilter(),
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (filterPreset.blurRadius > 0.dp) Modifier.blur(filterPreset.blurRadius) else Modifier)
                    )
                }

                // Drawing Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (!isPreviewMode && activeTab == StudioToolTab.DRAW) {
                                Modifier.pointerInput(drawColorHex, drawStroke) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            currentStrokePoints = listOf(offset.x / boxW, offset.y / boxH)
                                        },
                                        onDrag = { change, _ ->
                                            currentStrokePoints = currentStrokePoints + listOf(
                                                (change.position.x / boxW).coerceIn(0f, 1f),
                                                (change.position.y / boxH).coerceIn(0f, 1f)
                                            )
                                        },
                                        onDragEnd = {
                                            if (currentStrokePoints.size >= 4) {
                                                drawPaths.add(StoryDrawPath(drawColorHex, drawStroke, currentStrokePoints))
                                            }
                                            currentStrokePoints = emptyList()
                                        }
                                    )
                                }
                            } else Modifier
                        )
                ) {
                    fun drawNormalized(points: List<Float>, colorHex: Long, stroke: Float) {
                        if (points.size < 4) return
                        val path = Path().apply {
                            moveTo(points[0] * size.width, points[1] * size.height)
                            var i = 2
                            while (i + 1 < points.size) {
                                lineTo(points[i] * size.width, points[i + 1] * size.height)
                                i += 2
                            }
                        }
                        drawPath(path, color = Color(colorHex), style = Stroke(width = stroke, cap = StrokeCap.Round))
                    }
                    drawPaths.forEach { drawNormalized(it.points, it.colorHex, it.strokeWidth) }
                    if (currentStrokePoints.size >= 4) drawNormalized(currentStrokePoints, drawColorHex, drawStroke)
                }

                // Draggable Text Overlays
                textOverlays.forEachIndexed { idx, overlay ->
                    val fontFamily = when (overlay.fontIndex) {
                        1 -> FontFamily.Serif
                        2 -> FontFamily.Monospace
                        else -> FontFamily.SansSerif
                    }
                    Text(
                        text = overlay.text,
                        color = Color(overlay.colorHex),
                        fontSize = overlay.sizeSp.sp,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    ((overlay.xFraction - 0.15f) * boxW).roundToInt(),
                                    (overlay.yFraction * boxH).roundToInt()
                                )
                            }
                            .pointerInput(overlay.id) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    val cur = textOverlays[idx]
                                    textOverlays[idx] = cur.copy(
                                        xFraction = (cur.xFraction + drag.x / boxW).coerceIn(0.05f, 0.85f),
                                        yFraction = (cur.yFraction + drag.y / boxH).coerceIn(0.05f, 0.85f)
                                    )
                                }
                            }
                    )
                }

                // Draggable Stickers
                stickerOverlays.forEachIndexed { idx, sticker ->
                    Text(
                        text = sticker.content,
                        fontSize = (38f * sticker.scale).sp,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (sticker.xFraction * boxW).roundToInt(),
                                    (sticker.yFraction * boxH).roundToInt()
                                )
                            }
                            .pointerInput(sticker.id) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    val cur = stickerOverlays[idx]
                                    stickerOverlays[idx] = cur.copy(
                                        xFraction = (cur.xFraction + drag.x / boxW).coerceIn(0.05f, 0.85f),
                                        yFraction = (cur.yFraction + drag.y / boxH).coerceIn(0.05f, 0.85f)
                                    )
                                }
                            }
                    )
                }

                // Poll Overlay Preview
                pollOverlay?.let { poll ->
                    Surface(
                        color = BobiWhite.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(poll.question, fontWeight = FontWeight.Bold, color = BobiDarkBrown)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(color = BobiYellow, shape = RoundedCornerShape(12.dp)) {
                                    Text(poll.optionA, color = BobiDarkBrown, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                                }
                                Surface(color = BobiSoftBeige, shape = RoundedCornerShape(12.dp)) {
                                    Text(poll.optionB, color = BobiDarkBrown, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                                }
                            }
                        }
                    }
                }

                // Question Box Preview
                questionOverlay?.let { q ->
                    Surface(
                        color = BobiWhite.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp, start = 24.dp, end = 24.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(q.prompt, fontWeight = FontWeight.Bold, color = BobiDarkBrown)
                            Spacer(Modifier.height(6.dp))
                            Surface(color = BobiSoftBeige, shape = RoundedCornerShape(12.dp)) {
                                Text("Type something...", color = BobiCoffeeMilk, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
                            }
                        }
                    }
                }

                if (musicTitle.isNotBlank()) {
                    Surface(
                        color = BobiDarkBrown.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = BobiYellow, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(musicTitle, color = BobiWhite, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }

            if (!isPreviewMode) {
                // Active Tool Panel
                Surface(
                    color = BobiDarkBrown.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        when (activeTab) {
                            StudioToolTab.FILTERS -> {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(BobiFilters.all) { filter ->
                                        val active = filter.name == selectedFilter
                                        Surface(
                                            color = if (active) BobiYellow else BobiSoftBeige,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.clickable {
                                                BobiSoundEngine.play(BobiSound.TAP)
                                                selectedFilter = filter.name
                                            }
                                        ) {
                                            Text(filter.name, color = BobiDarkBrown, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                        }
                                    }
                                }
                            }
                            StudioToolTab.MUSIC -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                                        colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (musicTitle.isBlank()) "Pick Song" else "Change Song", fontWeight = FontWeight.Bold)
                                    }
                                    if (musicTitle.isNotBlank()) {
                                        Text(musicTitle, color = BobiWhite, maxLines = 1, modifier = Modifier.weight(1f))
                                    }
                                }
                                Text("Music Volume ${(musicVolume * 100).toInt()}% • Video Vol ${(videoVolume * 100).toInt()}%", color = BobiSoftBeige, style = MaterialTheme.typography.labelSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Slider(
                                        value = musicVolume,
                                        onValueChange = { musicVolume = it },
                                        colors = SliderDefaults.colors(thumbColor = BobiYellow, activeTrackColor = BobiYellow),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Slider(
                                        value = videoVolume,
                                        onValueChange = { videoVolume = it },
                                        colors = SliderDefaults.colors(thumbColor = BobiCoffeeMilk, activeTrackColor = BobiCoffeeMilk),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                RangeSlider(
                                    value = musicTrimRange,
                                    onValueChange = { musicTrimRange = it },
                                    valueRange = 0f..60000f
                                )
                            }
                            StudioToolTab.TEXT -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { showAddTextDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Text (Drag to move)", fontWeight = FontWeight.Bold)
                                    }
                                    if (textOverlays.isNotEmpty()) {
                                        TextButton(onClick = { textOverlays.removeAt(textOverlays.lastIndex) }) {
                                            Text("Undo Text", color = BobiLightPink)
                                        }
                                    }
                                }
                            }
                            StudioToolTab.STICKERS -> {
                                val emojis = listOf("☕", "💛", "✨", "🔥", "🎉", "😍", "🎵", "📸", "GIF✨", "GIF🔥", "🤍", "🥐")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(emojis) { item ->
                                        Surface(
                                            color = BobiSoftBeige,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.clickable {
                                                BobiSoundEngine.play(BobiSound.TAP)
                                                stickerOverlays.add(StoryStickerOverlay(UUID.randomUUID().toString(), item))
                                            }
                                        ) {
                                            Text(item, fontSize = 22.sp, modifier = Modifier.padding(10.dp))
                                        }
                                    }
                                    item {
                                        Button(
                                            onClick = { showAddPollDialog = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                                        ) {
                                            Icon(Icons.Default.Poll, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Poll", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    item {
                                        Button(
                                            onClick = { showAddQuestionDialog = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = BobiLightPink, contentColor = BobiDarkBrown)
                                        ) {
                                            Text("Question", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            StudioToolTab.DRAW -> {
                                val colors = listOf(0xFFFFD400L, 0xFFC9A87CL, 0xFFFFFFFFL, 0xFF4A2F1DL, 0xFFFFE3ECL)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    colors.forEach { hex ->
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color(hex))
                                                .border(if (drawColorHex == hex) 3.dp else 1.dp, BobiWhite, CircleShape)
                                                .clickable { drawColorHex = hex }
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { if (drawPaths.isNotEmpty()) drawPaths.removeAt(drawPaths.lastIndex) }) {
                                        Text("Undo", color = BobiYellow)
                                    }
                                    TextButton(onClick = { drawPaths.clear() }) {
                                        Text("Eraser/Clear", color = BobiLightPink)
                                    }
                                }
                            }
                            StudioToolTab.MONTAGE -> {
                                Column {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        listOf(0.5f, 1f, 1.5f, 2f).forEach { spd ->
                                            Surface(
                                                color = if (playbackSpeed == spd) BobiYellow else BobiSoftBeige,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.clickable { playbackSpeed = spd }
                                            ) {
                                                Text("${spd}x", color = BobiDarkBrown, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                            }
                                        }
                                        IconButton(onClick = { rotationDegrees = (rotationDegrees + 90f) % 360f }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.RotateRight, contentDescription = "Rotate", tint = BobiYellow)
                                        }
                                        Surface(
                                            color = BobiSoftBeige,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.clickable {
                                                cropRatio = when (cropRatio) {
                                                    "Original" -> "9:16"
                                                    "9:16" -> "1:1"
                                                    "1:1" -> "4:5"
                                                    else -> "Original"
                                                }
                                            }
                                        ) {
                                            Text(cropRatio, color = BobiDarkBrown, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                                        }
                                        Surface(
                                            color = BobiYellow,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.clickable {
                                                mergeClipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                            }
                                        ) {
                                            Text("+Merge (${clipPaths.size})", color = BobiDarkBrown, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                                        }
                                        if (clipPaths.size > 1) {
                                            IconButton(onClick = { clipPaths.removeAt(clipPaths.lastIndex) }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete last clip", tint = BobiLightPink)
                                            }
                                        }
                                    }
                                    Text(
                                        "Trim / Cut: ${(trimRange.start / 1000).toInt()}s - ${(trimRange.endInclusive / 1000).toInt()}s",
                                        color = BobiSoftBeige,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    RangeSlider(
                                        value = trimRange,
                                        onValueChange = { trimRange = it },
                                        valueRange = 0f..totalDurationMs.toFloat().coerceAtLeast(1000f)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = saveAsHighlight, onCheckedChange = { saveAsHighlight = it })
                                        Text("Also save to Profile Highlights", color = BobiWhite, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        // Tool Selector Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            listOf(
                                Triple(StudioToolTab.FILTERS, Icons.Default.AutoFixHigh, "Filters"),
                                Triple(StudioToolTab.MUSIC, Icons.Default.MusicNote, "Music"),
                                Triple(StudioToolTab.TEXT, Icons.Default.TextFields, "Text"),
                                Triple(StudioToolTab.STICKERS, Icons.Default.EmojiEmotions, "Stickers"),
                                Triple(StudioToolTab.DRAW, Icons.Default.Brush, "Draw"),
                                Triple(StudioToolTab.MONTAGE, Icons.Default.ContentCut, "Montage")
                            ).forEach { (tab, icon, label) ->
                                val active = activeTab == tab
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            BobiSoundEngine.play(BobiSound.TAP)
                                            activeTab = tab
                                        }
                                        .padding(6.dp)
                                ) {
                                    Icon(icon, contentDescription = label, tint = if (active) BobiYellow else BobiSoftBeige, modifier = Modifier.size(22.dp))
                                    Text(label, color = if (active) BobiYellow else BobiSoftBeige, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddTextDialog) {
        var input by remember { mutableStateOf("") }
        var colorHex by remember { mutableLongStateOf(0xFFFFFFFFL) }
        var fontIdx by remember { mutableIntStateOf(0) }
        var sizeSp by remember { mutableFloatStateOf(26f) }
        AlertDialog(
            onDismissRequest = { showAddTextDialog = false },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text("Add Story Text", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text("Text") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0xFFFFFFFFL, 0xFFFFD400L, 0xFFC9A87CL, 0xFF4A2F1DL, 0xFFFFE3ECL).forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(if (colorHex == hex) 2.5.dp else 1.dp, BobiDarkBrown, CircleShape)
                                    .clickable { colorHex = hex }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Rounded", "Serif", "Mono").forEachIndexed { idx, label ->
                            Surface(
                                color = if (fontIdx == idx) BobiYellow else BobiSoftBeige,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.clickable { fontIdx = idx }
                            ) {
                                Text(label, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = BobiDarkBrown, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Slider(value = sizeSp, onValueChange = { sizeSp = it }, valueRange = 16f..48f)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (input.isNotBlank()) {
                            textOverlays.add(StoryTextOverlay(UUID.randomUUID().toString(), input, colorHex, fontIdx, sizeSp))
                        }
                        showAddTextDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                ) { Text("Add", fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showAddPollDialog) {
        var q by remember { mutableStateOf("Coffee or Tea?") }
        var a by remember { mutableStateOf("Coffee ☕") }
        var b by remember { mutableStateOf("Matcha 🍵") }
        AlertDialog(
            onDismissRequest = { showAddPollDialog = false },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text("Add Poll Sticker", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(value = q, onValueChange = { q = it }, label = { Text("Question") })
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = a, onValueChange = { a = it }, label = { Text("Option 1") })
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = b, onValueChange = { b = it }, label = { Text("Option 2") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pollOverlay = StoryPollOverlay(q, a, b)
                        showAddPollDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                ) { Text("Add Poll", fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showAddQuestionDialog) {
        var prompt by remember { mutableStateOf("Ask me anything!") }
        AlertDialog(
            onDismissRequest = { showAddQuestionDialog = false },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text("Add Question Sticker", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("Prompt") }) },
            confirmButton = {
                Button(
                    onClick = {
                        questionOverlay = StoryQuestionOverlay(prompt)
                        showAddQuestionDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                ) { Text("Add", fontWeight = FontWeight.Bold) }
            }
        )
    }
}
