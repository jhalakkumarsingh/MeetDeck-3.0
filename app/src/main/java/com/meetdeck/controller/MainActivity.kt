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
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.concurrent.Executor
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var hostText: TextView
    private lateinit var pairedDevicesContainer: LinearLayout
    private lateinit var controlsContainer: LinearLayout
    private lateinit var textInput: EditText
    private lateinit var logText: TextView

    private lateinit var hidManager: MeetDeckHidManager
    private val logLines = ArrayDeque<String>()
    private var pendingBluetoothAction: (() -> Unit)? = null

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            appendLog("Bluetooth permissions granted.")
            val action = pendingBluetoothAction
            pendingBluetoothAction = null
            if (action != null) ensureBluetoothEnabledAndRun(action)
        } else {
            pendingBluetoothAction = null
            statusText.text = "Status: Nearby Devices permission denied"
            appendLog("Enable Nearby Devices permission in App Info.")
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
            statusText.text = "Status: Bluetooth required"
        }
    }

    private val discoverableLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_CANCELED) {
            appendLog("Discoverable for ${result.resultCode}s. Pair from Windows now.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()

        hidManager = MeetDeckHidManager(this) { status, connectedDeviceName, isConnected, logEntry ->
            statusText.text = "Status: $status"
            hostText.text = "Connected PC: ${connectedDeviceName ?: "None"}"
            hostText.setTextColor(
                if (isConnected) Color.parseColor("#69F0AE") else Color.parseColor("#90CAF9")
            )
            setControlsEnabled(isConnected)
            appendLog(logEntry)
            refreshPairedDevicesList()
        }

        ensureBluetoothAndRun {
            hidManager.initialize()
            refreshPairedDevicesList()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::hidManager.isInitialized) {
            hidManager.syncConnectedHost()
            refreshPairedDevicesList()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildUi() {
        val scrollRoot = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#121212"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(24))
        }

        val title = TextView(this).apply {
            text = "MeetDeck Controller"
            setTextColor(Color.WHITE)
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
        }
        root.addView(title)

        statusText = TextView(this).apply {
            text = "Status: Starting..."
            setTextColor(Color.parseColor("#E0E0E0"))
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            textSize = 13f
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        root.addView(statusText, marginParams(10))

        hostText = TextView(this).apply {
            text = "Connected PC: None"
            setTextColor(Color.parseColor("#90CAF9"))
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        root.addView(hostText, marginParams(6))

        val pairRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val discoverableBtn = Button(this).apply {
            text = "Make Discoverable"
            isAllCaps = false
            setOnClickListener { ensureBluetoothAndRun { requestDiscoverable() } }
        }
        val refreshBtn = Button(this).apply {
            text = "Refresh / Sync"
            isAllCaps = false
            setOnClickListener {
                ensureBluetoothAndRun {
                    hidManager.ensureRegistered()
                    hidManager.syncConnectedHost()
                    refreshPairedDevicesList()
                }
            }
        }
        pairRow.addView(discoverableBtn, weightParams(1f, rightDp = 6))
        pairRow.addView(refreshBtn, weightParams(1f, leftDp = 6))
        root.addView(pairRow, marginParams(10))

        pairedDevicesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(pairedDevicesContainer, marginParams(6))

        // --- Live Controller Section ---
        controlsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val meetLabel = TextView(this).apply {
            text = "Google Meet Controls (Windows)"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        }
        controlsContainer.addView(meetLabel, marginParams(14))

        val meetRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        meetRow1.addView(
            actionButton("Mic (Ctrl+D)") { hidManager.sendKeyCombo(MOD_CTRL, 0x07) },
            weightParams(1f, rightDp = 4)
        )
        meetRow1.addView(
            actionButton("Cam (Ctrl+E)") { hidManager.sendKeyCombo(MOD_CTRL, 0x08) },
            weightParams(1f, leftDp = 4)
        )
        controlsContainer.addView(meetRow1, marginParams(6))

        val meetRow2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        meetRow2.addView(
            actionButton("Hand (Ctrl+Alt+H)") { hidManager.sendKeyCombo((MOD_CTRL or MOD_ALT), 0x0B) },
            weightParams(1f, rightDp = 4)
        )
        meetRow2.addView(
            actionButton("Chat (Ctrl+Alt+C)") { hidManager.sendKeyCombo((MOD_CTRL or MOD_ALT), 0x06) },
            weightParams(1f, leftDp = 4)
        )
        controlsContainer.addView(meetRow2, marginParams(6))

        val touchpadLabel = TextView(this).apply {
            text = "Touchpad (Drag to Move, Tap to Click)"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        }
        controlsContainer.addView(touchpadLabel, marginParams(14))

        var lastX = 0f
        var lastY = 0f
        var downTime = 0L
        var moved = false

        val touchpad = TextView(this).apply {
            text = "Slide finger here to move laptop mouse"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#9E9E9E"))
            setBackgroundColor(Color.parseColor("#242424"))
            textSize = 14f
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        lastX = event.x
                        lastY = event.y
                        downTime = System.currentTimeMillis()
                        moved = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = ((event.x - lastX) * 1.4f).roundToInt()
                        val dy = ((event.y - lastY) * 1.4f).roundToInt()
                        if (abs(dx) >= 1 || abs(dy) >= 1) {
                            moved = true
                            hidManager.sendMouseMove(dx, dy)
                            lastX = event.x
                            lastY = event.y
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        if (!moved && (System.currentTimeMillis() - downTime) < 250L) {
                            hidManager.sendMouseClick(left = true)
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }
                true
            }
        }
        val padParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(170)
        ).apply { topMargin = dp(6) }
        controlsContainer.addView(touchpad, padParams)

        val mouseRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        mouseRow.addView(actionButton("Left Click") { hidManager.sendMouseClick(left = true) }, weightParams(1f, rightDp = 3))
        mouseRow.addView(actionButton("Right Click") { hidManager.sendMouseClick(left = false) }, weightParams(1f, leftDp = 3, rightDp = 3))
        mouseRow.addView(actionButton("Scroll Up") { hidManager.sendScroll(3) }, weightParams(1f, leftDp = 3, rightDp = 3))
        mouseRow.addView(actionButton("Scroll Dn") { hidManager.sendScroll(-3) }, weightParams(1f, leftDp = 3))
        controlsContainer.addView(mouseRow, marginParams(6))

        val typeLabel = TextView(this).apply {
            text = "Type Text to Laptop"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        }
        controlsContainer.addView(typeLabel, marginParams(14))

        val typeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        textInput = EditText(this).apply {
            hint = "Type message..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#888888"))
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        val sendTextBtn = actionButton("Send") {
            val txt = textInput.text.toString()
            if (txt.isNotEmpty()) {
                hidManager.sendText(txt)
                textInput.setText("")
            }
        }
        typeRow.addView(textInput, weightParams(2.5f, rightDp = 6))
        typeRow.addView(sendTextBtn, weightParams(1f))
        controlsContainer.addView(typeRow, marginParams(6))

        val keyRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        keyRow.addView(actionButton("Enter") { hidManager.sendKeyCombo(0, 0x28) }, weightParams(1f, rightDp = 4))
        keyRow.addView(actionButton("Backspace") { hidManager.sendKeyCombo(0, 0x2A) }, weightParams(1f, leftDp = 4, rightDp = 4))
        keyRow.addView(actionButton("Esc") { hidManager.sendKeyCombo(0, 0x29) }, weightParams(1f, leftDp = 4))
        controlsContainer.addView(keyRow, marginParams(6))

        root.addView(controlsContainer)
        setControlsEnabled(false)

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

    private fun actionButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 12f
            setOnClickListener { onClick() }
        }
    }

    private fun setControlsEnabled(enabled: Boolean) {
        controlsContainer.alpha = if (enabled) 1.0f else 0.45f
    }

    @SuppressLint("MissingPermission")
    private fun refreshPairedDevicesList() {
        pairedDevicesContainer.removeAllViews()
        val devices = hidManager.getPairedDevices()
        if (devices.isEmpty()) {
            val emptyView = TextView(this).apply {
                text = "No paired laptops yet. Tap Make Discoverable and pair on Windows."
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
        ).apply { topMargin = dp(topDp) }
    }

    private fun weightParams(weight: Float, leftDp: Int = 0, rightDp: Int = 0): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight).apply {
            leftMargin = dp(leftDp)
            rightMargin = dp(rightDp)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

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
            statusText.text = "Status: Bluetooth unsupported"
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
        if (logLines.size >= 18) logLines.removeFirst()
        logLines.addLast(line)
        logText.text = "Logs:\n" + logLines.joinToString("\n")
    }

    override fun onDestroy() {
        hidManager.release()
        super.onDestroy()
    }

    companion object {
        private const val MOD_CTRL = 0x01
        private const val MOD_ALT = 0x04
    }
}

