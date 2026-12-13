package com.qelva.naje

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class ApiError(msg: String, val code: Int = 0, val errorCode: String? = null, val retryAfterSec: Int = 0, val insufficient: Insufficient? = null, val refunded: Boolean = false) : Exception(brand(msg))

/** DEBUG-only: exact URL + status for connection diagnosis (never invent tokens). */
private fun apiLog(msg: String) { if (BuildConfig.DEBUG) android.util.Log.w("NajeApi", msg) }

/**
 * Billing safety: a 502/503/504 from the proxy often means the server already
 * executed the request (points deducted) while the response was lost. Retrying
 * such a request blindly double-charges. Only requests that are provably safe
 * to replay may be retried: idempotent verbs, or a body carrying the client's
 * idempotencyKey (the server dedupes on it).
 */
internal fun Request.isIdempotentRetryable(): Boolean {
    if (method == "GET" || method == "DELETE") return true
    val b = body ?: return false
    return try {
        // Never buffer huge upload bodies just to classify: unknown ⇒ not retryable.
        val len = b.contentLength()
        if (len < 0 || len > 512_000) return false
        val buf = okio.Buffer()
        b.writeTo(buf)
        JSONObject(buf.readUtf8()).has("idempotencyKey")
    } catch (_: Exception) { false }
}

/** Explicit-parens form of the transient-connect classifier (never silently match more than this). */
internal fun isRetryableConnectError(e: java.io.IOException): Boolean =
    (e is java.net.ConnectException || e is java.net.UnknownHostException ||
        (e is java.net.SocketTimeoutException && e.message?.contains("connect", ignoreCase = true) == true))

/** Outcome of a single pollJob fetch failure: fail fast on auth/billing, keep waiting on transient noise. */
internal enum class PollFetchAction { RETHROW, IGNORE_TRANSIENT }
internal fun classifyPollFetchError(e: Throwable): PollFetchAction = when {
    e is kotlinx.coroutines.CancellationException -> PollFetchAction.RETHROW
    e is ApiError && (e.code == 401 || e.code == 402 || e.code == 403) -> PollFetchAction.RETHROW
    else -> PollFetchAction.IGNORE_TRANSIENT
}

/**
 * SSE sniffing for askNaje: only a body whose first non-blank content — or any
 * new line — opens a `data:` frame is SSE. A JSON string merely mentioning
 * "data:" (URL, code sample) must NOT take the SSE path.
 */
internal fun isSsePayload(raw: String): Boolean {
    val t = raw.trimStart().removePrefix("\uFEFF").trimStart()
    return t.startsWith("data:") || t.contains("\ndata:")
}

/** `data:` payloads of an SSE body (trims, drops empties and [DONE]); non-frame lines never reach the parser. */
internal fun askSseDataPayloads(raw: String): List<String> =
    raw.lineSequence().map { it.trim().removePrefix("\uFEFF") }.filter { it.startsWith("data:") }
        .map { it.removePrefix("data:").trim() }.filter { it.isNotEmpty() && it != "[DONE]" }.toList()

/** Owner recorded on a Firestore doc (chats/messages use ownerId, messages also carry userId). */
internal fun docOwnerId(doc: JSONObject): String =
    doc.optString("ownerId").ifBlank { doc.optString("userId") }

/**
 * Client-side ownership gate (defense in depth — Firestore rules stay the real
 * barrier). Blank owner = legacy doc without the field: allowed here so old
 * chats keep working; the server rules still decide.
 */
/**
 * BUG27 (Issue #14): saving a message under a client-chosen docId used to read the doc first and
 * require ownership. On the first send that doc does not exist yet, fsGet throws HTTP 404 and the
 * user message was never created. A 404 now means "new doc": create it (create-only precondition).
 * Docs that already exist still go through the ownership check before they are patched.
 */
internal object MessageSave {
    suspend fun save(
        docId: String?,
        data: JSONObject,
        get: suspend (String) -> JSONObject,
        patch: suspend (String, JSONObject, Boolean) -> Unit,
        create: suspend (JSONObject) -> String,
        owned: (JSONObject) -> JSONObject,
    ): String {
        if (docId.isNullOrBlank()) return create(data)
        val existing = try { get(docId) } catch (e: ApiError) { if (e.code == 404) null else throw e }
        if (existing == null) {
            patch(docId, data, true)
        } else {
            owned(existing)
            patch(docId, data, false)
        }
        return docId
    }
}

internal fun isOwnedBy(doc: JSONObject, uid: String?): Boolean {
    if (uid == null) return true
    val owner = docOwnerId(doc)
    return owner.isBlank() || owner == uid
}

/** Stamps a paid POST body with the per-user-intent idempotency key (keeps an existing one). */
internal fun ensureIdempotencyKey(body: JSONObject): JSONObject {
    if (!body.has("idempotencyKey")) body.put("idempotencyKey", UUID.randomUUID().toString())
    return body
}

/** Same Firebase project + live server the web app uses. */
object Backend {
    // Chat replies must never hang silently: bounded connect/read/write, a per-call cap, and real cancellation (Stop / timeouts abort the socket).
    // readTimeout 75s > server SSE heartbeat (25s) so an idle-but-alive stream survives, a dead one fails within ~75s.
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(75, TimeUnit.SECONDS).writeTimeout(30, TimeUnit.SECONDS)
        // Every request to the Naje API says it comes from the Android app (server gates app-only plan limits on it).
        .addInterceptor { ch -> val r = ch.request(); val api = runCatching { java.net.URI(BuildConfig.API_BASE).host }.getOrNull()
            ch.proceed(if (api == null || r.url.host == api) r.newBuilder().header("X-Naje-Client", "android").header("X-Naje-Client-Version", BuildConfig.VERSION_CODE.toString()).build() else r) }
        // No silent OkHttp replays: POST bodies here are billed (double-charge on retry). All retries are explicit below.
        .retryOnConnectionFailure(false).build()
    // Streams carry their own total bound via call.timeout(capS), so no per-read cap: a healthy stream with
    // heartbeats must survive past any single idle window; a dead one is caught by the app-level frame watchdog in sse().
    private val httpSse by lazy { http.newBuilder().readTimeout(0, TimeUnit.SECONDS).build() }
    const val CALL_CAP_S = 300L; const val SSE_CAP_S = 300L
    /** Idle gap with zero stream bytes before sse() treats the socket as half-open (server heartbeats every ~25s). */
    const val SSE_IDLE_TIMEOUT_S = 120L
    /** Consecutive transient pollJob fetch failures before giving up with a network error instead of waiting the full window. */
    const val POLL_MAX_NET_ERRORS = 5
    /**
     * Bound for the job's late stage (`finalizing` / progress >= 95): the server writes
     * `completed` seconds after the upload, so a late stage older than this means the
     * background pipeline died after uploading — resolve from the durable result
     * message instead of sitting at 95% until maxMs.
     */
    const val POLL_LATE_STAGE_CAP_MS = 240_000L
    /** Executes a blocking OkHttp call so coroutine cancellation (Stop, withTimeout) cancels the socket. Retries once on transient connect errors, and once on 502-504 only for idempotent requests (GET/DELETE/body with idempotencyKey). */
    private suspend fun <T> exec(req: Request, capS: Long, stream: Boolean = false, block: suspend (okhttp3.Response) -> T): T = withContext(Dispatchers.IO) {
        var attempt = 0
        while (true) {
            val call = (if (stream) httpSse else http).newCall(req); call.timeout().timeout(capS, TimeUnit.SECONDS)
            // Cancel the socket only when the caller is cancelled (Stop / timeout). Finishing execute() normally must NOT cancel the call:
            // execute() returns at the headers, the body (SSE stream) is read afterwards — cancelling here reset the HTTP/2 stream (CANCEL) mid-reply.
            val r = try { kotlinx.coroutines.coroutineScope { val handedOff = java.util.concurrent.atomic.AtomicBoolean(false)
                    val w = launch { try { kotlinx.coroutines.awaitCancellation() } finally { if (!handedOff.get()) call.cancel() } }
                    try { call.execute() } finally { handedOff.set(true); w.cancel() } } }
                catch (e: java.io.IOException) { ensureActive()
                    if (attempt++ == 0 && isRetryableConnectError(e)) { kotlinx.coroutines.delay(1200); continue }
                    apiLog("IO ${req.method} ${req.url} → ${e.javaClass.simpleName}: ${e.message}"); throw ApiError(if (e is java.net.SocketTimeoutException || e is java.io.InterruptedIOException) tr(R.string.ct_net_timeout) else tr(R.string.ct_net_error), -1) }
            // 502/503/504 often means the server already ran the (billed) request and only the reply was lost:
            // replay solely when the request is idempotent, so one tap can never deduct twice.
            if (r.code in 502..504 && attempt++ == 0 && req.isIdempotentRetryable()) { r.close(); kotlinx.coroutines.delay(1500); continue }
            return@withContext kotlinx.coroutines.coroutineScope { val readDone = java.util.concurrent.atomic.AtomicBoolean(false)
                val w = launch { try { kotlinx.coroutines.awaitCancellation() } finally { if (!readDone.get()) call.cancel() } }
                try { r.use { block(it) }.also { readDone.set(true) } } catch (e: java.io.IOException) { ensureActive(); apiLog("IO-read ${req.method} ${req.url} → ${e.javaClass.simpleName}: ${e.message}"); throw ApiError(if (e is java.io.InterruptedIOException) tr(R.string.ct_net_timeout) else tr(R.string.ct_net_error), -1) } finally { w.cancel() } }
        }
        error("unreachable")
    }
    const val PROJECT = "gen-lang-client-0549025293"
    const val DB = "ai-studio-5cc65c6b-3f0a-4cc6-9e69-168419d8912f"
    var auth: FirebaseAuth? = null
    val uid get() = auth?.currentUser?.uid

    fun init(ctx: Context) {
        runCatching {
            val opts = FirebaseOptions.Builder().setApiKey(BuildConfig.FIREBASE_API_KEY)
                .setApplicationId("1:32227028098:web:a3a12f92b98a99336a989b").setProjectId(PROJECT)
                .setStorageBucket("$PROJECT.firebasestorage.app").setGcmSenderId("32227028098").build()
            val app = if (FirebaseApp.getApps(ctx).isEmpty()) FirebaseApp.initializeApp(ctx, opts) else FirebaseApp.getInstance()
            auth = FirebaseAuth.getInstance(app)
        }
    }

