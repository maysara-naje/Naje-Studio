package com.qelva.naje

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Full-screen Strong Computer («الكمبيوتر القوي») client, state & live desktop UI.
 *
 * Implements the exact stream & control contract of web `ComputerDesktop.tsx` / `DesktopViewer.tsx`
 * and server `cloudComputerDesktopRoutes.ts`:
 * - POST /api/computer/desktop/start
 * - GET  /api/computer/session/:id
 * - GET  /api/computer/session/:id/view?mode=view|control -> WS /api/computer/session/:id/stream?token=...
 * - POST /api/computer/session/:id/takeover
 * - POST /api/computer/session/:id/handback
 * - POST /api/computer/session/:id/screenshot
 * - POST /api/computer/session/:id/clipboard
 * - POST /api/computer/session/:id/recenter
 * - POST /api/computer/session/:id/trackpad
 * - POST /api/computer/session/:id/confirm
 * - POST /api/computer/stop
 */
const val USER_DESKTOP_TAKEOVER_ENABLED: Boolean = false

private fun nc(ar: String, en: String): String = if (Lang.en) en else ar

fun hasNajeComputerAccess(now: Long = System.currentTimeMillis()): Boolean {
    if (UserFlags.admin || UserTier.isAdmin) return true
    // Pro+ (Pro/Ultra monthly), or a specialist Pro plan: stored specialistPlans values
    // "design", "design_pro" or "dev_pro" only ("dev" and "design_lite" do not count).
    if (UserTier.rank >= 3) return true
    return BrandAccess.specialist.any { it == "design" || it == "design_pro" || it == "dev_pro" }
}

object NajeComputerCopy {
    val label: String
        get() = nc("الكمبيوتر القوي", "Naje Computer")

    fun hint(active: Boolean, eligible: Boolean): String = when {
        active -> nc("مفعّل · افتح سطح المكتب والتحكّم", "Active · open desktop & controls")
        eligible -> nc("افتح سطح المكتب: شاشة، ملفات، طرفية، متصفح", "Open desktop: screen, files, terminal, browser")
        else -> nc("متاح لمشتركي برو وما فوق", "Available on Pro and above")
    }

    val enabledToast: String
        get() = nc(
            "تفعّل الكمبيوتر القوي — بينحسب بالدقيقة من الرصيد",
            "Naje Computer enabled — billed per minute from balance",
        )

    val notEligibleToast: String
        get() = nc(
            "الكمبيوتر القوي متاح لمشتركي برو وما فوق (وبينحسب بالدقيقة من الرصيد).",
            "Naje Computer is available on Pro and above (billed per minute from balance).",
        )

    val openDesktopLabel: String
        get() = nc("افتح الكمبيوتر", "Open Computer")
}

@Stable
class NajeComputerState {
    var enabled by mutableStateOf(false)

    val eligible: Boolean
        get() = hasNajeComputerAccess()

    /** Opens the full-screen Computer UI (and enables najeComputer:true while active). */
    fun openDesktop(
        ctx: Context,
        initialSessionId: String? = null,
        initialTask: String? = null,
        botName: String? = null,
        onSendPrompt: ((String) -> Unit)? = null,
    ): Boolean {
        if (!eligible) {
            Toast.makeText(ctx, NajeComputerCopy.notEligibleToast, Toast.LENGTH_LONG).show()
            PayGate.reason = null
            PayGate.show = true
            return false
        }
        enabled = true
        NajeComputerDesktop.openWorkspace(
            sessionId = initialSessionId,
            initialTask = initialTask,
            botName = botName,
            ownerState = this,
            onSendPrompt = onSendPrompt,
        )
        return true
    }

    fun toggle(ctx: Context, onSendPrompt: ((String) -> Unit)? = null): Boolean {
        return openDesktop(ctx, onSendPrompt = onSendPrompt)
    }

    fun turnOff() {
        enabled = false
    }
}

@Composable
fun rememberNajeComputerState(key: Any? = Unit): NajeComputerState {
    val state = remember(key) { NajeComputerState() }
    LaunchedEffect(Unit) {
        if (!PreviewFlags.preview && Billing.wallet.value == null && Backend.uid != null) {
            Billing.refreshWallet()
        }
    }
    return state
}

/** Extracts a Naje Computer sessionId from any SSE chunk, message, or API response JSON. */
fun extractComputerSessionId(obj: JSONObject?): String? {
    if (obj == null) return null
    fun clean(s: String?): String? = s?.trim()?.takeIf { it.isNotBlank() && it != "null" }
    fun fromObj(o: JSONObject?): String? {
        if (o == null) return null
        val direct = clean(o.optJSONObject("computerUse")?.optString("sessionId"))
            ?: clean(o.optJSONObject("computer_use")?.optString("session_id"))
            ?: clean(o.optString("computerSessionId"))
            ?: clean(o.optString("desktopSessionId"))
            ?: clean(o.optString("computer_session_id"))
            ?: clean(o.optString("desktop_session_id"))
            ?: clean(o.optJSONObject("computer")?.optString("sessionId"))
            ?: clean(o.optJSONObject("computer")?.optString("session_id"))
            ?: clean(o.optJSONObject("computerSession")?.optString("sessionId"))
            ?: clean(o.optJSONObject("computerSession")?.optString("id"))
            ?: clean(o.optJSONObject("computer_session")?.optString("session_id"))
            ?: clean(o.optJSONObject("computer_session")?.optString("id"))
        if (direct != null) return direct
        val kind = o.optString("type").ifBlank { o.optString("event") }.lowercase()
        if (kind in setOf("computer", "computer_session", "computer_started", "computersession", "desktop_session", "desktop_started")) {
            return clean(o.optString("sessionId")) ?: clean(o.optString("session_id"))
        }
        return null
    }
    return fromObj(obj)
        ?: fromObj(obj.optJSONObject("result"))
        ?: fromObj(obj.optJSONObject("turn"))
        ?: fromObj(obj.optJSONObject("data"))
}

/** Builds a MenuRow for ComposerSheet (+ bottom sheet in Brand and studio chats). */
fun najeComputerMenuRow(
    state: NajeComputerState,
    ctx: Context,
    onSendPrompt: ((String) -> Unit)? = null,
): MenuRow = MenuRow(
    icon = LuMonitor,
    title = NajeComputerCopy.label,
    sub = NajeComputerCopy.hint(state.enabled, state.eligible),
    on = state.enabled,
) {
    state.openDesktop(ctx, onSendPrompt = onSendPrompt)
}

/**
 * Active composer pill «الكمبيوتر القوي ✕» shown while computer mode is active.
 * Tapping the pill reopens the full Computer UI; tapping ✕ turns computer mode off.
 */
@Composable
fun NajeComputerChip(
    enabled: Boolean,
    onDisable: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDesktop: (() -> Unit)? = null,
) {
    if (!enabled) return
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(W.ink)
                .clickable { onOpenDesktop?.invoke() ?: onDisable() }
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(LuMonitor, null, Modifier.size(13.dp), tint = W.inverse)
            Text(
                NajeComputerCopy.label,
                color = W.inverse,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Box(
                Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDisable),
                contentAlignment = Alignment.Center,
            ) {
                Icon(LuX, nc("إيقاف", "Disable"), Modifier.size(11.dp), tint = W.inverse)
            }
        }
    }
}

/**
 * Chat-reply card/button shown when the server starts a Naje Computer session.
 * Tapping opens the full-screen native live desktop for that sessionId.
 */
@Composable
fun NajeComputerSessionCard(
    sessionId: String,
    modifier: Modifier = Modifier,
) {
    val sid = sessionId.trim().takeIf { it.isNotBlank() && it != "null" } ?: return
    val dark = IsDark
    val cardShape = RoundedCornerShape(14.dp)
    val borderCol = if (dark) Color(0xFF3A3A3A) else Color(0xFFE4E4E7)
    val bgCol = if (dark) Color(0xFF212121) else Color(0xFFF8FAFC)
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(cardShape)
            .background(bgCol)
            .border(1.dp, borderCol, cardShape)
            .clickable { NajeComputerDesktop.open(sid) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (dark) Color(0xFF2F2F2F) else Color.White)
                .border(1.dp, borderCol, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(LuMonitor, null, Modifier.size(17.dp), tint = W.ink)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF10B981)))
                Text(
                    NajeComputerCopy.label,
                    color = W.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                nc("جلسة كمبيوتر جاهزة — اضغط للمشاهدة والتحكّم", "Computer session ready — tap to watch & control"),
                color = W.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(W.ink)
                .clickable { NajeComputerDesktop.open(sid) }
                .padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(LuMonitor, null, Modifier.size(13.dp), tint = W.inverse)
            Text(
                NajeComputerCopy.openDesktopLabel,
                color = W.inverse,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

// ── Server API models & client (cloudComputerDesktopRoutes.ts) ──────────────

data class DesktopPendingConfirmation(
    val id: String,
    val action: String,
    val explanation: String,
    val reason: String,
    val intent: String? = null,
)

data class DesktopSessionView(
    val sessionId: String,
    val state: String = "starting",
    val bootPhase: String = "acquiring_machine",
    val streamReady: Boolean = false,
    val lock: String = "agent",
    val billedMinutes: Int = 0,
    val totalPointsCharged: Double = 0.0,
    val intentCaption: String? = null,
    val botName: String = "ناجي",
    val trackpadMode: Boolean = false,
    val pendingConfirmation: DesktopPendingConfirmation? = null,
    val startedAt: Long = System.currentTimeMillis(),
    val ratePointsPerMin: Double = 0.2,
    val queueState: BotComputerQueueState? = null,
    val toolRows: List<AgentToolRow> = emptyList(),
    val execApprovals: List<AgentExecApproval> = emptyList(),
    val computerUse: Boolean? = null,
) {
    companion object {
        fun fromJson(o: JSONObject, fallbackBotName: String = "ناجي"): DesktopSessionView {
            val confObj = o.optJSONObject("pendingConfirmation")
            val conf = confObj?.let { c ->
                val explanation = c.optString("explanation").takeIf { it.isNotBlank() && it != "null" }
                if (explanation != null) {
                    DesktopPendingConfirmation(
                        id = c.optString("id"),
                        action = c.optString("action"),
                        explanation = explanation,
                        reason = c.optString("reason", "hitl_safety"),
                        intent = c.optString("intent").takeIf { it.isNotBlank() && it != "null" },
                    )
                } else null
            }
            val rawBoot = o.optString("bootPhase").takeIf { it.isNotBlank() && it != "null" } ?: "acquiring_machine"
            val rate = o.optDouble("ratePointsPerMin", 0.2).let { if (it.isNaN() || it <= 0.0) 0.2 else it }
            return DesktopSessionView(
                sessionId = o.optString("sessionId"),
                state = o.optString("state", "starting").ifBlank { "starting" },
                bootPhase = rawBoot,
                streamReady = o.optBoolean("streamReady", rawBoot == "live"),
                lock = o.optString("lock", "agent").ifBlank { "agent" },
                billedMinutes = o.optInt("billedMinutes", 0),
                totalPointsCharged = o.optDouble("totalPointsCharged", 0.0).let { if (it.isNaN()) 0.0 else it },
                intentCaption = o.optString("intentCaption").takeIf { it.isNotBlank() && it != "null" },
                botName = o.optString("botName").takeIf { it.isNotBlank() && it != "null" } ?: fallbackBotName,
                trackpadMode = o.optBoolean("trackpadMode", false),
                pendingConfirmation = conf,
                startedAt = o.optLong("startedAt", System.currentTimeMillis()).takeIf { it > 0L } ?: System.currentTimeMillis(),
                ratePointsPerMin = rate,
                queueState = parseBotComputerQueueState(o),
                toolRows = parseComputerToolRows(o),
                execApprovals = parseComputerExecApprovals(o),
                computerUse = runCatching { parseBotComputerFlag(o) }.getOrNull(),
            )
        }

        /** Session payloads may carry the same tool rows the chat stream emits. */
        private fun parseComputerToolRows(o: JSONObject): List<AgentToolRow> {
            val arr = o.optJSONArray("toolRows") ?: o.optJSONArray("toolEvents") ?: o.optJSONArray("tool_events") ?: return emptyList()
            val feed = AgentActivityFeed()
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val event = if (row.has("type") || row.has("event")) row else JSONObject().put("type", "tool.call").put("tool", row)
                feed.ingest(event)
            }
            return feed.rows.toList().takeLast(20)
        }

        private fun parseComputerExecApprovals(o: JSONObject): List<AgentExecApproval> {
            val arr = o.optJSONArray("execApprovals") ?: o.optJSONArray("approvals") ?: return emptyList()
            val out = mutableListOf<AgentExecApproval>()
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                parseAgentExecApproval(JSONObject().put("type", "approval.needed").put("approval", row))?.let { out.add(it) }
            }
            return out.take(3)
        }
    }
}

