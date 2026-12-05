package com.qelva.naje

import android.content.Context

/**
 * Central sign-out wipe (dec3-fix/android-MainActivity-151 finding #3).
 * Every in-memory flag and every per-user on-device cache listed here belongs to
 * the previous account and must not leak into the next one on a shared device.
 * Theme / motion / haptics / text-scale preferences are device-level and stay.
 */
object SessionCleanup {
    fun clearAll(ctx: Context) {
        val app = ctx.applicationContext
        runCatching { Backend.auth?.signOut() }
        UserFlags.clear()
        Caps.clear()
        LiveBalance.clear()
        Billing.wallet.value = null
        Billing.status.value = null
        Billing.busy.value = null
        BotFeatureFlags.clear()
        BotUsageAlertBadge.clear()
        AgentUiFlags.clear()
        TempChat.on = false
        DeepLinkTarget.value = null
        DeepLink.pending.value = null
        BotApprovalDeepLink.pending.value = null
        OpenStudio.id = null
        CurrentChat.id = null
        CurrentChat.title = ""
        RunsDot.has = false
        BuildPub.project = null
        BuildPub.chatKey = ""
        BuildPub.html = null
        BuildPub.name = null
        BuildPub.sheet = null
        BuildPub.toast = null
        BuildPub.working = false
        BuildPub.chatPrompt = null
        BuildView.tab = "chat"
        BuildView.reset++
        BuildView.url = null
        BuildView.title = null
        BuildView.workspace = null
        SpendGuard.clear()
        LastChat.clear(app)
        Local.clearUserData(app)
        ChatCache.clear(app)
        ChatArchive.clear(app)
        BrandStore.clearAll(app)
        Prefs.clearUserData(app)
    }
}
