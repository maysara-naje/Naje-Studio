package com.qelva.naje

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Settings inside Naje Build (the gear tab). Same product as the website's NajeBuildSettings: project info, design system,
 * publish/domain/access (existing sheets), SEO, versions, analytics, AI default + project rules. The balance is never shown here.
 * Each section lives in its own file (BuildSettings*.kt) and is `@Composable internal fun Bs<Name>(pid: String?, preview: Boolean)`.
 */
private fun L(ar: String, en: String) = if (Lang.en) en else ar

internal fun bsToast(ctx: android.content.Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
internal fun bsColor(hex: String): Color? = runCatching { Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex")) }.getOrNull()

/** Loads a GET once per (key) and exposes result/loading/error; `reload()` re-fetches. In preview it returns [sample] with no network. */
internal class BsLoad(val data: JSONObject?, val loading: Boolean, val error: String?, val reload: () -> Unit)
@Composable internal fun bsLoad(path: String?, preview: Boolean, sample: JSONObject?, vararg keys: Any?): BsLoad {
    var data by remember(path, *keys) { mutableStateOf<JSONObject?>(if (preview) sample else null) }
    var loading by remember(path, *keys) { mutableStateOf(!preview && path != null) }
    var error by remember(path, *keys) { mutableStateOf<String?>(null) }
    var tick by remember(path, *keys) { mutableIntStateOf(0) }
    LaunchedEffect(path, tick, *keys) {
        if (preview || path == null) return@LaunchedEffect
        loading = true; error = null
        runCatching { Backend.v1Get(if (path.startsWith("/")) path else "/$path") }.onSuccess { data = it }.onFailure { error = it.message ?: "error" }
        loading = false
    }
    return BsLoad(data, loading, error) { tick++ }
}

@Composable internal fun BsCard(title: String? = null, desc: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(W.surface).border(1.dp, W.line, RoundedCornerShape(18.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (title != null) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (desc != null) Text(desc, color = W.muted, fontSize = 12.sp, lineHeight = 18.sp)
        }
        content()
    }
}

@Composable internal fun BsBtn(text: String, onClick: () -> Unit, primary: Boolean = false, busy: Boolean = false, enabled: Boolean = true, danger: Boolean = false, modifier: Modifier = Modifier) {
    val bg = if (primary) W.ink else W.zinc100
    val fg = if (primary) W.inverse else if (danger) W.rose else W.ink
    Box(modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(bg).border(1.dp, if (primary) W.ink else W.line, RoundedCornerShape(12.dp))
        .clickable(enabled = enabled && !busy, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        if (busy) CircularProgressIndicator(Modifier.size(16.dp), color = fg, strokeWidth = 2.dp)
        else Text(text, color = if (enabled) fg else W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable internal fun BsField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, counter: String? = null, mono: Boolean = false, singleLine: Boolean = true, minLines: Int = 1, enabled: Boolean = true, hint: String? = null) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            if (counter != null) Text(counter, color = W.muted, fontSize = 11.sp)
        }
        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides if (mono) androidx.compose.ui.unit.LayoutDirection.Ltr else androidx.compose.ui.platform.LocalLayoutDirection.current) {
        BasicTextField(value, onChange, Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(W.zinc50).border(1.dp, W.line, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 11.dp),
            enabled = enabled, singleLine = singleLine, minLines = minLines, cursorBrush = SolidColor(W.ink),
            textStyle = TextStyle(color = W.ink, fontSize = 13.sp, fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default))
        }
        if (hint != null) Text(hint, color = W.muted, fontSize = 11.sp, lineHeight = 16.sp)
    }
}

@Composable internal fun BsSwitchRow(title: String, desc: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) { Text(title, color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold); if (desc != null) Text(desc, color = W.muted, fontSize = 11.sp, lineHeight = 16.sp) }
        Switch(checked, onChange)
    }
}

@Composable internal fun BsBadge(text: String, tone: Color = W.muted) {
    Text(text, color = tone, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(50)).background(tone.copy(alpha = .12f)).padding(horizontal = 8.dp, vertical = 3.dp))
}

@Composable internal fun BsError(msg: String, onRetry: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(W.rose.copy(alpha = .1f)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(msg, Modifier.weight(1f), color = W.rose, fontSize = 12.sp)
        if (onRetry != null) Text(L("إعادة", "Retry"), color = W.rose, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onRetry).padding(6.dp))
    }
}

@Composable internal fun BsLoading() { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(22.dp), color = W.ink, strokeWidth = 2.dp) } }

private val SECTIONS = listOf("overview" to ("نظرة عامة" to "Overview"), "design" to ("التصميم" to "Design"), "publish" to ("النشر والنطاق" to "Publish"), "seo" to ("SEO ومشاركة" to "SEO"),
    "versions" to ("النسخ والرجوع" to "Versions"), "analytics" to ("الإحصاءات" to "Analytics"), "ai" to ("الذكاء وقواعد المشروع" to "AI & rules"), "api" to ("Naje API" to "Naje API"))

@Composable fun NajeBuildSettingsUi(modifier: Modifier = Modifier, preview: Boolean = false, onPreview: () -> Unit = {}, onCode: () -> Unit = {}, onBack: () -> Unit = onPreview, startSection: String = "overview") {
    val ctx = LocalContext.current
    var section by remember { mutableStateOf(startSection) }
    val pid: String? = if (preview) "bp_preview" else BuildPub.projectId(ctx)
    val name = BuildPub.project?.optString("name")?.takeIf { it.isNotBlank() } ?: BuildView.title?.takeIf { it !in listOf("دردشة جديدة", "بناء المواقع والتطبيقات", "واجهات وتصاميم") } ?: if (preview) "مطعم الياسمين" else L("مشروع جديد", "New project")
    Column(modifier.fillMaxSize().background(if (IsDark) Color(0xFF0C0D12) else Color(0xFFF8FAFC))) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(W.ink), contentAlignment = Alignment.Center) { Icon(LuSettings, null, Modifier.size(20.dp), tint = W.inverse) }
            Column(Modifier.weight(1f)) {
                Text(L("إعدادات المشروع", "Project settings"), color = W.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                Text(name, color = W.muted, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            BsBtn(L("المعاينة", "Preview"), onPreview)
            BsBtn(L("الكود", "Code"), onCode)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SECTIONS.forEach { (id, lbl) ->
                val on = section == id
                Text(L(lbl.first, lbl.second), color = if (on) W.inverse else W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp)).background(if (on) W.ink else W.surface).border(1.dp, if (on) W.ink else W.line, RoundedCornerShape(12.dp))
                        .clickable { section = id }.padding(horizontal = 14.dp, vertical = 11.dp))
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (pid == null && section != "api") {
                BsCard { Text(L("ابنِ موقعك أول وبعدها بتظهر كل الإعدادات هون", "Build your site first and every setting shows up here"), color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(L("التصميم والنشر والنطاق وSEO والنسخ والإحصاءات مرتبطة بمشروعك الحقيقي.", "Design, publishing, SEO, versions and analytics are tied to your real project."), color = W.muted, fontSize = 12.sp)
                    BsBtn(L("ارجع للمحادثة", "Back to chat"), onBack, primary = true) }
            } else when (section) {
                "overview" -> BsOverview(pid!!, preview)
                "design" -> BsDesign(pid!!, preview)
                "publish" -> BsPublish(pid!!, preview)
                "seo" -> BsSeo(pid!!, preview)
                "versions" -> BsVersions(pid!!, preview)
                "analytics" -> BsStats(pid!!, preview)
                "ai" -> BsAi(pid!!, preview)
                "api" -> BsApi(preview)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
