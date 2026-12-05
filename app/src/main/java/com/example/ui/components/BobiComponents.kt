package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.core.BobiLanguage
import com.example.core.BobiLanguages
import com.example.core.BobiSound
import com.example.core.BobiSoundEngine
import com.example.core.MediaStorageHelper
import com.example.data.UserEntity
import com.example.ui.theme.BobiCoffeeMilk
import com.example.ui.theme.BobiDarkBrown
import com.example.ui.theme.BobiLightPink
import com.example.ui.theme.BobiSoftBeige
import com.example.ui.theme.BobiYellow
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@Composable
fun BobiMediaImage(
    pathOrToken: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    colorFilter: androidx.compose.ui.graphics.ColorFilter? = null
) {
    when {
        pathOrToken.isBlank() || pathOrToken == UserEntity.DEFAULT_AVATAR_TOKEN -> {
            Image(
                painter = painterResource(id = R.drawable.bobi_logo),
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale,
                colorFilter = colorFilter
            )
        }
        pathOrToken.startsWith("data:") -> {
            val decodedBytes = remember(pathOrToken) {
                MediaStorageHelper.decodeBase64DataUri(pathOrToken)
            }
            AsyncImage(
                model = decodedBytes,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale,
                colorFilter = colorFilter
            )
        }
        pathOrToken.startsWith("http://") || pathOrToken.startsWith("https://") -> {
            AsyncImage(
                model = pathOrToken,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale,
                colorFilter = colorFilter
            )
        }
        pathOrToken.startsWith("content://") -> {
            AsyncImage(
                model = Uri.parse(pathOrToken),
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale,
                colorFilter = colorFilter
            )
        }
        else -> {
            AsyncImage(
                model = File(pathOrToken),
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale,
                colorFilter = colorFilter
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BobiAvatar(
    photoUri: String,
    contentDescription: String,
    size: Dp = 44.dp,
    ringColor: Color? = null,
    isOnline: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongPress: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .size(size + if (ringColor != null) 6.dp else 0.dp)
            .clip(CircleShape)
            .then(
                if (ringColor != null) Modifier.border(2.5.dp, ringColor, CircleShape).padding(3.dp)
                else Modifier
            )
            .combinedClickable(
                onClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    onClick?.invoke()
                },
                onLongClick = {
                    BobiSoundEngine.play(BobiSound.TAP)
                    onLongPress(photoUri)
                }
            )
    ) {
        BobiMediaImage(
            pathOrToken = photoUri,
            contentDescription = contentDescription,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(BobiSoftBeige)
        )
        if (isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(BobiYellow)
                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
            )
        }
    }
}

/**
 * Full-screen profile picture viewer triggered by LONG PRESS on ANY avatar.
 * Black background, pinch-to-zoom, swipe down to close, and Save to Gallery button.
 */
@Composable
fun FullScreenAvatarViewer(
    photoUri: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        if (nextScale > 1.05f) {
                            offsetX += pan.x
                            offsetY += pan.y
                        } else {
                            offsetX = 0f
                            offsetY += pan.y
                            if (offsetY > 240f) {
                                onDismiss()
                            }
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            if (scale <= 1.05f && offsetY > 180f) {
                                onDismiss()
                            } else if (scale <= 1.05f) {
                                offsetY = 0f
                            }
                        },
                        onDrag = { _, dragAmount ->
                            if (scale <= 1.05f) {
                                offsetY = (offsetY + dragAmount.y).coerceAtLeast(0f)
                            }
                        }
                    )
                }
        ) {
            BobiMediaImage(
                pathOrToken = photoUri,
                contentDescription = "Full screen profile photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("close_fullscreen_avatar")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = BobiYellow,
                    modifier = Modifier
                        .clickable {
                            BobiSoundEngine.play(BobiSound.SHARE)
                            scope.launch {
                                val res = MediaStorageHelper.saveMediaToGallery(context, photoUri, isVideo = false)
                                Toast.makeText(
                                    context,
                                    if (res.isSuccess) "Saved to Gallery" else "Could not save photo",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        .testTag("save_fullscreen_avatar")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = BobiDarkBrown)
                        Spacer(Modifier.width(6.dp))
                        Text("Save", color = BobiDarkBrown, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Light Brown Coffee with Milk (#C9A87C) heart explosion on double tap.
 */
@Composable
fun BobiHeartExplosion(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(
            initialScale = 0.25f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        ) + fadeIn(tween(120)),
        exit = scaleOut(targetScale = 1.45f, animationSpec = tween(260)) + fadeOut(tween(260)),
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
            // Soft outer ring burst
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(BobiLightPink.copy(alpha = 0.45f))
            )
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = BobiCoffeeMilk,
                modifier = Modifier.size(88.dp)
            )
        }
    }
}

@Composable
fun BobiVideoPlayer(
    mediaUri: String,
    modifier: Modifier = Modifier,
    autoPlayMuted: Boolean = true,
    playbackSpeed: Float = 1.0f
) {
    val context = LocalContext.current
    var isMuted by remember { mutableStateOf(autoPlayMuted) }
    val exoPlayer = remember(mediaUri) {
        ExoPlayer.Builder(context).build().apply {
            val uri = when {
                mediaUri.startsWith("data:") -> {
                    val cached = MediaStorageHelper.materializeDataUriToCache(context, mediaUri, "mp4")
                    if (cached != null) Uri.fromFile(cached) else Uri.parse(mediaUri)
                }
                mediaUri.startsWith("http://") || mediaUri.startsWith("https://") || mediaUri.startsWith("content://") -> Uri.parse(mediaUri)
                else -> Uri.fromFile(File(mediaUri))
            }
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = if (autoPlayMuted) 0f else 1f
            setPlaybackSpeed(playbackSpeed)
            prepare()
            playWhenReady = true
        }
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }
    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        IconButton(
            onClick = {
                BobiSoundEngine.play(BobiSound.TAP)
                isMuted = !isMuted
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(BobiDarkBrown.copy(alpha = 0.65f))
        ) {
            Icon(
                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = if (isMuted) "Unmute video" else "Mute video",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun LanguagePickerDialog(
    selectedCode: String,
    onSelect: (BobiLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Language, contentDescription = null, tint = BobiCoffeeMilk)
                Spacer(Modifier.width(8.dp))
                Text("Choose Language (${BobiLanguages.all.size})", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            LazyColumn(modifier = Modifier.height(380.dp)) {
                items(BobiLanguages.all) { lang ->
                    val isSelected = lang.code == selectedCode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) BobiSoftBeige else Color.Transparent)
                            .clickable {
                                BobiSoundEngine.play(BobiSound.TAP)
                                onSelect(lang)
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(lang.nativeName, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                            Text(lang.name, style = MaterialTheme.typography.bodySmall, color = BobiCoffeeMilk)
                        }
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = BobiCoffeeMilk)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = BobiCoffeeMilk, fontWeight = FontWeight.Bold)
            }
        }
    )
}
