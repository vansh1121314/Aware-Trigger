package com.vansh.awaretrigger

import android.app.*
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

class AwareService : Service() {
    private lateinit var wm: WindowManager
    private var pillView: TextView? = null
    private var gateView: View? = null
    private var sessionStart = System.currentTimeMillis()
    private var currentIntention = "Check"
    private val handler = Handler(Looper.getMainLooper())

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_USER_PRESENT -> {
                    sessionStart = System.currentTimeMillis()
                    showUnlockGate()
                }
                Intent.ACTION_SCREEN_OFF -> {
                    removeGate()
                }
            }
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            updatePill()
            handler.postDelayed(this, 5000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundNotif()
        createPill()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        registerReceiver(screenReceiver, filter)
        handler.post(ticker)
        showUnlockGate()
    }

    private fun startForegroundNotif() {
        val channelId = "aware_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(channelId, "Aware Trigger", NotificationManager.IMPORTANCE_MIN)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
        val notif = Notification.Builder(this, channelId)
            .setContentTitle("Aware Trigger Active")
            .setContentText("Monitoring intention & screen time")
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .build()
        startForeground(101, notif)
    }

    private fun createPill() {
        pillView = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.WHITE)
            setPadding(24, 8, 24, 8)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC111827"))
                cornerRadius = 40f
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 95
        }
        wm.addView(pillView, params)
    }

    private fun updatePill() {
        val stats = getTodayStats()
        val sessionMin = ((System.currentTimeMillis() - sessionStart) / 60000).toInt()
        val totalMin = (stats.totalMs / 60000).toInt()
        val h = totalMin / 60
        val m = totalMin % 60
        val todayStr = if (h > 0) "${h}h ${m}m" else "${m}m"

        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val isNight = hour >= 23 || hour < 6

        val bgColor = when {
            isNight || sessionMin >= 20 -> "#DC7F1D1D"
            sessionMin >= 10 -> "#DC78350F"
            else -> "#CC111827"
        }
        (pillView?.background as? GradientDrawable)?.setColor(Color.parseColor(bgColor))
        pillView?.text = "Today: $todayStr  •  Now: ${sessionMin}m  •  $currentIntention"
    }

    private fun showUnlockGate() {
        if (gateView != null) return
        val stats = getTodayStats()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val isNight = hour >= 23 || hour < 6

        val overlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F5090B0E"))
            setPadding(56, 140, 56, 80)
            gravity = Gravity.CENTER_VERTICAL
        }

        if (isNight) {
            overlay.addView(TextView(this).apply {
                text = "🌙 LATE NIGHT CHECK — Protect your sleep & tomorrow's energy"
                textSize = 13f
                setTextColor(Color.parseColor("#FCA5A5"))
                setPadding(0, 0, 0, 24)
            })
        }

        overlay.addView(TextView(this).apply {
            text = "Why did you open your phone?"
            textSize = 24f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 12)
        })

        val totalMin = (stats.totalMs / 60000).toInt()
        overlay.addView(TextView(this).apply {
            text = "Total Screen Time Today: ${totalMin / 60}h ${totalMin % 60}m"
            textSize = 14f
            setTextColor(Color.parseColor("#9CA3AF"))
            setPadding(0, 0, 0, 48)
        })

        val options = listOf(
            Triple("Study / Work / Goals", "Stay locked in", "Study"),
            Triple("YouTube", formatApp(stats.ytMs, stats.ytOpens), "YouTube"),
            Triple("WhatsApp", formatApp(stats.waMs, stats.waOpens), "WhatsApp"),
            Triple("Timepass / Reddit", formatApp(stats.redditMs, stats.redditOpens), "Timepass"),
            Triple("News / Quick Info", "In & out fast", "News")
        )

        for ((label, subtext, tag) in options) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(40, 32, 40, 32)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#161B22"))
                    cornerRadius = 28f
                    setStroke(2, Color.parseColor("#262D38"))
                }
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.bottomMargin = 24
                layoutParams = lp
                setOnClickListener {
                    currentIntention = tag
                    updatePill()
                    removeGate()
                }
            }
            card.addView(TextView(this).apply {
                text = label
                textSize = 17f
                setTextColor(Color.WHITE)
            })
            card.addView(TextView(this).apply {
                text = subtext
                textSize = 13f
                setTextColor(Color.parseColor("#60A5FA"))
            })
            overlay.addView(card)
        }

        val putDownBtn = TextView(this).apply {
            text = "Put Phone Down (Don't need it)"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#34D399"))
            setPadding(32, 36, 32, 36)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#064E3B"))
                cornerRadius = 28f
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = 20
            layoutParams = lp
            setOnClickListener {
                removeGate()
                val home = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(home)
            }
        }
        overlay.addView(putDownBtn)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        gateView = overlay
        wm.addView(gateView, params)
    }

    private fun removeGate() {
        gateView?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
            gateView = null
        }
    }

    private fun formatApp(ms: Long, opens: Int): String {
        val m = (ms / 60000).toInt()
        return "${m}m today  •  opened ${opens}x"
    }

    data class TodayStats(
        val totalMs: Long,
        val ytMs: Long, val ytOpens: Int,
        val waMs: Long, val waOpens: Int,
        val redditMs: Long, val redditOpens: Int
    )

    private fun getTodayStats(): TodayStats {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
        }
        val start = cal.timeInMillis
        val now = System.currentTimeMillis()

        val aggregated = usm.queryAndAggregateUsageStats(start, now)
        var total = 0L
        for ((pkg, stat) in aggregated) {
            if (!pkg.contains("launcher") && !pkg.contains("systemui")) {
                total += stat.totalTimeInForeground
            }
        }
        val ytMs = aggregated["com.google.android.youtube"]?.totalTimeInForeground ?: 0L
        val waMs = aggregated["com.whatsapp"]?.totalTimeInForeground ?: 0L
        val redditMs = aggregated["com.reddit.frontpage"]?.totalTimeInForeground ?: 0L

        var ytOpens = 0; var waOpens = 0; var redditOpens = 0
        val events = usm.queryEvents(start, now)
        val ev = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            if (ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                when (ev.packageName) {
                    "com.google.android.youtube" -> ytOpens++
                    "com.whatsapp" -> waOpens++
                    "com.reddit.frontpage" -> redditOpens++
                }
            }
        }
        return TodayStats(total, ytMs, ytOpens, waMs, waOpens, redditMs, redditOpens)
    }

    override fun onDestroy() {
        unregisterReceiver(screenReceiver)
        handler.removeCallbacks(ticker)
        removeGate()
        pillView?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
