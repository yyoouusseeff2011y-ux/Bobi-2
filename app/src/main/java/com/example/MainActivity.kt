package com.example

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.BobiLanguages
import com.example.core.BobiSound
import com.example.core.BobiSoundEngine
import com.example.core.LocalBobiStrings
import com.example.data.BobiPreferences
import com.example.data.BobiRepository
import com.example.data.BobiSettingsState
import com.example.data.PostUiModel
import com.example.data.UserEntity
import com.example.ui.components.FullScreenAvatarViewer
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BluetoothShareAppScreen
import com.example.ui.screens.CallScreen
import com.example.ui.screens.CameraCaptureScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.CommentsBottomSheet
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.screens.IncomingCallOverlay
import com.example.ui.screens.LiveStreamScreen
import com.example.ui.screens.MessagesInboxScreen
import com.example.ui.screens.PostCard
import com.example.ui.screens.PostComposerScreen
import com.example.ui.screens.ProfileOnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QrHubScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SharePostBottomSheet
import com.example.ui.screens.StoryMontageStudioScreen
import com.example.ui.screens.StoryViewerScreen
import com.example.ui.screens.attemptAutoSignIn
import com.example.ui.theme.BobiCoffeeMilk
import com.example.ui.theme.BobiDarkBrown
import com.example.ui.theme.BobiSoftBeige
import com.example.ui.theme.BobiTheme
import com.example.ui.theme.BobiYellow
import com.example.ui.viewmodel.BobiViewModel
import com.example.ui.viewmodel.ProfileLoadState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object SearchRoute
@Serializable data object MessagesRoute
@Serializable data object ProfileRoute
@Serializable data class UserProfileRoute(val userId: String)
@Serializable data class CameraRoute(val initialStory: Boolean = false)
@Serializable data class PostComposerRoute(val mediaPath: String, val isVideo: Boolean)
@Serializable data class StoryStudioRoute(val mediaPath: String, val isVideo: Boolean)
@Serializable data class StoryViewerRoute(val authorId: String)
@Serializable data class QrHubRoute(val scanTab: Boolean = false)
@Serializable data class ChatDetailRoute(val conversationId: String)
@Serializable data class CallRoute(
    val callId: String,
    val conversationId: String,
    val peerName: String,
    val peerPhoto: String,
    val isVideo: Boolean,
    val isGroup: Boolean,
    val isCaller: Boolean
)
@Serializable data class LiveRoute(val liveId: String)
@Serializable data object BluetoothShareRoute
@Serializable data class PostDetailRoute(val postId: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appContext = applicationContext
            val scope = rememberCoroutineScope()
            val prefs = remember { BobiPreferences(appContext) }
            val settings by prefs.settingsFlow.collectAsStateWithLifecycle(initialValue = BobiSettingsState())

            var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    firebaseUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            val credentialManager = remember { CredentialManager.create(this) }
            LaunchedEffect(Unit) {
                if (Firebase.auth.currentUser == null) {
                    attemptAutoSignIn(
                        context = this@MainActivity,
                        credentialManager = credentialManager,
                        onAuthSuccess = { firebaseUser = Firebase.auth.currentUser },
                        onUnauthenticated = {},
                        scope = scope
                    )
                }
            }

            LaunchedEffect(settings.soundEnabled) {
                BobiSoundEngine.enabled = settings.soundEnabled
            }

            val lang = remember(settings.languageCode) { BobiLanguages.byCode(settings.languageCode) }
            val localizedStrings = remember(settings.languageCode) { BobiLanguages.stringsFor(settings.languageCode) }
            val layoutDir = if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalBobiStrings provides localizedStrings,
                LocalLayoutDirection provides layoutDir
            ) {
                BobiTheme(darkTheme = settings.darkModeEnabled) {
                    val activeFirebaseUser = firebaseUser
                    if (activeFirebaseUser == null) {
                        AuthScreen(
                            selectedLanguageCode = settings.languageCode,
                            onSelectLanguage = { code -> scope.launch { prefs.setLanguageCode(code) } },
                            onAuthSuccess = { firebaseUser = Firebase.auth.currentUser }
                        )
                    } else {
                        val uid = activeFirebaseUser.uid
                        key(uid) {
                            val repository = remember(uid) { BobiRepository(appContext, prefs) }
                            val viewModel: BobiViewModel = viewModel(
                                key = uid,
                                factory = viewModelFactory {
                                    initializer { BobiViewModel(repository, appContext, uid) }
                                }
                            )
                            val profileState by viewModel.profileState.collectAsStateWithLifecycle()

                            when (val state = profileState) {
                                ProfileLoadState.Loading -> {
                                    BobiLoadingScreen()
                                }
                                is ProfileLoadState.Error -> {
                                    BobiProfileErrorScreen(
                                        message = state.message,
                                        onSignOut = {
                                            scope.launch {
                                                withContext(NonCancellable) {
                                                    try {
                                                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                                                    } catch (e: Exception) {
                                                        Log.w("Auth", "Clear credential state failed: ${e.message}")
                                                    } finally {
                                                        Firebase.auth.signOut()
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                                is ProfileLoadState.Ready -> {
                                    val user = state.user
                                    if (user == null) {
                                        ProfileOnboardingScreen(
                                            repository = repository,
                                            selectedLanguageCode = settings.languageCode,
                                            onSelectLanguage = { code -> scope.launch { prefs.setLanguageCode(code) } },
                                            onSignOut = { viewModel.logout() }
                                        )
                                    } else {
                                        BobiAuthenticatedApp(
                                            currentUser = user,
                                            viewModel = viewModel
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BobiLoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.bobi_logo),
                contentDescription = "Bobi",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(2.5.dp, BobiYellow, RoundedCornerShape(22.dp))
            )
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(color = BobiYellow, strokeWidth = 3.dp)
        }
    }
}

@Composable
private fun BobiProfileErrorScreen(
    message: String,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Could not load Bobi profile",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = BobiDarkBrown
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = BobiCoffeeMilk,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Sign Out", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BobiAuthenticatedApp(
    currentUser: UserEntity,
    viewModel: BobiViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val allFollows by viewModel.allFollows.collectAsStateWithLifecycle()
    val feedPosts by viewModel.feedPosts.collectAsStateWithLifecycle()
    val storyGroups by viewModel.storyGroups.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val callHistory by viewModel.callHistory.collectAsStateWithLifecycle()
    val activeLives by viewModel.activeLiveStreams.collectAsStateWithLifecycle()
    val fullScreenAvatarUri by viewModel.fullScreenAvatarUri.collectAsStateWithLifecycle()
    val incomingCall by viewModel.incomingCall.collectAsStateWithLifecycle()
    val streamError by viewModel.streamError.collectAsStateWithLifecycle()

    LaunchedEffect(streamError) {
        if (!streamError.isNullOrBlank()) {
            Toast.makeText(context, streamError, Toast.LENGTH_SHORT).show()
            viewModel.clearStreamError()
        }
    }

    val showBottomBar = currentDest?.let { dest ->
        dest.hasRoute<HomeRoute>() ||
            dest.hasRoute<SearchRoute>() ||
            dest.hasRoute<MessagesRoute>() ||
            dest.hasRoute<ProfileRoute>()
    } ?: true

    val totalUnread = remember(conversations) { conversations.sumOf { it.unreadCount } }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBottomBar) {
                    BobiFloatingBottomBar(
                        isHome = currentDest?.hasRoute<HomeRoute>() == true,
                        isSearch = currentDest?.hasRoute<SearchRoute>() == true,
                        isMessages = currentDest?.hasRoute<MessagesRoute>() == true,
                        isProfile = currentDest?.hasRoute<ProfileRoute>() == true,
                        unreadMessages = totalUnread,
                        onSelectTab = { route ->
                            BobiSoundEngine.play(BobiSound.TAP)
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onCameraClick = {
                            BobiSoundEngine.play(BobiSound.CAMERA)
                            navController.navigate(CameraRoute(initialStory = false))
                        }
                    )
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable<HomeRoute> {
                    HomeFeedScreen(
                        currentUser = currentUser,
                        posts = feedPosts,
                        storyGroups = storyGroups,
                        activeLives = activeLives,
                        allUsers = allUsers,
                        selectedLanguageCode = settings.languageCode,
                        viewModel = viewModel,
                        onOpenCameraForStory = { navController.navigate(CameraRoute(initialStory = true)) },
                        onOpenStoryGroup = { group -> navController.navigate(StoryViewerRoute(group.author.id)) },
                        onOpenUserProfile = { uid ->
                            if (uid == currentUser.id) navController.navigate(ProfileRoute)
                            else navController.navigate(UserProfileRoute(uid))
                        },
                        onOpenLive = { live -> navController.navigate(LiveRoute(live.id)) },
                        onOpenBluetoothShare = { navController.navigate(BluetoothShareRoute) },
                        onOpenChat = { convId -> navController.navigate(ChatDetailRoute(convId)) }
                    )
                }

                composable<SearchRoute> {
                    SearchScreen(
                        currentUser = currentUser,
                        allUsers = allUsers,
                        allPosts = feedPosts,
                        viewModel = viewModel,
                        onOpenUserProfile = { uid ->
                            if (uid == currentUser.id) navController.navigate(ProfileRoute)
                            else navController.navigate(UserProfileRoute(uid))
                        },
                        onOpenPost = { postUi -> navController.navigate(PostDetailRoute(postUi.post.id)) }
                    )
                }

                composable<MessagesRoute> {
                    MessagesInboxScreen(
                        currentUser = currentUser,
                        conversations = conversations,
                        allUsers = allUsers,
                        callHistory = callHistory,
                        viewModel = viewModel,
                        onOpenChat = { convId -> navController.navigate(ChatDetailRoute(convId)) },
                        onOpenQrScanner = { navController.navigate(QrHubRoute(scanTab = true)) }
                    )
                }

                composable<ProfileRoute> {
                    ProfileScreen(
                        profileUser = currentUser,
                        currentUser = currentUser,
                        allUsers = allUsers,
                        allPosts = feedPosts,
                        allFollows = allFollows,
                        blockedUsers = blockedUsers,
                        callHistory = callHistory,
                        settings = settings,
                        viewModel = viewModel,
                        onOpenQr = { navController.navigate(QrHubRoute(scanTab = false)) },
                        onOpenChat = { convId -> navController.navigate(ChatDetailRoute(convId)) },
                        onOpenStory = { story -> navController.navigate(StoryViewerRoute(story.authorId)) },
                        onOpenPost = { postUi -> navController.navigate(PostDetailRoute(postUi.post.id)) }
                    )
                }

                composable<UserProfileRoute> { entry ->
                    val route = entry.toRoute<UserProfileRoute>()
                    val targetUser = allUsers.firstOrNull { it.id == route.userId } ?: currentUser
                    ProfileScreen(
                        profileUser = targetUser,
                        currentUser = currentUser,
                        allUsers = allUsers,
                        allPosts = feedPosts,
                        allFollows = allFollows,
                        blockedUsers = blockedUsers,
                        callHistory = callHistory,
                        settings = settings,
                        viewModel = viewModel,
                        onOpenQr = { navController.navigate(QrHubRoute(scanTab = false)) },
                        onOpenChat = { convId -> navController.navigate(ChatDetailRoute(convId)) },
                        onOpenStory = { story -> navController.navigate(StoryViewerRoute(story.authorId)) },
                        onOpenPost = { postUi -> navController.navigate(PostDetailRoute(postUi.post.id)) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<CameraRoute> { entry ->
                    val route = entry.toRoute<CameraRoute>()
                    CameraCaptureScreen(
                        initialStoryMode = route.initialStory,
                        onMediaCaptured = { path, isVideo, isStory ->
                            if (isStory) {
                                navController.navigate(StoryStudioRoute(path, isVideo))
                            } else {
                                navController.navigate(PostComposerRoute(path, isVideo))
                            }
                        },
                        onGoLive = { title ->
                            scope.launch {
                                viewModel.repository.startLiveStream(currentUser.id, title)
                                    .onSuccess { live ->
                                        navController.navigate(LiveRoute(live.id)) {
                                            popUpTo<CameraRoute> { inclusive = true }
                                        }
                                    }
                                    .onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Could not start live", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<PostComposerRoute> { entry ->
                    val route = entry.toRoute<PostComposerRoute>()
                    PostComposerScreen(
                        mediaPath = route.mediaPath,
                        isVideo = route.isVideo,
                        currentUser = currentUser,
                        viewModel = viewModel,
                        onPublished = {
                            navController.navigate(HomeRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<StoryStudioRoute> { entry ->
                    val route = entry.toRoute<StoryStudioRoute>()
                    StoryMontageStudioScreen(
                        initialMediaPath = route.mediaPath,
                        initialIsVideo = route.isVideo,
                        currentUser = currentUser,
                        viewModel = viewModel,
                        onPosted = {
                            navController.navigate(HomeRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<StoryViewerRoute> { entry ->
                    val route = entry.toRoute<StoryViewerRoute>()
                    val group = storyGroups.firstOrNull { it.author.id == route.authorId }
                    if (group != null) {
                        StoryViewerScreen(
                            author = group.author,
                            stories = group.stories,
                            currentUser = currentUser,
                            viewModel = viewModel,
                            onOpenChat = { convId -> navController.navigate(ChatDetailRoute(convId)) },
                            onClose = { navController.popBackStack() }
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Story expired or unavailable", color = BobiCoffeeMilk)
                        }
                    }
                }

                composable<QrHubRoute> { entry ->
                    val route = entry.toRoute<QrHubRoute>()
                    QrHubScreen(
                        currentUser = currentUser,
                        allUsers = allUsers,
                        viewModel = viewModel,
                        initialScanTab = route.scanTab,
                        onOpenChat = { convId ->
                            navController.navigate(ChatDetailRoute(convId)) {
                                popUpTo<QrHubRoute> { inclusive = true }
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<ChatDetailRoute> { entry ->
                    val route = entry.toRoute<ChatDetailRoute>()
                    ChatDetailScreen(
                        conversationId = route.conversationId,
                        currentUser = currentUser,
                        conversations = conversations,
                        allUsers = allUsers,
                        viewModel = viewModel,
                        onStartCall = { convId, peerName, peerPhoto, isVideo, isGroup ->
                            val memberUids = conversations.firstOrNull { it.conversation.id == convId }
                                ?.members?.map { it.id }?.distinct() ?: listOf(currentUser.id)
                            scope.launch {
                                viewModel.repository.createCallSession(
                                    conversationId = convId,
                                    caller = currentUser,
                                    peerName = peerName,
                                    peerPhotoUri = peerPhoto,
                                    memberUids = memberUids,
                                    video = isVideo,
                                    group = isGroup
                                ).onSuccess { callId ->
                                    navController.navigate(
                                        CallRoute(
                                            callId = callId,
                                            conversationId = convId,
                                            peerName = peerName,
                                            peerPhoto = peerPhoto,
                                            isVideo = isVideo,
                                            isGroup = isGroup,
                                            isCaller = true
                                        )
                                    )
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Call failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<CallRoute> { entry ->
                    val route = entry.toRoute<CallRoute>()
                    CallScreen(
                        callId = route.callId,
                        conversationId = route.conversationId,
                        currentUser = currentUser,
                        peerName = route.peerName,
                        peerPhotoUri = route.peerPhoto,
                        isVideo = route.isVideo,
                        isGroup = route.isGroup,
                        isCaller = route.isCaller,
                        viewModel = viewModel,
                        onEndCall = { navController.popBackStack() }
                    )
                }

                composable<LiveRoute> { entry ->
                    val route = entry.toRoute<LiveRoute>()
                    val live = activeLives.firstOrNull { it.id == route.liveId }
                    if (live != null) {
                        LiveStreamScreen(
                            live = live,
                            currentUser = currentUser,
                            allUsers = allUsers,
                            viewModel = viewModel,
                            onClose = { navController.popBackStack() }
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Live broadcast ended", color = BobiCoffeeMilk)
                        }
                    }
                }

                composable<BluetoothShareRoute> {
                    BluetoothShareAppScreen(onBack = { navController.popBackStack() })
                }

                composable<PostDetailRoute> { entry ->
                    val route = entry.toRoute<PostDetailRoute>()
                    val postUi = feedPosts.firstOrNull { it.post.id == route.postId }
                    var detailCommentPost by remember { mutableStateOf<PostUiModel?>(null) }
                    var detailSharePost by remember { mutableStateOf<PostUiModel?>(null) }

                    if (postUi != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(top = 36.dp)
                        ) {
                            PostCard(
                                postUi = postUi,
                                onLike = {
                                    scope.launch { viewModel.repository.togglePostLike(postUi.post.id, currentUser.id, postUi.isLiked) }
                                },
                                onDoubleTapLike = {
                                    if (!postUi.isLiked) scope.launch { viewModel.repository.togglePostLike(postUi.post.id, currentUser.id, false) }
                                },
                                onComment = { detailCommentPost = postUi },
                                onShare = { detailSharePost = postUi },
                                onSave = {
                                    scope.launch { viewModel.repository.togglePostSave(postUi.post.id, currentUser.id, postUi.isSaved) }
                                },
                                onAuthorClick = { postUi.author?.let { navController.navigate(UserProfileRoute(it.id)) } },
                                onAvatarLongPress = { viewModel.openFullScreenAvatar(it) }
                            )
                        }
                    }

                    detailCommentPost?.let { target ->
                        CommentsBottomSheet(
                            postUi = target,
                            currentUser = currentUser,
                            viewModel = viewModel,
                            onAuthorClick = {
                                detailCommentPost = null
                                navController.navigate(UserProfileRoute(it))
                            },
                            onDismiss = { detailCommentPost = null }
                        )
                    }

                    detailSharePost?.let { target ->
                        SharePostBottomSheet(
                            postUi = target,
                            currentUser = currentUser,
                            allUsers = allUsers,
                            viewModel = viewModel,
                            onSentToChat = { convId ->
                                detailSharePost = null
                                navController.navigate(ChatDetailRoute(convId))
                            },
                            onDismiss = { detailSharePost = null }
                        )
                    }
                }
            }
        }

        fullScreenAvatarUri?.let { uri ->
            FullScreenAvatarViewer(
                photoUri = uri,
                onDismiss = { viewModel.closeFullScreenAvatar() }
            )
        }

        if (currentDest?.hasRoute<CallRoute>() != true) {
            incomingCall?.let { call ->
                IncomingCallOverlay(
                    incomingCall = call,
                    onAvatarLongPress = { viewModel.openFullScreenAvatar(it) },
                    onAccept = {
                        BobiSoundEngine.stopRingtone()
                        scope.launch {
                            viewModel.repository.answerCallSession(call.callId, "")
                            navController.navigate(
                                CallRoute(
                                    callId = call.callId,
                                    conversationId = call.conversationId,
                                    peerName = call.callerName,
                                    peerPhoto = call.callerPhotoUri,
                                    isVideo = call.isVideo,
                                    isGroup = call.isGroup,
                                    isCaller = false
                                )
                            )
                        }
                    },
                    onDecline = {
                        viewModel.declineIncomingCall(call.callId)
                    }
                )
            }
        }
    }
}

/**
 * Bottom navigation: ICONS ONLY: Home, Search, CAMERA BIG in middle Yellow floating, Messages, Profile.
 */
@Composable
private fun BobiFloatingBottomBar(
    isHome: Boolean,
    isSearch: Boolean,
    isMessages: Boolean,
    isProfile: Boolean,
    unreadMessages: Int,
    onSelectTab: (Any) -> Unit,
    onCameraClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.background,
            shadowElevation = 10.dp,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onSelectTab(HomeRoute) },
                    modifier = Modifier.size(48.dp).testTag("nav_home")
                ) {
                    Icon(
                        imageVector = if (isHome) Icons.Filled.Home else Icons.Outlined.Home,
                        contentDescription = "Home",
                        tint = if (isHome) BobiCoffeeMilk else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = { onSelectTab(SearchRoute) },
                    modifier = Modifier.size(48.dp).testTag("nav_search")
                ) {
                    Icon(
                        imageVector = if (isSearch) Icons.Filled.Search else Icons.Outlined.Search,
                        contentDescription = "Search",
                        tint = if (isSearch) BobiCoffeeMilk else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Spacer for centered floating yellow camera button
                Box(modifier = Modifier.size(64.dp))

                Box(contentAlignment = Alignment.TopEnd) {
                    IconButton(
                        onClick = { onSelectTab(MessagesRoute) },
                        modifier = Modifier.size(48.dp).testTag("nav_messages")
                    ) {
                        Icon(
                            imageVector = if (isMessages) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Messages",
                            tint = if (isMessages) BobiCoffeeMilk else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    if (unreadMessages > 0) {
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp, end = 4.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(BobiYellow),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (unreadMessages > 9) "9+" else "$unreadMessages",
                                color = BobiDarkBrown,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { onSelectTab(ProfileRoute) },
                    modifier = Modifier.size(48.dp).testTag("nav_profile")
                ) {
                    Icon(
                        imageVector = if (isProfile) Icons.Filled.Person else Icons.Outlined.Person,
                        contentDescription = "Profile",
                        tint = if (isProfile) BobiCoffeeMilk else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // Big Yellow Floating Camera Button in the middle
        Box(
            modifier = Modifier
                .offset(y = (-14).dp)
                .size(66.dp)
                .shadow(12.dp, CircleShape)
                .clip(CircleShape)
                .background(BobiYellow)
                .clickable(onClick = onCameraClick)
                .testTag("nav_camera_fab"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.CameraAlt,
                contentDescription = "Camera",
                tint = BobiDarkBrown,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}
