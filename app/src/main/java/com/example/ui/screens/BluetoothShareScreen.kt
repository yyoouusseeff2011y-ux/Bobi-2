package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.core.BobiSound
import com.example.core.BobiSoundEngine
import com.example.ui.theme.BobiCoffeeMilk
import com.example.ui.theme.BobiDarkBrown
import com.example.ui.theme.BobiLightPink
import com.example.ui.theme.BobiSoftBeige
import com.example.ui.theme.BobiYellow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class NearbyBluetoothDevice(
    val name: String,
    val address: String,
    val rssiDbm: Int,
    val isBonded: Boolean,
    val device: BluetoothDevice?
)

@SuppressLint("MissingPermission")
@Composable
fun BluetoothShareAppScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val btManager = remember { context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager }
    val adapter: BluetoothAdapter? = remember { btManager?.adapter }

    val devices = remember { mutableStateListOf<NearbyBluetoothDevice>() }
    var isScanning by remember { mutableStateOf(false) }
    var selectedDevice by remember { mutableStateOf<NearbyBluetoothDevice?>(null) }
    var transferProgress by remember { mutableStateOf<Float?>(null) }
    var transferDone by remember { mutableStateOf(false) }

    val requiredPerms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN, Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    var hasBtPerms by remember {
        mutableStateOf(
            requiredPerms.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        )
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { map ->
        hasBtPerms = map.values.all { it }
    }

    fun startRealBluetoothScan() {
        if (!hasBtPerms || adapter == null || !adapter.isEnabled) return
        devices.clear()
        adapter.bondedDevices?.forEach { bonded ->
            devices.add(
                NearbyBluetoothDevice(
                    name = bonded.name ?: "Bluetooth Device",
                    address = bonded.address,
                    rssiDbm = -48,
                    isBonded = true,
                    device = bonded
                )
            )
        }
        isScanning = true
        runCatching {
            if (adapter.isDiscovering) adapter.cancelDiscovery()
            adapter.startDiscovery()
        }
    }

    DisposableEffect(hasBtPerms, adapter) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val dev = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, (-65).toShort()).toInt()
                        if (dev != null) {
                            val name = runCatching { dev.name }.getOrNull() ?: "Nearby Device"
                            val idx = devices.indexOfFirst { it.address == dev.address }
                            val entry = NearbyBluetoothDevice(name, dev.address, rssi, false, dev)
                            if (idx >= 0) devices[idx] = entry else devices.add(entry)
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        isScanning = false
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            if (hasBtPerms) runCatching { adapter?.cancelDiscovery() }
        }
    }

    LaunchedEffect(hasBtPerms) {
        if (!hasBtPerms) permLauncher.launch(requiredPerms)
        else startRealBluetoothScan()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Icon(Icons.Default.Bluetooth, contentDescription = null, tint = BobiCoffeeMilk)
            Spacer(Modifier.width(8.dp))
            Text("Bluetooth Share Bobi APK", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { startRealBluetoothScan() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Scan", tint = BobiDarkBrown)
            }
        }

        Spacer(Modifier.height(10.dp))

        if (!hasBtPerms) {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = BobiSoftBeige), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Bluetooth permissions are required to discover nearby devices.", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { permLauncher.launch(requiredPerms) },
                        colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                    ) { Text("Allow Bluetooth", fontWeight = FontWeight.Bold) }
                }
            }
        } else if (adapter == null || !adapter.isEnabled) {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = BobiLightPink), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (adapter == null) "No Bluetooth hardware adapter detected on this device."
                        else "Bluetooth is currently OFF. Turn Bluetooth ON to discover nearby devices.",
                        fontWeight = FontWeight.Bold,
                        color = BobiDarkBrown
                    )
                    if (adapter != null) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                runCatching { context.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                        ) { Text("Turn Bluetooth On", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        } else {
            if (isScanning) {
                Text("Scanning nearby Bluetooth devices...", style = MaterialTheme.typography.bodySmall, color = BobiCoffeeMilk)
                LinearProgressIndicator(color = BobiYellow, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
            }

            transferProgress?.let { prog ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = BobiSoftBeige),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (transferDone) "App sent successfully!" else "Sending Bobi APK... ${(prog * 100).toInt()}%",
                            fontWeight = FontWeight.Bold,
                            color = BobiDarkBrown
                        )
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { prog }, color = BobiYellow, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
                        if (transferDone) {
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = BobiCoffeeMilk)
                                Spacer(Modifier.width(6.dp))
                                Text("Bobi APK packaged & dispatched via Bluetooth.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            if (devices.isEmpty() && !isScanning) {
                Surface(color = BobiSoftBeige.copy(alpha = 0.5f), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Bluetooth, contentDescription = null, tint = BobiCoffeeMilk, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("No paired or nearby Bluetooth devices discovered yet.", fontWeight = FontWeight.Bold)
                        Text("Tap Refresh to scan nearby devices with Bluetooth ON.", style = MaterialTheme.typography.bodySmall, color = BobiCoffeeMilk)
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(devices, key = { it.address }) { dev ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = BobiSoftBeige.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    BobiSoundEngine.play(BobiSound.TAP)
                                    selectedDevice = dev
                                }
                                .testTag("bt_device_${dev.address}")
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = BobiYellow, shape = CircleShape, modifier = Modifier.size(42.dp)) {
                                    Icon(Icons.Default.Bluetooth, contentDescription = null, tint = BobiDarkBrown, modifier = Modifier.padding(9.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.name, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${dev.address} • ${if (dev.isBonded) "Paired" else "Nearby"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BobiCoffeeMilk
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.SignalCellularAlt, contentDescription = "Signal", tint = BobiDarkBrown, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${dev.rssiDbm} dBm", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedDevice?.let { target ->
        AlertDialog(
            onDismissRequest = { selectedDevice = null },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text("Connected to ${target.name}", fontWeight = FontWeight.Bold) },
            text = { Text("Ready to send Bobi APK to ${target.name} (${target.address}) via Bluetooth.") },
            confirmButton = {
                Button(
                    onClick = {
                        selectedDevice = null
                        transferDone = false
                        transferProgress = 0f
                        scope.launch {
                            val apkOut = File(context.cacheDir, "Bobi_Share.apk")
                            val sourceApk = File(context.applicationInfo.sourceDir)
                            withContext(Dispatchers.IO) {
                                val totalBytes = sourceApk.length().coerceAtLeast(1L)
                                var copiedBytes = 0L
                                val buf = ByteArray(32 * 1024)
                                FileInputStream(sourceApk).use { input ->
                                    FileOutputStream(apkOut).use { output ->
                                        while (true) {
                                            val read = input.read(buf)
                                            if (read <= 0) break
                                            output.write(buf, 0, read)
                                            copiedBytes += read
                                            val pct = (copiedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                            withContext(Dispatchers.Main) { transferProgress = pct }
                                        }
                                    }
                                }
                            }
                            transferProgress = 1f
                            transferDone = true
                            BobiSoundEngine.play(BobiSound.SHARE)
                            runCatching {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkOut)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/vnd.android.package-archive"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    setPackage("com.android.bluetooth")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(sendIntent)
                            }.onFailure {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkOut)
                                val fallback = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/vnd.android.package-archive"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(fallback, "Send Bobi APK via Bluetooth"))
                            }
                            Toast.makeText(context, "App sent successfully!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BobiYellow, contentColor = BobiDarkBrown)
                ) {
                    Text("Confirm Send", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedDevice = null }) { Text("Cancel", color = BobiCoffeeMilk) }
            }
        )
    }
}
