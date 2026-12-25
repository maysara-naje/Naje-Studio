package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
 * Settings → الاستخدام, rebuilt from scratch in the approved reference style
 * (light-grey page, big white rounded cards, floating header buttons with no
 * title word, nothing clipped under the header):
 *  - the usage board: one percentage of the plan total with a progress bar
 *    and per-category rows — no period selectors of any kind;
 *  - the balance on the same screen ([BalanceTopUpSection]): extra balance,
 *    top-up with NAJE's own packs, auto-recharge, monthly spend limit;
 *  - the real usage history, unfiltered, each row opening [ReplyCostSheet].
 * The percentage is server truth: [UsageSummary.percentUsed] comes from
 * GET /v1/usage/summary `percent_used`, or is derived in [UsageStore] from
 * the plan total (`plan_points`). When the server sends neither, the board
 * says so instead of inventing a number.
 * Gated by `meteredBilling=true` at the call site (flag off = untouched Settings).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun UsageHistorySheet(preview: Boolean = false, onDismiss: () -> Unit) {
    var rows by remember { mutableStateOf<List<UsageHistoryRow>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var nextBefore by remember { mutableStateOf<Long?>(null) }
    var loadingMore by remember { mutableStateOf(false) }
    var moreError by remember { mutableStateOf(false) }
    var openCost by remember { mutableStateOf<ReplyCost?>(null) }
    var generation by remember { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        val g = ++generation
        if (rows.isEmpty()) loading = true else refreshing = true
        error = false
        if (!preview) UsageStore.loadIfStale(force = true)
        val result = runCatching { if (preview) previewUsageHistory() else UsageHistoryApi.fetch(null) }
        if (g != generation) return
        result.onSuccess { p ->
            rows = p.rows
            hasMore = p.hasMore
            nextBefore = p.nextBefore
        }.onFailure { if (rows.isEmpty()) error = true }
        loading = false
        refreshing = false
    }

    suspend fun loadMore() {
        if (!hasMore || loadingMore) return
        val before = nextBefore ?: return
        val g = generation
        loadingMore = true
        moreError = false
        runCatching { UsageHistoryApi.fetch(before) }.onSuccess { p ->
            if (g == generation) {
                rows = rows + p.rows.filterNot { r -> rows.any { it.id == r.id } }
                hasMore = p.hasMore
                nextBefore = p.nextBefore
            }
        }.onFailure { if (g == generation) moreError = true }
        loadingMore = false
    }

    LaunchedEffect(Unit) {
        if (preview) {
            UsageStore.seedPreview()
            if (Billing.wallet.value == null) Billing.wallet.value = previewWallet()
            val p = previewUsageHistory()
            rows = p.rows
            loading = false
        } else {
            if (Billing.wallet.value == null) Billing.refreshWallet()
            UsageStore.loadIfStale()
            refresh()
        }
    }
    LaunchedEffect(list, rows.size, hasMore) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }.collect { last ->
            if (hasMore && !loadingMore && !moreError && rows.isNotEmpty() && last >= rows.size) loadMore()
        }
    }

    val pending = openCost
    if (pending != null) {
        ReplyCostSheet(pending) { openCost = null }
        return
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
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = list,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 4.dp, bottom = 28.dp),
                    ) {
                        item(key = "board") { UsageBoard(UsageStore.summary) }
                        item(key = "balance-topup") { BalanceTopUpSection(preview) }
                        item(key = "history-label") {
                            Text(
                                Loc.pick("سجل الاستخدام", "Usage history"),
                                color = W.muted, fontSize = 13.sp,
                                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 24.dp, bottom = 8.dp),
                            )
                        }
                        when {
                            loading && rows.isEmpty() -> item(key = "history-loading") {
                                SkeletonList(5, Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
                            }
                            error && rows.isEmpty() -> item(key = "history-error") {
                                ErrorRetry(
                                    Loc.pick("ما قدرنا نحمّل الاستخدام.", "Couldn't load usage."),
                                    onRetry = { scope.launch { refresh() } },
                                    modifier = Modifier.padding(top = 10.dp),
                                )
                            }
                            rows.isEmpty() -> item(key = "history-empty") {
                                EmptyState(
                                    icon = Icons.Outlined.History,
                                    title = Loc.pick("ما في استخدام مسجّل بعد", "No usage yet"),
                                    body = Loc.pick("كل رد محسوب بيظهر هون مع تفاصيل تكلفته.", "Every metered reply shows up here with its breakdown."),
                                )
                            }
                            else -> itemsIndexed(rows, key = { _, row -> row.id }) { i, row ->
                                val shape = when {
                                    rows.size == 1 -> RoundedCornerShape(28.dp)
                                    i == 0 -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                                    i == rows.lastIndex -> RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                                    else -> RoundedCornerShape(0.dp)
                                }
                                Column(Modifier.fillMaxWidth().clip(shape).background(SetCardBg)) {
                                    if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 64.dp, end = 20.dp).height(1.dp).background(W.line.copy(alpha = .7f)))
                                    UsageHistoryRowView(row) { openCost = row.cost }
                                }
                            }
                        }
                        if (moreError) item(key = "more-error") {
                            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(Loc.pick("ما قدرنا نحمّل الباقي.", "Couldn't load the rest."), color = W.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                TextButton({ scope.launch { loadMore() } }, Modifier.heightIn(min = 40.dp).floatingPill().padding(horizontal = 6.dp)) {
                                    Text(Loc.pick("إعادة المحاولة", "Retry"), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        if (loadingMore) item(key = "more") {
                            Text(
                                Loc.pick("عم نحمّل…", "Loading…"),
                                Modifier.fillMaxWidth().padding(14.dp),
                                color = W.muted,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** General settings shows only «الاستخدام ›»; the board, balance and history live on its own screen. */
@Composable
fun UsageSettingsRow(onOpen: () -> Unit) {
    SetRow(
        Loc.pick("الاستخدام", "Usage"),
        Icons.Outlined.Analytics,
        Loc.pick("النسبة والرصيد والسجل كاملًا", "Percentage, balance & full history"),
        onClick = onOpen,
    )
}

/**
 * The usage board: the plan's real name (or Naje Free), the used percentage
 * of the plan total on a progress bar, then one row per category with its
 * share. No period label or selector anywhere.
 */
@Composable
private fun UsageBoard(summary: UsageSummary?) {
    val plan = currentPlanName(Billing.wallet.value)
    Text(
        Loc.pick("حد $plan", "$plan limit"),
        color = W.muted, fontSize = 13.sp,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
    )
    SetCard(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
        if (summary == null) {
            Text(Loc.pick("عم نحمّل استخدامك…", "Loading your usage…"), color = W.muted, fontSize = 14.sp)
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

@Composable
private fun UsageHistoryRowView(row: UsageHistoryRow, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(W.zinc100), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.History, null, Modifier.size(16.dp), tint = W.muted)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                UsageStore.featureLabel(row.feature, row.featureLabelAr),
                color = Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOfNotNull(costTierLabel(row.tier), if (row.at > 0) walletDate(row.at) else null).joinToString(" · ")
            if (meta.isNotBlank()) Text(meta, color = W.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            Loc.pick("${fmtCostPoints(row.points)} نقطة", "${fmtCostPoints(row.points)} pts"),
            color = Ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Outlined.Info, null, Modifier.size(15.dp), tint = W.muted)
    }
}

private fun previewUsageHistory(): UsageHistoryPage {
    val now = System.currentTimeMillis()
    val row = UsageHistoryRow(
        id = "preview_1",
        at = now - 3_600_000L,
        feature = "chat",
        featureLabelAr = "دردشة",
        tier = "core",
        points = 1.0,
        cost = ReplyCost(
            points = 1.0,
            usd = 0.1,
            tier = "core",
            feature = "chat",
            lines = listOf(
                ReplyCostLine("cached_input", "مدخلات مخزّنة", "Cached input", tokens = 10_000, pointsPer1m = 5.0, points = 0.05),
                ReplyCostLine("uncached_input", "مدخلات", "Input", tokens = 2_000, pointsPer1m = 100.0, points = 0.2),
                ReplyCostLine("output", "مخرجات", "Output", tokens = 1_500, pointsPer1m = 500.0, points = 0.75),
            ),
        ),
    )
    return UsageHistoryPage(listOf(row), false, null)
}
