package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

/*
 * D7 (Refs #85): emoji reactions / tapbacks on assistant-chat messages.
 *
 * Server contract status (verified against the local naje-qv mirror,
 * 2026-12-21): the B4 bot-message reaction endpoint is NOT in that mirror
 * (web PR #129 had not landed there), and `src/server/najeBots.ts` has no
 * reaction route at all. What the web code does establish:
 *  - `src/api/converse.ts` REACTION_SET quick-pick palette
 *    [👍 ❤️ 😂 🔥 🎉 😮 🙏 👏 🤝 😍 💡 👀]; the server accepts ANY single
 *    valid Unicode emoji (`src/lib/emojiReaction.ts`).
 *  - Toggle semantics from `POST /converse/react` (Brand jobs): one reaction
 *    per person per message; picking the same emoji again clears it,
 *    picking a different one replaces it; stored as a map, returned as
 *    `{ object: 'converse.react', reactions: {…} }`.
 *  - A singular `reaction` string on a turn is the assistant reacting to the
 *    USER's message (converse turn), not the user's own reaction.
 *
 * So the client below targets the natural B4 shape following the existing
 * task-action routes (`/api/bots/:id/tasks/:tid/permission|cancel`):
 *   POST /api/bots/:botId/tasks/:taskId/reactions  { emoji, target }
 *   target = "user" | "assistant" (a task is one user goal + one reply).
 * Until B4 lands this degrades gracefully: 404/405/501 (BotApi ComingSoon)
 * rolls the optimistic toggle back and disables picking silently for the
 * session; persisted pills already returned by the server stay visible
 * read-only. Nothing here fakes a successful save.
 */

/** Which message of a task a reaction belongs to. */
enum class ReactionTarget(val wire: String) {
    USER("user"),
    ASSISTANT("assistant"),
}

/** One grouped reaction pill: [emoji] shown [count] times; [mine] = current user reacted. */
data class MessageReaction(
    val emoji: String,
    val count: Int = 1,
    val mine: Boolean = false,
)

/**
 * Quick-pick row: the five required by D7 first (👍 ❤️ 🎉 ✅ 😂), then the
 * rest of the web/converse palette. ✅ is not in the web REACTION_SET but
 * the web validator accepts any single Unicode emoji, so it is safe to send.
 */
val REACTION_PICKER_EMOJI: List<String> =
    listOf("👍", "❤️", "🎉", "✅", "😂", "🔥", "😮", "🙏", "👏")

/** Gold is reserved for the selected state only (flat theme rule). */
internal val ReactionSelectedGold = Color(0xFFC9A227)

/**
 * Session-scoped availability of the reaction endpoint. Starts optimistic;
 * the first 404/405/501 flips it off so we never spam a missing route or
 * keep offering a picker that cannot save. A fresh app start retries.
 */
object AssistantReactionsAvailability {
    var available by mutableStateOf(true)
        private set

    fun markUnavailable() {
        available = false
    }

    /** Test/preview hook. */
    fun reset() {
        available = true
    }
}

/** True when an HTTP status proves the reaction route is not mounted yet. */
internal fun isReactionsRouteMissing(httpCode: Int?): Boolean =
    httpCode == 404 || httpCode == 405 || httpCode == 501

/**
 * Normalize a candidate emoji: trimmed, non-blank, short, and free of
 * letters/digits (mirrors the web validator's intent without pretending to
 * be a full grapheme check). Returns null for anything unusable.
 */
internal fun normalizeReactionEmoji(raw: String?): String? {
    val e = raw?.trim().orEmpty()
    if (e.isEmpty() || e == "null" || e.length > 16) return null
    if (e.any { it.isLetterOrDigit() }) return null
    return e
}

/** Grouping key: variation selectors don't make a different reaction (❤ vs ❤️). */
internal fun reactionKey(emoji: String): String =
    emoji.replace("️", "").replace("︎", "")

/**
 * Merge duplicates (same emoji modulo variation selectors): counts add up,
 * [MessageReaction.mine] is OR-ed, first-seen emoji/order wins, and
 * non-positive counts are dropped. Invalid emoji are dropped.
 */