    /** Credential Manager Google sign-in → Firebase GoogleAuthProvider (same Firebase project as the web). serverClientId = web OAuth client from google-services.json. */
    suspend fun googleSignIn(ctx: Context) {
        val cm = androidx.credentials.CredentialManager.create(ctx)
        val webId = ctx.getString(R.string.default_web_client_id)
        if (BuildConfig.DEBUG) android.util.Log.i("NajeAuth", "google: start pkg=${ctx.packageName}")
        suspend fun ask(opt: androidx.credentials.CredentialOption, tag: String): androidx.credentials.GetCredentialResponse =
            try { withTimeout(120_000) { cm.getCredential(ctx, androidx.credentials.GetCredentialRequest.Builder().addCredentialOption(opt).build()) } }
            catch (e: androidx.credentials.exceptions.GetCredentialException) { android.util.Log.e("NajeAuth", "google[$tag] ${e.javaClass.simpleName} type=${e.type}", e); throw e }
        // 1) Bottom-sheet Google ID over all accounts. 2) Sign in with Google button flow. 3) Legacy GoogleSignInClient intent (no Credential Manager) — works on devices where Credential Manager returns NoCredential.
        var firstErr: Throwable? = null
        var idToken: String? = null
        for ((tag, opt) in listOf<Pair<String, androidx.credentials.CredentialOption>>(
            "gid" to com.google.android.libraries.identity.googleid.GetGoogleIdOption.Builder().setServerClientId(webId).setFilterByAuthorizedAccounts(false).setAutoSelectEnabled(false).build(),
            "siwg" to com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption.Builder(webId).build())) {
            val r = try { ask(opt, tag) } catch (e: androidx.credentials.exceptions.GetCredentialException) {
                if (e is androidx.credentials.exceptions.GetCredentialCancellationException && e.message.orEmpty().contains("by the user", true)) throw e
                if (firstErr == null) firstErr = e; null } catch (e: kotlinx.coroutines.TimeoutCancellationException) { if (firstErr == null) firstErr = e; null }
            val c = r?.credential ?: continue
            if (BuildConfig.DEBUG) android.util.Log.i("NajeAuth", "google[$tag]: got credential ${c.javaClass.simpleName} type=${c.type}")
            if (c is androidx.credentials.CustomCredential && c.type == com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                idToken = try { com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.createFrom(c.data).idToken } catch (e: Exception) { android.util.Log.e("NajeAuth", "google: token parse", e); null }
                if (idToken != null) break
            }
        }
        if (idToken == null) idToken = try { legacyGoogleIdToken(ctx, webId) } catch (e: Exception) {
            android.util.Log.e("NajeAuth", "google[legacy] ${e.javaClass.simpleName}", e); throw GoogleSignInError(e, firstErr) }
        try { withTimeout(20_000) { auth!!.signInWithCredential(com.google.firebase.auth.GoogleAuthProvider.getCredential(idToken, null)).await() } }
        catch (e: Exception) { android.util.Log.e("NajeAuth", "google: firebase signInWithCredential ${e.javaClass.simpleName}", e); throw GoogleSignInError(e, null) }
        if (BuildConfig.DEBUG) android.util.Log.i("NajeAuth", "google: signed in ok")
    }
    /** Legacy Google Sign-In (play-services-auth) fallback: account chooser intent → ID token for the web client. */
    @Suppress("DEPRECATION")
    private suspend fun legacyGoogleIdToken(ctx: Context, webId: String): String {
        val act = generateSequence(ctx) { (it as? android.content.ContextWrapper)?.baseContext }.filterIsInstance<androidx.activity.ComponentActivity>().firstOrNull()
            ?: throw IllegalStateException("no activity")
        val gso = com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webId).requestEmail().build()
        val client = com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(act, gso)
        runCatching { client.signOut().await() }
        // Bounded wait: a killed activity / undelivered result must fail the sign-in, never hang it; the launcher is
        // always unregistered (timeout cancels the coroutine → invokeOnCancellation; a throwing launch unregisters inline).
        val data = withTimeout(120_000) {
            withContext(Dispatchers.Main) { kotlinx.coroutines.suspendCancellableCoroutine<android.content.Intent?> { cont ->
                var l: androidx.activity.result.ActivityResultLauncher<android.content.Intent>? = null
                l = act.activityResultRegistry.register("naje_legacy_gsi_" + System.nanoTime(), androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
                    l?.unregister(); if (cont.isActive) cont.resumeWith(Result.success(r.data)) }
                cont.invokeOnCancellation { l?.unregister() }
                try { l.launch(client.signInIntent) }
                catch (e: Exception) { runCatching { l?.unregister() }; if (cont.isActive) cont.resumeWithException(e) }
            } }
        }
        val acct = com.google.android.gms.auth.api.signin.GoogleSignIn.getSignedInAccountFromIntent(data).await()
        return acct.idToken ?: throw IllegalStateException("no idToken")
    }
    /** Google sign-in failure carrying the real exception so the UI can show it in Arabic instead of swallowing it. */
    class GoogleSignInError(val real: Throwable, val first: Throwable?) : Exception(real.message, real) {
        /** User-facing line only: never leaks exception class names or raw vendor/SDK messages. */
        fun arabic(): String {
            return when (real) {
                is androidx.credentials.exceptions.NoCredentialException -> "ما لقينا حساب جوجل على الجهاز. ضيف حساب جوجل من الإعدادات وجرّب مرة ثانية."
                is androidx.credentials.exceptions.GetCredentialCancellationException -> "جوجل سكّر نافذة الدخول قبل ما يكمّل."
                is kotlinx.coroutines.TimeoutCancellationException -> "انتهت مهلة الدخول بجوجل. تأكد من الإنترنت وجرّب مرة ثانية."
                is com.google.android.gms.common.api.ApiException -> when (real.statusCode) {
                    12501 -> "سكّرت نافذة اختيار الحساب قبل ما تختار."
                    10 -> "إعدادات جوجل للتطبيق ناقصة (بصمة التوقيع). بلّغنا وبنحلها."
                    7 -> "ما في إنترنت. تأكد من الاتصال وجرّب مرة ثانية."
                    else -> "صار خطأ بالدخول بجوجل (رمز ${real.statusCode})." }
                else -> "صار خطأ بالدخول بجوجل."
            }
        }
        /** Technical detail for logs / a debug "details" affordance — never shown to users in release builds. */
        fun debugDetails(): String = "(${real.javaClass.simpleName}: ${real.message.orEmpty().take(160)})"
    }
    private suspend fun <T> timed(block: suspend () -> T): T = try { withTimeout(20_000) { block() } }
        catch (e: kotlinx.coroutines.TimeoutCancellationException) { android.util.Log.e("NajeAuth", "auth timeout", e); throw Exception("network timeout") }
    suspend fun signIn(e: String, p: String) { timed { auth!!.signInWithEmailAndPassword(e, p).await() } }
    suspend fun signUp(e: String, p: String) { timed { auth!!.createUserWithEmailAndPassword(e, p).await() } }
    suspend fun reset(e: String) { timed { auth!!.sendPasswordResetEmail(e).await() } }
    /** Last good Firebase ID token with its own expiry (decoded from the JWT), so a slow refresh never blocks a send while the old token is still valid. */
    private class Tok(val uid: String, val value: String, val expMs: Long)
    @Volatile private var cachedTok: Tok? = null
    private fun jwtExpMs(t: String): Long = runCatching {
        val p = t.split('.')[1]; val j = JSONObject(String(android.util.Base64.decode(p, android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP)))
        j.getLong("exp") * 1000 }.getOrDefault(System.currentTimeMillis() + 5 * 60_000)
    /** Firebase ID token (null when signed out). force=true refreshes after a 401.
     *  Never blames the session for a slow or failed network: 2 attempts (20s, 30s) with a pause between, then the cached token if it has not expired yet,
     *  else a connection error. Only a truly invalid account (disabled / deleted / revoked) becomes «session expired». */
    private suspend fun token(force: Boolean = false): String? {
        val u = auth?.currentUser ?: return null
        val now = System.currentTimeMillis()
        val c = cachedTok?.takeIf { it.uid == u.uid }
        if (!force && c != null && c.expMs - now > 120_000) return c.value
        for (attempt in 0..1) {
            try {
                val t = kotlinx.coroutines.withTimeout(if (attempt == 0) 20_000L else 30_000L) { u.getIdToken(force).await()?.token }
                if (!t.isNullOrBlank()) { cachedTok = Tok(u.uid, t, jwtExpMs(t)); return t }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) { apiLog("token timeout attempt=$attempt force=$force")
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (e: com.google.firebase.auth.FirebaseAuthInvalidUserException) { cachedTok = null; throw ApiError(tr(R.string.s_b0f5ce91), 401)
            } catch (e: com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) { cachedTok = null; throw ApiError(tr(R.string.s_b0f5ce91), 401)
            } catch (e: Exception) { apiLog("token ${e.javaClass.simpleName}: ${e.message}") }
            if (attempt == 0) kotlinx.coroutines.delay(800)
        }
        // Refresh failed (network). A still-valid cached token keeps the chat working; after a forced refresh it is known-bad, so don't reuse it.
        if (!force && c != null && c.expMs > System.currentTimeMillis() + 5_000) return c.value
        throw ApiError(tr(R.string.ct_net_error), -1)
    }

    private val warmScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    @Volatile private var lastWarm = 0L
    /** Cold-start killer: a cheap public GET /api/capabilities wakes the Cloud Run instance (and a fresh ID token is prefetched) before the first message.
     *  Throttled to once per [minGapMs] (the instance idles out after ~15 min). Failures are silent; this never blocks the UI. */
    fun warm(minGapMs: Long = 4 * 60_000L) {
        val now = System.currentTimeMillis(); if (now - lastWarm < minGapMs) return; lastWarm = now
        warmScope.launch {
            runCatching { token() }
            runCatching {
                val r = http.newBuilder().callTimeout(12, TimeUnit.SECONDS).build().newCall(Request.Builder().url(BuildConfig.API_BASE + "/api/capabilities").build()).execute()
                apiLog("warm → ${r.code}"); r.close() }.onFailure { lastWarm = 0L }
        }
    }

    suspend fun idToken(): String? = runCatching { token(force = false) }.getOrNull()

    private suspend fun raw(url: String, body: JSONObject?, method: String? = null): String = withContext(Dispatchers.IO) {
        var force = false
        // One per-user-intent idempotency key for billed POSTs, shared by the 401-refresh re-send below
        // (same key on retry, fresh key per call). Firestore REST payloads must never be touched.
        val sameHost = url.startsWith(BuildConfig.API_BASE)
        val stamped = if (sameHost && body != null && (method == null || method == "POST")) ensureIdempotencyKey(body) else body
        // /api/generate composes long stages with no idle heartbeat: give it the stream client (no per-read
        // cap, total bound CALL_CAP_S) instead of the 75s idle read that killed healthy replies.
        val useStream = url.startsWith(BuildConfig.API_BASE + "/api/generate")
        while (true) {
            val b = Request.Builder().url(url)
            val tok = token(force = force)
            if (auth?.currentUser != null && tok.isNullOrBlank()) throw ApiError(tr(R.string.s_b0f5ce91), 401)
            tok?.let { b.header("Authorization", "Bearer $it") }
            when {
                stamped != null -> b.method(method ?: "POST", stamped.toString().toRequestBody("application/json".toMediaType()))
                method != null -> b.method(method, null)
            }
            val result = exec(b.build(), CALL_CAP_S, stream = useStream) { r ->
                val t = brand(r.body?.string().orEmpty())
                if (!r.isSuccessful) {
                    apiLog("HTTP ${r.code} ${url} body=${t.take(180)}")
                    if (r.code == 401 && !force && auth?.currentUser != null) {
                        r.close()
                        return@exec null
                    }
                    val m = runCatching {
                        val e = JSONObject(t).opt("error")
                        when (e) {
                            is String -> e.takeIf { it.isNotBlank() }
                            is JSONObject -> e.optString("message").ifBlank { e.optString("code") }.takeIf { it.isNotBlank() }
                            else -> null
                        }
                    }.getOrNull()
                    val ins = if (r.code == 402 || r.code == 400) Insufficient.parse(t)?.also { PayGate.reason = it; if (t.contains("\"balance_points\"")) LiveBalance.set(it.balance) } else null
                    throw ApiError(ins?.message ?: m ?: when (r.code) { 401, 403 -> tr(R.string.s_b0f5ce91); 402 -> tr(R.string.s_65c0c18e); 429 -> tr(R.string.s_6fe6139f)
                        in 500..599 -> tr(R.string.s_c40ee655); else -> tr(R.string.s_a6cc0bd9, r.code) }, r.code, ins?.let { Insufficient.CODE }, insufficient = ins)
                }
                // GC-053: capture X-Naje-Points HTTP header emitted by /v1/* routes; refresh LiveBalance if body omits balance.
                val hdrPts = captureV1PointsHeader(r)
                if (hdrPts != null && hdrPts > 0.0) {
                    val synced = t.trim().takeIf { it.startsWith("{") }?.let { rawJson ->
                        runCatching { syncBalanceFrom(JSONObject(rawJson)) }.getOrDefault(false)
                    } ?: false
                    if (!synced) warmScope.launch { LiveBalance.refresh() }
                }
                t
            }
            if (result != null) return@withContext result
            force = true
        }
        @Suppress("UNREACHABLE_CODE") error("unreachable")
    }
    suspend fun get(path: String) = if (path == "/api/pricing/current") GenPricing.fetchCachedJson() else raw(BuildConfig.API_BASE + path, null).also { body ->
        if (path.startsWith("/api/bots/") && path.endsWith("/tasks")) trackBotTasksBalance(path, body)
        else if (path == "/api/user/balance" || path == "/api/points/wallet") syncBalanceFromRaw(body, allowTopBalance = true)
    }
    internal suspend fun getRaw(path: String) = raw(BuildConfig.API_BASE + path, null)
    suspend fun del(path: String) = raw(BuildConfig.API_BASE + path, JSONObject(), "DELETE").also { syncBalanceFromRaw(it) }
    suspend fun put(path: String, body: JSONObject) = raw(BuildConfig.API_BASE + path, body, "PUT").also { syncBalanceFromRaw(it) }
    /** Live voice socket (§J): wss on the API host, Firebase ID token + X-Naje-Client via the shared interceptor; no read timeout.
     *  GC-043: on `/api/live` `"ending"`, capture final settled `seconds`/`points` via a synthetic `"meter"` frame before `stop()`, and launch `LiveBalance.refresh()` to reflect any refunded reservation. */
    suspend fun socket(path: String, l: okhttp3.WebSocketListener): okhttp3.WebSocket {
        val b = Request.Builder().url(BuildConfig.API_BASE.replaceFirst("http", "ws") + path); runCatching { token() }.getOrNull()?.let { b.header("Authorization", "Bearer $it") }
        val listener = if (path == "/api/live" || path.startsWith("/api/live?")) object : okhttp3.WebSocketListener() {
            override fun onOpen(webSocket: okhttp3.WebSocket, response: okhttp3.Response) = l.onOpen(webSocket, response)
            override fun onMessage(webSocket: okhttp3.WebSocket, text: String) {
                val j = runCatching { JSONObject(text) }.getOrNull()
                if (j?.optString("type") == "ending") {
                    val hasSec = j.has("seconds") && !j.isNull("seconds")
                    val hasPts = j.has("points") && !j.isNull("points") && !j.optDouble("points").isNaN()
                    if (hasSec || hasPts) {
                        val meter = JSONObject().put("type", "meter")
                        if (hasSec) meter.put("seconds", j.optInt("seconds"))
                        if (hasPts) meter.put("points", j.optDouble("points"))
                        l.onMessage(webSocket, meter.toString())
                    }
                    warmScope.launch { LiveBalance.refresh() }
                }
                l.onMessage(webSocket, text)
            }
            override fun onMessage(webSocket: okhttp3.WebSocket, bytes: okio.ByteString) = l.onMessage(webSocket, bytes)
            override fun onClosing(webSocket: okhttp3.WebSocket, code: Int, reason: String) = l.onClosing(webSocket, code, reason)
            override fun onClosed(webSocket: okhttp3.WebSocket, code: Int, reason: String) = l.onClosed(webSocket, code, reason)
            override fun onFailure(webSocket: okhttp3.WebSocket, t: Throwable, response: okhttp3.Response?) = l.onFailure(webSocket, t, response)
        } else l
        return http.newBuilder().readTimeout(0, TimeUnit.SECONDS).pingInterval(20, TimeUnit.SECONDS).build().newWebSocket(b.build(), listener) }
    /**
     * Streaming Speech-to-Text WebSocket (nov27-6s: WS /api/stt/stream).
     * Authenticates strictly via `Authorization: Bearer <Firebase ID token>` header (never in URL query string),
     * syncs LiveBalance from server `closed.newBalance`, and scrubs any vendor strings from error messages.
     */
    suspend fun sttSocket(l: okhttp3.WebSocketListener): okhttp3.WebSocket {
        val tok = token(force = false)
        if (auth?.currentUser != null && tok.isNullOrBlank()) throw ApiError(tr(R.string.s_b0f5ce91), 401)
        val url = BuildConfig.API_BASE.trimEnd('/').replaceFirst("http", "ws") + "/api/stt/stream"
        val b = Request.Builder().url(url)
        tok?.let { b.header("Authorization", "Bearer $it") }
        val wrapped = object : okhttp3.WebSocketListener() {
            override fun onOpen(webSocket: okhttp3.WebSocket, response: okhttp3.Response) = l.onOpen(webSocket, response)
            override fun onMessage(webSocket: okhttp3.WebSocket, text: String) {
                runCatching {
                    val j = JSONObject(text)
                    val type = j.optString("type")
                    if (type == "closed" && j.has("newBalance") && !j.isNull("newBalance")) {
                        j.optDouble("newBalance").takeIf { !it.isNaN() }?.let { LiveBalance.set(it) }
                    } else if (type == "error" && j.optString("code") == "insufficient_balance") {
                        Insufficient.parse(j)?.let { PayGate.reason = it }
                    }
                }
                l.onMessage(webSocket, text)
            }
            override fun onMessage(webSocket: okhttp3.WebSocket, bytes: okio.ByteString) = l.onMessage(webSocket, bytes)
            override fun onClosing(webSocket: okhttp3.WebSocket, code: Int, reason: String) = l.onClosing(webSocket, code, reason)
            override fun onClosed(webSocket: okhttp3.WebSocket, code: Int, reason: String) = l.onClosed(webSocket, code, reason)
            override fun onFailure(webSocket: okhttp3.WebSocket, t: Throwable, response: okhttp3.Response?) = l.onFailure(webSocket, t, response)
        }
        return http.newBuilder().readTimeout(0, TimeUnit.SECONDS).pingInterval(20, TimeUnit.SECONDS).build().newWebSocket(b.build(), wrapped)
    }
    /** Opens a WebSocket to a full `ws://`/`wss://` URL or relative API path with Firebase auth header. */
    suspend fun socketUrl(wsUrl: String, l: okhttp3.WebSocketListener): okhttp3.WebSocket {
        val trimmed = wsUrl.trim()
        val resolved = when {
            trimmed.startsWith("wss://", true) || trimmed.startsWith("ws://", true) -> trimmed
            else -> BuildConfig.API_BASE.trimEnd('/').replaceFirst("http", "ws") + (if (trimmed.startsWith("/")) trimmed else "/$trimmed")
        }
        val b = Request.Builder().url(resolved)
        runCatching { token() }.getOrNull()?.let { b.header("Authorization", "Bearer $it") }
        return http.newBuilder().readTimeout(0, TimeUnit.SECONDS).pingInterval(20, TimeUnit.SECONDS).build().newWebSocket(b.build(), l)
    }
    /** Server feature flags (GET /api/capabilities → {live, learn, build, askForms}); null when the route does not exist yet. */
    suspend fun capabilities(): JSONObject? = runCatching { JSONObject(get("/api/capabilities")) }.getOrNull()

    /** NAJE API v1 (metered). Firebase ID token is accepted as a session bearer. */
    suspend fun v1Get(path: String) = JSONObject(get("/v1$path").ifBlank { "{}" }).also {
        syncBalanceFrom(it, allowTopBalance = path == "/me" || path.startsWith("/usage"))
    }
    suspend fun v1(path: String, body: JSONObject = JSONObject()) = call("/v1$path", body)
    /** Brand kits (15a1). Callers treat 404 as “feature off” and hide the control. */
    suspend fun v1Patch(path: String, body: JSONObject) = send("/v1$path", body, "PATCH")
    suspend fun v1Delete(path: String) = JSONObject(raw(BuildConfig.API_BASE + "/v1$path", null, "DELETE").ifBlank { "{}" })
    /** GC-013: public exact-cost price card (GET /v1/pricing → pricing.ts publicPriceCard). Falls back to the legacy /api/pricing/current shape. */
    suspend fun pricingCard(): JSONObject = runCatching { v1Get("/pricing").takeIf { it.length() > 0 } }.getOrNull()
        ?: JSONObject(getRaw("/api/pricing/current")).put("legacy", true)

    suspend fun learnNotebooks(): List<JSONObject> {
        val j = v1Get("/learn/notebooks")
        val a = j.optJSONArray("notebooks") ?: j.optJSONArray("items") ?: j.optJSONArray("data")
        return if (a != null) (0 until a.length()).map { a.getJSONObject(it) } else emptyList()
    }
    suspend fun learnNotebook(nid: String) = v1Get("/learn/notebooks/$nid")
    suspend fun learnCreate(title: String) = v1("/learn/notebooks", JSONObject().put("title", title))
    suspend fun learnAddSource(nid: String, body: JSONObject) = v1("/learn/notebooks/$nid/sources", body)
    suspend fun learnDeleteSource(nid: String, sid: String) = raw(BuildConfig.API_BASE + "/v1/learn/notebooks/$nid/sources/$sid", null, "DELETE")
    suspend fun learnAsk(nid: String, question: String, sourcesOnly: Boolean = true, history: JSONArray = JSONArray()) =
        v1("/learn/notebooks/$nid/ask", JSONObject().put("question", question).put("sources_only", sourcesOnly).put("depth", if (sourcesOnly) "core" else "deep").apply {
            if (history.length() > 0) put("history", history)
        })
    suspend fun learnFlashcards(nid: String, count: Int = 8) =
        v1("/learn/notebooks/$nid/flashcards", JSONObject().put("count", count).put("lang", if (Lang.en) "en" else "ar"))
    suspend fun learnQuiz(nid: String, count: Int = 5) =
        v1("/learn/notebooks/$nid/quiz", JSONObject().put("count", count).put("difficulty", "medium"))
    suspend fun learnBriefing(nid: String) = learnTool(nid, "briefing")
    /** Web `/naje-learn` tools: briefing|flashcards|quiz|guide|mindmap|timeline|faq|report|audio-overview */
    suspend fun learnTool(nid: String, kind: String, extra: JSONObject = JSONObject()) =
        v1("/learn/notebooks/$nid/$kind", extra)

    /** CV ask-form: server returns fields to fill; apply merges answers into CV JSON. GC-046: syncs LiveBalance (via call()) and opens PayGate with InsufficientNote on 402. */
    suspend fun cvAskForm(cv: JSONObject, targetRole: String = "") = try {
        v1("/cv/ask-form", JSONObject().put("cv", cv).put("target_role", targetRole))
    } catch (e: ApiError) {
        if (e.code == 402 || e.insufficient != null) { e.insufficient?.let { PayGate.reason = it }; PayGate.show = true }
        throw e
    }
    suspend fun cvAskFormApply(cv: JSONObject, answers: JSONObject) = try {
        v1("/cv/ask-form/apply", JSONObject().put("cv", cv).put("answers", answers))
    } catch (e: ApiError) {
        if (e.code == 402 || e.insufficient != null) { e.insufficient?.let { PayGate.reason = it }; PayGate.show = true }
        throw e
    }
    /** GET a binary (zip) with the session token into [out]. Retries once after a 401 refresh. A missing body is a failure, not an empty file. */
    suspend fun downloadGet(path: String, out: java.io.File) = download(path, null, out)
    suspend fun downloadTo(path: String, body: JSONObject, out: java.io.File) = download(path, body, out)
    private suspend fun download(path: String, body: JSONObject?, out: java.io.File): java.io.File {
        var force = false
        while (true) {
            val b = Request.Builder().url(BuildConfig.API_BASE + path)
            val tok = token(force = force)
            if (auth?.currentUser != null && tok.isNullOrBlank()) throw ApiError(tr(R.string.s_b0f5ce91), 401)
            tok?.let { b.header("Authorization", "Bearer $it") }
            if (body != null) b.post(body.toString().toRequestBody("application/json".toMediaType()))
            val retry = exec(b.build(), CALL_CAP_S) { r ->
                if (r.code == 401 && !force && auth?.currentUser != null) true
                else if (!r.isSuccessful) throw ApiError(tr(R.string.dv_export_fail), r.code)
                else {
                    val stream = r.body?.byteStream() ?: throw ApiError(tr(R.string.dv_export_fail), r.code)
                    out.outputStream().use { stream.copyTo(it) }
                    captureV1PointsHeader(r)?.takeIf { it > 0.0 }?.let { warmScope.launch { LiveBalance.refresh() } }
                    false
                }
            }
            if (!retry) return out
            force = true
        }
    }
    /** Authenticated GET of an absolute http(s) media url (viewer attachments). The bearer token is
     * attached only when the url host matches the API host, so session tokens never leak to third-party
     * hosts. Retries once after a 401 refresh. A missing body is a failure, not an empty array. */
    suspend fun getBytes(url: String): ByteArray {
        var force = false
        while (true) {
            val reqHost = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull()
            val apiHost = runCatching { java.net.URI(BuildConfig.API_BASE).host?.lowercase() }.getOrNull()
            val b = Request.Builder().url(url)
            val tok = token(force = force)
            if (auth?.currentUser != null && tok.isNullOrBlank()) throw ApiError(tr(R.string.s_b0f5ce91), 401)
            if (!tok.isNullOrBlank() && (apiHost == null || reqHost == apiHost)) b.header("Authorization", "Bearer $tok")
            val bytes = exec(b.build(), CALL_CAP_S) { r ->
                if (r.code == 401 && !force && auth?.currentUser != null) null
                else if (!r.isSuccessful) throw ApiError(tr(R.string.dv_export_fail), r.code)
                else r.body?.bytes() ?: throw ApiError(tr(R.string.dv_export_fail), r.code)
            }
            if (bytes != null) return bytes
            force = true
        }
    }
    /** GC-045: Last Lite token cost (points) returned by `/v1/converse/turn` or `/v1/live/correct`. */
    @Volatile var lastConverseCostPoints: Double? = null
        private set
    /** GC-053: Last points value reported via v1 `X-Naje-Points` header or `naje_usage.points`. */
    @Volatile var lastV1Points: Double? = null
        private set
    private fun captureV1PointsHeader(r: okhttp3.Response): Double? =
        r.header("X-Naje-Points")?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() }?.also { lastV1Points = it }

    /** Syncs LiveBalance from any server JSON response (`newBalance`, `usage.balance`, `usage.newBalance`, `usage.cost.balance`, `naje_usage.balance`, `mediaAccess.balanceAfter`, `uiBillingReceipt.newBalance`, `wallet.balance`). */
    private fun syncBalanceFrom(res: JSONObject, allowTopBalance: Boolean = false): Boolean {
        fun num(o: JSONObject?, k: String): Double? =
            if (o != null && o.has(k) && !o.isNull(k)) o.optDouble(k).takeIf { !it.isNaN() } else null
        num(res.optJSONObject("naje_usage"), "points")?.let { lastV1Points = it }
        val nb = num(res, "newBalance")
            ?: (if (allowTopBalance) num(res, "balance") else null)
            ?: num(res.optJSONObject("usage"), "newBalance")
            ?: num(res.optJSONObject("usage"), "balance")
            ?: num(res.optJSONObject("usage")?.optJSONObject("cost"), "balance")
            ?: num(res.optJSONObject("naje_usage"), "balance")
            ?: num(res.optJSONObject("naje_usage"), "newBalance")
            ?: num(res.optJSONObject("mediaAccess"), "balanceAfter")
            ?: num(res.optJSONObject("uiBillingReceipt"), "newBalance")
            ?: num(res.optJSONObject("wallet"), "balance")
        if (nb != null) { LiveBalance.set(nb); return true }
        return false
    }
    private fun syncBalanceFromRaw(rawJson: String, allowTopBalance: Boolean = false) {
        val t = rawJson.trim()
        if (t.startsWith("{")) runCatching { syncBalanceFrom(JSONObject(t), allowTopBalance = allowTopBalance) }
    }

    /** GC-049: Tracks `/api/bots/{id}/tasks` polling state so LiveBalance refreshes whenever a bot task steps or transitions to completed/failed/cancelled. */
    private val botTasksSeeded = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val botTaskStates = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Int>>()
    private val botTerminalStatuses = setOf("completed", "failed", "cancelled")
    private fun trackBotTasksBalance(path: String, rawJson: String) {
        val botId = path.removePrefix("/api/bots/").removeSuffix("/tasks")
        if (botId.isEmpty() || '/' in botId) return
        val tasks = runCatching { JSONObject(rawJson).optJSONArray("tasks") }.getOrNull() ?: return
        val seeded = !botTasksSeeded.add(botId)
        var shouldRefresh = false
        var insBalance: Double? = null
        for (i in 0 until tasks.length()) {
            val t = tasks.optJSONObject(i) ?: continue
            val tid = t.optString("id")
            if (tid.isBlank()) continue
            val status = t.optString("status").lowercase()
            val steps = t.optJSONArray("steps")?.length() ?: 0
            val prev = botTaskStates.put("$botId:$tid", status to steps)
            if (!seeded) continue
            val transitionedToTerminal = status in botTerminalStatuses && (prev == null || prev.first !in botTerminalStatuses)
            val stepped = (prev != null && steps > prev.second) || (prev == null && steps > 0)
            if (transitionedToTerminal || stepped) {
                shouldRefresh = true
                if (insBalance == null) {
                    val insObj = t.optJSONObject("insufficient")
                    Insufficient.parse(insObj)?.let { ins ->
                        PayGate.reason = ins
                        if (insObj?.has("balance_points") == true) insBalance = ins.balance
                    }
                }
            }
        }
        insBalance?.let { LiveBalance.set(it) }
        if (shouldRefresh) warmScope.launch { LiveBalance.refresh() }
    }

    suspend fun send(path: String, body: JSONObject, method: String) = JSONObject(raw(BuildConfig.API_BASE + path, body, method).ifBlank { "{}" }).also { syncBalanceFrom(it) }
    suspend fun call(path: String, body: JSONObject? = null): JSONObject {
        val isLiveTurn = path == "/api/naje-live-turn"
        if (isLiveTurn) LiveCallInsufficient.clear()
        val res = try {
            JSONObject(raw(BuildConfig.API_BASE + path, body).ifBlank { "{}" })
        } catch (e: ApiError) {
            if (isLiveTurn && (e.code == 402 || e.insufficient != null)) {
                val ins = e.insufficient ?: Insufficient(
                    0.05, LiveBalance.value ?: 0.0, true, true, 0.0, null, "live",
                    e.message.orEmpty().ifBlank { "رصيد النقاط ما بيكفي لتكمل المكالمة." },
                    "Not enough points to continue the call.",
                )
                PayGate.reason = ins
                LiveCallInsufficient.set(ins)
            }
            throw e
        }
        if (isLiveTurn && res.optString("code") == Insufficient.CODE) {
            val ins = Insufficient.parse(res) ?: Insufficient(
                0.05, LiveBalance.value ?: 0.0, true, true, 0.0, null, "live",
                res.optString("error").ifBlank { "رصيد النقاط ما بيكفي لتكمل المكالمة." },
                "Not enough points to continue the call.",
            )
            PayGate.reason = ins
            LiveCallInsufficient.set(ins)
            throw ApiError(ins.message, 402, Insufficient.CODE, insufficient = ins)
        }
        val synced = syncBalanceFrom(res, allowTopBalance = path == "/api/user/balance" || path == "/api/points/wallet")
        // GC-062: Play verify/subscription/sync — syncBalanceFrom already updates LiveBalance from wallet.balance / newBalance;
        // after INAPP top-up credit, also refresh LiveBalance (if missing) and call Billing.sync() so dated wallet lots stay fresh.
        if (path == "/api/play/verify" && res.optString("status") in setOf("credited", "already_credited")) {
            warmScope.launch {
                if (!synced) LiveBalance.refresh()
                runCatching { withContext(Dispatchers.Main) { Billing.sync() } }
            }
        } else if (!synced && (path == "/api/play/sync" || path == "/api/play/subscription/verify") && res.optDouble("points_added", 0.0) > 0.0) {
            warmScope.launch { LiveBalance.refresh() }
        }
        if (!synced && path == "/api/agent/execute-tool" && !res.optBoolean("duplicate", false)) {
            val deducted = res.optDouble("pointsDeducted", 0.0)
            if (!deducted.isNaN() && deducted > 0.0) warmScope.launch { LiveBalance.refresh() }
        }
        if (!synced && path.startsWith("/api/bots/") && (path.endsWith("/cancel") || path.endsWith("/permission"))) {
            if (res.optJSONObject("task")?.optString("status")?.lowercase() in botTerminalStatuses) {
                warmScope.launch { LiveBalance.refresh() }
            }
        }
        if (path == "/v1/converse/turn" || path == "/v1/live/correct") {
            res.optJSONObject("usage")?.takeIf { it.has("points") && !it.isNull("points") }
                ?.optDouble("points")?.takeIf { !it.isNaN() }?.let { lastConverseCostPoints = it }
        }
        return res
    }
    /** GC-042: POST /api/image/segment — smart object segmentation; 402 throws ApiError with Insufficient (PayGate.reason set in raw()), success syncs LiveBalance from newBalance. */
    suspend fun segmentImage(imageUrl: String? = null, imageBase64: String? = null, x: Double, y: Double): JSONObject {
        val body = JSONObject().put("point", JSONObject().put("x", x).put("y", y)).apply {
            if (!imageUrl.isNullOrBlank()) put("imageUrl", imageUrl)
            if (!imageBase64.isNullOrBlank()) put("imageBase64", imageBase64)
        }
        val res = call("/api/image/segment", body)
        if (!res.isNull("newBalance")) res.optDouble("newBalance").takeIf { !it.isNaN() }?.let { LiveBalance.set(it) }
        return res
    }

    suspend fun balance(): Double = call("/api/user/balance").optDouble("balance", 0.0).also { LiveBalance.set(it) }

    fun ctx(studio: String?, mode: String?, extra: JSONObject? = null) = JSONObject().put("platform", "android").put("locale", if (Lang.en) "en" else "ar")
        .put("surface", studio ?: "chat").put("mode", mode).apply { extra?.keys()?.forEach { put(it, extra.get(it)) } }

    suspend fun chatTurn(history: List<Msg>, tier: String?, context: JSONObject, userMemory: JSONObject? = null, najeComputer: Boolean = false): JSONObject {
        val arr = JSONArray()
        history.filter { it.role == "user" || it.role == "assistant" }.takeLast(8).forEach {
            arr.put(JSONObject().put("role", if (it.role == "user") "user" else "model").put("content", it.memoryText().take(4000))) }
        val b = JSONObject().put("messages", arr).put("projectContext", context)
        if (tier != null) b.put("modelTier", tier); if (userMemory != null) b.put("userMemory", userMemory)
        if (najeComputer) b.put("najeComputer", true)
        return call("/api/agent/chat-turn", b)
    }
    suspend fun proposePlan(prompt: String, context: JSONObject) =
        call("/api/agent/propose-plan", JSONObject().put("userPrompt", prompt).put("projectContext", context)).optJSONObject("proposal")
    suspend fun executeTool(tool: JSONObject, missionId: String, userPrompt: String, stepTitle: String, brand: JSONObject, key: String) =
        call("/api/agent/execute-tool", JSONObject().put("toolName", tool.optString("name")).put("inputParams", (tool.optJSONObject("inputParams") ?: JSONObject()).put("brandContext", brand))
            .put("brandContext", brand).put("missionContext", JSONObject().put("missionId", missionId).put("userPrompt", userPrompt).put("brandContext", brand))
            .put("stepTitle", stepTitle).put("idempotencyKey", key))
    suspend fun createMission(title: String, credits: Int, chatId: String) =
        call("/api/missions", JSONObject().put("title", title).put("estimatedCredits", credits).put("chatId", chatId))
    suspend fun transition(id: String, event: String) = call("/api/missions/$id/transition", JSONObject().put("event", event))
    /** Port of web lib/askNaje.ts: POST /api/generate {type:"text"}; accepts SSE or JSON. Syncs LiveBalance and propagates structured Insufficient on 402/insufficientBalance. */
    suspend fun askNaje(prompt: String, model: String = "core", history: JSONArray = JSONArray()): String {
        val raw = raw(BuildConfig.API_BASE + "/api/generate", JSONObject().put("type", "text").put("prompt", prompt).put("history", history).put("model", model).put("widgets", false))
        if (isSsePayload(raw)) { var acc = ""; var stopIns: Insufficient? = null; var syncedBal = false
            askSseDataPayloads(raw).forEach { p ->
                // Non-JSON data lines (heartbeats/plain-text noise) are dropped, never shown: the SSE
                // contract here is JSON frames, same as sse(). Appending them corrupted the reply.
                val j = runCatching { JSONObject(p) }.getOrNull() ?: return@forEach
                if (syncBalanceFrom(j, allowTopBalance = true)) syncedBal = true
                val insObj = j.optJSONObject("insufficientBalance") ?: j.takeIf { it.optString("code") == Insufficient.CODE }
                Insufficient.parse(insObj)?.let { ins ->
                    stopIns = ins; PayGate.reason = ins
                    if (!syncedBal && insObj?.has("balance_points") == true) { LiveBalance.set(ins.balance); syncedBal = true }
                }
                if (j.optString("error").isNotBlank()) throw ApiError(j.optString("error"), refunded = j.optBoolean("refunded", false))
                acc = when { j.has("replaceContent") -> j.optString("replaceContent"); j.has("text") -> acc + j.optString("text"); j.has("content") -> acc + j.optString("content"); else -> acc } }
            stopIns?.let { ins -> throw ApiError(ins.message, 402, Insufficient.CODE, insufficient = ins) }
            return acc.trim() }
        return runCatching {
            val j = JSONObject(raw)
            syncBalanceFrom(j, allowTopBalance = true)
            Insufficient.parse(j)?.let { PayGate.reason = it; if (j.has("balance_points")) LiveBalance.set(it.balance); throw ApiError(it.message, 402, Insufficient.CODE, insufficient = it) }
            listOf("text", "content", "reply", "output").firstNotNullOfOrNull { k -> j.optString(k).takeIf { it.isNotBlank() } } ?: raw
        }.getOrElse { if (it is ApiError) throw it else raw }
    }
    suspend fun creatively(body: JSONObject) = call(CreativelyEndpoints.GENERATE, body)
    suspend fun videoStatus(op: String) = call(CreativelyEndpoints.VIDEO_STATUS, JSONObject().put("operationName", op)).also { st ->
        if (st.optBoolean("refunded", false) && st.isNull("newBalance")) warmScope.launch { LiveBalance.refresh() }
    }
    fun videoDownloadUrl(op: String) = CreativelyEndpoints.videoDownload(op)
    /** Authenticated media download for sharing: same Firebase Bearer header as [raw], with connect/read
     *  timeouts from the shared client and a hard [maxBytes] cap so a huge file never OOMs the share flow. */
    suspend fun downloadToFile(url: String, dest: java.io.File, maxBytes: Long = 200L * 1024 * 1024): java.io.File {
        val req = okhttp3.Request.Builder().url(url).apply {
            runCatching { token(force = false) }.getOrNull()?.let { header("Authorization", "Bearer $it") }
        }.build()
        return exec(req, CALL_CAP_S) { r ->
            if (!r.isSuccessful) {
                val m = runCatching { JSONObject(brand(r.body?.string().orEmpty())).optString("error").takeIf { it.isNotBlank() } }.getOrNull()
                throw ApiError(m ?: when (r.code) { 401, 403 -> tr(R.string.s_b0f5ce91); 402 -> tr(R.string.s_65c0c18e); else -> tr(R.string.s_a6cc0bd9, r.code) }, r.code)
            }
            val body = r.body ?: throw ApiError(tr(R.string.s_a6cc0bd9, r.code))
            var total = 0L
            body.byteStream().use { inp ->
                dest.outputStream().use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = inp.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > maxBytes) throw ApiError(if (Lang.en) "File is too large to share." else "الملف كبير وما بينفع مشاركته.")
                        out.write(buf, 0, n)
                    }
                }
            }
            dest
        }
    }
    /** Web Profile handleDeleteAccount: DELETE /api/user (server erases data + auth user). */
    suspend fun deleteAccount() = raw(BuildConfig.API_BASE + "/api/user", JSONObject(), "DELETE")
    /** GC-061: POST /api/redeem-code returns `{ addedPoints, newBalance }`. Mirrors `addedPoints` into `points` for UI callers and syncs `LiveBalance`. */
    suspend fun redeem(code: String): JSONObject =
        call("/api/redeem-code", JSONObject().put("code", code.trim())).also { res ->
            val added = res.optDouble("addedPoints").takeIf { !res.isNull("addedPoints") && !it.isNaN() }
            if (added != null && res.isNull("points")) res.put("points", added)
            val nb = res.optDouble("newBalance").takeIf { !res.isNull("newBalance") && !it.isNaN() }
            if (nb != null) LiveBalance.set(nb)
            else if (added != null && added > 0.0) warmScope.launch { LiveBalance.refresh() }
        }

    /** Firestore REST query, same collections the web app reads (rules enforce ownership). */
    suspend fun listOwned(collection: String, field: String = "ownerId", limit: Int = 40): List<JSONObject> {
        val u = uid ?: return emptyList()
        val q = JSONObject().put("structuredQuery", JSONObject()
            .put("from", JSONArray().put(JSONObject().put("collectionId", collection)))
            .put("where", JSONObject().put("fieldFilter", JSONObject().put("field", JSONObject().put("fieldPath", field)).put("op", "EQUAL").put("value", JSONObject().put("stringValue", u))))
            .put("limit", limit))
        val t = raw("https://firestore.googleapis.com/v1/projects/$PROJECT/databases/$DB/documents:runQuery", q)
        val arr = JSONArray(t)
        return (0 until arr.length()).mapNotNull { arr.getJSONObject(it).optJSONObject("document") }.map { d ->
            val o = JSONObject().put("_id", d.optString("name").substringAfterLast('/')).put("_updated", d.optString("updateTime"))
            d.optJSONObject("fields")?.let { f -> f.keys().forEach { k -> o.put(k, fsValue(f.getJSONObject(k))) } }
            o
        }.sortedByDescending { it.optString("_updated") }
    }
    private val FS get() = "https://firestore.googleapis.com/v1/projects/$PROJECT/databases/$DB/documents"
    fun toFs(v: Any?): JSONObject = when (v) {
        null, JSONObject.NULL -> JSONObject().put("nullValue", JSONObject.NULL)
        is Boolean -> JSONObject().put("booleanValue", v)
        is Int, is Long -> JSONObject().put("integerValue", v.toString())
        is Number -> JSONObject().put("doubleValue", v.toDouble())
        is JSONObject -> JSONObject().put("mapValue", JSONObject().put("fields", JSONObject().apply { v.keys().forEach { put(it, toFs(v.get(it))) } }))
        is JSONArray -> JSONObject().put("arrayValue", JSONObject().put("values", JSONArray().apply { for (i in 0 until v.length()) put(toFs(v.get(i))) }))
        is List<*> -> toFs(JSONArray(v))
        else -> JSONObject().put("stringValue", v.toString())
    }
    private fun fields(o: JSONObject) = JSONObject().put("fields", JSONObject().apply { o.keys().forEach { put(it, toFs(o.get(it))) } })
    private fun parseDoc(d: JSONObject): JSONObject { val o = JSONObject().put("_id", d.optString("name").substringAfterLast('/')).put("_updated", d.optString("updateTime"))
        d.optJSONObject("fields")?.let { f -> f.keys().forEach { k -> o.put(k, fsValue(f.getJSONObject(k))) } }; return o }
    suspend fun fsList(path: String): List<JSONObject> { val o = JSONObject(raw("$FS/$path?pageSize=100", null)); val a = o.optJSONArray("documents") ?: return emptyList(); return (0 until a.length()).map { parseDoc(a.getJSONObject(it)) } }
    suspend fun fsSet(coll: String, id: String, data: JSONObject) { raw("$FS/$coll/$id", fields(data), "PATCH") }
    suspend fun fsDelete(coll: String, id: String) { raw("$FS/$coll/$id", null, "DELETE") }
    suspend fun fsCreate(coll: String, data: JSONObject): String = parseDoc(JSONObject(raw("$FS/$coll", fields(data)))).getString("_id")
    suspend fun fsPatch(coll: String, id: String, data: JSONObject, mustNotExist: Boolean = false) {
        val mask = data.keys().asSequence().joinToString("&") { "updateMask.fieldPaths=" + java.net.URLEncoder.encode(it, "UTF-8") }
        // mustNotExist: create-only write (Firestore precondition) so a brand-new client-id doc never overwrites another doc.
        val pre = if (mustNotExist) "&currentDocument.exists=false" else ""
        raw("$FS/$coll/$id?$mask$pre", fields(data), "PATCH") }
    suspend fun fsGet(coll: String, id: String): JSONObject = parseDoc(JSONObject(raw("$FS/$coll/$id", null)))
    suspend fun fsQuery(coll: String, eq: Map<String, String>, limit: Int = 200): List<JSONObject> {
        val filters = org.json.JSONArray(); eq.forEach { (k, v) -> filters.put(JSONObject().put("fieldFilter", JSONObject().put("field", JSONObject().put("fieldPath", k)).put("op", "EQUAL").put("value", JSONObject().put("stringValue", v)))) }
        val where = if (filters.length() == 1) filters.getJSONObject(0) else JSONObject().put("compositeFilter", JSONObject().put("op", "AND").put("filters", filters))
        val q = JSONObject().put("structuredQuery", JSONObject().put("from", JSONArray().put(JSONObject().put("collectionId", coll))).put("where", where).put("limit", limit))
        val arr = JSONArray(raw("$FS:runQuery", q))
        return (0 until arr.length()).mapNotNull { arr.getJSONObject(it).optJSONObject("document") }.map { parseDoc(it) }
    }

    // ---- web-compatible chat history (collections: chats, messages) ----
    // Client-side ownership gates (defense in depth — the Firestore rules requiring
    // request.auth.uid == resource.data.ownerId stay the real barrier; this worktree
    // has no *.rules file to verify them against, so that check remains open infra-side).
    private fun requireOwned(doc: JSONObject): JSONObject {
        if (!isOwnedBy(doc, uid)) throw ApiError(tr(R.string.s_b0f5ce91), 403)
        return doc
    }
    suspend fun remoteChats(): List<JSONObject> = fsQuery("chats", mapOf("ownerId" to (uid ?: "")))
        .filter { isOwnedBy(it, uid) }.sortedByDescending { it.optLong("updatedAt", it.optLong("createdAt")) }
    suspend fun remoteMessages(chatId: String): List<JSONObject> = fsQuery("messages", mapOf("chatId" to chatId, "ownerId" to (uid ?: "")))
        .filter { isOwnedBy(it, uid) && (it.optString("chatId").isBlank() || it.optString("chatId") == chatId) }
        .sortedBy { it.optLong("createdAt") }
    suspend fun newChat(type: String, title: String): String = fsCreate("chats", JSONObject().put("ownerId", uid).put("type", type).put("title", title)
        .put("createdAt", System.currentTimeMillis()).put("updatedAt", System.currentTimeMillis()).put("platform", "android"))
    suspend fun saveMessage(chatId: String, role: String, content: String, extra: JSONObject? = null, docId: String? = null): String {
        val data = JSONObject().put("chatId", chatId).put("ownerId", uid).put("userId", uid)
            .put("role", role).put("content", content).put("createdAt", System.currentTimeMillis())
            .apply { extra?.keys()?.forEach { put(it, extra.get(it)) } }
        return MessageSave.save(
            docId = docId,
            data = data,
            get = { id -> fsGet("messages", id) },
            patch = { id, d, mustNotExist -> fsPatch("messages", id, d, mustNotExist) },
            create = { d -> fsCreate("messages", d) },
            owned = { doc -> requireOwned(doc) },
        )
    }
    suspend fun touchChat(chatId: String, title: String?) {
        requireOwned(fsGet("chats", chatId))
        fsPatch("chats", chatId, JSONObject().put("updatedAt", System.currentTimeMillis()).apply { if (title != null) put("title", title) })
    }

    // ---- uploads (same endpoints as web) ----
    data class UploadedFile(val url: String, val fileId: String? = null, val bytes: Long = 0L)

    /** RequestBody that streams bytes in small chunks and emits real socket-write byte progress. */
    private class ProgressRequestBody(
        private val mediaType: okhttp3.MediaType,
        private val payload: ByteArray,
        private val onWrite: (written: Long, total: Long) -> Unit,
    ) : okhttp3.RequestBody() {
        override fun contentType(): okhttp3.MediaType = mediaType
        override fun contentLength(): Long = payload.size.toLong()
        override fun writeTo(sink: okio.BufferedSink) {
            val total = payload.size.toLong().coerceAtLeast(1L)
            var offset = 0
            val chunk = 8192
            var lastEmit = 0L
            while (offset < payload.size) {
                val len = minOf(chunk, payload.size - offset)
                sink.write(payload, offset, len)
                offset += len
                val now = android.os.SystemClock.uptimeMillis()
                if (offset % (chunk * 2) == 0 || offset == payload.size) sink.flush()
                if (now - lastEmit >= 50L || offset == payload.size) {
                    lastEmit = now
                    onWrite(offset.toLong(), total)
                }
            }
        }
    }

    /**
     * Real server upload with byte-level network progress (bytes sent / total).
     * Primary: POST /v1/files (all file types up to 40 MB, returns { id, url }).
     * Fallback: POST /api/upload-media when /v1/files is unavailable on an older server.
     */
    suspend fun uploadFileWithProgress(
        name: String,
        mime: String,
        bytes: ByteArray,
        purpose: String = "chat",
        onProgress: (sent: Long, total: Long) -> Unit,
    ): UploadedFile = withContext(Dispatchers.IO) {
        val logicalTotal = bytes.size.toLong().coerceAtLeast(1L)
        onProgress(0L, logicalTotal)
        val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        val dataUrl = "data:$mime;base64,$b64"
        val jsonType = "application/json".toMediaType()

        suspend fun postWithProgress(path: String, bodyObj: JSONObject): Pair<Int, String> {
            val payload = bodyObj.toString().toByteArray(Charsets.UTF_8)
            var force = false
            while (true) {
                ensureActive()
                val tok = token(force = force)
                if (auth?.currentUser != null && tok.isNullOrBlank()) throw ApiError(tr(R.string.s_b0f5ce91), 401)
                val reqBody = ProgressRequestBody(jsonType, payload) { written, rawTotal ->
                    val frac = (written.toDouble() / rawTotal.coerceAtLeast(1L).toDouble()).coerceIn(0.0, 0.98)
                    val logicalSent = (logicalTotal * frac).toLong().coerceIn(0L, logicalTotal)
                    onProgress(logicalSent, logicalTotal)
                }
                val rb = Request.Builder()
                    .url(BuildConfig.API_BASE + path)
                    .post(reqBody)
                tok?.let { rb.header("Authorization", "Bearer $it") }
                val res = exec(rb.build(), CALL_CAP_S) { r ->
                    if (r.code == 401 && !force && auth?.currentUser != null) {
                        null
                    } else {
                        r.code to brand(r.body?.string().orEmpty())
                    }
                }
                if (res != null) return res
                force = true
            }
        }

        val v1Body = JSONObject()
            .put("name", name.take(120))
            .put("mime_type", mime)
            .put("data", dataUrl)
            .put("purpose", purpose)
        val (code, rawResp) = postWithProgress("/v1/files", v1Body)
        if (code in 200..299) {
            val j = runCatching { JSONObject(rawResp) }.getOrDefault(JSONObject())
            val url = normalizeMediaUrl(j.optString("url"))
            val fid = j.optString("id").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            if (url.isNotBlank() || fid != null) {
                onProgress(logicalTotal, logicalTotal)
                return@withContext UploadedFile(url = url, fileId = fid, bytes = bytes.size.toLong())
            }
        }
        // Fallback for servers without /v1/files
        if (code in setOf(404, 405, 501)) {
            val safeLeaf = name.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80).ifBlank { "file_${System.currentTimeMillis()}" }
            val mediaType = when {
                mime.startsWith("video/") -> "video"
                mime.startsWith("audio/") -> "audio"
                else -> "image"
            }
            val fbBody = JSONObject()
                .put("path", "uploads/${uid ?: "user"}/${System.currentTimeMillis()}_$safeLeaf")
                .put("base64Data", dataUrl)
                .put("mediaType", mediaType)
            val (fbCode, fbRaw) = postWithProgress("/api/upload-media", fbBody)
            if (fbCode in 200..299) {
                val j = runCatching { JSONObject(fbRaw) }.getOrDefault(JSONObject())
                val url = normalizeMediaUrl(j.optString("url"))
                if (url.isNotBlank()) {
                    onProgress(logicalTotal, logicalTotal)
                    return@withContext UploadedFile(url = url, fileId = null, bytes = bytes.size.toLong())
                }
            }
            throw ApiError(
                runCatching { JSONObject(fbRaw).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: tr(R.string.s_a6cc0bd9, fbCode),
                fbCode,
            )
        }
        val errMsg = runCatching {
            val e = JSONObject(rawResp).opt("error")
            when (e) {
                is String -> e.takeIf { it.isNotBlank() }
                is JSONObject -> e.optString("message").ifBlank { e.optString("code") }.takeIf { it.isNotBlank() }
                else -> null
            }
        }.getOrNull()
        throw ApiError(
            errMsg ?: when (code) {
                413 -> tr(R.string.s_f54beaa5)
                401, 403 -> tr(R.string.s_b0f5ce91)
                429 -> tr(R.string.s_6fe6139f)
                else -> tr(R.string.s_a6cc0bd9, code)
            },
            code,
        )
    }

    suspend fun devUnpack(zipB64: String, name: String) = call("/api/developer/unpack", JSONObject().put("zipBase64", zipB64).put("fileName", name))
    suspend fun sourceAdd(ws: String?, type: String, title: String, content: String?, fileB64: String?, fileName: String?, mime: String?, url: String? = null) =
        call("/api/source/add", JSONObject().put("workspaceId", ws ?: "").put("type", type).put("title", title).apply {
            content?.let { put("content", it) }; fileB64?.let { put("fileBase64", it) }; fileName?.let { put("fileName", it) }; mime?.let { put("mimeType", it) }
            if (!url.isNullOrBlank()) put("url", url)
        })

    suspend fun sourceItems(ws: String): List<JSONObject> = JSONObject(get("/api/source/workspace/" + java.net.URLEncoder.encode(ws, "UTF-8"))).optJSONArray("items").let { a -> if (a == null) emptyList() else (0 until a.length()).map { a.getJSONObject(it).let { o -> o.put("_id", o.optString("id")) } } }
    suspend fun devTree(ws: String): List<JSONObject> = JSONObject(get("/api/developer/workspace/" + java.net.URLEncoder.encode(ws, "UTF-8"))).optJSONArray("tree").let { a -> if (a == null) emptyList() else (0 until a.length()).map { a.getJSONObject(it) } }
    suspend fun devFile(ws: String, path: String): JSONObject = JSONObject(get("/api/developer/file?workspaceId=" + java.net.URLEncoder.encode(ws, "UTF-8") + "&path=" + java.net.URLEncoder.encode(path, "UTF-8"))).optJSONObject("file") ?: JSONObject()
    suspend fun sourceDelete(ws: String, itemId: String) { raw(BuildConfig.API_BASE + "/api/source/item", JSONObject().put("workspaceId", ws).put("itemId", itemId), "DELETE") }

    /** SSE reader (format of readNajeSse on web): "data: {json}" blocks, "[DONE]" ends. */
    suspend fun sse(path: String, body: JSONObject, capS: Long = SSE_CAP_S, onEvent: suspend (JSONObject) -> Unit) = withContext(Dispatchers.IO) {
        var force = false
        var inflightTries = 0
        // One per-user-intent key for the billed stream (shared by the 401/in_flight re-sends below, so a
        // retried 502 can never deduct twice); execute-tool bodies already carry their own.
        ensureIdempotencyKey(body)
        val meterRun = MeterRun.forRequest(path, body)
        while (true) {
            val b = Request.Builder().url(BuildConfig.API_BASE + path).header("Accept", "text/event-stream")
            val tok = token(force = force)
            if (auth?.currentUser != null && tok.isNullOrBlank()) throw ApiError(tr(R.string.s_b0f5ce91), 401)
            tok?.let { b.header("Authorization", "Bearer $it") }
            b.post(body.toString().toRequestBody("application/json".toMediaType()))
            val retry = try {
                exec(b.build(), capS, stream = true) { r ->
                    if (!r.isSuccessful) {
                        if (r.code == 401 && !force && auth?.currentUser != null) { r.close(); return@exec true }
                        val t = r.body?.string().orEmpty(); apiLog("SSE HTTP ${r.code} ${BuildConfig.API_BASE}$path body=${t.take(180)}")
                        val parsed = runCatching { JSONObject(t) }.getOrNull()
                        val errObj = parsed?.opt("error")
                        val errCode = when (errObj) {
                            is JSONObject -> errObj.optString("code").ifBlank { null }
                            is String -> if (errObj == "in_flight") "in_flight" else parsed.optString("code").ifBlank { null }
                            else -> parsed?.optString("code")?.ifBlank { null }
                        }
                        val errMsg = when (errObj) {
                            is JSONObject -> errObj.optString("message").ifBlank { errObj.optString("code") }
                            is String -> errObj
                            else -> parsed?.optString("error").orEmpty()
                        }.ifBlank { null }
                        val retryAfter = when (errObj) {
                            is JSONObject -> errObj.optInt("retryAfterSec", parsed?.optInt("retryAfterSec", 2) ?: 2)
                            else -> parsed?.optInt("retryAfterSec", 2) ?: 2
                        }.coerceIn(1, 30)
                        if (r.code == 429 && errCode == "in_flight") {
                            throw ApiError(
                                if (Lang.en) "Still finishing the last request…" else "لسا بنخلّص الطلب السابق…",
                                429, "in_flight", retryAfter
                            )
                        }
                        val ins = if (r.code == 402 || r.code == 400) Insufficient.parse(parsed)?.also { PayGate.reason = it; if (t.contains("\"balance_points\"")) LiveBalance.set(it.balance) } else null
                        if (ins != null) throw ApiError(ins.message, 402, Insufficient.CODE, retryAfter, ins)
                        if (r.code == 403 && errCode == "email_login_disabled") {
                            runCatching { auth?.signOut() }
                            throw ApiError(if (Lang.en) "Email sign-in is temporarily disabled." else "تسجيل الدخول بالبريد معطل حالياً", 403, "email_login_disabled", retryAfter)
                        }
                        throw ApiError(errMsg ?: if (r.code == 402) tr(R.string.s_65c0c18e) else if (r.code in listOf(401, 403)) tr(R.string.s_b0f5ce91) else if (r.code == 429) tr(R.string.s_6fe6139f) else tr(R.string.s_a6cc0bd9, r.code), r.code, errCode, retryAfter)
                    }
                    val src = r.body!!.source()
                    // Half-open-socket watchdog: the server heartbeats every ~25s, so 120s with zero
                    // bytes means the stream is dead even though the socket looks open. Fail fast with
                    // a distinct code so callers show "checking the result" instead of retrying blindly
                    // (a blind re-POST would deduct again). ApiError bypasses exec's IOException mapping.
                    src.timeout().timeout(SSE_IDLE_TIMEOUT_S, TimeUnit.SECONDS)
                    try {
                    while (!src.exhausted()) { val line = src.readUtf8Line() ?: break
                        val raw = brand(when { line.startsWith("data: ") -> line.substring(6); line.startsWith("{") -> line; else -> continue })
                        if (raw == "[DONE]") break
                        val ev = runCatching { JSONObject(raw) }.getOrNull() ?: continue
                        val synced = syncBalanceFrom(ev, allowTopBalance = true)
                        val insObj = ev.optJSONObject("insufficientBalance") ?: ev.takeIf { it.optString("code") == Insufficient.CODE }
                        Insufficient.parse(insObj)?.let { ins ->
                            PayGate.reason = ins
                            if (!synced && insObj?.has("balance_points") == true) LiveBalance.set(ins.balance)
                        }
                        val sseErr = if (!ev.isNull("error")) {
                            ev.optJSONObject("error")?.cleanStr("message")
                                ?: ev.optJSONObject("error")?.cleanStr("code")
                                ?: ev.cleanStr("error")
                        } else null
                        if (!sseErr.isNullOrBlank() && ev.optString("type") != "progress") {
                            throw ApiError(brand(sseErr), refunded = ev.optBoolean("refunded", false))
                        }
                        // nov27-12a: `meter` (silent monotonic balance), `budget_reached`, `usage_warning`; legacy balance events above stay as they are.
                        withContext(Dispatchers.Main) { Metering.ingest(ev, meterRun); onEvent(ev) } }
                    } catch (e: java.net.SocketTimeoutException) {
                        // Watchdog tripped: only logcat keeps the technical detail; the user gets the
                        // "checking the result" line with a code callers can match on (sse_stalled).
                        apiLog("SSE idle ${SSE_IDLE_TIMEOUT_S}s on $path")
                        throw ApiError(tr(R.string.ct_sse_stalled), -1, "sse_stalled")
                    }
                    false
                }
            } catch (e: ApiError) {
                if (e.code == 429 && e.errorCode == "in_flight" && inflightTries < 4) {
                    inflightTries++
                    kotlinx.coroutines.delay(e.retryAfterSec.coerceAtLeast(1) * 1000L)
                    continue
                }
                throw e
            }
            if (!retry) return@withContext
            force = true
        }
    }
    // Owner 11-20 (Build dropped stream): a full site build streams for 5–15 min with server heartbeats; the 300s chat cap cut it
    // mid-build. Tool streams get 25 min total (call timeout); idleness is bounded by the 120s frame watchdog in sse(),
    // not by any per-read timeout — a healthy heartbeat stream never trips it. Cloud Run / LB backend timeouts for
    // these routes must still be >= 25 min infra-side (not verifiable from this worktree).
    suspend fun executeToolStream(body: JSONObject, onEvent: suspend (JSONObject) -> Unit) = sse("/api/agent/execute-tool-stream", body, 1500L) { ev ->
        if (ev.optString("type") in listOf("complete", "done") && !ev.optBoolean("duplicate", false)) {
            val synced = syncBalanceFrom(ev, allowTopBalance = true)
            if (!synced) {
                val deducted = ev.optDouble("pointsDeducted", 0.0)
                if (!deducted.isNaN() && deducted > 0.0) warmScope.launch { LiveBalance.refresh() }
            }
        }
        onEvent(ev)
    }

    /** generation_jobs (Firestore) and surface work (/api/work) polling until terminal. */
    /** Polls a job. Long videos are made server-side as chained segments; the job doc may carry
     *  segmentIndex (1-based) / segmentCount (aliases: segment/segments, currentSegment/totalSegments) → [GenSegments].
     *  maxMs bounds the whole wait (default ≈11.5 min; long chained videos pass more). */
    suspend fun pollJob(jobId: String, surface: Boolean, maxMs: Long = 690_000, request: String? = null, onPlan: ((List<String>) -> Unit)? = null, lateStageCapMs: Long = 0L, resultMessageFallback: Boolean = false, onTick: (String) -> Unit): JSONObject {
        val start = System.currentTimeMillis(); var i = 0; var tracked = false; var planShown = false; var netErrs = 0
        var lateStageSince = 0L
        // The server writes the finished message even when its pipeline dies after uploading;
        // prefer it over failing when the job doc itself never reaches a terminal state.
        suspend fun fallbackResult(): JSONObject? {
            if (!resultMessageFallback || surface) return null
            val msg = jobResultMessage(jobId) ?: return null
            return completedFromResultMessage(msg)?.also { if (tracked) BgTasks.finish(jobId, "done") }
        }
        try {
        while (System.currentTimeMillis() - start < maxMs) {
            // Never swallow coroutine cancellation (Stop must stop), nor auth/billing verdicts (401/402/403
            // are permanent for this poll — waiting maxMs on them is pure waste). Transient noise retries.
            val j = try {
                val doc = if (surface) call("/api/work/$jobId") else requireOwned(fsGet("generation_jobs", jobId))
                netErrs = 0; doc
            } catch (e: Exception) {
                // Early throws must close the dock entry like loop exhaustion does; cancellation
                // keeps its own "cancelled" finish in the outer catch, so it is excluded here.
                if (e !is kotlinx.coroutines.CancellationException && tracked) BgTasks.finish(jobId, "failed")
                if (classifyPollFetchError(e) == PollFetchAction.RETHROW) {
                    fallbackResult()?.let { return it }
                    throw e
                }
                if (++netErrs >= POLL_MAX_NET_ERRORS) {
                    fallbackResult()?.let { return it }
                    throw ApiError(tr(R.string.ct_net_error), -1)
                }
                null
            }
            val st = j?.optString("status").orEmpty().lowercase()
            if (j != null) GenSegments.read(j)
            if (j != null && !planShown && onPlan != null) { j.optJSONArray("directorPlanAr")?.let { a -> val l = (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }; if (l.isNotEmpty()) { planShown = true; onPlan(l) } } }
            // t416u: every polled generation shows in the background-task dock with the job's own state.
            if (j != null && !tracked) { val req = request ?: j.optString("prompt").ifBlank { j.optString("userPrompt") }
                if (req.isNotBlank()) { tracked = true; BgTasks.start(jobId, j.optString("type").ifBlank { if (surface) "build" else "image" }, req,
                    stop = if (surface) ({ call("/api/work/$jobId/cancel", JSONObject()); Unit }) else null) } }
            if (j != null && tracked) BgTasks.update(jobId, listOfNotNull(j.optString("stepLabel").ifBlank { null }, j.optString("message").ifBlank { null }),
                if (j.has("progress")) j.optInt("progress") / 100f else null)
            if (st in listOf("completed", "succeeded", "done", "finished")) {
                if (tracked) BgTasks.finish(jobId, "done")
                val synced = syncBalanceFrom(j!!, allowTopBalance = true)
                if (!synced && (j.optBoolean("refunded", false) || j.optString("lastActionError").isNotBlank())) {
                    warmScope.launch { LiveBalance.refresh() }
                }
                return j
            }
            if (st in listOf("failed", "error", "expired", "cancelled", "canceled")) {
                if (tracked) BgTasks.finish(jobId, if (st == "cancelled" || st == "canceled") "cancelled" else "failed")
                val synced = syncBalanceFrom(j!!, allowTopBalance = true)
                val ins = Insufficient.parse(j)?.also { PayGate.reason = it }
                if (ins != null) throw ApiError(ins.message, 402, Insufficient.CODE, insufficient = ins)
                val refunded = j.optBoolean("refunded", false)
                if (!synced && (refunded || j.optString("type") == "naje_ad_video" || j.optDouble("consumedBalance", 0.0) > 0.0)) {
                    warmScope.launch { LiveBalance.refresh() }
                }
                fallbackResult()?.let { return it }
                throw ApiError(humanError(Exception(j.optString("error").ifBlank { tr(R.string.s_bda83563) })), refunded = refunded)
            }
            // Late stage without progress: the pipeline likely died after uploading. Give the
            // server a bounded grace, then resolve from the durable result message (or fail friendly).
            if (j != null && lateStageCapMs > 0 && isLateStageJob(st, j.optInt("progress", 0).takeIf { j.has("progress") })) {
                val now = System.currentTimeMillis()
                if (lateStageSince == 0L) lateStageSince = now
                else if (now - lateStageSince > lateStageCapMs) {
                    if (tracked) BgTasks.finish(jobId, "failed")
                    fallbackResult()?.let { return it }
                    throw ApiError(tr(R.string.s_56673535))
                }
            } else lateStageSince = 0L
            onTick(when { j == null -> tr(R.string.s_8de2ed4f); j.has("progress") -> "${j.optInt("progress")}%"; j.has("stepLabel") -> j.optString("stepLabel"); else -> st.ifBlank { tr(R.string.s_fc0b6cce) } })
            kotlinx.coroutines.delay(if (i++ < 10) 3000 else 6000)
        }
        } catch (e: kotlinx.coroutines.CancellationException) { if (tracked) BgTasks.finish(jobId, "cancelled"); throw e }
        if (tracked) BgTasks.finish(jobId, "failed")
        fallbackResult()?.let { return it }
        throw ApiError(tr(R.string.s_56673535))
    }

    /**
     * Durable result message the server writes to `messages/assistant_{jobId}` (same source the
     * web client's live messages listener reads): present even when the background pipeline
     * dies after uploading, or the app was backgrounded/killed mid-generation. Null when the
     * message is absent, foreign, an error marker, or carries no usable result.
     */
    suspend fun jobResultMessage(jobId: String): JSONObject? {
        if (jobId.isBlank()) return null
        val doc = runCatching { requireOwned(fsGet("messages", "assistant_$jobId")) }.getOrNull() ?: return null
        if (doc.optBoolean("isError", false)) return null
        return doc
    }

    private fun fsValue(v: JSONObject): Any = when {
        v.has("stringValue") -> v.getString("stringValue"); v.has("integerValue") -> v.getString("integerValue").toLong()
        v.has("doubleValue") -> v.getDouble("doubleValue"); v.has("booleanValue") -> v.getBoolean("booleanValue")
        v.has("timestampValue") -> v.getString("timestampValue")
        v.has("mapValue") -> JSONObject().apply { v.getJSONObject("mapValue").optJSONObject("fields")?.let { f -> f.keys().forEach { put(it, fsValue(f.getJSONObject(it))) } } }
        v.has("arrayValue") -> JSONArray().apply { v.getJSONObject("arrayValue").optJSONArray("values")?.let { a -> for (i in 0 until a.length()) put(fsValue(a.getJSONObject(i))) } }
        else -> JSONObject.NULL
    }
    /** Cheap unmetered route. /v1/decide, not a billed /api/generate turn. */
    suspend fun decide(prompt: String, hasFiles: Boolean): Decision? {
        return try {
        val j = withTimeout(8_000) {
            call("/v1/decide", JSONObject().put("task", "chat_route").put("text", prompt.take(4000)).put("has_files", hasFiles).put("encourage_reaction", true))
        }
        val tool = j.optString("tool").let { if (it == "chat") "text" else it }
        if (tool !in listOf("text", "image", "voice", "ui", "document", "video")) return null
        val react = j.optString("react").trim().takeIf { it.isNotEmpty() && it.length <= 16 && it.none { c -> c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' } && !prompt.contains('?') && !prompt.contains('؟') && prompt.length <= 160 && prompt.trim().split(Regex("\\s+")).size <= 24 && !Regex("(?i)\\b(but|wrong|change|again)\\b|بس |لكن|غلط|غيّر|غير |عدّل|عدل").containsMatchIn(prompt.trim()) }
        Decision(tool, j.optString("model").ifBlank { null }, j.optString("quality").ifBlank { null }, j.optString("aspect").ifBlank { null }, j.optString("doc_format").ifBlank { null },
            j.optInt("slides").takeIf { it in 1..40 }, j.optInt("pages").takeIf { it in 1..25 }, j.optString("voice").ifBlank { null }, j.optBoolean("search"), prompt, byModel = true, react = react)
    } catch (e: kotlinx.coroutines.CancellationException) {
        if (e is kotlinx.coroutines.TimeoutCancellationException) null else throw e
    } catch (_: Exception) { null }
    }
}

/** kinds: user, reply, clarify, proposal, progress, result, error */
data class Msg(val role: String, val text: String, val kind: String = if (role == "user") "user" else "reply",
               val quick: List<String> = emptyList(), val proposal: JSONObject? = null, val media: List<String> = emptyList(),
               val steps: List<Step> = emptyList(), val attach: List<String> = emptyList(), val videoPrompt: String? = null, val remoteId: String? = null, val thought: String = "", val id: Long = System.nanoTime(), val quote: String? = null, val quoteId: Long? = null, val at: Long = System.currentTimeMillis(),
               val cost: Double? = null, val tokIn: Int? = null, val tokOut: Int? = null,
               /** nov30-30a: exact cost object from a settled reply (null on old servers / flag off). */
               val costInfo: ReplyCost? = null,
               /** Real run facts for the thinking timeline: measured thinking time and search events seen (null/0 = unknown → not shown). */
               val thinkMs: Long? = null, val searches: Int = 0, val refunded: Double? = null, val balanceAfter: Double? = null,
               /** Text of files attached on this turn. Kept so later messages can still see them. Not shown in the bubble. */
               val fileBody: String = "",
               /** Cross-chat memory notes from this turn: "action\\u0001line". */
               val memoryNotes: List<String> = emptyList(),
               /** Router studio/media cards returned with this assistant turn. */
               val routeCards: List<NajeRouteCard> = emptyList()) {
    fun memoryText(): String = when (kind) {
        "insufficient" -> Insufficient.parse(text)?.message ?: ""
        "proposal" -> tr(R.string.s_296c3cbf) + (proposal?.optString("missionTitle") ?: "") + " — " + text
        else -> ((quote?.let { "> $it\n\n" }) ?: "") + text.take(1500) + if (fileBody.isBlank()) "" else "\n\n" + fileBody.take(1500)
    }
}
data class Step(val title: String, val tools: List<String>, val status: String = "pending", val output: String = "")

/** Plain-text excerpt kept on the message so a later turn can still edit the file. */
fun fileExcerpt(name: String, mime: String, bytes: ByteArray): String? {
    val textish = mime.startsWith("text/") || mime.contains("json") || mime.contains("csv") || mime.contains("xml") ||
        Regex("(?i)\\.(txt|md|csv|json|js|ts|tsx|py|kt|java|html|css|sql|yaml|yml|xml)$").containsMatchIn(name)
    if (!textish || bytes.isEmpty()) return null
    val text = runCatching { bytes.toString(Charsets.UTF_8).trim() }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
    return "[ملف مرفق يبقى في المحادثة: $name]\n" + text.take(8000)
}

/** Compact human-readable byte label for upload chips (e.g., "420 KB", "1.8 MB"). */
fun formatUploadBytes(bytes: Long): String = when {
    bytes <= 0L -> "0 KB"
    bytes >= 1_000_000L -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1_000_000.0)
    else -> "${(bytes / 1000L).coerceAtLeast(1L)} KB"
}

