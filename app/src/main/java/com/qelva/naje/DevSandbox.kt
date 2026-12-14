package com.qelva.naje

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

// ───────────────────────── Backend: /api/developer/run-sandbox (G12-004) ─────────────────────────

/** Runs the attached Developer project workspace in the server sandbox (POST /api/developer/run-sandbox). */
suspend fun Backend.devRunSandbox(workspaceId: String): JSONObject =
    call("/api/developer/run-sandbox", JSONObject().put("workspaceId", workspaceId))

// ───────────────────────── Model Tiers & Thinking Depth (G12-011) ─────────────────────────

data class NajeTierOption(
    val id: String,
    val label: String,
    val descAr: String,
    val descEn: String,
) {
    val desc get() = if (Lang.en) descEn else descAr
}

val NAJE_TIER_OPTIONS = listOf(
    NajeTierOption("lite", "Naje Lite", "سريع وخفيف للأسئلة اليومية", "Fast & light for everyday work"),
    NajeTierOption("core", "Naje Core", "متوازن وذكي لأغلب الشغل", "Balanced & smart for most tasks"),
    NajeTierOption("max", "Naje Max", "أقوى للتحليل والكود المعقّد", "Stronger for deep analysis & code"),
    NajeTierOption("ultra", "Naje Ultra", "أعلى قدرة للمشاريع الكبيرة والدقيقة", "Highest capability for complex projects"),
)

val DEV_TIERS: List<Pair<String, String?>> get() = NAJE_TIER_OPTIONS.map { it.label to it.id }

data class ThinkingOption(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val descAr: String,
    val descEn: String,
) {
    val label get() = if (Lang.en) labelEn else labelAr
    val desc get() = if (Lang.en) descEn else descAr
}

val THINKING_LEVELS = listOf(
    ThinkingOption("low", "خفيف", "Low", "رد سريع بتفكير خفيف", "Quick reply with light thinking"),
    ThinkingOption("medium", "متوسط", "Medium", "توازن حلو بين السرعة والعمق", "Balanced speed and depth"),
    ThinkingOption("high", "عميق", "High", "تفكير أعمق للمسائل الصعبة", "Deeper thinking for tough tasks"),
    ThinkingOption("xhigh", "أقصى عمق", "Max depth", "أعلى قوة تفكير للتحليل والكود المعقّد", "Maximum depth for complex work"),
)

fun thinkingOption(id: String?): ThinkingOption =
    THINKING_LEVELS.firstOrNull { it.id == id } ?: THINKING_LEVELS[1]

fun Prefs.thinkingLevel(c: Context, scope: String): String {
    val v = c.getSharedPreferences("naje", Context.MODE_PRIVATE).getString("thinking_level_$scope", null)
    return if (v in listOf("low", "medium", "high", "xhigh")) v!! else "medium"
}

fun Prefs.setThinkingLevel(c: Context, scope: String, level: String) {
    if (level !in listOf("low", "medium", "high", "xhigh")) return
    c.getSharedPreferences("naje", Context.MODE_PRIVATE).edit().putString("thinking_level_$scope", level).apply()
}

fun devTierChipLabel(tierName: String, thinkingLevel: String): String {
    val t = thinkingOption(thinkingLevel).label
    return "$tierName · $t"
}

fun sourceTierChipLabel(strictLock: Boolean, thinkingLevel: String): String {
    val badge = if (strictLock) {
        if (Lang.en) "Source-locked" else "مقفّل بالمصادر"
    } else {
        if (Lang.en) "Smart access" else "وصول ذكي"
    }
    return "$badge · ${thinkingOption(thinkingLevel).label}"
}

// ───────────────────────── Message Extras: Sandbox & Dev Tool Events (G12-004 / G12-005) ─────────────────────────

data class DevToolEvent(
    val kind: String,       // "patch" | "snapshot" | "read" | "search" | "list" | "sandbox" | "tool"
    val tool: String,
    val path: String = "",
    val summary: String = "",
    val snapshotId: String? = null,
    val status: String = "done",
)

