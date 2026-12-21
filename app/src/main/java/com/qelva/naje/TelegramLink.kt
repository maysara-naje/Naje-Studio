package com.qelva.naje

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject

private const val telegramEndpoint = "/api/naje-telegram"

internal const val TELEGRAM_POLL_BASE_MS = 2_000L
internal const val TELEGRAM_POLL_MAX_BACKOFF_MS = 8_000L
internal const val TELEGRAM_POLL_MAX_WAITING_MS = 6L * 60L * 1000L

internal fun checkedNajeTelegramUrl(value: String): String? = value.takeIf {
    Regex("https://t\\.me/[A-Za-z0-9_]{2,29}[bB][oO][tT]\\?start=[A-Za-z0-9_-]{43}").matches(it)
}

internal data class TelegramLinkStatus(val state: String, val account: String, val confirmationId: String, val url: String?) {
    companion object {
        fun read(json: JSONObject): TelegramLinkStatus? {
            val state = json.optString("state")
            if (state !in setOf("idle", "waiting", "confirm", "linked")) return null
            val account = json.optString("username").takeIf { it.isNotBlank() }?.let { "@$it" } ?: json.optString("telegramId")
            return TelegramLinkStatus(state, account, json.optString("confirmationId"), checkedNajeTelegramUrl(json.optString("url")))
        }
        val preview = TelegramLinkStatus("idle", "", "", null)
    }
}

internal enum class TelegramLinkNotice {
    None,
    ConfirmArrived,
    StillWaiting,
    Expired,
}

internal enum class TelegramLinkUpdateSource {
    Initial,
    Poll,
    ManualCheck,
    Action,
}

internal data class TelegramLinkTransition(
    val notice: TelegramLinkNotice,
    val announceConfirm: Boolean,
    val resetWaitingTimer: Boolean,
)

internal sealed interface TelegramPollFetchResult {
    data class Value(val status: TelegramLinkStatus) : TelegramPollFetchResult
    data object Stale : TelegramPollFetchResult
    data object Failed : TelegramPollFetchResult
}

internal fun telegramPollDelayMs(failStreak: Int): Long {
    val shift = failStreak.coerceIn(0, 2)
    return (TELEGRAM_POLL_BASE_MS shl shift).coerceAtMost(TELEGRAM_POLL_MAX_BACKOFF_MS)
}

internal fun shouldPollTelegramState(state: String?): Boolean =
    state == "waiting" || state == "confirm"

internal fun shouldContinueTelegramPoll(
    state: String?,
    waitingElapsedMs: Long,
    preview: Boolean = false,
): Boolean {
    if (preview) return false
    return when (state) {
        "waiting" -> waitingElapsedMs < TELEGRAM_POLL_MAX_WAITING_MS
        "confirm" -> true
        else -> false
    }
}

internal fun telegramLinkTransition(
    previousState: String?,
    nextState: String,
    source: TelegramLinkUpdateSource,
    currentNotice: TelegramLinkNotice = TelegramLinkNotice.None,
): TelegramLinkTransition = when {
    previousState == "waiting" && nextState == "confirm" -> TelegramLinkTransition(
        notice = TelegramLinkNotice.ConfirmArrived,
        announceConfirm = true,
        resetWaitingTimer = false,
    )
    (previousState == "waiting" || previousState == "confirm") && nextState == "idle" -> TelegramLinkTransition(
        notice = if (source == TelegramLinkUpdateSource.Poll || source == TelegramLinkUpdateSource.ManualCheck) {
            TelegramLinkNotice.Expired
        } else {
            TelegramLinkNotice.None
        },
        announceConfirm = false,
        resetWaitingTimer = false,
    )
    previousState == "waiting" && nextState == "waiting" -> when (source) {
        TelegramLinkUpdateSource.ManualCheck -> TelegramLinkTransition(
            notice = TelegramLinkNotice.StillWaiting,
            announceConfirm = false,
            resetWaitingTimer = false,
        )
        TelegramLinkUpdateSource.Action -> TelegramLinkTransition(
            notice = TelegramLinkNotice.None,
            announceConfirm = false,
            resetWaitingTimer = true,
        )
        TelegramLinkUpdateSource.Poll -> TelegramLinkTransition(
            notice = currentNotice,
            announceConfirm = false,
            resetWaitingTimer = false,
        )
        TelegramLinkUpdateSource.Initial -> TelegramLinkTransition(
            notice = TelegramLinkNotice.None,
            announceConfirm = false,
            resetWaitingTimer = true,
        )
    }
    nextState == "waiting" -> TelegramLinkTransition(
        notice = TelegramLinkNotice.None,
        announceConfirm = false,
        resetWaitingTimer = true,
    )
    previousState == "confirm" && nextState == "confirm" -> TelegramLinkTransition(
        notice = currentNotice,
        announceConfirm = false,
        resetWaitingTimer = false,
    )
    else -> TelegramLinkTransition(
        notice = TelegramLinkNotice.None,
        announceConfirm = false,
        resetWaitingTimer = false,
    )
}

