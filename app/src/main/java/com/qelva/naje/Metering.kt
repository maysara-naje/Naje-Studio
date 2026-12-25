package com.qelva.naje

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/**
 * nov27-12a: metered billing on the client (server spec 12s / 12s2). Everything here is silent unless the server reports
 * `meteredBilling=true` on GET /api/me/flags ([UserFlags.metered]). Never reads or writes NAJE_CAPS.
 *
 * SSE events handled alongside the legacy `newBalance` / `balance` / `consumedBalance` / `usage` ones (which keep working):
 *  - `{"meter":{balance,spent,held,cap,tokens:{in,out,cached,thinking},tool_seconds,phase,tier}}` → silent [LiveBalance] update.
 *  - `{"budget_reached":{spent,next_estimate,reason:"cap|balance",resume_token}}` → parsed into [MeterUi.budget].
 *  - `{"usage_warning":{percent,resets_at}}` (12s2) → parsed into [MeterUi.warning].
 *  NOTE: nothing in the UI reads [MeterUi.budget]/[MeterUi.warning] yet — there
 *  is no «كمّل؟» card and no ≥80 % banner on screen, and no resume call that
 *  sends the resume_token back. Parsing only, until that surface is built.
 * Nothing is drawn in chat headers and there is no per-message cost chip (owner t992u).
 */
data class MeterTokens(val input: Long = 0, val output: Long = 0, val cached: Long = 0, val thinking: Long = 0) {
    /** Visible input + visible output + thinking. `cached` is already part of `input` (the provider's prompt count
     *  includes it), so adding it here would count those tokens twice. */
    val total: Long get() = satAdd(satAdd(input.coerceAtLeast(0), output.coerceAtLeast(0)), thinking.coerceAtLeast(0))
}

private fun satAdd(a: Long, b: Long): Long = if (a > Long.MAX_VALUE - b) Long.MAX_VALUE else a + b

data class MeterSnapshot(
    val balance: Double?, val spent: Double, val held: Double, val cap: Double,
    val tokens: MeterTokens, val toolSeconds: Double, val phase: String, val tier: String?,
) {
    /** settle / done / stopped close the request; a refund may legitimately raise the balance at that point. */
    val isFinal: Boolean get() = phase == "settle" || phase == "done" || phase == "stopped"
}

data class BudgetReached(val spent: Double, val nextEstimate: Double, val reason: String, val resumeToken: String?) {
    val isBalance: Boolean get() = reason == "balance"
}

data class UsageWarning(val percent: Int, val resetsAt: Long)

object MeterParse {
    private fun num(o: JSONObject?, k: String): Double? =
        if (o != null && o.has(k) && !o.isNull(k)) o.optDouble(k).takeIf { it.isFinite() } else null

    /** `meter` payload, or null when the event isn't one. Only the wrapped `{meter:{…}}` shape is accepted (the Live call's own
     *  `type:"meter"` frames carry seconds/points, not a balance, and are left alone). */
    fun meter(ev: JSONObject?): MeterSnapshot? {
        val m = ev?.optJSONObject("meter") ?: return null
        val t = m.optJSONObject("tokens")
        fun tok(k: String) = (num(t, k) ?: 0.0).toLong().coerceAtLeast(0)
        return MeterSnapshot(
            balance = num(m, "balance"),
            spent = (num(m, "spent") ?: 0.0).coerceAtLeast(0.0),
            held = (num(m, "held") ?: 0.0).coerceAtLeast(0.0),
            cap = (num(m, "cap") ?: 0.0).coerceAtLeast(0.0),
            tokens = MeterTokens(tok("in"), tok("out"), tok("cached"), tok("thinking")),
            toolSeconds = (num(m, "tool_seconds") ?: num(m, "tool_s") ?: 0.0).coerceAtLeast(0.0),
            phase = m.optString("phase").ifBlank { "run" },
            tier = m.optString("tier").ifBlank { null },
        )
    }

    fun budget(ev: JSONObject?): BudgetReached? {
        val b = ev?.optJSONObject("budget_reached") ?: return null
        return BudgetReached(
            spent = (num(b, "spent") ?: 0.0).coerceAtLeast(0.0),
            nextEstimate = (num(b, "next_estimate") ?: 0.0).coerceAtLeast(0.0),
            reason = b.optString("reason").ifBlank { "cap" },
            resumeToken = b.optString("resume_token").ifBlank { null },
        )
    }

