package com.vansh.awaretrigger

import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        renderUI()
    }

    private fun hasUsageStats(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun renderUI() {
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasUsage = hasUsageStats()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D0F12"))
            setPadding(64, 120, 64, 64)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val title = TextView(this).apply {
            text = "Aware Trigger"
            textSize = 26f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 16)
        }

        val sub = TextView(this).apply {
            text = "1. Grant both permissions below\n2. Lock & unlock your phone to test"
            textSize = 14f
            setTextColor(Color.parseColor("#9CA3AF"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 60)
        }

        val btnOverlay = Button(this).apply {
            text = if (hasOverlay) "✓ Overlay Permission Granted" else "1. Enable Display Over Other Apps"
            setBackgroundColor(if (hasOverlay) Color.parseColor("#14532D") else Color.parseColor("#1F2937"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        }

        val btnUsage = Button(this).apply {
            text = if (hasUsage) "✓ Usage Access Granted" else "2. Enable Usage Data Access"
            setBackgroundColor(if (hasUsage) Color.parseColor("#14532D") else Color.parseColor("#1F2937"))
            setTextColor(Color.WHITE)
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = 32
            layoutParams = lp
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }

        val btnStart = Button(this).apply {
            text = "Start Awareness Shield"
            setBackgroundColor(Color.parseColor("#2563EB"))
            setTextColor(Color.WHITE)
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = 64
            layoutParams = lp
            setOnClickListener {
                if (hasOverlay && hasUsage) {
                    val svc = Intent(this@MainActivity, AwareService::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc) else startService(svc)
                    finish()
                }
            }
        }

        root.addView(title)
        root.addView(sub)
        root.addView(btnOverlay, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        root.addView(btnUsage)
        root.addView(btnStart)
        setContentView(root)
    }
}