internal suspend fun runTelegramPollLoop(
    immediateFirst: Boolean,
    nowMs: () -> Long,
    currentState: () -> String?,
    waitingSinceMs: () -> Long?,
    isBusy: () -> Boolean,
    fetch: suspend () -> TelegramPollFetchResult,
    onSuccess: (TelegramLinkStatus) -> Unit,
    waitMs: suspend (Long) -> Unit,
    preview: Boolean = false,
) {
    if (preview) return
    var failStreak = 0
    var doImmediate = immediateFirst
    while (currentCoroutineContext().isActive) {
        val stateBefore = currentState()
        if (!shouldPollTelegramState(stateBefore)) break
        val waitingElapsed = waitingSinceMs()?.let { (nowMs() - it).coerceAtLeast(0L) } ?: 0L
        val wasImmediate = doImmediate
        if (!wasImmediate) {
            if (!shouldContinueTelegramPoll(stateBefore, waitingElapsed, preview = preview)) break
            waitMs(telegramPollDelayMs(failStreak))
        }
        doImmediate = false

        val stateNow = currentState()
        if (!shouldPollTelegramState(stateNow)) break
        val elapsedNow = waitingSinceMs()?.let { (nowMs() - it).coerceAtLeast(0L) } ?: 0L
        if (!wasImmediate && !shouldContinueTelegramPoll(stateNow, elapsedNow, preview = preview)) break
        if (isBusy()) continue

        val result = try {
            fetch()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            TelegramPollFetchResult.Failed
        }
        when (result) {
            is TelegramPollFetchResult.Value -> {
                failStreak = 0
                onSuccess(result.status)
                val nextElapsed = waitingSinceMs()?.let { (nowMs() - it).coerceAtLeast(0L) } ?: 0L
                if (!shouldContinueTelegramPoll(result.status.state, nextElapsed, preview = preview)) break
            }
            TelegramPollFetchResult.Stale -> {
                val afterStaleElapsed = waitingSinceMs()?.let { (nowMs() - it).coerceAtLeast(0L) } ?: 0L
                if (!shouldContinueTelegramPoll(currentState(), afterStaleElapsed, preview = preview)) break
            }
            TelegramPollFetchResult.Failed -> {
                failStreak = (failStreak + 1).coerceAtMost(3)
                val afterFailElapsed = waitingSinceMs()?.let { (nowMs() - it).coerceAtLeast(0L) } ?: 0L
                if (!shouldContinueTelegramPoll(currentState(), afterFailElapsed, preview = preview)) break
            }
        }
    }
}

