package com.qelva.naje

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Agent tool rows, file-edit diffs, exec approvals, plan review, rewind points, and
 * compaction notices for the Android chat / Build / Developer / computer transcripts.
 *
 * Gating follows server booleans on `/api/me/flags` (`applyPatch`, `execApprovals`,
 * `sessionCompaction`, `checkpoints`, `planMode`). Every flag defaults OFF; when the
 * server does not report a flag, the matching chrome stays hidden.
 *
 * Owner t992u: no live token or cost counter in the thread. Usage lives in
 * Settings → الاستخدام (spec 12a). This file must never render a running meter.
 */

private fun agentTxt(ar: String, en: String): String = if (Lang.en) en else ar

// ── Server flags ─────────────────────────────────────────────────────────────

data class AgentUiFlagsSnapshot(
    val applyPatch: Boolean = false,
    val execApprovals: Boolean = false,
    val sessionCompaction: Boolean = false,
    val checkpoints: Boolean = false,
    val planMode: Boolean = false,
) {
    val anyEnabled: Boolean get() = applyPatch || execApprovals || sessionCompaction || checkpoints || planMode

    companion object {
        val OFF = AgentUiFlagsSnapshot()
    }
}

/**
 * Per-user agent UI flags. Reads booleans the server already exposes on
 * `/api/me/flags`, either at the root or nested under `flags`, `features`,
 * `agent`, or `capabilities`. Unknown flags stay false.
 */
object AgentUiFlags {
    private const val CACHE_MS = 30_000L

    var applyPatch by mutableStateOf(false); private set
    var execApprovals by mutableStateOf(false); private set
    var sessionCompaction by mutableStateOf(false); private set
    var checkpoints by mutableStateOf(false); private set
    var planMode by mutableStateOf(false); private set

    var loaded by mutableStateOf(false); private set
    private var forUid: String? = null
    private var at = 0L

    val anyEnabled: Boolean get() = applyPatch || execApprovals || sessionCompaction || checkpoints || planMode

    fun snapshot(): AgentUiFlagsSnapshot = AgentUiFlagsSnapshot(
        applyPatch = applyPatch,
        execApprovals = execApprovals,
        sessionCompaction = sessionCompaction,
        checkpoints = checkpoints,
        planMode = planMode,
    )

    /** Parses a server flag document. Exposed for tests and for mirroring config responses. */
    fun parse(json: JSONObject?) {
        if (json == null) return
        val scopes = buildList {
            add(json)
            listOf("flags", "features", "agent", "capabilities", "agentUi", "agent_ui").forEach { key ->
                json.optJSONObject(key)?.let { add(it) }
            }
        }
        fun read(vararg names: String): Boolean = scopes.any { scope ->
            names.any { name ->
                scope.has(name) && !scope.isNull(name) && scope.optBoolean(name, false)
            }
        }
        applyPatch = read("applyPatch", "apply_patch", "NAJE_APPLY_PATCH")
        execApprovals = read("execApprovals", "exec_approvals", "NAJE_EXEC_APPROVALS")
        sessionCompaction = read("sessionCompaction", "session_compaction", "NAJE_SESSION_COMPACTION")
        checkpoints = read("checkpoints", "checkpoint", "NAJE_CHECKPOINTS")
        planMode = read("planMode", "plan_mode", "NAJE_PLAN_MODE")
        loaded = true
    }

    suspend fun refresh(force: Boolean = false) {
        val uid = Backend.uid ?: return
        val now = System.currentTimeMillis()
        if (!force && loaded && forUid == uid && now - at < CACHE_MS) return
        val json = runCatching { JSONObject(Backend.get("/api/me/flags")) }.getOrNull()
        if (json == null) {
            if (!loaded) clear()
            return
        }
        parse(json)
        forUid = uid
        at = now
    }

    fun clear() {
        applyPatch = false
        execApprovals = false
        sessionCompaction = false
        checkpoints = false
        planMode = false
        loaded = false
        forUid = null
        at = 0L
    }

    /** Debug previews only: turn every surface on so screenshots contain the new chrome. */
    fun setAllForPreview() {
        applyPatch = true
        execApprovals = true
        sessionCompaction = true
        checkpoints = true
        planMode = true
        loaded = true
    }
}

// ── Models ───────────────────────────────────────────────────────────────────

enum class AgentToolStatus { RUNNING, DONE, FAILED, WAITING_APPROVAL }

data class AgentToolRow(
    val id: String,
    val toolName: String,
    val kind: String = "",
    val titleHint: String = "",
    val detail: String = "",
    val status: AgentToolStatus = AgentToolStatus.RUNNING,
    val command: String? = null,
    val path: String? = null,
    val output: String? = null,
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long? = null,
) {
    fun title(en: Boolean = Lang.en): String = agentToolTitle(toolName, kind, titleHint, en)
}

enum class AgentDiffLineKind { HEADER, HUNK, ADDED, REMOVED, CONTEXT }

data class AgentDiffLine(val kind: AgentDiffLineKind, val text: String)

data class AgentDiffFile(
    val path: String,
    val additions: Int,
    val deletions: Int,
    val unified: String,
    val added: Boolean = false,
    val deleted: Boolean = false,
    val noteAr: String = "",
    val noteEn: String = "",
) {
    val lines: List<AgentDiffLine> get() = parseAgentDiffLines(unified)
    val countsLabel: String get() = "+$additions  −$deletions"
}

enum class AgentApprovalChoice(val wire: String) {
    ONCE("once"),
    PROJECT("project"),
    DENY("deny");

    fun label(en: Boolean = Lang.en): String = when (this) {
        ONCE -> if (en) "Allow once" else "السماح مرة"
        PROJECT -> if (en) "Always allow in this project" else "السماح دائماً في هذا المشروع"
        DENY -> if (en) "Deny" else "رفض"
    }
}

data class AgentExecApproval(
    val id: String,
    val summary: String,
    val why: String,
    val command: String? = null,
    val path: String? = null,
    val details: String = "",
    val decided: AgentApprovalChoice? = null,
)

data class AgentPlanStep(val title: String, val description: String = "")

data class AgentPlan(
    val title: String,
    val summary: String,
    val steps: List<AgentPlanStep>,
    val planText: String,
    val state: String = "proposed", // proposed | approved | cancelled | editing
    val note: String = "",
) {
    val isOpen: Boolean get() = state == "proposed" || state == "editing"
}

data class AgentRewindPoint(val id: String, val prompt: String, val at: Long, val files: Int)

data class AgentNotice(val text: String, val at: Long = System.currentTimeMillis())

// ── Parsing helpers ──────────────────────────────────────────────────────────

private fun JSONObject.agentStr(vararg keys: String): String {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val v = optString(k).trim()
        if (v.isNotEmpty() && v != "null" && v != "undefined") return v
    }
    return ""
}

/** Like [agentStr] but never stringifies nested objects/arrays into user-visible text. */
private fun JSONObject.agentText(vararg keys: String): String {
    for (k in keys) {
        val raw = opt(k)
        if (raw !is String) continue
        val v = raw.trim()
        if (v.isNotEmpty() && v != "null" && v != "undefined") return v
    }
    return ""
}

