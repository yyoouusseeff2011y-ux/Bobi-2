package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable

@Keep
@IgnoreExtraProperties
data class UserEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val username: String = "",
    val bio: String = "",
    val photoUri: String = DEFAULT_AVATAR_TOKEN,
    val privateAccount: Boolean = false,
    val online: Boolean = true,
    val lastSeenMs: Long = 0L,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_AVATAR_TOKEN = "res://bobi_logo"
    }
}

@Keep
@IgnoreExtraProperties
data class FollowEntity(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val followingId: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockEntity(
    @DocumentId val id: String = "",
    val blockerId: String = "",
    val blockedId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostEntity(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val caption: String = "",
    val mediaUri: String = "",
    val mediaType: String = "PHOTO",
    val durationMs: Long = 0L,
    val filterName: String = "Original",
    val tags: String = "",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommentEntity(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val parentCommentId: String? = null,
    val text: String = "",
    val likesCount: Long = 0L,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryEntity(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val mediaUri: String = "",
    val mediaType: String = "PHOTO",
    val filterName: String = "Original",
    val overlayJson: String = "{}",
    val highlight: Boolean = false,
    val highlightTitle: String = "",
    val expiresAtMs: Long = 0L,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryViewEntity(
    @DocumentId val id: String = "",
    val storyId: String = "",
    val authorId: String = "",
    val viewerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryReactionEntity(
    @DocumentId val id: String = "",
    val storyId: String = "",
    val userId: String = "",
    val emoji: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryPollVoteEntity(
    @DocumentId val id: String = "",
    val storyId: String = "",
    val userId: String = "",
    val optionIndex: Int = 0,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationEntity(
    @DocumentId val id: String = "",
    val group: Boolean = false,
    val title: String = "",
    val photoUri: String = "",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val mutedByUids: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastMessageType: String = "",
    val lastMessageSenderId: String = "",
    val unreadCounts: Map<String, Long> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessageEntity(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val memberUids: List<String> = emptyList(),
    val type: String = "TEXT",
    val text: String = "",
    val mediaUri: String = "",
    val fileName: String = "",
    val durationMs: Long = 0L,
    val sharedPostId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallHistoryEntity(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerPhotoUri: String = "",
    val peerName: String = "",
    val peerPhotoUri: String = "",
    val memberUids: List<String> = emptyList(),
    val video: Boolean = false,
    val group: Boolean = false,
    val status: String = "RINGING",
    val offerSdp: String = "",
    val answerSdp: String = "",
    val callerIce: List<String> = emptyList(),
    val calleeIce: List<String> = emptyList(),
    val durationSec: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveStreamEntity(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val title: String = "",
    val active: Boolean = true,
    val viewerCount: Int = 1,
    val coHostIds: List<String> = emptyList(),
    val invitedIds: List<String> = emptyList(),
    val recordedMediaUri: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveCommentEntity(
    @DocumentId val id: String = "",
    val liveId: String = "",
    val authorId: String = "",
    val text: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Serializable
data class StoryTextOverlay(
    val id: String,
    val text: String,
    val colorHex: Long,
    val fontIndex: Int = 0,
    val sizeSp: Float = 24f,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.45f
)

@Serializable
data class StoryStickerOverlay(
    val id: String,
    val content: String,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.6f,
    val scale: Float = 1f
)

@Serializable
data class StoryDrawPath(
    val colorHex: Long,
    val strokeWidth: Float,
    val points: List<Float>
)

@Serializable
data class StoryPollOverlay(
    val question: String,
    val optionA: String,
    val optionB: String
)

@Serializable
data class StoryQuestionOverlay(
    val prompt: String
)

@Serializable
data class StoryMontageMetadata(
    val musicTitle: String = "",
    val musicUri: String = "",
    val musicStartMs: Long = 0L,
    val musicEndMs: Long = 15000L,
    val musicVolume: Float = 0.8f,
    val videoVolume: Float = 1.0f,
    val playbackSpeed: Float = 1.0f,
    val rotationDegrees: Float = 0f,
    val cropRatio: String = "Original",
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 60000L,
    val textOverlays: List<StoryTextOverlay> = emptyList(),
    val stickers: List<StoryStickerOverlay> = emptyList(),
    val drawPaths: List<StoryDrawPath> = emptyList(),
    val poll: StoryPollOverlay? = null,
    val questionBox: StoryQuestionOverlay? = null
)
