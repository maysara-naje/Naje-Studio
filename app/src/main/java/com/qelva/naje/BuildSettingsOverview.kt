package com.qelva.naje

import android.content.ClipData
import android.content.ClipboardManager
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