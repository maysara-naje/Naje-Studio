package com.qelva.naje

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private fun L(ar: String, en: String) = if (Lang.en) en else ar

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> "${bytes / (1024 * 1024)} MB"
}

@Composable internal fun BsOverview(pid: String, preview: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sample = JSONObject().apply {
        put("name", "مطعم الياسمين")
        put("status", "ready")
        put("current_version", 4)
        put("versions", 4)
        put("stack", "nextjs")
        put("files", JSONArray().apply {
            put(JSONObject().put("path", "app/page.tsx").put("bytes", 12480))
            put(JSONObject().put("path", "app/layout.tsx").put("bytes", 3200))
            put(JSONObject().put("path", "public/logo.png").put("bytes", 45600))
        })
        put("published", JSONObject().put("slug", "yasmin-restaurant").put("url", "https://yasmin-restaurant.qelva.site"))
    }
    val load = bsLoad("build/projects/$pid", preview, sample)
    val data = load.data
    var name by remember { mutableStateOf("") }
    LaunchedEffect(data) { data?.optString("name")?.takeIf { it.isNotBlank() }?.let { name = it } }

    if (load.loading && data == null) {
        BsLoading()
    } else if (load.error != null && data == null) {
        BsError(load.error) { load.reload() }
    } else if (data != null) {
        BsCard(title = L("نظرة عامة", "Overview")) {
            BsField(label = L("اسم المشروع", "Project name"), value = name, onChange = { name = it })
            if (name != data.optString("name") && name.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                BsBtn(L("حفظ", "Save"), {
                    scope.launch {
                        runCatching {
                            Backend.send("/v1/build/projects/$pid", JSONObject().put("name", name), "PATCH")
                            BuildView.title = name
                            BuildPub.name = name
                        }.onSuccess {
                            bsToast(ctx, L("تم الحفظ", "Saved"))
                            load.reload()
                        }.onFailure { e -> bsToast(ctx, e.message ?: L("خطأ", "Error")) }
                    }
                }, primary = true)
            }
            Spacer(Modifier.height(12.dp))
            val stack = data.optString("stack", "nextjs")
            val stackLabel = if (stack == "nextjs") L("Next.js App Router · TypeScript · تصدير ثابت", "Next.js App Router · TypeScript · Static export") else stack
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(L("التقنية", "Stack"), color = W.muted, fontSize = 12.sp)
                Text(stackLabel, color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            val filesArr = data.optJSONArray("files") ?: JSONArray()
            val count = filesArr.length()
            val total = (0 until count).sumOf { filesArr.getJSONObject(it).optLong("bytes", 0) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(L("الملفات", "Files"), color = W.muted, fontSize = 12.sp)
                Text("$count ${L("ملف", "files")} · \u202A${formatBytes(total)}\u202C", color = W.ink, fontSize = 13.sp)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(L("النسخ", "Versions"), color = W.muted, fontSize = 12.sp)
                Text(data.optInt("versions", 1).toString(), color = W.ink, fontSize = 13.sp)
            }
        }
        BsCard {
            val pub = data.optJSONObject("published")
            if (pub != null) {
                val u = pub.optString("url").ifBlank { pub.optString("open_url") }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(L("منشور", "Published"), color = W.muted, fontSize = 12.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(u, Modifier.weight(1f), color = W.ink, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = {
                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("url", u))
                        bsToast(ctx, L("تم النسخ", "Copied"))
                    }) { Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp), tint = W.muted) }
                }
            } else {
                Text(L("غير منشور", "Not published"), color = W.muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(8.dp))
            BsBtn(L("تنزيل المشروع (ZIP)", "Download project (ZIP)"), {
                scope.launch {
                    runCatching { downloadZip(ctx, name.ifBlank { "project" }) }
                        .onFailure { e -> bsToast(ctx, e.message ?: L("فشل التنزيل", "Download failed")) }
                }
            })
        }
        if (UserFlags.motion || preview) {
            BsMotionAdCard(pid = pid, siteName = name.ifBlank { data.optString("name") }, currentVersion = data.optInt("current_version", 1), preview = preview)
        }
    }
}

