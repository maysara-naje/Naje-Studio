package com.qelva.naje

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

/**
 * Assistant computer specs sheet plus the live-screen state chip / hold pill.
 *
 * The computer settings sheet contains only the computer specs (vCPU / RAM /
 * storage, plan lock, rate, confirm) — moved here from the assistant settings
 * list so the specs live in exactly one place. Wake, screen-hold, port
 * preview and snapshot/repair controls are not part of this sheet; the hold
 * pill and power chip below remain for the live computer screen only.
 * Spec state itself is owned by the caller (see AssistantSettingsScreen) and
 * passed in, so confirming a change reports through the same real callback
 * the inline section used before.
 */

private fun bc(ar: String, en: String): String = Loc.pick(ar, en)

// ── Models & Pure State Mapping ──────────────────────────────────────────────

enum class BotComputerPowerState(val wire: String) {
    SLEEPING("sleeping"),
    QUEUED("queued"),
    WAKING("waking"),
    READY("ready");

    fun labelAr(): String = when (this) {
        SLEEPING -> "نايم"
        QUEUED -> "بالدور"
        WAKING -> "عم يصحى"
        READY -> "جاهز"
    }

    fun labelEn(): String = when (this) {
        SLEEPING -> "Sleeping"
        QUEUED -> "In queue"
        WAKING -> "Waking up"
        READY -> "Ready"
    }

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr(), labelEn(), en)
}

private val QUEUED_STATES = setOf(
    "queued", "in_queue", "waiting_queue", "waiting_quota", "quota_queued", "quota_wait", "pending_quota",
)

private val SLEEPING_STATES = setOf(
    "sleeping", "asleep", "sleep", "stopped", "idle_stopped",
    "off", "suspended", "hibernated", "terminated", "error", "offline",
)

private val WAKING_STATES = setOf(
    "waking", "waking_up", "starting", "booting", "provisioning",
    "acquiring", "acquiring_machine", "opening_screen", "resuming",
    "restoring", "repairing", "restarting", "initializing",
)

private val READY_STATES = setOf(
    "ready", "running", "working", "active", "live", "online", "awake", "idle",
)

/**
 * Maps session API status fields truthfully into `نايم` (SLEEPING), `بالدور` (QUEUED), `عم يصحى` (WAKING), or `جاهز` (READY).
 * Never reports READY unless an active session is actually running/live (per audit `_report.md`).
 */
fun resolveBotComputerPowerState(
    rawState: String? = null,
    bootPhase: String? = null,
    streamReady: Boolean = false,
    hasSession: Boolean = true,
    isLoading: Boolean = false,
    hasError: Boolean = false,
    isQueued: Boolean = false,
): BotComputerPowerState {
    if (hasError) return BotComputerPowerState.SLEEPING

    val st = rawState?.trim()?.lowercase().orEmpty()
    val bp = bootPhase?.trim()?.lowercase().orEmpty()

    if (isQueued || st in QUEUED_STATES || bp in QUEUED_STATES) return BotComputerPowerState.QUEUED
    if (st in SLEEPING_STATES) return BotComputerPowerState.SLEEPING
    if (st in WAKING_STATES) return BotComputerPowerState.WAKING

    if (!hasSession) {
        return if (isLoading) BotComputerPowerState.WAKING else BotComputerPowerState.SLEEPING
    }

    if (bp == "acquiring_machine" || bp == "opening_screen") {
        return if (streamReady) BotComputerPowerState.READY else BotComputerPowerState.WAKING
    }

    if (st in READY_STATES) {
        return BotComputerPowerState.READY
    }

    if (bp == "live" || streamReady) {
        return BotComputerPowerState.READY
    }

    return if (isLoading) BotComputerPowerState.WAKING else BotComputerPowerState.SLEEPING
}

