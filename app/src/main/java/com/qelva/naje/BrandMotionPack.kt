package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/**
 * Brand-embedded motion (15a4): logo reveal / intro / outro from a kit, GIF + Lottie export,
 * and the hybrid filmed-clip + identity layer. Flat off behind `brandMotionPack` / `brandHybrid`
 * from config/me. Only POST /v1/brand/motion/brand-jobs and /v1/brand/motion/hybrid are used;
 * the standalone admin studio (/v1/brand/motion/jobs) is never opened from here.
 * Never touches NAJE_CAPS and never shows a live cost chip.
 */

private fun bm(ar: String, en: String) = if (Lang.en) en else ar

private fun moNum(v: Int): String =
    if (Lang.en) v.toString() else v.toString().map { if (it in '0'..'9') ('٠' + (it - '0')) else it }.joinToString("")

internal object BrandMotionFlags {
    var motionPack by mutableStateOf(false)
    var hybrid by mutableStateOf(false)
    var fromBuild by mutableStateOf(false)
    private var loadedFor: String? = null

    private val PACK_KEYS = arrayOf("brandMotionPack", "NAJE_BRAND_MOTION_PACK", "brand_motion_pack")
    private val HYBRID_KEYS = arrayOf("brandHybrid", "NAJE_BRAND_HYBRID", "brand_hybrid")
    private val FROM_BUILD_KEYS = arrayOf("brandFromBuild", "NAJE_BRAND_FROM_BUILD", "brand_from_build")

    suspend fun load() { loadFor(Backend.uid) }

    /** True on a definitive answer, so a network failure is retried on the next call instead of hiding the packs for the rest of the session. */
    internal suspend fun loadFor(
        uid: String?,
        fetchFlags: suspend () -> JSONObject? = { brandFlagsNet { JSONObject(Backend.get("/api/me/flags")) } },
        fetchMe: suspend () -> JSONObject? = { brandFlagsNet { Backend.v1Get("/me") } },
    ): Boolean {
        if (uid == null) return false
        if (loadedFor == uid) return true
        val flags = fetchFlags()
        val me = fetchMe()
        motionPack = brandFlagOn(flags, *PACK_KEYS) || brandFlagOn(me, *PACK_KEYS)
        hybrid = brandFlagOn(flags, *HYBRID_KEYS) || brandFlagOn(me, *HYBRID_KEYS)
        fromBuild = brandFlagOn(flags, *FROM_BUILD_KEYS) || brandFlagOn(me, *FROM_BUILD_KEYS)
        // Cache only when both sources answered or a flag was found on: a single failed
        // source with the other saying off must retry instead of locking the packs off.
        val definitive = (flags != null && me != null) || motionPack || hybrid || fromBuild
        if (definitive) loadedFor = uid
        return definitive
    }

    fun packVisible(preview: Boolean = false) = preview || (motionPack && BrandAccess.allowed)
    fun hybridVisible(preview: Boolean = false) = preview || (hybrid && BrandAccess.allowed)
    fun fromBuildVisible(preview: Boolean = false) = preview || (fromBuild && BrandAccess.allowed)

    fun hidePack() { motionPack = false }
    fun hideHybrid() { hybrid = false }

    internal fun resetForTest() {
        motionPack = false; hybrid = false; fromBuild = false; loadedFor = null
    }
}

internal data class BrandMotionPackOption(val id: String, val ar: String, val en: String) {
    val label get() = bm(ar, en)
}

internal val BRAND_MOTION_PACKS = listOf(
    BrandMotionPackOption("logo_reveal", "كشف الشعار", "Logo reveal"),
    BrandMotionPackOption("intro", "مقدمة", "Intro"),
    BrandMotionPackOption("outro", "خاتمة", "Outro"),
)

internal fun brandMotionPackLabel(pack: String?): String =
    BRAND_MOTION_PACKS.firstOrNull { it.id == pack }?.label ?: bm("حركة الشعار", "Logo motion")

private fun brandMotionActive(st: String?) = st in setOf("running", "queued", "pending", "cancelling")
private fun brandMotionDone(st: String?) = st == "done" || st == "completed" || st == "ready"
private fun brandMotionFailed(st: String?) = st == "failed" || st == "error" || st == "cancelled"

/** Null-safe text read: `JSONObject.optString` stringifies JSON null to the literal "null". */
internal fun bmStr(o: JSONObject?, vararg keys: String): String {
    if (o == null) return ""
    for (k in keys) {
        val s = brandStr(o, k)
        if (s.isNotEmpty()) return s
    }
    return ""
}