/** Naje Motion: create a bespoke ad video directly from this built site's code, preview & real screenshots (admin-only). */
@Composable private fun BsMotionAdCard(pid: String, siteName: String, currentVersion: Int, preview: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var aspect by remember { mutableStateOf("16:9") }
    var voiceover by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<JSONObject?>(null) }

    LaunchedEffect(job?.optString("id"), job?.optString("status")) {
        val id = job?.optString("id")?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val st = job?.optString("status") ?: return@LaunchedEffect
        if (st != "running" || preview) return@LaunchedEffect
        while (true) {
            delay(2800)
            val next = runCatching { Backend.v1Get("/brand/motion/jobs/$id") }.getOrNull() ?: continue
            job = next
            if (next.optString("status") != "running") break
        }
    }

    BsCard(
        title = L("إعلان فيديو لموقعك (ناجي موشن)", "Create site ad video (Naje Motion)"),
        desc = L("يقرأ كود الموقع ويصوّر لقطات حقيقية ويخرج إعلاناً متكاملاً بالموسيقى والتعليق الصوتي البشري.", "Reads your site code, captures real desktop & mobile screenshots, and directs a full ad video with human voiceover.")
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("16:9" to L("أفقي 16:9", "16:9 Wide"), "9:16" to L("عمودي 9:16", "9:16 Reels")).forEach { (id, lbl) ->
                BsBtn(lbl, { aspect = id }, primary = aspect == id, modifier = Modifier.weight(1f))
            }
        }
        BsSwitchRow(
            title = L("تعليق صوتي بشري", "Human voiceover"),
            desc = L("صوت طبيعي قريب من الميكروفون باللهجة المناسبة", "Warm natural narration matched to the site language"),
            checked = voiceover,
            onChange = { voiceover = it }
        )
        BsField(
            label = L("توجيه إضافي (اختياري)", "Extra direction (optional)"),
            value = note,
            onChange = { note = it },
            hint = L("مثال: ركّز على سرعة الطلب والعرض الافتتاحي", "e.g. Highlight quick booking and the launch offer")
        )
        val running = job?.optString("status") == "running"
        BsBtn(
            text = L("أنشئ إعلان", "Create ad"),
            onClick = {
                if (preview) {
                    bsToast(ctx, L("معاينة: أنشئ إعلان", "Preview: Create ad"))
                    return@BsBtn
                }
                scope.launch {
                    busy = true
                    runCatching {
                        val body = JSONObject().apply {
                            put("project_id", pid)
                            put("version", currentVersion)
                            put("title", siteName)
                            put("aspect", aspect)
                            put("duration_sec", 18)
                            put("include_voiceover", voiceover)
                            if (note.isNotBlank()) put("note", note.trim())
                        }
                        Backend.v1("/brand/motion/from-build", body)
                    }.onSuccess { created ->
                        job = created
                        bsToast(ctx, L("بدأ إخراج إعلان الموقع", "Started creating site ad"))
                    }.onFailure { e ->
                        bsToast(ctx, e.message ?: L("تعذّر بدء الإعلان", "Failed to start ad"))
                    }
                    busy = false
                }
            },
            primary = true,
            busy = busy || running,
            enabled = !busy && !running,
            modifier = Modifier.fillMaxWidth()
        )
        job?.let { j ->
            val st = j.optString("status")
            val prog = j.optInt("progress", 0)
            val err = j.optString("error").takeIf { it.isNotBlank() }
            val videoUrl = j.optString("video_url").takeIf { it.isNotBlank() }
            val events = j.optJSONArray("events")
            val lastEvent = if (events != null && events.length() > 0) events.optJSONObject(events.length() - 1)?.optString("text") else null
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(W.zinc50).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(j.optJSONObject("plan")?.optString("title")?.takeIf { it.isNotBlank() } ?: L("إعلان الموقع", "Site ad"), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(if (st == "running") "$prog%" else if (st == "done") L("جاهز ✓", "Ready ✓") else st, color = W.muted, fontSize = 11.sp)
                }
                if (!lastEvent.isNullOrBlank()) Text(lastEvent, color = W.muted, fontSize = 11.sp)
                if (err != null) Text(err, color = W.rose, fontSize = 11.sp)
                if (videoUrl != null) {
                    BsBtn(L("فتح وتنزيل الإعلان (MP4)", "Open & download ad (MP4)"), {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(videoUrl))) }
                    }, primary = true, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable internal fun BsPublish(pid: String, preview: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sample = JSONObject().apply {
        put("published", JSONObject().put("slug", "yasmin-restaurant").put("url", "https://yasmin-restaurant.qelva.site"))
    }
    val load = bsLoad("build/projects/$pid", preview, sample)
    val data = load.data
    val pub = data?.optJSONObject("published")
    val currentUrl = pub?.optString("url")?.takeIf { it.isNotBlank() } ?: pub?.optString("open_url") ?: if (preview) "https://yasmin-restaurant.qelva.site" else null

    BsCard(title = L("النشر والنطاق", "Publish & Domain")) {
        if (currentUrl != null) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(W.zinc50).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(currentUrl, Modifier.weight(1f), color = W.ink, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BsBtn(L("نسخ", "Copy"), {
                    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("url", currentUrl))
                    bsToast(ctx, L("تم النسخ", "Copied"))
                }, modifier = Modifier.heightIn(min = 32.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
        val items = listOf(
            Triple(Icons.Outlined.Public, L("نشر الموقع على qelva.site", "Publish site on qelva.site"), "publish") to L("انشر موقعك مجاناً على نطاق qelva.site", "Publish to the free qelva.site subdomain"),
            Triple(Icons.Outlined.Link, L("النطاق المخصص", "Custom domain"), "domain") to L("ربط نطاقك الخاص", "Connect your own domain"),
            Triple(Icons.Outlined.Visibility, L("الوصول والخصوصية", "Access & privacy"), "access") to L("تحكم بمن يرى الموقع", "Control who can view the site"),
            Triple(Icons.Outlined.Key, L("المتغيرات والأسرار", "Variables & secrets"), "secrets") to L("إعداد مفاتيح API وأسرار", "Configure API keys and secrets"),
            Triple(Icons.Outlined.Code, L("GitHub: دفع النسخة", "GitHub: push version"), "github") to L("ادفع التحديثات إلى GitHub", "Push updates to GitHub"),
            Triple(Icons.Outlined.Upload, L("استيراد مستودع GitHub", "Import GitHub repository"), "gh-import") to L("استورد مشروعاً من GitHub", "Import a project from GitHub")
        )
        items.forEach { (iconTitle, desc) ->
            val (icon, title, action) = iconTitle
            Row(Modifier.fillMaxWidth().clickable { BuildPub.sheet = action }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(20.dp), tint = W.ink)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(desc, color = W.muted, fontSize = 12.sp)
                }
                Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = W.muted)
            }
        }
    }
}