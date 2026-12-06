package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Toll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.util.Locale

/**
 * nov30-30a: exact per-reply cost breakdown (EXACT-BILLING.md §4.3 / §5).
 *
 * Only drawn when the server reports `meteredBilling=true` and the settled reply carries a `cost` object.
 * No vendor or model names reach these surfaces: only tier, feature and Arabic/English line labels.
 */
data class ReplyCostLine(
    val key: String,
    val labelAr: String,
    val labelEn: String,
    val tokens: Long? = null,
    val seconds: Double? = null,
    val count: Int? = null,
    val unit: String? = null,
    val usdPer1m: Double? = null,
    val pointsPer1m: Double? = null,
    val usdPerSecond: Double? = null,
    val pointsPerSecond: Double? = null,
    val usdPerUnit: Double? = null,
    val pointsPerUnit: Double? = null,
    val points: Double = 0.0,
    val usd: Double? = null,
) {
    fun label(): String = if (Lang.en) labelEn else labelAr
}

data class ReplyCost(
    val points: Double,
    val usd: Double? = null,
    val tier: String? = null,
    val feature: String? = null,
    val featureLabelAr: String? = null,
    val estimated: Boolean = false,
    val lines: List<ReplyCostLine> = emptyList(),
)

/** Parser for the `cost` object on a settled reply, job, SSE final meter event and usage-history row. */
object CostParse {
    private fun d(o: JSONObject?, vararg keys: String): Double? {
        if (o == null) return null
        for (k in keys) {
            if (!o.has(k) || o.isNull(k)) continue
            val v = o.opt(k)
            val n = when (v) {
                is Number -> v.toDouble()
                is String -> v.toDoubleOrNull()
                else -> null
            }
            if (n != null && n.isFinite()) return n
        }
        return null
    }

    fun fromEvent(ev: JSONObject?): ReplyCost? = ev?.let { e ->
        reply(e.optJSONObject("meter")?.optJSONObject("cost"))
            ?: reply(e.optJSONObject("cost"))
            ?: reply(e.optJSONObject("usage")?.optJSONObject("cost"))
    }

    fun fromMessage(m: JSONObject?): ReplyCost? = m?.let { e ->
        reply(e.optJSONObject("cost"))
            ?: reply(e.optJSONObject("usage")?.optJSONObject("cost"))
            ?: reply(e.optJSONObject("meter")?.optJSONObject("cost"))
    }

    /** Null for old servers / flag-off payloads: absent or non-object `cost` yields no sheet. */
    fun reply(o: JSONObject?): ReplyCost? {
        if (o == null) return null
        val lines = parseLines(o.optJSONArray("lines"))
        val declared = d(o, "points", "amount_points", "amountPoints")
        val lineSum = lines.sumOf { it.points }
        val total = when {
            declared != null && declared.isFinite() && declared > 0 -> declared
            lineSum > 0 -> lineSum
            // A cached-only payload can legitimately carry no amount (no published cached rate).
            // Keep its row visible instead of hiding the whole sheet. See EXACT-BILLING.md §0.4.
            lines.isNotEmpty() -> 0.0
            else -> return null
        }
        val usd = d(o, "usd", "amount_usd", "amountUsd")
            ?: lines.mapNotNull { it.usd }.takeIf { it.isNotEmpty() }?.sum()
        return ReplyCost(
            points = total,
            usd = usd,
            tier = o.optString("tier").trim().lowercase(Locale.ROOT).ifBlank { null },
            feature = o.optString("feature").trim().ifBlank { null },
            featureLabelAr = safeCostLabel(o.optString("feature_label_ar").ifBlank { o.optString("label_ar") }),
            estimated = o.optBoolean("estimated", false),
            lines = lines,
        )
    }

