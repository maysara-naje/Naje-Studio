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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

/** FCM on the same Firebase project as the web: tokens live in users/{uid}.fcmTokens, which sendFcmPushToUsers reads. */
object Push {
    const val CHANNEL = "naje_jobs"
    fun channel(ctx: Context) { (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
        .createNotificationChannel(NotificationChannel(CHANNEL, ctx.getString(R.string.bg_list), NotificationManager.IMPORTANCE_DEFAULT)) }
    suspend fun register(token: String? = null) { val uid = Backend.uid ?: return
        val t = token ?: runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull() ?: return
        val cur = runCatching { Backend.fsGet("users", uid).optJSONArray("fcmTokens") }.getOrNull() ?: JSONArray()
        if ((0 until cur.length()).any { cur.optString(it) == t }) return
        cur.put(t); runCatching { Backend.fsPatch("users", uid, JSONObject().put("fcmTokens", cur)) } }
    fun show(ctx: Context, title: String, body: String, link: String?) { channel(ctx)
        val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP).apply { link?.let { putExtra("naje_link", it) } }
        val pi = PendingIntent.getActivity(ctx, (link ?: title).hashCode(), i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.mipmap.ic_launcher).setContentTitle(title).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body)).setAutoCancel(true).setContentIntent(pi).build()
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify((link ?: title).hashCode(), n) }
}

class NajeMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) { CoroutineScope(Dispatchers.IO).launch { Push.register(token) } }
    override fun onMessageReceived(m: RemoteMessage) {
        val title = m.notification?.title ?: m.data["title"] ?: applicationInfo.loadLabel(packageManager).toString()
        val body = m.notification?.body ?: m.data["body"] ?: ""
        Push.show(this, title, body, m.data["link"] ?: m.data["url"])
    }
}
