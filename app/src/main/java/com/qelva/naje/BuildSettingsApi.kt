package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Naje API dashboard inside Naje Build settings (the "Naje API" tab). Account-level: works without a project.
 * Create keys, list them, see which models each key used, and restrict a key to all models or a picked set
 * (server: POST/PATCH/DELETE /v1/keys, GET /v1/keys/:id/usage, GET /v1/models).
 */
private fun L(ar: String, en: String) = if (Lang.en) en else ar

private data class ApiModelOpt(val id: String, val label: String, val modality: String)

private fun fmtDate(sec: Long): String {
    if (sec <= 0) return "—"
    return runCatching { SimpleDateFormat("d MMM yyyy", if (Lang.en) Locale.ENGLISH else Locale("ar")).format(Date(sec * 1000)) }.getOrDefault("—")
}

private fun jsonArrayOfStrings(items: Collection<String>) = JSONArray().apply { items.forEach { put(it) } }

@Composable
private fun ApiModelPicker(
    models: List<ApiModelOpt>,
    selected: Set<String>?, // null = all models
    enabled: Boolean,
    onChange: (Set<String>?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val all = selected == null
    Box {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(W.zinc50)
                .border(1.dp, W.line, RoundedCornerShape(12.dp))
                .clickable(enabled = enabled) { open = true }.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                if (all) L("كل نماذج ناجي", "All Naje models")
                else L("${selected!!.size} من ${models.size} نماذج", "${selected!!.size} of ${models.size} models"),
                color = if (enabled) W.ink else W.muted, fontSize = 13.sp, modifier = Modifier.weight(1f)
            )
            Icon(LuChevronDown, null, Modifier.size(16.dp), tint = W.muted)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(LuCheck, null, Modifier.size(16.dp), tint = if (all) W.ink else W.muted.copy(alpha = .25f))
                        Text(L("كل النماذج", "All models"), fontSize = 13.sp)
                    }
                },
                onClick = { onChange(null); open = false }
            )
            models.forEach { m ->
                val on = all || selected!!.contains(m.id)
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(LuCheck, null, Modifier.size(16.dp), tint = if (!all && on) W.ink else W.muted.copy(alpha = .25f))
                            Column {
                                Text(m.label, fontSize = 13.sp)
                                Text(m.id, fontSize = 10.sp, color = W.muted, fontFamily = FontFamily.Monospace)
                            }
                        }
                    },
                    onClick = {
                        // Picking one model leaves "all" mode; tapping the last picked model returns to "all".
                        val cur = if (all) models.map { it.id }.toSet() else selected!!
                        val next = if (cur.contains(m.id)) cur - m.id else cur + m.id
                        onChange(if (next.isEmpty() || next.size == models.size) null else next)
                    }
                )
            }
        }
    }
}

