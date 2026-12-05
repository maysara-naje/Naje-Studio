package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private fun L(ar: String, en: String) = if (Lang.en) en else ar

/** Safe view of the server "tokens" array: drops nulls and non-object rows instead of throwing in composition. */
internal fun designTokensOf(data: JSONObject?): List<JSONObject> {
    val arr = data?.optJSONArray("tokens") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
}

/** Safe view of a server string array ("fonts", "routes", ...): keeps every real string, skips nulls/objects/arrays/numbers instead of throwing in composition. */
internal fun designStringsOf(data: JSONObject?, key: String): List<String> {
    val arr = data?.optJSONArray(key) ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val v = arr.opt(i)
            if (v is String) add(v)
        }
    }
}

@Composable internal fun BsDesign(pid: String, preview: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val sample = JSONObject().apply {
        put("tokens", JSONArray().apply {
            put(JSONObject().apply { put("name", "--bg"); put("value", "#f1f5f9"); put("kind", "color") })
            put(JSONObject().apply { put("name", "--surface"); put("value", "#ffffff"); put("kind", "color") })
            put(JSONObject().apply { put("name", "--ink"); put("value", "#0f172a"); put("kind", "color") })
            put(JSONObject().apply { put("name", "--muted"); put("value", "#64748b"); put("kind", "color") })
            put(JSONObject().apply { put("name", "--accent"); put("value", "#2563eb"); put("kind", "color") })
            put(JSONObject().apply { put("name", "--font-body"); put("value", "Inter, system-ui, sans-serif"); put("kind", "font") })
            put(JSONObject().apply { put("name", "--radius"); put("value", "12px"); put("kind", "size") })
        })
        put("fonts", JSONArray().apply { put("Inter"); put("Cairo"); put("Noto Sans Arabic") })
        put("lang", "ar")
        put("dir", "rtl")
        put("routes", JSONArray().apply { put("/"); put("/menu"); put("/contact") })
    }

    val load = bsLoad("build/projects/$pid/design", preview, sample)
    val data = load.data

    val originalTokens = remember(data) { designTokensOf(data) }

    var tokenEdits by remember { mutableStateOf(mapOf<String, String>()) }

    LaunchedEffect(data) { tokenEdits = emptyMap() }

    fun getCurrentValue(name: String): String =
        tokenEdits[name] ?: originalTokens.find { it.optString("name") == name }?.optString("value")
            ?: originalTokens.find { it.optString("name").trimStart('-').let { n -> n == name || n.endsWith("-$name") || n.startsWith("$name-") } }?.let { tokenEdits[it.optString("name")] ?: it.optString("value") } ?: ""

    fun updateToken(name: String, value: String) {
        val original = originalTokens.find { it.optString("name") == name }?.optString("value") ?: ""
        tokenEdits = if (value == original || value.isEmpty()) tokenEdits - name else tokenEdits + (name to value)
    }

    val hasChanges = tokenEdits.isNotEmpty()

    val fonts = remember(data) { designStringsOf(data, "fonts") }
    val routes = remember(data) { designStringsOf(data, "routes") }

    if (load.loading) {
        BsLoading()
    } else if (load.error != null) {
        BsError(load.error!!) { load.reload() }
    } else if (data != null) {
        BsCard(title = L("نظام التصميم", "Design System")) {
            val bg = getCurrentValue("bg")
            val ink = getCurrentValue("ink")
            val muted = getCurrentValue("muted")
            val accent = getCurrentValue("accent")
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(bsColor(bg) ?: Color(0xFFF1F5F9)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(L("عنوان رئيسي", "Main Heading"), color = bsColor(ink) ?: W.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(L("هذا نص توضيحي يعكس ألوان التصميم.", "This is sample body text reflecting the design colors."), color = bsColor(muted) ?: W.muted, fontSize = 11.sp)
                Box(Modifier.clip(RoundedCornerShape(8.dp)).background(bsColor(accent) ?: Color(0xFF2563EB)).padding(horizontal = 12.dp, vertical = 5.dp)) {
                    Text(L("زر", "Button"), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        BsCard(title = L("رموز التصميم", "Design Tokens")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                originalTokens.forEach { orig ->
                    val name = orig.optString("name")
                    val value = getCurrentValue(name)
                    val isColor = orig.optString("kind") == "color" || value.startsWith("#")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isColor) {
                            Box(Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(bsColor(value) ?: W.zinc300).border(1.dp, W.line, RoundedCornerShape(6.dp)))
                        }
                        Text(name, color = W.ink, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        BasicTextField(
                            value = value,
                            onValueChange = { updateToken(name, it) },
                            modifier = Modifier.width(110.dp).heightIn(min = 30.dp).clip(RoundedCornerShape(6.dp)).background(W.zinc50).border(1.dp, W.line, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 4.dp),
                            textStyle = TextStyle(color = W.ink, fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                            singleLine = true
                        )
                    }
                }
            }
        }

        BsCard(title = L("الخطوط والمسارات", "Fonts & Routes")) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(L("الخطوط", "Fonts"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { fonts.forEach { BsBadge(it) } }
                Text(L("المسارات", "Routes"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { routes.forEach { BsBadge(it) } }
            }
        }

        if (hasChanges) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                BsBtn(L("طبّق كنسخة جديدة", "Apply as new version"), onClick = {
                    scope.launch {
                        val body = JSONObject().apply {
                            val t = JSONObject()
                            tokenEdits.forEach { (k, v) -> t.put(k, v) }
                            put("tokens", t)
                        }
                        runCatching { Backend.v1("/build/projects/$pid/design", body) }.onSuccess {
                            bsToast(ctx, L("تم تطبيق التصميم بنجاح", "Design applied successfully"))
                            tokenEdits = emptyMap()
                            load.reload()
                            BuildView.reset++
                        }.onFailure { e -> bsToast(ctx, e.message ?: L("حدث خطأ", "An error occurred")) }
                    }
                }, primary = true)
            }
        }
    }
}