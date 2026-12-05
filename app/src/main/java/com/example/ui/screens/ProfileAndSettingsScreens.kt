package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BobiLanguages
import com.example.core.BobiSound
import com.example.core.BobiSoundEngine
import com.example.core.LocalBobiStrings
import com.example.data.BlockEntity
import com.example.data.BobiSettingsState
import com.example.data.CallHistoryEntity
import com.example.data.FollowEntity
import com.example.data.PostUiModel
import com.example.data.StoryEntity
import com.example.data.UserEntity
import com.example.ui.components.BobiAvatar
import com.example.ui.components.BobiMediaImage
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.theme.BobiCoffeeMilk
import com.example.ui.theme.BobiDarkBrown
import com.example.ui.theme.BobiLightPink
import com.example.ui.theme.BobiSoftBeige
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.ui.viewmodel.BobiViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profileUser: UserEntity,
    currentUser: UserEntity,
    allUsers: List<UserEntity>,
    allPosts: List<PostUiModel>,
    allFollows: List<FollowEntity>,
    blockedUsers: List<BlockEntity>,
    callHistory: List<CallHistoryEntity>,
    settings: BobiSettingsState,
    viewModel: BobiViewModel,
    onOpenQr: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenStory: (StoryEntity) -> Unit,
    onOpenPost: (PostUiModel) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val strings = LocalBobiStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isMe = profileUser.id == currentUser.id
    val highlights by viewModel.repository.observeUserHighlights(profileUser.id).collectAsState(initial = emptyList())

    val myPosts = remember(allPosts, profileUser.id) { allPosts.filter { it.post.authorId == profileUser.id } }
    val savedPosts = remember(allPosts) { allPosts.filter { it.isSaved } }
    val followersCount = remember(allFollows, profileUser.id) { allFollows.count { it.followingId == profileUser.id } }
    val followingCount = remember(allFollows, profileUser.id) { allFollows.count { it.followerId == profileUser.id } }
    val isFollowing = remember(allFollows, currentUser.id, profileUser.id) {
        allFollows.any { it.followerId == currentUser.id && it.followingId == profileUser.id }
    }
    val isBlocked = remember(blockedUsers, profileUser.id) { blockedUsers.any { it.blockedId == profileUser.id } }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Posts, 1 = Saved, 2 = Highlights
    var showEditDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var showCallHistoryDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
            Text(
                text = "@${profileUser.username}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (isMe) {
                IconButton(
                    onClick = {
                        BobiSoundEngine.play(BobiSound.TAP)
                        onOpenQr()
                    },
                    modifier = Modifier.size(48.dp).testTag("profile_qr_button")
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = strings.myQrCode, tint = BobiCoffeeMilk)
                }
                IconButton(
                    onClick = {
                        BobiSoundEngine.play(BobiSound.TAP)
                        showSettingsSheet = true
                    },
                    modifier = Modifier.size(48.dp).testTag("profile_settings_button")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = strings.settings, tint = MaterialTheme.colorScheme.onBackground)
                }
            }
        }

        // Profile Summary Card
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = BobiSoftBeige.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BobiAvatar(
                        photoUri = profileUser.photoUri,
                        contentDescription = profileUser.fullName,
                        size = 82.dp,
                        ringColor = BobiCoffeeMilk,
                        isOnline = profileUser.online,
                        onLongPress = { viewModel.openFullScreenAvatar(it) }
                    )
                    Spacer(Modifier.width(16.dp))
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ProfileStatColumn(myPosts.size.toString(), strings.posts)
                        ProfileStatColumn(followersCount.toString(), strings.followers)
                        ProfileStatColumn(followingCount.toString(), strings.following)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(profileUser.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (profileUser.privateAccount) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Default.Lock, contentDescription = "Private account", tint = BobiCoffeeMilk, modifier = Modifier.size(16.dp))
                    }
                }
                if (profileUser.bio.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(profileUser.bio, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(12.dp))

                if (isMe) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                BobiSoundEngine.play(BobiSound.TAP)
                                showEditDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.editProfile, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                BobiSoundEngine.play(BobiSound.TAP)
                                onOpenQr()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BobiSoftBeige, contentColor = BobiDarkBrown),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.myQrCode, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                BobiSoundEngine.play(BobiSound.FOLLOW)
                                scope.launch {
                                    viewModel.repository.toggleFollow(currentUser.id, profileUser.id, isFollowing)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isFollowing) BobiSoftBeige else BobiYellow,
                                contentColor = BobiDarkBrown
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).testTag("follow_toggle_button")
                        ) {
                            Text(if (isFollowing) strings.following else strings.follow, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                BobiSoundEngine.play(BobiSound.OPEN_CHAT)
                                scope.launch {
                                    viewModel.repository.getOrCreateDirectChat(currentUser.id, profileUser.id)
                                        .onSuccess(onOpenChat)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BobiSoftBeige, contentColor = BobiDarkBrown),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.messages, fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = {
                                BobiSoundEngine.play(BobiSound.TAP)
                                scope.launch {
                                    if (isBlocked) viewModel.repository.unblockUser(currentUser.id, profileUser.id)
                                    else viewModel.repository.blockUser(currentUser.id, profileUser.id)
                                }
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(BobiLightPink)
                        ) {
                            Icon(Icons.Default.Block, contentDescription = "Block user", tint = BobiDarkBrown)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Tabs: Posts | Saved (for me) | Highlights
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = if (isMe) {
                listOf(
                    Triple(0, Icons.Default.GridOn, strings.posts),
                    Triple(1, Icons.Default.Bookmark, strings.saved),
                    Triple(2, Icons.Default.AutoAwesome, strings.highlights)
                )
            } else {
                listOf(
                    Triple(0, Icons.Default.GridOn, strings.posts),
                    Triple(2, Icons.Default.AutoAwesome, strings.highlights)
                )
            }
            tabs.forEach { (idx, icon, label) ->
                val active = selectedTab == idx
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) BobiYellow else BobiSoftBeige.copy(alpha = 0.6f))
                        .clickable {
                            BobiSoundEngine.play(BobiSound.TAP)
                            selectedTab = idx
                        }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = label, tint = BobiDarkBrown, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = BobiDarkBrown, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        when (selectedTab) {
            0, 1 -> {
                val displayPosts = if (selectedTab == 0) myPosts else savedPosts
                if (displayPosts.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (selectedTab == 0) "No posts yet" else "No saved posts yet",
                            color = BobiCoffeeMilk,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(displayPosts, key = { it.post.id }) { item ->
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
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(BobiDarkBrown.copy(alpha = 0.6f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                if (highlights.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No Story Highlights yet. Save a Story as Highlight!", color = BobiCoffeeMilk)
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(highlights, key = { it.id }) { story ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable {
                                    BobiSoundEngine.play(BobiSound.TAP)
                                    onOpenStory(story)
                                }
                            ) {
                                BobiMediaImage(
                                    pathOrToken = story.mediaUri,
                                    contentDescription = story.highlightTitle,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .border(3.dp, BobiCoffeeMilk, CircleShape)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = story.highlightTitle.ifBlank { "Highlight" },
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            user = currentUser,
            viewModel = viewModel,
            onDismiss = { showEditDialog = false }
        )
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(strings.settings, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))

                SettingsSwitchRow(
                    icon = Icons.Default.VolumeUp,
                    title = strings.soundEffects,
                    checked = settings.soundEnabled,
                    onCheckedChange = {
                        viewModel.setSoundEnabled(it)
                    }
                )
                SettingsSwitchRow(
                    icon = Icons.Default.Notifications,
                    title = strings.notifications,
                    checked = settings.notificationsEnabled,
                    onCheckedChange = {
                        BobiSoundEngine.play(BobiSound.TAP)
                        viewModel.setNotificationsEnabled(it)
                    }
                )
                SettingsSwitchRow(
                    icon = Icons.Default.DarkMode,
                    title = strings.darkMode,
                    checked = settings.darkModeEnabled,
                    onCheckedChange = {
                        BobiSoundEngine.play(BobiSound.TAP)
                        viewModel.setDarkModeEnabled(it)
                    }
                )
                SettingsSwitchRow(
                    icon = Icons.Default.Lock,
                    title = strings.privateAccount,
                    checked = currentUser.privateAccount,
                    onCheckedChange = { priv ->
                        BobiSoundEngine.play(BobiSound.TAP)
                        scope.launch { viewModel.repository.setPrivateAccount(currentUser.id, priv) }
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            BobiSoundEngine.play(BobiSound.TAP)
                            showLanguageDialog = true
                        }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = BobiCoffeeMilk)
                    Spacer(Modifier.width(12.dp))
                    Text(strings.language, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(BobiLanguages.byCode(settings.languageCode).nativeName, color = BobiCoffeeMilk, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            BobiSoundEngine.play(BobiSound.TAP)
                            showBlockedDialog = true
                        }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Block, contentDescription = null, tint = BobiCoffeeMilk)
                    Spacer(Modifier.width(12.dp))
                    Text(strings.blockedUsers, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("${blockedUsers.size}", color = BobiCoffeeMilk, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            BobiSoundEngine.play(BobiSound.TAP)
                            showCallHistoryDialog = true
                        }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, tint = BobiCoffeeMilk)
                    Spacer(Modifier.width(12.dp))
                    Text(strings.callHistory, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("${callHistory.size}", color = BobiCoffeeMilk, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = {
                        BobiSoundEngine.play(BobiSound.TAP)
                        showSettingsSheet = false
                        viewModel.logout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiLightPink, contentColor = BobiDarkBrown),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.logout, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selectedCode = settings.languageCode,
            onSelect = {
                viewModel.setLanguageCode(it.code)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showBlockedDialog) {
        val userMap = allUsers.associateBy { it.id }
        AlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text(strings.blockedUsers, fontWeight = FontWeight.Bold) },
            text = {
                if (blockedUsers.isEmpty()) {
                    Text("You haven't blocked any users.")
                } else {
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        items(blockedUsers) { block ->
                            val user = userMap[block.blockedId]
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(user?.fullName ?: block.blockedId, fontWeight = FontWeight.SemiBold)
                                TextButton(onClick = {
                                    scope.launch { viewModel.repository.unblockUser(currentUser.id, block.blockedId) }
                                }) {
                                    Text("Unblock", color = BobiCoffeeMilk)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBlockedDialog = false }) { Text("Close", color = BobiCoffeeMilk) }
            }
        )
    }

    if (showCallHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showCallHistoryDialog = false },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text(strings.callHistory, fontWeight = FontWeight.Bold) },
            text = {
                if (callHistory.isEmpty()) {
                    Text("No calls yet.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(callHistory) { call ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BobiAvatar(
                                    photoUri = call.peerPhotoUri,
                                    contentDescription = call.peerName,
                                    size = 38.dp,
                                    onLongPress = { viewModel.openFullScreenAvatar(it) }
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(call.peerName, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${if (call.video) "Video" else "Voice"} • ${call.status} • ${call.durationSec}s",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BobiCoffeeMilk
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCallHistoryDialog = false }) { Text("Close", color = BobiCoffeeMilk) }
            }
        )
    }
}

@Composable
private fun ProfileStatColumn(count: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = BobiCoffeeMilk)
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = BobiCoffeeMilk)
        Spacer(Modifier.width(12.dp))
        Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = BobiDarkBrown,
                checkedTrackColor = BobiYellow,
                uncheckedThumbColor = BobiCoffeeMilk,
                uncheckedTrackColor = BobiSoftBeige
            )
        )
    }
}

@Composable
private fun EditProfileDialog(
    user: UserEntity,
    viewModel: BobiViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(user.fullName) }
    var username by remember { mutableStateOf(user.username) }
    var bio by remember { mutableStateOf(user.bio) }
    var photoUri by remember { mutableStateOf(user.photoUri) }
    var isSaving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.importPickedMedia(uri, "avatar", "jpg").onSuccess { photoUri = it }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = MaterialTheme.colorScheme.background,
        title = { Text("Edit Profile", fontWeight = FontWeight.Bold) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BobiAvatar(
                    photoUri = photoUri,
                    contentDescription = name,
                    size = 76.dp,
                    ringColor = BobiYellow,
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onLongPress = { viewModel.openFullScreenAvatar(it) }
                )
                Text("Tap photo to change", style = MaterialTheme.typography.labelSmall, color = BobiCoffeeMilk)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Bio") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error.orEmpty(), color = BobiDarkBrown, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isSaving = true
                    error = null
                    scope.launch {
                        viewModel.repository.updateProfile(user.id, name, username, bio, photoUri)
                            .onSuccess {
                                isSaving = false
                                Toast.makeText(context, "Profile updated", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                            .onFailure {
                                isSaving = false
                                error = it.message
                            }
                    }
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = BobiDarkBrown, strokeWidth = 2.dp)
                } else {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel", color = BobiCoffeeMilk) }
        }
    )
}
