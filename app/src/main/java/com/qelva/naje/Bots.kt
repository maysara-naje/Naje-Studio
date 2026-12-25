package com.qelva.naje

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Base64
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil.compose.SubcomposeAsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.webkit.WebViewAssetLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Naje Bots: named helpers with a shared Linux computer (Chrome inside), channels, routines,
 * files, permissions, library, connectors, skills, memory, audit log, and team room (/api/bots).
 */
private fun b(ar: String, en: String) = Loc.pick(ar, en)

val BOT_COLORS get() = BOT_PALETTE.map { it.hex }
private fun col(h: String) = botColor(h)

/** Bot face: the owner's animated mascot (12 shapes) in the bot's colour. busy → thinking. */
@Composable
fun BotMark(
    kind: Int,
    color: String,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    state: String = if (busy) "thinking" else "idle",
    spec: String = "",
) {
    // Small slots show the static face rendered from the same model —
    // zero WebViews. The real 3D scene lives only in the assistant
    // interface header and the creation preview.
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        AssistantRobotFace(
            variant = AssistantVariant.resolve("", color, IsDark),
            size = size,
        )
    }
}

// ── Data models ──────────────────────────────────────────────────────────────

data class BotStep(
    val action: String,
    val intent: String,
    val ok: Boolean = true,
    val output: String = "",
)

data class BotPermission(
    val action: String,
    val intent: String,
    val site: String = "",
    val toolName: String = "",
    val op: String = "",
    val argsTool: String = "",
    val argsSummary: String = "",
)

data class BotResultLink(
    val url: String,
    val kind: String = "file",
    val title: String = "",
)

data class BotTask(
    val id: String,
    val goal: String,
    val status: String,
    val steps: List<BotStep> = emptyList(),
    val permission: BotPermission? = null,
    val note: String = "",
    val summary: String = "",
    val shot: String = "",
    val links: List<BotResultLink> = emptyList(),
    val createdAt: Long = 0L,
    val insufficientJson: JSONObject? = null,
    val usageCharged: Double? = null,
    /** D7 tapbacks on the user's goal message; empty on old tasks. */
    val userReactions: List<MessageReaction> = emptyList(),
    /** D7 tapbacks on the assistant's reply; empty on old tasks. */
    val assistantReactions: List<MessageReaction> = emptyList(),
    /** D9 result cards (build/publish/studios/sub-agents); empty on old tasks. */
    val cards: List<AssistantResultCard> = emptyList(),
    /** Live activity pill: tool running right now (server sets it at tool start). */
    val activeTool: String? = null,
    /** B10: true when this task is a background agent spawned by the assistant. */
    val backgroundAgent: Boolean = false,
)

data class BotRoutine(
    val id: String,
    val name: String,
    val goal: String,
    val every: String = "day",
    val hour: Int = 8,
    val days: List<Int> = emptyList(),
    val enabled: Boolean = true,
    val lastRun: Long = 0L,
    val lastRunStatus: String = "",
)

data class Bot(
    val id: String,
    val name: String,
    val avatar: Int,
    val color: String,
    val role: String,
    val machine: String = "idle",
    val skills: List<String> = emptyList(),
    val title: String = "",
    val instructions: String = "",
    val pinned: Boolean = false,
    val tasks: List<BotTask> = emptyList(),
    val routines: List<BotRoutine> = emptyList(),
    val avatarSpec: String = "",
    /** D3 robot variant id "<body>-<accent>" (e.g. "white-gold"); "" on old bots. */
    val variant: String = "",
)

data class BotChannelReply(val from: String, val text: String)

data class BotChannelMsg(
    val id: String,
    val from: String,
    val text: String,
    val at: Long,
    val reply: BotChannelReply? = null,
)

data class BotChannel(
    val id: String,
    val name: String,
    val botIds: List<String> = emptyList(),
    val archived: Boolean = false,
    val messages: List<BotChannelMsg> = emptyList(),
)

data class BotFileRow(val path: String, val dir: Boolean = false, val size: Long = 0L)
data class BotVisitRow(val url: String, val title: String = "", val at: Long = 0L)
data class BotSavedPage(
    val id: String,
    val title: String,
    val body: String,
    val botName: String = "",
    val pinned: Boolean = false,
    val updatedAt: Long = 0L,
)
data class BotSkillItem(val id: String, val name: String, val instructions: String)
data class BotRegistrySkill(val id: String, val name: String, val about: String)
data class BotMemoryNote(val id: String, val text: String, val at: Long)
data class BotAuditEvent(
    val at: Long,
    val botName: String = "",
    val action: String,
    val detail: String = "",
    val ok: Boolean = true,
)
data class BotRoomMsg(val from: String, val text: String, val at: Long)
data class BotConnectorsState(
    val googleConnected: Boolean = false,
    val najeConnected: Boolean = false,
    val najePrefix: String = "",
)
data class BotsSnapshot(val bots: List<Bot>, val channels: List<BotChannel>)
data class BotScreenSnap(
    val shot: String = "",
    val url: String = "",
    val title: String = "",
    val error: String = "",
    val browser: Boolean = false,
)
data class BotComputerInfo(
    val files: List<BotFileRow> = emptyList(),
    val visits: List<BotVisitRow> = emptyList(),
    val url: String = "",
    val title: String = "",
    val terminal: String = "",
    val held: Boolean = false,
    val content: String = "",
)

// ── JSON parsers ─────────────────────────────────────────────────────────────

private fun JSONArray?.objs(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

internal fun JSONObject.toBotStep() = BotStep(
    action = optString("action"),
    intent = optString("intent"),
    ok = optBoolean("ok", true),
    output = optString("output"),
)

internal fun JSONObject.toBotTask(): BotTask {
    val perm = optJSONObject("permission")?.let {
        BotPermission(
            it.optString("action"), it.optString("intent"), it.optString("site"),
            toolName = it.optString("name").ifBlank { it.optString("action") },
            op = it.optJSONObject("args")?.optString("op").orEmpty(),
            argsTool = it.optJSONObject("args")?.optString("tool").orEmpty(),
            argsSummary = it.optJSONObject("args")?.optString("summary").orEmpty(),
        )
    }
    val links = optJSONArray("links").objs().map {
        BotResultLink(it.optString("url"), it.optString("kind", "file"), it.optString("title"))
    }
    val usageObj = optJSONObject("usage")
    val charged = usageObj?.optDouble("charged")?.takeIf { usageObj.has("charged") && !usageObj.isNull("charged") && !it.isNaN() }
        ?: usageObj?.optJSONObject("cost")?.optDouble("points")?.takeIf { !it.isNaN() }
        ?: optDouble("charged").takeIf { has("charged") && !isNull("charged") && !it.isNaN() }
        ?: optDouble("points").takeIf { has("points") && !isNull("points") && !it.isNaN() }
    val (userReactions, assistantReactions) = parseTaskReactions(this)
    return BotTask(
        id = optString("id"),
        goal = optString("goal"),
        status = optString("status"),
        steps = optJSONArray("steps").objs().map { it.toBotStep() },
        permission = perm,
        note = optString("note").takeUnless { it == "null" }.orEmpty(),
        summary = optString("summary").takeUnless { it == "null" }.orEmpty(),
        shot = optString("shot").takeUnless { it == "null" }.orEmpty(),
        links = links,
        createdAt = optLong("createdAt", 0L),
        insufficientJson = optJSONObject("insufficient"),
        usageCharged = charged,
        userReactions = userReactions,
        assistantReactions = assistantReactions,
        cards = parseAssistantCards(this),
        activeTool = optString("activeTool").takeUnless { it.isBlank() || it == "null" },
        backgroundAgent = optJSONObject("backgroundAgent") != null,
    )
}

internal fun JSONObject.toBotRoutine(): BotRoutine {
    val days = optJSONArray("days")?.let { a -> (0 until a.length()).map { a.optInt(it) } } ?: emptyList()
    val lastStatus = optJSONArray("runs").objs().firstOrNull()?.optString("status").orEmpty()
    return BotRoutine(
        id = optString("id"),
        name = optString("name"),
        goal = optString("goal"),
        every = optString("every", "day").ifBlank { "day" },
        hour = optInt("hour", 8),
        days = days,
        enabled = optBoolean("enabled", true),
        lastRun = optLong("lastRun", 0L),
        lastRunStatus = lastStatus,
    )
}

internal fun JSONObject.toBot() = Bot(
    id = optString("id"),
    name = optString("name"),
    avatar = optString("avatar", "0").filter { it.isDigit() }.toIntOrNull()?.coerceIn(0, BotAvatars.SHAPES - 1) ?: 0,
    color = optString("color", "#777777").ifBlank { "#777777" },
    avatarSpec = optString("avatar_spec").ifBlank { optString("avatarSpec") }
        .takeIf { NajeAvatarSpec.parse(it) != null }.orEmpty(),
    variant = optString("variant").ifBlank { optString("avatar_variant") }
        .takeIf { AssistantVariant.parse(it) != null }.orEmpty(),
    role = optString("role").takeUnless { it == "null" }.orEmpty(),
    machine = optJSONObject("machine")?.optString("state")?.ifBlank { "idle" } ?: "idle",
    skills = optJSONArray("skills")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
    title = optString("title").takeUnless { it == "null" }.orEmpty(),
    instructions = optString("instructions").takeUnless { it == "null" }.orEmpty(),
    pinned = optBoolean("pinned", false),
    tasks = optJSONArray("tasks").objs().map { it.toBotTask() },
    routines = optJSONArray("routines").objs().map { it.toBotRoutine() },
)

internal fun JSONObject.toBotChannel(): BotChannel {
    val botIds = optJSONArray("botIds")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
    val msgs = optJSONArray("messages").objs().map { m ->
        val r = m.optJSONObject("reply")?.let { BotChannelReply(it.optString("from"), it.optString("text")) }
        BotChannelMsg(
            id = m.optString("id"),
            from = m.optString("from"),
            text = m.optString("text"),
            at = m.optLong("at", 0L),
            reply = r,
        )
    }
    return BotChannel(
        id = optString("id"),
        name = optString("name"),
        botIds = botIds,
        archived = optBoolean("archived", false),
        messages = msgs,
    )
}

// ── Navigation bridge (connects NajeDrawer's BotsSection -> BotScreen without modifying MainActivity) ──

internal object BotNav {
    var openBotId by mutableStateOf<String?>(null)
    var activeView by mutableStateOf("chat")
    var activeChannelId by mutableStateOf<String?>(null)
    var pendingView: String? = null
    var pendingChannelId: String? = null
}

// ── API client ───────────────────────────────────────────────────────────────

object Bots {
    suspend fun snapshot(): BotsSnapshot = try {
        val raw = JSONObject(Backend.get("/api/bots"))
        BotsSnapshot(
            bots = raw.optJSONArray("bots").objs().map { it.toBot() },
            channels = raw.optJSONArray("channels").objs().map { it.toBotChannel() },
        )
    } catch (e: ApiError) {
        if (e.code == 503 || e.message.orEmpty().contains("bots_offline", ignoreCase = true)) Caps.markBotsOffline()
        throw e
    }

    suspend fun list(): List<Bot> = snapshot().bots

    suspend fun create(
        name: String,
        avatar: Int,
        color: String,
        role: String,
        title: String = "",
        instructions: String = "",
        avatarSpec: String = "",
        variant: String = "",
    ) = Backend.call(
        "/api/bots",
        JSONObject()
            .put("name", name)
            .put("title", title)
            .put("avatar", avatar)
            .put("color", color)
            .put("avatar_spec", avatarSpec)
            // D3: robot variant id; `color` above stays the accent hex so old
            // clients keep working even if the server ignores `variant` yet.
            .apply { if (variant.isNotBlank()) put("variant", variant) }
            .put("role", role)
            .put("instructions", instructions)
            // The one personal assistant: the server marks it primary,
            // resolves the plan/permissions and starts the assistant's
            // first welcome message, written live by the real model and
            // streamed into the chat (never planted copy). The real
            // interface language goes along so it writes in it.
            .put("kind", "assistant")
            .put("isPrimary", true)
            .put("locale", Lang.code),
    ).optJSONObject("bot")?.toBot()?.let {
        it.copy(
            avatarSpec = it.avatarSpec.ifBlank { avatarSpec },
            variant = it.variant.ifBlank { variant },
        )
    }

    suspend fun update(id: String, p: JSONObject) = Backend.send("/api/bots/$id", p, "PATCH")
    suspend fun clone(id: String) = Backend.call("/api/bots/$id/clone", JSONObject()).optJSONObject("bot")?.toBot()
    suspend fun delete(id: String) = Backend.send("/api/bots/$id", JSONObject(), "DELETE")
    suspend fun acquire(id: String, browser: Boolean = true) =
        Backend.call("/api/bots/$id/machine/acquire", JSONObject().put("browser", browser))

    /** Counterpart to [acquire]. 404/405 fall back to DELETE; caller should treat already-released as success. */
    suspend fun releaseMachine(id: String, machineId: String = "", sessionId: String = "") {
        if (id.isBlank()) return
        val body = JSONObject()
        if (machineId.isNotBlank()) body.put("machineId", machineId)
        if (sessionId.isNotBlank()) body.put("sessionId", sessionId)
        val path = "/api/bots/$id/machine/release"
        try {
            Backend.call(path, body)
        } catch (e: ApiError) {
            when (e.code) {
                404, 405, 501 -> runCatching { Backend.send(path, body, "DELETE") }
                else -> throw e
            }
        }
    }

    suspend fun computerStop(sessionId: String = "") {
        val body = JSONObject()
        if (sessionId.isNotBlank()) body.put("sessionId", sessionId)
        Backend.call("/api/computer/stop", body)
    }
    suspend fun tasks(id: String) = JSONObject(Backend.get("/api/bots/$id/tasks")).optJSONArray("tasks").objs()
    suspend fun botTasks(id: String): List<BotTask> = tasks(id).map { it.toBotTask() }
    suspend fun run(id: String, goal: String) = Backend.call("/api/bots/$id/tasks", JSONObject().put("goal", goal))
    suspend fun decide(id: String, tid: String, d: String) =
        Backend.call("/api/bots/$id/tasks/$tid/permission", JSONObject().put("decision", d))
    suspend fun cancel(id: String, tid: String) = Backend.call("/api/bots/$id/tasks/$tid/cancel", JSONObject())

    // Routines
    suspend fun createRoutine(
        botId: String,
        name: String,
        goal: String,
        every: String,
        hour: Int,
        days: List<Int> = emptyList(),
    ): BotRoutine? {
        val body = JSONObject().put("name", name).put("goal", goal).put("every", every).put("hour", hour)
        if (days.isNotEmpty()) body.put("days", JSONArray(days))
        return Backend.call("/api/bots/$botId/routines", body).optJSONObject("routine")?.toBotRoutine()
    }

    suspend fun toggleRoutine(botId: String, routineId: String, enabled: Boolean) =
        Backend.call("/api/bots/$botId/routines/$routineId", JSONObject().put("enabled", enabled))

    // Computer screen, files, visits, upload, shell, hold, act
    suspend fun computerScreen(fresh: Boolean = false): BotScreenSnap {
        val d = JSONObject(Backend.get(if (fresh) "/api/bots/computer/screen?fresh=1" else "/api/bots/computer/screen"))
        return BotScreenSnap(
            shot = d.optString("shot").takeUnless { it == "null" }.orEmpty(),
            url = d.optString("url").takeUnless { it == "null" }.orEmpty(),
            title = d.optString("title").takeUnless { it == "null" }.orEmpty(),
            error = d.optString("error").takeUnless { it == "null" }.orEmpty(),
            browser = d.optBoolean("browser", false),
        )
    }

    suspend fun computerShell(command: String): JSONObject =
        Backend.call("/api/bots/computer/shell", JSONObject().put("command", command))

    suspend fun computerHold(held: Boolean): Boolean =
        Backend.call("/api/bots/computer/hold", JSONObject().put("held", held)).optBoolean("held", held)

    suspend fun computerAct(name: String, args: JSONObject = JSONObject()): JSONObject =
        Backend.call("/api/bots/computer/act", JSONObject().put("name", name).put("args", args))

    suspend fun computerInfo(path: String? = null): BotComputerInfo {
        val q = if (path != null) "/api/bots/computer?path=${URLEncoder.encode(path, "UTF-8")}" else "/api/bots/computer"
        val d = JSONObject(Backend.get(q))
        return BotComputerInfo(
            files = d.optJSONArray("files").objs().map {
                BotFileRow(it.optString("path"), it.optBoolean("dir", false), it.optLong("size", 0L))
            },
            visits = d.optJSONArray("visits").objs().map {
                BotVisitRow(it.optString("url"), it.optString("title"), it.optLong("at", 0L))
            },
            url = d.optString("url").takeUnless { it == "null" }.orEmpty(),
            title = d.optString("title").takeUnless { it == "null" }.orEmpty(),
            terminal = d.optString("terminal").takeUnless { it == "null" }.orEmpty(),
            held = d.optBoolean("held", false),
            content = d.optString("content").takeUnless { it == "null" }.orEmpty(),
        )
    }

    suspend fun computerUpload(name: String, base64: String): String =
        Backend.call("/api/bots/computer/upload", JSONObject().put("name", name).put("data", base64)).optString("path")

    // Channels
    suspend fun createChannel(name: String, botIds: List<String>): BotChannel? =
        Backend.call("/api/bots/channels", JSONObject().put("name", name).put("botIds", JSONArray(botIds)))
            .optJSONObject("channel")?.toBotChannel()

    suspend fun updateChannel(id: String, body: JSONObject): BotChannel? =
        Backend.send("/api/bots/channels/$id", body, "PATCH").optJSONObject("channel")?.toBotChannel()

    suspend fun deleteChannel(id: String) = Backend.send("/api/bots/channels/$id", JSONObject(), "DELETE")

    suspend fun sendChannelMessage(id: String, text: String, replyTo: String? = null): Pair<BotChannel?, Boolean> {
        val body = JSONObject().put("text", text).apply { if (!replyTo.isNullOrBlank()) put("replyTo", replyTo) }
        val res = Backend.call("/api/bots/channels/$id/messages", body)
        return res.optJSONObject("channel")?.toBotChannel() to res.optBoolean("assigned", true)
    }

    // Desk: Allowlist / Gates
    suspend fun allowlist(): List<String> =
        JSONObject(Backend.get("/api/bots/allowlist")).optJSONArray("allowlist")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()

    suspend fun saveAllowlist(hosts: List<String>): List<String> =
        Backend.call("/api/bots/computer/allowlist", JSONObject().put("hosts", JSONArray(hosts)))
            .optJSONArray("allowlist")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()

    suspend fun revokeAllowlist(rule: String): List<String> =
        Backend.send("/api/bots/allowlist", JSONObject().put("rule", rule), "DELETE")
            .optJSONArray("allowlist")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()

    // Desk: Library pages
    suspend fun pages(): List<BotSavedPage> =
        JSONObject(Backend.get("/api/bots/pages")).optJSONArray("pages").objs().map {
            BotSavedPage(
                id = it.optString("id"),
                title = it.optString("title"),
                body = it.optString("body"),
                botName = it.optString("botName").takeUnless { s -> s == "null" }.orEmpty(),
                pinned = it.optBoolean("pinned", false),
                updatedAt = it.optLong("updatedAt", 0L),
            )
        }

    suspend fun patchPage(id: String, pinned: Boolean): BotSavedPage? =
        Backend.send("/api/bots/pages/$id", JSONObject().put("pinned", pinned), "PATCH").optJSONObject("page")?.let {
            BotSavedPage(it.optString("id"), it.optString("title"), it.optString("body"), it.optString("botName"), it.optBoolean("pinned"), it.optLong("updatedAt"))
        }

    suspend fun deletePage(id: String) = Backend.send("/api/bots/pages/$id", JSONObject(), "DELETE")

    // Desk: Connectors
    private fun JSONObject.toConnectors() = BotConnectorsState(
        googleConnected = optJSONObject("google")?.optBoolean("connected", false) ?: false,
        najeConnected = optJSONObject("naje")?.optBoolean("connected", false) ?: false,
        najePrefix = optJSONObject("naje")?.optString("prefix").orEmpty(),
    )

    suspend fun connectors(): BotConnectorsState = JSONObject(Backend.get("/api/bots/connectors")).toConnectors()
    suspend fun connectNaje(): BotConnectorsState = Backend.call("/api/bots/connectors/naje", JSONObject()).toConnectors()
    suspend fun disconnectNaje(): BotConnectorsState = Backend.send("/api/bots/connectors/naje", JSONObject(), "DELETE").toConnectors()
    suspend fun disconnectGoogle(): BotConnectorsState = Backend.send("/api/bots/connectors/google", JSONObject(), "DELETE").toConnectors()

    // Desk: Skills, Memory, Audit, Team room
    suspend fun skillsData(): Pair<List<BotSkillItem>, List<BotRegistrySkill>> {
        val d = JSONObject(Backend.get("/api/bots/skills"))
        val skills = d.optJSONArray("skills").objs().map { BotSkillItem(it.optString("id"), it.optString("name"), it.optString("instructions")) }
        val registry = d.optJSONArray("registry").objs().map { BotRegistrySkill(it.optString("id"), it.optString("name"), it.optString("about")) }
        return skills to registry
    }

    suspend fun saveSkill(name: String, instructions: String): BotSkillItem? =
        Backend.call("/api/bots/skills", JSONObject().put("name", name).put("instructions", instructions))
            .optJSONObject("skill")?.let { BotSkillItem(it.optString("id"), it.optString("name"), it.optString("instructions")) }

    suspend fun runSkill(id: String, botId: String) =
        Backend.call("/api/bots/skills/$id/run", JSONObject().put("botId", botId))

    suspend fun deleteSkill(id: String) = Backend.send("/api/bots/skills/$id", JSONObject(), "DELETE")

    suspend fun memoryNotes(): List<BotMemoryNote> =
        JSONObject(Backend.get("/api/bots/memory")).optJSONArray("notes").objs().map {
            BotMemoryNote(it.optString("id"), it.optString("text"), it.optLong("at", 0L))
        }

    suspend fun addMemory(text: String): BotMemoryNote? =
        Backend.call("/api/bots/memory", JSONObject().put("text", text)).optJSONObject("note")?.let {
            BotMemoryNote(it.optString("id"), it.optString("text"), it.optLong("at", 0L))
        }

    suspend fun deleteMemory(id: String) = Backend.send("/api/bots/memory/$id", JSONObject(), "DELETE")

    suspend fun auditEvents(): List<BotAuditEvent> =
        JSONObject(Backend.get("/api/bots/audit")).optJSONArray("events").objs().map {
            BotAuditEvent(
                at = it.optLong("at", 0L),
                botName = it.optString("botName").takeUnless { s -> s == "null" }.orEmpty(),
                action = it.optString("action"),
                detail = it.optString("detail"),
                ok = it.optBoolean("ok", true),
            )
        }

    suspend fun roomMessages(): List<BotRoomMsg> =
        JSONObject(Backend.get("/api/bots/room")).optJSONArray("messages").objs().map {
            BotRoomMsg(it.optString("from"), it.optString("text"), it.optLong("at", 0L))
        }

    suspend fun sendRoomMessage(text: String): List<BotRoomMsg> =
        Backend.call("/api/bots/room", JSONObject().put("text", text)).optJSONArray("messages").objs().map {
            BotRoomMsg(it.optString("from"), it.optString("text"), it.optLong("at", 0L))
        }

    val samples: List<Bot>
        get() {
            val now = System.currentTimeMillis()
            return listOf(
                Bot(
                    id = "b1",
                    name = b("ورد", "Ward"),
                    avatar = 5,
                    color = "#d96548",
                    avatarSpec = "s5-f5-c9",
                    role = b("تتابع طلبات المقهى وترد على الرسائل.", "Follows café orders and answers messages."),
                    machine = "ready",
                    pinned = true,
                    instructions = b("لا ترسل، لا تدفع، لا تحذف إلا بعد ما أوافق.", "Do not send, pay, or delete until I approve."),
                    tasks = previewBotTasks(),
                    routines = listOf(
                        BotRoutine("r1", b("ملخص الصباح", "Morning digest"), b("لخّص طلبات اليوم", "Summarize today's orders"), "day", 8, enabled = true),
                        BotRoutine("r2", b("فحص الأسعار", "Price check"), b("شيّك على أسعار البن", "Check coffee bean prices"), "hour", 0, enabled = false),
                    ),
                ),
                Bot(
                    id = "b2",
                    name = b("رصد", "Scout"),
                    avatar = 2,
                    color = "#0ea5e9",
                    avatarSpec = "s2-f2-c4",
                    role = b("يبحث عن الأسعار ويجمعها في جدول.", "Finds prices and puts them in a sheet."),
                ),
                Bot(
                    id = "b3",
                    name = b("سند", "Sanad"),
                    avatar = 8,
                    color = "#8b5cf6",
                    avatarSpec = "s6-f1-c11",
                    role = b("يرتّب فواتير الشهر ويذكّرك بالمواعيد.", "Sorts monthly invoices and reminds you of due dates."),
                    machine = "ready",
                    tasks = listOf(
                        BotTask("t3", b("فرز فواتير الشهر", "Sort monthly invoices"), "running", createdAt = now - 30_000),
                    ),
                ),
                Bot(
                    id = "b4",
                    name = b("نسمة", "Nasma"),
                    avatar = 10,
                    color = "#10b981",
                    avatarSpec = "s7-f5-c6",
                    role = b("تكتب منشورات إنستغرام للمتجر كل صباح.", "Writes the shop's Instagram posts every morning."),
                ),
            )
        }

    val sampleChannels: List<BotChannel>
        get() {
            val now = System.currentTimeMillis()
            return listOf(
                BotChannel(
                    id = "ch1",
                    name = b("المكتب", "The desk"),
                    botIds = listOf("b1", "b2", "b3"),
                    archived = false,
                    messages = listOf(
                        BotChannelMsg("m1", "you", b("ورد ورصد: جهّزوا تقرير طلبات اليوم والأسعار.", "Ward & Scout: prepare today's orders and prices report."), now - 180_000),
                        BotChannelMsg("m2", b("ورد", "Ward"), b("تمام، جمعت ١٤ طلب اليوم وباقي طلبين قيد التأكيد.", "Got it — collected 14 orders today, 2 still pending."), now - 120_000, BotChannelReply(b("أنت", "You"), b("ورد ورصد: جهّزوا تقرير طلبات اليوم والأسعار.", "Ward & Scout: prepare today's orders and prices report."))),
                    ),
                ),
                BotChannel(
                    id = "ch2",
                    name = b("الأرشيف القديم", "Old archive"),
                    botIds = listOf("b4"),
                    archived = true,
                    messages = emptyList(),
                ),
            )
        }

    val sampleFiles: List<BotFileRow>
        get() = listOf(
            BotFileRow("/home/bot/orders-today.csv", false, 4820),
            BotFileRow("/home/bot/invoices-nov.pdf", false, 128400),
            BotFileRow("/home/bot/menu-draft.md", false, 2100),
            BotFileRow("/home/bot/prices.json", false, 940),
            BotFileRow("/home/bot/summary.txt", false, 1520),
        )

    val sampleVisits: List<BotVisitRow>
        get() = listOf(
            BotVisitRow("https://qelvaai.com", "Qelva", System.currentTimeMillis() - 120_000),
            BotVisitRow("https://en.wikipedia.org/wiki/Nablus", "Nablus - Wikipedia", System.currentTimeMillis() - 480_000),
        )
}

internal fun previewBotTasks(): List<BotTask> {
    val now = System.currentTimeMillis()
    return listOf(
        BotTask(
            id = "t2",
            goal = b("عبّي طلب بيتزا وسط باسم أسد", "Fill a medium pizza order for Asad"),
            status = "needs_permission",
            steps = listOf(
                BotStep("navigate", b("افتح نموذج الطلب", "Open the order form"), true),
                BotStep("type_text_at", b("اكتب أسد في خانة الاسم", "Type Asad into the customer name field"), true),
                BotStep("click_at", b("اختر الحجم الوسط", "Select the Medium size"), true),
            ),
            permission = BotPermission("click", b("الضغط على زر إرسال الطلب", "Click the Submit order button"), "httpbin.org"),
            createdAt = now - 60_000,
        ),
        BotTask(
            id = "t1",
            goal = b("كم عدد سكان نابلس حسب ويكيبيديا؟", "What population does Wikipedia give for Nablus?"),
            status = "completed",
            steps = listOf(
                BotStep("navigate", "https://en.wikipedia.org/wiki/Nablus", true),
                BotStep("read_file", b("انزل لصندوق المعلومات", "Scroll to the infobox"), true),
            ),
            note = b("حسب صندوق المعلومات (2023): المدينة 174,387، والمنطقة الحضرية 431,584.", "From the infobox (2023): city 174,387, metro 431,584."),
            createdAt = now - 600_000,
            usageCharged = 0.35,
        ),
    )
}

internal fun rankBot(bot: Bot): Int = when (bot.tasks.firstOrNull()?.status) {
    "needs_permission" -> 0
    "running" -> 1
    "failed" -> 2
    else -> 3
}

internal fun faceOf(bot: Bot): String = when (bot.tasks.firstOrNull()?.status) {
    "running" -> "thinking"
    "needs_permission" -> "listening"
    "failed" -> "error"
    else -> "idle"
}

internal fun clockTime(at: Long): String {
    if (at <= 0L) return ""
    return SimpleDateFormat("HH:mm", Lang.locale).format(Date(at))
}

internal fun copyToClipboard(ctx: Context, label: String, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

internal fun decodeBase64Bitmap(raw: String, maxEdge: Int = 0): ImageBitmap? {
    if (raw.isBlank()) return null
    val payload = raw.substringAfter("base64,", raw)
    return runCatching {
        val bytes = Base64.decode(payload, Base64.DEFAULT)
        if (bytes.isEmpty()) return@runCatching null
        if (maxEdge <= 0) {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = bitmapSampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
        }
    }.getOrNull()
}

/**
 * True when a captured "screenshot" carries no real page: undecodable, tiny,
 * or (near-)uniform — e.g. the blank-white frame of an empty browser page.
 * Such a shot must render as nothing at all, never a huge empty white box.
 */
internal fun isBlankShot(raw: String): Boolean {
    if (raw.isBlank()) return true
    val payload = raw.substringAfter("base64,", raw)
    return runCatching {
        val bytes = Base64.decode(payload, Base64.DEFAULT)
        if (bytes.isEmpty()) return@runCatching true
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth < 64 || bounds.outHeight < 64) return@runCatching true
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 96) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            ?: return@runCatching true
        var minLum = 255
        var maxLum = 0
        var nonWhite = 0
        var total = 0
        val stepX = maxOf(1, bmp.width / 48)
        val stepY = maxOf(1, bmp.height / 32)
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                val px = bmp.getPixel(x, y)
                val lum = (((px shr 16) and 0xFF) + ((px shr 8) and 0xFF) + (px and 0xFF)) / 3
                if (lum < minLum) minLum = lum
                if (lum > maxLum) maxLum = lum
                if (lum < 245) nonWhite += 1
                total += 1
                x += stepX
            }
            y += stepY
        }
        if (total == 0) return@runCatching true
        // Uniform frame, or near-pure white with no real content sampled.
        (maxLum - minLum <= 8) || (nonWhite * 1000 < total * 2 && maxLum - minLum <= 16)
    }.getOrDefault(true)
}

