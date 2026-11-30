package com.qelva.naje

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private fun L(ar: String, en: String) = if (Lang.en) en else ar

private fun getSampleStats(): JSONObject = JSONObject().apply {
    put("enabled", true)
    put("total", 15840)
    val daily = JSONArray()
    for (i in 1..30) {
        val v = 150 + ((i * 37) % 450) + if (i % 5 == 0) 250 else 50
        daily.put(JSONObject().apply {
            put("day", "2024-09-${i.toString().padStart(2, '0')}")
            put("views", v)
        })
    }
    put("daily", daily)
    val tops = JSONArray()
    tops.put(JSONObject().apply { put("page", "/"); put("views", 6200) })
    tops.put(JSONObject().apply { put("page", "/menu"); put("views", 2850) })
    tops.put(JSONObject().apply { put("page", "/about"); put("views", 1620) })
    tops.put(JSONObject().apply { put("page", "/services"); put("views", 980) })
    tops.put(JSONObject().apply { put("page", "/contact"); put("views", 710) })
    put("top_pages", tops)
}

@Composable internal fun BsStats(pid: String, preview: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var days by remember { mutableIntStateOf(30) }
    val load = bsLoad(
        if (preview) null else "build/projects/$pid/stats?days=$days",
        preview,
        if (preview) getSampleStats() else null,
        days
    )
    val data = load.data
    val loading = load.loading
    val error = load.error
    val reload = load.reload

    BsCard(title = L("الإحصاءات", "Analytics"), desc = L("مشاهدات الصفحات للموقع المنشور", "Page views for the published site")) {
        val enabled = data?.optBoolean("enabled", true) ?: true
        BsSwitchRow(
            title = L("تفعيل عدّاد المشاهدات", "Enable view counter"),
            desc = L("إحصاءات من الخادم بدون كوكيز أو متتبعات", "Server-side stats, no cookies or trackers"),
            checked = enabled,
            onChange = { newEnabled ->
                if (!preview) {
                    scope.launch {
                        runCatching {
                            val body = JSONObject().apply { put("analytics", newEnabled) }
                            Backend.v1("/build/projects/$pid/config", body)
                            bsToast(ctx, L("تم التحديث", "Updated"))
                            reload()
                        }.onFailure { e ->
                            bsToast(ctx, e.message ?: L("خطأ", "Error"))
                        }
                    }
                }
            }
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7, 30, 90).forEach { d ->
                val sel = days == d
                Box(
                    Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (sel) W.ink else W.surface)
                        .border(1.dp, if (sel) W.ink else W.line, RoundedCornerShape(8.dp))
                        .clickable { days = d }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$d ${L("يوم", "days")}", color = if (sel) W.inverse else W.ink, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        if (loading) {
            BsLoading()
        } else if (error != null) {
            BsError(error, onRetry = reload)
        } else {
            val total = data?.optInt("total", 0) ?: 0
            val dailyArr = data?.optJSONArray("daily")
            val topArr = data?.optJSONArray("top_pages")

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(L("إجمالي المشاهدات (آخر $days يوم)", "Total views (last $days days)"), color = W.muted, fontSize = 12.sp)
                Text(total.toString(), color = W.ink, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
            }

            if (dailyArr != null && dailyArr.length() > 0) {
                val dailyList = (0 until dailyArr.length()).mapNotNull { i ->
                    val obj = dailyArr.optJSONObject(i)
                    obj?.let {
                        val day = it.optString("day")
                        if (day.isNotBlank()) day to it.optInt("views", 0) else null
                    }
                }
                if (dailyList.isNotEmpty()) {
                    val barInk = W.ink
                    Canvas(Modifier.fillMaxWidth().height(100.dp).padding(vertical = 8.dp)) {
                        val maxViews = dailyList.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
                        val barCount = dailyList.size
                        val barWidth = size.width / (barCount * 1.6f)
                        val gap = barWidth * 0.6f
                        var currentX = gap / 2
                        dailyList.forEach { (_, views) ->
                            val barH = (views.toFloat() / maxViews) * size.height * 0.9f
                            drawRect(
                                color = barInk,
                                topLeft = Offset(currentX, size.height - barH),
                                size = Size(barWidth, barH)
                            )
                            currentX += barWidth + gap
                        }
                    }
                }
            }

            if (topArr != null && topArr.length() > 0) {
                Text(L("الصفحات الأكثر مشاهدة", "Top pages"), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                val maxTop = (0 until topArr.length()).maxOfOrNull { j ->
                    topArr.optJSONObject(j)?.optInt("views", 0) ?: 0
                }?.coerceAtLeast(1) ?: 1
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0 until minOf(topArr.length(), 5)) {
                        val obj = topArr.optJSONObject(i) ?: continue
                        val page = obj.optString("page", "/")
                        val views = obj.optInt("views", 0)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(page, color = W.ink, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Box(Modifier.weight(1.5f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(W.line)) {
                                val ratio = (views.toFloat() / maxTop).coerceIn(0f, 1f)
                                if (ratio > 0f) {
                                    Box(Modifier.fillMaxHeight().fillMaxWidth(ratio).clip(RoundedCornerShape(3.dp)).background(W.ink))
                                }
                            }
                            Text(views.toString(), color = W.muted, fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                L("ملاحظة: إحصاءات من جانب الخادم للموقع المنشور. لا متتبعات أو كوكيز. يُستبعد الروبوتات.",
                  "Note: Server-side page views of the published site. No trackers or cookies. Bots excluded."),
                color = W.muted, fontSize = 10.sp, lineHeight = 14.sp
            )
            if (total == 0) {
                Text(L("لا إحصاءات بعد — انشر الموقع أولاً.", "No stats yet — publish the site first."), color = W.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}