/** Convenience overload for mapping [DesktopSessionView] from `NajeComputer.kt`. */
fun resolveBotComputerPowerState(
    session: DesktopSessionView?,
    hasError: Boolean = false,
    isStreamLive: Boolean = false,
    isLoading: Boolean = false,
): BotComputerPowerState {
    if (hasError) return BotComputerPowerState.SLEEPING
    if (session == null) {
        // A missing session with no load in flight means "no known live session",
        // which the primary overload maps to SLEEPING — never a perpetual WAKING.
        return if (isLoading) BotComputerPowerState.WAKING else BotComputerPowerState.SLEEPING
    }
    return resolveBotComputerPowerState(
        rawState = session.state,
        bootPhase = session.bootPhase,
        streamReady = session.streamReady || isStreamLive,
        hasSession = session.sessionId.isNotBlank(),
        isLoading = false,
        hasError = false,
        isQueued = session.queueState?.isActiveQueue == true,
    )
}

data class BotComputerHoldResult(
    val held: Boolean,
    val lock: String = if (held) "user" else "agent",
    val messageAr: String? = null,
)

data class BotComputerSnapshot(
    val id: String,
    val label: String,
    val createdAt: Long = 0L,
    val sizeGb: Double? = null,
    val status: String = "ready",
)

data class BotComputerActionResult(
    val ok: Boolean,
    val status: String = "ok",
    val messageAr: String,
    val messageEn: String,
) {
    fun message(en: Boolean = !Lang.rtl): String = Loc.pick(messageAr, messageEn, en)
}

data class BotComputerRepairResult(
    val ok: Boolean,
    val status: String = "ok",
    /**
     * Null when the server did not explicitly confirm the outcome: unknown must
     * never be rendered as a "/home is preserved" guarantee.
     */
    val preservedHome: Boolean? = null,
    val lostItems: List<String> = emptyList(),
    val messageAr: String,
    val messageEn: String,
) {
    fun message(en: Boolean = !Lang.rtl): String = Loc.pick(messageAr, messageEn, en)
}

data class BotPortPreviewLink(
    val port: Int,
    val url: String,
    val title: String = "",
    val expiresAt: Long? = null,
    val expiresInSec: Int? = null,
)

data class BotComputerStatus(
    val sessionId: String? = null,
    val powerState: BotComputerPowerState = BotComputerPowerState.SLEEPING,
    val rawState: String = "stopped",
    val bootPhase: String = "",
    val tier: String? = null,
    val held: Boolean? = null,
    val idleShutdownMinutes: Int? = null,
    val diskUsedGb: Double? = null,
    val diskSizeGb: Double? = null,
    val previewLinks: List<BotPortPreviewLink> = emptyList(),
    val snapshots: List<BotComputerSnapshot> = emptyList(),
    val eligible: Boolean = true,
    val enabled: Boolean = true,
    val queueState: BotComputerQueueState? = null,
    /** Server-reported computer-use flag (`computerUse` / `NAJE_BOT_COMPUTER_USE`), null when absent. */
    val computerUse: Boolean? = null,
    /**
     * Server-reported snapshot/restore & repair support. Null = the server did not
     * say (legacy payload): keep current behaviour and rely on ComingSoon fail-closed.
     * Explicit false disables the destructive buttons with an honest unavailable label.
     */
    val restoreSupported: Boolean? = null,
    val repairSupported: Boolean? = null,
)

// ── Defensive JSON Parsers ───────────────────────────────────────────────────

private fun JSONObject.optCleanString(vararg keys: String): String {
    for (k in keys) {
        val v = optString(k, "").trim()
        if (v.isNotEmpty() && v != "null") return v
    }
    return ""
}

private fun JSONObject.optNullableBool(vararg keys: String): Boolean? {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            val v = opt(k)
            when (v) {
                is Boolean -> return v
                is Number -> return v.toInt() == 1
                is String -> {
                    val t = v.trim().lowercase()
                    if (t == "true" || t == "1") return true
                    if (t == "false" || t == "0") return false
                }
            }
        }
    }
    return null
}

