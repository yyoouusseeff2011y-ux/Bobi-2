package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.core.BobiSound
import com.example.core.BobiSoundEngine
import com.example.core.LocalBobiStrings
import com.example.core.MediaStorageHelper
import com.example.data.CallHistoryEntity
import com.example.data.ConversationUiModel
import com.example.data.MessageEntity
import com.example.data.UserEntity
import com.example.ui.components.BobiAvatar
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
import java.io.File
import java.util.UUID

@Composable
fun MessagesInboxScreen(
    currentUser: UserEntity,
    conversations: List<ConversationUiModel>,
    allUsers: List<UserEntity>,
    callHistory: List<CallHistoryEntity>,
    viewModel: BobiViewModel,
    onOpenChat: (String) -> Unit,
    onOpenQrScanner: () -> Unit
) {
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showCallHistoryDialog by remember { mutableStateOf(false) }
    val friends = remember(allUsers, currentUser.id) { allUsers.filter { it.id != currentUser.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header with top-right QR icon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.messages,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    showCallHistoryDialog = true
                },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(Icons.Default.History, contentDescription = strings.callHistory, tint = BobiCoffeeMilk)
            }
            IconButton(
                onClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    showCreateGroupDialog = true
                },
                modifier = Modifier.size(44.dp).testTag("create_group_button")
            ) {
                Icon(Icons.Default.GroupAdd, contentDescription = strings.newGroup, tint = BobiCoffeeMilk)
            }
            IconButton(
                onClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    onOpenQrScanner()
                },
                modifier = Modifier.size(44.dp).testTag("messages_qr_button")
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanQr, tint = BobiDarkBrown)
            }
        }

        // Quick Friends Row
        if (friends.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(friends, key = { it.id }) { friend ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            BobiSoundEngine.play(BobiSound.OPEN_CHAT)
                            scope.launch {
                                viewModel.repository.getOrCreateDirectChat(currentUser.id, friend.id)
                                    .onSuccess(onOpenChat)
                            }
                        }
                    ) {
                        BobiAvatar(
                            photoUri = friend.photoUri,
                            contentDescription = friend.fullName,
                            size = 54.dp,
                            isOnline = friend.online,
                            onClick = {
                                scope.launch {
                                    viewModel.repository.getOrCreateDirectChat(currentUser.id, friend.id)
                                        .onSuccess(onOpenChat)
                                }
                            },
                            onLongPress = { viewModel.openFullScreenAvatar(it) }
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(friend.username, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }

        if (conversations.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = BobiCoffeeMilk, modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No conversations yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("Tap the QR icon above to scan a friend's QR code and chat instantly!", color = BobiCoffeeMilk)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(conversations, key = { it.conversation.id }) { item ->
                    val peer = if (item.conversation.group) null
                    else item.members.firstOrNull { it.id != currentUser.id } ?: currentUser
                    val displayTitle = if (item.conversation.group) item.conversation.title else (peer?.fullName ?: item.conversation.title)
                    val displayPhoto = if (item.conversation.group) item.conversation.photoUri else (peer?.photoUri ?: UserEntity.DEFAULT_AVATAR_TOKEN)

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = BobiSoftBeige.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                BobiSoundEngine.play(BobiSound.OPEN_CHAT)
                                onOpenChat(item.conversation.id)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BobiAvatar(
                                photoUri = displayPhoto,
                                contentDescription = displayTitle,
                                size = 54.dp,
                                isOnline = peer?.online == true,
                                onClick = { onOpenChat(item.conversation.id) },
                                onLongPress = { viewModel.openFullScreenAvatar(it) }
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(displayTitle, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (currentUser.id in item.conversation.mutedByUids) {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(Icons.Default.NotificationsOff, contentDescription = "Muted", tint = BobiCoffeeMilk, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Text(
                                    text = item.lastMessage?.let { msg ->
                                        when (msg.type) {
                                            "VOICE" -> "Voice message"
                                            "PHOTO" -> "Photo"
                                            "VIDEO" -> "Video"
                                            "FILE" -> "File: ${msg.fileName}"
                                            "STICKER" -> "Sticker ${msg.text}"
                                            else -> msg.text
                                        }
                                    } ?: "Tap to start chatting",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BobiCoffeeMilk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (item.unreadCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(BobiYellow),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${item.unreadCount}", color = BobiDarkBrown, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            currentUser = currentUser,
            friends = friends,
            viewModel = viewModel,
            onCreated = { convId ->
                showCreateGroupDialog = false
                onOpenChat(convId)
            },
            onDismiss = { showCreateGroupDialog = false }
        )
    }

    if (showCallHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showCallHistoryDialog = false },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text(strings.callHistory, fontWeight = FontWeight.Bold) },
            text = {
                if (callHistory.isEmpty()) Text("No calls recorded yet.")
                else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(callHistory) { c ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                BobiAvatar(photoUri = c.peerPhotoUri, contentDescription = c.peerName, size = 38.dp, onLongPress = { viewModel.openFullScreenAvatar(it) })
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(c.peerName, fontWeight = FontWeight.Bold)
                                    Text("${if (c.video) "Video" else "Voice"} • ${c.status} • ${c.durationSec}s", style = MaterialTheme.typography.bodySmall, color = BobiCoffeeMilk)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCallHistoryDialog = false }) { Text("Close", color = BobiCoffeeMilk) } }
        )
    }
}

@Composable
private fun CreateGroupDialog(
    currentUser: UserEntity,
    friends: List<UserEntity>,
    viewModel: BobiViewModel,
    onCreated: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var groupName by remember { mutableStateOf("") }
    var groupPhoto by remember { mutableStateOf(UserEntity.DEFAULT_AVATAR_TOKEN) }
    val selectedIds = remember { mutableStateListOf<String>() }
    var isCreating by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch { viewModel.importPickedMedia(uri, "grp", "jpg").onSuccess { groupPhoto = it } }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        title = { Text("Create Group", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BobiAvatar(
                        photoUri = groupPhoto,
                        contentDescription = "Group photo",
                        size = 54.dp,
                        ringColor = BobiYellow,
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onLongPress = { viewModel.openFullScreenAvatar(it) }
                    )
                    Spacer(Modifier.width(10.dp))
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text("Group Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("Select Friends", fontWeight = FontWeight.Bold, color = BobiCoffeeMilk)
                LazyColumn(modifier = Modifier.height(180.dp)) {
                    items(friends) { f ->
                        val checked = f.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (checked) selectedIds.remove(f.id) else selectedIds.add(f.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = {
                                if (it) selectedIds.add(f.id) else selectedIds.remove(f.id)
                            })
                            Text("${f.fullName} (@${f.username})")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isCreating = true
                    scope.launch {
                        viewModel.repository.createGroupChat(
                            creatorId = currentUser.id,
                            title = groupName.ifBlank { "Bobi Group" },
                            photoUri = groupPhoto,
                            memberIds = selectedIds.toList()
                        ).onSuccess { convId ->
                            isCreating = false
                            onCreated(convId)
                        }.onFailure { err ->
                            isCreating = false
                            Toast.makeText(context, err.message ?: "Failed to create group", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                enabled = !isCreating,
                colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
            ) {
                if (isCreating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = BobiDarkBrown, strokeWidth = 2.dp)
                } else {
                    Text("Create", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isCreating) { Text("Cancel", color = BobiCoffeeMilk) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    conversationId: String,
    currentUser: UserEntity,
    conversations: List<ConversationUiModel>,
    allUsers: List<UserEntity>,
    viewModel: BobiViewModel,
    onStartCall: (convId: String, peerName: String, peerPhoto: String, isVideo: Boolean, isGroup: Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val convUi = conversations.firstOrNull { it.conversation.id == conversationId }
    val messages by viewModel.repository.observeMessages(conversationId).collectAsState(initial = emptyList())
    val userMap = remember(allUsers) { allUsers.associateBy { it.id } }

    val peer = remember(convUi, currentUser.id) {
        if (convUi?.conversation?.group == true) null
        else convUi?.members?.firstOrNull { it.id != currentUser.id }
    }
    val title = if (convUi?.conversation?.group == true) convUi.conversation.title else (peer?.fullName ?: "Chat")
    val photo = if (convUi?.conversation?.group == true) convUi.conversation.photoUri else (peer?.photoUri ?: UserEntity.DEFAULT_AVATAR_TOKEN)

    var messageText by remember { mutableStateOf("") }
    var showStickerSheet by remember { mutableStateOf(false) }
    var showGroupManageSheet by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableStateOf<Float?>(null) }

    // Voice recording
    var isRecordingVoice by remember { mutableStateOf(false) }
    var voiceRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var voiceFile by remember { mutableStateOf<File?>(null) }
    var voiceStartMs by remember { mutableLongStateOf(0L) }

    val listState = rememberLazyListState()
    LaunchedEffect(conversationId, messages.size) {
        viewModel.repository.markConversationRead(conversationId, currentUser.id)
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val mime = context.contentResolver.getType(uri).orEmpty()
                val isVideo = mime.startsWith("video")
                if (isVideo) uploadProgress = 0.05f
                viewModel.importPickedMedia(uri, "chat", if (isVideo) "mp4" else "jpg").onSuccess { path ->
                    viewModel.repository.sendMessage(
                        conversationId = conversationId,
                        senderId = currentUser.id,
                        type = if (isVideo) "VIDEO" else "PHOTO",
                        mediaUri = path,
                        durationMs = if (isVideo) MediaStorageHelper.getVideoDurationMs(context, path) else 0L,
                        onUploadProgress = { p -> if (isVideo) uploadProgress = p }
                    ).onSuccess {
                        BobiSoundEngine.play(BobiSound.SEND)
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Media upload failed", Toast.LENGTH_SHORT).show()
                    }
                    uploadProgress = null
                }.onFailure {
                    uploadProgress = null
                }
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val name = MediaStorageHelper.getFileDisplayName(context, uri)
                viewModel.importPickedMedia(uri, "file", "bin").onSuccess { path ->
                    viewModel.repository.sendMessage(
                        conversationId = conversationId,
                        senderId = currentUser.id,
                        type = "FILE",
                        mediaUri = path,
                        fileName = name
                    )
                    BobiSoundEngine.play(BobiSound.SEND)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { voiceRecorder?.release() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        // Top Chat Header with Voice Call & Video Call icons on top
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BobiSoftBeige.copy(alpha = 0.4f))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            BobiAvatar(
                photoUri = photo,
                contentDescription = title,
                size = 42.dp,
                isOnline = peer?.online == true,
                onLongPress = { viewModel.openFullScreenAvatar(it) }
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = if (convUi?.conversation?.group == true) "${convUi.members.size} members"
                    else if (peer?.online == true) "Online" else "Offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = BobiCoffeeMilk
                )
            }
            IconButton(
                onClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    onStartCall(conversationId, title, photo, false, convUi?.conversation?.group == true)
                },
                modifier = Modifier.testTag("chat_voice_call_button")
            ) {
                Icon(Icons.Default.Call, contentDescription = "Voice Call", tint = BobiDarkBrown)
            }
            IconButton(
                onClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    onStartCall(conversationId, title, photo, true, convUi?.conversation?.group == true)
                },
                modifier = Modifier.testTag("chat_video_call_button")
            ) {
                Icon(Icons.Default.Videocam, contentDescription = "Video Call", tint = BobiDarkBrown)
            }
            if (convUi?.conversation?.group == true) {
                IconButton(onClick = { showGroupManageSheet = true }) {
                    Icon(Icons.Default.Info, contentDescription = "Group Info", tint = BobiCoffeeMilk)
                }
            }
        }

        // Video Send Progress Bar
        uploadProgress?.let { progress ->
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Uploading video... ${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = BobiCoffeeMilk)
                LinearProgressIndicator(progress = { progress }, color = BobiYellow, modifier = Modifier.fillMaxWidth())
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isMe = msg.senderId == currentUser.id
                val sender = userMap[msg.senderId]
                ChatMessageBubble(
                    message = msg,
                    isMe = isMe,
                    sender = sender,
                    showSender = convUi?.conversation?.group == true && !isMe,
                    onAvatarLongPress = { viewModel.openFullScreenAvatar(it) },
                    onOpenFile = { path ->
                        scope.launch {
                            runCatching {
                                val file = when {
                                    path.startsWith("data:") -> {
                                        val ext = msg.fileName.substringAfterLast('.', "bin")
                                        MediaStorageHelper.materializeDataUriToCache(context, path, ext)
                                            ?: error("Invalid attachment")
                                    }
                                    path.startsWith("http://") || path.startsWith("https://") -> {
                                        val ext = msg.fileName.substringAfterLast('.', "bin")
                                        MediaStorageHelper.downloadRemoteMediaToCache(context, path, ext).getOrThrow()
                                    }
                                    else -> File(path)
                                }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, "*/*")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(intent)
                            }.onFailure { Toast.makeText(context, "Could not open file", Toast.LENGTH_SHORT).show() }
                        }
                    }
                )
            }
        }

        // Composer Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { showStickerSheet = !showStickerSheet }) {
                Icon(Icons.Default.EmojiEmotions, contentDescription = "Stickers", tint = BobiCoffeeMilk)
            }
            IconButton(onClick = {
                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            }) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = "Photo/Video", tint = BobiCoffeeMilk)
            }
            IconButton(onClick = { filePicker.launch(arrayOf("*/*")) }) {
                Icon(Icons.Default.AttachFile, contentDescription = "File", tint = BobiCoffeeMilk)
            }

            OutlinedTextField(
                value = messageText,
                onValueChange = { messageText = it },
                placeholder = { Text(if (isRecordingVoice) "Recording voice..." else "Message...") },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1f).testTag("chat_message_input")
            )

            Spacer(Modifier.width(6.dp))

            if (messageText.isBlank()) {
                IconButton(
                    onClick = {
                        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (!hasMic) {
                            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            return@IconButton
                        }
                        if (isRecordingVoice) {
                            runCatching {
                                voiceRecorder?.stop()
                                voiceRecorder?.release()
                            }
                            voiceRecorder = null
                            isRecordingVoice = false
                            val path = voiceFile?.absolutePath ?: return@IconButton
                            val dur = (System.currentTimeMillis() - voiceStartMs).coerceAtLeast(1000L)
                            scope.launch {
                                viewModel.repository.sendMessage(
                                    conversationId = conversationId,
                                    senderId = currentUser.id,
                                    type = "VOICE",
                                    mediaUri = path,
                                    durationMs = dur
                                )
                                BobiSoundEngine.play(BobiSound.SEND)
                            }
                        } else {
                            val outFile = File(MediaStorageHelper.mediaDir(context), "voice_${UUID.randomUUID()}.m4a")
                            voiceFile = outFile
                            voiceStartMs = System.currentTimeMillis()
                            @Suppress("DEPRECATION")
                            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
                            rec.apply {
                                setAudioSource(MediaRecorder.AudioSource.MIC)
                                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                setOutputFile(outFile.absolutePath)
                                prepare()
                                start()
                            }
                            voiceRecorder = rec
                            isRecordingVoice = true
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isRecordingVoice) BobiLightPink else BobiYellow)
                ) {
                    Icon(
                        if (isRecordingVoice) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = "Voice Message",
                        tint = BobiDarkBrown
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        val text = messageText
                        messageText = ""
                        BobiSoundEngine.play(BobiSound.SEND)
                        scope.launch {
                            viewModel.repository.sendMessage(
                                conversationId = conversationId,
                                senderId = currentUser.id,
                                type = "TEXT",
                                text = text
                            )
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(BobiYellow)
                        .testTag("chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = BobiDarkBrown)
                }
            }
        }

        if (showStickerSheet) {
            val stickers = listOf("☕", "💛", "🤎", "🎉", "🔥", "😍", "🥳", "🤗", "🥐", "✨", "👋", "🎵")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().background(BobiSoftBeige.copy(alpha = 0.5f))
            ) {
                items(stickers) { sticker ->
                    Text(
                        text = sticker,
                        fontSize = 30.sp,
                        modifier = Modifier.clickable {
                            BobiSoundEngine.play(BobiSound.SEND)
                            showStickerSheet = false
                            scope.launch {
                                viewModel.repository.sendMessage(
                                    conversationId = conversationId,
                                    senderId = currentUser.id,
                                    type = "STICKER",
                                    text = sticker
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    if (showGroupManageSheet && convUi != null) {
        GroupManagementSheet(
            convUi = convUi,
            currentUser = currentUser,
            allUsers = allUsers,
            viewModel = viewModel,
            onGroupLeftOrDeleted = {
                showGroupManageSheet = false
                onBack()
            },
            onDismiss = { showGroupManageSheet = false }
        )
    }
}

@Composable
private fun ChatMessageBubble(
    message: MessageEntity,
    isMe: Boolean,
    sender: UserEntity?,
    showSender: Boolean,
    onAvatarLongPress: (String) -> Unit,
    onOpenFile: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isMe) {
            BobiAvatar(
                photoUri = sender?.photoUri ?: UserEntity.DEFAULT_AVATAR_TOKEN,
                contentDescription = sender?.fullName ?: "User",
                size = 30.dp,
                onLongPress = onAvatarLongPress
            )
            Spacer(Modifier.width(6.dp))
        }

        Surface(
            color = if (message.type == "STICKER") androidx.compose.ui.graphics.Color.Transparent
            else if (isMe) BobiYellow else BobiSoftBeige,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.widthIn(max = 268.dp)
        ) {
            Column(modifier = Modifier.padding(if (message.type == "STICKER") 4.dp else 10.dp)) {
                if (showSender && sender != null) {
                    Text(sender.username, style = MaterialTheme.typography.labelSmall, color = BobiCoffeeMilk, fontWeight = FontWeight.Bold)
                }
                when (message.type) {
                    "STICKER" -> Text(message.text, fontSize = 46.sp)
                    "PHOTO", "STORY_REPLY" -> {
                        if (message.mediaUri.isNotBlank()) {
                            BobiMediaImage(
                                pathOrToken = message.mediaUri,
                                contentDescription = "Photo",
                                modifier = Modifier.size(200.dp).clip(RoundedCornerShape(14.dp))
                            )
                        }
                        if (message.text.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(message.text, color = BobiDarkBrown)
                        }
                    }
                    "VIDEO", "SHARED_POST" -> {
                        if (message.type == "VIDEO" ||
                            message.mediaUri.startsWith("data:video/", ignoreCase = true) ||
                            message.mediaUri.contains(".mp4", ignoreCase = true)
                        ) {
                            BobiVideoPlayer(
                                mediaUri = message.mediaUri,
                                modifier = Modifier.size(220.dp).clip(RoundedCornerShape(14.dp)),
                                autoPlayMuted = true
                            )
                        } else if (message.mediaUri.isNotBlank()) {
                            BobiMediaImage(
                                pathOrToken = message.mediaUri,
                                contentDescription = "Shared post",
                                modifier = Modifier.size(200.dp).clip(RoundedCornerShape(14.dp))
                            )
                        }
                        if (message.text.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(message.text, color = BobiDarkBrown, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    "VOICE" -> VoiceMessageWaveformRow(mediaUri = message.mediaUri, durationMs = message.durationMs)
                    "FILE" -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onOpenFile(message.mediaUri) }
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = null, tint = BobiDarkBrown)
                            Spacer(Modifier.width(6.dp))
                            Text(message.fileName.ifBlank { "Attachment" }, color = BobiDarkBrown, fontWeight = FontWeight.Bold)
                        }
                    }
                    else -> Text(message.text, color = BobiDarkBrown)
                }
            }
        }
    }
}

@Composable
private fun VoiceMessageWaveformRow(mediaUri: String, durationMs: Long) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    val bars = remember { listOf(10, 18, 26, 14, 24, 30, 16, 22, 12, 26, 18, 10) }

    DisposableEffect(mediaUri) {
        onDispose { player?.release() }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = {
                if (isPlaying) {
                    player?.pause()
                    isPlaying = false
                } else {
                    if (player == null) {
                        runCatching {
                            val dataSource = if (mediaUri.startsWith("data:")) {
                                MediaStorageHelper.materializeDataUriToCache(context, mediaUri, "m4a")?.absolutePath
                                    ?: mediaUri
                            } else {
                                mediaUri
                            }
                            val mp = MediaPlayer().apply {
                                setDataSource(dataSource)
                                setOnCompletionListener { isPlaying = false }
                            }
                            player = mp
                            if (dataSource.startsWith("http://") || dataSource.startsWith("https://")) {
                                mp.setOnPreparedListener {
                                    it.start()
                                    isPlaying = true
                                }
                                mp.prepareAsync()
                            } else {
                                mp.prepare()
                                mp.start()
                                isPlaying = true
                            }
                        }
                    } else {
                        player?.start()
                        isPlaying = true
                    }
                }
            },
            modifier = Modifier.size(36.dp).clip(CircleShape).background(BobiDarkBrown)
        ) {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = "Play voice",
                tint = BobiWhite
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            bars.forEach { h ->
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(h.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(BobiDarkBrown)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text("${(durationMs / 1000).coerceAtLeast(1)}s", style = MaterialTheme.typography.labelSmall, color = BobiDarkBrown)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupManagementSheet(
    convUi: ConversationUiModel,
    currentUser: UserEntity,
    allUsers: List<UserEntity>,
    viewModel: BobiViewModel,
    onGroupLeftOrDeleted: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val isAdmin = currentUser.id in convUi.adminIds
    val memberIds = convUi.members.map { it.id }.toSet()
    val nonMembers = allUsers.filter { it.id !in memberIds }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Text(convUi.conversation.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Mute Group Notifications", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Switch(
                    checked = currentUser.id in convUi.conversation.mutedByUids,
                    onCheckedChange = { muted ->
                        scope.launch { viewModel.repository.setGroupMuted(convUi.conversation.id, muted) }
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            Text("Members (${convUi.members.size})", fontWeight = FontWeight.Bold, color = BobiCoffeeMilk)
            LazyColumn(modifier = Modifier.height(180.dp)) {
                items(convUi.members) { member ->
                    val memberIsAdmin = member.id in convUi.adminIds
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BobiAvatar(photoUri = member.photoUri, contentDescription = member.fullName, size = 36.dp, onLongPress = { viewModel.openFullScreenAvatar(it) })
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.fullName, fontWeight = FontWeight.Bold)
                            if (memberIsAdmin) Text("Admin", style = MaterialTheme.typography.labelSmall, color = BobiCoffeeMilk)
                        }
                        if (isAdmin && member.id != currentUser.id) {
                            TextButton(onClick = {
                                scope.launch { viewModel.repository.setGroupAdmin(convUi.conversation.id, member.id, !memberIsAdmin) }
                            }) {
                                Text(if (memberIsAdmin) "Remove Admin" else "Make Admin", color = BobiCoffeeMilk)
                            }
                            TextButton(onClick = {
                                scope.launch { viewModel.repository.removeGroupMember(convUi.conversation.id, member.id) }
                            }) {
                                Text("Remove", color = BobiDarkBrown)
                            }
                        }
                    }
                }
            }

            if (isAdmin && nonMembers.isNotEmpty()) {
                Text("Add Friends", fontWeight = FontWeight.Bold, color = BobiCoffeeMilk)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    items(nonMembers) { friend ->
                        Surface(
                            color = BobiSoftBeige,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.clickable {
                                scope.launch { viewModel.repository.addGroupMember(convUi.conversation.id, friend.id) }
                            }
                        ) {
                            Text("+ ${friend.username}", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        scope.launch {
                            viewModel.repository.removeGroupMember(convUi.conversation.id, currentUser.id)
                            onGroupLeftOrDeleted()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiSoftBeige, contentColor = BobiDarkBrown),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Leave", fontWeight = FontWeight.Bold)
                }
                if (isAdmin) {
                    Button(
                        onClick = {
                            scope.launch {
                                viewModel.repository.deleteGroup(convUi.conversation.id)
                                onGroupLeftOrDeleted()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiLightPink, contentColor = BobiDarkBrown),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Delete Group", fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}