private val msgSandboxResults = mutableStateMapOf<Long, JSONObject>()
private val msgDevEvents = mutableStateMapOf<Long, List<DevToolEvent>>()

fun MsgExtrasStore.setSandboxResult(msgId: Long, data: JSONObject?) {
    if (data != null) msgSandboxResults[msgId] = data
}

fun MsgExtrasStore.sandboxResult(msgId: Long?): JSONObject? =
    msgId?.let { msgSandboxResults[it] }

fun MsgExtrasStore.setDevEvents(msgId: Long, events: List<DevToolEvent>) {
    if (events.isNotEmpty()) msgDevEvents[msgId] = events
}

fun MsgExtrasStore.devEvents(msgId: Long?): List<DevToolEvent>? =
    msgId?.let { msgDevEvents[it] }

// ───────────────────────── Sandbox Parsing & Levantine Errors (G12-004) ─────────────────────────

private fun JSONObject.str(key: String): String =
    if (!has(key) || isNull(key)) "" else optString(key).trim()

private fun extractLogsText(obj: JSONObject, vararg keys: String): String {
    for (k in keys) {
        if (!obj.has(k) || obj.isNull(k)) continue
        val v = obj.opt(k)
        when (v) {
            is String -> if (v.isNotBlank()) return v
            is JSONArray -> {
                val lines = (0 until v.length()).mapNotNull { i ->
                    when (val el = v.opt(i)) {
                        is String -> el
                        is JSONObject -> el.str("text").ifBlank { el.str("message") }.ifBlank { el.str("line") }
                        else -> el?.toString()
                    }?.takeIf { it.isNotBlank() }
                }
                if (lines.isNotEmpty()) return lines.joinToString("\n")
            }
        }
    }
    return ""
}

data class DevSandboxResult(
    val ok: Boolean,
    val status: String,
    val exitCode: Int?,
    val command: String,
    val runtime: String,
    val previewUrl: String,
    val previewHtml: String,
    val stdout: String,
    val stderr: String,
    val durationMs: Long?,
    val summary: String,
    val error: String,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("ok", ok)
        put("status", status)
        exitCode?.let { put("exitCode", it) }
        if (command.isNotBlank()) put("command", command)
        if (runtime.isNotBlank()) put("runtime", runtime)
        if (previewUrl.isNotBlank()) put("previewUrl", previewUrl)
        if (previewHtml.isNotBlank()) put("previewHtml", previewHtml)
        if (stdout.isNotBlank()) put("stdout", stdout)
        if (stderr.isNotBlank()) put("stderr", stderr)
        durationMs?.let { put("durationMs", it) }
        if (summary.isNotBlank()) put("summary", summary)
        if (error.isNotBlank()) put("error", error)
    }
}

