package com.qelva.naje

import androidx.compose.foundation.border
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideocamOff
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.*
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CallEnd
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import kotlin.math.sin
import kotlin.math.sqrt

private fun L(ar: String, en: String) = if (Lang.en) en else ar
private val EndRed = Color(0xFFE5484D)

/** Server feature flags. Release builds show doors only when the server says the route is live. */
object Caps {
    // bots / botsCompute: missing key = false. Hide Omar until capabilities.bots===true; never acquire until botsCompute.
    var live by mutableStateOf(false); var learn by mutableStateOf(false); var build by mutableStateOf(false); var forms by mutableStateOf(true)
    var bots by mutableStateOf(false); var botsCompute by mutableStateOf(false)
    private var loaded = false
    suspend fun load() { if (loaded) return; loaded = true
        Backend.capabilities()?.let { j ->
            live = j.optBoolean("live"); learn = j.optBoolean("learn"); build = j.optBoolean("build")
            forms = j.optBoolean("askForms", true)
            bots = j.optBoolean("bots") // missing → false
            botsCompute = j.optBoolean("botsCompute")
        } }
    /** 503 bots_offline from any /api/bots* — hide the section; never toast as connection error. */
    fun markBotsOffline() { bots = false; botsCompute = false }
}

object LiveCall { var open by mutableStateOf(false) }

/** Per-user flags from GET /api/me/flags; the server decides (no client email list). Naje Motion stays hidden until the server says motion=true. */
object UserFlags {
    var admin by mutableStateOf(false); var motion by mutableStateOf(false)
    private var forUid: String? = null
    suspend fun load() { val u = Backend.uid ?: run { admin = false; motion = false; forUid = null; return }; if (forUid == u) return
        runCatching { JSONObject(Backend.get("/api/me/flags")) }.onSuccess { j -> admin = j.optBoolean("admin"); motion = j.optBoolean("motion"); forUid = u } }
    /** Any request for the video type falls back to text when Motion is not allowed for this account. */
    fun type(t: String) = if (t == "video" && !motion) "text" else t
}
/** original = the raw speech-to-text line when Naje Lite corrected it (tap shows it). */
data class Caption(val role: String, val text: String, val original: String? = null)

/** Voices from MASTER_PLAN §J. The id is what the server maps to a voice; the name is what people see. */
val LiveVoices = listOf("sanad" to "سَند", "layan" to "ليان", "noor" to "نور", "joud" to "جود")

/** Call personas (same ids as the web live overlay; the server adds the matching instructions). */
val LivePersonas get() = listOf(
    "assistant" to L("مساعد", "Assistant"), "storyteller" to L("راوي", "Storyteller"), "kids_story" to L("وقت القصة · أطفال", "Story time · kids"),
    "kids_trivia" to L("تريفيا · أطفال", "Trivia · kids"), "meditation" to L("تأمل", "Meditation"), "therapist" to L("مستمع داعم", "Supportive listener"),
    "doctor" to L("شرح صحي", "Health explainer"), "conspiracy" to L("نظريات للتسلية", "Fun theories"))

/**
 * One call. Protocol (ANDROID_CONTRACTS.md §Live):
 *  client → {"type":"start","voice","lang"} then binary PCM16 16 kHz mono 20 ms frames; {"type":"mute","on"}; {"type":"end"}
 *  server → {"type":"ready"} · binary PCM16 24 kHz · {"type":"caption","role":"user|naje","text","final"} · {"type":"interrupted"}
 *           {"type":"meter","seconds","points"} · {"type":"low_balance"} · {"type":"ending","reason"} · {"type":"error","message"}
 */
class LiveSession(private val ctx: Context, private val scope: CoroutineScope) {
    var status by mutableStateOf("connecting"); var muted by mutableStateOf(false)
    var inLevel by mutableFloatStateOf(0f); var outLevel by mutableFloatStateOf(0f)
    var seconds by mutableIntStateOf(0); var points by mutableDoubleStateOf(0.0); var low by mutableStateOf(false)
    /** Server estimate (t424u): approximate points per minute from the live meter, and the stop payload. */
    var perMinute by mutableDoubleStateOf(0.0); var insufficient by mutableStateOf<Insufficient?>(null)
    var error by mutableStateOf<String?>(null); private var metered = false
    val captions = mutableStateListOf<Caption>()
    private var ws: WebSocket? = null; private var rec: AudioRecord? = null; private var track: AudioTrack? = null
    private val play = Channel<ByteArray>(64); private var jobs = mutableListOf<Job>()
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focus: AudioFocusRequest? = null

