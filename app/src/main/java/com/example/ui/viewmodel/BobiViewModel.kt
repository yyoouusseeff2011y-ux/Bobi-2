package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.BobiSoundEngine
import com.example.core.MediaStorageHelper
import com.example.data.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ProfileLoadState {
    data object Loading : ProfileLoadState
    data class Ready(val user: UserEntity?) : ProfileLoadState
    data class Error(val message: String) : ProfileLoadState
}

data class IncomingCallState(
    val callId: String,
    val conversationId: String,
    val callerId: String,
    val callerName: String,
    val callerPhotoUri: String,
    val isVideo: Boolean,
    val isGroup: Boolean
)

class BobiViewModel(
    val repository: BobiRepository,
    private val appContext: Context,
    val currentUserId: String
) : ViewModel() {

    val settings: StateFlow<BobiSettingsState> = repository.settingsFlow
        .onEach { BobiSoundEngine.enabled = it.soundEnabled }
        .stateIn(viewModelScope, SharingStarted.Eagerly, BobiSettingsState())

    val profileState: StateFlow<ProfileLoadState> = repository.observeUser(currentUserId)
        .map<UserEntity?, ProfileLoadState> { ProfileLoadState.Ready(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(ProfileLoadState.Error(rootError.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProfileLoadState.Loading)

    val currentUser: StateFlow<UserEntity?> = profileState
        .map { (it as? ProfileLoadState.Ready)?.user }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _streamError = MutableStateFlow<String?>(null)
    val streamError: StateFlow<String?> = _streamError.asStateFlow()

    private fun <T> Flow<List<T>>.safeStateIn(defaultValue: List<T> = emptyList()): StateFlow<List<T>> {
        return this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            _streamError.value = rootError.localizedMessage ?: "Sync error"
            emit(defaultValue)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), defaultValue)
    }

    val allUsers: StateFlow<List<UserEntity>> = repository.observeAllUsers(currentUserId).safeStateIn()
    val allFollows: StateFlow<List<FollowEntity>> = repository.observeAllFollows(currentUserId).safeStateIn()
    val feedPosts: StateFlow<List<PostUiModel>> = repository.observeFeed(currentUserId).safeStateIn()
    val storyGroups: StateFlow<List<StoryGroupUiModel>> = repository.observeStories(currentUserId).safeStateIn()
    val conversations: StateFlow<List<ConversationUiModel>> = repository.observeConversations(currentUserId).safeStateIn()
    val blockedUsers: StateFlow<List<BlockEntity>> = repository.observeBlockedBy(currentUserId).safeStateIn()
    val callHistory: StateFlow<List<CallHistoryEntity>> = repository.observeCallHistory(currentUserId).safeStateIn()
    val activeLiveStreams: StateFlow<List<LiveStreamEntity>> = repository.observeActiveLiveStreams(currentUserId).safeStateIn()

    // Watch incoming ringing calls addressed to conversations I'm a member of where I am not the caller
    val incomingCall: StateFlow<IncomingCallState?> = callHistory
        .map { calls ->
            calls.firstOrNull {
                it.status == "RINGING" && it.callerId != currentUserId
            }?.let { call ->
                IncomingCallState(
                    callId = call.id,
                    conversationId = call.conversationId,
                    callerId = call.callerId,
                    callerName = call.callerName,
                    callerPhotoUri = call.callerPhotoUri,
                    isVideo = call.video,
                    isGroup = call.group
                )
            }
        }
        .onEach { call ->
            if (call != null) BobiSoundEngine.startRingtone()
            else BobiSoundEngine.stopRingtone()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _fullScreenAvatarUri = MutableStateFlow<String?>(null)
    val fullScreenAvatarUri: StateFlow<String?> = _fullScreenAvatarUri.asStateFlow()

    init {
        viewModelScope.launch {
            repository.setOnlineStatus(true)
        }
    }

    fun clearStreamError() {
        _streamError.value = null
    }

    fun openFullScreenAvatar(uri: String) {
        _fullScreenAvatarUri.value = uri
    }

    fun closeFullScreenAvatar() {
        _fullScreenAvatarUri.value = null
    }

    fun declineIncomingCall(callId: String) {
        BobiSoundEngine.stopRingtone()
        viewModelScope.launch {
            repository.finishCallSession(callId, "DECLINED", 0L)
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSoundEnabled(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setNotificationsEnabled(enabled) }
    }

    fun setDarkModeEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setDarkModeEnabled(enabled) }
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch { repository.setLanguageCode(code) }
    }

    fun logout(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                runCatching { repository.setOnlineStatus(false) }
                try {
                    CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onComplete()
                }
            }
        }
    }

    suspend fun importPickedMedia(uri: Uri, prefix: String, fallbackExt: String): Result<String> {
        return MediaStorageHelper.copyUriToInternalFile(appContext, uri, prefix, fallbackExt)
            .map { it.absolutePath }
    }
}
