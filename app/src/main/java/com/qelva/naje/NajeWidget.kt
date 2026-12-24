package com.qelva.naje

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews

/** Height the widget content needs at font scale 1.0 (ask bar + three buttons + three chat rows). */
internal const val WIDGET_CHAT_BASE_DP = 228

/**
 * Minimum widget height (dp) before the chat rows fit without clipping.
 * Text-driven rows grow with the system font scale, so the threshold does too.
 */
internal fun widgetChatRowsMinHeightDp(fontScale: Float): Int {
    val fs = if (fontScale.isFinite() && fontScale > 0f) fontScale.coerceIn(1f, 2f) else 1f
    return (WIDGET_CHAT_BASE_DP * fs).toInt()
}

/** Home-screen widget. RemoteViews only. Recent titles come from [ChatCache]. */
class NajeWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        // One broken widget must not abort the rest of the broadcast.
        for (id in appWidgetIds) runCatching { updateOne(context, appWidgetManager, id) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        runCatching { updateOne(context, appWidgetManager, appWidgetId) }
    }

    companion object {
        /** True when the launcher can pin the widget from inside the app. */
        fun canRequestPin(ctx: Context): Boolean = runCatching {
            android.os.Build.VERSION.SDK_INT >= 26 &&
                AppWidgetManager.getInstance(ctx)?.isRequestPinAppWidgetSupported == true
        }.getOrDefault(false)

        /** Asks the launcher to pin «أداة ناجي» on the home screen. */
        fun requestPin(ctx: Context): Boolean = runCatching {
            if (!canRequestPin(ctx)) return false
            AppWidgetManager.getInstance(ctx)
                .requestPinAppWidget(ComponentName(ctx, NajeWidget::class.java), null, null)
        }.getOrDefault(false)

        fun refresh(ctx: Context) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(ctx) ?: return
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, NajeWidget::class.java))
                for (id in ids) runCatching { updateOne(ctx, mgr, id) }
            }
        }

        internal fun updateOne(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val localized = L10n.wrap(ctx)
            val rtl = L10n.code(ctx) == "ar"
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
            val showChats = minH >= widgetChatRowsMinHeightDp(ctx.resources.configuration.fontScale)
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