/** Normalize relative server media/file paths (/api/media-gcs, /api/media-blob, /v1/files/...) to absolute API URLs. */
fun normalizeMediaUrl(raw: String?): String {
    val u = raw?.trim().orEmpty()
    if (u.isBlank() || u.equals("null", ignoreCase = true)) return ""
    return when {
        u.startsWith("http://") || u.startsWith("https://") || u.startsWith("data:") || u.startsWith("file://") || u.startsWith("preview:") -> u
        u.startsWith("/") -> BuildConfig.API_BASE.trimEnd('/') + u
        else -> u
    }
}

/** Pull http(s)/relative/data media urls out of any server payload. */
fun findMedia(any: Any?, out: MutableList<String> = mutableListOf()): List<String> {
    when (any) {
        is JSONObject -> any.keys().forEach { findMedia(any.get(it), out) }
        is JSONArray -> for (i in 0 until any.length()) findMedia(any.get(i), out)
        is String -> {
            val s = any.trim()
            if (s.startsWith("data:image/")) {
                out.add(s)
            } else if ((s.startsWith("https://") || s.startsWith("http://") || s.startsWith("/api/media") || s.startsWith("/api/artifacts") || s.startsWith("/v1/files/")) &&
                Regex("(?i)\\.(png|jpe?g|webp|gif|mp4|webm|mov|pdf|zip|mp3|wav|m4a)(\\?|$)|/api/media|/api/artifacts|/v1/files/|storage\\.googleapis|firebasestorage").containsMatchIn(s)
            ) {
                val norm = normalizeMediaUrl(s)
                if (norm.isNotBlank()) out.add(norm)
            }
        }
    }
    return out.distinctBy(::mediaKey)
}