/** Reads a motion URL from the flat reply plus the wrappers the server may use. */
internal fun brandMotionUrl(j: JSONObject?, vararg keys: String): String? {
    if (j == null) return null
    val roots = listOfNotNull(
        j,
        j.optJSONObject("job"),
        j.optJSONObject("pack"),
        j.optJSONObject("output"),
        j.optJSONObject("result"),
        j.optJSONObject("outputs"),
    )
    for (root in roots) {
        for (k in keys) {
            val s = normalizeMediaUrl(bmStr(root, k))
            if (s.startsWith("https://") || s.startsWith("http://")) return s
        }
    }
    return null
}

private fun brandMotionStageLabel(stage: String?, progress: Int): String = when (stage?.lowercase()?.trim()) {
    "queued", "pending" -> bm("في قائمة الانتظار…", "Queued…")
    "assets" -> bm("تجهيز شعار الطقم وألوانه…", "Preparing the kit logo & colours…")
    "plan" -> bm("تخطيط حركة الكشف…", "Planning the reveal…")
    "voiceover" -> bm("تسجيل التعليق الصوتي…", "Recording voiceover…")
    "author" -> bm("كتابة حركة الشعار والنص…", "Animating the logo & type…")
    "keyframes", "capture", "screenshot" -> bm("التقاط لقطات المراجعة…", "Capturing review frames…")
    "critic", "review" -> bm("مراجعة الحركة…", "Reviewing the motion…")
    "audio", "mux" -> bm("دمج الصوت…", "Mixing the audio…")
    "render", "rendering" -> bm("تصيير الحركة…", "Rendering the motion…")
    "encode" -> bm("تجهيز ملفات MP4 وGIF…", "Encoding MP4 & GIF…")
    "upload" -> bm("حفظ الملفات…", "Saving files…")
    "done", "completed", "ready" -> bm("الحركة جاهزة", "Motion ready")
    "cancelled" -> bm("تم إيقاف الحركة", "Motion cancelled")
    "failed", "error" -> bm("تعذّر إكمال الحركة", "Could not finish the motion")
    else -> when {
        progress < 20 -> bm("تجهيز الأصول…", "Preparing assets…")
        progress < 50 -> bm("تخطيط الحركة…", "Planning the motion…")
        progress < 80 -> bm("تصيير الحركة…", "Rendering the motion…")
        else -> bm("اللمسات الأخيرة…", "Finalising…")
    }
}

private fun brandMotionError(raw: String?): String? {
    val clean = raw?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) } ?: return null
    // Same scrubbing as every other brand surface: no provider/model names,
    // no raw network or tech tokens — one short localized line on suspicion.
    return brandKitSafeMessage(clean, "تعذّر إكمال الحركة", "Could not finish the motion.")
}

/** True when this finished Brand job can seed a logo reveal. */
internal fun brandMotionJobCanReveal(j: JSONObject): Boolean {
    if (bmStr(j, "status") != "done") return false
    if (bmStr(j, "id").isBlank()) return false
    val kind = bmStr(j, "kind").lowercase()
    if (kind in setOf("logo", "kit", "identity", "brand")) return true
    if (j.optJSONObject("identity") != null) return true
    return bmStr(j, "kit_id", "kitId").isNotBlank()
}

/** One row of reveal actions on a finished Brand result. Emits nothing when the flag is off or the job isn't a logo/kit. */
@Composable
internal fun BrandMotionRevealRow(j: JSONObject, preview: Boolean, onStarted: (JSONObject) -> Unit) {
    if (!BrandMotionFlags.packVisible(preview)) return
    if (!brandMotionJobCanReveal(j)) return
    var sheet by remember(bmStr(j, "id")) { mutableStateOf<String?>(null) }
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BRAND_MOTION_PACKS.forEach { pack ->
            BrandToolChip(LuSparkles, pack.label) { sheet = pack.id }
        }
    }
    val openPack = sheet ?: return
    BrandRevealSheet(
        kit = BrandApply.selected,
        job = j,
        initialPack = openPack,
        preview = preview,
        onClose = { sheet = null },
        onStarted = { sheet = null; onStarted(it) },
    )
}

