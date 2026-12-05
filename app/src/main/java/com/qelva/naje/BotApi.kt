package com.qelva.naje

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Network client for Naje Bot runtime (P01-03, P01-04, P01-05, P01-09).
 * Lives in its own file so Api.kt stays untouched.
 *
 * Security & resilience rules:
 * - Auth token is sent strictly via `Authorization: Bearer` header, never in URL query params or logs.
 * - All endpoints fail closed: 404/405/501/503 become [BotApiResult.ComingSoon] / [BotStreamSignal.ComingSoon] ("قريباً"), never a crash.
 * - Feature flags (`NAJE_BOT_*`) default OFF until explicitly reported true by the server for the signed-in user.
 */

sealed class BotApiResult<out T> {
    data class Success<T>(val data: T) : BotApiResult<T>()
    data class ComingSoon(
        val messageAr: String = "ميزة ناجي بوت قريباً على حسابك.",
        val messageEn: String = "Naje Bot is coming soon to your account.",
        /** HTTP status that produced this state, when known (e.g. 404 route-missing vs 200 disabled payload). */
        val httpCode: Int? = null,
        /** Machine-readable cause: "missing" (route not mounted), "disabled" (flag/feature off), or null (unknown). */
        val reason: String? = null,
    ) : BotApiResult<Nothing>() {
        /** True only when the server route itself is not mounted (404/405/501), as opposed to a disabled feature. */
        fun isRouteMissing(): Boolean = httpCode == 404 || httpCode == 405 || httpCode == 501
        /** True only when the HTTP method is not allowed (405): the only case where a method fallback is valid. */
        fun isMethodNotAllowed(): Boolean = httpCode == 405
    }
    data class Error(
        val error: BotArabicError,
        val httpCode: Int = 0,
    ) : BotApiResult<Nothing>()
}

sealed class BotStreamSignal {
    data class Connected(val reconnected: Boolean, val lastEventId: String?) : BotStreamSignal()
    data class Event(val event: BotEvent) : BotStreamSignal()
    data class Reconnecting(val attempt: Int, val delayMs: Long, val lastEventId: String?) : BotStreamSignal()
    data class ComingSoon(
        val messageAr: String = "بث أحداث ناجي بوت قريباً.",
        val messageEn: String = "Naje Bot live stream is coming soon.",
    ) : BotStreamSignal()
    data class Closed(val reason: String) : BotStreamSignal()
    data class Failure(val error: BotArabicError, val terminal: Boolean) : BotStreamSignal()
}

/**
 * Per-user `NAJE_BOT_*` feature flags reported by the server.
 * Default OFF: the experimental Settings entry stays hidden unless at least one `NAJE_BOT_*` flag is `true`.
 */
object BotFeatureFlags {
    private const val CACHE_TTL_MS = 30_000L

    var flags by mutableStateOf<Map<String, Boolean>>(emptyMap())
        private set
    var loaded by mutableStateOf(false)
        private set

    @Volatile private var forUid: String? = null
    @Volatile private var fetchedAtMs: Long = 0L

