package com.terokhada.cachecleaner

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CleanerService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val interval = 10 * 60 * 1000L
    private val task = object : Runnable {
        override fun run() {
            cleanSelected()
            handler.postDelayed(this, interval)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(7, notification("Auto cleaner is active"))
        handler.post(task)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onDestroy() { handler.removeCallbacks(task); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    private fun cleanSelected() {
        Thread {
            val prefs = getSharedPreferences("cleaner", MODE_PRIVATE)
            val packages = prefs.getStringSet("packages", emptySet())?.toList().orEmpty()
            var cleaned = 0
            for (pkg in packages) {
                if (!pkg.matches(Regex("[A-Za-z0-9_.]+"))) continue
                try {
                    // Only app cache directories are targeted. App data is not cleared.
                    val cmd = "for d in /data/user/0/$pkg/cache /data/data/$pkg/cache; do " +
                        "if [ -d \"${'$'}d\" ]; then find \"${'$'}d\" -mindepth 1 -maxdepth 1 -exec rm -rf -- {} +; fi; done"
                    val process = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
                    if (process.waitFor() == 0) cleaned++
                } catch (_: Exception) { }
            }
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            val old = prefs.getString("history", "") ?: ""
            prefs.edit().putString("history", ("$stamp — cache cleaned for $cleaned/${packages.size} selected apps\n" + old).take(5000)).apply()
            getSystemService(NotificationManager::class.java).notify(7, notification("Last run: $cleaned/${packages.size} selected apps"))
        }.start()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("cache_cleaner", "Cache Cleaner", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun notification(message: String): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "cache_cleaner") else Notification.Builder(this)
        return builder.setContentTitle("Cache Cleaner").setContentText(message)
            .setSmallIcon(android.R.drawable.ic_menu_delete).build()
    }
}