private fun JSONObject.optPositiveDouble(vararg keys: String): Double? {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            val d = optDouble(k, Double.NaN)
            if (!d.isNaN() && d >= 0.0) return d
        }
    }
    return null
}

fun parseBotComputerStatus(
    json: JSONObject,
    defaultWaking: Boolean = false,
    apiBase: String = BuildConfig.API_BASE,
): BotComputerStatus {
    val sessionObj = json.optJSONObject("session")
    val src = sessionObj ?: json

    val sessionId = src.optCleanString("sessionId", "session_id", "id")
        .ifBlank { json.optCleanString("sessionId", "session_id") }
        .ifBlank { null }

    val rawState = src.optCleanString("powerState", "power_state", "sleepState", "sleep_state", "state", "status")
        .ifBlank { json.optCleanString("powerState", "power_state", "sleepState", "sleep_state", "state", "status") }
        .ifBlank { if (defaultWaking) "waking" else "stopped" }

    val bootPhase = src.optCleanString("bootPhase", "boot_phase")
        .ifBlank { json.optCleanString("bootPhase", "boot_phase") }

    val streamReady = src.optBoolean("streamReady", false) ||
        src.optBoolean("stream_ready", false) ||
        json.optBoolean("streamReady", false)

    val hasSession = sessionObj != null || sessionId != null
    val queueState = parseBotComputerQueueState(json)

    val powerState = resolveBotComputerPowerState(
        rawState = rawState,
        bootPhase = bootPhase,
        streamReady = streamReady,
        hasSession = hasSession,
        isLoading = defaultWaking,
        hasError = false,
        isQueued = queueState?.isActiveQueue == true,
    )

    val lock = src.optCleanString("lock").ifBlank { json.optCleanString("lock") }.lowercase()
    val explicitHeld = json.optNullableBool("held", "screenHeld", "screen_held")
        ?: sessionObj?.optNullableBool("held", "screenHeld", "screen_held")
    val held = explicitHeld ?: when (lock) {
        "user" -> true
        "agent" -> false
        else -> null
    }

    val tier = src.optCleanString("tier").ifBlank { json.optCleanString("tier") }.ifBlank { null }

    val idleMin = listOf("idleShutdownMinutes", "idle_shutdown_minutes", "idleTimeoutMinutes")
        .firstNotNullOfOrNull { k ->
            val v = src.optInt(k, json.optInt(k, -1))
            if (v > 0) v else null
        }

    val diskObj = json.optJSONObject("disk") ?: sessionObj?.optJSONObject("disk")
    val diskUsedGb = diskObj?.optPositiveDouble("usedGb", "used_gb")
        ?: json.optPositiveDouble("diskUsedGb", "disk_used_gb")
    val diskSizeGb = diskObj?.optPositiveDouble("sizeGb", "size_gb", "totalGb", "total_gb")
        ?: json.optPositiveDouble("diskSizeGb", "disk_size_gb")

    val previewArr = json.optJSONArray("previews")
        ?: json.optJSONArray("previewLinks")
        ?: json.optJSONArray("preview_links")
        ?: json.optJSONArray("ports")
        ?: sessionObj?.optJSONArray("previews")
        ?: sessionObj?.optJSONArray("ports")
    val previews = parseBotPortPreviewList(previewArr, apiBase)

    val snapshots = parseBotComputerSnapshots(json)

    val computerUseObj = json.botComputerUseObject()
        ?: sessionObj?.botComputerUseObject()
        ?: src.botComputerUseObject()
    val computerUse = json.optNullableBool(
        "computerUse", "computer_use", "NAJE_BOT_COMPUTER_USE", "computerBrowser", "computer_browser",
        "computerPersistProfile", "computer_persist_profile",
    ) ?: sessionObj?.optNullableBool(
        "computerUse", "computer_use", "NAJE_BOT_COMPUTER_USE", "computerBrowser", "computer_browser",
    ) ?: computerUseObj?.optNullableBool("enabled", "available", "active", "serverEnabled", "server_enabled")

    val capabilitiesObj = json.optJSONObject("capabilities")
        ?: json.optJSONObject("features")
        ?: sessionObj?.optJSONObject("capabilities")
    val restoreSupported = json.optNullableBool(
        "restoreSupported", "restore_supported", "restoreEnabled", "restore_enabled",
        "canRestore", "can_restore", "snapshotsSupported", "snapshots_supported",
        "snapshotsEnabled", "snapshots_enabled",
    ) ?: capabilitiesObj?.optNullableBool(
        "restore", "snapshots", "computerRestore", "computer_restore",
    )
    val repairSupported = json.optNullableBool(
        "repairSupported", "repair_supported", "repairEnabled", "repair_enabled",
        "canRepair", "can_repair", "computerRepair", "computer_repair",
    ) ?: capabilitiesObj?.optNullableBool("repair", "computerRepair", "computer_repair")

    return BotComputerStatus(
        sessionId = sessionId,
        powerState = powerState,
        rawState = rawState,
        bootPhase = bootPhase,
        tier = tier,
        restoreSupported = restoreSupported,
        repairSupported = repairSupported,
        held = held,
        idleShutdownMinutes = idleMin,
        diskUsedGb = diskUsedGb,
        diskSizeGb = diskSizeGb,
        previewLinks = previews,
        snapshots = snapshots,
        eligible = json.optBoolean("eligible", true),
        enabled = json.optBoolean("enabled", true),
        queueState = queueState,
        computerUse = computerUse,
    )
}

