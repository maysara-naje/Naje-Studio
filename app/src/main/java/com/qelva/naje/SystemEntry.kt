package com.qelva.naje

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assistant
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Routes system entry points (share, assistant, shortcuts, widget, deep links)
 * without editing [DeepLink]. Studio paths still go through [DeepLink.pending]
 * after the host form is rewritten to a path [DeepLink.studioFromPath] understands.
 * The user always presses send; nothing here starts a turn.
 */
data class Routed(
    val kind: String,
    val draft: String = "",
    val chatId: String? = null,
    val chatType: String? = null,
    val studio: String? = null,
    val deepLink: String? = null,
    val token: Long = 0L,
)

object SystemEntry {
    /** Link hosts / first path segments / screen extras that open the unified assistant «مساعدك» (incl. retired Naje Bot ones). */
    val ASSISTANT_KEYS = setOf("bot", "bots", "naje-bot", "najebot", "naje_bot", "assistant", "masaadak")

    val route = mutableStateOf<Routed?>(null)
    var cameraEpoch by mutableIntStateOf(0)
    var memoryEpoch by mutableIntStateOf(0)

    fun assistKind(micGranted: Boolean) = if (micGranted) "voice" else "focus"

    fun requestCamera() { cameraEpoch++ }
    fun requestMemory() { memoryEpoch++ }

    fun afterLeave(go: () -> Unit) = TempLeave.ask(ChatBusy.msgCount, go)

    fun viewIntent(ctx: Context, link: String, screen: String? = null): Intent =
        Intent(ctx, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(link)
            putExtra("naje_link", link)
            if (!screen.isNullOrBlank()) putExtra("screen", screen)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }

    fun chatLink(id: String, type: String): String =
        "naje://chat?chat=${Uri.encode(id)}&type=${Uri.encode(type.ifBlank { "text" })}"

    fun consume(ctx: Context, intent: Intent?) {
        if (intent == null) return
        val share = ShareIntake.ingest(ctx, intent)
        if (share != null) {
            DeepLink.pending.value = null
            route.value = Routed("chat", draft = share.text, token = share.token)
            return
        }
        val assist = intent.getStringExtra("assist") == "1" || intent.action == Intent.ACTION_ASSIST
        if (assist) {
            DeepLink.pending.value = null
            val mic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            route.value = Routed(assistKind(mic), token = System.nanoTime())
            return
        }
        val explicit = intent.getStringExtra("naje_link") ?: intent.getStringExtra("url")
        val link = explicit ?: intent.dataString
        val routed = classify(link, intent.getStringExtra("screen")) ?: return
        when (routed.kind) {
            "ignore" -> Unit
            "studio" -> if (!routed.deepLink.isNullOrBlank()) DeepLink.pending.value = routed.deepLink
            else -> {
                DeepLink.pending.value = null
                route.value = routed.copy(token = System.nanoTime())
            }
        }
    }

    /**
     * Hosts: chat, voice, imagine, build, agent, bot/assistant («مساعدك»), memory, settings.
     * Other [DeepLink.studioFromPath] hits stay on the existing resolver.
     * Unknown naje hosts open home. Approval links return null so lane F keeps them.
     * https links outside /chat* return "ignore" so an in-app mission link is not stolen.
     */
    fun classify(raw: String?, screen: String? = null): Routed? {
        val screenRaw = screen?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        val screenKey = screenRaw?.takeIf { it != "chat" }
        val link = raw?.trim()?.takeIf { it.isNotBlank() }
        if (link == null && screenRaw == null) return null
        if (link != null && BotApprovalDeepLink.parseLink(link) != null) return null

        val uri = link?.let { Uri.parse(if (it.startsWith("/")) "https://naje-ai.qelvaai.com$it" else it) }
        val scheme = uri?.scheme?.lowercase().orEmpty()
        val host = uri?.host?.lowercase().orEmpty()
        // Non-hierarchical uris (naje:chat, mailto:, tel:) throw on getQueryParameter — never route them.
        if (uri != null && !uri.isHierarchical) return Routed("ignore")
        // Only our own schemes route anywhere; anything else (ftp:, content:, file:, ...) is ignored.
        if (scheme.isNotBlank() && scheme != "http" && scheme != "https" && scheme != "naje") return Routed("ignore")
        val ourHttps = (scheme == "https" || scheme == "http") &&
            (host == "naje-ai.qelvaai.com" || host == "naje.me" || host == "www.naje.me")
        val foreignWeb = (scheme == "https" || scheme == "http") && host.isNotBlank() && !ourHttps
        if (foreignWeb) return Routed("ignore")

        val fromHost = scheme == "naje" && host.isNotBlank()
        // Chat ids are case-sensitive: keep raw segments, lowercase only for comparisons.
        val rawSegments = buildList {
            if (fromHost) add(host)
            uri?.pathSegments?.forEach { add(it) }
        }
        val head = rawSegments.firstOrNull()?.lowercase().orEmpty()
        val key = screenKey ?: head
        val chatId = uri?.getQueryParameter("chat")?.takeIf { it.isNotBlank() }
            ?: uri?.getQueryParameter("chatId")?.takeIf { it.isNotBlank() }
            ?: rawSegments.getOrNull(1)?.takeIf { head == "chat" }
        val chatType = uri?.getQueryParameter("type")?.takeIf { it.isNotBlank() } ?: "text"
        val camera = uri?.getQueryParameter("camera") == "1" || key == "camera"
        if (camera) return Routed("camera")
        if (key == "voice") return Routed("voice")
        if (key == "imagine" || key == "image") return Routed("imagine")
        if (key == "settings") return Routed("settings")
        if (key == "memory") return Routed("memory")
        // Retired Naje Bot links (naje://bot, /naje-bot, screen=bot|bots|assistant) open the unified «مساعدك».
        if (key in ASSISTANT_KEYS) return Routed("bot")

        // Exact "chat" first segment only: /chatty or /chats is not a chat link.
        // screen "new"/"chat" with no link must still open a chat (shortcuts, widgets).
        val chatStar = ourHttps && head == "chat"
        val isChat = key == "chat" || head == "chat" || chatStar || screenRaw == "chat" || screenRaw == "new"
        if (!isChat) {
            val studio = DeepLink.studioFromPath("/$key") ?: DeepLink.studioFromPath(uri?.path)
            if (studio != null) {
                val q = uri?.encodedQuery?.takeIf { it.isNotBlank() }
                val deep = "https://naje-ai.qelvaai.com/$studio" + (q?.let { "?$it" } ?: "")
                return Routed("studio", chatId = uri?.getQueryParameter("chat") ?: uri?.getQueryParameter("chatId"), studio = studio, deepLink = deep)
            }
            if (ourHttps && head.isEmpty() && screenKey == null) return Routed("home")
            if (ourHttps) return Routed("ignore")
            if (link != null || screenKey != null) return Routed("home")
            return null
        }
        if (uri?.getQueryParameter("new") == "1" || screenRaw == "new") return Routed("chat")
        if (!chatId.isNullOrBlank()) return Routed("open-text", chatId = chatId, chatType = chatType)
        return Routed("chat")
    }