internal fun groupReactions(reactions: List<MessageReaction>): List<MessageReaction> {
    val byKey = linkedMapOf<String, MessageReaction>()
    for (r in reactions) {
        val emoji = normalizeReactionEmoji(r.emoji) ?: continue
        if (r.count <= 0) continue
        val key = reactionKey(emoji)
        val prev = byKey[key]
        byKey[key] = if (prev == null) {
            MessageReaction(emoji, r.count, r.mine)
        } else {
            prev.copy(count = prev.count + r.count, mine = prev.mine || r.mine)
        }
    }
    return byKey.values.toList()
}

/**
 * Toggle the current user's reaction, web semantics: same emoji again
 * clears it; a different emoji replaces the user's previous one (one
 * reaction per person per message). Other people's counts are untouched.
 */
internal fun toggleReaction(
    current: List<MessageReaction>,
    emoji: String,
): List<MessageReaction> {
    val picked = normalizeReactionEmoji(emoji) ?: return groupReactions(current)
    val pickedKey = reactionKey(picked)
    val wasMine = current.any { it.mine && reactionKey(it.emoji) == pickedKey }
    // Remove my contribution wherever it was.
    val withoutMine = current.mapNotNull { r ->
        if (!r.mine) r else r.copy(count = r.count - 1, mine = false).takeIf { it.count > 0 }
    }
    if (wasMine) return groupReactions(withoutMine)
    val existing = withoutMine.firstOrNull { reactionKey(it.emoji) == pickedKey }
    val next = if (existing == null) {
        withoutMine + MessageReaction(picked, 1, mine = true)
    } else {
        withoutMine.map {
            if (reactionKey(it.emoji) == pickedKey) it.copy(count = it.count + 1, mine = true) else it
        }
    }
    return groupReactions(next)
}

/**
 * Optimistic toggle bookkeeping: [previous] is the exact list to restore on
 * failure, [optimistic] is what the UI shows immediately. Pure so the
 * rollback path is unit-testable without Compose or the network.
 */
internal data class ReactionToggle(
    val previous: List<MessageReaction>,
    val optimistic: List<MessageReaction>,
)

internal fun optimisticToggle(
    current: List<MessageReaction>,
    emoji: String,
): ReactionToggle = ReactionToggle(
    previous = groupReactions(current),
    optimistic = toggleReaction(current, emoji),
)

/**
 * Roll back only if the list still shows our optimistic value; if a newer
 * server poll/toggle already replaced it, that newer value wins.
 */
internal fun rollbackToggle(
    current: List<MessageReaction>,
    toggle: ReactionToggle,
): List<MessageReaction> =
    if (groupReactions(current) == toggle.optimistic) toggle.previous else current

// ── Tolerant server parsing ──────────────────────────────────────────────────
// Old tasks have no reaction fields at all and must parse to empty lists.
// Accepted shapes (array, map, or singular string), per target:
//   [{emoji,count,mine}] · [{emoji,users:[…]}] · ["👍","❤️"]
//   {"👍":2,"❤️":true} · {"👍":{count:2,mine:true}} · "👍"

private fun JSONObject.reactionEmoji(): String? =
    normalizeReactionEmoji(optString("emoji"))
        ?: normalizeReactionEmoji(optString("reaction"))
        ?: normalizeReactionEmoji(optString("value"))

private fun JSONObject.reactionMine(): Boolean {
    for (k in listOf("mine", "me", "byMe", "isMine", "reacted", "reactedByMe")) {
        if (has(k) && !isNull(k)) {
            when (val v = opt(k)) {
                is Boolean -> return v
                is Number -> return v.toInt() != 0
                is String -> return v.trim().lowercase() in setOf("true", "1", "yes")
            }
        }
    }
    val users = optJSONArray("users") ?: optJSONArray("by") ?: optJSONArray("reactors")
    if (users != null) {
        for (i in 0 until users.length()) {
            val u = users.opt(i)
            val id = when (u) {
                is String -> u
                is JSONObject -> u.optString("id").ifBlank { u.optString("uid") }
                else -> ""
            }
            if (id in setOf("me", "self", "current", "currentUser")) return true
            if (u is JSONObject && u.optBoolean("mine", false)) return true
        }
    }
    return false
}

private fun JSONObject.reactionCount(): Int {
    for (k in listOf("count", "n", "total", "reactionsCount")) {
        if (has(k) && !isNull(k)) {
            val n = optInt(k, -1)
            if (n >= 0) return n
        }
    }
    val users = optJSONArray("users") ?: optJSONArray("by") ?: optJSONArray("reactors")
    if (users != null && users.length() > 0) return users.length()
    return 1
}