/** Extract all normalized media URLs from a completed generation_jobs document or /api/generate response. */
fun extractGeneratedMedia(done: JSONObject, kind: String, existing: List<String> = emptyList()): List<String> {
    val direct = mutableListOf<String>()
    val keys = listOf("permanentMediaUrl", "mediaUrl", "imageUrl", "videoUrl", "audioUrl", "resultUrl", "url")
    keys.forEach { k ->
        val raw = done.optString(k).trim()
        if (raw.isNotBlank() && !raw.equals("null", ignoreCase = true)) {
            val norm = normalizeMediaUrl(raw)
            if (norm.startsWith("http") || norm.startsWith("data:") || norm.startsWith("file://")) direct.add(norm)
        }
    }
    val resStr = done.optString("result").trim()
    if (resStr.isNotBlank() && !resStr.equals("null", ignoreCase = true)) {
        when {
            resStr.startsWith("http") || resStr.startsWith("/") || resStr.startsWith("data:") -> {
                val norm = normalizeMediaUrl(resStr)
                if (norm.startsWith("http") || norm.startsWith("data:")) direct.add(norm)
            }
            kind == "image" && resStr.length > 200 && !resStr.contains(" ") -> {
                val mime = done.optString("mimeType").takeIf { it.startsWith("image/") } ?: "image/png"
                direct.add("data:$mime;base64,$resStr")
            }
        }
    }
    done.optJSONArray("mediaUrls")?.let { arr ->
        for (i in 0 until arr.length()) {
            val norm = normalizeMediaUrl(arr.optString(i))
            if (norm.startsWith("http") || norm.startsWith("data:") || norm.startsWith("file://")) direct.add(norm)
        }
    }
    val discovered = findMedia(done)
    val preferred = direct.firstOrNull { it.startsWith("http") }
    return if (preferred != null && kind == "image") {
        val keptExisting = existing.map(::normalizeMediaUrl).filter { m ->
            m.isNotBlank() && !Regex("(?i)\\.(png|jpe?g|webp|gif)(\\?|$)|/api/media").containsMatchIn(m)
        }
        (listOf(preferred) + direct.drop(1) + keptExisting).distinctMedia()
    } else {
        (direct + discovered + existing.map(::normalizeMediaUrl).filter { it.isNotBlank() }).distinctMedia()
    }
}
/** True when a polled job sits in its late stage without finishing (server wrote `finalizing`/95% then went quiet). Terminal states are never late. */
fun isLateStageJob(status: String?, progress: Int?): Boolean {
    val s = status?.lowercase().orEmpty()
    if (s in listOf("completed", "succeeded", "done", "finished", "failed", "error", "expired", "cancelled", "canceled")) return false
    return s == "finalizing" || (progress != null && progress >= 95)
}

