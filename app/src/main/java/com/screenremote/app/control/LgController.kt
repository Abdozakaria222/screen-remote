package com.screenremote.app.control

import com.screenremote.app.util.Net
import com.screenremote.app.util.PrefStore
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

/**
 * LG webOS. مصافحة تسجيل على ws://host:3000 تُظهر نافذة قبول، وبعد القبول نستلم
 * client-key نخزّنه. أزرار التنقّل والأرقام والملوّنة تُرسَل عبر "سوكِت المؤشر"،
 * والصوت/الطاقة/الوسائط عبر أوامر ssap.
 */
class LgController(
    private val host: String,
    private val store: PrefStore
) : RemoteController {

    override var listener: ControllerListener? = null

    private val client: OkHttpClient = Net.trustAllClient()
    private var mainSocket: WebSocket? = null
    private var pointerSocket: WebSocket? = null
    private val counter = AtomicInteger(0)
    private var muted = false
    private val keyKey get() = "lg_key_$host"

    override fun connect() {
        val request = Request.Builder().url("ws://$host:3000").build()
        mainSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                register()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handle(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                listener?.onError(t.message ?: "تعذّر الاتصال بشاشة LG")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                listener?.onDisconnected(reason)
            }
        })
    }

    private fun register() {
        val key = store.get(keyKey)
        val payload = JSONObject().apply {
            put("forcePairing", false)
            put("pairingType", "PROMPT")
            put("manifest", manifest())
            if (!key.isNullOrEmpty()) put("client-key", key)
        }
        val register = JSONObject().apply {
            put("type", "register")
            put("id", "register_0")
            put("payload", payload)
        }
        mainSocket?.send(register.toString())
        if (key.isNullOrEmpty()) listener?.onPairingPrompt()
    }

    private fun handle(text: String) {
        val obj = runCatching { JSONObject(text) }.getOrNull() ?: return
        when (obj.optString("type")) {
            "registered" -> {
                val key = obj.optJSONObject("payload")?.optString("client-key")
                if (!key.isNullOrEmpty()) store.put(keyKey, key)
                listener?.onConnected()
                requestPointerSocket()
            }
            "response" -> {
                val path = obj.optJSONObject("payload")?.optString("socketPath")
                if (!path.isNullOrEmpty()) openPointer(path)
            }
            "error" -> {
                val err = obj.optString("error")
                if (err.isNotBlank()) listener?.onError(err)
            }
        }
    }

    private fun requestPointerSocket() {
        val req = JSONObject().apply {
            put("type", "request")
            put("id", "ptr_${counter.incrementAndGet()}")
            put("uri", "ssap://com.webos.service.networkinput/getPointerInputSocket")
        }
        mainSocket?.send(req.toString())
    }

    private fun openPointer(path: String) {
        val request = Request.Builder().url(path).build()
        pointerSocket = client.newWebSocket(request, object : WebSocketListener() {})
    }

    private fun ssap(uri: String, payload: JSONObject? = null) {
        val req = JSONObject().apply {
            put("type", "request")
            put("id", "req_${counter.incrementAndGet()}")
            put("uri", uri)
            if (payload != null) put("payload", payload)
        }
        mainSocket?.send(req.toString())
    }

    private fun button(name: String) {
        pointerSocket?.send("type:button\nname:$name\n\n")
    }

    override fun sendKey(key: RemoteKey) {
        when (key) {
            RemoteKey.POWER -> ssap("ssap://system/turnOff")
            RemoteKey.VOLUME_UP -> ssap("ssap://audio/volumeUp")
            RemoteKey.VOLUME_DOWN -> ssap("ssap://audio/volumeDown")
            RemoteKey.MUTE -> {
                muted = !muted
                ssap("ssap://audio/setMute", JSONObject().put("mute", muted))
            }
            RemoteKey.PLAY_PAUSE -> ssap("ssap://media.controls/play")
            RemoteKey.STOP -> ssap("ssap://media.controls/stop")
            RemoteKey.REWIND -> ssap("ssap://media.controls/rewind")
            RemoteKey.FORWARD -> ssap("ssap://media.controls/fastForward")
            else -> buttonName(key)?.let { button(it) }
        }
    }

    override fun sendText(text: String) {
        ssap(
            "ssap://com.webos.service.ime/insertText",
            JSONObject().put("text", text).put("replace", 0)
        )
    }

    override fun supportsText(): Boolean = true

    override fun supports(key: RemoteKey): Boolean = when (key) {
        RemoteKey.POWER, RemoteKey.VOLUME_UP, RemoteKey.VOLUME_DOWN, RemoteKey.MUTE,
        RemoteKey.PLAY_PAUSE, RemoteKey.STOP, RemoteKey.REWIND, RemoteKey.FORWARD -> true
        else -> buttonName(key) != null
    }

    override fun disconnect() {
        runCatching { pointerSocket?.close(1000, null) }
        runCatching { mainSocket?.close(1000, null) }
        pointerSocket = null
        mainSocket = null
    }

    /** أسماء أزرار سوكِت المؤشر في webOS. */
    private fun buttonName(key: RemoteKey): String? = when (key) {
        RemoteKey.UP -> "UP"
        RemoteKey.DOWN -> "DOWN"
        RemoteKey.LEFT -> "LEFT"
        RemoteKey.RIGHT -> "RIGHT"
        RemoteKey.OK -> "ENTER"
        RemoteKey.BACK -> "BACK"
        RemoteKey.HOME -> "HOME"
        RemoteKey.MENU -> "MENU"
        RemoteKey.EXIT -> "EXIT"
        RemoteKey.INFO -> "INFO"
        RemoteKey.CHANNEL_UP -> "CHANNELUP"
        RemoteKey.CHANNEL_DOWN -> "CHANNELDOWN"
        RemoteKey.RED -> "RED"
        RemoteKey.GREEN -> "GREEN"
        RemoteKey.YELLOW -> "YELLOW"
        RemoteKey.BLUE -> "BLUE"
        RemoteKey.DASH -> "DASH"
        RemoteKey.DIGIT_0 -> "0"
        RemoteKey.DIGIT_1 -> "1"
        RemoteKey.DIGIT_2 -> "2"
        RemoteKey.DIGIT_3 -> "3"
        RemoteKey.DIGIT_4 -> "4"
        RemoteKey.DIGIT_5 -> "5"
        RemoteKey.DIGIT_6 -> "6"
        RemoteKey.DIGIT_7 -> "7"
        RemoteKey.DIGIT_8 -> "8"
        RemoteKey.DIGIT_9 -> "9"
        else -> null
    }

    private fun manifest(): JSONObject {
        val permissions = JSONArray(
            listOf(
                "LAUNCH", "LAUNCH_WEBAPP", "APP_TO_APP", "CONTROL_AUDIO",
                "CONTROL_DISPLAY", "CONTROL_INPUT_JOYSTICK", "CONTROL_INPUT_MEDIA_RECORDING",
                "CONTROL_INPUT_MEDIA_PLAYBACK", "CONTROL_INPUT_TV", "CONTROL_POWER",
                "READ_INSTALLED_APPS", "READ_INPUT_DEVICE_LIST", "READ_NETWORK_STATE",
                "READ_TV_CHANNEL_LIST", "WRITE_NOTIFICATION_TOAST", "CONTROL_INPUT_TEXT",
                "CONTROL_MOUSE_AND_KEYBOARD", "READ_CURRENT_CHANNEL", "READ_RUNNING_APPS"
            )
        )
        return JSONObject().apply {
            put("manifestVersion", 1)
            put("appVersion", "1.1")
            put("permissions", permissions)
        }
    }
}