/** Logo reveal / intro / outro sheet: aspect, duration clamped to the 8–45s motion window, optional voiceover. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrandRevealSheet(
    kit: BrandKit?,
    job: JSONObject?,
    initialPack: String,
    preview: Boolean,
    onClose: () -> Unit,
    onStarted: (JSONObject) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pack by remember(initialPack) { mutableStateOf(initialPack.takeIf { p -> BRAND_MOTION_PACKS.any { it.id == p } } ?: "logo_reveal") }
    var aspect by remember { mutableStateOf("16:9") }
    var duration by remember { mutableIntStateOf(18) }
    var voice by remember { mutableStateOf("") }
    var kits by remember { mutableStateOf(emptyList<BrandKit>()) }
    var kitChoice by remember(kit?.id) { mutableStateOf(kit) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(kit?.id, preview) {
        if (kit != null) { kitChoice = kit; return@LaunchedEffect }
        if (preview) {
            kits = brandKitPreviewSamples()
            kitChoice = kits.firstOrNull()
            return@LaunchedEffect
        }
        if (!BrandKitFlags.kits || !BrandKitFlags.routeOk) return@LaunchedEffect
        kits = brandKitsForPicker()
        if (kitChoice == null && job == null) kitChoice = BrandApply.defaultKit ?: kits.firstOrNull { it.isDefault } ?: kits.firstOrNull()
    }

    fun start() {
        if (busy) return
        if (preview) {
            bsToast(ctx, bm("معاينة: كشف الشعار", "Preview: Logo reveal"))
            return
        }
        // Set synchronously (before launch): a second tap in the same frame must see busy == true.
        busy = true
        err = null
        val idemKey = java.util.UUID.randomUUID().toString()
        scope.launch {
            try {
                val logoAsset = if (kitChoice == null) {
                    try {
                        brandMotionLogoAsset(job)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                } else null
                if (kitChoice == null && logoAsset == null) {
                    err = bm("ما في شعار جاهز لهالشغل. احفظ الطقم أو جرّب شغلاً فيه شعار.", "No logo is ready for this job. Save the kit or use a job that includes a logo.")
                    busy = false
                    return@launch
                }
                val body = JSONObject().apply {
                    put("pack", pack)
                    put("aspect", aspect)
                    put("duration_sec", duration.coerceIn(8, 45))
                    put("include_voiceover", voice.isNotBlank())
                    if (voice.isNotBlank()) put("voiceover", voice.trim().take(600))
                    kitChoice?.let { put("kit_id", it.id) }
                    if (logoAsset != null) put("assets", JSONArray().put(logoAsset))
                    put("idempotencyKey", idemKey)
                }
                val created = Backend.v1("/brand/motion/brand-jobs", body)
                onStarted(created)
                onClose()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiError) {
                // A create call 404s when the referenced kit/asset is gone, not
                // when the route is gone. Only 405/501 hides the motion pack.
                if (brandRouteGone(e)) {
                    BrandMotionFlags.hidePack(); onClose()
                } else {
                    err = brandKitSafeError(e, "الشغل أو الطقم غير موجود.", "This job or kit is gone.")
                }
            } catch (e: Exception) {
                err = brandKitSafeError(e, "ما قدرنا نبدأ الحركة.", "Couldn't start the motion.")
            } finally {
                busy = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onClose, containerColor = W.canvas) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(bm("كشف الشعار", "Logo reveal"), color = W.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                bm(
                    "حركة للشعار والاسم من هويتك — من ٨ إلى ٤٥ ثانية، بدون تصوير حي. بناخد الشعار الحقيقي ونحرّكه، ما منعيد رسمه.",
                    "A logo & name animation from your kit — 8 to 45 seconds, no live filming. We animate the real logo; we never redraw it.",
                ),
                color = W.zinc700, fontSize = 13.sp, lineHeight = 20.sp,
            )
            if (kitChoice != null || job != null) Row(verticalAlignment = Alignment.CenterVertically) {
                kitChoice?.let { BrandKitMark(it.logoUrl, it.swatches, 34.dp) }
                Text(
                    kitChoice?.name ?: bm("شعار الشغل الحالي", "This job's logo"),
                    Modifier.padding(start = 8.dp).weight(1f),
                    color = W.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }

            Text(bm("النوع", "Type"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BRAND_MOTION_PACKS.forEach { p ->
                    WPill(p.label, primary = pack == p.id, modifier = Modifier.weight(1f).height(38.dp)) { pack = p.id }
                }
            }

            Text(bm("المقاس", "Aspect"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "16:9" to bm("أفقي 16:9", "16:9 wide"),
                    "9:16" to bm("عمودي 9:16", "9:16 vertical"),
                    "1:1" to bm("مربّع 1:1", "1:1 square"),
                ).forEach { (id, label) ->
                    WPill(label, primary = aspect == id, modifier = Modifier.weight(1f).height(38.dp)) { aspect = id }
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(bm("المدة", "Duration"), Modifier.weight(1f), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(bm("${moNum(duration)} ثانية", "$duration s"), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = duration.toFloat(),
                onValueChange = { duration = it.roundToInt().coerceIn(8, 45) },
                valueRange = 8f..45f,
                steps = 36,
                colors = SliderDefaults.colors(thumbColor = W.ink, activeTrackColor = W.ink, inactiveTrackColor = W.line),
                modifier = Modifier.fillMaxWidth().testTag("brand-motion-duration"),
            )
            Text(
                bm("من ٨ إلى ٤٥ ثانية. الافتراضي ١٨.", "From 8 to 45 seconds. Default 18."),
                color = W.muted, fontSize = 11.sp, lineHeight = 17.sp,
            )

            BsField(
                label = bm("تعليق صوتي (اختياري)", "Voiceover (optional)"),
                value = voice,
                onChange = { voice = it.take(600) },
                singleLine = false,
                minLines = 2,
                hint = bm("مثال: «سُمّاق» — حكايتنا من قلب البلد", "e.g. «Summaq» — a story from the heart of town"),
            )

            if (kits.isNotEmpty()) {
                Text(bm("الطقم", "Kit"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    kits.take(6).forEach { k ->
                        Row(
                            Modifier.clip(RoundedCornerShape(10.dp))
                                .border(1.dp, if (kitChoice?.id == k.id) W.ink else W.line, RoundedCornerShape(10.dp))
                                .clickable { kitChoice = k }.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BrandKitMark(k.logoUrl, k.swatches, 18.dp)
                            Text(k.name, Modifier.padding(start = 6.dp), color = W.ink, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            err?.let { Text(it, color = W.rose, fontSize = 12.sp, lineHeight = 18.sp) }
            WPill(bm("اعمل الحركة", "Create the motion"), primary = true, modifier = Modifier.fillMaxWidth().height(42.dp)) { start() }
            if (busy) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = W.muted)
                Text(bm("عم نبدأ…", "Starting…"), Modifier.padding(start = 8.dp), color = W.muted, fontSize = 12.sp)
            }
        }
    }
}

// ───────────────────────── Motion job result in the Brand thread ─────────────────────────

/** Polls a Brand motion job with the same 2s → backoff rhythm as the Build motion card, then plays/exports the result. */
@Composable
internal fun BrandMotionJobCard(initial: JSONObject, preview: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val id = bmStr(initial, "id")
    var job by remember(id) { mutableStateOf(initial) }
    var warning by remember(id) { mutableStateOf<String?>(null) }
    var cancelling by remember(id) { mutableStateOf(false) }
    var saved by remember(id) { mutableStateOf(false) }
    // Bumped by «إعادة الفحص» to restart the polling LaunchedEffect below.
    var pollEpoch by remember(id) { mutableIntStateOf(0) }

    val status = bmStr(job, "status")
    val progress = job.optInt("percent", job.optInt("progress", 0)).coerceIn(0, 100)
    val events = job.optJSONArray("events")
    val lastEvent = if (events != null && events.length() > 0) events.optJSONObject(events.length() - 1) else null
    val stage = bmStr(lastEvent, "stage").ifBlank { bmStr(job, "stage") }
    val stageText = bmStr(lastEvent, "text").takeIf { it.isNotBlank() }?.let(::brand)
        ?: brandMotionStageLabel(stage.ifBlank { status }, progress)
    val packLabel = brandMotionPackLabel(bmStr(job, "pack").ifBlank { job.optJSONObject("plan")?.let { bmStr(it, "pack") } })
    val videoUrl = brandMotionUrl(job, "video_url", "mp4_url", "videoUrl")
    val gifUrl = brandMotionUrl(job, "gif_url", "gifUrl", "gif")
    val lottieUrl = brandMotionUrl(job, "lottie_url", "lottieUrl", "lottie")
    val posterUrl = brandMotionUrl(job, "poster_url", "thumb_url", "posterUrl")
    val failure = brandMotionError(bmStr(job, "error"))

    LaunchedEffect(id, preview, pollEpoch) {
        if (preview || id.isBlank()) return@LaunchedEffect
        if (!brandMotionActive(bmStr(job, "status"))) return@LaunchedEffect
        var delayMs = 2000L
        var misses = 0
        while (true) {
            delay(delayMs)
            val res = try {
                Result.success(Backend.v1Get("/brand/motion/jobs/$id"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            val next = res.getOrNull()
            if (next == null) {
                misses++
                val code = (res.exceptionOrNull() as? ApiError)?.code ?: 0
                if (code in setOf(403, 404, 405, 410)) {
                    warning = bm("ما قدرنا نتابع الحركة. بتقدر ترجع للشغل وتشوف النتيجة لاحقاً.", "Couldn't follow the motion. You can return later to see the result.")
                    break
                }
                delayMs = (delayMs * 3L / 2L).coerceAtMost(12000L)
                if (misses >= 8) {
                    warning = bm("انقطع الاتصال مؤقتاً — اضغط إعادة الفحص.", "Connection hiccup — tap to check again.")
                    break
                }
                continue
            }
            misses = 0
            warning = null
            job = next
            if (!brandMotionActive(bmStr(next, "status"))) break
            delayMs = 2000L
        }
    }

    LaunchedEffect(status, videoUrl, preview) {
        if (preview || saved) return@LaunchedEffect
        if (brandMotionDone(status) && videoUrl != null) {
            saved = true
            MediaLibrary.save(ctx, videoUrl, prompt = bm("كشف شعار موشن", "Motion logo reveal"), source = "brand", isVideo = true)
            posterUrl?.let { MediaLibrary.save(ctx, it, prompt = bm("كشف شعار موشن", "Motion logo reveal"), source = "brand", isVideo = false) }
        }
    }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(W.card)
            .border(1.dp, W.line, RoundedCornerShape(18.dp)).padding(12.dp).testTag("brand-motion-job"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(LuFilm, null, Modifier.size(18.dp), tint = W.terracotta)
            Column(Modifier.padding(start = 8.dp).weight(1f)) {
                Text(packLabel, color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        brandMotionDone(status) -> bm("جاهز ✓", "Ready ✓")
                        brandMotionFailed(status) -> bm("فشل", "Failed")
                        else -> "$progress%"
                    },
                    color = if (brandMotionFailed(status)) W.rose else W.muted,
                    fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            WIconBtn(LuX, bm("إغلاق", "Close"), size = 30.dp, glyph = 16.dp, onClick = onClose)
        }
        if (brandMotionActive(status)) {
            LinearProgressIndicator(
                progress = { (progress / 100f).coerceIn(0.04f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                color = W.ink,
                trackColor = W.line,
            )
            Text(stageText, color = W.muted, fontSize = 11.sp, lineHeight = 16.sp)
            warning?.let { Text(it, color = W.muted, fontSize = 11.sp, lineHeight = 16.sp) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (warning != null) {
                    WPill(bm("إعادة الفحص", "Check again"), primary = true, modifier = Modifier.weight(1f).height(36.dp)) {
                        warning = null
                        pollEpoch++
                    }
                }
                if (!preview && id.isNotBlank()) {
                    WPill(bm("إيقاف", "Cancel"), primary = false, modifier = Modifier.weight(1f).height(36.dp)) {
                        if (cancelling) return@WPill
                        // Set synchronously (before launch): a second tap in the same frame must see cancelling == true.
                        cancelling = true
                        val idemKey = java.util.UUID.randomUUID().toString()
                        scope.launch {
                            try {
                                Backend.v1("/brand/motion/jobs/$id/cancel", JSONObject().put("idempotencyKey", idemKey))
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                warning = brandMotionError(e.message) ?: bm("تعذّر الإيقاف", "Cancel failed")
                            } finally {
                                cancelling = false
                            }
                        }
                    }
                }
            }
        }
        warning?.takeIf { !brandMotionActive(status) }?.let { Text(it, color = W.muted, fontSize = 11.sp, lineHeight = 16.sp) }
        failure?.takeIf { brandMotionFailed(status) }?.let { Text(it, color = W.rose, fontSize = 12.sp, lineHeight = 18.sp) }

        if (brandMotionDone(status)) {
            if (posterUrl != null) Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))) {
                DesignImage(posterUrl, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.PlayArrow, null, Modifier.size(34.dp), tint = Color.White.copy(alpha = .92f))
                }
            }
            videoUrl?.let { url ->
                WPill(bm("شغّل المقطع", "Play the clip"), primary = true, modifier = Modifier.fillMaxWidth().height(40.dp)) {
                    Viewer.open(url, "naje-motion.mp4")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WPill(bm("تنزيل MP4", "Download MP4"), primary = false, modifier = Modifier.weight(1f).height(36.dp)) {
                        brandDownload(ctx, url, "naje-motion.mp4")
                    }
                }
            }
            gifUrl?.let { url ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    WPill(bm("تحميل GIF", "Download GIF"), primary = false, modifier = Modifier.weight(1f).height(36.dp)) {
                        brandDownload(ctx, url, "naje-motion.gif")
                    }
                    WIconBtn(LuShare2, bm("مشاركة GIF", "Share GIF"), size = 34.dp, glyph = 17.dp) { brandShare(ctx, url) }
                }
            }
            lottieUrl?.let { url ->
                val name = if (url.substringBefore('?').endsWith(".lottie", true)) "naje-motion.lottie" else "naje-motion.json"
                WPill(bm("ملف الحركة (للتطبيق/الموقع)", "Motion file (for app/site)"), primary = false, modifier = Modifier.fillMaxWidth().height(36.dp)) {
                    brandDownload(ctx, url, name)
                }
            }
            if (videoUrl == null && gifUrl == null && lottieUrl == null) {
                Text(bm("انتهت الحركة بس ملفاتها ما وصلت بعد. جرّب إغلاق البطاقة وفتح الشغل مرة ثانية.", "The motion finished but its files haven't arrived yet. Close this card and reopen the job."), color = W.muted, fontSize = 11.sp, lineHeight = 17.sp)
            }
        }
    }
}

