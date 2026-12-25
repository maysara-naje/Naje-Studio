package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** One `GET /v1/usage/history` row (12s cursor list + the nov30 `cost` object). */
data class UsageHistoryRow(
    val id: String,
    val at: Long,
    val feature: String,
    val featureLabelAr: String?,
    val tier: String?,
    val points: Double,
    val cost: ReplyCost?,
    val parentJobId: String? = null,
)

data class UsageHistoryPage(
    val rows: List<UsageHistoryRow>,
    val hasMore: Boolean,
    val nextBefore: Long?,
)

object UsageHistoryParse {
    /** Accepts the padded object shape and a bare array of rows (both seen on old and new servers). */
    fun parse(raw: String?): UsageHistoryPage {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return UsageHistoryPage(emptyList(), false, null)
        val root = runCatching { JSONObject(text) }.getOrNull()
        if (root != null) return page(root)
        val arr = runCatching { JSONArray(text) }.getOrNull()
        return UsageHistoryPage(rows(arr), false, null)
    }

    fun page(root: JSONObject?): UsageHistoryPage {
        if (root == null) return UsageHistoryPage(emptyList(), false, null)
        val arr = root.optJSONArray("data")
            ?: root.optJSONArray("rows")
            ?: root.optJSONArray("items")
            ?: root.optJSONArray("history")
            ?: root.optJSONArray("usage")
            ?: if (root.has("at") || root.has("id") || root.has("points")) JSONArray().put(root) else null
        val next = MeterParse.parseTime(root.opt("next_before")).takeIf { it > 0 }
            ?: MeterParse.parseTime(root.opt("nextBefore")).takeIf { it > 0 }
        return UsageHistoryPage(
            rows = rows(arr),
            hasMore = root.optBoolean("has_more", root.optBoolean("hasMore", false)),
            nextBefore = next,
        )
    }

    private fun rows(arr: JSONArray?): List<UsageHistoryRow> {
        if (arr == null) return emptyList()
        val out = ArrayList<UsageHistoryRow>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val points = o.optDouble("points").takeIf { it.isFinite() && it >= 0 } ?: 0.0
            val cost = CostParse.reply(o.optJSONObject("cost"))
            if (points <= 0.0 && cost == null) continue
            val feature = o.optString("feature").trim().ifBlank { "other" }
            val tier = o.optString("tier").trim().lowercase(java.util.Locale.ROOT).ifBlank { null }
            val featureAr = safeCostLabel(o.optString("feature_label_ar").ifBlank { o.optString("label_ar") })
            val at = MeterParse.parseTime(o.opt("at"))
                .takeIf { it > 0 }
                ?: MeterParse.parseTime(o.opt("created_at")).takeIf { it > 0 }
                ?: 0L
            val rowCost = cost ?: ReplyCost(
                points = points,
                tier = tier,
                feature = feature,
                featureLabelAr = featureAr,
            )
            out += UsageHistoryRow(
                id = o.optString("id").ifBlank { "${at}_${feature}_$i" },
                at = at,
                feature = feature,
                featureLabelAr = featureAr,
                tier = tier,
                points = points.takeIf { it > 0 } ?: rowCost.points,
                cost = rowCost,
                parentJobId = o.optString("parent_job_id").ifBlank { o.optString("parentJobId") }.ifBlank { null },
            )
        }
        return out
    }
}

/** Cursor fetch for Settings → الاستخدام. Silent on old servers (404/503 surfaces as an error state). */
object UsageHistoryApi {
    suspend fun fetch(before: Long? = null, limit: Int = 30): UsageHistoryPage {
        val path = buildString {
            append("/v1/usage/history?limit=").append(limit.coerceIn(1, 100))
            if (before != null && before > 0) append("&before=").append(before)
        }
        val body = Backend.get(path)
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { UsageHistoryParse.parse(body) }
    }
}


