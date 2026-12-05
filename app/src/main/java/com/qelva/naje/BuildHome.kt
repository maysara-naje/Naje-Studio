package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import org.json.JSONArray
import org.json.JSONObject

/** Quiet Ask / Imagine / Build strip — NAJE names only. */
@Composable fun AskImagineBuildTabs(active: String, onAsk: () -> Unit, onImagine: () -> Unit, onBuild: () -> Unit) {
    // Removed: اسأل / تخيل / بناء strip — mode via drawer chips + studios only.
}

data class BuildTpl(val id: String, val title: String, val icon: String, val prompt: String)

/** Website GROK_BUILD_STARTER_TEMPLATES (UiChatPanel.tsx) shipped as assets/build_templates.json. */
fun loadBuildTemplates(ctx: Context): List<BuildTpl> = runCatching {
    val raw = ctx.assets.open("build_templates.json").bufferedReader().use { it.readText() }
    val arr = JSONArray(raw)
    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        BuildTpl(o.optString("id"), o.optString("title"), o.optString("icon"), o.optString("prompt"))
    }
}.getOrDefault(emptyList())

/** Website UiChatPanel empty state: hammer in a circle + «ابني التطبيق» + short subtitle. Cards sit above the composer. */
/** Once the user has Build projects, those replace the starter templates in the row above the box. */
object BuildProjects {
    var hasAny by mutableStateOf(false)
    var list by mutableStateOf<List<JSONObject>>(emptyList())
    var loaded by mutableStateOf(false)
    /** Last load failure, if any: the visible list may be a fake empty, so the UI shows a retry instead. */
    var error by mutableStateOf<String?>(null)
    /** Account the cached list belongs to; switching accounts resets the cache. */
    var loadedUid by mutableStateOf<String?>(null)

    fun ensureUid(uid: String?) {
        if (loadedUid != uid) {
            list = emptyList()
            hasAny = false
            loaded = false
            error = null
            loadedUid = uid
        }
    }

    fun clear() {
        list = emptyList()
        hasAny = false
        loaded = false
        error = null
        loadedUid = null
    }
}

/** Build-projects fetch result, kept separate from the cached list so a network error never looks like «no projects». */
sealed interface BuildProjectsResult {
    data class Ok(val items: List<JSONObject>) : BuildProjectsResult
    data class Err(val throwable: Throwable) : BuildProjectsResult
}

/** Raw project rows, tolerating single corrupt entries instead of dropping the whole list. */
fun JSONArray.toProjectList(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

suspend fun loadBuildProjectsResult(preview: Boolean): BuildProjectsResult {
    if (preview) return BuildProjectsResult.Ok(listOf(JSONObject().put("name", "NAJE").put("slug", "naje").put("id", "demo")))
    return try {
        val j = JSONObject(Backend.get("/v1/build/projects"))
        val arr = j.optJSONArray("data") ?: j.optJSONArray("projects") ?: j.optJSONArray("items") ?: JSONArray()
        BuildProjectsResult.Ok(arr.toProjectList())
    } catch (t: Throwable) {
        BuildProjectsResult.Err(t)
    }
}

/** Refreshes the shared cache for the current account. A failed refresh keeps the previous list so one error never wipes the user's projects. */
suspend fun refreshBuildProjects(preview: Boolean) {
    if (preview) {
        BuildProjects.loadedUid = null
        BuildProjects.list = (loadBuildProjectsResult(true) as BuildProjectsResult.Ok).items
        BuildProjects.hasAny = BuildProjects.list.isNotEmpty()
        BuildProjects.error = null
        BuildProjects.loaded = true
        return
    }
    BuildProjects.ensureUid(Backend.uid)
    when (val r = loadBuildProjectsResult(false)) {
        is BuildProjectsResult.Ok -> {
            BuildProjects.list = r.items
            BuildProjects.hasAny = r.items.isNotEmpty()
            BuildProjects.error = null
            BuildProjects.loaded = true
        }
        is BuildProjectsResult.Err -> {
            // Keep any previously loaded list; only mark loaded when there is nothing to show yet.
            if (BuildProjects.list.isEmpty()) BuildProjects.loaded = true
            BuildProjects.error = r.throwable.message?.takeIf { it.isNotBlank() }
                ?: if (Lang.en) "Couldn't load projects." else "تعذّر تحميل المشاريع."
        }
    }
}

@Composable fun BuildEmptyHome(modifier: Modifier, preview: Boolean = false) {
    var retryTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(preview, retryTick) { refreshBuildProjects(preview) }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Spacer(Modifier.height(48.dp))
        Box(Modifier.size(72.dp).clip(CircleShape).background(W.zinc100).border(1.dp, W.line.copy(alpha = .6f), CircleShape),
            contentAlignment = Alignment.Center) {
            NajeAgentMark("build", 56.dp)
        }
        Spacer(Modifier.height(16.dp))
        Text(if (Lang.en) "Build the app" else "ابني التطبيق", color = W.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            if (BuildProjects.hasAny) {
                if (Lang.en) "Describe a new app, or continue one of your projects from the row below."
                else "صف تطبيقاً جديداً، أو كمّل أحد مشاريعك من الشريط أدناه."
            } else if (Lang.en) "Describe what to build, or pick a live template below — Naje ships working code right away."
            else "صف ما تريد بناؤه أو اختر قالباً تفاعلياً أدناه وسيقوم ناجي بتنفيذه فوراً مع كود حي",
            color = W.muted, fontSize = 12.sp, lineHeight = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 340.dp))
        if (BuildProjects.error != null && !BuildProjects.hasAny && BuildProjects.loaded) {
            Spacer(Modifier.height(12.dp))
            Text(BuildProjects.error!!, color = W.rose, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            WPill(if (Lang.en) "Retry" else "إعادة المحاولة", primary = true, modifier = Modifier.height(38.dp)) { retryTick++ }
        }
        Spacer(Modifier.height(40.dp))
    }
}