internal fun humanNote(note: String?): String {
    val text = note.orEmpty().trim()
    if (text.isEmpty() || text == "model_busy" || text == "task_failed") return ""
    if (text.startsWith("{") || text.contains("RESOURCE_EXHAUSTED", true) || text.contains("\"code\":429") || text.contains("resource exhausted", true)) return ""
    return text
}

internal fun shownNote(note: String?): String {
    val text = note.orEmpty().trim()
    if (text.isEmpty()) return ""
    if (text == "model_busy" || text.contains("RESOURCE_EXHAUSTED", true) || text.contains("\"code\":429") || text.contains("resource exhausted", true)) {
        return b("السعة خلصت هلأ. جرّب بعد دقيقة.", "Capacity is full right now. Try again in a minute.")
    }
    if (text == "task_failed" || text.startsWith("{")) {
        return b("ما كمل الرد. جرّب مرة تانية.", "The reply did not finish. Try again.")
    }
    return text
}

internal fun spokenAsk(intent: String): String {
    if (intent.isBlank() || intent.length > 160 || intent.contains("{")) {
        return b("هاد الأمر بحتاج موافقتك قبل ما يكمّل.", "This step needs your OK before it continues.")
    }
    return intent
}

/** Clear permission question: «هل تسمح ل<name> بتوليد صور؟» for every connected tool. */
internal fun permissionQuestion(botName: String, perm: BotPermission): String {
    // request_approval/create_draft are meta tools: name the underlying
    // action (args.tool / Arabic summary), never «request approval» itself.
    var tool = perm.toolName.ifBlank { perm.action }.lowercase()
    if (tool == "request_approval" || tool == "create_draft") {
        tool = perm.argsTool.lowercase().ifBlank {
            val sum = perm.argsSummary.ifBlank { perm.intent }
            when {
                sum.contains("صور") || sum.contains("صورة") -> "studio_image"
                sum.contains("فيديو") -> "studio_video"
                sum.contains("براند") || sum.contains("هوية") || sum.contains("شعار") -> "studio_brand"
                sum.contains("موقع") || sum.contains("تطبيق") || sum.contains("بناء") -> "studio_build"
                sum.contains("صوت") || sum.contains("نطق") -> "studio_voice"
                sum.contains("بريد") || sum.contains("إيميل") -> "mail.send_message"
                else -> ""
            }
        }
    }
    // A clean server question passes through first: it names the assistant,
    // the exact action, recipient/URL and cost. A raw tool id never does.
    val intent = perm.intent.trim()
    if (intent.startsWith("هل تسمح") && !intent.contains("request_approval") && !intent.contains("create_draft")) {
        return intent.replace("بـ", "ب")
    }
    val action = when {
        tool == "studio_image" || tool == "generate_image" || tool == "image" || (tool == "naje" && perm.op == "image") ->
            b("توليد صور", "generate images")
        tool == "studio_video" || tool == "generate_video" || tool == "video" ->
            b("توليد فيديو", "generate a video")
        tool == "studio_brand" || tool == "brand" -> b("إنشاء هوية وبراند", "create a brand identity")
        tool == "studio_build" -> b("بناء موقع بناجي بيلد", "build a site with Naje Build")
        tool == "build_publish" -> b("نشر الموقع بناجي بيلد", "publish the site with Naje Build")
        tool == "build_unpublish" -> b("إلغاء نشر الموقع", "unpublish the site")
        tool.startsWith("build_domain") -> b("تعديل نطاق المشروع", "change the project domain")
        tool == "studio_voice" || tool == "speech" || (tool == "naje" && perm.op == "speech") -> b("توليد صوت", "generate audio")
        tool == "mail.send_message" -> b("إرسال بريد إلكتروني", "send an email")
        tool == "mail.delete_message" -> b("حذف رسالة بريد", "delete an email")
        tool.startsWith("mail.") -> b("التعامل مع البريد", "work with email")
        tool.startsWith("calendar.") -> b("التعامل مع التقويم", "work with the calendar")
        tool.startsWith("docs.") -> b("التعامل مع المستندات", "work with documents")
        tool.startsWith("sheets.") -> b("التعامل مع الجداول", "work with sheets")
        tool.startsWith("slides.") -> b("التعامل مع العروض", "work with slides")
        tool.startsWith("tasks.") -> b("التعامل مع المهام", "work with tasks")
        tool.startsWith("contacts.") -> b("التعامل مع جهات الاتصال", "work with contacts")
        tool == "shell" || tool == "run_terminal" -> b("تنفيذ أمر على الكمبيوتر السحابي", "run a command on the cloud computer")
        tool == "python" || tool == "run_sandbox_code" -> b("تشغيل كود على الكمبيوتر السحابي", "run code on the cloud computer")
        tool == "files" || tool == "write_file" || tool == "remove_path" -> b("التعامل مع ملفات الكمبيوتر السحابي", "work with cloud computer files")
        tool == "drive" || tool.startsWith("drive.") -> b("التعامل مع ملفات درايف", "work with Drive files")
        tool.startsWith("github") -> b("التعامل مع GitHub", "work with GitHub")
        tool.startsWith("slack") -> b("التعامل مع Slack", "work with Slack")
        tool.startsWith("notion") -> b("التعامل مع Notion", "work with Notion")
        tool == "cloud_browser_signup" -> b("فتح موقع والتسجيل فيه", "open a site and sign up")
        tool == "vault_fill" -> b("تعبئة بيانات من الخزنة في المتصفح", "fill vault data in the browser")
        tool == "generate_docx" || tool == "generate_pdf" || tool == "generate_pptx" || tool == "generate_xlsx" ->
            b("إنشاء ملف", "create a file")
        tool == "save_memory" -> b("حفظ معلومة في الذاكرة", "save to memory")
        tool == "save_page" -> b("حفظ صفحة", "save a page")
        tool == "save_skill" -> b("حفظ مهارة جديدة", "save a new skill")
        tool == "set_routine" || tool == "routine_update" -> b("تعديل روتين مجدول", "update a scheduled routine")
        tool == "create_draft" -> b("إنشاء مسودة رسالة", "create a message draft")
        tool == "calendar.create_event" -> b("إنشاء موعد في التقويم", "create a calendar event")
        tool == "docs.create_document" -> b("إنشاء مستند", "create a document")
        tool == "sheets.create_spreadsheet" -> b("إنشاء جدول بيانات", "create a spreadsheet")
        tool == "slides.create_presentation" -> b("إنشاء عرض تقديمي", "create a presentation")
        tool == "tasks.create_task" -> b("إنشاء مهمة", "create a task")
        tool == "github.create_issue" -> b("فتح قضية على GitHub", "open a GitHub issue")
        tool == "capture_screen" -> b("لقطة شاشة الكمبيوتر السحابي", "capture the cloud computer screen")
        tool == "handoff" || tool == "spawn_background_agent" || tool == "dispatch_subagent" ->
            b("تشغيل مساعد فرعي", "run a sub-assistant")
        tool == "routine_create" || tool == "schedule_routine" -> b("إنشاء روتين مجدول", "create a scheduled routine")
        tool == "deep_research" || tool == "web_search" -> b("البحث على الويب", "search the web")
        else -> b("تنفيذ هاد الإجراء", "do this")
    }
    return b("هل تسمح ل$botName ب$action؟", "Allow $botName to $action?")
}

