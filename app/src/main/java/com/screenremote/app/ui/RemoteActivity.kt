package com.screenremote.app.ui

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.screenremote.app.R
import com.screenremote.app.connection.ConnectionHolder
import com.screenremote.app.control.ControllerListener
import com.screenremote.app.control.RemoteKey
import com.screenremote.app.model.DeviceType
import com.screenremote.app.model.DiscoveredDevice
import com.screenremote.app.store.Settings

class RemoteActivity : AppCompatActivity(), ControllerListener {

    companion object {
        const val EXTRA_NAME = "name"
        const val EXTRA_IP = "ip"
        const val EXTRA_PORT = "port"
        const val EXTRA_TYPE = "type"
        const val EXTRA_USER = "user"
        const val EXTRA_PASS = "pass"

        private val REPEATABLE = setOf(
            RemoteKey.UP, RemoteKey.DOWN, RemoteKey.LEFT, RemoteKey.RIGHT,
            RemoteKey.VOLUME_UP, RemoteKey.VOLUME_DOWN,
            RemoteKey.CHANNEL_UP, RemoteKey.CHANNEL_DOWN,
            RemoteKey.REWIND, RemoteKey.FORWARD
        )
    }

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var settings: Settings
    private lateinit var status: TextView
    private lateinit var textInput: EditText

    private val keyButtons = HashMap<RemoteKey, View>()
    private val controls = ArrayList<View>()
    private var codeDialog: AlertDialog? = null

