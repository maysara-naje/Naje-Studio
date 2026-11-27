package com.qelva.naje

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** FCM on the same Firebase project as the web: tokens live in users/{uid}.fcmTokens, which sendFcmPushToUsers reads. */
object Push {
    const val CHANNEL = "naje_jobs"
    const val CH_RUNS = "naje_runs"
    const val CH_BALANCE = "naje_balance"
    const val CH_OFFERS = "naje_offers"
    const val CH_APPROVALS = "naje_approvals"

    /** DETAILS #166 — channel names in Arabic and English. */
    fun channel(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        fun mk(id: String, ar: String, en: String, importance: Int = NotificationManager.IMPORTANCE_DEFAULT) {
            nm.createNotificationChannel(NotificationChannel(id, if (Lang.en) en else ar, importance))
        }
        mk(CHANNEL, "يعمل في الخلفية", "Running in background")
        mk(CH_RUNS, "تشغيلات جاهزة", "Runs finished")
        mk(CH_BALANCE, "رصيد النقاط", "Points balance")
        mk(CH_OFFERS, "عروض ناجي", "Naje offers")
        mk(CH_APPROVALS, "موافقات ناجي بوت", "Naje Bot approvals", NotificationManager.IMPORTANCE_HIGH)
    }

    /** DETAILS #169 — quiet hours 23:00–08:00 local (Asia/Hebron on device). */
    fun inQuietHours(): Boolean {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return h >= 23 || h < 8
    }

    suspend fun register(token: String? = null) { val uid = Backend.uid ?: return
        val t = token ?: runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull() ?: return
        val cur = runCatching { Backend.fsGet("users", uid).optJSONArray("fcmTokens") }.getOrNull() ?: JSONArray()
        if ((0 until cur.length()).any { cur.optString(it) == t }) return
        cur.put(t)
        while (cur.length() > 8) cur.remove(0)
        runCatching { Backend.fsPatch("users", uid, JSONObject().put("fcmTokens", cur)) } }

    fun buildLaunchIntent(
        ctx: Context,
        link: String?,
        kind: String? = null,
        approvalId: String? = null,
        botId: String? = null,
        taskId: String? = null,
    ): Intent {
        val isApproval = BotApprovalDeepLink.isApprovalNotification(kind, link, approvalId)
        val effectiveLink = link?.takeIf { it.isNotBlank() }
            ?: if (isApproval && !approvalId.isNullOrBlank()) BotApprovalDeepLink.buildLink(approvalId, botId, taskId) else null
        return Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply {
                effectiveLink?.let { putExtra("naje_link", it) }
                if (isApproval) {
                    putExtra("kind", kind ?: "approval_needed")
                    approvalId?.takeIf { it.isNotBlank() }?.let { putExtra(BotApprovalDeepLink.EXTRA_APPROVAL_ID, it) }
                    botId?.takeIf { it.isNotBlank() }?.let { putExtra(BotApprovalDeepLink.EXTRA_BOT_ID, it) }
                    taskId?.takeIf { it.isNotBlank() }?.let { putExtra(BotApprovalDeepLink.EXTRA_TASK_ID, it) }
                }
            }
    }

    fun show(
        ctx: Context,
        title: String,
        body: String,
        link: String?,
        kind: String? = null,
        approvalId: String? = null,
        botId: String? = null,
        taskId: String? = null,
    ) {
        channel(ctx)
        val isApproval = BotApprovalDeepLink.isApprovalNotification(kind, link, approvalId)
        val ch = when {
            isApproval -> CH_APPROVALS
            kind == "balance" || kind == "low_balance" -> CH_BALANCE
            kind == "offer" || kind == "offers" -> CH_OFFERS
            kind == "run" || kind == "job" || kind == "ad" -> CH_RUNS
            else -> CHANNEL
        }
        // DETAILS #153 — honour per-type prefs when set
        val prefs = ctx.getSharedPreferences("naje", 0)
        val allowed = when (ch) {
            CH_RUNS -> prefs.getBoolean("pref_notify_runs", true)
            CH_BALANCE -> prefs.getBoolean("pref_notify_balance", true)
            CH_OFFERS -> prefs.getBoolean("pref_notify_offers", true)
            else -> prefs.getBoolean("pref_notify_realtime", true)
        }
        if (!allowed) return
        val i = buildLaunchIntent(ctx, link, kind, approvalId, botId, taskId)
        val notifKey = approvalId?.takeIf { it.isNotBlank() } ?: link ?: title
        val pi = PendingIntent.getActivity(ctx, notifKey.hashCode(), i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val safeTitle = sanitizeBotCopy(title).ifBlank { title }
        val safeBody = sanitizeBotCopy(body).ifBlank { body }
        val b = NotificationCompat.Builder(ctx, ch)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setAutoCancel(true)
            .setContentIntent(pi)
        if (isApproval) b.setPriority(NotificationCompat.PRIORITY_HIGH)
        if (inQuietHours()) b.setSilent(true)
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(notifKey.hashCode(), b.build())
    }
}

class NajeMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        // FCM can kill the process as soon as this returns. Finish the write here; the thread is already a background one.
        kotlinx.coroutines.runBlocking { kotlinx.coroutines.withTimeoutOrNull(12_000) { Push.register(token) } }
    }
    override fun onMessageReceived(m: RemoteMessage) {
        val title = m.notification?.title ?: m.data["title"] ?: applicationInfo.loadLabel(packageManager).toString()
        val body = m.notification?.body ?: m.data["body"] ?: ""
        val link = m.data["link"] ?: m.data["url"]
        val kind = m.data["kind"] ?: m.data["type"]
        val approvalId = m.data["approvalId"] ?: m.data["approval_id"]
        val botId = m.data["botId"] ?: m.data["bot_id"]
        val taskId = m.data["taskId"] ?: m.data["task_id"]
        Push.show(this, title, body, link, kind, approvalId = approvalId, botId = botId, taskId = taskId)
    }
}