    private fun parseLines(arr: org.json.JSONArray?): List<ReplyCostLine> {
        if (arr == null) return emptyList()
        val out = ArrayList<ReplyCostLine>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val key = normalizeKey(o.optString("key").ifBlank { o.optString("kind").ifBlank { o.optString("type") } })
            val unit = o.optString("unit").trim().lowercase(Locale.ROOT).ifBlank { null }
            val qty = d(o, "qty", "quantity")
            val tokens = d(o, "tokens")?.takeIf { it > 0 }?.toLong()
                ?: qty?.takeIf { it > 0 && (unit == null || unit.startsWith("token")) }?.toLong()
            val seconds = d(o, "seconds")?.takeIf { it > 0 }
                ?: qty?.takeIf { it > 0 && unit != null && unit.contains("sec") }
            val count = d(o, "count")?.takeIf { it > 0 }?.toInt()
                ?: qty?.takeIf { it > 0 && unit in setOf("image", "video", "audio") }?.toInt()

            val usdPer1m = d(o, "usd_per_1m", "usdPer1m")
            val pointsPer1m = d(o, "points_per_1m", "pointsPer1m")
            val usdPerSecond = d(o, "usd_per_second", "usd_per_sec", "usdPerSecond")
            val pointsPerSecond = d(o, "points_per_second", "points_per_sec", "pointsPerSecond")
            val usdPerUnit = d(o, "usd_per_unit", "usdPerUnit", "usd_per_image", "usdPerImage")
            val pointsPerUnit = d(o, "points_per_unit", "pointsPerUnit", "points_per_image", "pointsPerImage")

            fun fromRates(per1m: Double?, perSecond: Double?, perUnit: Double?): Double? = when {
                per1m != null && tokens != null -> per1m * tokens / 1_000_000.0
                perSecond != null && seconds != null -> perSecond * seconds
                perUnit != null && count != null -> perUnit * count
                perUnit != null -> perUnit
                else -> null
            }

            val points = d(o, "points", "amount_points", "amountPoints")
                ?.takeIf { it > 0 } ?: fromRates(pointsPer1m, pointsPerSecond, pointsPerUnit)
            val usd = d(o, "usd", "amount_usd", "amountUsd")
                ?.takeIf { it > 0 } ?: fromRates(usdPer1m, usdPerSecond, usdPerUnit)
            // Cached input is always its own row when the provider reports cached tokens
            // (EXACT-BILLING.md §0.4): keep it even if the amount is zero. At zero tokens it is omitted.
            val isCached = key == "cached_input"
            if (isCached) {
                if (tokens == null || tokens <= 0L) continue
            } else if ((points ?: 0.0) <= 0.0 && (usd ?: 0.0) <= 0.0) {
                continue
            }

            val safeAr = safeCostLabel(o.optString("label_ar"))
            val safeEn = safeCostLabel(o.optString("label_en"))
            out += ReplyCostLine(
                key = key,
                labelAr = safeAr ?: costLineLabelAr(key),
                labelEn = safeEn ?: costLineLabelEn(key),
                tokens = tokens,
                seconds = seconds,
                count = count,
                unit = unit,
                usdPer1m = usdPer1m,
                pointsPer1m = pointsPer1m,
                usdPerSecond = usdPerSecond,
                pointsPerSecond = pointsPerSecond,
                usdPerUnit = usdPerUnit,
                pointsPerUnit = pointsPerUnit,
                points = points ?: 0.0,
                usd = usd,
            )
        }
        return out
    }

    /** Historic line keys map onto the §4.3 vocabulary so old payloads still read cleanly. */
    private fun normalizeKey(raw: String): String {
        val k = raw.trim().lowercase(Locale.ROOT).replace('-', '_').replace(' ', '_')
        return when (k) {
            "", "text_in", "input", "prompt", "tool_use_in" -> "uncached_input"
            "cached_in", "cached_input_tokens", "cache_read" -> "cached_input"
            "cache_write_in" -> "cache_write"
            "text_out", "candidates", "output_text" -> "output"
            "thoughts", "thought" -> "thinking"
            "image_out" -> "image_output"
            "video_out" -> "video_output"
            "audio_out" -> "audio_output"
            "video_second" -> "video_seconds"
            "audio_second" -> "audio_seconds"
            "grounding" -> "search"
            else -> k
        }
    }
}

private val COST_LABELS_AR = mapOf(
    "cached_input" to "مدخلات مخزّنة",
    "uncached_input" to "مدخلات",
    "cache_write" to "تخزين مدخلات",
    "output" to "مخرجات",
    "thinking" to "تفكير",
    "image_output" to "صور مولّدة",
    "video_output" to "فيديو مولّد",
    "audio_output" to "صوت مولّد",
    "video_seconds" to "ثواني فيديو",
    "audio_seconds" to "ثواني صوت",
    "search" to "بحث",
    "other" to "أخرى",
)

