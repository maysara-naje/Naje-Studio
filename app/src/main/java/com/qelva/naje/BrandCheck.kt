package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * فحص الهوية (15a3): compare a finished piece with the selected/default kit (or the
 * job's own identity). List issues with severity, an optional highlight box and a safe
 * fix. Hidden unless `brandCheck` is on; 404 hides it.
 */

private fun bc(ar: String, en: String) = if (Lang.en) en else ar

internal data class BrandBox(val x: Float, val y: Float, val w: Float, val h: Float) {
    /** Server boxes are in SVG pixels; a few fixtures send 0..1. Normalise to the drawn image. */
    fun normalized(imageW: Int, imageH: Int): BrandRegion? {
        val maxV = maxOf(x, y, w, h)
        return when {
            maxV <= 1.01f -> clamp(x, y, w, h)
            imageW > 0 && imageH > 0 -> clamp(x / imageW, y / imageH, w / imageW, h / imageH)
            else -> null
        }
    }

    private fun clamp(x0: Float, y0: Float, w0: Float, h0: Float): BrandRegion? {
        if (!x0.isFinite() || !y0.isFinite() || !w0.isFinite() || !h0.isFinite()) return null
        if (w0 <= 0f || h0 <= 0f) return null
        val x = x0.coerceIn(0f, 0.99f)
        val y = y0.coerceIn(0f, 0.99f)
        val w = w0.coerceIn(0.01f, 1f - x)
        val h = h0.coerceIn(0.01f, 1f - y)
        if (w <= 0.01f || h <= 0.01f) return null
        return BrandRegion(x, y, w, h)
    }
}

internal data class BrandCheckIssue(
    val severity: String,
    val code: String,
    val messageAr: String,
    val messageEn: String,
    val box: BrandBox?,
    val instruction: String,
    val safe: Boolean,
) {
    val block get() = severity == "block"
    val title get() = if (block) bc("حقّق", "Check") else bc("انتبه", "Note")
    val message get() = brand(if (Lang.en && messageEn.isNotBlank()) messageEn else messageAr)
}

internal data class BrandCheckResult(
    val id: String,
    val issues: List<BrandCheckIssue>,
    val score: Int?,
    val instruction: String,
)

internal fun brandCheckPreviewResult(): BrandCheckResult = BrandCheckResult(
    id = "bc_preview",
    issues = listOf(
        BrandCheckIssue(
            "warn", "palette",
            "البرتقالي اللي بالخلفية مش من ألوان الطقم. أقرب لون من الطقم هو الزيتوني أو القرميدي.",
            "The orange in the background isn't from your kit. The nearest kit colours are olive or terracotta.",
            BrandBox(120f, 640f, 300f, 140f),
            "استبدل اللون البرتقالي بأقرب لون من ألوان الطقم.",
            true,
        ),
        BrandCheckIssue(
            "warn", "clear_space",
            "مساحة الأمان حول الشعار ناقصة. خلّي فراغ بحجم حرف الشعار حواليه.",
            "The logo needs more clear space. Leave about the height of the mark's letter around it.",
            BrandBox(60f, 60f, 280f, 180f),
            "كبّر الفراغ حول الشعار وخلّيه بعيد عن الحواف.",
            true,
        ),
        BrandCheckIssue(
            "block", "logo_missing",
            "ما لقينا شعار الطقم على التصميم. لازم يظهر الشعار المعتمد.",
            "The kit logo isn't on the design. The approved logo has to appear.",
            null, "", false,
        ),
    ),
    score = 78,
    instruction = "قرّب الألوان من باليت الطقم، زوّد الفراغ حول الشعار، وحطّ الشعار المعتمد.",
)

private fun issueText(o: JSONObject, vararg keys: String): String =
    keys.firstNotNullOfOrNull { k ->
        o.optString(k).takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    }.orEmpty()

private fun parseBrandBox(o: JSONObject?): BrandBox? {
    if (o == null) return null
    fun n(k: String): Float = if (o.has(k) && !o.isNull(k)) o.optDouble(k, Double.NaN).toFloat() else Float.NaN
    val x = n("x"); val y = n("y"); val w = n("w"); val h = n("h")
    if (!x.isFinite() || !y.isFinite() || !w.isFinite() || !h.isFinite()) return null
    if (w <= 0f || h <= 0f) return null
    return BrandBox(x, y, w, h)
}

private fun parseBrandBoxNode(o: JSONObject): BrandBox? {
    return when (val node = o.opt("box")) {
        is JSONObject -> parseBrandBox(node)
        is JSONArray -> if (node.length() >= 4) {
            val x = node.optDouble(0, Double.NaN).toFloat()
            val y = node.optDouble(1, Double.NaN).toFloat()
            val w = node.optDouble(2, Double.NaN).toFloat()
            val h = node.optDouble(3, Double.NaN).toFloat()
            if (listOf(x, y, w, h).all { it.isFinite() } && w > 0f && h > 0f) BrandBox(x, y, w, h) else null
        } else null
        else -> null
    }
}

internal fun parseBrandCheck(j: JSONObject?): BrandCheckResult {
    if (j == null) return BrandCheckResult("", emptyList(), null, "")
    val arr = j.optJSONArray("issues") ?: JSONArray()
    val issues = ArrayList<BrandCheckIssue>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val severity = o.optString("severity").lowercase().let { if (it == "block") "block" else "warn" }
        val instruction = issueText(o, "instruction", "fix_instruction")
        val safe = when {
            o.has("safe") -> o.optBoolean("safe")
            o.has("fixable") -> o.optBoolean("fixable")
            else -> severity == "warn"
        }
        issues += BrandCheckIssue(
            severity = severity,
            code = issueText(o, "code"),
            messageAr = issueText(o, "message_ar", "message").ifBlank { bc("ملاحظة على التصميم.", "A note on the design.") },
            messageEn = issueText(o, "message_en"),
            box = parseBrandBoxNode(o),
            instruction = instruction,
            safe = safe,
        )
    }
    val score = if (j.has("score") && !j.isNull("score")) j.optInt("score", -1).takeIf { it >= 0 } else null
    return BrandCheckResult(
        id = issueText(j, "id", "check_id"),
        issues = issues,
        score = score,
        instruction = issueText(j, "instruction"),
    )
}