    /** True iff the server explicitly enabled at least one `NAJE_BOT_*` flag for this user. */
    val anyBotFlagEnabled: Boolean
        get() = flags.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }

    /**
     * True when the server enables bot computer controls for this user.
     * Respects explicit `NAJE_BOT_COMPUTER_CONTROLS` / `NAJE_BOT_COMPUTER` / `NAJE_BOT_COMPUTER_TOOLS`
     * overrides, falling back to [anyBotFlagEnabled]. Default OFF when no `NAJE_BOT_*` flags are active.
     */
    val computerControlsEnabled: Boolean
        get() = isComputerControlsEnabled(flags)

    fun isComputerControlsEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_COMPUTER_USE"]?.let { return it }
        flagMap["NAJE_BOT_COMPUTER_CONTROLS"]?.let { return it }
        flagMap["NAJE_BOT_COMPUTER"]?.let { return it }
        flagMap["NAJE_BOT_COMPUTER_TOOLS"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True only when the server enables the computer-use handoff/screenshot surfaces (`17a`, `17s`).
     * No fallback to unrelated `NAJE_BOT_*` flags: computer-use must be explicitly reported.
     */
    val computerUseEnabled: Boolean
        get() = isComputerUseEnabled(flags)

    fun isComputerUseEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_COMPUTER_USE"]?.let { return it }
        flagMap["NAJE_BOT_COMPUTER_USE_UI"]?.let { return it }
        return false
    }

    /**
     * True when the server enables parallel subagent cards & transcript viewer (`P03-06`, `P03-11`).
     * Respects explicit `NAJE_BOT_SUBAGENTS` / `NAJE_BOT_SUBAGENT_BUS` / `NAJE_BOT_SUBAGENTS_UI`
     * overrides, falling back to [anyBotFlagEnabled]. Default OFF when no `NAJE_BOT_*` flags are active.
     */
    val subagentsEnabled: Boolean
        get() = isSubagentsEnabled(flags)

    fun isSubagentsEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_SUBAGENTS"]?.let { return it }
        flagMap["NAJE_BOT_SUBAGENT_BUS"]?.let { return it }
        flagMap["NAJE_BOT_SUBAGENTS_UI"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables structured Bot Memory UI («شو بتعرف عني» + save suggestions, `P04-04`/`P04-05`).
     * Respects explicit `NAJE_BOT_MEMORY` / `NAJE_BOT_MEMORY_UI` / `NAJE_BOT_MEMORY_API` overrides,
     * falling back to [anyBotFlagEnabled]. Default OFF when no `NAJE_BOT_*` flags are active.
     */
    val memoryEnabled: Boolean
        get() = isMemoryEnabled(flags)

    fun isMemoryEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_MEMORY"]?.let { return it }
        flagMap["NAJE_BOT_MEMORY_UI"]?.let { return it }
        flagMap["NAJE_BOT_MEMORY_API"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables the live Todos panel (`P04-08`).
     * Respects explicit `NAJE_BOT_TODOS` / `NAJE_BOT_TASKS` overrides, falling back to [anyBotFlagEnabled].
     */
    val todosEnabled: Boolean
        get() = isTodosEnabled(flags)

    fun isTodosEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_TODOS"]?.let { return it }
        flagMap["NAJE_BOT_TASKS"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables the filtered Tasks & Queues screen (`P04-09`).
     * Respects explicit `NAJE_BOT_TASKS` / `NAJE_BOT_TASKS_UI` overrides, falling back to [anyBotFlagEnabled].
     */
    val tasksScreenEnabled: Boolean
        get() = isTasksScreenEnabled(flags)

    fun isTasksScreenEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_TASKS"]?.let { return it }
        flagMap["NAJE_BOT_TASKS_UI"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables the Naje Bot Skills Catalog & SKILL.md upgrade (`P05-03`, `P05-04`, `P05-07`).
     * Respects explicit `NAJE_BOT_SKILLS` / `NAJE_BOT_SKILLS_CATALOG` / `NAJE_BOT_SKILL_GATE` overrides,
     * falling back to [anyBotFlagEnabled]. Default OFF when no `NAJE_BOT_*` flags are active.
     */
    val skillsEnabled: Boolean
        get() = isSkillsEnabled(flags)

    fun isSkillsEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_SKILLS"]?.let { return it }
        flagMap["NAJE_BOT_SKILLS_CATALOG"]?.let { return it }
        flagMap["NAJE_BOT_SKILL_GATE"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables the Naje Bot Routines & Triggers screen (`P06-09`, `P06-10`, `P06-11`).
     * Respects explicit `NAJE_BOT_ROUTINES` / `NAJE_BOT_ROUTINE_TRIGGERS` / `NAJE_BOT_SCHEDULER` overrides,
     * falling back to [anyBotFlagEnabled]. Default OFF when no `NAJE_BOT_*` flags are active.
     */
    val routinesEnabled: Boolean
        get() = isRoutinesEnabled(flags)

    fun isRoutinesEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_ROUTINES"]?.let { return it }
        flagMap["NAJE_BOT_ROUTINE_TRIGGERS"]?.let { return it }
        flagMap["NAJE_BOT_SCHEDULER"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables the Naje Bot Connectors screen (`P07-03`, `P07-02`, `P07-10`, `P07-11`).
     * Respects explicit `NAJE_BOT_CONNECTORS` / `NAJE_BOT_CONNECTORS_UI` / `NAJE_BOT_OAUTH` overrides,
     * falling back to [anyBotFlagEnabled]. Default OFF when no `NAJE_BOT_*` flags are active.
     */
    val connectorsEnabled: Boolean
        get() = isConnectorsEnabled(flags)

    fun isConnectorsEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_CONNECTORS"]?.let { return it }
        flagMap["NAJE_BOT_CONNECTORS_UI"]?.let { return it }
        flagMap["NAJE_BOT_OAUTH"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables the Naje Bot Vault & secure in-chat forms (`P08-01`, `P08-02`).
     * Respects explicit `NAJE_BOT_VAULT` / `NAJE_BOT_VAULT_UI` / `NAJE_BOT_SECURE_FORMS` overrides,
     * falling back to [anyBotFlagEnabled]. Default OFF when no `NAJE_BOT_*` flags are active.
     */
    val vaultEnabled: Boolean
        get() = isVaultEnabled(flags)

    fun isVaultEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_VAULT"]?.let { return it }
        flagMap["NAJE_BOT_VAULT_UI"]?.let { return it }
        flagMap["NAJE_BOT_SECURE_FORMS"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables the Naje Bot Approvals & Editable Draft Cards UI (`P08-03`, `P08-04`).
     * Respects explicit `NAJE_BOT_APPROVALS` / `NAJE_BOT_APPROVALS_UI` / `NAJE_BOT_DRAFTS` overrides,
     * falling back to [anyBotFlagEnabled]. Default OFF when no `NAJE_BOT_*` flags are active.
     */
    val approvalsEnabled: Boolean
        get() = isApprovalsEnabled(flags)

    fun isApprovalsEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_APPROVALS"]?.let { return it }
        flagMap["NAJE_BOT_APPROVALS_UI"]?.let { return it }
        flagMap["NAJE_BOT_DRAFTS"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables external channel linking & identity verification (`P09-02`, `P09-05`).
     * Respects explicit `NAJE_BOT_CHANNELS` / `NAJE_BOT_CHANNELS_UI` / `NAJE_BOT_TELEGRAM` /
     * `NAJE_BOT_IDENTITY_LINK` overrides, falling back to [anyBotFlagEnabled]. Default OFF.
     */
    val channelsEnabled: Boolean
        get() = isChannelsEnabled(flags)

    fun isChannelsEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_CHANNELS"]?.let { return it }
        flagMap["NAJE_BOT_CHANNELS_UI"]?.let { return it }
        flagMap["NAJE_BOT_TELEGRAM"]?.let { return it }
        flagMap["NAJE_BOT_IDENTITY_LINK"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables smart bot notification settings: quiet hours & categories (`P09-06`).
     * Respects explicit `NAJE_BOT_NOTIFICATIONS` / `NAJE_BOT_SMART_NOTIFICATIONS` / `NAJE_BOT_QUIET_HOURS`
     * overrides, falling back to [anyBotFlagEnabled]. Default OFF.
     */
    val smartNotificationsEnabled: Boolean
        get() = isSmartNotificationsEnabled(flags)

    fun isSmartNotificationsEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_NOTIFICATIONS"]?.let { return it }
        flagMap["NAJE_BOT_SMART_NOTIFICATIONS"]?.let { return it }
        flagMap["NAJE_BOT_QUIET_HOURS"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables recording & uploading voice memos to Naje Bot (`P09-07`).
     * Respects explicit `NAJE_BOT_VOICE_MEMOS` / `NAJE_BOT_VOICE_MEMO` / `NAJE_BOT_CHANNELS`
     * overrides, falling back to [anyBotFlagEnabled]. Default OFF.
     */
    val voiceMemoEnabled: Boolean
        get() = isVoiceMemoEnabled(flags)

    fun isVoiceMemoEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_VOICE_MEMOS"]?.let { return it }
        flagMap["NAJE_BOT_VOICE_MEMO"]?.let { return it }
        flagMap["NAJE_BOT_CHANNELS"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /** True if any P09 surface (channels, smart notifications, or voice memos) is enabled. */
    val channelsHubEnabled: Boolean
        get() = channelsEnabled || smartNotificationsEnabled || voiceMemoEnabled

    /**
     * True when the server enables native Naje Pages viewer with share/revoke (`P10-01`).
     * Respects explicit `NAJE_BOT_PAGES` / `NAJE_BOT_PAGES_UI` / `NAJE_BOT_CANVAS` overrides,
     * falling back to [anyBotFlagEnabled]. Default OFF.
     */
    val pagesEnabled: Boolean
        get() = isPagesEnabled(flags)

    fun isPagesEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_PAGES"]?.let { return it }
        flagMap["NAJE_BOT_PAGES_UI"]?.let { return it }
        flagMap["NAJE_BOT_CANVAS"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables sandboxed in-chat & library Artifacts WebView (`P10-02`).
     * Respects explicit `NAJE_BOT_ARTIFACTS` / `NAJE_BOT_ARTIFACTS_UI` / `NAJE_BOT_PAGES`
     * overrides, falling back to [anyBotFlagEnabled]. Default OFF.
     */
    val artifactsEnabled: Boolean
        get() = isArtifactsEnabled(flags)

    fun isArtifactsEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_ARTIFACTS"]?.let { return it }
        flagMap["NAJE_BOT_ARTIFACTS_UI"]?.let { return it }
        flagMap["NAJE_BOT_PAGES"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /** True if either Pages or Artifacts UI is enabled for the user. */
    val pagesHubEnabled: Boolean
        get() = pagesEnabled || artifactsEnabled

    /**
     * True when the server enables the Naje Bot Usage & Budget Alerts screen (`P11-02`, `P11-03`).
     * Respects explicit `NAJE_BOT_USAGE` / `NAJE_BOT_USAGE_UI` / `NAJE_BOT_BUDGET_ALERTS` / `NAJE_BOT_BILLING`
     * overrides, falling back to [anyBotFlagEnabled]. Default OFF.
     */
    val usageEnabled: Boolean
        get() = isUsageEnabled(flags)

    fun isUsageEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_USAGE"]?.let { return it }
        flagMap["NAJE_BOT_USAGE_UI"]?.let { return it }
        flagMap["NAJE_BOT_BUDGET_ALERTS"]?.let { return it }
        flagMap["NAJE_BOT_BILLING"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables the server-driven Naje Bot Plan Limits card (`P11-01`).
     * Respects explicit `NAJE_BOT_PLANS` / `NAJE_BOT_PLANS_UI` / `NAJE_BOT_BILLING` overrides,
     * falling back to [anyBotFlagEnabled]. Default OFF.
     */
    val botPlansEnabled: Boolean
        get() = isBotPlansEnabled(flags)

    fun isBotPlansEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_PLANS"]?.let { return it }
        flagMap["NAJE_BOT_PLANS_UI"]?.let { return it }
        flagMap["NAJE_BOT_BILLING"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /**
     * True when the server enables heavy computer quota queue polling & «بالدور» UI (`P11-07`).
     * Respects explicit `NAJE_BOT_QUOTA_QUEUE` / `NAJE_BOT_QUOTA` / `NAJE_BOT_COMPUTER_QUEUE` overrides,
     * falling back to [anyBotFlagEnabled]. Default OFF.
     */
    val quotaQueueEnabled: Boolean
        get() = isQuotaQueueEnabled(flags)

    fun isQuotaQueueEnabled(flagMap: Map<String, Boolean>): Boolean {
        flagMap["NAJE_BOT_QUOTA_QUEUE"]?.let { return it }
        flagMap["NAJE_BOT_QUOTA"]?.let { return it }
        flagMap["NAJE_BOT_COMPUTER_QUEUE"]?.let { return it }
        return flagMap.any { (k, v) -> k.startsWith("NAJE_BOT_") && v }
    }

    /** True if either Bot Usage or Bot Plans surface is enabled for the user. */
    val billingHubEnabled: Boolean
        get() = usageEnabled || botPlansEnabled

    fun isEnabled(key: String): Boolean = flags[key] == true

    fun clear() {
        flags = emptyMap()
        loaded = false
        forUid = null
        fetchedAtMs = 0L
    }

    /** Extracts `NAJE_BOT_*` boolean entries from a server flags JSON payload (flat or nested under `flags`/`botFlags`/`features`/`bot`). */
    fun extractBotFlags(json: JSONObject): Map<String, Boolean> {
        val out = linkedMapOf<String, Boolean>()
        fun collect(obj: JSONObject?) {
            if (obj == null) return
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (!k.startsWith("NAJE_BOT_")) continue
                val v = obj.opt(k)
                out[k] = when (v) {
                    is Boolean -> v
                    is Number -> v.toInt() == 1
                    is String -> v.trim().equals("true", ignoreCase = true) || v.trim() == "1"
                    else -> false
                }
            }
        }
        collect(json)
        collect(json.optJSONObject("flags"))
        collect(json.optJSONObject("botFlags"))
        collect(json.optJSONObject("features"))
        collect(json.optJSONObject("bot"))
        return out
    }

    /** Refreshes `NAJE_BOT_*` flags from the server (cached for 30s per uid; safe no-op when signed out or offline). */
    suspend fun refresh(force: Boolean = false) {
        val uid = Backend.uid
        if (uid.isNullOrBlank()) {
            clear()
            return
        }
        val now = System.currentTimeMillis()
        if (!force && forUid == uid && loaded && (now - fetchedAtMs) < CACHE_TTL_MS) return

        val fetched = runCatching { BotApi.fetchBotFlags() }.getOrNull()
        if (fetched != null) {
            flags = fetched
            forUid = uid
            fetchedAtMs = System.currentTimeMillis()
            loaded = true
        } else if (forUid != uid) {
            // Different user and fetch failed: fail closed (hidden) until verified.
            flags = emptyMap()
            forUid = uid
            loaded = false
        }
    }
}

object BotApi {
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val MISSING_CODES = setOf(404, 405, 501)

    private val apiHost: String? by lazy {
        runCatching { URI(BuildConfig.API_BASE).host }.getOrNull()
    }

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request()
                val sameHost = apiHost == null || req.url.host == apiHost
                val next = if (sameHost) {
                    req.newBuilder()
                        .header("X-Naje-Client", "android")
                        .header("X-Naje-Client-Version", BuildConfig.VERSION_CODE.toString())
                        .build()
                } else req
                chain.proceed(next)
            }
            .retryOnConnectionFailure(true)
            .build()
    }

    // SSE stream client: no fixed read timeout so idle streams with periodic heartbeats stay alive.
    private val httpSse: OkHttpClient by lazy {
        http.newBuilder()
            .readTimeout(0, TimeUnit.SECONDS)
            .build()
    }

    // Bounded fast client for subagent cancel requests (guarantees ≤5s SLA per P03-06).
    private val httpFastCancel: OkHttpClient by lazy {
        http.newBuilder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(4500, TimeUnit.MILLISECONDS)
            .writeTimeout(2500, TimeUnit.MILLISECONDS)
            .callTimeout(4800, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    private fun logDebug(msg: String) {
        if (BuildConfig.DEBUG) android.util.Log.w("NajeBotApi", msg)
    }

    private suspend fun authToken(forceRefresh: Boolean = false): String? {
        if (!forceRefresh) {
            Backend.idToken()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        val user = Backend.auth?.currentUser ?: return null
        return runCatching {
            withTimeout(15_000L) { user.getIdToken(forceRefresh).await()?.token }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun buildUrl(path: String, query: Map<String, String?> = emptyMap()): String {
        val base = BuildConfig.API_BASE.trimEnd('/')
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        val qs = query.entries
            .filter { !it.value.isNullOrBlank() }
            .joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v!!, "UTF-8")}"
            }
        return if (qs.isEmpty()) "$base$cleanPath" else "$base$cleanPath?$qs"
    }

    private val NOT_ENABLED_TOKENS = setOf(
        "not_enabled",
        "flag_disabled",
        "feature_disabled",
        "computer_disabled",
        "bots_offline",
        "not_implemented",
        "coming_soon",
    )

    internal fun isNotEnabledCode(raw: String?): Boolean {
        val norm = raw?.trim()?.lowercase().orEmpty()
        if (norm.isEmpty()) return false
        return norm in NOT_ENABLED_TOKENS
    }

    internal fun isMissingEndpoint(code: Int, body: String): Boolean = missingEndpointKind(code, body) != null

    /**
     * Classifies a missing/disabled endpoint response.
     * Returns "missing" when the route itself is not mounted (404/405/501),
     * "disabled" when the server explicitly reports the feature as not enabled,
     * or null when the response is a real (non-ComingSoon) result.
     */
    internal fun missingEndpointKind(code: Int, body: String): String? {
        if (code in MISSING_CODES) return "missing"
        if (code in setOf(400, 403, 503)) {
            val trimmed = body.trim()
            if (trimmed.startsWith("{")) {
                val obj = runCatching { JSONObject(trimmed) }.getOrNull()
                if (obj != null) {
                    val errObj = obj.optJSONObject("error")
                    val candidates = listOf(
                        obj.optString("error"),
                        obj.optString("code"),
                        obj.optString("status"),
                        errObj?.optString("code"),
                        errObj?.optString("type"),
                    )
                    if (candidates.any { isNotEnabledCode(it) }) return "disabled"
                }
            }
            val lower = body.lowercase()
            if (NOT_ENABLED_TOKENS.any { lower.contains(it) }) return "disabled"
        }
        return null
    }

    internal fun isPayloadNotEnabled(json: JSONObject): Boolean {
        if (json.optBoolean("notEnabled", false) || json.optBoolean("not_enabled", false)) return true
        val okFalse = json.has("ok") && !json.optBoolean("ok", true)
        val status = json.optString("status")
        val error = json.optString("error")
        val code = json.optString("code")
        val errCode = json.optJSONObject("error")?.optString("code")
        return isNotEnabledCode(status) ||
            (okFalse && (isNotEnabledCode(error) || isNotEnabledCode(code) || isNotEnabledCode(errCode)))
    }

    /**
     * Reads the first present, non-null boolean confirmation flag without ever
     * defaulting a missing flag to true. Accepts JSON booleans, 0/1 numbers, and
     * "true"/"false" strings; anything else is skipped as absent.
     * Returns null when no listed key carries an explicit boolean value.
     */
    internal fun JSONObject.explicitBoolean(vararg keys: String): Boolean? {
        for (k in keys) {
            if (!has(k) || isNull(k)) continue
            when (val v = opt(k)) {
                is Boolean -> return v
                is Number -> return v.toInt() != 0
                is String -> {
                    when (v.trim().lowercase()) {
                        "true", "1" -> return true
                        "false", "0" -> return false
                    }
                }
            }
        }
        return null
    }

    /**
     * Strict confirmation for mutating endpoints (delete/cancel/disconnect/leave).
     * An HTTP 204 with an empty body counts as an explicit success; otherwise the
     * response MUST carry one of [keys] as an explicit `true`. A missing flag or an
     * explicit `false` throws, which [executeJson] converts to [BotApiResult.Error]
     * so the UI keeps the item and can refetch instead of pretending it is gone.
     */
    internal fun JSONObject.requireTrue(vararg keys: String, what: String): Boolean {
        if (optBoolean("__noContent204", false)) return true
        when (explicitBoolean(*keys)) {
            true -> return true
            false -> error("invalid_response: server reported $what=false")
            null -> error("invalid_response: missing $what confirmation")
        }
    }

    /** True when a quarantine/status payload carries real review evidence (never assume "approved" from `{}`). */
    internal fun JSONObject.hasQuarantineEvidence(): Boolean {
        if (has("quarantine") && !isNull("quarantine")) return true
        return listOf(
            "quarantineStatus", "quarantine_status", "security_issues", "securityIssues",
            "threats", "errors", "reasons", "status", "checkedAt", "checked_at",
        ).any { has(it) && !isNull(it) }
    }

    private suspend fun <T> executeJson(
        method: String,
        url: String,
        body: JSONObject? = null,
        comingSoonAr: String = "ميزة ناجي بوت قريباً على حسابك.",
        comingSoonEn: String = "Naje Bot is coming soon to your account.",
        client: OkHttpClient = http,
        acceptErrorJsonWhen: ((Int, JSONObject) -> Boolean)? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        parse: (JSONObject) -> T,
    ): BotApiResult<T> = withContext(Dispatchers.IO) {
        var force = false
        for (attempt in 0..1) {
            ensureActive()
            val tok = authToken(forceRefresh = force)
            if (Backend.auth?.currentUser != null && tok.isNullOrBlank()) {
                return@withContext BotApiResult.Error(BotArabicErrors.resolve(code = "unauthenticated", httpCode = 401), 401)
            }
            val rb = Request.Builder().url(url).header("Accept", "application/json")
            tok?.let { rb.header("Authorization", "Bearer $it") }
            for ((hk, hv) in extraHeaders) {
                if (hk.isNotBlank() && hv.isNotBlank()) rb.header(hk, hv)
            }
            when (method.uppercase()) {
                "GET" -> rb.get()
                "POST" -> rb.post((body ?: JSONObject()).toString().toRequestBody(JSON_MEDIA))
                "PUT" -> rb.put((body ?: JSONObject()).toString().toRequestBody(JSON_MEDIA))
                "PATCH" -> rb.patch((body ?: JSONObject()).toString().toRequestBody(JSON_MEDIA))
                "DELETE" -> if (body != null) rb.delete(body.toString().toRequestBody(JSON_MEDIA)) else rb.delete()
                else -> rb.method(method.uppercase(), body?.toString()?.toRequestBody(JSON_MEDIA))
            }

            val call = client.newCall(rb.build())
            val response = try {
                coroutineScope {
                    val done = AtomicBoolean(false)
                    val watcher = launch {
                        try {
                            awaitCancellation()
                        } finally {
                            if (!done.get()) call.cancel()
                        }
                    }
                    try {
                        call.execute()
                    } finally {
                        done.set(true)
                        watcher.cancel()
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (io: IOException) {
                logDebug("IO $method $url -> ${io.javaClass.simpleName}")
                val code = if (io is java.net.SocketTimeoutException || io is java.io.InterruptedIOException) "timeout" else "network_error"
                return@withContext BotApiResult.Error(BotArabicErrors.resolve(code = code, rawMessage = io.message), -1)
            }

            response.use { r ->
                val rawBody = r.body?.string().orEmpty()
                if (r.code == 401 && !force && Backend.auth?.currentUser != null && attempt == 0) {
                    force = true
                    return@use
                }
                val missingKind = missingEndpointKind(r.code, rawBody)
                if (missingKind != null) {
                    logDebug("ComingSoon HTTP ${r.code} $method $url")
                    return@withContext BotApiResult.ComingSoon(comingSoonAr, comingSoonEn, httpCode = r.code, reason = missingKind)
                }
                if (!r.isSuccessful) {
                    val errJson = runCatching { JSONObject(rawBody) }.getOrNull()
                    if (errJson != null && acceptErrorJsonWhen != null && runCatching { acceptErrorJsonWhen(r.code, errJson) }.getOrDefault(false)) {
                        return@withContext try {
                            BotApiResult.Success(parse(errJson))
                        } catch (e: Exception) {
                            logDebug("Parse accepted error JSON $method $url: ${e.javaClass.simpleName}")
                            BotApiResult.Error(BotArabicErrors.resolve(code = "unknown", rawMessage = e.message), r.code)
                        }
                    }
                    val errObj = errJson?.optJSONObject("error")
                    val errCode = errObj?.optString("code")?.ifBlank { null }
                        ?: errJson?.optString("code")?.ifBlank { null }
                        ?: errJson?.optString("failureClass")?.ifBlank { null }
                    val errAr = errJson?.optString("errorAr")?.ifBlank { null }
                        ?: errObj?.optString("messageAr")?.ifBlank { null }
                        ?: errObj?.optString("errorAr")?.ifBlank { null }
                    val hintAr = errJson?.optString("nextStepAr")?.ifBlank { null }
                        ?: errObj?.optString("nextStepAr")?.ifBlank { null }
                    val rawMsg = errObj?.optString("message")?.ifBlank { null }
                        ?: errJson?.optString("error")?.ifBlank { null }
                        ?: errJson?.optString("message")?.ifBlank { null }
                    return@withContext BotApiResult.Error(
                        BotArabicErrors.resolve(
                            code = errCode,
                            rawMessage = rawMsg,
                            serverErrorAr = errAr,
                            serverHintAr = hintAr,
                            httpCode = r.code,
                        ),
                        r.code,
                    )
                }

                val json = runCatching {
                    val t = rawBody.trim()
                    when {
                        t.startsWith("{") -> JSONObject(t)
                        t.startsWith("[") -> JSONObject().put("items", JSONArray(t))
                        else -> JSONObject()
                    }
                }.getOrDefault(JSONObject())
                if (rawBody.trim().isEmpty() && r.code == 204) {
                    // Explicit empty success: mark it so strict confirmation parsers
                    // accept it, while a 200 with `{}` still fails closed to Error.
                    json.put("__noContent204", true)
                }

                if (isPayloadNotEnabled(json)) {
                    logDebug("ComingSoon payload not_enabled $method $url")
                    return@withContext BotApiResult.ComingSoon(comingSoonAr, comingSoonEn, httpCode = r.code, reason = "disabled")
                }

                return@withContext try {
                    BotApiResult.Success(parse(json))
                } catch (e: Exception) {
                    logDebug("Parse error $method $url: ${e.javaClass.simpleName}")
                    BotApiResult.Error(BotArabicErrors.resolve(code = "unknown", rawMessage = e.message), r.code)
                }
            }
        }
        BotApiResult.Error(BotArabicErrors.resolve(code = "unauthenticated", httpCode = 401), 401)
    }

    /**
     * Loads per-user `NAJE_BOT_*` flags from `/api/me/flags` and (if none present there) probes `/api/bot/flags`.
     * Never throws on missing endpoints; returns empty map (all OFF) when unavailable.
     */
    suspend fun fetchBotFlags(): Map<String, Boolean> {
        val merged = linkedMapOf<String, Boolean>()
        when (val me = executeJson("GET", buildUrl("/api/me/flags")) { BotFeatureFlags.extractBotFlags(it) }) {
            is BotApiResult.Success -> merged.putAll(me.data)
            else -> Unit
        }
        if (merged.isEmpty()) {
            when (val dedicated = executeJson("GET", buildUrl("/api/bot/flags")) { BotFeatureFlags.extractBotFlags(it) }) {
                is BotApiResult.Success -> merged.putAll(dedicated.data)
                else -> Unit
            }
        }
        return merged
    }

    /** `GET /api/bot/tasks` — returns unified tasks (bot tasks + adapted generation jobs / missions). */
    suspend fun listTasks(
        botId: String? = null,
        status: String? = null,
        limit: Int = 50,
    ): BotApiResult<List<BotUnifiedTask>> {
        val url = buildUrl(
            "/api/bot/tasks",
            mapOf(
                "botId" to botId,
                "status" to status,
                "limit" to limit.coerceIn(1, 100).toString(),
            ),
        )
        return executeJson("GET", url) { json ->
            val arr = json.optJSONArray("tasks")
                ?: json.optJSONArray("items")
                ?: json.optJSONArray("data")
                ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    parseBotUnifiedTask(obj)?.let { add(it) }
                }
            }.sortedByDescending { maxOf(it.updatedAt, it.createdAt) }
        }
    }

    /**
     * `GET /api/bot/tasks` with server-side status filtering (`running`/`waiting`/`failed`)
     * and cursor/page pagination (`P04-09`).
     */
    suspend fun listTasksPage(
        botId: String? = null,
        filter: BotTaskFilter = BotTaskFilter.ALL,
        cursor: String? = null,
        page: Int = 1,
        limit: Int = 30,
    ): BotApiResult<BotTasksPage> {
        val clampedLimit = limit.coerceIn(1, 100)
        val clampedPage = page.coerceAtLeast(1)
        val query = buildMap<String, String?> {
            put("botId", botId?.trim()?.takeIf { it.isNotEmpty() })
            filter.wire?.let {
                put("status", it)
                put("filter", it)
            }
            put("limit", clampedLimit.toString())
            if (!cursor.isNullOrBlank()) {
                put("cursor", cursor.trim())
            } else {
                put("page", clampedPage.toString())
            }
        }
        return executeJson(
            method = "GET",
            url = buildUrl("/api/bot/tasks", query),
            comingSoonAr = "شاشة المهام والطوابير قريباً على حسابك.",
            comingSoonEn = "Bot Tasks & Queues screen is coming soon.",
        ) { json -> parseBotTasksPage(json, requestedPage = clampedPage) }
    }

    /** `POST /api/bot/tasks/:id/cancel` — cancels an active task. */
    suspend fun cancelTask(taskId: String): BotApiResult<BotUnifiedTask?> {
        val safeId = URLEncoder.encode(taskId.trim(), "UTF-8")
        return executeJson("POST", buildUrl("/api/bot/tasks/$safeId/cancel"), JSONObject()) { json ->
            val taskObj = json.optJSONObject("task") ?: json
            parseBotUnifiedTask(taskObj)
        }
    }

    /** `POST /api/bot/tasks/:id/resume` — resumes a failed/cancelled/paused task using its resumeToken if present. */
    suspend fun resumeTask(taskId: String, resumeToken: String? = null): BotApiResult<BotUnifiedTask?> {
        val safeId = URLEncoder.encode(taskId.trim(), "UTF-8")
        val body = JSONObject().apply {
            if (!resumeToken.isNullOrBlank()) put("resumeToken", resumeToken)
        }
        return executeJson("POST", buildUrl("/api/bot/tasks/$safeId/resume"), body) { json ->
            val taskObj = json.optJSONObject("task") ?: json
            parseBotUnifiedTask(taskObj)
        }
    }

    /**
     * `GET /api/bot/stream` SSE client with automatic `Last-Event-ID` reconnect and event deduplication.
     *
     * - Sends `Accept: text/event-stream`, `Cache-Control: no-cache`, `Authorization: Bearer <token>`,
     *   and `Last-Event-ID: <id>` on reconnect.
     * - Emits [BotStreamSignal.ComingSoon] and stops cleanly when the server responds 404/405/501/503.
     * - Deduplicates replayed events via [BotEventDeduper].
     * - Cancels the active HTTP socket immediately when the collector coroutine is cancelled.
     */
    fun streamEvents(
        botId: String? = null,
        taskId: String? = null,
        initialLastEventId: String? = null,
        maxReconnects: Int = 8,
    ): Flow<BotStreamSignal> = flow {
        val deduper = BotEventDeduper(initialLastEventId = initialLastEventId)
        val url = buildUrl(
            "/api/bot/stream",
            mapOf("botId" to botId, "taskId" to taskId),
        )
        var reconnectAttempt = 0
        var forceTokenRefresh = false
        var serverRetryMs: Long? = null
        var hasConnectedOnce = false

        while (true) {
            currentCoroutineContext().ensureActive()
            val tok = authToken(forceRefresh = forceTokenRefresh)
            if (Backend.auth?.currentUser != null && tok.isNullOrBlank()) {
                emit(BotStreamSignal.Failure(BotArabicErrors.resolve(code = "unauthenticated", httpCode = 401), terminal = true))
                return@flow
            }

            val rb = Request.Builder()
                .url(url)
                .header("Accept", "text/event-stream")
                .header("Cache-Control", "no-cache")
                .get()
            tok?.let { rb.header("Authorization", "Bearer $it") }
            deduper.lastEventId?.let { rb.header("Last-Event-ID", it) }

            val call = httpSse.newCall(rb.build())
            var shouldReconnect = false
            var failError: BotArabicError? = null

            try {
                coroutineScope {
                    val finished = AtomicBoolean(false)
                    val watcher = launch {
                        try {
                            awaitCancellation()
                        } finally {
                            if (!finished.get()) call.cancel()
                        }
                    }
                    try {
                        val response = call.execute()
                        response.use { r ->
                            if (r.code == 401 && !forceTokenRefresh && Backend.auth?.currentUser != null) {
                                forceTokenRefresh = true
                                shouldReconnect = true
                                return@use
                            }
                            if (!r.isSuccessful) {
                                val errBody = runCatching { r.body?.string().orEmpty() }.getOrDefault("")
                                if (isMissingEndpoint(r.code, errBody)) {
                                    emit(BotStreamSignal.ComingSoon())
                                    return@use
                                }
                                val resolved = BotArabicErrors.resolve(rawMessage = errBody.take(240), httpCode = r.code)
                                if (r.code in listOf(408, 429, 500, 502, 503, 504)) {
                                    shouldReconnect = true
                                    failError = resolved
                                } else {
                                    emit(BotStreamSignal.Failure(resolved, terminal = true))
                                }
                                return@use
                            }

                            // Connected!
                            forceTokenRefresh = false
                            val reconnected = hasConnectedOnce
                            hasConnectedOnce = true
                            reconnectAttempt = 0
                            emit(BotStreamSignal.Connected(reconnected = reconnected, lastEventId = deduper.lastEventId))

                            val parser = BotSseParser()
                            val src = r.body?.source()
                            if (src == null) {
                                shouldReconnect = true
                                return@use
                            }

                            var doneReceived = false
                            while (!src.exhausted()) {
                                currentCoroutineContext().ensureActive()
                                val line = src.readUtf8Line() ?: break
                                val frame = parser.feedLine(line) ?: continue
                                frame.retryMs?.let { serverRetryMs = it.coerceIn(500L, 30_000L) }
                                if (frame.data.trim() == "[DONE]") {
                                    doneReceived = true
                                    break
                                }
                                val event = parseBotEvent(frame) ?: continue
                                if (deduper.accept(event)) {
                                    emit(BotStreamSignal.Event(event))
                                }
                            }
                            if (!doneReceived) {
                                parser.flush()?.let { tail ->
                                    if (tail.data.trim() != "[DONE]") {
                                        val event = parseBotEvent(tail)
                                        if (event != null && deduper.accept(event)) {
                                            emit(BotStreamSignal.Event(event))
                                        }
                                    } else {
                                        doneReceived = true
                                    }
                                }
                            }

                            if (doneReceived) {
                                emit(BotStreamSignal.Closed("done"))
                            } else {
                                // Clean EOF without [DONE] -> reconnect with Last-Event-ID
                                shouldReconnect = true
                            }
                        }
                    } finally {
                        finished.set(true)
                        watcher.cancel()
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (io: IOException) {
                logDebug("SSE IO drop: ${io.javaClass.simpleName}")
                shouldReconnect = true
                failError = BotArabicErrors.resolve(code = "network_error", rawMessage = io.message)
            } catch (e: Exception) {
                logDebug("SSE unexpected error: ${e.javaClass.simpleName}")
                emit(BotStreamSignal.Failure(BotArabicErrors.resolve(code = "unknown", rawMessage = e.message), terminal = true))
                return@flow
            }

            if (!shouldReconnect) return@flow

            reconnectAttempt++
            if (reconnectAttempt > maxReconnects) {
                emit(BotStreamSignal.Failure(failError ?: BotArabicErrors.resolve(code = "network_error"), terminal = true))
                return@flow
            }
            val backoffMs = serverRetryMs ?: (1_000L * (1L shl (reconnectAttempt - 1).coerceAtMost(4))).coerceAtMost(15_000L)
            emit(BotStreamSignal.Reconnecting(reconnectAttempt, backoffMs, deduper.lastEventId))
            delay(backoffMs)
        }
    }.flowOn(Dispatchers.IO)

    // ── Naje Computer Controls (P02-04, P02-05, P02-08, P02-09, P02-12) ──────

    /**
     * Fetches current computer session power state (`نايم` / `عم يصحى` / `جاهز`),
     * tier, preview ports, and held status from the session API.
     */
    suspend fun getComputerStatus(sessionId: String? = null): BotApiResult<BotComputerStatus> {
        val cleanSid = sessionId?.trim()?.takeIf { it.isNotBlank() && it != "null" }
        val acceptQueued: (Int, JSONObject) -> Boolean = { _, json ->
            parseBotComputerQueueState(json)?.isActiveQueue == true
        }
        val statusRes = if (cleanSid != null) {
            val enc = URLEncoder.encode(cleanSid, "UTF-8")
            val byId = executeJson(
                method = "GET",
                url = buildUrl("/api/computer/session/$enc"),
                comingSoonAr = "حالة كمبيوتر ناجي قريباً على حسابك.",
                comingSoonEn = "Naje Computer status is coming soon.",
                acceptErrorJsonWhen = acceptQueued,
            ) { parseBotComputerStatus(it) }
            if (byId is BotApiResult.Success) byId
            else executeJson(
                method = "GET",
                url = buildUrl("/api/computer/status"),
                comingSoonAr = "حالة كمبيوتر ناجي قريباً على حسابك.",
                comingSoonEn = "Naje Computer status is coming soon.",
                acceptErrorJsonWhen = acceptQueued,
            ) { parseBotComputerStatus(it) }
        } else {
            executeJson(
                method = "GET",
                url = buildUrl("/api/computer/status"),
                comingSoonAr = "حالة كمبيوتر ناجي قريباً على حسابك.",
                comingSoonEn = "Naje Computer status is coming soon.",
                acceptErrorJsonWhen = acceptQueued,
            ) { parseBotComputerStatus(it) }
        }

        // Enrich with `/api/bots/computer` held flag when the session response did not include it.
        if (statusRes is BotApiResult.Success && statusRes.data.held == null) {
            val holdProbe = getComputerHoldState()
            if (holdProbe is BotApiResult.Success) {
                return BotApiResult.Success(statusRes.data.copy(held = holdProbe.data))
            }
        }
        return statusRes
    }

    /** `POST /api/computer/wake` — wakes a sleeping computer session (`P02-05`). */
    suspend fun wakeComputer(sessionId: String? = null): BotApiResult<BotComputerStatus> {
        val body = JSONObject().apply {
            sessionId?.trim()?.takeIf { it.isNotBlank() }?.let { put("sessionId", it) }
        }
        return executeJson(
            method = "POST",
            url = buildUrl("/api/computer/wake"),
            body = body,
            comingSoonAr = "إيقاظ الكمبيوتر التلقائي قريباً على حسابك.",
            comingSoonEn = "Computer wake is coming soon.",
            acceptErrorJsonWhen = { _, json -> parseBotComputerQueueState(json)?.isActiveQueue == true },
        ) { parseBotComputerStatus(it, defaultWaking = true) }
    }

    /** `GET /api/bots/computer` — reads current user screen hold state (`held`). */
    suspend fun getComputerHoldState(): BotApiResult<Boolean> =
        executeJson(
            method = "GET",
            url = buildUrl("/api/bots/computer"),
            comingSoonAr = "التحكّم بالشاشة قريباً على حسابك.",
            comingSoonEn = "Screen hold control is coming soon.",
        ) { json -> json.optBoolean("held", false) }

    /**
     * `POST /api/bots/computer/hold` — toggles user screen control (`P02-08`: «أنا بتحكم» / «رجّع السيطرة»).
     * Sends `{ held, sessionId? }` and parses `{ held, lock?, messageAr? }`.
     * Never echoes the requested `held`: an ambiguous reply without an explicit `held`
     * is confirmed with a follow-up `GET` of the hold state; if that also fails the
     * result is an [BotApiResult.Error] so the UI cannot show inverted screen control.
     */
    suspend fun setComputerHeld(
        held: Boolean,
        sessionId: String? = null,
    ): BotApiResult<BotComputerHoldResult> {
        val body = JSONObject().put("held", held).apply {
            sessionId?.trim()?.takeIf { it.isNotBlank() }?.let { put("sessionId", it) }
        }
        val res = executeJson(
            method = "POST",
            url = buildUrl("/api/bots/computer/hold"),
            body = body,
            comingSoonAr = "تبديل السيطرة على الشاشة قريباً على حسابك.",
            comingSoonEn = "Screen hold toggle is coming soon.",
        ) { json ->
            val nextHeld = json.explicitBoolean("held")
            val msgAr = sanitizeBotCopy(json.optString("messageAr").ifBlank { json.optString("message") })
                .ifBlank { null }
            Triple(
                nextHeld,
                msgAr,
                json.optString("lock"),
            )
        }
        return when (res) {
            is BotApiResult.Success -> {
                val (nextHeld, msgAr, lockRaw) = res.data
                if (nextHeld != null) {
                    BotApiResult.Success(
                        BotComputerHoldResult(
                            held = nextHeld,
                            lock = lockRaw.ifBlank { if (nextHeld) "user" else "agent" },
                            messageAr = msgAr,
                        ),
                    )
                } else {
                    when (val cur = getComputerHoldState()) {
                        is BotApiResult.Success -> BotApiResult.Success(
                            BotComputerHoldResult(
                                held = cur.data,
                                lock = if (cur.data) "user" else "agent",
                                messageAr = msgAr,
                            ),
                        )
                        is BotApiResult.ComingSoon -> BotApiResult.ComingSoon(
                            messageAr = "تبديل السيطرة على الشاشة قريباً على حسابك.",
                            messageEn = "Screen hold toggle is coming soon.",
                            httpCode = cur.httpCode,
                            reason = cur.reason,
                        )
                        is BotApiResult.Error -> BotApiResult.Error(
                            BotArabicErrors.resolve(code = "unknown", rawMessage = "hold_unconfirmed"),
                            cur.httpCode,
                        )
                    }
                }
            }
            is BotApiResult.ComingSoon -> BotApiResult.ComingSoon(
                messageAr = res.messageAr,
                messageEn = res.messageEn,
                httpCode = res.httpCode,
                reason = res.reason,
            )
            is BotApiResult.Error -> res
        }
    }

    /** `GET /api/computer/snapshots` — lists available daily/manual disk snapshots (`P02-04`). */
    suspend fun listComputerSnapshots(sessionId: String? = null): BotApiResult<List<BotComputerSnapshot>> =
        executeJson(
            method = "GET",
            url = buildUrl("/api/computer/snapshots", mapOf("sessionId" to sessionId)),
            comingSoonAr = "النسخ الاحتياطية قريباً على حسابك.",
            comingSoonEn = "Computer snapshots are coming soon.",
        ) { parseBotComputerSnapshots(it) }

    /** `POST /api/computer/restore` — restores computer disk from a snapshot (`P02-04`; server may return `not_enabled`). */
    suspend fun restoreComputerSnapshot(
        snapshotId: String? = null,
        sessionId: String? = null,
    ): BotApiResult<BotComputerActionResult> {
        val body = JSONObject().apply {
            put("snapshotId", snapshotId?.trim()?.takeIf { it.isNotBlank() } ?: "latest")
            sessionId?.trim()?.takeIf { it.isNotBlank() }?.let { put("sessionId", it) }
        }
        return executeJson(
            method = "POST",
            url = buildUrl("/api/computer/restore"),
            body = body,
            comingSoonAr = "استعادة الكمبيوتر من نسخة قريباً على حسابك.",
            comingSoonEn = "Snapshot restore is coming soon.",
        ) { parseBotComputerActionResult(it, defaultAr = "بدأت استعادة الكمبيوتر من النسخة المختارة.", defaultEn = "Started restoring your computer from the selected snapshot.") }
    }

    /** `POST /api/computer/repair` — «صلّح كمبيوتري» rebuild preserving `/home` (`P02-12`; server may return `not_enabled`). */
    suspend fun repairComputer(sessionId: String? = null): BotApiResult<BotComputerRepairResult> {
        val body = JSONObject().put("preserveHome", true).apply {
            sessionId?.trim()?.takeIf { it.isNotBlank() }?.let { put("sessionId", it) }
        }
        return executeJson(
            method = "POST",
            url = buildUrl("/api/computer/repair"),
            body = body,
            comingSoonAr = "ميزة «صلّح كمبيوتري» قريباً على حسابك.",
            comingSoonEn = "Computer repair is coming soon.",
        ) { parseBotComputerRepairResult(it) }
    }

    /** `GET /api/computer/preview/:port` — fetches a temporary signed preview URL for a port (`P02-09`). */
    suspend fun getPortPreview(
        port: Int,
        sessionId: String? = null,
    ): BotApiResult<BotPortPreviewLink> {
        if (port !in 1..65535) {
            return BotApiResult.Error(
                BotArabicError(
                    code = "invalid_port",
                    messageAr = "رقم المنفذ غير صالح (لازم يكون بين 1 و65535).",
                    nextStepAr = "جرّب منفذ مثل 3000 أو 5173 أو 8080.",
                    messageEn = "Invalid port number (must be between 1 and 65535).",
                    nextStepEn = "Try a port like 3000, 5173, or 8080.",
                    retryable = false,
                ),
                400,
            )
        }
        return executeJson(
            method = "GET",
            url = buildUrl("/api/computer/preview/$port", mapOf("sessionId" to sessionId)),
            comingSoonAr = "معاينة المنافذ قريباً على حسابك.",
            comingSoonEn = "Port preview is coming soon.",
        ) { json ->
            parseBotPortPreviewLink(json, fallbackPort = port, apiBase = BuildConfig.API_BASE)
                ?: error("missing_preview_url")
        }
    }

    // ── Subagents & Paged Transcripts (P03-06, P03-11) ───────────────────────

    /**
     * `GET /api/bot/subagents` — lists active and recent parallel subagents for the current user.
     * Falls back cleanly to [BotApiResult.ComingSoon] when the route is not yet enabled on the server.
     */
    suspend fun listSubagents(
        botId: String? = null,
        parentTaskId: String? = null,
        limit: Int = 20,
    ): BotApiResult<List<BotSubagentRun>> {
        val url = buildUrl(
            "/api/bot/subagents",
            mapOf(
                "botId" to botId,
                "parentTaskId" to parentTaskId,
                "limit" to limit.coerceIn(1, 50).toString(),
            ),
        )
        return executeJson(
            method = "GET",
            url = url,
            comingSoonAr = "المساعدون الفرعيون المتوازون قريباً على حسابك.",
            comingSoonEn = "Parallel sub-assistants are coming soon.",
        ) { json -> parseBotSubagentList(json) }
    }

    /**
     * Cancels a running subagent within the strict ≤5s SLA (`P03-06`).
     * Tries `POST /api/bot/subagents/:id/cancel` first, and if not mounted falls back to
     * `POST /api/bot/tasks/:id/cancel` within the same bounded 5-second budget.
     */
    suspend fun cancelSubagent(
        subagentId: String,
        deadlineMs: Long = BOT_SUBAGENT_CANCEL_DEADLINE_MS,
    ): BotApiResult<BotSubagentCancelResult> {
        val cleanId = subagentId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val startedAt = System.currentTimeMillis()
        val boundedDeadline = deadlineMs.coerceIn(1_000L, BOT_SUBAGENT_CANCEL_DEADLINE_MS)

        val result = withTimeoutOrNull(boundedDeadline) {
            val primary = executeJson(
                method = "POST",
                url = buildUrl("/api/bot/subagents/$safeId/cancel"),
                body = JSONObject().put("reason", "user_requested"),
                comingSoonAr = "إيقاف المساعد الفرعي قريباً على حسابك.",
                comingSoonEn = "Sub-assistant cancel is coming soon.",
                client = httpFastCancel,
            ) { json ->
                val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
                val updated = (json.optJSONObject("subagent") ?: json.optJSONObject("task") ?: json)
                    .let { parseBotSubagentRun(it) }
                // Strict: never assume cancellation from `{}`. An explicit flag wins;
                // otherwise only a terminal CANCELLED run state counts as confirmed.
                val flag = json.explicitBoolean("cancelled", "canceled", "ok")
                val confirmed = when {
                    flag != null -> flag
                    updated?.status == BotTaskStatus.CANCELLED -> true
                    else -> error("invalid_response: missing cancel confirmation")
                }
                BotSubagentCancelResult(
                    id = cleanId,
                    cancelled = confirmed,
                    elapsedMs = elapsed,
                    updated = updated,
                    messageAr = sanitizeBotCopy(json.optString("messageAr").ifBlank { json.optString("message") }).ifBlank { null },
                )
            }

            if (primary !is BotApiResult.ComingSoon) {
                return@withTimeoutOrNull primary
            }

            // Fallback to unified task cancel endpoint when dedicated subagent cancel route is not mounted.
            executeJson(
                method = "POST",
                url = buildUrl("/api/bot/tasks/$safeId/cancel"),
                body = JSONObject().put("reason", "user_requested"),
                comingSoonAr = "إيقاف المساعد الفرعي قريباً على حسابك.",
                comingSoonEn = "Sub-assistant cancel is coming soon.",
                client = httpFastCancel,
            ) { json ->
                val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
                val taskObj = json.optJSONObject("task") ?: json
                val updated = parseBotSubagentRun(taskObj)
                    ?: parseBotUnifiedTask(taskObj)?.toSubagentRunOrNull()
                val flag = json.explicitBoolean("cancelled", "canceled", "ok")
                val confirmed = when {
                    flag != null -> flag
                    updated?.status == BotTaskStatus.CANCELLED -> true
                    else -> error("invalid_response: missing cancel confirmation")
                }
                BotSubagentCancelResult(
                    id = cleanId,
                    cancelled = confirmed,
                    elapsedMs = elapsed,
                    updated = updated,
                    messageAr = sanitizeBotCopy(json.optString("messageAr").ifBlank { json.optString("message") }).ifBlank { null },
                )
            }
        }

        return result ?: BotApiResult.Error(
            BotArabicError(
                code = "timeout",
                messageAr = "تأخر تأكيد الإيقاف عن ٥ ثوانٍ.",
                nextStepAr = "اضغط «إيقاف» مرة ثانية أو حدّث القائمة للتحقق.",
                messageEn = "Cancel confirmation took longer than 5 seconds.",
                nextStepEn = "Tap Cancel again or refresh to check status.",
                retryable = true,
            ),
            408,
        )
    }

    /**
     * `GET /api/bot/subagents/:id/transcript` (with fallback to `/api/bot/tasks/:id/transcript`)
     * returning paged readable transcript entries for the «شو صار» sheet (`P03-11`).
     * These routes are best-effort: when neither is mounted the result is
     * [BotApiResult.ComingSoon] ("قريباً") and the sheet stays hidden. A 2xx reply is
     * parsed strictly — entries are never invented, only reformatted — so an empty page
     * means "no recorded steps", never a fabricated transcript.
     */
    suspend fun getSubagentTranscript(
        subagentId: String,
        cursor: String? = null,
        page: Int = 1,
        limit: Int = 30,
    ): BotApiResult<BotTranscriptPage> {
        val cleanId = subagentId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val clampedLimit = limit.coerceIn(5, 100)
        val clampedPage = page.coerceAtLeast(1)
        val query = buildMap<String, String?> {
            put("limit", clampedLimit.toString())
            if (!cursor.isNullOrBlank()) {
                put("cursor", cursor.trim())
            } else {
                put("page", clampedPage.toString())
            }
        }

        val primary = executeJson(
            method = "GET",
            url = buildUrl("/api/bot/subagents/$safeId/transcript", query),
            comingSoonAr = "سجل «شو صار» للمساعد الفرعي قريباً على حسابك.",
            comingSoonEn = "Sub-assistant transcript is coming soon.",
        ) { json -> parseBotTranscriptPage(json, fallbackSubagentId = cleanId, requestedPage = clampedPage) }

        if (primary !is BotApiResult.ComingSoon) return primary

        return executeJson(
            method = "GET",
            url = buildUrl("/api/bot/tasks/$safeId/transcript", query),
            comingSoonAr = "سجل «شو صار» للمساعد الفرعي قريباً على حسابك.",
            comingSoonEn = "Sub-assistant transcript is coming soon.",
        ) { json -> parseBotTranscriptPage(json, fallbackSubagentId = cleanId, requestedPage = clampedPage) }
    }

    // ── Bot Memory CRUD & Export (P04-04) ────────────────────────────────────

    /** `GET /api/bot/memory` — lists user memories optionally filtered by type (`world|profile|behavior|workstream`). */
    suspend fun listMemories(
        type: BotMemoryType? = null,
        query: String? = null,
        botId: String? = null,
        limit: Int = 100,
    ): BotApiResult<List<BotMemoryItem>> {
        val url = buildUrl(
            "/api/bot/memory",
            mapOf(
                "type" to type?.wire,
                "q" to query?.trim()?.takeIf { it.isNotEmpty() },
                "botId" to botId?.trim()?.takeIf { it.isNotEmpty() },
                "limit" to limit.coerceIn(1, 200).toString(),
            ),
        )
        return executeJson(
            method = "GET",
            url = url,
            comingSoonAr = "شاشة «شو بتعرف عني» والذاكرة المصنّفة قريباً على حسابك.",
            comingSoonEn = "Structured Bot Memory («What you know about me») is coming soon.",
        ) { json -> parseBotMemoryList(json) }
    }

    /**
     * `POST /api/bot/memory` — creates a new typed memory item after client-side secret screening (`P04-03`).
     * When this create is the fallback for an accepted suggestion, [suggestionId] and [idempotencyKey]
     * are sent (body + `Idempotency-Key` header) so retries cannot mint duplicates and the server
     * can close the suggestion atomically with the insert.
     */
    suspend fun createMemory(
        type: BotMemoryType,
        text: String,
        source: String = "manual",
        botId: String? = null,
        projectId: String? = null,
        suggestionId: String? = null,
        idempotencyKey: String? = null,
    ): BotApiResult<BotMemoryItem> {
        val cleanText = text.trim()
        if (cleanText.length < 3) {
            return BotApiResult.Error(
                BotArabicError(
                    code = "invalid_input",
                    messageAr = "النص قصير جداً. اكتب معلومة واضحة ليحفظها ناجي.",
                    nextStepAr = "أضف بضع كلمات تصف المعلومة أو التفضيل.",
                    messageEn = "Memory text is too short.",
                    nextStepEn = "Enter a short, clear note to save.",
                    retryable = false,
                ),
                400,
            )
        }
        val secretCheck = BotMemorySecretFilter.check(cleanText)
        if (secretCheck.blocked) {
            return BotApiResult.Error(secretCheck.toArabicError(), 400)
        }
        val body = JSONObject()
            .put("type", type.wire)
            .put("text", cleanText)
            .put("source", source)
            .apply {
                suggestionId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("suggestionId", it) }
                idempotencyKey?.trim()?.takeIf { it.isNotEmpty() }?.let { put("idempotencyKey", it) }
            }
        if (!botId.isNullOrBlank() || !projectId.isNullOrBlank()) {
            body.put(
                "scope",
                JSONObject().apply {
                    botId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("botId", it) }
                    projectId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("projectId", it) }
                },
            )
        }
        val idemHeaders = idempotencyKey?.trim()?.takeIf { it.isNotEmpty() }?.let {
            mapOf("Idempotency-Key" to it)
        } ?: emptyMap()
        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/memory"),
            body = body,
            comingSoonAr = "حفظ الذاكرة المصنّفة قريباً على حسابك.",
            comingSoonEn = "Saving structured memory is coming soon.",
            extraHeaders = idemHeaders,
        ) { json ->
            val obj = json.optJSONObject("item") ?: json.optJSONObject("memory") ?: json
            // Never fabricate a local item: without a real server id the UI would
            // show a memory that recall can never return.
            parseBotMemoryItem(obj) ?: error("invalid_response: missing memory item")
        }
    }

    /** `PATCH /api/bot/memory/:id` — updates an existing memory item's text and/or type. */
    suspend fun updateMemory(
        memoryId: String,
        text: String,
        type: BotMemoryType? = null,
    ): BotApiResult<BotMemoryItem> {
        val cleanId = memoryId.trim()
        val cleanText = text.trim()
        if (cleanId.isEmpty() || cleanText.length < 3) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val secretCheck = BotMemorySecretFilter.check(cleanText)
        if (secretCheck.blocked) {
            return BotApiResult.Error(secretCheck.toArabicError(), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val body = JSONObject().put("text", cleanText).apply {
            type?.let { put("type", it.wire) }
        }
        return executeJson(
            method = "PATCH",
            url = buildUrl("/api/bot/memory/$safeId"),
            body = body,
            comingSoonAr = "تعديل الذاكرة قريباً على حسابك.",
            comingSoonEn = "Memory editing is coming soon.",
        ) { json ->
            val obj = json.optJSONObject("item") ?: json.optJSONObject("memory") ?: json
            parseBotMemoryItem(obj) ?: error("invalid_response: missing memory item")
        }
    }

    /**
     * `DELETE /api/bot/memory/:id` — removes a memory item so it disappears from recall immediately.
     * Strict: an HTTP 204 counts as deleted; otherwise the response must carry an
     * explicit `deleted == true` (or `ok == true`). An ambiguous reply is an [BotApiResult.Error]
     * so the UI keeps the item (and can refetch the list) instead of hiding a memory that is still recalled.
     */
    suspend fun deleteMemory(memoryId: String): BotApiResult<Boolean> {
        val cleanId = memoryId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        return executeJson(
            method = "DELETE",
            url = buildUrl("/api/bot/memory/$safeId"),
            comingSoonAr = "حذف عناصر الذاكرة قريباً على حسابك.",
            comingSoonEn = "Memory deletion is coming soon.",
        ) { json ->
            json.requireTrue("deleted", "ok", what = "memory deletion")
        }
    }

    /**
     * `GET /api/bot/memory/export` (falling back to `GET /api/bot/memory?format=json&export=1`)
     * returning a structured JSON export bundle of the user's memories.
     */
    suspend fun exportMemories(type: BotMemoryType? = null): BotApiResult<JSONObject> {
        val primary = executeJson(
            method = "GET",
            url = buildUrl("/api/bot/memory/export", mapOf("type" to type?.wire)),
            comingSoonAr = "تصدير الذاكرة قريباً على حسابك.",
            comingSoonEn = "Memory export is coming soon.",
        ) { it }
        if (primary !is BotApiResult.ComingSoon) return primary

        return executeJson(
            method = "GET",
            url = buildUrl(
                "/api/bot/memory",
                mapOf(
                    "type" to type?.wire,
                    "format" to "json",
                    "export" to "1",
                ),
            ),
            comingSoonAr = "تصدير الذاكرة قريباً على حسابك.",
            comingSoonEn = "Memory export is coming soon.",
        ) { it }
    }

    // ── Memory Save Suggestions After Conversation (P04-05) ──────────────────

    /**
     * `GET /api/bot/memory/suggestions` — fetches pending extracted memory facts awaiting user approval.
     * Fail-closed: when the route is not mounted the result is [BotApiResult.ComingSoon]
     * and no suggestion is ever accepted implicitly — the accept path always carries the
     * `suggestionId` so the server can close the suggestion atomically with the insert.
     */
    suspend fun listMemorySuggestions(
        conversationId: String? = null,
        botId: String? = null,
    ): BotApiResult<List<BotMemorySuggestion>> {
        val url = buildUrl(
            "/api/bot/memory/suggestions",
            mapOf(
                "conversationId" to conversationId?.trim()?.takeIf { it.isNotEmpty() },
                "botId" to botId?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
        return executeJson(
            method = "GET",
            url = url,
            comingSoonAr = "اقتراحات حفظ الذاكرة التلقائية قريباً على حسابك.",
            comingSoonEn = "Automatic memory save suggestions are coming soon.",
        ) { json -> parseBotMemorySuggestionList(json) }
    }

    /**
     * `POST /api/bot/memory/extract` — asks the server to extract 2–3 candidate facts at the end of a conversation.
     * Fail-closed to [BotApiResult.ComingSoon] when unmounted; extracted candidates are never
     * written to memory without an explicit per-suggestion accept.
     */
    suspend fun extractMemorySuggestions(
        conversationId: String? = null,
        botId: String? = null,
        messages: List<Pair<String, String>> = emptyList(),
    ): BotApiResult<List<BotMemorySuggestion>> {
        val body = JSONObject().apply {
            conversationId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("conversationId", it) }
            botId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("botId", it) }
            if (messages.isNotEmpty()) {
                val arr = JSONArray()
                messages.takeLast(12).forEach { (role, content) ->
                    arr.put(JSONObject().put("role", role).put("content", content.take(800)))
                }
                put("messages", arr)
            }
        }
        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/memory/extract"),
            body = body,
            comingSoonAr = "استخلاص الحقائق من المحادثة قريباً على حسابك.",
            comingSoonEn = "Conversation memory extraction is coming soon.",
        ) { json -> parseBotMemorySuggestionList(json) }
    }

    /**
     * Approves and saves a memory suggestion (`P04-05`).
     * Screens through [BotMemorySecretFilter] first, calls `POST /api/bot/memory/suggestions/:id/accept`,
     * and falls back to `POST /api/bot/memory` with `source="extracted"` if the accept sub-route is not mounted.
     * The fallback always carries `suggestionId` plus a stable `Idempotency-Key` (header and body) so a
     * retried accept can never mint duplicate memories and the server can close the suggestion atomically.
     */
    suspend fun acceptMemorySuggestion(
        suggestion: BotMemorySuggestion,
        botId: String? = null,
    ): BotApiResult<BotMemoryItem> {
        val secretCheck = BotMemorySecretFilter.check(suggestion.text)
        if (secretCheck.blocked) {
            return BotApiResult.Error(secretCheck.toArabicError(), 400)
        }
        val cleanId = suggestion.id.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val idempotencyKey = "sug_${cleanId}_${suggestion.text.trim().hashCode().toUInt()}"
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val body = JSONObject()
            .put("type", suggestion.type.wire)
            .put("text", suggestion.text.trim())
            .put("suggestionId", cleanId)
            .put("idempotencyKey", idempotencyKey)
            .apply {
                suggestion.conversationId?.takeIf { it.isNotBlank() }?.let { put("conversationId", it) }
                botId?.takeIf { it.isNotBlank() }?.let { put("botId", it) }
            }
        val primary = executeJson(
            method = "POST",
            url = buildUrl("/api/bot/memory/suggestions/$safeId/accept"),
            body = body,
            comingSoonAr = "قبول اقتراح الذاكرة قريباً على حسابك.",
            comingSoonEn = "Accepting memory suggestions is coming soon.",
            extraHeaders = mapOf("Idempotency-Key" to idempotencyKey),
        ) { json ->
            val obj = json.optJSONObject("item") ?: json.optJSONObject("memory") ?: json
            parseBotMemoryItem(obj) ?: error("invalid_response: missing memory item")
        }
        if (primary !is BotApiResult.ComingSoon) return primary

        return createMemory(
            type = suggestion.type,
            text = suggestion.text,
            source = "extracted",
            botId = botId,
            suggestionId = cleanId,
            idempotencyKey = idempotencyKey,
        )
    }

    /**
     * Rejects a memory suggestion (`P04-05`): calls `POST /api/bot/memory/suggestions/:id/reject`.
     * Never writes to memory. An empty id is a local data error ([BotApiResult.Error]),
     * never a fake network success; an unconfirmed server reply is also an [BotApiResult.Error]
     * so callers must not treat the suggestion as closed.
     */
    suspend fun rejectMemorySuggestion(suggestionId: String): BotApiResult<Boolean> {
        val cleanId = suggestionId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/memory/suggestions/$safeId/reject"),
            body = JSONObject().put("rejected", true),
            comingSoonAr = "رفض اقتراح الذاكرة قريباً على حسابك.",
            comingSoonEn = "Rejecting memory suggestions is coming soon.",
        ) { json ->
            json.requireTrue("rejected", "ok", what = "suggestion rejection")
        }
    }

    // ── Bot Todos Panel API (P04-08) ─────────────────────────────────────────

    /** `GET /api/bot/todos` — fetches current conversation todo checklist when available. */
    suspend fun listTodos(
        conversationId: String? = null,
        botId: String? = null,
    ): BotApiResult<List<BotTodoItem>> {
        val url = buildUrl(
            "/api/bot/todos",
            mapOf(
                "conversationId" to conversationId?.trim()?.takeIf { it.isNotEmpty() },
                "botId" to botId?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
        return executeJson(
            method = "GET",
            url = url,
            comingSoonAr = "قائمة مهام المحادثة قريباً على حسابك.",
            comingSoonEn = "Conversation todos are coming soon.",
        ) { json -> parseBotTodoList(json) }
    }

    // ── Bot Skills Catalog, Quarantine & Version Rollback (P05-03, P05-04, P05-07) ─

    /**
     * Lists official + user skills with enable/disable state, quarantine status, and versions.
     * Tries unified `GET /api/bot/skills` first; if not mounted yet, combines existing
     * `GET /api/skills/discover` (official) + `GET /v1/skills` (user) without crashing.
     */
    suspend fun listBotSkillsCatalog(
        source: BotSkillSource? = null,
        query: String? = null,
        botId: String? = null,
        limit: Int = 60,
    ): BotApiResult<List<BotCatalogSkill>> {
        val clampedLimit = limit.coerceIn(1, 100)
        val primary = executeJson(
            method = "GET",
            url = buildUrl(
                "/api/bot/skills",
                mapOf(
                    "source" to source?.wire,
                    "q" to query?.trim()?.takeIf { it.isNotEmpty() },
                    "botId" to botId?.trim()?.takeIf { it.isNotEmpty() },
                    "limit" to clampedLimit.toString(),
                ),
            ),
            comingSoonAr = "كتالوج مهارات ناجي بوت قريباً على حسابك.",
            comingSoonEn = "Naje Bot skills catalog is coming soon.",
        ) { json -> parseBotSkillList(json) }

        if (primary !is BotApiResult.ComingSoon) return primary

        // Fallback to existing live endpoints: `/api/skills/discover` (official) + `/v1/skills` (user).
        val merged = linkedMapOf<String, BotCatalogSkill>()
        var anySucceeded = false
        var firstError: BotApiResult.Error? = null

        if (source == null || source == BotSkillSource.OFFICIAL) {
            val officialRes = executeJson(
                method = "GET",
                url = buildUrl(
                    "/api/skills/discover",
                    mapOf(
                        "q" to query?.trim()?.takeIf { it.isNotEmpty() },
                        "limit" to clampedLimit.toString(),
                    ),
                ),
                comingSoonAr = "كتالوج المهارات الرسمية قريباً على حسابك.",
                comingSoonEn = "Official skills catalog is coming soon.",
            ) { json -> parseBotSkillList(json, defaultSource = BotSkillSource.OFFICIAL) }
            when (officialRes) {
                is BotApiResult.Success -> {
                    anySucceeded = true
                    officialRes.data.forEach { merged[it.id] = it }
                }
                is BotApiResult.Error -> if (firstError == null) firstError = officialRes
                is BotApiResult.ComingSoon -> Unit
            }
        }

        if (source == null || source == BotSkillSource.USER) {
            val userRes = executeJson(
                method = "GET",
                url = buildUrl("/v1/skills"),
                comingSoonAr = "مهارات المستخدم قريباً على حسابك.",
                comingSoonEn = "User skills are coming soon.",
            ) { json -> parseBotSkillList(json, defaultSource = BotSkillSource.USER) }
            when (userRes) {
                is BotApiResult.Success -> {
                    anySucceeded = true
                    userRes.data.forEach { merged[it.id] = it }
                }
                is BotApiResult.Error -> if (firstError == null) firstError = userRes
                is BotApiResult.ComingSoon -> Unit
            }
        }

        if (anySucceeded) {
            val sorted = merged.values.sortedWith(
                compareBy<BotCatalogSkill> { if (it.source == BotSkillSource.USER) 0 else 1 }
                    .thenByDescending { it.enabled }
                    .thenByDescending { it.updatedAt },
            )
            return BotApiResult.Success(sorted)
        }
        return firstError ?: BotApiResult.ComingSoon(
            messageAr = "كتالوج مهارات ناجي بوت قريباً على حسابك.",
            messageEn = "Naje Bot skills catalog is coming soon.",
        )
    }

    /**
     * Toggles a skill's enabled state (`P05-03`, `P05-04`).
     * Route chain: `PATCH /api/bot/skills/:id`, then the dedicated
     * `POST /api/skills/:id/enable|disable`, then legacy `POST /api/skills/:id/toggle`,
     * and for user skills `PATCH /v1/skills/:id` (still used by SkillCreator today).
     * Never assumes the requested state: an ambiguous reply is confirmed with a
     * follow-up `GET` of the skill detail, and only an explicit server state is returned.
     */
    suspend fun setBotSkillEnabled(
        skillId: String,
        enabled: Boolean,
        source: BotSkillSource = BotSkillSource.USER,
        botId: String? = null,
    ): BotApiResult<Boolean> {
        val cleanId = skillId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val body = JSONObject().put("enabled", enabled).apply {
            botId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("botId", it) }
        }
        val parseEnabled: (JSONObject) -> Boolean? = { json ->
            json.explicitBoolean("enabled")
        }

        val primary = executeJson(
            method = "PATCH",
            url = buildUrl("/api/bot/skills/$safeId"),
            body = body,
            comingSoonAr = "تفعيل وتعطيل المهارات قريباً على حسابك.",
            comingSoonEn = "Enabling or disabling skills is coming soon.",
            parse = parseEnabled,
        )
        if (primary !is BotApiResult.ComingSoon) {
            return confirmSkillEnabled(primary, cleanId = cleanId, source = source)
        }

        val verb = if (enabled) "enable" else "disable"
        val dedicatedBody = JSONObject().apply {
            botId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("botId", it) }
        }
        val dedicated = executeJson(
            method = "POST",
            url = buildUrl("/api/skills/$safeId/$verb"),
            body = dedicatedBody,
            comingSoonAr = "تفعيل وتعطيل المهارات قريباً على حسابك.",
            comingSoonEn = "Enabling or disabling skills is coming soon.",
            parse = parseEnabled,
        )
        if (dedicated !is BotApiResult.ComingSoon) {
            return confirmSkillEnabled(dedicated, cleanId = cleanId, source = source)
        }

        val toggleRoute = executeJson(
            method = "POST",
            url = buildUrl("/api/skills/$safeId/toggle"),
            body = body,
            comingSoonAr = "تفعيل وتعطيل المهارات قريباً على حسابك.",
            comingSoonEn = "Enabling or disabling skills is coming soon.",
            parse = parseEnabled,
        )
        if (toggleRoute !is BotApiResult.ComingSoon) {
            return confirmSkillEnabled(toggleRoute, cleanId = cleanId, source = source)
        }

        if (source == BotSkillSource.USER || cleanId.startsWith("us_")) {
            val legacy = executeJson(
                method = "PATCH",
                url = buildUrl("/v1/skills/$safeId"),
                body = JSONObject().put("enabled", enabled),
                comingSoonAr = "تفعيل وتعطيل المهارات قريباً على حسابك.",
                comingSoonEn = "Enabling or disabling skills is coming soon.",
                parse = parseEnabled,
            )
            if (legacy !is BotApiResult.ComingSoon) {
                return confirmSkillEnabled(legacy, cleanId = cleanId, source = source)
            }
        }

        return BotApiResult.ComingSoon(
            messageAr = "تفعيل وتعطيل المهارات الرسمية قريباً على حسابك.",
            messageEn = "Toggling official skills is coming soon.",
        )
    }

    /**
     * Resolves an enable/disable attempt into an honest result: an explicit server
     * state is returned as-is; an ambiguous 2xx without `enabled` is confirmed via
     * a follow-up skill-detail `GET` instead of echoing the request.
     */
    private suspend fun confirmSkillEnabled(
        res: BotApiResult<Boolean?>,
        cleanId: String,
        source: BotSkillSource,
    ): BotApiResult<Boolean> = when (res) {
        is BotApiResult.Success -> {
            if (res.data != null) {
                BotApiResult.Success(res.data)
            } else {
                when (val detail = getBotSkillDetail(cleanId, source = source)) {
                    is BotApiResult.Success -> BotApiResult.Success(detail.data.enabled)
                    is BotApiResult.ComingSoon -> BotApiResult.ComingSoon(
                        messageAr = "تفعيل وتعطيل المهارات قريباً على حسابك.",
                        messageEn = "Enabling or disabling skills is coming soon.",
                        httpCode = detail.httpCode,
                        reason = detail.reason,
                    )
                    is BotApiResult.Error -> BotApiResult.Error(
                        BotArabicErrors.resolve(code = "unknown", rawMessage = "toggle_unconfirmed"),
                        detail.httpCode,
                    )
                }
            }
        }
        is BotApiResult.ComingSoon -> BotApiResult.ComingSoon(
            messageAr = res.messageAr,
            messageEn = res.messageEn,
            httpCode = res.httpCode,
            reason = res.reason,
        )
        is BotApiResult.Error -> res
    }

    /** Fetches a single skill's detail (SKILL.md fields, quarantine report, and version history). */
    suspend fun getBotSkillDetail(
        skillId: String,
        source: BotSkillSource = BotSkillSource.USER,
    ): BotApiResult<BotCatalogSkill> {
        val cleanId = skillId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")

        val primary = executeJson(
            method = "GET",
            url = buildUrl("/api/bot/skills/$safeId"),
            comingSoonAr = "تفاصيل المهارة قريباً على حسابك.",
            comingSoonEn = "Skill details are coming soon.",
        ) { json ->
            val obj = json.optJSONObject("skill") ?: json
            parseBotCatalogSkill(obj, defaultSource = source) ?: error("invalid_skill")
        }
        if (primary !is BotApiResult.ComingSoon) return primary

        val fallbackPath = if (source == BotSkillSource.USER || cleanId.startsWith("us_")) {
            "/v1/skills/$safeId"
        } else {
            "/api/skills/$safeId"
        }
        return executeJson(
            method = "GET",
            url = buildUrl(fallbackPath),
            comingSoonAr = "تفاصيل المهارة قريباً على حسابك.",
            comingSoonEn = "Skill details are coming soon.",
        ) { json ->
            val obj = json.optJSONObject("skill") ?: json
            parseBotCatalogSkill(obj, defaultSource = source) ?: error("invalid_skill")
        }
    }

    /**
     * Fetches version history for a skill (`P05-07`).
     * Tries `GET /api/skills/:id/versions` then `GET /api/bot/skills/:id/versions`.
     */
    suspend fun listSkillVersions(
        skillId: String,
        currentVersion: Int = 1,
    ): BotApiResult<List<BotSkillVersion>> {
        val cleanId = skillId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")

        val primary = executeJson(
            method = "GET",
            url = buildUrl("/api/skills/$safeId/versions"),
            comingSoonAr = "سجل نسخ المهارة قريباً على حسابك.",
            comingSoonEn = "Skill version history is coming soon.",
        ) { json -> parseBotSkillVersions(json, currentVersion = currentVersion) }
        if (primary !is BotApiResult.ComingSoon) return primary

        return executeJson(
            method = "GET",
            url = buildUrl("/api/bot/skills/$safeId/versions"),
            comingSoonAr = "سجل نسخ المهارة قريباً على حسابك.",
            comingSoonEn = "Skill version history is coming soon.",
        ) { json -> parseBotSkillVersions(json, currentVersion = currentVersion) }
    }

    /**
     * Rolls back a skill to a previous version (`P05-07`, `bot-s08`).
     * Calls `POST /api/skills/:id/rollback/:version` first, falls back to
     * `POST /api/bot/skills/:id/rollback/:version`, and if neither is mounted yet
     * and [fallbackSnapshot] includes body/when content, applies a versioned `PATCH /v1/skills/:id`.
     * The manual PATCH is explicitly a partial content restore (not a server-side atomic
     * snapshot rollback): it never invents `rollback_from_version`, never overwrites the
     * current `description`, and sends [expectedCurrentVersion] as `expectedVersion` so the
     * server can reject a lost-update race instead of silently clobbering concurrent edits.
     */
    suspend fun rollbackSkillVersion(
        skillId: String,
        targetVersion: Int,
        fallbackSnapshot: BotSkillVersion? = null,
        expectedCurrentVersion: Int? = null,
    ): BotApiResult<JSONObject> {
        val cleanId = skillId.trim()
        if (cleanId.isEmpty() || targetVersion < 1) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val body = JSONObject().put("version", targetVersion)

        val primary = executeJson(
            method = "POST",
            url = buildUrl("/api/skills/$safeId/rollback/$targetVersion"),
            body = body,
            comingSoonAr = "استرجاع نسخ المهارة قريباً على حسابك.",
            comingSoonEn = "Skill version rollback is coming soon.",
        ) { json -> json.optJSONObject("skill") ?: json }
        if (primary !is BotApiResult.ComingSoon) return primary

        val secondary = executeJson(
            method = "POST",
            url = buildUrl("/api/bot/skills/$safeId/rollback/$targetVersion"),
            body = body,
            comingSoonAr = "استرجاع نسخ المهارة قريباً على حسابك.",
            comingSoonEn = "Skill version rollback is coming soon.",
        ) { json -> json.optJSONObject("skill") ?: json }
        if (secondary !is BotApiResult.ComingSoon) return secondary

        if (fallbackSnapshot != null && fallbackSnapshot.body.isNotBlank() && fallbackSnapshot.whenText.isNotBlank()) {
            val patchBody = JSONObject()
                .put("when", fallbackSnapshot.whenText)
                .put("body", fallbackSnapshot.body)
                .put("rollback_to_version", targetVersion)
                .put("note", "استرجاع النسخة v$targetVersion")
            if (expectedCurrentVersion != null && expectedCurrentVersion > 0) {
                patchBody.put("expectedVersion", expectedCurrentVersion)
            }
            if (fallbackSnapshot.tools.isNotEmpty()) {
                patchBody.put("tools", JSONArray(fallbackSnapshot.tools))
            }
            return executeJson(
                method = "PATCH",
                url = buildUrl("/v1/skills/$safeId"),
                body = patchBody,
                comingSoonAr = "استرجاع نسخ المهارة قريباً على حسابك.",
                comingSoonEn = "Skill version rollback is coming soon.",
            ) { it }
        }

        return BotApiResult.ComingSoon(
            messageAr = "استرجاع نسخ المهارة قريباً على حسابك.",
            messageEn = "Skill version rollback is coming soon.",
        )
    }

    /**
     * Fetches quarantine evaluation status for a user/imported skill (`P05-04`).
     * Tries `GET /api/skills/:id/quarantine`, then `GET /api/bot/skills/:id/quarantine`.
     * A 2xx reply without any quarantine evidence (`quarantine*`, `security_issues`,
     * `threats`, `errors`, `status`, …) is an [BotApiResult.Error], never a generated
     * "approved" report. As a last resort, derives the report from the skill detail's
     * embedded quarantine fields when they carry real evidence.
     */
    suspend fun getSkillQuarantineStatus(skillId: String): BotApiResult<BotSkillQuarantineReport> {
        val cleanId = skillId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val parseEvidence: (JSONObject) -> BotSkillQuarantineReport = { json ->
            if (!json.hasQuarantineEvidence() && !json.optBoolean("__noContent204", false)) {
                error("invalid_response: missing quarantine evidence")
            }
            parseBotQuarantineReport(json)
        }

        val primary = executeJson(
            method = "GET",
            url = buildUrl("/api/skills/$safeId/quarantine"),
            comingSoonAr = "حالة فحص الحجر للمهارة قريباً على حسابك.",
            comingSoonEn = "Skill quarantine status is coming soon.",
            parse = parseEvidence,
        )
        if (primary !is BotApiResult.ComingSoon) return primary

        val secondary = executeJson(
            method = "GET",
            url = buildUrl("/api/bot/skills/$safeId/quarantine"),
            comingSoonAr = "حالة فحص الحجر للمهارة قريباً على حسابك.",
            comingSoonEn = "Skill quarantine status is coming soon.",
            parse = parseEvidence,
        )
        if (secondary !is BotApiResult.ComingSoon) return secondary

        // Last resort: embedded quarantine fields on the skill detail (validate/promote state).
        return when (val detail = getBotSkillDetail(cleanId)) {
            is BotApiResult.Success -> {
                val raw = detail.data.rawJson
                if (!raw.hasQuarantineEvidence()) {
                    BotApiResult.Error(
                        BotArabicErrors.resolve(code = "unknown", rawMessage = "invalid_response: missing quarantine evidence"),
                        200,
                    )
                } else {
                    BotApiResult.Success(parseBotQuarantineReport(raw))
                }
            }
            is BotApiResult.ComingSoon -> BotApiResult.ComingSoon(
                messageAr = "حالة فحص الحجر للمهارة قريباً على حسابك.",
                messageEn = "Skill quarantine status is coming soon.",
                httpCode = detail.httpCode,
                reason = detail.reason,
            )
            is BotApiResult.Error -> detail
        }
    }

    // ── Bot Routines & Triggers Management (P06-09, P06-10, P06-11) ──────────

    /** `GET /api/bot/routines` — lists user routines across scheduled, one-shot, webhook, and watch triggers. */
    suspend fun listRoutines(
        botId: String? = null,
        status: String? = null,
        triggerType: BotRoutineTriggerType? = null,
        limit: Int = 100,
    ): BotApiResult<List<BotRoutineRecord>> {
        val url = buildUrl(
            "/api/bot/routines",
            mapOf(
                "botId" to botId?.trim()?.takeIf { it.isNotEmpty() },
                "status" to status?.trim()?.takeIf { it.isNotEmpty() },
                "trigger" to triggerType?.wire,
                "limit" to limit.coerceIn(1, 100).toString(),
            ),
        )
        return executeJson(
            method = "GET",
            url = url,
            comingSoonAr = "شاشة الروتينات والمحفّزات قريباً على حسابك.",
            comingSoonEn = "Routines & triggers are coming soon to your account.",
        ) { json -> parseBotRoutineList(json) }
    }

    /** `POST /api/bot/routines` — creates a new routine with natural-language schedule + IANA timezone. */
    suspend fun createRoutine(
        draft: BotRoutineDraft,
        botId: String? = null,
    ): BotApiResult<BotRoutineRecord> {
        val validation = validateBotRoutineDraft(draft)
        if (!validation.valid) {
            return BotApiResult.Error(
                BotArabicError(
                    code = "validation_error",
                    messageAr = validation.errorsAr.firstOrNull() ?: "راجع بيانات الروتين قبل الحفظ.",
                    nextStepAr = "تأكّد من الاسم والهدف والجدول والمنطقة الزمنية ثم أعد المحاولة.",
                    messageEn = validation.errorsEn.firstOrNull() ?: "Please check the routine fields.",
                    nextStepEn = "Verify name, goal, schedule, and timezone then try again.",
                    retryable = false,
                ),
                400,
            )
        }
        val body = buildBotRoutinePayload(draft, botId = botId)
        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/routines"),
            body = body,
            comingSoonAr = "إنشاء الروتينات قريباً على حسابك.",
            comingSoonEn = "Creating routines is coming soon.",
        ) { json ->
            val obj = json.optJSONObject("routine") ?: json.optJSONObject("item") ?: json
            // Never invent a local record: an unparsable reply is an Error so the
            // UI reloads the list instead of showing a routine with no scheduler backing.
            parseBotRoutineRecord(obj) ?: error("invalid_response: missing routine")
        }
    }

    /** `PATCH /api/bot/routines/:id` (with `PUT` fallback on 405) — edits an existing routine. */
    suspend fun updateRoutine(
        routineId: String,
        draft: BotRoutineDraft,
        botId: String? = null,
    ): BotApiResult<BotRoutineRecord> {
        val cleanId = routineId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val validation = validateBotRoutineDraft(draft)
        if (!validation.valid) {
            return BotApiResult.Error(
                BotArabicError(
                    code = "validation_error",
                    messageAr = validation.errorsAr.firstOrNull() ?: "راجع بيانات الروتين قبل الحفظ.",
                    nextStepAr = "تأكّد من الحقول المطلوبة ثم أعد المحاولة.",
                    messageEn = validation.errorsEn.firstOrNull() ?: "Please check the routine fields.",
                    nextStepEn = "Verify the required fields then try again.",
                    retryable = false,
                ),
                400,
            )
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val body = buildBotRoutinePayload(draft, botId = botId)
        val primary = executeJson(
            method = "PATCH",
            url = buildUrl("/api/bot/routines/$safeId"),
            body = body,
            comingSoonAr = "تعديل الروتينات قريباً على حسابك.",
            comingSoonEn = "Editing routines is coming soon.",
        ) { json ->
            val obj = json.optJSONObject("routine") ?: json.optJSONObject("item") ?: json
            parseBotRoutineRecord(obj) ?: error("invalid_response: missing routine")
        }
        // Method fallback ONLY on 405: any other ComingSoon (404 route, disabled
        // feature, 503 busy) must not trigger a second write with a different method.
        if (primary !is BotApiResult.ComingSoon || !primary.isMethodNotAllowed()) return primary

        return executeJson(
            method = "PUT",
            url = buildUrl("/api/bot/routines/$safeId"),
            body = body,
            comingSoonAr = "تعديل الروتينات قريباً على حسابك.",
            comingSoonEn = "Editing routines is coming soon.",
        ) { json ->
            val obj = json.optJSONObject("routine") ?: json.optJSONObject("item") ?: json
            parseBotRoutineRecord(obj) ?: error("invalid_response: missing routine")
        }
    }

    /**
     * `POST /api/bot/routines/:id/pause` (route-missing fallback `PATCH /api/bot/routines/:id { enabled: false }`).
     * The fallback runs ONLY when the pause route itself is not mounted (404/405/501),
     * sends `enabled` alone (status stays server-derived), and requires an explicit
     * confirmation: a returned routine snapshot, an explicit `ok/paused == true`,
     * or an HTTP 204. Anything else is an [BotApiResult.Error] — the UI must not
     * flip local pause state on an unconfirmed reply, and without a record version/
     * ETag there is no safe blind write after a concurrent edit.
     */
    suspend fun pauseRoutine(routineId: String): BotApiResult<BotRoutineRecord?> {
        val cleanId = routineId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val parsePause: (JSONObject) -> BotRoutineRecord? = { json ->
            val obj = json.optJSONObject("routine") ?: json.optJSONObject("item") ?: json
            parseBotRoutineRecord(obj) ?: run {
                // `{ ok: true }`, `{ paused: true }`, or 204 confirms the pause; anything else is unconfirmed.
                val confirmed = json.optBoolean("__noContent204", false) ||
                    json.explicitBoolean("ok") == true ||
                    json.explicitBoolean("paused") == true
                if (!confirmed) error("invalid_response: missing routine pause confirmation")
                null
            }
        }
        val primary = executeJson(
            method = "POST",
            url = buildUrl("/api/bot/routines/$safeId/pause"),
            body = JSONObject().put("paused", true),
            comingSoonAr = "إيقاف الروتينات قريباً على حسابك.",
            comingSoonEn = "Pausing routines is coming soon.",
            parse = parsePause,
        )
        if (primary !is BotApiResult.ComingSoon || !primary.isRouteMissing()) return primary

        return executeJson(
            method = "PATCH",
            url = buildUrl("/api/bot/routines/$safeId"),
            body = JSONObject().put("enabled", false),
            comingSoonAr = "إيقاف الروتينات قريباً على حسابك.",
            comingSoonEn = "Pausing routines is coming soon.",
            parse = parsePause,
        )
    }

    /**
     * `POST /api/bot/routines/:id/resume` (route-missing fallback `PATCH /api/bot/routines/:id { enabled: true }`).
     * Same fail-closed contract as [pauseRoutine].
     */
    suspend fun resumeRoutine(routineId: String): BotApiResult<BotRoutineRecord?> {
        val cleanId = routineId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val parseResume: (JSONObject) -> BotRoutineRecord? = { json ->
            val obj = json.optJSONObject("routine") ?: json.optJSONObject("item") ?: json
            parseBotRoutineRecord(obj) ?: run {
                // `{ ok: true }`, `{ paused: false }`, or 204 confirms the resume; anything else is unconfirmed.
                val confirmed = json.optBoolean("__noContent204", false) ||
                    json.explicitBoolean("ok") == true ||
                    json.explicitBoolean("paused") == false
                if (!confirmed) error("invalid_response: missing routine resume confirmation")
                null
            }
        }
        val primary = executeJson(
            method = "POST",
            url = buildUrl("/api/bot/routines/$safeId/resume"),
            body = JSONObject().put("paused", false),
            comingSoonAr = "استئناف الروتينات قريباً على حسابك.",
            comingSoonEn = "Resuming routines is coming soon.",
            parse = parseResume,
        )
        if (primary !is BotApiResult.ComingSoon || !primary.isRouteMissing()) return primary

        return executeJson(
            method = "PATCH",
            url = buildUrl("/api/bot/routines/$safeId"),
            body = JSONObject().put("enabled", true),
            comingSoonAr = "استئناف الروتينات قريباً على حسابك.",
            comingSoonEn = "Resuming routines is coming soon.",
            parse = parseResume,
        )
    }

    /**
     * `DELETE /api/bot/routines/:id` — deletes a routine owned by the current user.
     * Strict: 204 or an explicit `deleted/ok == true`. Ambiguous replies are an
     * [BotApiResult.Error] so the routine stays visible (a phantom delete could leave
     * a paid/external routine running while the UI claims it stopped).
     */
    suspend fun deleteRoutine(routineId: String): BotApiResult<Boolean> {
        val cleanId = routineId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        return executeJson(
            method = "DELETE",
            url = buildUrl("/api/bot/routines/$safeId"),
            comingSoonAr = "حذف الروتينات قريباً على حسابك.",
            comingSoonEn = "Deleting routines is coming soon.",
        ) { json ->
            json.requireTrue("deleted", "ok", what = "routine deletion")
        }
    }

    /** `GET /api/bot/routines/:id/runs?limit=50` — lists last 50 runs for a routine (`P06-09`). */
    suspend fun listRoutineRuns(
        routineId: String,
        limit: Int = BOT_ROUTINE_RUNS_MAX,
    ): BotApiResult<List<BotRoutineRunRecord>> {
        val cleanId = routineId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val clampedLimit = limit.coerceIn(1, BOT_ROUTINE_RUNS_MAX)
        return executeJson(
            method = "GET",
            url = buildUrl("/api/bot/routines/$safeId/runs", mapOf("limit" to clampedLimit.toString())),
            comingSoonAr = "سجل تشغيلات الروتين قريباً على حسابك.",
            comingSoonEn = "Routine run history is coming soon.",
        ) { json -> parseBotRoutineRunList(json, fallbackRoutineId = cleanId) }
    }

    // ── Bot Connectors (P07-03, P07-02, P07-10, P07-11) ─────────────────────
    // Contract assumed (server `bot-s11`/`bot-s12` not yet in docs/BOT_API.md): see NOV27-bot-a07-NOTES.md.

    /** `GET /api/bot/connectors` — catalog with description, permissions and status (متصل/بده ربط/خطأ). */
    suspend fun listConnectors(): BotApiResult<List<BotConnector>> = executeJson(
        method = "GET",
        url = buildUrl("/api/bot/connectors"),
        comingSoonAr = "الموصّلات قريباً على حسابك.",
        comingSoonEn = "Connectors are coming soon to your account.",
    ) { json -> parseBotConnectorList(json) }

    // ── Bot Vault (P08-01) ───────────────────────────────────────────────────
    // Contract aligned with bot-s13: items are encrypted server-side per user;
    // raw passwords / card PANs are never returned or logged.

    /** `GET /api/bot/vault/items` (fallback `GET /api/bot/vault`) — lists vault item metadata. */
    suspend fun listVaultItems(kind: BotVaultItemKind? = null): BotApiResult<List<BotVaultItem>> {
        val query = mapOf("kind" to kind?.wire)
        val primary = executeJson(
            method = "GET",
            url = buildUrl("/api/bot/vault/items", query),
            comingSoonAr = "خزنة ناجي قريباً على حسابك.",
            comingSoonEn = "Naje Vault is coming soon to your account.",
        ) { json -> parseBotVaultItemList(json) }
        if (primary !is BotApiResult.ComingSoon) return primary

        return executeJson(
            method = "GET",
            url = buildUrl("/api/bot/vault", query),
            comingSoonAr = "خزنة ناجي قريباً على حسابك.",
            comingSoonEn = "Naje Vault is coming soon to your account.",
        ) { json -> parseBotVaultItemList(json) }
    }

    /**
     * `POST /api/bot/vault/items` (fallback `POST /api/bot/vault`) — saves a new encrypted vault item.
     * Strict: the item is only surfaced after a response carrying a real server id AND a
     * parsable vault item (encrypted-at-rest confirmation). Anything else is an
     * [BotApiResult.Error] ("not confirmed — retry with the same idempotency key")
     * so the user never deletes the original secret thinking it is safely vaulted.
     */
    suspend fun createVaultItem(draft: BotVaultItemDraft): BotApiResult<BotVaultItem> {
        val validation = validateBotVaultDraft(draft)
        if (!validation.valid) {
            return BotApiResult.Error(
                BotArabicError(
                    code = "validation_error",
                    messageAr = validation.errorsAr.firstOrNull() ?: "راجع بيانات العنصر قبل الحفظ.",
                    nextStepAr = "تأكّد من الحقول المطلوبة ثم أعد المحاولة.",
                    messageEn = validation.errorsEn.firstOrNull() ?: "Please check the item fields.",
                    nextStepEn = "Verify the required fields and try again.",
                    retryable = false,
                ),
                400,
            )
        }
        val body = buildBotVaultDraftPayload(draft)
        val primary = executeJson(
            method = "POST",
            url = buildUrl("/api/bot/vault/items"),
            body = body,
            comingSoonAr = "حفظ العناصر في الخزنة قريباً على حسابك.",
            comingSoonEn = "Saving items to Naje Vault is coming soon.",
        ) { json ->
            val obj = json.optJSONObject("item") ?: json.optJSONObject("vaultItem") ?: json
            parseBotVaultItem(obj) ?: error("invalid_response: missing vault item")
        }
        if (primary !is BotApiResult.ComingSoon) return primary

        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/vault"),
            body = body,
            comingSoonAr = "حفظ العناصر في الخزنة قريباً على حسابك.",
            comingSoonEn = "Saving items to Naje Vault is coming soon.",
        ) { json ->
            val obj = json.optJSONObject("item") ?: json.optJSONObject("vaultItem") ?: json
            parseBotVaultItem(obj) ?: error("invalid_response: missing vault item")
        }
    }

    /**
     * `DELETE /api/bot/vault/items/:id` (fallback `DELETE /api/bot/vault/:id`) — permanently deletes a vault item.
     * Privacy-critical: 204 or an explicit `deleted/ok == true`, otherwise [BotApiResult.Error].
     * The UI keeps showing the secret until the server confirms, so nothing recoverable-looking
     * is dropped while it still exists server-side.
     */
    suspend fun deleteVaultItem(itemId: String): BotApiResult<Boolean> {
        val cleanId = itemId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val primary = executeJson(
            method = "DELETE",
            url = buildUrl("/api/bot/vault/items/$safeId"),
            comingSoonAr = "حذف عناصر الخزنة قريباً على حسابك.",
            comingSoonEn = "Deleting vault items is coming soon.",
        ) { json -> json.requireTrue("deleted", "ok", what = "vault deletion") }
        if (primary !is BotApiResult.ComingSoon) return primary

        return executeJson(
            method = "DELETE",
            url = buildUrl("/api/bot/vault/$safeId"),
            comingSoonAr = "حذف عناصر الخزنة قريباً على حسابك.",
            comingSoonEn = "Deleting vault items is coming soon.",
        ) { json -> json.requireTrue("deleted", "ok", what = "vault deletion") }
    }

    // ── Secure In-Chat Forms (P08-02) ────────────────────────────────────────
    // Secret values (passwords, OTPs, PINs) are posted directly to `/api/bot/forms/:id`
    // and never stored in chat state, memory, or logs.

    /**
     * `POST /api/bot/forms/:id` — posts sensitive field values directly to the waiting tool or vault.
     * Every submission carries a fresh `Idempotency-Key` (header + body) that stays stable
     * across the single internal 401-refresh retry, so a retried POST cannot double-execute
     * an OTP/payment/tool action on an idempotency-aware server. `ok` MUST be explicit
     * (or HTTP 204); `{}` is an [BotApiResult.Error], never a success banner. `savedToVault`
     * is only ever true when the server explicitly confirms it — never echoed from the request.
     */
    suspend fun submitSecureForm(
        formId: String,
        values: Map<String, String>,
        saveToVault: Boolean = false,
    ): BotApiResult<BotSecureFormSubmitResult> {
        val cleanId = formId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val idempotencyKey = UUID.randomUUID().toString()
        val body = buildBotSecureFormPayload(values = values, saveToVault = saveToVault, idempotencyKey = idempotencyKey)
        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/forms/$safeId"),
            body = body,
            comingSoonAr = "النماذج الآمنة قريباً على حسابك.",
            comingSoonEn = "Secure forms are coming soon to your account.",
            extraHeaders = mapOf("Idempotency-Key" to idempotencyKey),
        ) { json ->
            val ok = json.explicitBoolean("ok") ?: if (json.optBoolean("__noContent204", false)) true else null
                ?: error("invalid_response: missing secure-form confirmation")
            if (!ok) error("invalid_response: server reported secure-form failure")
            val serverSaved = json.explicitBoolean("savedToVault") == true
            BotSecureFormSubmitResult(
                formId = cleanId,
                ok = true,
                savedToVault = serverSaved,
                messageAr = sanitizeBotCopy(json.optString("messageAr", json.optString("message_ar")))
                    .ifBlank { "تم إرسال البيانات بأمان ولن تُحفظ في المحادثة." },
                messageEn = sanitizeBotCopy(json.optString("messageEn", json.optString("message_en")))
                    .ifBlank { "Submitted securely — values were never stored in chat." },
            )
        }
    }

    /**
     * `POST /api/bot/forms/:id/cancel` (fallback `POST /api/bot/forms/:id { cancelled: true }`).
     * Strict: 204 or an explicit `ok/cancelled == true`, otherwise [BotApiResult.Error].
     */
    suspend fun cancelSecureForm(formId: String): BotApiResult<Boolean> {
        val cleanId = formId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val primary = executeJson(
            method = "POST",
            url = buildUrl("/api/bot/forms/$safeId/cancel"),
            body = JSONObject().put("cancelled", true),
            comingSoonAr = "النماذج الآمنة قريباً على حسابك.",
            comingSoonEn = "Secure forms are coming soon to your account.",
        ) { json -> json.requireTrue("ok", "cancelled", what = "secure-form cancel") }
        if (primary !is BotApiResult.ComingSoon) return primary

        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/forms/$safeId"),
            body = JSONObject().put("cancelled", true),
            comingSoonAr = "النماذج الآمنة قريباً على حسابك.",
            comingSoonEn = "Secure forms are coming soon to your account.",
        ) { json -> json.requireTrue("ok", "cancelled", what = "secure-form cancel") }
    }

    // ── Approvals & Editable Draft Cards (P08-03, P08-04) ────────────────────
    // Contract aligned with bot-s14: `GET /api/bot/approvals`, `GET /api/bot/approvals/:id`,
    // `POST /api/bot/approvals/:id { decision, draft? }`.

    /** `GET /api/bot/approvals` — lists pending & recent approvals owned by the caller. */
    suspend fun listApprovals(
        status: String? = null,
        botId: String? = null,
        limit: Int = 50,
    ): BotApiResult<List<BotApprovalRequest>> {
        val url = buildUrl(
            "/api/bot/approvals",
            mapOf(
                "status" to status?.trim()?.takeIf { it.isNotEmpty() },
                "botId" to botId?.trim()?.takeIf { it.isNotEmpty() },
                "limit" to limit.coerceIn(1, 100).toString(),
            ),
        )
        return executeJson(
            method = "GET",
            url = url,
            comingSoonAr = "موافقات ومسودات ناجي بوت قريباً على حسابك.",
            comingSoonEn = "Naje Bot approvals & drafts are coming soon.",
        ) { json -> parseBotApprovalList(json) }
    }

    /** `GET /api/bot/approvals/:id` — loads a single approval (e.g., when opened from a push tap). */
    suspend fun getApproval(approvalId: String): BotApiResult<BotApprovalRequest> {
        val cleanId = approvalId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        return executeJson(
            method = "GET",
            url = buildUrl("/api/bot/approvals/$safeId"),
            comingSoonAr = "موافقات ومسودات ناجي بوت قريباً على حسابك.",
            comingSoonEn = "Naje Bot approvals & drafts are coming soon.",
        ) { json ->
            val obj = json.optJSONObject("approval") ?: json.optJSONObject("item") ?: json
            parseBotApprovalRequest(obj) ?: error("invalid_approval")
        }
    }

    /**
     * `POST /api/bot/approvals/:id` — submits `{ decision: "approve" | "deny", draft? }`.
     * For editable draft approvals, [editedDraft] carries the user's edited `to`/`subject`/`body`.
     */
    suspend fun decideApproval(
        approvalId: String,
        decision: BotApprovalDecision,
        editedDraft: BotMessageDraft? = null,
    ): BotApiResult<BotApprovalRequest?> {
        val cleanId = approvalId.trim()
        if (cleanId.isEmpty()) {
            return BotApiResult.Error(BotArabicErrors.resolve(code = "invalid_input"), 400)
        }
        val safeId = URLEncoder.encode(cleanId, "UTF-8")
        val body = buildBotApprovalDecisionPayload(decision = decision, editedDraft = editedDraft)
        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/approvals/$safeId"),
            body = body,
            comingSoonAr = "الرد على الموافقات قريباً على حسابك.",
            comingSoonEn = "Responding to approvals is coming soon.",
        ) { json ->
            val obj = json.optJSONObject("approval") ?: json.optJSONObject("item")
            obj?.let { parseBotApprovalRequest(it) }
        }
    }

    // ── Channels, Identity Linking, Smart Notifications & Voice Memos (P09-02/05/06/07) ─
    // Contract aligned with bot-s17 & bot-s18:
    // - Telegram bot tokens are posted strictly over Authorization: Bearer JSON body and never logged.
    // - Missing/unmounted endpoints fail closed to BotApiResult.ComingSoon ("قريباً").

    private suspend fun <T> executeMultipart(
        url: String,
        bodyBuilder: () -> MultipartBody,
        comingSoonAr: String = "ميزة ناجي بوت قريباً على حسابك.",
        comingSoonEn: String = "Naje Bot is coming soon to your account.",
        client: OkHttpClient = http,
        parse: (JSONObject) -> T,
    ): BotApiResult<T> = withContext(Dispatchers.IO) {
        var force = false
        for (attempt in 0..1) {
            ensureActive()
            val tok = authToken(forceRefresh = force)
            if (Backend.auth?.currentUser != null && tok.isNullOrBlank()) {
                return@withContext BotApiResult.Error(BotArabicErrors.resolve(code = "unauthenticated", httpCode = 401), 401)
            }
            val rb = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .post(bodyBuilder())
            tok?.let { rb.header("Authorization", "Bearer $it") }

            val call = client.newCall(rb.build())
            val response = try {
                coroutineScope {
                    val done = AtomicBoolean(false)
                    val watcher = launch {
                        try {
                            awaitCancellation()
                        } finally {
                            if (!done.get()) call.cancel()
                        }
                    }
                    try {
                        call.execute()
                    } finally {
                        done.set(true)
                        watcher.cancel()
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (io: IOException) {
                logDebug("IO MULTIPART $url -> ${io.javaClass.simpleName}")
                val code = if (io is java.net.SocketTimeoutException || io is java.io.InterruptedIOException) "timeout" else "network_error"
                return@withContext BotApiResult.Error(BotArabicErrors.resolve(code = code, rawMessage = io.message), -1)
            }

            response.use { r ->
                val rawBody = r.body?.string().orEmpty()
                if (r.code == 401 && !force && Backend.auth?.currentUser != null && attempt == 0) {
                    force = true
                    return@use
                }
                if (isMissingEndpoint(r.code, rawBody)) {
                    logDebug("ComingSoon HTTP ${r.code} MULTIPART $url")
                    return@withContext BotApiResult.ComingSoon(comingSoonAr, comingSoonEn)
                }
                if (!r.isSuccessful) {
                    val errJson = runCatching { JSONObject(rawBody) }.getOrNull()
                    val errObj = errJson?.optJSONObject("error")
                    val errCode = errObj?.optString("code")?.ifBlank { null }
                        ?: errJson?.optString("code")?.ifBlank { null }
                        ?: errJson?.optString("failureClass")?.ifBlank { null }
                    val errAr = errJson?.optString("errorAr")?.ifBlank { null }
                        ?: errJson?.optString("message_ar")?.ifBlank { null }
                        ?: errObj?.optString("messageAr")?.ifBlank { null }
                    val hintAr = errJson?.optString("nextStepAr")?.ifBlank { null }
                        ?: errJson?.optString("next_step_ar")?.ifBlank { null }
                    val rawMsg = errObj?.optString("message")?.ifBlank { null }
                        ?: errJson?.optString("error")?.ifBlank { null }
                        ?: errJson?.optString("message")?.ifBlank { null }
                    return@withContext BotApiResult.Error(
                        BotArabicErrors.resolve(
                            code = errCode,
                            rawMessage = rawMsg,
                            serverErrorAr = errAr,
                            serverHintAr = hintAr,
                            httpCode = r.code,
                        ),
                        r.code,
                    )
                }

                val json = runCatching {
                    val t = rawBody.trim()
                    if (t.startsWith("{")) JSONObject(t) else JSONObject()
                }.getOrDefault(JSONObject())

                if (isPayloadNotEnabled(json)) {
                    return@withContext BotApiResult.ComingSoon(comingSoonAr, comingSoonEn)
                }

                return@withContext try {
                    BotApiResult.Success(parse(json))
                } catch (e: Exception) {
                    logDebug("Parse error MULTIPART $url: ${e.javaClass.simpleName}")
                    BotApiResult.Error(BotArabicErrors.resolve(code = "unknown", rawMessage = e.message), r.code)
                }
            }
        }
        BotApiResult.Error(BotArabicErrors.resolve(code = "unauthenticated", httpCode = 401), 401)
    }

    /** `GET /api/bot/channels` — lists external channels (Telegram, etc.) and identity link state. */
    suspend fun listChannels(botId: String? = null): BotApiResult<List<BotChannelAccount>> = executeJson(
        method = "GET",
        url = buildUrl("/api/bot/channels", mapOf("botId" to botId?.trim()?.takeIf { it.isNotEmpty() })),
        comingSoonAr = "ربط قنوات ناجي بوت قريباً على حسابك.",
        comingSoonEn = "Naje Bot channel linking is coming soon to your account.",
    ) { json -> parseBotChannelList(json) }

    /**
     * `POST /api/bot/channels/telegram/connect` (fallback `POST /api/bot/channels/telegram`) —
     * submits a user-provided Telegram bot token securely into the vault and returns the linked channel + optional one-time code.
     */
    suspend fun linkTelegramBot(draft: BotTelegramLinkDraft): BotApiResult<BotTelegramLinkResult> {
        val validation = validateTelegramBotToken(draft.botToken)
        if (!validation.valid) {
            return BotApiResult.Error(
                BotArabicError(
                    code = "validation_error",
                    messageAr = validation.errorsAr.firstOrNull() ?: "تأكّد من صحة توكن بوت تيليجرام.",
                    nextStepAr = "انسخ التوكن الكامل من BotFather بدون مسافات إضافية.",
                    messageEn = validation.errorsEn.firstOrNull() ?: "Check the Telegram bot token format.",
                    nextStepEn = "Copy the full token from BotFather with no extra spaces.",
                    retryable = false,
                ),
                400,
            )
        }
        val body = buildTelegramLinkPayload(draft)
        val primary = executeJson(
            method = "POST",
            url = buildUrl("/api/bot/channels/telegram/connect"),
            body = body,
            comingSoonAr = "ربط بوت تيليجرام قريباً على حسابك.",
            comingSoonEn = "Telegram bot linking is coming soon to your account.",
        ) { json -> parseBotTelegramLinkResult(json, fallbackBotId = draft.botId) }
        if (primary !is BotApiResult.ComingSoon) return primary

        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/channels/telegram"),
            body = body,
            comingSoonAr = "ربط بوت تيليجرام قريباً على حسابك.",
            comingSoonEn = "Telegram bot linking is coming soon to your account.",
        ) { json -> parseBotTelegramLinkResult(json, fallbackBotId = draft.botId) }
    }

    /**
     * `POST /api/bot/channels/identity/code` (fallback `POST /api/bot/channels/:channel/link-code`) —
     * generates a short-lived one-time identity verification code (P09-05).
     */
    suspend fun createChannelLinkCode(
        channel: BotChannelKind = BotChannelKind.TELEGRAM,
        botId: String? = null,
    ): BotApiResult<BotIdentityLinkCode> {
        val body = JSONObject().put("channel", channel.wire).apply {
            botId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("botId", it) }
        }
        val primary = executeJson(
            method = "POST",
            url = buildUrl("/api/bot/channels/identity/code"),
            body = body,
            comingSoonAr = "كود ربط الهوية قريباً على حسابك.",
            comingSoonEn = "Identity linking code is coming soon to your account.",
        ) { json -> parseBotIdentityLinkCode(json, fallbackChannel = channel) ?: error("invalid_link_code") }
        if (primary !is BotApiResult.ComingSoon) return primary

        val safeCh = URLEncoder.encode(channel.wire, "UTF-8")
        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/channels/$safeCh/link-code"),
            body = body,
            comingSoonAr = "كود ربط الهوية قريباً على حسابك.",
            comingSoonEn = "Identity linking code is coming soon to your account.",
        ) { json -> parseBotIdentityLinkCode(json, fallbackChannel = channel) ?: error("invalid_link_code") }
    }

    /**
     * `DELETE /api/bot/channels/:channel` (fallback `POST /api/bot/channels/:channel/disconnect`).
     * Strict: 204 or an explicit `disconnected/ok == true`, otherwise [BotApiResult.Error]
     * so the UI keeps showing the channel as linked until the server confirms the disconnect
     * (a phantom disconnect could keep an external channel delivering bot traffic).
     */
    suspend fun disconnectChannel(
        channel: BotChannelKind,
        channelId: String? = null,
        botId: String? = null,
    ): BotApiResult<Boolean> {
        val safeCh = URLEncoder.encode(channel.wire, "UTF-8")
        val query = mapOf(
            "id" to channelId?.trim()?.takeIf { it.isNotEmpty() },
            "botId" to botId?.trim()?.takeIf { it.isNotEmpty() },
        )
        val primary = executeJson(
            method = "DELETE",
            url = buildUrl("/api/bot/channels/$safeCh", query),
            comingSoonAr = "فصل القناة قريباً على حسابك.",
            comingSoonEn = "Disconnecting channels is coming soon.",
        ) { json -> json.requireTrue("disconnected", "ok", what = "channel disconnect") }
        if (primary !is BotApiResult.ComingSoon) return primary

        val body = JSONObject().apply {
            channelId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("id", it) }
            botId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("botId", it) }
        }
        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/channels/$safeCh/disconnect"),
            body = body,
            comingSoonAr = "فصل القناة قريباً على حسابك.",
            comingSoonEn = "Disconnecting channels is coming soon.",
        ) { json -> json.requireTrue("disconnected", "ok", what = "channel disconnect") }
    }

    /** `GET /api/bot/notifications/settings` — fetches server-synced quiet hours & category preferences (P09-06). */
    suspend fun getNotificationSettings(): BotApiResult<BotNotificationSettings> = executeJson(
        method = "GET",
        url = buildUrl("/api/bot/notifications/settings"),
        comingSoonAr = "مزامنة إعدادات الإشعارات الذكية مع السيرفر قريباً.",
        comingSoonEn = "Server sync for smart notification settings is coming soon.",
    ) { json -> parseBotNotificationSettings(json) }

    /** `PUT /api/bot/notifications/settings` (fallback `POST`) — syncs quiet hours & category preferences to server. */
    suspend fun updateNotificationSettings(
        settings: BotNotificationSettings,
    ): BotApiResult<BotNotificationSettings> {
        val body = buildBotNotificationSettingsPayload(settings)
        val primary = executeJson(
            method = "PUT",
            url = buildUrl("/api/bot/notifications/settings"),
            body = body,
            comingSoonAr = "مزامنة إعدادات الإشعارات الذكية مع السيرفر قريباً.",
            comingSoonEn = "Server sync for smart notification settings is coming soon.",
        ) { json -> parseBotNotificationSettings(json, fallback = settings) }
        if (primary !is BotApiResult.ComingSoon) return primary

        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/notifications/settings"),
            body = body,
            comingSoonAr = "مزامنة إعدادات الإشعارات الذكية مع السيرفر قريباً.",
            comingSoonEn = "Server sync for smart notification settings is coming soon.",
        ) { json -> parseBotNotificationSettings(json, fallback = settings) }
    }

    /**
     * `POST /api/bot/voice-memo` (multipart `audio/wav`, fallback JSON base64 `POST /api/bot/channels/voice-memo`) —
     * uploads a recorded voice memo for STT transcription + bot turn + optional spoken reply (P09-07).
     */
    suspend fun uploadVoiceMemo(
        audioBytes: ByteArray,
        durationMs: Long,
        mimeType: String = "audio/wav",
        fileName: String = "voice-memo.wav",
        botId: String? = null,
        language: String = if (Lang.en) "en-US" else "ar-PS",
        wantAudioReply: Boolean = false,
        conversationId: String? = null,
    ): BotApiResult<BotVoiceMemoResult> {
        val validation = validateBotVoiceMemo(audioBytes.size, durationMs)
        if (!validation.valid) {
            return BotApiResult.Error(
                BotArabicError(
                    code = "validation_error",
                    messageAr = validation.errorsAr.firstOrNull() ?: "تعذّر إرسال المذكرة الصوتية.",
                    nextStepAr = "سجّل مذكرة صوتية واضحة بين ثانية واحدة ودقيقتين ثم حاول مجدداً.",
                    messageEn = validation.errorsEn.firstOrNull() ?: "Could not upload the voice memo.",
                    nextStepEn = "Record a clear voice memo between 1 second and 2 minutes and try again.",
                    retryable = false,
                ),
                400,
            )
        }
        val safeMime = mimeType.ifBlank { "audio/wav" }
        val mediaType = safeMime.toMediaType()
        val primary = executeMultipart(
            url = buildUrl("/api/bot/voice-memo"),
            bodyBuilder = {
                MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("audio", fileName, audioBytes.toRequestBody(mediaType))
                    .addFormDataPart("mimeType", safeMime)
                    .addFormDataPart("durationMs", durationMs.coerceAtLeast(0L).toString())
                    .addFormDataPart("language", language)
                    .addFormDataPart("wantAudioReply", wantAudioReply.toString())
                    .apply {
                        botId?.trim()?.takeIf { it.isNotEmpty() }?.let { addFormDataPart("botId", it) }
                        conversationId?.trim()?.takeIf { it.isNotEmpty() }?.let { addFormDataPart("conversationId", it) }
                    }
                    .build()
            },
            comingSoonAr = "المذكرات الصوتية للبوت قريباً على حسابك.",
            comingSoonEn = "Bot voice memos are coming soon to your account.",
        ) { json -> parseBotVoiceMemoResult(json) }
        if (primary !is BotApiResult.ComingSoon) return primary

        val encoded = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
        val jsonBody = JSONObject()
            .put("audioBase64", encoded)
            .put("mimeType", safeMime)
            .put("fileName", fileName)
            .put("durationMs", durationMs.coerceAtLeast(0L))
            .put("language", language)
            .put("wantAudioReply", wantAudioReply)
            .apply {
                botId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("botId", it) }
                conversationId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("conversationId", it) }
            }
        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/channels/voice-memo"),
            body = jsonBody,
            comingSoonAr = "المذكرات الصوتية للبوت قريباً على حسابك.",
            comingSoonEn = "Bot voice memos are coming soon to your account.",
        ) { json -> parseBotVoiceMemoResult(json) }
    }

    // ── Pages & Artifacts API (P10-01, P10-02) ───────────────────────────────

    /**
     * `GET /api/bot/pages` (with automatic fallback to legacy `GET /api/bots/pages`) —
     * lists structured Naje Bot pages owned by the caller.
     */
    suspend fun listPages(botId: String? = null): BotApiResult<List<BotPageDocument>> {
        val primary = executeJson(
            method = "GET",
            url = buildUrl("/api/bot/pages", mapOf("botId" to botId?.trim()?.takeIf { it.isNotEmpty() })),
            comingSoonAr = "صفحات ناجي التفاعلية قريباً على حسابك.",
            comingSoonEn = "Interactive Naje Pages are coming soon to your account.",
        ) { json -> parseBotPageList(json) }
        if (primary !is BotApiResult.ComingSoon) return primary

        return executeJson(
            method = "GET",
            url = buildUrl("/api/bots/pages"),
            comingSoonAr = "صفحات ناجي التفاعلية قريباً على حسابك.",
            comingSoonEn = "Interactive Naje Pages are coming soon to your account.",
        ) { json -> parseBotPageList(json) }
    }

    /** `GET /api/bot/pages/:id` — loads a single structured page document with JSON blocks & share state. */
    suspend fun getPage(pageId: String): BotApiResult<BotPageDocument> {
        val safeId = URLEncoder.encode(pageId.trim(), "UTF-8")
        return executeJson(
            method = "GET",
            url = buildUrl("/api/bot/pages/$safeId"),
            comingSoonAr = "عرض الصفحات المنظّمة قريباً على حسابك.",
            comingSoonEn = "Structured page viewer is coming soon to your account.",
        ) { json -> parseBotPageDocument(json) ?: error("invalid_page_payload") }
    }

    /** `POST /api/bot/pages/:id/share` — generates an unguessable read-only share link for an owned page. */
    suspend fun sharePage(pageId: String): BotApiResult<BotPageShareState> {
        val safeId = URLEncoder.encode(pageId.trim(), "UTF-8")
        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/pages/$safeId/share"),
            body = JSONObject(),
            comingSoonAr = "مشاركة الصفحات برابط قريباً على حسابك.",
            comingSoonEn = "Page link sharing is coming soon to your account.",
        ) { json -> parseBotPageShareState(json).let { st -> if (st.shareUrl != null || st.shareId != null) st.copy(shared = true) else st } }
    }

    /** `DELETE /api/bot/pages/:id/share` (fallback `POST /api/bot/pages/:id/share/revoke`) — revokes a page share link. */
    suspend fun revokePageShare(pageId: String): BotApiResult<BotPageShareState> {
        val safeId = URLEncoder.encode(pageId.trim(), "UTF-8")
        val primary = executeJson(
            method = "DELETE",
            url = buildUrl("/api/bot/pages/$safeId/share"),
            comingSoonAr = "إلغاء رابط مشاركة الصفحة قريباً على حسابك.",
            comingSoonEn = "Revoking page share links is coming soon to your account.",
        ) { json -> parseBotPageShareState(json).copy(shared = false, shareId = null, shareUrl = null) }
        if (primary !is BotApiResult.ComingSoon) return primary

        return executeJson(
            method = "POST",
            url = buildUrl("/api/bot/pages/$safeId/share/revoke"),
            body = JSONObject(),
            comingSoonAr = "إلغاء رابط مشاركة الصفحة قريباً على حسابك.",
            comingSoonEn = "Revoking page share links is coming soon to your account.",
        ) { json -> parseBotPageShareState(json).copy(shared = false, shareId = null, shareUrl = null) }
    }

    /** `PATCH /api/bot/pages/:id` — persists a checklist item toggle on an owned page. */
    suspend fun updatePageChecklistItem(
        pageId: String,
        blockId: String,
        itemId: String,
        checked: Boolean,
    ): BotApiResult<BotPageDocument?> {
        val safeId = URLEncoder.encode(pageId.trim(), "UTF-8")
        val body = JSONObject()
            .put("checklistToggle", JSONObject().put("blockId", blockId).put("itemId", itemId).put("checked", checked))
        return executeJson(
            method = "PATCH",
            url = buildUrl("/api/bot/pages/$safeId"),
            body = body,
            comingSoonAr = "تحديث قائمة التحقق قريباً على حسابك.",
            comingSoonEn = "Checklist sync is coming soon to your account.",
        ) { json -> parseBotPageDocument(json) }
    }

    /** `GET /api/bot/artifacts` — lists sandboxed HTML/chart artifacts owned by the caller. */
    suspend fun listArtifacts(
        botId: String? = null,
        conversationId: String? = null,
    ): BotApiResult<List<BotArtifactDocument>> = executeJson(
        method = "GET",
        url = buildUrl(
            "/api/bot/artifacts",
            mapOf(
                "botId" to botId?.trim()?.takeIf { it.isNotEmpty() },
                "conversationId" to conversationId?.trim()?.takeIf { it.isNotEmpty() },
            ),
        ),
        comingSoonAr = "معاينة الـ Artifacts التفاعلية قريباً على حسابك.",
        comingSoonEn = "Interactive Artifacts are coming soon to your account.",
    ) { json -> parseBotArtifactList(json) }

    /** `GET /api/bot/artifacts/:id` — fetches a single sanitized artifact bundle owned by the caller. */
    suspend fun getArtifact(artifactId: String): BotApiResult<BotArtifactDocument> {
        val safeId = URLEncoder.encode(artifactId.trim(), "UTF-8")
        return executeJson(
            method = "GET",
            url = buildUrl("/api/bot/artifacts/$safeId"),
            comingSoonAr = "معاينة الـ Artifacts التفاعلية قريباً على حسابك.",
            comingSoonEn = "Interactive Artifacts are coming soon to your account.",
        ) { json -> parseBotArtifactDocument(json) ?: error("invalid_artifact_payload") }
    }

    // ── Bot Plans, Usage Meter & Heavy Computer Quota Queue API (P11-01, P11-02, P11-07) ──

    /** `GET /api/bot/usage?range=` — fetches per-day / per-bot / per-feature usage + budget alert state. */
    suspend fun getBotUsage(
        range: String = "7d",
        botId: String? = null,
    ): BotApiResult<BotUsageReport> {
        val cleanRange = range.trim().ifBlank { "7d" }
        val fallbackRange = BotUsageRange.fromWire(cleanRange)
        return executeJson(
            method = "GET",
            url = buildUrl(
                "/api/bot/usage",
                mapOf(
                    "range" to cleanRange,
                    "botId" to botId?.trim()?.takeIf { it.isNotEmpty() },
                ),
            ),
            comingSoonAr = "شاشة استخدام ناجي بوت وتنبيهات الميزانية قريباً على حسابك.",
            comingSoonEn = "Naje Bot usage and budget alerts are coming soon to your account.",
        ) { json -> parseBotUsageReport(json, fallbackRange = fallbackRange) }
    }

    /** `GET /api/bot/plans` (fallback `GET /api/bot/plan`) — fetches server-driven bot plan limits (nothing hardcoded). */
    suspend fun getBotPlans(): BotApiResult<BotPlansSnapshot> {
        val primary = executeJson(
            method = "GET",
            url = buildUrl("/api/bot/plans"),
            comingSoonAr = "جدول حدود ناجي بوت في الباقات قريباً على حسابك.",
            comingSoonEn = "Naje Bot plan limits are coming soon to your account.",
        ) { json -> parseBotPlansSnapshot(json) }
        if (primary !is BotApiResult.ComingSoon) return primary

        return executeJson(
            method = "GET",
            url = buildUrl("/api/bot/plan"),
            comingSoonAr = "جدول حدود ناجي بوت في الباقات قريباً على حسابك.",
            comingSoonEn = "Naje Bot plan limits are coming soon to your account.",
        ) { json -> parseBotPlansSnapshot(json) }
    }

    /**
     * `GET /api/bot/computer/queue` (fallback `GET /api/computer/queue`, then `GET /api/computer/status`) —
     * checks whether the caller's heavy computer is currently queued («بالدور») and its live position.
     */
    suspend fun getComputerQueueStatus(sessionId: String? = null): BotApiResult<BotComputerQueueState> {
        val query = mapOf("sessionId" to sessionId?.trim()?.takeIf { it.isNotEmpty() })
        val acceptQueued: (Int, JSONObject) -> Boolean = { _, json ->
            parseBotComputerQueueState(json)?.isActiveQueue == true
        }
        val primary = executeJson(
            method = "GET",
            url = buildUrl("/api/bot/computer/queue", query),
            comingSoonAr = "حالة طابور الكمبيوتر القوي قريباً على حسابك.",
            comingSoonEn = "Heavy computer queue status is coming soon.",
            acceptErrorJsonWhen = acceptQueued,
        ) { json -> parseBotComputerQueueState(json) ?: BotComputerQueueState(queued = false) }
        if (primary !is BotApiResult.ComingSoon) return primary

        val secondary = executeJson(
            method = "GET",
            url = buildUrl("/api/computer/queue", query),
            comingSoonAr = "حالة طابور الكمبيوتر القوي قريباً على حسابك.",
            comingSoonEn = "Heavy computer queue status is coming soon.",
            acceptErrorJsonWhen = acceptQueued,
        ) { json -> parseBotComputerQueueState(json) ?: BotComputerQueueState(queued = false) }
        if (secondary !is BotApiResult.ComingSoon) return secondary

        return executeJson(
            method = "GET",
            url = buildUrl("/api/computer/status", query),
            comingSoonAr = "حالة طابور الكمبيوتر القوي قريباً على حسابك.",
            comingSoonEn = "Heavy computer queue status is coming soon.",
            acceptErrorJsonWhen = acceptQueued,
        ) { json -> parseBotComputerQueueState(json) ?: BotComputerQueueState(queued = false) }
    }

    /**
     * `DELETE /api/bot/computer/queue` (fallback `POST /api/computer/queue/cancel`) — leaves the waiting queue.
     * Strict: 204 or an explicit `ok/left/cancelled == true`, otherwise [BotApiResult.Error]
     * so the UI keeps the «بالدور» card (and its ticket) instead of dropping a live queue slot.
     */
    suspend fun leaveComputerQueue(ticketId: String? = null): BotApiResult<Boolean> {
        val query = mapOf("ticketId" to ticketId?.trim()?.takeIf { it.isNotEmpty() })
        val primary = executeJson(
            method = "DELETE",
            url = buildUrl("/api/bot/computer/queue", query),
            comingSoonAr = "إلغاء الانتظار في الدور قريباً على حسابك.",
            comingSoonEn = "Leaving the computer queue is coming soon.",
        ) { json -> json.requireTrue("ok", "left", "cancelled", what = "queue leave") }
        if (primary !is BotApiResult.ComingSoon) return primary

        val body = JSONObject().apply {
            ticketId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("ticketId", it) }
        }
        return executeJson(
            method = "POST",
            url = buildUrl("/api/computer/queue/cancel"),
            body = body,
            comingSoonAr = "إلغاء الانتظار في الدور قريباً على حسابك.",
            comingSoonEn = "Leaving the computer queue is coming soon.",
        ) { json -> json.requireTrue("ok", "left", "cancelled", what = "queue leave") }
    }
}
