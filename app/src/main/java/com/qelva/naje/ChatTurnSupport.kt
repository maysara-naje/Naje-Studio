package com.qelva.naje

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Shared, testable helpers for [ChatScreen] turn lifecycle: cancellation,
 * attachment payloads, artifact path safety, billing, and JSON reads.
 *
 * Kept out of the Compose surface so unit tests can lock the contracts
 * without spinning up ChatScreen.
 */

/** True when a coroutine was cancelled by the user/job, not a timeout. */
fun Throwable.isJobCancellation(): Boolean =
    this is CancellationException && this !is TimeoutCancellationException

fun Throwable.rethrowIfJobCancelled() {
    if (isJobCancellation()) throw this
}

/**
 * Like [runCatching] but never swallows job [CancellationException].
 * Timeouts still become [Result.failure] so the turn can show an error.
 */
inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        if (e is TimeoutCancellationException) Result.failure(e) else throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

fun encodeUrlPathSegment(value: String): String =
    java.net.URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

fun agentMissionCancelPath(missionId: String): String =
    "/api/agent/missions/${encodeUrlPathSegment(missionId.trim())}/cancel"

fun artifactDownloadPath(artifactId: String): String =
    "/api/artifacts/${encodeUrlPathSegment(artifactId.trim())}"

fun agentApprovalHttpPath(approvalId: String): String =
    "/api/bot/approvals/${encodeUrlPathSegment(approvalId.trim())}"

/** Map the exec-approval UI choice onto POST /api/bot/approvals/:id `decision`. */
fun agentApprovalDecisionWire(choice: AgentApprovalChoice): String = when (choice) {
    AgentApprovalChoice.ONCE -> "allow"
    AgentApprovalChoice.PROJECT -> "allow_always"
    AgentApprovalChoice.DENY -> "deny"
}

fun agentApprovalDecisionBody(choice: AgentApprovalChoice, idempotencyKey: String? = null): JSONObject =
    JSONObject()
        .put("decision", agentApprovalDecisionWire(choice))
        .put("choice", choice.wire)
        .apply { idempotencyKey?.takeIf { it.isNotBlank() }?.let { put("idempotencyKey", it) } }

/** Stable retry key so a retried decision collapses into the first one server-side. */
fun agentApprovalIdempotencyKey(approvalId: String, choice: AgentApprovalChoice): String =
    "approval_${approvalId.trim().hashCode().toString().replace("-", "n")}_${choice.wire}"

/**
 * Strip path segments, NULs and traversal from a client/server-supplied file name
 * so [File] never writes outside the intended cache directory.
 */
fun sanitizeArtifactFileName(raw: String?, fallback: String = "naje-file.pdf"): String {
    val base = raw.orEmpty()
        .replace('\\', '/')
        .replace("\u0000", "")
        .substringAfterLast('/')
        .trim()
    if (base.isEmpty() || base == "." || base == "..") return fallback
    val cleaned = base.replace(Regex("[^\\p{L}\\p{N}._-]+"), "_")
        .trim('.', '_')
        .take(120)
    return cleaned.ifBlank { fallback }
}

fun resolveSafeFile(dir: File, name: String): File {
    dir.mkdirs()
    val safe = sanitizeArtifactFileName(name)
    val dirCanon = dir.canonicalFile
    val target = File(dirCanon, safe).canonicalFile
    val prefix = dirCanon.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
    require(target.path.startsWith(prefix)) { "invalid_path" }
    return target
}

/**
 * Same guarantees as [resolveSafeFile], but never returns a path that already
 * exists: when the sanitized name is taken (e.g. every message defaulting to
 * `NajeAI_Document.pdf`), a time/counter suffix is appended so earlier
 * documents are not overwritten.
 */
fun resolveUniqueSafeFile(dir: File, name: String): File {
    dir.mkdirs()
    val dirCanon = dir.canonicalFile
    val prefix = dirCanon.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
    fun targetFor(n: String): File {
        val t = File(dirCanon, sanitizeArtifactFileName(n)).canonicalFile
        require(t.path.startsWith(prefix)) { "invalid_path" }
        return t
    }
    val first = targetFor(name)
    if (!first.exists()) return first
    val safe = sanitizeArtifactFileName(name)
    val dot = safe.lastIndexOf('.')
    val stem = if (dot > 0) safe.substring(0, dot) else safe
    val ext = if (dot > 0) safe.substring(dot) else ""
    var i = 0
    while (true) {
        val t = targetFor(stem + "_" + System.currentTimeMillis() + "_" + (i++) + ext)
        if (!t.exists()) return t
    }
}

