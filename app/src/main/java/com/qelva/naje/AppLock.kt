package com.qelva.naje

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy

/**
 * App lock uses the system credential screen (PIN, pattern, or biometrics — the device decides).
 * No extra permission and no extra library. Off by default, offered only when the device has a lock.
 * Cancel or failure leaves the cover up. There is no skip.
 */
object AppLock {
    const val BACKGROUND_LOCK_MS = 60_000L

    var enabled by mutableStateOf(false)
        private set
    var hideRecents by mutableStateOf(false)
        private set
    var locked by mutableStateOf(false)
        private set
    var sessionUnlocked by mutableStateOf(false)
    var pendingEnable by mutableStateOf(false)
    var hint by mutableStateOf<String?>(null)
        private set

    private var appCtx: Context? = null
    private var backgroundAt = 0L
    private var launcher: androidx.activity.result.ActivityResultLauncher<Intent>? = null

    fun deviceSecure(ctx: Context): Boolean {
        val km = ctx.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return runCatching { km.isDeviceSecure }.getOrDefault(false)
    }

    /**
     * More than [BACKGROUND_LOCK_MS] in the background relocks an unlocked session.
     * A missing background stamp (rotation) does not. A session that never unlocked always locks.
     */
    fun shouldRelock(enabled: Boolean, sessionUnlocked: Boolean, backgroundAt: Long, now: Long, thresholdMs: Long = BACKGROUND_LOCK_MS): Boolean {
        if (!enabled) return false
        if (!sessionUnlocked) return true
        if (backgroundAt <= 0L) return false
        return now - backgroundAt > thresholdMs
    }

    fun showCover(preview: Boolean): Boolean {
        if (preview || !enabled) return false
        return locked || !sessionUnlocked
    }

    fun hydrate(ctx: Context) {
        appCtx = ctx.applicationContext
        enabled = Prefs.appLock(ctx)
        hideRecents = Prefs.hideRecents(ctx)
        if (!enabled) {
            locked = false
            sessionUnlocked = true
        } else if (!sessionUnlocked) {
            // Fresh process (or never-unlocked session) with the lock on: start locked.
            // A live unlocked session in this process is kept: re-hydration on
            // rotation/recomposition must not relock (backgroundAt==0 would also
            // make shouldRelock return false, bypassing the cover).
            locked = true
        }
    }

    fun setEnabled(ctx: Context, v: Boolean) {
        enabled = v
        Prefs.setAppLock(ctx, v)
        if (!v) {
            locked = false
            sessionUnlocked = true
            pendingEnable = false
            hint = null
        }
    }

    fun setHideRecents(ctx: Context, v: Boolean) {
        hideRecents = v
        Prefs.setHideRecents(ctx, v)
    }

    fun onForeground(preview: Boolean) {
        if (preview) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (!shouldRelock(enabled, sessionUnlocked, backgroundAt, now)) {
            if (!enabled) locked = false
            backgroundAt = 0L
            return
        }
        sessionUnlocked = false
        locked = true
        backgroundAt = 0L
    }

    fun onBackground(activity: Activity?, preview: Boolean) {
        if (preview) return
        if (activity?.isChangingConfigurations == true) return
        backgroundAt = android.os.SystemClock.elapsedRealtime()
    }

    fun markUnlocked() {
        sessionUnlocked = true
        locked = false
        backgroundAt = 0L
        hint = null
    }

    fun onAuthResult(ok: Boolean) {
        val ctx = appCtx
        if (ok) {
            if (pendingEnable && ctx != null) setEnabled(ctx, true)
            pendingEnable = false
            markUnlocked()
        } else {
            pendingEnable = false
            if (enabled) {
                sessionUnlocked = false
                locked = true
            }
            hint = null
        }
    }

    fun bindLauncher(l: androidx.activity.result.ActivityResultLauncher<Intent>?) { launcher = l }

    /** @return false when the system will not show a credential screen. The cover stays. */
    @Suppress("DEPRECATION")
    fun launchConfirm(ctx: Context): Boolean {
        val km = ctx.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val title = if (Lang.en) "Unlock Naje" else "افتح ناجي"
        val sub = if (Lang.en) "Use your screen lock or biometrics to continue" else "استخدم قفل الشاشة أو البصمة للمتابعة"
        val intent = runCatching { km?.createConfirmDeviceCredentialIntent(title, sub) }.getOrNull()
        val launch = launcher
        if (intent == null || launch == null) {
            hint = if (Lang.en) "Set a screen lock in device settings, then tap Unlock" else "فعّل قفل الشاشة في إعدادات الجهاز، ثم اضغط افتح"
            return false
        }
        hint = null
        return runCatching { launch.launch(intent); true }.getOrDefault(false).also { ok ->
            if (!ok) hint = if (Lang.en) "Couldn't open the device lock screen" else "تعذّر فتح شاشة قفل الجهاز"
        }
    }