private fun JSONObject.agentInt(vararg keys: String): Int? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val v = optInt(k, -1)
        if (v >= 0) return v
    }
    return null
}

private fun JSONObject.agentLong(vararg keys: String): Long? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val v = optLong(k, -1L)
        if (v > 0L) return v
    }
    return null
}

private fun agentClean(raw: String?): String = sanitizeBotCopy(raw)

private fun agentKey(raw: String?): String = raw.orEmpty().trim().lowercase(Locale.ROOT)
    .replace('-', '_').replace(' ', '_')

/** Short Arabic (or English) title for a tool name; falls back to the server label. */
fun agentToolTitle(toolName: String, kind: String = "", hint: String = "", en: Boolean = Lang.en): String {
    val key = agentKey(toolName)
    val mapped = when {
        key in setOf("apply_patch", "applypatch", "edit_file", "write_file", "str_replace", "replace_in_file", "patch") ||
            agentKey(kind) in setOf("edit", "patch", "file_edit") ->
            if (en) "Edit file" else "تعديل ملف"
        key in setOf("shell", "bash", "exec", "run_command", "terminal", "sh", "zsh", "command") ||
            agentKey(kind) in setOf("exec", "shell", "terminal") ->
            if (en) "Terminal command" else "أمر في الطرفية"
        key in setOf("read_file", "open_file", "view_file", "cat", "list_files", "ls") ->
            if (en) "Read file" else "قراءة ملف"
        key in setOf("search", "grep", "rg", "find", "web_search", "deep_research") ->
            if (en) "Search" else "بحث"
        key in setOf("browser", "browse", "open_url", "click", "type", "capture_screen") ->
            if (en) "Browser" else "تصفح الويب"
        else -> ""
    }
    if (mapped.isNotBlank()) return mapped
    val cleanHint = agentClean(hint)
    if (cleanHint.isNotBlank()) return cleanHint
    return agentClean(localizeBotToolName(toolName, en)).ifBlank { if (en) "Tool" else "أداة" }
}

fun agentToolStatusLabel(status: AgentToolStatus, en: Boolean = Lang.en): String = when (status) {
    AgentToolStatus.RUNNING -> if (en) "Running" else "يعمل الآن"
    AgentToolStatus.DONE -> if (en) "Done" else "تم"
    AgentToolStatus.FAILED -> if (en) "Failed" else "تعذّر"
    AgentToolStatus.WAITING_APPROVAL -> if (en) "Waiting for you" else "بانتظار موافقتك"
}

private fun parseAgentToolStatus(raw: String?, ok: Boolean? = null, type: String = ""): AgentToolStatus {
    val k = agentKey(raw)
    if (k in setOf("failed", "error", "denied", "cancelled", "canceled", "aborted")) return AgentToolStatus.FAILED
    if (k in setOf("done", "completed", "complete", "succeeded", "success", "ok", "finished")) return AgentToolStatus.DONE
    if (k in setOf("waiting_approval", "waiting", "needs_approval", "approval_needed", "pending", "paused")) return AgentToolStatus.WAITING_APPROVAL
    if (k in setOf("running", "in_progress", "started", "executing", "active")) return AgentToolStatus.RUNNING
    if (ok == false) return AgentToolStatus.FAILED
    if (ok == true) return AgentToolStatus.DONE
    val t = agentKey(type)
    if (t.contains("result") || t.contains("end")) return AgentToolStatus.DONE
    if (t.contains("approval")) return AgentToolStatus.WAITING_APPROVAL
    return AgentToolStatus.RUNNING
}

/** Parses unified-diff text into renderable lines without reordering any content. */
fun parseAgentDiffLines(unified: String): List<AgentDiffLine> {
    if (unified.isBlank()) return emptyList()
    return unified.replace("\r\n", "\n").replace('\r', '\n').split('\n').map { line ->
        when {
            line.startsWith("@@") -> AgentDiffLine(AgentDiffLineKind.HUNK, line)
            line.startsWith("+++") || line.startsWith("---") || line.startsWith("diff --git") ||
                line.startsWith("index ") || line.startsWith("*** ") -> AgentDiffLine(AgentDiffLineKind.HEADER, line)
            line.startsWith("+") -> AgentDiffLine(AgentDiffLineKind.ADDED, line)
            line.startsWith("-") -> AgentDiffLine(AgentDiffLineKind.REMOVED, line)
            else -> AgentDiffLine(AgentDiffLineKind.CONTEXT, line)
        }
    }
}

private fun countDiffLines(unified: String): Pair<Int, Int> {
    var add = 0
    var del = 0
    parseAgentDiffLines(unified).forEach { line ->
        when (line.kind) {
            AgentDiffLineKind.ADDED -> add++
            AgentDiffLineKind.REMOVED -> del++
            else -> Unit
        }
    }
    return add to del
}

private fun unifiedFromHunks(obj: JSONObject): String {
    val direct = obj.agentText("unified", "unifiedDiff", "unified_diff", "patch", "diff", "text", "content")
    if (direct.isNotBlank()) return direct
    val hunks = obj.optJSONArray("hunks") ?: obj.optJSONArray("changes") ?: return ""
    val out = StringBuilder()
    for (i in 0 until hunks.length()) {
        when (val item = hunks.opt(i)) {
            is String -> out.append(item).append('\n')
            is JSONObject -> {
                val header = item.agentText("header", "hunk", "range")
                if (header.isNotBlank()) out.append(header).append('\n')
                val body = item.agentText("text", "lines", "body", "diff", "patch", "content")
                if (body.isNotBlank()) out.append(body).append('\n')
                val arr = item.optJSONArray("lines")
                if (arr != null) for (j in 0 until arr.length()) out.append(arr.optString(j)).append('\n')
            }
        }
    }
    return out.toString().trimEnd()
}

/** Pulls file/hunk diffs from a tool result or build event. Accepts several server shapes. */
fun parseAgentDiffFiles(ev: JSONObject?): List<AgentDiffFile> {
    if (ev == null) return emptyList()
    val out = mutableListOf<AgentDiffFile>()

    fun addFile(obj: JSONObject) {
        val path = obj.agentText("path", "file", "filename", "fileName", "name", "target")
        if (path.isBlank()) return
        val unified = unifiedFromHunks(obj)
        if (unified.isBlank()) return
        val counted = countDiffLines(unified)
        val additions = obj.agentInt("additions", "added", "plus", "insertions", "addedLines") ?: counted.first
        val deletions = obj.agentInt("deletions", "deleted", "minus", "removedLines") ?: counted.second
        val existing = out.indexOfFirst { it.path == path }
        val file = AgentDiffFile(
            path = path,
            additions = additions,
            deletions = deletions,
            unified = unified,
            added = agentKey(obj.agentText("status", "change", "op", "operation")) in setOf("add", "added", "create", "created", "new"),
            deleted = agentKey(obj.agentText("status", "change", "op", "operation")) in setOf("delete", "deleted", "remove", "removed"),
            noteAr = agentClean(obj.agentText("noteAr", "note", "summaryAr")),
            noteEn = agentClean(obj.agentText("noteEn", "summaryEn")),
        )
        if (existing >= 0) out[existing] = file else out.add(file)
    }

    fun addArray(arr: JSONArray?) {
        if (arr == null) return
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { addFile(it) }
    }

    listOf("diffs", "diffFiles", "diff_files", "files", "changedFiles", "filesChanged").forEach { key ->
        addArray(ev.optJSONArray(key))
    }
    listOf("diff", "applyPatch", "apply_patch", "fileEdit", "file_edit", "data", "result").forEach { key ->
        val obj = ev.optJSONObject(key) ?: return@forEach
        if (obj.has("path") || obj.has("file") || obj.has("unified") || obj.has("patch")) {
            addFile(obj)
        } else {
            listOf("files", "diffs", "changes").forEach { k -> addArray(obj.optJSONArray(k)) }
        }
    }
    if (ev.has("path") || ev.has("file")) addFile(ev)
    return out.distinctBy { it.path }.take(12)
}

