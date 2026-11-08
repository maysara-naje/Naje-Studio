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
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { m -> val id = m.key ?: "${m.who}:${m.at}"; val user = m.who == "user"
            Column(Modifier.fillMaxWidth(), horizontalAlignment = if (user) Alignment.End else Alignment.Start) {
                if (m.who == "designer" && m.tone == "question") Text(L("سؤال من المصمّم", "The designer asks"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 2.dp))
                if (!user && m.text.contains("![")) RichText(m.text)
                else Text(m.text, color = W.ink, fontSize = if (user) 14.sp else 15.sp, lineHeight = 24.sp,
                    modifier = (if (user) Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp)).background(W.zinc100).padding(horizontal = 14.dp, vertical = 9.dp)
                        else Modifier.widthIn(max = 320.dp)).combinedClickable(onClick = {}, onLongClick = { if (!user) picking = if (picking == id) null else id }))
                AnimatedVisibility(picking == id, enter = fadeIn(tween(160)) + expandVertically(), exit = fadeOut(tween(120)) + shrinkVertically()) {
                    Row(Modifier.padding(top = 6.dp).clip(CircleShape).background(W.canvas).border(1.dp, W.line, CircleShape).padding(horizontal = 6.dp, vertical = 3.dp)) {
                        Converse.PALETTE.forEach { e -> Text(e, fontSize = 18.sp, modifier = Modifier.clip(CircleShape).clickable { onReact(m, if (reactions[id] == e) null else e); picking = null }.padding(5.dp)) } } }
                reactions[id]?.let { e -> Text(e, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp).clip(CircleShape).background(W.canvas).border(1.dp, W.line, CircleShape)
                    .clickable { if (!user) onReact(m, null) }.padding(horizontal = 7.dp, vertical = 1.dp)) }
            }
        }
    }
}
private fun L(ar: String, en: String) = if (Lang.en) en else ar