@SuppressLint("MissingPermission")
class MeetDeckHidManager(
    private val context: Context,
    private val onStateChanged: (status: String, connectedDeviceName: String?, isConnected: Boolean, logEntry: String) -> Unit
) {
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

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = proxy as BluetoothHidDevice
                postState("HID service ready — registering...", null, false, "HID_DEVICE proxy connected.")
                registerFresh()
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                isRegistered = false
                connectedHost = null
                hidDevice = null
                postState("HID service disconnected", null, false, "HID_DEVICE proxy disconnected.")
            }
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            isRegistered = registered
            if (!registered) {
                connectedHost = null
                postState("HID not registered — close other remote apps & tap Refresh", null, false, "onAppStatusChanged: registered=false")
                return
            }

            syncConnectedHostInternal()
            val pending = pendingConnectDevice
            if (connectedHost == null && pending != null) {
                pendingConnectDevice = null
                val ok = hidDevice?.connect(pending) == true
                postState(
                    if (ok) "Connecting to ${pending.name ?: pending.address}..." else "Registered — tap your laptop below",
                    null,
                    false,
                    "Auto-connect(${pending.name ?: pending.address})=$ok"
                )
                return
            }

            postState(
                if (connectedHost != null) "Connected — Ready!" else "Registered — tap your laptop below",
                connectedHost?.name ?: connectedHost?.address,
                connectedHost != null,
                "Registered OK. Host=${connectedHost?.name ?: "None"}"
            )
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedHost = device
                    postState(
                        "Connected — Ready!",
                        device?.name ?: device?.address,
                        true,
                        "CONNECTED to ${device?.name ?: device?.address}"
                    )
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedHost?.address == device?.address) connectedHost = null
                    postState(
                        if (isRegistered) "Disconnected — tap your laptop to reconnect" else "Unregistered",
                        connectedHost?.name ?: connectedHost?.address,
                        connectedHost != null,
                        "Disconnected from ${device?.name ?: device?.address}"
                    )
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    postState("Connecting to ${device?.name ?: "PC"}...", device?.name, false, "Connecting...")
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
            postState("Host unplugged — re-pair if needed", null, false, "Virtual cable unplug from ${device?.address}")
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
            // Clear any stale registration and retry once
            runCatching { proxy.unregisterApp() }
            val retryOk = proxy.registerApp(sdp, null, null, mainExecutor, hidCallback)
            if (!retryOk) {
                isRegistered = false
                postState(
                    "HID slot busy — force-stop other remote apps",
                    null,
                    false,
                    "registerApp failed twice (another app holds HID)."
                )
            }
        }
    }

    fun syncConnectedHost() {
        val prev = connectedHost?.address
        syncConnectedHostInternal()
        val now = connectedHost?.address
        if (now != null && now != prev) {
            postState(
                "Connected — Ready!",
                connectedHost?.name ?: connectedHost?.address,
                true,
                "Synced active host: ${connectedHost?.name ?: now}"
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
            postState("HID starting... tap again in 2s", null, false, "Proxy null on connect.")
            initialize()
            return
        }
        if (!isRegistered) {
            pendingConnectDevice = device
            registerFresh()
            postState("Registering then connecting...", null, false, "Queued connect for ${device.name ?: device.address}")
            return
        }
        if (proxy.getConnectionState(device) == BluetoothProfile.STATE_CONNECTED) {
            connectedHost = device
            postState("Connected — Ready!", device.name ?: device.address, true, "Already connected to ${device.name}")
            return
        }
        val started = proxy.connect(device)
        postState(
            if (started) "Connecting to ${device.name ?: device.address}..." else "Windows rejected HID — remove phone in Windows & re-pair",
            connectedHost?.name ?: connectedHost?.address,
            connectedHost != null,
            "connect(${device.name ?: device.address})=$started"
        )
    }

    fun sendKeyCombo(modifier: Int, hidCode: Int) {
        val proxy = hidDevice ?: return
        val host = connectedHost ?: return
        val press = byteArrayOf(modifier.toByte(), 0x00, hidCode.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00)
        val release = byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)
        press.copyInto(lastKeyboardReport)
        proxy.sendReport(host, KEYBOARD_REPORT_ID, press)
        mainHandler.postDelayed({
            release.copyInto(lastKeyboardReport)
            proxy.sendReport(host, KEYBOARD_REPORT_ID, release)
        }, 35L)
    }

    fun sendText(text: String) {
        var delayMs = 0L
        for (ch in text) {
            val pair = charToHid(ch) ?: continue
            val mod = pair.first
            val code = pair.second
            mainHandler.postDelayed({ sendKeyCombo(mod, code) }, delayMs)
            delayMs += 55L
        }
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
        }, 35L)
    }

    fun sendScroll(amount: Int) {
        val proxy = hidDevice ?: return
        val host = connectedHost ?: return
        val report = byteArrayOf(0x00, 0x00, 0x00, amount.coerceIn(-127, 127).toByte())
        report.copyInto(lastMouseReport)
        proxy.sendReport(host, MOUSE_REPORT_ID, report)
    }

    fun release() {
        runCatching { if (isRegistered) hidDevice?.unregisterApp() }
        hidDevice?.let { proxy ->
            runCatching { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy) }
        }
        hidDevice = null
        connectedHost = null
        isRegistered = false
    }

    private fun charToHid(c: Char): Pair<Int, Int>? {
        val shift = 0x02
        return when (c) {
            in 'a'..'z' -> 0 to (0x04 + (c - 'a'))
            in 'A'..'Z' -> shift to (0x04 + (c - 'A'))
            in '1'..'9' -> 0 to (0x1E + (c - '1'))
            '0' -> 0 to 0x27
            ' ' -> 0 to 0x2C
            '\n' -> 0 to 0x28
            '.' -> 0 to 0x37
            ',' -> 0 to 0x36
            '?' -> shift to 0x38
            '/' -> 0 to 0x38
            '!' -> shift to 0x1E
            '@' -> shift to 0x1F
            '-' -> 0 to 0x2D
            '_' -> shift to 0x2D
            ':' -> shift to 0x33
            ';' -> 0 to 0x33
            '\'' -> 0 to 0x34
            '"' -> shift to 0x34
            '(' -> shift to 0x26
            ')' -> shift to 0x27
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