    fun secureNow(preview: Boolean): Boolean = !preview && (showCover(false) || hideRecents)

    @Composable
    fun Host(preview: Boolean) {
        val ctx = LocalContext.current
        val gate = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            onAuthResult(res.resultCode == Activity.RESULT_OK)
        }
        SideEffect { bindLauncher(gate) }
        DisposableEffect(gate) { onDispose { if (launcher === gate) bindLauncher(null) } }

        val secure = secureNow(preview)
        BotWindowSecureEffect(secure)
        val activity = ctx.findActivity()
        SideEffect {
            val window = activity?.window
            if (window != null) {
                if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                // Stuck FLAG_SECURE blocked screenshots forever after the feature was turned off.
                // Only clear when no other tracked holder (e.g. an open vault/secure sheet) still needs it.
                else if (BotSecureWindowTracker.activeCount(window) == 0) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            if (!preview && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activity != null) {
                activity.setRecentsScreenshotEnabled(!secure)
            }
        }
        if (showCover(preview)) Cover(ctx)
    }

    @Composable
    private fun Cover(ctx: Context) {
        Dialog(
            onDismissRequest = { /* cancel keeps the cover; no bypass */ },
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
                securePolicy = SecureFlagPolicy.SecureOn,
            ),
        ) {
            BackHandler { }
            Box(
                Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f)).testTag("app_lock_cover"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .padding(horizontal = 28.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .najeGlass(28.dp, 12.dp)
                        .padding(horizontal = 24.dp, vertical = 28.dp)
                        .heightIn(min = 220.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Outlined.Lock, null, Modifier.size(36.dp), tint = Ink)
                    Text(
                        if (Lang.en) "App lock" else "قفل التطبيق",
                        color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 12.dp).heightIn(min = 32.dp),
                    )
                    Text(
                        if (Lang.en) "App lock is on. Use your screen lock or biometrics to continue"
                        else "قفل التطبيق شغّال. استخدم قفل الشاشة أو البصمة للمتابعة",
                        color = Muted, fontSize = 14.sp, lineHeight = 22.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp).heightIn(min = 44.dp),
                    )
                    hint?.let { Text(it, color = Ink, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp)) }
                    Button(
                        { launchConfirm(ctx) },
                        Modifier.fillMaxWidth().padding(top = 18.dp).heightIn(min = 52.dp).testTag("app_lock_open"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = androidx.compose.material3.MaterialTheme.colorScheme.background),
                    ) { Text(if (Lang.en) "Unlock" else "افتح", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                }
            }
        }
    }

    @Composable
    fun SettingsSection(preview: Boolean) {
        val ctx = LocalContext.current
        val offer = preview || deviceSecure(ctx)
        SetLabel(if (Lang.en) "Privacy" else "الخصوصية")
        SetCard {
            if (offer) {
                AppearanceToggle(
                    if (Lang.en) "App lock" else "قفل التطبيق",
                    if (Lang.en) "Ask for the device lock when Naje opens" else "اطلب قفل الجهاز عند فتح ناجي",
                    Icons.Outlined.Lock,
                    enabled,
                    "app_lock_toggle",
                ) { want ->
                    if (!want) setEnabled(ctx, false)
                    else if (preview) { setEnabled(ctx, true); markUnlocked() }
                    else {
                        pendingEnable = true
                        if (!launchConfirm(ctx)) pendingEnable = false
                    }
                }
                SetDivider()
            }
            AppearanceToggle(
                if (Lang.en) "Hide content in Recents" else "إخفاء المحتوى في المهام الأخيرة",
                if (Lang.en) "Blank the app preview in the recent-apps list" else "أخفِ معاينة التطبيق من قائمة التطبيقات الأخيرة",
                Icons.Outlined.VisibilityOff,
                hideRecents,
                "hide_recents_toggle",
            ) { setHideRecents(ctx, it) }
        }
    }
}
