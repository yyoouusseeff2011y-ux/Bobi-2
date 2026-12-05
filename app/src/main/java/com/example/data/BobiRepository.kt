package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

data class PostUiModel(
    val post: PostEntity,
    val author: UserEntity?,
    val likesCount: Int,
    val commentsCount: Int,
    val isLiked: Boolean,
    val isSaved: Boolean
)

data class CommentUiModel(
    val comment: CommentEntity,
    val author: UserEntity?,
    val likesCount: Int,
    val isLiked: Boolean
)

data class StoryGroupUiModel(
    val author: UserEntity,
    val stories: List<StoryEntity>,
    val hasUnseen: Boolean
)

data class ConversationUiModel(
    val conversation: ConversationEntity,
    val members: List<UserEntity>,
    val adminIds: Set<String>,
    val lastMessage: MessageEntity?,
    val unreadCount: Int
)

class BobiRepository(
    private val db: FirebaseFirestore,
    private val prefs: BobiPreferences,
    private val appContext: Context
) {
    constructor(context: Context, prefs: BobiPreferences = BobiPreferences(context.applicationContext)) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        prefs = prefs,
        appContext = context.applicationContext
    )

    private val auth = Firebase.auth

    val settingsFlow: Flow<BobiSettingsState> = prefs.settingsFlow

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    private fun usernameKey(username: String): String =
        username.trim().lowercase().removePrefix("@").replace(".", "_")

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

    private inline fun <reified T> Query.safeSnapshots(
        path: String,
        scopedUid: String
    ): Flow<List<T>> = flow {
        emitAll(
            this@safeSnapshots.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == scopedUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private inline fun <reified T> DocumentReference.safeDocumentSnapshots(
        scopedUid: String
    ): Flow<T?> = flow {
        val docPath = this@safeDocumentSnapshots.path
        emitAll(
            this@safeDocumentSnapshots.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == scopedUid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docPath)
                    }
                    throw error
                }
        )
    }

    private fun safeDocIdSnapshots(
        collectionRef: com.google.firebase.firestore.CollectionReference,
        scopedUid: String
    ): Flow<Set<String>> = flow {
        val path = collectionRef.path
        emitAll(
            collectionRef.snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == scopedUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // Real-time streams (all auth-gated & query-aligned with firestore.rules)
    fun observeUser(userId: String): Flow<UserEntity?> {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || userId.isBlank()) return flowOf(null)
        return db.collection("users").document(userId)
            .safeDocumentSnapshots<UserEntity>(currentUid)
    }

    fun observeAllUsers(currentUserId: String): Flow<List<UserEntity>> {
        if (currentUserId.isBlank()) return flowOf(emptyList())
        return db.collection("users")
            .whereEqualTo("visibility", "PUBLIC")
            .safeSnapshots<UserEntity>("users", currentUserId)
            .map { list -> list.sortedBy { it.fullName.lowercase() } }
    }

    fun observeAllFollows(currentUserId: String): Flow<List<FollowEntity>> {
        if (currentUserId.isBlank()) return flowOf(emptyList())
        return db.collection("follows")
            .whereEqualTo("visibility", "PUBLIC")
            .safeSnapshots("follows", currentUserId)
    }

    fun observeBlockedBy(userId: String): Flow<List<BlockEntity>> {
        if (userId.isBlank()) return flowOf(emptyList())
        return db.collection("users").document(userId).collection("blocks")
            .safeSnapshots("users/$userId/blocks", userId)
    }

    fun observeFeed(currentUserId: String): Flow<List<PostUiModel>> {
        if (currentUserId.isBlank()) return flowOf(emptyList())
        return combine(
            db.collection("posts")
                .whereEqualTo("visibility", "PUBLIC")
                .safeSnapshots<PostEntity>("posts", currentUserId),
            observeAllUsers(currentUserId),
            safeDocIdSnapshots(db.collection("users").document(currentUserId).collection("liked_posts"), currentUserId),
            safeDocIdSnapshots(db.collection("users").document(currentUserId).collection("saved_posts"), currentUserId),
            observeBlockedBy(currentUserId)
        ) { posts, users, likedIds, savedIds, blocks ->
            val userMap = users.associateBy { it.id }
            val blockedIds = blocks.map { it.blockedId }.toSet()
            posts
                .filter { it.authorId !in blockedIds }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                .map { post ->
                    PostUiModel(
                        post = post,
                        author = userMap[post.authorId],
                        likesCount = post.likesCount.toInt().coerceAtLeast(0),
                        commentsCount = post.commentsCount.toInt().coerceAtLeast(0),
                        isLiked = post.id in likedIds,
                        isSaved = post.id in savedIds
                    )
                }
        }
    }

    fun observeStories(currentUserId: String): Flow<List<StoryGroupUiModel>> {
        if (currentUserId.isBlank()) return flowOf(emptyList())
        return combine(
            db.collection("stories")
                .whereEqualTo("visibility", "PUBLIC")
                .safeSnapshots<StoryEntity>("stories", currentUserId),
            observeAllUsers(currentUserId),
            observeBlockedBy(currentUserId)
        ) { stories, users, blocks ->
            val blockedIds = blocks.map { it.blockedId }.toSet()
            val userMap = users.associateBy { it.id }
            val now = System.currentTimeMillis()
            stories.filter { it.expiresAtMs > now && it.authorId !in blockedIds }
                .groupBy { it.authorId }
                .mapNotNull { (authorId, authorStories) ->
                    val author = userMap[authorId] ?: return@mapNotNull null
                    val sorted = authorStories.sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                    StoryGroupUiModel(
                        author = author,
                        stories = sorted,
                        hasUnseen = sorted.any { it.authorId != currentUserId }
                    )
                }
                .sortedWith(
                    compareByDescending<StoryGroupUiModel> { it.author.id == currentUserId }
                        .thenByDescending { it.hasUnseen }
                )
        }
    }

    fun observeUserHighlights(userId: String): Flow<List<StoryEntity>> {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || userId.isBlank()) return flowOf(emptyList())
        return db.collection("stories")
            .whereEqualTo("visibility", "PUBLIC")
            .safeSnapshots<StoryEntity>("stories", currentUid)
            .map { list ->
                list.filter { it.authorId == userId && it.highlight }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
    }

    fun observeStoryViews(storyId: String, storyAuthorId: String): Flow<List<UserEntity>> {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || currentUid != storyAuthorId || storyId.isBlank()) {
            return flowOf(emptyList())
        }
        return combine(
            db.collection("stories").document(storyId).collection("views")
                .whereEqualTo("authorId", currentUid)
                .safeSnapshots<StoryViewEntity>("stories/$storyId/views", currentUid),
            observeAllUsers(currentUid)
        ) { views, users ->
            val userMap = users.associateBy { it.id }
            views.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                .mapNotNull { userMap[it.viewerId] }
        }
    }

    fun observeStoryReactions(storyId: String): Flow<List<StoryReactionEntity>> {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || storyId.isBlank()) return flowOf(emptyList())
        return db.collection("stories").document(storyId).collection("reactions")
            .whereEqualTo("visibility", "PUBLIC")
            .safeSnapshots("stories/$storyId/reactions", currentUid)
    }

    fun observeStoryPollVotes(storyId: String): Flow<List<StoryPollVoteEntity>> {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || storyId.isBlank()) return flowOf(emptyList())
        return db.collection("stories").document(storyId).collection("poll_votes")
            .whereEqualTo("visibility", "PUBLIC")
            .safeSnapshots("stories/$storyId/poll_votes", currentUid)
    }

    fun observeComments(postId: String, currentUserId: String): Flow<List<CommentUiModel>> {
        if (currentUserId.isBlank() || postId.isBlank()) return flowOf(emptyList())
        return combine(
            db.collection("posts").document(postId).collection("comments")
                .whereEqualTo("visibility", "PUBLIC")
                .safeSnapshots<CommentEntity>("posts/$postId/comments", currentUserId),
            observeAllUsers(currentUserId),
            safeDocIdSnapshots(db.collection("users").document(currentUserId).collection("liked_comments"), currentUserId)
        ) { comments, users, likedCommentIds ->
            val userMap = users.associateBy { it.id }
            comments.sortedBy { it.createdAt?.toDate()?.time ?: 0L }.map { c ->
                CommentUiModel(
                    comment = c,
                    author = userMap[c.authorId],
                    likesCount = c.likesCount.toInt().coerceAtLeast(0),
                    isLiked = c.id in likedCommentIds
                )
            }
        }
    }

    fun observeConversations(currentUserId: String): Flow<List<ConversationUiModel>> {
        if (currentUserId.isBlank()) return flowOf(emptyList())
        return combine(
            db.collection("conversations")
                .whereArrayContains("memberUids", currentUserId)
                .safeSnapshots<ConversationEntity>("conversations", currentUserId),
            observeAllUsers(currentUserId)
        ) { conversations, users ->
            val userMap = users.associateBy { it.id }
            conversations
                .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                .map { conv ->
                    val memberUsers = conv.memberUids.mapNotNull { userMap[it] }
                    val unread = (conv.unreadCounts[currentUserId] as? Number)?.toInt() ?: 0
                    val previewMsg = if (conv.lastMessageType.isNotBlank() || conv.lastMessageText.isNotBlank()) {
                        MessageEntity(
                            id = "preview_${conv.id}",
                            conversationId = conv.id,
                            senderId = conv.lastMessageSenderId,
                            type = conv.lastMessageType.ifBlank { "TEXT" },
                            text = conv.lastMessageText
                        )
                    } else null
                    ConversationUiModel(
                        conversation = conv,
                        members = memberUsers,
                        adminIds = conv.adminUids.toSet(),
                        lastMessage = previewMsg,
                        unreadCount = unread
                    )
                }
        }
    }

    fun observeMessages(conversationId: String): Flow<List<MessageEntity>> {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || conversationId.isBlank()) return flowOf(emptyList())
        return db.collection("conversations").document(conversationId).collection("messages")
            .whereArrayContains("memberUids", currentUid)
            .safeSnapshots<MessageEntity>("conversations/$conversationId/messages", currentUid)
            .map { list -> list.sortedBy { it.createdAt?.toDate()?.time ?: 0L } }
    }

    fun observeCallHistory(currentUserId: String): Flow<List<CallHistoryEntity>> {
        if (currentUserId.isBlank()) return flowOf(emptyList())
        return db.collection("call_sessions")
            .whereArrayContains("memberUids", currentUserId)
            .safeSnapshots<CallHistoryEntity>("call_sessions", currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
    }

    fun observeActiveLiveStreams(currentUserId: String): Flow<List<LiveStreamEntity>> {
        if (currentUserId.isBlank()) return flowOf(emptyList())
        return db.collection("live_streams")
            .whereEqualTo("visibility", "PUBLIC")
            .safeSnapshots<LiveStreamEntity>("live_streams", currentUserId)
            .map { list ->
                list.filter { it.active }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
    }

    fun observeLiveComments(liveId: String): Flow<List<Pair<LiveCommentEntity, UserEntity?>>> {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || liveId.isBlank()) return flowOf(emptyList())
        return combine(
            db.collection("live_streams").document(liveId).collection("comments")
                .whereEqualTo("visibility", "PUBLIC")
                .safeSnapshots<LiveCommentEntity>("live_streams/$liveId/comments", currentUid),
            observeAllUsers(currentUid)
        ) { comments, users ->
            val userMap = users.associateBy { it.id }
            comments.sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                .map { it to userMap[it.authorId] }
        }
    }

    // Profile Onboarding & Account Actions
    suspend fun completeProfileSetup(
        fullName: String,
        username: String,
        bio: String,
        photoPathOrUri: String
    ): Result<UserEntity> {
        var logPath = "users"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim()
            val cleanUser = username.trim().lowercase().removePrefix("@")
            require(cleanName.length in 2..80) { "Full name must be 2 to 80 characters" }
            require(cleanUser.length in 3..32 && cleanUser.matches(Regex("^[a-z0-9_.]+$"))) {
                "Username must be 3-32 characters (letters, numbers, _, .)"
            }
            val cleanBio = bio.trim().take(300)
            val uKey = usernameKey(cleanUser)
            val uDoc = db.collection("usernames").document(uKey).get().await()
            if (uDoc.exists() && uDoc.getString("userId") != uid) {
                error("Username @$cleanUser is already taken")
            }

            val finalPhotoUri = FirebaseStorageHelper.uploadMedia(
                context = appContext,
                localPathOrUri = photoPathOrUri.ifBlank { UserEntity.DEFAULT_AVATAR_TOKEN },
                folder = "avatars",
                userId = uid,
                ext = "jpg",
                contentType = "image/jpeg"
            ).getOrThrow()

            val email = auth.currentUser?.email?.takeIf { it.isNotBlank() } ?: "$uid@bobi.social"
            val nowMs = System.currentTimeMillis()
            val publicRef = db.collection("users").document(uid)
            val privateRef = publicRef.collection("private").document("info")
            val usernameRef = db.collection("usernames").document(uKey)
            logPath = publicRef.path

            val publicPayload = mapOf(
                "userId" to uid,
                "fullName" to cleanName,
                "username" to cleanUser,
                "bio" to cleanBio,
                "photoUri" to finalPhotoUri.ifBlank { UserEntity.DEFAULT_AVATAR_TOKEN },
                "privateAccount" to false,
                "online" to true,
                "lastSeenMs" to nowMs,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val privatePayload = mapOf(
                "userId" to uid,
                "email" to email.take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val claimPayload = mapOf(
                "userId" to uid,
                "username" to cleanUser,
                "createdAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.set(publicRef, publicPayload)
                batch.set(privateRef, privatePayload)
                batch.set(usernameRef, claimPayload)
            }.await()

            Result.success(
                UserEntity(
                    id = uid,
                    userId = uid,
                    fullName = cleanName,
                    username = cleanUser,
                    bio = cleanBio,
                    photoUri = finalPhotoUri.ifBlank { UserEntity.DEFAULT_AVATAR_TOKEN },
                    privateAccount = false,
                    online = true,
                    lastSeenMs = nowMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun setOnlineStatus(online: Boolean): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "online" to online,
                        "lastSeenMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        userId: String,
        fullName: String,
        username: String,
        bio: String,
        photoUri: String
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            require(uid == userId) { "Cannot update another user's profile" }
            val cleanName = fullName.trim()
            val cleanUser = username.trim().lowercase().removePrefix("@")
            require(cleanName.length in 2..80) { "Full name must be 2 to 80 characters" }
            require(cleanUser.length in 3..32 && cleanUser.matches(Regex("^[a-z0-9_.]+$"))) {
                "Username must be 3-32 characters (letters, numbers, _, .)"
            }
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val existingSnap = userRef.get().await()
            val oldUsername = existingSnap.getString("username").orEmpty()
            val newKey = usernameKey(cleanUser)
            val oldKey = if (oldUsername.isNotBlank()) usernameKey(oldUsername) else ""
            if (newKey != oldKey) {
                val uDoc = db.collection("usernames").document(newKey).get().await()
                if (uDoc.exists() && uDoc.getString("userId") != uid) {
                    error("Username @$cleanUser is already taken")
                }
            }

            val uploadedPhoto = FirebaseStorageHelper.uploadMedia(
                context = appContext,
                localPathOrUri = photoUri,
                folder = "avatars",
                userId = uid,
                ext = "jpg",
                contentType = "image/jpeg"
            ).getOrThrow()

            db.runBatch { batch ->
                if (newKey != oldKey) {
                    if (oldKey.isNotBlank()) {
                        batch.delete(db.collection("usernames").document(oldKey))
                    }
                    batch.set(
                        db.collection("usernames").document(newKey),
                        mapOf(
                            "userId" to uid,
                            "username" to cleanUser,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.update(
                    userRef,
                    mapOf(
                        "fullName" to cleanName,
                        "username" to cleanUser,
                        "bio" to bio.trim().take(300),
                        "photoUri" to uploadedPhoto.ifBlank { UserEntity.DEFAULT_AVATAR_TOKEN },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setPrivateAccount(userId: String, privateAccount: Boolean): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            require(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "privateAccount" to privateAccount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(followerId: String, targetId: String, currentlyFollowing: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val followId = sanitizeId("${uid}_$targetId")
        val docPath = "follows/$followId"
        return try {
            require(uid != targetId && followerId == uid && targetId.isNotBlank())
            val ref = db.collection("follows").document(followId)
            if (currentlyFollowing) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "followerId" to uid,
                        "followingId" to targetId,
                        "visibility" to "PUBLIC",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun blockUser(blockerId: String, targetId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docPath = "users/$uid/blocks/$targetId"
        return try {
            require(uid != targetId && blockerId == uid && targetId.isNotBlank())
            val blockRef = db.collection("users").document(uid).collection("blocks").document(targetId)
            val followA = db.collection("follows").document(sanitizeId("${uid}_$targetId"))
            db.runBatch { batch ->
                batch.set(
                    blockRef,
                    mapOf(
                        "blockerId" to uid,
                        "blockedId" to targetId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.delete(followA)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockerId: String, targetId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docPath = "users/$uid/blocks/$targetId"
        return try {
            require(blockerId == uid)
            db.collection("users").document(uid).collection("blocks").document(targetId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // Posts
    suspend fun createPost(
        authorId: String,
        caption: String,
        mediaUri: String,
        mediaType: String,
        durationMs: Long,
        filterName: String = "Original",
        onProgress: (Float) -> Unit = {}
    ): Result<PostEntity> {
        val postId = "post_${UUID.randomUUID()}"
        val docPath = "posts/$postId"
        return try {
            val uid = requireUserId()
            require(authorId == uid)
            val cleanCaption = caption.trim().take(1000)
            val tags = Regex("#[\\w]+").findAll(cleanCaption).joinToString(" ") { it.value.lowercase() }.take(500)
            val isVideo = mediaType == "VIDEO"
            val uploadedMedia = FirebaseStorageHelper.uploadMedia(
                context = appContext,
                localPathOrUri = mediaUri,
                folder = "posts",
                userId = uid,
                ext = if (isVideo) "mp4" else "jpg",
                contentType = if (isVideo) "video/mp4" else "image/jpeg",
                onProgress = onProgress
            ).getOrThrow()

            val payload = mapOf(
                "authorId" to uid,
                "caption" to cleanCaption,
                "mediaUri" to uploadedMedia.take(800_000),
                "mediaType" to if (isVideo) "VIDEO" else "PHOTO",
                "durationMs" to durationMs.coerceIn(0L, 65_000L),
                "filterName" to filterName.take(60).ifBlank { "Original" },
                "tags" to tags,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("posts").document(postId).set(payload).await()
            Result.success(
                PostEntity(
                    id = postId,
                    authorId = uid,
                    caption = cleanCaption,
                    mediaUri = uploadedMedia,
                    mediaType = if (isVideo) "VIDEO" else "PHOTO",
                    durationMs = durationMs.coerceIn(0L, 65_000L),
                    filterName = filterName,
                    tags = tags
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePostLike(postId: String, userId: String, currentlyLiked: Boolean): Result<Unit> {
        val docPath = "posts/$postId"
        return try {
            val uid = requireUserId()
            require(userId == uid && postId.isNotBlank())
            val likeRef = db.collection("users").document(uid).collection("liked_posts").document(postId)
            val postRef = db.collection("posts").document(postId)
            db.runBatch { batch ->
                if (currentlyLiked) {
                    batch.delete(likeRef)
                    batch.update(
                        postRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        likeRef,
                        mapOf(
                            "userId" to uid,
                            "postId" to postId,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        postRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePostSave(postId: String, userId: String, currentlySaved: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docPath = "users/$uid/saved_posts/$postId"
        return try {
            require(userId == uid && postId.isNotBlank())
            val saveRef = db.collection("users").document(uid).collection("saved_posts").document(postId)
            if (currentlySaved) {
                saveRef.delete().await()
            } else {
                saveRef.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addComment(postId: String, authorId: String, text: String, parentId: String? = null): Result<Unit> {
        val clean = text.trim().take(1000)
        if (clean.isEmpty()) return Result.success(Unit)
        val cmtId = "cmt_${UUID.randomUUID()}"
        val docPath = "posts/$postId/comments/$cmtId"
        return try {
            val uid = requireUserId()
            require(authorId == uid && postId.isNotBlank())
            val cmtRef = db.collection("posts").document(postId).collection("comments").document(cmtId)
            val postRef = db.collection("posts").document(postId)
            val payload = mapOf(
                "postId" to postId,
                "authorId" to uid,
                "parentCommentId" to parentId?.takeIf { it.isNotBlank() },
                "text" to clean,
                "likesCount" to 0L,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            db.runBatch { batch ->
                batch.set(cmtRef, payload)
                batch.update(
                    postRef,
                    mapOf(
                        "commentsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleCommentLike(postId: String, commentId: String, userId: String, currentlyLiked: Boolean): Result<Unit> {
        val docPath = "posts/$postId/comments/$commentId"
        return try {
            val uid = requireUserId()
            require(userId == uid && postId.isNotBlank() && commentId.isNotBlank())
            val likeRef = db.collection("users").document(uid).collection("liked_comments").document(commentId)
            val cmtRef = db.collection("posts").document(postId).collection("comments").document(commentId)
            db.runBatch { batch ->
                if (currentlyLiked) {
                    batch.delete(likeRef)
                    batch.update(
                        cmtRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        likeRef,
                        mapOf(
                            "userId" to uid,
                            "commentId" to commentId,
                            "postId" to postId,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        cmtRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // Stories
    suspend fun createStory(
        authorId: String,
        mediaUri: String,
        mediaType: String,
        filterName: String,
        overlayJson: String,
        highlight: Boolean = false,
        highlightTitle: String = ""
    ): Result<Unit> {
        val storyId = "story_${UUID.randomUUID()}"
        val docPath = "stories/$storyId"
        return try {
            val uid = requireUserId()
            require(authorId == uid)
            val isVideo = mediaType == "VIDEO"
            val uploadedMedia = FirebaseStorageHelper.uploadMedia(
                context = appContext,
                localPathOrUri = mediaUri,
                folder = "stories",
                userId = uid,
                ext = if (isVideo) "mp4" else "jpg",
                contentType = if (isVideo) "video/mp4" else "image/jpeg"
            ).getOrThrow()

            // If story has attached local music track, upload it to Firebase Storage too
            val finalOverlayJson = runCatching {
                val parsed = Json.decodeFromString<StoryMontageMetadata>(overlayJson)
                if (parsed.musicUri.isNotBlank() && !parsed.musicUri.startsWith("http") && !parsed.musicUri.startsWith("data:")) {
                    val uploadedMusic = FirebaseStorageHelper.uploadMedia(
                        context = appContext,
                        localPathOrUri = parsed.musicUri,
                        folder = "story_music",
                        userId = uid,
                        ext = "mp3",
                        contentType = "audio/mpeg"
                    ).getOrNull()
                    if (uploadedMusic != null) {
                        Json.encodeToString(parsed.copy(musicUri = uploadedMusic))
                    } else overlayJson
                } else overlayJson
            }.getOrDefault(overlayJson)

            val payload = mapOf(
                "authorId" to uid,
                "mediaUri" to uploadedMedia.take(800_000),
                "mediaType" to if (isVideo) "VIDEO" else "PHOTO",
                "filterName" to filterName.take(60).ifBlank { "Original" },
                "overlayJson" to finalOverlayJson.take(600_000),
                "highlight" to highlight,
                "highlightTitle" to highlightTitle.take(60),
                "expiresAtMs" to (System.currentTimeMillis() + 24L * 60L * 60L * 1000L),
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("stories").document(storyId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markStoryViewed(storyId: String, storyAuthorId: String, viewerId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docPath = "stories/$storyId/views/$uid"
        return try {
            require(viewerId == uid && storyId.isNotBlank() && storyAuthorId.isNotBlank())
            val viewRef = db.collection("stories").document(storyId).collection("views").document(uid)
            val snap = viewRef.get().await()
            if (!snap.exists()) {
                viewRef.set(
                    mapOf(
                        "storyId" to storyId,
                        "authorId" to storyAuthorId,
                        "viewerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reactToStory(storyId: String, userId: String, emoji: String): Result<Unit> {
        val reactId = "sreact_${UUID.randomUUID()}"
        val docPath = "stories/$storyId/reactions/$reactId"
        return try {
            val uid = requireUserId()
            require(userId == uid)
            db.collection("stories").document(storyId).collection("reactions").document(reactId)
                .set(
                    mapOf(
                        "storyId" to storyId,
                        "userId" to uid,
                        "emoji" to emoji.take(16),
                        "visibility" to "PUBLIC",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun voteStoryPoll(storyId: String, userId: String, optionIndex: Int): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docPath = "stories/$storyId/poll_votes/$uid"
        return try {
            require(userId == uid && optionIndex in 0..1)
            val voteRef = db.collection("stories").document(storyId).collection("poll_votes").document(uid)
            val snap = voteRef.get().await()
            if (snap.exists()) {
                voteRef.update(mapOf("optionIndex" to optionIndex)).await()
            } else {
                voteRef.set(
                    mapOf(
                        "storyId" to storyId,
                        "userId" to uid,
                        "optionIndex" to optionIndex,
                        "visibility" to "PUBLIC",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleStoryHighlight(storyId: String, highlight: Boolean, title: String): Result<Unit> {
        val docPath = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId).update(
                mapOf(
                    "highlight" to highlight,
                    "highlightTitle" to title.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // Conversations & Messaging
    suspend fun getOrCreateDirectChat(currentUserId: String, peerUserId: String): Result<String> {
        var docPath = "conversations"
        return try {
            val uid = requireUserId()
            require(currentUserId == uid && peerUserId.isNotBlank())
            val peerSnap = db.collection("users").document(peerUserId).get().await()
            val peer = peerSnap.toObject(UserEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: error("User not found")
            val ids = listOf(uid, peer.id).distinct().sorted()
            val convId = sanitizeId("dm_${ids.joinToString("_")}")
            val convRef = db.collection("conversations").document(convId)
            docPath = convRef.path
            val existing = convRef.get().await()
            if (!existing.exists()) {
                val memberList = ids
                val unread = memberList.associateWith { 0L }
                convRef.set(
                    mapOf(
                        "group" to false,
                        "title" to peer.fullName.ifBlank { peer.username }.take(100),
                        "photoUri" to peer.photoUri,
                        "createdBy" to uid,
                        "memberUids" to memberList,
                        "adminUids" to memberList,
                        "mutedByUids" to emptyList<String>(),
                        "lastMessageText" to "",
                        "lastMessageType" to "",
                        "lastMessageSenderId" to "",
                        "unreadCounts" to unread,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        creatorId: String,
        title: String,
        photoUri: String,
        memberIds: List<String>
    ): Result<String> {
        val convId = "grp_${UUID.randomUUID()}"
        val docPath = "conversations/$convId"
        return try {
            val uid = requireUserId()
            require(creatorId == uid)
            val cleanTitle = title.trim().ifBlank { "Bobi Group" }.take(100)
            val members = (listOf(uid) + memberIds).distinct().take(50)
            val uploadedPhoto = FirebaseStorageHelper.uploadMedia(
                context = appContext,
                localPathOrUri = photoUri.ifBlank { UserEntity.DEFAULT_AVATAR_TOKEN },
                folder = "groups",
                userId = uid,
                ext = "jpg",
                contentType = "image/jpeg"
            ).getOrThrow()

            val unread = members.associateWith { 0L }
            db.collection("conversations").document(convId).set(
                mapOf(
                    "group" to true,
                    "title" to cleanTitle,
                    "photoUri" to uploadedPhoto.ifBlank { UserEntity.DEFAULT_AVATAR_TOKEN },
                    "createdBy" to uid,
                    "memberUids" to members,
                    "adminUids" to listOf(uid),
                    "mutedByUids" to emptyList<String>(),
                    "lastMessageText" to "",
                    "lastMessageType" to "",
                    "lastMessageSenderId" to "",
                    "unreadCounts" to unread,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        senderId: String,
        type: String,
        text: String = "",
        mediaUri: String = "",
        fileName: String = "",
        durationMs: Long = 0L,
        sharedPostId: String? = null,
        onUploadProgress: (Float) -> Unit = {}
    ): Result<Unit> {
        val msgId = "msg_${UUID.randomUUID()}"
        val docPath = "conversations/$conversationId/messages/$msgId"
        return try {
            val uid = requireUserId()
            require(senderId == uid && conversationId.isNotBlank())

            val convRef = db.collection("conversations").document(conversationId)
            val convSnap = convRef.get().await()
            val conv = convSnap.toObject(ConversationEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: error("Conversation not found")

            val finalMediaUrl = if (mediaUri.isNotBlank() && !mediaUri.startsWith("http") && !mediaUri.startsWith("res://") && !mediaUri.startsWith("data:")) {
                val (ext, mime) = when (type) {
                    "VIDEO" -> "mp4" to "video/mp4"
                    "VOICE" -> "m4a" to "audio/mp4"
                    "FILE" -> fileName.substringAfterLast('.', "bin") to "application/octet-stream"
                    else -> "jpg" to "image/jpeg"
                }
                FirebaseStorageHelper.uploadMedia(
                    context = appContext,
                    localPathOrUri = mediaUri,
                    folder = "chat_media/$conversationId",
                    userId = uid,
                    ext = ext,
                    contentType = mime,
                    onProgress = onUploadProgress
                ).getOrThrow()
            } else {
                onUploadProgress(1f)
                mediaUri
            }

            val cleanText = text.trim().take(2000)
            val payload = mapOf(
                "conversationId" to conversationId,
                "senderId" to uid,
                "memberUids" to conv.memberUids,
                "type" to type,
                "text" to cleanText,
                "mediaUri" to finalMediaUrl.take(800_000),
                "fileName" to fileName.take(260),
                "durationMs" to durationMs.coerceIn(0L, 600_000L),
                "sharedPostId" to sharedPostId?.takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val nextUnread = conv.memberUids.associateWith { memberId ->
                val prev = (conv.unreadCounts[memberId] as? Number)?.toLong() ?: 0L
                if (memberId == uid) 0L else prev + 1L
            }
            val lastPreview = when (type) {
                "VOICE" -> "Voice message"
                "PHOTO" -> "Photo"
                "VIDEO" -> "Video"
                "FILE" -> "File: $fileName"
                "STICKER" -> "Sticker $cleanText"
                else -> cleanText
            }.take(500)

            db.runBatch { batch ->
                batch.set(convRef.collection("messages").document(msgId), payload)
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessageText" to lastPreview,
                        "lastMessageType" to type,
                        "lastMessageSenderId" to uid,
                        "unreadCounts" to nextUnread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conversationId: String, userId: String): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            require(userId == uid)
            val convRef = db.collection("conversations").document(conversationId)
            val snap = convRef.get().await()
            val conv = snap.toObject(ConversationEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(Unit)
            val currentUnread = (conv.unreadCounts[uid] as? Number)?.toLong() ?: 0L
            if (currentUnread == 0L) return Result.success(Unit)
            val nextUnread = conv.unreadCounts.toMutableMap().apply { put(uid, 0L) }
            convRef.update(
                mapOf(
                    "unreadCounts" to nextUnread,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addGroupMember(conversationId: String, userId: String): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            requireUserId()
            val convRef = db.collection("conversations").document(conversationId)
            val snap = convRef.get().await()
            val conv = snap.toObject(ConversationEntity::class.java) ?: error("Group not found")
            val nextMembers = (conv.memberUids + userId).distinct().take(50)
            convRef.update(
                mapOf(
                    "memberUids" to nextMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeGroupMember(conversationId: String, userId: String): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            requireUserId()
            val convRef = db.collection("conversations").document(conversationId)
            val snap = convRef.get().await()
            val conv = snap.toObject(ConversationEntity::class.java) ?: error("Group not found")
            val nextMembers = conv.memberUids.filter { it != userId }
            val nextAdmins = conv.adminUids.filter { it != userId }
            if (nextMembers.isEmpty()) {
                convRef.delete().await()
            } else {
                convRef.update(
                    mapOf(
                        "memberUids" to nextMembers,
                        "adminUids" to nextAdmins.ifEmpty { listOf(nextMembers.first()) },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setGroupAdmin(conversationId: String, userId: String, isAdmin: Boolean): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            requireUserId()
            val convRef = db.collection("conversations").document(conversationId)
            val snap = convRef.get().await()
            val conv = snap.toObject(ConversationEntity::class.java) ?: error("Group not found")
            val nextAdmins = if (isAdmin) (conv.adminUids + userId).distinct() else conv.adminUids.filter { it != userId }
            convRef.update(
                mapOf(
                    "adminUids" to nextAdmins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setGroupMuted(conversationId: String, muted: Boolean): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("conversations").document(conversationId)
            val snap = convRef.get().await()
            val conv = snap.toObject(ConversationEntity::class.java) ?: error("Group not found")
            val nextMuted = if (muted) (conv.mutedByUids + uid).distinct() else conv.mutedByUids.filter { it != uid }
            convRef.update(
                mapOf(
                    "mutedByUids" to nextMuted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteGroup(conversationId: String): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            requireUserId()
            db.collection("conversations").document(conversationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // Real-time WebRTC Signaling & Call History
    suspend fun createCallSession(
        conversationId: String,
        caller: UserEntity,
        peerName: String,
        peerPhotoUri: String,
        memberUids: List<String>,
        video: Boolean,
        group: Boolean,
        offerSdp: String = ""
    ): Result<String> {
        val callId = "call_${UUID.randomUUID()}"
        val docPath = "call_sessions/$callId"
        return try {
            val uid = requireUserId()
            require(caller.id == uid)
            val members = (listOf(uid) + memberUids).distinct().take(50)
            db.collection("call_sessions").document(callId).set(
                mapOf(
                    "conversationId" to conversationId,
                    "callerId" to uid,
                    "callerName" to caller.fullName.ifBlank { caller.username }.take(80),
                    "callerPhotoUri" to caller.photoUri,
                    "peerName" to peerName.ifBlank { "Friend" }.take(80),
                    "peerPhotoUri" to peerPhotoUri,
                    "memberUids" to members,
                    "video" to video,
                    "group" to group,
                    "status" to "RINGING",
                    "offerSdp" to offerSdp.take(30000),
                    "answerSdp" to "",
                    "callerIce" to emptyList<String>(),
                    "calleeIce" to emptyList<String>(),
                    "durationSec" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(callId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCallOfferSdp(callId: String, offerSdp: String): Result<Unit> {
        val docPath = "call_sessions/$callId"
        return try {
            requireUserId()
            db.collection("call_sessions").document(callId).update(
                mapOf(
                    "offerSdp" to offerSdp.take(30000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun answerCallSession(callId: String, answerSdp: String): Result<Unit> {
        val docPath = "call_sessions/$callId"
        return try {
            requireUserId()
            db.collection("call_sessions").document(callId).update(
                mapOf(
                    "status" to "ACTIVE",
                    "answerSdp" to answerSdp.take(30000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCallIceCandidate(callId: String, isCaller: Boolean, candidateJson: String): Result<Unit> {
        val docPath = "call_sessions/$callId"
        return try {
            requireUserId()
            val ref = db.collection("call_sessions").document(callId)
            val snap = ref.get().await()
            val session = snap.toObject(CallHistoryEntity::class.java) ?: return Result.success(Unit)
            if (session.status in listOf("COMPLETED", "DECLINED", "MISSED")) return Result.success(Unit)
            val field = if (isCaller) "callerIce" else "calleeIce"
            val updated = ((if (isCaller) session.callerIce else session.calleeIce) + candidateJson).takeLast(35)
            ref.update(
                mapOf(
                    field to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun finishCallSession(callId: String, status: String, durationSec: Long): Result<Unit> {
        val docPath = "call_sessions/$callId"
        return try {
            requireUserId()
            val ref = db.collection("call_sessions").document(callId)
            val snap = ref.get().await()
            val existing = snap.toObject(CallHistoryEntity::class.java)
            if (existing == null || existing.status in listOf("COMPLETED", "DECLINED", "MISSED")) {
                return Result.success(Unit)
            }
            ref.update(
                mapOf(
                    "status" to status,
                    "durationSec" to durationSec.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeCallSession(callId: String): Flow<CallHistoryEntity?> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || callId.isBlank()) return flowOf(null)
        return db.collection("call_sessions").document(callId)
            .safeDocumentSnapshots(uid)
    }

    // Live Streams
    suspend fun startLiveStream(hostId: String, title: String): Result<LiveStreamEntity> {
        val liveId = "live_${UUID.randomUUID()}"
        val docPath = "live_streams/$liveId"
        return try {
            val uid = requireUserId()
            require(hostId == uid)
            val cleanTitle = title.trim().ifBlank { "Live on Bobi" }.take(120)
            db.collection("live_streams").document(liveId).set(
                mapOf(
                    "hostId" to uid,
                    "title" to cleanTitle,
                    "active" to true,
                    "viewerCount" to 1,
                    "coHostIds" to emptyList<String>(),
                    "invitedIds" to emptyList<String>(),
                    "recordedMediaUri" to "",
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                LiveStreamEntity(
                    id = liveId,
                    hostId = uid,
                    title = cleanTitle,
                    active = true,
                    viewerCount = 1
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun inviteToLive(liveId: String, existingInvited: List<String>, friendId: String): Result<Unit> {
        val docPath = "live_streams/$liveId"
        return try {
            requireUserId()
            val next = (existingInvited + friendId).distinct().take(50)
            db.collection("live_streams").document(liveId).update(
                mapOf(
                    "invitedIds" to next,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinLiveAsCoHost(
        liveId: String,
        existingCoHosts: List<String>,
        friendId: String,
        currentViewers: Int
    ): Result<Unit> {
        val docPath = "live_streams/$liveId"
        return try {
            requireUserId()
            val next = (existingCoHosts + friendId).distinct().take(10)
            db.collection("live_streams").document(liveId).update(
                mapOf(
                    "coHostIds" to next,
                    "viewerCount" to (currentViewers + 1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun postLiveComment(liveId: String, authorId: String, text: String): Result<Unit> {
        val clean = text.trim().take(500)
        if (clean.isBlank()) return Result.success(Unit)
        val cmtId = "lcmt_${UUID.randomUUID()}"
        val docPath = "live_streams/$liveId/comments/$cmtId"
        return try {
            val uid = requireUserId()
            require(authorId == uid)
            db.collection("live_streams").document(liveId).collection("comments").document(cmtId)
                .set(
                    mapOf(
                        "liveId" to liveId,
                        "authorId" to uid,
                        "text" to clean,
                        "visibility" to "PUBLIC",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun endLiveStream(liveId: String, recordedUri: String): Result<Unit> {
        val docPath = "live_streams/$liveId"
        return try {
            requireUserId()
            db.collection("live_streams").document(liveId).update(
                mapOf(
                    "active" to false,
                    "recordedMediaUri" to recordedUri.take(800_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // One-shot reads
    suspend fun getUserById(id: String): UserEntity? {
        val docPath = "users/$id"
        return try {
            requireUserId()
            val snap = db.collection("users").document(id).get().await()
            snap.toObject(UserEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            null
        }
    }

    // Settings
    suspend fun setSoundEnabled(enabled: Boolean) = prefs.setSoundEnabled(enabled)
    suspend fun setNotificationsEnabled(enabled: Boolean) = prefs.setNotificationsEnabled(enabled)
    suspend fun setDarkModeEnabled(enabled: Boolean) = prefs.setDarkModeEnabled(enabled)
    suspend fun setLanguageCode(code: String) = prefs.setLanguageCode(code)
}
