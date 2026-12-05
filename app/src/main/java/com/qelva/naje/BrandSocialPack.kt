package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * باقة سوشيال from a saved kit (15a3), plus «خلّيه على هوّيتنا» (brandify).
 * Copy comes only from the user's short field or the kit itself; an empty field is
 * sent empty so the server designs without a slogan. Hidden unless
 * `brandSocialPack` / `brandCheck` (brandify) is on; 404 hides the surface.
 */

private fun bs(ar: String, en: String) = if (Lang.en) en else ar

internal data class BrandSocialSlide(
    val index: Int,
    val destination: String,
    val width: Int,
    val height: Int,
    val url: String,
    val format: String,
) {
    val aspect get() = if (width > 0 && height > 0) width.toFloat() / height.toFloat() else null
}

internal data class BrandSocialItem(
    val role: String,
    val destination: String,
    val labelAr: String,
    val labelEn: String,
    val width: Int,
    val height: Int,
    val url: String,
    val format: String,
    val slides: List<BrandSocialSlide> = emptyList(),
) {
    val label get() = if (Lang.en && labelEn.isNotBlank()) labelEn else labelAr
    val aspect get() = if (width > 0 && height > 0) width.toFloat() / height.toFloat() else null
    val dimension get() = if (width > 0 && height > 0) "$width×$height" else ""
    val previewUrl get() = url.ifBlank { slides.firstOrNull()?.url.orEmpty() }
}

private fun roleLabels(role: String): Pair<String, String> = when (role) {
    "avatar" -> "صورة الحساب" to "Avatar"
    "post" -> "منشور" to "Post"
    "story" -> "قصة" to "Story"
    "cover" -> "غلاف" to "Cover"
    "carousel" -> "كاروسيل" to "Carousel"
    else -> role.replace('_', ' ') to role.replace('_', ' ')
}

internal fun brandSocialPackPreviewItems(): List<BrandSocialItem> = listOf(
    BrandSocialItem("avatar", "avatar", "صورة الحساب", "Avatar", 800, 800, "preview:1", "png"),
    BrandSocialItem("post", "instagram_post_portrait", "منشور", "Post", 1080, 1350, "preview:kit", "png"),
    BrandSocialItem("story", "instagram_story", "قصة", "Story", 1080, 1920, "preview:kit", "png"),
    BrandSocialItem("cover", "youtube_banner", "غلاف", "Cover", 2560, 1440, "preview:ad", "png"),
    BrandSocialItem(
        "carousel", "instagram_post_square", "كاروسيل", "Carousel", 1080, 1080, "preview:3", "png",
        slides = listOf(
            BrandSocialSlide(1, "instagram_post_square", 1080, 1080, "preview:1", "png"),
            BrandSocialSlide(2, "instagram_post_square", 1080, 1080, "preview:ad", "png"),
            BrandSocialSlide(3, "instagram_post_square", 1080, 1080, "preview:kit", "png"),
        ),
    ),
)

private fun socialText(o: JSONObject, vararg keys: String): String =
    keys.firstNotNullOfOrNull { k ->
        o.optString(k).takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    }.orEmpty()

private fun parseSocialSlides(o: JSONObject): List<BrandSocialSlide> {
    val arr = o.optJSONArray("slides") ?: return emptyList()
    val out = ArrayList<BrandSocialSlide>()
    for (i in 0 until arr.length()) {
        val s = arr.optJSONObject(i) ?: continue
        val raw = socialText(s, "url", "media_url", "image_url")
        val url = normalizeMediaUrl(raw)
        if (url.isBlank()) continue
        out += BrandSocialSlide(
            index = s.optInt("index", i + 1),
            destination = socialText(s, "destination"),
            width = s.optInt("width", 0),
            height = s.optInt("height", 0),
            url = url,
            format = socialText(s, "format").ifBlank { "png" },
        )
    }
    return out
}

