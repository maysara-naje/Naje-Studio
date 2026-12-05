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

fun agentApprovalDecisionBody(choice: AgentApprovalChoice): JSONObject =
    JSONObject()
        .put("decision", agentApprovalDecisionWire(choice))
        .put("choice", choice.wire)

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
    fileExcerpt(a.name, a.mime, a.bytes)?.let { return it }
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
