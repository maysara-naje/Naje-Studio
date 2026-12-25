package com.qelva.naje

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private fun bt(ar: String, en: String) = Loc.pick(ar, en)
private fun nums(v: Double): String {
    val s = if (v % 1.0 == 0.0) v.toLong().toString() else String.format(java.util.Locale.US, "%.1f", v)
    return if (!Lang.rtl) s else s.map { if (it in '0'..'9') ('٠' + (it - '0')) else if (it == '.') '٫' else it }.joinToString("")
}
private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

// ───────────────────────── Brief loop (Core ↔ Lite) ─────────────────────────

data class BriefQuestion(val id: String, val text: String, val options: List<String>, val multi: Boolean, val allowCustom: Boolean, val kind: String = "question")
data class BriefState(val id: String, val status: String, val message: String, val questions: List<BriefQuestion>, val summary: String, val quote: JSONObject?, val reaction: String? = null, val computerSessionId: String? = null)

/** /v1/brand/brief and /v1/brand/brief/answer. A server without them answers 404: callers fall back to the old quote → jobs flow. */
object BrandBriefApi {
    class Unsupported : Exception("brief_unsupported")
    /** null = not probed yet; false once the server showed it has no brief route. */
    var supported by mutableStateOf<Boolean?>(null)

    fun parse(j: JSONObject): BriefState {
        val qs = j.optJSONArray("questions").objects().mapIndexed { i, q ->
            val opts = q.optJSONArray("options")?.let { a -> (0 until a.length()).mapNotNull { k -> a.opt(k)?.let { o -> if (o is JSONObject) o.optString("label").ifBlank { o.optString("text") } else o.toString() }?.takeIf { s -> s.isNotBlank() && s != "null" } } } ?: emptyList()
            BriefQuestion(q.optString("id").ifBlank { "q${i + 1}" }, q.optString("text").ifBlank { q.optString("question") }, opts, q.optBoolean("multi", false), q.optBoolean("allow_custom", q.optBoolean("allowCustom", true)), q.optString("kind").ifBlank { "question" })
        }.filter { it.text.isNotBlank() }
        val sum = j.opt("summary").let { s -> if (s is JSONObject) s.optString("text").ifBlank { s.optString("summary") }.ifBlank { s.toString() } else if (s == null || s == JSONObject.NULL) "" else s.toString() }
        return BriefState(j.optString("brief_id"), j.optString("status", if (qs.isNotEmpty()) "asking" else "ready"), (j.optString("reply").takeIf { it.isNotBlank() && it != "null" } ?: j.optString("message").takeIf { it != "null" }).orEmpty(), qs, sum, j.optJSONObject("quote"),
            j.optString("reaction").takeIf { it.isNotBlank() && it != "null" }, extractComputerSessionId(j))
    }

    suspend fun start(chatId: String, text: String, attachments: JSONArray, studio: JSONObject?, textModel: String, imageModel: String, najeComputer: Boolean = false): BriefState {
        val body = JSONObject().put("chat_id", chatId).put("text", text).put("attachments", attachments).put("text_model", textModel).put("image_model", imageModel)
        studio?.let { body.put("studio", it) }
        if (najeComputer) body.put("najeComputer", true)
        val j = try { Backend.v1("/brand/brief", body) } catch (e: ApiError) {
            if (e.code == 404 || e.code == 405 || e.code == 501) { supported = false; throw Unsupported() }; throw e
        } catch (e: org.json.JSONException) { supported = false; throw Unsupported() }
        if (!j.has("brief_id") && !j.has("status")) { supported = false; throw Unsupported() }
        supported = true
        return parse(j)
    }

    suspend fun answer(briefId: String, chatId: String, answers: JSONObject?, text: String?, skipRemaining: Boolean = false, najeComputer: Boolean = false): BriefState {
        val body = JSONObject().put("brief_id", briefId).put("chat_id", chatId)
        if (skipRemaining) body.put("skip_remaining", true)
        if (answers != null && answers.length() > 0) body.put("answers", answers)
        if (!text.isNullOrBlank()) body.put("text", text)
        if (najeComputer) body.put("najeComputer", true)
        return parse(Backend.v1("/brand/brief/answer", body))
    }
}

private val feedIds = java.util.concurrent.atomic.AtomicLong(1)
/** One entry of a Brand chat before a job exists: what the user sent and what Naje asked back. */
sealed class BrandFeed {
    val key: Long = feedIds.getAndIncrement()
    val born: Long = android.os.SystemClock.uptimeMillis()
    /** A user message. [reaction] = Naje's emoji tapback on it (server `reaction`), shown on the bubble and saved with the chat. */
    sealed class UserMsg : BrandFeed() { var reaction by mutableStateOf<String?>(null) }
    class UserText(val text: String, val thumbs: List<ByteArray> = emptyList(), val files: List<String> = emptyList()) : UserMsg()
    class UserStudio(val chips: List<String>, val thumbs: List<ByteArray>, val text: String) : UserMsg()
    class UserAnswer(val chips: List<String>, val text: String) : UserMsg()
    class Lite(val text: String, val computerSessionId: String? = null) : BrandFeed()
    class Ask(val questions: List<BriefQuestion>) : BrandFeed() {
        var answered by mutableStateOf(false)
        val picks = mutableStateMapOf<String, Set<String>>()
        val custom = mutableStateMapOf<String, String>()
        fun hasAnswer() = questions.any { !picks[it.id].isNullOrEmpty() || !custom[it.id].isNullOrBlank() }
    }
    class Ready(val summary: String, val quote: JSONObject?) : BrandFeed() {
        var stale by mutableStateOf(false)
        var started by mutableStateOf(false)
        /** Server job created from this brief (set on confirm). Persisted so a restart never re-enables «start» for the same brief. */
        var jobId by mutableStateOf<String?>(null)
    }
    class Note(val text: String) : BrandFeed()
}

/** Per Brand chat: the header tab, the embedded studio form, the whole conversation and the brief in progress. Survives tab switches and (via [BrandStore]) app restarts. */
class BrandSession(val chatId: String) {
    val createdAt = android.os.SystemClock.uptimeMillis()
    var tab by mutableStateOf("chat")
    val form = CreativeFormState()
    val feed = mutableStateListOf<BrandFeed>()
    var brief by mutableStateOf<BriefState?>(null)
    var briefText by mutableStateOf("")
    var restoredTalk: List<ConvMsg> = emptyList()
    var restoredReacts: Map<String, String> = emptyMap()
    var restoredJobId: String? = null
}
object BrandSessions {
    private val m = HashMap<String, BrandSession>()
    fun get(ctx: Context?, id: String): BrandSession = m.getOrPut(id) { (if (ctx != null) BrandStore.load(ctx, id) else null) ?: BrandSession(id) }
    fun drop(id: String) { m.remove(id) }
    fun newId() = "brand_" + java.util.UUID.randomUUID().toString().take(12)
}

/** Whole conversation per chat, saved as JSON in filesDir/brand_chats (the job itself is re-fetched from the server by id). */
/** A Brand chat picked from the side drawer, opened by BrandStudio. */
object BrandOpen { var pending by androidx.compose.runtime.mutableStateOf<String?>(null) }