/**
 * Settings → الاستخدام, in the approved reference style (light-grey page,
 * big white rounded cards, floating header buttons with no title word,
 * nothing clipped under the header):
 *  - the usage board: one percentage of the plan total with a progress bar
 *    and per-category rows — no period selectors of any kind;
 *  - the balance on the same screen ([BalanceTopUpSection]): extra balance,
 *    top-up with NAJE's own packs, auto-recharge, monthly spend limit.
 * The long per-reply usage history list is gone from this screen (owner,
 * 2026-12-25); [UsageHistoryParse]/[UsageHistoryApi] stay as the client of
 * the still-live GET /v1/usage/history endpoint.
 * The percentage is server truth: [UsageSummary.percentUsed] comes from
 * GET /v1/usage `percent_used`, or is derived in [UsageStore] from the plan
 * total (`plan_points`). When the server sends neither, the board says so
 * instead of inventing a number, and a failed load offers a retry instead
 * of loading forever.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun UsageHistorySheet(preview: Boolean = false, onDismiss: () -> Unit) {
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        refreshing = true
        if (!preview) {
            if (Billing.wallet.value == null) Billing.refreshWallet()
            UsageStore.loadIfStale(force = true)
        }
        refreshing = false
    }

    LaunchedEffect(Unit) {
        if (preview) {
            UsageStore.seedPreview()
            if (Billing.wallet.value == null) Billing.wallet.value = previewWallet()
        } else {
            if (Billing.wallet.value == null) Billing.refreshWallet()
            UsageStore.loadIfStale()
        }
    }

    val dir = Lang.layoutDirection
    SettingsSubScreen(onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides dir) {
            Column(
                Modifier.fillMaxSize().background(SetBg).statusBarsPadding().navigationBarsPadding()
                    .padding(horizontal = 16.dp).padding(top = 12.dp),
            ) {
                // Floating header only: back card opposite the three-dots card,
                // no title word, and the scroll below starts clear of it.
                AssistantCenteredHeader(Loc.pick("الاستخدام", "Usage"), onBack = onDismiss)
                androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { scope.launch { refresh() } },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            .padding(top = 4.dp, bottom = 28.dp),
                    ) {
                        UsageBoard(UsageStore.summary) { scope.launch { refresh() } }
                        BalanceTopUpSection(preview)
                    }
                }
            }
        }
    }
}

/** General settings shows only «الاستخدام ›»; the board and balance live on its own screen. */
@Composable
fun UsageSettingsRow(onOpen: () -> Unit) {
    SetRow(
        Loc.pick("الاستخدام", "Usage"),
        Icons.Outlined.Analytics,
        Loc.pick("النسبة والرصيد الإضافي", "Percentage & extra balance"),
        onClick = onOpen,
    )
}

/**
 * The usage board: the plan's real name (or Naje Free), the used percentage
 * of the plan total on a progress bar, then one row per category with its
 * share. No period label or selector anywhere.
 */
@Composable
private fun UsageBoard(summary: UsageSummary?, onRetry: () -> Unit = {}) {
    val plan = currentPlanName(Billing.wallet.value)
    Text(
        Loc.pick("حد $plan", "$plan limit"),
        color = W.muted, fontSize = 13.sp,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
    )
    SetCard(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
        if (summary == null) {
            if (UsageStore.loadFailed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        Loc.pick("ما قدرنا نحمّل استخدامك.", "Couldn't load your usage."),
                        color = W.muted, fontSize = 14.sp, modifier = Modifier.weight(1f),
                    )
                    Text(
                        Loc.pick("إعادة المحاولة", "Retry"), color = Ink, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(CircleShape)
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            } else {
                Text(Loc.pick("عم نحمّل استخدامك…", "Loading your usage…"), color = W.muted, fontSize = 14.sp)
            }
            return@SetCard
        }
        val pct = summary.percentUsed
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                pct?.let { "$it%" } ?: "—%",
                color = Ink, fontSize = 34.sp, fontWeight = FontWeight.Bold, fontFamily = Cairo,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.padding(bottom = 6.dp)) {
                Text(Loc.pick("من الإجمالي", "of the total"), color = W.muted, fontSize = 13.sp)
                resetPhrase(summary.resetsAt)?.let {
                    Text(it, color = W.muted, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(W.zinc100)) {
            val share = (pct ?: 0) / 100f
            if (share > 0f) Box(Modifier.fillMaxWidth(share).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(NajeAccent.color))
        }
        if (pct == null) {
            Text(
                Loc.pick(
                    "النسبة بتظهر لما يوصل إجمالي نقاط باقتك من الخادم.",
                    "The percentage appears once your plan total arrives from the server.",
                ),
                color = W.muted, fontSize = 12.sp, lineHeight = 17.sp,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        val cats = usageCategories(summary.byFeature)
        if (cats.isNotEmpty()) {
            val totalUsed = cats.sumOf { it.points }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .7f)))
            cats.forEach { c ->
                // Share of the plan total when the server sent it; otherwise
                // share of the recorded usage, labelled as such.
                val ofPlan = summary.planPoints > 0
                val sharePct = when {
                    ofPlan -> Math.round(c.points / summary.planPoints * 100)
                    totalUsed > 0 -> Math.round(c.points / totalUsed * 100)
                    else -> 0L
                }
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(c.category.color))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        Loc.pick(c.category.ar, c.category.en),
                        Modifier.weight(1f),
                        color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        Loc.pick("${fmtCostPoints(c.points)} نقطة", "${fmtCostPoints(c.points)} pts"),
                        color = W.muted, fontSize = 12.sp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("$sharePct%", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (ofPlan) Loc.pick("من الإجمالي", "of total") else Loc.pick("من الاستخدام", "of usage"),
                        color = W.muted, fontSize = 12.sp,
                    )
                }
            }
        }
    }
    Text(
        Loc.pick(
            "النسبة محسوبة من إجمالي نقاط باقتك، ورصيدك الإضافي بنفس الشاشة تحت.",
            "The percentage is of your plan's total points; your extra balance is below on this screen.",
        ),
        color = W.muted, fontSize = 13.sp, lineHeight = 19.sp,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 12.dp),
    )
}