/** Pack one uploaded attachment for agent/chat `projectContext.sources`. */
fun attachmentAsSource(a: Attachment, sizeFallback: String): JSONObject {
    val snippet = when {
        a.excerpt?.isNotBlank() == true -> a.excerpt
        a.isText && a.bytes.isNotEmpty() ->
            runCatching { a.bytes.decodeToString().take(12_000) }.getOrDefault(sizeFallback)
        !a.uploadedUrl.isNullOrBlank() -> a.uploadedUrl
        else -> sizeFallback
    }
    return JSONObject()
        .put("title", a.name)
        .put("type", if (a.isImage) "image" else "file")
        .put("mimeType", a.mime)
        .put("snippet", snippet)
        .apply {
            a.uploadedUrl?.takeIf { it.isNotBlank() }?.let { put("url", it) }
            a.fileId?.takeIf { it.isNotBlank() }?.let { put("fileId", it) }
        }
}

/** History note so later turns still see a non-text attachment. */
fun attachmentMemoryNote(a: Attachment): String? {
    (a.excerpt?.takeIf { it.isNotBlank() } ?: fileExcerpt(a.name, a.mime, a.bytes))?.let { return it }
    val url = a.uploadedUrl?.takeIf { it.isNotBlank() }
    val fid = a.fileId?.takeIf { it.isNotBlank() }
    if (url == null && fid == null) return null
    return buildString {
        append("[مرفق: ${a.name}]")
        if (url != null) append("\nurl: $url")
        if (fid != null) append("\nfileId: $fid")
        append("\nmime: ${a.mime}")
    }
}

/** /api/developer/chat accepts at most 4 data-URL images. */
fun developerChatImages(pending: List<Attachment>, max: Int = 4): JSONArray {
    val arr = JSONArray()
    pending.asSequence().filter { it.isImage && it.bytes.isNotEmpty() }.take(max.coerceAtLeast(0)).forEach {
        arr.put(it.dataUrl())
    }
    return arr
}

fun developerChatFileNotes(pending: List<Attachment>): String =
    pending.filter { !it.isImage }.mapNotNull { attachmentMemoryNote(it) }.joinToString("\n\n")

data class ChatBillingAction(
    val insufficient: Insufficient? = null,
    val locked: Boolean = false,
)

fun chatBillingAction(e: Throwable): ChatBillingAction {
    e.rethrowIfJobCancelled()
    val ins = Insufficient.of(e) ?: Insufficient.parse(e.message)
    if (ins != null) return ChatBillingAction(insufficient = ins)
    val locked = (e as? ApiError)?.code == 402 || e.message?.contains("feature_locked") == true
    return ChatBillingAction(locked = locked)
}

fun applyChatBillingSideEffects(action: ChatBillingAction) {
    action.insufficient?.let { PayGate.reason = it }
    if (action.locked) PayGate.show = true
}

fun applyLiveBalanceFromPayload(o: JSONObject?) {
    if (o == null) return
    o.optDouble("newBalance").takeIf { o.has("newBalance") && !it.isNaN() }?.let { LiveBalance.set(it); return }
    o.optDouble("balance").takeIf { o.has("balance") && !it.isNaN() }?.let { LiveBalance.set(it); return }
    o.optJSONObject("usage")?.let { u ->
        u.optDouble("newBalance").takeIf { u.has("newBalance") && !it.isNaN() }?.let { LiveBalance.set(it); return }
        u.optJSONObject("cost")?.optDouble("balance")?.takeIf { !it.isNaN() }?.let { LiveBalance.set(it) }
    }
}

fun pointsDeductedFromTool(o: JSONObject?): Double {
    if (o == null || o.optBoolean("duplicate", false)) return 0.0
    val v = o.optDouble("pointsDeducted", 0.0)
    return if (v.isFinite() && v > 0.0) v else 0.0
}

/** First attempt plus audit-repair retry, so consumedPoints is not the retry only. */
fun sumAuditRetryPoints(first: JSONObject?, retry: JSONObject?): Double =
    pointsDeductedFromTool(first) + pointsDeductedFromTool(retry)

fun jsonStringList(arr: JSONArray?): List<String> {
    if (arr == null) return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        arr.optString(i).takeIf { it.isNotBlank() && it != "null" }
    }
}