fun parseAgentExecApproval(ev: JSONObject?): AgentExecApproval? {
    if (ev == null) return null
    val type = agentKey(ev.agentStr("type", "event"))
    val typeApproval = type.contains("approval") || type.contains("permission") ||
        type.contains("consent") || type.contains("authorize")
    val explicit = ev.optJSONObject("approval")
        ?: ev.optJSONObject("execApproval")
        ?: ev.optJSONObject("exec_approval")
    // Only unwrap a generic `data` object when the event itself is an approval event;
    // otherwise ordinary progress/media events would render a fake approval card.
    val obj = explicit
        ?: (if (typeApproval) ev.optJSONObject("data") ?: ev else return null)
    val id = obj.agentStr("id", "approvalId", "approval_id").ifBlank {
        ev.agentStr("approvalId", "approval_id", "id")
    }
    val command = obj.agentText("command", "cmd").takeIf { it.isNotBlank() }
    val path = obj.agentText("path", "file", "target").takeIf { it.isNotBlank() }
    val looksLikeApproval = typeApproval || obj.has("approvalId") || obj.has("approval_id") ||
        obj.has("decision") || obj.has("why") || obj.has("whyAr") || obj.has("reason") ||
        command != null || path != null
    if (!looksLikeApproval) return null
    val summary = agentClean(obj.agentText("summary", "title", "action", "intent"))
        .ifBlank { agentTxt("أمر ينتظر موافقتك", "A command is waiting for you") }
    val why = agentClean(obj.agentText("whyAr", "why", "reasonAr", "reason", "detailsAr", "details"))
        .ifBlank { agentTxt("يحتاج ناجي لموافقتك قبل تنفيذ هذه الخطوة.", "Naje needs your approval before this step.") }
    return AgentExecApproval(
        id = id.ifBlank { "approval_${System.nanoTime()}" },
        summary = summary,
        why = why,
        command = command,
        path = path,
        details = agentClean(obj.agentText("details", "detail", "want")).takeIf { it.isNotBlank() } ?: why,
    )
}

fun parseAgentPlan(ev: JSONObject?): AgentPlan? {
    if (ev == null) return null
    val type = agentKey(ev.agentStr("type", "event"))
    val typePlan = type.contains("plan")
    val obj = ev.optJSONObject("plan") ?: ev.optJSONObject("planCard") ?: ev.optJSONObject("plan_card")
        ?: (if (typePlan) ev else null)
        ?: return null
    val stepsOut = mutableListOf<AgentPlanStep>()
    val arr = obj.optJSONArray("steps") ?: obj.optJSONArray("items") ?: obj.optJSONArray("tasks")
    if (arr != null) for (i in 0 until arr.length()) {
        when (val item = arr.opt(i)) {
            is String -> if (item.isNotBlank()) stepsOut.add(AgentPlanStep(agentClean(item)))
            is JSONObject -> {
                val title = agentClean(item.agentText("title", "name", "label", "step"))
                val desc = agentClean(item.agentText("description", "detail", "summary"))
                if (title.isNotBlank() || desc.isNotBlank()) stepsOut.add(AgentPlanStep(title.ifBlank { desc }, desc.takeIf { it != title }.orEmpty()))
            }
        }
    }
    val planText = obj.agentText("planText", "plan_text", "markdown", "md", "content", "body", "text")
    val title = agentClean(obj.agentText("title", "name")).ifBlank { agentTxt("خطة العمل", "The plan") }
    val summary = agentClean(obj.agentText("summary", "summaryAr", "description", "note"))
    if (stepsOut.isEmpty() && planText.isBlank() && summary.isBlank()) return null
    if (!typePlan && stepsOut.isEmpty() && planText.isBlank()) return null
    return AgentPlan(
        title = title,
        summary = summary,
        steps = stepsOut.take(20),
        planText = planText,
        state = agentKey(obj.agentText("state", "status")).takeIf {
            it in setOf("proposed", "approved", "cancelled", "canceled", "editing")
        }?.replace("canceled", "cancelled") ?: "proposed",
        note = agentClean(obj.agentText("noteAr", "note", "noteEn")),
    )
}

fun parseAgentRewindPoints(ev: JSONObject?): List<AgentRewindPoint> {
    if (ev == null) return emptyList()
    val type = agentKey(ev.agentStr("type", "event"))
    val checkpoint = ev.optJSONObject("checkpoint") ?: if (type == "checkpoint" || type.startsWith("checkpoint.")) ev else null
    val arr = checkpoint?.optJSONArray("points") ?: ev.optJSONArray("rewindPoints") ?: ev.optJSONArray("rewind_points") ?: return emptyList()
    val out = mutableListOf<AgentRewindPoint>()
    for (i in 0 until arr.length()) {
        when (val item = arr.opt(i)) {
            is String -> if (item.isNotBlank()) out.add(AgentRewindPoint("point_$i", agentClean(item), 0L, 0))
            is JSONObject -> {
                val prompt = agentClean(item.agentText("prompt", "title", "label", "text", "message"))
                if (prompt.isBlank()) continue
                out.add(
                    AgentRewindPoint(
                        id = item.agentStr("id", "pointId", "point_id").ifBlank { "point_$i" },
                        prompt = prompt,
                        at = item.agentLong("at", "createdAt", "timestamp", "ts") ?: 0L,
                        files = item.agentInt("files", "fileCount", "file_count", "changedFiles") ?: 0,
                    ),
                )
            }
        }
    }
    return out.takeLast(40)
}

fun parseAgentCompactionNotice(ev: JSONObject?): AgentNotice? {
    if (ev == null) return null
    val type = agentKey(ev.agentStr("type", "event"))
    val typeCompact = type.contains("compact")
    val obj = ev.optJSONObject("sessionCompaction") ?: ev.optJSONObject("compaction")
        ?: if (typeCompact) ev else null
    val hinted = typeCompact || ev.optBoolean("compacted", false) || ev.optBoolean("wasCompacted", false)
    if (!hinted) return null
    val text = agentClean(
        obj?.agentText("noticeAr", "notice", "messageAr", "message", "summaryAr", "summary")
            ?: ev.agentText("noticeAr", "notice", "messageAr", "message"),
    ).ifBlank { agentTxt("تم اختصار المحادثة لتوفير المساحة", "The conversation was shortened to save space") }
    return AgentNotice(text, obj?.agentLong("at", "timestamp", "ts") ?: System.currentTimeMillis())
}