/** Parse any of the tolerated reaction shapes; never throws, [] when absent. */
internal fun parseReactionsValue(raw: Any?): List<MessageReaction> {
    val out = mutableListOf<MessageReaction>()
    when (raw) {
        is JSONArray -> for (i in 0 until raw.length()) {
            when (val item = raw.opt(i)) {
                is String -> normalizeReactionEmoji(item)?.let { out += MessageReaction(it) }
                is JSONObject -> item.reactionEmoji()?.let { emoji ->
                    val mine = item.reactionMine()
                    out += MessageReaction(emoji, item.reactionCount(), mine)
                }
            }
        }
        is JSONObject -> {
            val keys = raw.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val emoji = normalizeReactionEmoji(key) ?: continue
                when (val v = raw.opt(key)) {
                    is Number -> out += MessageReaction(emoji, v.toInt())
                    is Boolean -> if (v) out += MessageReaction(emoji, 1, mine = true)
                    is JSONObject -> {
                        val mine = v.reactionMine()
                        out += MessageReaction(emoji, v.reactionCount(), mine)
                    }
                    is JSONArray -> out += MessageReaction(emoji, v.length().coerceAtLeast(1))
                    is String -> normalizeReactionEmoji(v)?.let { out += MessageReaction(it) }
                }
            }
        }
        is String -> normalizeReactionEmoji(raw)?.let { out += MessageReaction(it) }
    }
    return groupReactions(out)
}

private val USER_REACTION_KEYS = listOf("userReactions", "goalReactions", "user_reactions")
private val ASSISTANT_REACTION_KEYS =
    listOf("assistantReactions", "replyReactions", "noteReactions", "assistant_reactions")

private fun JSONObject.firstReactionValue(keys: List<String>): Any? {
    for (k in keys) if (has(k) && !isNull(k)) return opt(k)
    return null
}

private fun reactionTargetOf(raw: String): ReactionTarget? = when (raw.trim().lowercase()) {
    "user", "goal", "human", "me" -> ReactionTarget.USER
    "assistant", "reply", "note", "bot", "naje", "ai" -> ReactionTarget.ASSISTANT
    else -> null
}

/**
 * Split a task object's reaction fields into (user, assistant) lists.
 * Precedence: explicit per-target keys, then a `reactions` container
 * (map with user/assistant keys, or array items carrying target/role),
 * then a bare `reactions` array/map (task-level = the assistant reply),
 * then the converse-style singular `reaction` string (assistant reacting
 * to the user's message, never marked mine). `myReaction` marks mine on
 * the assistant list. Absent everything → both empty (old tasks).
 */
internal fun parseTaskReactions(
    task: JSONObject,
): Pair<List<MessageReaction>, List<MessageReaction>> {
    var user = parseReactionsValue(task.firstReactionValue(USER_REACTION_KEYS))
    var assistant = parseReactionsValue(task.firstReactionValue(ASSISTANT_REACTION_KEYS))

    val container = if (task.has("reactions") && !task.isNull("reactions")) task.opt("reactions") else null
    if (container is JSONObject &&
        (container.has("user") || container.has("goal") ||
            container.has("assistant") || container.has("reply") || container.has("note"))
    ) {
        if (user.isEmpty()) {
            user = parseReactionsValue(
                container.opt("user") ?: container.opt("goal"),
            )
        }
        if (assistant.isEmpty()) {
            assistant = parseReactionsValue(
                container.opt("assistant") ?: container.opt("reply") ?: container.opt("note"),
            )
        }
    } else if (container is JSONArray && container.length() > 0 &&
        (0 until container.length()).any {
            val o = container.optJSONObject(it)
            o != null && reactionTargetOf(
                o.optString("target").ifBlank { o.optString("role") }.ifBlank { o.optString("from") },
            ) != null
        }
    ) {
        val userItems = JSONArray()
        val assistantItems = JSONArray()
        for (i in 0 until container.length()) {
            val o = container.optJSONObject(i) ?: continue
            val target = reactionTargetOf(
                o.optString("target").ifBlank { o.optString("role") }.ifBlank { o.optString("from") },
            ) ?: ReactionTarget.ASSISTANT
            if (target == ReactionTarget.USER) userItems.put(o) else assistantItems.put(o)
        }
        if (user.isEmpty()) user = parseReactionsValue(userItems)
        if (assistant.isEmpty()) assistant = parseReactionsValue(assistantItems)
    } else if (container != null && assistant.isEmpty()) {
        assistant = parseReactionsValue(container)
    }

    if (user.isEmpty()) {
        normalizeReactionEmoji(task.optString("reaction"))?.let {
            user = listOf(MessageReaction(it, 1, mine = false))
        }
    }

    val my = normalizeReactionEmoji(task.optString("myReaction"))
        ?: normalizeReactionEmoji(task.optString("my_reaction"))
    if (my != null) {
        assistant = groupReactions(
            assistant.map {
                if (reactionKey(it.emoji) == reactionKey(my)) it.copy(mine = true) else it
            } + if (assistant.none { reactionKey(it.emoji) == reactionKey(my) }) {
                listOf(MessageReaction(my, 1, mine = true))
            } else {
                emptyList()
            },
        )
    }
    return user to assistant
}