private val COST_LABELS_EN = mapOf(
    "cached_input" to "Cached input",
    "uncached_input" to "Input",
    "cache_write" to "Cache write",
    "output" to "Output",
    "thinking" to "Thinking",
    "image_output" to "Generated images",
    "video_output" to "Generated video",
    "audio_output" to "Generated audio",
    "video_seconds" to "Video seconds",
    "audio_seconds" to "Audio seconds",
    "search" to "Search",
    "other" to "Other",
)

fun costLineLabelAr(key: String): String = COST_LABELS_AR[key] ?: "أخرى"
fun costLineLabelEn(key: String): String = COST_LABELS_EN[key] ?: "Other"

/** Distinctive vendor / backend names that must never appear in a user-visible label. */
private val BLOCKED_COST_WORDS = listOf(
    "gemini", "google", "vertex", "openai", "chatgpt", "claude", "anthropic", "deepseek",
    "nvidia", "veo", "omni", "imagen", "lyria", "nano banana", "nano-banana", "chirp",
    "gemma", "llama", "mistral", "qwen", "sora", "whisper", "gpt-", "argon", "carbon", "neon", "hydrogen",
    "جوجل", "جيميناي", "جيميني", "فيرتكس",
)

fun safeCostLabel(raw: String?): String? {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty() || s.equals("null", ignoreCase = true)) return null
    val lower = s.lowercase(Locale.ROOT)
    return if (BLOCKED_COST_WORDS.any { lower.contains(it) }) null else s
}

/** Tier ids → the names users already see. Unknown or unsafe ids stay hidden. */
fun costTierLabel(tier: String?): String? {
    val t = tier?.trim()?.lowercase(Locale.ROOT) ?: return null
    return when {
        t == "lite" || t == "text_lite" -> if (Lang.en) "Naje Lite" else "ناجي لايت"
        t == "core" || t == "text_core" -> if (Lang.en) "Naje Core" else "ناجي كور"
        t == "pro" || t == "text_pro" -> if (Lang.en) "Naje Pro" else "ناجي برو"
        t == "max" || t == "text_max" -> if (Lang.en) "Naje Max" else "ناجي ماكس"
        t == "ultra" || t == "text_ultra" -> if (Lang.en) "Naje Ultra" else "ناجي ألترا"
        t == "image_lite" -> if (Lang.en) "Naje Image Lite" else "ناجي صورة لايت"
        t == "image" -> if (Lang.en) "Naje Image" else "ناجي صورة"
        t == "image_pro" -> if (Lang.en) "Naje Image Pro" else "ناجي صورة برو"
        t == "video_lite" -> if (Lang.en) "Naje Video Lite" else "ناجي فيديو لايت"
        t == "video_core" || t == "video" -> if (Lang.en) "Naje Video" else "ناجي فيديو"
        t == "video_pro" -> if (Lang.en) "Naje Video Pro" else "ناجي فيديو برو"
        t == "voice_core" -> if (Lang.en) "Naje Voice" else "ناجي صوت"
        t == "voice_pro" -> if (Lang.en) "Naje Voice Pro" else "ناجي صوت برو"
        t == "live" -> if (Lang.en) "Naje Live" else "ناجي لايف"
        t == "computer" -> if (Lang.en) "Naje Computer" else "ناجي كمبيوتر"
        else -> null
    }
}

/** Feature names reuse the Settings mapping; server Arabic is accepted only after the vendor filter. */
fun costFeatureLabel(feature: String?, serverAr: String?): String? {
    val f = feature?.trim().orEmpty()
    if (f.isEmpty()) return null
    val safeAr = safeCostLabel(serverAr)
    return UsageStore.featureLabel(f, safeAr)
}

/** Latin digits, up to four decimals. 0.905 → "0.905", 0.0842 → "0.0842", 12.0 → "12". */
fun fmtCostPoints(v: Double): String {
    if (!v.isFinite() || v == 0.0) return "0"
    val a = kotlin.math.abs(v)
    val dp = when {
        a < 0.1 -> 4
        a < 10 -> 3
        a < 100 -> 2
        else -> 4
    }
    return String.format(Locale.US, "%.${dp}f", v).trimEnd('0').trimEnd('.')
}

