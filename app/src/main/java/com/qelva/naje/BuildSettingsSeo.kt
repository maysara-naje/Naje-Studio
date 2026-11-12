package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import androidx.compose.ui.platform.LocalContext

private fun L(ar: String, en: String) = if (Lang.en) en else ar

@Composable internal fun BsSeo(pid: String, preview: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val sample = JSONObject().apply {
        put("seo", JSONObject().apply {
            put("title", if (Lang.en) "Jasmine Restaurant | Best Arabic Food" else "مطعم الياسمين | أفضل المأكولات العربية")
            put("description", if (Lang.en) "Enjoy the finest Arabic dishes in a warm and comfortable atmosphere. Table reservations, menu, and delivery service." else "استمتع بأشهى الأطباق العربية في جو دافئ ومريح. حجز الطاولات، قائمة الطعام، وخدمة التوصيل.")
            put("siteName", if (Lang.en) "Jasmine Restaurant" else "مطعم الياسمين")
            put("ogImage", "https://picsum.photos/id/1015/1200/630")
            put("themeColor", "#0F766E")
            put("noindex", false)
        })
    }

    val load = bsLoad("build/projects/$pid/config", preview, sample)

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var siteName by remember { mutableStateOf("") }
    var ogImage by remember { mutableStateOf("") }
    var themeColor by remember { mutableStateOf("#0F766E") }
    var noindex by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(load.data) {
        load.data?.optJSONObject("seo")?.let { s ->
            title = s.optString("title", "")
            description = s.optString("description", "")
            siteName = s.optString("siteName", "")
            ogImage = s.optString("ogImage", "")
            themeColor = s.optString("themeColor", "#0F766E")
            noindex = s.optBoolean("noindex", false)
        }
    }

    if (load.loading && load.data == null) {
        BsLoading()
    }
    if (load.error != null) {
        BsError(load.error) { load.reload() }
    }

    BsCard(
        title = L("إعدادات SEO", "SEO Settings"),
        desc = L("حسّن ظهور موقعك في جوجل ووسائل التواصل", "Optimize appearance in Google and social media")
    ) {
        BsField(
            label = L("عنوان الصفحة", "Page title"),
            value = title,
            onChange = { if (it.length <= 70) title = it },
            counter = "${title.length}/70"
        )
        BsField(
            label = L("الوصف", "Description"),
            value = description,
            onChange = { if (it.length <= 200) description = it },
            counter = "${description.length}/200",
            singleLine = false,
            minLines = 3
        )
        BsField(
            label = L("اسم الموقع", "Site name"),
            value = siteName,
            onChange = { siteName = it }
        )
        BsField(
            label = L("رابط صورة OG", "OG image URL"),
            value = ogImage,
            onChange = { ogImage = it },
            hint = L("رابط https:// كامل للصورة (1200x630 موصى به)", "Full https:// URL for the image (1200x630 recommended)")
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BsField(
                label = L("لون الثيم", "Theme color"),
                value = themeColor,
                onChange = { themeColor = it },
                modifier = Modifier.weight(1f),
                mono = true
            )
            bsColor(themeColor)?.let { c ->
                Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(c).border(1.dp, W.line, RoundedCornerShape(8.dp)))
            }
        }
        BsSwitchRow(
            title = L("منع الفهرسة (noindex)", "No index (noindex)"),
            desc = L("منع محركات البحث من عرض الصفحة في النتائج", "Prevent search engines from showing this page"),
            checked = noindex,
            onChange = { noindex = it }
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            BsBtn(
                text = L("حفظ", "Save"),
                onClick = {
                    scope.launch {
                        saving = true
                        saveError = null
                        runCatching {
                            val seoObj = JSONObject().apply {
                                put("title", title)
                                put("description", description)
                                put("siteName", siteName)
                                put("ogImage", ogImage)
                                put("themeColor", themeColor)
                                put("noindex", noindex)
                            }
                            val payload = JSONObject().apply { put("seo", seoObj) }
                            Backend.v1("/build/projects/$pid/config", payload)
                        }.onSuccess {
                            bsToast(ctx, L("تم حفظ إعدادات SEO", "SEO settings saved"))
                            load.reload()
                        }.onFailure { e ->
                            saveError = e.message ?: L("حدث خطأ", "An error occurred")
                        }
                        saving = false
                    }
                },
                primary = true,
                busy = saving
            )
        }
        if (saveError != null) {
            Spacer(Modifier.height(8.dp))
            BsError(saveError!!) { saveError = null }
        }
    }

    BsCard(
        title = L("معاينة نتيجة جوجل", "Google search preview"),
        desc = L("كيف تظهر في نتائج البحث", "How it appears in search results")
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF8F9FA))
                .border(1.dp, Color(0xFFDFE1E5), RoundedCornerShape(8.dp))
                .padding(12.dp)
        ) {
            Text(siteName.ifBlank { L("اسم الموقع", "Site name") }, color = Color(0xFF1A0DAB), fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(if (Lang.en) "https://example.com" else "https://example.com", color = Color(0xFF006621), fontSize = 12.sp)
            Text(title.ifBlank { L("عنوان الصفحة", "Page title") }, color = Color(0xFF1A0DAB), fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 2)
            Text(description.ifBlank { L("الوصف...", "Description...") }, color = Color(0xFF4D5156), fontSize = 13.sp, maxLines = 2, lineHeight = 18.sp)
        }
    }

    BsCard(
        title = L("معاينة بطاقة المشاركة", "Social share preview"),
        desc = L("كيف تظهر عند مشاركة الرابط", "How it looks when the link is shared")
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(W.surface)
                .border(1.dp, W.line, RoundedCornerShape(12.dp))
        ) {
            val previewColor = bsColor(themeColor) ?: W.zinc300
            Box(Modifier.fillMaxWidth().height(140.dp).background(previewColor), contentAlignment = Alignment.Center) {
                if (ogImage.isNotBlank()) {
                    Text(L("صورة OG", "OG Image"), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                } else {
                    Icon(LuGlobe, null, Modifier.size(32.dp), tint = Color.White.copy(alpha = 0.6f))
                }
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title.ifBlank { L("العنوان", "Title") }, color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                Text(description.ifBlank { L("الوصف", "Description") }, color = W.muted, fontSize = 12.sp, maxLines = 2, lineHeight = 16.sp)
                Text(siteName.ifBlank { L("اسم الموقع", "Site name") }, color = W.muted, fontSize = 11.sp)
            }
        }
    }
}