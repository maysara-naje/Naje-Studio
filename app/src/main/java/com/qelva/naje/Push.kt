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
    const val CH_ROUTINES = "naje_routines"
    const val CH_TASKS = "naje_tasks"
    const val CH_CHANNELS = "naje_bot_channels"
    const val ACTION_COPY_REPLY = "com.qelva.naje.action.COPY_REPLY"
    const val EXTRA_NOTIFICATION_KEY = "notification_key"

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
        mk(CH_ROUTINES, "روتينات ناجي بوت", "Naje Bot routines")
        mk(CH_TASKS, "مهام ناجي بوت", "Naje Bot tasks")
        mk(CH_CHANNELS, "قنوات ناجي بوت", "Naje Bot channels")
    }

    /** DETAILS #169 — quiet hours 23:00–08:00 local (Asia/Hebron on device). */
    fun inQuietHours(): Boolean {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return h >= 23 || h < 8
    }

    /** Smart quiet hours (P09-06): honors user-configured window & urgent bypass when set. */
    fun inQuietHours(ctx: Context?, urgent: Boolean = false): Boolean {
        if (ctx == null || !BotNotificationPrefs.isCustomized(ctx)) {
            return if (urgent) false else inQuietHours()
        }
        val settings = BotNotificationPrefs.load(ctx)
        val cal = Calendar.getInstance()
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return settings.quietHours.shouldQuietAt(minuteOfDay, urgent = urgent)
    }

    suspend fun register(token: String? = null) { val uid = Backend.uid ?: return
        val t = token ?: runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull() ?: return
        val doc = runCatching { Backend.fsGet("users", uid) }.getOrNull() ?: return // never write on read failure: a blank array would wipe other devices
        val cur = doc.optJSONArray("fcmTokens") ?: JSONArray()
        if ((0 until cur.length()).any { cur.optString(it) == t }) return
        cur.put(t)
        while (cur.length() > 8) cur.remove(0)
        runCatching { Backend.fsPatch("users", uid, JSONObject().put("fcmTokens", cur)) } }

    /** Remove this device's FCM token before Auth sign-out so the previous user stops getting pushes. */
    suspend fun unregister(uid: String) {
        val t = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull() ?: return
        val doc = runCatching { Backend.fsGet("users", uid) }.getOrNull() ?: return
        val cur = doc.optJSONArray("fcmTokens") ?: return
        val next = fcmTokensMinus(cur, t)
        if (next.length() == cur.length()) return
        runCatching { Backend.fsPatch("users", uid, JSONObject().put("fcmTokens", next)) }
    }

    /** Pure helper: fcmTokens with [drop] removed (blank entries dropped too). */
    fun fcmTokensMinus(cur: JSONArray, drop: String): JSONArray {
        val next = JSONArray()
        for (i in 0 until cur.length()) { val v = cur.optString(i); if (v.isNotBlank() && v != drop) next.put(v) }
        return next
    }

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
        urgent: Boolean = false,
    ) {
        channel(ctx)
        val isApproval = BotApprovalDeepLink.isApprovalNotification(kind, link, approvalId)
        val botCategory = BotNotificationPrefs.resolveCategory(kind, link, approvalId)
        val botSettings = BotNotificationPrefs.load(ctx)
        val isUrgent = BotNotificationPrefs.isUrgentNotification(kind, link, approvalId, urgentFlag = urgent)
        val ch = when {
            isApproval -> CH_APPROVALS
            botCategory == BotNotificationCategory.ROUTINES -> CH_ROUTINES
            botCategory == BotNotificationCategory.TASKS -> CH_TASKS
            botCategory == BotNotificationCategory.CHANNELS ||
                botCategory == BotNotificationCategory.VOICE_MEMOS ||
                botCategory == BotNotificationCategory.DIGEST -> CH_CHANNELS
            kind == "balance" || kind == "low_balance" -> CH_BALANCE
            kind == "offer" || kind == "offers" -> CH_OFFERS
            kind == "run" || kind == "job" || kind == "ad" -> CH_RUNS
            else -> CHANNEL
        }
        // DETAILS #153 & P09-06 — honour per-type & bot category prefs when set
        val prefs = ctx.getSharedPreferences("naje", 0)
        val allowed = if (botCategory != null) {
            botSettings.isCategoryEnabled(botCategory) && (isApproval || prefs.getBoolean("pref_notify_realtime", true))
        } else when (ch) {
            CH_RUNS -> prefs.getBoolean("pref_notify_runs", true)
            CH_BALANCE -> prefs.getBoolean("pref_notify_balance", true)
            CH_OFFERS -> prefs.getBoolean("pref_notify_offers", true)
            else -> prefs.getBoolean("pref_notify_realtime", true)
        }
        if (!allowed) return
        val safeTitle = sanitizeBotCopy(title).ifBlank { if (Lang.en) "NAJE" else "ناجي" }
        val safeBody = sanitizeBotCopy(body)
        val quietNow = inQuietHours(ctx, urgent = isUrgent)
        if (quietNow && botCategory != null && !isUrgent && botSettings.quietHours.deferNonUrgent) {
            BotNotificationPrefs.enqueueDeferred(ctx, safeTitle, safeBody, botCategory.wire, link)
            return
        }
        val i = buildLaunchIntent(ctx, link, kind, approvalId, botId, taskId)
        val notifKey = approvalId?.takeIf { it.isNotBlank() } ?: link ?: title
        val pi = PendingIntent.getActivity(ctx, notifKey.hashCode(), i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = NotificationCompat.Builder(ctx, ch)
            .setSmallIcon(R.drawable.ic_stat_naje)
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setAutoCancel(true)
            .setContentIntent(pi)
        if (isApproval || isUrgent) b.setPriority(NotificationCompat.PRIORITY_HIGH)
        if (ch == CH_RUNS) {
            b.addAction(0, if (Lang.en) "Open" else "فتح", pi)
            if (safeBody.isNotBlank()) {
                ctx.getSharedPreferences("naje_push_actions", 0).edit().putString(notifKey, safeBody).apply()
                val copyIntent = Intent(ctx, PushActionReceiver::class.java).setAction(ACTION_COPY_REPLY).putExtra(EXTRA_NOTIFICATION_KEY, notifKey)
                val copyPi = PendingIntent.getBroadcast(ctx, notifKey.hashCode() xor 0x51f15e, copyIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                b.addAction(0, if (Lang.en) "Copy reply" else "نسخ الرد", copyPi)
            }
        }
        if (botCategory != null && botSettings.groupSimilar) b.setGroup("com.qelva.naje.bot.$ch")
        if (quietNow) b.setSilent(true)
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(notifKey.hashCode(), b.build())
    }
}

class PushActionReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Push.ACTION_COPY_REPLY) return
        val key = intent.getStringExtra(Push.EXTRA_NOTIFICATION_KEY) ?: return
        val prefs = ctx.getSharedPreferences("naje_push_actions", 0)
        val reply = prefs.getString(key, null) ?: return
        val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Naje", reply))
        prefs.edit().remove(key).apply()
        android.widget.Toast.makeText(ctx, if (Lang.en) "Reply copied" else "تم نسخ الرد", android.widget.Toast.LENGTH_SHORT).show()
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
        val kind = m.data["kind"] ?: m.data["category"] ?: m.data["type"]
        val approvalId = m.data["approvalId"] ?: m.data["approval_id"]
        val botId = m.data["botId"] ?: m.data["bot_id"]
        val taskId = m.data["taskId"] ?: m.data["task_id"]
        val urgent = m.data["urgent"]?.equals("true", ignoreCase = true) == true ||
            m.data["priority"]?.equals("urgent", ignoreCase = true) == true
        Push.show(this, title, body, link, kind, approvalId = approvalId, botId = botId, taskId = taskId, urgent = urgent)
    }
}
