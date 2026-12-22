package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Assistant home entry card + «ضبط الواجهة الرئيسية للتطبيق».
 *
 * On the fresh/empty normal text chat the existing «إنشاء مساعد» card
 * (D4.1, [CreateAssistantCard]) shows while the user has no assistant; once
 * an assistant exists it is replaced by a compact flat pill
 * «اسأل <اسم المساعد>» that opens the assistant chat in one tap.
 *
 * The start-screen choice is stored locally in SharedPreferences per account
 * and applied only on a normal launch (never for deep links, shortcuts,
 * shares or a restored recent chat).
 *
 * Flat W theme only: white / #212121 with #3A3A3A borders; no gradients,
 * glow or glass.
 */

/** Mode of the assistant entry card on the normal chat home. */
enum class AssistantHomeCardMode { HIDDEN, CREATE, ASK }

/**
 * Card mode decision (pure):
 * - still loading, or the bots check failed (offline / error) → HIDDEN (silent);
 * - loaded with at least one assistant → ASK (compact «اسأل <name>»);
 * - loaded with none → CREATE (existing «إنشاء مساعد» card).
 */
fun assistantHomeCardMode(loaded: Boolean, botCount: Int, failed: Boolean): AssistantHomeCardMode = when {
    !loaded || failed -> AssistantHomeCardMode.HIDDEN
    botCount > 0 -> AssistantHomeCardMode.ASK
    else -> AssistantHomeCardMode.CREATE
}

/** «اسأل يزن» / `Ask Yazan`; blank names fall back to «اسأل مساعدك» / `Ask your assistant`. */
fun askAssistantLabel(name: String?, en: Boolean): String {
    val clean = name?.trim().orEmpty()
    return Loc.pick("اسأل ${clean.ifEmpty { "مساعدك" }}", "Ask ${clean.ifEmpty { "your assistant" }}", en)
}

/** Bridge from the compact «اسأل <name>» pill to MainActivity's assistant surface. */
object AssistantOpenNav {
    var requested by mutableStateOf(false)
}

/**
 * Assistant entry card for the normal chat empty state. Self-checking via
 * GET /api/bots ([Bots.list]) once; hides silently on failure. In [preview]
 * it renders the create card unconditionally (design previews).
 */
@Composable
fun AssistantHomeEntryCard(
    preview: Boolean = false,
    onOpenAssistant: () -> Unit = { AssistantOpenNav.requested = true },
    modifier: Modifier = Modifier,
) {
    var loaded by remember { mutableStateOf(preview) }
    var failed by remember { mutableStateOf(false) }
    var bots by remember { mutableStateOf<List<Bot>>(emptyList()) }
    LaunchedEffect(preview) {
        if (preview) return@LaunchedEffect
        runCatching { Bots.list() }
            .onSuccess { bots = it; loaded = true }
            .onFailure { failed = true; loaded = true }
    }
    when (assistantHomeCardMode(loaded, bots.size, failed)) {
        AssistantHomeCardMode.HIDDEN -> Unit
        AssistantHomeCardMode.CREATE -> CreateAssistantCard(preview = true, modifier = modifier)
        AssistantHomeCardMode.ASK -> {
            val assistant = pickAssistant(bots)
            AskAssistantPill(name = assistant.name, bot = assistant, onClick = onOpenAssistant, modifier = modifier)
        }
    }
}

/** Compact flat pill «اسأل <اسم المساعد>». */
@Composable
fun AskAssistantPill(name: String, bot: Bot?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = askAssistantLabel(name, !Lang.rtl)
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(50))
                .background(W.elevated)
                .border(1.dp, W.line, RoundedCornerShape(50))
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp)
                .testTag("assistant_home_ask_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(W.card).border(1.dp, W.line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (bot != null) BotMark(bot.avatar, bot.color, 22.dp, spec = bot.avatarSpec)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                label,
                color = W.ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = W.muted,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

// ── Default start screen ───────────────────────────────────────────────────

/** «ضبط الواجهة الرئيسية للتطبيق» choices. */
enum class StartScreenChoice(val id: String) {
    TEXT_CHAT("text_chat"),
    ASSISTANT("assistant");

    fun title(en: Boolean): String = when (this) {
        ASSISTANT -> Loc.pick("ضبط المساعد كواجهة دردشة أولى في التطبيق", "Assistant as default chat", en)
        TEXT_CHAT -> Loc.pick("ضبط الواجهة الأولى دردشة نصية", "Standard text chat", en)
    }

    /** Short subtitle for the settings row. */
    fun summary(en: Boolean): String = when (this) {
        ASSISTANT -> Loc.pick("المساعد كواجهة دردشة أولى", "Assistant as default chat", en)
        TEXT_CHAT -> Loc.pick("دردشة نصية", "Standard text chat", en)
    }

    companion object {
        val DEFAULT = TEXT_CHAT
        fun fromId(id: String?): StartScreenChoice = values().firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** Display order of the two options (assistant first, as in the owner's request). */
val START_SCREEN_OPTIONS: List<StartScreenChoice> = listOf(StartScreenChoice.ASSISTANT, StartScreenChoice.TEXT_CHAT)

/**
 * What the app opens on launch (pure):
 * - assistant selected AND the user has an assistant → assistant chat;
 * - otherwise (default text chat, or no assistant yet) → standard text chat.
 */
fun resolveStartScreen(choice: StartScreenChoice, hasAssistant: Boolean): StartScreenChoice =
    if (choice == StartScreenChoice.ASSISTANT && hasAssistant) StartScreenChoice.ASSISTANT else StartScreenChoice.TEXT_CHAT

/** Local persistence of the start-screen choice (SharedPreferences, per account). */
object AssistantStartScreenPrefs {
    private const val PREFS = "naje_assistant_start_screen"
    private const val KEY = "start_screen"

    private fun p(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun key(uid: String?) = if (uid.isNullOrBlank()) KEY else KEY + "_" + uid

    fun read(ctx: Context, uid: String? = Backend.uid): StartScreenChoice =
        StartScreenChoice.fromId(runCatching { p(ctx).getString(key(uid), null) }.getOrNull())

    fun write(ctx: Context, choice: StartScreenChoice, uid: String? = Backend.uid) {
        runCatching { p(ctx).edit().putString(key(uid), choice.id).apply() }
    }
}

/**
 * A normal launch (pure): no preview screen/studio/type extras, no deep link,
 * no shortcut / share entry, not an activity recreation, and no recently
 * restored chat/studio/tab.
 */
fun isNormalAppLaunch(
    preview: Boolean,
    hasStartExtras: Boolean,
    hasDeepLink: Boolean,
    hasEntryAction: Boolean,
    recreated: Boolean,
    restoredSomething: Boolean,
): Boolean = !preview && !hasStartExtras && !hasDeepLink && !hasEntryAction && !recreated && !restoredSomething

/**
 * Process-level record of how this launch started. [MainActivity.onCreate]
 * arms it once; AppMain consumes it once after deciding.
 */
object AssistantStartLaunch {
    @Volatile
    var normalLaunch: Boolean = false

    fun arm(normal: Boolean) { normalLaunch = normal }

    /** Returns whether the start-screen rule may run, and disarms it. */
    fun consume(): Boolean {
        val v = normalLaunch
        normalLaunch = false
        return v
    }
}
