package com.screenremote.app.connection

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.screenremote.app.R
import com.screenremote.app.ui.MainActivity

/**
 * خدمة مقدمة (Foreground Service) تبقي عملية التطبيق والاتصال حيّة عند إقفال الشاشة
 * أو التبديل لتطبيق آخر، وتعيد الاتصال تلقائياً عند عودة الشبكة.
 *
 * ملاحظة صدق: سياسات أندرويد (Doze، تحسين البطارية، قتل بعض الشركات للعمليات) قد
 * تعلّق الشبكة أو توقف الخدمة في ظروف معيّنة؛ لا يمكن ضمان اتصال غير منقطع دائماً.
 */
class RemoteConnectionService : Service() {

    private var connectivity: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            ConnectionHolder.disconnect(applicationContext)
            stopSelf()
            return START_NOT_STICKY
        }
        val deviceName = intent?.getStringExtra(EXTRA_NAME) ?: "الجهاز"
        startForegroundSafely(deviceName)
        registerNetworkCallback()
        return START_STICKY
    }

    private fun startForegroundSafely(deviceName: String) {
        createChannel()
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            pendingFlags()
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, RemoteConnectionService::class.java).setAction(ACTION_STOP),
            pendingFlags()
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ريموت الشاشات متصل")
            .setContentText("متصل بـ $deviceName")
            .setSmallIcon(R.drawable.ic_stat_remote)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "قطع الاتصال", stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIF_ID, notification, type)
    }

    private fun registerNetworkCallback() {
        if (networkCallback != null) return
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        connectivity = cm
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                // عادت الشبكة — أعد الاتصال بالجهاز النشط إن لزم
                ConnectionHolder.reconnect(applicationContext)
            }
        }
        networkCallback = cb
        runCatching { cm.registerDefaultNetworkCallback(cb) }
    }

    override fun onDestroy() {
        super.onDestroy()
        networkCallback?.let { cb -> runCatching { connectivity?.unregisterNetworkCallback(cb) } }
        networkCallback = null
    }

    private fun createChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "حالة اتصال الريموت",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "يبقي الاتصال بالشاشة قائماً في الخلفية" }
            manager.createNotificationChannel(channel)
        }
    }

    private fun pendingFlags(): Int {
        var f = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) f = f or PendingIntent.FLAG_IMMUTABLE
        return f
    }

    companion object {
        private const val CHANNEL_ID = "remote_connection"
        private const val NOTIF_ID = 42
        private const val EXTRA_NAME = "device_name"
        const val ACTION_STOP = "com.screenremote.app.STOP"

        fun start(ctx: Context, deviceName: String) {
            val intent = Intent(ctx, RemoteConnectionService::class.java)
                .putExtra(EXTRA_NAME, deviceName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, RemoteConnectionService::class.java))
        }
    }
}