/** "$0.0084" for small amounts, "$0.09" otherwise. */
fun fmtCostUsd(v: Double): String {
    if (!v.isFinite() || v <= 0.0) return "\$0"
    val a = kotlin.math.abs(v)
    val dp = if (a < 0.01) 4 else 2
    return "$" + String.format(Locale.US, "%.${dp}f", v)
}

private fun isMediaLine(line: ReplyCostLine): Boolean =
    line.key in setOf("image_output", "video_output", "audio_output") || line.unit in setOf("image", "video", "audio")

private fun unitNoun(line: ReplyCostLine): String {
    val media = isMediaLine(line)
    if (Lang.en) return when {
        media -> when {
            line.key.contains("image") || line.unit == "image" -> "images"
            line.key.contains("video") || line.unit == "video" -> "video"
            line.key.contains("audio") || line.unit == "audio" -> "audio"
            else -> ""
        }
        line.tokens != null -> "tokens"
        line.seconds != null -> "s"
        line.unit != null -> line.unit
        else -> ""
    }
    return when {
        media -> when {
            line.key.contains("image") || line.unit == "image" -> "صورة"
            line.key.contains("video") || line.unit == "video" -> "فيديو"
            line.key.contains("audio") || line.unit == "audio" -> "صوت"
            else -> ""
        }
        line.tokens != null -> "توكن"
        line.seconds != null -> "ث"
        line.unit != null -> when (line.unit) {
            "token" -> "توكن"
            "second", "seconds" -> "ثانية"
            else -> line.unit
        }
        else -> ""
    }
}

/** «1.875 نقطة/مليون» or «1.25 نقطة/ث» — the server's own unit rates, never derived vendor data. */
fun costUnitPrice(line: ReplyCostLine): String? {
    val noun = unitNoun(line)
    line.pointsPer1m?.let { p ->
        return if (Lang.en) "${fmtCostPoints(p)} pts / 1M" else "${fmtCostPoints(p)} نقطة/مليون"
    }
    line.usdPer1m?.let { u ->
        return if (Lang.en) "${fmtCostUsd(u)} / 1M" else "${fmtCostUsd(u)}/مليون"
    }
    line.pointsPerSecond?.let { p ->
        return if (Lang.en) "${fmtCostPoints(p)} pts/s" else "${fmtCostPoints(p)} نقطة/ث"
    }
    line.usdPerSecond?.let { u ->
        return if (Lang.en) "${fmtCostUsd(u)}/s" else "${fmtCostUsd(u)}/ث"
    }
    line.pointsPerUnit?.let { p ->
        return "${fmtCostPoints(p)}" + if (noun.isBlank()) "" else (if (Lang.en) " / $noun" else " / $noun")
    }
    line.usdPerUnit?.let { u ->
        return "${fmtCostUsd(u)}" + if (noun.isBlank()) "" else " / $noun"
    }
    return null
}

fun costQuantity(line: ReplyCostLine): String? {
    val noun = unitNoun(line)
    line.count?.takeIf { it > 0 && isMediaLine(line) }?.let { c ->
        return if (noun.isBlank()) c.toString() else "$c $noun"
    }
    line.tokens?.takeIf { it > 0 }?.let { t ->
        val n = String.format(Locale.US, "%,d", t)
        return if (noun.isBlank()) n else "$n $noun"
    }
    line.seconds?.takeIf { it > 0 }?.let { s ->
        return "${fmtCostPoints(s)} $noun".trim()
    }
    line.count?.takeIf { it > 0 }?.let { c ->
        return if (noun.isBlank()) c.toString() else "$c $noun"
    }
    return null
}

