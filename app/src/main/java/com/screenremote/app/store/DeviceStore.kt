package com.screenremote.app.store

import android.content.Context
import com.screenremote.app.model.DeviceType
import com.screenremote.app.model.SavedDevice
import com.screenremote.app.util.Crypto
import com.screenremote.app.util.PrefStore
import org.json.JSONArray
import org.json.JSONObject

/**
 * ملفات الأجهزة المحفوظة: حفظ/إعادة تسمية/حذف، تذكّر آخر جهاز، وإضافة يدوية.
 * كلمة السر (لو وُجدت) تُخزَّن مشفّرة عبر Android Keystore.
 */
class DeviceStore(context: Context) {

    private val prefs = PrefStore(context)
    private val keyDevices = "saved_devices"
    private val keyLast = "last_device_ip"

    fun list(): List<SavedDevice> {
        val raw = prefs.get(keyDevices) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> fromJson(arr.getJSONObject(i)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun get(ip: String): SavedDevice? = list().firstOrNull { it.ip == ip }

    fun save(device: SavedDevice) {
        val current = list().filterNot { it.ip == device.ip }.toMutableList()
        current.add(device)
        persist(current)
    }

    fun remove(ip: String) {
        persist(list().filterNot { it.ip == ip })
        if (prefs.get(keyLast) == ip) prefs.clear(keyLast)
    }

    fun rename(ip: String, newName: String) {
        persist(list().map { if (it.ip == ip) it.copy(name = newName) else it })
    }

    fun setLast(ip: String) = prefs.put(keyLast, ip)

    fun getLast(): SavedDevice? {
        val ip = prefs.get(keyLast) ?: return null
        return get(ip)
    }

    private fun persist(devices: List<SavedDevice>) {
        val arr = JSONArray()
        devices.forEach { arr.put(toJson(it)) }
        prefs.put(keyDevices, arr.toString())
    }

    private fun toJson(d: SavedDevice): JSONObject = JSONObject().apply {
        put("name", d.name)
        put("ip", d.ip)
        put("port", d.port)
        put("type", d.type.name)
        if (!d.user.isNullOrEmpty()) put("user", d.user)
        if (!d.password.isNullOrEmpty()) put("pass", Crypto.encrypt(d.password))
    }

    private fun fromJson(o: JSONObject): SavedDevice? {
        val ip = o.optString("ip").ifEmpty { return null }
        val type = runCatching { DeviceType.valueOf(o.optString("type")) }
            .getOrDefault(DeviceType.UNKNOWN)
        val encPass = o.optString("pass").takeIf { it.isNotEmpty() }
        return SavedDevice(
            name = o.optString("name", ip),
            ip = ip,
            port = o.optInt("port", 0),
            type = type,
            user = o.optString("user").takeIf { it.isNotEmpty() },
            password = encPass?.let { Crypto.decrypt(it) }
        )
    }
}