internal fun stepTitle(step: BotStep): String {
    val known = mapOf(
        "run_terminal" to ("أمر" to "Command"),
        "navigate" to ("صفحة" to "Page"),
        "search" to ("بحث" to "Search"),
        "click_at" to ("نقرة" to "Click"),
        "type_text_at" to ("كتابة" to "Typing"),
        "write_file" to ("ملف" to "File"),
        "read_file" to ("قراءة" to "Reading"),
        "list_files" to ("الملفات" to "Files"),
        "capture_screen" to ("لقطة" to "Shot"),
        "naje" to ("ناجي" to "Naje"),
        "studio_image" to ("صورة" to "Image"),
        "generate_image" to ("صورة" to "Image"),
        "studio_video" to ("فيديو" to "Video"),
        "generate_video" to ("فيديو" to "Video"),
        "studio_brand" to ("براند" to "Brand"),
        "studio_build" to ("بناء" to "Build"),
        "studio_voice" to ("صوت" to "Voice"),
        "request_approval" to ("إذن" to "Permission"),
        "create_draft" to ("مسودة" to "Draft"),
        "drive" to ("درايف" to "Drive"),
        "schedule_routine" to ("روتين" to "Routine"),
        "set_routine" to ("الجدول" to "Schedule"),
        "error" to ("توقف" to "Stopped"),
    )
    if (step.action == "navigate" && (step.intent.startsWith("http://", true) || step.intent.startsWith("https://", true))) {
        runCatching { URI(step.intent).host?.removePrefix("www.") }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
    }
    if (step.action == "write_file" && step.intent.isNotBlank()) {
        return step.intent.substringAfterLast('/').ifBlank { b("ملف", "File") }
    }
    known[step.action]?.let { (ar, en) -> return b(ar, en) }
    val text = step.intent.replace(Regex("\\s+"), " ").trim()
    if (text.isEmpty() || text.length > 42 || text.contains("{") || text.contains("error", true)) {
        // Never leak a raw tool id («request_approval») as the step label.
        return if (step.action.contains("_") || step.action.contains(".")) b("خطوة", "Step") else step.action
    }
    return text
}

// ── G10-001 / G10-003 / G10-004: BotsSection (in Drawer) & BotsAside (in BotScreen) ──

/** Drawer section: full dynamic sorted bots list + needs-permission rows + channels + desk shortcuts. */
@Composable
fun BotsSection(preview: Boolean, onOpen: (Bot) -> Unit, onNew: () -> Unit) = SystemFontTheme {
    var bots by remember { mutableStateOf(if (preview) Bots.samples else emptyList()) }
    var channels by remember { mutableStateOf(if (preview) Bots.sampleChannels else emptyList()) }
    var showArchived by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preview) {
        if (!preview) {
            runCatching { Bots.snapshot() }
                .onSuccess { bots = it.bots; channels = it.channels; err = null }
                .onFailure { e ->
                    err = if ((e as? ApiError)?.code == 503 || e.message.orEmpty().contains("bots_offline", true)) {
                        b("خدمة البوتات غير متصلة حالياً.", "Bots service is currently offline.")
                    } else {
                        e.message
                    }
                }
        }
    }

    fun openDesk(view: String, channelId: String? = null) {
        BotNav.pendingView = view
        BotNav.pendingChannelId = channelId
        onOpen(bots.firstOrNull() ?: Bot("__nav__", "", 0, "#111111", ""))
    }

    BotsDrawerButton(bot = bots.takeIf { it.isNotEmpty() }?.let { pickAssistant(it) }) { BotListNav.back = false; onOpen(Bot("__list__", "", 0, "#111111", "")) }
}

@Composable
internal fun BotsSidebarContent(
    bots: List<Bot>,
    channels: List<BotChannel>,
    openBotId: String?,
    activeView: String,
    activeChannelId: String?,
    showArchived: Boolean,
    err: String?,
    onToggleArchived: () -> Unit,
    onNewBot: () -> Unit,
    onOpenBot: (Bot) -> Unit,
    onNewChannel: () -> Unit,
    onOpenChannel: (BotChannel) -> Unit,
    onSelectDesk: (String) -> Unit,
) {
    // G10-001: "البوتات" uppercase 11px muted header + "جديد" 13px button top-end
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = b("مساعدك", "Your Assistant"),
            color = W.muted,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f),
        )
        // One personal assistant only: creation is offered only until the
        // assistant exists; afterwards it is customised, not multiplied.
        if (bots.isEmpty()) {
            Text(
                text = b("جديد", "New"),
                color = W.ink,
                fontSize = 13.sp,
                modifier = Modifier.clickable(onClick = onNewBot).padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
    }

    Spacer(Modifier.height(12.dp))
    HorizontalDivider(thickness = 1.dp, color = W.line)

    // Dynamic needs-permission banner rows
    bots.forEach { bt ->
        val pending = bt.tasks.firstOrNull { it.status == "needs_permission" }
        if (pending != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpenBot(bt) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
            ) {
                Text(
                    text = "${b("يحتاجك", "Needs you")} · ${bt.name}",
                    color = W.muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pending.permission?.intent?.ifBlank { pending.goal } ?: pending.goal,
                    color = W.ink,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HorizontalDivider(thickness = 1.dp, color = W.line)
        }
    }

    // Sorted bot rows: pinned first, then rankBot(needs_permission < running < failed < idle)
    val sorted = remember(bots) {
        bots.sortedWith(
            compareByDescending<Bot> { it.pinned }.thenBy { rankBot(it) },
        )
    }
    sorted.forEach { bt ->
        val isOpen = activeView == "chat" && openBotId == bt.id
        val latest = bt.tasks.firstOrNull()
        val quiet = when (latest?.status) {
            "running" -> b("يعمل", "Working")
            "needs_permission" -> b("يحتاجك", "Needs you")
            "failed" -> b("وقف", "Stopped")
            else -> ""
        }
        val rowMod = if (quiet.isNotEmpty()) {
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onOpenBot(bt) }.padding(vertical = 6.dp, horizontal = 4.dp)
        } else {
            Modifier.fillMaxWidth().height(48.dp).clickable { onOpenBot(bt) }.padding(horizontal = 4.dp)
        }
        Row(rowMod, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BotMark(bt.avatar, bt.color, 22.dp, state = faceOf(bt), spec = bt.avatarSpec)
            Column(Modifier.weight(1f)) {
                Text(
                    text = bt.name,
                    color = W.ink,
                    fontSize = 15.sp,
                    fontWeight = if (isOpen) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (quiet.isNotEmpty()) {
                    Text(
                        text = quiet,
                        color = W.muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = W.line)
    }

    // G10-003: Channels block
    Spacer(Modifier.height(20.dp))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = b("القنوات", "CHANNELS"),
            color = W.muted,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (showArchived) b("الحالية", "Open") else b("الأرشيف", "Archive"),
            color = W.ink,
            fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = onToggleArchived).padding(vertical = 4.dp),
        )
        Text(
            text = b("قناة", "Channel"),
            color = W.ink,
            fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = onNewChannel).padding(vertical = 4.dp),
        )
    }
    Spacer(Modifier.height(6.dp))
    HorizontalDivider(thickness = 1.dp, color = W.line)

    val visibleChannels = remember(channels, showArchived) {
        channels.filter { if (showArchived) it.archived else !it.archived }
    }
    visibleChannels.forEach { ch ->
        val isActive = activeView == "channel" && activeChannelId == ch.id
        Row(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clickable { onOpenChannel(ch) }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = ch.name,
                color = W.ink,
                fontSize = 15.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = ch.botIds.size.toString(),
                color = W.muted,
                fontSize = 11.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        HorizontalDivider(thickness = 1.dp, color = W.line)
    }

    if (!err.isNullOrBlank()) {
        Text(err, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
    }

    // G10-004: Bottom nav links (Computer Shared, Permissions, Library, Connectors, Skills, Memory, Audit, Team room)
    Spacer(Modifier.height(16.dp))
    HorizontalDivider(thickness = 1.dp, color = W.line)
    Spacer(Modifier.height(10.dp))

    Column(
        Modifier
            .fillMaxWidth()
            .clickable { onSelectDesk("live") }
            .padding(vertical = 6.dp, horizontal = 4.dp),
    ) {
        Text(b("الكمبيوتر", "Computer"), color = W.ink, fontSize = 14.sp, fontWeight = if (activeView == "live") FontWeight.SemiBold else FontWeight.Normal)
        Text(b("مشترك", "Shared"), color = W.muted, fontSize = 11.sp)
    }

    val deskLinks = listOf(
        "gates" to b("الأذونات", "Permissions"),
        "library" to b("المكتبة", "Library"),
        "connectors" to b("الموصلات", "Connectors"),
        "skills" to b("مهارات وجدول", "Skills and schedule"),
        "memory" to b("الذاكرة", "Memory"),
        "audit" to b("السجل", "Audit"),
        "room" to b("غرفة الفريق", "Team room"),
    )
    deskLinks.forEach { (id, label) ->
        val active = activeView == id
        Text(
            text = label,
            color = if (active) W.ink else W.muted,
            fontSize = 13.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectDesk(id) }
                .padding(vertical = 6.dp, horizontal = 4.dp),
        )
    }
}

// ── Full-screen Bot Workspace ────────────────────────────────────────────────

/** Full-screen bot surface: chat (default), profile, live computer, channels, and desk panels. */
@Composable
fun BotScreen(
    preview: Boolean,
    start: Bot?,
    startView: String = "chat",
    theme: String = "system",
    setTheme: (String) -> Unit = {},
    onSignOut: () -> Unit = {},
    onClose: () -> Unit,
) = SystemFontTheme {
    val scope = rememberCoroutineScope()
    val initialPendingView = remember { BotNav.pendingView.also { BotNav.pendingView = null } }
    val initialPendingChannel = remember { BotNav.pendingChannelId.also { BotNav.pendingChannelId = null } }

    val startIsRealBot = start != null && start.id.isNotEmpty() && start.id != "__nav__"
    var bots by remember { mutableStateOf(if (preview) Bots.samples else listOfNotNull(start?.takeIf { startIsRealBot })) }
    var channels by remember { mutableStateOf(if (preview) Bots.sampleChannels else emptyList()) }
    var openBot by remember {
        mutableStateOf<Bot?>(
            when {
                initialPendingView != null -> start?.takeIf { startIsRealBot }
                start == null -> null
                startIsRealBot -> start
                else -> null
            },
        )
    }
    var isNewBot by remember { mutableStateOf(start == null && initialPendingView == null) }
    var view by remember {
        mutableStateOf(
            when {
                initialPendingView != null -> initialPendingView
                start == null -> "profile"
                else -> startView
            },
        )
    }
    var channelId by remember { mutableStateOf(initialPendingChannel) }
    var showArchived by remember { mutableStateOf(false) }
    var showWorkspaceNav by remember { mutableStateOf(false) }
    var loadErr by remember { mutableStateOf<String?>(null) }
    // D6: where the profile editor returns to (settings when opened from there).
    var profileReturn by remember { mutableStateOf("chat") }
    // D8: last confirmed computer spec for this session (server apply = B8).
    var computerSpec by remember { mutableStateOf(AssistantComputerSpec.DEFAULT) }

    // Keep BotNav live so drawer reflects active bot/view
    LaunchedEffect(openBot?.id, view, channelId) {
        BotNav.openBotId = openBot?.id
        BotNav.activeView = view
        BotNav.activeChannelId = channelId
    }
    DisposableEffect(Unit) {
        onDispose {
            BotNav.openBotId = null
            BotNav.activeView = "chat"
            BotNav.activeChannelId = null
        }
    }

    fun refreshSnapshot(alsoSyncOpen: Boolean = false) {
        if (preview) return
        scope.launch {
            runCatching { Bots.snapshot() }
                .onSuccess { snap ->
                    bots = snap.bots
                    channels = snap.channels
                    loadErr = null
                    if (alsoSyncOpen && openBot != null) {
                        snap.bots.firstOrNull { it.id == openBot?.id }?.let { openBot = it }
                    }
                }
                .onFailure { loadErr = it.message }
        }
    }

    LaunchedEffect(preview) { if (!preview) refreshSnapshot(alsoSyncOpen = true) }

    fun finishAndClose() {
        BotNav.openBotId = null
        onClose()
    }

    BackHandler {
        when {
            showWorkspaceNav -> showWorkspaceNav = false
            view == "live" && openBot != null -> view = "chat"
            view == "profile" && openBot != null && !isNewBot && profileReturn == "settings" -> view = "settings"
            view != "chat" && openBot != null && !isNewBot -> view = "chat"
            else -> finishAndClose()
        }
    }

    val deskViews = setOf("gates", "library", "connectors", "skills", "memory", "audit", "room")

    BoxWithConstraints(Modifier.fillMaxSize().background(W.canvas)) {
        val wide = maxWidth >= 720.dp

        Row(Modifier.fillMaxSize()) {
            if (wide) {
                Column(
                    Modifier
                        .width(232.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                ) {
                    BotsSidebarContent(
                        bots = bots,
                        channels = channels,
                        openBotId = openBot?.id,
                        activeView = view,
                        activeChannelId = channelId,
                        showArchived = showArchived,
                        err = loadErr,
                        onToggleArchived = { showArchived = !showArchived },
                        onNewBot = { isNewBot = true; openBot = null; view = "profile" },
                        onOpenBot = { bt -> isNewBot = false; openBot = bt; view = "chat" },
                        onNewChannel = { isNewBot = false; view = "channel-new" },
                        onOpenChannel = { ch -> isNewBot = false; channelId = ch.id; view = "channel" },
                        onSelectDesk = { v -> isNewBot = false; view = v },
                    )
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(W.line))
            }

            Box(Modifier.weight(1f).fillMaxHeight()) {
                when {
                    view in deskViews -> {
                        val activeBot = openBot ?: bots.firstOrNull()
                        BotDeskRouter(
                            preview = preview,
                            view = view,
                            bots = bots,
                            activeBot = activeBot,
                            onBack = { if (openBot != null) view = "chat" else finishAndClose() },
                            onOpenNav = { showWorkspaceNav = true },
                            onBotUpdated = { updated ->
                                bots = bots.map { if (it.id == updated.id) updated else it }
                                if (openBot?.id == updated.id) openBot = updated
                            },
                            onOpenBotChat = { bt ->
                                isNewBot = false
                                openBot = bt
                                view = "chat"
                            },
                        )
                    }

                    view == "live" -> {
                        val liveBot = openBot ?: bots.firstOrNull() ?: Bot("", b("الكمبيوتر", "Computer"), 0, "#111111", "")
                        BotLive(preview, liveBot) {
                            if (openBot != null) view = "profile" else finishAndClose()
                        }
                    }

                    view == "channel-new" -> {
                        NewChannelScreen(
                            preview = preview,
                            bots = bots,
                            onBack = { if (openBot != null) view = "chat" else finishAndClose() },
                            onCreated = { ch ->
                                channels = listOf(ch) + channels.filter { it.id != ch.id }
                                channelId = ch.id
                                view = "channel"
                            },
                        )
                    }

                    view == "channel" -> {
                        val ch = channels.firstOrNull { it.id == channelId }
                        ChannelChatScreen(
                            preview = preview,
                            channel = ch,
                            bots = bots,
                            onBack = { if (openBot != null) view = "chat" else finishAndClose() },
                            onStartPrimaryChat = {
                                ComposerFocus.request()
                                finishAndClose()
                            },
                            onNewChannel = { view = "channel-new" },
                            onChange = { updated ->
                                channels = channels.map { if (it.id == updated.id) updated else it }
                            },
                            onDeleted = { deletedId ->
                                channels = channels.filter { it.id != deletedId }
                                channelId = null
                                if (openBot != null) view = "chat" else finishAndClose()
                            },
                        )
                    }

                    !isNewBot && view == "settings" && openBot != null -> {
                        val cur = openBot!!
                        AssistantSettingsScreen(
                            preview = preview,
                            bot = cur,
                            theme = theme,
                            setTheme = setTheme,
                            onBack = { view = "chat" },
                            onEditProfile = {
                                profileReturn = "settings"
                                view = "profile"
                            },
                            onDeleted = {
                                bots = bots.filter { it.id != cur.id }
                                openBot = null
                                isNewBot = false
                                finishAndClose()
                            },
                            onSignOut = onSignOut,
                            computerSpec = computerSpec,
                            onComputerSpecConfirmed = { computerSpec = it },
                        )
                    }

                    isNewBot || view == "profile" -> {
                        val target = if (isNewBot) {
                            Bot("", "", 0, "#111111", "")
                        } else {
                            openBot ?: Bot("", "", 0, "#111111", "")
                        }
                        BotProfile(
                            preview = preview,
                            start = target,
                            isNew = isNewBot || target.id.isEmpty(),
                            onBack = {
                                if (isNewBot || openBot == null) finishAndClose() else view = profileReturn
                            },
                            onSaved = { saved ->
                                // No local welcome copy: the server starts
                                // the assistant's first message live at
                                // creation and it streams in as a task.
                                bots = listOf(saved) + bots.filter { it.id != saved.id }
                                openBot = saved
                                val wasNew = isNewBot
                                isNewBot = false
                                view = if (!wasNew && profileReturn == "settings") "settings" else "chat"
                            },
                            onLive = { view = "live" },
                            onDeleted = {
                                val delId = target.id
                                bots = bots.filter { it.id != delId }
                                openBot = null
                                isNewBot = false
                                finishAndClose()
                            },
                        )
                    }

                    openBot == null -> {
                        Column(Modifier.fillMaxSize()) {
                            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { finishAndClose() }, Modifier.floatingCircle()) {
                                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = W.ink, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.weight(1f))
                                if (!wide) {
                                    IconButton(onClick = { showWorkspaceNav = true }, Modifier.floatingCircle()) {
                                        Icon(LuLayoutGrid, b("القائمة", "Workspace"), tint = W.ink, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                            BotEmptyView(Modifier.weight(1f).fillMaxWidth())
                        }
                    }

                    else -> {
                        val cur = openBot!!
                        BotChat(
                            preview = preview,
                            bot = cur,
                            showNavButton = !wide,
                            onOpenNav = { showWorkspaceNav = true },
                            onBack = { finishAndClose() },
                            onStartPrimaryChat = {
                                ComposerFocus.request()
                                finishAndClose()
                            },
                            onNewBot = {
                                isNewBot = true
                                openBot = null
                                view = "profile"
                            },
                            onPinned = { updated ->
                                bots = bots.map { if (it.id == updated.id) updated else it }
                                openBot = updated
                            },
                            // D6: spaceship tap / ⋮ settings open the unified
                            // assistant settings; the profile editor lives inside it.
                            onOpenSettings = { view = "settings" },
                        )
                    }
                }
            }
        }

        // Mobile workspace switcher sheet (channels + bots + desk pages)
        if (showWorkspaceNav && !wide) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable { showWorkspaceNav = false },
            ) {
                Surface(
                    color = W.canvas,
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 280.dp)
                        .fillMaxWidth(0.82f)
                        .clickable(enabled = false) {},
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                    ) {
                        BotsSidebarContent(
                            bots = bots,
                            channels = channels,
                            openBotId = openBot?.id,
                            activeView = view,
                            activeChannelId = channelId,
                            showArchived = showArchived,
                            err = loadErr,
                            onToggleArchived = { showArchived = !showArchived },
                            onNewBot = { showWorkspaceNav = false; isNewBot = true; openBot = null; view = "profile" },
                            onOpenBot = { bt -> showWorkspaceNav = false; isNewBot = false; openBot = bt; view = "chat" },
                            onNewChannel = { showWorkspaceNav = false; isNewBot = false; view = "channel-new" },
                            onOpenChannel = { ch -> showWorkspaceNav = false; isNewBot = false; channelId = ch.id; view = "channel" },
                            onSelectDesk = { v -> showWorkspaceNav = false; isNewBot = false; view = v },
                        )
                    }
                }
            }
        }
    }
}