/**
 * Completed-equivalent doc built from the durable server result message
 * (`messages/assistant_{jobId}`): same `message`/media shape the foreground and
 * background deliver paths already consume. Null unless the message carries a
 * usable result (media URLs or document data) and is not an error marker.
 */
fun completedFromResultMessage(msg: JSONObject): JSONObject? {
    if (msg.optBoolean("isError", false)) return null
    val kind = msg.optString("jobKind").ifBlank { msg.optString("mediaType") }.ifBlank { "image" }
    val media = extractGeneratedMedia(msg, kind)
    val doc = msg.optJSONObject("documentData")
    if (media.isEmpty() && doc == null) return null
    return JSONObject(msg.toString()).put("status", "completed").put("progress", 100).apply {
        val content = msg.optString("content")
        if (content.isNotBlank() && optString("message").isBlank() && optString("assistantReply").isBlank()) {
            put("message", content)
        }
    }
}

/** Owner bug "4 near-identical images": the same picture arrives as a storage URL, a /api/media-gcs proxy and a local copy. One key per picture. */
fun mediaKey(u: String): String {
    val noQ = u.substringBefore('?')
    val p = if (u.contains("/api/media-gcs")) runCatching { android.net.Uri.parse(if (u.startsWith("/")) "https://x$u" else u).getQueryParameter("p") }.getOrNull() else null
    val leaf = (p ?: noQ).substringAfterLast('/')
    return if (Regex("(?i)^[\\w.-]{10,}\\.(png|jpe?g|webp|gif|mp4|webm|mp3|wav)$").matches(leaf)) leaf.lowercase() else (p ?: if (leaf.length < 8) u else noQ)
}
fun List<String>.distinctMedia(): List<String> = distinctBy(::mediaKey)
fun outputText(o: Any?): String = when (o) {
    null, JSONObject.NULL -> ""; is String -> o
    is JSONObject -> listOf("summary", "message", "text", "content", "markdown", "result", "output").firstNotNullOfOrNull { k -> o.opt(k)?.let { outputText(it) }?.takeIf { it.isNotBlank() } } ?: ""
    else -> o.toString()
}