private fun JSONObject.botComputerUseObject(): JSONObject? =
    optJSONObject("computerUse")
        ?: optJSONObject("computer_use")
        ?: optJSONObject("computer")
        ?: optJSONObject("computerConfig")
        ?: optJSONObject("computer_config")

fun parseBotComputerSnapshots(json: JSONObject): List<BotComputerSnapshot> {
    val arr = json.optJSONArray("snapshots")
        ?: json.optJSONArray("items")
        ?: json.optJSONArray("data")
        ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optCleanString("id", "snapshotId", "snapshot_id", "name")
            if (id.isBlank()) continue
            val label = sanitizeBotCopy(o.optCleanString("label", "title", "description", "name"))
                .ifBlank { id }
            val createdAt = o.optLong("createdAt", o.optLong("created_at", o.optLong("timestamp", 0L)))
            val sizeGb = o.optPositiveDouble("sizeGb", "size_gb", "diskSizeGb")
            val status = o.optCleanString("status", "state").ifBlank { "ready" }
            add(BotComputerSnapshot(id = id, label = label, createdAt = createdAt, sizeGb = sizeGb, status = status))
        }
    }.sortedByDescending { it.createdAt }
}

/**
 * True only when [selectedId] names a real snapshot from [snapshots]. Never accepts
 * a `"latest"` sentinel or any id the server did not list: confirming a destructive
 * restore requires a concrete, Listed target.
 */
fun canConfirmBotRestore(snapshots: List<BotComputerSnapshot>, selectedId: String?): Boolean =
    !selectedId.isNullOrBlank() && snapshots.any { it.id == selectedId }

fun parseBotComputerActionResult(
    json: JSONObject,
    defaultAr: String,
    defaultEn: String,
): BotComputerActionResult {
    // Fail closed: an absent `ok` (empty body, proxy HTML-as-JSON, unexpected schema)
    // must never be reported as a successful destructive action.
    val ok = json.optBoolean("ok", false)
    val status = json.optCleanString("status").ifBlank { if (ok) "ok" else "failed" }
    val msgAr = sanitizeBotCopy(json.optCleanString("messageAr", "message_ar", "message"))
        .ifBlank { if (ok) defaultAr else bc("تعذّر تنفيذ العملية.", "Couldn't complete the operation.") }
    val msgEn = sanitizeBotCopy(json.optCleanString("messageEn", "message_en"))
        .ifBlank { if (ok) defaultEn else "Couldn't complete the operation." }
    return BotComputerActionResult(ok = ok, status = status, messageAr = msgAr, messageEn = msgEn)
}

