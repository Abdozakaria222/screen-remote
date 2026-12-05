package com.screenremote.app.store

import android.content.Context
import com.screenremote.app.util.PrefStore

/** إعدادات المستخدم: توقيت تكرار الأزرار، التسارع، الاهتزاز، إبقاء الاتصال بالخلفية. */
class Settings(context: Context) {

    private val p = PrefStore(context)

    var repeatInitialDelay: Int
        get() = p.getInt("repeat_initial", 400)
        set(v) = p.putInt("repeat_initial", v)

    var repeatInterval: Int
        get() = p.getInt("repeat_interval", 120)
        set(v) = p.putInt("repeat_interval", v)

    var repeatMinInterval: Int
        get() = p.getInt("repeat_min", 45)
        set(v) = p.putInt("repeat_min", v)

    var acceleration: Boolean
        get() = p.getBool("repeat_accel", true)
        set(v) = p.putBool("repeat_accel", v)

    var haptics: Boolean
        get() = p.getBool("haptics", true)
        set(v) = p.putBool("haptics", v)

    var keepAlive: Boolean
        get() = p.getBool("keep_alive", true)
        set(v) = p.putBool("keep_alive", v)
}
