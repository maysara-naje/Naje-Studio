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
            val steer = j.optJSONObject("steer")
            Turn(j.optString("reply").trim(), j.optString("reaction").takeIf { it.isNotBlank() && it != "null" }, steer?.optBoolean("apply") == true, steer?.optBoolean("injected") == true, j.optBoolean("silent") && j.optString("reaction").let { it.isNotBlank() && it != "null" }, j.optString("brief").trim(), steer?.optString("instruction").orEmpty())
        }.getOrNull()
    }

    /** Lightweight client-side fallback when the server doesn't return a reaction, so NAJE reacts more naturally and often on expressive user messages. */
    fun suggestReaction(raw: String): String? {
        val t = raw.trim()
        if (t.length < 2) return null
        val low = t.lowercase()
        return when {
            Regex("شكر|يسلمو|يعطيك|ممتاز|رائع|روعة|حلو|رهيب|مبدع|تحفة|عظيم|thanks|thank you|awesome|amazing|perfect|great|love it").containsMatchIn(low) -> "❤️"
            Regex("ههه|ضحك|مضحك|نكتة|lol|haha|lmao|😂|🤣").containsMatchIn(low) -> "😂"
            Regex("مبروك|نجحت|تخرجت|احتفال|فزت|congrats|celebrat|won|passed").containsMatchIn(low) -> "🎉"
            Regex("تمام|اوك|أوكي|حسناً|حسنا|موافق|اتفقنا|ماشي|ok|okay|got it|sure|sounds good").containsMatchIn(low) -> "👍"
            Regex("فكرة|ابني|صمم|صمّم|أنشئ|انشئ|ارسم|اكتب|برمج|مشروع|build|design|create|idea|launch").containsMatchIn(low) -> "🔥"
            Regex("هلا|مرحبا|مرحباً|السلام|أهلا|اهلا|صباح|مساء|hello|hey|hi\\b").containsMatchIn(low) -> "👋"
            Regex("ساعدني|مشكلة|خطأ|عاجل|سؤال|كيف|ليش|لماذا|help|issue|error|how|why").containsMatchIn(low) -> "👀"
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
