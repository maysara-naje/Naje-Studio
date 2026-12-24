package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * D4 — assistant creation flow helpers (spec §6) + D5 top-bar menu data.
 *
 * Pure logic lives at the top so it is unit-testable without Compose:
 * name validation (max 40), the post-creation greeting, the ⋮ menu order,
 * and the inline-card visibility decision. UI below is flat W-theme only:
 * dark #000/#212121/#2F2F2F with #3A3A3A borders, light white; no glass,
 * gradients, shadows or glow. Arabic-first with English equivalents, and
 * start/end (never left/right) so RTL mirrors correctly.
 */

/** Spec §6: «اسم المساعد» is capped at 40 characters. */
const val ASSISTANT_NAME_MAX = 40

/** Trims and caps a typed assistant name for storage. Pure. */
fun normalizeAssistantName(raw: String): String = raw.trim().take(ASSISTANT_NAME_MAX)

/** Caps live input at the limit without trimming (so spaces can be typed). Pure. */
fun capAssistantNameInput(raw: String): String = raw.take(ASSISTANT_NAME_MAX)

/** A name is usable when it has non-blank content within the limit. Pure. */
fun isValidAssistantName(raw: String): Boolean {
    val name = raw.trim()
    return name.isNotEmpty() && name.length <= ASSISTANT_NAME_MAX
}

/**
 * First message the assistant shows right after creation (D4.3): greets the
 * user by name when known, introduces itself by its chosen name, offers
 * help. Arabic-first; [en] picks the English twin. Pure.
 */
fun assistantGreeting(userName: String?, assistantName: String, en: Boolean): String {
    val me = normalizeAssistantName(assistantName).ifBlank { Loc.pick("مساعدك", "your assistant", en) }
    val user = userName?.trim()?.takeIf { it.isNotEmpty() }
    return if (en) {
        val hello = if (user != null) "Hi $user! " else "Hi! "
        hello + "I'm $me, your assistant. I can research, write, plan and follow up on " +
            "things for you — just tell me what you need, or pick one of the ideas below."
    } else {
        val hello = if (user != null) "أهلاً $user! " else "أهلاً! "
        hello + "أنا $me، مساعدك. بقدر أبحث وأكتب وأخطّط وأتابع أمورك عنك — " +
            "قلّي شو بتحتاج، أو اختر فكرة من تحت لنبلّش."
    }
}

/**
 * Welcome messages shown right after creation (owner note): several
 * assistant bubbles introducing itself as «أنا مساعد <الاسم>», explaining
 * its capabilities and inviting a command. The server seeds the real,
 * plan-aware copies as completed tasks on creation; this pure twin covers
 * preview mode. Pure.
 */
fun assistantWelcomeMessages(userName: String?, assistantName: String, en: Boolean): List<String> {
    val me = normalizeAssistantName(assistantName).ifBlank { Loc.pick("مساعدك", "your assistant", en) }
    val user = userName?.trim()?.takeIf { it.isNotEmpty() }
    return if (en) {
        listOf(
            (if (user != null) "Hi $user! " else "Hi! ") +
                "I'm assistant $me — connected and ready, with the permissions of your plan.",
            "I can create videos and images, build and publish websites, research, write, " +
                "plan and follow up on your work — with access across NAJE according to your plan.",
            "Give me a command and I'll start right away.",
        )
    } else {
        listOf(
            (if (user != null) "أهلاً $user! " else "أهلاً! ") +
                "أنا مساعد $me — متصل وجاهز، وبصلاحيات خطتك.",
            "بقدر أعمل فيديو وصور، أبني وأنشر مواقع، أبحث وأكتب وأخطّط وأتابع شغلك — " +
                "مع وصول لكل NAJE حسب خطتك.",
            "اعطيني أمر وببلّش فورًا.",
        )
    }
}

/** Current user's display name for the greeting, or null when unknown. */
fun currentUserDisplayName(): String? =
    Backend.auth?.currentUser?.displayName?.trim()?.takeIf { it.isNotEmpty() }

/** D5 ⋮ menu entries, in spec order. Ids are stable for wiring/tests. */
enum class AssistantMenuAction(val id: String, val ar: String, val en: String) {
    RENAME("rename", "إعادة التسمية", "Rename"),
    SEARCH("search", "البحث في الدردشة", "Search in chat"),
    SHARE_TEMPLATE("share_template", "مشاركة كقالب…", "Share as template…"),
    SETTINGS("settings", "إعدادات المساعد", "Assistant settings");

    val title: String get() = Loc.pick(ar, en)
}

/** The ⋮ menu in display order (spec §7). Pure data, unit-tested. */
val ASSISTANT_MENU_ACTIONS: List<AssistantMenuAction> = AssistantMenuAction.values().toList()

/**
 * Inline «إنشاء مساعد» card visibility (D4.1): shown only once the bots
 * list has loaded successfully AND is empty. While loading, when the user
 * already has an assistant, or when the check failed (offline / error),
 * the card hides silently. Pure.
 */
fun shouldShowCreateAssistantCard(loaded: Boolean, botCount: Int, failed: Boolean): Boolean =
    loaded && !failed && botCount == 0

/**
 * Bridge from the normal chat's empty state to MainActivity, which owns the
 * bot surface state: setting [requested] opens the creation screen
 * (BotScreen with no start bot). Mirrors the existing BotNav pattern.
 */
object AssistantCreationNav {
    var requested by mutableStateOf(false)
}

/**
 * D4.1 inline flat card «إنشاء مساعد» for the normal chat / empty state.
 * Self-checking: asks GET /api/bots (via [Bots.list]) once and renders only
 * when the user has no assistant; hides silently on any failure. In
 * [preview] it renders unconditionally so design previews can show it.
 */
@Composable
fun CreateAssistantCard(
    preview: Boolean = false,
    onCreate: () -> Unit = { AssistantCreationNav.requested = true },
    modifier: Modifier = Modifier,
) {
    var loaded by remember { mutableStateOf(preview) }
    var failed by remember { mutableStateOf(false) }
    var botCount by remember { mutableStateOf(0) }
    LaunchedEffect(preview) {
        if (preview) return@LaunchedEffect
        runCatching { Bots.list() }
            .onSuccess { botCount = it.size; loaded = true }
            .onFailure { failed = true; loaded = true }
    }
    if (!shouldShowCreateAssistantCard(loaded, botCount, failed)) return

    Row(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(W.elevated)
            .border(1.dp, W.line, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onCreate)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(W.card).border(1.dp, W.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = W.ink,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                Loc.pick("إنشاء مساعد", "Create your assistant"),
                color = W.ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                Loc.pick("سمّيه، اختر ألوانه، وخليه يساعدك كل يوم.", "Name it, pick its colours, and let it help you every day."),
                color = W.muted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }
        Spacer(Modifier.width(8.dp))
        // AutoMirrored: points "forward" in both RTL and LTR.
        Icon(
            Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = Loc.pick("إنشاء مساعد", "Create assistant"),
            tint = W.muted,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * D4.3 greeting shown as the assistant's first message after creation.
 * Flat bubble on the start side; no name label around the avatar (D5).
 */
@Composable
fun AssistantGreetingBubble(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Box(
            Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(W.elevated)
                .border(1.dp, W.line, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(text, color = W.ink, fontSize = 14.sp, lineHeight = 21.sp)
        }
    }
}
