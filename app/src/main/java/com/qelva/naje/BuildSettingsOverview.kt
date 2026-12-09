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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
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
    LaunchedEffect(Unit) {
        if (preview) return@LaunchedEffect
        UserTier.load()
        BrandAccess.load()
        BrandMotionFlags.load()
    }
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
        if (UserFlags.motion || BrandMotionFlags.fromBuildVisible(preview)) {
            BsMotionAdCard(pid = pid, siteName = name.ifBlank { data.optString("name") }, currentVersion = data.optInt("current_version", 1), preview = preview)
        }
        BsProjectKeyCard(pid = pid, preview = preview)
    }
}

/** The project's own Naje API key: auto-created server-side, fingerprint only, managed from the Naje API tab. */
@Composable private fun BsProjectKeyCard(pid: String, preview: Boolean) {
    val sample = JSONObject().put("prefix", "nk_live_ab12").put("last4", "9z8y").put("created_at", 1767225600L).put("revoked", false)
    val load = bsLoad(if (preview) null else "/build/projects/$pid/key", preview, sample)
    val k = load.data ?: return
    BsCard(title = L("مفتاح Naje API للمشروع", "Project Naje API key")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${k.optString("prefix")}…${k.optString("last4")}", Modifier.weight(1f), color = W.ink, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
            if (k.optBoolean("revoked")) BsBadge(L("ملغي", "Revoked"), tone = W.rose) else BsBadge(L("فعال", "Active"), tone = W.emerald)
        }
        Text(
            L("بيُنشأ تلقائياً لهاد المشروع وبيُدار من تبويب Naje API.", "Auto-created for this project and managed from the Naje API tab."),
            color = W.muted, fontSize = 11.sp)
    }
}

private fun motionStageLabel(stage: String?, progress: Int): String = when (stage?.lowercase()?.trim()) {
    "queued", "pending" -> L("في قائمة الانتظار…", "Queued…")
    "assets" -> L("قراءة ملفات وأصول الموقع…", "Reading site assets…")
    "capture", "screenshot", "screenshots" -> L("تصوير لقطات حقيقية للموقع…", "Capturing site screenshots…")
    "plan", "director" -> L("إعداد خطة وسيناريو الإعلان…", "Planning ad direction & script…")
    "voiceover", "tts", "audio" -> L("توليد التعليق الصوتي البشري…", "Synthesizing human voiceover…")
    "author", "compose", "scene", "scenes" -> L("تصميم مشاهد الحركة والإعلان…", "Composing motion scenes…")
    "render", "rendering" -> L("تصيير الفيديو بدقة عالية…", "Rendering ad video…")
    "critic", "review" -> L("مراجعة الجودة وتحسين اللقطات…", "Reviewing visual quality…")
    "encode", "mux" -> L("دمج الصوت وتجهيز ملف MP4…", "Encoding final MP4…")
    "upload" -> L("رفع وحفظ الفيديو النهائي…", "Uploading final video…")
    "done", "completed", "ready" -> L("الإعلان جاهز للمشاهدة والتنزيل", "Your ad video is ready")
    "cancelled" -> L("تم إيقاف إنشاء الإعلان", "Ad creation cancelled")
    "failed", "error" -> L("تعذّر إكمال إنشاء الإعلان", "Could not finish creating the ad")
    else -> when {
        progress < 15 -> L("قراءة كود الموقع…", "Reading site code…")
        progress < 45 -> L("تصوير لقطات الموقع وتخطيط المشاهد…", "Capturing site & planning scenes…")
        progress < 70 -> L("إخراج المشاهد والتعليق الصوتي…", "Directing scenes & voiceover…")
        progress < 95 -> L("تصيير وتجميع الفيديو…", "Rendering & assembling video…")
        else -> L("اللمسات الأخيرة…", "Finalizing…")
    }
}

