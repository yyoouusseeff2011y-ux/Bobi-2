package com.example.ui.screens

import android.media.MediaPlayer
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BobiFilters
import com.example.core.BobiSound
import com.example.core.BobiSoundEngine
import com.example.core.MediaStorageHelper
import com.example.data.StoryEntity
import com.example.data.StoryMontageMetadata
import com.example.data.UserEntity
import com.example.ui.components.BobiAvatar
import com.example.ui.components.BobiMediaImage
import com.example.ui.components.BobiVideoPlayer
import com.example.ui.theme.BobiCoffeeMilk
import com.example.ui.theme.BobiDarkBrown
import com.example.ui.theme.BobiSoftBeige
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.ui.viewmodel.BobiViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryViewerScreen(
    author: UserEntity,
    stories: List<StoryEntity>,
    currentUser: UserEntity,
    viewModel: BobiViewModel,
    onOpenChat: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var index by remember { mutableIntStateOf(0) }
    val activeStory = stories.getOrNull(index) ?: run {
        onClose()
        return
    }

    val metadata = remember(activeStory.id) {
        runCatching { Json.decodeFromString<StoryMontageMetadata>(activeStory.overlayJson) }
            .getOrDefault(StoryMontageMetadata())
    }
    val filterPreset = remember(activeStory.filterName) { BobiFilters.byName(activeStory.filterName) }
    val viewers by viewModel.repository.observeStoryViews(activeStory.id, author.id).collectAsState(initial = emptyList())
    val pollVotes by viewModel.repository.observeStoryPollVotes(activeStory.id).collectAsState(initial = emptyList())

    var replyText by remember { mutableStateOf("") }
    var showViewersSheet by remember { mutableStateOf(false) }

    LaunchedEffect(activeStory.id) {
        viewModel.repository.markStoryViewed(activeStory.id, author.id, currentUser.id)
    }

    // Play Story background music if attached
    DisposableEffect(activeStory.id, metadata.musicUri) {
        val mp = if (metadata.musicUri.isNotBlank()) {
            runCatching {
                val dataSource = if (metadata.musicUri.startsWith("data:")) {
                    MediaStorageHelper.materializeDataUriToCache(context, metadata.musicUri, "mp3")?.absolutePath
                        ?: metadata.musicUri
                } else {
                    metadata.musicUri
                }
                MediaPlayer().apply {
                    setDataSource(dataSource)
                    isLooping = true
                    setVolume(metadata.musicVolume, metadata.musicVolume)
                    if (dataSource.startsWith("http://") || dataSource.startsWith("https://")) {
                        setOnPreparedListener { it.start() }
                        prepareAsync()
                    } else {
                        prepare()
                        start()
                    }
                }
            }.getOrNull()
        } else null
        onDispose { mp?.release() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(rotationZ = metadata.rotationDegrees)
        ) {
            val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            if (activeStory.mediaType == "VIDEO") {
                BobiVideoPlayer(
                    mediaUri = activeStory.mediaUri,
                    modifier = Modifier.fillMaxSize(),
                    autoPlayMuted = false,
                    playbackSpeed = metadata.playbackSpeed
                )
            } else {
                BobiMediaImage(
                    pathOrToken = activeStory.mediaUri,
                    contentDescription = "Story",
                    colorFilter = filterPreset.toColorFilter(),
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (filterPreset.blurRadius > 0.dp) Modifier.blur(filterPreset.blurRadius) else Modifier)
                )
            }

            // Left / Right tap zones to step stories
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxSize().clickable {
                        if (index > 0) index-- else onClose()
                    }
                )
                Box(
                    modifier = Modifier.weight(1f).fillMaxSize().clickable {
                        if (index < stories.lastIndex) index++ else onClose()
                    }
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                metadata.drawPaths.forEach { stroke ->
                    if (stroke.points.size >= 4) {
                        val path = Path().apply {
                            moveTo(stroke.points[0] * size.width, stroke.points[1] * size.height)
                            var i = 2
                            while (i + 1 < stroke.points.size) {
                                lineTo(stroke.points[i] * size.width, stroke.points[i + 1] * size.height)
                                i += 2
                            }
                        }
                        drawPath(path, color = Color(stroke.colorHex), style = Stroke(width = stroke.strokeWidth, cap = StrokeCap.Round))
                    }
                }
            }

            metadata.textOverlays.forEach { overlay ->
                Text(
                    text = overlay.text,
                    color = Color(overlay.colorHex),
                    fontSize = overlay.sizeSp.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.offset {
                        IntOffset(
                            ((overlay.xFraction - 0.15f) * boxW).roundToInt(),
                            (overlay.yFraction * boxH).roundToInt()
                        )
                    }
                )
            }

            metadata.stickers.forEach { sticker ->
                Text(
                    text = sticker.content,
                    fontSize = (38f * sticker.scale).sp,
                    modifier = Modifier.offset {
                        IntOffset(
                            (sticker.xFraction * boxW).roundToInt(),
                            (sticker.yFraction * boxH).roundToInt()
                        )
                    }
                )
            }

            metadata.poll?.let { poll ->
                val votesA = pollVotes.count { it.optionIndex == 0 }
                val votesB = pollVotes.count { it.optionIndex == 1 }
                Surface(
                    color = BobiWhite.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(poll.question, fontWeight = FontWeight.Bold, color = BobiDarkBrown)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    BobiSoundEngine.play(BobiSound.TAP)
                                    scope.launch { viewModel.repository.voteStoryPoll(activeStory.id, currentUser.id, 0) }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                            ) {
                                Text("${poll.optionA} ($votesA)", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    BobiSoundEngine.play(BobiSound.TAP)
                                    scope.launch { viewModel.repository.voteStoryPoll(activeStory.id, currentUser.id, 1) }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BobiSoftBeige, contentColor = BobiDarkBrown)
                            ) {
                                Text("${poll.optionB} ($votesB)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Top Progress + Author Bar
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                stories.forEachIndexed { idx, _ ->
                    LinearProgressIndicator(
                        progress = { if (idx <= index) 1f else 0.25f },
                        color = BobiYellow,
                        trackColor = Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp))
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                BobiAvatar(
                    photoUri = author.photoUri,
                    contentDescription = author.fullName,
                    size = 40.dp,
                    onLongPress = { viewModel.openFullScreenAvatar(it) }
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(author.fullName, color = BobiWhite, fontWeight = FontWeight.Bold)
                    if (metadata.musicTitle.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = BobiYellow, modifier = Modifier.size(14.dp))
                            Text(metadata.musicTitle, color = BobiSoftBeige, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
                if (author.id == currentUser.id) {
                    IconButton(onClick = {
                        scope.launch {
                            viewModel.repository.toggleStoryHighlight(activeStory.id, !activeStory.highlight, "Highlight")
                            Toast.makeText(context, if (!activeStory.highlight) "Added to Highlights" else "Removed from Highlights", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Highlight", tint = if (activeStory.highlight) BobiYellow else BobiWhite)
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = BobiWhite)
                }
            }
        }

        // Bottom Bar: Viewers (if mine) OR Reply in DM + Heart React (if friend's)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (author.id == currentUser.id) {
                Surface(
                    color = BobiDarkBrown.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.clickable {
                        BobiSoundEngine.play(BobiSound.TAP)
                        showViewersSheet = true
                    }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Visibility, contentDescription = null, tint = BobiYellow)
                        Spacer(Modifier.width(6.dp))
                        Text("${viewers.size} Viewers", color = BobiWhite, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    placeholder = { Text("Reply to story...", color = BobiSoftBeige) },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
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
                        BobiSoundEngine.play(BobiSound.LIKE)
                        scope.launch {
                            viewModel.repository.reactToStory(activeStory.id, currentUser.id, "🤎")
                            Toast.makeText(context, "Sent Light Brown heart!", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = "React", tint = BobiCoffeeMilk, modifier = Modifier.size(30.dp))
                }
                IconButton(
                    onClick = {
                        if (replyText.isNotBlank()) {
                            BobiSoundEngine.play(BobiSound.SEND)
                            val msg = replyText
                            replyText = ""
                            scope.launch {
                                viewModel.repository.getOrCreateDirectChat(currentUser.id, author.id)
                                    .onSuccess { convId ->
                                        viewModel.repository.sendMessage(
                                            conversationId = convId,
                                            senderId = currentUser.id,
                                            type = "STORY_REPLY",
                                            text = "Story reply: $msg",
                                            mediaUri = activeStory.mediaUri
                                        )
                                        onOpenChat(convId)
                                    }
                            }
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send reply", tint = BobiYellow)
                }
            }
        }
    }

    if (showViewersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showViewersSheet = false },
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                Text("Story Viewers (${viewers.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                if (viewers.isEmpty()) {
                    Text("No viewers yet.", color = BobiCoffeeMilk)
                } else {
                    LazyColumn(modifier = Modifier.height(240.dp)) {
                        items(viewers) { viewer ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BobiAvatar(
                                    photoUri = viewer.photoUri,
                                    contentDescription = viewer.fullName,
                                    size = 42.dp,
                                    onLongPress = { viewModel.openFullScreenAvatar(it) }
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(viewer.fullName, fontWeight = FontWeight.Bold)
                                    Text("@${viewer.username}", style = MaterialTheme.typography.bodySmall, color = BobiCoffeeMilk)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