data class DesktopViewTicket(
    val token: String,
    val expiresInSec: Int,
    val wsUrl: String,
    val mode: String,
    val lock: String? = null,
)

private object NajeDesktopApi {
    suspend fun start(
        surface: String = "desktop",
        task: String? = null,
        botName: String? = null,
    ): DesktopSessionView {
        val body = JSONObject().put("surface", surface)
        if (!task.isNullOrBlank()) body.put("task", task.trim())
        if (!botName.isNullOrBlank()) body.put("botName", botName.trim().take(40))
        val res = Backend.call("/api/computer/desktop/start", body)
        return DesktopSessionView.fromJson(res, botName ?: nc("ناجي", "Naje"))
    }

    suspend fun getSession(sessionId: String): DesktopSessionView {
        val enc = URLEncoder.encode(sessionId, "UTF-8")
        val raw = Backend.get("/api/computer/session/$enc")
        return DesktopSessionView.fromJson(JSONObject(raw))
    }

    suspend fun getViewTicket(sessionId: String, mode: String): DesktopViewTicket {
        val enc = URLEncoder.encode(sessionId, "UTF-8")
        val m = if (mode == "control") "control" else "view"
        val o = JSONObject(Backend.get("/api/computer/session/$enc/view?mode=$m"))
        return DesktopViewTicket(
            token = o.optString("token"),
            expiresInSec = o.optInt("expiresInSec", 240).coerceAtLeast(30),
            wsUrl = o.optString("wsUrl"),
            mode = o.optString("mode", m),
        )
    }

    suspend fun takeover(sessionId: String): DesktopViewTicket {
        val enc = URLEncoder.encode(sessionId, "UTF-8")
        val o = Backend.call("/api/computer/session/$enc/takeover", JSONObject())
        return DesktopViewTicket(
            token = o.optString("token"),
            expiresInSec = o.optInt("expiresInSec", 240).coerceAtLeast(30),
            wsUrl = o.optString("wsUrl"),
            mode = o.optString("mode", "control"),
            lock = o.optString("lock", "user"),
        )
    }

    suspend fun handback(sessionId: String): DesktopViewTicket {
        val enc = URLEncoder.encode(sessionId, "UTF-8")
        val o = Backend.call("/api/computer/session/$enc/handback", JSONObject())
        return DesktopViewTicket(
            token = o.optString("token"),
            expiresInSec = o.optInt("expiresInSec", 240).coerceAtLeast(30),
            wsUrl = o.optString("wsUrl"),
            mode = o.optString("mode", "view"),
            lock = o.optString("lock", "agent"),
        )
    }

    suspend fun screenshot(sessionId: String): Pair<String, String>? {
        val enc = URLEncoder.encode(sessionId, "UTF-8")
        val o = Backend.call("/api/computer/session/$enc/screenshot", JSONObject())
        val b64 = o.optString("imageBase64").takeIf { it.isNotBlank() && it != "null" } ?: return null
        val mime = o.optString("mime", "image/jpeg").ifBlank { "image/jpeg" }
        return mime to b64
    }

    suspend fun clipboardCopy(sessionId: String): String {
        val enc = URLEncoder.encode(sessionId, "UTF-8")
        val o = Backend.call("/api/computer/session/$enc/clipboard", JSONObject().put("action", "copy"))
        return o.optString("text", "")
    }

    suspend fun clipboardPaste(sessionId: String, text: String) {
        val enc = URLEncoder.encode(sessionId, "UTF-8")
        Backend.call("/api/computer/session/$enc/clipboard", JSONObject().put("action", "paste").put("text", text))
    }

    suspend fun recenter(sessionId: String) {
        val enc = URLEncoder.encode(sessionId, "UTF-8")
        Backend.call("/api/computer/session/$enc/recenter", JSONObject())
    }

    suspend fun setTrackpad(sessionId: String, enabled: Boolean) {
        val enc = URLEncoder.encode(sessionId, "UTF-8")
        Backend.call("/api/computer/session/$enc/trackpad", JSONObject().put("enabled", enabled))
    }

    suspend fun resolveConfirm(sessionId: String, decision: String) {
        val enc = URLEncoder.encode(sessionId, "UTF-8")
        Backend.call("/api/computer/session/$enc/confirm", JSONObject().put("decision", decision))
    }

    suspend fun stop() {
        Backend.call("/api/computer/stop", JSONObject())
    }
}

// ── Global Host State ────────────────────────────────────────────────────────

/** Global host state for opening the full-screen native live Computer UI from any chat or card. */
/** True while the close-confirm dialog is up; pure rule, unit-tested. */
internal fun computerNeedsCloseConfirm(sessionId: String): Boolean = sessionId.isNotBlank()

object NajeComputerDesktop {
    var visible by mutableStateOf(false)
    var confirmClose by mutableStateOf(false)
    var sessionId by mutableStateOf<String?>(null)
    var initialTask by mutableStateOf<String?>(null)
    var botName by mutableStateOf<String?>(null)
    var launchNonce by mutableIntStateOf(0)
    internal var ownerState: NajeComputerState? = null
    internal var promptSender: ((String) -> Unit)? = null

    fun open(id: String) {
        val clean = id.trim()
        if (clean.isNotBlank() && clean != "null") {
            sessionId = clean
            initialTask = null
            visible = true
            confirmClose = false
            launchNonce += 1
        }
    }

    fun openWorkspace(
        sessionId: String? = null,
        initialTask: String? = null,
        botName: String? = null,
        ownerState: NajeComputerState? = null,
        onSendPrompt: ((String) -> Unit)? = null,
    ) {
        val clean = sessionId?.trim()?.takeIf { it.isNotBlank() && it != "null" }
        if (clean != null) this.sessionId = clean
        this.initialTask = initialTask?.trim()?.takeIf { it.isNotBlank() }
        if (!botName.isNullOrBlank()) this.botName = botName.trim()
        if (ownerState != null) this.ownerState = ownerState
        if (onSendPrompt != null) this.promptSender = onSendPrompt
        visible = true
        confirmClose = false
        launchNonce += 1
    }

    /** If a chat reply creates a computer session while the desktop screen is open, bind it immediately. */
    fun attachSession(id: String?) {
        val clean = id?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: return
        if (visible && sessionId.isNullOrBlank()) {
            sessionId = clean
        }
    }

    fun close(clearSession: Boolean = false) {
        visible = false
        confirmClose = false
        if (clearSession) {
            sessionId = null
            initialTask = null
            ownerState?.turnOff()
        }
    }
}

