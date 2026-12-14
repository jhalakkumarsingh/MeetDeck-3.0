package com.meetdeck.controller

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import java.util.concurrent.Executor
import kotlin.math.hypot

// --- Google Meet Dark Design Tokens ---
private val MeetBg = Color(0xFF131314)
private val MeetSurface = Color(0xFF202124)
private val MeetSurfaceElevated = Color(0xFF28292C)
private val MeetPill = Color(0xFF3C4043)
private val MeetBorder = Color(0xFF3C4043)
private val MeetTextPrimary = Color(0xFFE8EAED)
private val MeetTextSecondary = Color(0xFF9AA0A6)
private val MeetRed = Color(0xFFEA4335)
private val MeetBlue = Color(0xFF8AB4F8)
private val MeetBlueDark = Color(0xFF062E6F)
private val MeetAmber = Color(0xFFFDD663)
private val MeetAmberDark = Color(0xFF3E2E00)
private val MeetGreen = Color(0xFF81C995)

private const val MOD_CTRL = 0x01
private const val MOD_SHIFT = 0x02
private const val MOD_ALT = 0x04

// --- Embedded Crisp 24x24 Material Vector Icons (Zero external icon library dependency) ---
private object MeetIcons {
    private fun vec(name: String, pathData: String): ImageVector {
        val nodes = PathParser().parsePathString(pathData).toNodes()
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(
            pathData = nodes,
            fill = SolidColor(Color.White)
        ).build()
    }

    val Mic by lazy {
        vec("Mic", "M12,14c1.66,0 3,-1.34 3,-3V5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11H5c0,3.41 2.72,6.23 6,6.72V21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z")
    }
    val MicOff by lazy {
        vec("MicOff", "M19,11h-1.7c0,0.74 -0.16,1.43 -0.43,2.05l1.23,1.23c0.56,-0.98 0.9,-2.09 0.9,-3.28zM14.98,11.17c0,-0.06 0.02,-0.11 0.02,-0.17V5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v0.18l5.98,5.99zM4.27,3L3,4.27l6.01,6.01V11c0,1.66 1.33,3 2.99,3 0.22,0 0.44,-0.03 0.65,-0.08l1.66,1.66c-0.71,0.33 -1.5,0.52 -2.31,0.52 -2.76,0 -5.3,-2.1 -5.3,-5.1H5c0,3.41 2.72,6.23 6,6.72V21h2v-3.28c0.91,-0.13 1.77,-0.45 2.54,-0.9L19.73,21 21,19.73 4.27,3z")
    }
    val Videocam by lazy {
        vec("Videocam", "M17,10.5V7c0,-0.55 -0.45,-1 -1,-1H4c-0.55,0 -1,0.45 -1,1v10c0,0.55 0.45,1 1,1h12c0.55,0 1,-0.45 1,-1v-3.5l4,4v-11l-4,4z")
    }
    val VideocamOff by lazy {
        vec("VideocamOff", "M21,6.5l-4,4V7c0,-0.55 -0.45,-1 -1,-1H9.82L21,17.18V6.5zM3.27,2L2,3.27 4.73,6H4c-0.55,0 -1,0.45 -1,1v10c0,0.55 0.45,1 1,1h12c0.21,0 0.39,-0.08 0.54,-0.18L19.73,21 21,19.73 3.27,2z")
    }
    val Hand by lazy {
        vec("Hand", "M23,5.5V20c0,2.2 -1.8,4 -4,4h-7.3c-1.08,0 -2.1,-0.43 -2.85,-1.19L1,14.83s1.26,-1.23 1.3,-1.25c0.22,-0.19 0.49,-0.29 0.79,-0.29 0.22,0 0.42,0.06 0.6,0.16 0.04,0.01 4.31,2.46 4.31,2.46V4c0,-0.83 0.67,-1.5 1.5,-1.5S11,3.17 11,4v7h1V1.5c0,-0.83 0.67,-1.5 1.5,-1.5S15,0.67 15,1.5V11h1V2.5c0,-0.83 0.67,-1.5 1.5,-1.5s1.5,0.67 1.5,1.5V11h1V5.5c0,-0.83 0.67,-1.5 1.5,-1.5s1.5,0.67 1.5,1.5z")
    }
    val Chat by lazy {
        vec("Chat", "M20,2H4c-1.1,0 -2,0.9 -2,2v18l4,-4h14c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zm0,14H6l-2,2V4h16v12z")
    }
    val Captions by lazy {
        vec("Captions", "M19,4H5c-1.11,0 -2,0.9 -2,2v12c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2zm-8,7H9.5v-0.5h-2v3h2V13H11v1c0,0.55 -0.45,1 -1,1H7c-0.55,0 -1,-0.45 -1,-1v-4c0,-0.55 0.45,-1 1,-1h3c0.55,0 1,0.45 1,1v1zm7,0h-1.5v-0.5h-2v3h2V13H18v1c0,0.55 -0.45,1 -1,1h-3c-0.55,0 -1,-0.45 -1,-1v-4c0,-0.55 0.45,-1 1,-1h3c0.55,0 1,0.45 1,1v1z")
    }
    val MoreVert by lazy {
        vec("MoreVert", "M12,8c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zm0,2c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zm0,6c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z")
    }
    val Bluetooth by lazy {
        vec("Bluetooth", "M17.71,7.71L12,2h-1v7.59L6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 11,14.41V22h1l5.71,-5.71 -4.3,-4.29 4.3,-4.29zM13,5.83l1.88,1.88L13,9.59V5.83zm1.88,10.46L13,18.17v-3.76l1.88,1.88z")
    }
    val Refresh by lazy {
        vec("Refresh", "M17.65,6.35C16.2,4.9 14.21,4 12,4c-4.42,0 -7.99,3.58 -7.99,8s3.57,8 7.99,8c3.73,0 6.84,-2.55 7.73,-6h-2.08c-0.82,2.33 -3.04,4 -5.65,4 -3.31,0 -6,-2.69 -6,-6s2.69,-6 6,-6c1.66,0 3.14,0.69 4.22,1.78L13,11h7V4l-2.35,2.35z")
    }
    val Keyboard by lazy {
        vec("Keyboard", "M20,5H4c-1.1,0 -1.99,0.9 -1.99,2L2,17c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V7c0,-1.1 -0.9,-2 -2,-2zm-9,3h2v2h-2V8zm0,3h2v2h-2v-2zM8,8h2v2H8V8zm0,3h2v2H8v-2zm-1,2H5v-2h2v2zm0,-3H5V8h2v2zm9,7H8v-2h8v2zm0,-4h-2v-2h2v2zm0,-3h-2V8h2v2zm3,3h-2v-2h2v2zm0,-3h-2V8h2v2z")
    }
    val Backspace by lazy {
        vec("Backspace", "M22,3H7c-0.69,0 -1.23,0.35 -1.59,0.88L0,12l5.41,8.11c0.36,0.53 0.9,0.89 1.59,0.89h15c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2zm-3,12.59L17.59,17 14,13.41 10.41,17 9,15.59 12.59,12 9,8.41 10.41,7 14,10.59 17.59,7 19,8.41 15.41,12 19,15.59z")
    }
    val Enter by lazy {
        vec("Enter", "M19,7v4H5.83l3.58,-3.59L8,6l-6,6 6,6 1.41,-1.41L5.83,13H21V7z")
    }
    val ArrowLeft by lazy {
        vec("ArrowLeft", "M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z")
    }
    val ArrowRight by lazy {
        vec("ArrowRight", "M12,4l-1.41,1.41L16.17,11H4v2h12.17l-5.58,5.59L12,20l8,-8z")
    }
    val ArrowUp by lazy {
        vec("ArrowUp", "M4,12l1.41,1.41L11,7.83V20h2V7.83l5.58,5.59L20,12l-8,-8 -8,8z")
    }
    val ArrowDown by lazy {
        vec("ArrowDown", "M20,12l-1.41,-1.41L13,16.17V4h-2v12.17l-5.58,-5.59L4,12l8,8 8,-8z")
    }
    val People by lazy {
        vec("People", "M16,11c1.66,0 2.99,-1.34 2.99,-3S17.66,5 16,5c-1.66,0 -3,1.34 -3,3s1.34,3 3,3zm-8,0c1.66,0 2.99,-1.34 2.99,-3S9.66,5 8,5C6.34,5 5,6.34 5,8s1.34,3 3,3zm0,2c-2.33,0 -7,1.17 -7,3.5V19h14v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5zm8,0c-0.29,0 -0.62,0.02 -0.97,0.05 1.16,0.84 1.97,1.97 1.97,3.45V19h6v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5z")
    }
    val Slideshow by lazy {
        vec("Slideshow", "M10,8v8l5,-4 -5,-4zm9,-5H5c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2zm0,16H5V5h14v14z")
    }
    val SwapHoriz by lazy {
        vec("SwapHoriz", "M6.99,11L3,15l3.99,4v-3H14v-2H6.99v-3zM21,9l-3.99,-4v3H10v2h7.01v3L21,9z")
    }
    val Help by lazy {
        vec("Help", "M11,18h2v-2h-2v2zm1,-16C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zm0,18c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8zm0,-14c-2.21,0 -4,1.79 -4,4h2c0,-1.1 0.9,-2 2,-2s2,0.9 2,2c0,2 -3,1.75 -3,5h2c0,-2.25 3,-2.5 3,-5 0,-2.21 -1.79,-4 -4,-4z")
    }
}