fun persistSteerPatch(existing: JSONArray?, text: String, at: Long = System.currentTimeMillis()): JSONObject {
    val next = JSONArray()
    if (existing != null) {
        for (i in 0 until existing.length()) existing.optJSONObject(i)?.let { next.put(it) }
    }
    next.put(JSONObject().put("text", text.take(1200)).put("at", at))
    return JSONObject().put("steer", next).put("updatedAt", at)
}

/**
 * Collapse exact-duplicate repeats in a finished assistant reply (the video
 * intro sometimes arrives doubled, e.g. streamed text + job result text or an
 * echoed model reply, and stays doubled in history). Only
 * whitespace-insensitive identical repeats collapse — two merely similar but
 * distinct paragraphs are always kept, in order.
 */
fun dedupeRepeatedParagraphs(raw: String): String {
    if (raw.isBlank() || raw.contains("```")) return raw
    fun norm(s: String): String = s.replace(Regex("\\s+"), " ").trim()
    val paras = raw.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }
    if (paras.isEmpty()) return raw
    // Whole-text doubling: first half === second half paragraph-by-paragraph.
    if (paras.size % 2 == 0) {
        val half = paras.size / 2
        if ((0 until half).all { norm(paras[it]) == norm(paras[it + half]) }) {
            return paras.subList(0, half).joinToString("\n\n")
        }
    }
    // Consecutive duplicate paragraphs: keep the first occurrence only.
    val kept = mutableListOf<String>()
    for (p in paras) {
        if (kept.isEmpty() || norm(p) != norm(kept.last())) kept.add(p)
    }
    // Nothing collapsed: return the original untouched (keeps its exact whitespace).
    return if (kept.size == paras.size) raw else kept.joinToString("\n\n")
}

fun userFacingError(e: Throwable): String = brand(humanError(e))

fun userFacingText(raw: String?): String {
    val t = raw.orEmpty().trim()
    if (t.isEmpty()) return ""
    return brand(t)
}

fun drainHeldText(held: List<String>): String = held.joinToString("\n").trim()

fun clarifyQuickReplies(r: JSONObject): List<String> = jsonStringList(r.optJSONArray("suggestedQuickReplies"))

fun turnProposal(r: JSONObject): JSONObject? = r.optJSONObject("proposal")

/**
 * Build the autonoma_missions `steps` array and the on-screen [Step] list
 * without [org.json.JSONArray.getJSONObject] crashes on mixed/malformed rows.
 */
fun buildPlanSteps(
    stepsJ: JSONArray?,
    fallbackStepTitle: (Int) -> String,
    fallbackToolTitle: String,
): Pair<JSONArray, List<Step>> {
    val wsteps = JSONArray()
    val steps = mutableListOf<Step>()
    if (stepsJ == null) return wsteps to steps
    for (i in 0 until stepsJ.length()) {
        val s = stepsJ.optJSONObject(i) ?: continue
        val tl = s.optJSONArray("tools") ?: s.optJSONArray("toolCalls") ?: JSONArray()
        val tcs = JSONArray()
        for (k in 0 until tl.length()) {
            val t = tl.optJSONObject(k) ?: continue
            tcs.put(
                JSONObject()
                    .put("id", t.optString("id").ifBlank { "tool_${i + 1}_${k + 1}" })
                    .put("name", t.optString("name").ifBlank { t.optString("tool").ifBlank { "creative_writer" } })
                    .put("title", t.optString("title").ifBlank { t.optString("name", fallbackToolTitle) })
                    .put("status", "pending")
                    .put("input", t.optJSONObject("inputParams") ?: t.optJSONObject("input") ?: JSONObject()),
            )
        }
        wsteps.put(
            JSONObject()
                .put("id", "step_${i + 1}")
                .put("title", s.optString("title").ifBlank { fallbackStepTitle(i + 1) })
                .put("description", s.optString("description"))
                .put("status", "pending")
                .put("toolCalls", tcs),
        )
        steps.add(
            Step(
                s.optString("title").ifBlank { fallbackStepTitle(i + 1) },
                (0 until tcs.length()).map { tcs.optJSONObject(it)?.optString("title").orEmpty() },
            ),
        )
    }
    return wsteps to steps
}