internal fun parseSocialPack(j: JSONObject?): List<BrandSocialItem> {
    if (j == null) return emptyList()
    fun arrOf(o: JSONObject): JSONArray? = o.optJSONArray("pieces") ?: o.optJSONArray("items")
        ?: o.optJSONArray("outputs") ?: o.optJSONArray("data")
    val nested = j.optJSONObject("job")?.takeIf { it.length() > 0 }
        ?: j.optJSONObject("pack")?.takeIf { it.length() > 0 }
    val arr = arrOf(j) ?: nested?.let { arrOf(it) } ?: return emptyList()
    val out = ArrayList<BrandSocialItem>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val role = socialText(o, "role", "piece").lowercase()
        val raw = socialText(o, "url", "media_url", "image_url")
        val url = normalizeMediaUrl(raw)
        val slides = parseSocialSlides(o)
        if (url.isBlank() && slides.isEmpty()) continue
        val labels = roleLabels(role)
        val destination = socialText(o, "destination")
        val known = brandDestinationById(destination)
        out += BrandSocialItem(
            role = role,
            destination = destination,
            labelAr = socialText(o, "label_ar", "label").ifBlank { labels.first },
            labelEn = socialText(o, "label_en").ifBlank { labels.second },
            width = o.optInt("width", known?.width ?: 0),
            height = o.optInt("height", known?.height ?: 0),
            url = url,
            format = socialText(o, "format").ifBlank { "png" },
            slides = slides,
        )
    }
    val order = listOf("avatar", "post", "story", "cover", "carousel")
    return out.sortedBy { order.indexOf(it.role).let { i -> if (i < 0) order.size else i } }
}

private data class SocialPackRun(val items: List<BrandSocialItem>, val refreshed: Boolean, val logoChanged: Boolean)

private suspend fun socialPackRequest(kitId: String, caption: String, offer: String, refresh: Boolean): SocialPackRun {
    val path = "/brand/kits/" + java.net.URLEncoder.encode(kitId, "UTF-8") + "/social-pack" + if (refresh) "?refresh=1" else ""
    val body = JSONObject()
    if (caption.isNotBlank()) body.put("caption", caption.trim().take(160))
    if (offer.isNotBlank()) body.put("offer", offer.trim().take(160))
    val res = Backend.v1(path, body)
    val meta = res.optJSONObject("pack")?.takeIf { it.length() > 0 }
        ?: res.optJSONObject("job")?.takeIf { it.length() > 0 } ?: res
    return SocialPackRun(
        parseSocialPack(res),
        res.optBoolean("refreshed") || meta.optBoolean("refreshed"),
        res.optBoolean("logo_changed") || meta.optBoolean("logo_changed"),
    )
}

private fun socialFileName(kitName: String, item: BrandSocialItem, index: Int): String {
    val base = (kitName + "-" + item.role).replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").trim('_').ifBlank { "brand-social-${index + 1}" }.take(60)
    return "$base.${item.format.ifBlank { "png" }}"
}