// ── G10-006: Exact Empty bot state ───────────────────────────────────────────

@Composable
internal fun BotEmptyView(
    modifier: Modifier = Modifier,
    avatar: Int = 0,
    color: String = "#111111",
    spec: String = "",
) {
    Box(modifier.padding(horizontal = 32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BotMark(avatar, color, 72.dp, spec = spec)
            Spacer(Modifier.height(20.dp))
            Text(
                text = b("له وجه، ودور، ومجلد لينكس يشتغل عليه.", "A face, a role, and a Linux folder to work in."),
                color = W.muted,
                fontSize = 14.sp,
                lineHeight = 28.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 280.dp),
            )
        }
    }
}

@Composable
fun LiveBadge() = Row(
    Modifier
        .padding(end = 8.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(Color(0x332E9E5B))
        .padding(horizontal = 8.dp, vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF2E9E5B)))
    Spacer(Modifier.width(5.dp))
    Text(b("مباشر", "Live"), color = Color(0xFF2E9E5B), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
}

// ── Assistant empty state: face + name only (no suggestion messages) ─────

@Composable
internal fun BotChatEmptyState(
    bot: Bot,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BotMark(bot.avatar, bot.color, 64.dp, spec = bot.avatarSpec)
        Spacer(Modifier.height(12.dp))
        Text(
            text = bot.name.ifBlank { b("مساعد", "Assistant") },
            color = W.ink,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        if (bot.role.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = bot.role,
                color = W.muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 384.dp),
            )
        }
    }
}

// ── G10-006 & G10-015 & G10-019 & G10-020: BotChat ────────────────

private data class BotComposerAttachment(
    val id: String,
    val name: String,
    val serverPath: String,
    val imageDataUrl: String? = null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BotChat(
    preview: Boolean,
    bot: Bot,
    showNavButton: Boolean,
    onOpenNav: () -> Unit,
    onBack: () -> Unit,
    onStartPrimaryChat: () -> Unit,
    onNewBot: () -> Unit,
    onPinned: (Bot) -> Unit,
    onOpenSettings: () -> Unit = onBack,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val chatLifecycle = LocalLifecycleOwner.current.lifecycle

    var input by remember { mutableStateOf("") }
    val dictation = rememberNajeDictation(input) { input = it }
    var attachedItems by remember(bot.id) { mutableStateOf<List<BotComposerAttachment>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var more by remember { mutableStateOf(false) }
    var searchOn by remember { mutableStateOf(false) }
    var renameOn by remember { mutableStateOf(false) }
    var renameText by remember(bot.id) { mutableStateOf(bot.name) }
    var summaryTask by remember { mutableStateOf<BotTask?>(null) }
    var cardConnectorsOpen by remember { mutableStateOf(false) }
    var cardWorkspaceServices by remember { mutableStateOf<Set<String>?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var tasks by remember(bot.id) {
        mutableStateOf(
            when {
                preview -> if (bot.tasks.isNotEmpty()) bot.tasks else previewBotTasks()
                else -> bot.tasks
            },
        )
    }


    val addUri: (Uri?) -> Unit = addUri@{ uri ->
        if (uri == null) return@addUri
        if (attachedItems.size >= 4) {
            err = b("الحد الأقصى 4 مرفقات.", "Maximum 4 attachments.")
            return@addUri
        }
        scope.launch {
            runCatching {
                val fileName = ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                } ?: "file"
                val mime = ctx.contentResolver.getType(uri).orEmpty()
                val bytes = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
                    ?: error(b("ما قدرنا نقرأ الملف.", "Could not read the file."))
                if (bytes.size > 1_500_000) error(b("الملف أكبر من ١٫٥ ميغا.", "The file is over 1.5 MB."))
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val path = if (preview) "/home/bot/$fileName" else Bots.computerUpload(fileName, b64)
                val imgUrl = if (mime.startsWith("image/", ignoreCase = true)) "data:$mime;base64,$b64" else null
                attachedItems = (attachedItems + BotComposerAttachment(
                    id = "bot-att-${System.currentTimeMillis()}-${attachedItems.size}",
                    name = fileName,
                    serverPath = path,
                    imageDataUrl = imgUrl,
                )).take(4)
                err = null
            }.onFailure { err = it.message }
        }
    }
    val attachFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), addUri)
    // OWNER-EDITS-1206 #41: the album button opens the gallery (Photo Picker), not the file manager.
    val pickGallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), addUri)
    var camUri by remember { mutableStateOf<Uri?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) addUri(camUri) }

    if (!preview && bot.id.isNotEmpty()) {
        LaunchedEffect(bot.id) {
            chatLifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                var fails = 0
                while (isActive) {
                    val result = runCatching { Bots.botTasks(bot.id) }
                    result.onSuccess { server ->
                        fails = 0
                        val merged = mergeBotTasks(server, tasks)
                        if (!botTasksUnchanged(merged, tasks)) tasks = merged
                    }.onFailure { fails++ }
                    delay(botTaskPollDelayMs(hasActiveBotTask(tasks), fails))
                }
            }
        }
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2000)
            toast = null
        }
    }

    val running = tasks.any { it.status == "running" || it.status == "needs_permission" }

    val thread = remember(tasks, query) {
        val filtered = if (query.isBlank()) {
            tasks
        } else {
            val q = query.trim()
            tasks.filter { "${it.goal}\n${it.note}\n${it.summary}".contains(q, ignoreCase = true) }
        }
        filtered.reversed()
    }

    fun send(rawGoal: String) {
        val text = rawGoal.trim()
        if (text.isEmpty()) return
        if (studioLocked("bot")) {
            PayGate.show = true
            return
        }
        val localId = "local_${System.currentTimeMillis()}"
        tasks = listOf(BotTask(localId, text, "running", createdAt = System.currentTimeMillis())) + tasks
        input = ""
        err = null
        if (preview) return
        scope.launch {
            runCatching {
                Bots.run(bot.id, text)
                Bots.botTasks(bot.id)
            }.onSuccess { server ->
                tasks = mergeBotTasks(server, tasks.filter { it.id != localId })
            }.onFailure { e ->
                tasks = tasks.filter { it.id != localId }
                when {
                    (e as? ApiError)?.code == 402 -> PayGate.show = true
                    e.message.orEmpty().contains("bots_offline", true) || (e as? ApiError)?.code == 503 -> {
                        Caps.markBotsOffline()
                        err = b("الكمبيوتر مش متاح هلأ.", "Computer isn’t available yet.")
                    }
                    e.message == "bots_admin_only" -> err = b("للأدمن بس.", "Admins only.")
                    else -> err = e.message
                }
            }
        }
    }

    // D7 tapbacks: optimistic toggle, server sync, rollback on failure.
    // A missing B4 route (404/405/501) disables picking silently for the
    // session; preview stays local-only like the other preview actions.
    val reactionsEnabled = AssistantReactionsAvailability.available
    fun toggleReaction(task: BotTask, target: ReactionTarget, emoji: String) {
        if (task.id.startsWith("local_")) return
        val current = if (target == ReactionTarget.USER) task.userReactions else task.assistantReactions
        val toggle = optimisticToggle(current, emoji)
        fun apply(reactions: List<MessageReaction>, onlyIfOptimistic: Boolean = false) {
            tasks = tasks.map { x ->
                if (x.id != task.id) {
                    x
                } else {
                    val now = if (target == ReactionTarget.USER) x.userReactions else x.assistantReactions
                    val next = if (onlyIfOptimistic) rollbackToggle(now, toggle) else reactions
                    if (target == ReactionTarget.USER) x.copy(userReactions = next)
                    else x.copy(assistantReactions = next)
                }
            }
        }
        apply(toggle.optimistic)
        if (preview) return
        if (!AssistantReactionsAvailability.available) {
            apply(toggle.previous)
            return
        }
        scope.launch {
            when (val result = BotApi.toggleTaskReaction(bot.id, task.id, target, emoji)) {
                is BotApiResult.Success -> result.data?.let { apply(it) }
                is BotApiResult.ComingSoon -> {
                    // Route not mounted yet: undo quietly, stop offering it.
                    apply(toggle.previous, onlyIfOptimistic = true)
                    // 404/405/501 (route missing) or an explicit disabled
                    // payload: either way stop offering a picker that
                    // cannot save, silently, for this session.
                    AssistantReactionsAvailability.markUnavailable()
                }
                is BotApiResult.Error -> {
                    apply(toggle.previous, onlyIfOptimistic = true)
                    err = b("ما قدرنا نحفظ التفاعل.", "Couldn’t save the reaction.")
                }
            }
        }
    }

    // D9 result-card actions: wired to the real endpoints that exist today
    // (open/copy, BotApi approvals + subagent cancel, build publish/domain
    // verify). Anything the server cannot confirm yet degrades to honest
    // guidance in `err`/`toast` — never a faked success.
    fun handleCardAction(task: BotTask, action: AssistantCardAction) {
        when (action) {
            is AssistantCardAction.OpenUrl -> {
                if (action.url.startsWith("https://")) {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(action.url))) }
                        .onFailure { err = b("ما قدرنا نفتح الرابط.", "Couldn’t open the link.") }
                }
            }
            is AssistantCardAction.CopyText -> {
                copyToClipboard(ctx, bot.name, action.text)
                toast = b("اننسخ", "Copied")
            }
            is AssistantCardAction.PublishChoice -> {
                val card = action.card
                when {
                    action.optionId == "custom" -> {
                        err = b(
                            "النطاق الخاص بينربط من إعدادات النشر: اختار «النطاق المخصص» وضيف سجلات DNS.",
                            "Connect your own domain from publish settings: choose “Custom domain” and add the DNS records.",
                        )
                    }
                    preview -> toast = b("معاينة بس — ما اننشر إشي.", "Preview only — nothing was published.")
                    card.projectId.isBlank() || card.slug.isBlank() -> {
                        err = b(
                            "هالبطاقة ما فيها مشروع مرتبط عشان ننشره من هون. انشر من شاشة النشر.",
                            "This card has no linked project to publish from here. Publish from the publish screen.",
                        )
                    }
                    else -> scope.launch {
                        // Existing publish endpoint; `domain` is forwarded for
                        // the dual-domain server work (not yet confirmed in
                        // the web mirror) — success is only what the server
                        // returns, and the toast names the returned URL.
                        runCatching {
                            Backend.call(
                                "/v1/build/projects/${card.projectId}/publish",
                                JSONObject().put("slug", card.slug).put("domain", action.optionId),
                            )
                        }.onSuccess { res ->
                            val publishedUrl = res.optJSONObject("published")?.optString("url")
                                ?.takeIf { it.isNotBlank() }
                                ?: res.optString("url").takeIf { it.isNotBlank() }
                            toast = if (publishedUrl != null) {
                                b("اننشر: $publishedUrl", "Published: $publishedUrl")
                            } else {
                                b("اننشر التطبيق.", "App published.")
                            }
                            runCatching { Bots.botTasks(bot.id) }
                                .onSuccess { server -> tasks = mergeBotTasks(server, tasks) }
                        }.onFailure { err = it.message }
                    }
                }
            }
            is AssistantCardAction.SubmitSecret -> {
                val card = action.card
                val values = action.values
                val otp = values["otp"].orEmpty().trim()
                when {
                    preview -> toast = b("معاينة بس — ما انحفظ إشي.", "Preview only — nothing was saved.")
                    otp.isNotEmpty() && values.size == 1 -> scope.launch {
                        // One-time code: goes to the running task only, never to the vault.
                        runCatching {
                            Backend.call(
                                "/api/bot/secret/otp",
                                JSONObject().put("botId", bot.id).put("taskId", task.id).put("code", otp),
                            )
                        }.onSuccess {
                            toast = b("وصل الكود.", "Code received.")
                            runCatching { Bots.botTasks(bot.id) }
                                .onSuccess { server -> tasks = mergeBotTasks(server, tasks) }
                        }.onFailure { err = it.message }
                    }
                    else -> scope.launch {
                        val username = values["username"].orEmpty()
                        val secret = values["password"].orEmpty().ifBlank { values["apikey"].orEmpty() }
                        val address = values["address"].orEmpty()
                        val city = values["city"].orEmpty()
                        val country = values["country"].orEmpty()
                        val body = if (address.isNotBlank() && secret.isBlank()) {
                            // The vault needs the whole address: line1 + city + country.
                            JSONObject()
                                .put("kind", "address")
                                .put("label", card.title.ifBlank { b("عنوان", "Address") })
                                .put("line1", address)
                                .put("city", city)
                                .put("country", country)
                        } else {
                            JSONObject()
                                .put("kind", "login")
                                .put("label", card.title.ifBlank { card.site.ifBlank { b("دخول", "Login") } })
                                .put("site", card.site)
                                .put("username", username)
                                .put("password", secret)
                        }
                        runCatching { Backend.call("/api/bot/vault/items", body) }
                            .onSuccess { toast = b("انحفظت في الخزنة بأمان.", "Saved in the vault securely.") }
                            .onFailure { err = it.message }
                    }
                }
            }
            is AssistantCardAction.VerifyDomain -> {
                val card = action.card
                when {
                    preview -> toast = b("معاينة بس — ما تحقّقنا من إشي.", "Preview only — nothing was verified.")
                    card.projectId.isBlank() -> {
                        err = b(
                            "هالبطاقة ما فيها مشروع مرتبط عشان نتحقق من النطاق من هون. تحقّق من إعدادات النشر.",
                            "This card has no linked project to verify the domain from here. Verify from publish settings.",
                        )
                    }
                    else -> scope.launch {
                        runCatching {
                            Backend.call("/v1/build/projects/${card.projectId}/domain/verify", JSONObject())
                        }.onSuccess { res ->
                            toast = if (res.optBoolean("verified", false)) {
                                b("النطاق موثّق وجاهز.", "Domain verified and ready.")
                            } else {
                                b(
                                    "لسا السجلات ما ظهرت كلها. تأكد منها وحاول بعد شوية.",
                                    "The records are not all visible yet. Check them and try again in a bit.",
                                )
                            }
                            runCatching { Bots.botTasks(bot.id) }
                                .onSuccess { server -> tasks = mergeBotTasks(server, tasks) }
                        }.onFailure { err = it.message }
                    }
                }
            }
            is AssistantCardAction.ApprovalDecision -> {
                val card = action.card
                when {
                    preview -> toast = b("معاينة بس — ما تسجّل قرار.", "Preview only — no decision was recorded.")
                    card.approvalId.isNotBlank() -> scope.launch {
                        val decision = if (action.approve) BotApprovalDecision.APPROVE else BotApprovalDecision.DENY
                        when (val res = BotApi.decideApproval(card.approvalId, decision)) {
                            is BotApiResult.Success -> {
                                toast = if (action.approve) {
                                    b("تمت الموافقة.", "Approved.")
                                } else {
                                    b("تم الرفض.", "Declined.")
                                }
                                runCatching { Bots.botTasks(bot.id) }
                                    .onSuccess { server -> tasks = mergeBotTasks(server, tasks) }
                            }
                            is BotApiResult.ComingSoon -> {
                                err = Loc.pick(res.messageAr, res.messageEn)
                            }
                            is BotApiResult.Error -> err = res.error.message()
                        }
                    }
                    task.status == "needs_permission" && task.permission != null -> {
                        // No approval id: this is the task's own permission
                        // gate, decided through the existing task route.
                        scope.launch {
                            runCatching {
                                Bots.decide(bot.id, task.id, if (action.approve) "allow" else "deny")
                            }.onFailure { err = it.message }
                        }
                    }
                    else -> {
                        err = b(
                            "هالبطاقة ما فيها طلب موافقة قابل للتنفيذ من هون.",
                            "This card has no actionable approval request here.",
                        )
                    }
                }
            }
            is AssistantCardAction.AnswerQuestion -> {
                // Real reply through the same send path as typing it.
                send(action.text)
            }
            is AssistantCardAction.OpenConnectors -> {
                // Workspace card: straight into the pick-what-you-need sheet
                // with the requested service pre-checked. Anything else keeps
                // the full connectors list.
                if (action.card.isWorkspaceConnectorCard) {
                    cardWorkspaceServices = action.card.requestedWorkspaceServices.toSet()
                } else {
                    cardConnectorsOpen = true
                }
            }
            is AssistantCardAction.CancelWorker -> {
                if (preview) {
                    toast = b("معاينة بس — ما توقّف إشي.", "Preview only — nothing was stopped.")
                } else {
                    scope.launch {
                        when (val res = BotApi.cancelSubagent(action.worker.id)) {
                            is BotApiResult.Success -> {
                                // Only claim success when the server confirms.
                                if (res.data.cancelled) {
                                    toast = b("تم إيقاف المساعد الفرعي.", "Sub-assistant stopped.")
                                } else {
                                    err = b(
                                        "لسا المساعد الفرعي شغّال؛ الإيقاف ما تأكد.",
                                        "The sub-assistant is still running; the stop was not confirmed.",
                                    )
                                }
                                runCatching { Bots.botTasks(bot.id) }
                                    .onSuccess { server -> tasks = mergeBotTasks(server, tasks) }
                            }
                            is BotApiResult.ComingSoon -> {
                                err = Loc.pick(res.messageAr, res.messageEn)
                            }
                            is BotApiResult.Error -> err = res.error.message()
                        }
                    }
                }
            }
        }
    }

    fun copyLatestNote() {
        val text = tasks.firstNotNullOfOrNull { t ->
            if (t.status == "completed") humanNote(t.note.ifBlank { t.summary }).takeIf { it.isNotBlank() } else null
        } ?: return
        copyToClipboard(ctx, bot.name, text)
        toast = b("اننسخ آخر رد", "Copied latest reply")
    }

    val openDrawer = LocalOpenDrawer.current
    // GLB robot: shared stage between the header dock robot and the flight overlay.
    val robotStage = remember { AssistantRobotStage() }
    var lastComposerEditMs by remember { mutableLongStateOf(0L) }
    var robotNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(input) {
        lastComposerEditMs = if (input.isBlank()) 0L else System.currentTimeMillis()
        robotNowMs = System.currentTimeMillis()
    }
    LaunchedEffect(input.isBlank()) {
        // Heartbeat only while text is present, to flip typing → paused ~800 ms after the last key.
        while (input.isNotBlank()) {
            delay(150L)
            robotNowMs = System.currentTimeMillis()
        }
    }
    val robotTypingState = resolveRobotTypingState(input, lastComposerEditMs, robotNowMs)
    CompositionLocalProvider(LocalAssistantRobotStage provides robotStage) {
    Box(
        Modifier.fillMaxSize().background(W.canvas)
            .onGloballyPositioned { robotStage.overlayBounds = it.boundsInWindow() },
    ) {
    Column(Modifier.fillMaxSize()) {
        // D5 flat top bar: drawer at RTL start (app drawer via
        // LocalOpenDrawer, workspace nav as fallback), spaceship centre
        // (tap = settings), new chat + menu at RTL end. Typing peeks.
        if (renameOn) {
            AlertDialog(
                onDismissRequest = { renameOn = false },
                containerColor = W.elevated,
                title = { Text(b("إعادة التسمية", "Rename"), color = W.ink) },
                text = {
                    BotUnderlineInput(
                        value = renameText,
                        onValueChange = { renameText = capAssistantNameInput(it) },
                        placeholder = b("اسم المساعد", "Assistant name"),
                        fontSize = 15.sp,
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = isValidAssistantName(renameText),
                        onClick = {
                            val newName = normalizeAssistantName(renameText)
                            renameOn = false
                            if (preview) {
                                onPinned(bot.copy(name = newName))
                            } else {
                                scope.launch {
                                    runCatching { Bots.update(bot.id, JSONObject().put("name", newName)) }
                                        .onSuccess { onPinned(bot.copy(name = newName)) }
                                        .onFailure { err = it.message }
                                }
                            }
                        },
                    ) { Text(b("حفظ", "Save"), color = W.ink) }
                },
                dismissButton = {
                    TextButton(onClick = { renameOn = false }) {
                        Text(b("إلغاء", "Cancel"), color = W.muted)
                    }
                },
            )
        }

        // In-chat search bar
        if (searchOn) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                BotUnderlineInput(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = b("بحث في الحديث", "Search this chat"),
                    fontSize = 14.sp,
                )
            }
        }

        // Thread + transparent-area floating composer
        val activeBubbleBar = remember { mutableStateOf<Any?>(null) }
        val dock = rememberComposerDock(); val dockH = dock.inset()
        PushThread(listState, dock)
        // Pinned-to-bottom follow; a newly sent task re-pins. Polling updates
        // to the running note no longer restart an animation on every change.
        FollowChatStream(listState, forceKey = bot.id to tasks.firstOrNull()?.id)
        CompositionLocalProvider(LocalActiveBubbleBar provides activeBubbleBar) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (tasks.isEmpty()) {
                Column(Modifier.fillMaxSize()) {
                    BotChatEmptyState(
                        bot = bot,
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = dockH + 12.dp),
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { if (activeBubbleBar.value != null) activeBubbleBar.value = null } },
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 88.dp, bottom = dockH + 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(thread, key = { it.id }) { t ->
                        BotTaskTurn(
                            bot = bot,
                            task = t,
                            isLatest = t.id == tasks.firstOrNull()?.id,
                            onOpenSteps = { summaryTask = t },
                            onSendClarification = ::send,
                            onDecide = { decision, done ->
                                if (preview) {
                                    tasks = tasks.map { x ->
                                        if (x.id == t.id) {
                                            x.copy(status = if (decision == "deny") "cancelled" else "running", permission = null)
                                        } else x
                                    }
                                    done()
                                } else {
                                    scope.launch {
                                        try {
                                            runCatching { Bots.decide(bot.id, t.id, decision) }
                                                .onFailure { err = it.message }
                                            runCatching { Bots.botTasks(bot.id) }
                                                .onSuccess { server -> tasks = mergeBotTasks(server, tasks) }
                                        } finally {
                                            // Never leave the card locked: a failed or
                                            // timed-out decision must be tappable again.
                                            done()
                                        }
                                    }
                                }
                            },
                            onCancel = {
                                if (preview) {
                                    tasks = tasks.map { if (it.id == t.id) it.copy(status = "cancelled") else it }
                                } else {
                                    scope.launch { runCatching { Bots.cancel(bot.id, t.id) }.onFailure { err = it.message } }
                                }
                            },
                            reactionsEnabled = reactionsEnabled && !t.id.startsWith("local_"),
                            onToggleReaction = { target, emoji -> toggleReaction(t, target, emoji) },
                            onCardAction = { action -> handleCardAction(t, action) },
                            onRetry = { send(t.goal) },
                            onEdit = { input = t.goal },
                            onSaveSkill = {
                                val instructions = humanNote(t.note.ifBlank { t.summary })
                                if (instructions.isNotBlank() && !preview) {
                                    scope.launch {
                                        runCatching { Bots.saveSkill(t.goal.take(40), instructions) }
                                            .onSuccess { toast = b("انحفظت كمهارة", "Saved as skill") }
                                            .onFailure { err = it.message }
                                    }
                                } else if (preview) {
                                    toast = b("انحفظت كمهارة", "Saved as skill")
                                }
                            },
                        )
                    }
                }
            }

                // Floating header overlay: chat scrolls underneath the floating controls.
                BotChatHeader(
                    bot = bot,
                    running = running,
                    typing = input.isNotBlank(),
                    typingState = robotTypingState,
                    onBack = onBack,
                    onNewChat = onStartPrimaryChat,
                    onSearch = { searchOn = true },
                    onOpenDrawer = openDrawer ?: onOpenNav,
                    onOpenSettings = onOpenSettings,
                    onRename = { renameText = bot.name; renameOn = true },
                    activity = resolveAssistantActivityPill(tasks),
                )
            // Floating scroll-down button when the thread is not at the end.
            if (tasks.isNotEmpty() && listState.canScrollForward) {
                Box(
                    Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = dockH + 84.dp)
                        .size(38.dp).clip(CircleShape).background(W.groupedCard)
                        .border(1.dp, W.line.copy(alpha = .6f), CircleShape)
                        .clickable {
                            scope.launch { listState.animateScrollToBottom() }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuChevronDown, b("النزول للآخر", "Scroll to latest"), Modifier.size(18.dp), tint = W.ink)
                }
            }
            // Transparent area around composer per OWNER RULE; Send+Mic LEFT, "+" attach RIGHT
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .asDock(dock)
                    .background(Color.Transparent)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                toast?.let {
                    Text(it, color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                err?.let {
                    Text(it, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                AssistantComposer(
                    modifier = Modifier.onGloballyPositioned { robotStage.composerBounds = it.boundsInWindow() },
                    value = input,
                    onValueChange = { if (dictation.active || dictation.interimText.isNotBlank()) dictation.cancel(); input = it },
                    placeholder = assistantComposerPlaceholder(bot.name),
                    attachments = attachedItems.map { att ->
                        if (att.imageDataUrl != null) {
                            ComposerAttachmentItem.Image(id = att.id, src = att.imageDataUrl, title = att.name)
                        } else {
                            ComposerAttachmentItem.File(id = att.id, name = att.name)
                        }
                    },
                    onRemoveAttachment = { idx ->
                        attachedItems = attachedItems.filterIndexed { i, _ -> i != idx }
                    },
                    onSend = {
                        Haptic.confirm(view)
                        if (dictation.active) input = dictation.commitAndStop()
                        val attLines = attachedItems.map { a ->
                            b("الملف على الكمبيوتر: ${a.serverPath}", "File on the computer: ${a.serverPath}")
                        }
                        val combined = (listOfNotNull(input.trim().takeIf { it.isNotEmpty() }) + attLines).joinToString("\n")
                        attachedItems = emptyList()
                        send(combined)
                    },
                    onMic = { dictation.toggle() },
                    micActive = dictation.active,
                    onFiles = { attachFile.launch("*/*") },
                    onGallery = { pickGallery.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onCamera = {
                        runCatching {
                            val f = File(File(ctx.cacheDir, "cam").apply { mkdirs() }, "bot-${System.currentTimeMillis()}.jpg")
                            val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                            camUri = u
                            takePhoto.launch(u)
                        }.onFailure { err = it.message }
                    },
                )
            }
        }
        }
    }
    // One WebView only in the assistant interface: the header robot.
    // (The flight overlay was a second full 3D scene and is removed.)
    }
    }

    // G10-020: Exact ThinkSheet modal with stepTitle translation and pulsing live dot
    summaryTask?.let { t ->
        val latestTask = tasks.firstOrNull { it.id == t.id } ?: t
        BotTaskThinkSheet(task = latestTask, onClose = { summaryTask = null })
    }
    if (cardConnectorsOpen) BotConnectorsScreenSheet(preview) { cardConnectorsOpen = false }
    cardWorkspaceServices?.let { services ->
        BotWorkspaceConnectSheet(
            preview = preview,
            initialServices = services,
            onDismiss = { cardWorkspaceServices = null },
        )
    }
}