private fun formatMotionAdError(raw: String?): String? {
    val clean = raw?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) } ?: return null
    val scrubbed = brand(clean)
    if (scrubbed.contains("captureScreenshot", ignoreCase = true) ||
        (scrubbed.contains("screenshot", ignoreCase = true) && scrubbed.contains("timed out", ignoreCase = true))
    ) {
        return L(
            "انتهت مهلة تصوير لقطة شاشة للموقع على السيرفر — جرّب إعادة المحاولة.",
            "Capturing the site screenshot timed out on the server — please try again.",
        )
    }
    if (scrubbed.contains("timed out", ignoreCase = true) || scrubbed.contains("timeout", ignoreCase = true)) {
        return L(
            "انتهت مهلة تصيير الإعلان على السيرفر — جرّب إعادة المحاولة.",
            "Ad rendering timed out on the server — please try again.",
        )
    }
    return scrubbed
}

private fun isMotionFailedStatus(st: String?): Boolean = st in setOf("failed", "error", "cancelled")
private fun isMotionTerminalStatus(st: String?): Boolean = st == "done" || st == "completed" || st == "ready" || isMotionFailedStatus(st)

/** Any non-terminal status (including null or an unknown server value such as "processing") keeps polling and shows progress. */
internal fun isMotionOngoingStatus(st: String?): Boolean = !isMotionTerminalStatus(st)

