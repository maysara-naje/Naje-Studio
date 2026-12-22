package com.qelva.naje

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class NajeWorkService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        L10n.adopt(this)
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, Loc.pick("شغل ناجي بالخلفية", "Naje background work"), NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                }
            )
        }

        val text = intent?.getStringExtra("text")?.takeIf { it.isNotBlank() }
            ?: Loc.pick("رح نكمّل الشغل حتى لو طلعت من التطبيق", "We will keep working even if you leave the app")
        val openIntent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_naje)
            .setContentTitle(Loc.pick("ناجي عم يشتغل بالخلفية", "Naje is working in the background"))
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()

        val fgOk = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure { android.util.Log.w("NajeWork", "startForeground refused: ${it.javaClass.simpleName}") }.isSuccess
        if (!fgOk) {
            // Never leave a startForegroundService() call unanswered (that crashes the app on Android 12+).
            WorkKeeper.markStopped()
            stopSelf(startId)
            return START_NOT_STICKY
        }

        runCatching {
            val wl = wakeLock ?: getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "naje:work")
                .apply { setReferenceCounted(false) }
                .also { wakeLock = it }
            wl.acquire(WAKELOCK_TIMEOUT_MS)
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "naje_work"
        private const val NOTIFICATION_ID = 42
        private const val WAKELOCK_TIMEOUT_MS = 30L * 60L * 1000L
    }
}

object WorkKeeper {
    internal fun markStopped() { started = false; lastText = null }

    private fun isAppInForeground(ctx: Context): Boolean = runCatching {
        val info = android.app.ActivityManager.RunningAppProcessInfo()
        android.app.ActivityManager.getMyMemoryState(info)
        info.importance <= android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }.getOrDefault(false)

    @Volatile
    private var started = false
    @Volatile
    private var lastText: String? = null

    fun sync(ctx: Context, running: Boolean, text: String?) {
        val app = ctx.applicationContext
        if (running) {
            // Android 12+ forbids starting a foreground service while the app is in the background
            // (and the service would then crash the app); work resumes on the next foreground sync.
            if (!isAppInForeground(app)) return
            if (!started || text != lastText) {
                val intent = Intent(app, NajeWorkService::class.java).putExtra("text", text)
                runCatching {
                    ContextCompat.startForegroundService(app, intent)
                    started = true
                    lastText = text
                }
            }
        } else if (started) {
            runCatching { app.stopService(Intent(app, NajeWorkService::class.java)) }
            started = false
            lastText = null
        }
    }

    @Composable
    fun Watch() {
        val ctx = LocalContext.current
        val running = BgTasks.items.any { it.status == "running" } || ChatBusy.generating || LiveChats.anyRunning() || BgGenJobs.hasActive()
        val text = BgTasks.items.firstOrNull { it.status == "running" }?.let { it.title ?: it.request.take(60) }
        LaunchedEffect(running, text) {
            sync(ctx.applicationContext, running, text)
        }
    }
}
