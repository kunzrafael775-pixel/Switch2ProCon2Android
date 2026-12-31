package de.switch2procon2android

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity(), InputManager.InputDeviceListener {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val foundDevices = linkedMapOf<String, BluetoothDevice>()
    private var receiverRegistered = false
    private var scanButton: Button? = null
    private var scanStatus: TextView? = null
    private var deviceList: LinearLayout? = null
    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        getSystemService(BluetoothManager::class.java)?.adapter
    }
    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device = intent.bluetoothDevice() ?: return
                    if (!isProController(device)) return
                    val address = deviceAddress(device) ?: return
                    foundDevices[address] = device
                    scanStatus?.text = "Pro Controller gefunden. Tippe darauf, um ihn zu koppeln."
                    showFoundDevices()
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    scanStatus?.text = if (foundDevices.isEmpty()) {
                        "Kein „Pro Controller“ gefunden. Prüfe den SYNC-Modus und versuche es erneut."
                    } else {
                        "Suche beendet. Tippe auf einen Controller, um ihn zu koppeln."
                    }
                    scanButton?.isEnabled = true
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val device = intent.bluetoothDevice() ?: return
                    when (device.bondState) {
                        BluetoothDevice.BOND_BONDED -> {
                            scanStatus?.text = "Gekoppelt: ${deviceName(device)}"
                            refreshControllers()
                        }
                        BluetoothDevice.BOND_BONDING -> {
                            scanStatus?.text = "Kopplung läuft … Bestätige eine Android-Abfrage, falls sie erscheint."
                        }
                        BluetoothDevice.BOND_NONE -> {
                            scanStatus?.text = "Kopplung beendet oder fehlgeschlagen. Tippe auf das Gerät, um es erneut zu versuchen."
                        }
                    }
                }
            }
        }
    }

    private lateinit var inputManager: InputManager
    private lateinit var connectionText: TextView
    private lateinit var controllerText: TextView
    private lateinit var inputText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        inputManager = getSystemService(Context.INPUT_SERVICE) as InputManager
        window.statusBarColor = color(0xFFF4F6FA)
        window.navigationBarColor = color(0xFFF4F6FA)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setContentView(createContent())
    }

    override fun onResume() {
        super.onResume()
        inputManager.registerInputDeviceListener(this, mainHandler)
        refreshControllers()
    }

    override fun onPause() {
        stopDiscovery()
        inputManager.unregisterInputDeviceListener(this)
        super.onPause()
    }

    override fun onInputDeviceAdded(deviceId: Int) = refreshControllers()
    override fun onInputDeviceRemoved(deviceId: Int) = refreshControllers()
    override fun onInputDeviceChanged(deviceId: Int) = refreshControllers()

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (isControllerSource(event.source)) {
            val lx = event.getAxisValue(MotionEvent.AXIS_X)
            val ly = event.getAxisValue(MotionEvent.AXIS_Y)
            val rx = event.getAxisValue(MotionEvent.AXIS_Z)
            val ry = event.getAxisValue(MotionEvent.AXIS_RZ)
            inputText.text = getString(
                R.string.stick_values,
                formatAxis(lx),
                formatAxis(ly),
                formatAxis(rx),
                formatAxis(ry),
            )
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (isControllerSource(event.source) || event.isFromSource(InputDevice.SOURCE_DPAD)) {
            inputText.text = getString(
                R.string.button_pressed,
                KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_").replace('_', ' '),
            )
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun createContent(): View {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(color(0xFFF4F6FA))
            isFillViewport = true
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(28), dp(24), dp(32))
        }
        scroll.addView(content)

        content.addView(label("CONTROLLER SETUP", 12, 0xFF526078, bold = true))
        content.addView(label("Dein Controller.\nDein Android.", 30, 0xFF14213D, bold = true, top = 8))
        content.addView(label(
            "Verbinde deinen Nintendo Switch 2 Pro Controller und teste direkt, ob Eingaben ankommen.",
            16,
            0xFF526078,
            top = 10,
            bottom = 20,
        ))

        val statusCard = card()
        connectionText = label("Suche nach verbundenen Controllern …", 16, 0xFF14213D, bold = true)
        controllerText = label("Controller werden hier angezeigt.", 14, 0xFF526078, top = 8)
        statusCard.addView(connectionText)
        statusCard.addView(controllerText)
        content.addView(statusCard, margins(bottom = 14))

        val pairButton = Button(this).apply {
            text = "Bluetooth-Controller suchen"
            isAllCaps = false
            textSize = 16f
            setTextColor(color(0xFFFFFFFF))
            backgroundTintList = android.content.res.ColorStateList.valueOf(color(0xFF3157D5))
            setOnClickListener { requestScanPermissions() }
        }
        scanButton = pairButton
        content.addView(pairButton, margins(bottom = 24))

        val scanCard = card()
        scanStatus = label("Tippe auf „Bluetooth-Controller suchen“, um Geräte in der Nähe zu finden.", 14, 0xFF526078)
        deviceList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scanCard.addView(scanStatus)
        scanCard.addView(deviceList)
        content.addView(scanCard, margins(bottom = 24))

        content.addView(label("So verbindest du ihn", 20, 0xFF14213D, bold = true, bottom = 12))
        val stepsCard = card()
        stepsCard.addView(label("1   Halte die SYNC-Taste, bis die Controller-LEDs laufen.", 15, 0xFF25324B))
        stepsCard.addView(label("2   Tippe oben auf „Bluetooth-Controller suchen“.", 15, 0xFF25324B, top = 12))
        stepsCard.addView(label("3   Tippe in der Trefferliste auf den Controller, um ihn zu koppeln.", 15, 0xFF25324B, top = 12))
        stepsCard.addView(label("Android fragt beim ersten Suchen nach Bluetooth-Zugriff.", 13, 0xFF66748A, top = 14))
        content.addView(stepsCard, margins(bottom = 24))

        content.addView(label("Eingaben testen", 20, 0xFF14213D, bold = true, bottom = 12))
        val inputCard = card()
        inputText = label("Drücke eine Taste oder bewege einen Stick.", 15, 0xFF25324B)
        inputCard.addView(inputText)
        content.addView(inputCard)

        return scroll
    }

    private fun requestScanPermissions() {
        val requiredPermissions = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        val missingPermissions = requiredPermissions.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missingPermissions.isNotEmpty()) {
            requestPermissions(missingPermissions.toTypedArray(), REQUEST_BLUETOOTH_PERMISSIONS)
        } else {
            startDiscovery()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_BLUETOOTH_PERMISSIONS) return
        if (hasBluetoothPermissions()) {
            startDiscovery()
        } else {
            scanStatus?.text = "Bluetooth-Berechtigung fehlt. Erlaube den Zugriff, damit die App suchen kann."
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_ENABLE_BLUETOOTH) return
        if (resultCode == RESULT_OK) {
            startDiscovery()
        } else {
            scanStatus?.text = "Bluetooth muss eingeschaltet sein, um Controller zu suchen."
            scanButton?.isEnabled = true
        }
    }

    private fun startDiscovery() {
        if (!hasBluetoothPermissions()) {
            requestScanPermissions()
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null) {
            scanStatus?.text = "Dieses Gerät verfügt nicht über Bluetooth."
            scanButton?.isEnabled = true
            return
        }
        if (!adapter.isEnabled) {
            scanStatus?.text = "Bitte Bluetooth einschalten, um die Suche zu starten."
            scanButton?.isEnabled = false
            startActivityForResult(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), REQUEST_ENABLE_BLUETOOTH)
            return
        }

        stopDiscovery()
        foundDevices.clear()
        showFoundDevices()
        scanStatus?.text = "Suche läuft … Halte die SYNC-Taste am Controller gedrückt."
        scanButton?.isEnabled = false
        registerBluetoothReceiver()
        try {
            if (!adapter.startDiscovery()) {
                scanStatus?.text = "Bluetooth-Suche konnte nicht starten. Schalte Bluetooth aus und wieder ein."
                scanButton?.isEnabled = true
                unregisterBluetoothReceiver()
            }
        } catch (exception: SecurityException) {
            scanStatus?.text = "Android hat den Bluetooth-Zugriff verweigert. Erlaube die Berechtigung und versuche es erneut."
            scanButton?.isEnabled = true
            unregisterBluetoothReceiver()
        }
    }

    private fun registerBluetoothReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(bluetoothReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(bluetoothReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun unregisterBluetoothReceiver() {
        if (!receiverRegistered) return
        unregisterReceiver(bluetoothReceiver)
        receiverRegistered = false
    }

    private fun stopDiscovery() {
        try {
            if (hasBluetoothPermissions()) bluetoothAdapter?.cancelDiscovery()
        } catch (exception: SecurityException) {
            scanStatus?.text = "Android hat den Bluetooth-Zugriff widerrufen."
        } finally {
            unregisterBluetoothReceiver()
        }
    }

    private fun hasBluetoothPermissions(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun showFoundDevices() {
        val list = deviceList ?: return
        list.removeAllViews()
        foundDevices.values.forEach { device ->
            val button = Button(this).apply {
                text = deviceName(device)
                isAllCaps = false
                setOnClickListener { pairDevice(device) }
            }
            list.addView(button)
        }
    }

    private fun pairDevice(device: BluetoothDevice) {
        if (!hasBluetoothPermissions()) {
            requestScanPermissions()
            return
        }
        try {
            bluetoothAdapter?.cancelDiscovery()
            scanStatus?.text = if (device.createBond()) {
                "Kopplung mit ${deviceName(device)} gestartet … Bestätige eine Android-Abfrage, falls sie erscheint."
            } else {
                "Android konnte die Kopplung nicht starten. Tippe erneut auf das Gerät."
            }
        } catch (exception: SecurityException) {
            scanStatus?.text = "Android hat die Kopplung verweigert. Erlaube Bluetooth-Zugriff und versuche es erneut."
        }
    }

    private fun deviceName(device: BluetoothDevice): String = try {
        device.name?.takeIf { it.isNotBlank() } ?: device.address
    } catch (exception: SecurityException) {
        "Bluetooth-Gerät"
    }

    private fun deviceAddress(device: BluetoothDevice): String? = try {
        device.address
    } catch (exception: SecurityException) {
        null
    }

    private fun isProController(device: BluetoothDevice): Boolean = try {
        device.name?.contains("Pro Controller", ignoreCase = true) == true
    } catch (exception: SecurityException) {
        false
    }

    private fun Intent.bluetoothDevice(): BluetoothDevice? =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

    private fun refreshControllers() {
        val controllers = inputManager.inputDeviceIds
            .toList()
            .mapNotNull { InputDevice.getDevice(it) }
            .filter { isControllerSource(it.sources) }
        if (controllers.isEmpty()) {
            connectionText.text = "Noch kein Controller verbunden"
            controllerText.text = "Starte die Bluetooth-Suche in der App, um ihn zu koppeln."
        } else {
            connectionText.text = if (controllers.size == 1) {
                "Controller verbunden"
            } else {
                "${controllers.size} Controller verbunden"
            }
            controllerText.text = controllers.joinToString(separator = "\n") { it.name }
        }
    }

    private fun isControllerSource(sources: Int): Boolean =
        (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK

    private fun formatAxis(value: Float): String = String.format(Locale.US, "%.2f", value)

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(18), dp(18), dp(18))
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(color(0xFFFFFFFF))
            cornerRadius = dp(18).toFloat()
        }
    }

    private fun label(
        text: String,
        size: Int,
        textColor: Long,
        bold: Boolean = false,
        top: Int = 0,
        bottom: Int = 0,
    ) = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(color(textColor))
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        if (top != 0 || bottom != 0) {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(top)
                bottomMargin = dp(bottom)
            }
        }
    }

    private fun margins(bottom: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply {
        bottomMargin = dp(bottom)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun color(value: Long): Int = value.toInt()

    companion object {
        private const val REQUEST_BLUETOOTH_PERMISSIONS = 1001
        private const val REQUEST_ENABLE_BLUETOOTH = 1002
    }
}