fun parseDevSandboxResult(raw: JSONObject): DevSandboxResult {
    val o = raw.optJSONObject("result")
        ?: raw.optJSONObject("sandbox")
        ?: raw.optJSONObject("output")
        ?: raw
    val status = o.str("status").ifBlank { raw.str("status") }.lowercase()
    val exitCode = when {
        o.has("exitCode") && !o.isNull("exitCode") -> o.optInt("exitCode")
        raw.has("exitCode") && !raw.isNull("exitCode") -> raw.optInt("exitCode")
        else -> null
    }
    val error = o.str("error").ifBlank { raw.str("error") }
    val ok = when {
        o.has("ok") -> o.optBoolean("ok")
        o.has("success") -> o.optBoolean("success")
        raw.has("ok") -> raw.optBoolean("ok")
        raw.has("success") -> raw.optBoolean("success")
        exitCode != null -> exitCode == 0
        status in listOf("failed", "error", "timeout", "cancelled") -> false
        error.isNotBlank() -> false
        else -> true
    }
    val command = o.str("command").ifBlank { o.str("detectedCommand") }.ifBlank { o.str("script") }.ifBlank { raw.str("command") }
    val runtime = o.str("runtime").ifBlank { o.str("framework") }.ifBlank { o.str("projectType") }.ifBlank { raw.str("runtime") }
    val previewUrl = o.str("previewUrl").ifBlank { o.str("url") }.ifBlank { o.str("sandboxUrl") }
        .ifBlank { raw.str("previewUrl") }.ifBlank { raw.str("url") }
    val previewHtml = o.str("previewHtml").ifBlank { o.str("html") }.ifBlank { raw.str("previewHtml") }
    val stdout = extractLogsText(o, "stdout", "logs", "combinedLogs", "output", "console")
        .ifBlank { extractLogsText(raw, "stdout", "logs", "combinedLogs") }
    val stderr = extractLogsText(o, "stderr", "errorLogs", "errors")
        .ifBlank { extractLogsText(raw, "stderr", "errorLogs") }
    val durationMs = when {
        o.has("durationMs") && !o.isNull("durationMs") -> o.optLong("durationMs").takeIf { it > 0L }
        o.has("elapsedMs") && !o.isNull("elapsedMs") -> o.optLong("elapsedMs").takeIf { it > 0L }
        raw.has("durationMs") && !raw.isNull("durationMs") -> raw.optLong("durationMs").takeIf { it > 0L }
        else -> null
    }
    val summary = o.str("summary").ifBlank { o.str("message") }.ifBlank { raw.str("summary") }.ifBlank { raw.str("message") }
    return DevSandboxResult(
        ok = ok,
        status = status.ifBlank { if (ok) "completed" else "failed" },
        exitCode = exitCode,
        command = command,
        runtime = runtime,
        previewUrl = previewUrl,
        previewHtml = previewHtml,
        stdout = stdout,
        stderr = stderr,
        durationMs = durationMs,
        summary = summary,
        error = error,
    )
}

fun devSandboxErrorMessage(e: Throwable): String {
    val msg = e.message.orEmpty()
    val code = (e as? ApiError)?.code
    return when {
        code == 404 || msg.contains("workspace", ignoreCase = true) && msg.contains("not found", ignoreCase = true) ->
            if (Lang.en) "Workspace expired or not found — upload the ZIP again."
            else "مساحة المشروع مش موجودة أو انتهت صلاحيتها — ارفع ملف الـ ZIP من جديد."
        msg.contains("timeout", ignoreCase = true) ->
            if (Lang.en) "Sandbox run timed out — check for an infinite loop or heavy build."
            else "طوّل التشغيل بالصندوق الرملي ووقف — تأكّد ما في حلقة لا نهائية أو بناء ثقيل."
        msg.isNotBlank() ->
            if (Lang.en) "Couldn't run the sandbox: ${humanError(e)}"
            else "ما قدرنا نشغّل الصندوق الرملي: ${humanError(e)}"
        else ->
            if (Lang.en) "Couldn't run the project in the sandbox right now — try again."
            else "ما قدرنا نشغّل المشروع بالصندوق الرملي هلق — جرّب كمان مرة."
    }
}

fun previewSandboxSample(): JSONObject = DevSandboxResult(
    ok = true,
    status = "completed",
    exitCode = 0,
    command = "npm run build",
    runtime = "vite",
    previewUrl = "https://naje.qelva.site",
    previewHtml = "",
    stdout = "vite v5.4.1 building for production...\n✓ 42 modules transformed.\ndist/index.html   0.48 kB\ndist/assets/index.js  148.20 kB\n✓ built in 1.84s",
    stderr = "",
    durationMs = 1840L,
    summary = if (Lang.en) "Project built and started cleanly in the sandbox." else "المشروع انبنى واشتغل بالصندوق الرملي بدون أخطاء.",
    error = "",
).toJson()

// ───────────────────────── Developer Project Tools SSE Helpers (G12-005) ─────────────────────────