object BrandStore {
    private fun dir(ctx: Context) = java.io.File(ctx.filesDir, "brand_chats").apply { mkdirs() }
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("brand_chats", Context.MODE_PRIVATE)
    class Entry(val id: String, val title: String, val at: Long)
    fun delete(ctx: Context, id: String) { java.io.File(dir(ctx), "$id.json").delete(); if (prefs(ctx).getString("last", null) == id) clearLast(ctx) }
    /** Saved chats, newest first, titled by the first thing the user said. */
    fun list(ctx: Context): List<Entry> = (dir(ctx).listFiles() ?: emptyArray()).filter { it.name.endsWith(".json") }.sortedByDescending { it.lastModified() }.take(30).map { f ->
        val title = runCatching {
            val feed = JSONObject(f.readText()).optJSONArray("feed").objects()
            val u = feed.firstOrNull { it.optString("t") == "ut" || it.optString("t") == "us" }
            when (u?.optString("t")) { "ut" -> u.optString("text"); "us" -> strs(u.optJSONArray("chips")).take(3).joinToString(" · "); else -> "" }
        }.getOrDefault("").replace('\n', ' ').trim().take(60)
        Entry(f.nameWithoutExtension, title.ifBlank { bt("دردشة بدون عنوان", "Untitled chat") }, f.lastModified()) }
    fun clearLast(ctx: Context) { prefs(ctx).edit().remove("last").apply() }
    /** Sign-out wipe: the previous account's on-device brand chats must not leak. */
    fun clearAll(ctx: Context) {
        runCatching { dir(ctx).listFiles()?.forEach { if (it.name.endsWith(".json")) it.delete() } }
        prefs(ctx).edit().clear().apply()
    }
    fun lastId(ctx: Context): String? = prefs(ctx).getString("last", null)?.takeIf { java.io.File(dir(ctx), "$it.json").exists() }
    private fun b64(b: ByteArray) = android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP)
    private fun strs(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }
    private fun thumbs(a: JSONArray?) = strs(a).mapNotNull { runCatching { android.util.Base64.decode(it, 0) }.getOrNull() }

    fun snapshot(s: BrandSession, talk: List<ConvMsg>, reacts: Map<String, String>, jobId: String?): String {
        val feed = JSONArray()
        s.feed.forEach { f ->
            val o = JSONObject()
            when (f) {
                is BrandFeed.UserText -> o.put("t", "ut").put("text", f.text).put("thumbs", JSONArray(f.thumbs.map { b64(it) })).put("files", JSONArray(f.files)).put("r", f.reaction ?: JSONObject.NULL)
                is BrandFeed.UserStudio -> o.put("t", "us").put("text", f.text).put("chips", JSONArray(f.chips)).put("thumbs", JSONArray(f.thumbs.map { b64(it) })).put("r", f.reaction ?: JSONObject.NULL)
                is BrandFeed.UserAnswer -> o.put("t", "ua").put("text", f.text).put("chips", JSONArray(f.chips)).put("r", f.reaction ?: JSONObject.NULL)
                is BrandFeed.Lite -> o.put("t", "l").put("text", f.text).apply { f.computerSessionId?.let { put("csid", it) } }
                is BrandFeed.Note -> o.put("t", "n").put("text", f.text)
                is BrandFeed.Ask -> o.put("t", "a").put("answered", f.answered).put("q", JSONArray(f.questions.map { q ->
                    JSONObject().put("id", q.id).put("text", q.text).put("options", JSONArray(q.options)).put("multi", q.multi).put("allow_custom", q.allowCustom).put("kind", q.kind) }))
                    .put("picks", JSONObject().also { po -> f.picks.forEach { (k, v) -> po.put(k, JSONArray(v.toList())) } }).put("custom", JSONObject(f.custom.toMap()))
                is BrandFeed.Ready -> o.put("t", "r").put("summary", f.summary).put("quote", f.quote ?: JSONObject.NULL).put("stale", f.stale).put("started", f.started).put("jobId", f.jobId ?: JSONObject.NULL)
            }
            feed.put(o)
        }
        val root = JSONObject().put("v", 1).put("feed", feed).put("briefText", s.briefText).put("jobId", jobId ?: JSONObject.NULL)
            .put("talk", JSONArray(talk.map { JSONObject().put("who", it.who).put("text", it.text).put("at", it.at).put("tone", it.tone ?: JSONObject.NULL).put("key", it.key ?: JSONObject.NULL) }))
            .put("reacts", JSONObject(reacts))
        s.brief?.let { b -> root.put("brief", JSONObject().put("id", b.id).put("status", b.status).put("message", b.message).put("summary", b.summary).put("quote", b.quote ?: JSONObject.NULL)) }
        return root.toString()
    }
    fun write(ctx: Context, id: String, json: String) = runCatching {
        java.io.File(dir(ctx), "$id.json").writeText(json); prefs(ctx).edit().putString("last", id).apply()
        dir(ctx).listFiles()?.sortedByDescending { it.lastModified() }?.drop(30)?.forEach { it.delete() }   // keep the newest 30 chats
    }
    fun load(ctx: Context, id: String): BrandSession? = runCatching {
        val f = java.io.File(dir(ctx), "$id.json"); if (!f.exists()) return null
        val root = JSONObject(f.readText()); val s = BrandSession(id)
        root.optJSONArray("feed").objects().forEach { o ->
            val r = o.optString("r").takeIf { it.isNotBlank() && it != "null" }
            val item: BrandFeed? = when (o.optString("t")) {
                "ut" -> BrandFeed.UserText(o.optString("text"), thumbs(o.optJSONArray("thumbs")), strs(o.optJSONArray("files"))).also { it.reaction = r }
                "us" -> BrandFeed.UserStudio(strs(o.optJSONArray("chips")), thumbs(o.optJSONArray("thumbs")), o.optString("text")).also { it.reaction = r }
                "ua" -> BrandFeed.UserAnswer(strs(o.optJSONArray("chips")), o.optString("text")).also { it.reaction = r }
                "l" -> BrandFeed.Lite(o.optString("text"), o.optString("csid").takeIf { it.isNotBlank() && it != "null" })
                "n" -> BrandFeed.Note(o.optString("text"))
                "a" -> BrandFeed.Ask(o.optJSONArray("q").objects().map { q -> BriefQuestion(q.optString("id"), q.optString("text"), strs(q.optJSONArray("options")), q.optBoolean("multi"), q.optBoolean("allow_custom", true), q.optString("kind").ifBlank { "question" }) }).also { a ->
                    a.answered = o.optBoolean("answered")
                    o.optJSONObject("picks")?.let { po -> po.keys().forEach { k -> a.picks[k] = strs(po.optJSONArray(k)).toSet() } }
                    o.optJSONObject("custom")?.let { co -> co.keys().forEach { k -> a.custom[k] = co.optString(k) } } }
                "r" -> BrandFeed.Ready(o.optString("summary"), o.optJSONObject("quote")).also { it.stale = o.optBoolean("stale"); it.started = o.optBoolean("started"); it.jobId = o.optString("jobId").takeIf { j -> j.isNotBlank() && j != "null" } }
                else -> null
            }
            item?.let { s.feed.add(it) }
        }
        s.briefText = root.optString("briefText")
        s.restoredJobId = root.optString("jobId").takeIf { it.isNotBlank() && it != "null" }
        s.restoredTalk = root.optJSONArray("talk").objects().map { ConvMsg(it.optString("who"), it.optString("text"), it.optLong("at"), it.optString("tone").takeIf { t -> t.isNotBlank() && t != "null" }, it.optString("key").takeIf { t -> t.isNotBlank() && t != "null" }) }
        s.restoredReacts = root.optJSONObject("reacts")?.let { ro -> ro.keys().asSequence().associateWith { k -> ro.optString(k) } } ?: emptyMap()
        root.optJSONObject("brief")?.let { b -> s.brief = BriefState(b.optString("id"), b.optString("status"), b.optString("message"), emptyList(), b.optString("summary"), b.optJSONObject("quote")) }
        s
    }.getOrNull()
}