// ───────────────────────── Social pack sheet ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrandSocialPackSheet(kit: BrandKit, preview: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var caption by remember(kit.id) { mutableStateOf("") }
    var offer by remember(kit.id) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var items by remember(kit.id) { mutableStateOf(if (preview) brandSocialPackPreviewItems() else emptyList()) }
    var refreshed by remember(kit.id) { mutableStateOf(false) }
    var logoChanged by remember(kit.id) { mutableStateOf(false) }

    fun run(refresh: Boolean) {
        if (busy) return
        busy = true; err = null
        scope.launch {
            try {
                val res = socialPackRequest(kit.id, caption, offer, refresh)
                if (res.items.isEmpty()) {
                    err = bs("ما رجعت الباقة. جرّب مرة ثانية.", "The pack came back empty. Try again.")
                } else {
                    items = res.items; refreshed = res.refreshed; logoChanged = res.logoChanged
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiError) {
                // Per kit: a 404 means this kit is gone, not the route.
                // Only 405/501 hides the social-pack feature.
                if (brandRouteGone(e)) { BrandToolFlags.hideSocial(); onClose() }
                else err = brandKitSafeError(e, "الطقم غير موجود أو انتهت صلاحيته.", "This kit is gone or expired.")
            } catch (e: Exception) {
                err = brandKitSafeError(e, "ما قدرنا نجهّز الباقة.", "Couldn't build the pack.")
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
            Text(bs("باقة سوشيال", "Social pack"), color = W.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandKitMark(kit.logoUrl, kit.swatches, 34.dp)
                Text(kit.name, Modifier.padding(start = 8.dp), color = W.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            if (items.isEmpty()) {
                Text(
                    bs("بنجهّز صورة حساب، منشور، قصة، غلاف، وكاروسيل من نفس الطقم. إذا حبيت ضيف نص قصير أو عرض — وإذا خلّيته فاضي بنصمّم بدون شعار.",
                        "We build an avatar, post, story, cover and carousel from the kit. Add a short caption or offer if you want — leave it empty and the design goes without a slogan."),
                    color = W.zinc700, fontSize = 13.sp, lineHeight = 20.sp,
                )
                OutlinedTextField(
                    caption, { caption = it.take(160) }, singleLine = true,
                    label = { Text(bs("نص المنشور (اختياري)", "Caption (optional)"), fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth().testTag("brand-social-caption"),
                )
                OutlinedTextField(
                    offer, { offer = it.take(160) }, singleLine = true,
                    label = { Text(bs("عرض أو خصم (اختياري)", "Offer or discount (optional)"), fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth().testTag("brand-social-offer"),
                )
                WPill(bs("جهّز الباقة", "Build the pack"), primary = true, modifier = Modifier.fillMaxWidth().height(42.dp)) { run(false) }
            }

            if (busy) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = W.muted)
                Text(bs("عم نجهّز الباقة…", "Building the pack…"), Modifier.padding(start = 8.dp), color = W.muted, fontSize = 12.sp)
            }
            err?.let { Text(it, color = W.rose, fontSize = 12.sp, lineHeight = 18.sp) }

            if (items.isNotEmpty()) {
                if (logoChanged) Text(bs("تغيّر شعار الطقم — حدّث الباقة لتطلع بالشعار الجديد.", "The kit logo changed — refresh the pack to use the new logo."), color = W.amber700, fontSize = 12.sp)
                else if (refreshed) Text(bs("تحدّثت الباقة على شعار الطقم الحالي.", "The pack was rebuilt with the current kit logo."), color = W.muted, fontSize = 11.sp)
                items.forEachIndexed { idx, item -> BrandSocialCard(item, kit.name, idx) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WPill(bs("حدّث الباقة", "Refresh the pack"), primary = true, modifier = Modifier.weight(1f).height(40.dp)) { run(true) }
                    WPill(bs("باقة ثانية", "New pack"), primary = false, modifier = Modifier.weight(1f).height(40.dp)) {
                        if (!busy) { items = emptyList(); refreshed = false; logoChanged = false; err = null }
                    }
                }
                Text(bs("كل أصل بحجمه الدقيق، وبتقدر تنزّله من الزر.", "Every asset is at its exact size; download it with the button."), color = W.muted, fontSize = 11.sp, lineHeight = 17.sp)
            }
        }
    }
}

@Composable
private fun BrandSocialCard(item: BrandSocialItem, kitName: String, index: Int) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().najeEmptyCard(12.dp).padding(10.dp).testTag("brand-social-${item.role}")) {
        if (item.previewUrl.isNotBlank()) BrandPic(item.previewUrl, item.aspect, Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(item.label, Modifier.weight(1f), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            if (item.dimension.isNotBlank()) Text(item.dimension, color = W.muted, fontSize = 11.sp)
            if (item.url.isNotBlank()) WIconBtn(LuDownload, bs("تنزيل ${item.label}", "Download ${item.label}"), size = 30.dp, glyph = 16.dp) {
                brandDownload(ctx, item.url, socialFileName(kitName, item, index))
            }
        }
        if (item.slides.isNotEmpty()) {
            Text(bs("شرائح الكاروسيل", "Carousel slides"), Modifier.padding(top = 4.dp), color = W.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item.slides.forEach { slide ->
                    Column(Modifier.width(104.dp)) {
                        BrandPic(slide.url, slide.aspect, Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(bs("شريحة ${slide.index}", "Slide ${slide.index}"), Modifier.weight(1f), color = W.muted, fontSize = 10.sp)
                            WIconBtn(LuDownload, bs("تنزيل الشريحة", "Download slide"), size = 26.dp, glyph = 14.dp) {
                                brandDownload(ctx, slide.url, "${kitName.take(24)}-slide-${slide.index}.${slide.format.ifBlank { "png" }}")
                            }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── Kit picker ─────────────────────────

@Composable
internal fun BrandKitPickDialog(title: String, preview: Boolean = false, onClose: () -> Unit, onPick: (BrandKit) -> Unit) {
    val scope = rememberCoroutineScope()
    var kits by remember { mutableStateOf(if (preview) brandKitPreviewSamples() else emptyList()) }
    var loading by remember { mutableStateOf(!preview) }
    LaunchedEffect(Unit) {
        if (preview) return@LaunchedEffect
        kits = brandKitsForPicker()
        loading = false
    }
    AlertDialog(
        onDismissRequest = onClose, containerColor = W.canvas,
        title = { Text(title, color = W.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (loading) Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = W.muted)
                    Text(bs("عم نحمّل الطقوم…", "Loading kits…"), Modifier.padding(start = 8.dp), color = W.muted, fontSize = 12.sp)
                } else if (kits.isEmpty()) {
                    Text(bs("ما عندك طقم بعد. احفظ هوية أو استخرج طقم من طقومي.", "No kit yet. Save an identity or extract one in My kits."), color = W.muted, fontSize = 12.sp, lineHeight = 18.sp)
                } else {
                    kits.forEach { kit ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(W.elevated)
                                .border(1.dp, W.line, RoundedCornerShape(12.dp))
                                .clickable { onPick(kit) }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BrandKitMark(kit.logoUrl, kit.swatches, 30.dp)
                            Column(Modifier.padding(start = 8.dp).weight(1f)) {
                                Text(kit.name, color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (kit.isDefault) Text(bs("افتراضي", "Default"), color = W.terracotta, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            if (kit.swatches.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                kit.swatches.take(4).forEach { s -> Spacer(Modifier.size(10.dp).clip(CircleShape).background(brandSwatchColor(s.hex))) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton({ onClose() }) { Text(bs("إلغاء", "Cancel"), color = W.zinc700) } },
    )
}

// ───────────────────────── Brandify ─────────────────────────

@Composable
internal fun BrandifyChip(j: JSONObject, preview: Boolean, onTrack: ((String) -> Unit)?) {
    if (!BrandToolFlags.brandifyVisible(preview)) return
    if (j.optString("status") != "done") return
    val jobId = j.optString("id")
    if (jobId.isBlank()) return
    val scope = rememberCoroutineScope()
    var pick by remember(jobId) { mutableStateOf(false) }
    var busy by remember(jobId) { mutableStateOf(false) }
    var err by remember(jobId) { mutableStateOf<String?>(null) }

    BrandToolChip(LuWandSparkles, bs("خلّيه على هوّيتنا", "Apply our identity")) { pick = true }

    if (pick) BrandKitPickDialog(bs("اختار الطقم", "Pick a kit"), preview = preview, onClose = { pick = false }) { kit ->
        pick = false; busy = true; err = null
        scope.launch {
            try {
                val res = Backend.v1("/brand/brandify", JSONObject().put("job_id", jobId).put("kit_id", kit.id))
                val child = res.optString("job_id").ifBlank { res.optString("id") }.takeIf { it.isNotBlank() && it != "null" }
                if (child != null && onTrack != null) onTrack(child)
                else err = bs("ما رجع طلب جديد. جرّب مرة ثانية.", "No new job came back. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiError) {
                if (e.code == 404 || e.code == 405 || e.code == 501) BrandToolFlags.hideBrandify()
                else err = brandKitSafeError(e, "ما قدرنا نطبّق الهوية.", "Couldn't apply the identity.")
            } catch (e: Exception) {
                err = brandKitSafeError(e, "ما قدرنا نطبّق الهوية.", "Couldn't apply the identity.")
            } finally {
                busy = false
            }
        }
    }
    if (busy || err != null) BrandBusyDialog(
        label = if (err == null) bs("عم نطبّق الهوية…", "Applying the identity…") else bs("خلّيه على هوّيتنا", "Apply our identity"),
        error = err,
        onClose = { err = null },
    )
}

/** Brandify straight from the upload tray: needs an uploaded file id. */
@Composable
internal fun BrandifyTrayAction(attachments: List<Attachment>, preview: Boolean, onTrack: ((String) -> Unit)?) {
    if (!BrandToolFlags.brandifyVisible(preview)) return
    val fileId = attachments.firstOrNull { !it.loading && it.error == null && !it.fileId.isNullOrBlank() }?.fileId ?: return
    val scope = rememberCoroutineScope()
    var pick by remember(fileId) { mutableStateOf(false) }
    var busy by remember(fileId) { mutableStateOf(false) }
    var err by remember(fileId) { mutableStateOf<String?>(null) }

    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BrandToolChip(LuWandSparkles, bs("خلّيه على هوّيتنا", "Apply our identity")) { pick = true }
    }

    if (pick) BrandKitPickDialog(bs("اختار الطقم", "Pick a kit"), preview = preview, onClose = { pick = false }) { kit ->
        pick = false; busy = true; err = null
        scope.launch {
            try {
                val res = Backend.v1("/brand/brandify", JSONObject().put("file_id", fileId).put("kit_id", kit.id))
                val child = res.optString("job_id").ifBlank { res.optString("id") }.takeIf { it.isNotBlank() && it != "null" }
                if (child != null && onTrack != null) onTrack(child)
                else err = bs("ما رجع طلب جديد. جرّب مرة ثانية.", "No new job came back. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiError) {
                if (e.code == 404 || e.code == 405 || e.code == 501) BrandToolFlags.hideBrandify()
                else err = brandKitSafeError(e, "ما قدرنا نطبّق الهوية.", "Couldn't apply the identity.")
            } catch (e: Exception) {
                err = brandKitSafeError(e, "ما قدرنا نطبّق الهوية.", "Couldn't apply the identity.")
            } finally {
                busy = false
            }
        }
    }
    if (busy || err != null) BrandBusyDialog(
        label = if (err == null) bs("عم نطبّق الهوية…", "Applying the identity…") else bs("خلّيه على هوّيتنا", "Apply our identity"),
        error = err,
        onClose = { err = null },
    )
}

@Composable
private fun BrandBusyDialog(label: String, error: String?, onClose: () -> Unit) {
    Dialog(onDismissRequest = { if (error != null) onClose() }) {
        Column(
            Modifier.clip(RoundedCornerShape(18.dp)).background(W.canvas).border(1.dp, W.line, RoundedCornerShape(18.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (error == null) {
                CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 2.5.dp, color = W.terracotta)
                Text(label, color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            } else {
                Text(label, color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(error, color = W.rose, fontSize = 12.sp, lineHeight = 18.sp)
                WPill(bs("حسناً", "OK"), primary = true, modifier = Modifier.width(120.dp).height(36.dp)) { onClose() }
            }
        }
    }
}

// ───────────────────────── Result entry ─────────────────────────

/** The kit_id stamped on a finished job, if any ("null"/blank treated as absent). */
internal fun socialPackJobKitId(job: JSONObject): String? =
    job.optString("kit_id").takeIf { it.isNotBlank() && it != "null" }

/**
 * Resolves which kit a finished job's social pack must be built from.
 * The job's own kit_id always wins: a global [BrandApply.chipKit] applied to some
 * other result must never rebrand this (paid) pack with the wrong identity.
 * A deleted/unknown kit resolves to null so the caller falls back to manual picking.
 */
internal suspend fun resolveSocialPackKit(job: JSONObject, chipKit: BrandKit?): BrandKit? {
    val id = socialPackJobKitId(job) ?: return chipKit
    return brandKitById(id)
}

@Composable
internal fun BrandSocialPackChip(j: JSONObject, preview: Boolean) {
    if (j.optString("status") != "done") return
    val jobId = j.optString("id")
    if (jobId.isBlank()) return
    var pick by remember(jobId) { mutableStateOf(false) }
    var kit by remember(jobId) { mutableStateOf<BrandKit?>(null) }
    var open by remember(jobId) { mutableStateOf(preview && PreviewFlags.sub == "social") }

    LaunchedEffect(jobId, BrandKitFlags.revision) {
        if (preview) { kit = brandKitPreviewSamples().firstOrNull(); return@LaunchedEffect }
        // brandKitById is null-safe (deleted kits -> null, network failures -> null);
        // only coroutine cancellation propagates, which is normal teardown, not a crash.
        kit = resolveSocialPackKit(j, BrandApply.chipKit)
    }

    if (!preview && kit == null && !BrandKitFlags.kits) return
    BrandToolChip(LuLayers, bs("باقة سوشيال", "Social pack")) {
        if (kit != null) open = true else pick = true
    }
    if (open) {
        val k = kit
        if (k != null) BrandSocialPackSheet(k, preview) { open = false }
    }
    if (pick) BrandKitPickDialog(bs("اختار الطقم للباقة", "Pick the kit for the pack"), preview = preview, onClose = { pick = false }) { k ->
        kit = k; pick = false; open = true
    }
}
