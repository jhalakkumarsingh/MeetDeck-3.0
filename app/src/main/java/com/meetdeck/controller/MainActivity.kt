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
    private lateinit var pairedDevicesContainer: LinearLayout
    private lateinit var testKeyButton: Button
    private lateinit var testMouseButton: Button
    private lateinit var logText: TextView

    private lateinit var hidManager: UniversalHidManager
    private val logLines = ArrayDeque<String>()
    private var pendingBluetoothAction: (() -> Unit)? = null

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            appendLog("Bluetooth permissions granted.")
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

    private val discoverableLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_CANCELED) {
            appendLog("Phone is now discoverable for ${result.resultCode}s.")
        } else {
            appendLog("Discoverable request canceled.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()

        hidManager = UniversalHidManager(this) { status, connectedDeviceName, canSendInput, logEntry ->
            statusText.text = "Status: $status"
            hostText.text = "Connected PC: ${connectedDeviceName ?: "None"}"
            testKeyButton.isEnabled = canSendInput
            testMouseButton.isEnabled = canSendInput
            appendLog(logEntry)
            refreshPairedDevicesList()
        }

        ensureBluetoothAndRun {
            hidManager.initialize()
            refreshPairedDevicesList()
        }
    }

    private fun buildUi() {
        val scrollRoot = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#121212"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(24))
        }

        val title = TextView(this).apply {
            text = "MeetDeck — Universal HID Test"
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
        root.addView(statusText, marginParams(12))

        hostText = TextView(this).apply {
            text = "Connected PC: None"
            setTextColor(Color.parseColor("#90CAF9"))
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            textSize = 14f
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        root.addView(hostText, marginParams(8))

        val registerButton = Button(this).apply {
            text = "1. Register Keyboard + Mouse HID"
            isAllCaps = false
            setOnClickListener {
                ensureBluetoothAndRun { hidManager.registerComboHid() }
            }
        }
        root.addView(registerButton, marginParams(14))

        val discoverableButton = Button(this).apply {
            text = "2. Make Phone Discoverable (for Pairing)"
            isAllCaps = false
            setOnClickListener {
                ensureBluetoothAndRun { requestDiscoverable() }
            }
        }
        root.addView(discoverableButton, marginParams(8))

        val pairedHeader = TextView(this).apply {
            text = "3. Tap Your Paired Laptop to Connect:"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        }
        root.addView(pairedHeader, marginParams(16))

        pairedDevicesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(pairedDevicesContainer, marginParams(6))

        val refreshButton = Button(this).apply {
            text = "Refresh Paired Devices"
            isAllCaps = false
            setOnClickListener {
                ensureBluetoothAndRun { refreshPairedDevicesList() }
            }
        }
        root.addView(refreshButton, marginParams(6))

        testKeyButton = Button(this).apply {
            text = "Test Key: Type 'a' in Notepad"
            isAllCaps = false
            isEnabled = false
            setOnClickListener {
                hidManager.sendTestKeyA()
            }
        }
        root.addView(testKeyButton, marginParams(16))

        testMouseButton = Button(this).apply {
            text = "Test Mouse: Move Cursor Right"
            isAllCaps = false
            isEnabled = false
            setOnClickListener {
                hidManager.sendTestMouseMove()
            }
        }
        root.addView(testMouseButton, marginParams(8))

        val disconnectButton = Button(this).apply {
            text = "Disconnect / Unregister"
            isAllCaps = false
            setOnClickListener {
                hidManager.unregisterHid()
            }
        }
        root.addView(disconnectButton, marginParams(8))

        logText = TextView(this).apply {
            text = "Logs:\n"
            setTextColor(Color.parseColor("#A5D6A7"))
            setBackgroundColor(Color.parseColor("#0A0A0A"))
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        root.addView(logText, marginParams(14))

        scrollRoot.addView(
            root,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        setContentView(scrollRoot)
    }

    @SuppressLint("MissingPermission")
    private fun refreshPairedDevicesList() {
        pairedDevicesContainer.removeAllViews()
        val devices = hidManager.getPairedDevices()
        if (devices.isEmpty()) {
            val emptyView = TextView(this).apply {
                text = "No paired devices found. Pair with your laptop first."
                setTextColor(Color.parseColor("#BDBDBD"))
                textSize = 13f
                setPadding(dp(4), dp(6), dp(4), dp(6))
            }
            pairedDevicesContainer.addView(emptyView)
            return
        }

        devices.forEach { device ->
            val label = device.name ?: device.address
            val btn = Button(this).apply {
                text = "Connect to $label"
                isAllCaps = false
                setOnClickListener {
                    ensureBluetoothAndRun { hidManager.connectToHost(device) }
                }
            }
            pairedDevicesContainer.addView(btn, marginParams(4))
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestDiscoverable() {
        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
            putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
        }
        discoverableLauncher.launch(intent)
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
        if (logLines.size >= 25) {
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
class UniversalHidManager(
    private val context: Context,
    private val onStateChanged: (status: String, connectedDeviceName: String?, canSendInput: Boolean, logEntry: String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val mainExecutor = Executor { command -> mainHandler.post(command) }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private var hidDevice: BluetoothHidDevice? = null
    private var isRegistered = false
    private var connectedHost: BluetoothDevice? = null

    private val lastKeyboardReport = ByteArray(8)
    private val lastMouseReport = ByteArray(4)

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = proxy as BluetoothHidDevice
                postState(
                    status = "HID ready — auto-registering...",
                    connectedDeviceName = connectedHost?.name ?: connectedHost?.address,
                    canSendInput = false,
                    logEntry = "HID_DEVICE proxy connected."
                )
                registerComboHid()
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
                    canSendInput = false,
                    logEntry = "HID_DEVICE proxy disconnected."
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
                val state = hidDevice?.getConnectionState(pluggedDevice)
                if (state == BluetoothProfile.STATE_CONNECTED) {
                    connectedHost = pluggedDevice
                }
            }
            val hostLabel = connectedHost?.name ?: connectedHost?.address
            postState(
                status = if (registered) {
                    if (connectedHost != null) "Connected — Ready to Send Input"
                    else "Registered — Tap Your Laptop Below to Connect"
                } else {
                    "Unregistered / Registration Failed"
                },
                connectedDeviceName = hostLabel,
                canSendInput = isRegistered && connectedHost != null,
                logEntry = "onAppStatusChanged: registered=$registered, plugged=${pluggedDevice?.name ?: pluggedDevice?.address}"
            )
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedHost = device
                    postState(
                        status = "Connected — Ready to Send Input",
                        connectedDeviceName = device?.name ?: device?.address,
                        canSendInput = isRegistered,
                        logEntry = "CONNECTED to ${device?.name ?: device?.address}"
                    )
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedHost?.address == device?.address) {
                        connectedHost = null
                    }
                    postState(
                        status = if (isRegistered) "Registered — Disconnected" else "Unregistered",
                        connectedDeviceName = connectedHost?.name ?: connectedHost?.address,
                        canSendInput = false,
                        logEntry = "Disconnected from ${device?.name ?: device?.address}"
                    )
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    postState(
                        status = "Connecting to ${device?.name ?: "PC"}...",
                        connectedDeviceName = device?.name ?: device?.address,
                        canSendInput = false,
                        logEntry = "Connecting to ${device?.name ?: device?.address}..."
                    )
                }
                BluetoothProfile.STATE_DISCONNECTING -> {
                    postState(
                        status = "Disconnecting...",
                        connectedDeviceName = device?.name ?: device?.address,
                        canSendInput = false,
                        logEntry = "Disconnecting from ${device?.address}"
                    )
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
            postState(
                status = if (connectedHost != null) "Connected — Handshake OK" else "Registered",
                connectedDeviceName = connectedHost?.name ?: connectedHost?.address,
                canSendInput = isRegistered && connectedHost != null,
                logEntry = "Handled GET_REPORT id=$id"
            )
        }

        override fun onSetReport(device: BluetoothDevice?, type: Byte, id: Byte, data: ByteArray?) {
            val proxy = hidDevice ?: return
            val host = device ?: return
            proxy.reportError(host, BluetoothHidDevice.ERROR_RSP_SUCCESS)
            postState(
                status = if (connectedHost != null) "Connected — Ready to Send Input" else "Registered",
                connectedDeviceName = connectedHost?.name ?: connectedHost?.address,
                canSendInput = isRegistered && connectedHost != null,
                logEntry = "Handled SET_REPORT id=$id"
            )
        }

        override fun onSetProtocol(device: BluetoothDevice?, protocol: Byte) {
            postState(
                status = if (connectedHost != null) "Connected — Protocol Set" else "Registered",
                connectedDeviceName = connectedHost?.name ?: connectedHost?.address,
                canSendInput = isRegistered && connectedHost != null,
                logEntry = "Host set protocol=$protocol"
            )
        }
    }

    fun initialize(): Boolean {
        val adapter = bluetoothAdapter ?: run {
            postState("Unsupported: No Bluetooth adapter", null, false, "BluetoothAdapter is null.")
            return false
        }
        if (!adapter.isEnabled) {
            postState("Bluetooth is OFF", null, false, "Bluetooth disabled.")
            return false
        }
        val ok = adapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)
        if (!ok) {
            postState("HID_DEVICE profile unavailable", null, false, "getProfileProxy returned false.")
            return false
        }
        postState("Starting HID service...", null, false, "Requested HID_DEVICE proxy.")
        return true
    }

    fun getPairedDevices(): List<BluetoothDevice> {
        return runCatching {
            bluetoothAdapter?.bondedDevices?.toList().orEmpty()
        }.getOrDefault(emptyList())
    }

    fun registerComboHid() {
        val proxy = hidDevice ?: run {
            postState("HID proxy unavailable — reopen app", null, false, "Register failed: proxy null.")
            return
        }
        val sdpSettings = BluetoothHidDeviceAppSdpSettings(
            "MeetDeck Controller",
            "MeetDeck Bluetooth Keyboard & Mouse",
            "MeetDeck",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            COMBO_REPORT_DESCRIPTOR
        )
        val accepted = proxy.registerApp(sdpSettings, null, null, mainExecutor, hidCallback)
        if (!accepted) {
            isRegistered = false
            postState("Registration rejected — tap Disconnect and retry", null, false, "registerApp() returned false.")
        } else {
            postState(
                "Registering Keyboard + Mouse HID...",
                connectedHost?.name ?: connectedHost?.address,
                false,
                "registerApp() accepted."
            )
        }
    }

    fun connectToHost(device: BluetoothDevice) {
        val proxy = hidDevice ?: run {
            postState("HID not ready", null, false, "connect failed: proxy null.")
            return
        }
        if (!isRegistered) {
            postState("Tap Register first", null, false, "connect failed: not registered.")
            return
        }
        val started = proxy.connect(device)
        postState(
            status = if (started) "Connecting to ${device.name ?: device.address}..." else "Connect rejected — re-pair on Windows",
            connectedDeviceName = connectedHost?.name ?: connectedHost?.address,
            canSendInput = isRegistered && connectedHost != null,
            logEntry = "connect(${device.name ?: device.address}) returned $started"
        )
    }

    fun unregisterHid() {
        val proxy = hidDevice
        connectedHost?.let { host ->
            runCatching { proxy?.disconnect(host) }
        }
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

        press.copyInto(lastKeyboardReport)
        val pressOk = proxy.sendReport(host, KEYBOARD_REPORT_ID, press)
        mainHandler.postDelayed({
            release.copyInto(lastKeyboardReport)
            val releaseOk = proxy.sendReport(host, KEYBOARD_REPORT_ID, release)
            postState(
                if (pressOk && releaseOk) "Sent key 'a'" else "Key send failed",
                host.name ?: host.address,
                isRegistered && connectedHost != null,
                "Key 'a': press=$pressOk, release=$releaseOk"
            )
        }, 40L)
        return pressOk
    }

    fun sendTestMouseMove(): Boolean {
        val proxy = hidDevice ?: return false
        val host = connectedHost ?: return false

        // [buttons=0, dx=+40, dy=0, wheel=0]
        val moveReport = byteArrayOf(0x00, 40, 0x00, 0x00)
        moveReport.copyInto(lastMouseReport)
        val ok = proxy.sendReport(host, MOUSE_REPORT_ID, moveReport)
        postState(
            if (ok) "Moved mouse cursor right" else "Mouse send failed",
            host.name ?: host.address,
            isRegistered && connectedHost != null,
            "Mouse move +40px: ok=$ok"
        )
        return ok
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
        canSendInput: Boolean,
        logEntry: String
    ) {
        mainHandler.post {
            onStateChanged(status, connectedDeviceName, canSendInput, logEntry)
        }
    }

    companion object {
        private const val KEYBOARD_REPORT_ID = 1
        private const val MOUSE_REPORT_ID = 2

        // Combined USB HID Descriptor: Report ID 1 = Keyboard, Report ID 2 = Mouse
        private val COMBO_REPORT_DESCRIPTOR = byteArrayOf(
            // --- Keyboard (Report ID 1) ---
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
            0xC0.toByte(),          // End Collection

            // --- Mouse (Report ID 2) ---
            0x05, 0x01,             // Usage Page (Generic Desktop)
            0x09, 0x02,             // Usage (Mouse)
            0xA1.toByte(), 0x01,    // Collection (Application)
            0x85.toByte(), 0x02,    //   Report ID (2)
            0x09, 0x01,             //   Usage (Pointer)
            0xA1.toByte(), 0x00,    //   Collection (Physical)
            0x05, 0x09,             //     Usage Page (Button)
            0x19, 0x01,             //     Usage Minimum (Button 1)
            0x29, 0x03,             //     Usage Maximum (Button 3)
            0x15, 0x00,             //     Logical Minimum (0)
            0x25, 0x01,             //     Logical Maximum (1)
            0x95.toByte(), 0x03,    //     Report Count (3)
            0x75, 0x01,             //     Report Size (1)
            0x81.toByte(), 0x02,    //     Input (3 Button bits)
            0x95.toByte(), 0x01,    //     Report Count (1)
            0x75, 0x05,             //     Report Size (5)
            0x81.toByte(), 0x01,    //     Input (5 Padding bits)
            0x05, 0x01,             //     Usage Page (Generic Desktop)
            0x09, 0x30,             //     Usage (X)
            0x09, 0x31,             //     Usage (Y)
            0x09, 0x38,             //     Usage (Wheel)
            0x15, 0x81.toByte(),    //     Logical Minimum (-127)
            0x25, 0x7F,             //     Logical Maximum (127)
            0x75, 0x08,             //     Report Size (8)
            0x95.toByte(), 0x03,    //     Report Count (3)
            0x81.toByte(), 0x06,    //     Input (Data, Var, Rel)
            0xC0.toByte(),          //   End Collection
            0xC0.toByte()           // End Collection
        )
    }
}