/** answers → JSON for /brief/answer; also the chips shown as the user's reply. */
fun BrandFeed.Ask.collect(): Pair<JSONObject, List<String>> {
    val o = JSONObject(); val chips = ArrayList<String>()
    questions.forEach { q ->
        val picked = picks[q.id].orEmpty().toList(); val extra = custom[q.id].orEmpty().trim()
        val all = (picked + listOfNotNull(extra.takeIf { it.isNotEmpty() }))
        if (all.isEmpty()) return@forEach
        if (q.multi) o.put(q.id, JSONArray(all)) else o.put(q.id, if (extra.isNotEmpty()) extra else picked.first())
        chips.addAll(if (q.multi) all else listOf(if (extra.isNotEmpty()) extra else picked.first()))
    }
    return o to chips
}

/** Chips summarising an embedded-studio request: type, format, audience, filled fields, traits, picture count. */
fun studioChips(ctx: Context, s: JSONObject): List<String> {
    val out = ArrayList<String>()
    val mode = s.optString("mode")
    out.add(creativeModeLabel(ctx, mode))
    creativeFormatLabel(ctx, mode, s.optString(if (mode == "logo") "logo_format" else "identity_format"))?.let { out.add(it) }
    s.optString("entity_type").takeIf { it.isNotBlank() }?.let { out.add(WebData.t(ctx, "creative.entity.$it", it)) }
    s.optString("logo_name").takeIf { it.isNotBlank() }?.let { out.add(it.take(26)) }
    val fl = s.optJSONArray("field_labels").objects()
    fl.take(6).forEach { f -> val v = f.optString("value").replace('\n', ' ').trim(); out.add(f.optString("label").take(18) + ": " + (if (v.length > 26) v.take(25) + "…" else v)) }
    if (fl.size > 6) out.add("+" + nums((fl.size - 6).toDouble()))
    val tr = s.optJSONArray("traits"); if (tr != null && tr.length() > 0) out.add((0 until minOf(3, tr.length())).joinToString("، ") { tr.optString(it) } + if (tr.length() > 3) " +" + nums((tr.length() - 3).toDouble()) else "")
    val im = s.optJSONArray("images"); if (im != null && im.length() > 0) out.add(bt("${nums(im.length().toDouble())} صور", "${im.length()} images"))
    return out
}

// ───────────────────────── Header: دردشة | استديو ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun BrandHeader(tab: String, onTab: (String) -> Unit, onBack: () -> Unit, hasChat: Boolean, canAct: Boolean, onNew: () -> Unit, onPast: () -> Unit, onClear: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val openDrawer = LocalOpenDrawer.current
    // Header height is its content (min 60dp): the row must NOT fillMaxSize —
    // inside a heightIn(min=) box that swallows the whole screen height and
    // leaves the studio/chat content below with zero height (blank Brand,
    // switch stranded mid-screen).
    Box(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 2.dp).background(Color.Transparent)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(start = 6.dp).floatingCircle(), contentAlignment = Alignment.Center) {
                WIconBtn(LuPanelRight, bt("القائمة الجانبية", "Open menu"), size = 40.dp, glyph = 20.dp, tint = W.ink) { openDrawer?.invoke() ?: onBack() }
            }
            BgHeaderIcon(section = "brand")
            Spacer(Modifier.weight(1f))
            // top-left: new chat (same compose icon as the rest of the app) + three-dots chat menu
            val actionMod = Modifier.floatingCircle()
            if (hasChat) Box(actionMod, contentAlignment = Alignment.Center) {
                WIconBtn(LuNewChat, bt("دردشة جديدة", "New chat"), size = 40.dp, glyph = 20.dp, tint = if (canAct) (if (IsDark) Color.White else W.zinc700) else W.muted.copy(alpha = .5f)) { if (canAct) onNew() }
            }
            Spacer(Modifier.width(4.dp))
            Box {
                Box(actionMod, contentAlignment = Alignment.Center) {
                    WIconBtn(LuEllipsisVertical, bt("خيارات المحادثة", "Chat options"), size = 40.dp, glyph = 20.dp, tint = if (IsDark) Color.White else W.zinc700, active = menu) { menu = true }
                }
                DropdownMenu(menu, { menu = false }, containerColor = if (IsDark) Color(0xFF212121) else W.canvas, shape = RoundedCornerShape(16.dp), shadowElevation = if (IsDark) 0.dp else 6.dp) {
                    @Composable fun row(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean = true, danger: Boolean = false, go: () -> Unit) =
                        DropdownMenuItem({ Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = if (!enabled) W.muted.copy(alpha = .5f) else if (danger) W.rose else W.ink) },
                            { menu = false; go() }, enabled = enabled, leadingIcon = { Icon(icon, null, Modifier.size(18.dp), tint = if (!enabled) W.muted.copy(alpha = .5f) else if (danger) W.rose else W.zinc700) })
                    row(LuNewChat, bt("دردشة جديدة", "New chat"), hasChat && canAct, go = onNew)
                    row(LuHistory, bt("الدردشات السابقة", "Past chats"), go = onPast)
                    row(LuTrash2, bt("مسح الدردشة", "Clear chat"), hasChat && canAct, danger = true, go = onClear)
                }
            }
        }
        BrandSwitch(tab, onTab, Modifier.align(Alignment.Center))
    }
}

