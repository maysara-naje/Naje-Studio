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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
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
    ) : BotApiResult<Nothing>()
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

    private fun isMissingEndpoint(code: Int, body: String): Boolean {
        if (code in MISSING_CODES) return true
        if (code == 503 && (body.contains("bots_offline", ignoreCase = true) || body.contains("not_enabled", ignoreCase = true) || body.contains("flag_disabled", ignoreCase = true))) {
            return true
        }
        return false
    }

    private suspend fun <T> executeJson(
        method: String,
        url: String,
        body: JSONObject? = null,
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
            when (method.uppercase()) {
                "GET" -> rb.get()
                "POST" -> rb.post((body ?: JSONObject()).toString().toRequestBody(JSON_MEDIA))
                "PUT" -> rb.put((body ?: JSONObject()).toString().toRequestBody(JSON_MEDIA))
                "DELETE" -> rb.delete((body ?: JSONObject()).toString().toRequestBody(JSON_MEDIA))
                else -> rb.method(method.uppercase(), body?.toString()?.toRequestBody(JSON_MEDIA))
            }

            val call = http.newCall(rb.build())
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
                if (isMissingEndpoint(r.code, rawBody)) {
                    logDebug("ComingSoon HTTP ${r.code} $method $url")
                    return@withContext BotApiResult.ComingSoon()
                }
                if (!r.isSuccessful) {
                    val errJson = runCatching { JSONObject(rawBody) }.getOrNull()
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
}
