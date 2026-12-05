package com.screenremote.app.control

/**
 * أزرار ريموت موحّدة. كل وحدة تحكم تترجم ما يدعمه جهازها فقط؛ وما لا يدعمه
 * ترجعه null من دالة map فيُعتبر الزر غير مدعوم (capability) ويظهر معطّلاً.
 */
enum class RemoteKey {
    POWER,

    // تنقّل
    UP, DOWN, LEFT, RIGHT, OK,
    BACK, HOME, MENU, EXIT,

    // صوت
    VOLUME_UP, VOLUME_DOWN, MUTE,

    // قنوات
    CHANNEL_UP, CHANNEL_DOWN, CHANNEL_LAST,

    // وسائط
    PLAY_PAUSE, STOP, REWIND, FORWARD, PREVIOUS, NEXT, RECORD,

    // نظام
    SOURCE, INFO, GUIDE, SUBTITLE, AUDIO, TELETEXT, FAVORITES, SETTINGS,

    // الأزرار الملوّنة
    RED, GREEN, YELLOW, BLUE,

    // أرقام
    DIGIT_0, DIGIT_1, DIGIT_2, DIGIT_3, DIGIT_4,
    DIGIT_5, DIGIT_6, DIGIT_7, DIGIT_8, DIGIT_9, DASH;

    companion object {
        /** أرقام 0..9 مرتّبة للوحة الأرقام. */
        val DIGITS = listOf(
            DIGIT_0, DIGIT_1, DIGIT_2, DIGIT_3, DIGIT_4,
            DIGIT_5, DIGIT_6, DIGIT_7, DIGIT_8, DIGIT_9
        )
    }
}