    private var retries = 0; private var lastVoice = ""; private var lastPersona = "assistant"
    var camera by mutableStateOf(false)
    fun start(voice: String, persona: String = "assistant") {
        lastVoice = voice; lastPersona = persona
        jobs += scope.launch(Dispatchers.IO) {
            runCatching {
                ws = Backend.socket("/api/live", object : WebSocketListener() {
                    override fun onOpen(w: WebSocket, r: Response) { w.send(JSONObject().put("type", "start").put("voice", voice).put("persona", persona).put("lang", if (Lang.en) "en" else "ar").toString()) }
                    override fun onMessage(w: WebSocket, b: ByteString) { val a = b.toByteArray(); outLevel = rms(a); if (status != "ended") status = "speaking"; play.trySend(a) }
                    override fun onMessage(w: WebSocket, t: String) { val j = runCatching { JSONObject(t) }.getOrNull() ?: return; onEvent(j) }
                    override fun onFailure(w: WebSocket, e: Throwable, r: Response?) {
                        // A dropped network mid-call: one quiet reconnect (new metered session) before giving up.
                        if (status in listOf("listening", "speaking") && retries < 1 && r == null) { retries++; status = "reconnecting"; ws = null
                            scope.launch { delay(1500); if (status == "reconnecting") start(lastVoice, lastPersona) }; return }
                        if (status != "ended") { error = if (r?.code == 404) L("المكالمات المباشرة مش متاحة لسا.", "Live calls aren't available yet.") else L("انقطع الاتصال بالمكالمة.", "The call dropped."); stop() } }
                    override fun onClosed(w: WebSocket, c: Int, r: String) { stop() }
                })
            }.onFailure { error = L("ما قدرنا نبدأ المكالمة.", "Couldn't start the call."); stop() }
        }
        jobs += scope.launch {
            delay(12_000)
            if (status == "connecting") {
                error = L("المكالمة ما اتصلت — السيرفر ما رد. سكّر وجرّب كمان مرة.", "Call didn't connect — server never answered. Close and try again.")
                stop()
            }
        }
    }

    private fun onEvent(j: JSONObject) { when (j.optString("type")) {
        "ready" -> { perMinute = j.optDouble("points_per_minute", 0.0).takeIf { !it.isNaN() } ?: 0.0; status = "listening"; if (rec == null) startAudio() }
        "caption" -> { val role = j.optString("role"); val text = j.optString("text"); val last = captions.lastOrNull()
            if (last != null && last.role == role && !j.optBoolean("new")) captions[captions.lastIndex] = Caption(role, if (j.optBoolean("delta")) last.text + text else text) else captions.add(Caption(role, text)) }
        "interrupted" -> { while (play.tryReceive().isSuccess) {}; track?.run { pause(); flush(); play() }; status = "listening"; outLevel = 0f }
        "turn_complete" -> { status = "listening"; outLevel = 0f; correctLastUser() }
        "meter" -> { seconds = j.optInt("seconds", seconds); points = j.optDouble("points", points); metered = true }
        "low_balance" -> { low = true; Insufficient.parse(j)?.let { insufficient = it; PayGate.reason = it } }
        "ending", "error" -> { if (j.optString("type") == "error") error = brand(j.optString("message", L("صار خطأ.", "Something went wrong."))); stop() }
    } }