fun missionStepFromJson(o: JSONObject): Step {
    val tcs = o.optJSONArray("toolCalls") ?: JSONArray()
    val outs = (0 until tcs.length()).mapNotNull { k ->
        val t = tcs.optJSONObject(k) ?: return@mapNotNull null
        t.optString("output").ifBlank { t.optString("error") }.takeIf { it.isNotBlank() }
    }
    val titles = (0 until tcs.length()).map { tcs.optJSONObject(it)?.optString("title").orEmpty() }
    val status = when (o.optString("status")) {
        "completed" -> "done"
        "running", "in_progress" -> "running"
        "failed" -> "failed"
        else -> "pending"
    }
    return Step(o.optString("title"), titles, status, outs.joinToString("\n").take(1500))
}

// ---- dec3 Chat-2 review fixes: pure, unit-tested turn helpers ----

/**
 * True only for transport-level failures (offline / timeout / dropped stream).
 * Explicit server rejections (HTTP 4xx/5xx mapped to [ApiError] with a real
 * code, SSE `"error"` events, billing failures) must NOT retry: the build is
 * not coming back, and looping only burns up to 18 minutes of polling.
 * Network I/O is wrapped as ApiError(code = -1) in Backend.raw, so -1 (plus
 * unwrapped IOExceptions / coroutine timeouts) is the retryable signal.
 */
fun isRetryableNetworkError(e: Throwable): Boolean {
    if (e.isJobCancellation()) return false
    (e as? ApiError)?.let { return it.code == -1 }
    if (e is TimeoutCancellationException) return true
    var c: Throwable? = e
    while (c != null) {
        if (c is java.io.IOException) return true
        c = c.cause
    }
    return false
}

/**
 * Snapshot everything queued for the running mission and drop those items from
 * [held] so a steered message is applied to the live tools exactly once and is
 * NOT re-sent as a fresh turn when the mission finishes (double billing).
 */
fun drainSteer(steer: MutableList<String>, held: MutableList<String>): List<String> {
    if (steer.isEmpty()) return emptyList()
    val now = steer.toList()
    steer.clear()
    if (now.isNotEmpty()) held.removeAll(now.toSet())
    return now
}

/**
 * The Naje Lite reaction pre-call is only worth its latency/cost for short
 * plain-chat messages on the first attempt — never for studio turns and never
 * for a re-send, where msgs.last() may be an assistant reply that would get
 * the emoji reaction attached to the wrong message.
 */
fun shouldUseConverseTurn(studioId: String?, pendingEmpty: Boolean, msgCount: Int, textLen: Int, again: Boolean): Boolean =
    studioId == null && !again && pendingEmpty && msgCount > 1 && textLen <= 160

/** Agent "Plan" mode must ask the server for a plan first, never auto-execute. */
fun agentIntentForMode(effMode: String, isAgent: Boolean, autoAllow: Boolean, planLabel: String, execLabel: String): String =
    when (effMode) {
        planLabel -> "plan_first"
        execLabel -> if (autoAllow || isAgent) "execute" else "plan_first"
        else -> "converse"
    }

/** Auto-execution is only for the explicit Execute mode, never for Plan/Chat. */
fun agentAutoExec(isAgent: Boolean, effMode: String, execLabel: String): Boolean =
    isAgent && effMode == execLabel

/** Progress key for a server mission doc: sync thread messages only when it moves. */
fun missionProgressKey(d: JSONObject): Pair<Long, Int> {
    val at = d.optLong("updatedAt").takeIf { it > 0 } ?: d.optLong("createdAt")
    var done = 0
    val steps = d.optJSONArray("steps")
    if (steps != null) for (i in 0 until steps.length()) {
        if (steps.optJSONObject(i)?.optString("status") == "completed") done++
    }
    return at to done
}

/** True when a server message is already in the local thread (remoteId first, exact text fallback). */
fun isRemoteMessageKnown(existingRemoteIds: Set<String>, existingTexts: Set<String>, rmId: String?, role: String, content: String): Boolean {
    if (!rmId.isNullOrBlank() && rmId in existingRemoteIds) return true
    return role == "assistant" && content.isNotBlank() && content.trim() in existingTexts
}

/**
 * Next Build preview URL that never wipes a live SSE-provided URL with null:
 * a new valid URL wins, otherwise the current one is kept.
 */
fun nextBuildViewUrl(current: String?, openUrl: String?, previewUrl: String?, previewFallback: String?): String? =
    openUrl?.takeIf { it.isNotBlank() }
        ?: previewUrl?.takeIf { it.isNotBlank() }
        ?: previewFallback
        ?: current