fun parseBotComputerRepairResult(json: JSONObject): BotComputerRepairResult {
    // Fail closed: without an explicit `ok == true`, and without an explicit
    // `preservedHome`, never claim /home was kept — surface the uncertainty instead.
    val ok = json.optBoolean("ok", false)
    val status = json.optCleanString("status").ifBlank { if (ok) "repaired" else "failed" }
    val preservedHome = json.optNullableBool("preservedHome", "preserved_home")
    val lostArr = json.optJSONArray("lostItems")
        ?: json.optJSONArray("lost_items")
        ?: json.optJSONArray("lost")
        ?: json.optJSONArray("resetItems")
        ?: JSONArray()
    val lostItems = buildList {
        for (i in 0 until lostArr.length()) {
            val item = sanitizeBotCopy(lostArr.optString(i))
            if (item.isNotBlank()) add(item)
        }
    }
    val msgAr = sanitizeBotCopy(json.optCleanString("messageAr", "message_ar", "message"))
        .ifBlank {
            if (ok) "بدأ إصلاح الكمبيوتر مع الحفاظ على ملفاتك في /home."
            else "لم نتمكن من تأكيد نتيجة الإصلاح. تحقق من حالة الجهاز وحاول مرة ثانية."
        }
    val msgEn = sanitizeBotCopy(json.optCleanString("messageEn", "message_en"))
        .ifBlank {
            if (ok) "Started repairing your computer while keeping your /home files."
            else "Couldn't confirm the repair result. Check the device state and try again."
        }
    return BotComputerRepairResult(
        ok = ok,
        status = status,
        preservedHome = preservedHome,
        lostItems = lostItems,
        messageAr = msgAr,
        messageEn = msgEn,
    )
}

private fun parseBotPortPreviewList(arr: JSONArray?, apiBase: String): List<BotPortPreviewLink> {
    if (arr == null) return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val item = arr.opt(i)
            when (item) {
                is JSONObject -> parseBotPortPreviewLink(item, apiBase = apiBase)?.let { add(it) }
                is Number -> {
                    val p = item.toInt()
                    if (p in 1..65535) {
                        add(BotPortPreviewLink(port = p, url = ""))
                    }
                }
            }
        }
    }
}

fun parseBotPortPreviewLink(
    json: JSONObject,
    fallbackPort: Int = 0,
    apiBase: String = BuildConfig.API_BASE,
): BotPortPreviewLink? {
    val port = json.optInt("port", fallbackPort).takeIf { it in 1..65535 } ?: fallbackPort
    val rawUrl = json.optCleanString("url", "previewUrl", "preview_url", "signedUrl", "signed_url", "href")
    if (rawUrl.isBlank()) return null
    val safeUrl = validatePortPreviewUrl(rawUrl, apiBase) ?: return null
    val title = sanitizeBotCopy(json.optCleanString("title", "label", "name"))
    val expiresAt = json.optLong("expiresAt", json.optLong("expires_at", 0L)).takeIf { it > 0L }
    val expiresIn = json.optInt("expiresInSec", json.optInt("expires_in_sec", 0)).takeIf { it > 0 }
    return BotPortPreviewLink(
        port = port,
        url = safeUrl,
        title = title,
        expiresAt = expiresAt,
        expiresInSec = expiresIn,
    )
}

// ── URL Safety & Hygiene for In-App Port Preview (P02-09 + _report.md) ───────

private fun isPrivateOrLoopbackHost(host: String): Boolean {
    val h = host.trim().lowercase().removePrefix("[").removeSuffix("]")
    if (h.isEmpty()) return true
    if (h == "localhost" || h.endsWith(".localhost") || h == "::1" || h == "0.0.0.0") return true
    val parts = h.split('.')
    if (parts.size == 4 && parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }) {
        val a = parts[0].toInt()
        val b = parts[1].toInt()
        return a == 10 ||
            a == 127 ||
            a == 0 ||
            (a == 169 && b == 254) ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168)
    }
    return false
}