// ── Live feed ────────────────────────────────────────────────────────────────

/**
 * Folds stream events into the surfaces. The chat handlers call [ingest] with the same
 * event objects they already process for text/usage, so no extra socket is opened.
 */
class AgentActivityFeed {
    val rows = mutableStateListOf<AgentToolRow>()
    val diffs = mutableStateListOf<AgentDiffFile>()
    val approvals = mutableStateListOf<AgentExecApproval>()
    var plan by mutableStateOf<AgentPlan?>(null); private set
    var rewindPoints by mutableStateOf<List<AgentRewindPoint>>(emptyList()); private set
    var notice by mutableStateOf<AgentNotice?>(null); private set

    val hasContent: Boolean
        get() = rows.isNotEmpty() || diffs.isNotEmpty() || approvals.isNotEmpty() ||
            plan != null || rewindPoints.isNotEmpty() || notice != null

    fun clear() {
        rows.clear(); diffs.clear(); approvals.clear()
        plan = null; rewindPoints = emptyList(); notice = null
    }

    fun ingest(ev: JSONObject) {
        val type = agentKey(ev.agentStr("type", "event"))
        val now = System.currentTimeMillis()

        // 1) Tool call / tool result / step progress.
        val toolObj = ev.optJSONObject("tool") ?: ev.optJSONObject("toolCall") ?: ev.optJSONObject("toolActivity")
        val toolName = (toolObj?.agentText("name", "toolName", "tool", "title") ?: "")
            .ifBlank { ev.agentText("toolName", "tool", "name") }
        val hasTool = toolName.isNotBlank() && (
            toolObj != null || type.contains("tool") || type.contains("step") || ev.has("toolName")
            )
        if (hasTool) ingestTool(ev, toolObj, toolName, type, now)

        // 2) File-edit diffs.
        val parsedDiffs = parseAgentDiffFiles(ev)
        if (parsedDiffs.isNotEmpty()) {
            parsedDiffs.forEach { d ->
                val i = diffs.indexOfFirst { it.path == d.path }
                if (i >= 0) diffs[i] = d else diffs.add(d)
            }
            while (diffs.size > 12) diffs.removeAt(0)
        }

        // 3) Exec approval card.
        parseAgentExecApproval(ev)?.let { card ->
            val i = approvals.indexOfFirst { it.id == card.id }
            if (i >= 0) approvals[i] = card else approvals.add(card)
            while (approvals.size > 6) approvals.removeAt(0)
            val toolId = card.id
            val ri = rows.indexOfFirst { it.id == toolId }
            if (ri >= 0) rows[ri] = rows[ri].copy(status = AgentToolStatus.WAITING_APPROVAL)
        }

        // 4) Plan card.
        parseAgentPlan(ev)?.let { plan = it }

        // 5) Checkpoint / rewind points.
        val points = parseAgentRewindPoints(ev)
        if (points.isNotEmpty()) rewindPoints = points

        // 6) Compaction notice (short chip only; no usage meter).
        parseAgentCompactionNotice(ev)?.let { notice = it }
    }

    private fun ingestTool(ev: JSONObject, toolObj: JSONObject?, name: String, type: String, now: Long) {
        val callId = toolObj?.agentStr("id", "callId", "call_id", "toolCallId")
            ?.ifBlank { null }
            ?: ev.agentStr("callId", "call_id", "toolCallId", "tool_call_id", "id").ifBlank { null }
        val id = callId ?: "$name@${now / 1000}"
        val kind = (toolObj?.agentText("kind", "toolKind", "type") ?: "")
            .ifBlank { ev.agentText("toolKind", "kind") }
        val hint = (toolObj?.agentText("title", "label", "intent", "summary") ?: "")
            .ifBlank { ev.agentText("title", "label", "intent", "summary") }
        val detail = agentClean(
            (toolObj?.agentText("detail", "description", "input", "summary") ?: "")
                .ifBlank { ev.agentText("detail", "statusMessage", "message", "summary", "activity") },
        )
        val ok = when {
            ev.has("ok") -> ev.optBoolean("ok", true)
            toolObj?.has("ok") == true -> toolObj.optBoolean("ok", true)
            else -> null
        }
        val status = parseAgentToolStatus(
            raw = agentStrFirst(ev, toolObj, "status", "state", "phase"),
            ok = ok,
            type = type,
        )
        val command = (toolObj?.agentText("command", "cmd") ?: "")
            .ifBlank { ev.agentText("command", "cmd") }.takeIf { it.isNotBlank() }
        val path = (toolObj?.agentText("path", "file", "target") ?: "")
            .ifBlank { ev.agentText("path", "file", "target") }.takeIf { it.isNotBlank() }
        val output = agentClean(
            (toolObj?.agentText("output", "result", "stdout", "summaryAr") ?: "")
                .ifBlank { ev.agentText("output", "result", "stdout", "summaryAr") },
        ).takeIf { it.isNotBlank() }

        val existing = rows.indexOfFirst { it.id == id }
        if (existing >= 0) {
            rows[existing] = rows[existing].copy(
                toolName = name,
                kind = kind.ifBlank { rows[existing].kind },
                titleHint = hint.ifBlank { rows[existing].titleHint },
                detail = detail.ifBlank { rows[existing].detail },
                status = status,
                command = command ?: rows[existing].command,
                path = path ?: rows[existing].path,
                output = output ?: rows[existing].output,
                endedAt = if (status != AgentToolStatus.RUNNING && status != AgentToolStatus.WAITING_APPROVAL) now else null,
            )
        } else {
            // A fresh call closes the previous active row of the same tool.
            for (i in rows.indices) {
                val row = rows[i]
                if (row.toolName == name && row.status == AgentToolStatus.RUNNING) {
                    rows[i] = row.copy(status = AgentToolStatus.DONE, endedAt = now)
                }
            }
            rows.add(
                AgentToolRow(
                    id = id,
                    toolName = name,
                    kind = kind,
                    titleHint = hint,
                    detail = detail,
                    status = status,
                    command = command,
                    path = path,
                    output = output,
                    startedAt = now,
                    endedAt = if (status == AgentToolStatus.DONE || status == AgentToolStatus.FAILED) now else null,
                ),
            )
            while (rows.size > 40) rows.removeAt(0)
        }
    }

    data class ApprovalSnapshot(
        val id: String,
        val prevDecided: AgentApprovalChoice?,
        val prevRowStatus: AgentToolStatus?,
        val prevRowEndedAt: Long?,
    )