// ───────────────────────── Hybrid filmed clip + identity layer ─────────────────────────

internal data class BrandMotionVideo(val id: String, val name: String, val bytes: Long = 0L, val createdAt: Long = 0L) {
    val label: String
        get() {
            val size = when {
                bytes <= 0 -> ""
                bytes < 1024 * 1024 -> "${bytes / 1024} KB"
                else -> "${bytes / (1024 * 1024)} MB"
            }
            return listOf(name, size).filter { it.isNotBlank() }.joinToString(" · ")
        }
}

private fun brandMotionPreviewVideos() = listOf(
    BrandMotionVideo("file_preview_v1", "مقطع-المقهى.mp4", 3_400_000, System.currentTimeMillis()),
    BrandMotionVideo("file_preview_v2", "لقطة-الافتتاح.mp4", 2_100_000, System.currentTimeMillis() - 86_400_000),
)

/** Test-visible for the JSON-null id/mime/name guards. */
internal fun brandMotionVideoFile(o: JSONObject): BrandMotionVideo? {
    val id = bmStr(o, "id").ifBlank { return null }
    val mime = bmStr(o, "mime_type", "mime")
    val name = bmStr(o, "name", "file_name").ifBlank { "video.mp4" }
    val looksVideo = mime.startsWith("video/") ||
        Regex("(?i)\\.(mp4|webm|mov|m4v)(\\?|$)").containsMatchIn(name) ||
        Regex("(?i)\\.(mp4|webm|mov|m4v)(\\?|$)").containsMatchIn(bmStr(o, "url"))
    if (!looksVideo) return null
    return BrandMotionVideo(id, name.take(80), o.optLong("bytes", 0L), o.optLong("created_at", 0L))
}

