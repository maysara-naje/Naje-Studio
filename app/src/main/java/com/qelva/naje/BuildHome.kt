package com.qelva.naje

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Quiet Ask / Imagine / Build strip — NAJE names only. */
@Composable fun AskImagineBuildTabs(active: String, onAsk: () -> Unit, onImagine: () -> Unit, onBuild: () -> Unit) {
    // Removed: اسأل / تخيل / بناء strip — mode via drawer chips + studios only.
}

private data class BuildTpl(val id: String, val ar: String, val en: String, val icon: ImageVector)

private val BUILD_TEMPLATES get() = listOf(
    BuildTpl("bio", "صفحة البايو", "Bio page", Icons.Outlined.Language),
    BuildTpl("products", "عارض المنتجات", "Product viewer", Icons.Outlined.ViewInAr),
    BuildTpl("vectors", "حقل المتجهات", "Vector field", Icons.Outlined.Add),
    BuildTpl("meme", "مولد ميمز", "Meme generator", Icons.Outlined.Mood),
    BuildTpl("runner", "لعبة ركض لا نهائي", "Endless runner", Icons.Outlined.SportsEsports),
    BuildTpl("qr", "مولد QR", "QR generator", Icons.Outlined.QrCode),
)

/** Empty Build home: calm hammer + your apps + template chips. */
@Composable fun BuildEmptyHome(modifier: Modifier, apps: List<JSONObject>, onPickTemplate: (String) -> Unit, onOpenApp: (JSONObject) -> Unit, onRefreshTemplates: () -> Unit) {
    var tplSeed by remember { mutableStateOf(0) }
    val tpl = remember(tplSeed) { BUILD_TEMPLATES.shuffled().take(2) }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(48.dp))
        Box(Modifier.size(72.dp).clip(CircleShape).background(Field), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Handyman, null, Modifier.size(32.dp), tint = Muted)
        }
        Spacer(Modifier.height(14.dp))
        Text(if (Lang.en) "What should we build?" else "شو بدنا نبني؟", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(36.dp))
        // Your apps
        Column(Modifier.fillMaxWidth()) {
            Text(if (Lang.en) "Your apps" else "تطبيقاتك", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            if (apps.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(88.dp).clip(RoundedCornerShape(18.dp)).background(Field).border(0.75.dp, Line.copy(alpha = .5f), RoundedCornerShape(18.dp)).padding(16.dp), contentAlignment = Alignment.CenterStart) {
                    Text(if (Lang.en) "Nothing published yet — describe an app below." else "ما في شي منشور بعد — وصف تطبيق تحت.", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            } else {
                Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    apps.take(2).forEach { app -> BuildAppCard(Modifier.weight(1f), app) { onOpenApp(app) } }
                    if (apps.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Column(Modifier.fillMaxWidth()) {
            Text(if (Lang.en) "Create from a template" else "إنشاء من قالب", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).border(1.dp, Line.copy(alpha = .7f), CircleShape).clickable {
                    tplSeed++; onRefreshTemplates()
                }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Refresh, if (Lang.en) "Refresh" else "تحديث", Modifier.size(18.dp), tint = Muted)
                }
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tpl.forEach { t ->
                        Row(Modifier.clip(RoundedCornerShape(22.dp)).background(Field).clickable { onPickTemplate(if (Lang.en) t.en else t.ar) }.heightIn(min = 44.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(t.icon, null, Modifier.size(16.dp), tint = Muted); Spacer(Modifier.width(8.dp))
                            Text(if (Lang.en) t.en else t.ar, color = Ink, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable private fun BuildAppCard(mod: Modifier, app: JSONObject, onOpen: () -> Unit) {
    val title = app.optString("name").ifBlank { app.optString("slug").ifBlank { "NAJE" } }
    Box(mod.fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(Ink).clickable(onClick = onOpen)) {
        Column(Modifier.padding(12.dp)) {
            Text("NAJE", color = Paper, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(if (Lang.en) "App" else "تطبيق", color = Paper.copy(alpha = .7f), fontSize = 10.sp, maxLines = 1)
            Spacer(Modifier.weight(1f))
            Text(title.take(18), color = Paper, fontSize = 12.sp, maxLines = 1)
        }
    }
}

/** Load user's build projects from /v1/build/projects (graceful empty). */
suspend fun loadBuildProjects(preview: Boolean): List<JSONObject> {
    if (preview) return listOf(JSONObject().put("name", "NAJE").put("slug", "naje").put("id", "demo"))
    return runCatching {
        val j = JSONObject(Backend.get("/v1/build/projects"))
        val arr = j.optJSONArray("projects") ?: j.optJSONArray("items") ?: JSONArray()
        (0 until arr.length()).map { arr.getJSONObject(it) }
    }.getOrDefault(emptyList())
}