data class PairedHostItem(
    val name: String,
    val address: String,
    val device: BluetoothDevice
)

class MainActivity : AppCompatActivity() {

    private lateinit var hidManager: MeetDeckHidManager
    private var pendingBluetoothAction: (() -> Unit)? = null

    private var statusMessage by mutableStateOf("Starting Bluetooth HID...")
    private var connectedHostName by mutableStateOf<String?>(null)
    private var isConnected by mutableStateOf(false)
    private val pairedHosts = mutableStateListOf<PairedHostItem>()
    private val logs = mutableStateListOf<String>()

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            addLog("Bluetooth permissions granted.")
            val action = pendingBluetoothAction
            pendingBluetoothAction = null
            if (action != null) ensureBluetoothEnabledAndRun(action)
        } else {
            pendingBluetoothAction = null
            statusMessage = "Nearby Devices permission required"
            addLog("Permission denied. Allow Nearby Devices in App Info.")
        }
    }

    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val action = pendingBluetoothAction
            pendingBluetoothAction = null
            action?.invoke()
        } else {
            pendingBluetoothAction = null
            statusMessage = "Bluetooth is turned off"
        }
    }

    private val discoverableLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_CANCELED) {
            addLog("Phone discoverable for ${result.resultCode}s.")
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        hidManager = MeetDeckHidManager(this) { status, hostName, connected, logEntry ->
            statusMessage = status
            connectedHostName = hostName
            isConnected = connected
            if (connected) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            addLog(logEntry)
            refreshPairedHosts()
        }

        ensureBluetoothAndRun {
            hidManager.initialize()
            refreshPairedHosts()
        }

        setContent {
            val colorScheme = darkColorScheme(
                primary = MeetBlue,
                onPrimary = MeetBlueDark,
                background = MeetBg,
                surface = MeetSurface,
                surfaceVariant = MeetSurfaceElevated,
                onBackground = MeetTextPrimary,
                onSurface = MeetTextPrimary
            )
            MaterialTheme(colorScheme = colorScheme) {
                MeetDeckApp(
                    statusMessage = statusMessage,
                    connectedHostName = connectedHostName,
                    isConnected = isConnected,
                    pairedHosts = pairedHosts,
                    logs = logs,
                    onConnectHost = { device ->
                        ensureBluetoothAndRun { hidManager.connectToHost(device) }
                    },
                    onDisconnect = { hidManager.disconnectActiveHost() },
                    onMakeDiscoverable = {
                        ensureBluetoothAndRun { requestDiscoverable() }
                    },
                    onRefresh = {
                        ensureBluetoothAndRun {
                            hidManager.ensureRegistered()
                            hidManager.syncConnectedHost()
                            refreshPairedHosts()
                        }
                    },
                    onSendShortcut = { mod, code -> hidManager.enqueueShortcut(mod, code) },
                    onSendChar = { ch -> hidManager.enqueueChar(ch) },
                    onSendBackspace = { hidManager.enqueueKey(0, 0x2A) },
                    onMouseMove = { dx, dy -> hidManager.sendMouseMove(dx, dy) },
                    onMouseClick = { left -> hidManager.sendMouseClick(left) },
                    onMouseScroll = { delta -> hidManager.sendScroll(delta) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::hidManager.isInitialized) {
            hidManager.syncConnectedHost()
            refreshPairedHosts()
        }
    }

    override fun onDestroy() {
        hidManager.release()
        super.onDestroy()
    }

    @SuppressLint("MissingPermission")
    private fun refreshPairedHosts() {
        val list = hidManager.getPairedDevices().map { dev ->
            PairedHostItem(
                name = dev.name ?: dev.address,
                address = dev.address,
                device = dev
            )
        }
        pairedHosts.clear()
        pairedHosts.addAll(list)
    }

    @SuppressLint("MissingPermission")
    private fun requestDiscoverable() {
        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
            putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
        }
        discoverableLauncher.launch(intent)
    }

    private fun ensureBluetoothAndRun(onReady: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val required = arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
            val missing = required.filter {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isNotEmpty()) {
                pendingBluetoothAction = onReady
                bluetoothPermissionLauncher.launch(missing.toTypedArray())
                return
            }
        }
        ensureBluetoothEnabledAndRun(onReady)
    }

    @SuppressLint("MissingPermission")
    private fun ensureBluetoothEnabledAndRun(onReady: () -> Unit) {
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter
        if (adapter == null) {
            statusMessage = "Bluetooth unsupported on this device"
            return
        }
        if (!adapter.isEnabled) {
            pendingBluetoothAction = onReady
            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        onReady()
    }

    private fun addLog(entry: String) {
        if (logs.size >= 24) logs.removeAt(0)
        logs.add(entry)
    }
}

// --- Main Composable UI ---

@Composable
private fun MeetDeckApp(
    statusMessage: String,
    connectedHostName: String?,
    isConnected: Boolean,
    pairedHosts: List<PairedHostItem>,
    logs: List<String>,
    onConnectHost: (BluetoothDevice) -> Unit,
    onDisconnect: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRefresh: () -> Unit,
    onSendShortcut: (Int, Int) -> Unit,
    onSendChar: (Char) -> Unit,
    onSendBackspace: () -> Unit,
    onMouseMove: (Int, Int) -> Unit,
    onMouseClick: (Boolean) -> Unit,
    onMouseScroll: (Int) -> Unit
) {
    val view = LocalView.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var micMuted by remember { mutableStateOf(false) }
    var camOff by remember { mutableStateOf(false) }
    var handRaised by remember { mutableStateOf(false) }
    var captionsOn by remember { mutableStateOf(false) }
    var chatOpen by remember { mutableStateOf(false) }

    var showConnectionSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }

    // Leading space sentinel allows Backspace to work even when visibly empty
    var liveInput by remember { mutableStateOf(TextFieldValue(" ", TextRange(1))) }

    fun haptic() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun requireConnectionOrRun(action: () -> Unit) {
        haptic()
        if (!isConnected) {
            showConnectionSheet = true
        } else {
            action()
        }
    }

    fun handleLiveInputChange(incoming: TextFieldValue) {
        val oldText = liveInput.text
        val newText = incoming.text
        if (newText == oldText) {
            liveInput = incoming.copy(selection = TextRange(oldText.length))
            return
        }

        if (!isConnected) {
            showConnectionSheet = true
            return
        }

        var common = 0
        val minLen = minOf(oldText.length, newText.length)
        while (common < minLen && oldText[common] == newText[common]) {
            common++
        }
        val deleteCount = oldText.length - common
        val inserted = newText.substring(common)

        repeat(deleteCount) { onSendBackspace() }
        for (ch in inserted) {
            onSendChar(ch)
        }

        liveInput = when {
            inserted.contains('\n') || newText.isEmpty() -> {
                TextFieldValue(" ", TextRange(1))
            }
            !newText.startsWith(" ") -> {
                val fixed = " " + newText.takeLast(24)
                TextFieldValue(fixed, TextRange(fixed.length))
            }
            newText.length > 36 -> {
                val trimmed = " " + newText.takeLast(20)
                TextFieldValue(trimmed, TextRange(trimmed.length))
            }
            else -> {
                TextFieldValue(newText, TextRange(newText.length))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MeetBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        TopBar(
            connectedHostName = connectedHostName,
            isConnected = isConnected,
            onOpenConnection = {
                haptic()
                onRefresh()
                showConnectionSheet = true
            },
            onOpenMore = {
                haptic()
                showMoreSheet = true
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (isLandscape) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    LandscapeMeetGrid(
                        micMuted = micMuted,
                        camOff = camOff,
                        handRaised = handRaised,
                        chatOpen = chatOpen,
                        captionsOn = captionsOn,
                        onMic = {
                            requireConnectionOrRun {
                                micMuted = !micMuted
                                onSendShortcut(MOD_CTRL, 0x07)
                            }
                        },
                        onCam = {
                            requireConnectionOrRun {
                                camOff = !camOff
                                onSendShortcut(MOD_CTRL, 0x08)
                            }
                        },
                        onHand = {
                            requireConnectionOrRun {
                                handRaised = !handRaised
                                onSendShortcut(MOD_CTRL or MOD_ALT, 0x0B)
                            }
                        },
                        onChat = {
                            requireConnectionOrRun {
                                chatOpen = !chatOpen
                                onSendShortcut(MOD_CTRL or MOD_ALT, 0x06)
                            }
                        },
                        onCaptions = {
                            requireConnectionOrRun {
                                captionsOn = !captionsOn
                                onSendShortcut(0, 0x06)
                            }
                        },
                        onMore = {
                            haptic()
                            showMoreSheet = true
                        }
                    )

                    QuickKeysStrip(
                        onEsc = { requireConnectionOrRun { onSendShortcut(0, 0x29) } },
                        onTab = { requireConnectionOrRun { onSendShortcut(0, 0x2B) } },
                        onLeft = { requireConnectionOrRun { onSendShortcut(0, 0x50) } },
                        onUp = { requireConnectionOrRun { onSendShortcut(0, 0x52) } },
                        onDown = { requireConnectionOrRun { onSendShortcut(0, 0x51) } },
                        onRight = { requireConnectionOrRun { onSendShortcut(0, 0x4F) } },
                        onEnter = { requireConnectionOrRun { onSendShortcut(0, 0x28) } }
                    )

                    LiveTypingBar(
                        value = liveInput,
                        isConnected = isConnected,
                        onValueChange = { handleLiveInputChange(it) },
                        onBackspace = { requireConnectionOrRun { onSendBackspace() } },
                        onEnter = {
                            requireConnectionOrRun {
                                onSendShortcut(0, 0x28)
                                liveInput = TextFieldValue(" ", TextRange(1))
                            }
                        }
                    )
                }

                TouchpadPanel(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight(),
                    isConnected = isConnected,
                    onMove = { dx, dy -> if (isConnected) onMouseMove(dx, dy) },
                    onLeftClick = { requireConnectionOrRun { onMouseClick(true) } },
                    onRightClick = { requireConnectionOrRun { onMouseClick(false) } },
                    onScroll = { delta -> if (isConnected) onMouseScroll(delta) }
                )
            }
        } else {
            TouchpadPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                isConnected = isConnected,
                onMove = { dx, dy -> if (isConnected) onMouseMove(dx, dy) },
                onLeftClick = { requireConnectionOrRun { onMouseClick(true) } },
                onRightClick = { requireConnectionOrRun { onMouseClick(false) } },
                onScroll = { delta -> if (isConnected) onMouseScroll(delta) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            QuickKeysStrip(
                onEsc = { requireConnectionOrRun { onSendShortcut(0, 0x29) } },
                onTab = { requireConnectionOrRun { onSendShortcut(0, 0x2B) } },
                onLeft = { requireConnectionOrRun { onSendShortcut(0, 0x50) } },
                onUp = { requireConnectionOrRun { onSendShortcut(0, 0x52) } },
                onDown = { requireConnectionOrRun { onSendShortcut(0, 0x51) } },
                onRight = { requireConnectionOrRun { onSendShortcut(0, 0x4F) } },
                onEnter = { requireConnectionOrRun { onSendShortcut(0, 0x28) } }
            )

            Spacer(modifier = Modifier.height(8.dp))

            LiveTypingBar(
                value = liveInput,
                isConnected = isConnected,
                onValueChange = { handleLiveInputChange(it) },
                onBackspace = { requireConnectionOrRun { onSendBackspace() } },
                onEnter = {
                    requireConnectionOrRun {
                        onSendShortcut(0, 0x28)
                        liveInput = TextFieldValue(" ", TextRange(1))
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            MeetBottomDock(
                micMuted = micMuted,
                camOff = camOff,
                handRaised = handRaised,
                chatOpen = chatOpen,
                captionsOn = captionsOn,
                onMic = {
                    requireConnectionOrRun {
                        micMuted = !micMuted
                        onSendShortcut(MOD_CTRL, 0x07)
                    }
                },
                onCam = {
                    requireConnectionOrRun {
                        camOff = !camOff
                        onSendShortcut(MOD_CTRL, 0x08)
                    }
                },
                onHand = {
                    requireConnectionOrRun {
                        handRaised = !handRaised
                        onSendShortcut(MOD_CTRL or MOD_ALT, 0x0B)
                    }
                },
                onChat = {
                    requireConnectionOrRun {
                        chatOpen = !chatOpen
                        onSendShortcut(MOD_CTRL or MOD_ALT, 0x06)
                    }
                },
                onCaptions = {
                    requireConnectionOrRun {
                        captionsOn = !captionsOn
                        onSendShortcut(0, 0x06)
                    }
                },
                onMore = {
                    haptic()
                    showMoreSheet = true
                }
            )
        }
    }

    if (showConnectionSheet) {
        ConnectionSheet(
            statusMessage = statusMessage,
            connectedHostName = connectedHostName,
            isConnected = isConnected,
            pairedHosts = pairedHosts,
            logs = logs,
            onDismiss = { showConnectionSheet = false },
            onConnectHost = { dev ->
                haptic()
                onConnectHost(dev)
            },
            onDisconnect = {
                haptic()
                onDisconnect()
            },
            onMakeDiscoverable = {
                haptic()
                onMakeDiscoverable()
            },
            onRefresh = {
                haptic()
                onRefresh()
            }
        )
    }

    if (showMoreSheet) {
        MoreActionsSheet(
            onDismiss = { showMoreSheet = false },
            onAction = { mod, code ->
                showMoreSheet = false
                requireConnectionOrRun { onSendShortcut(mod, code) }
            }
        )
    }
}

@Composable
private fun TopBar(
    connectedHostName: String?,
    isConnected: Boolean,
    onOpenConnection: () -> Unit,
    onOpenMore: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "MeetDeck",
            color = MeetTextPrimary,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onOpenConnection,
                shape = CircleShape,
                color = if (isConnected) Color(0xFF1E3326) else MeetSurfaceElevated,
                border = BorderStroke(
                    1.dp,
                    if (isConnected) MeetGreen.copy(alpha = 0.45f) else MeetBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isConnected) MeetGreen else MeetAmber)
                    )
                    Text(
                        text = if (isConnected) (connectedHostName ?: "Connected") else "Connect PC",
                        color = if (isConnected) MeetGreen else MeetTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = MeetIcons.Bluetooth,
                        contentDescription = "Bluetooth",
                        tint = if (isConnected) MeetGreen else MeetTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            IconButton(
                onClick = onOpenMore,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MeetSurfaceElevated)
            ) {
                Icon(
                    imageVector = MeetIcons.MoreVert,
                    contentDescription = "More controls",
                    tint = MeetTextPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun TouchpadPanel(
    modifier: Modifier = Modifier,
    isConnected: Boolean,
    onMove: (Int, Int) -> Unit,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
    onScroll: (Int) -> Unit
) {
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnLeftClick by rememberUpdatedState(onLeftClick)
    val currentOnRightClick by rememberUpdatedState(onRightClick)
    val currentOnScroll by rememberUpdatedState(onScroll)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MeetSurface,
        border = BorderStroke(1.dp, MeetBorder.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                val downTime = System.currentTimeMillis()
                                var maxPointers = 1
                                var totalMove = 0f
                                var accX = 0f
                                var accY = 0f
                                var scrollAcc = 0f

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.size > maxPointers) maxPointers = pressed.size
                                    if (pressed.isEmpty()) break

                                    if (pressed.size == 1 && maxPointers == 1) {
                                        val delta = pressed[0].positionChange()
                                        val dist = hypot(delta.x, delta.y)
                                        totalMove += dist
                                        if (dist > 0f) {
                                            val gain = when {
                                                dist > 20f -> 2.3f
                                                dist > 7f -> 1.6f
                                                else -> 1.15f
                                            }
                                            accX += delta.x * gain
                                            accY += delta.y * gain
                                            val sx = accX.toInt()
                                            val sy = accY.toInt()
                                            if (sx != 0 || sy != 0) {
                                                accX -= sx
                                                accY -= sy
                                                currentOnMove(sx, sy)
                                            }
                                            pressed[0].consume()
                                        }
                                    } else if (pressed.size >= 2) {
                                        val avgDy = (pressed.sumOf { it.positionChange().y.toDouble() } / pressed.size).toFloat()
                                        val avgDx = (pressed.sumOf { it.positionChange().x.toDouble() } / pressed.size).toFloat()
                                        totalMove += hypot(avgDx, avgDy)
                                        scrollAcc += avgDy
                                        val steps = (scrollAcc / 26f).toInt()
                                        if (steps != 0) {
                                            scrollAcc -= steps * 26f
                                            currentOnScroll(-steps)
                                        }
                                        pressed.forEach { it.consume() }
                                    }
                                }

                                val elapsed = System.currentTimeMillis() - downTime
                                if (totalMove < 14f && elapsed < 250L) {
                                    if (maxPointers >= 2) currentOnRightClick() else currentOnLeftClick()
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isConnected) "Touchpad" else "Tap Connect PC above",
                            color = MeetTextSecondary.copy(alpha = 0.55f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (isConnected) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Tap to click • Two fingers to scroll or right-click",
                                color = MeetTextSecondary.copy(alpha = 0.35f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Right-edge 1-finger scroll strip
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .fillMaxHeight()
                        .background(MeetSurfaceElevated.copy(alpha = 0.55f))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                var scrollAcc = 0f
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val active = event.changes.firstOrNull { it.pressed } ?: break
                                    val dy = active.positionChange().y
                                    if (dy != 0f) {
                                        scrollAcc += dy
                                        val steps = (scrollAcc / 22f).toInt()
                                        if (steps != 0) {
                                            scrollAcc -= steps * 22f
                                            currentOnScroll(-steps)
                                        }
                                        active.consume()
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        repeat(5) {
                            Box(
                                modifier = Modifier
                                    .width(12.dp)
                                    .height(2.dp)
                                    .clip(CircleShape)
                                    .background(MeetTextSecondary.copy(alpha = 0.35f))
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MeetBorder.copy(alpha = 0.5f), thickness = 1.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onLeftClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Left Click",
                        color = MeetTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MeetBorder.copy(alpha = 0.5f))
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onRightClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Right Click",
                        color = MeetTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickKeysStrip(
    onEsc: () -> Unit,
    onTab: () -> Unit,
    onLeft: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onRight: () -> Unit,
    onEnter: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        KeyChip(label = "Esc", onClick = onEsc)
        KeyChip(label = "Tab", onClick = onTab)
        KeyIconChip(icon = MeetIcons.ArrowLeft, desc = "Left", onClick = onLeft)
        KeyIconChip(icon = MeetIcons.ArrowUp, desc = "Up", onClick = onUp)
        KeyIconChip(icon = MeetIcons.ArrowDown, desc = "Down", onClick = onDown)
        KeyIconChip(icon = MeetIcons.ArrowRight, desc = "Right", onClick = onRight)
        KeyChip(label = "Enter", onClick = onEnter)
    }
}

@Composable
private fun KeyChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MeetSurfaceElevated,
        border = BorderStroke(1.dp, MeetBorder.copy(alpha = 0.6f))
    ) {
        Text(
            text = label,
            color = MeetTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun KeyIconChip(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MeetSurfaceElevated,
        border = BorderStroke(1.dp, MeetBorder.copy(alpha = 0.6f))
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = desc,
                tint = MeetTextPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun LiveTypingBar(
    value: TextFieldValue,
    isConnected: Boolean,
    onValueChange: (TextFieldValue) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit
) {
    val visibleText = value.text.removePrefix(" ")
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MeetSurfaceElevated,
        border = BorderStroke(1.dp, MeetBorder.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = MeetIcons.Keyboard,
                contentDescription = "Live keyboard",
                tint = if (isConnected) MeetBlue else MeetTextSecondary,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (visibleText.isEmpty()) {
                    Text(
                        text = if (isConnected) "Type live to laptop..." else "Connect PC to type live",
                        color = MeetTextSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = false,
                    maxLines = 1,
                    cursorBrush = SolidColor(MeetBlue),
                    textStyle = TextStyle(
                        color = MeetTextPrimary,
                        fontSize = 14.sp
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.VisiblePassword,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = { onEnter() },
                        onDone = { onEnter() }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            IconButton(
                onClick = onBackspace,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = MeetIcons.Backspace,
                    contentDescription = "Backspace",
                    tint = MeetTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onEnter,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = MeetIcons.Enter,
                    contentDescription = "Enter",
                    tint = MeetBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MeetBottomDock(
    micMuted: Boolean,
    camOff: Boolean,
    handRaised: Boolean,
    chatOpen: Boolean,
    captionsOn: Boolean,
    onMic: () -> Unit,
    onCam: () -> Unit,
    onHand: () -> Unit,
    onChat: () -> Unit,
    onCaptions: () -> Unit,
    onMore: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MeetSurface,
        border = BorderStroke(1.dp, MeetBorder.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MeetCircleControl(
                icon = if (micMuted) MeetIcons.MicOff else MeetIcons.Mic,
                label = "Mic",
                active = micMuted,
                activeContainer = MeetRed,
                activeContent = Color.White,
                onClick = onMic
            )
            MeetCircleControl(
                icon = if (camOff) MeetIcons.VideocamOff else MeetIcons.Videocam,
                label = "Cam",
                active = camOff,
                activeContainer = MeetRed,
                activeContent = Color.White,
                onClick = onCam
            )
            MeetCircleControl(
                icon = MeetIcons.Hand,
                label = "Hand",
                active = handRaised,
                activeContainer = MeetAmber,
                activeContent = MeetAmberDark,
                onClick = onHand
            )
            MeetCircleControl(
                icon = MeetIcons.Chat,
                label = "Chat",
                active = chatOpen,
                activeContainer = MeetBlue,
                activeContent = MeetBlueDark,
                onClick = onChat
            )
            MeetCircleControl(
                icon = MeetIcons.Captions,
                label = "CC",
                active = captionsOn,
                activeContainer = MeetBlue,
                activeContent = MeetBlueDark,
                onClick = onCaptions
            )
            MeetCircleControl(
                icon = MeetIcons.MoreVert,
                label = "More",
                active = false,
                activeContainer = MeetPill,
                activeContent = MeetTextPrimary,
                onClick = onMore
            )
        }
    }
}

@Composable
private fun LandscapeMeetGrid(
    micMuted: Boolean,
    camOff: Boolean,
    handRaised: Boolean,
    chatOpen: Boolean,
    captionsOn: Boolean,
    onMic: () -> Unit,
    onCam: () -> Unit,
    onHand: () -> Unit,
    onChat: () -> Unit,
    onCaptions: () -> Unit,
    onMore: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MeetSurface,
        border = BorderStroke(1.dp, MeetBorder.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MeetCircleControl(
                    icon = if (micMuted) MeetIcons.MicOff else MeetIcons.Mic,
                    label = "Mic",
                    active = micMuted,
                    activeContainer = MeetRed,
                    activeContent = Color.White,
                    buttonSize = 52.dp,
                    onClick = onMic
                )
                MeetCircleControl(
                    icon = if (camOff) MeetIcons.VideocamOff else MeetIcons.Videocam,
                    label = "Cam",
                    active = camOff,
                    activeContainer = MeetRed,
                    activeContent = Color.White,
                    buttonSize = 52.dp,
                    onClick = onCam
                )
                MeetCircleControl(
                    icon = MeetIcons.Hand,
                    label = "Hand",
                    active = handRaised,
                    activeContainer = MeetAmber,
                    activeContent = MeetAmberDark,
                    buttonSize = 52.dp,
                    onClick = onHand
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MeetCircleControl(
                    icon = MeetIcons.Chat,
                    label = "Chat",
                    active = chatOpen,
                    activeContainer = MeetBlue,
                    activeContent = MeetBlueDark,
                    buttonSize = 52.dp,
                    onClick = onChat
                )
                MeetCircleControl(
                    icon = MeetIcons.Captions,
                    label = "CC",
                    active = captionsOn,
                    activeContainer = MeetBlue,
                    activeContent = MeetBlueDark,
                    buttonSize = 52.dp,
                    onClick = onCaptions
                )
                MeetCircleControl(
                    icon = MeetIcons.MoreVert,
                    label = "More",
                    active = false,
                    activeContainer = MeetPill,
                    activeContent = MeetTextPrimary,
                    buttonSize = 52.dp,
                    onClick = onMore
                )
            }
        }
    }
}

@Composable
private fun MeetCircleControl(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeContainer: Color,
    activeContent: Color,
    buttonSize: Dp = 48.dp,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (active) activeContainer else MeetPill,
        label = "btnBg"
    )
    val iconColor by animateColorAsState(
        targetValue = if (active) activeContent else MeetTextPrimary,
        label = "btnIcon"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = bgColor,
            modifier = Modifier.size(buttonSize)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            color = if (active) MeetTextPrimary else MeetTextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConnectionSheet(
    statusMessage: String,
    connectedHostName: String?,
    isConnected: Boolean,
    pairedHosts: List<PairedHostItem>,
    logs: List<String>,
    onDismiss: () -> Unit,
    onConnectHost: (BluetoothDevice) -> Unit,
    onDisconnect: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRefresh: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showLogs by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MeetSurface,
        contentColor = MeetTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bluetooth Connection",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MeetTextPrimary
                    )
                    Text(
                        text = statusMessage,
                        fontSize = 12.sp,
                        color = if (isConnected) MeetGreen else MeetTextSecondary
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = MeetIcons.Refresh,
                        contentDescription = "Refresh",
                        tint = MeetBlue
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onMakeDiscoverable,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MeetBlue,
                        contentColor = MeetBlueDark
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = MeetIcons.Bluetooth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pair New PC", fontWeight = FontWeight.SemiBold)
                }

                if (isConnected) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MeetRed.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MeetRed)
                    ) {
                        Text("Disconnect")
                    }
                }
            }

            Text(
                text = "Paired Devices",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MeetTextSecondary
            )

            if (pairedHosts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MeetSurfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No paired laptops found. Tap Pair New PC above, then add this phone from Windows Bluetooth settings.",
                        color = MeetTextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                pairedHosts.forEach { host ->
                    val isThisConnected = isConnected && connectedHostName == host.name
                    Surface(
                        onClick = { onConnectHost(host.device) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isThisConnected) Color(0xFF1E3326) else MeetSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isThisConnected) MeetGreen.copy(alpha = 0.5f) else MeetBorder.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = host.name,
                                    color = MeetTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = host.address,
                                    color = MeetTextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = if (isThisConnected) "Connected" else "Connect",
                                color = if (isThisConnected) MeetGreen else MeetBlue,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Text(
                text = if (showLogs) "Hide diagnostics" else "Show diagnostics",
                color = MeetTextSecondary,
                fontSize = 12.sp,
                modifier = Modifier
                    .clickable { showLogs = !showLogs }
                    .padding(vertical = 4.dp)
            )

            if (showLogs) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0E0E10))
                        .border(1.dp, MeetBorder.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = if (logs.isEmpty()) "No events yet." else logs.joinToString("\n"),
                        color = MeetGreen,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreActionsSheet(
    onDismiss: () -> Unit,
    onAction: (modifier: Int, hidCode: Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MeetSurface,
        contentColor = MeetTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Classroom & Meet Shortcuts",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MeetTextPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MacroTile(
                    icon = MeetIcons.People,
                    title = "People",
                    subtitle = "Ctrl+Alt+P",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(MOD_CTRL or MOD_ALT, 0x13) }
                )
                MacroTile(
                    icon = MeetIcons.Help,
                    title = "Meet Keys",
                    subtitle = "Shift+?",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(MOD_SHIFT, 0x38) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MacroTile(
                    icon = MeetIcons.ArrowLeft,
                    title = "Prev Slide",
                    subtitle = "Left Arrow",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(0, 0x50) }
                )
                MacroTile(
                    icon = MeetIcons.ArrowRight,
                    title = "Next Slide",
                    subtitle = "Right Arrow",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(0, 0x4F) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MacroTile(
                    icon = MeetIcons.Slideshow,
                    title = "Present",
                    subtitle = "Ctrl+Alt+T",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(MOD_CTRL or MOD_ALT, 0x17) }
                )
                MacroTile(
                    icon = MeetIcons.SwapHoriz,
                    title = "Switch Tab",
                    subtitle = "Ctrl+Tab",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(MOD_CTRL, 0x2B) }
                )
            }
        }
    }
}

@Composable
private fun MacroTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MeetSurfaceElevated,
        border = BorderStroke(1.dp, MeetBorder.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MeetBlue,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = title,
                    color = MeetTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    color = MeetTextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

// --- Bluetooth HID Engine with Queued Physical Key Timing ---

@SuppressLint("MissingPermission")
class MeetDeckHidManager(
    private val context: Context,
    private val onStateChanged: (status: String, connectedDeviceName: String?, isConnected: Boolean, logEntry: String) -> Unit
) {
    private data class HidStep(
        val reportId: Int,
        val payload: ByteArray,
        val delayAfterMs: Long
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val mainExecutor = Executor { command -> mainHandler.post(command) }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private var hidDevice: BluetoothHidDevice? = null
    private var isRegistered = false
    private var connectedHost: BluetoothDevice? = null
    private var pendingConnectDevice: BluetoothDevice? = null

    private val lastKeyboardReport = ByteArray(8)
    private val lastMouseReport = ByteArray(4)

    private val reportQueue = ArrayDeque<HidStep>()
    private var isDrainingQueue = false

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = proxy as BluetoothHidDevice
                postState("Registering HID...", null, false, "HID_DEVICE proxy ready.")
                registerFresh()
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                isRegistered = false
                connectedHost = null
                hidDevice = null
                clearQueue()
                postState("HID service disconnected", null, false, "HID_DEVICE proxy disconnected.")
            }
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            isRegistered = registered
            if (!registered) {
                connectedHost = null
                clearQueue()
                postState("HID unregistered — tap Refresh", null, false, "onAppStatusChanged: registered=false")
                return
            }

            syncConnectedHostInternal()
            val pending = pendingConnectDevice
            if (connectedHost == null && pending != null) {
                pendingConnectDevice = null
                val ok = hidDevice?.connect(pending) == true
                postState(
                    if (ok) "Connecting to ${pending.name ?: pending.address}..." else "Ready to connect",
                    null,
                    false,
                    "Auto-connect(${pending.name ?: pending.address})=$ok"
                )
                return
            }

            postState(
                if (connectedHost != null) "Connected" else "Ready — tap a laptop to connect",
                connectedHost?.name ?: connectedHost?.address,
                connectedHost != null,
                "HID registered. Host=${connectedHost?.name ?: "None"}"
            )
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedHost = device
                    postState(
                        "Connected",
                        device?.name ?: device?.address,
                        true,
                        "CONNECTED: ${device?.name ?: device?.address}"
                    )
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedHost?.address == device?.address) connectedHost = null
                    clearQueue()
                    postState(
                        if (isRegistered) "Disconnected" else "Unregistered",
                        connectedHost?.name ?: connectedHost?.address,
                        connectedHost != null,
                        "DISCONNECTED: ${device?.name ?: device?.address}"
                    )
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    postState("Connecting...", device?.name, false, "Connecting to ${device?.name}...")
                }
                BluetoothProfile.STATE_DISCONNECTING -> {
                    postState("Disconnecting...", device?.name, false, "Disconnecting...")
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice?, type: Byte, id: Byte, bufferSize: Int) {
            val proxy = hidDevice ?: return
            val host = device ?: return
            when (id.toInt()) {
                KEYBOARD_REPORT_ID -> proxy.replyReport(host, type, id, lastKeyboardReport)
                MOUSE_REPORT_ID -> proxy.replyReport(host, type, id, lastMouseReport)
                else -> proxy.reportError(host, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
            }
        }

        override fun onSetReport(device: BluetoothDevice?, type: Byte, id: Byte, data: ByteArray?) {
            val proxy = hidDevice ?: return
            val host = device ?: return
            proxy.reportError(host, BluetoothHidDevice.ERROR_RSP_SUCCESS)
        }

        override fun onVirtualCableUnplug(device: BluetoothDevice?) {
            if (connectedHost?.address == device?.address) connectedHost = null
            clearQueue()
            postState("Host unpaired", null, false, "Virtual cable unplug from ${device?.address}")
        }
    }

    fun initialize(): Boolean {
        val adapter = bluetoothAdapter ?: return false
        if (!adapter.isEnabled) return false
        return adapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)
    }

    fun ensureRegistered() {
        if (!isRegistered) registerFresh()
    }

    private fun registerFresh() {
        val proxy = hidDevice ?: return
        if (isRegistered) return
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "MeetDeck",
            "MeetDeck Wireless Keyboard & Mouse",
            "MeetDeck",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            COMBO_REPORT_DESCRIPTOR
        )
        val ok = proxy.registerApp(sdp, null, null, mainExecutor, hidCallback)
        if (!ok) {
            runCatching { proxy.unregisterApp() }
            val retryOk = proxy.registerApp(sdp, null, null, mainExecutor, hidCallback)
            if (!retryOk) {
                isRegistered = false
                postState("HID slot busy — close other remote apps", null, false, "registerApp failed.")
            }
        }
    }

    fun syncConnectedHost() {
        val prev = connectedHost?.address
        syncConnectedHostInternal()
        val now = connectedHost?.address
        if (now != null && now != prev) {
            postState(
                "Connected",
                connectedHost?.name ?: connectedHost?.address,
                true,
                "Synced host: ${connectedHost?.name ?: now}"
            )
        }
    }

    private fun syncConnectedHostInternal() {
        val proxy = hidDevice ?: return
        val active = runCatching { proxy.connectedDevices }.getOrDefault(emptyList())
        if (active.isNotEmpty()) {
            connectedHost = active.first()
        }
    }

    fun getPairedDevices(): List<BluetoothDevice> {
        return runCatching {
            bluetoothAdapter?.bondedDevices?.toList().orEmpty()
        }.getOrDefault(emptyList())
    }

    fun connectToHost(device: BluetoothDevice) {
        val proxy = hidDevice ?: run {
            initialize()
            return
        }
        if (!isRegistered) {
            pendingConnectDevice = device
            registerFresh()
            return
        }
        if (proxy.getConnectionState(device) == BluetoothProfile.STATE_CONNECTED) {
            connectedHost = device
            postState("Connected", device.name ?: device.address, true, "Already connected.")
            return
        }
        val started = proxy.connect(device)
        postState(
            if (started) "Connecting to ${device.name ?: device.address}..." else "Connect rejected — re-pair PC",
            connectedHost?.name ?: connectedHost?.address,
            connectedHost != null,
            "connect(${device.name ?: device.address})=$started"
        )
    }

    fun disconnectActiveHost() {
        val host = connectedHost ?: return
        runCatching { hidDevice?.disconnect(host) }
    }

    // Staggered modifier timing matches a real USB keyboard for Ctrl+Alt+H and Ctrl+Alt+C
    fun enqueueShortcut(modifier: Int, hidCode: Int) {
        val steps = mutableListOf<HidStep>()
        val hasCtrl = (modifier and MOD_CTRL) != 0
        val hasAlt = (modifier and MOD_ALT) != 0
        val multiModifier = modifier.countOneBits() >= 2

        if (multiModifier) {
            if (hasCtrl) {
                steps += HidStep(KEYBOARD_REPORT_ID, kbReport(MOD_CTRL, 0), 25L)
            }
            steps += HidStep(KEYBOARD_REPORT_ID, kbReport(modifier, 0), 30L)
            steps += HidStep(KEYBOARD_REPORT_ID, kbReport(modifier, hidCode), 90L)
            steps += HidStep(KEYBOARD_REPORT_ID, kbReport(modifier, 0), 25L)
            if (hasCtrl && hasAlt) {
                steps += HidStep(KEYBOARD_REPORT_ID, kbReport(MOD_CTRL, 0), 20L)
            }
            steps += HidStep(KEYBOARD_REPORT_ID, kbReport(0, 0), 25L)
        } else if (modifier != 0) {
            steps += HidStep(KEYBOARD_REPORT_ID, kbReport(modifier, 0), 16L)
            steps += HidStep(KEYBOARD_REPORT_ID, kbReport(modifier, hidCode), 45L)
            steps += HidStep(KEYBOARD_REPORT_ID, kbReport(modifier, 0), 14L)
            steps += HidStep(KEYBOARD_REPORT_ID, kbReport(0, 0), 16L)
        } else {
            steps += HidStep(KEYBOARD_REPORT_ID, kbReport(0, hidCode), 18L)
            steps += HidStep(KEYBOARD_REPORT_ID, kbReport(0, 0), 14L)
        }

        enqueueSteps(steps)
    }

    fun enqueueKey(modifier: Int, hidCode: Int) {
        if (modifier == 0) {
            enqueueSteps(
                listOf(
                    HidStep(KEYBOARD_REPORT_ID, kbReport(0, hidCode), 16L),
                    HidStep(KEYBOARD_REPORT_ID, kbReport(0, 0), 12L)
                )
            )
        } else {
            enqueueShortcut(modifier, hidCode)
        }
    }

    fun enqueueChar(ch: Char) {
        val mapped = charToHid(ch) ?: return
        enqueueKey(mapped.first, mapped.second)
    }

    fun sendMouseMove(dx: Int, dy: Int) {
        val proxy = hidDevice ?: return
        val host = connectedHost ?: return
        val report = byteArrayOf(
            0x00,
            dx.coerceIn(-127, 127).toByte(),
            dy.coerceIn(-127, 127).toByte(),
            0x00
        )
        report.copyInto(lastMouseReport)
        proxy.sendReport(host, MOUSE_REPORT_ID, report)
    }

    fun sendMouseClick(left: Boolean) {
        val proxy = hidDevice ?: return
        val host = connectedHost ?: return
        val btn: Byte = if (left) 0x01 else 0x02
        val down = byteArrayOf(btn, 0x00, 0x00, 0x00)
        val up = byteArrayOf(0x00, 0x00, 0x00, 0x00)
        down.copyInto(lastMouseReport)
        proxy.sendReport(host, MOUSE_REPORT_ID, down)
        mainHandler.postDelayed({
            up.copyInto(lastMouseReport)
            proxy.sendReport(host, MOUSE_REPORT_ID, up)
        }, 30L)
    }

    fun sendScroll(amount: Int) {
        val proxy = hidDevice ?: return
        val host = connectedHost ?: return
        val report = byteArrayOf(0x00, 0x00, 0x00, amount.coerceIn(-127, 127).toByte())
        report.copyInto(lastMouseReport)
        proxy.sendReport(host, MOUSE_REPORT_ID, report)
    }

    fun release() {
        clearQueue()
        runCatching { if (isRegistered) hidDevice?.unregisterApp() }
        hidDevice?.let { proxy ->
            runCatching { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy) }
        }
        hidDevice = null
        connectedHost = null
        isRegistered = false
    }

    private fun kbReport(modifier: Int, hidCode: Int): ByteArray {
        return byteArrayOf(modifier.toByte(), 0x00, hidCode.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00)
    }

    private fun enqueueSteps(steps: List<HidStep>) {
        mainHandler.post {
            if (connectedHost == null || hidDevice == null) return@post
            reportQueue.addAll(steps)
            if (!isDrainingQueue) {
                isDrainingQueue = true
                drainQueue()
            }
        }
    }

    private fun drainQueue() {
        val step = reportQueue.removeFirstOrNull()
        val proxy = hidDevice
        val host = connectedHost
        if (step == null || proxy == null || host == null) {
            reportQueue.clear()
            isDrainingQueue = false
            return
        }
        if (step.reportId == KEYBOARD_REPORT_ID) {
            step.payload.copyInto(lastKeyboardReport)
        }
        proxy.sendReport(host, step.reportId, step.payload)
        mainHandler.postDelayed({ drainQueue() }, step.delayAfterMs)
    }

    private fun clearQueue() {
        mainHandler.post {
            reportQueue.clear()
            isDrainingQueue = false
        }
    }

    private fun charToHid(c: Char): Pair<Int, Int>? {
        return when (c) {
            in 'a'..'z' -> 0 to (0x04 + (c - 'a'))
            in 'A'..'Z' -> MOD_SHIFT to (0x04 + (c - 'A'))
            in '1'..'9' -> 0 to (0x1E + (c - '1'))
            '0' -> 0 to 0x27
            '\n' -> 0 to 0x28
            '\t' -> 0 to 0x2B
            ' ' -> 0 to 0x2C
            '-' -> 0 to 0x2D
            '_' -> MOD_SHIFT to 0x2D
            '=' -> 0 to 0x2E
            '+' -> MOD_SHIFT to 0x2E
            '[' -> 0 to 0x2F
            '{' -> MOD_SHIFT to 0x2F
            ']' -> 0 to 0x30
            '}' -> MOD_SHIFT to 0x30
            '\\' -> 0 to 0x31
            '|' -> MOD_SHIFT to 0x31
            ';' -> 0 to 0x33
            ':' -> MOD_SHIFT to 0x33
            '\'' -> 0 to 0x34
            '"' -> MOD_SHIFT to 0x34
            '`' -> 0 to 0x35
            '~' -> MOD_SHIFT to 0x35
            ',' -> 0 to 0x36
            '<' -> MOD_SHIFT to 0x36
            '.' -> 0 to 0x37
            '>' -> MOD_SHIFT to 0x37
            '/' -> 0 to 0x38
            '?' -> MOD_SHIFT to 0x38
            '!' -> MOD_SHIFT to 0x1E
            '@' -> MOD_SHIFT to 0x1F
            '#' -> MOD_SHIFT to 0x20
            '$' -> MOD_SHIFT to 0x21
            '%' -> MOD_SHIFT to 0x22
            '^' -> MOD_SHIFT to 0x23
            '&' -> MOD_SHIFT to 0x24
            '*' -> MOD_SHIFT to 0x25
            '(' -> MOD_SHIFT to 0x26
            ')' -> MOD_SHIFT to 0x27
            else -> null
        }
    }

    private fun postState(
        status: String,
        connectedDeviceName: String?,
        isConnected: Boolean,
        logEntry: String
    ) {
        mainHandler.post {
            onStateChanged(status, connectedDeviceName, isConnected, logEntry)
        }
    }

    companion object {
        private const val KEYBOARD_REPORT_ID = 1
        private const val MOUSE_REPORT_ID = 2

        private val COMBO_REPORT_DESCRIPTOR = byteArrayOf(
            // Keyboard (Report ID 1)
            0x05, 0x01, 0x09, 0x06, 0xA1.toByte(), 0x01,
            0x85.toByte(), 0x01,
            0x05, 0x07, 0x19, 0xE0.toByte(), 0x29, 0xE7.toByte(),
            0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95.toByte(), 0x08, 0x81.toByte(), 0x02,
            0x95.toByte(), 0x01, 0x75, 0x08, 0x81.toByte(), 0x01,
            0x95.toByte(), 0x05, 0x75, 0x01, 0x05, 0x08, 0x19, 0x01, 0x29, 0x05, 0x91.toByte(), 0x02,
            0x95.toByte(), 0x01, 0x75, 0x03, 0x91.toByte(), 0x01,
            0x95.toByte(), 0x06, 0x75, 0x08, 0x15, 0x00, 0x25, 0x65,
            0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x81.toByte(), 0x00,
            0xC0.toByte(),

            // Mouse (Report ID 2)
            0x05, 0x01, 0x09, 0x02, 0xA1.toByte(), 0x01,
            0x85.toByte(), 0x02,
            0x09, 0x01, 0xA1.toByte(), 0x00,
            0x05, 0x09, 0x19, 0x01, 0x29, 0x03,
            0x15, 0x00, 0x25, 0x01, 0x95.toByte(), 0x03, 0x75, 0x01, 0x81.toByte(), 0x02,
            0x95.toByte(), 0x01, 0x75, 0x05, 0x81.toByte(), 0x01,
            0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38,
            0x15, 0x81.toByte(), 0x25, 0x7F, 0x75, 0x08, 0x95.toByte(), 0x03, 0x81.toByte(), 0x06,
            0xC0.toByte(), 0xC0.toByte()
        )
    }
}