/** Centered segmented switch: دردشة (default) | استديو. The pill glides between the two on a soft spring. Laid out LTR internally so the offset math is exact; Arabic reads chat on the right. */
@Composable fun BrandSwitch(tab: String, onTab: (String) -> Unit, modifier: Modifier = Modifier) {
    val view = rememberView()
    val still = LocalStill.current
    val segs = listOf(Triple("chat", Icons.Outlined.ChatBubbleOutline, bt("دردشة", "Chat")), Triple("studio", Icons.Outlined.Palette, bt("استديو", "Studio")))
    val ordered = if (!Lang.rtl) segs else segs.reversed()
    val w = 92.dp
    val idx = ordered.indexOfFirst { it.first == tab }.coerceAtLeast(0)
    val x by androidx.compose.animation.core.animateDpAsState(w * idx, if (still) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = .82f, stiffness = 480f), label = "brandPill")
    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
        Box(modifier.clip(CircleShape).background(Field).padding(3.dp)) {
            Box(Modifier.offset(x = x).size(w, 32.dp).clip(CircleShape).background(Tile).border(1.dp, Line, CircleShape))
            Row {
                ordered.forEach { (id, ic, label) ->
                    val on = tab == id
                    val tint by androidx.compose.animation.animateColorAsState(if (on) W.ink else W.muted, androidx.compose.animation.core.tween(200), label = "brandTint")
                    Row(Modifier.height(32.dp).width(w).clip(CircleShape)
                        .semantics { selected = on; role = androidx.compose.ui.semantics.Role.Tab; contentDescription = label }
                        .clickable { if (!on) { Haptic.segment(view); onTab(id) } }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(ic, null, Modifier.size(16.dp), tint = tint)
                        Text(label, Modifier.padding(start = 6.dp), color = tint, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Saved Brand chats, newest first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun BrandPastChats(list: List<BrandStore.Entry>, currentId: String, onOpen: (String) -> Unit, onDelete: (String) -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(onClose, containerColor = W.canvas) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(bt("الدردشات السابقة", "Past chats"), Modifier.padding(horizontal = 24.dp, vertical = 8.dp), color = W.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (list.isEmpty()) Text(bt("ما في دردشات محفوظة لسا.", "No saved chats yet."), Modifier.padding(horizontal = 24.dp, vertical = 12.dp), color = W.muted, fontSize = 13.sp)
            list.forEach { e ->
                Row(Modifier.fillMaxWidth().clickable { onOpen(e.id) }.padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.ChatBubbleOutline, null, Modifier.size(18.dp), tint = W.icon)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(e.title, color = W.ink, fontSize = 14.sp, fontWeight = if (e.id == currentId) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(android.text.format.DateUtils.getRelativeTimeSpanString(e.at, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString() + if (e.id == currentId) bt(" · الحالية", " · current") else "", color = W.muted, fontSize = 11.sp)
                    }
                    WIconBtn(LuTrash2, bt("حذف", "Delete"), size = 32.dp, glyph = 16.dp, tint = W.muted) { onDelete(e.id) }
                }
            }
        }
    }
}

// ───────────────────────── Chat bubbles: user = dark, Naje Brand = light ─────────────────────────

/** Naje's emoji tapback on a user bubble: a small pill tucked just under the bubble's bottom corner; tapping opens the reaction info sheet. */
@Composable fun ReactionPill(emoji: String, modifier: Modifier = Modifier, isNajeOnUser: Boolean = true, onChangeEmoji: (() -> Unit)? = null, onRemove: (() -> Unit)? = null) {
    // Owner bug "two odd dots": never draw an empty/ellipsis pill.
    if (emoji.isBlank() || emoji.trim() in setOf("…", "..", "...", "··", "•", "• •")) return
    val still = LocalStill.current
    val sc = remember(emoji) { androidx.compose.animation.core.Animatable(if (still) 1f else .25f) }
    var showInfo by remember { mutableStateOf(false) }
    LaunchedEffect(emoji) { if (!still) sc.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = .38f, stiffness = 520f)) }
    Text(emoji, modifier.graphicsLayer { scaleX = sc.value; scaleY = sc.value }.clip(CircleShape).background(W.canvas).border(1.dp, W.line, CircleShape).clickable { showInfo = true }.padding(horizontal = 7.dp, vertical = 2.dp), fontSize = 13.sp)
    if (showInfo) {
        ReactionInfoSheet(emoji = emoji, isNajeOnUser = isNajeOnUser, onChangeEmoji = onChangeEmoji, onRemove = onRemove, onDismiss = { showInfo = false })
    }
}

private val UserShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 7.dp)
private val NajeShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 7.dp, bottomEnd = 22.dp)

/** Soft-grey bubble, one side (Alignment.End, same side as the app's other chats). The reaction sits UNDER the bubble. */
@Composable fun BrandUserBubble(reaction: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Column(modifier.padding(start = 44.dp).widthIn(max = 320.dp).clip(UserShape).background(UserBubbleBg).padding(horizontal = 16.dp, vertical = 11.dp), content = content)
        androidx.compose.animation.AnimatedVisibility(reaction != null, enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)) + androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(200)),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) + androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(160))) {
            Box(Modifier.padding(end = 14.dp, top = 4.dp)) { ReactionPill(reaction.orEmpty()) }
        }
    }

/** Owner note: Brand assistant bubbles use a black bubble; short tap shows the action bar BELOW the bubble (never inline), tap again/elsewhere hides it. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable fun BrandTap(
    text: String,
    user: Boolean,
    current: String?,
    onReact: ((String?) -> Unit)?,
    barKey: Any? = null,
    content: @Composable (Modifier) -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current; val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    val hap = androidx.compose.ui.platform.LocalHapticFeedback.current; val dens = androidx.compose.ui.platform.LocalDensity.current
    val activeBar = LocalActiveBubbleBar.current
    val fallback = remember { Any() }
    val key = barKey ?: fallback
    var localBar by remember { mutableStateOf(false) }; var react by remember { mutableStateOf(false) }; var fullPicker by remember { mutableStateOf(false) }
    val barOpen = if (!user && activeBar != null) activeBar.value == key else localBar
    fun toggleBar() {
        if (!user && activeBar != null) {
            activeBar.value = if (activeBar.value == key) null else key
        } else {
            localBar = !localBar
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (user) Alignment.End else Alignment.Start) {
        Box {
            run {
                content(Modifier.combinedClickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null,
                    onClick = { toggleBar() }, onLongClick = { if (onReact != null) { hap.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); react = true } }))
            }
            if (react && onReact != null) androidx.compose.ui.window.Popup(alignment = if (user) Alignment.TopEnd else Alignment.TopStart, offset = androidx.compose.ui.unit.IntOffset(0, with(dens) { -54.dp.roundToPx() }),
                onDismissRequest = { react = false }, properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
                Row(Modifier.shadow(10.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(W.elevated).border(1.dp, W.line, RoundedCornerShape(24.dp)).padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Converse.PALETTE.forEach { e -> Text(e, fontSize = 21.sp, modifier = Modifier.clip(CircleShape).background(if (current == e) W.ink.copy(alpha = .08f) else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { onReact(if (current == e) null else e); react = false }.padding(6.dp)) }
                    Box(Modifier.size(34.dp).clip(CircleShape).clickable { react = false; fullPicker = true }, contentAlignment = Alignment.Center) {
                        Icon(LuPlus, bt("أي إيموجي", "Any emoji"), Modifier.size(16.dp), tint = W.ink)
                    }
                }
            }
        }
        // Action bar (229): UNDER the bubble, outside it, shown only after a tap — same as Build/Agent/Developer chats.
        if (!user && text.isNotBlank()) BlackBubbleActionBar(
            visible = barOpen,
            copyText = text,
            voted = when (current) { "👍" -> "up"; "👎" -> "down"; else -> null },
            onVote = { v ->
                onReact?.invoke(when (v) {
                    "up" -> if (current == "👍") null else "👍"
                    "down" -> if (current == "👎") null else "👎"
                    else -> null
                })
            },
            onDismissBar = { if (activeBar != null) activeBar.value = null else localBar = false },
            inside = false,
        )
        if (fullPicker && onReact != null) {
            FullEmojiPickerSheet(current = current, onPick = { e -> onReact(e) }, onDismiss = { fullPicker = false })
        }
        if (user) {
            androidx.compose.animation.AnimatedVisibility(barOpen) {
                @Composable fun chip(l: String, go: () -> Unit) = Text(l, Modifier.padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).background(W.zinc100).border(1.dp, W.line, RoundedCornerShape(12.dp)).clickable { go(); localBar = false }.padding(horizontal = 10.dp, vertical = 5.dp), color = W.ink, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    chip(bt("نسخ", "Copy")) { clip.setText(androidx.compose.ui.text.AnnotatedString(text)); android.widget.Toast.makeText(ctx, bt("انتسخ", "Copied"), android.widget.Toast.LENGTH_SHORT).show() }
                }
            }
        }
    }
}

/** Black rounded assistant bubble for Naje Brand (white text, action bar appears BELOW on tap). */
@Composable fun BrandNajeBubble(modifier: Modifier = Modifier, wide: Boolean = false, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
        CompositionLocalProvider(LocalOnDarkBubble provides true) {
            Column(
                modifier
                    .padding(end = if (wide) 6.dp else 32.dp)
                    .then(if (wide) Modifier.fillMaxWidth() else Modifier.widthIn(max = 336.dp))
                    .clip(BlackBubbleShape)
                    .background(BlackBubbleBg)
                    .then(if (IsDark) Modifier.border(1.dp, BlackBubbleDarkBorder, BlackBubbleShape) else Modifier)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                content = { content(); LocalBubbleFooter.current?.invoke() },
            )
        }
    }