    fun decideApproval(id: String, choice: AgentApprovalChoice) {
        val i = approvals.indexOfFirst { it.id == id }
        if (i >= 0) approvals[i] = approvals[i].copy(decided = choice)
        val ri = rows.indexOfFirst { it.id == id }
        if (ri >= 0) rows[ri] = rows[ri].copy(
            status = if (choice == AgentApprovalChoice.DENY) AgentToolStatus.FAILED else AgentToolStatus.RUNNING,
            endedAt = if (choice == AgentApprovalChoice.DENY) System.currentTimeMillis() else null,
        )
    }

    fun decideApprovalWithSnapshot(id: String, choice: AgentApprovalChoice): ApprovalSnapshot {
        val prevDecided = approvals.firstOrNull { it.id == id }?.decided
        val prevRow = rows.firstOrNull { it.id == id }
        val snap = ApprovalSnapshot(id, prevDecided, prevRow?.status, prevRow?.endedAt)
        decideApproval(id, choice)
        return snap
    }

    fun restoreApproval(snapshot: ApprovalSnapshot) {
        val i = approvals.indexOfFirst { it.id == snapshot.id }
        if (i >= 0) approvals[i] = approvals[i].copy(decided = snapshot.prevDecided)
        val ri = rows.indexOfFirst { it.id == snapshot.id }
        if (ri >= 0 && snapshot.prevRowStatus != null) {
            rows[ri] = rows[ri].copy(status = snapshot.prevRowStatus, endedAt = snapshot.prevRowEndedAt)
        }
    }

    fun decidePlan(state: String, note: String = "") {
        plan = plan?.copy(state = state, note = note)
    }

    fun editPlan(text: String) {
        plan = plan?.copy(planText = text, state = "proposed")
    }

    fun restorePlan(previous: AgentPlan?) {
        plan = previous
    }

    fun addNotice(text: String) {
        notice = AgentNotice(agentClean(text))
    }

    companion object {
        /** Debug preview / screenshot fixture with all four surfaces populated. */
        fun sample(): AgentActivityFeed = AgentActivityFeed().apply {
            rows.addAll(
                listOf(
                    AgentToolRow(
                        id = "tool_1",
                        toolName = "read_file",
                        detail = "src/app/page.tsx",
                        status = AgentToolStatus.DONE,
                        path = "src/app/page.tsx",
                        startedAt = System.currentTimeMillis() - 12_000,
                        endedAt = System.currentTimeMillis() - 11_000,
                    ),
                    AgentToolRow(
                        id = "tool_2",
                        toolName = "apply_patch",
                        detail = "src/components/Header.tsx",
                        status = AgentToolStatus.DONE,
                        path = "src/components/Header.tsx",
                        startedAt = System.currentTimeMillis() - 9_000,
                        endedAt = System.currentTimeMillis() - 7_000,
                    ),
                    AgentToolRow(
                        id = "tool_3",
                        toolName = "shell",
                        detail = "npm run build",
                        status = AgentToolStatus.RUNNING,
                        command = "npm run build",
                        startedAt = System.currentTimeMillis() - 5_000,
                    ),
                ),
            )
            parseAgentDiffFiles(
                JSONObject(
                    """{"path":"src/components/Header.tsx","additions":4,"deletions":2,
                    "unified":"--- a/src/components/Header.tsx\n+++ b/src/components/Header.tsx\n@@ -12,7 +12,9 @@\n <header className=\"site-header\">\n-  <h1>Old title</h1>\n+  {/* العنوان العربي */}\n+  <h1>قهوة الحارة</h1>\n   <nav>\n     <a href=\"/\">الرئيسية</a>\n   </nav>\n </header>"}""",
                ),
            ).forEach { diffs.add(it) }
            approvals.add(
                AgentExecApproval(
                    id = "appr_preview",
                    summary = "الأمر ينتظر موافقتك",
                    why = "هذا الأمر يعدّل ملفات المشروع داخل مساحة العمل.",
                    command = "npm run build",
                    details = "الأمر: npm run build",
                ),
            )
            plan = AgentPlan(
                title = "خطة تنفيذ صفحة القائمة",
                summary = "نضيف صفحة قائمة عربية RTL ونربطها بالتنقل.",
                steps = listOf(
                    AgentPlanStep("قراءة الملفات", "فحص بنية المشروع الحالية"),
                    AgentPlanStep("إضافة الصفحة", "بناء صفحة القائمة مع RTL"),
                    AgentPlanStep("التحقق", "تشغيل البناء وفحص النتيجة"),
                ),
                planText = "1. قراءة الملفات\n2. إضافة الصفحة\n3. التحقق",
                state = "proposed",
            )
            rewindPoints = listOf(
                AgentRewindPoint("point_1", "أضف صفحة القائمة", System.currentTimeMillis() - 60_000, 2),
                AgentRewindPoint("point_2", "عدّل لون الترويسة", System.currentTimeMillis() - 30_000, 1),
            )
            notice = AgentNotice("تم اختصار المحادثة لتوفير المساحة")
        }
    }
}

private fun agentStrFirst(ev: JSONObject, toolObj: JSONObject?, vararg keys: String): String {
    toolObj?.agentStr(*keys)?.takeIf { it.isNotBlank() }?.let { return it }
    return ev.agentStr(*keys)
}

// ── Network decisions (best effort, fail closed) ─────────────────────────────

object AgentToolApi {
    internal fun approvalPaths(id: String): List<String> {
        val safeId = java.net.URLEncoder.encode(id.trim(), "UTF-8").replace("+", "%20")
        return listOf("/api/bot/approvals/$safeId", "/api/exec/approvals/$safeId", "/api/agent/approvals/$safeId")
    }

    internal fun approvalBody(path: String, choice: AgentApprovalChoice): JSONObject =
        if (path.startsWith("/api/bot/approvals/")) {
            JSONObject()
                .put("decision", if (choice == AgentApprovalChoice.DENY) "deny" else "approve")
                .put("choice", choice.wire)
                .put("scope", choice.wire)
        } else {
            JSONObject().put("decision", choice.wire).put("choice", choice.wire)
        }

    /** Posts an exec approval decision; tries the live bot approvals route first, then agent/exec routes. */
    suspend fun decideApproval(id: String, choice: AgentApprovalChoice): Boolean {
        if (id.isBlank()) return false
        for (path in approvalPaths(id)) {
            if (runCatching { Backend.call(path, approvalBody(path, choice)) }.isSuccess) return true
        }
        return false
    }

    suspend fun decidePlan(plan: AgentPlan, state: String, editedText: String = ""): Boolean {
        val body = JSONObject()
            .put("state", state)
            .put("planText", editedText.ifBlank { plan.planText })
        val paths = listOf("/api/agent/plan/decision", "/api/agent/plan")
        for (path in paths) {
            if (runCatching { Backend.call(path, body) }.isSuccess) return true
        }
        return false
    }

    suspend fun rewind(pointId: String): Boolean {
        if (pointId.isBlank()) return false
        val body = JSONObject().put("pointId", pointId).put("confirm", true)
        val paths = listOf("/api/checkpoints/rewind", "/api/agent/checkpoints/rewind")
        for (path in paths) {
            if (runCatching { Backend.call(path, body) }.isSuccess) return true
        }
        return false
    }
}