/** The Brand action that adds an identity layer over an existing video. Hidden unless `brandHybrid` is on. */
@Composable
internal fun BrandHybridTrayAction(preview: Boolean, onStarted: (JSONObject) -> Unit) {
    if (!BrandMotionFlags.hybridVisible(preview)) return
    var open by remember { mutableStateOf(preview && PreviewFlags.sub == "hybrid") }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BrandToolChip(LuLayers, bm("أضف طبقة الهوية", "Add the identity layer")) { open = true }
    }
    if (open) BrandHybridSheet(
        preview = preview,
        onClose = { open = false },
        onStarted = { open = false; onStarted(it) },
    )
}

/** Pick one of your video files, an optional kit, and a CTA. Copy stays honest about who films what. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BrandHybridSheet(preview: Boolean, onClose: () -> Unit, onStarted: (JSONObject) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var videos by remember { mutableStateOf(if (preview) brandMotionPreviewVideos() else emptyList()) }
    var loading by remember { mutableStateOf(!preview) }
    var soft by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(if (preview) "file_preview_v1" else null) }
    var kits by remember { mutableStateOf(emptyList<BrandKit>()) }
    var kitChoice by remember { mutableStateOf(BrandApply.chipKit ?: BrandApply.defaultKit) }
    var cta by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preview) {
        if (preview) return@LaunchedEffect
        loading = true
        soft = null
        val listed = runCatching { Backend.v1Get("/files?limit=100") }.getOrNull()
        val arr = listed?.optJSONArray("data") ?: listed?.optJSONArray("items") ?: JSONArray()
        val seen = mutableSetOf<String>()
        val out = ArrayList<BrandMotionVideo>()
        for (i in 0 until arr.length()) {
            val v = arr.optJSONObject(i)?.let { brandMotionVideoFile(it) } ?: continue
            if (seen.add(v.id)) out += v
        }
        videos = out.sortedByDescending { it.createdAt }.take(12)
        if (videos.isEmpty()) soft = bm("ما في مقاطع فيديو محفوظة بعد. أنشئ مقطعاً في توليد الفيديو وارجع هون.", "No saved video clips yet. Create one in video generation and come back here.")
        if (selected == null) selected = videos.firstOrNull()?.id
        if (BrandKitFlags.kits && BrandKitFlags.routeOk) {
            kits = brandKitsForPicker()
            if (kitChoice == null) kitChoice = BrandApply.chipKit ?: BrandApply.defaultKit ?: kits.firstOrNull { it.isDefault } ?: kits.firstOrNull()
        }
        loading = false
    }

    fun start() {
        val vid = selected
        if (vid.isNullOrBlank()) {
            err = bm("اختار مقطعاً أولاً.", "Pick a clip first.")
            return
        }
        if (busy) return
        if (preview) {
            bsToast(ctx, bm("معاينة: طبقة الهوية", "Preview: Identity layer"))
            return
        }
        // Set synchronously (before launch): a second tap in the same frame must see busy == true.
        busy = true
        err = null
        val idemKey = java.util.UUID.randomUUID().toString()
        scope.launch {
            try {
                val body = JSONObject().put("video_file_id", vid)
                kitChoice?.let { body.put("kit_id", it.id) }
                if (cta.isNotBlank()) body.put("cta", cta.trim().take(120))
                body.put("idempotencyKey", idemKey)
                val created = Backend.v1("/brand/motion/hybrid", body)
                onStarted(created)
                onClose()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiError) {
                // A 404 here usually means the video file or kit is gone, not
                // the route. Only 405/501 hides the hybrid feature.
                if (brandRouteGone(e)) {
                    BrandMotionFlags.hideHybrid(); onClose()
                } else {
                    err = brandHybridError(e)
                }
            } catch (e: Exception) {
                err = brandHybridError(e)
            } finally {
                busy = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onClose, containerColor = W.canvas) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(bm("أضف طبقة الهوية", "Add the identity layer"), color = W.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                bm(
                    "المقطع المصوّر من توليد الفيديو، والشعار والنص من الموشن، من غير ما نعيد رسم الشعار. الموشن بيضيف طبقة الهوية فوق المقطع أو بطاقة خاتمة، والمدة بتضل ضمن نافذة الموشن ٨–٤٥ ثانية.",
                    "The filmed clip comes from video generation; the logo and text come from motion, without redrawing the logo. Motion adds the identity layer over the clip or an end card, staying within the 8–45s motion window.",
                ),
                color = W.zinc700, fontSize = 13.sp, lineHeight = 20.sp,
            )
            Text(
                bm(
                    "لو المشهد بحاجة أشخاص أو أماكن أو حركة واقعية، توليد الفيديو هو اللي بيصوّره — الموشن ما بيصوّر أشخاص أو أماكن.",
                    "If the scene needs people, places or realistic movement, video generation films it — motion does not film people or places.",
                ),
                color = W.muted, fontSize = 12.sp, lineHeight = 18.sp,
            )

            Text(bm("المقطع", "Clip"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (loading) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = W.muted)
                Text(bm("عم نقرأ مقاطعك…", "Reading your clips…"), Modifier.padding(start = 8.dp), color = W.muted, fontSize = 12.sp)
            }
            soft?.let { Text(it, color = W.muted, fontSize = 12.sp, lineHeight = 18.sp) }
            videos.forEach { v ->
                val on = selected == v.id
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (on) W.elevated else Color.Transparent)
                        .border(1.dp, if (on) W.ink else W.line, RoundedCornerShape(12.dp))
                        .clickable { selected = v.id }.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(LuFilm, null, Modifier.size(16.dp), tint = if (on) W.ink else W.muted)
                    Text(bidiIsolate(v.label), Modifier.padding(start = 8.dp).weight(1f), color = W.ink, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (on) Icon(LuCheck, null, Modifier.size(16.dp), tint = W.ink)
                }
            }

            if (kits.isNotEmpty()) {
                Text(bm("الهوية (اختياري)", "Identity (optional)"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    kits.take(6).forEach { k ->
                        Row(
                            Modifier.clip(RoundedCornerShape(10.dp))
                                .border(1.dp, if (kitChoice?.id == k.id) W.ink else W.line, RoundedCornerShape(10.dp))
                                .clickable { kitChoice = k }.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BrandKitMark(k.logoUrl, k.swatches, 18.dp)
                            Text(k.name, Modifier.padding(start = 6.dp), color = W.ink, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            BsField(
                label = bm("نص الزر (اختياري)", "CTA text (optional)"),
                value = cta,
                onChange = { cta = it.take(120) },
                hint = bm("مثال: اطلب الآن", "e.g. Order now"),
            )

            err?.let { Text(it, color = W.rose, fontSize = 12.sp, lineHeight = 18.sp) }
            WPill(bm("أضف الطبقة", "Add the layer"), primary = true, modifier = Modifier.fillMaxWidth().height(42.dp)) { start() }
            if (busy) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = W.muted)
                Text(bm("عم نجهّز الطبقة…", "Preparing the layer…"), Modifier.padding(start = 8.dp), color = W.muted, fontSize = 12.sp)
            }
        }
    }
}

private fun brandHybridError(e: Throwable): String {
    val raw = ((e as? ApiError)?.message ?: e.message).orEmpty()
    val filmed = Regex("(?i)motion_only|video_model|filmed|live[-_ ]?action|realistic|photo").containsMatchIn(raw) ||
        raw.contains("مصوّر") || raw.contains("تصوير")
    if (filmed) {
        return bm(
            "هالمقطع بحاجة توليد فيديو للمشاهد المصوّرة. الموشن بيضيف الشعار والنص بس — ما بيصوّر أشخاص أو أماكن.",
            "This clip needs video generation for the filmed scenes. Motion only adds the logo and text — it does not film people or places.",
        )
    }
    return brandKitSafeError(e, "ما قدرنا نضيف الطبقة.", "Couldn't add the identity layer.")
}

// ───────────────────────── Logo asset & small helpers ─────────────────────────

/** Inline logo uploads are capped at 2MB: Base64 inflates ~33% inside a JSON string, so 8MB risked OOM and HTTP 413. */
private const val BRAND_MOTION_LOGO_CAP = 2_000_000