@Composable private fun Thumbs(list: List<ByteArray>) {
    val valid = list.filter { it.isNotEmpty() }
    if (valid.isEmpty()) return
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        valid.forEach { b -> coil.compose.AsyncImage(b, null, Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, W.ink.copy(alpha = .25f), RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop) }
    }
}

/** Chips on a dark (user) bubble. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun ChipFlow(chips: List<String>) = FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    chips.forEach { c -> Text(c, Modifier.clip(RoundedCornerShape(9.dp)).background(W.ink.copy(alpha = .14f)).border(1.dp, W.ink.copy(alpha = .22f), RoundedCornerShape(9.dp)).padding(horizontal = 9.dp, vertical = 4.dp),
        color = W.ink, fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

/** Consecutive messages from the same side become one group, so Naje's text bubble and its question cards read as one turn. */
fun brandGroups(feed: List<BrandFeed>): List<List<BrandFeed>> {
    val out = ArrayList<MutableList<BrandFeed>>()
    feed.forEach { f -> val user = f is BrandFeed.UserMsg
        val last = out.lastOrNull()
        if (last != null && (last.first() is BrandFeed.UserMsg) == user) last.add(f) else out.add(mutableListOf(f)) }
    return out
}

@Composable fun BrandTurn(group: List<BrandFeed>, onSubmit: (BrandFeed.Ask, Boolean) -> Unit, onConfirm: (BrandFeed.Ready) -> Unit, enabled: Boolean) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (group.first() is BrandFeed.UserMsg) 10.dp else 8.dp)) {
        group.forEach { item ->
            when (item) {
                is BrandFeed.UserText -> BrandTap(item.text, true, null, null) { tap -> BrandUserBubble(item.reaction, tap) {
                    if (item.thumbs.isNotEmpty()) Thumbs(item.thumbs)
                    if (item.files.isNotEmpty()) ChipFlow(item.files)
                    if (item.text.isNotBlank()) Text(item.text, color = W.ink, fontSize = 15.5.sp, lineHeight = 24.sp)
                } }
                is BrandFeed.UserStudio -> BrandUserBubble(item.reaction, Modifier.fillMaxWidth(.94f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                        Icon(Icons.Outlined.Palette, null, Modifier.size(15.dp), tint = W.ink)
                        Text(bt("طلب من الاستديو", "Request from the studio"), Modifier.padding(start = 6.dp), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    if (item.thumbs.isNotEmpty()) Thumbs(item.thumbs)
                    ChipFlow(item.chips)
                }
                is BrandFeed.UserAnswer -> BrandUserBubble(item.reaction) {
                    if (item.chips.isNotEmpty()) ChipFlow(item.chips)
                    if (item.text.isNotBlank()) Text(item.text, color = W.ink, fontSize = 15.5.sp, lineHeight = 24.sp)
                }
                is BrandFeed.Lite -> { var r by remember(item) { mutableStateOf<String?>(null) }
                    BrandTap(item.text, false, r, { r = it }, barKey = item) { tap -> BrandNajeBubble(tap) {
                        if (item.text.isNotBlank()) RichText(item.text)
                        item.computerSessionId?.let { sid -> NajeComputerSessionCard(sid) }
                    } }
                    r?.let { ReactionPill(it, Modifier.padding(top = 3.dp, start = 10.dp)) } }
                is BrandFeed.Note -> BrandTap(item.text, false, null, null, barKey = item) { tap -> BrandNajeBubble(tap) { Text(item.text, color = Color(0xFFD4D4D8), fontSize = 13.sp, lineHeight = 20.sp) } }
                is BrandFeed.Ask -> AskCards(item, onSubmit, enabled)
                is BrandFeed.Ready -> ReadyCard(item, onConfirm, enabled)
            }
        }
    }
}

/** Job-thread messages (user lines, Naje acks, designer lines) as the same dark/light bubbles; long-press a Naje line to react, user lines show Naje's tapback. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable fun BrandTalk(items: List<ConvMsg>, reactions: Map<String, String>, onReact: (ConvMsg, String?) -> Unit) {
    var picking by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items.forEach { m ->
            val id = m.key ?: "${m.who}:${m.at}"; val user = m.who == "user"
            if (user) BrandTap(m.text, true, null, null) { tap -> BrandUserBubble(reactions[id], tap) { Text(m.text, color = W.ink, fontSize = 15.5.sp, lineHeight = 24.sp) } }
            else Column(Modifier.fillMaxWidth().padding(bottom = if (reactions[id] != null) 10.dp else 0.dp), horizontalAlignment = Alignment.Start) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 3.dp, start = 4.dp)) {
                    AgentThinkingIcon(
                        section = "brand",
                        running = BgTasks.items.any { it.section == "brand" && it.status == "running" },
                        thought = WorkLive.log,
                        stepLabels = BgTasks.items.firstOrNull { it.section == "brand" }?.lines.orEmpty(),
                    )
                    if (m.who == "designer" && m.tone == "question") Text(bt("سؤال من المصمّم", "The designer asks"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                BrandTap(m.text, false, reactions[id], { e -> onReact(m, e) }, barKey = "talk:$id") { tap -> BrandNajeBubble(tap) {
                    RichText(m.text) } }
                reactions[id]?.let { e -> ReactionPill(e, Modifier.padding(top = 3.dp, start = 10.dp), isNajeOnUser = false, onRemove = { onReact(m, null) }) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun AskCards(ask: BrandFeed.Ask, onSubmit: (BrandFeed.Ask, Boolean) -> Unit, enabled: Boolean) {
    if (ask.answered) {
        Text(bt("أسئلة ناجي (${nums(ask.questions.size.toDouble())}) · تم الرد", "Naje's questions (${ask.questions.size}) · answered"), color = W.muted, fontSize = 11.sp)
        return
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ask.questions.forEach { q ->
            val picked = ask.picks[q.id].orEmpty()
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(W.elevated).border(1.dp, W.line.copy(alpha = .8f), RoundedCornerShape(20.dp)).padding(16.dp)) {
                if (q.kind == "suggestion") Text(bt("اقتراح من ناجي", "Naje's suggestion"), Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(7.dp)).background(W.amber.copy(alpha = .16f)).padding(horizontal = 8.dp, vertical = 2.dp), color = W.amber700, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(q.text, color = W.ink, fontSize = 14.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                if (q.multi) Text(bt("تقدر تختار أكثر من خيار", "Pick as many as you like"), Modifier.padding(top = 2.dp), color = W.muted, fontSize = 11.sp)
                if (q.options.isNotEmpty()) FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    q.options.forEach { o ->
                        val on = o in picked
                        val chipBg by androidx.compose.animation.animateColorAsState(if (on) W.ink else W.canvas, androidx.compose.animation.core.tween(180), label = "chipBg")
                        val chipEdge by androidx.compose.animation.animateColorAsState(if (on) W.ink else W.line, androidx.compose.animation.core.tween(180), label = "chipEdge")
                        Row(Modifier.pressScale().clip(RoundedCornerShape(14.dp)).background(chipBg).border(1.dp, chipEdge, RoundedCornerShape(14.dp))
                            .clickable(enabled = enabled) { ask.picks[q.id] = if (q.multi) (if (on) picked - o else picked + o) else (if (on) emptySet() else setOf(o)) }
                            .padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(o, color = if (on) W.inverse else W.zinc700, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
                            if (on) { Spacer(Modifier.width(5.dp)); DrawnCheck(true, W.inverse, 13.dp) }
                        }
                    }
                }
                if (q.allowCustom) OutlinedTextField(ask.custom[q.id].orEmpty(), { ask.custom[q.id] = it }, Modifier.fillMaxWidth().padding(top = 10.dp),
                    placeholder = { Text(if (q.options.isEmpty()) bt("اكتب جوابك…", "Type your answer…") else bt("أو اكتب جواب ثاني…", "Or write your own…"), fontSize = 12.sp) },
                    singleLine = true, shape = RoundedCornerShape(12.dp), enabled = enabled, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp),
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, disabledContainerColor = Color.Transparent,
                        focusedBorderColor = W.ink.copy(alpha = .35f), unfocusedBorderColor = W.line.copy(alpha = .7f), disabledBorderColor = W.line.copy(alpha = .4f),
                        focusedTextColor = W.ink, unfocusedTextColor = W.ink, disabledTextColor = W.muted, focusedPlaceholderColor = W.muted.copy(alpha = .8f), unfocusedPlaceholderColor = W.muted.copy(alpha = .8f), cursorColor = W.ink))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val can = enabled && ask.hasAnswer()
            WPill(bt("إرسال الإجابات", "Send answers"), primary = true, modifier = Modifier.height(40.dp).widthIn(min = 140.dp).alpha(if (can) 1f else .4f)) { if (can) onSubmit(ask, false) }
            Text(bt("اتركها لناجي", "Let Naje decide"), Modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled) { onSubmit(ask, true) }.padding(horizontal = 10.dp, vertical = 10.dp), color = W.icon, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** The finished brief: what Naje understood, the points quote, then confirm. */
@Composable private fun ReadyCard(r: BrandFeed.Ready, onConfirm: (BrandFeed.Ready) -> Unit, enabled: Boolean) {
    val dim = if (r.stale) .5f else 1f
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(W.elevated).border(1.dp, W.line.copy(alpha = .8f), RoundedCornerShape(20.dp)).padding(16.dp)) {
        Text(bt("ملخّص طلبك", "Your brief"), color = W.muted.copy(alpha = dim), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        if (r.summary.isNotBlank()) Text(r.summary, Modifier.padding(top = 6.dp), color = W.ink.copy(alpha = dim), fontSize = 14.sp, lineHeight = 23.sp)
        r.quote?.let { q -> BrandQuoteLine(q, Modifier.padding(top = 10.dp)) }
        if (!r.stale) Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            // A brief that already produced a server job never offers «start» again: the job thread below is the open request.
            val launched = r.started || r.jobId != null
            WPill(if (launched) bt("عم نبدأ…", "Starting…") else bt("ابدأ التوليد", "Start generating"), primary = true, modifier = Modifier.height(40.dp).widthIn(min = 140.dp)) { if (enabled && !launched) onConfirm(r) }
            Text(bt("أو اكتب تعديل بالأسفل", "or type a change below"), color = W.muted, fontSize = 11.sp)
        }
    }
}