/**
 * Validates and normalizes a port preview URL before loading it inside the in-app WebView.
 * - Resolves relative `/api/...` paths against [apiBase].
 * - Rejects `javascript:`, `file:`, `content:`, `data:`, `intent:` and private/metadata IPs.
 * - Allows `https://`, or `http://` only when [apiBase] itself uses `http://` on the same host.
 */
fun validatePortPreviewUrl(rawUrl: String?, apiBase: String = BuildConfig.API_BASE): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.any { it.isISOControl() }) return null

    val baseUri = runCatching { URI(apiBase.trimEnd('/')) }.getOrNull()
    val candidate = if (trimmed.startsWith("/")) {
        val base = apiBase.trimEnd('/')
        if (base.isBlank()) return null
        "$base$trimmed"
    } else {
        trimmed
    }

    val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase().orEmpty()
    val host = uri.host?.lowercase().orEmpty()
    if (host.isBlank()) return null

    val matchesBaseHost = baseUri?.host?.equals(host, ignoreCase = true) == true
    val allowedScheme = when (scheme) {
        "https" -> true
        "http" -> matchesBaseHost && baseUri?.scheme.equals("http", ignoreCase = true)
        else -> false
    }
    if (!allowedScheme) return null

    if (isPrivateOrLoopbackHost(host) && !matchesBaseHost) return null
    return uri.toASCIIString()
}

private fun defaultPortForScheme(scheme: String): Int = when (scheme.lowercase()) {
    "https" -> 443
    "http" -> 80
    else -> -1
}

/**
 * True only when [target] shares the exact origin (scheme + host + effective port)
 * of the initial signed preview URL [initial]. Used to confine main-frame navigation
 * inside the in-app viewer: any cross-origin hop is a phishing risk because the
 * chrome keeps showing the original preview host.
 */
fun samePreviewOrigin(target: String, initial: String): Boolean {
    val t = runCatching { URI(target.trim()) }.getOrNull() ?: return false
    val i = runCatching { URI(initial.trim()) }.getOrNull() ?: return false
    val tScheme = t.scheme?.lowercase().orEmpty()
    val iScheme = i.scheme?.lowercase().orEmpty()
    if (tScheme != iScheme || tScheme.isBlank()) return false
    val tHost = t.host?.lowercase().orEmpty()
    val iHost = i.host?.lowercase().orEmpty()
    if (tHost.isBlank() || tHost != iHost) return false
    val tPort = t.port.takeIf { it >= 0 } ?: defaultPortForScheme(tScheme)
    val iPort = i.port.takeIf { it >= 0 } ?: defaultPortForScheme(iScheme)
    return tPort == iPort
}

/** Formats a preview URL for UI chrome without exposing query tokens or secrets. */
fun sanitizePreviewHostForDisplay(url: String): String {
    val uri = runCatching { URI(url) }.getOrNull() ?: return ""
    val host = uri.host.orEmpty()
    val path = uri.path.orEmpty().takeIf { it.isNotBlank() && it != "/" }.orEmpty()
    return "$host$path".take(64)
}

// ── Reusable Glass UI Components ─────────────────────────────────────────────

/**
 * State chip showing `نايم` / `بالدور` / `عم يصحى` / `جاهز` from the session API (P02-05, P11-07).
 */