/** Subtle tappable control under a finished reply. Not a header chip and never a running counter. */
@Composable
fun ReplyCostAffordance(m: Msg, streaming: Boolean) {
    if (!UserFlags.metered || streaming) return
    if (m.role != "assistant" || m.kind in setOf("error", "insufficient", "note", "progress", "pending")) return
    val cost = m.costInfo ?: return
    var open by remember(m.id) { mutableStateOf(false) }
    val label = if (Lang.en) "${fmtCostPoints(cost.points)} pts · Details" else "${fmtCostPoints(cost.points)} نقطة · التفاصيل"
    Row(
        Modifier
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { open = true }
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Toll, null, Modifier.size(12.dp), tint = W.muted)
        Spacer(Modifier.width(5.dp))
        Text(label, color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (open) ReplyCostSheet(cost) { open = false }
}

/** Modal bottom sheet with the exact split: total first, then one row per non-zero line. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplyCostSheet(cost: ReplyCost, onDismiss: () -> Unit) {
    val dir = if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Tile, dragHandle = { NajeGrabber() }) {
        CompositionLocalProvider(LocalLayoutDirection provides dir) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 30.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (Lang.en) "Cost details" else "تفاصيل التكلفة",
                        Modifier.weight(1f),
                        color = Ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (cost.estimated) CostBadge(if (Lang.en) "Estimate" else "تقدير")
                }
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.Bottom) {
                    Text(fmtCostPoints(cost.points), color = Ink, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(5.dp))
                    Text(if (Lang.en) "points" else "نقطة", Modifier.padding(bottom = 6.dp), color = W.muted, fontSize = 13.sp)
                    cost.usd?.takeIf { it > 0 && (UserFlags.admin || UserTier.isAdmin) }?.let { u ->
                        Spacer(Modifier.width(10.dp))
                        Text("≈ ${fmtCostUsd(u)}", Modifier.padding(bottom = 6.dp), color = W.muted, fontSize = 13.sp)
                    }
                }
                val tier = costTierLabel(cost.tier)
                val feature = costFeatureLabel(cost.feature, cost.featureLabelAr)
                val meta = listOfNotNull(tier, feature).joinToString(" · ")
                if (meta.isNotBlank()) Text(meta, color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 2.dp))
                if (cost.estimated) {
                    Text(
                        if (Lang.en) "Estimated — finalised after settlement." else "تقدير — الرقم النهائي بعد التسوية.",
                        color = W.muted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = W.line)
                // OWNER-EDITS-1206 #21: the itemised input/output/cache split is admin only; everyone else sees the whole-reply cost.
                if (cost.lines.isNotEmpty() && (UserFlags.admin || UserTier.isAdmin)) {
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (Lang.en) "Item" else "البند", Modifier.weight(1.25f), color = W.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(if (Lang.en) "Unit price" else "سعر الوحدة", Modifier.weight(1.05f), color = W.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(if (Lang.en) "Qty" else "الكمية", Modifier.weight(0.8f), color = W.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                        Text(if (Lang.en) "Amount" else "المبلغ", Modifier.weight(0.8f), color = W.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                    }
                    cost.lines.forEach { line -> CostLineRow(line) }
                    HorizontalDivider(color = W.line, modifier = Modifier.padding(top = 4.dp))
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (Lang.en) "Total" else "المجموع", Modifier.weight(1f), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (Lang.en) "${fmtCostPoints(cost.points)} pts" else "${fmtCostPoints(cost.points)} نقطة",
                        color = Ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    cost.usd?.takeIf { it > 0 && (UserFlags.admin || UserTier.isAdmin) }?.let { u ->
                        Spacer(Modifier.width(8.dp))
                        Text(fmtCostUsd(u), color = W.muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CostLineRow(line: ReplyCostLine) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Text(
            line.label(),
            Modifier.weight(1.25f),
            color = Ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 16.sp,
        )
        Text(
            costUnitPrice(line) ?: "—",
            Modifier.weight(1.05f),
            color = W.muted,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            costQuantity(line) ?: "—",
            Modifier.weight(0.8f),
            color = W.muted,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            textAlign = TextAlign.End,
        )
        Column(Modifier.weight(0.8f), horizontalAlignment = Alignment.End) {
            Text(
                // No hard-coded price: only the server's own amount, or a dash when it sent none.
                if (line.points > 0.0) {
                    if (Lang.en) "${fmtCostPoints(line.points)} pts" else "${fmtCostPoints(line.points)} نقطة"
                } else {
                    "—"
                },
                color = Ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End,
            )
            line.usd?.takeIf { it > 0 }?.let { Text(fmtCostUsd(it), color = W.muted, fontSize = 10.sp, textAlign = TextAlign.End) }
        }
    }
}

@Composable
private fun CostBadge(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(W.amber.copy(alpha = .16f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(text, color = W.amber700, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}