/** Composer send-button state: a visible stop control while busy, no sends while busy. */
fun composerFace(showTalk: Boolean, ready: Boolean, showStop: Boolean): String =
    when {
        showStop -> "stop"
        showTalk -> "talk"
        ready -> "go"
        else -> "idle"
    }

fun composerReady(hasText: Boolean, holdSend: Boolean, busy: Boolean): Boolean =
    hasText && !holdSend && !busy

/** Store a Firestore remote id on the matching local message so edits/deletes sync. */
fun tagRemoteId(msgs: MutableList<Msg>, msgId: Long, rid: String?): Boolean {
    if (rid.isNullOrBlank()) return false
    val i = msgs.indexOfFirst { it.id == msgId }
    if (i < 0) return false
    msgs[i] = msgs[i].copy(remoteId = rid)
    return true
}

/** Build-studio file payload: prefer the uploaded reference, inline base64 only when nothing was uploaded. */
fun buildFilePayload(name: String, mime: String, uploadedUrl: String?, fileId: String?, dataUrl: String?): JSONObject =
    JSONObject().put("name", name).put("mimeType", mime).apply {
        uploadedUrl?.takeIf { it.isNotBlank() }?.let { put("url", it) }
        fileId?.takeIf { it.isNotBlank() }?.let { put("fileId", it) }
        if (uploadedUrl.isNullOrBlank() && fileId.isNullOrBlank() && dataUrl != null) put("data", dataUrl)
    }

/**
 * Outgoing `/api/generate` file entry. Web parity is `{name, mimeType, data}`
 * with the bytes inline: the server's vision/file readers only look at
 * `data`/`base64` and never resolve `url`/`fileId` into model input.
 * `url`/`fileId` are kept as storage references only.
 */
data class OutgoingGenerateFile(
    val name: String,
    val mimeType: String,
    /** Raw base64 (no prefix) or a full `data:` URL. */
    val base64: String? = null,
    val url: String? = null,
    val fileId: String? = null,
    val path: String? = null,
)

/** Normalize raw base64 (or a full data URL) into the `data:` URL the server accepts. */
fun chatFileDataUrl(mime: String, raw: String?): String? {
    val v = raw?.trim().orEmpty()
    if (v.isEmpty() || v.equals("null", ignoreCase = true)) return null
    if (v.startsWith("data:")) return v
    return "data:${mime.ifBlank { "application/octet-stream" }};base64,$v"
}

/** `/api/generate` `files` entry, matching the web client: inline `data` whenever bytes are known. */
fun generateFileEntry(f: OutgoingGenerateFile): JSONObject =
    JSONObject().put("name", f.name).put("mimeType", f.mimeType).apply {
        chatFileDataUrl(f.mimeType, f.base64)?.let { put("data", it) }
        f.url?.takeIf { it.isNotBlank() }?.let { put("url", it) }
        f.fileId?.takeIf { it.isNotBlank() }?.let { put("fileId", it) }
        f.path?.takeIf { it.isNotBlank() }?.let { put("path", it) }
    }

/** `/api/generate` `files` array: optional edit source image first, then attachments — always with inline data. */
fun buildGenerateFilesParam(files: List<OutgoingGenerateFile>, sourceImageDataUrl: String? = null): JSONArray =
    JSONArray().apply {
        sourceImageDataUrl?.takeIf { it.isNotBlank() }?.let {
            put(JSONObject().put("name", "source_image.png").put("data", it).put("mimeType", "image/png"))
        }
        files.forEach { put(generateFileEntry(it)) }
    }

/** Avoid silently overwriting a previous download that used the same server-supplied name. */
fun resolveUniqueFile(dir: File, name: String): File {
    val base = resolveSafeFile(dir, name)
    if (!base.exists()) return base
    // resolveSafeFile already strips separators, so plain string ops are safe here.
    val raw = base.name
    val dot = raw.lastIndexOf('.')
    val stem = (if (dot > 0) raw.substring(0, dot) else raw).take(48).ifBlank { "naje-file" }
    val suffix = if (dot > 0) "." + raw.substring(dot + 1).take(8) else ""
    for (n in 1..999) {
        val safe = runCatching { resolveSafeFile(dir, "$stem-$n$suffix") }.getOrNull() ?: return base
        if (!safe.exists()) return safe
    }
    return runCatching { resolveSafeFile(dir, "$stem-${System.currentTimeMillis()}$suffix") }.getOrNull() ?: base
}