@Composable
fun BotComputerPowerChip(
    state: BotComputerPowerState,
    modifier: Modifier = Modifier,
    darkOverlay: Boolean = false,
    queuePosition: Int? = null,
    onClick: (() -> Unit)? = null,
) {
    val en = !Lang.rtl
    val dotColor = when (state) {
        BotComputerPowerState.SLEEPING -> Color(0xFF94A3B8)
        BotComputerPowerState.QUEUED -> Color(0xFF6366F1)
        BotComputerPowerState.WAKING -> W.amber
        BotComputerPowerState.READY -> W.emerald
    }

    val pulseAlpha = if (state == BotComputerPowerState.WAKING || state == BotComputerPowerState.QUEUED) {
        val inf = rememberInfiniteTransition(label = "botComputerWakePulse")
        inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "wakeDotAlpha",
        ).value
    } else 1f

    val bg = if (darkOverlay) {
        Color(0xFF1E1E24)
    } else {
        dotColor.copy(alpha = if (IsDark) 0.18f else 0.11f)
    }
    val border = if (darkOverlay) {
        dotColor.copy(alpha = 0.38f)
    } else {
        dotColor.copy(alpha = 0.32f)
    }
    val textColor = if (darkOverlay) Color.White.copy(alpha = 0.94f) else dotColor
    val chipLabel = if (state == BotComputerPowerState.QUEUED && queuePosition != null && queuePosition > 0) {
        Loc.pick("${state.labelAr()} · رقم $queuePosition", "${state.labelEn()} · #$queuePosition")
    } else {
        state.label(en)
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .alpha(pulseAlpha)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = chipLabel,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/**
 * Toggle pill wired to the held endpoint (`P02-08`): «أنا بتحكم» / «رجّع السيطرة».
 */
@Composable
fun BotHoldControlPill(
    held: Boolean,
    busy: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    darkOverlay: Boolean = false,
) {
    val activeEnabled = enabled && !busy
    val bgColor = when {
        !activeEnabled && darkOverlay -> Color.White.copy(alpha = 0.14f)
        !activeEnabled -> W.zinc100
        held -> W.emerald
        darkOverlay -> Color.White
        else -> W.ink
    }
    val contentColor = when {
        !activeEnabled && darkOverlay -> Color.White.copy(alpha = 0.5f)
        !activeEnabled -> W.muted
        held -> Color.White
        darkOverlay -> Color(0xFF121212)
        else -> W.inverse
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .clickable(enabled = activeEnabled, onClick = onToggle)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (busy) {
            NajeLoader(
                color = contentColor,
                strokeWidth = 2.dp,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = when {
                busy -> "…"
                held -> bc("رجّع السيطرة", "Return control")
                else -> bc("أنا بتحكم", "I'm in control")
            },
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

// ── Computer settings sheet: specs only ──────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotComputerControlsSheet(
    computerSpec: AssistantComputerSpec = AssistantComputerSpec.DEFAULT,
    computerRatePointsPerMinute: Double? = null,
    computerLocked: Boolean = false,
    onUpgrade: () -> Unit = { PayGate.show = true },
    onComputerSpecConfirmed: (AssistantComputerSpec) -> Unit = {},
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AssistantUiBg,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides Lang.layoutDirection) {
            BotComputerControlsContent(
                computerSpec = computerSpec,
                computerRatePointsPerMinute = computerRatePointsPerMinute,
                computerLocked = computerLocked,
                onUpgrade = onUpgrade,
                onComputerSpecConfirmed = onComputerSpecConfirmed,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
fun BotComputerControlsContent(
    computerSpec: AssistantComputerSpec = AssistantComputerSpec.DEFAULT,
    computerRatePointsPerMinute: Double? = null,
    computerLocked: Boolean = false,
    onUpgrade: () -> Unit = { PayGate.show = true },
    onComputerSpecConfirmed: (AssistantComputerSpec) -> Unit = {},
    onDismiss: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AssistantCenteredHeader(
            title = bc("كمبيوتر المساعد", "Assistant computer"),
            subtitle = bc("مواصفات الكمبيوتر", "Computer specs"),
            onBack = onDismiss,
            backDescription = bc("رجوع", "Back"),
        )
        AssistantComputerSettingsSection(
            current = computerSpec,
            ratePointsPerMinute = computerRatePointsPerMinute,
            locked = computerLocked,
            onUpgrade = onUpgrade,
            onSpecConfirmed = onComputerSpecConfirmed,
        )
    }
}