/** Owner T8 (11-20): no price lines anywhere — real token cost is metered after the fact. */
var BRAND_SHOW_PRICES = false

@Composable fun BrandQuoteLine(q: JSONObject, modifier: Modifier = Modifier) {
    if (!BRAND_SHOW_PRICES) return
    val e = q.optDouble("estimate_points"); val m = q.optDouble("max_points"); val p = q.optDouble("points")
    val main = when { !e.isNaN() -> e; !p.isNaN() -> p; else -> null } ?: return
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(W.canvas).border(1.dp, W.line.copy(alpha = .8f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(bt("التكلفة قبل البدء", "Cost before you start"), Modifier.weight(1f), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(bt("≈ ${nums(main)} نقطة", "≈ ${nums(main)} pts") + if (!m.isNaN() && m > main) bt(" · حتى ${nums(m)}", " · up to ${nums(m)}") else "", color = W.amber700, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
    }
}

// ───────────────────────── Results gallery (true aspect ratio) ─────────────────────────

data class BrandItem(val url: String, val format: String, val aspect: Float?, val w: Int, val h: Int, val label: String, val rationale: String, val name: String, val piece: String = "", val primary: Boolean = false) {
    val raster get() = format in setOf("png", "jpg", "jpeg", "webp", "gif")
}
/** One designed piece: its preview plus every format it was delivered in. */
data class BrandPiece(val label: String, val rationale: String, val items: List<BrandItem>) {
    val primary get() = items.firstOrNull { it.primary && it.raster } ?: items.firstOrNull { it.format == "png" && it.raster } ?: items.firstOrNull { it.raster }
}

private fun normFormat(o: JSONObject): String {
    val f = o.optString("format").lowercase().trim().removePrefix(".")
    if (f.isNotBlank() && f != "null") return when (f) { "jpeg" -> "jpg"; "svg+xml" -> "svg"; else -> f }
    val mime = o.optString("mime_type").lowercase()
    val ext = (o.optString("name").ifBlank { o.optString("url") }).substringBefore('?').substringAfterLast('.', "").lowercase()
    return when {
        mime.contains("svg") || ext == "svg" -> "svg"; mime.contains("pdf") || ext == "pdf" -> "pdf"; mime.contains("zip") || ext == "zip" -> "zip"
        mime.contains("html") || ext == "html" -> "html"; mime.contains("jpeg") || ext == "jpg" || ext == "jpeg" -> "jpg"; mime.contains("webp") || ext == "webp" -> "webp"
        mime.contains("png") || ext == "png" || mime.startsWith("image/") -> "png"; ext.isNotBlank() && ext.length <= 4 -> ext; else -> "file"
    }
}
private fun safeBrandAspect(v: Float?): Float? =
    v?.takeIf { it.isFinite() && it > 0.01f }?.coerceIn(0.2f, 5f)

private fun aspectOf(o: JSONObject): Pair<Float?, Pair<Int, Int>> {
    val w = o.optInt("width", 0).coerceAtLeast(0); val h = o.optInt("height", 0).coerceAtLeast(0)
    val a: Float? = when (val v = o.opt("aspect")) {
        is Number -> safeBrandAspect(v.toFloat())
        is String -> Regex("^\\s*([0-9.]+)\\s*[:/x×]\\s*([0-9.]+)\\s*$").find(v)?.let { m ->
            val x = m.groupValues[1].toFloatOrNull(); val y = m.groupValues[2].toFloatOrNull()
            if (x != null && y != null && x.isFinite() && y.isFinite() && y > 0f) safeBrandAspect(x / y) else null
        } ?: safeBrandAspect(v.toFloatOrNull())
        else -> null
    }
    val fromWh = if (w > 0 && h > 0) safeBrandAspect(w.toFloat() / h.toFloat()) else null
    return (a ?: fromWh) to (w to h)
}

/** Items of a finished job (new `items`), or — for older jobs — the old `files` list. Pieces that share a label/role are one piece in several formats. */
fun brandPieces(j: JSONObject): List<BrandPiece> {
    // Contract: `outputs[]` (png/svg/pdf/zip + piece/label/rationale); older jobs: `files[]`.
    val arr = j.optJSONArray("outputs")?.takeIf { it.length() > 0 } ?: j.optJSONArray("items")?.takeIf { it.length() > 0 } ?: j.optJSONArray("results")?.takeIf { it.length() > 0 }
    val src = if (arr != null) arr.objects() else j.optJSONArray("files").objects()
    val jobLevel = listOf(j.optString("bundle_zip_url"), j.optString("guide_pdf_url"))
        .map { normalizeMediaUrl(it) }
        .filter { it.isNotBlank() }
        .toSet()   // shown as the two job-level buttons
    val meta = j.optJSONArray("pieces").objects().associateBy { it.optString("name") }
    val items = src.mapNotNull { o ->
        val rawUrl = listOf("url", "media_url", "mediaUrl", "image_url", "imageUrl", "preview_url")
            .firstNotNullOfOrNull { k -> o.optString(k).takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } }
            ?: return@mapNotNull null
        val url = normalizeMediaUrl(rawUrl).takeIf { it.isNotBlank() && it !in jobLevel } ?: return@mapNotNull null
        val (a, wh) = aspectOf(o)
        val piece = o.optString("piece").takeIf { !it.equals("null", ignoreCase = true) }.orEmpty()
        val pm = meta[piece]
        fun txt(k: String, alt: String?) = o.optString(k).takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: alt?.takeIf { !it.equals("null", ignoreCase = true) }.orEmpty()
        BrandItem(url, normFormat(o), a, wh.first, wh.second, txt("label", pm?.optString("label")), txt("rationale", pm?.optString("rationale")), o.optString("name").takeIf { !it.equals("null", ignoreCase = true) }.orEmpty(), piece, o.optBoolean("primary", false))
    }.toMutableList()
    // Guard partial payloads: if outputs/files had null/missing URLs, fall back to cover or any discovered raster image.
    if (items.isEmpty()) {
        val fallbackUrls = (listOfNotNull(
            j.optString("cover").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }?.let(::normalizeMediaUrl),
            j.optString("image_url").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }?.let(::normalizeMediaUrl),
            j.optString("mediaUrl").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }?.let(::normalizeMediaUrl),
        ) + findMedia(j)).filter { it.isNotBlank() && it !in jobLevel && (it.startsWith("preview:") || isImage(it)) }.distinctMedia()
        fallbackUrls.forEachIndexed { idx, u ->
            items.add(BrandItem(u, "png", null, 0, 0, if (idx == 0) bt("التصميم", "Design") else "", "", "design-${idx + 1}.png", "fallback-$idx", idx == 0))
        }
    }
    val groups = LinkedHashMap<String, MutableList<BrandItem>>()
    items.forEachIndexed { i, it -> groups.getOrPut(when { it.piece.isNotBlank() -> "p:" + it.piece; it.label.isNotBlank() -> "l:" + it.label; else -> "u:$i:${it.url}" }) { ArrayList() }.add(it) }
    return groups.values.filter { it.isNotEmpty() }.map { g -> BrandPiece(g.first().label, g.firstOrNull { it.rationale.isNotBlank() }?.rationale.orEmpty(), g) }
}