/** Naje Motion: create a bespoke ad video directly from this built site's code, preview & real screenshots (admin-only). */
@Composable private fun BsMotionAdCard(pid: String, siteName: String, currentVersion: Int, preview: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var aspect by remember { mutableStateOf("16:9") }
    var voiceover by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var cancelling by remember { mutableStateOf(false) }
    var startError by remember { mutableStateOf<String?>(null) }
    var pollWarning by remember { mutableStateOf<String?>(null) }
    var pollPaused by remember { mutableStateOf(false) }
    var pollResumeTick by remember { mutableIntStateOf(0) }
    var job by remember { mutableStateOf<JSONObject?>(null) }

    fun startMotionAd() {
        if (preview) {
            bsToast(ctx, L("معاينة: أنشئ إعلان", "Preview: Create ad"))
            return
        }
        if (busy) return
        scope.launch {
            busy = true
            startError = null
            pollWarning = null
            pollPaused = false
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
                val msg = formatMotionAdError(e.message) ?: L("تعذّر بدء الإعلان", "Failed to start ad")
                startError = msg
                bsToast(ctx, msg)
            }
            busy = false
        }
    }

    val activeJobId = job.cleanStr("id")
    val activeStatus = job.cleanStr("status")
    LaunchedEffect(activeJobId, pollResumeTick) {
        val id = activeJobId ?: return@LaunchedEffect
        if (preview) return@LaunchedEffect
        if (isMotionTerminalStatus(activeStatus)) return@LaunchedEffect
        var delayMs = 2000L
        var consecutiveErrors = 0
        var lastProg = job?.optInt("progress", -1) ?: -1
        var lastEventCount = job?.optJSONArray("events")?.length() ?: 0
        pollPaused = false
        pollWarning = null
        while (true) {
            delay(delayMs)
            val next = try {
                Backend.v1Get("/brand/motion/jobs/$id")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (next != null) {
                consecutiveErrors = 0
                pollWarning = null
                job = next
                val nextStatus = next.cleanStr("status")
                if (isMotionTerminalStatus(nextStatus)) break
                val nextProg = next.optInt("progress", lastProg)
                val nextEventCount = next.optJSONArray("events")?.length() ?: lastEventCount
                if (nextProg != lastProg || nextEventCount != lastEventCount) {
                    lastProg = nextProg
                    lastEventCount = nextEventCount
                    delayMs = 2000L
                } else {
                    delayMs = (delayMs * 3L / 2L).coerceAtMost(8000L)
                }
            } else {
                consecutiveErrors++
                delayMs = (delayMs * 2L).coerceAtMost(15000L)
                if (consecutiveErrors >= 3) {
                    pollWarning = L(
                        "انقطع الاتصال مؤقتاً — جارٍ إعادة فحص حالة الإعلان…",
                        "Connection hiccup — retrying status check…",
                    )
                }
                if (consecutiveErrors >= 10) {
                    pollPaused = true
                    pollWarning = L(
                        "تعذّر الوصول للسيرفر لمتابعة الحالة. اضغط متابعة الفحص أو إعادة المحاولة.",
                        "Could not reach the server for status updates. Tap resume or retry.",
                    )
                    break
                }
            }
        }
    }

    BsCard(
        title = L("إعلان فيديو لموقعك (ناجي موشن)", "Create site ad video (Naje Motion)"),
        desc = L("يقرأ كود الموقع ويصوّر لقطات حقيقية ويخرج إعلاناً متكاملاً بالموسيقى والتعليق الصوتي البشري. المدة ضمن نافذة موشن ٨–٤٥ ثانية.", "Reads your site code, captures real desktop & mobile screenshots, and directs a full ad video with human voiceover. Duration stays within the 8–45s motion window.")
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
        val running = activeJobId != null && isMotionOngoingStatus(activeStatus)
        BsBtn(
            text = L("أنشئ إعلان", "Create ad"),
            onClick = ::startMotionAd,
            primary = true,
            busy = busy || running,
            enabled = !busy && !running,
            modifier = Modifier.fillMaxWidth()
        )
        startError?.let { msg ->
            BsError(msg, onRetry = ::startMotionAd)
        }
        job?.let { j ->
            val st = j.cleanStr("status") ?: "running"
            val prog = j.optInt("progress", 0).coerceIn(0, 100)
            val err = formatMotionAdError(j.cleanStr("error"))
            val videoUrl = j.cleanStr("video_url")?.takeIf { it.startsWith("http") }
            val events = j.optJSONArray("events")
            val lastEvObj = if (events != null && events.length() > 0) events.optJSONObject(events.length() - 1) else null
            val lastEventText = lastEvObj.cleanStr("text")?.let(::brand)
            val lastStage = lastEvObj.cleanStr("stage") ?: j.cleanStr("stage")
            val stageText = lastEventText ?: motionStageLabel(lastStage ?: st, prog)
            val planTitle = j.optJSONObject("plan").cleanStr("title") ?: L("إعلان الموقع", "Site ad")
            val statusBadge = when {
                isMotionOngoingStatus(st) -> "$prog%"
                st == "done" || st == "completed" || st == "ready" -> L("جاهز ✓", "Ready ✓")
                st == "cancelled" -> L("ملغى", "Cancelled")
                isMotionFailedStatus(st) -> L("فشل", "Failed")
                else -> motionStageLabel(st, prog)
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(W.zinc50).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(planTitle, color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text(statusBadge, color = if (isMotionFailedStatus(st)) W.rose else W.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                if (isMotionOngoingStatus(st)) {
                    LinearProgressIndicator(
                        progress = { (prog / 100f).coerceIn(0.04f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                        color = W.ink,
                        trackColor = W.line,
                    )
                }
                if (stageText.isNotBlank()) {
                    Text(stageText, color = W.muted, fontSize = 11.sp, lineHeight = 16.sp)
                }
                pollWarning?.let { warn ->
                    Text(warn, color = W.muted, fontSize = 11.sp, lineHeight = 16.sp)
                }
                if (err != null) {
                    Text(err, color = W.rose, fontSize = 11.sp, lineHeight = 16.sp)
                }
                if (isMotionOngoingStatus(st)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (pollPaused) {
                            BsBtn(
                                text = L("متابعة الفحص", "Resume check"),
                                onClick = { pollResumeTick++ },
                                primary = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (!preview && activeJobId != null) {
                            BsBtn(
                                text = L("إيقاف", "Cancel"),
                                onClick = {
                                    if (cancelling) return@BsBtn
                                    scope.launch {
                                        cancelling = true
                                        runCatching { Backend.v1("/brand/motion/jobs/$activeJobId/cancel", JSONObject()) }
                                            .onSuccess { bsToast(ctx, L("تم طلب الإيقاف", "Cancellation requested")) }
                                            .onFailure { e -> bsToast(ctx, formatMotionAdError(e.message) ?: L("تعذّر الإيقاف", "Cancel failed")) }
                                        cancelling = false
                                    }
                                },
                                busy = cancelling,
                                danger = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                if (isMotionFailedStatus(st)) {
                    BsBtn(
                        text = L("إعادة المحاولة", "Retry"),
                        onClick = ::startMotionAd,
                        primary = true,
                        busy = busy,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (videoUrl != null) {
                    BsBtn(L("فتح وتنزيل الإعلان (MP4)", "Open & download ad (MP4)"), {
                        // BUG31: save the MP4 with the signed-in session (works after the link expires), then open it.
                        runCatching { download(ctx, videoUrl) }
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