/**
 * Shared RTL composer following OWNER STANDING RULES:
 * - Transparent area around composer (box itself is solid/opaque light well)
 * - Send + Mic on the LEFT, "+" attach on the RIGHT (physical LTR row around RTL text)
 * - Send button is ALWAYS send (never stop)
 */
@Composable
internal fun BotRtlComposer(
    modifier: Modifier = Modifier,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSend: () -> Unit,
    onMic: () -> Unit,
    micActive: Boolean = false,
    onAttach: (() -> Unit)? = null,
    onCamera: (() -> Unit)? = null,
    onGallery: (() -> Unit)? = null,
    replyLabel: String? = null,
    onClearReply: (() -> Unit)? = null,
    attachments: List<ComposerAttachmentItem> = emptyList(),
    onRemoveAttachment: (Int) -> Unit = {},
) {
    val ready = value.isNotBlank() || attachments.isNotEmpty()
    val inputScroll = rememberScrollState()
    LaunchedEffect(value.length, value.count { it == '\n' }) {
        if (value.contains('\n')) {
            kotlinx.coroutines.yield()
            inputScroll.scrollTo(inputScroll.maxValue)
        }
    }
    Column(
        modifier
            .fillMaxWidth()
            .najeComposerGlass(radius = 24.dp),
    ) {
        // G10-058: Removable attachment chips tray above textarea (max 4)
        NajeComposerAttachmentTray(
            items = attachments,
            onRemove = onRemoveAttachment,
            removeLabel = b("إزالة", "Remove"),
        )

        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
            if (!replyLabel.isNullOrBlank()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(replyLabel, color = W.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (onClearReply != null) {
                        Text(b("إلغاء", "Cancel"), color = W.ink, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onClearReply))
                    }
                }
            }

            // Physical LTR row so Send + Mic are ALWAYS on the LEFT and "+" is ALWAYS on the RIGHT
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    // LEFT: Send button (always send, never stop) + Mic
                    Box(
                        Modifier
                            .size(36.dp)
                            .pressScale(.92f)
                            .clip(CircleShape)
                            .background(NajeAccent.color)
                            .clickable(onClick = if (ready) onSend else onMic),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (ready) Icon(LuArrowUpBold, b("إرسال", "Send"), tint = NajeAccent.onColor, modifier = Modifier.size(16.dp)) else Icon(Icons.Outlined.GraphicEq, b("صوت", "Voice"), tint = NajeAccent.onColor, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(if (micActive) Color(0xFFEF4444) else Color.Transparent).clickable(onClick = onMic),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuMic, b("صوت", "Voice"), tint = if (micActive) Color.White else W.icon, modifier = Modifier.size(18.dp))
                    }

                    // CENTER: Text input in natural locale direction
                    Box(Modifier.weight(1f).heightIn(min = 36.dp, max = 140.dp).verticalScroll(inputScroll).padding(horizontal = 8.dp, vertical = 6.dp)) {
                        CompositionLocalProvider(LocalLayoutDirection provides Lang.layoutDirection) {
                            BasicTextField(
                                value = value,
                                onValueChange = onValueChange,
                                textStyle = TextStyle(color = W.ink, fontSize = 15.sp, lineHeight = 22.sp, fontFamily = FontFamily.Default),
                                cursorBrush = SolidColor(W.ink),
                                maxLines = Int.MAX_VALUE,
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    Box(Modifier.fillMaxWidth()) {
                                        if (value.isEmpty()) {
                                            Text(placeholder, color = W.muted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        inner()
                                    }
                                },
                            )
                        }
                    }

                    // RIGHT: "+" attach file button
                    if (onAttach != null) {
                        var plus by remember { mutableStateOf(false) }
                        Box {
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).clickable { plus = !plus },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (plus) Icon(Icons.Outlined.Close, b("إغلاق", "Close"), tint = W.icon, modifier = Modifier.size(20.dp)) else Icon(LuPlus, b("إرفاق", "Attach"), tint = W.icon, modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(expanded = plus, onDismissRequest = { plus = false }, modifier = Modifier.background(Color.White, RoundedCornerShape(24.dp)).widthIn(min = 220.dp)) {
                                DropdownMenuItem(text = { Text(b("كاميرا", "Camera"), color = W.ink, fontSize = 16.sp) }, trailingIcon = { Icon(Icons.Outlined.CameraAlt, null, tint = W.ink) }, onClick = { plus = false; onCamera?.invoke() }, modifier = Modifier.height(52.dp))
                                DropdownMenuItem(text = { Text(b("معرض الصور", "Photos"), color = W.ink, fontSize = 16.sp) }, trailingIcon = { Icon(Icons.Outlined.PhotoLibrary, null, tint = W.ink) }, onClick = { plus = false; onGallery?.invoke() }, modifier = Modifier.height(52.dp))
                                DropdownMenuItem(text = { Text(b("الملفات", "Files"), color = W.ink, fontSize = 16.sp) }, trailingIcon = { Icon(Icons.Outlined.Description, null, tint = W.ink) }, onClick = { plus = false; onAttach() }, modifier = Modifier.height(52.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}


/**
 * مؤشر كتابة المساعد: أيقونة التفكير الجديدة حسب الثيم، زي ما هي على الواجهة
 * بلا فقاعة ولا بطاقة (كانت قبلًا فقاعة ثلاث نقاط متموجة).
 */
@Composable
private fun AssistantTypingBubble() {
    Row(Modifier.fillMaxWidth()) {
        NajeLoader(
            modifier = Modifier
                .size(38.dp)
                .semantics { contentDescription = b("يكتب الآن", "Typing now") },
        )
    }
}

// ── G10-019 / G10-023: BotTaskTurn ──────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BotTaskTurn(
    bot: Bot,
    task: BotTask,
    isLatest: Boolean,
    onOpenSteps: () -> Unit,
    onSendClarification: (String) -> Unit,
    onDecide: (String, () -> Unit) -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onSaveSkill: () -> Unit,
    reactionsEnabled: Boolean = false,
    onToggleReaction: (ReactionTarget, String) -> Unit = { _, _ -> },
    onCardAction: (AssistantCardAction) -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var copiedReply by remember(task.id) { mutableStateOf(false) }
    var pickerUser by remember(task.id) { mutableStateOf(false) }
    var pickerAssistant by remember(task.id) { mutableStateOf(false) }
    var showShot by remember(task.id) { mutableStateOf(false) }
    // Permission decision in flight: buttons lock + loader shows immediately,
    // so Allow never looks frozen while the approved tool executes.
    var deciding by remember(task.id, task.permission?.intent, task.permission?.toolName) { mutableStateOf(false) }
    val shotBitmap = remember(task.shot) {
        if (task.shot.isNotBlank() && !isBlankShot(task.shot)) decodeBase64Bitmap(task.shot) else null
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // User bubble — light grey per OWNER RULE, matching py-3 px-5 text-[15px] leading-7
        // 230 (owner): the user's own actions (copy / edit / stop / retry) stay hidden under the user bubble and show on tap —
        // same tap-to-show pattern as the reply action bar; no persistent row and no live thinking line under the reply.
        var userBar by remember(task.id) { mutableStateOf(false) }
        val userStop = task.status == "running" && !task.id.startsWith("local_")
        val userRetry = (task.status == "failed" || task.status == "cancelled") && task.goal.isNotBlank()
        val clipU = androidx.compose.ui.platform.LocalClipboardManager.current
        // Assistant-only tasks (the live welcome, proactive notes) have an
        // empty goal: no user bubble at all, not an empty black pill.
        if (task.goal.isNotBlank()) Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            Box(
                Modifier
                    .widthIn(max = 312.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (IsDark) Color(0xFFF4F4F5) else Color(0xFF09090B))
                    .combinedClickable(
                        onClick = { userBar = !userBar },
                        onLongClick = { if (reactionsEnabled) pickerUser = !pickerUser },
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(task.goal, color = if (IsDark) Color(0xFF09090B) else Color.White, fontSize = 15.sp, lineHeight = 28.sp)
            }
            if (task.userReactions.isNotEmpty()) {
                ReactionPills(
                    reactions = task.userReactions,
                    enabled = reactionsEnabled,
                    onToggle = { onToggleReaction(ReactionTarget.USER, it) },
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (pickerUser && reactionsEnabled) {
                ReactionPickerRow(
                    reactions = task.userReactions,
                    onPick = { pickerUser = false; onToggleReaction(ReactionTarget.USER, it) },
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            androidx.compose.animation.AnimatedVisibility(userBar || PreviewFlags.sub == "bot-user-bar") {
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    @Composable fun act(ic: androidx.compose.ui.graphics.vector.ImageVector, l: String, go: () -> Unit) =
                        Box(
                            Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(if (IsDark) Color(0xFF2F2F2F) else Color(0xFFF4F4F5))
                                .border(1.dp, if (IsDark) Color(0xFF3A3A3A) else Color(0xFFE4E4E7), RoundedCornerShape(10.dp))
                                .clickable { go(); userBar = false }.semantics { contentDescription = l },
                            contentAlignment = Alignment.Center,
                        ) { Icon(ic, l, Modifier.size(16.dp), tint = W.ink) }
                    if (reactionsEnabled) act(LuThumbsUp, b("تفاعل", "React")) { pickerUser = !pickerUser }
                    if (userStop) act(LuSquare, b("إيقاف", "Stop"), onCancel)
                    if (userRetry) act(Icons.Outlined.Refresh, b("إعادة", "Retry"), onRetry)
                    if (isLatest && !userStop) act(LuPencil, b("تعديل", "Edit"), onEdit)
                    act(LuCopy, b("نسخ", "Copy")) {
                        clipU.setText(androidx.compose.ui.text.AnnotatedString(task.goal))
                        android.widget.Toast.makeText(ctx, b("انتسخ", "Copied"), android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        // Assistant reply: grey card only — no assistant picture beside each
        // reply. The 3D figure lives in the header with the name badge.
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (task.steps.isNotEmpty()) {
                    Row(
                        Modifier.clickable(onClick = onOpenSteps),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stepTitle(task.steps.last()),
                            color = W.muted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (task.status == "running") {
                            NajeLoader(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.5.dp,
                                color = W.muted,
                            )
                        }
                    }
                }

                val body = shownNote(task.note.ifBlank { task.summary })
                if (task.status == "running" && body.isBlank()) {
                    AssistantTypingBubble()
                }
                val activeBar = LocalActiveBubbleBar.current
                val barOpen = activeBar?.value == task.id
                val showStop = task.status == "running" && !task.id.startsWith("local_")
                // Assistant-only turns (welcome) have no user request to retry/edit.
                val showRetry = (task.status == "failed" || task.status == "cancelled") && task.goal.isNotBlank()
                val showSkill = task.status == "completed" && humanNote(task.note.ifBlank { task.summary }).isNotBlank()
                if (body.isNotBlank()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(BlackBubbleShape)
                            .background(if (IsDark) Color(0xFF2F2F2F) else Color(0xFFF4F4F5))
                            .combinedClickable(
                                onClick = {
                                    if (activeBar != null) activeBar.value = if (activeBar.value == task.id) null else task.id
                                },
                                onLongClick = { if (reactionsEnabled) pickerAssistant = !pickerAssistant },
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        CompositionLocalProvider(LocalOnDarkBubble provides false, LocalReply provides onSendClarification) {
                            RichText(rememberSmoothStreamText(body, task.status == "running", task.id))
                        }
                        if (task.status == "running") {
                            InkCaret(blinking = !LocalStill.current)
                        }
                    }
                    if (task.assistantReactions.isNotEmpty()) {
                        ReactionPills(
                            reactions = task.assistantReactions,
                            enabled = reactionsEnabled,
                            onToggle = { onToggleReaction(ReactionTarget.ASSISTANT, it) },
                        )
                    }
                    if (pickerAssistant && reactionsEnabled) {
                        ReactionPickerRow(
                            reactions = task.assistantReactions,
                            onPick = { pickerAssistant = false; onToggleReaction(ReactionTarget.ASSISTANT, it) },
                        )
                    }
                    // Action bar (229): under the bubble, outside it, shown only after a tap.
                    if (task.status != "running") {
                        val extraActions = buildList {
                            if (reactionsEnabled) add(Triple(LuThumbsUp, b("تفاعل", "React")) { pickerAssistant = !pickerAssistant })
                            if (showRetry) add(Triple(Icons.Outlined.Refresh, b("إعادة", "Retry"), onRetry))
                            if (isLatest && task.goal.isNotBlank()) add(Triple(LuPencil, b("تعديل", "Edit"), onEdit))
                            if (showSkill) add(Triple(LuSparkles, b("حفظ كمهارة", "Save as skill"), onSaveSkill))
                        }
                        BlackBubbleActionBar(
                            visible = barOpen,
                            copyText = body,
                            extraItems = extraActions,
                            cost = task.usageCharged,
                            onDismissBar = { activeBar?.value = null },
                            inside = false,
                        )
                    }
                }

                if (task.status == "running" && body.isNotBlank()) {
                    AssistantTypingBubble()
                }

                Insufficient.parse(task.insufficientJson)?.let { InsufficientCard(it) }

                // D9: assistant result cards (build/publish/studios/sub-agents).
                if (task.cards.isNotEmpty()) {
                    AssistantResultCards(cards = task.cards, onAction = onCardAction)
                }
                // Links already shown as a result card are not repeated below.
                val cardLinkUrls = task.cards.flatMap { listOf(it.url, it.alternateUrl) }
                    .filter { it.isNotEmpty() }.toSet()

                task.links.filter {
                    (it.url.startsWith("https://") || it.url.startsWith("naje://")) &&
                        it.url !in cardLinkUrls
                }.forEach { link ->
                    val pageId = if (BotFeatureFlags.pagesEnabled) extractBotPageIdFromUrl(link.url) else null
                    val artifactId = if (BotFeatureFlags.artifactsEnabled) extractBotArtifactIdFromUrl(link.url) else null
                    val isPageLink = BotFeatureFlags.pagesEnabled && (link.kind.equals("page", true) || pageId != null)
                    val isArtifactLink = BotFeatureFlags.artifactsEnabled && (link.kind.lowercase() in setOf("artifact", "html", "chart", "svg") || artifactId != null)
                    when {
                        isPageLink && pageId != null -> BotInlinePageCard(
                            title = link.title.ifBlank { b("صفحة ناجي", "Naje Page") },
                            subtitle = b("افتح الصفحة التفاعلية مع المشاركة والإلغاء", "Open interactive page with share & revoke"),
                            onOpen = { Viewer.openPage(pageId = pageId, preview = false) },
                        )
                        isArtifactLink && artifactId != null -> BotInlineArtifactCard(
                            artifact = BotArtifactDocument(
                                id = artifactId,
                                title = link.title.ifBlank { b("مخرج تفاعلي", "Interactive artifact") },
                                kind = BotArtifactKind.fromWire(link.kind),
                                sandboxUrl = link.url,
                            ),
                            onOpen = {
                                Viewer.openArtifact(
                                    artifactId = artifactId,
                                    initial = null,
                                    preview = false,
                                )
                            },
                        )
                        link.url.startsWith("https://") -> BotResultLinkView(link = link, onOpen = { url ->
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        })
                    }
                }
                if (BotFeatureFlags.pagesHubEnabled) {
                    val savedPageStep = task.steps.lastOrNull {
                        it.ok && it.action.lowercase() in setOf("save_page", "page_write", "page_edit")
                    }
                    val hasExplicitPageCard = task.links.any {
                        it.kind.equals("page", true) || extractBotPageIdFromUrl(it.url) != null
                    }
                    if (savedPageStep != null && !hasExplicitPageCard) {
                        var openLibFromChat by remember(task.id) { mutableStateOf(false) }
                        BotInlinePageCard(
                            title = sanitizeBotCopy(savedPageStep.intent).ifBlank { b("صفحة محفوظة بالمكتبة", "Saved library page") },
                            subtitle = b("اضغط لفتح الصفحة في العارض الأصلي", "Tap to open in native page viewer"),
                            onOpen = { openLibFromChat = true },
                        )
                        if (openLibFromChat) {
                            BotPagesLibrarySheet(
                                preview = false,
                                initialTab = BotPagesLibraryTab.PAGES,
                                onDismiss = { openLibFromChat = false },
                            )
                        }
                    }
                }

                // G10-023: Shot toggle + image display (max-h-56 = 224dp, object-contain, bordered elevated)
                if (shotBitmap != null) {
                    Column(Modifier.padding(top = 2.dp)) {
                        Text(
                            text = if (showShot) b("إخفاء الشاشة", "Hide the screen") else b("الشاشة", "Screen"),
                            color = W.muted,
                            fontSize = 12.sp,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier.clickable { showShot = !showShot },
                        )
                        if (showShot) {
                            Spacer(Modifier.height(8.dp))
                            Image(
                                bitmap = shotBitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 224.dp)
                                    .border(1.dp, W.line)
                                    .background(W.elevated),
                            )
                        }
                    }
                }

                // Inline permission prompt: clear question, options stacked.
                if (task.status == "needs_permission" && task.permission != null) {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 6.dp)
                            .clip(RoundedCornerShape(22.dp)).background(W.groupedCard)
                            .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(22.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            permissionQuestion(bot.name, task.permission),
                            color = W.ink, fontSize = 16.sp, lineHeight = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (task.permission.site.isNotBlank()) {
                            Text(task.permission.site, color = W.muted, fontSize = 12.sp)
                        }
                        Button(
                            enabled = !deciding,
                            onClick = { deciding = true; onDecide("allow") { deciding = false } },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(NajeAccent.color, NajeAccent.onColor),
                        ) {
                            if (deciding) {
                                NajeLoader(modifier = Modifier.size(22.dp))
                            } else {
                                Text(b("اسمح", "Allow"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        OutlinedButton(
                            enabled = !deciding,
                            onClick = { deciding = true; onDecide("always") { deciding = false } },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = CircleShape,
                            border = androidx.compose.foundation.BorderStroke(1.dp, W.line),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = W.ink),
                        ) { Text(b("دائماً", "Always"), fontSize = 14.sp) }
                        OutlinedButton(
                            enabled = !deciding,
                            onClick = { deciding = true; onDecide("deny") { deciding = false } },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = CircleShape,
                            border = androidx.compose.foundation.BorderStroke(1.dp, W.line),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = W.ink),
                        ) { Text(b("ارفض", "Deny"), fontSize = 14.sp) }
                    }
                }

                if (task.status == "failed" && task.note.isBlank() && task.summary.isBlank()) {
                    Text(b("وقفت الرسالة.", "The reply stopped."), color = W.rose, fontSize = 14.sp)
                }
        }
    }
}

@Composable
private fun BotResultLinkView(link: BotResultLink, onOpen: (String) -> Unit) {
    when (link.kind) {
        "image" -> SubcomposeAsyncImage(
            model = link.url,
            contentDescription = link.title.ifBlank { null },
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .heightIn(max = 256.dp)
                .clickable { onOpen(link.url) },
            loading = {
                Text(
                    text = b("عم تنعرض الصورة…", "Loading image…"),
                    color = W.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            },
            error = {
                Text(
                    text = b("ما انعرضت الصورة.", "The image could not be shown."),
                    color = W.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            },
            success = { state ->
                Image(
                    painter = state.painter,
                    contentDescription = link.title.ifBlank { null },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 256.dp)
                        .border(1.dp, W.line)
                        .background(W.elevated),
                )
            },
        )
        "audio" -> Row(
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(W.elevated)
                .border(1.dp, W.line, RoundedCornerShape(10.dp))
                .clickable { onOpen(link.url) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(LuVolume2, null, tint = W.ink, modifier = Modifier.size(16.dp))
            Text(
                text = link.title.ifBlank { b("تشغيل الصوت", "Play audio") },
                color = W.ink,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        else -> Text(
            text = link.title.ifBlank { link.url },
            color = W.ink,
            fontSize = 13.sp,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.padding(top = 2.dp).clickable { onOpen(link.url) },
        )
    }
}

// ── G10-020: Exact ThinkSheet modal with stepTitle + pulsing live dot ────────

@Composable
internal fun BotTaskThinkSheet(task: BotTask, onClose: () -> Unit) {
    val live = task.status == "running"
    val still = LocalStill.current || reducedMotion()
    val pulseTransition = rememberInfiniteTransition(label = "botThinkDot")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "botThinkDotAlpha",
    )

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(W.ink.copy(alpha = 0.30f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val centered = maxWidth >= 600.dp
        val maxSheetHeight = maxHeight * 0.72f
        Box(
            Modifier.fillMaxSize(),
            contentAlignment = if (centered) Alignment.Center else Alignment.BottomCenter,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 448.dp)
                    .heightIn(max = maxSheetHeight)
                    .background(W.canvas)
                    .border(1.dp, W.line)
                    .clickable(enabled = false) {}
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 32.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = b("شو عم يعمل هلأ", "What it is doing"),
                        color = W.muted,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = b("إغلاق", "Close"),
                        color = W.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable(onClick = onClose),
                    )
                }
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(thickness = 1.dp, color = W.line)
                task.steps.forEachIndexed { idx, step ->
                    val hot = idx == task.steps.lastIndex && live
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stepTitle(step),
                            color = if (hot) W.ink else W.muted,
                            fontSize = 14.sp,
                            lineHeight = 24.sp,
                            modifier = Modifier.weight(1f),
                        )
                        if (hot) {
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .graphicsLayer { alpha = if (still) 1f else dotAlpha }
                                    .background(W.ink),
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = W.line)
                }
                if (live) {
                    Text(
                        text = b("لسا ما خلّص", "Still going"),
                        color = W.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
    }
}

// ── G10-007 / G10-009 / G10-010 / G10-011 / G10-013: BotProfile ─────────────

/**
 * «مساعد جديد» creation screen (reference layout): back arrow at the start,
 * centred title, «إنشاء» pill at the end; the real 3D robot (GLB
 * musaidak-robot, 20 variants = white/black body x ten accents) large in the
 * middle; a white name pill; one white rounded card with the ten accent
 * circles and the white/black 3D robots side by side (selected framed in its
 * accent); a small caption under the card; then empty space. Every pick
 * re-renders the big robot immediately and is what «إنشاء» saves
 * (variant id + accent hex, via BotProfile.save).
 */
@Composable
private fun NewAssistantScreen(
    name: String,
    onNameChange: (String) -> Unit,
    variant: AssistantVariant,
    onVariantChange: (AssistantVariant) -> Unit,
    busy: Boolean,
    err: String?,
    onBack: () -> Unit,
    onCreate: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(W.groupedBg)) {
        // Header: back (start/right in Arabic) · title centred · create pill (end/left).
        Box(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp),
        ) {
            IconButton(onBack, Modifier.align(Alignment.CenterStart).floatingCircle()) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    Loc.pick("رجوع", "Back"),
                    tint = W.ink,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = b("مساعد جديد", "New assistant"),
                color = W.ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.Center),
            )
            Text(
                text = if (busy) "…" else b("إنشاء", "Create"),
                color = NajeAccent.onColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(CircleShape)
                    .background(NajeAccent.color)
                    .clickable(enabled = !busy, onClick = onCreate)
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            )
        }

        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            // Big logo: static face rendered from the same model — always
            // visible, correct proportions, no WebView blank/flicker here.
            // The live 3D scene stays in the assistant interface header.
            AssistantRobotFace(variant = variant, size = 184.dp)
            Spacer(Modifier.height(20.dp))
            // Name: white pill, placeholder «اسم المساعد», centred.
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(W.groupedCard)
                    .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (name.isEmpty()) {
                    Text(
                        text = b("اسم المساعد", "Assistant name"),
                        color = W.muted,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                    )
                }
                BasicTextField(
                    value = name,
                    onValueChange = onNameChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = W.ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        fontFamily = FontFamily.Default,
                    ),
                    cursorBrush = SolidColor(W.ink),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onCreate() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(16.dp))
            // White rounded card: ten accent circles + white/black 3D robots.
            AssistantVariantPicker(selected = variant, onSelect = onVariantChange)
            Spacer(Modifier.height(12.dp))
            Text(
                text = b(
                    "كيف يبدو شعار هذا المساعد في كل مكان",
                    "How this assistant's logo looks everywhere",
                ),
                color = W.muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
            err?.let {
                Text(
                    it,
                    color = W.rose,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BotProfile(
    preview: Boolean,
    start: Bot,
    isNew: Boolean,
    onBack: () -> Unit,
    onSaved: (Bot) -> Unit,
    onLive: () -> Unit,
    onDeleted: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember(start.id) { mutableStateOf(start.name) }
    val title = start.title
    var role by remember(start.id) { mutableStateOf(start.role) }
    var instructions by remember(start.id) { mutableStateOf(start.instructions) }
    val av = start.avatar
    val spec = remember(start.id) {
        NajeAvatarSpec.parse(start.avatarSpec) ?: NajeAvatarSpec.fromLegacy(start.avatar, start.color)
    }
    // D3: robot colour variant; picking one also writes its accent hex into
    // `color`, so the saved bot is correct even before backend variant sync.
    val profileDark = IsDark
    var variant by remember(start.id) {
        mutableStateOf(AssistantVariant.resolve(start.variant, start.color, profileDark))
    }
    var color by remember(start.id) {
        mutableStateOf(if (isNew) variant.toBotColorHex() else start.color.ifBlank { variant.toBotColorHex() })
    }

    var tab by remember { mutableStateOf(if (preview && PreviewFlags.sub == "computer") "computer" else "info") }
    var showRules by remember { mutableStateOf(false) }
    var notesOn by remember { mutableStateOf(true) }
    var paused by remember(start.id) { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var askDelete by remember { mutableStateOf(false) }

    // Live screen, files, visits state for existing bot tabs
    var screen by remember { mutableStateOf(BotScreenSnap()) }
    var files by remember { mutableStateOf(if (preview) Bots.sampleFiles else emptyList()) }
    var visits by remember { mutableStateOf(if (preview) Bots.sampleVisits else emptyList()) }
    var showAllFiles by remember { mutableStateOf(false) }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(1800)
            toast = null
        }
    }

    // Poll computer screen while the Computer tab is resumed; files/links load once when opened.
    val profileLifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(start.id, tab, isNew, preview) {
        if (isNew || preview || start.id.isEmpty()) return@LaunchedEffect
        if (tab != "computer" && tab != "files" && tab != "links") return@LaunchedEffect
        suspend fun pull(fresh: Boolean = false) {
            runCatching { Bots.computerScreen(fresh = fresh) }.onSuccess { next ->
                if (next != screen) screen = next
            }
            if (tab == "files" || tab == "links") {
                runCatching { Bots.computerInfo() }.onSuccess { info ->
                    files = info.files
                    visits = info.visits
                    if (info.url.isNotBlank()) screen = screen.copy(url = info.url, title = info.title)
                }
            }
        }
        if (tab != "computer") {
            pull()
            return@LaunchedEffect
        }
        profileLifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var fails = 0
            pull()
            while (isActive) {
                delay(computerScreenPollDelayMs(control = false, failStreak = fails))
                val result = runCatching { Bots.computerScreen() }
                result.onSuccess { next ->
                    fails = 0
                    if (next != screen) screen = next
                }.onFailure { fails++ }
            }
        }
    }

    val cur = start.copy(name = name, title = title, role = role, avatar = av, color = color, avatarSpec = spec.code, variant = variant.id, instructions = instructions)

    fun save() {
        if (!isValidAssistantName(name)) {
            err = if (isNew) b("سمّي مساعدك أول.", "Name your assistant first.")
            else b("سمّي البوت أول.", "Name the bot first.")
            return
        }
        busy = true
        err = null
        if (preview) {
            busy = false
            onSaved(cur.copy(id = cur.id.ifEmpty { "p_${System.currentTimeMillis()}" }))
            return
        }
        scope.launch {
            runCatching {
                if (isNew) {
                    Bots.create(name.trim(), av, color, role.trim(), title.trim(), instructions.trim(), avatarSpec = spec.code, variant = variant.id)!!
                } else {
                    val res = Bots.update(
                        start.id,
                        JSONObject()
                            .put("name", name.trim())
                            .put("title", title.trim())
                            .put("avatar", av)
                            .put("color", color)
                            .put("avatar_spec", spec.code)
                            .put("variant", variant.id)
                            .put("role", role.trim())
                            .put("instructions", instructions.trim()),
                    )
                    (res.optJSONObject("bot")?.toBot() ?: cur).let {
                        it.copy(
                            avatarSpec = it.avatarSpec.ifBlank { spec.code },
                            variant = it.variant.ifBlank { variant.id },
                        )
                    }
                }
            }.onSuccess {
                busy = false
                onSaved(it)
            }.onFailure {
                busy = false
                if ((it as? ApiError)?.code == 402) PayGate.show = true else err = it.message
            }
        }
    }

    fun duplicate() {
        if (isNew || start.id.isEmpty()) return
        busy = true
        err = null
        if (preview) {
            busy = false
            onSaved(cur.copy(id = "dup_${System.currentTimeMillis()}", name = "${cur.name} 2"))
            return
        }
        scope.launch {
            runCatching { Bots.clone(start.id)!! }
                .onSuccess { busy = false; onSaved(it) }
                .onFailure { busy = false; err = it.message }
        }
    }

    if (isNew) {
        NewAssistantScreen(
            name = name,
            onNameChange = { name = capAssistantNameInput(it) },
            variant = variant,
            onVariantChange = { picked ->
                variant = picked
                color = picked.toBotColorHex()
            },
            busy = busy,
            err = err,
            onBack = onBack,
            onCreate = ::save,
        )
        return
    }

    Column(Modifier.fillMaxSize().background(W.groupedBg)) {
        // Header matching NajeBot.tsx Profile header
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(onBack, Modifier.floatingCircle()) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    Loc.pick("رجوع", "Back"),
                    tint = W.ink,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = b("نسخة", "Duplicate"),
                color = W.muted,
                fontSize = 13.sp,
                modifier = Modifier.floatingPill().clickable(enabled = !busy, onClick = ::duplicate).padding(horizontal = 14.dp, vertical = 8.dp),
            )
            Text(
                text = if (busy) "…" else b("حفظ", "Save"),
                color = if (busy || name.isBlank()) W.muted.copy(alpha = 0.4f) else NajeAccent.onColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape).background(if (busy || name.isBlank()) W.zinc100 else NajeAccent.color)
                    .clickable(enabled = !busy && name.isNotBlank(), onClick = ::save)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 48.dp),
        ) {
            BotField(
                label = b("الاسم", "Name"),
                value = name,
                onValueChange = { name = capAssistantNameInput(it) },
                placeholder = b("يزن", "Yazan"),
            )
            Spacer(Modifier.height(24.dp))
            // «التطبيق يفتح بواجهة المساعد»: writes the same per-account
            // start-screen choice MainActivity reads on a normal launch.
            val startCtx = androidx.compose.ui.platform.LocalContext.current
            var openAssistantFirst by remember {
                mutableStateOf(AssistantStartScreenPrefs.read(startCtx) == StartScreenChoice.ASSISTANT)
            }
            SetCard {
                SetToggle(
                    Loc.pick("التطبيق يفتح بواجهة المساعد", "Open the app on your assistant"),
                    Icons.Outlined.SmartToy,
                    openAssistantFirst,
                    Loc.pick(
                        "عند فتح التطبيق بتظهر واجهة مساعدك أولًا",
                        "Your assistant is the first screen when the app opens",
                    ),
                ) { on ->
                    openAssistantFirst = on
                    AssistantStartScreenPrefs.write(
                        startCtx,
                        if (on) StartScreenChoice.ASSISTANT else StartScreenChoice.TEXT_CHAT,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            // Same card as creation: ten accent circles + white/black 3D
            // robots; saved as variant id + accent hex.
            AssistantVariantPicker(
                selected = variant,
                onSelect = { picked ->
                    variant = picked
                    color = picked.toBotColorHex()
                },
            )

            // G10-009: 5 underline tabs — ONLY shown for existing bots (!isNew)
            if (!isNew) {
                val tabs = listOf(
                    "info" to b("معلومات", "Info"),
                    "computer" to b("حاسوب", "Computer"),
                    "links" to b("روابط", "Links"),
                    "media" to b("الوسائط", "Media"),
                    "files" to b("الملفات", "Files"),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    tabs.forEach { (id, label) ->
                        val active = tab == id
                        Column(
                            Modifier.clickable { tab = id },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = label,
                                color = if (active) W.ink else W.muted,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            Box(
                                Modifier
                                    .width(IntrinsicSize.Max)
                                    .widthIn(min = 36.dp)
                                    .height(1.5.dp)
                                    .background(if (active) W.ink else Color.Transparent),
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }

            // Tab contents
            when {
                !isNew && tab == "computer" -> {
                    ComputerTab(preview = preview, bot = cur, screen = screen, onLive = onLive)
                }

                !isNew && tab == "files" -> {
                    // G10-013: Numbered 01-08 bot files list with extension + Copy + Show more
                    BotFilesTab(
                        files = files,
                        showAll = showAllFiles,
                        onShowMore = { showAllFiles = true },
                        onCopy = { path ->
                            copyToClipboard(ctx, "path", path)
                            toast = b("اننسخ المسار", "Path copied")
                        },
                    )
                }

                !isNew && tab == "links" -> {
                    BotLinksTab(visits = visits, screen = screen)
                }

                !isNew && tab == "media" -> {
                    BotMediaTab(tasks = start.tasks)
                }

                else -> {
                    // Info tab (also rendered for new bots)
                    if (!isNew) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp)
                                .clickable { showRules = !showRules }
                                .padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(b("التعليمات", "Instructions"), color = W.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Text(if (showRules) b("إخفاء", "Hide") else b("فتح", "Open"), color = W.muted, fontSize = 12.sp)
                        }
                        HorizontalDivider(thickness = 1.dp, color = W.line)
                    }

                    // G10-010: Guardrails / Instructions field with exact Levantine placeholder
                    if (showRules) {
                        BotField(
                            label = b("حدود الشغل", "Guardrails"),
                            value = instructions,
                            onValueChange = { instructions = it },
                            placeholder = b("لا ترسل، لا تدفع، لا تحذف إلا بعد ما أوافق.", "Do not send, pay, or delete until I approve."),
                            area = true,
                        )
                    }

                    // G10-011: Routines list (only for existing bots)
                    if (!isNew) {
                        Spacer(Modifier.height(24.dp))
                        Text(
                            text = b("الروتينات", "Routines"),
                            color = W.muted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        HorizontalDivider(thickness = 1.dp, color = W.line)
                        start.routines.forEach { r ->
                            val enabled = paused[r.id] ?: r.enabled
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = if (r.every == "hour") b("ساعة", "1h") else String.format(Locale.US, "%02d:00", r.hour),
                                    color = W.muted,
                                    fontSize = 12.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.width(48.dp),
                                )
                                Text(
                                    text = r.name,
                                    color = if (enabled) W.ink else W.muted,
                                    fontSize = 14.sp,
                                    textDecoration = if (enabled) TextDecoration.None else TextDecoration.LineThrough,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (enabled) b("إيقاف", "Pause") else b("تشغيل", "Resume"),
                                    color = W.muted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.clickable {
                                        val next = !enabled
                                        paused = paused + (r.id to next)
                                        if (!preview) {
                                            scope.launch {
                                                runCatching { Bots.toggleRoutine(start.id, r.id, next) }.onFailure { err = it.message }
                                            }
                                        }
                                    },
                                )
                            }
                            HorizontalDivider(thickness = 1.dp, color = W.line)
                        }
                        if (BotFeatureFlags.routinesEnabled) {
                            var botRoutinesOpen by remember { mutableStateOf(false) }
                            Spacer(Modifier.height(10.dp))
                            BotRoutinesEntryBanner(onOpen = { botRoutinesOpen = true })
                            if (botRoutinesOpen) {
                                BotRoutinesScreenSheet(
                                    preview = preview,
                                    botId = start.id,
                                    onDismiss = { botRoutinesOpen = false },
                                )
                            }
                        } else {
                            Text(
                                text = b("الروتين يُضاف من الدردشة، مو من هنا.", "Routines are added from the chat, not from here."),
                                color = W.muted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }

                        // Copy as template + Notify checkbox
                        Row(
                            Modifier.fillMaxWidth().padding(top = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = b("نسخ كقالب", "Copy as a template"),
                                color = W.ink,
                                fontSize = 13.sp,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier.clickable {
                                    copyToClipboard(ctx, start.name, "${start.name}\n${role}\n$instructions")
                                    toast = b("اننسخ القالب", "Template copied")
                                },
                            )
                            Row(
                                Modifier.clickable { notesOn = !notesOn },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(12.dp)
                                        .border(1.dp, W.ink)
                                        .background(if (notesOn) W.ink else Color.Transparent),
                                )
                                Text(b("تنبيه عند الانتهاء", "Notify when it finishes"), color = W.muted, fontSize = 13.sp)
                            }
                        }

                        // Keep existing Android Skills shortcut
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 18.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, W.line, RoundedCornerShape(14.dp))
                                .clickable { SkillCreator.show(botId = start.id, botSkills = start.skills) }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(20.dp), tint = W.ink)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(b("المهارات", "Skills"), color = W.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    if (start.skills.isEmpty()) b("اربط مهارات من مهاراتك، أو اعمل وحدة جديدة", "Attach your skills, or make a new one")
                                    else b("${start.skills.size} مربوطة · البوت بيقرأها لما الشغل يناسبها", "${start.skills.size} attached · read when the task fits"),
                                    color = W.muted,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }

                    // Role field
                    BotField(
                        label = b("الدور", "Role"),
                        value = role,
                        onValueChange = { role = it.take(280) },
                        placeholder = b("تتابع الطلبات وترد على الرسائل.", "Follows orders and answers messages."),
                        area = true,
                    )

                    if (!isNew) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 20.dp)
                                .clickable { askDelete = true }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(b("حذف البوت", "Delete bot"), color = W.rose, fontSize = 13.sp)
                        }
                    }
                }
            }

            toast?.let { Text(it, color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)) }
            err?.let { Text(it, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)) }
        }
    }

    if (askDelete) {
        AlertDialog(
            onDismissRequest = { askDelete = false },
            confirmButton = {
                TextButton({
                    askDelete = false
                    if (preview) {
                        onDeleted()
                    } else {
                        scope.launch {
                            runCatching { Bots.delete(start.id) }
                                .onSuccess { onDeleted() }
                                .onFailure { err = it.message }
                        }
                    }
                }) { Text(b("احذف", "Delete"), color = W.rose) }
            },
            dismissButton = { TextButton({ askDelete = false }) { Text(b("إلغاء", "Cancel")) } },
            title = { Text(b("نحذف ${start.name}؟", "Delete ${start.name}?")) },
            text = { Text(b("بنحذف البوت ومهامه، وبنطفى كمبيوتره وبنمسح.", "The bot and its tasks are deleted, and its computer is shut down and wiped.")) },
        )
    }
}

// ── Reusable underline fields (G10-010) ──────────────────────────────────────

@Composable
internal fun BotField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    area: Boolean = false,
    pill: Boolean = false,
) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Text(
            text = label,
            color = W.muted,
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        if (pill) {
            // White pill input (assistant creation reference style).
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(W.groupedCard)
                    .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 18.dp, vertical = 4.dp),
            ) {
                BotUnderlineInput(
                    value = value,
                    onValueChange = onValueChange,
                    placeholder = placeholder,
                    minLines = 1,
                    fontSize = 16.sp,
                    divider = false,
                )
            }
        } else BotUnderlineInput(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            minLines = if (area) 3 else 1,
            fontSize = 15.sp,
        )
    }
}

@Composable
internal fun BotUnderlineInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    minLines: Int = 1,
    fontSize: androidx.compose.ui.unit.TextUnit = 15.sp,
    modifier: Modifier = Modifier,
    divider: Boolean = true,
) {
    Column(modifier.fillMaxWidth()) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(color = W.ink, fontSize = fontSize, lineHeight = (fontSize.value + 7f).sp, fontFamily = FontFamily.Default),
            cursorBrush = SolidColor(W.ink),
            singleLine = minLines == 1,
            minLines = minLines,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth()) {
                    if (value.isEmpty()) {
                        Text(placeholder, color = W.muted, fontSize = fontSize, lineHeight = (fontSize.value + 7f).sp)
                    }
                    inner()
                }
            },
        )
        if (divider) HorizontalDivider(thickness = 1.dp, color = W.line)
    }
}