fun localizedDevToolName(rawName: String, path: String = "", query: String = ""): String {
    val p = path.substringAfterLast('/').ifBlank { path }
    return when (rawName) {
        "list_project_files" ->
            if (Lang.en) "Listing project files" else "عم بستعرض ملفات المشروع"
        "search_project_files" ->
            if (Lang.en) (if (query.isNotBlank()) "Searching \"$query\"" else "Searching project files")
            else (if (query.isNotBlank()) "عم بدوّر على \"$query\"" else "عم بدوّر بملفات المشروع")
        "read_project_file" ->
            if (Lang.en) (if (p.isNotBlank()) "Reading $p" else "Reading project file")
            else (if (p.isNotBlank()) "عم بقرأ $p" else "عم بقرأ ملف بالمشروع")
        "apply_file_patch" ->
            if (Lang.en) (if (p.isNotBlank()) "Patching $p" else "Applying file patch")
            else (if (p.isNotBlank()) "عم بطبّق تعديل على $p" else "عم بطبّق تعديل على ملف")
        "run_sandbox" ->
            if (Lang.en) "Running project in sandbox" else "عم بشغّل المشروع بالصندوق الرملي"
        else ->
            rawName.replace('_', ' ')
    }
}

fun formatDevToolLabel(ev: JSONObject, isDev: Boolean): String {
    val taObj = ev.optJSONObject("toolActivity") ?: ev.optJSONObject("toolCall") ?: ev.optJSONObject("toolEvent")
    if (taObj != null) {
        val rawName = taObj.str("name").ifBlank { taObj.str("tool") }
        val path = taObj.str("path").ifBlank { taObj.str("filePath") }
        val query = taObj.str("query").ifBlank { taObj.str("pattern") }
        val lbl = taObj.str("label")
        val det = taObj.str("detail")
        val isKnownDev = rawName in listOf("list_project_files", "search_project_files", "read_project_file", "apply_file_patch", "run_sandbox")
        val base = when {
            lbl.isNotBlank() && lbl != rawName -> lbl
            isDev && isKnownDev -> localizedDevToolName(rawName, path, query)
            lbl.isNotBlank() -> lbl
            rawName.isNotBlank() -> localizedDevToolName(rawName, path, query)
            else -> ""
        }
        return if (det.isNotBlank() && !base.contains(det)) "$base: $det" else base
    }
    val plain = ev.str("toolActivity")
    if (plain.isNotBlank()) {
        return if (isDev && plain in listOf("list_project_files", "search_project_files", "read_project_file", "apply_file_patch", "run_sandbox")) {
            localizedDevToolName(plain)
        } else plain
    }
    return ""
}

