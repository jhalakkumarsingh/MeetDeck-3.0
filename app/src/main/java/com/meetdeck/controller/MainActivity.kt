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
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.concurrent.Executor

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var hostText: TextView
    private lateinit var testKeyButton: Button
    private lateinit var logText: TextView

    private lateinit var hidManager: HidKeyboardManager
    private val logLines = ArrayDeque<String>()
    private var pendingBluetoothAction: (() -> Unit)? = null

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            appendLog("Android 12+ Bluetooth permissions granted.")
            val action = pendingBluetoothAction
            pendingBluetoothAction = null
            if (action != null) {
                ensureBluetoothEnabledAndRun(action)
            }
        } else {
            pendingBluetoothAction = null
            statusText.text = "Status: Nearby Devices permission denied"
            appendLog("Permission denied. Enable Nearby Devices in App Info.")
        }
    }

    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            appendLog("Bluetooth enabled.")
            val action = pendingBluetoothAction
            pendingBluetoothAction = null
            action?.invoke()
        } else {
            pendingBluetoothAction = null
            statusText.text = "Status: Bluetooth required"
            appendLog("Bluetooth enable request declined.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()

        hidManager = HidKeyboardManager(this) { status, connectedDeviceName, canSendKey, logEntry ->
            statusText.text = "Status: $status"
            hostText.text = "Connected Host: ${connectedDeviceName ?: "None"}"
            testKeyButton.isEnabled = canSendKey
            appendLog(logEntry)
        }

        ensureBluetoothAndRun { hidManager.initialize() }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(dp(20), dp(24), dp(20), dp(20))
        }

        val title = TextView(this).apply {
            text = "MeetDeck — Phase 1 HID Test"
            setTextColor(Color.WHITE)
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
        }
        root.addView(title)

        statusText = TextView(this).apply {
            text = "Status: Initializing..."
            setTextColor(Color.parseColor("#E0E0E0"))
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            textSize = 14f
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        root.addView(statusText, marginParams(topDp = 16))

        hostText = TextView(this).apply {
            text = "Connected Host: None"
            setTextColor(Color.parseColor("#90CAF9"))
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            textSize = 14f
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        root.addView(hostText, marginParams(topDp = 10))

        val registerButton = Button(this).apply {
            text = "Register HID Keyboard"
            isAllCaps = false
            setOnClickListener {
                ensureBluetoothAndRun { hidManager.registerKeyboard() }
            }
        }
        root.addView(registerButton, marginParams(topDp = 20))

        val unregisterButton = Button(this).apply {
            text = "Unregister HID"
            isAllCaps = false
            setOnClickListener {
                hidManager.unregisterKeyboard()
            }
        }
        root.addView(unregisterButton, marginParams(topDp = 10))

        testKeyButton = Button(this).apply {
            text = "Send Test Key ('a') to Notepad"
            isAllCaps = false
            isEnabled = false
            setOnClickListener {
                hidManager.sendTestKeyA()
            }
        }
        root.addView(testKeyButton, marginParams(topDp = 14))

        logText = TextView(this).apply {
            text = "Logs:\n"
            setTextColor(Color.parseColor("#A5D6A7"))
            setBackgroundColor(Color.parseColor("#0A0A0A"))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }

        val logScroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0A0A0A"))
            addView(
                logText,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
        val scrollParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ).apply {
            topMargin = dp(16)
        }
        root.addView(logScroll, scrollParams)

        setContentView(root)
    }

    private fun marginParams(topDp: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(topDp)
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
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
            statusText.text = "Status: Bluetooth unsupported on device"
            appendLog("Device has no BluetoothAdapter.")
            return
        }
        if (!adapter.isEnabled) {
            pendingBluetoothAction = onReady
            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        onReady()
    }

    private fun appendLog(line: String) {
        if (logLines.size >= 30) {
            logLines.removeFirst()
        }
        logLines.addLast(line)
        logText.text = "Logs:\n" + logLines.joinToString("\n")
    }

    override fun onDestroy() {
        hidManager.release()
        super.onDestroy()
    }
}

@SuppressLint("MissingPermission")
class HidKeyboardManager(
    private val context: Context,
    private val onStateChanged: (status: String, connectedDeviceName: String?, canSendKey: Boolean, logEntry: String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val mainExecutor = Executor { command -> mainHandler.post(command) }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private var hidDevice: BluetoothHidDevice? = null
    private var isRegistered = false
    private var connectedHost: BluetoothDevice? = null

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = proxy as BluetoothHidDevice
                postState(
                    status = "HID proxy ready — tap Register HID Keyboard",
                    connectedDeviceName = connectedHost?.name ?: connectedHost?.address,
                    canSendKey = false,
                    logEntry = "HID_DEVICE profile proxy connected."
                )
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                isRegistered = false
                connectedHost = null
                hidDevice = null
                postState(
                    status = "HID proxy disconnected",
                    connectedDeviceName = null,
                    canSendKey = false,
                    logEntry = "HID_DEVICE profile proxy disconnected."
                )
            }
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            isRegistered = registered
            if (!registered) {
                connectedHost = null
            } else if (pluggedDevice != null) {
                connectedHost = pluggedDevice
            }
            val hostLabel = connectedHost?.name ?: connectedHost?.address
            postState(
                status = if (registered) {
                    if (connectedHost != null) "Registered & Host Connected"
                    else "Registered — Pair/Connect Windows laptop"
                } else {
                    "Unregistered / Registration Failed"
                },
                connectedDeviceName = hostLabel,
                canSendKey = isRegistered && connectedHost != null,
                logEntry = "onAppStatusChanged: registered=$registered, plugged=${pluggedDevice?.address}"
            )
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedHost = device
                    postState(
                        status = "Registered & Host Connected",
                        connectedDeviceName = device?.name ?: device?.address,
                        canSendKey = isRegistered,
                        logEntry = "Host connected: ${device?.name ?: "Unknown"} (${device?.address})"
                    )
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedHost?.address == device?.address) {
                        connectedHost = null
                    }
                    postState(
                        status = if (isRegistered) "Registered — Host Disconnected" else "Unregistered",
                        connectedDeviceName = connectedHost?.name ?: connectedHost?.address,
                        canSendKey = false,
                        logEntry = "Host disconnected: ${device?.name ?: device?.address ?: "Unknown"}"
                    )
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    postState(
                        status = "Connecting to host...",
                        connectedDeviceName = device?.name ?: device?.address,
                        canSendKey = false,
                        logEntry = "Host connecting: ${device?.address}"
                    )
                }
                BluetoothProfile.STATE_DISCONNECTING -> {
                    postState(
                        status = "Disconnecting from host...",
                        connectedDeviceName = device?.name ?: device?.address,
                        canSendKey = false,
                        logEntry = "Host disconnecting: ${device?.address}"
                    )
                }
            }
        }
    }

    fun initialize(): Boolean {
        val adapter = bluetoothAdapter ?: run {
            postState("Unsupported: No Bluetooth adapter", null, false, "BluetoothAdapter is null.")
            return false
        }
        if (!adapter.isEnabled) {
            postState("Bluetooth is OFF", null, false, "Bluetooth is disabled.")
            return false
        }
        val ok = adapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)
        if (!ok) {
            postState("Failed to request HID_DEVICE profile", null, false, "getProfileProxy returned false.")
            return false
        }
        postState("Requesting HID_DEVICE profile...", null, false, "Requested HID_DEVICE proxy.")
        return true
    }

    fun registerKeyboard() {
        val proxy = hidDevice ?: run {
            postState("HID proxy unavailable — reopen app", null, false, "Register failed: proxy is null.")
            return
        }
        val sdpSettings = BluetoothHidDeviceAppSdpSettings(
            "MeetDeck Keyboard",
            "MeetDeck Android HID Keyboard",
            "MeetDeck",
            BluetoothHidDevice.SUBCLASS1_KEYBOARD,
            KEYBOARD_REPORT_DESCRIPTOR
        )
        val accepted = proxy.registerApp(sdpSettings, null, null, mainExecutor, hidCallback)
        if (!accepted) {
            isRegistered = false
            postState("Registration rejected by Bluetooth stack", null, false, "registerApp() returned false.")
        } else {
            postState(
                "Registering HID keyboard descriptor...",
                connectedHost?.name ?: connectedHost?.address,
                false,
                "registerApp() accepted; waiting for callback."
            )
        }
    }

    fun unregisterKeyboard() {
        val proxy = hidDevice
        val ok = if (proxy != null) runCatching { proxy.unregisterApp() }.getOrDefault(false) else false
        isRegistered = false
        connectedHost = null
        postState("Unregistered", null, false, "unregisterApp() result=$ok")
    }

    fun sendTestKeyA(): Boolean {
        val proxy = hidDevice ?: return false
        val host = connectedHost ?: return false

        val press = byteArrayOf(0x00, 0x00, 0x04, 0x00, 0x00, 0x00, 0x00, 0x00)
        val release = byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)

        val pressOk = proxy.sendReport(host, KEYBOARD_REPORT_ID, press)
        mainHandler.postDelayed({
            val releaseOk = proxy.sendReport(host, KEYBOARD_REPORT_ID, release)
            postState(
                if (pressOk && releaseOk) "Sent key 'a' to host" else "Key report failed",
                host.name ?: host.address,
                isRegistered && connectedHost != null,
                "Key 'a': press=$pressOk, release=$releaseOk"
            )
        }, 40L)
        return pressOk
    }

    fun release() {
        runCatching {
            if (isRegistered) hidDevice?.unregisterApp()
        }
        hidDevice?.let { proxy ->
            runCatching { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy) }
        }
        hidDevice = null
        connectedHost = null
        isRegistered = false
    }

    private fun postState(
        status: String,
        connectedDeviceName: String?,
        canSendKey: Boolean,
        logEntry: String
    ) {
        mainHandler.post {
            onStateChanged(status, connectedDeviceName, canSendKey, logEntry)
        }
    }

    companion object {
        private const val KEYBOARD_REPORT_ID = 1

        private val KEYBOARD_REPORT_DESCRIPTOR = byteArrayOf(
            0x05, 0x01,             // Usage Page (Generic Desktop)
            0x09, 0x06,             // Usage (Keyboard)
            0xA1.toByte(), 0x01,    // Collection (Application)
            0x85.toByte(), 0x01,    //   Report ID (1)
            0x05, 0x07,             //   Usage Page (Keyboard/Keypad)
            0x19, 0xE0.toByte(),    //   Usage Minimum (Left Control)
            0x29, 0xE7.toByte(),    //   Usage Maximum (Right GUI)
            0x15, 0x00,             //   Logical Minimum (0)
            0x25, 0x01,             //   Logical Maximum (1)
            0x75, 0x01,             //   Report Size (1)
            0x95.toByte(), 0x08,    //   Report Count (8)
            0x81.toByte(), 0x02,    //   Input (Modifier byte)
            0x95.toByte(), 0x01,    //   Report Count (1)
            0x75, 0x08,             //   Report Size (8)
            0x81.toByte(), 0x01,    //   Input (Reserved byte)
            0x95.toByte(), 0x05,    //   Report Count (5)
            0x75, 0x01,             //   Report Size (1)
            0x05, 0x08,             //   Usage Page (LEDs)
            0x19, 0x01,             //   Usage Minimum (Num Lock)
            0x29, 0x05,             //   Usage Maximum (Kana)
            0x91.toByte(), 0x02,    //   Output (LED bits)
            0x95.toByte(), 0x01,    //   Report Count (1)
            0x75, 0x03,             //   Report Size (3)
            0x91.toByte(), 0x01,    //   Output (LED padding)
            0x95.toByte(), 0x06,    //   Report Count (6)
            0x75, 0x08,             //   Report Size (8)
            0x15, 0x00,             //   Logical Minimum (0)
            0x25, 0x65,             //   Logical Maximum (101)
            0x05, 0x07,             //   Usage Page (Keyboard/Keypad)
            0x19, 0x00,             //   Usage Minimum (0)
            0x29, 0x65,             //   Usage Maximum (101)
            0x81.toByte(), 0x00,    //   Input (6 key codes)
            0xC0.toByte()           // End Collection
        )
    }
}