/** Downloads the job's delivered logo and sends it as an inline SVG/PNG `logo` asset (no kit path). */
private suspend fun brandMotionLogoAsset(job: JSONObject?): JSONObject? = withContext(Dispatchers.IO) {
    if (job == null) return@withContext null
    val pieces = runCatching { brandPieces(job) }.getOrDefault(emptyList())
    val items = pieces.flatMap { it.items }
    val chosen = items.firstOrNull { it.format == "svg" } ?: items.firstOrNull { it.raster }
    val fallbackUrl = normalizeMediaUrl(bmStr(job, "cover", "image_url"))
    val url = chosen?.let { normalizeMediaUrl(it.url) } ?: fallbackUrl
    if (!url.startsWith("https://") && !url.startsWith("http://")) return@withContext null
    val format = chosen?.format ?: "png"
    val mime = when (format) {
        "svg" -> "image/svg+xml"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        else -> "image/png"
    }
    val bytes = try {
        brandMotionFetch(url, BRAND_MOTION_LOGO_CAP)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    } ?: return@withContext null
    if (bytes.isEmpty()) return@withContext null
    val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    val ext = if (mime == "image/svg+xml") "svg" else if (mime == "image/webp") "webp" else if (mime == "image/jpeg") "jpg" else "png"
    val baseName = chosen?.let { it.name.ifBlank { it.label } }.orEmpty().ifBlank { "logo" }
    JSONObject()
        .put("name", baseName.substringBefore('.').take(60) + ".$ext")
        .put("role", "logo")
        .put("mime_type", mime)
        .put("data", "data:$mime;base64,$b64")
}

