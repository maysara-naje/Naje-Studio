package com.qelva.naje

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import org.json.JSONArray
import org.json.JSONObject

/**
 * Shared two-tier chat engine (client side), used by every section: main chat (all types), Brand, Build, Bot, Learn, Prompt…
 * One call per user turn to /v1/converse/turn on the Naje Lite tier (server env NAJE_CONVERSE_TIER): an instant human reply,
 * a model-chosen emoji reaction to the user's last message (or none), and — while a job runs — steering intake that the
 * server injects into that job. The heavy work stays on the tier picked in the composer.
 */
object Converse {
    data class Turn(val reply: String, val reaction: String?, val steer: Boolean, val injected: Boolean, val silent: Boolean = false, val brief: String = "", val instruction: String = "")
    val PALETTE = listOf("👍", "❤️", "😂", "🔥", "🎉", "😮", "🙏", "👏")

    suspend fun turn(section: String, history: List<Pair<String, String>>, fresh: List<String>, jobId: String? = null, running: Boolean = false, statusLine: String? = null, status: String? = null, hold: Boolean = false, pending: String? = null): Turn? {
        if (PreviewFlags.preview || fresh.isEmpty()) return null
        return runCatching {
            val body = JSONObject().put("section", section).put("new_messages", JSONArray(fresh.map { it.take(2000) }))
                .put("encourage_reaction", true)
                .put("history", JSONArray().apply { history.takeLast(10).filter { it.second.isNotBlank() }.forEach { (r, t) -> put(JSONObject().put("role", r).put("text", forHistory(t))) } })
            val st = status ?: when { running -> "running"; jobId != null -> "starting"; else -> null }
            if (st != null) body.put("job", JSONObject().put("status", st).apply {
                jobId?.let { put("id", it) }
                statusLine?.let { put("status_line", it.take(700)) }
                if (hold) put("hold", true)
                pending?.takeIf { it.isNotBlank() }?.let { put("pending", it.take(500)) }
            })
            val j = Backend.v1("/converse/turn", body)
            parseTurn(j)
        }.getOrNull()
    }

    /** Pure server-response parser (no I/O): shared by [turn] and unit tests. Never renders an empty reply bubble:
     *  `silent` is the server flag OR a defensive fallback when the server returned neither text nor reaction. */
    fun parseTurn(j: JSONObject): Turn {
        val steer = j.optJSONObject("steer")
        val reply = j.optString("reply").trim()
        val reaction = j.optString("reaction").takeIf { it.isNotBlank() && it != "null" }
        val silent = j.optBoolean("silent") || (reply.isEmpty() && reaction == null)
        return Turn(reply, reaction, steer?.optBoolean("apply") == true, steer?.optBoolean("injected") == true, silent, j.optString("brief").trim(), steer?.optString("instruction").orEmpty())
    }

    // Word-boundary guards: short tokens must match whole words only ("ok" must not match "look",
    // "حلو" must not match "حلول"). Longer distinctive words keep substring matching.
    private const val WB_L = "(?<![\\p{L}\\p{N}])"
    private const val WB_R = "(?![\\p{L}\\p{N}])"
    private const val WB_R_AR = "(?![\\p{L}])"

    /** Local-only heuristic for expressive user messages. NOT a NAJE reaction: call sites must never
     *  attribute its result to NAJE (no `fromNaje = true`, no `reactedBy = "naje"` persistence).
     *  Chat surfaces use the server-chosen reaction only; this helper stays for tests and future
     *  explicitly local UI. */
    fun suggestReaction(raw: String): String? {
        val t = raw.trim()
        if (t.length < 2) return null
        val low = t.lowercase()
        return when {
            Regex("شكرا?|مشكور|يسلمو|يعطيك|ممتاز|رائع|روعة|${WB_L}حلو(ة|ين)?$WB_R_AR|رهيب|مبدع|تحفة|عظيم|thanks|thank you|awesome|amazing|perfect|${WB_L}great$WB_R|${WB_L}love it$WB_R").containsMatchIn(low) -> "❤️"
            Regex("ههه|ضحك|مضحك|نكتة|lol|haha|lmao|😂|🤣").containsMatchIn(low) -> "😂"
            Regex("مبروك|نجحت|تخرجت|احتفال(ات)?|فزت|congrats|${WB_L}celebrat[\\p{L}]*$WB_R|${WB_L}won$WB_R|${WB_L}passed$WB_R").containsMatchIn(low) -> "🎉"
            Regex("${WB_L}تمام$WB_R_AR|${WB_L}اوك$WB_R_AR|${WB_L}أوكي$WB_R_AR|حسناً|حسنا|موافق|اتفقنا|${WB_L}ماشي$WB_R_AR|${WB_L}ok$WB_R|${WB_L}okay$WB_R|${WB_L}got it$WB_R|${WB_L}sure$WB_R|${WB_L}sounds good$WB_R").containsMatchIn(low) -> "👍"
            Regex("فكرة|ابني|صمم|صمّم|أنشئ|انشئ|ارسم|اكتب|برمج|مشروع|${WB_L}build$WB_R|${WB_L}designs?$WB_R|${WB_L}create$WB_R|${WB_L}ideas?$WB_R|${WB_L}launch$WB_R").containsMatchIn(low) -> "🔥"
            Regex("هلا|مرحبا|مرحباً|السلام|أهلا|اهلا|صباح|مساء|${WB_L}hello$WB_R|${WB_L}hey$WB_R|${WB_L}hi$WB_R").containsMatchIn(low) -> "👋"
            Regex("ساعدني|مشكلة|خطأ|عاجل|سؤال|كيف|ليش|لماذا|${WB_L}help$WB_R|${WB_L}issue$WB_R|${WB_L}error$WB_R|${WB_L}how$WB_R|${WB_L}why$WB_R").containsMatchIn(low) -> "👀"
            t.length >= 12 -> "✨"
            else -> null
        }
    }