fun extractDevToolEvents(ev: JSONObject): List<DevToolEvent> {
    val out = mutableListOf<DevToolEvent>()

    fun addFromToolObj(o: JSONObject) {
        val name = o.str("name").ifBlank { o.str("tool") }
        val path = o.str("path").ifBlank { o.str("filePath") }
        val query = o.str("query").ifBlank { o.str("pattern") }
        val snapId = o.str("snapshotId").takeIf { it.isNotBlank() }
        val status = o.str("status").ifBlank { "done" }
        val summary = o.str("summary").ifBlank { o.str("detail") }.ifBlank { o.str("label") }
        val kind = when (name) {
            "apply_file_patch" -> "patch"
            "read_project_file" -> "read"
            "search_project_files" -> "search"
            "list_project_files" -> "list"
            "run_sandbox" -> "sandbox"
            else -> if (snapId != null) "snapshot" else "tool"
        }
        if (name.isNotBlank() || path.isNotBlank() || snapId != null) {
            out += DevToolEvent(
                kind = kind,
                tool = name.ifBlank { kind },
                path = path,
                summary = summary.ifBlank { localizedDevToolName(name, path, query) },
                snapshotId = snapId,
                status = status,
            )
        }
    }

    ev.optJSONObject("toolActivity")?.let { addFromToolObj(it) }
    ev.optJSONObject("toolResult")?.let { addFromToolObj(it) }
    ev.optJSONObject("toolCall")?.let { addFromToolObj(it) }

    val patchObj = ev.optJSONObject("patch") ?: ev.optJSONObject("filePatch") ?: ev.optJSONObject("appliedPatch")
    if (patchObj != null) {
        val p = patchObj.str("path").ifBlank { patchObj.str("filePath") }
        val snap = patchObj.str("snapshotId").ifBlank { ev.str("snapshotId") }.takeIf { it.isNotBlank() }
        out += DevToolEvent(
            kind = "patch",
            tool = "apply_file_patch",
            path = p,
            summary = patchObj.str("summary").ifBlank { localizedDevToolName("apply_file_patch", p) },
            snapshotId = snap,
            status = patchObj.str("status").ifBlank { "done" },
        )
    }

    for (arrKey in listOf("patches", "modifiedFiles", "modifiedPaths")) {
        val arr = ev.optJSONArray(arrKey) ?: continue
        val topSnap = ev.str("snapshotId").takeIf { it.isNotBlank() }
        for (i in 0 until arr.length()) {
            when (val item = arr.opt(i)) {
                is String -> if (item.isNotBlank()) {
                    out += DevToolEvent("patch", "apply_file_patch", path = item, summary = localizedDevToolName("apply_file_patch", item), snapshotId = topSnap)
                }
                is JSONObject -> {
                    val p = item.str("path").ifBlank { item.str("filePath") }
                    val s = item.str("snapshotId").takeIf { it.isNotBlank() } ?: topSnap
                    if (p.isNotBlank()) {
                        out += DevToolEvent("patch", "apply_file_patch", path = p, summary = item.str("summary").ifBlank { localizedDevToolName("apply_file_patch", p) }, snapshotId = s)
                    }
                }
            }
        }
    }

    val snapObj = ev.optJSONObject("snapshot") ?: ev.optJSONObject("autoSnapshot")
    if (snapObj != null) {
        val sid = snapObj.str("id").ifBlank { snapObj.str("snapshotId") }.takeIf { it.isNotBlank() }
        if (sid != null) {
            out += DevToolEvent(
                kind = "snapshot",
                tool = "snapshot",
                path = "",
                summary = snapObj.str("summary").ifBlank { if (Lang.en) "Safety snapshot saved" else "نقطة أمان محفوظة" },
                snapshotId = sid,
            )
        }
    } else {
        val topSid = ev.str("snapshotId").takeIf { it.isNotBlank() }
        if (topSid != null && out.none { it.snapshotId == topSid }) {
            out += DevToolEvent(
                kind = "snapshot",
                tool = "snapshot",
                summary = if (Lang.en) "Safety snapshot saved" else "نقطة أمان محفوظة",
                snapshotId = topSid,
            )
        }
    }
    return out
}

fun mergeDevToolEvents(target: MutableList<DevToolEvent>, incoming: List<DevToolEvent>) {
    incoming.forEach { ev ->
        val existingIdx = target.indexOfFirst { old ->
            (ev.snapshotId != null && old.kind == "snapshot" && old.snapshotId == ev.snapshotId) ||
                (ev.path.isNotBlank() && old.tool == ev.tool && old.path == ev.path) ||
                (ev.path.isBlank() && ev.snapshotId == null && old.tool == ev.tool && old.summary == ev.summary)
        }
        if (existingIdx >= 0) {
            val prev = target[existingIdx]
            target[existingIdx] = prev.copy(
                summary = ev.summary.ifBlank { prev.summary },
                snapshotId = ev.snapshotId ?: prev.snapshotId,
                status = if (ev.status == "done" || prev.status != "done") ev.status else prev.status,
            )
        } else {
            target += ev
        }
    }
}

// ───────────────────────── Header Play Action (G12-004) ─────────────────────────