    fun warning(ev: JSONObject?): UsageWarning? {
        val w = ev?.optJSONObject("usage_warning") ?: return null
        val p = num(w, "percent") ?: num(w, "percent_used") ?: return null
        return UsageWarning(java.lang.Math.round(p).toInt().coerceIn(0, 100), parseTime(w.opt("resets_at")))
    }

    /** resets_at / expiresAt as epoch ms: accepts ms, seconds, or an ISO-8601 string. 0 = unknown or implausible. */
    fun parseTime(v: Any?): Long {
        val ms = when (v) {
            null, JSONObject.NULL -> 0L
            is Number -> v.toLong().let { if (it in 1..99_999_999_999L) it * 1000 else it }
            is String -> v.trim().toLongOrNull()?.let { parseTime(it) }
                ?: runCatching { java.time.Instant.parse(v.trim()).toEpochMilli() }.getOrDefault(0L)
            else -> 0L
        }
        return if (ms in 1..MAX_EPOCH_MS) ms else 0L
    }

    /** Anything past 2100 is a malformed field, not a reset date worth drawing. */
    private const val MAX_EPOCH_MS = 4_102_444_800_000L
}

/**
 * One per stream. Keeps the balance monotonic while a request runs: a `run` event may only lower it (a late or reordered
 * frame never raises it), the closing settle/done/stopped frame is taken as is (refund of the unused hold), and any `run`
 * frame after that close is stale and ignored.
 */
class MeterRun(val path: String = "", val isBuild: Boolean = false) {
    private var last: Double? = null
    private var closed = false

    fun accept(m: MeterSnapshot): Double? {
        val b = m.balance ?: return null
        if (m.isFinal) { closed = true; last = b; return b }
        if (closed) return null
        val prev = last
        if (prev != null && b > prev) return null
        last = b
        return b
    }

    companion object {
        /** Build turns go through /api/generate {type:"ui", mode:"build"} (not the single-page html stack) or /v1/build/…. */
        fun forRequest(path: String, body: JSONObject?): MeterRun = MeterRun(path,
            path.startsWith("/v1/build") || (body != null && body.optString("type") == "ui" && body.optString("mode") == "build" && body.optString("stack") != "html"))
    }
}

/** A budget stop waiting for the user's answer. */
data class BudgetPrompt(val info: BudgetReached, val isBuild: Boolean, val at: Long = System.currentTimeMillis())

/** Parsed meter state (Compose snapshot state; written on the main thread from the stream readers).
 *  [last] feeds nothing either today; [budget]/[warning] await a UI consumer (see file header). */
object MeterUi {
    var budget by mutableStateOf<BudgetPrompt?>(null)
    var warning by mutableStateOf<UsageWarning?>(null)
    /** Last meter frame (kept for the Settings usage page refresh, never drawn in chat). */
    var last by mutableStateOf<MeterSnapshot?>(null)
    /** One nudge per app session (low balance / ≥80 %). */
    var nudgeDismissed by mutableStateOf(false)
    var showUsage by mutableStateOf(false)
}

object Metering {
    /** Called for every SSE event by [Backend.sse] and [streamNajeSse] on the main thread. Returns true when it was a meter event. */
    fun ingest(ev: JSONObject, run: MeterRun): Boolean {
        MeterParse.meter(ev)?.let { m ->
            MeterUi.last = m
            run.accept(m)?.let { LiveBalance.set(it) }
            if (m.isFinal) UsageStore.markStale()
            return true
        }
        if (!UserFlags.metered) return false
        MeterParse.budget(ev)?.let { b -> MeterUi.budget = BudgetPrompt(b, run.isBuild); UsageStore.markStale(); return true }
        MeterParse.warning(ev)?.let { w -> MeterUi.warning = w; return true }
        return false
    }
}

/** Feature totals row for the breakdown. */
data class FeatureUse(val feature: String, val labelAr: String, val points: Double, val jobs: Int)

/** Summary for the Settings usage page and the in-chat nudge. Built from GET /v1/usage (aggregates, plan_points, percent_used) + the wallet. */
data class UsageSummary(
    val period: String, val percentUsed: Int?, val resetsAt: Long, val creditsBalance: Double?, val balance: Double?,
    val planPoints: Double, val today: Double, val week: Double, val month: Double, val byFeature: List<FeatureUse>,
    /** nov30-30a: optional USD companions for the points totals (null when the server omits them). */
    val todayUsd: Double? = null, val weekUsd: Double? = null, val monthUsd: Double? = null,
)

