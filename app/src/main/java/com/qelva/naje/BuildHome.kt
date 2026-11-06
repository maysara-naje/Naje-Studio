package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/** Website UiChatPanel empty state: hammer in a circle + «ابني التطبيق» + short subtitle. Templates live above the composer. */
@Composable fun BuildEmptyHome(modifier: Modifier) {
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
        Text(if (Lang.en) "Describe what to build, or pick a live template below — Naje ships working code right away."
            else "صف ما تريد بناؤه أو اختر قالباً تفاعلياً أدناه وسيقوم ناجي بتنفيذه فوراً مع كود حي",
            color = W.muted, fontSize = 12.sp, lineHeight = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 340.dp))
        Spacer(Modifier.height(40.dp))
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
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            visible.forEach { t ->
                Row(Modifier.clip(RoundedCornerShape(16.dp)).background(if (IsDark) Color(0xE6131620) else Color(0xE6FFFFFF))
                    .border(1.dp, if (IsDark) Color(0xFF27272A) else Color(0xE6E4E4E7), RoundedCornerShape(16.dp))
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
        val arr = j.optJSONArray("projects") ?: j.optJSONArray("items") ?: JSONArray()
        (0 until arr.length()).map { arr.getJSONObject(it) }
    }.getOrDefault(emptyList())
}