/**
 * Authenticated, bounded logo fetch. Same-host (API) URLs carry the Firebase bearer
 * token so `/api/media-blob/…` links stop failing; non-2xx replies and HTML bodies
 * (auth redirects / error pages) are rejected instead of being Base64'd as a PNG.
 */
private suspend fun brandMotionFetch(url: String, cap: Int): ByteArray {
    val safe = brandSafeMediaUrl(url) ?: throw IllegalArgumentException("bad_logo_url")
    val apiHost = runCatching { java.net.URI(BuildConfig.API_BASE).host }.getOrNull()
    val targetHost = runCatching { java.net.URI(safe).host }.getOrNull()
    val conn = URL(safe).openConnection() as HttpURLConnection
    if (apiHost != null && targetHost != null && targetHost.equals(apiHost, ignoreCase = true)) {
        Backend.idToken()?.takeIf { it.isNotBlank() }?.let { conn.setRequestProperty("Authorization", "Bearer $it") }
    }
    conn.connectTimeout = 15_000
    conn.readTimeout = 30_000
    conn.instanceFollowRedirects = true
    try {
        conn.connect()
        val code = conn.responseCode
        if (code !in 200..299) throw IllegalStateException("logo_http_$code")
        val contentType = conn.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        if (contentType.isNotEmpty() && !contentType.startsWith("image/") && contentType != "application/octet-stream") {
            throw IllegalStateException("logo_not_image")
        }
        conn.inputStream.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > cap) throw IllegalStateException("logo_too_big")
                out.write(buf, 0, n)
            }
            return out.toByteArray()
        }
    } finally {
        conn.disconnect()
    }
}