@Composable internal fun NajeTelegramLinkCard(preview: Boolean = false) {
    val uid = Backend.uid
    val uri = LocalUriHandler.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var status by remember(uid, preview) { mutableStateOf(if (preview) TelegramLinkStatus.preview else null) }
    var busy by remember(uid, preview) { mutableStateOf(false) }
    var checking by remember(uid, preview) { mutableStateOf(false) }
    var error by remember(uid, preview) { mutableStateOf(false) }
    var notice by remember(uid, preview) { mutableStateOf(TelegramLinkNotice.None) }
    var waitingSinceMs by remember(uid, preview) { mutableStateOf<Long?>(null) }
    var pollSession by remember(uid, preview) { mutableIntStateOf(0) }
    var mutationGen by remember(uid, preview) { mutableIntStateOf(0) }
    var lastFetchAtMs by remember(uid, preview) { mutableLongStateOf(0L) }
    val en = !Lang.rtl
    fun label(ar: String, enText: String) = Loc.pick(ar, enText)

    fun applyStatus(next: TelegramLinkStatus, source: TelegramLinkUpdateSource) {
        val prevState = status?.state
        val now = SystemClock.elapsedRealtime()
        val transition = telegramLinkTransition(prevState, next.state, source, notice)
        status = next
        notice = transition.notice
        lastFetchAtMs = now
        when {
            next.state == "waiting" && (transition.resetWaitingTimer || waitingSinceMs == null) -> {
                waitingSinceMs = now
                if (source == TelegramLinkUpdateSource.Action) pollSession++
            }
            next.state != "waiting" -> {
                waitingSinceMs = null
            }
        }
        if (source == TelegramLinkUpdateSource.Poll && prevState != next.state) {
            error = false
        }
    }

    LaunchedEffect(uid, preview) {
        if (uid == null || preview) return@LaunchedEffect
        try {
            val loaded = TelegramLinkStatus.read(Backend.call(telegramEndpoint))
            if (loaded != null && uid == Backend.uid) {
                applyStatus(loaded, TelegramLinkUpdateSource.Initial)
            }
        }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* Hidden when unavailable or disabled. */ }
    }

    val pollActive = !preview && uid != null && shouldPollTelegramState(status?.state)
    LaunchedEffect(uid, preview, pollActive, pollSession) {
        if (!pollActive) return@LaunchedEffect
        var enteredOnce = false
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val now = SystemClock.elapsedRealtime()
            val immediate = enteredOnce || (now - lastFetchAtMs) >= TELEGRAM_POLL_BASE_MS
            enteredOnce = true
            runTelegramPollLoop(
                immediateFirst = immediate,
                nowMs = { SystemClock.elapsedRealtime() },
                currentState = { status?.state },
                waitingSinceMs = { waitingSinceMs },
                isBusy = { busy },
                fetch = {
                    val gen = mutationGen
                    val parsed = TelegramLinkStatus.read(Backend.call(telegramEndpoint))
                    when {
                        uid != Backend.uid || gen != mutationGen || busy -> TelegramPollFetchResult.Stale
                        parsed != null -> TelegramPollFetchResult.Value(parsed)
                        else -> TelegramPollFetchResult.Failed
                    }
                },
                onSuccess = { next ->
                    if (uid == Backend.uid) applyStatus(next, TelegramLinkUpdateSource.Poll)
                },
                waitMs = { delay(it) },
                preview = preview,
            )
        }
    }

    fun change(suffix: String = "", method: String = "GET", id: String? = null) {
        if (busy || uid == null || uid != Backend.uid || preview) return
        val isManualCheck = method == "GET" && suffix.isEmpty()
        busy = true
        checking = isManualCheck
        error = false
        notice = TelegramLinkNotice.None
        mutationGen++
        scope.launch {
            try {
                val json = if (method == "GET") Backend.call(telegramEndpoint)
                    else Backend.send(telegramEndpoint + suffix, JSONObject().apply { if (id != null) put("confirmationId", id) }, method)
                val next = TelegramLinkStatus.read(json) ?: throw IllegalStateException("invalid status")
                if (uid == Backend.uid) {
                    val source = if (isManualCheck) TelegramLinkUpdateSource.ManualCheck else TelegramLinkUpdateSource.Action
                    applyStatus(next, source)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = true }
            finally {
                mutationGen++
                checking = false
                busy = false
            }
        }
    }
    val current = status ?: return
    val noticeText = when (notice) {
        TelegramLinkNotice.None -> null
        TelegramLinkNotice.ConfirmArrived -> label(
            "وصلنا طلبك من تيليجرام — أكّد الربط",
            "Telegram request received — confirm to finish",
        )
        TelegramLinkNotice.StillWaiting -> label(
            "لسا ما وصل شي من تيليجرام. اضغط Start في تيليجرام ثم ارجع.",
            "Nothing received from Telegram yet. Tap Start in Telegram, then come back.",
        )
        TelegramLinkNotice.Expired -> label(
            "انتهت صلاحية الرابط — اطلب رابطاً جديداً",
            "Link expired — request a new link",
        )
    }
    val shape = RoundedCornerShape(16.dp)
    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides (if (en) androidx.compose.ui.unit.LayoutDirection.Ltr else androidx.compose.ui.unit.LayoutDirection.Rtl)) {
        Column(
            Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(vertical = 8.dp).clip(shape)
                .background(Tile).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(36.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                        Image(painterResource(if (IsDark) R.drawable.naje_n_white else R.drawable.naje_n_black), null, Modifier.size(24.dp))
                    }
                    Icon(Icons.Outlined.Link, null, Modifier.size(16.dp), tint = Muted)
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF00A4E3)), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.naje_telegram_plane), null, Modifier.size(20.dp), tint = Color.White)
                    }
                }
            }
            Text(label("ناجي على تيليجرام", "Naje on Telegram"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            when (current.state) {
                "idle" -> Button(onClick = { change("/start", "POST") }, enabled = !busy) { Text(label("ربط الحساب", "Link account")) }
                "waiting" -> {
                    current.url?.let { link -> Button(onClick = {
                        error = false
                        if (notice == TelegramLinkNotice.StillWaiting) notice = TelegramLinkNotice.None
                        try { uri.openUri(link) } catch (_: Exception) { error = true }
                    }, enabled = !busy) { Text(label("افتح تيليجرام", "Open Telegram")) } }
                    TextButton(onClick = { change() }, enabled = !busy) {
                        if (checking) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(label("جارٍ التحقّق…", "Checking…"))
                        } else {
                            Text(label("تحقّق من الربط", "Check link"))
                        }
                    }
                    TextButton(onClick = { change("/start", "POST") }, enabled = !busy) { Text(label("رابط جديد", "New link")) }
                }
                "confirm" -> {
                    Text(label("أكّد الربط فقط إذا كان هذا حسابك:", "Confirm only if this is your account:"), color = Ink, fontSize = 12.sp, textAlign = TextAlign.Center)
                    Text(current.account, color = Ink, fontWeight = FontWeight.SemiBold)
                    Text(label("طلبات تيليجرام تُخصم من رصيدك في ناجي.", "Telegram requests use your Naje balance."), color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
                    Button(onClick = { change("/confirm", "POST", current.confirmationId) }, enabled = !busy) { Text(label("تأكيد الربط", "Confirm link")) }
                    TextButton(onClick = { change(method = "DELETE") }, enabled = !busy) { Text(label("إلغاء", "Cancel")) }
                }
                "linked" -> {
                    Text(label("تم الربط مع", "Linked to"), color = Muted, fontSize = 12.sp)
                    Text(current.account, color = Ink, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { change(method = "DELETE") }, enabled = !busy) { Text(label("فصل الربط", "Disconnect")) }
                }
            }
            noticeText?.let { message ->
                Text(
                    text = message,
                    color = if (notice == TelegramLinkNotice.ConfirmArrived) Ink else Muted,
                    fontSize = 12.sp,
                    fontWeight = if (notice == TelegramLinkNotice.ConfirmArrived) FontWeight.Medium else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (error) Text(label("تعذر إكمال الخطوة. حاول مجدداً.", "Could not complete that step. Try again."), color = MaterialTheme.colorScheme.error, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
    }
}
