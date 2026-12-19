package com.terokhada.cachecleaner

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val enabled = context.getSharedPreferences("cleaner", Context.MODE_PRIVATE)
            .getBoolean("auto_enabled", false)
        if (!enabled) return
        val serviceIntent = Intent(context, CleanerService::class.java)
        try {
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(serviceIntent)
            else context.startService(serviceIntent)
        } catch (_: Exception) {
            // Android/OEM background-start limits may prevent automatic restart.
        }
    }
}
