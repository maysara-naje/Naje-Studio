package com.qelva.naje

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

private fun L(ar: String, en: String) = if (Lang.en) en else ar

private fun sampleVersions(): JSONObject {
    val arr = JSONArray()
    arr.put(JSONObject().apply {
        put("version", 3)
        put("message", "تحديث نظام التصميم وإضافة صفحات جديدة")
        put("kind", "build")
        put("score", 9)
        put("preview_url", "https://preview.example.com/v3")
        put("created_at", (System.currentTimeMillis() / 1000) - 3600)
    })
    arr.put(JSONObject().apply {
        put("version", 2)
        put("message", "تعديلات يدوية على التخطيط والألوان")
        put("kind", "manual")
        put("score", 7)
        put("preview_url", "https://preview.example.com/v2")
        put("created_at", (System.currentTimeMillis() / 1000) - 86400)
    })
    arr.put(JSONObject().apply {
        put("version", 1)
        put("message", "البناء الأولي للمشروع")
        put("kind", "build")
        put("score", 8)
        put("preview_url", "https://preview.example.com/v1")
        put("created_at", (System.currentTimeMillis() / 1000) - 3 * 86400)
    })
    return JSONObject().put("data", arr)
}

private fun relativeTime(unixSeconds: Long): String {
    if (unixSeconds <= 0) return ""
    val m = (System.currentTimeMillis() / 1000 - unixSeconds) / 60
    return when {
        m < 1 -> L("الآن", "now")
        m < 60 -> "$m ${L("دقيقة", "min")}"
        m < 1440 -> "${m / 60} ${L("ساعة", "h")}"
        else -> "${m / 1440} ${L("يوم", "d")}"
    }
}

@Composable
private fun VersionItem(
    item: JSONObject,
    isCurrent: Boolean,
    onPreviewClick: () -> Unit,
    onRollbackClick: () -> Unit
) {
    val ver = item.optInt("version", 0)
    val msg = item.optString("message", "")
    val kind = item.optString("kind", "")
    val score = item.optInt("score", 0)
    val t = relativeTime(item.optLong("created_at", 0L))
    val k = when (kind) {
        "build" -> L("بناء", "Build")
        "manual" -> L("تعديل يدوي", "Manual edit")
        "rollback" -> L("رجوع", "Rollback")
        else -> kind
    }
    val sc = when {
        score >= 8 -> Color(0xFF15803D)
        score >= 6 -> Color(0xFFB45309)
        else -> Color(0xFFDC2626)
    }
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(W.zinc50)
            .border(1.dp, W.line, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("v$ver", color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                if (isCurrent) BsBadge(L("الحالية", "Current"), tone = Color(0xFF15803D))
                BsBadge(k)
            }
            BsBadge("$score", tone = sc)
        }
        Text(msg, color = W.ink, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(t, color = W.muted, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BsBtn(L("معاينة", "Preview"), onClick = onPreviewClick, modifier = Modifier.heightIn(min = 32.dp))
                BsBtn(L("استرجاع", "Rollback"), onClick = onRollbackClick, danger = true, modifier = Modifier.heightIn(min = 32.dp))
            }
        }
    }
}

@Composable internal fun BsVersions(pid: String, preview: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sample = if (preview) sampleVersions() else null
    val load = bsLoad("build/projects/$pid/versions", preview, sample)
    var showConfirm by remember { mutableStateOf(false) }
    var selVer by remember { mutableStateOf(0) }

    BsCard(title = L("النسخ والرجوع", "Versions & Rollback")) {
        if (load.loading) {
            BsLoading()
        } else if (load.error != null) {
            BsError(load.error) { load.reload() }
        } else {
            val arr = load.data?.optJSONArray("data") ?: JSONArray()
            if (arr.length() == 0) {
                Text(L("لا توجد نسخ محفوظة بعد", "No versions saved yet"), color = W.muted, fontSize = 13.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (i in 0 until arr.length()) {
                        val it = arr.optJSONObject(i) ?: continue
                        VersionItem(
                            item = it,
                            isCurrent = i == 0,
                            onPreviewClick = {
                                val u = it.optString("preview_url")
                                if (u.isNotBlank()) ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(u)))
                            },
                            onRollbackClick = {
                                selVer = it.optInt("version")
                                showConfirm = true
                            }
                        )
                    }
                }
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text(L("تأكيد الاسترجاع", "Confirm Rollback"), fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = { Text(L("هل تريد الرجوع إلى v$selVer؟", "Rollback to v$selVer?"), fontSize = 14.sp) },
            confirmButton = {
                BsBtn(L("استرجاع", "Rollback"), onClick = {
                    showConfirm = false
                    scope.launch {
                        runCatching {
                            Backend.v1("/build/projects/$pid/rollback", JSONObject().put("version", selVer))
                        }.onSuccess {
                            bsToast(ctx, L("تم الاسترجاع", "Rolled back"))
                            load.reload()
                            BuildView.reset++
                        }.onFailure { e ->
                            bsToast(ctx, e.message ?: L("فشل", "Failed"))
                        }
                    }
                }, danger = true)
            },
            dismissButton = { BsBtn(L("إلغاء", "Cancel"), onClick = { showConfirm = false }) }
        )
    }
}