/** The image at its real proportions (never cropped to a square). Unknown ratio: measured once the bitmap loads. Guarded against null/partial/broken images. */
@Composable fun BrandPic(url: String, aspect: Float?, modifier: Modifier = Modifier, overlay: @Composable BoxScope.() -> Unit = {}) {
    val norm = remember(url) { normalizeMediaUrl(url) }
    var measured by remember(norm) { mutableStateOf<Float?>(null) }
    var failed by remember(norm) { mutableStateOf(false) }
    var tick by remember(norm) { mutableIntStateOf(0) }
    val a = safeBrandAspect(aspect) ?: safeBrandAspect(measured) ?: 1f
    Box(modifier.fillMaxWidth().aspectRatio(a).clip(RoundedCornerShape(14.dp)).border(1.dp, W.line.copy(alpha = .9f), RoundedCornerShape(14.dp)).background(W.card), contentAlignment = Alignment.Center) {
        when {
            norm.isBlank() -> Icon(Icons.Outlined.Palette, null, Modifier.size(28.dp), tint = W.muted)
            norm.startsWith("preview:") -> PreviewArt(norm.removePrefix("preview:"), Modifier.fillMaxSize())
            failed -> Column(
                Modifier.fillMaxSize().clickable { failed = false; tick++ }.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(LuRefreshCw, bt("إعادة المحاولة", "Retry"), Modifier.size(24.dp), tint = W.muted)
                Text(bt("تعذّر تحميل الصورة — اضغط للمحاولة مجدداً", "Couldn't load image — tap to retry"), Modifier.padding(top = 6.dp), color = W.muted, fontSize = 12.sp)
            }
            else -> key(tick) {
                coil.compose.SubcomposeAsyncImage(
                    model = imageModel(norm),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { NajeLoader(Modifier.size(22.dp), strokeWidth = 2.dp, color = W.muted) } },
                    onSuccess = { s ->
                        if (safeBrandAspect(aspect) == null) {
                            val d = s.painter.intrinsicSize
                            if (d.width.isFinite() && d.height.isFinite() && d.width > 0f && d.height > 0f) {
                                safeBrandAspect(d.width / d.height)?.let { measured = it }
                            }
                        }
                    },
                    onError = { failed = true },
                )
            }
        }
        overlay()
    }
}