    @SuppressLint("MissingPermission")
    private fun startAudio() {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { error = L("ناجي محتاج المايك عشان يسمعك.", "NAJE needs the microphone to hear you."); stop(); return }
        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).build().also { am.requestAudioFocus(it) }
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        val inMin = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val r = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(inMin, 3200)); rec = r
        if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(r.audioSessionId)?.enabled = true
        if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(r.audioSessionId)?.enabled = true
        if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(r.audioSessionId)?.enabled = true
        val outMin = AudioTrack.getMinBufferSize(24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(maxOf(outMin, 24000 * 2 / 10)).setTransferMode(AudioTrack.MODE_STREAM).build(); track = t
        r.startRecording(); t.play()
        jobs += scope.launch(Dispatchers.IO) { val buf = ByteArray(640)   // 20 ms @ 16 kHz PCM16
            while (isActive && status != "ended") { val n = r.read(buf, 0, buf.size); if (n <= 0) continue
                inLevel = if (muted) 0f else rms(buf); if (!muted) ws?.send(buf.copyOf(n).toByteString()) } }
        jobs += scope.launch(Dispatchers.IO) { for (a in play) { if (status == "ended") break; t.write(a, 0, a.size) } }
        jobs += scope.launch { while (isActive && status != "ended") { delay(1000); seconds++; if (!metered && perMinute > 0) points = seconds / 60.0 * perMinute /* server rate until the first real meter */ } }
    }

    /** Type instead of talking (web parity): the server forwards it as a user turn. */
    fun sendText(t: String) { val x = t.trim(); if (x.isEmpty() || ws == null) return
        ws?.send(JSONObject().put("type", "text").put("text", x.take(2000)).toString()); captions.add(Caption("user", x)) }
    /** f18: the user's finished line goes through Naje Lite once (metered /v1/live/correct); a fixed line keeps its original for a tap. */
    private fun correctLastUser() { val i = captions.indexOfLast { it.role == "user" }; if (i < 0) return; val c = captions[i]; if (c.original != null || c.text.length < 3) return
        val ctxArr = org.json.JSONArray().apply { captions.takeLast(6).forEach { put(JSONObject().put("role", it.role).put("text", it.text)) } }
        scope.launch { runCatching { Backend.v1("/live/correct", JSONObject().put("text", c.text).put("context", ctxArr)) }.getOrNull()?.let { j ->
            if (j.optBoolean("changed")) { val k = captions.indexOf(c); if (k >= 0) captions[k] = c.copy(text = j.optString("text", c.text), original = c.text) } } } }
    /** f25: one JPEG frame (≤1 fps) from the camera; the server meters it as video input. */
    fun sendImage(b64: String) { if (status in listOf("listening", "speaking")) ws?.send(JSONObject().put("type", "image").put("data", b64).put("mime_type", "image/jpeg").toString()) }
    fun toggleMute() { muted = !muted; ws?.send(JSONObject().put("type", "mute").put("on", muted).toString()) }

    fun stop() { if (status == "ended") return; status = "ended"
        runCatching { ws?.send(JSONObject().put("type", "end").toString()); ws?.close(1000, "bye") }
        runCatching { rec?.stop(); rec?.release() }; runCatching { track?.pause(); track?.flush(); track?.release() }
        runCatching { focus?.let { am.abandonAudioFocusRequest(it) }; am.mode = AudioManager.MODE_NORMAL }
        play.close(); jobs.forEach { it.cancel() } }

    private fun rms(a: ByteArray): Float { var s = 0.0; var i = 0; var n = 0
        while (i + 1 < a.size) { val v = ((a[i + 1].toInt() shl 8) or (a[i].toInt() and 0xff)).toShort() / 32768.0; s += v * v; i += 4; n++ }
        return if (n == 0) 0f else sqrt(s / n).toFloat().times(4f).coerceIn(0f, 1f) }
}