object UsageStore {
    var summary by mutableStateOf<UsageSummary?>(null)
    /** True when the last load attempt failed and there is nothing to show yet —
     *  the board offers a retry instead of loading forever. */
    var loadFailed by mutableStateOf(false)
    private var loadedAt = 0L
    private var stale = true
    fun markStale() { stale = true }

    /** Debug preview only: sample totals so the coloured usage breakdown
     *  renders without a server. Production summaries still come from
     *  /v1/usage only; this is never called on a real account path. */
    fun seedPreview() {
        if (summary != null) return
        summary = UsageSummary(
            period = "month", percentUsed = 82,
            resetsAt = System.currentTimeMillis() + 12L * 86400000,
            creditsBalance = 50.0, balance = 137.5, planPoints = 500.0,
            today = 24.0, week = 138.0, month = 412.0,
            byFeature = listOf(
                FeatureUse("video", "فيديو", 95.0, 9),
                FeatureUse("build", "بيلد", 84.0, 14),
                FeatureUse("image", "صور", 68.0, 31),
                FeatureUse("bot_assistant", "مساعدك", 57.0, 22),
                FeatureUse("chat", "دردشة", 42.0, 58),
                FeatureUse("brand", "الهوية", 36.0, 6),
                FeatureUse("voice", "صوت", 18.0, 11),
                FeatureUse("other_studios", "أخرى", 12.0, 4),
            ),
        )
        stale = false
    }

    suspend fun loadIfStale(force: Boolean = false) {
        if (PreviewFlags.preview) { seedPreview(); return }
        // Not gated on UserFlags.metered: Settings → الاستخدام is always
        // reachable, and GET /v1/usage is a read of the user's own usage
        // (the history and balance on the same screen were never gated).
        // Gating only this load left the board on «عم نحمّل استخدامك…»
        // forever whenever the flag was off or had not loaded yet.
        val now = System.currentTimeMillis()
        if (!force && !stale && now - loadedAt < 60_000) return
        if (!force && summary != null && now - loadedAt < 15_000) return
        loadFailed = false
        runCatching { load() }
            .onSuccess { summary = it; stale = false; loadedAt = System.currentTimeMillis() }
            .onFailure { if (summary == null) loadFailed = true }
    }

