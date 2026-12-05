package com.screenremote.app.connection

import android.content.Context
import com.screenremote.app.control.ControllerFactory
import com.screenremote.app.control.ControllerListener
import com.screenremote.app.control.RemoteController
import com.screenremote.app.control.RemoteKey
import com.screenremote.app.model.DiscoveredDevice
import com.screenremote.app.store.Settings

/**
 * المحرّك المركزي للاتصال: يحتفظ بالمحوّل النشط وحالته وإحصاءاته، ويعيش خارج دورة
 * حياة الواجهة (singleton) ليبقى الاتصال قائماً عند الخروج من الشاشة أو إقفالها.
 * خدمة المقدمة (RemoteConnectionService) تبقيه حيّاً وتستدعي reconnect عند عودة الشبكة.
 */
object ConnectionHolder {

    enum class Status { DISCONNECTED, CONNECTING, CONNECTED }

    @Volatile var status: Status = Status.DISCONNECTED; private set
    @Volatile var activeDevice: DiscoveredDevice? = null; private set

    private var controller: RemoteController? = null
    private var credUser: String? = null
    private var credPass: String? = null

    /** الواجهة الحالية تسجّل نفسها هنا لتصلها الأحداث (null عند الخلفية). */
    var uiListener: ControllerListener? = null

    // ----- إحصاءات التشخيص -----
    @Volatile var connectedSince: Long = 0L; private set
    @Volatile var reconnectCount: Int = 0; private set
    @Volatile var failedCount: Int = 0; private set
    @Volatile var latencyMax: Long = 0L; private set
    @Volatile var lastError: String? = null; private set
    private var latencyCount = 0
    private var latencySum = 0L
    val latencyAvg: Long get() = if (latencyCount > 0) latencySum / latencyCount else 0L

    private val internal = object : ControllerListener {
        override fun onConnected() {
            status = Status.CONNECTED
            connectedSince = System.currentTimeMillis()
            uiListener?.onConnected()
        }

        override fun onDisconnected(reason: String?) {
            status = Status.DISCONNECTED
            uiListener?.onDisconnected(reason)
        }

        override fun onError(message: String) {
            lastError = message
            failedCount++
            uiListener?.onError(message)
        }

        override fun onPairingPrompt() {
            uiListener?.onPairingPrompt()
        }

        override fun onPairingCodeRequired() {
            uiListener?.onPairingCodeRequired()
        }

        override fun onLatency(ms: Long) {
            latencyCount++
            latencySum += ms
            if (ms > latencyMax) latencyMax = ms
            uiListener?.onLatency(ms)
        }
    }

    fun connect(appCtx: Context, device: DiscoveredDevice, user: String? = null, pass: String? = null) {
        cleanup()
        activeDevice = device
        credUser = user
        credPass = pass
        // تصفير الإحصاءات لجلسة جهاز جديدة
        reconnectCount = 0; failedCount = 0; latencyCount = 0; latencySum = 0L; latencyMax = 0L
        lastError = null

        val c = ControllerFactory.create(appCtx, device, user, pass)
        if (c == null) {
            uiListener?.onError("نوع الجهاز غير مدعوم")
            return
        }
        controller = c
        c.listener = internal
        status = Status.CONNECTING
        if (Settings(appCtx).keepAlive) RemoteConnectionService.start(appCtx, device.name)
        c.connect()
    }

    /** إعادة الاتصال بالجهاز النشط (تستدعيها الخدمة عند عودة الشبكة). */
    fun reconnect(appCtx: Context) {
        val device = activeDevice ?: return
        if (status == Status.CONNECTED) return
        reconnectCount++
        controller?.let { runCatching { it.disconnect() } }
        val c = ControllerFactory.create(appCtx, device, credUser, credPass) ?: return
        controller = c
        c.listener = internal
        status = Status.CONNECTING
        c.connect()
    }

    fun sendKey(key: RemoteKey) = controller?.sendKey(key) ?: Unit
    fun sendText(text: String) = controller?.sendText(text) ?: Unit
    fun submitPairingCode(code: String) = controller?.submitPairingCode(code) ?: Unit
    fun supports(key: RemoteKey): Boolean = controller?.supports(key) ?: false
    fun supportsText(): Boolean = controller?.supportsText() ?: false

    fun disconnect(appCtx: Context) {
        cleanup()
        activeDevice = null
        status = Status.DISCONNECTED
        RemoteConnectionService.stop(appCtx)
    }

    private fun cleanup() {
        controller?.let { runCatching { it.disconnect() } }
        controller = null
    }
}
