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
}

@Composable fun BuildEmptyHome(modifier: Modifier) {
    LaunchedEffect(Unit) {
        val l = loadBuildProjects(false)
        BuildProjects.list = l
        BuildProjects.hasAny = l.isNotEmpty()
        BuildProjects.loaded = true
    }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Spacer(Modifier.height(48.dp))
        Box(Modifier.size(72.dp).clip(CircleShape).background(W.zinc100).border(1.dp, W.line.copy(alpha = .6f), CircleShape),
            contentAlignment = Alignment.Center) {
            Icon(LuHammer, null, Modifier.size(34.dp), tint = W.ink)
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
        Spacer(Modifier.height(40.dp))
    }
}

/** Compact project or starter row pinned above the Build composer. Replaces the old template strip for Build only. */
@Composable fun BuildComposerCardRow(busy: Boolean, onOpenProject: (JSONObject) -> Unit, onSendTemplate: (String) -> Unit) {
    if (!BuildProjects.loaded) return
    val ctx = LocalContext.current
    val en = Lang.en
    val templates = remember { loadBuildTemplates(ctx) }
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
        if (BuildPub.chatKey.isBlank()) BuildPub.chatKey = currentChatKey
        BuildPub.adopt(ctx, project, null)
        BuildView.title = name
        BuildView.url = url
        BuildView.tab = "chat"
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
    if (preview) return listOf(JSONObject().put("name", "NAJE").put("slug", "naje").put("id", "demo"))
    return runCatching {
        val j = JSONObject(Backend.get("/v1/build/projects"))
        val arr = j.optJSONArray("data") ?: j.optJSONArray("projects") ?: j.optJSONArray("items") ?: JSONArray()
        (0 until arr.length()).map { arr.getJSONObject(it) }
    }.getOrDefault(emptyList())
}