    suspend fun load(): UsageSummary {
        if (Billing.wallet.value == null) Billing.refreshWallet()
        // Parse + fold on IO: loadIfStale is called from Settings' LaunchedEffect
        // (main dispatcher), and the 30-day payload must not parse there.
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            // /v1/usage carries the aggregates + plan_points + percent_used.
            // (There is no /v1/usage/summary route on the server; calling it
            // only added a guaranteed 404 to every load.)
            val usage = JSONObject(Backend.get("/v1/usage?days=30"))
            fromJson(usage, null, Billing.wallet.value)
        }
    }

    fun fromJson(usage: JSONObject?, sum: JSONObject?, wallet: JSONObject?): UsageSummary {
        fun d(o: JSONObject?, k: String) = if (o != null && o.has(k) && !o.isNull(k)) o.optDouble(k).takeIf { it.isFinite() } else null
        fun pts(o: JSONObject?, k: String) = o?.optJSONObject(k)?.let { d(it, "points") } ?: d(o, k) ?: 0.0
        fun usd(o: JSONObject?, k: String) = o?.optJSONObject(k)?.let { d(it, "usd") }?.takeIf { it > 0 }
        val planPoints = d(usage, "plan_points")?.takeIf { it > 0 } ?: d(sum, "plan_points")?.takeIf { it > 0 } ?: 0.0
        val month = pts(usage, "month")
        val period = sum?.optString("period")?.ifBlank { null } ?: "month"
        // The fallback percentage must use the same window as the plan (weekly plans exist), not always the month.
        val periodSpend = when {
            period.equals("week", ignoreCase = true) -> pts(usage, "week")
            period.equals("day", ignoreCase = true) || period.equals("today", ignoreCase = true) -> pts(usage, "today")
            else -> month
        }
        val byFeat = (sum?.optJSONArray("breakdown_by_feature") ?: usage?.optJSONArray("by_feature"))?.let { feats(it) }
            ?: sum?.optJSONObject("breakdown_by_feature")?.let { o -> o.keys().asSequence().map { k -> FeatureUse(k, featureLabel(k, null), o.optDouble(k, 0.0), 0) }.toList() }
            ?: emptyList()
        val subRenew = wallet?.optJSONArray("subscriptions")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.filter { it.optBoolean("active") }.maxOfOrNull { MeterParse.parseTime(it.opt("renewsAt")) } } ?: 0L
        val resets = MeterParse.parseTime(sum?.opt("resets_at")).takeIf { it > 0 } ?: subRenew
        val pct = (d(sum, "percent_used") ?: d(usage, "percent_used"))?.let { java.lang.Math.round(it).toInt().coerceIn(0, 100) }
            ?: if (planPoints > 0) java.lang.Math.round((periodSpend / planPoints) * 100).toInt().coerceIn(0, 100) else null
        val credits = d(sum, "credits_balance") ?: wallet?.optJSONArray("lots")?.let { a ->
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.filter { val s = it.optString("source"); s.startsWith("play_inapp") || s == "google_play" || s == "paypal" || s.startsWith("topup") }
                .sumOf { it.optDouble("points", 0.0).takeIf { p -> p.isFinite() && p > 0 } ?: 0.0 } }
        return UsageSummary(
            period = period,
            percentUsed = pct, resetsAt = resets, creditsBalance = credits,
            balance = d(usage, "balance") ?: d(wallet, "balance"),
            planPoints = planPoints, today = pts(usage, "today"), week = pts(usage, "week"), month = month,
            byFeature = byFeat.filter { it.points > 0 }.sortedByDescending { it.points },
            todayUsd = usd(usage, "today"), weekUsd = usd(usage, "week"), monthUsd = usd(usage, "month"),
        )
    }

    private fun feats(a: JSONArray) = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
        val f = o.optString("feature").ifBlank { "other" }
        FeatureUse(f, featureLabel(f, o.optString("label_ar").ifBlank { null }), o.optDouble("points", 0.0).takeIf { it.isFinite() } ?: 0.0, o.optInt("jobs", 0))
    }

    /** Plain feature names (Arabic first). No provider or model names, ever. */
    fun featureLabel(feature: String, serverAr: String?): String {
        val f = feature.lowercase(java.util.Locale.ROOT)
        val (ar, en) = when {
            f.contains("build") || f == "website" || f == "ui" -> "بيلد" to "Build"
            f.contains("developer") || f == "dev" || f == "source" -> "المطوّر" to "Developer"
            f.contains("brand") || f.contains("ident") -> "الهوية" to "Brand"
            f.contains("video") || f.contains("clip") || f.contains("motion") -> "فيديو" to "Video"
            f.contains("image") || f.contains("design") -> "صور" to "Images"
            f.contains("tts") || f.contains("stt") || f.contains("audio") || f.contains("voice") || f.contains("music") ||
                f == "live" || f.startsWith("live_") -> "صوت" to "Voice"
            f.contains("computer") || f.contains("sandbox") || f.contains("browser") -> "كمبيوتر" to "Computer"
            f.contains("bot") -> "مساعدك" to "Assistant"
            f.contains("chat") || f.contains("text") || f.contains("agent") || f == "general" -> "دردشة" to "Chat"
            f.contains("search") -> "بحث" to "Search"
            f.contains("storage") -> "تخزين" to "Storage"
            else -> (serverAr ?: "أخرى") to "Other"
        }
        return Loc.pick(ar, en)
    }

    fun tierLabel(t: String?): String? = when (t?.lowercase(java.util.Locale.ROOT)) {
        "lite" -> Loc.pick("خفيف", "Light")
        "core" -> Loc.pick("أساسي", "Standard")
        "pro" -> Loc.pick("متقدّم", "Advanced")
        else -> null
    }
}

/** «بتتجدد بعد 5 ساعات» / «بتتجدد 12 شباط 2027». Latin digits, per the app's Arabic number rule. */
fun resetPhrase(ms: Long, now: Long = System.currentTimeMillis()): String? {
    if (ms <= 0) return null
    val left = ms - now
    if (left <= 0) return Loc.pick("بتتجدد قريباً", "resets soon")
    val h = (left / 3_600_000L).toInt()
    return when {
        h < 1 -> Loc.pick("بتتجدد بأقل من ساعة", "resets in under an hour")
        h == 1 -> Loc.pick("بتتجدد بعد ساعة", "resets in 1 h")
        h == 2 -> Loc.pick("بتتجدد بعد ساعتين", "resets in 2 h")
        h < 11 -> Loc.pick("بتتجدد بعد $h ساعات", "resets in $h h")
        h < 24 -> Loc.pick("بتتجدد بعد $h ساعة", "resets in $h h")
        else -> Loc.pick("بتتجدد ${walletDate(ms)}", "resets on ${walletDate(ms)}")
    }
}
