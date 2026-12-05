package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.BobiFilters
import com.example.core.BobiSound
import com.example.core.BobiSoundEngine
import com.example.core.LocalBobiStrings
import com.example.core.MediaStorageHelper
import com.example.data.CommentUiModel
import com.example.data.LiveStreamEntity
import com.example.data.PostUiModel
import com.example.data.StoryGroupUiModel
import com.example.data.UserEntity
import com.example.ui.components.BobiAvatar
import com.example.ui.components.BobiHeartExplosion
import com.example.ui.components.BobiMediaImage
import com.example.ui.components.BobiVideoPlayer
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.theme.BobiCoffeeMilk
import com.example.ui.theme.BobiDarkBrown
import com.example.ui.theme.BobiLightPink
import com.example.ui.theme.BobiSeenGrey
import com.example.ui.theme.BobiSoftBeige
import com.example.ui.theme.BobiWarmCream
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.ui.viewmodel.BobiViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeFeedScreen(
    currentUser: UserEntity,
    posts: List<PostUiModel>,
    storyGroups: List<StoryGroupUiModel>,
    activeLives: List<LiveStreamEntity>,
    allUsers: List<UserEntity>,
    selectedLanguageCode: String,
    viewModel: BobiViewModel,
    onOpenCameraForStory: () -> Unit,
    onOpenStoryGroup: (StoryGroupUiModel) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenLive: (LiveStreamEntity) -> Unit,
    onOpenBluetoothShare: () -> Unit,
    onOpenChat: (String) -> Unit
) {
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    var commentSheetPost by remember { mutableStateOf<PostUiModel?>(null) }
    var shareSheetPost by remember { mutableStateOf<PostUiModel?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.bobi_logo),
                contentDescription = strings.appName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.5.dp, BobiYellow, RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = strings.appName,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )

            if (activeLives.isNotEmpty()) {
                Surface(
                    color = BobiYellow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .clickable {
                            BobiSoundEngine.play(BobiSound.TAP)
                            onOpenLive(activeLives.first())
                        }
                        .padding(end = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LiveTv, contentDescription = null, tint = BobiDarkBrown, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${strings.live} (${activeLives.size})", color = BobiDarkBrown, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            IconButton(
                onClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    onOpenBluetoothShare()
                },
                modifier = Modifier.size(44.dp).testTag("home_bluetooth_button")
            ) {
                Icon(Icons.Default.Bluetooth, contentDescription = strings.bluetoothShareApp, tint = BobiCoffeeMilk)
            }

            IconButton(
                onClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    showLanguageDialog = true
                },
                modifier = Modifier.size(44.dp).testTag("home_language_button")
            ) {
                Icon(Icons.Default.Language, contentDescription = strings.language, tint = BobiCoffeeMilk)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // Stories Row
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Add Story Tile
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(72.dp)
                                .clickable {
                                    BobiSoundEngine.play(BobiSound.CAMERA)
                                    onOpenCameraForStory()
                                }
                                .testTag("add_story_tile")
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                BobiAvatar(
                                    photoUri = currentUser.photoUri,
                                    contentDescription = strings.yourStory,
                                    size = 64.dp,
                                    ringColor = BobiSoftBeige,
                                    onClick = onOpenCameraForStory,
                                    onLongPress = { viewModel.openFullScreenAvatar(it) }
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(BobiYellow)
                                        .border(2.dp, BobiWhite, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = BobiDarkBrown, modifier = Modifier.size(14.dp))
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = strings.yourStory,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Active Story Groups
                    items(storyGroups, key = { it.author.id }) { group ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(72.dp)
                                .clickable {
                                    BobiSoundEngine.play(BobiSound.TAP)
                                    onOpenStoryGroup(group)
                                }
                        ) {
                            BobiAvatar(
                                photoUri = group.author.photoUri,
                                contentDescription = group.author.fullName,
                                size = 64.dp,
                                ringColor = if (group.hasUnseen) BobiCoffeeMilk else BobiSeenGrey,
                                isOnline = group.author.online,
                                onClick = { onOpenStoryGroup(group) },
                                onLongPress = { viewModel.openFullScreenAvatar(it) }
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = group.author.username,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Active Live Streams Banner
            if (activeLives.isNotEmpty()) {
                item {
                    val userMap = allUsers.associateBy { it.id }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(activeLives, key = { it.id }) { live ->
                            val host = userMap[live.hostId]
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = BobiSoftBeige,
                                modifier = Modifier.clickable {
                                    BobiSoundEngine.play(BobiSound.TAP)
                                    onOpenLive(live)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(color = BobiYellow, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            strings.live,
                                            color = BobiDarkBrown,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text("${host?.username ?: "Host"}: ${live.title}", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            if (posts.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(containerColor = BobiWarmCream),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.bobi_logo),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp))
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(strings.emptyFeedTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BobiDarkBrown, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(6.dp))
                            Text(strings.emptyFeedSubtitle, style = MaterialTheme.typography.bodyMedium, color = BobiCoffeeMilk, textAlign = TextAlign.Center)
                        }
                    }
                }
            } else {
                items(posts, key = { it.post.id }) { item ->
                    PostCard(
                        postUi = item,
                        onLike = {
                            BobiSoundEngine.play(BobiSound.LIKE)
                            scope.launch {
                                viewModel.repository.togglePostLike(item.post.id, currentUser.id, item.isLiked)
                            }
                        },
                        onDoubleTapLike = {
                            if (!item.isLiked) {
                                BobiSoundEngine.play(BobiSound.LIKE)
                                scope.launch {
                                    viewModel.repository.togglePostLike(item.post.id, currentUser.id, false)
                                }
                            } else {
                                BobiSoundEngine.play(BobiSound.LIKE)
                            }
                        },
                        onComment = {
                            BobiSoundEngine.play(BobiSound.COMMENT)
                            commentSheetPost = item
                        },
                        onShare = {
                            BobiSoundEngine.play(BobiSound.SHARE)
                            shareSheetPost = item
                        },
                        onSave = {
                            BobiSoundEngine.play(BobiSound.TAP)
                            scope.launch {
                                viewModel.repository.togglePostSave(item.post.id, currentUser.id, item.isSaved)
                            }
                        },
                        onAuthorClick = { item.author?.let { onOpenUserProfile(it.id) } },
                        onAvatarLongPress = { viewModel.openFullScreenAvatar(it) }
                    )
                }
            }
        }
    }

    commentSheetPost?.let { postUi ->
        CommentsBottomSheet(
            postUi = postUi,
            currentUser = currentUser,
            viewModel = viewModel,
            onAuthorClick = {
                commentSheetPost = null
                onOpenUserProfile(it)
            },
            onDismiss = { commentSheetPost = null }
        )
    }

    shareSheetPost?.let { postUi ->
        SharePostBottomSheet(
            postUi = postUi,
            currentUser = currentUser,
            allUsers = allUsers,
            viewModel = viewModel,
            onSentToChat = { convId ->
                shareSheetPost = null
                onOpenChat(convId)
            },
            onDismiss = { shareSheetPost = null }
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selectedCode = selectedLanguageCode,
            onSelect = {
                viewModel.setLanguageCode(it.code)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }
}

@Composable
fun PostCard(
    postUi: PostUiModel,
    onLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onComment: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onAuthorClick: () -> Unit,
    onAvatarLongPress: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showHeartExplosion by remember { mutableStateOf(false) }
    val heartScale = remember { Animatable(1f) }
    val filterPreset = remember(postUi.post.filterName) { BobiFilters.byName(postUi.post.filterName) }

    LaunchedEffect(showHeartExplosion) {
        if (showHeartExplosion) {
            delay(750)
            showHeartExplosion = false
        }
    }

    LaunchedEffect(postUi.isLiked) {
        if (postUi.isLiked) {
            heartScale.animateTo(1.35f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            heartScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy))
        }
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .border(1.dp, BobiSoftBeige.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
    ) {
        Column {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BobiAvatar(
                    photoUri = postUi.author?.photoUri ?: UserEntity.DEFAULT_AVATAR_TOKEN,
                    contentDescription = postUi.author?.fullName ?: "User",
                    size = 42.dp,
                    ringColor = BobiSoftBeige,
                    isOnline = postUi.author?.online == true,
                    onClick = onAuthorClick,
                    onLongPress = onAvatarLongPress
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f).clickable(onClick = onAuthorClick)) {
                    Text(postUi.author?.fullName ?: "Bobi User", fontWeight = FontWeight.Bold)
                    Text("@${postUi.author?.username ?: "user"}", style = MaterialTheme.typography.bodySmall, color = BobiCoffeeMilk)
                }
                if (postUi.post.filterName != "Original") {
                    Surface(color = BobiSoftBeige, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            postUi.post.filterName,
                            style = MaterialTheme.typography.labelSmall,
                            color = BobiDarkBrown,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Media Area with Double Tap Light Brown Heart Explosion (#C9A87C)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(BobiSoftBeige)
                    .pointerInput(postUi.post.id) {
                        detectTapGestures(
                            onDoubleTap = {
                                showHeartExplosion = true
                                onDoubleTapLike()
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (postUi.post.mediaType == "VIDEO") {
                    BobiVideoPlayer(
                        mediaUri = postUi.post.mediaUri,
                        modifier = Modifier.fillMaxSize(),
                        autoPlayMuted = true
                    )
                } else {
                    BobiMediaImage(
                        pathOrToken = postUi.post.mediaUri,
                        contentDescription = postUi.post.caption,
                        colorFilter = filterPreset.toColorFilter(),
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (filterPreset.blurRadius > 0.dp) Modifier.blur(filterPreset.blurRadius) else Modifier)
                    )
                }

                BobiHeartExplosion(visible = showHeartExplosion)
            }

            // Action Row: Heart + count, Comment + count, Share, Download, Save
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onLike)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("post_like_button")
                ) {
                    Icon(
                        imageVector = if (postUi.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (postUi.isLiked) BobiCoffeeMilk else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(24.dp).scale(heartScale.value)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "${postUi.likesCount}",
                        fontWeight = FontWeight.Bold,
                        color = if (postUi.isLiked) BobiCoffeeMilk else MaterialTheme.colorScheme.onBackground
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onComment)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("post_comment_button")
                ) {
                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = "Comments", modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("${postUi.commentsCount}", fontWeight = FontWeight.Bold)
                }

                IconButton(onClick = onShare, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.Share, contentDescription = "Share")
                }

                IconButton(
                    onClick = {
                        BobiSoundEngine.play(BobiSound.TAP)
                        scope.launch {
                            val res = MediaStorageHelper.saveMediaToGallery(
                                context,
                                postUi.post.mediaUri,
                                isVideo = postUi.post.mediaType == "VIDEO"
                            )
                            Toast.makeText(
                                context,
                                if (res.isSuccess) "Downloaded to Gallery!" else "Download failed",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.Download, contentDescription = "Download to gallery")
                }

                Spacer(Modifier.weight(1f))

                IconButton(onClick = onSave, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = if (postUi.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Save post",
                        tint = if (postUi.isSaved) BobiCoffeeMilk else MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            if (postUi.post.caption.isNotBlank()) {
                Text(
                    text = "${postUi.author?.username ?: "user"}  ${postUi.post.caption}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    postUi: PostUiModel,
    currentUser: UserEntity,
    viewModel: BobiViewModel,
    onAuthorClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalBobiStrings.current
    val scope = rememberCoroutineScope()
    val comments by viewModel.repository.observeComments(postUi.post.id, currentUser.id).collectAsState(initial = emptyList())
    var commentText by remember { mutableStateOf("") }
    var replyToComment by remember { mutableStateOf<CommentUiModel?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(460.dp)
                .padding(horizontal = 16.dp)
        ) {
            Text("${strings.comments} (${comments.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(comments, key = { it.comment.id }) { c ->
                    val isReply = c.comment.parentCommentId != null
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = if (isReply) 34.dp else 0.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        BobiAvatar(
                            photoUri = c.author?.photoUri ?: UserEntity.DEFAULT_AVATAR_TOKEN,
                            contentDescription = c.author?.username ?: "user",
                            size = 34.dp,
                            onClick = { c.author?.let { onAuthorClick(it.id) } },
                            onLongPress = { viewModel.openFullScreenAvatar(it) }
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(c.author?.username ?: "user", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                            Text(c.comment.text, style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(
                                    text = "${c.likesCount} ${strings.likes}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (c.isLiked) BobiCoffeeMilk else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                                    modifier = Modifier.clickable {
                                        BobiSoundEngine.play(BobiSound.LIKE)
                                        scope.launch {
                                            viewModel.repository.toggleCommentLike(postUi.post.id, c.comment.id, currentUser.id, c.isLiked)
                                        }
                                    }
                                )
                                Text(
                                    text = strings.reply,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BobiCoffeeMilk,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        BobiSoundEngine.play(BobiSound.TAP)
                                        replyToComment = c
                                    }
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                BobiSoundEngine.play(BobiSound.LIKE)
                                scope.launch {
                                    viewModel.repository.toggleCommentLike(postUi.post.id, c.comment.id, currentUser.id, c.isLiked)
                                }
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                if (c.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Like comment",
                                tint = if (c.isLiked) BobiCoffeeMilk else MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            replyToComment?.let { target ->
                Surface(color = BobiSoftBeige, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Replying to @${target.author?.username ?: "user"}", style = MaterialTheme.typography.labelSmall)
                        Text("Cancel", color = BobiCoffeeMilk, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { replyToComment = null })
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    placeholder = { Text(strings.writeComment) },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (commentText.isNotBlank()) {
                            BobiSoundEngine.play(BobiSound.SEND)
                            val textToSend = commentText
                            val parentId = replyToComment?.comment?.id
                            commentText = ""
                            replyToComment = null
                            scope.launch {
                                viewModel.repository.addComment(postUi.post.id, currentUser.id, textToSend, parentId)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharePostBottomSheet(
    postUi: PostUiModel,
    currentUser: UserEntity,
    allUsers: List<UserEntity>,
    viewModel: BobiViewModel,
    onSentToChat: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalBobiStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val friends = allUsers.filter { it.id != currentUser.id }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text(strings.share, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))

            Text(strings.shareToBobi, fontWeight = FontWeight.Bold, color = BobiCoffeeMilk)
            Spacer(Modifier.height(8.dp))
            if (friends.isEmpty()) {
                Text("No friends yet to send inside Bobi. Scan a QR code or create another account!", style = MaterialTheme.typography.bodySmall)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(friends) { friend ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                BobiSoundEngine.play(BobiSound.SEND)
                                scope.launch {
                                    viewModel.repository.getOrCreateDirectChat(currentUser.id, friend.id)
                                        .onSuccess { convId ->
                                            viewModel.repository.sendMessage(
                                                conversationId = convId,
                                                senderId = currentUser.id,
                                                type = "SHARED_POST",
                                                text = postUi.post.caption.ifBlank { "Shared a post" },
                                                mediaUri = postUi.post.mediaUri,
                                                sharedPostId = postUi.post.id
                                            )
                                            onSentToChat(convId)
                                        }
                                }
                            }
                        ) {
                            BobiAvatar(
                                photoUri = friend.photoUri,
                                contentDescription = friend.fullName,
                                size = 54.dp,
                                onLongPress = { viewModel.openFullScreenAvatar(it) }
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(friend.username, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShareOptionTile(
                    icon = Icons.Default.Bluetooth,
                    label = strings.shareBluetooth,
                    modifier = Modifier.weight(1f)
                ) {
                    scope.launch { shareMediaViaPackage(context, postUi, null) }
                }
                ShareOptionTile(
                    icon = Icons.Default.Share,
                    label = strings.shareWhatsApp,
                    modifier = Modifier.weight(1f)
                ) {
                    scope.launch { shareMediaViaPackage(context, postUi, "com.whatsapp") }
                }
                ShareOptionTile(
                    icon = Icons.Default.ContentCopy,
                    label = strings.copyLink,
                    modifier = Modifier.weight(1f)
                ) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Bobi Post", "https://bobi.social/post/${postUi.post.id}"))
                    Toast.makeText(context, "Link copied!", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ShareOptionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = BobiSoftBeige,
        modifier = modifier.clickable {
            BobiSoundEngine.play(BobiSound.SHARE)
            onClick()
        }
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = BobiDarkBrown)
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = BobiDarkBrown)
        }
    }
}

private suspend fun shareMediaViaPackage(context: Context, postUi: PostUiModel, targetPackage: String?) {
    runCatching {
        val file = when {
            postUi.post.mediaUri.startsWith("data:") -> {
                val ext = if (postUi.post.mediaType == "VIDEO") "mp4" else "jpg"
                MediaStorageHelper.materializeDataUriToCache(context, postUi.post.mediaUri, ext)
            }
            postUi.post.mediaUri.startsWith("http://") || postUi.post.mediaUri.startsWith("https://") -> {
                val ext = if (postUi.post.mediaType == "VIDEO") "mp4" else "jpg"
                MediaStorageHelper.downloadRemoteMediaToCache(context, postUi.post.mediaUri, ext).getOrNull()
            }
            postUi.post.mediaUri.isNotBlank() && !postUi.post.mediaUri.startsWith("res://") -> {
                File(postUi.post.mediaUri).takeIf { it.exists() }
            }
            else -> null
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (postUi.post.mediaType == "VIDEO") "video/mp4" else "image/*"
            if (file != null && file.exists()) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            putExtra(
                Intent.EXTRA_TEXT,
                listOfNotNull(postUi.post.caption.takeIf { it.isNotBlank() }, postUi.post.mediaUri.takeIf { it.startsWith("http") }).joinToString("\n")
            )
            if (targetPackage != null) setPackage(targetPackage)
        }
        context.startActivity(Intent.createChooser(intent, "Share Bobi Post"))
    }.onFailure {
        Toast.makeText(context, "App not installed on device", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun SearchScreen(
    currentUser: UserEntity,
    allUsers: List<UserEntity>,
    allPosts: List<PostUiModel>,
    viewModel: BobiViewModel,
    onOpenUserProfile: (String) -> Unit,
    onOpenPost: (PostUiModel) -> Unit
) {
    val strings = LocalBobiStrings.current
    var query by remember { mutableStateOf("") }

    val matchingUsers = remember(query, allUsers) {
        val q = query.trim().lowercase()
        if (q.isBlank()) allUsers.filter { it.id != currentUser.id }
        else allUsers.filter {
            it.fullName.lowercase().contains(q) || it.username.lowercase().contains(q)
        }
    }

    val matchingPosts = remember(query, allPosts) {
        val q = query.trim().lowercase()
        if (q.isBlank()) allPosts.sortedByDescending { it.likesCount + it.commentsCount }
        else allPosts.filter {
            it.post.caption.lowercase().contains(q) ||
                it.post.tags.lowercase().contains(q) ||
                (it.author?.username?.lowercase()?.contains(q) == true)
        }
    }

    val trendingTags = remember(allPosts) {
        allPosts.flatMap { it.post.tags.split(" ") }
            .filter { it.startsWith("#") && it.length > 1 }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(10)
            .map { it.key }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.searchPlaceholder) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = BobiCoffeeMilk) },
            singleLine = true,
            shape = RoundedCornerShape(22.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BobiCoffeeMilk,
                unfocusedBorderColor = BobiSoftBeige
            ),
            modifier = Modifier.fillMaxWidth().testTag("search_input")
        )

        if (trendingTags.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(strings.trending, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(trendingTags) { tag ->
                    Surface(
                        color = BobiSoftBeige,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.clickable {
                            BobiSoundEngine.play(BobiSound.TAP)
                            query = tag
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Tag, contentDescription = null, tint = BobiDarkBrown, modifier = Modifier.size(14.dp))
                            Text(tag.removePrefix("#"), fontWeight = FontWeight.Bold, color = BobiDarkBrown, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        if (matchingUsers.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("People", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(matchingUsers, key = { it.id }) { user ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = BobiSoftBeige.copy(alpha = 0.55f),
                        modifier = Modifier
                            .width(126.dp)
                            .clickable {
                                BobiSoundEngine.play(BobiSound.TAP)
                                onOpenUserProfile(user.id)
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            BobiAvatar(
                                photoUri = user.photoUri,
                                contentDescription = user.fullName,
                                size = 54.dp,
                                isOnline = user.online,
                                onClick = { onOpenUserProfile(user.id) },
                                onLongPress = { viewModel.openFullScreenAvatar(it) }
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(user.fullName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("@${user.username}", style = MaterialTheme.typography.labelSmall, color = BobiCoffeeMilk, maxLines = 1)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("Explore Posts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))

        if (matchingPosts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No matching posts yet", color = BobiCoffeeMilk)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(bottom = 100.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(matchingPosts, key = { it.post.id }) { item ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(BobiSoftBeige)
                            .clickable {
                                BobiSoundEngine.play(BobiSound.TAP)
                                onOpenPost(item)
                            }
                    ) {
                        BobiMediaImage(
                            pathOrToken = item.post.mediaUri,
                            contentDescription = item.post.caption,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (item.post.mediaType == "VIDEO") {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Video",
                                tint = BobiWhite,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(BobiDarkBrown.copy(alpha = 0.6f))
                            )
                        }
                    }
                }
            }
        }
    }
}