/** Compact project or starter row pinned above the Build composer. Replaces the old template strip for Build only. */
@Composable fun BuildComposerCardRow(busy: Boolean, onOpenProject: (JSONObject) -> Unit, onSendTemplate: (String) -> Unit, preview: Boolean = false) {
    var retryTick by remember { mutableIntStateOf(0) }
    // Loads on its own so the row works even when BuildEmptyHome was never composed (e.g. non-empty chats).
    LaunchedEffect(preview, retryTick) { if (!BuildProjects.loaded) refreshBuildProjects(preview) }
    if (!BuildProjects.loaded) return
    val ctx = LocalContext.current
    val en = Lang.en
    val templates = remember { loadBuildTemplates(ctx) }
    if (BuildProjects.error != null && BuildProjects.list.isEmpty()) {
        CompactStudioCardRow(listOf(
            CompactStudioCard(
                key = "bp:retry",
                title = BuildProjects.error!!,
                status = if (en) "Tap to retry" else "اضغط لإعادة المحاولة",
                icon = LuHammer,
                onClick = { if (!busy) retryTick++ },
            ),
        ))
        return
    }
    val cards = if (BuildProjects.list.isNotEmpty()) {
        BuildProjects.list.take(12).map { p ->
            val id = p.optString("id").ifBlank { p.hashCode().toString() }
            val name = p.cleanStr("name") ?: if (en) "Untitled" else "بدون اسم"
            val published = p.optJSONObject("published") != null
            val status = buildProjectStatusLine(published, p.optInt("current_version", 0), p.optJSONArray("versions")?.length() ?: 0, en)
            CompactStudioCard(
                key = "bp:$id",
                title = name,
                status = status,
                imageUrl = p.cleanStr("cover_url"),
                icon = LuHammer,
                onClick = { if (!busy) onOpenProject(p) },
            )
        }
    } else {
        templates.map { t ->
            CompactStudioCard(
                key = "bt:${t.id.ifBlank { t.title }}",
                title = t.title.ifBlank { if (en) "Template" else "قالب" },
                status = if (en) "Template" else "قالب",
                emoji = t.icon.takeIf { it.isNotBlank() },
                icon = LuHammer,
                onClick = { if (!busy && t.prompt.isNotBlank()) onSendTemplate(t.prompt) },
            )
        }
    }
    CompactStudioCardRow(cards)
}

/**
 * Open a previous Build project in its chat.
 * Stored chat (project chat id, or the chat that already has this project id) opens like the chats sheet.
 * Otherwise the current empty Build chat is bound to the project so the next message edits it.
 * The chat tab stays open; the preview URL is still stored for the preview tab.
 */
fun openBuildProjectCard(ctx: Context, project: JSONObject, currentChatKey: String, openChat: (String, String) -> Unit) {
    val pid = project.optString("id").takeIf { it.isNotBlank() && it != "null" } ?: return
    val name = project.cleanStr("name") ?: if (Lang.en) "Untitled" else "بدون اسم"
    val pub = project.optJSONObject("published")
    val url = pub?.cleanStr("open_url")?.takeIf { it.startsWith("http") }
        ?: pub?.cleanStr("url")?.takeIf { it.startsWith("http") }
        ?: project.cleanStr("preview_url")?.takeIf { it.startsWith("http") }
    BuildView.title = name
    BuildView.url = url
    BuildView.tab = "chat"
    val explicit = project.cleanStr("chat_id") ?: project.cleanStr("chatId") ?: project.cleanStr("conversation_id")
    val prefs = ctx.getSharedPreferences("naje_build_pub", Context.MODE_PRIVATE)
    val found = resolveBuildChatKey(explicit, prefs.all, pid)
    if (found != null && found != currentChatKey) {
        BuildPub.setPid(ctx, found, pid)
        prefs.edit().putString("name:$found", name.take(80)).apply()
        openChat(found, "build")
    } else {
        if (currentChatKey.isNotBlank()) BuildPub.chatKey = currentChatKey
        BuildPub.adopt(ctx, project, null)
    }
}

/** Website «إنشاء من قالب» carousel above the Build composer (UiChatPanel.tsx). Shows 8 at a time; refresh advances the window. */
@Composable fun BuildTemplateStrip(onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val all = remember { loadBuildTemplates(ctx) }
    if (all.isEmpty()) return
    var offset by remember { mutableIntStateOf(0) }
    val visible = remember(offset, all) {
        val n = all.size
        (0 until 8).map { all[(offset + it) % n] }
    }
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (Lang.en) "Create from a template" else "إنشاء من قالب", color = W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).clickable {
                offset = (offset + 6) % all.size
            }, contentAlignment = Alignment.Center) {
                Icon(LuRefreshCw, if (Lang.en) "Shuffle templates" else "تبديل القوالب", Modifier.size(14.dp), tint = W.muted)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().background(Color.Transparent).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            visible.forEach { t ->
                Row(Modifier.najeEmptyCard(16.dp)
                    .clickable { onPick(t.prompt) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(t.icon, fontSize = 14.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(t.title, color = W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

/** Load user's build projects from /v1/build/projects (graceful empty). Kept for publish sheets / menus. */
suspend fun loadBuildProjects(preview: Boolean): List<JSONObject> {
    return when (val r = loadBuildProjectsResult(preview)) {
        is BuildProjectsResult.Ok -> r.items
        is BuildProjectsResult.Err -> emptyList()
    }
}
