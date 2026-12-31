package de.switch2procon2android

import android.app.Activity
import android.content.Context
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
            text = "Bluetooth-Einstellungen öffnen"
            isAllCaps = false
            textSize = 16f
            setTextColor(color(0xFFFFFFFF))
            backgroundTintList = android.content.res.ColorStateList.valueOf(color(0xFF3157D5))
            setOnClickListener {
                startActivity(android.content.Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
            }
        }
        content.addView(pairButton, margins(bottom = 24))

        content.addView(label("So verbindest du ihn", 20, 0xFF14213D, bold = true, bottom = 12))
        val stepsCard = card()
        stepsCard.addView(label("1   Öffne die Bluetooth-Einstellungen.", 15, 0xFF25324B))
        stepsCard.addView(label("2   Halte die SYNC-Taste am Controller gedrückt, bis die LEDs laufen.", 15, 0xFF25324B, top = 12))
        stepsCard.addView(label("3   Wähle den Controller in der Geräteliste aus.", 15, 0xFF25324B, top = 12))
        stepsCard.addView(label("Kopplung und Bluetooth-Berechtigungen verwaltet Android.", 13, 0xFF66748A, top = 14))
        content.addView(stepsCard, margins(bottom = 24))

        content.addView(label("Eingaben testen", 20, 0xFF14213D, bold = true, bottom = 12))
        val inputCard = card()
        inputText = label("Drücke eine Taste oder bewege einen Stick.", 15, 0xFF25324B)
        inputCard.addView(inputText)
        content.addView(inputCard)

        return scroll
    }

    private fun refreshControllers() {
        val controllers = inputManager.inputDeviceIds
            .toList()
            .mapNotNull { InputDevice.getDevice(it) }
            .filter { isControllerSource(it.sources) }
        if (controllers.isEmpty()) {
            connectionText.text = "Noch kein Controller verbunden"
            controllerText.text = "Kopple ihn über die Bluetooth-Einstellungen."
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
}