/**
 * Extract the authoritative list for [target] from a toggle response.
 * Returns null when the response carries no reaction data at all (caller
 * keeps the optimistic value only because the server accepted the write).
 */
internal fun parseReactionResponse(
    json: JSONObject,
    target: ReactionTarget,
): List<MessageReaction>? {
    val root = json.optJSONObject("task") ?: json
    val (user, assistant) = parseTaskReactions(root)
    val picked = if (target == ReactionTarget.USER) user else assistant
    val hasAny = root.has("reactions") || root.has("reaction") ||
        USER_REACTION_KEYS.any { root.has(it) } ||
        ASSISTANT_REACTION_KEYS.any { root.has(it) } ||
        root.has("myReaction") || root.has("my_reaction")
    return if (hasAny) picked else null
}

// ── UI: flat pills + picker row ──────────────────────────────────────────────

private fun r(ar: String, en: String) = if (Lang.en) en else ar

/**
 * Persisted reaction pills under a message. Flat: W.elevated fill (white in
 * light theme via W.surface), W.line border; the user's own pill gets the
 * gold border + W.card fill (selected state only). RTL-safe plain Row.
 * Tapping a pill toggles it when [enabled]; otherwise pills are read-only.
 */
@Composable
internal fun ReactionPills(
    reactions: List<MessageReaction>,
    enabled: Boolean,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (reactions.isEmpty()) return
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        reactions.forEach { reaction ->
            val shape = RoundedCornerShape(999.dp)
            val label = if (reaction.mine) {
                r("تفاعلك ${reaction.emoji}، اضغط للإلغاء", "Your reaction ${reaction.emoji}, tap to remove")
            } else {
                r("تفاعل ${reaction.emoji}", "Reaction ${reaction.emoji}")
            }
            Row(
                Modifier
                    .clip(shape)
                    .background(if (reaction.mine) W.card else if (IsDark) W.elevated else Color.White)
                    .border(1.dp, if (reaction.mine) ReactionSelectedGold else W.line, shape)
                    .then(
                        if (enabled) {
                            Modifier.clickable { onToggle(reaction.emoji) }
                        } else {
                            Modifier
                        },
                    )
                    .semantics { contentDescription = label }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(reaction.emoji, fontSize = 13.sp)
                if (reaction.count > 1) {
                    Text(
                        reaction.count.toString(),
                        color = if (reaction.mine) W.ink else W.muted,
                        fontSize = 12.sp,
                        fontWeight = if (reaction.mine) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

/**
 * Emoji picker row opened by long-press (or the react action). Flat pill
 * bar like the existing converse picker: W.elevated, W.line border, gold
 * ring only on the currently-selected emoji.
 */
@Composable
internal fun ReactionPickerRow(
    reactions: List<MessageReaction>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mineKey = reactions.firstOrNull { it.mine }?.let { reactionKey(it.emoji) }
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier
            .horizontalScroll(rememberScrollState())
            .clip(shape)
            .background(if (IsDark) W.elevated else Color.White)
            .border(1.dp, W.line, shape)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        REACTION_PICKER_EMOJI.forEach { emoji ->
            val selected = mineKey != null && reactionKey(emoji) == mineKey
            val label = if (selected) {
                r("إلغاء التفاعل $emoji", "Remove reaction $emoji")
            } else {
                r("تفاعل بـ$emoji", "React with $emoji")
            }
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (selected) W.card else Color.Transparent)
                    .border(
                        1.dp,
                        if (selected) ReactionSelectedGold else Color.Transparent,
                        CircleShape,
                    )
                    .clickable { onPick(emoji) }
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Text(emoji, fontSize = 19.sp)
            }
        }
    }
}