    private lateinit var device: DiscoveredDevice
    private var user: String? = null
    private var pass: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_remote)
        settings = Settings(this)

        val name = intent.getStringExtra(EXTRA_NAME) ?: ""
        val ip = intent.getStringExtra(EXTRA_IP) ?: ""
        val port = intent.getIntExtra(EXTRA_PORT, 0)
        val typeName = intent.getStringExtra(EXTRA_TYPE) ?: DeviceType.UNKNOWN.name
        val type = runCatching { DeviceType.valueOf(typeName) }.getOrDefault(DeviceType.UNKNOWN)
        user = intent.getStringExtra(EXTRA_USER)
        pass = intent.getStringExtra(EXTRA_PASS)
        device = DiscoveredDevice(name, ip, port, type)

        findViewById<TextView>(R.id.deviceTitle).text = name
        status = findViewById(R.id.status)
        textInput = findViewById(R.id.textInput)

        buildButtons()
        bindTextInput()
        findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(android.content.Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.btnDiag).setOnClickListener { showDiagnostics() }

        setControlsEnabled(false)
    }

    // ----------------------------------------------------------- بناء الأزرار --

    private fun buildButtons() {
        // الطاقة + لوحة الاتجاهات (من الـ XML)
        register(findViewById(R.id.btnPower), RemoteKey.POWER)
        register(findViewById(R.id.btnUp), RemoteKey.UP)
        register(findViewById(R.id.btnDown), RemoteKey.DOWN)
        register(findViewById(R.id.btnLeft), RemoteKey.LEFT)
        register(findViewById(R.id.btnRight), RemoteKey.RIGHT)
        register(findViewById(R.id.btnOk), RemoteKey.OK)

        val systemRow = findViewById<LinearLayout>(R.id.systemRow)
        addButton(systemRow, RemoteKey.SOURCE, "مصدر")
        addButton(systemRow, RemoteKey.HOME, "الرئيسية")
        addButton(systemRow, RemoteKey.MENU, "قائمة")
        addButton(systemRow, RemoteKey.BACK, "رجوع")
        addButton(systemRow, RemoteKey.EXIT, "خروج")

        val colorRow = findViewById<LinearLayout>(R.id.colorRow)
        addButton(colorRow, RemoteKey.RED, "", bg = 0xFFD32F2F.toInt())
        addButton(colorRow, RemoteKey.GREEN, "", bg = 0xFF388E3C.toInt())
        addButton(colorRow, RemoteKey.YELLOW, "", bg = 0xFFF9A825.toInt())
        addButton(colorRow, RemoteKey.BLUE, "", bg = 0xFF1976D2.toInt())

        val volRow = findViewById<LinearLayout>(R.id.volRow)
        addButton(volRow, RemoteKey.VOLUME_DOWN, "الصوت −")
        addButton(volRow, RemoteKey.MUTE, "كتم")
        addButton(volRow, RemoteKey.VOLUME_UP, "الصوت +")

        val chRow = findViewById<LinearLayout>(R.id.chRow)
        addButton(chRow, RemoteKey.CHANNEL_DOWN, "قناة −")
        addButton(chRow, RemoteKey.CHANNEL_LAST, "السابقة")
        addButton(chRow, RemoteKey.CHANNEL_UP, "قناة +")

        val numberPad = findViewById<GridLayout>(R.id.numberPad)
        val digitLabels = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9")
        val digitKeys = listOf(
            RemoteKey.DIGIT_1, RemoteKey.DIGIT_2, RemoteKey.DIGIT_3,
            RemoteKey.DIGIT_4, RemoteKey.DIGIT_5, RemoteKey.DIGIT_6,
            RemoteKey.DIGIT_7, RemoteKey.DIGIT_8, RemoteKey.DIGIT_9
        )
        for (i in digitKeys.indices) addButton(numberPad, digitKeys[i], digitLabels[i])
        addButton(numberPad, RemoteKey.DASH, "—")
        addButton(numberPad, RemoteKey.DIGIT_0, "0")

        val mediaRow = findViewById<LinearLayout>(R.id.mediaRow)
        addButton(mediaRow, RemoteKey.REWIND, "⏪")
        addButton(mediaRow, RemoteKey.PLAY_PAUSE, "⏯")
        addButton(mediaRow, RemoteKey.STOP, "⏹")
        addButton(mediaRow, RemoteKey.FORWARD, "⏩")

        val extra = findViewById<GridLayout>(R.id.extraKeys)
        addButton(extra, RemoteKey.INFO, "معلومات")
        addButton(extra, RemoteKey.GUIDE, "الدليل")
        addButton(extra, RemoteKey.SUBTITLE, "ترجمة")
        addButton(extra, RemoteKey.AUDIO, "لغة الصوت")
        addButton(extra, RemoteKey.TELETEXT, "نص")
        addButton(extra, RemoteKey.FAVORITES, "مفضلة")
        addButton(extra, RemoteKey.RECORD, "تسجيل")
        addButton(extra, RemoteKey.SETTINGS, "ضبط")
        addButton(extra, RemoteKey.PREVIOUS, "⏮")
        addButton(extra, RemoteKey.NEXT, "⏭")
    }

    private fun addButton(container: ViewGroup, key: RemoteKey, label: String, bg: Int? = null) {
        val button = MaterialButton(this).apply {
            text = label
            textSize = 13f
            isAllCaps = false
            insetTop = 0
            insetBottom = 0
            minimumWidth = 0
            if (bg != null) backgroundTintList = ColorStateList.valueOf(bg)
        }
        val m = dp(3)
        button.layoutParams = if (container is GridLayout) {
            GridLayout.LayoutParams().apply {
                width = 0
                height = dp(52)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                rowSpec = GridLayout.spec(GridLayout.UNDEFINED)
                setMargins(m, m, m, m)
            }
        } else {
            LinearLayout.LayoutParams(0, dp(52), 1f).apply { setMargins(m, m, m, m) }
        }
        container.addView(button)
        register(button, key)
    }

    private fun register(view: View, key: RemoteKey) {
        keyButtons[key] = view
        controls.add(view)
        if (key in REPEATABLE) attachRepeat(view, key)
        else view.setOnClickListener { fire(view, key) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachRepeat(view: View, key: RemoteKey) {
        var repeater: Runnable? = null
        var interval = settings.repeatInterval
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (!v.isEnabled) return@setOnTouchListener false
                    fire(v, key)
                    v.isPressed = true
                    interval = settings.repeatInterval
                    val runnable = object : Runnable {
                        override fun run() {
                            ConnectionHolder.sendKey(key)
                            if (settings.acceleration && interval > settings.repeatMinInterval) {
                                interval = maxOf(settings.repeatMinInterval, interval - 10)
                            }
                            ui.postDelayed(this, interval.toLong())
                        }
                    }
                    repeater = runnable
                    ui.postDelayed(runnable, settings.repeatInitialDelay.toLong())
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    repeater?.let { ui.removeCallbacks(it) }
                    repeater = null
                    v.isPressed = false
                    v.performClick()
                    true
                }
                else -> false
            }
        }
    }

    private fun fire(view: View, key: RemoteKey) {
        if (settings.haptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        ConnectionHolder.sendKey(key)
    }

    private fun bindTextInput() {
        val sendBtn = findViewById<View>(R.id.btnSendText)
        controls.add(sendBtn)
        controls.add(textInput)
        val doSend = {
            val text = textInput.text?.toString()?.trim().orEmpty()
            if (text.isNotEmpty()) {
                ConnectionHolder.sendText(text)
                textInput.setText("")
            }
        }
        sendBtn.setOnClickListener { doSend() }
        textInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) { doSend(); true } else false
        }
    }

    // ------------------------------------------------------- دورة الحياة/الحالة --

    override fun onStart() {
        super.onStart()
        ConnectionHolder.uiListener = this
        val active = ConnectionHolder.activeDevice
        if (active?.ip == device.ip && ConnectionHolder.status == ConnectionHolder.Status.CONNECTED) {
            onConnected()
        } else if (ConnectionHolder.status != ConnectionHolder.Status.CONNECTING ||
            active?.ip != device.ip
        ) {
            setControlsEnabled(false)
            status.text = getString(R.string.connecting)
            ConnectionHolder.connect(applicationContext, device, user, pass)
        } else {
            status.text = getString(R.string.connecting)
        }
    }

    override fun onStop() {
        super.onStop()
        if (ConnectionHolder.uiListener === this) ConnectionHolder.uiListener = null
        ui.removeCallbacksAndMessages(null)
    }

    override fun onDestroy() {
        super.onDestroy()
        ui.removeCallbacksAndMessages(null)
        codeDialog?.dismiss()
        // لا نقطع الاتصال عمداً — يبقى حيّاً في الخلفية عبر الخدمة
    }

    private fun setControlsEnabled(enabled: Boolean) {
        for (v in controls) v.isEnabled = enabled
    }

    /** يفعّل فقط الأزرار التي يدعمها الجهاز المتصل. */
    private fun applyCapabilities() {
        for ((key, view) in keyButtons) view.isEnabled = ConnectionHolder.supports(key)
        val textOk = ConnectionHolder.supportsText()
        textInput.isEnabled = textOk
        findViewById<View>(R.id.btnSendText).isEnabled = textOk
    }

    private fun showCodeDialog() {
        codeDialog?.dismiss()
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            hint = "مثال: 1A2B3C"
        }
        codeDialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.enter_code))
            .setView(input)
            .setCancelable(false)
            .setPositiveButton(getString(R.string.ok)) { _, _ ->
                val code = input.text.toString().trim()
                if (code.isNotEmpty()) {
                    status.text = "جارٍ التحقق من الكود…"
                    ConnectionHolder.submitPairingCode(code)
                }
            }
            .setNegativeButton(getString(R.string.cancel)) { d, _ -> d.dismiss() }
            .show()
    }

    private fun showDiagnostics() {
        val h = ConnectionHolder
        val dur = if (h.connectedSince > 0) (System.currentTimeMillis() - h.connectedSince) / 1000 else 0
        val msg = buildString {
            append("الجهاز: ${device.name}\n")
            append("IP: ${device.ip}:${device.port}\n")
            append("البروتوكول: ${device.type.label}\n")
            append("الحالة: ${statusText()}\n")
            append("مدة الاتصال: ${dur} ثانية\n")
            append("متوسط زمن الأمر: ${h.latencyAvg} ms\n")
            append("أقصى زمن: ${h.latencyMax} ms\n")
            append("محاولات إعادة الاتصال: ${h.reconnectCount}\n")
            append("أوامر فاشلة: ${h.failedCount}\n")
            append("آخر خطأ: ${h.lastError ?: "—"}\n\n")
            append("ملاحظة: زمن الأمر ذو معنى للأجهزة العاملة بـ HTTP (Roku/Enigma2).")
        }
        AlertDialog.Builder(this)
            .setTitle("التشخيص")
            .setMessage(msg)
            .setPositiveButton("إغلاق", null)
            .setNegativeButton("قطع الاتصال") { _, _ ->
                ConnectionHolder.disconnect(applicationContext)
                finish()
            }
            .show()
    }

    private fun statusText(): String = when (ConnectionHolder.status) {
        ConnectionHolder.Status.CONNECTED -> getString(R.string.connected)
        ConnectionHolder.Status.CONNECTING -> getString(R.string.connecting)
        ConnectionHolder.Status.DISCONNECTED -> "غير متصل"
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    // --------------------------------------------------- ControllerListener -----

    override fun onConnected() {
        ui.post {
            status.text = getString(R.string.connected)
            setControlsEnabled(true)
            applyCapabilities()
        }
    }

    override fun onDisconnected(reason: String?) {
        ui.post {
            status.text = "انقطع الاتصال" + (reason?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")
            setControlsEnabled(false)
        }
    }

    override fun onError(message: String) {
        ui.post { status.text = "خطأ: $message" }
    }

    override fun onPairingPrompt() {
        ui.post { status.text = getString(R.string.pairing_prompt) }
    }

    override fun onPairingCodeRequired() {
        ui.post { showCodeDialog() }
    }
}
