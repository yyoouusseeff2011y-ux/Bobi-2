package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.BobiQrHelper
import com.example.core.BobiSound
import com.example.core.BobiSoundEngine
import com.example.core.LocalBobiStrings
import com.example.core.MediaStorageHelper
import com.example.data.UserEntity
import com.example.ui.components.BobiAvatar
import com.example.ui.theme.BobiCoffeeMilk
import com.example.ui.theme.BobiDarkBrown
import com.example.ui.theme.BobiLightPink
import com.example.ui.theme.BobiSoftBeige
import com.example.ui.theme.BobiWhite
import com.example.ui.theme.BobiYellow
import com.example.ui.viewmodel.BobiViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors

@Composable
fun QrHubScreen(
    currentUser: UserEntity,
    allUsers: List<UserEntity>,
    viewModel: BobiViewModel,
    initialScanTab: Boolean = false,
    onOpenChat: (String) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalBobiStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(if (initialScanTab) 1 else 0) }
    var showSendInBobiDialog by remember { mutableStateOf(false) }

    val qrPayload = remember(currentUser.id) { BobiQrHelper.payloadForUser(currentUser.id) }
    val qrBitmap = remember(qrPayload) { BobiQrHelper.generateQrBitmap(qrPayload, 720) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = if (selectedTab == 0) strings.myQrCode else strings.scanQr,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }

        // Tab Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(BobiSoftBeige)
                .padding(4.dp)
        ) {
            listOf(0 to strings.myQrCode, 1 to strings.scanQr).forEach { (idx, title) ->
                val active = selectedTab == idx
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (active) BobiYellow else Color.Transparent)
                        .clickable {
                            BobiSoundEngine.play(BobiSound.TAP)
                            selectedTab = idx
                        }
                        .padding(vertical = 10.dp)
                        .testTag("qr_tab_$idx"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (idx == 0) Icons.Default.QrCode2 else Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = BobiDarkBrown,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(title, fontWeight = FontWeight.Bold, color = BobiDarkBrown)
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        if (selectedTab == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = BobiWhite),
                    elevation = CardDefaults.cardElevation(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BobiAvatar(
                            photoUri = currentUser.photoUri,
                            contentDescription = currentUser.fullName,
                            size = 64.dp,
                            ringColor = BobiCoffeeMilk,
                            onLongPress = { viewModel.openFullScreenAvatar(it) }
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(currentUser.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BobiDarkBrown)
                        Text("@${currentUser.username} • ID: ${currentUser.id}", style = MaterialTheme.typography.bodySmall, color = BobiCoffeeMilk)
                        Spacer(Modifier.height(16.dp))
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "My Bobi QR Code",
                            modifier = Modifier
                                .size(230.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .border(2.dp, BobiSoftBeige, RoundedCornerShape(20.dp))
                                .padding(8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            BobiSoundEngine.play(BobiSound.SHARE)
                            val file = File(context.cacheDir, "bobi_qr_${currentUser.id}.png")
                            file.outputStream().use { out -> qrBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out) }
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_TEXT, "Add me on Bobi! User ID: ${currentUser.id}")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share Bobi QR"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiSoftBeige, contentColor = BobiDarkBrown),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.share, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            BobiSoundEngine.play(BobiSound.TAP)
                            scope.launch {
                                val res = MediaStorageHelper.saveBitmapToGallery(context, qrBitmap, "Bobi_QR_${currentUser.username}.png")
                                Toast.makeText(
                                    context,
                                    if (res.isSuccess) "QR saved to Gallery!" else "Save failed",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiSoftBeige, contentColor = BobiDarkBrown),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = {
                        BobiSoundEngine.play(BobiSound.SEND)
                        showSendInBobiDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Send QR in Bobi Chat", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            QrScannerPane(
                currentUserId = currentUser.id,
                viewModel = viewModel,
                onUserScanned = { scannedUserId ->
                    scope.launch {
                        val user = viewModel.repository.getUserById(scannedUserId)
                        if (user != null) {
                            viewModel.repository.getOrCreateDirectChat(currentUser.id, user.id)
                                .onSuccess { convId ->
                                    BobiSoundEngine.play(BobiSound.OPEN_CHAT)
                                    onOpenChat(convId)
                                }
                        } else {
                            Toast.makeText(
                                context,
                                "No Bobi user found for ID: $scannedUserId",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )
        }
    }

    if (showSendInBobiDialog) {
        val friends = allUsers.filter { it.id != currentUser.id }
        AlertDialog(
            onDismissRequest = { showSendInBobiDialog = false },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text("Send QR to Friend", fontWeight = FontWeight.Bold) },
            text = {
                if (friends.isEmpty()) {
                    Text("No other registered Bobi users yet. Create another account or scan a friend's QR code!")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(friends) { friend ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch {
                                            val file = File(MediaStorageHelper.mediaDir(context), "qr_${currentUser.id}.png")
                                            file.outputStream().use { out -> qrBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out) }
                                            viewModel.repository.getOrCreateDirectChat(currentUser.id, friend.id)
                                                .onSuccess { convId ->
                                                    viewModel.repository.sendMessage(
                                                        conversationId = convId,
                                                        senderId = currentUser.id,
                                                        type = "PHOTO",
                                                        text = "My Bobi QR (${currentUser.id})",
                                                        mediaUri = file.absolutePath
                                                    )
                                                    showSendInBobiDialog = false
                                                    onOpenChat(convId)
                                                }
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BobiAvatar(
                                    photoUri = friend.photoUri,
                                    contentDescription = friend.fullName,
                                    size = 40.dp,
                                    onLongPress = { viewModel.openFullScreenAvatar(it) }
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(friend.fullName, fontWeight = FontWeight.Bold)
                                    Text("@${friend.username}", style = MaterialTheme.typography.bodySmall, color = BobiCoffeeMilk)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSendInBobiDialog = false }) {
                    Text("Close", color = BobiCoffeeMilk)
                }
            }
        )
    }
}

@Composable
private fun QrScannerPane(
    currentUserId: String,
    viewModel: BobiViewModel,
    onUserScanned: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var scanMode by remember { mutableIntStateOf(0) } // 0 = Camera, 1 = Gallery
    var scanError by remember { mutableStateOf<String?>(null) }
    var handledScan by remember { mutableStateOf(false) }

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val camPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPerm = granted }

    val galleryQrPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val raw = BobiQrHelper.decodeFromUri(context, uri)
            val userId = raw?.let { BobiQrHelper.extractUserId(it) }
            if (userId != null) {
                onUserScanned(userId)
            } else {
                scanError = "Could not find a valid Bobi QR code in that image."
            }
        }
    }

    LaunchedEffect(scanMode) {
        if (scanMode == 0 && !hasCameraPerm) {
            camPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (scanMode == 0) BobiYellow else BobiSoftBeige,
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        BobiSoundEngine.play(BobiSound.TAP)
                        scanMode = 0
                        scanError = null
                    }
                    .testTag("qr_scan_camera_option")
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = BobiDarkBrown, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan Camera", fontWeight = FontWeight.Bold, color = BobiDarkBrown)
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (scanMode == 1) BobiYellow else BobiSoftBeige,
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        BobiSoundEngine.play(BobiSound.TAP)
                        scanMode = 1
                        scanError = null
                        galleryQrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    .testTag("qr_scan_gallery_option")
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = BobiDarkBrown, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("From Gallery", fontWeight = FontWeight.Bold, color = BobiDarkBrown)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (scanError != null) {
            Surface(
                color = BobiLightPink,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                Text(
                    text = scanError.orEmpty(),
                    color = BobiDarkBrown,
                    modifier = Modifier.padding(12.dp),
                    textAlign = TextAlign.Center
                )
            }
        }

        if (scanMode == 0 && hasCameraPerm) {
            val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
            DisposableEffect(Unit) {
                onDispose { analyzerExecutor.shutdown() }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { imageAnalysis ->
                                    imageAnalysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                                        if (!handledScan) {
                                            val decoded = BobiQrHelper.decodeImageProxy(imageProxy)
                                            val userId = decoded?.let { BobiQrHelper.extractUserId(it) }
                                            if (userId != null && userId != currentUserId) {
                                                handledScan = true
                                                previewView.post { onUserScanned(userId) }
                                            }
                                        }
                                        imageProxy.close()
                                    }
                                }
                            runCatching {
                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis
                                )
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .align(Alignment.Center)
                        .border(3.dp, BobiYellow, RoundedCornerShape(24.dp))
                )
                Surface(
                    color = BobiDarkBrown.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                ) {
                    Text(
                        "Point camera at a friend's Bobi QR code",
                        color = BobiWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else if (scanMode == 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(BobiSoftBeige)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = BobiDarkBrown, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text("Camera permission is needed to scan QR codes", textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { camPermLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                ) {
                    Text("Allow Camera", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(BobiSoftBeige)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = BobiDarkBrown, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text("Pick a QR code photo from your Gallery", textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        galleryQrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                ) {
                    Text("Choose Image", fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