private fun extFor(f: String) = if (f == "file") "" else ".$f"
private fun itemFileName(it: BrandItem, i: Int): String {
    val base = (it.name.ifBlank { it.label.ifBlank { "naje-brand-${i + 1}" } }).substringBeforeLast('.', it.name.ifBlank { it.label.ifBlank { "naje-brand-${i + 1}" } })
        .replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").trim('_').ifBlank { "naje-brand" }.take(60)
    return base + extFor(it.format)
}
/** DownloadManager into Downloads/Naje with a proper extension (the media URLs often have none). */
fun brandDownload(ctx: Context, url: String, fileName: String) {
    val norm = normalizeMediaUrl(url)
    if (!norm.startsWith("http://") && !norm.startsWith("https://")) return
    // Naje server files go through the signed-in session (old signed links expire after 24h).
    serverPathOf(norm)?.let { downloadNajeServerFile(ctx, it, sanitizeArtifactFileName(fileName, "naje-brand")); return }
    runCatching {
        val r = android.app.DownloadManager.Request(android.net.Uri.parse(norm)).setTitle(fileName).setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, "Naje/$fileName")
        (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager).enqueue(r)
        android.widget.Toast.makeText(ctx, bt("عم ينزّل: $fileName", "Downloading: $fileName"), android.widget.Toast.LENGTH_SHORT).show()
    }.onFailure { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(norm))) } }
}
internal fun brandShare(ctx: Context, url: String) {
    val norm = normalizeMediaUrl(url)
    if (norm.isBlank()) return
    runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, norm), null)) }
}

private fun fmtLabel(f: String) = when (f) { "png" -> "PNG"; "svg" -> "SVG"; "pdf" -> "PDF"; "zip" -> "ZIP"; "html" -> "HTML"; "jpg" -> "JPG"; else -> f.uppercase() }

@Composable fun BrandGallery(j: JSONObject, region: BrandRegion?, selecting: Boolean, onRegion: (BrandRegion?) -> Unit, onReload: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val pieces = remember(j.optString("id"), j.optString("status"), j.optJSONArray("outputs")?.length(), j.optJSONArray("items")?.length(), j.optJSONArray("files")?.length()) {
        runCatching { brandPieces(j) }.getOrDefault(emptyList())
    }
    val firstWithImage = pieces.indexOfFirst { it.primary != null }
    val imageUrls = remember(pieces) {
        pieces.mapNotNull { it.primary?.url?.takeIf { u -> u.isNotBlank() && !u.equals("null", ignoreCase = true) } }
    }
    val useStack = imageUrls.size >= 2 && !selecting
    var editUrl by remember { mutableStateOf<String?>(null) }
    editUrl?.takeIf { it.isNotBlank() }?.let { u -> ImageStudio(u, { editUrl = null }) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (useStack) ImageDeck(imageUrls)
        pieces.forEachIndexed { pi, p ->
            Column(Modifier.fillMaxWidth()) {
                val pic = p.primary
                if (pic != null && pic.url.isNotBlank() && !useStack) {
                    // Owner note: tapping a design opens the image edit screen. A single image stays a normal view.
                    Box(if (selecting && pi == firstWithImage) Modifier else Modifier.clickable { editUrl = pic.url }) {
                        if (pi == firstWithImage) RegionCanvas(pic.url, pic.aspect, region, selecting, onRegion, Modifier)
                        else BrandPic(pic.url, pic.aspect)
                    }
                }
                if (p.label.isNotBlank()) Text(p.label, Modifier.padding(top = 8.dp), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                if (p.rationale.isNotBlank()) Text(p.rationale, Modifier.padding(top = 2.dp), color = W.zinc700, fontSize = 13.sp, lineHeight = 20.sp)
                p.items.forEachIndexed { ii, it ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp).height(34.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(fmtLabel(it.format), Modifier.clip(RoundedCornerShape(7.dp)).background(W.zinc100).border(1.dp, W.line.copy(alpha = .8f), RoundedCornerShape(7.dp)).padding(horizontal = 8.dp, vertical = 3.dp), color = W.zinc700, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        val dims = if (it.w > 0 && it.h > 0) "\u2066${it.w}×${it.h}\u2069" else ""
                        Text(listOf(dims, if (!it.raster) it.name else "").filter { s -> s.isNotBlank() }.joinToString(" · "), Modifier.weight(1f).padding(horizontal = 8.dp), color = W.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        WIconBtn(LuShare2, bt("مشاركة ${fmtLabel(it.format)}", "Share ${fmtLabel(it.format)}"), size = 32.dp, glyph = 16.dp) { brandShare(ctx, it.url) }
                        WIconBtn(LuDownload, bt("تنزيل ${fmtLabel(it.format)}", "Download ${fmtLabel(it.format)}"), size = 32.dp, glyph = 16.dp) { brandDownload(ctx, it.url, itemFileName(it, pi * 10 + ii)) }
                    }
                }
            }
        }
        // 15a2: real logo variation files + composite mockups (flag-gated inside the section).
        BrandLogoPackSection(j, onReload)
        val bundle = normalizeMediaUrl(j.optString("bundle_zip_url")).takeIf { it.isNotBlank() }
        val guide = normalizeMediaUrl(j.optString("guide_pdf_url")).takeIf { it.isNotBlank() }
        val all = pieces.flatMap { it.items }
        if (bundle != null || guide != null || all.size > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (bundle != null) WPill(bt("تحميل الكل (ZIP)", "Download all (ZIP)"), primary = true, modifier = Modifier.weight(1f)) { brandDownload(ctx, bundle, "naje-brand-bundle.zip") }
            else if (all.size > 1) WPill(bt("تحميل كل الملفات", "Download all files"), primary = true, modifier = Modifier.weight(1f)) { all.forEachIndexed { i, it -> brandDownload(ctx, it.url, itemFileName(it, i)) } }
            if (guide != null) WPill(bt("دليل الهوية (PDF)", "Brand guide (PDF)"), primary = false, modifier = Modifier.weight(1f)) { brandDownload(ctx, guide, "naje-brand-guide.pdf") }
        }
    }
}

/** ≤320 px JPEG so a chat with pictures stays small in memory and on disk. */
fun shrinkThumb(bytes: ByteArray): ByteArray = runCatching {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var k = 1; while (maxOf(bounds.outWidth, bounds.outHeight) / (k * 2) >= 320) k *= 2
    val bm = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = k }) ?: return bytes
    try {
        val f = 320f / maxOf(bm.width, bm.height)
        val sc = if (f < 1f) android.graphics.Bitmap.createScaledBitmap(bm, (bm.width * f).toInt().coerceAtLeast(1), (bm.height * f).toInt().coerceAtLeast(1), true) else bm
        try {
            val out = java.io.ByteArrayOutputStream(); sc.compress(android.graphics.Bitmap.CompressFormat.JPEG, 72, out); out.toByteArray()
        } finally {
            if (sc !== bm) sc.recycle()
        }
    } finally {
        bm.recycle()
    }
}.getOrDefault(bytes)
