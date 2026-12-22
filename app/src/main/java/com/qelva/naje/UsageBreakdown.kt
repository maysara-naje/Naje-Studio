package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Usage breakdown by category, drawn from the real server totals the client
 * already loads ([UsageSummary.byFeature] from /v1/usage/summary
 * `breakdown_by_feature` or /v1/usage `by_feature`, plus `plan_points`,
 * `percent_used`, `resets_at`, `credits_balance`). No numbers are invented:
 * a category only appears when the server reported points for it, and the
 * percentages are points ÷ total categorized points (labelled «of usage»)
 * and, when the plan total is known, points ÷ plan points («of your plan»).
 *
 * Server contract still missing for a fully exact screen (documented in the
 * PR): a closed category enum from the server instead of client substring
 * mapping, the breakdown window tied explicitly to the plan period
 * (period starts/ends), and a true plan-remaining field (balance here is
 * the whole wallet, credits included).
 */
enum class UsageCategory(val ar: String, val en: String, val color: Color) {
    IMAGE("صور", "Images", Color(0xFFDB2777)),
    VIDEO("فيديو", "Video", Color(0xFF7C3AED)),
    CHAT("دردشة", "Chat", Color(0xFF2563EB)),
    VOICE("صوت", "Voice", Color(0xFFEA580C)),
    ASSISTANT("مساعدك", "Your Assistant", Color(0xFF0D9488)),
    BUILD("ناجي بيلد", "Naje Build", Color(0xFF18181B)),
    BRAND("ناجي براند", "Naje Brand", Color(0xFFC2410C)),
    OTHER("باقي الاستوديوهات", "Other studios", Color(0xFF71717A)),
}

data class CategoryUse(val category: UsageCategory, val points: Double, val jobs: Int)

/** Map one server `feature` value to a display category. Order matters:
 *  brand before image (brand_image), assistant before chat, build before ui. */
fun usageCategoryOf(feature: String): UsageCategory {
    val f = feature.lowercase(java.util.Locale.ROOT)
    return when {
        f.contains("brand") || f.contains("ident") -> UsageCategory.BRAND
        f.contains("bot") || f.contains("assistant") || f.contains("musaidak") -> UsageCategory.ASSISTANT
        f.contains("build") || f == "website" || f == "ui" || f.contains("uidesign") -> UsageCategory.BUILD
        f.contains("video") || f.contains("clip") || f.contains("motion") -> UsageCategory.VIDEO
        f.contains("image") || f.contains("design") -> UsageCategory.IMAGE
        f.contains("tts") || f.contains("stt") || f.contains("audio") || f.contains("voice") ||
            f.contains("music") || f == "live" || f.startsWith("live_") -> UsageCategory.VOICE
        f.contains("chat") || f.contains("text") || f == "general" -> UsageCategory.CHAT
        else -> UsageCategory.OTHER
    }
}

/** Fold per-feature totals into categories, largest first, empties dropped. */
fun usageCategories(byFeature: List<FeatureUse>): List<CategoryUse> =
    byFeature.filter { it.points > 0 }
        .groupBy { usageCategoryOf(it.feature) }
        .map { (cat, rows) -> CategoryUse(cat, rows.sumOf { it.points }, rows.sumOf { it.jobs }) }
        .filter { it.points > 0 }
        .sortedByDescending { it.points }

private fun pctText(part: Double, whole: Double): String {
    if (whole <= 0) return "0%"
    val p = part / whole * 100
    return if (p >= 10 || p == 0.0) "${Math.round(p)}%" else String.format(java.util.Locale.US, "%.1f%%", p)
}

/** Stacked colour bar + per-category points/percent rows. Renders nothing
 *  when the server sent no categorized usage yet. */
@Composable
fun UsageBreakdown(summary: UsageSummary?, modifier: Modifier = Modifier) {
    val cats = usageCategories(summary?.byFeature.orEmpty())
    if (summary == null || cats.isEmpty()) return
    val total = cats.sumOf { it.points }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        summary.percentUsed?.let { pct ->
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$pct%", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.padding(bottom = 4.dp)) {
                    Text(Loc.pick("من إجمالي الباقة", "of your plan"), color = W.muted, fontSize = 12.sp)
                    resetPhrase(summary.resetsAt)?.let {
                        Text(it, color = W.muted, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        // Stacked bar: one segment per category, width = share of usage.
        Row(
            Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(W.zinc100),
        ) {
            cats.forEach { c ->
                val share = (c.points / total).toFloat()
                if (share > 0f) Box(Modifier.weight(share).fillMaxHeight().background(c.category.color))
            }
        }
        Spacer(Modifier.height(6.dp))
        cats.forEach { c ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(c.category.color))
                Spacer(Modifier.width(10.dp))
                Text(
                    Loc.pick(c.category.ar, c.category.en),
                    Modifier.weight(1f),
                    color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                )
                Text(
                    fmtCostPoints(c.points) + " " + Loc.pick("نقطة", "pts"),
                    color = W.muted, fontSize = 12.sp,
                )
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(pctText(c.points, total), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(Loc.pick("من الاستخدام", "of usage"), color = W.muted, fontSize = 10.sp)
                }
                if (summary.planPoints > 0) {
                    Spacer(Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(pctText(c.points, summary.planPoints), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(Loc.pick("من إجمالي الباقة", "of your plan"), color = W.muted, fontSize = 10.sp)
                    }
                }
            }
        }
        summary.creditsBalance?.takeIf { it > 0 }?.let { credits ->
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(Loc.pick("رصيد إضافي", "Extra balance"), Modifier.weight(1f), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    fmtCostPoints(credits) + " " + Loc.pick("نقطة", "pts"),
                    color = W.muted, fontSize = 12.sp,
                )
            }
        }
    }
}