/** Empty composer → call button: a three-bar waveform glyph whose bars idle-sway. */
/** §B2 empty-composer state: an ink «كلّمني» pill with a still waveform glyph. Opens the live call. */
@Composable fun LiveCallButton(size: Dp = 40.dp) {
    Row(Modifier.height(size).pressScale(.97f).clip(CircleShape).background(Ink).clickable { LiveCall.open = true }.padding(horizontal = 14.dp)
        .semantics { contentDescription = L("مكالمة مباشرة مع ناجي", "Live call with NAJE") }, verticalAlignment = Alignment.CenterVertically) {
        val c = Paper
        Canvas(Modifier.size(16.dp)) { val w = this.size.width; val h = this.size.height
            listOf(.45f, .9f, .6f).forEachIndexed { i, k -> val x = w * (.2f + .3f * i); drawLine(c, Offset(x, h / 2 - h * k / 2), Offset(x, h / 2 + h * k / 2), 2.dp.toPx(), StrokeCap.Round) } }
        Spacer(Modifier.width(6.dp)); Text(L("تكلم", "Talk"), color = c, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** The NAJE Orb: a soft disc that swells with NAJE's voice and ripples with yours. */
@Composable fun NajeOrb(status: String, inLevel: Float, outLevel: Float, size: Dp = 200.dp) {
    val calm = reducedMotion(); val t = rememberInfiniteTransition(label = "orb")
    val idle by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "idle")
    val out by animateFloatAsState(outLevel, tween(120), label = "out"); val inl by animateFloatAsState(inLevel, tween(90), label = "in")
    val accent = Accent; val ink = Ink; val field = Field
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "spin")
    val paper = Paper
    Canvas(Modifier.size(size)) { val r0 = this.size.minDimension / 2 * .56f; val c = center
        val r = r0 * (1f + (if (calm) 0f else idle * .025f) + (if (status == "speaking") out * .18f else 0f))
        // your voice: two thin rings that open outward with mic level
        if (status == "listening" && inl > .03f) for (k in 1..2) drawCircle(ink.copy(alpha = (.22f - k * .07f) * (inl * 2).coerceAtMost(1f)), r * (1f + k * .13f + inl * .1f), c, style = Stroke(1.25.dp.toPx()))
        // NAJE's voice: a halo that swells with output
        if (status == "speaking") drawCircle(ink.copy(alpha = .07f + out * .1f), r * (1.18f + out * .12f), c)
        drawCircle(if (status == "muted") ink.copy(alpha = .35f) else ink, r, c)
        // a slow travelling light inside the disc, so it reads as a lit object, not a flat dot
        val a = Math.toRadians(if (calm) 225.0 else spin.toDouble()); val lx = c.x + (r * .38f * kotlin.math.cos(a)).toFloat(); val ly = c.y + (r * .38f * kotlin.math.sin(a)).toFloat()
        drawCircle(Brush.radialGradient(listOf(paper.copy(alpha = .28f), Color.Transparent), Offset(lx, ly), r * .75f), r, c)
        drawCircle(accent.copy(alpha = .0f), r, c)
        if (status == "connecting" || status == "idle" || status == "reconnecting") drawArc(ink.copy(alpha = .35f), spin * 2, 60f, false, Offset(c.x - r * 1.16f, c.y - r * 1.16f), androidx.compose.ui.geometry.Size(r * 2.32f, r * 2.32f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

private var s0: LiveSession? = null
/** Full-screen call. Foreground-only in v1: leaving the screen ends the call. */
@Composable fun LiveCallScreen(preview: Boolean = false, close: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var voice by remember { mutableStateOf(LiveVoices[0].first) }
    var persona by remember { mutableStateOf(if (preview) "kids_story" else Prefs.livePersona(ctx)) }
    var asked by remember { mutableStateOf(preview) }
    var granted by remember { mutableStateOf(preview || ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
    var camOk by remember { mutableStateOf(preview || ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> camOk = ok; if (ok) s0?.camera = true }
    val s = remember { LiveSession(ctx, scope).apply { if (preview) { val st = PreviewFlags.sub.takeIf { it in listOf("connecting", "listening", "speaking", "muted", "reconnecting", "camera") } ?: "speaking"
        status = if (st == "muted" || st == "camera") "listening" else st; muted = st == "muted"; camera = st == "camera"
        outLevel = if (st == "speaking") .55f else 0f; inLevel = if (st == "listening" || st == "camera") .5f else 0f
        if (st != "connecting") { seconds = 134; points = 1.34 /* sample data, preview only */
            captions.add(Caption("user", "ناجي، ساعدني أرتّب يومي بكرة", original = "ناجي ساعدني أرتب يومي بكره"))
            if (st != "listening") captions.add(Caption("naje", "أكيد. خلّينا نبدأ بالأهم: شو أول موعد عندك الصبح؟")) } } } }
    // DETAILS #191 — captions on by default when system captions are enabled
    val sysCaptions = remember {
        runCatching {
            val cm = ctx.getSystemService(android.content.Context.CAPTIONING_SERVICE) as? android.view.accessibility.CaptioningManager
            cm?.isEnabled == true
        }.getOrDefault(true)
    }
    var showCaptions by remember { mutableStateOf(preview || sysCaptions) }
    SideEffect { s0 = s }
    var started by remember { mutableStateOf(preview && PreviewFlags.sub != "pick") }
    DisposableEffect(Unit) { onDispose { s.stop() } }
    val finish = { s.stop(); close() }
    Dialog(finish, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // Round 2 call screen: web-style quiet chrome · orb + one large live line · a single control dock.
        Column(Modifier.fillMaxSize().background(Paper).systemBarsPadding().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                WIconBtn(Icons.Outlined.KeyboardArrowDown, L("تصغير وإنهاء", "Close"), size = 36.dp, glyph = 22.dp, tint = Ink) { finish() }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(L("ناجي", "NAJE"), color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(if (!started || s.seconds == 0) L("بتنحسب حسب الاستهلاك الفعلي بالثانية", "Billed by actual use, per second")
                        else "%d:%02d  ·  %.1f %s".format(s.seconds / 60, s.seconds % 60, s.points, L("نقطة", "pt")), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                Box(Modifier.width(36.dp)) { if (s.low) Box(Modifier.size(8.dp).clip(CircleShape).background(EndRed).semantics { contentDescription = L("الرصيد قرب يخلص", "Balance almost out") }) }
            }
            s.insufficient?.let { ins -> InsufficientCard(ins, Modifier.padding(vertical = 6.dp)) }
            if (s.low && s.insufficient == null) Text(L("الرصيد قرب يخلص", "Balance is almost out"), color = EndRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(CircleShape).background(EndRed.copy(alpha = .08f)).padding(12.dp, 5.dp))
            Spacer(Modifier.weight(.5f))
            val small = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 720
            androidx.compose.animation.AnimatedVisibility(started && s.camera) {
                LiveCameraTile({ s.sendImage(it) }, Modifier.padding(bottom = 12.dp).fillMaxWidth(.62f).aspectRatio(3f / 4f), preview) }
            NajeOrb(if (started) (if (s.muted) "muted" else s.status) else "idle", if (s.muted) 0f else s.inLevel, s.outLevel, size = if (s.camera) 96.dp else if (small) (if (started) 180.dp else 132.dp) else 220.dp)
            val stateLine = when { s.error != null -> s.error!!; !started -> L("اختار صوت ناجي وشخصيته", "Pick NAJE's voice and persona"); s.status == "connecting" -> L("عم يتّصل…", "Connecting…"); s.status == "reconnecting" -> L("الشبكة قطعت، عم نرجع نوصل…", "Network dropped, reconnecting…"); s.status == "speaking" -> L("ناجي عم يحكي", "NAJE is speaking"); s.status == "ended" -> L("خلصت المكالمة", "Call ended"); s.muted -> L("المايك مسكّر", "Mic is off"); else -> L("ناجي سامعك", "NAJE is listening") }
            Text(stateLine, color = if (s.error != null) EndRed else Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
            // Live line: the newest caption, large and centred (previous turn small above it). Captions toggle in the dock.
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 18.dp), contentAlignment = Alignment.TopCenter) {
                if (started && showCaptions && s.captions.isNotEmpty()) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val last = s.captions.last(); val prev = s.captions.getOrNull(s.captions.lastIndex - 1)
                    if (prev != null) Text(prev.text, color = Muted, fontSize = 13.sp, lineHeight = 20.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    var showOrig by remember(last) { mutableStateOf(false) }
                    Text(if (showOrig) last.original ?: last.text else last.text, color = if (last.role == "naje") Ink else Muted, fontSize = 19.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium, maxLines = 5,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.animateContentSize().then(if (last.original != null) Modifier.clickable { showOrig = !showOrig } else Modifier))
                    if (last.original != null) Text(if (showOrig) L("هاد اللي انسمع · اضغط للتصحيح", "As heard · tap for the fix") else L("ناجي صحّح كلمة · اضغط للأصل", "NAJE fixed a word · tap for the original"),
                        color = W.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
                if (!started) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(L("الصوت", "Voice"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.padding(top = 6.dp).clip(CircleShape).background(W.zinc100).padding(3.dp)) { LiveVoices.forEach { (id, name) ->
                        Text(name, color = if (voice == id) W.inverse else W.icon, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(CircleShape).background(if (voice == id) W.ink else Color.Transparent).clickable { voice = id }.padding(16.dp, 7.dp)) } }
                    Text(L("الشخصية", "Persona"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
                    Row(Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { LivePersonas.forEach { (id, name) ->
                        val on = persona == id
                        Text(name, color = if (on) W.inverse else W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(CircleShape).background(if (on) W.ink else W.canvas).border(1.dp, if (on) W.ink else W.line, CircleShape)
                                .clickable { persona = id; Prefs.setLivePersona(ctx, id) }.padding(12.dp, 7.dp)) } }
                }
            }
            if (started && s.status != "ended") { var typed by remember { mutableStateOf("") }
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(CircleShape).border(1.dp, W.line, CircleShape).background(W.canvas).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.text.BasicTextField(typed, { typed = it }, Modifier.weight(1f).padding(vertical = 12.dp), singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp, fontFamily = Cairo), cursorBrush = androidx.compose.ui.graphics.SolidColor(Ink)) { inner ->
                        if (typed.isEmpty()) Text(L("اكتب لناجي بدل ما تحكي…", "Type to NAJE instead…"), color = Muted, fontSize = 14.sp); inner() }
                    Box(Modifier.size(36.dp).clip(CircleShape).background(if (typed.isNotBlank()) W.ink else W.zinc100).clickable(enabled = typed.isNotBlank()) { s.sendText(typed); typed = "" }
                        .semantics { contentDescription = L("إرسال", "Send") }, contentAlignment = Alignment.Center) {
                        Icon(LuArrowUp, null, Modifier.size(18.dp), tint = if (typed.isNotBlank()) W.inverse else W.muted) } } }
            if (!granted && asked) Text(L("المكالمة بدها إذن المايك. فعّله من الإعدادات.", "Calls need microphone access. Turn it on in Settings."), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
            if (!started) {
                Box(Modifier.fillMaxWidth().height(54.dp).clip(CircleShape).background(W.ink).clickable { if (!granted) perm.launch(Manifest.permission.RECORD_AUDIO) else { started = true; s.start(voice, persona) } }, contentAlignment = Alignment.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(NajeCallWave, null, Modifier.size(18.dp), tint = W.inverse); Spacer(Modifier.width(8.dp))
                        Text(if (granted) L("ابدأ المكالمة", "Start call") else L("اسمح بالمايك وابدأ", "Allow mic and start"), color = W.inverse, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) } }
                Text(L("ناجي بيستخدم المايك وقت المكالمة بس، وما بنخزّن صوتك.", "NAJE uses the mic only during the call. Your voice isn't stored."), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp, bottom = 40.dp))
            } else Row(Modifier.padding(bottom = 16.dp).clip(CircleShape).background(W.zinc100).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                @Composable fun Dock(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, on: Boolean, bg: Color? = null, tint: Color? = null, click: () -> Unit) =
                    Box(Modifier.size(56.dp).clip(CircleShape).background(bg ?: if (on) W.ink else W.canvas).clickable(onClick = click).semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
                        Icon(icon, null, Modifier.size(22.dp), tint = tint ?: if (on) W.inverse else W.ink) }
                Dock(Icons.Outlined.ClosedCaption, if (showCaptions) L("إخفاء الكلام المكتوب", "Hide captions") else L("إظهار الكلام المكتوب", "Show captions"), showCaptions) { showCaptions = !showCaptions }
                Dock(if (s.camera) Icons.Outlined.VideocamOff else Icons.Outlined.Videocam, if (s.camera) L("سكّر الكاميرا", "Camera off") else L("افتح الكاميرا", "Camera on"), s.camera) {
                    if (s.camera) s.camera = false else if (camOk) s.camera = true else camPerm.launch(Manifest.permission.CAMERA) }
                Dock(if (s.muted) Icons.Outlined.MicOff else Icons.Outlined.Mic, if (s.muted) L("شغّل المايك", "Unmute") else L("سكّر المايك", "Mute"), s.muted) { s.toggleMute() }
                Dock(Icons.Outlined.CallEnd, L("إنهاء المكالمة", "End call"), false, bg = EndRed, tint = Color.White) { finish() }
            }
        }
    }
    LaunchedEffect(granted, asked) { if (granted && asked && !started && !preview) { started = true; s.start(voice, persona) } }
}