// ── Profile Tabs: Computer, Files (G10-013), Links, Media (G10-009) ──────────

@Composable
private fun ComputerTab(preview: Boolean, bot: Bot, screen: BotScreenSnap, onLive: () -> Unit) {
    val ctx = LocalContext.current
    val liveShot = rememberDecodedShot(screen.shot, maxEdge = 1280)
    val previewThumb = remember(preview) {
        if (preview) runCatching { ctx.assets.open("preview/bot_screen.png").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull() else null
    }
    val bmp = liveShot ?: previewThumb

    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 220.dp)
                .border(1.dp, W.line)
                .background(if (bmp != null) Color.Black else W.canvas),
            contentAlignment = Alignment.Center,
        ) {
            if (bmp != null) {
                Image(bmp, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                if (preview && liveShot == null) {
                    Text(
                        b("معاينة", "Preview"),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            } else {
                Text(
                    screen.error.ifBlank { b("الشاشة غير متاحة حالياً — اضغط للاتصال", "Screen not available yet — tap to connect") },
                    color = W.muted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        Text(
            text = b("شاشة ${bot.name}", "${bot.name}'s screen"),
            color = W.muted,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (Caps.botsCompute || preview) {
            Box(
                Modifier
                    .padding(top = 12.dp)
                    .height(36.dp)
                    .background(W.ink)
                    .clickable(enabled = bot.id.isNotEmpty() || preview, onClick = onLive)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(b("تولَّ السيطرة", "Take control"), color = W.canvas, fontSize = 13.sp)
            }
        } else {
            Text(b("الكمبيوتر مش متاح هلأ.", "Computer isn’t available yet."), color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp))
        }
    }
}

@Composable
private fun BotFilesTab(
    files: List<BotFileRow>,
    showAll: Boolean,
    onShowMore: () -> Unit,
    onCopy: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        HorizontalDivider(thickness = 1.dp, color = W.line)
        if (files.isEmpty()) {
            Text(b("ما في ملفات لسا.", "No files yet."), color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 16.dp))
        } else {
            val shown = if (showAll) files else files.take(8)
            shown.forEachIndexed { idx, f ->
                val base = f.path.substringAfterLast('/').ifBlank { f.path }
                val ext = base.substringAfterLast('.', "file").uppercase(Locale.US)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = String.format(Locale.US, "%02d", idx + 1),
                        color = W.muted,
                        fontSize = 11.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.width(20.dp),
                    )
                    Text(
                        text = base,
                        color = W.ink,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = ext,
                        color = W.muted,
                        fontSize = 11.sp,
                    )
                    Text(
                        text = b("نسخ", "Copy"),
                        color = W.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { onCopy(f.path) },
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }
            if (files.size > 8 && !showAll) {
                Text(
                    text = b("إظهار المزيد", "Show more"),
                    color = Color(0xFF8A8A8A),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onShowMore).padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun BotLinksTab(visits: List<BotVisitRow>, screen: BotScreenSnap) {
    val ctx = LocalContext.current
    val rows = remember(visits, screen.url, screen.title) {
        when {
            visits.isNotEmpty() -> visits
            screen.url.isNotBlank() -> listOf(BotVisitRow(screen.url, screen.title.ifBlank { screen.url }, 0L))
            else -> emptyList()
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        HorizontalDivider(thickness = 1.dp, color = W.line)
        if (rows.isEmpty()) {
            Text(
                b("الروابط اللي بفتحها البوت بتظهر هون.", "Pages the bot opens show up here."),
                color = W.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        } else {
            rows.forEach { row ->
                val host = runCatching { URI(row.url).host?.removePrefix("www.") }.getOrNull()?.takeIf { it.isNotBlank() } ?: row.url
                val cleanUrl = row.url.removePrefix("https://").removePrefix("http://")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(row.url))) } }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(6.dp).background(W.ink))
                    Text(host, color = W.ink, fontSize = 14.sp, maxLines = 1)
                    Text(
                        text = cleanUrl,
                        color = W.muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }
        }
    }
}

@Composable
private fun BotMediaTab(tasks: List<BotTask>) {
    val shots = remember(tasks) { tasks.filter { it.shot.isNotBlank() } }
    var extra by remember { mutableIntStateOf(0) }
    val cap = 30 + extra
    val shown = remember(shots, cap) { shots.take(cap) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .border(1.dp, W.line)
            .background(W.line),
    ) {
        if (shots.isEmpty()) {
            Box(Modifier.fillMaxWidth().background(W.canvas).padding(16.dp)) {
                Text(b("اللقطات اللي برسلها البوت بتظهر هون.", "Shots the bot sends show up here."), color = W.muted, fontSize = 13.sp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 520.dp)
                    .background(W.line),
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
                userScrollEnabled = true,
            ) {
                itemsIndexed(shown, key = { i, t -> botMediaShotKey(t.id, i, t.shot.length) }) { _, t ->
                    val bmp = rememberDecodedShot(t.shot, maxEdge = 480)
                    Box(
                        Modifier.aspectRatio(4f / 3f).background(W.canvas),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bmp != null) {
                            Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                }
            }
            if (shots.size > shown.size) {
                Text(
                    b("تحميل المزيد", "Load more"),
                    color = W.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(W.canvas)
                        .clickable { extra += 30 }
                        .padding(vertical = 12.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// ── Live view (supports both /api/bots/computer API interactive desktop & optional noVNC stream) ──

/** Live view: acquiring → opening screen → live noVNC stream (if vncPath returned) OR real bots computer API desktop. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BotLive(preview: Boolean, bot: Bot, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember {
        mutableStateOf(
            if (preview) (PreviewFlags.sub.removePrefix("live-").takeIf { it in listOf("acquiring", "opening") } ?: "preview") else "acquiring",
        )
    }
    var vncUrl by remember { mutableStateOf<String?>(null) }
    var apiDesktop by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var control by remember { mutableStateOf(false) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var drawer by remember { mutableStateOf("none") } // none | files | terminal | browser | keys
    var typed by remember { mutableStateOf("") }
    var shotB64 by remember { mutableStateOf("") }
    var pageUrl by remember { mutableStateOf("") }
    var browserInput by remember { mutableStateOf("https://") }
    var files by remember { mutableStateOf<List<BotFileRow>>(emptyList()) }
    var currentDir by remember { mutableStateOf("") }
    var fileContent by remember { mutableStateOf<String?>(null) }
    var termLog by remember { mutableStateOf("") }
    var termCmd by remember { mutableStateOf("") }
    var lastTapX by remember { mutableIntStateOf(500) }
    var lastTapY by remember { mutableIntStateOf(500) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var webEpoch by remember { mutableIntStateOf(0) }
    var webError by remember { mutableStateOf(false) }
    val liveSession = remember(bot.id) { BotLiveSessionRef() }
    val liveLifecycle = LocalLifecycleOwner.current.lifecycle

    val shotBitmap = rememberDecodedShot(shotB64, maxEdge = 1600)

    fun stopLiveSession() {
        liveSession.stopOnce()
    }

    fun leaveLive() {
        stopLiveSession()
        onBack()
    }

    fun refreshFiles(dir: String = "") {
        scope.launch {
            runCatching { Bots.computerInfo(dir.ifBlank { null }) }.onSuccess { info ->
                files = info.files
                currentDir = dir
                if (dir.isBlank()) {
                    if (info.terminal.isNotBlank() && termLog.isBlank()) termLog = info.terminal
                    control = info.held
                    if (info.url.isNotBlank()) {
                        pageUrl = info.url
                        if (browserInput == "https://" || browserInput.isBlank()) browserInput = info.url
                    }
                }
            }
        }
    }

    if (!preview) {
        DisposableEffect(bot.id) {
            onDispose { stopLiveSession() }
        }
        LaunchedEffect(bot.id) {
            if (bot.id.isBlank()) {
                phase = "error"
                err = b("اختار بوت عشان تفتح كمبيوتره.", "Pick a bot to open its computer.")
                return@LaunchedEffect
            }
            runCatching {
                val r = Bots.acquire(bot.id, browser = true)
                val acquired = parseBotMachineAcquire(r)
                liveSession.mark(bot.id, acquired)
                if (acquired.vncPath != null) {
                    vncUrl = BuildConfig.API_BASE.replace("https://", "wss://").replace("http://", "ws://") + acquired.vncPath
                    control = true
                    phase = "opening"
                } else {
                    // Server returns shared account computer without vncPath — use real /api/bots/computer/* interactive API
                    apiDesktop = true
                    phase = "opening"
                    if (acquired.url.isNotBlank()) {
                        pageUrl = acquired.url
                        browserInput = acquired.url
                    }
                    refreshFiles("")
                }
            }.onFailure { e ->
                val m = e.message.orEmpty()
                phase = "error"
                if (m.contains("bots_admin_only", true) || (e as? ApiError)?.code == 403) {
                    err = b("الكمبيوتر للأدمن بس.", "The computer is admin-only.")
                } else if (m.contains("bots_offline", true)) {
                    Caps.markBotsOffline()
                    err = b("الكمبيوتر مش متاح هلأ.", "Computer isn’t available yet.")
                } else {
                    err = m.ifBlank { b("تعذّر الاتصال بكمبيوتر البوت.", "Couldn't connect to the bot's computer.") }
                }
            }
        }
    }

    LaunchedEffect(apiDesktop, preview) {
        if (!apiDesktop || preview) return@LaunchedEffect
        liveLifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var fails = 0
            while (isActive) {
                val result = runCatching { Bots.computerScreen(fresh = true) }
                result.onSuccess { snap ->
                    fails = 0
                    if (snap.shot.isNotBlank()) {
                        if (shotB64 != snap.shot) shotB64 = snap.shot
                        err = null
                        phase = "snapshot"
                    } else if (snap.error.isNotBlank()) {
                        err = snap.error
                        phase = "error"
                    }
                    if (snap.url.isNotBlank()) {
                        pageUrl = snap.url
                        if (browserInput == "https://" || browserInput.isBlank()) browserInput = snap.url
                    }
                }.onFailure { e ->
                    fails++
                    if (shotB64.isBlank()) {
                        err = e.message.orEmpty().ifBlank { b("تعذّر جلب شاشة الكمبيوتر.", "Couldn't fetch computer screen.") }
                    }
                }
                delay(computerScreenPollDelayMs(control = control, failStreak = fails))
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = ::leaveLive, Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF2F2F2F))) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
            BotMark(bot.avatar, bot.color, 26.dp, spec = bot.avatarSpec)
            Text(bot.name.ifBlank { b("الكمبيوتر", "Computer") }, Modifier.weight(1f).padding(start = 10.dp), color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!preview) {
                IconButton(onClick = ::leaveLive, Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF2F2F2F))) {
                    Icon(Icons.Outlined.PowerSettingsNew, b("إنهاء الجلسة", "End session"), tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            when {
                preview -> {
                    Text(
                        b("معاينة", "Preview"),
                        color = Color(0xFFFBBF24),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x33FBBF24))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                phase == "live" && vncUrl != null && err == null -> LiveBadge()
                apiDesktop && shotBitmap != null && err == null -> {
                    Row(
                        Modifier
                            .padding(end = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (control) Color(0x3310B981) else Color(0x335C7CFA))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(if (control) Color(0xFF10B981) else Color(0xFF5C7CFA)))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (control) b("أنت تتحكّم", "In control") else b("لقطة حية", "Live snapshot"),
                            color = if (control) Color(0xFF34D399) else Color(0xFF93C5FD),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                err != null -> {
                    Text(
                        b("غير متصل", "Unavailable"),
                        color = Color(0xFFFCA5A5),
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                }
                else -> {
                    Text(
                        b("جارٍ الاتصال…", "Connecting…"),
                        color = Color(0xFFFBBF24),
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (preview && phase == "preview") {
                runCatching { ctx.assets.open("preview/bot_screen.png").use { BitmapFactory.decodeStream(it) } }.getOrNull()?.let {
                    Image(it.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                }
            }
            if (webError && vncUrl != null) {
                Column(
                    Modifier.padding(24.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF212121))
                        .border(1.dp, Color(0xFF3A3A3A), RoundedCornerShape(22.dp)).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        b("تعذّر الاتصال بكمبيوتر البوت.", "Couldn't connect to the bot's computer."),
                        color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        b("لا يوجد اتصال بالإنترنت.", "No internet connection."),
                        color = Color(0xFFA1A1AA), fontSize = 13.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Button(
                        onClick = { webError = false; webEpoch += 1 },
                        modifier = Modifier.padding(top = 16.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(NajeAccent.color, NajeAccent.onColor),
                    ) { Text(b("إعادة المحاولة", "Retry"), fontWeight = FontWeight.SemiBold) }
                }
            }
            vncUrl?.takeIf { !webError }?.let { u ->
                key(u, webEpoch) {
                    AndroidView(
                        factory = { c ->
                            WebView(c).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                @Suppress("DEPRECATION")
                                settings.allowFileAccessFromFileURLs = false
                                @Suppress("DEPRECATION")
                                settings.allowUniversalAccessFromFileURLs = false
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                setBackgroundColor(android.graphics.Color.BLACK)
                                val loader = WebViewAssetLoader.Builder().addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(c)).build()
                                webViewClient = object : WebViewClient() {
                                    override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
                                        val scheme = r.url.scheme?.lowercase().orEmpty()
                                        if (scheme != "https" && scheme != "http" && scheme != "data" && scheme != "blob" && scheme != "about") {
                                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                        }
                                        return loader.shouldInterceptRequest(r.url)
                                    }
                                    override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                                        return !isAllowedNovncNav(r.url.toString())
                                    }
                                    // Never let the browser error page paint over the
                                    // live screen: hide the WebView, show our own card.
                                    override fun onReceivedError(v: WebView?, r: WebResourceRequest?, e: WebResourceError?) {
                                        if (r?.isForMainFrame == true) {
                                            v?.stopLoading()
                                            v?.visibility = android.view.View.GONE
                                            webError = true
                                        }
                                    }
                                    override fun onReceivedHttpError(v: WebView?, r: WebResourceRequest?, resp: WebResourceResponse?) {
                                        if (r?.isForMainFrame == true && (resp?.statusCode ?: 0) >= 400) {
                                            v?.stopLoading()
                                            v?.visibility = android.view.View.GONE
                                            webError = true
                                        }
                                    }
                                    override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                                        if (web === view) web = null
                                        (view.parent as? ViewGroup)?.removeView(view)
                                        runCatching { view.destroy() }
                                        Handler(Looper.getMainLooper()).post { webEpoch += 1 }
                                        return true
                                    }
                                }
                                addJavascriptInterface(object { @JavascriptInterface fun state(s: String) { post { phase = s } } }, "NajeLive")
                                loadUrl("https://appassets.androidplatform.net/assets/novnc/live.html?control=1&url=" + URLEncoder.encode(u, "UTF-8"))
                                web = this
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                        onRelease = { wv ->
                            runCatching { wv.stopLoading() }
                            runCatching { wv.removeJavascriptInterface("NajeLive") }
                            runCatching { wv.destroy() }
                            if (web === wv) web = null
                        },
                    )
                }
            }
            if (!webError && apiDesktop && shotBitmap != null) {
                var dragY by remember { mutableFloatStateOf(0f) }
                val imgW = shotBitmap.width.toFloat()
                val imgH = shotBitmap.height.toFloat()
                Box(
                    Modifier
                        .fillMaxSize()
                        .onSizeChanged { boxSize = it }
                        .pointerInput(control, imgW, imgH) {
                            if (!control) return@pointerInput
                            detectTapGestures { offset ->
                                val w = boxSize.width.coerceAtLeast(1).toFloat()
                                val h = boxSize.height.coerceAtLeast(1).toFloat()
                                val mapped = mapFitTouchToScreen(offset.x, offset.y, w, h, imgW, imgH) ?: return@detectTapGestures
                                lastTapX = mapped.x1000
                                lastTapY = mapped.y1000
                                scope.launch {
                                    runCatching { Bots.computerAct("click_at", JSONObject().put("x", mapped.x1000).put("y", mapped.y1000)) }
                                        .onSuccess { d -> d.optString("shot").takeIf { it.isNotBlank() && it != "null" }?.let { shotB64 = it } }
                                        .onFailure { e -> err = e.message }
                                }
                            }
                        }
                        .pointerInput(control) {
                            if (!control) return@pointerInput
                            detectDragGestures(onDragEnd = { dragY = 0f }, onDragCancel = { dragY = 0f }) { change, drag ->
                                change.consume()
                                dragY += drag.y
                                if (kotlin.math.abs(dragY) >= 48f) {
                                    val dir = if (dragY < 0f) "down" else "up"
                                    dragY = 0f
                                    scope.launch {
                                        runCatching {
                                            Bots.computerAct(
                                                "scroll_at",
                                                JSONObject().put("x", lastTapX).put("y", lastTapY).put("direction", dir).put("magnitude", 400),
                                            )
                                        }.onSuccess { d -> d.optString("shot").takeIf { it.isNotBlank() && it != "null" }?.let { shotB64 = it } }
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = shotBitmap,
                        contentDescription = pageUrl.ifBlank { b("شاشة كمبيوتر البوت", "Bot computer screen") },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            if (phase == "acquiring" || (phase == "opening" && shotBitmap == null)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (err == null) {
                        NajeLoader(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                        StepLine(b("الحصول على جهاز", "Acquiring machine"), done = phase != "acquiring", active = phase == "acquiring")
                        StepLine(b("فتح شاشته", "Opening its screen"), done = false, active = phase == "opening")
                    } else {
                        Text(err!!, color = Color.White.copy(alpha = .85f), fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
                    }
                }
            } else if (err != null && shotBitmap == null) {
                Text(err!!, color = Color.White.copy(alpha = .85f), fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
            }
        }

        // Expandable Files / Terminal / Browser drawer in API desktop mode
        if (apiDesktop && drawer != "none" && drawer != "keys") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .background(Color(0xFF212121))
                    .border(1.dp, Color(0xFF3A3A3A))
                    .padding(10.dp),
            ) {
                when (drawer) {
                    "files" -> {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (currentDir.isBlank()) b("الملفات", "Files") else currentDir,
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (currentDir.isNotBlank()) {
                                Text(
                                    b("أعلى", "Up"),
                                    color = Color(0xFF93C5FD),
                                    fontSize = 12.sp,
                                    modifier = Modifier.clickable {
                                        fileContent = null
                                        refreshFiles(if (currentDir.contains('/')) currentDir.substringBeforeLast('/') else "")
                                    }.padding(horizontal = 8.dp),
                                )
                            }
                            Text(b("إغلاق", "Close"), color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, modifier = Modifier.clickable { drawer = "none" })
                        }
                        Spacer(Modifier.height(6.dp))
                        if (fileContent != null) {
                            Text(
                                fileContent!!.take(2000),
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp).verticalScroll(rememberScrollState()),
                            )
                        } else if (files.isEmpty()) {
                            Text(b("المجلد فاضي", "Folder is empty"), color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                        } else {
                            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 160.dp)) {
                                items(files, key = { it.path }) { f ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (f.dir) {
                                                    fileContent = null
                                                    refreshFiles(f.path)
                                                } else {
                                                    scope.launch {
                                                        runCatching { Bots.computerInfo(f.path) }
                                                            .onSuccess { fileContent = it.content.ifBlank { b("الملف فاضي.", "File is empty.") } }
                                                            .onFailure { fileContent = b("ما انقرأ.", "Could not read file.") }
                                                    }
                                                }
                                            }
                                            .padding(vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(if (f.dir) LuFolder else LuFileText, null, Modifier.size(14.dp), tint = Color.White.copy(alpha = 0.75f))
                                        Text(f.path, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    "terminal" -> {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(b("الطرفية", "Terminal"), color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(b("إغلاق", "Close"), color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, modifier = Modifier.clickable { drawer = "none" })
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            termLog.ifBlank { "$" },
                            color = Color(0xFFD1FAE5),
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp, max = 110.dp).verticalScroll(rememberScrollState()),
                        )
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BasicTextField(
                                value = termCmd,
                                onValueChange = { termCmd = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 12.5.sp, fontFamily = FontFamily.Monospace),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier.weight(1f).background(Color(0xFF0A0A0D), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                            Text(
                                b("تشغيل", "Run"),
                                color = Color(0xFF121212),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                                    .clickable {
                                        if (!control) return@clickable
                                        val c = termCmd.trim()
                                        if (c.isEmpty()) return@clickable
                                        termCmd = ""
                                        termLog += "$ $c\n"
                                        scope.launch {
                                            runCatching { Bots.computerShell(c) }
                                                .onSuccess { d -> termLog += "${d.optString("output")}\n" }
                                                .onFailure { e -> termLog += "${e.message ?: b("تعذّر التشغيل", "Failed")}\n" }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }

                    "browser" -> {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(b("المتصفح", "Browser"), color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(b("إغلاق", "Close"), color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, modifier = Modifier.clickable { drawer = "none" })
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BasicTextField(
                                value = browserInput,
                                onValueChange = { browserInput = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 12.5.sp, fontFamily = FontFamily.Monospace),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier.weight(1f).background(Color(0xFF0A0A0D), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                            Text(
                                b("فتح", "Go"),
                                color = Color(0xFF121212),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                                    .clickable {
                                        if (!control) return@clickable
                                        val raw = browserInput.trim()
                                        if (raw.isEmpty()) return@clickable
                                        val full = if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw else "https://$raw"
                                        browserInput = full
                                        scope.launch {
                                            runCatching { Bots.computerAct("navigate", JSONObject().put("url", full)) }
                                                .onSuccess { d -> d.optString("shot").takeIf { it.isNotBlank() && it != "null" }?.let { shotB64 = it } }
                                                .onFailure { e -> err = e.message }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }

        // Bottom Toolbar: Files, Terminal, Browser, Keyboard, Take/Return Control + Screenshot
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF141416)).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (apiDesktop) {
                IconButton({
                    drawer = if (drawer == "files") "none" else "files"
                    if (drawer == "files") refreshFiles(currentDir)
                }) { Icon(LuFolder, b("ملفات", "Files"), tint = if (drawer == "files") Color.White else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(19.dp)) }
                IconButton(
                    onClick = { if (control) drawer = if (drawer == "terminal") "none" else "terminal" },
                    enabled = control,
                ) {
                    Icon(LuTerminal, b("طرفية", "Terminal"), tint = if (!control) Color.White.copy(alpha = 0.35f) else if (drawer == "terminal") Color.White else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(19.dp))
                }
                IconButton(
                    onClick = { if (control) drawer = if (drawer == "browser") "none" else "browser" },
                    enabled = control,
                ) {
                    Icon(LuGlobe, b("متصفح", "Browser"), tint = if (!control) Color.White.copy(alpha = 0.35f) else if (drawer == "browser") Color.White else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(19.dp))
                }
            }
            IconButton(
                onClick = { if (control) drawer = "keys" },
                enabled = control,
            ) { Icon(Icons.Outlined.Keyboard, b("لوحة المفاتيح", "Keyboard"), tint = if (control) Color.White else Color.White.copy(alpha = 0.35f), modifier = Modifier.size(20.dp)) }
            // Owner decision: no user takeover entry in BotLive (same gate as the
            // computer surfaces); «return control» stays reachable if control is on.
            if (USER_DESKTOP_TAKEOVER_ENABLED || control) FilterChip(
                selected = control,
                onClick = {
                    val next = !control
                    if (apiDesktop && !preview) {
                        scope.launch {
                            runCatching { Bots.computerHold(next) }.onSuccess { control = it }
                        }
                    } else {
                        control = next
                        web?.evaluateJavascript("najeControl($next)", null)
                    }
                },
                label = { Text(if (control) b("إرجاع السيطرة", "Return control") else b("تولَّ السيطرة", "Take control"), fontSize = 12.sp) },
                leadingIcon = { Icon(if (control) Icons.Outlined.TouchApp else Icons.Outlined.Visibility, null, Modifier.size(15.dp)) },
            )
            IconButton({
                if (apiDesktop) {
                    scope.launch {
                        runCatching { Bots.computerScreen(fresh = true) }.onSuccess { s ->
                            if (s.shot.isNotBlank()) shotB64 = s.shot
                        }
                    }
                } else {
                    web?.evaluateJavascript("najeShot()") { raw ->
                        val data = raw?.trim()?.removeSurrounding("\"")?.replace("\\/", "/") ?: return@evaluateJavascript
                        val comma = data.indexOf(',')
                        if (!data.startsWith("data:image") || comma < 0) return@evaluateJavascript
                        runCatching {
                            val bytes = Base64.decode(data.substring(comma + 1), Base64.DEFAULT)
                            val file = File(File(ctx.cacheDir, "shared").apply { mkdirs() }, "bot-screen.png")
                            file.writeBytes(bytes)
                            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
                            ctx.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND)
                                        .setType("image/png")
                                        .putExtra(Intent.EXTRA_STREAM, uri)
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                    b("لقطة", "Screenshot"),
                                ),
                            )
                        }
                    }
                }
            }) { Icon(if (apiDesktop) LuRotateCw else Icons.Outlined.PhotoCamera, b("تحديث / لقطة", "Refresh / Shot"), tint = Color.White, modifier = Modifier.size(19.dp)) }
        }
    }
    if (drawer == "keys") {
        AlertDialog(
            onDismissRequest = { drawer = "none" },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!control) return@TextButton
                        val toSend = typed
                        typed = ""
                        drawer = "none"
                        if (apiDesktop) {
                            scope.launch {
                                runCatching {
                                    Bots.computerAct(
                                        "type_text_at",
                                        JSONObject().put("x", lastTapX).put("y", lastTapY).put("text", toSend).put("clear_before_typing", false).put("press_enter", false),
                                    )
                                }.onSuccess { d -> d.optString("shot").takeIf { it.isNotBlank() && it != "null" }?.let { shotB64 = it } }
                            }
                        } else {
                            web?.evaluateJavascript("najeType(${JSONObject.quote(toSend)})", null)
                        }
                    },
                    enabled = typed.isNotEmpty() && control,
                ) { Text(b("أرسل", "Send")) }
            },
            dismissButton = { TextButton({ drawer = "none" }) { Text(b("إلغاء", "Cancel")) } },
            title = { Text(b("اكتب على جهاز البوت", "Type on the bot's computer")) },
            text = { OutlinedTextField(typed, { typed = it }, Modifier.fillMaxWidth(), minLines = 2) },
        )
    }
}

@Composable
private fun StepLine(t: String, done: Boolean, active: Boolean) = Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(
        if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
        null,
        tint = if (active || done) Color.White else Color.White.copy(alpha = .35f),
        modifier = Modifier.size(16.dp),
    )
    Text(t, color = if (active || done) Color.White else Color.White.copy(alpha = .4f), fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp))
}