@Composable
fun NajeComputerDesktopHost() {
    if (!NajeComputerDesktop.visible) return
    val scope = rememberCoroutineScope()
    Dialog(
        onDismissRequest = {
            if (!NajeComputerDesktop.sessionId.isNullOrBlank()) NajeComputerDesktop.confirmClose = true
            else NajeComputerDesktop.close(clearSession = false)
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        NajeComputerDesktopScreen(
            initialSessionId = NajeComputerDesktop.sessionId,
            initialTask = NajeComputerDesktop.initialTask,
            propBotName = NajeComputerDesktop.botName ?: nc("ناجي", "Naje"),
            launchNonce = NajeComputerDesktop.launchNonce,
            onClose = { clear -> NajeComputerDesktop.close(clearSession = clear) },
        )
    }
    // Closing must not silently leave a per-minute billed session running on the server.
    if (NajeComputerDesktop.confirmClose) {
        AlertDialog(
            onDismissRequest = { NajeComputerDesktop.confirmClose = false },
            title = { Text(nc("الجلسة ما زالت شغّالة", "Session is still running")) },
            text = { Text(nc("جلسة الكمبيوتر شغّالة وتنحسب بالدقيقة. توقفها وتسكر؟", "The computer session is still running and billed per minute. Stop it and close?")) },
            confirmButton = {
                TextButton({
                    NajeComputerDesktop.confirmClose = false
                    scope.launch {
                        runCatching { NajeDesktopApi.stop() }
                        NajeComputerDesktop.close(clearSession = true)
                    }
                }) { Text(nc("إيقاف وإغلاق", "Stop & close")) }
            },
            dismissButton = {
                TextButton({
                    NajeComputerDesktop.confirmClose = false
                    NajeComputerDesktop.close(clearSession = false)
                }) { Text(nc("إبقاء شغّالة", "Keep running")) }
            },
        )
    }
}

private enum class ComputerToolPanel { NONE, FILES, TERMINAL, BROWSER, KEYBOARD }

private fun mapComputerError(e: Throwable): Pair<String, Boolean> {
    val api = e as? ApiError
    val raw = e.message.orEmpty()
    return when {
        api?.code == 403 || raw.contains("computer_disabled", true) ->
            nc("كمبيوتر ناجي غير مفعّل حالياً على الخادم.", "Naje Computer is currently disabled on the server.") to false
        api?.code == 402 || raw.contains("subscription_required", true) || raw.contains("computer_subscription", true) ->
            nc("الكمبيوتر القوي متاح لمشتركي الباقات الشهرية (ويُحسب بالدقيقة من الرصيد).", "Naje Computer is available to monthly subscribers (billed per minute from balance).") to true
        api?.code == 404 || raw.contains("unknown_session", true) || raw.contains("session_stopped", true) ->
            nc("انتهت جلسة الكمبيوتر أو لم تعد متاحة.", "The computer session ended or is no longer available.") to false
        api?.code == 429 || raw.contains("rate_limit", true) ->
            nc("طلبات كثيرة حالياً — حاول بعد لحظة.", "Too many requests right now — please retry in a moment.") to false
        api?.code == -1 ->
            nc("تعذّر الاتصال بالخادم. تأكد من الإنترنت وحاول مجدداً.", "Couldn't reach the server. Check your connection and try again.") to false
        else ->
            (raw.takeIf { it.isNotBlank() } ?: nc("تعذّر تشغيل الكمبيوتر القوي حالياً.", "Couldn't start Naje Computer right now.")) to false
    }
}

private fun decodeDesktopFrame(base64: String): ImageBitmap? {
    if (base64.isBlank()) return null
    val payload = base64.substringAfter("base64,", base64)
    return runCatching {
        val bytes = Base64.decode(payload, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

private fun decodeDesktopBytes(bytes: ByteArray): ImageBitmap? {
    if (bytes.isEmpty()) return null
    return runCatching {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

/** Computes the exact fitted image rectangle inside a container box for ContentScale.Fit. */
private fun fittedRect(boxW: Float, boxH: Float, imgW: Float, imgH: Float): FloatArray {
    if (boxW <= 0f || boxH <= 0f || imgW <= 0f || imgH <= 0f) return floatArrayOf(0f, 0f, max(1f, boxW), max(1f, boxH))
    val scale = min(boxW / imgW, boxH / imgH)
    val rw = imgW * scale
    val rh = imgH * scale
    val left = (boxW - rw) / 2f
    val top = (boxH - rh) / 2f
    return floatArrayOf(left, top, rw, rh)
}

@Composable
private fun NajeComputerDesktopScreen(
    initialSessionId: String?,
    initialTask: String?,
    propBotName: String,
    launchNonce: Int,
    onClose: (clearSession: Boolean) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var sessionId by remember(launchNonce) { mutableStateOf(initialSessionId?.takeIf { it.isNotBlank() && it != "null" } ?: "") }
    var session by remember(launchNonce) { mutableStateOf<DesktopSessionView?>(null) }
    var queueState by remember(launchNonce) { mutableStateOf<BotComputerQueueState?>(null) }
    var errorMsg by remember(launchNonce) { mutableStateOf<String?>(null) }
    var needsSub by remember(launchNonce) { mutableStateOf(false) }
    var retryTick by remember { mutableIntStateOf(0) }

    // WebSocket live stream state
    var wsRef by remember { mutableStateOf<WebSocket?>(null) }
    var wsConnected by remember { mutableStateOf(false) }
    var wsReconnecting by remember { mutableStateOf(false) }
    var frameBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var frameWidth by remember { mutableIntStateOf(1280) }
    var frameHeight by remember { mutableIntStateOf(720) }
    var hasReceivedFrame by remember { mutableStateOf(false) }
    var tokenRefreshJob by remember { mutableStateOf<Job?>(null) }
    var reconnectJob by remember { mutableStateOf<Job?>(null) }
    var currentWsMode by remember { mutableStateOf("view") }
    var streamEverConnected by remember { mutableStateOf(false) }

    // Controls & tool panels
    var activePanel by remember { mutableStateOf(ComputerToolPanel.NONE) }
    var busyAction by remember { mutableStateOf<String?>(null) }
    var toastMsg by remember { mutableStateOf<String?>(null) }
    var overflowOpen by remember { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }
    var trackpadEnabled by remember { mutableStateOf(false) }
    var cursorNorm by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
    var tapMarker by remember { mutableStateOf<Offset?>(null) }
    var elapsedMin by remember { mutableIntStateOf(1) }
    val botControlsEnabled = BotFeatureFlags.computerControlsEnabled
    var botHeld by remember(launchNonce) { mutableStateOf(false) }
    var botControlsOpen by remember { mutableStateOf(false) }
    var activePortPreview by remember { mutableStateOf<BotPortPreviewLink?>(null) }
    var holdTakeoverTried by remember(sessionId) { mutableStateOf(false) }

    val keyboardFocus = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Computer-use (handoff / screenshots / approvals) is strictly server-gated.
    val computerUseEnabled = BotComputerUseFeed.enabled
    val activeHandoff = BotComputerUseFeed.handoff?.takeIf {
        it.sessionId == null || it.sessionId == sessionId
    }
    val activeScreenProgress = BotComputerUseFeed.screenProgress?.takeIf {
        (it.sessionId == null || it.sessionId == sessionId) && it.isActive
    }
    val activeScreenApproval = BotComputerUseFeed.screenApproval?.takeIf {
        (it.sessionId == null || it.sessionId == sessionId) && it.isPending
    }

    // Integrated najeComputer:true chat/prompt bar
    var promptText by remember { mutableStateOf("") }
    var lastPromptSent by remember { mutableStateOf<String?>(null) }

    // Tool panel states: Keyboard, Terminal, Browser, Files
    var keyboardText by remember { mutableStateOf("") }
    var terminalLog by remember { mutableStateOf("") }
    var terminalCmd by remember { mutableStateOf("") }
    var terminalBusy by remember { mutableStateOf(false) }
    var browserUrl by remember { mutableStateOf("https://") }
    var browserVisits by remember { mutableStateOf<List<BotVisitRow>>(emptyList()) }
    var filesList by remember { mutableStateOf<List<BotFileRow>>(emptyList()) }
    var currentDir by remember { mutableStateOf("") }
    var filePreview by remember { mutableStateOf<String?>(null) }
    var filePreviewName by remember { mutableStateOf<String?>(null) }
    var filesLoading by remember { mutableStateOf(false) }
    var filesError by remember { mutableStateOf<String?>(null) }

    // Sync sessionId if bound asynchronously from parent chat
    LaunchedEffect(NajeComputerDesktop.sessionId) {
        val ext = NajeComputerDesktop.sessionId?.takeIf { it.isNotBlank() && it != "null" }
        if (ext != null && sessionId.isBlank()) {
            sessionId = ext
            errorMsg = null
        }
    }

    fun showToast(msg: String) {
        toastMsg = msg
    }

    // Dismissing the UI must not silently leave a per-minute billed session running:
    // ask first so the user can stop it (or knowingly keep it running in the background).
    fun requestClose(clear: Boolean) {
        if (!clear && computerNeedsCloseConfirm(sessionId)) NajeComputerDesktop.confirmClose = true
        else onClose(clear)
    }

    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(2600)
            toastMsg = null
        }
    }

    LaunchedEffect(tapMarker) {
        if (tapMarker != null) {
            delay(450)
            tapMarker = null
        }
    }

    val isControl = session?.lock == "user"
    val isBootLive = session?.bootPhase == "live"
    // Truthful live check (Acceptance #3 & audit): ONLY live when stream socket is actually connected AND stream/frame is active
    val isStreamLive = isBootLive && wsConnected && (hasReceivedFrame || session?.streamReady == true) && errorMsg == null
    val displayBotName = session?.botName?.ifBlank { propBotName } ?: propBotName

    LaunchedEffect(botControlsEnabled, sessionId) {
        if (!botControlsEnabled) return@LaunchedEffect
        when (val h = BotApi.getComputerHoldState()) {
            is BotApiResult.Success -> botHeld = h.data
            else -> Unit
        }
    }

    // Upload file picker for Files panel
    val uploadPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val cr = ctx.contentResolver
                var name = "file"
                cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) name = c.getString(0)?.takeIf { it.isNotBlank() } ?: "file"
                }
                val bytes = withContext(Dispatchers.IO) { cr.openInputStream(uri)?.use { it.readBytes() } }
                    ?: error("read_failed")
                if (bytes.size > 1_500_000) error(nc("الملف أكبر من 1.5 ميغا.", "File exceeds 1.5 MB limit."))
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                Bots.computerUpload(name, b64)
            }.onSuccess { path ->
                showToast(nc("تم رفع الملف: $path", "Uploaded: $path"))
                runCatching { Bots.computerInfo(currentDir.ifBlank { null }) }.onSuccess { info ->
                    filesList = info.files
                }
            }.onFailure { e ->
                showToast(e.message ?: nc("تعذّر رفع الملف", "Couldn't upload file"))
            }
        }
    }

    fun closeWs(code: Int = 1000, reason: String = "close") {
        tokenRefreshJob?.cancel(); tokenRefreshJob = null
        reconnectJob?.cancel(); reconnectJob = null
        runCatching { wsRef?.close(code, reason) }
        wsRef = null
        wsConnected = false
    }

    fun sendRemoteInput(action: String, x: Int? = null, y: Int? = null, args: JSONObject? = null): Boolean {
        if (!isControl) {
            showToast(nc("اضغط «تولَّ السيطرة» أولاً للتحكّم بالشاشة", "Tap 'Take control' first to control the screen"))
            return false
        }
        val ws = wsRef
        if (ws == null || !wsConnected) {
            showToast(nc("البث المباشر غير متصل حالياً", "Live stream is not connected right now"))
            return false
        }
        val payload = JSONObject().put("type", "input").put("action", action)
        if (x != null) payload.put("x", x)
        if (y != null) payload.put("y", y)
        if (args != null) payload.put("args", args)
        return ws.send(payload.toString())
    }

    fun connectStream(mode: String, explicitWsUrl: String? = null, explicitTtlSec: Int? = null) {
        val sid = sessionId.takeIf { it.isNotBlank() } ?: return
        tokenRefreshJob?.cancel(); tokenRefreshJob = null
        reconnectJob?.cancel(); reconnectJob = null
        currentWsMode = mode

        scope.launch {
            var wsUrl = explicitWsUrl.orEmpty()
            var ttlSec = explicitTtlSec ?: 240
            if (wsUrl.isBlank()) {
                val ticket = runCatching { NajeDesktopApi.getViewTicket(sid, mode) }.getOrNull()
                if (ticket == null || ticket.wsUrl.isBlank()) {
                    wsConnected = false
                    wsReconnecting = false
                    return@launch
                }
                wsUrl = ticket.wsUrl
                ttlSec = ticket.expiresInSec
            }

            // Close any previous socket cleanly
            runCatching { wsRef?.close(1000, "switch_mode") }
            wsRef = null
            wsConnected = false

            val listener = object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    scope.launch {
                        wsConnected = true
                        wsReconnecting = false
                        streamEverConnected = true
                        val refreshMs = max(30_000L, (ttlSec - 30) * 1000L)
                        tokenRefreshJob?.cancel()
                        tokenRefreshJob = scope.launch {
                            delay(refreshMs)
                            val refreshed = runCatching { NajeDesktopApi.getViewTicket(sid, currentWsMode) }.getOrNull()
                            if (refreshed != null && refreshed.token.isNotBlank()) {
                                webSocket.send(JSONObject().put("type", "refresh_token").put("token", refreshed.token).toString())
                            }
                        }
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    scope.launch {
                        val msg = runCatching { JSONObject(text) }.getOrNull() ?: return@launch
                        when (msg.optString("type")) {
                            "frame" -> {
                                val b64 = msg.optString("imageBase64")
                                if (b64.isNotBlank()) {
                                    val bmp = withContext(Dispatchers.Default) { decodeDesktopFrame(b64) }
                                    if (bmp != null) {
                                        frameBitmap = bmp
                                        if (bmp.width > 0 && bmp.height > 0) {
                                            frameWidth = bmp.width
                                            frameHeight = bmp.height
                                        }
                                        hasReceivedFrame = true
                                        session = session?.copy(bootPhase = "live", streamReady = true)
                                    }
                                }
                            }
                            "connected" -> {
                                val w = msg.optInt("width", frameWidth).takeIf { it > 0 } ?: frameWidth
                                val h = msg.optInt("height", frameHeight).takeIf { it > 0 } ?: frameHeight
                                frameWidth = w
                                frameHeight = h
                                val lock = msg.optString("lock").takeIf { it.isNotBlank() }
                                val bp = msg.optString("bootPhase").takeIf { it.isNotBlank() }
                                val ready = msg.optBoolean("streamReady", false)
                                session = session?.let { s ->
                                    s.copy(
                                        lock = lock ?: s.lock,
                                        bootPhase = bp ?: s.bootPhase,
                                        streamReady = ready || s.streamReady,
                                    )
                                }
                            }
                            "stream_ready" -> {
                                session = session?.copy(bootPhase = "live", streamReady = true)
                            }
                            "lock" -> {
                                val nextLock = msg.optString("lock").takeIf { it.isNotBlank() } ?: return@launch
                                session = session?.copy(lock = nextLock)
                            }
                        }
                    }
                }

                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    scope.launch {
                        val bmp = withContext(Dispatchers.Default) { decodeDesktopBytes(bytes.toByteArray()) }
                        if (bmp != null) {
                            frameBitmap = bmp
                            if (bmp.width > 0 && bmp.height > 0) {
                                frameWidth = bmp.width
                                frameHeight = bmp.height
                            }
                            hasReceivedFrame = true
                            session = session?.copy(bootPhase = "live", streamReady = true)
                        }
                    }
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, reason)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    scope.launch {
                        if (wsRef === webSocket) {
                            wsConnected = false
                            wsRef = null
                            if (code != 1000 && code != 4401 && code != 4404) {
                                wsReconnecting = true
                                reconnectJob?.cancel()
                                reconnectJob = scope.launch {
                                    delay(2200)
                                    connectStream(currentWsMode)
                                }
                            }
                        }
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    scope.launch {
                        if (wsRef === webSocket) {
                            wsConnected = false
                            wsRef = null
                            wsReconnecting = true
                            reconnectJob?.cancel()
                            reconnectJob = scope.launch {
                                delay(2500)
                                connectStream(currentWsMode)
                            }
                        }
                    }
                }
            }

            runCatching { Backend.socketUrl(wsUrl, listener) }
                .onSuccess { wsRef = it }
                .onFailure {
                    wsConnected = false
                    wsReconnecting = false
                }
        }
    }

    // 1) Start desktop session if no sessionId was passed
    LaunchedEffect(launchNonce, retryTick) {
        if (sessionId.isNotBlank()) return@LaunchedEffect
        errorMsg = null
        needsSub = false
        runCatching {
            NajeDesktopApi.start(surface = "desktop", task = initialTask, botName = propBotName)
        }.onSuccess { started ->
            val q = started.queueState?.takeIf { it.isActiveQueue }
            queueState = q
            if (started.sessionId.isNotBlank()) {
                sessionId = started.sessionId
                NajeComputerDesktop.sessionId = started.sessionId
            }
            session = started
            BotComputerUseFeed.observeServerFlag(started.computerUse)
        }.onFailure { e ->
            val queued = parseBotComputerQueueFromError(e.message)
            if (queued != null && queued.isActiveQueue) {
                queueState = queued
                errorMsg = null
                needsSub = false
            } else {
                val (msg, sub) = mapComputerError(e)
                errorMsg = msg
                needsSub = sub
                if (sub) {
                    PayGate.reason = (e as? ApiError)?.insufficient
                    PayGate.show = true
                }
            }
        }
    }

    // 1b) While queued, hydrate position immediately if missing, then poll every 4s when no live sessionId exists (P11-07)
    LaunchedEffect(queueState?.isActiveQueue, queueState?.position, sessionId, retryTick) {
        if (queueState?.isActiveQueue != true) return@LaunchedEffect
        if (queueState?.position == null) {
            when (val init = BotApi.getComputerQueueStatus(sessionId.ifBlank { null })) {
                is BotApiResult.Success -> if (init.data.isActiveQueue) queueState = init.data
                else -> Unit
            }
        }
        if (sessionId.isNotBlank()) return@LaunchedEffect
        while (isActive && queueState?.isActiveQueue == true && sessionId.isBlank()) {
            delay(4000)
            when (val res = BotApi.getComputerQueueStatus()) {
                is BotApiResult.Success -> {
                    if (res.data.isActiveQueue) {
                        queueState = res.data
                    } else {
                        queueState = null
                        retryTick += 1
                        return@LaunchedEffect
                    }
                }
                else -> Unit
            }
        }
    }

    // 2) Poll session state every 2.5s (bootPhase, streamReady, lock, intentCaption, pendingConfirmation, billing)
    LaunchedEffect(sessionId, retryTick) {
        val sid = sessionId.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        var consecutiveErrors = 0
        while (isActive) {
            runCatching { NajeDesktopApi.getSession(sid) }
                .onSuccess { view ->
                    consecutiveErrors = 0
                    session = view
                    BotComputerUseFeed.observeServerFlag(view.computerUse)
                    val incomingQueue = view.queueState?.takeIf { it.isActiveQueue }
                    queueState = if (incomingQueue != null && incomingQueue.position == null && queueState?.position != null) {
                        incomingQueue.copy(
                            position = queueState?.position,
                            queueLength = incomingQueue.queueLength ?: queueState?.queueLength,
                            estimatedWaitSec = incomingQueue.estimatedWaitSec ?: queueState?.estimatedWaitSec,
                        )
                    } else {
                        incomingQueue
                    }
                    trackpadEnabled = view.trackpadMode
                    if (view.state == "stopped" || view.state == "error") {
                        errorMsg = nc("توقفت جلسة الكمبيوتر.", "The computer session has stopped.")
                        closeWs(1000, "session_stopped")
                        return@LaunchedEffect
                    }
                }
                .onFailure { e ->
                    consecutiveErrors += 1
                    val code = (e as? ApiError)?.code ?: 0
                    if (code == 404 || code == 403 || code == 402 || consecutiveErrors >= 5) {
                        val (msg, sub) = mapComputerError(e)
                        errorMsg = msg
                        needsSub = sub
                        closeWs(1000, "poll_error")
                        return@LaunchedEffect
                    }
                }
            delay(2500)
        }
    }

    // 3) Connect WebSocket as soon as bootPhase == "live" (or streamReady)
    LaunchedEffect(sessionId, session?.bootPhase, session?.streamReady) {
        val s = session ?: return@LaunchedEffect
        if (sessionId.isNotBlank() && (s.bootPhase == "live" || s.streamReady) && wsRef == null && errorMsg == null) {
            connectStream(if (s.lock == "user") "control" else "view")
        }
    }

    // 4) Elapsed minutes ticker
    LaunchedEffect(session?.startedAt) {
        val start = session?.startedAt ?: return@LaunchedEffect
        while (isActive) {
            elapsedMin = max(1, ((System.currentTimeMillis() - start) / 60_000L).toInt() + 1)
            delay(10_000)
        }
    }

    // Cleanup WS on dispose
    DisposableEffect(Unit) {
        onDispose { closeWs(1000, "dispose") }
    }

    // Load workspace files when Files or Browser panel opens
    fun loadWorkspaceFiles(dir: String = "") {
        scope.launch {
            filesLoading = true
            filesError = null
            runCatching { Bots.computerInfo(dir.ifBlank { null }) }
                .onSuccess { info ->
                    filesList = info.files
                    currentDir = dir
                    if (dir.isBlank()) {
                        if (info.terminal.isNotBlank() && terminalLog.isBlank()) terminalLog = info.terminal
                        if (info.visits.isNotEmpty()) browserVisits = info.visits
                        if (info.url.isNotBlank() && (browserUrl == "https://" || browserUrl.isBlank())) {
                            browserUrl = info.url
                        }
                    }
                }
                .onFailure {
                    filesError = nc(
                        "تصفّح الملفات المباشر غير متاح لهذه الجلسة — يمكنك الطلب من ناجي عرض أو تعديل الملفات أدناه.",
                        "Direct file browsing isn't available for this session — ask Naje to inspect or edit files below.",
                    )
                }
            filesLoading = false
        }
    }

    LaunchedEffect(activePanel) {
        if (activePanel == ComputerToolPanel.FILES || activePanel == ComputerToolPanel.BROWSER) {
            loadWorkspaceFiles(currentDir)
        }
    }

    // Dispatch chat prompt with najeComputer:true (Acceptance #2)
    fun sendComputerPrompt(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        NajeComputerDesktop.ownerState?.enabled = true
        lastPromptSent = text
        val sender = NajeComputerDesktop.promptSender
        if (sender != null) {
            sender(text)
            showToast(nc("أُرسل الطلب إلى ناجي مع الكمبيوتر القوي", "Sent to Naje with Naje Computer enabled"))
            return
        }
        // Standalone fallback (when opened without a parent chat): start/dispatch task via desktop API or /api/generate with najeComputer:true
        scope.launch {
            runCatching {
                NajeDesktopApi.start(surface = "desktop", task = text, botName = displayBotName)
            }.onSuccess { started ->
                if (sessionId.isBlank()) {
                    sessionId = started.sessionId
                    NajeComputerDesktop.sessionId = started.sessionId
                }
                session = started
                showToast(nc("بدأ ناجي تنفيذ طلبك على الكمبيوتر", "Naje started your task on the computer"))
            }.onFailure { e ->
                val (msg, _) = mapComputerError(e)
                showToast(msg)
            }
        }
    }

    // Control actions
    fun handleTakeover() {
        if (sessionId.isBlank() || busyAction != null) return
        scope.launch {
            busyAction = "takeover"
            if (botControlsEnabled) runCatching { BotApi.setComputerHeld(true, sessionId) }.onSuccess {
                if (it is BotApiResult.Success) botHeld = it.data.held
            }
            runCatching { NajeDesktopApi.takeover(sessionId) }
                .onSuccess { ticket ->
                    botHeld = true
                    session = session?.copy(lock = "user", pendingConfirmation = null)
                    connectStream("control", ticket.wsUrl, ticket.expiresInSec)
                    showToast(nc("أنت تتحكم بالجهاز الآن", "You are now controlling the computer"))
                }
                .onFailure { e ->
                    val code = (e as? ApiError)?.code
                    showToast(
                        if (code == 409) nc("التحكّم محجوز حالياً", "Control is currently held")
                        else nc("تعذّر تولّي السيطرة", "Couldn't take control"),
                    )
                }
            busyAction = null
        }
    }

    fun handleHandback() {
        if (sessionId.isBlank() || busyAction != null) return
        overflowOpen = false
        if (activePanel == ComputerToolPanel.KEYBOARD) activePanel = ComputerToolPanel.NONE
        scope.launch {
            busyAction = "handback"
            if (botControlsEnabled) runCatching { BotApi.setComputerHeld(false, sessionId) }.onSuccess {
                if (it is BotApiResult.Success) botHeld = it.data.held
            }
            runCatching { NajeDesktopApi.handback(sessionId) }
                .onSuccess { ticket ->
                    botHeld = false
                    session = session?.copy(lock = "agent")
                    connectStream("view", ticket.wsUrl, ticket.expiresInSec)
                    BotComputerUseFeed.clearHandoff(sessionId)
                    showToast(nc("رجعت السيطرة لناجي ليكمّل الشغل", "Control returned to Naje"))
                }
                .onFailure {
                    showToast(nc("تعذّر إرجاع السيطرة", "Couldn't return control"))
                }
            busyAction = null
        }
    }

    fun handleBotHoldToggle() {
        if (busyAction != null) return
        val nextHeld = !(isControl || botHeld)
        scope.launch {
            busyAction = "hold"
            when (val res = BotApi.setComputerHeld(nextHeld, sessionId.ifBlank { null })) {
                is BotApiResult.Success -> {
                    botHeld = res.data.held
                    if (!res.data.held) BotComputerUseFeed.clearHandoff(sessionId)
                    if (isStreamLive && sessionId.isNotBlank()) {
                        busyAction = null
                        if (res.data.held && !isControl) handleTakeover()
                        else if (!res.data.held && isControl) handleHandback()
                        else showToast(
                            if (res.data.held) nc("أنت تتحكم بالشاشة الآن", "You're in control of the screen")
                            else nc("رجّعت السيطرة لناجي", "Control returned to Naje"),
                        )
                        return@launch
                    } else {
                        showToast(
                            res.data.messageAr ?: if (res.data.held) nc("الشاشة معك الآن", "You're in control now")
                            else nc("رجّعت السيطرة لناجي", "Control returned to Naje"),
                        )
                    }
                }
                is BotApiResult.ComingSoon -> showToast(if (Lang.en) res.messageEn else res.messageAr)
                is BotApiResult.Error -> showToast(res.error.message(Lang.en))
            }
            busyAction = null
        }
    }

    fun handleComputerApproval(approval: BotComputerApproval, decision: BotApprovalDecision) {
        if (busyAction != null) return
        val id = approval.approvalId
        if (id.isNullOrBlank()) {
            showToast(nc("قريباً — رد الموافقة من لوحة كمبيوتر ناجي.", "Coming soon — answer the approval from Naje Computer controls."))
            return
        }
        scope.launch {
            busyAction = "approval"
            when (val res = BotApi.decideApproval(id, decision)) {
                is BotApiResult.Success -> {
                    val status = if (decision == BotApprovalDecision.APPROVE) "approved" else "denied"
                    BotComputerUseFeed.resolveApproval(approval, status)
                    showToast(
                        if (decision == BotApprovalDecision.APPROVE) nc("تم السماح للإجراء.", "Action allowed.")
                        else nc("تم رفض الإجراء.", "Action denied."),
                    )
                }
                is BotApiResult.ComingSoon -> showToast(if (Lang.en) res.messageEn else res.messageAr)
                is BotApiResult.Error -> showToast(res.error.message(Lang.en))
            }
            busyAction = null
        }
    }

    fun handleComputerProgressCancel(progress: BotComputerProgress) {
        val taskId = progress.taskId ?: return
        if (busyAction != null) return
        scope.launch {
            busyAction = "progress_cancel"
            when (val res = BotApi.cancelTask(taskId)) {
                is BotApiResult.Success -> {
                    BotComputerUseFeed.markScreenProgressCancelled(taskId)
                    showToast(nc("تم إيقاف المهمة.", "Task cancelled."))
                }
                is BotApiResult.ComingSoon -> showToast(if (Lang.en) res.messageEn else res.messageAr)
                is BotApiResult.Error -> showToast(res.error.message(Lang.en))
            }
            busyAction = null
        }
    }

    // 2FA / sign-in handoff: auto-take control once the stream is actually live.
    LaunchedEffect(botHeld) {
        if (!botHeld) holdTakeoverTried = false
    }
    LaunchedEffect(botControlsEnabled, botHeld, isStreamLive, isControl, sessionId, busyAction) {
        if (!botControlsEnabled || !botHeld || !isStreamLive || isControl) return@LaunchedEffect
        if (sessionId.isBlank() || busyAction != null || holdTakeoverTried) return@LaunchedEffect
        holdTakeoverTried = true
        handleTakeover()
    }
    LaunchedEffect(computerUseEnabled, activeHandoff?.id, isStreamLive, isControl, sessionId, busyAction) {
        if (!computerUseEnabled || activeHandoff == null || !isStreamLive || isControl) return@LaunchedEffect
        if (sessionId.isBlank() || busyAction != null) return@LaunchedEffect
        if (BotComputerUseFeed.handoffAutoAttemptedAt > 0L) return@LaunchedEffect
        BotComputerUseFeed.markHandoffAutoAttempt()
        handleTakeover()
    }

    fun handleScreenshot() {
        if (sessionId.isBlank() || busyAction != null) return
        scope.launch {
            busyAction = "screenshot"
            try {
                val res = runCatching { NajeDesktopApi.screenshot(sessionId) }.getOrNull()
                if (res == null) {
                    showToast(nc("تعذّر أخذ لقطة شاشة", "Couldn't capture screenshot"))
                    return@launch
                }
                // Decode, write, and share must all be guarded: any of them can throw
                // (bad base64, IO failure, no share target) and onSuccess alone would crash.
                val shared = runCatching {
                    val bytes = withContext(Dispatchers.IO) {
                        Base64.decode(res.second.substringAfter("base64,", res.second), Base64.DEFAULT)
                    }
                    val ext = deckImageExt(res.first.ifBlank { "image/jpeg" })
                    val file = withContext(Dispatchers.IO) {
                        File(File(ctx.cacheDir, "shared").apply { mkdirs() }, "naje-computer-${System.currentTimeMillis()}.$ext").apply { writeBytes(bytes) }
                    }
                    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
                    ctx.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND)
                                .setType(res.first.ifBlank { "image/jpeg" })
                                .putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                            nc("لقطة شاشة الكمبيوتر", "Computer screenshot"),
                        ),
                    )
                }.isSuccess
                if (!shared) showToast(nc("تعذّر أخذ لقطة شاشة", "Couldn't capture screenshot"))
            } finally {
                busyAction = null
            }
        }
    }

    fun handleClipboard(action: String) {
        overflowOpen = false
        if (!isControl || sessionId.isBlank()) {
            showToast(nc("تولَّ السيطرة أولاً لاستخدام الحافظة", "Take control first to use clipboard"))
            return
        }
        scope.launch {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            if (action == "paste") {
                val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                if (clipText.isBlank()) {
                    showToast(nc("الحافظة فاضية", "Clipboard is empty"))
                    return@launch
                }
                runCatching { NajeDesktopApi.clipboardPaste(sessionId, clipText) }
                    .onSuccess { showToast(nc("تم اللصق في الكمبيوتر", "Pasted to computer")) }
                    .onFailure { showToast(nc("تعذّر اللصق", "Couldn't paste")) }
            } else {
                runCatching { NajeDesktopApi.clipboardCopy(sessionId) }
                    .onSuccess { text ->
                        cm?.setPrimaryClip(ClipData.newPlainText("naje_computer", text))
                        showToast(nc("تم النسخ للحافظة", "Copied to clipboard"))
                    }
                    .onFailure { showToast(nc("تعذّر النسخ", "Couldn't copy")) }
            }
        }
    }

    fun handleToggleTrackpad() {
        val next = !trackpadEnabled
        trackpadEnabled = next
        overflowOpen = false
        if (sessionId.isNotBlank()) {
            scope.launch { runCatching { NajeDesktopApi.setTrackpad(sessionId, next) } }
        }
        showToast(if (next) nc("تم تفعيل وضع لوحة التتبع", "Trackpad mode enabled") else nc("تم إيقاف وضع لوحة التتبع", "Trackpad mode disabled"))
    }

    fun handleRecenter() {
        overflowOpen = false
        cursorNorm = Offset(0.5f, 0.5f)
        if (sessionId.isNotBlank()) {
            scope.launch { runCatching { NajeDesktopApi.recenter(sessionId) } }
            if (wsConnected) wsRef?.send(JSONObject().put("type", "recenter").toString())
        }
        showToast(nc("تمت إعادة توسيط المؤشر", "Cursor recentered"))
    }

    fun handleConfirmDecision(decision: String) {
        if (decision == "takeover") {
            handleTakeover()
            return
        }
        if (sessionId.isBlank()) return
        scope.launch {
            runCatching { NajeDesktopApi.resolveConfirm(sessionId, decision) }
            session = session?.copy(pendingConfirmation = null)
        }
    }

    fun handleStopSession() {
        helpOpen = false
        scope.launch {
            runCatching { NajeDesktopApi.stop() }
            closeWs(1000, "user_stop")
            onClose(true)
        }
    }

    fun runTerminalCommand() {
        val cmd = terminalCmd.trim()
        if (cmd.isEmpty() || terminalBusy) return
        terminalCmd = ""
        terminalLog += "$ $cmd\n"
        terminalBusy = true
        scope.launch {
            val res = runCatching { Bots.computerShell(cmd) }
            res.onSuccess { d ->
                val out = d.optString("output").ifBlank { if (d.optBoolean("ok", true)) nc("تم التنفيذ.", "Done.") else nc("فشل الأمر.", "Command failed.") }
                terminalLog += "$out\n"
            }.onFailure {
                // Fallback when shell endpoint isn't open for this account: forward via desktop control WS or najeComputer prompt
                if (isControl && wsConnected) {
                    sendRemoteInput("type", args = JSONObject().put("text", cmd))
                    sendRemoteInput("press_key", args = JSONObject().put("key", "Enter"))
                    terminalLog += nc("(أُرسل إلى شاشة الكمبيوتر)\n", "(Sent to desktop screen)\n")
                } else {
                    sendComputerPrompt(
                        nc("نفّذ هذا الأمر في الطرفية على الكمبيوتر واعرض النتيجة: $cmd", "Run this terminal command on the computer and show the output: $cmd"),
                    )
                    terminalLog += nc("(أُرسل إلى ناجي للتنفيذ على الكمبيوتر)\n", "(Sent to Naje to run on the computer)\n")
                }
            }
            terminalBusy = false
        }
    }

    fun navigateBrowser(rawUrl: String) {
        val cleaned = rawUrl.trim()
        if (cleaned.isEmpty()) return
        val fullUrl = if (cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true)) cleaned else "https://$cleaned"
        browserUrl = fullUrl
        if (isControl && wsConnected) {
            scope.launch {
                // Focus browser address bar (Ctrl+L), type URL, press Enter
                sendRemoteInput("hotkey", args = JSONObject().put("keys", org.json.JSONArray(listOf("Control", "l"))))
                delay(120)
                sendRemoteInput("type", args = JSONObject().put("text", fullUrl))
                delay(100)
                sendRemoteInput("press_key", args = JSONObject().put("key", "Enter"))
                showToast(nc("جارٍ فتح الرابط في المتصفح…", "Opening URL in browser…"))
            }
        } else {
            scope.launch {
                val acted = runCatching { Bots.computerAct("navigate", JSONObject().put("url", fullUrl)) }
                if (acted.isSuccess) {
                    showToast(nc("تم توجيه المتصفح إلى الرابط", "Navigated browser to URL"))
                } else {
                    sendComputerPrompt(nc("افتح هذا الرابط في المتصفح على الكمبيوتر: $fullUrl", "Open this URL in the computer browser: $fullUrl"))
                }
            }
        }
    }

    BackHandler {
        when {
            helpOpen -> helpOpen = false
            overflowOpen -> overflowOpen = false
            activePanel != ComputerToolPanel.NONE -> activePanel = ComputerToolPanel.NONE
            else -> requestClose(false)
        }
    }

    val pulseAlpha by rememberInfiniteTransition(label = "nc_pulse").animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "alpha",
    )

    CompositionLocalProvider(LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF0B0B0C))
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Column(Modifier.fillMaxSize()) {
                // ── Top Header ───────────────────────────────────────────────────
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .background(Color(0xFF141416))
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { requestClose(false) }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, nc("رجوع", "Back"), tint = Color.White)
                    }
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuMonitor, null, Modifier.size(15.dp), tint = Color(0xFF121212))
                        }
                        Text(
                            displayBotName,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        // Truthful Live / Connecting / Queued («بالدور») / Offline status badge
                        val activeHeaderQueue = queueState?.takeIf { it.isActiveQueue } ?: session?.queueState?.takeIf { it.isActiveQueue }
                        if (botControlsEnabled || activeHeaderQueue != null) {
                            val chipState = if (activeHeaderQueue != null) {
                                BotComputerPowerState.QUEUED
                            } else {
                                resolveBotComputerPowerState(session = session, hasError = errorMsg != null, isStreamLive = isStreamLive)
                            }
                            BotComputerPowerChip(
                                state = chipState,
                                queuePosition = activeHeaderQueue?.position,
                                darkOverlay = true,
                                onClick = if (botControlsEnabled) ({ botControlsOpen = true }) else null,
                            )
                        } else {
                            val (statusText, dotColor, pulse) = when {
                                errorMsg != null -> Triple(nc("غير متصل", "Unavailable"), Color(0xFFEF4444), false)
                                isStreamLive && isControl -> Triple(nc("أنت تتحكّم", "In control"), Color(0xFF10B981), false)
                                isStreamLive -> Triple(nc("مباشر", "Live"), Color(0xFF5C7CFA), false)
                                wsReconnecting -> Triple(nc("إعادة الاتصال…", "Reconnecting…"), Color(0xFFF59E0B), true)
                                else -> Triple(nc("جارٍ الاتصال…", "Connecting…"), Color(0xFFF59E0B), true)
                            }
                            Row(
                                Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFF1E1E22))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(7.dp)
                                        .graphicsLayer { alpha = if (pulse) pulseAlpha else 1f }
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                                Text(statusText, color = Color.White.copy(alpha = 0.92f), fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                            }
                        }
                    }

                    // Header right actions: Screenshot, Overflow menu, Help/Info
                    IconButton(onClick = { handleScreenshot() }, enabled = sessionId.isNotBlank() && busyAction == null) {
                        Icon(LuCamera, nc("لقطة شاشة", "Screenshot"), Modifier.size(19.dp), tint = Color.White.copy(alpha = if (sessionId.isNotBlank()) 0.9f else 0.35f))
                    }
                    Box {
                        IconButton(onClick = { overflowOpen = !overflowOpen }) {
                            Icon(LuEllipsisVertical, nc("خيارات التحكّم", "Control options"), Modifier.size(19.dp), tint = Color.White.copy(alpha = 0.9f))
                        }
                        DropdownMenu(
                            expanded = overflowOpen,
                            onDismissRequest = { overflowOpen = false },
                            containerColor = Color(0xFF1A1A1E),
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(nc("وضع لوحة التتبع", "Trackpad mode"), color = Color.White, fontSize = 13.sp)
                                        if (trackpadEnabled) Icon(LuCheck, null, Modifier.size(14.dp), tint = Color(0xFF10B981))
                                    }
                                },
                                leadingIcon = { Icon(Icons.Outlined.OpenWith, null, Modifier.size(16.dp), tint = Color.White) },
                                onClick = { handleToggleTrackpad() },
                            )
                            DropdownMenuItem(
                                text = { Text(nc("إعادة توسيط المؤشر", "Recenter cursor"), color = Color.White, fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Outlined.TouchApp, null, Modifier.size(16.dp), tint = Color.White) },
                                onClick = { handleRecenter() },
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                            DropdownMenuItem(
                                text = { Text(nc("لصق في الكمبيوتر", "Paste to computer"), color = Color.White, fontSize = 13.sp) },
                                leadingIcon = { Icon(LuDownload, null, Modifier.size(16.dp), tint = Color.White) },
                                onClick = { handleClipboard("paste") },
                            )
                            DropdownMenuItem(
                                text = { Text(nc("نسخ من الكمبيوتر", "Copy from computer"), color = Color.White, fontSize = 13.sp) },
                                leadingIcon = { Icon(LuCopy, null, Modifier.size(16.dp), tint = Color.White) },
                                onClick = { handleClipboard("copy") },
                            )
                            if (botControlsEnabled) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                                DropdownMenuItem(
                                    text = { Text(nc("معاينة المنافذ والصيانة", "Port preview & maintenance"), color = Color.White, fontSize = 13.sp) },
                                    leadingIcon = { Icon(LuSettings, null, Modifier.size(16.dp), tint = Color.White) },
                                    onClick = { overflowOpen = false; botControlsOpen = true },
                                )
                            }
                        }
                    }
                    IconButton(onClick = { helpOpen = true; overflowOpen = false }) {
                        Icon(Icons.Outlined.HelpOutline, nc("معلومات الجلسة", "Session info"), Modifier.size(20.dp), tint = Color.White.copy(alpha = 0.9f))
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                val agentToolsOn = AgentUiFlags.anyEnabled
                if (agentToolsOn && !session?.toolRows.isNullOrEmpty()) {
                    AgentToolRowsStrip(session!!.toolRows, onDark = true)
                }
                if (agentToolsOn && AgentUiFlags.execApprovals && !session?.execApprovals.isNullOrEmpty()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF141416))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        session!!.execApprovals.take(2).forEach { approval ->
                            AgentApprovalCard(
                                approval = approval,
                                onDark = true,
                                onDecision = { choice ->
                                    val cur = session?.execApprovals?.firstOrNull { it.id == approval.id }
                                    if (cur != null && cur.decisionState != AgentDecisionState.SENDING &&
                                        cur.decisionState != AgentDecisionState.SUCCEEDED
                                    ) {
                                        session = session?.let { s ->
                                            s.copy(execApprovals = s.execApprovals.map {
                                                if (it.id == approval.id) it.copy(
                                                    decisionState = AgentDecisionState.SENDING,
                                                    decisionError = null,
                                                ) else it
                                            })
                                        }
                                        scope.launch {
                                            if (AgentToolApi.decideApproval(approval.id, choice)) {
                                                session = session?.let { s ->
                                                    s.copy(execApprovals = s.execApprovals.map {
                                                        if (it.id == approval.id) it.copy(
                                                            decided = choice,
                                                            decisionState = AgentDecisionState.SUCCEEDED,
                                                        ) else it
                                                    })
                                                }
                                            } else {
                                                session = session?.let { s ->
                                                    s.copy(execApprovals = s.execApprovals.map {
                                                        if (it.id == approval.id) it.copy(
                                                            decisionState = AgentDecisionState.FAILED,
                                                            decisionError = nc(
                                                                "تعذّر إرسال قرارك حالياً. أعد المحاولة.",
                                                                "Could not send the decision right now. Try again.",
                                                            ),
                                                        ) else it
                                                    })
                                                }
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

                // ── Main Viewport Stage ──────────────────────────────────────────
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(if (isStreamLive) Color.Black else Color(0xFF121214)),
                    contentAlignment = Alignment.Center,
                ) {
                    val activeQueue = queueState?.takeIf { it.isActiveQueue } ?: session?.queueState?.takeIf { it.isActiveQueue }
                    when {
                        activeQueue != null && !isStreamLive -> {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 24.dp)
                                    .widthIn(max = 400.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                BotComputerQueueCard(
                                    queue = activeQueue,
                                    darkOverlay = true,
                                    busy = busyAction == "queue",
                                    onRefresh = {
                                        if (busyAction != null) return@BotComputerQueueCard
                                        scope.launch {
                                            busyAction = "queue"
                                            when (val r = BotApi.getComputerQueueStatus(sessionId.ifBlank { null })) {
                                                is BotApiResult.Success -> {
                                                    if (r.data.isActiveQueue) {
                                                        queueState = r.data
                                                    } else {
                                                        queueState = null
                                                        retryTick += 1
                                                    }
                                                }
                                                else -> retryTick += 1
                                            }
                                            busyAction = null
                                        }
                                    },
                                    onLeaveQueue = {
                                        if (busyAction != null) return@BotComputerQueueCard
                                        scope.launch {
                                            busyAction = "queue"
                                            // Only close on explicit server confirmation: an ambiguous
                                            // response keeps the ticket live so a computer session
                                            // (and its quota burn) cannot start unnoticed.
                                            when (val lr = BotApi.leaveComputerQueue(activeQueue.ticketId)) {
                                                is BotApiResult.Success -> {
                                                    if (lr.data) {
                                                        queueState = null
                                                        busyAction = null
                                                        onClose(true)
                                                    } else {
                                                        busyAction = null
                                                    }
                                                }
                                                is BotApiResult.ComingSoon -> {
                                                    busyAction = null
                                                }
                                                is BotApiResult.Error -> {
                                                    errorMsg = nc(
                                                        "تعذّر إلغاء الانتظار: ${lr.error.messageAr}",
                                                        "Could not leave the queue: ${lr.error.messageEn}",
                                                    )
                                                    busyAction = null
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                        }

                        errorMsg != null -> {
                            Column(
                                Modifier
                                    .padding(horizontal = 24.dp)
                                    .widthIn(max = 380.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xFF1A1A1E))
                                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                                    .padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(LuMonitor, null, Modifier.size(32.dp), tint = Color.White.copy(alpha = 0.6f))
                                Text(
                                    nc("بث سطح المكتب غير متاح حالياً", "Live desktop stream unavailable"),
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    errorMsg!!,
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (needsSub) {
                                        Button(
                                            onClick = { PayGate.show = true },
                                            colors = ButtonDefaults.buttonColors(Color.White, Color(0xFF121212)),
                                            shape = CircleShape,
                                        ) {
                                            Text(nc("عرض الباقات", "View plans"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                errorMsg = null
                                                sessionId = ""
                                                session = null
                                                hasReceivedFrame = false
                                                retryTick += 1
                                            },
                                            colors = ButtonDefaults.buttonColors(Color.White, Color(0xFF121212)),
                                            shape = CircleShape,
                                        ) {
                                            Text(nc("إعادة المحاولة", "Retry"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { requestClose(false) },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    ) {
                                        Text(nc("رجوع", "Back"), fontSize = 13.sp)
                                    }
                                }
                            }
                        }

                        !isStreamLive -> {
                            val acquiringDone = session?.bootPhase == "opening_screen" || session?.bootPhase == "live"
                            val screenOpenDone = session?.bootPhase == "live"
                            Column(
                                Modifier.padding(28.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Text(
                                    nc("جارٍ تجهيز الكمبيوتر القوي…", "Preparing Naje Computer…"),
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                BootStepRow(nc("الحصول على آلة", "Acquiring machine"), done = acquiringDone, active = !acquiringDone)
                                BootStepRow(nc("جارٍ فتح شاشته", "Opening desktop screen"), done = screenOpenDone, active = acquiringDone && !screenOpenDone)
                                BootStepRow(
                                    if (wsReconnecting) nc("إعادة الاتصال بالبث المباشر", "Reconnecting live stream")
                                    else nc("الاتصال بالبث المباشر", "Connecting live stream"),
                                    done = false,
                                    active = screenOpenDone,
                                )
                                if (streamEverConnected && !wsConnected) {
                                    Text(
                                        nc("انقطع البث مؤقتاً — نحاول إعادة الاتصال تلقائياً", "Stream interrupted — reconnecting automatically"),
                                        color = Color(0xFFFBBF24),
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }

                        else -> {
                            var viewportSize by remember { mutableStateOf(IntSize.Zero) }
                            var scrollAccum by remember { mutableFloatStateOf(0f) }

                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .onSizeChanged { viewportSize = it }
                                    .pointerInput(isControl, trackpadEnabled, frameWidth, frameHeight, wsConnected, computerUseEnabled, activeHandoff?.id) {
                                        detectTapGestures(
                                            onTap = { offset ->
                                                overflowOpen = false
                                                val rect = fittedRect(
                                                    viewportSize.width.toFloat(),
                                                    viewportSize.height.toFloat(),
                                                    frameWidth.toFloat(),
                                                    frameHeight.toFloat(),
                                                )
                                                if (trackpadEnabled) {
                                                    val px = (cursorNorm.x * frameWidth).roundToInt().coerceIn(0, frameWidth)
                                                    val py = (cursorNorm.y * frameHeight).roundToInt().coerceIn(0, frameHeight)
                                                    sendRemoteInput("click", px, py)
                                                    tapMarker = Offset(rect[0] + cursorNorm.x * rect[2], rect[1] + cursorNorm.y * rect[3])
                                                } else {
                                                    val nx = ((offset.x - rect[0]) / max(1f, rect[2])).coerceIn(0f, 1f)
                                                    val ny = ((offset.y - rect[1]) / max(1f, rect[3])).coerceIn(0f, 1f)
                                                    cursorNorm = Offset(nx, ny)
                                                    val px = (nx * frameWidth).roundToInt().coerceIn(0, frameWidth)
                                                    val py = (ny * frameHeight).roundToInt().coerceIn(0, frameHeight)
                                                    if (sendRemoteInput("click", px, py)) {
                                                        tapMarker = offset
                                                    }
                                                }
                                                // 2FA / sign-in: a tap on the live screen opens the on-screen keyboard
                                                // so the user can type the password or one-time code into the computer.
                                                if (computerUseEnabled && activeHandoff != null) {
                                                    activePanel = ComputerToolPanel.KEYBOARD
                                                    scope.launch {
                                                        delay(90)
                                                        runCatching { keyboardFocus.requestFocus() }
                                                        keyboardController?.show()
                                                    }
                                                }
                                            },
                                            onDoubleTap = { offset ->
                                                val rect = fittedRect(
                                                    viewportSize.width.toFloat(),
                                                    viewportSize.height.toFloat(),
                                                    frameWidth.toFloat(),
                                                    frameHeight.toFloat(),
                                                )
                                                val nx = if (trackpadEnabled) cursorNorm.x else ((offset.x - rect[0]) / max(1f, rect[2])).coerceIn(0f, 1f)
                                                val ny = if (trackpadEnabled) cursorNorm.y else ((offset.y - rect[1]) / max(1f, rect[3])).coerceIn(0f, 1f)
                                                sendRemoteInput("double_click", (nx * frameWidth).roundToInt(), (ny * frameHeight).roundToInt())
                                            },
                                            onLongPress = { offset ->
                                                val rect = fittedRect(
                                                    viewportSize.width.toFloat(),
                                                    viewportSize.height.toFloat(),
                                                    frameWidth.toFloat(),
                                                    frameHeight.toFloat(),
                                                )
                                                val nx = if (trackpadEnabled) cursorNorm.x else ((offset.x - rect[0]) / max(1f, rect[2])).coerceIn(0f, 1f)
                                                val ny = if (trackpadEnabled) cursorNorm.y else ((offset.y - rect[1]) / max(1f, rect[3])).coerceIn(0f, 1f)
                                                sendRemoteInput("right_click", (nx * frameWidth).roundToInt(), (ny * frameHeight).roundToInt())
                                                showToast(nc("نقرة يمين", "Right click"))
                                            },
                                        )
                                    }
                                    .pointerInput(isControl, trackpadEnabled, frameWidth, frameHeight, wsConnected) {
                                        detectDragGestures(
                                            onDragEnd = { scrollAccum = 0f },
                                            onDragCancel = { scrollAccum = 0f },
                                        ) { change, dragAmount ->
                                            if (!isControl || !wsConnected) return@detectDragGestures
                                            change.consume()
                                            val rect = fittedRect(
                                                viewportSize.width.toFloat(),
                                                viewportSize.height.toFloat(),
                                                frameWidth.toFloat(),
                                                frameHeight.toFloat(),
                                            )
                                            if (trackpadEnabled) {
                                                val dx = dragAmount.x / max(1f, rect[2])
                                                val dy = dragAmount.y / max(1f, rect[3])
                                                val nx = (cursorNorm.x + dx * 1.4f).coerceIn(0f, 1f)
                                                val ny = (cursorNorm.y + dy * 1.4f).coerceIn(0f, 1f)
                                                cursorNorm = Offset(nx, ny)
                                                sendRemoteInput("move", (nx * frameWidth).roundToInt(), (ny * frameHeight).roundToInt())
                                            } else {
                                                // Direct mode: vertical drag forwards scroll events
                                                scrollAccum += dragAmount.y
                                                if (abs(scrollAccum) >= 36f) {
                                                    val dir = if (scrollAccum < 0f) "down" else "up"
                                                    scrollAccum = 0f
                                                    val px = (cursorNorm.x * frameWidth).roundToInt()
                                                    val py = (cursorNorm.y * frameHeight).roundToInt()
                                                    sendRemoteInput(
                                                        "scroll",
                                                        px,
                                                        py,
                                                        JSONObject().put("direction", dir).put("magnitude", 3),
                                                    )
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                val bmp = frameBitmap
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = nc("شاشة الكمبيوتر القوي", "Naje Computer screen"),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    // Stream connected, waiting for first video frame
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                                        Text(
                                            nc("متصل — بانتظار أول إطار للشاشة…", "Connected — waiting for first screen frame…"),
                                            color = Color.White.copy(alpha = 0.75f),
                                            fontSize = 13.sp,
                                        )
                                    }
                                }

                                // Virtual trackpad cursor indicator
                                if (isControl && trackpadEnabled && viewportSize.width > 0 && viewportSize.height > 0) {
                                    val rect = fittedRect(
                                        viewportSize.width.toFloat(),
                                        viewportSize.height.toFloat(),
                                        frameWidth.toFloat(),
                                        frameHeight.toFloat(),
                                    )
                                    val cx = (rect[0] + cursorNorm.x * rect[2]).roundToInt()
                                    val cy = (rect[1] + cursorNorm.y * rect[3]).roundToInt()
                                    Box(
                                        Modifier
                                            .align(Alignment.TopStart)
                                            .offset { IntOffset(cx - 10, cy - 10) }
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.5f))
                                            .border(2.dp, Color.White, CircleShape),
                                    )
                                }

                                // Tap feedback ripple
                                tapMarker?.let { pt ->
                                    Box(
                                        Modifier
                                            .align(Alignment.TopStart)
                                            .offset { IntOffset(pt.x.roundToInt() - 16, pt.y.roundToInt() - 16) }
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                                    )
                                }
                            }
                        }
                    }

                    // Top floating intent caption + computer-use handoff / approval / progress banners
                    val caption = session?.intentCaption ?: lastPromptSent?.let { nc("الطلب: $it", "Task: $it") }
                    val showHandoff = computerUseEnabled && activeHandoff != null && errorMsg == null
                    val showApproval = computerUseEnabled && activeScreenApproval != null && errorMsg == null && !showHandoff
                    val showProgress = computerUseEnabled && activeScreenProgress != null && errorMsg == null && !showHandoff && !showApproval
                    if (showHandoff || showApproval || showProgress || (!caption.isNullOrBlank() && errorMsg == null)) {
                        Column(
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp, start = 12.dp, end = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (showHandoff) {
                                val handoff = activeHandoff!!
                                BotComputerHandoffBanner(
                                    handoff = handoff,
                                    held = isControl || botHeld,
                                    busy = busyAction == "takeover" || busyAction == "handback" || busyAction == "hold",
                                    onTakeControl = { handleTakeover() },
                                    onReturnControl = { handleHandback() },
                                    dark = true,
                                )
                            }
                            if (showApproval) {
                                val approval = activeScreenApproval!!
                                BotComputerApprovalCard(
                                    approval = approval,
                                    busy = busyAction == "approval",
                                    dark = true,
                                    onAllow = { handleComputerApproval(approval, BotApprovalDecision.APPROVE) },
                                    onDeny = { handleComputerApproval(approval, BotApprovalDecision.DENY) },
                                    onTakeControl = {
                                        BotComputerUseFeed.resolveApproval(approval, approval.status)
                                        handleTakeover()
                                    },
                                )
                            }
                            if (showProgress) {
                                val progress = activeScreenProgress!!
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    BotComputerProgressPill(progress)
                                    if (progress.canCancel && progress.taskId != null) {
                                        Text(
                                            if (busyAction == "progress_cancel") "…" else nc("إلغاء", "Cancel"),
                                            color = Color.White.copy(alpha = 0.9f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color(0xCC3A1D1D))
                                                .border(1.dp, Color(0x66EF4444), CircleShape)
                                                .clickable(enabled = busyAction == null) { handleComputerProgressCancel(progress) }
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                            if (!caption.isNullOrBlank() && !showHandoff && !showApproval && !showProgress) {
                                Box(
                                    Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xD916161A))
                                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        caption,
                                        color = Color.White.copy(alpha = 0.9f),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    // Toast pill
                    toastMsg?.let { msg ->
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp, start = 16.dp, end = 16.dp)
                                .clip(CircleShape)
                                .background(Color(0xEE1F1F24))
                                .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(msg, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // ── Expandable Tool Panels (Files / Terminal / Browser / Keyboard) ──
                AnimatedVisibility(visible = activePanel != ComputerToolPanel.NONE) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .background(Color(0xFF141418))
                            .border(1.dp, Color.White.copy(alpha = 0.08f)),
                    ) {
                        when (activePanel) {
                            ComputerToolPanel.FILES -> {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(LuFolder, null, Modifier.size(16.dp), tint = Color.White)
                                    Text(
                                        if (currentDir.isBlank()) nc("الملفات", "Files") else "${nc("الملفات", "Files")} · $currentDir",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (currentDir.isNotBlank()) {
                                        Text(
                                            nc("أعلى", "Up"),
                                            color = Color(0xFF93C5FD),
                                            fontSize = 12.sp,
                                            modifier = Modifier.clickable {
                                                filePreview = null
                                                val parent = if (currentDir.contains('/')) currentDir.substringBeforeLast('/') else ""
                                                loadWorkspaceFiles(parent)
                                            }.padding(horizontal = 6.dp, vertical = 4.dp),
                                        )
                                    }
                                    IconButton(onClick = { uploadPicker.launch(arrayOf("*/*")) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Outlined.UploadFile, nc("رفع ملف", "Upload file"), Modifier.size(16.dp), tint = Color.White)
                                    }
                                    IconButton(onClick = { loadWorkspaceFiles(currentDir) }, modifier = Modifier.size(30.dp)) {
                                        Icon(LuRotateCw, nc("تحديث", "Refresh"), Modifier.size(15.dp), tint = Color.White)
                                    }
                                    IconButton(onClick = { activePanel = ComputerToolPanel.NONE }, modifier = Modifier.size(30.dp)) {
                                        Icon(LuX, nc("إغلاق", "Close"), Modifier.size(15.dp), tint = Color.White.copy(alpha = 0.7f))
                                    }
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                if (filesLoading) {
                                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                    }
                                } else if (filePreview != null) {
                                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(filePreviewName.orEmpty(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(nc("رجوع للقائمة", "Back to list"), color = Color(0xFF93C5FD), fontSize = 11.sp, modifier = Modifier.clickable { filePreview = null })
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            filePreview!!.take(2500),
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontSize = 11.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp).verticalScroll(rememberScrollState()),
                                        )
                                    }
                                } else if (filesError != null || filesList.isEmpty()) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            filesError ?: nc("لا توجد ملفات في المجلد الحالي.", "No files in this folder yet."),
                                            color = Color.White.copy(alpha = 0.72f),
                                            fontSize = 12.sp,
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                sendComputerPrompt(nc("اعرض لي الملفات الموجودة حالياً على الكمبيوتر.", "List the current files on the computer."))
                                                activePanel = ComputerToolPanel.NONE
                                            },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                        ) {
                                            Text(nc("اطلب من ناجي عرض الملفات", "Ask Naje to list files"), fontSize = 12.sp)
                                        }
                                    }
                                } else {
                                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 200.dp)) {
                                        items(filesList, key = { it.path }) { f ->
                                            Row(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        if (f.dir) {
                                                            loadWorkspaceFiles(f.path)
                                                        } else {
                                                            scope.launch {
                                                                runCatching { Bots.computerInfo(f.path) }
                                                                    .onSuccess { d ->
                                                                        filePreviewName = f.path
                                                                        filePreview = d.content.ifBlank { nc("الملف فارغ.", "File is empty.") }
                                                                    }
                                                                    .onFailure { showToast(nc("تعذّرت قراءة الملف", "Couldn't read file")) }
                                                            }
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Icon(if (f.dir) LuFolder else LuFileText, null, Modifier.size(15.dp), tint = if (f.dir) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.75f))
                                                Text(f.path, color = Color.White, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                if (!f.dir && f.size > 0L) {
                                                    Text("${max(1L, f.size / 1024L)} KB", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
                                                }
                                            }
                                            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                                        }
                                    }
                                }
                            }

                            ComputerToolPanel.TERMINAL -> {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(LuTerminal, null, Modifier.size(16.dp), tint = Color(0xFF34D399))
                                    Text(nc("الطرفية", "Terminal"), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    if (terminalLog.isNotBlank()) {
                                        Text(nc("مسح", "Clear"), color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, modifier = Modifier.clickable { terminalLog = "" }.padding(horizontal = 6.dp))
                                    }
                                    IconButton(onClick = { activePanel = ComputerToolPanel.NONE }, modifier = Modifier.size(30.dp)) {
                                        Icon(LuX, nc("إغلاق", "Close"), Modifier.size(15.dp), tint = Color.White.copy(alpha = 0.7f))
                                    }
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 76.dp, max = 140.dp)
                                        .background(Color(0xFF0A0A0C))
                                        .verticalScroll(rememberScrollState())
                                        .padding(10.dp),
                                ) {
                                    Text(
                                        terminalLog.ifBlank { nc("$ اكتب أمراً لتشغيله على الكمبيوتر…", "$ Type a command to run on the computer…") },
                                        color = if (terminalLog.isBlank()) Color.White.copy(alpha = 0.45f) else Color(0xFFD1FAE5),
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFF101014))
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text("$", color = Color(0xFF34D399), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        BasicTextField(
                                            value = terminalCmd,
                                            onValueChange = { terminalCmd = it },
                                            singleLine = true,
                                            textStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                                            cursorBrush = SolidColor(Color.White),
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                            keyboardActions = KeyboardActions(onSend = { runTerminalCommand() }),
                                            modifier = Modifier.weight(1f),
                                            decorationBox = { inner ->
                                                if (terminalCmd.isEmpty()) Text("ls -la", color = Color.White.copy(alpha = 0.35f), fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                                                inner()
                                            },
                                        )
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (terminalCmd.isNotBlank() && !terminalBusy) Color.White else Color.White.copy(alpha = 0.15f))
                                                .clickable(enabled = terminalCmd.isNotBlank() && !terminalBusy) { runTerminalCommand() }
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                if (terminalBusy) "…" else nc("تشغيل", "Run"),
                                                color = if (terminalCmd.isNotBlank() && !terminalBusy) Color(0xFF121212) else Color.White.copy(alpha = 0.5f),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }

                            ComputerToolPanel.BROWSER -> {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(LuGlobe, null, Modifier.size(16.dp), tint = Color(0xFF60A5FA))
                                    Text(nc("المتصفح", "Browser"), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    if (isControl && wsConnected) {
                                        Text(
                                            nc("تحديث", "Reload"),
                                            color = Color(0xFF93C5FD),
                                            fontSize = 11.5.sp,
                                            modifier = Modifier.clickable {
                                                sendRemoteInput("hotkey", args = JSONObject().put("keys", org.json.JSONArray(listOf("Control", "r"))))
                                            }.padding(horizontal = 6.dp, vertical = 4.dp),
                                        )
                                    }
                                    IconButton(onClick = { activePanel = ComputerToolPanel.NONE }, modifier = Modifier.size(30.dp)) {
                                        Icon(LuX, nc("إغلاق", "Close"), Modifier.size(15.dp), tint = Color.White.copy(alpha = 0.7f))
                                    }
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0xFF0A0A0D))
                                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                        ) {
                                            BasicTextField(
                                                value = browserUrl,
                                                onValueChange = { browserUrl = it },
                                                singleLine = true,
                                                textStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                                                cursorBrush = SolidColor(Color.White),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                                keyboardActions = KeyboardActions(onGo = { navigateBrowser(browserUrl) }),
                                                modifier = Modifier.fillMaxWidth(),
                                                decorationBox = { inner ->
                                                    if (browserUrl.isEmpty()) Text("https://example.com", color = Color.White.copy(alpha = 0.35f), fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                                                    inner()
                                                },
                                            )
                                        }
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color.White)
                                                .clickable { navigateBrowser(browserUrl) }
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                        ) {
                                            Text(nc("فتح", "Go"), color = Color(0xFF121212), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                if (browserVisits.isNotEmpty()) {
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        browserVisits.take(6).forEach { v ->
                                            val label = v.title.ifBlank { v.url.removePrefix("https://").removePrefix("http://").substringBefore('/') }
                                            Text(
                                                label,
                                                color = Color.White.copy(alpha = 0.85f),
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.1f))
                                                    .clickable { navigateBrowser(v.url) }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            ComputerToolPanel.KEYBOARD -> {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Outlined.Keyboard, null, Modifier.size(16.dp), tint = Color.White)
                                    Text(nc("لوحة المفاتيح", "Keyboard"), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    if (USER_DESKTOP_TAKEOVER_ENABLED && !isControl && isStreamLive) {
                                        Text(
                                            nc("تولَّ السيطرة للكتابة", "Take control to type"),
                                            color = Color(0xFFFBBF24),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable { handleTakeover() }.padding(horizontal = 6.dp, vertical = 4.dp),
                                        )
                                    }
                                    IconButton(onClick = { activePanel = ComputerToolPanel.NONE }, modifier = Modifier.size(30.dp)) {
                                        Icon(LuX, nc("إغلاق", "Close"), Modifier.size(15.dp), tint = Color.White.copy(alpha = 0.7f))
                                    }
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                // Special keys strip
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    listOf(
                                        "Enter" to "Enter",
                                        "Backspace" to "⌫",
                                        "Tab" to "Tab",
                                        "Escape" to "Esc",
                                        "ArrowUp" to "↑",
                                        "ArrowDown" to "↓",
                                        "ArrowLeft" to "←",
                                        "ArrowRight" to "→",
                                    ).forEach { (keyName, label) ->
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.White.copy(alpha = 0.1f))
                                                .clickable { sendRemoteInput("press_key", args = JSONObject().put("key", keyName)) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Text(label, color = Color.White, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                                        }
                                    }
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White.copy(alpha = 0.1f))
                                            .clickable { handleClipboard("paste") }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Text(nc("لصق", "Paste"), color = Color.White, fontSize = 11.5.sp)
                                    }
                                }
                                // Direct typing bar
                                Row(
                                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF0A0A0D))
                                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                    ) {
                                        BasicTextField(
                                            value = keyboardText,
                                            onValueChange = { keyboardText = it },
                                            singleLine = true,
                                            textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp),
                                            cursorBrush = SolidColor(Color.White),
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                            keyboardActions = KeyboardActions(onSend = {
                                                if (keyboardText.isNotEmpty()) {
                                                    if (sendRemoteInput("type", args = JSONObject().put("text", keyboardText))) {
                                                        keyboardText = ""
                                                    }
                                                } else {
                                                    sendRemoteInput("press_key", args = JSONObject().put("key", "Enter"))
                                                }
                                            }),
                                            modifier = Modifier.fillMaxWidth().focusRequester(keyboardFocus),
                                            decorationBox = { inner ->
                                                if (keyboardText.isEmpty()) {
                                                    Text(nc("اكتب ليصل مباشرة إلى الحاسوب…", "Type directly into the computer…"), color = Color.White.copy(alpha = 0.42f), fontSize = 13.sp)
                                                }
                                                inner()
                                            },
                                        )
                                    }
                                    Box(
                                        Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(if (keyboardText.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.14f))
                                            .clickable(enabled = keyboardText.isNotEmpty()) {
                                                if (sendRemoteInput("type", args = JSONObject().put("text", keyboardText))) {
                                                    keyboardText = ""
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Outlined.Send,
                                            nc("إرسال النص", "Send text"),
                                            Modifier.size(17.dp),
                                            tint = if (keyboardText.isNotEmpty()) Color(0xFF121212) else Color.White.copy(alpha = 0.45f),
                                        )
                                    }
                                }
                            }

                            ComputerToolPanel.NONE -> Unit
                        }
                    }
                }

                // ── Integrated Chat Prompt Bar (sends with najeComputer:true) ────
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF121215))
                        .border(0.5.dp, Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF1C1C21))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        BasicTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            maxLines = 3,
                            textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp),
                            cursorBrush = SolidColor(Color.White),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                val t = promptText.trim()
                                if (t.isNotEmpty()) {
                                    promptText = ""
                                    sendComputerPrompt(t)
                                }
                            }),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (promptText.isEmpty()) {
                                    Text(
                                        nc("اطلب من ناجي يعمل شي على الكمبيوتر…", "Ask Naje to do something on the computer…"),
                                        color = Color.White.copy(alpha = 0.45f),
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                inner()
                            },
                        )
                    }
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (promptText.isNotBlank()) Color.White else Color.White.copy(alpha = 0.14f))
                            .clickable(enabled = promptText.isNotBlank()) {
                                val t = promptText.trim()
                                promptText = ""
                                sendComputerPrompt(t)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            LuArrowUpBold,
                            nc("إرسال إلى ناجي", "Send to Naje"),
                            Modifier.size(17.dp),
                            tint = if (promptText.isNotBlank()) Color(0xFF121212) else Color.White.copy(alpha = 0.45f),
                        )
                    }
                }

                // ── Bottom Toolbar: Files, Terminal, Browser, Keyboard, Take/Return Control ──
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF141416))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ComputerToolButton(
                        icon = LuFolder,
                        label = nc("ملفات", "Files"),
                        active = activePanel == ComputerToolPanel.FILES,
                        onClick = { activePanel = if (activePanel == ComputerToolPanel.FILES) ComputerToolPanel.NONE else ComputerToolPanel.FILES },
                    )
                    ComputerToolButton(
                        icon = LuTerminal,
                        label = nc("طرفية", "Terminal"),
                        active = activePanel == ComputerToolPanel.TERMINAL,
                        onClick = { activePanel = if (activePanel == ComputerToolPanel.TERMINAL) ComputerToolPanel.NONE else ComputerToolPanel.TERMINAL },
                    )
                    ComputerToolButton(
                        icon = LuGlobe,
                        label = nc("متصفح", "Browser"),
                        active = activePanel == ComputerToolPanel.BROWSER,
                        onClick = { activePanel = if (activePanel == ComputerToolPanel.BROWSER) ComputerToolPanel.NONE else ComputerToolPanel.BROWSER },
                    )
                    ComputerToolButton(
                        icon = Icons.Outlined.Keyboard,
                        label = nc("كيبورد", "Keys"),
                        active = activePanel == ComputerToolPanel.KEYBOARD,
                        onClick = { activePanel = if (activePanel == ComputerToolPanel.KEYBOARD) ComputerToolPanel.NONE else ComputerToolPanel.KEYBOARD },
                    )

                    // Primary Take / Return Control toggle pill (wired to Bot held endpoint when NAJE_BOT_* enabled)
                    if (USER_DESKTOP_TAKEOVER_ENABLED || isControl || (botControlsEnabled && botHeld)) {
                        if (botControlsEnabled) {
                            BotHoldControlPill(
                                held = isControl || botHeld,
                                busy = busyAction == "takeover" || busyAction == "handback" || busyAction == "hold",
                                enabled = busyAction == null,
                                darkOverlay = true,
                                onToggle = { handleBotHoldToggle() },
                            )
                        } else {
                            val controlReady = isStreamLive && busyAction == null
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            !controlReady -> Color.White.copy(alpha = 0.14f)
                                            isControl -> Color(0xFF10B981)
                                            else -> Color.White
                                        },
                                    )
                                    .clickable(enabled = controlReady) {
                                        if (isControl) handleHandback() else handleTakeover()
                                    }
                                    .padding(horizontal = 13.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = when {
                                        busyAction == "takeover" || busyAction == "handback" -> "…"
                                        isControl -> nc("كمّل · إرجاع", "Return")
                                        else -> nc("تولَّ السيطرة", "Take control")
                                    },
                                    color = when {
                                        !controlReady -> Color.White.copy(alpha = 0.5f)
                                        isControl -> Color.White
                                        else -> Color(0xFF121212)
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // ── HITL Safety Confirmation Sheet ──────────────────────────────────
            session?.pendingConfirmation?.let { conf ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(16.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF16161A))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Shield, null, Modifier.size(20.dp), tint = Color(0xFFFBBF24))
                            Text(
                                nc("تأكيد مطلوب قبل المتابعة", "Confirmation required"),
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(conf.explanation, color = Color.White.copy(alpha = 0.82f), fontSize = 13.5.sp, lineHeight = 20.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (USER_DESKTOP_TAKEOVER_ENABLED) {
                                Button(
                                    onClick = { handleConfirmDecision("takeover") },
                                    colors = ButtonDefaults.buttonColors(Color.White, Color(0xFF121212)),
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(nc("تولَّ السيطرة", "Take control"), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (conf.reason != "credential_entry") {
                                Button(
                                    onClick = { handleConfirmDecision("confirm") },
                                    colors = ButtonDefaults.buttonColors(Color.White.copy(alpha = 0.16f), Color.White),
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(nc("تأكيد", "Confirm"), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Button(
                                onClick = { handleConfirmDecision("deny") },
                                colors = ButtonDefaults.buttonColors(Color(0x33EF4444), Color(0xFFFCA5A5)),
                                shape = CircleShape,
                            ) {
                                Text(nc("رفض", "Deny"), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // ── Help & Session Telemetry Sheet ──────────────────────────────────
            if (helpOpen) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f))
                        .clickable { helpOpen = false }
                        .padding(16.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF16161A))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
                            .clickable(enabled = false) {}
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(NajeComputerCopy.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            IconButton(onClick = { helpOpen = false }, modifier = Modifier.size(30.dp)) {
                                Icon(LuX, nc("إغلاق", "Close"), Modifier.size(16.dp), tint = Color.White.copy(alpha = 0.7f))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f)).padding(12.dp),
                            ) {
                                Text(nc("المدة", "Duration"), color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
                                Text(nc("$elapsedMin دقيقة", "$elapsedMin min"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
                            }
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f)).padding(12.dp),
                            ) {
                                Text(nc("سعر الجهاز", "Rate"), color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
                                val rate = session?.ratePointsPerMin ?: 0.2
                                Text(nc("$rate نقطة/دقيقة", "$rate pt/min"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                        Text(
                            nc(
                                "• شاهد ما يفعله ناجي مباشرة واضغط «تولَّ السيطرة» للتحكّم باللمس والكتابة والتمرير.\n• الرسائل التي ترسلها من هذه الشاشة تذهب لناجي مع تفعيل الكمبيوتر القوي.\n• اضغط «كمّل · إرجاع» ليواصل ناجي العمل.",
                                "• Watch Naje live and tap 'Take control' to tap, scroll, and type directly.\n• Messages sent from this screen go with Naje Computer enabled.\n• Tap 'Return' so Naje resumes the task.",
                            ),
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                        )
                        if (botControlsEnabled) {
                            OutlinedButton(
                                onClick = { helpOpen = false; botControlsOpen = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(LuSettings, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(nc("معاينة المنافذ · استعادة · صلّح كمبيوتري", "Port preview · Restore · Repair"), fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                            }
                        }
                        Button(
                            onClick = { handleStopSession() },
                            colors = ButtonDefaults.buttonColors(Color(0x33EF4444), Color(0xFFFCA5A5)),
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.PowerSettingsNew, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(nc("إيقاف الكمبيوتر", "Stop computer"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }

            if (botControlsOpen && botControlsEnabled) {
                BotComputerControlsSheet(
                    sessionId = sessionId.ifBlank { null },
                    initialPowerState = resolveBotComputerPowerState(session = session, hasError = errorMsg != null, isStreamLive = isStreamLive),
                    initialHeld = isControl || botHeld,
                    onHoldChanged = { nextHeld ->
                        botHeld = nextHeld
                        if (isStreamLive && sessionId.isNotBlank()) {
                            if (nextHeld && !isControl) handleTakeover()
                            else if (!nextHeld && isControl) handleHandback()
                        }
                    },
                    onOpenPortPreview = { link ->
                        botControlsOpen = false
                        activePortPreview = link
                    },
                    onDismiss = { botControlsOpen = false },
                )
            }

            activePortPreview?.let { link ->
                BotPortPreviewDialog(
                    preview = link,
                    onDismiss = { activePortPreview = null },
                )
            }
        }
    }
}

@Composable
private fun BootStepRow(label: String, done: Boolean, active: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            done -> Icon(LuCheck, null, Modifier.size(18.dp), tint = Color(0xFF10B981))
            active -> CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            else -> Box(Modifier.size(16.dp).border(1.5.dp, Color.White.copy(alpha = 0.3f), CircleShape))
        }
        Text(
            label,
            color = when {
                done -> Color.White
                active -> Color.White.copy(alpha = 0.92f)
                else -> Color.White.copy(alpha = 0.45f)
            },
            fontSize = 15.sp,
            fontWeight = if (active || done) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

@Composable
private fun ComputerToolButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Color.White.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, label, Modifier.size(18.dp), tint = if (active) Color.White else Color.White.copy(alpha = 0.78f))
        Text(label, color = if (active) Color.White else Color.White.copy(alpha = 0.72f), fontSize = 10.sp, maxLines = 1)
    }
}