    /** Keep the words in the history budget. A photo URL must not eat the 500 characters. */
    private fun forHistory(t: String) = t
        .replace(Regex("!\\[[^\\]]*]\\(https://[^)]+\\)"), "[photo]")
        .replace(Regex("\\{\\{\\s*FIG\\s*:[^}]*\\}\\}"), "")
        .trim()
        .take(500)
}

/** One line in a section's conversation thread. who = "user" | "naje" | "designer". */
data class ConvMsg(val who: String, val text: String, val at: Long = System.currentTimeMillis(), val tone: String? = null, val key: String? = null)

/** Shared thread UI: user bubbles (end), Naje/designer lines (start, no box — clean), small reaction pills under each.
 *  Long-press any non-user line to react; [onReact] persists it (local map for acks, server for designer messages). */
@OptIn(ExperimentalFoundationApi::class)
@Composable fun ConvThread(items: List<ConvMsg>, reactions: Map<String, String>, onReact: (ConvMsg, String?) -> Unit) {
    var picking by remember { mutableStateOf<String?>(null) }
    var fullPickerFor by remember { mutableStateOf<ConvMsg?>(null) }
    var infoFor by remember { mutableStateOf<Pair<ConvMsg, String>?>(null) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { m -> val id = m.key ?: "${m.who}:${m.at}"; val user = m.who == "user"
            Column(Modifier.fillMaxWidth(), horizontalAlignment = if (user) Alignment.End else Alignment.Start) {
                if (m.who == "designer" && m.tone == "question") Text(L("سؤال من المصمّم", "The designer asks"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 2.dp))
                if (!user && m.text.contains("![")) RichText(stripRepeatedWelcomeBack(m.text))
                else Text(if (user) m.text else stripRepeatedWelcomeBack(m.text), color = W.ink, fontSize = if (user) 14.sp else 15.sp, lineHeight = 24.sp,
                    modifier = (if (user) Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp)).background(W.zinc100).padding(horizontal = 14.dp, vertical = 9.dp)
                        else Modifier.widthIn(max = 320.dp)).combinedClickable(onClick = {}, onLongClick = { if (!user) picking = if (picking == id) null else id }))
                if (user && m.tone == "pending") {
                    Text(L("بانتظار الإرسال…", "Pending…"), color = W.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp, end = 4.dp))
                }
                AnimatedVisibility(picking == id, enter = fadeIn(tween(160)) + expandVertically(), exit = fadeOut(tween(120)) + shrinkVertically()) {
                    Row(Modifier.padding(top = 6.dp).clip(CircleShape).background(W.canvas).border(1.dp, W.line, CircleShape).padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Converse.PALETTE.forEach { e -> Text(e, fontSize = 18.sp, modifier = Modifier.clip(CircleShape).clickable { onReact(m, if (reactions[id] == e) null else e); picking = null }.padding(5.dp)) }
                        Text("＋", fontSize = 16.sp, color = W.ink, modifier = Modifier.clip(CircleShape).clickable { picking = null; fullPickerFor = m }.padding(6.dp))
                    } }
                reactions[id]?.let { e -> Text(e, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp).clip(CircleShape).background(W.canvas).border(1.dp, W.line, CircleShape)
                    .clickable { infoFor = m to e }.padding(horizontal = 7.dp, vertical = 1.dp)) }
            }
        }
    }
    infoFor?.let { (m, e) ->
        val user = m.who == "user"
        ReactionInfoSheet(
            emoji = e,
            isNajeOnUser = user,
            onChangeEmoji = if (!user) ({ fullPickerFor = m }) else null,
            onRemove = if (!user) ({ onReact(m, null) }) else null,
            onDismiss = { infoFor = null },
        )
    }
    fullPickerFor?.let { m ->
        val id = m.key ?: "${m.who}:${m.at}"
        FullEmojiPickerSheet(
            current = reactions[id],
            onPick = { e -> onReact(m, e) },
            onDismiss = { fullPickerFor = null },
        )
    }
}
private fun L(ar: String, en: String) = if (Lang.en) en else ar