@Composable
fun DevSandboxHeaderButton(running: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val dark = IsDark
    val bg = if (running) W.ink else (if (dark) Color(0xFF2F2F2F) else Color(0xF2FFFFFF))
    val fg = if (running) W.inverse else W.ink
    val borderCol = if (running) W.ink else W.line
    Row(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled && !running, onClick = onClick)
            .semantics {
                contentDescription = if (Lang.en) "Run project in sandbox" else "شغّل المشروع بالصندوق الرملي"
            }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (running) {
            CircularProgressIndicator(Modifier.size(13.dp), color = fg, strokeWidth = 2.dp)
        } else {
            Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(16.dp))
        }
        Text(
            if (running) (if (Lang.en) "Running…" else "عم يشتغل…")
            else (if (Lang.en) "Run Sandbox" else "شغّل المشروع"),
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

// ───────────────────────── Sandbox Result Output Card (G12-004) ─────────────────────────

@Composable
fun DevSandboxCard(
    resultJson: JSONObject,
    busy: Boolean,
    onOpenPreview: (String) -> Unit,
    onRunAgain: (() -> Unit)? = null,
    onFixError: ((String) -> Unit)? = null,
) {
    val res = remember(resultJson) { parseDevSandboxResult(resultJson) }
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val dark = IsDark
    val combinedLogs = remember(res) {
        buildString {
            if (res.stdout.isNotBlank()) append(res.stdout.trimEnd())
            if (res.stderr.isNotBlank()) {
                if (isNotEmpty()) append("\n\n--- stderr ---\n")
                append(res.stderr.trimEnd())
            }
        }
    }
    var logsOpen by remember(resultJson) { mutableStateOf(!res.ok || combinedLogs.length <= 1200) }
    var htmlOpen by remember(resultJson) { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }

    val statusColor = if (res.ok) Color(0xFF10B981) else Color(0xFFEF4444)
    val cardBg = if (dark) Color(0xFF212121) else Color(0xFFFAFAFC)
    val borderCol = if (res.ok) Line else Color(0xFFEF4444).copy(alpha = .4f)

    Column(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(1.dp, borderCol, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header row: status + title + command/duration
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (res.ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (Lang.en) "Sandbox Result" else "نتيجة الصندوق الرملي",
                    color = W.ink,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                val metaParts = buildList {
                    add(if (res.ok) (if (Lang.en) "Succeeded" else "اشتغل تمام") else (if (Lang.en) "Failed" else "صار خطأ بالتشغيل"))
                    if (res.runtime.isNotBlank()) add(res.runtime)
                    if (res.exitCode != null) add("exit ${res.exitCode}")
                    if (res.durationMs != null) {
                        val sec = res.durationMs / 1000.0
                        add(if (sec >= 1.0) String.format("%.1fs", sec) else "${res.durationMs}ms")
                    }
                }
                Text(metaParts.joinToString(" · "), color = Muted, fontSize = 11.5.sp, maxLines = 1)
            }
            if (onRunAgain != null) {
                IconButton(onClick = onRunAgain, enabled = !busy, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Outlined.Refresh, contentDescription = if (Lang.en) "Run again" else "شغّل كمان مرة", tint = W.icon, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (res.command.isNotBlank()) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    "$ ${res.command}",
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (dark) Color.Black else Color(0xFFEFF1F5))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    color = W.ink,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (res.error.isNotBlank()) {
            Text(
                res.error,
                color = Color(0xFFEF4444),
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
        }

        // Actions: Open Preview / Inline HTML / Fix with Naje
        val hasUrl = res.previewUrl.startsWith("http")
        val hasHtml = res.previewHtml.isNotBlank()
        val canFix = !res.ok && onFixError != null && (combinedLogs.isNotBlank() || res.error.isNotBlank())
        if (hasUrl || hasHtml || canFix) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasUrl) {
                    Row(
                        Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(W.ink)
                            .clickable {
                                onOpenPreview(res.previewUrl)
                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(res.previewUrl))) }
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.OpenInNew, null, Modifier.size(14.dp), tint = W.inverse)
                        Text(if (Lang.en) "Open Preview" else "افتح المعاينة", color = W.inverse, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (hasHtml) {
                    Row(
                        Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (dark) Color(0xFF2F2F2F) else Color(0xFFE4E4E7))
                            .clickable { htmlOpen = !htmlOpen }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(LuEye, null, Modifier.size(14.dp), tint = W.ink)
                        Text(
                            if (htmlOpen) (if (Lang.en) "Hide Preview" else "أخفِ المعاينة")
                            else (if (Lang.en) "Inline Preview" else "معاينة فورية"),
                            color = W.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                if (canFix) {
                    Row(
                        Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFEF4444).copy(alpha = .14f))
                            .border(1.dp, Color(0xFFEF4444).copy(alpha = .4f), RoundedCornerShape(10.dp))
                            .clickable(enabled = !busy) {
                                val snippet = (res.stderr.ifBlank { res.error }.ifBlank { combinedLogs }).take(2500)
                                val fixPrompt = if (Lang.en) {
                                    "Fix this sandbox error in the project and patch the affected files:\n```\n$snippet\n```"
                                } else {
                                    "صلّح هذا الخطأ اللي طلع بتشغيل الصندوق الرملي وعدّل الملفات المطلوبة:\n```\n$snippet\n```"
                                }
                                onFixError?.invoke(fixPrompt)
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(LuSparkles, null, Modifier.size(14.dp), tint = Color(0xFFEF4444))
                        Text(
                            if (Lang.en) "Fix with Naje" else "صلّح الخطأ مع ناجي",
                            color = Color(0xFFEF4444),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (htmlOpen && hasHtml) {
            UiPreview(res.previewHtml)
        }

        // Terminal logs section
        if (combinedLogs.isNotBlank()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { logsOpen = !logsOpen }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(LuCode2, null, Modifier.size(15.dp), tint = Muted)
                Spacer(Modifier.width(6.dp))
                Text(
                    if (Lang.en) "Sandbox logs" else "سجل التشغيل",
                    color = W.ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            clip.setText(AnnotatedString(combinedLogs))
                            copied = true
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy, null, Modifier.size(13.dp), tint = Muted)
                    Text(
                        if (copied) (if (Lang.en) "Copied" else "اننسخ") else (if (Lang.en) "Copy" else "نسخ"),
                        color = Muted,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    if (logsOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = Muted,
                    modifier = Modifier.size(18.dp),
                )
            }
            AnimatedVisibility(logsOpen) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (dark) Color.Black else Color(0xFF0D1117))
                            .border(1.dp, if (dark) Color(0xFF3A3A3A) else Color(0xFF21262D), RoundedCornerShape(10.dp))
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp),
                    ) {
                        Text(
                            combinedLogs.take(12_000),
                            color = if (!res.ok && res.stdout.isBlank()) Color(0xFFFCA5A5) else Color(0xFFE6EDF3),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            lineHeight = 16.5.sp,
                        )
                    }
                }
            }
        }
    }
}

// ───────────────────────── Developer Project Tools & Snapshot Activity Card (G12-005) ─────────────────────────

@Composable
fun DevActivityCard(
    events: List<DevToolEvent>,
    busy: Boolean,
    onRollback: ((String) -> Unit)? = null,
) {
    if (events.isEmpty()) return
    val patched = remember(events) { events.filter { it.kind == "patch" && it.path.isNotBlank() }.distinctBy { it.path } }
    val snapshots = remember(events) { events.mapNotNull { it.snapshotId?.takeIf { s -> s.isNotBlank() } }.distinct() }
    val otherTools = remember(events) { events.filter { it.kind != "patch" && it.kind != "snapshot" } }
    var expanded by remember { mutableStateOf(false) }
    val dark = IsDark

    Column(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (dark) Color(0xFF212121) else Color(0xFFF4F5F7))
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header summary row
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = otherTools.isNotEmpty() || patched.isNotEmpty()) { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (patched.isNotEmpty()) Icons.Outlined.Edit else Icons.Outlined.FolderOpen,
                contentDescription = null,
                tint = if (patched.isNotEmpty()) Color(0xFF10B981) else W.ink,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            val headline = when {
                patched.isNotEmpty() ->
                    if (Lang.en) "${patched.size} project file(s) updated" else "اتعدّل ${patched.size} ملف بالمشروع"
                snapshots.isNotEmpty() ->
                    if (Lang.en) "Safety snapshot saved" else "نقطة أمان محفوظة"
                else ->
                    if (Lang.en) "${events.size} workspace tool action(s)" else "أدوات المشروع (${events.size})"
            }
            Text(headline, color = W.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (otherTools.isNotEmpty() || patched.isNotEmpty()) {
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = Muted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Patched files strip (always visible when files were patched)
        if (patched.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                patched.forEach { p ->
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (dark) Color(0xFF1A2322) else Color(0xFFECFDF5))
                            .border(1.dp, Color(0xFF10B981).copy(alpha = .35f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Outlined.CheckCircle, null, Modifier.size(13.dp), tint = Color(0xFF10B981))
                        Text(p.path, color = W.ink, fontFamily = FontFamily.Monospace, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }

        // Safety snapshot row with 1-tap rollback
        snapshots.lastOrNull()?.let { sid ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (dark) Color(0xFF18181B) else Color.White)
                    .border(1.dp, Line, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Undo, null, Modifier.size(15.dp), tint = Muted)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (Lang.en) "Automatic safety snapshot" else "نقطة أمان تلقائية محفوظة",
                        color = W.ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(sid.take(24), color = Muted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                }
                if (onRollback != null) {
                    TextButton(
                        onClick = { onRollback(sid) },
                        enabled = !busy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(if (Lang.en) "Rollback" else "رجوع للنسخة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Expandable full project tool log (list / search / read / patch)
        AnimatedVisibility(expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                events.forEach { ev ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (ev.kind == "patch") Color(0xFF10B981) else W.icon),
                        )
                        Text(
                            ev.summary.ifBlank { localizedDevToolName(ev.tool, ev.path) },
                            color = Muted,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

// ───────────────────────── Model Tier & Thinking Depth Picker Sheet (G12-011) ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NajeModelThinkingSheet(
    sourceMode: Boolean,
    strictLock: Boolean,
    onToggleStrictLock: (() -> Unit)? = null,
    selectedTier: Pair<String, String?>,
    onSelectTier: (Pair<String, String?>) -> Unit,
    thinkingLevel: String,
    onSelectThinking: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val activeThink = thinkingOption(thinkingLevel)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Paper,
        dragHandle = { NajeGrabber() },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Section 1: Model Tier (Lite-only with badge for Source; Lite/Core/Max/Ultra for Developer)
            Text(
                if (Lang.en) "Model" else "النموذج",
                color = W.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp),
            )
            if (sourceMode) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Tile)
                        .border(1.5.dp, Ink, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Naje Lite", color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (Lang.en) "Naje Source runs on Naje Lite for accurate, fast grounding."
                                else "ناجي المصادر شغّال دايماً على Naje Lite عشان الدقة والسرعة بالمصادر.",
                                color = W.muted,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (strictLock) W.ink else W.zinc100)
                                .then(if (onToggleStrictLock != null) Modifier.clickable(onClick = onToggleStrictLock) else Modifier)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                if (strictLock) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                contentDescription = null,
                                tint = if (strictLock) W.inverse else W.ink,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                if (strictLock) (if (Lang.en) "Source-locked" else "مقفّل بالمصادر")
                                else (if (Lang.en) "Smart access" else "وصول ذكي"),
                                color = if (strictLock) W.inverse else W.ink,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NAJE_TIER_OPTIONS.forEach { opt ->
                        val picked = (selectedTier.second ?: "core") == opt.id
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Tile)
                                .border(if (picked) 1.5.dp else 1.dp, if (picked) Ink else Line, RoundedCornerShape(14.dp))
                                .clickable { onSelectTier(opt.label to opt.id) }
                                .semantics { selected = picked }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(opt.label, color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(opt.desc, color = W.muted, fontSize = 12.sp, maxLines = 2)
                            }
                            if (picked) {
                                Icon(Icons.Outlined.Check, contentDescription = null, tint = W.ink, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Section 2: Thinking Depth (low / medium / high / xhigh)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
                Icon(Icons.Outlined.Psychology, contentDescription = null, tint = W.muted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (Lang.en) "Thinking depth" else "قوة التفكير",
                    color = W.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                THINKING_LEVELS.forEach { opt ->
                    val on = activeThink.id == opt.id
                    Box(
                        Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) W.ink else Tile)
                            .border(1.dp, if (on) W.ink else Line, RoundedCornerShape(12.dp))
                            .clickable { onSelectThinking(opt.id) }
                            .semantics { selected = on },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            opt.label,
                            color = if (on) W.inverse else W.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
            Text(
                activeThink.desc,
                color = W.muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}
