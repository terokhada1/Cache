package com.terokhada.cachecleaner

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("cleaner", MODE_PRIVATE) }
    private lateinit var status: TextView
    private var apps: List<ApplicationInfo> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 32, 28, 24) }
        status = TextView(this).apply { textSize = 16f; text = "Root status: not checked\nSelected apps: 0\nAuto clean interval: 10 minutes" }
        val check = Button(this).apply { text = "Check root permission"; setOnClickListener { checkRoot() } }
        val choose = Button(this).apply { text = "Choose apps"; setOnClickListener { chooseApps() } }
        val start = Button(this).apply { text = "Start 10-minute auto clean"; setOnClickListener { startCleaner() } }
        val stop = Button(this).apply { text = "Stop auto clean"; setOnClickListener { stopService(Intent(this@MainActivity, CleanerService::class.java)); status.text = "Auto clean stopped" } }
        val history = Button(this).apply { text = "Show cleaning history"; setOnClickListener { showHistory() } }
        listOf(status, check, choose, start, stop, history).forEach { layout.addView(it) }
        setContentView(layout)
        updateCount()
    }

    private fun checkRoot() {
        Thread {
            val ok = try { val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id")); val out = BufferedReader(InputStreamReader(p.inputStream)).readText(); p.waitFor() == 0 && out.contains("uid=0") } catch (_: Exception) { false }
            runOnUiThread { status.text = "Root permission: ${if (ok) "available" else "not available / not granted"}\nSelected apps: ${selected().size}\nInterval: 10 minutes" }
        }.start()
    }

    private fun chooseApps() {
        apps = packageManager.getInstalledApplications(0).filter { it.packageName != packageName }.sortedBy { packageManager.getApplicationLabel(it).toString().lowercase() }
        val names = apps.map { packageManager.getApplicationLabel(it).toString() }.toTypedArray()
        val chosen = apps.map { selected().contains(it.packageName) }.toBooleanArray()
        AlertDialog.Builder(this).setTitle("Select apps (cache only)").setMultiChoiceItems(names, chosen) { _, which, checked -> chosen[which] = checked }
            .setPositiveButton("Save") { _, _ -> prefs.edit().putStringSet("packages", apps.indices.filter { chosen[it] }.map { apps[it].packageName }.toSet()).apply(); updateCount() }
            .setNegativeButton("Cancel", null).show()
    }

    private fun selected(): Set<String> = prefs.getStringSet("packages", emptySet())?.toSet() ?: emptySet()
    private fun updateCount() { status.text = "Selected apps: ${selected().size}\nAuto clean interval: 10 minutes\nRoot permission must be granted when prompted." }
    private fun startCleaner() {
        if (selected().isEmpty()) { status.text = "Please choose at least one app first."; return }
        prefs.edit().putBoolean("auto_enabled", true).apply()
        val i = Intent(this, CleanerService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        status.text = "Auto cleaner started. It checks every 10 minutes while Android keeps the service running."
    }
    private fun showHistory() {
        val entries = prefs.getString("history", "No cleaning history yet.") ?: "No cleaning history yet."
        AlertDialog.Builder(this).setTitle("Cleaning history").setMessage(entries).setPositiveButton("OK", null).show()
    }
}
