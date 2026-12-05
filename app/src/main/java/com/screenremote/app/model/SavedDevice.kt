package com.screenremote.app.model

/** جهاز محفوظ في ملفات المستخدم (profile) مع بيانات الاتصال والاعتماد الاختيارية. */
data class SavedDevice(
    val name: String,
    val ip: String,
    val port: Int,
    val type: DeviceType,
    val user: String? = null,
    val password: String? = null
) {
    fun toDiscovered(): DiscoveredDevice = DiscoveredDevice(name, ip, port, type)
}
