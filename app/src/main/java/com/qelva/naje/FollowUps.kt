package com.qelva.naje

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONObject

/** A text tier + thinking level chosen through the existing composer tier mechanism. */
data class PlannedTier(val id: String, val level: String)

/**
 * Highest reasoning tier the account may use, derived from the existing purchase tier.
 * Unknown state stays on Lite so the client never asks for more than the plan covers.
 */
fun highestReasoningTier(rank: Int, admin: Boolean, recharged: Boolean, rechargeKnown: Boolean): PlannedTier {
    if (admin) return PlannedTier("ultra", "xhigh")
    return when {
        rank >= 4 -> PlannedTier("ultra", "xhigh")
        rank == 3 -> if (rechargeKnown && !recharged) PlannedTier("core", "high") else PlannedTier("max", "xhigh")
        rank == 2 -> PlannedTier("core", "high")
        else -> PlannedTier("lite", "high")
    }
}

fun fastestTier(): PlannedTier = PlannedTier("lite", "low")

/** One API call per finished answer. Missing endpoints stay silent and leave the normal chips alone. */
object FollowUpSuggestions {
    private const val MAX = 3
    private const val MAX_CACHE = 120
    private val attempted = LinkedHashSet<Long>()
    private val cached = LinkedHashMap<Long, List<String>>()

    fun remembered(messageId: Long): List<String>? = cached[messageId]

    fun remember(messageId: Long, items: List<String>) {
        cached[messageId] = items.take(MAX)
        while (cached.size > MAX_CACHE) cached.remove(cached.keys.first())
    }

    fun markAttempted(messageId: Long) {
        attempted.add(messageId)
        while (attempted.size > MAX_CACHE * 2) attempted.remove(attempted.first())
    }

    fun wasAttempted(messageId: Long): Boolean = messageId in attempted

    suspend fun fetch(chatId: String?, lastUserText: String, lastAnswerText: String): List<String>? {
        if (lastAnswerText.isBlank()) return null
        val body = JSONObject()
            .put("lastUserText", lastUserText.take(2000))
            .put("lastAnswerText", lastAnswerText.take(4000))
            .put("lang", if (Lang.en) "en" else "ar")
        if (!chatId.isNullOrBlank()) body.put("chatId", chatId)
        val res = runCatching { Backend.call("/api/chat/followups", body) }.getOrNull() ?: return null
        val arr = res.optJSONArray("items") ?: return null
        return (0 until arr.length())
            .mapNotNull { arr.optString(it).trim().takeIf { s -> s.isNotBlank() } }
            .distinct()
            .take(MAX)
    }
}

/**
 * «فكّر أكتر» / «جواب سريع» under the last answer, plus up to three follow-up chips from the
 * server when it offers them. Suggestions fill the composer on tap and send only on long-press.
 */
@Composable
fun FollowUpsRow(
    chatId: String?,
    messageId: Long?,
    lastUserText: String,
    lastAnswerText: String,
    enabled: Boolean,
    onFill: (String) -> Unit,
    onSend: (String) -> Unit,
    onThinkHarder: () -> Unit,
    onQuickAnswer: () -> Unit,
) {
    if (!enabled) return
    var suggestions by remember(messageId) {
        mutableStateOf(messageId?.let { FollowUpSuggestions.remembered(it) } ?: emptyList())
    }

    LaunchedEffect(messageId, enabled, lastAnswerText) {
        val id = messageId ?: return@LaunchedEffect
        if (!enabled || lastAnswerText.isBlank()) return@LaunchedEffect
        if (FollowUpSuggestions.wasAttempted(id)) return@LaunchedEffect
        FollowUpSuggestions.markAttempted(id)
        delay(650)
        val items = FollowUpSuggestions.fetch(chatId, lastUserText, lastAnswerText) ?: emptyList()
        FollowUpSuggestions.remember(id, items)
        suggestions = items
    }

    Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PolishChip(tr(R.string.cp_think_harder), emphasised = true) { onThinkHarder() }
            PolishChip(tr(R.string.cp_quick_answer)) { onQuickAnswer() }
        }
        if (suggestions.isNotEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                suggestions.forEach { text ->
                    PolishChip(text, onLongClick = { onSend(text) }) { onFill(text) }
                }
            }
        }
    }
}