/** Shared wired AgentTranscriptSection that rolls back optimistic feed mutations and informs the user when the server call fails. */
@Composable
fun BoundAgentTranscriptSection(
    feed: AgentActivityFeed,
    flags: AgentUiFlagsSnapshot,
    preview: Boolean,
    scope: kotlinx.coroutines.CoroutineScope,
    ctx: android.content.Context,
) {
    AgentTranscriptSection(
        feed = feed,
        flags = flags,
        onApprovalDecision = { approval, choice ->
            val snap = feed.decideApprovalWithSnapshot(approval.id, choice)
            if (!preview) scope.launch {
                if (!AgentToolApi.decideApproval(approval.id, choice)) {
                    feed.restoreApproval(snap)
                    android.widget.Toast.makeText(
                        ctx,
                        if (Lang.en) "Could not send the decision right now." else "تعذّر إرسال قرارك حالياً.",
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        },
        onPlanApprove = { p, text ->
            val prev = feed.plan
            feed.decidePlan("approved")
            if (!preview) scope.launch {
                if (!AgentToolApi.decidePlan(p, "approved", text)) {
                    feed.restorePlan(prev)
                    android.widget.Toast.makeText(
                        ctx,
                        if (Lang.en) "Could not submit the plan decision right now." else "تعذّر اعتماد الخطة حالياً.",
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        },
        onPlanEdit = { p, text ->
            val prev = feed.plan
            feed.editPlan(text)
            if (!preview) scope.launch {
                if (!AgentToolApi.decidePlan(p, "editing", text)) {
                    feed.restorePlan(prev)
                    android.widget.Toast.makeText(
                        ctx,
                        if (Lang.en) "Could not save plan edits right now." else "تعذّر حفظ تعديل الخطة حالياً.",
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        },
        onPlanCancel = { p ->
            val prev = feed.plan
            feed.decidePlan("cancelled")
            if (!preview) scope.launch {
                if (!AgentToolApi.decidePlan(p, "cancelled")) {
                    feed.restorePlan(prev)
                    android.widget.Toast.makeText(
                        ctx,
                        if (Lang.en) "Could not cancel the plan right now." else "تعذّر إلغاء الخطة حالياً.",
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        },
        onRewind = { point ->
            if (!preview) scope.launch {
                if (!AgentToolApi.rewind(point.id)) {
                    android.widget.Toast.makeText(
                        ctx,
                        if (Lang.en) "Rewind isn't available for this session yet." else "التراجع غير متاح لهذه الجلسة بعد.",
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        },
    )
}

// ── Compose surfaces ─────────────────────────────────────────────────────────

private data class AgentColors(
    val card: Color,
    val well: Color,
    val line: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val ok: Color,
    val bad: Color,
    val warn: Color,
)

@Composable
private fun agentColors(onDark: Boolean = false): AgentColors = if (onDark) {
    AgentColors(
        card = Color(0xFF161619),
        well = Color(0xFF1F1F24),
        line = Color.White.copy(alpha = 0.12f),
        ink = Color(0xFFF4F4F5),
        muted = Color.White.copy(alpha = 0.64f),
        accent = Color(0xFF8B9DFF),
        ok = Color(0xFF34D399),
        bad = Color(0xFFF87171),
        warn = Color(0xFFFBBF24),
    )
} else {
    AgentColors(
        card = Tile,
        well = Field,
        line = Line,
        ink = Ink,
        muted = Muted,
        accent = Accent,
        ok = Color(0xFF059669),
        bad = MaterialTheme.colorScheme.error,
        warn = Color(0xFFB45309),
    )
}

private fun agentStatusColor(status: AgentToolStatus, c: AgentColors): Color = when (status) {
    AgentToolStatus.RUNNING -> c.accent
    AgentToolStatus.DONE -> c.ok
    AgentToolStatus.FAILED -> c.bad
    AgentToolStatus.WAITING_APPROVAL -> c.warn
}

private fun agentToolIcon(toolName: String): ImageVector {
    val k = agentKey(toolName)
    return when {
        k in setOf("shell", "bash", "exec", "run_command", "terminal") -> Icons.Outlined.Terminal
        k in setOf("apply_patch", "applypatch", "edit_file", "write_file", "str_replace", "patch") -> Icons.Outlined.Build
        k in setOf("read_file", "open_file", "view_file", "list_files") -> Icons.Outlined.Description
        k in setOf("search", "grep", "find", "web_search") -> Icons.Outlined.FolderOpen
        else -> Icons.Outlined.Build
    }
}

@Composable
fun AgentToolRowView(
    row: AgentToolRow,
    modifier: Modifier = Modifier,
    onDark: Boolean = false,
) {
    val c = agentColors(onDark)
    var open by remember(row.id) { mutableStateOf(false) }
    val statusColor = agentStatusColor(row.status, c)
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { open = !open }
            .testTag("agent-tool-row"),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                if (row.status == AgentToolStatus.RUNNING) {
                    CircularProgressIndicator(
                        Modifier.size(13.dp),
                        strokeWidth = 1.6.dp,
                        color = statusColor,
                    )
                } else {
                    Icon(
                        when (row.status) {
                            AgentToolStatus.DONE -> Icons.Outlined.CheckCircle
                            AgentToolStatus.FAILED -> Icons.Outlined.ErrorOutline
                            AgentToolStatus.WAITING_APPROVAL -> Icons.Outlined.HourglassTop
                            AgentToolStatus.RUNNING -> Icons.Outlined.Build
                        },
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        row.title(),
                        color = c.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        agentToolStatusLabel(row.status),
                        color = statusColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                val sub = row.detail.ifBlank { row.path.orEmpty() }
                if (sub.isNotBlank()) {
                    Text(
                        sub,
                        color = c.muted,
                        fontSize = 11.5.sp,
                        maxLines = if (open) 6 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (open) agentTxt("طيّ التفاصيل", "Collapse details") else agentTxt("عرض التفاصيل", "Show details"),
                tint = c.muted,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = open) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.well)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!row.command.isNullOrBlank()) AgentCodeLine(row.command!!, c, prefix = "$")
                if (!row.path.isNullOrBlank() && row.path != row.detail) AgentCodeLine(row.path!!, c)
                if (!row.output.isNullOrBlank()) {
                    Text(
                        row.output!!.take(1600),
                        color = c.muted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        fontFamily = FontFamily.Monospace,
                        style = TextStyle(textDirection = TextDirection.Ltr),
                    )
                }
                if (row.command.isNullOrBlank() && row.path.isNullOrBlank() && row.output.isNullOrBlank()) {
                    Text(agentTxt("لا تفاصيل إضافية لهذه الخطوة.", "No extra details for this step."), color = c.muted, fontSize = 11.5.sp)
                }
            }
        }
    }
}

@Composable
private fun AgentCodeLine(text: String, c: AgentColors, prefix: String = "") {
    Text(
        prefix + text,
        color = c.ink,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontFamily = FontFamily.Monospace,
        style = TextStyle(textDirection = TextDirection.Ltr),
        textAlign = TextAlign.Start,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    )
}

/** Compact strip used by the computer screen; rows only, no diffs or plan. */
@Composable
fun AgentToolRowsStrip(
    rows: List<AgentToolRow>,
    modifier: Modifier = Modifier,
    onDark: Boolean = true,
) {
    if (rows.isEmpty()) return
    val c = agentColors(onDark)
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("agent-tools-section"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        rows.takeLast(4).forEach { row -> AgentToolRowView(row, onDark = onDark) }
    }
}

@Composable
fun AgentDiffCard(
    file: AgentDiffFile,
    modifier: Modifier = Modifier,
    onDark: Boolean = false,
) {
    val c = agentColors(onDark)
    var open by remember(file.path) { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.card)
            .border(1.dp, c.line, RoundedCornerShape(14.dp))
            .testTag("agent-diff-card"),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { open = !open }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("agent-diff-toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Description, null, Modifier.size(16.dp), tint = c.muted)
            Column(Modifier.weight(1f)) {
                Text(
                    file.path,
                    color = c.ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    style = TextStyle(textDirection = TextDirection.Ltr),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (file.deleted) agentTxt("ملف محذوف", "File deleted")
                    else if (file.added) agentTxt("ملف جديد", "New file")
                    else agentTxt("تعديل ملف", "File edit"),
                    color = c.muted,
                    fontSize = 10.5.sp,
                )
            }
            Text("+${file.additions}", color = c.ok, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Text("−${file.deletions}", color = c.bad, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Icon(
                if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (open) agentTxt("طيّ الفرق", "Collapse diff") else agentTxt("عرض الفرق", "Show diff"),
                tint = c.muted,
                modifier = Modifier.size(18.dp),
            )
        }
        if (file.noteAr.isNotBlank() || file.noteEn.isNotBlank()) {
            Text(
                if (Lang.en) file.noteEn.ifBlank { file.noteAr } else file.noteAr.ifBlank { file.noteEn },
                color = c.muted,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            )
        }
        AnimatedVisibility(visible = open) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.well)
                    .padding(vertical = 6.dp),
            ) {
                file.lines.forEach { line ->
                    val tint = when (line.kind) {
                        AgentDiffLineKind.ADDED -> c.ok
                        AgentDiffLineKind.REMOVED -> c.bad
                        AgentDiffLineKind.HUNK -> c.accent
                        AgentDiffLineKind.HEADER -> c.muted
                        AgentDiffLineKind.CONTEXT -> c.ink
                    }
                    Text(
                        line.text.ifEmpty { " " },
                        color = tint,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        fontFamily = FontFamily.Monospace,
                        style = TextStyle(textDirection = TextDirection.Ltr),
                        textAlign = TextAlign.Start,
                        softWrap = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                when (line.kind) {
                                    AgentDiffLineKind.ADDED -> c.ok.copy(alpha = 0.10f)
                                    AgentDiffLineKind.REMOVED -> c.bad.copy(alpha = 0.10f)
                                    else -> Color.Transparent
                                },
                            )
                            .padding(horizontal = 8.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun AgentApprovalCard(
    approval: AgentExecApproval,
    modifier: Modifier = Modifier,
    onDark: Boolean = false,
    onDecision: (AgentApprovalChoice) -> Unit = {},
) {
    val c = agentColors(onDark)
    val decided = approval.decided
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.card)
            .border(1.dp, c.warn.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(14.dp)
            .testTag("agent-approval-card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(c.warn.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Security, null, Modifier.size(16.dp), tint = c.warn) }
            Column(Modifier.weight(1f)) {
                Text(approval.summary, color = c.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (Lang.en) "Naje pauses until you decide." else "ناجي متوقف لحد ما تقرّر.",
                    color = c.muted,
                    fontSize = 10.5.sp,
                )
            }
        }
        Text(
            approval.why,
            color = c.muted,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )
        approval.command?.let { cmd ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.well)
                    .padding(10.dp),
            ) {
                Text(agentTxt("الأمر", "Command"), color = c.muted, fontSize = 10.sp)
                AgentCodeLine(cmd, c)
            }
        }
        approval.path?.let { path ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.well)
                    .padding(10.dp),
            ) {
                Text(agentTxt("المسار", "Path"), color = c.muted, fontSize = 10.sp)
                AgentCodeLine(path, c)
            }
        }
        if (decided != null) {
            Text(
                when (decided) {
                    AgentApprovalChoice.ONCE -> agentTxt("تم السماح مرة واحدة", "Allowed once")
                    AgentApprovalChoice.PROJECT -> agentTxt("تم السماح دائماً في هذا المشروع", "Always allowed in this project")
                    AgentApprovalChoice.DENY -> agentTxt("تم الرفض", "Denied")
                },
                color = if (decided == AgentApprovalChoice.DENY) c.bad else c.ok,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        } else {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { onDecision(AgentApprovalChoice.ONCE) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) { Text(AgentApprovalChoice.ONCE.label(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                OutlinedButton(
                    onClick = { onDecision(AgentApprovalChoice.PROJECT) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) { Text(AgentApprovalChoice.PROJECT.label(), fontSize = 12.sp) }
                TextButton(
                    onClick = { onDecision(AgentApprovalChoice.DENY) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                ) { Text(AgentApprovalChoice.DENY.label(), color = c.bad, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
fun AgentPlanCard(
    plan: AgentPlan,
    modifier: Modifier = Modifier,
    onDark: Boolean = false,
    onApprove: (String) -> Unit = {},
    onEdit: (String) -> Unit = {},
    onCancel: () -> Unit = {},
) {
    val c = agentColors(onDark)
    var editing by remember(plan.state) { mutableStateOf(false) }
    var draft by remember(plan.planText) { mutableStateOf(plan.planText.ifBlank { plan.summary }) }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.card)
            .border(1.dp, c.accent.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
            .padding(14.dp)
            .animateContentSize()
            .testTag("agent-plan-card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(c.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp), tint = c.accent) }
            Column(Modifier.weight(1f)) {
                Text(plan.title, color = c.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                Text(
                    when (plan.state) {
                        "approved" -> agentTxt("تم اعتماد الخطة", "Plan approved")
                        "cancelled" -> agentTxt("أُلغيت الخطة", "Plan cancelled")
                        else -> agentTxt("خطة تنتظر اعتمادك", "Plan waiting for your approval")
                    },
                    color = when (plan.state) {
                        "approved" -> c.ok
                        "cancelled" -> c.muted
                        else -> c.accent
                    },
                    fontSize = 10.5.sp,
                )
            }
        }
        if (plan.summary.isNotBlank() && !editing) {
            Text(
                plan.summary,
                color = c.muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
        if (editing) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 18.sp),
                label = { Text(agentTxt("نص الخطة", "Plan text"), fontSize = 11.sp) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { editing = false; onEdit(draft) },
                    shape = RoundedCornerShape(10.dp),
                ) { Text(agentTxt("حفظ التعديل", "Save changes"), fontSize = 12.sp) }
                TextButton(onClick = { editing = false }) { Text(agentTxt("إلغاء", "Cancel"), fontSize = 12.sp) }
            }
        } else {
            plan.steps.take(8).forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Text(
                        "${index + 1}.",
                        color = c.accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(step.title, color = c.ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        if (step.description.isNotBlank() && step.description != step.title) {
                            Text(step.description, color = c.muted, fontSize = 11.sp)
                        }
                    }
                }
            }
            if (plan.steps.isEmpty() && plan.planText.isNotBlank()) {
                Text(
                    plan.planText.take(2400),
                    color = c.ink,
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                )
            }
            if (plan.state == "proposed" || plan.state == "editing") {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { onApprove(draft) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) { Text(agentTxt("اعتماد وابدأ", "Approve and start"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    OutlinedButton(
                        onClick = { editing = true; draft = plan.planText.ifBlank { plan.summary } },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) { Text(agentTxt("عدّل", "Edit"), fontSize = 12.sp) }
                    TextButton(onClick = onCancel) { Text(agentTxt("إلغاء", "Cancel"), color = c.muted, fontSize = 12.sp) }
                }
            }
        }
        if (plan.note.isNotBlank()) {
            Text(plan.note, color = c.muted, fontSize = 11.sp)
        }
    }
}

@Composable
fun AgentCompactChip(notice: AgentNotice, modifier: Modifier = Modifier, onDark: Boolean = false) {
    val c = agentColors(onDark)
    Row(
        modifier
            .clip(CircleShape)
            .background(c.well)
            .border(1.dp, c.line, CircleShape)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("agent-compact-chip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Outlined.HourglassTop, null, Modifier.size(13.dp), tint = c.muted)
        Text(notice.text, color = c.muted, fontSize = 11.sp, maxLines = 2)
    }
}

/** Rewind sheet: one row per user prompt, with a confirm dialog that states files are restored too. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentRewindSheet(
    points: List<AgentRewindPoint>,
    onDismiss: () -> Unit,
    onDark: Boolean = false,
    onRewind: (AgentRewindPoint) -> Unit = {},
) {
    val c = agentColors(onDark)
    var confirm by remember { mutableStateOf<AgentRewindPoint?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.card, dragHandle = { NajeGrabber() }) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .testTag("agent-rewind-sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(agentTxt("نقاط الاستعادة", "Rewind points"), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                agentTxt(
                    "اختر طلباً للرجوع إليه. منرجّع المحادثة ومنستعيد ملفات هذه الجلسة اللي تغيّرت بعده.",
                    "Pick a prompt to return to. The conversation goes back and this session's file edits are restored.",
                ),
                color = c.muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            if (points.isEmpty()) {
                Text(agentTxt("ما في نقاط استعادة لهالجلسة بعد.", "No rewind points for this session yet."), color = c.muted, fontSize = 12.sp)
            } else {
                points.asReversed().take(12).forEach { point ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.well)
                            .clickable { confirm = point }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.Undo, null, Modifier.size(16.dp), tint = c.accent)
                        Column(Modifier.weight(1f)) {
                            Text(point.prompt, color = c.ink, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (point.files > 0) {
                                Text(
                                    if (Lang.en) "${point.files} changed files" else "${point.files} ملفات تغيّرت",
                                    color = c.muted,
                                    fontSize = 10.5.sp,
                                )
                            }
                        }
                        Text(agentTxt("تراجع", "Rewind"), color = c.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.size(4.dp))
        }
    }
    confirm?.let { point ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(agentTxt("تأكيد التراجع", "Confirm rewind"), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    agentTxt(
                        "رح نرجّع المحادثة لنقطة «${point.prompt}»، ومنستعيد كمان ملفات هذه الجلسة اللي تغيّرت بعدها. الملفات اللي عدّلتها أنت من برّا ناجي ما رح تنلمس.",
                        "The conversation will return to “${point.prompt}”, and this session's files changed after it will be restored too. Files you edited outside Naje are left alone.",
                    ),
                )
            },
            confirmButton = {
                TextButton({
                    confirm = null
                    onRewind(point)
                }) { Text(agentTxt("تراجع", "Rewind"), fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton({ confirm = null }) { Text(agentTxt("إلغاء", "Cancel")) } },
            containerColor = c.card,
            titleContentColor = c.ink,
            textContentColor = c.muted,
        )
    }
}

/**
 * The whole transcript section. Hidden entirely when every server flag is off, so
 * existing users see no change. Contains no token/cost meter (owner t992u).
 */
@Composable
fun AgentTranscriptSection(
    feed: AgentActivityFeed,
    modifier: Modifier = Modifier,
    flags: AgentUiFlagsSnapshot = AgentUiFlags.snapshot(),
    onApprovalDecision: (AgentExecApproval, AgentApprovalChoice) -> Unit = { _, _ -> },
    onPlanApprove: (AgentPlan, String) -> Unit = { _, _ -> },
    onPlanEdit: (AgentPlan, String) -> Unit = { _, _ -> },
    onPlanCancel: (AgentPlan) -> Unit = {},
    onRewind: (AgentRewindPoint) -> Unit = {},
) {
    if (!flags.anyEnabled || !feed.hasContent) return
    var rewindOpen by remember { mutableStateOf(false) }
    val c = agentColors(false)

    Column(modifier.fillMaxWidth().testTag("agent-tools-section"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (flags.sessionCompaction) feed.notice?.let { notice -> AgentCompactChip(notice) }

        if (feed.rows.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                feed.rows.takeLast(12).forEach { row ->
                    AgentToolRowView(row)
                }
            }
        }

        if (flags.applyPatch && feed.diffs.isNotEmpty()) {
            feed.diffs.takeLast(6).forEach { file -> AgentDiffCard(file) }
        }

        if (flags.execApprovals && feed.approvals.isNotEmpty()) {
            feed.approvals.takeLast(4).forEach { approval ->
                AgentApprovalCard(approval, onDecision = { choice -> onApprovalDecision(approval, choice) })
            }
        }

        if (flags.planMode) {
            feed.plan?.let { plan ->
                AgentPlanCard(
                    plan = plan,
                    onApprove = { text -> onPlanApprove(plan, text) },
                    onEdit = { text -> onPlanEdit(plan, text) },
                    onCancel = { onPlanCancel(plan) },
                )
            }
        }

        if (flags.checkpoints && feed.rewindPoints.isNotEmpty()) {
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(c.well)
                    .border(1.dp, c.line, CircleShape)
                    .clickable { rewindOpen = true }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("agent-rewind-entry"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.Undo, null, Modifier.size(14.dp), tint = c.accent)
                Text(
                    if (Lang.en) "Rewind points (${feed.rewindPoints.size})" else "نقاط الاستعادة (${feed.rewindPoints.size})",
                    color = c.ink,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }

    if (rewindOpen) {
        AgentRewindSheet(
            points = feed.rewindPoints,
            onDismiss = { rewindOpen = false },
            onRewind = { point ->
                rewindOpen = false
                onRewind(point)
            },
        )
    }
}
