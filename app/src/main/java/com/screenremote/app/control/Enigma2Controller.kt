package com.screenremote.app.control

import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * ريسيفرات Enigma2 (OpenWebIf). أوامر الريموت عبر:
 *   GET /web/remotecontrol?command=<linux-input-keycode>
 * الأكواد هي أكواد أحداث إدخال لينكس القياسية (KEY_* في input-event-codes.h).
 * يدعم مصادقة HTTP Basic اختيارية (اسم مستخدم/كلمة سر) للريسيفرات المحميّة.
 */
class Enigma2Controller(
    private val host: String,
    private val port: Int = 80,
    private val user: String? = null,
    private val pass: String? = null
) : RemoteController {

    override var listener: ControllerListener? = null

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()

    private val auth: String? =
        if (!user.isNullOrEmpty()) Credentials.basic(user, pass ?: "") else null

    private fun base() = "http://$host:${if (port > 0) port else 80}"

    override fun connect() {
        Thread {
            try {
                val req = request("${base()}/web/about")
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) listener?.onConnected()
                    else listener?.onError("الريسيفر رفض الاتصال (${resp.code})")
                }
            } catch (e: Exception) {
                listener?.onError(e.message ?: "تعذّر الاتصال بالريسيفر")
            }
        }.start()
    }

    override fun sendKey(key: RemoteKey) {
        val code = map(key) ?: return
        Thread {
            try {
                val start = System.currentTimeMillis()
                val req = request("${base()}/web/remotecontrol?command=$code")
                client.newCall(req).execute().use { }
                listener?.onLatency(System.currentTimeMillis() - start)
            } catch (e: Exception) {
                listener?.onError(e.message ?: "تعذّر إرسال الأمر إلى الريسيفر")
            }
        }.start()
    }

    override fun supports(key: RemoteKey): Boolean = map(key) != null

    override fun disconnect() {}

    private fun request(url: String): Request {
        val b = Request.Builder().url(url).get()
        if (auth != null) b.header("Authorization", auth)
        return b.build()
    }

    /** أكواد لينكس (input-event-codes.h) التي يتوقعها OpenWebIf. */
    private fun map(key: RemoteKey): Int? = when (key) {
        RemoteKey.POWER -> 116
        RemoteKey.UP -> 103
        RemoteKey.DOWN -> 108
        RemoteKey.LEFT -> 105
        RemoteKey.RIGHT -> 106
        RemoteKey.OK -> 352
        RemoteKey.BACK -> 158
        RemoteKey.HOME -> 102
        RemoteKey.MENU -> 139
        RemoteKey.EXIT -> 174
        RemoteKey.VOLUME_UP -> 115
        RemoteKey.VOLUME_DOWN -> 114
        RemoteKey.MUTE -> 113
        RemoteKey.CHANNEL_UP -> 402
        RemoteKey.CHANNEL_DOWN -> 403
        RemoteKey.PLAY_PAUSE -> 164
        RemoteKey.STOP -> 128
        RemoteKey.REWIND -> 168
        RemoteKey.FORWARD -> 208
        RemoteKey.PREVIOUS -> 412
        RemoteKey.NEXT -> 407
        RemoteKey.RECORD -> 167
        RemoteKey.SOURCE -> 377
        RemoteKey.INFO -> 358
        RemoteKey.GUIDE -> 365
        RemoteKey.SUBTITLE -> 370
        RemoteKey.AUDIO -> 392
        RemoteKey.TELETEXT -> 388
        RemoteKey.FAVORITES -> 364
        RemoteKey.RED -> 398
        RemoteKey.GREEN -> 399
        RemoteKey.YELLOW -> 400
        RemoteKey.BLUE -> 401
        RemoteKey.DIGIT_0 -> 11
        RemoteKey.DIGIT_1 -> 2
        RemoteKey.DIGIT_2 -> 3
        RemoteKey.DIGIT_3 -> 4
        RemoteKey.DIGIT_4 -> 5
        RemoteKey.DIGIT_5 -> 6
        RemoteKey.DIGIT_6 -> 7
        RemoteKey.DIGIT_7 -> 8
        RemoteKey.DIGIT_8 -> 9
        RemoteKey.DIGIT_9 -> 10
        // CHANNEL_LAST / SETTINGS / DASH غير معيّنة
        else -> null
    }
}