/** Segment progress of a chained (extended) video job; 0 = unknown. Reset before each generation. */
object GenSegments {
    var index by androidx.compose.runtime.mutableIntStateOf(0); var count by androidx.compose.runtime.mutableIntStateOf(0)
    fun reset(expected: Int = 0) { index = if (expected > 1) 1 else 0; count = expected }
    fun read(j: JSONObject) {
        fun pick(vararg k: String) = k.firstNotNullOfOrNull { n -> j.optInt(n, -1).takeIf { it >= 0 } ?: j.optJSONObject("progressDetail")?.optInt(n, -1)?.takeIf { it >= 0 } }
        pick("segmentCount", "segments", "totalSegments")?.let { if (it > 0) count = it }
        pick("segmentIndex", "segment", "currentSegment")?.let { if (it > 0) index = it }
    }
    /** Client estimate before the server reports: base clip ≤10 s, then +10 s per extension. */
    fun expected(sec: Int) = if (sec <= 10) 1 else 1 + (sec - 1) / 10
    /** DETAILS #140 — name the current beat/scene while rendering. */
    fun label(nounEn: String = "Scene", nounAr: String = "مشهد"): String? =
        if (count > 1 && index > 0) (if (Lang.en) "$nounEn ${index.coerceAtMost(count)} of $count" else "$nounAr ${index.coerceAtMost(count)} من $count") else null
}