private suspend fun brandCheckRequest(jobId: String): BrandCheckResult {
    val body = JSONObject().put("job_id", jobId)
    BrandApply.chipKit?.id?.takeIf { it.isNotBlank() }?.let { body.put("kit_id", it) }
    return parseBrandCheck(Backend.v1("/brand/check", body))
}

// ───────────────────────── UI ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrandCheckChip(j: JSONObject, preview: Boolean, onTrack: ((String) -> Unit)?, onFix: ((String) -> Unit)?) {
    if (issueText(j, "status") != "done") return
    if (issueText(j, "id").isBlank()) return
    var open by remember(issueText(j, "id")) { mutableStateOf(preview && PreviewFlags.sub == "check") }
    BrandToolChip(LuScan, bc("فحص الهوية", "Brand check")) { open = true }
    if (open) BrandCheckSheet(j, preview, onTrack, onFix) { open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrandCheckSheet(j: JSONObject, preview: Boolean, onTrack: ((String) -> Unit)?, onFix: ((String) -> Unit)?, onClose: () -> Unit) {
    val jobId = issueText(j, "id")
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var fixing by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var result by remember(jobId) { mutableStateOf(if (preview) brandCheckPreviewResult() else null) }
    var selected by remember(jobId) { mutableStateOf(0) }
    val pieces = remember(jobId) { runCatching { brandPieces(j) }.getOrDefault(emptyList()) }
    val pic = pieces.firstOrNull { it.primary != null }?.primary
    val box = result?.issues?.getOrNull(selected)?.box?.normalized(pic?.w ?: 0, pic?.h ?: 0)

    androidx.compose.runtime.LaunchedEffect(jobId) {
        if (preview || result != null) return@LaunchedEffect
        if (jobId.isBlank()) return@LaunchedEffect
        busy = true; err = null
        try {
            result = brandCheckRequest(jobId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            // A 404 here means the job is gone, not the route: report it, don't
            // hide the check for every later job. Only 405/501 hides the route.
            if (brandRouteGone(e)) { BrandToolFlags.hideCheck(); onClose() }
            else err = brandKitSafeError(e, "الشغل غير موجود أو انتهت صلاحيته.", "This job is gone or expired.")
        } catch (e: Exception) {
            err = brandKitSafeError(e, "ما قدرنا نفحص الهوية.", "Couldn't check the brand.")
        } finally {
            busy = false
        }
    }

    fun applyFix(issue: BrandCheckIssue?) {
        if (fixing) return
        val checkId = result?.id.orEmpty()
        val instruction = issue?.instruction?.takeIf { it.isNotBlank() }
            ?: result?.instruction?.takeIf { it.isNotBlank() }
        if (checkId.isNotBlank()) {
            fixing = true; err = null
            scope.launch {
                try {
                    val body = JSONObject()
                    issue?.code?.takeIf { it.isNotBlank() }?.let { body.put("code", it) }
                    instruction?.let { body.put("instruction", it) }
                    val res = Backend.v1("/brand/check/$checkId/fix", body)
                    val child = issueText(res, "id", "job_id")
                    if (child.isNotBlank() && onTrack != null) { onTrack(child); onClose() }
                    else if (instruction != null && onFix != null) { onFix(instruction); onClose() }
                    else err = bc("ما رجع تصحيح. جرّب مرة ثانية.", "No fix came back. Try again.")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ApiError) {
                    // An expired checkId 404s: the check result is gone, not the
                    // route. Only 405/501 hides the check feature.
                    if (brandRouteGone(e)) { BrandToolFlags.hideCheck(); onClose() }
                    else err = brandKitSafeError(e, "انتهت صلاحية الفحص. أعد الفحص من جديد.", "This check expired. Run the check again.")
                } catch (e: Exception) {
                    err = brandKitSafeError(e, "ما قدرنا نصلّح.", "Couldn't apply the fix.")
                } finally {
                    fixing = false
                }
            }
        } else if (instruction != null && onFix != null) {
            onFix(instruction); onClose()
        }
    }

    ModalBottomSheet(onDismissRequest = onClose, containerColor = W.canvas) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(bc("فحص الهوية", "Brand check"), color = W.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(brandPieceName(j), color = W.muted, fontSize = 12.sp)
            if (busy) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = W.muted)
                Text(bc("عم نفحص التصميم…", "Checking the design…"), Modifier.padding(start = 8.dp), color = W.muted, fontSize = 12.sp)
            }
            err?.let { Text(it, color = W.rose, fontSize = 12.sp, lineHeight = 18.sp) }

            val res = result
            if (res != null && !busy) {
                if (res.issues.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(LuCheck, null, Modifier.size(20.dp), tint = W.emerald)
                        Text(bc("التصميم مطابق للطقم", "The design matches the kit"), Modifier.padding(start = 8.dp), color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    if (pic != null && box != null) {
                        RegionCanvas(pic.url, pic.aspect, box, selecting = false, onRegion = {}, modifier = Modifier.fillMaxWidth())
                    } else if (pic != null) {
                        BrandPic(pic.url, pic.aspect, Modifier.fillMaxWidth())
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(bc("${res.issues.size} ملاحظات", "${res.issues.size} notes"), Modifier.weight(1f), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        res.score?.let { Text(bc("التقييم $it/100", "Score $it/100"), color = W.muted, fontSize = 11.sp) }
                    }
                    res.issues.forEachIndexed { idx, issue ->
                        val on = idx == selected
                        Column(
                            Modifier.fillMaxWidth().najeEmptyCard(12.dp)
                                .border(1.dp, if (on) W.terracotta.copy(alpha = .5f) else W.line, RoundedCornerShape(12.dp))
                                .clickable { selected = idx }
                                .padding(10.dp)
                                .testTag("brand-check-issue-${issue.code}"),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    issue.title,
                                    Modifier.clip(RoundedCornerShape(7.dp))
                                        .background(if (issue.block) W.rose.copy(alpha = .14f) else W.amber.copy(alpha = .18f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    color = if (issue.block) W.rose else W.amber700, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                                )
                                Spacer(Modifier.weight(1f))
                                if (issue.safe && (res.id.isNotBlank() || res.instruction.isNotBlank() || issue.instruction.isNotBlank())) {
                                    Text(
                                        if (fixing) bc("عم نصلّح…", "Fixing…") else bc("صلّح", "Fix"),
                                        Modifier.clip(RoundedCornerShape(9.dp)).background(W.ink)
                                            .clickable(enabled = !fixing) { applyFix(issue) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        color = W.inverse, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Text(issue.message, color = W.ink, fontSize = 13.sp, lineHeight = 20.sp)
                        }
                    }
                }
            }
        }
    }
}