@Composable
internal fun BsApi(preview: Boolean) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val sampleModels = remember {
        JSONObject().put("data", JSONArray().apply {
            put(JSONObject().put("id", "naje-lite").put("modality", "text").put("title", JSONObject().put("ar", "ناجي لايت").put("en", "NAJE Lite")))
            put(JSONObject().put("id", "naje-core").put("modality", "text").put("title", JSONObject().put("ar", "ناجي كور").put("en", "NAJE Core")))
            put(JSONObject().put("id", "naje-pro").put("modality", "text").put("title", JSONObject().put("ar", "ناجي برو").put("en", "NAJE Pro")))
            put(JSONObject().put("id", "naje-imagine").put("modality", "image").put("title", JSONObject().put("ar", "ناجي تخيّل").put("en", "NAJE Imagine")))
        })
    }
    val sampleKeys = remember {
        JSONObject().put("data", JSONArray().apply {
            put(JSONObject().put("id", "a1b2c3d4e5f60708").put("name", "مفتاح التجارب").put("prefix", "nk_live_Ab3x").put("last4", "9zYq")
                .put("mode", "live").put("models", JSONObject.NULL).put("created_at", 1764547200L).put("last_used_at", 1767225600L).put("revoked", false))
        })
    }

    val modelsLoad = bsLoad("/models", preview, sampleModels)
    val keysLoad = bsLoad("/keys", preview, sampleKeys)

    val models = remember(modelsLoad.data) {
        val arr = modelsLoad.data?.optJSONArray("data")
        (0 until (arr?.length() ?: 0)).mapNotNull { i ->
            val o = arr!!.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val t = o.optJSONObject("title")
            ApiModelOpt(id, t?.optString(if (Lang.en) "en" else "ar")?.takeIf { it.isNotBlank() } ?: id, o.optString("modality"))
        }
    }

    var newName by remember { mutableStateOf("") }
    var newMode by remember { mutableStateOf("live") }
    var newModels by remember { mutableStateOf<Set<String>?>(null) } // null = all
    var creating by remember { mutableStateOf(false) }
    var createdKey by remember { mutableStateOf<JSONObject?>(null) }
    var expandedId by remember { mutableStateOf<String?>(null) }

    fun createKey() {
        if (preview) {
            createdKey = JSONObject().put("key", "nk_live_PreviewKey1234567890abcd").put("name", newName.ifBlank { "مفتاحي" })
            return
        }
        scope.launch {
            creating = true
            runCatching {
                val body = JSONObject()
                    .put("name", newName.ifBlank { L("مفتاحي", "My key") })
                    .put("mode", newMode)
                    .put("models", newModels?.let { jsonArrayOfStrings(it) } ?: JSONObject.NULL)
                Backend.v1("/keys", body)
            }.onSuccess { res ->
                createdKey = res
                newName = ""; newModels = null
                keysLoad.reload()
            }.onFailure { e -> bsToast(ctx, e.message ?: L("فشل إنشاء المفتاح", "Could not create the key")) }
            creating = false
        }
    }

    BsCard(
        title = L("مفتاح جديد", "New key"),
        desc = L("المفتاح متوافق مع المكتبات القياسية: بدّل الرابط الأساسي بـ /v1 تبعنا وحط المفتاح.", "The key works with standard SDKs: change the base URL to our /v1 and set the key.")
    ) {
        BsField(label = L("اسم المفتاح", "Key name"), value = newName, onChange = { newName = it.take(60) })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("live" to L("حقيقي", "Live"), "test" to L("تجريبي", "Test")).forEach { (m, lbl) ->
                val on = newMode == m
                Text(lbl, color = if (on) W.inverse else W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) W.ink else W.surface)
                        .border(1.dp, if (on) W.ink else W.line, RoundedCornerShape(10.dp))
                        .clickable { newMode = m }.padding(horizontal = 14.dp, vertical = 9.dp))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(L("النماذج إلي بيقدر يستخدمها", "Models this key can use"), color = W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            ApiModelPicker(models, newModels, enabled = true) { newModels = it }
        }
        BsBtn(L("إنشاء المفتاح", "Create key"), onClick = { createKey() }, primary = true, busy = creating)
    }

    createdKey?.let { k ->
        val full = k.optString("key")
        BsCard(title = L("انسخ المفتاح هلأ", "Copy the key now"), desc = L("بينشاف مرة وحدة بس. ناجي ما بيخزن المفتاح، بس بصمته.", "It shows once only. Naje stores a fingerprint, not the key.")) {
            if (full.isNotBlank()) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(W.zinc50).border(1.dp, W.line, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(full, color = W.ink, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), maxLines = 2)
                    Icon(LuCopy, null, Modifier.size(18.dp).clickable {
                        clip.setText(AnnotatedString(full))
                        bsToast(ctx, L("اننسخ", "Copied"))
                    }, tint = W.ink)
                }
            }
            BsBtn(L("تم", "Done"), onClick = { createdKey = null })
        }
    }

    BsCard(title = L("مفاتيحك", "Your keys"), desc = L("إدارة المفاتيح الموجودة والنماذج إلي استخدمتها", "Manage existing keys and the models they used")) {
        when {
            keysLoad.loading -> BsLoading()
            keysLoad.error != null -> BsError(keysLoad.error!!) { keysLoad.reload() }
            else -> {
                val arr = keysLoad.data?.optJSONArray("data")
                val count = arr?.length() ?: 0
                if (count == 0) {
                    Text(L("لسا ما في مفاتيح. أنشئ أول مفتاح فوق.", "No keys yet. Create your first key above."), color = W.muted, fontSize = 12.sp)
                }
                (0 until count).forEach { i ->
                    val k = arr!!.optJSONObject(i) ?: return@forEach
                    val id = k.optString("id")
                    val revoked = k.optBoolean("revoked")
                    val expanded = expandedId == id
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(W.zinc50).border(1.dp, W.line, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth().clickable { expandedId = if (expanded) null else id }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(k.optString("name"), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text("${k.optString("prefix")}…${k.optString("last4")}", color = W.muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                Text(
                                    L("اتعمل ${fmtDate(k.optLong("created_at"))} · آخر استخدام ${fmtDate(k.optLong("last_used_at"))}",
                                        "Created ${fmtDate(k.optLong("created_at"))} · last used ${fmtDate(k.optLong("last_used_at"))}"),
                                    color = W.muted, fontSize = 11.sp)
                            }
                            BsBadge(if (k.optString("mode") == "test") L("تجريبي", "Test") else L("حقيقي", "Live"))
                            if (k.optBoolean("auto")) BsBadge(L("مشروع", "Project"), tone = W.amber700)
                            if (revoked) BsBadge(L("ملغي", "Revoked"), tone = W.rose)
                            Icon(LuChevronDown, null, Modifier.size(16.dp), tint = W.muted)
                        }
                        if (expanded) {
                            val keyModels = remember(k.toString()) {
                                val a = k.optJSONArray("models")
                                if (a == null || a.length() == 0) null else (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
                            }
                            var pick by remember(id) { mutableStateOf(keyModels) }
                            var savingKey by remember(id) { mutableStateOf(false) }
                            var usage by remember(id) { mutableStateOf<JSONObject?>(null) }
                            var usageErr by remember(id) { mutableStateOf<String?>(null) }
                            LaunchedEffect(id) {
                                if (preview) {
                                    usage = JSONObject().put("by_model", JSONArray().apply {
                                        put(JSONObject().put("model", "naje-core").put("points", 12.5).put("requests", 41).put("last_used_at", 1767225600L))
                                        put(JSONObject().put("model", "naje-imagine").put("points", 4.0).put("requests", 6).put("last_used_at", 1767139200L))
                                    })
                                } else {
                                    runCatching { Backend.v1Get("/keys/$id/usage") }.onSuccess { usage = it }.onFailure { usageErr = it.message }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(L("النماذج المسموحة", "Allowed models"), color = W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                ApiModelPicker(models, pick, enabled = !revoked && !savingKey) { pick = it }
                                if (pick != keyModels && !revoked) {
                                    BsBtn(L("حفظ النماذج", "Save models"), busy = savingKey, onClick = {
                                        if (preview) {
                                            bsToast(ctx, L("تم الحفظ", "Saved"))
                                        } else scope.launch {
                                            savingKey = true
                                            runCatching {
                                                Backend.v1Patch("/keys/$id", JSONObject().put("models", pick?.let { jsonArrayOfStrings(it) } ?: JSONObject.NULL))
                                            }.onSuccess { bsToast(ctx, L("تم الحفظ", "Saved")); keysLoad.reload() }
                                                .onFailure { e -> bsToast(ctx, e.message ?: L("فشل الحفظ", "Save failed")) }
                                            savingKey = false
                                        }
                                    })
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(L("النماذج إلي استخدمها المفتاح", "Models the key used"), color = W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                when {
                                    usageErr != null -> Text(usageErr!!, color = W.rose, fontSize = 11.sp)
                                    usage == null -> BsLoading()
                                    else -> {
                                        val byModel = usage!!.optJSONArray("by_model")
                                        if (byModel == null || byModel.length() == 0) {
                                            Text(L("ما في استخدام بهالفترة.", "No usage in this period."), color = W.muted, fontSize = 11.sp)
                                        } else (0 until byModel.length()).forEach { j ->
                                            val u = byModel.optJSONObject(j) ?: return@forEach
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(u.optString("model"), color = W.ink, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                                                Text(L("${u.optInt("requests")} طلب · ${u.optDouble("points")} نقطة", "${u.optInt("requests")} req · ${u.optDouble("points")} pts"), color = W.muted, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            if (!revoked) {
                                BsBtn(L("إلغاء المفتاح", "Revoke key"), danger = true, onClick = {
                                    if (!preview) scope.launch {
                                        runCatching { Backend.v1Delete("/keys/$id") }
                                            .onSuccess { bsToast(ctx, L("اتلغى المفتاح", "Key revoked")); expandedId = null; keysLoad.reload() }
                                            .onFailure { e -> bsToast(ctx, e.message ?: L("فشل الإلغاء", "Revoke failed")) }
                                    }
                                })
                            }
                        }
                    }
                }
            }
        }
    }
}