    fun openDefaultAssist(ctx: Context) {
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK
        val opened = runCatching { ctx.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(flags)) }.isSuccess
        if (opened) return
        val fallback = runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(flags)) }.isSuccess
        if (!fallback) {
            android.widget.Toast.makeText(ctx, tr(R.string.sys_assist_unavailable), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    @Composable
    fun AssistantSettingsRow() {
        val ctx = LocalContext.current
        !Lang.rtl
        SetDivider()
        SetRow(tr(R.string.sys_assist_title), Icons.Outlined.Assistant, tr(R.string.sys_assist_sub)) { openDefaultAssist(ctx) }
    }

    @Composable
    fun Bind(
        onChat: (String) -> Unit,
        onImagine: () -> Unit,
        onVoice: () -> Unit,
        onCamera: () -> Unit,
        onSettings: () -> Unit,
        onMemory: () -> Unit,
        onBot: () -> Unit,
        onFocus: () -> Unit,
        onHome: () -> Unit,
        onOpenText: (String, String) -> Unit,
    ) {
        val current = route.value
        LaunchedEffect(current?.token) {
            val cur = route.value ?: return@LaunchedEffect
            if (cur.token == 0L) return@LaunchedEffect
            when (cur.kind) {
                "chat" -> onChat(cur.draft)
                "imagine" -> onImagine()
                "voice" -> onVoice()
                "camera" -> onCamera()
                "settings" -> onSettings()
                "memory" -> onMemory()
                "bot" -> onBot()
                "focus" -> onFocus()
                "home" -> onHome()
                "open-text" -> cur.chatId?.let { onOpenText(it, cur.chatType ?: "text") }
            }
            if (route.value?.token == cur.token) route.value = null
        }
    }

    /** Attaches a share or opens the camera only on the chat composition that was just created for it. */
    @Composable
    fun bindComposer(onText: (String) -> Unit, onFile: (Uri) -> Unit, onCamera: () -> Unit) {
        val bornShare = remember { ShareIntake.armedToken }
        val bornCam = remember { cameraEpoch }
        LaunchedEffect(Unit) {
            if (bornShare != 0L && bornShare == ShareIntake.armedToken) {
                val draft = ShareIntake.pending.value
                if (draft != null && draft.token == bornShare) {
                    if (draft.text.isNotBlank()) onText(draft.text)
                    draft.files.forEach { onFile(it) }
                    if (ShareIntake.pending.value?.token == draft.token) ShareIntake.pending.value = null
                    ShareIntake.armedToken = 0L
                    ComposerFocus.request()
                }
            }
            if (bornCam != 0 && bornCam == cameraEpoch) {
                cameraEpoch = 0
                onCamera()
            }
        }
    }

    @Composable
    fun bindMemory(open: () -> Unit) {
        val epoch = memoryEpoch
        LaunchedEffect(epoch) {
            if (epoch == 0) return@LaunchedEffect
            if (memoryEpoch == epoch) memoryEpoch = 0
            open()
        }
    }
}
