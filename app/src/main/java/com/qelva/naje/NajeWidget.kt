package com.qelva.naje

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews

/** Home-screen widget. RemoteViews only. Recent titles come from [ChatCache]. */
class NajeWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateOne(context, appWidgetManager, id)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        updateOne(context, appWidgetManager, appWidgetId)
    }

    companion object {
        private const val CHAT_MIN_DP = 150

        fun refresh(ctx: Context) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(ctx) ?: return
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, NajeWidget::class.java))
                for (id in ids) updateOne(ctx, mgr, id)
            }
        }

        internal fun updateOne(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val localized = L10n.wrap(ctx)
            val rtl = L10n.code(ctx) != "en"
            val views = RemoteViews(ctx.packageName, R.layout.widget_naje)
            views.setInt(R.id.widget_root, "setLayoutDirection", if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR)
            views.setTextViewText(R.id.widget_ask, localized.getString(R.string.sys_widget_ask))
            views.setTextViewText(R.id.widget_voice, localized.getString(R.string.sys_widget_voice))
            views.setTextViewText(R.id.widget_camera, localized.getString(R.string.sys_widget_camera))
            views.setTextViewText(R.id.widget_new, localized.getString(R.string.sys_widget_new))
            views.setOnClickPendingIntent(R.id.widget_ask, pending(ctx, id, 1, "naje://chat?new=1", "chat"))
            views.setOnClickPendingIntent(R.id.widget_voice, pending(ctx, id, 2, "naje://voice", "voice"))
            views.setOnClickPendingIntent(R.id.widget_camera, pending(ctx, id, 3, "naje://chat?camera=1", "camera"))
            views.setOnClickPendingIntent(R.id.widget_new, pending(ctx, id, 4, "naje://chat?new=1", "chat"))

            val opts = mgr.getAppWidgetOptions(id)
            val minH = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
            val showChats = minH >= CHAT_MIN_DP
            val rows = if (showChats) {
                ChatCache.index(ctx).filterNot { ChatArchive.isLocalArchived(ctx, it.id) }.sortedByDescending { it.at }.filter { it.title.isNotBlank() }.take(3)
            } else emptyList()
            val slots = intArrayOf(R.id.widget_chat_0, R.id.widget_chat_1, R.id.widget_chat_2)
            if (rows.isEmpty()) {
                views.setViewVisibility(R.id.widget_chats, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_chats, View.VISIBLE)
                slots.forEachIndexed { i, slot ->
                    val row = rows.getOrNull(i)
                    if (row == null) {
                        views.setViewVisibility(slot, View.GONE)
                    } else {
                        views.setViewVisibility(slot, View.VISIBLE)
                        views.setTextViewText(slot, row.title)
                        views.setOnClickPendingIntent(slot, pending(ctx, id, 5 + i, SystemEntry.chatLink(row.id, row.type), "chat"))
                    }
                }
            }
            mgr.updateAppWidget(id, views)
        }

        private fun pending(ctx: Context, widgetId: Int, slot: Int, link: String, screen: String): PendingIntent {
            val intent = SystemEntry.viewIntent(ctx, link, screen)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return PendingIntent.getActivity(ctx, widgetId * 16 + slot, intent, flags)
        }
    }
}
