package com.qelva.naje

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Port of web najeCv/PhotoBooth.tsx: local-only pixel work (4:5 headshot crop, studio grade, style grades). Same face — no AI, no upload. */
object Headshot {
    fun decode(dataUrl: String): Bitmap? = runCatching { val b = Base64.decode(dataUrl.substringAfter("base64,"), Base64.DEFAULT); BitmapFactory.decodeByteArray(b, 0, b.size) }.getOrNull()
    fun encode(b: Bitmap): String { val o = ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, 92, o); return "data:image/jpeg;base64," + Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP) }
    private fun clamp(n: Float, lo: Float, hi: Float) = max(lo, min(hi, n))

    /** cropToHeadshot: 720×900 around a focal point (0.5, 0.32). */
    fun crop(img: Bitmap, fx: Float = .5f, fy: Float = .32f): Bitmap { val w = 720; val h = 900; val dst = w.toFloat() / h
        val (sw, sh) = if (img.width.toFloat() / img.height > dst) img.height * dst to img.height.toFloat() else img.width.toFloat() to img.width / dst
        val sx = clamp(img.width * fx - sw / 2, 0f, max(0f, img.width - sw)); val sy = clamp(img.height * fy - sh / 2, 0f, max(0f, img.height - sh))
        return Bitmap.createScaledBitmap(Bitmap.createBitmap(img, sx.toInt(), sy.toInt(), sw.toInt().coerceAtMost(img.width - sx.toInt()), sh.toInt().coerceAtMost(img.height - sy.toInt())), w, h, true) }

    /** enhanceHeadshot: levels stretch + warm lift; soft studio backdrop at the edges when the corners are uniform. */
    fun enhance(src: Bitmap): Bitmap { val sc = min(1f, 900f / max(src.width, src.height)); val w = max(1, (src.width * sc).roundToInt()); val h = max(1, (src.height * sc).roundToInt())
        val b = Bitmap.createScaledBitmap(src, w, h, true).copy(Bitmap.Config.ARGB_8888, true); val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        fun s(x: Int, y: Int) = px[y * w + x].let { Triple((it shr 16) and 255, (it shr 8) and 255, it and 255) }
        val cs = listOf(s(8, 8), s(w - 9, 8), s(8, h - 9), s(w - 9, h - 9)); val avg = Triple(cs.sumOf { it.first } / 4f, cs.sumOf { it.second } / 4f, cs.sumOf { it.third } / 4f)
        val uniform = cs.all { kotlin.math.abs(it.first - avg.first) < 38 && kotlin.math.abs(it.second - avg.second) < 38 && kotlin.math.abs(it.third - avg.third) < 38 }
        var lo = 255f; var hi = 0f; for (p in px) { val y = ((p shr 16) and 255) * .3f + ((p shr 8) and 255) * .59f + (p and 255) * .11f; if (y < lo) lo = y; if (y > hi) hi = y }
        val span = max(1f, hi - lo)
        for (i in px.indices) { val p = px[i]; val x = i % w; val y = i / w
            var r = (((p shr 16) and 255) - lo) / span * 255; var g = (((p shr 8) and 255) - lo) / span * 255; var bl = ((p and 255) - lo) / span * 255
            r = min(255f, r * 1.06f + 8); g = min(255f, g * 1.02f + 4); bl = min(255f, bl * .96f)
            if (uniform) { val d = min(min(x, w - x), min(y, h - y)); if (d < 70) { val t = (1 - d / 70f) * .92f; r = r * (1 - t) + 236 * t; g = g * (1 - t) + 230 * t; bl = bl * (1 - t) + 220 * t } }
            px[i] = (0xFF shl 24) or (clamp(r, 0f, 255f).toInt() shl 16) or (clamp(g, 0f, 255f).toInt() shl 8) or clamp(bl, 0f, 255f).toInt() }
        b.setPixels(px, 0, w, 0, 0, w, h); return b }

    private data class G(val contrast: Float, val sat: Float, val warmth: Float, val lift: Float, val vignette: Float)
    private val GRADES = mapOf("corporate" to G(1.12f, .9f, -10f, 2f, .22f), "executive" to G(1.18f, .84f, 4f, -6f, .32f), "creative" to G(1.08f, 1.16f, 14f, 6f, .14f), "minimal" to G(.94f, .52f, 2f, 18f, .08f))
    val STYLES = listOf("natural") + GRADES.keys
    /** gradePhotoStyle: colour grade only. */
    fun grade(src: Bitmap, style: String): Bitmap { val g = GRADES[style] ?: return src; val w = src.width; val h = src.height
        val b = src.copy(Bitmap.Config.ARGB_8888, true); val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) { val p = px[i]; val x = i % w; val y = i / w
            var r = (((p shr 16) and 255) - 128) * g.contrast + 128 + g.lift + g.warmth; var gr = (((p shr 8) and 255) - 128) * g.contrast + 128 + g.lift; var bl = ((p and 255) - 128) * g.contrast + 128 + g.lift - g.warmth * .55f
            val l = r * .3f + gr * .59f + bl * .11f; r = l + (r - l) * g.sat; gr = l + (gr - l) * g.sat; bl = l + (bl - l) * g.sat
            val dx = x.toFloat() / w - .5f; val dy = y.toFloat() / h - .5f; val v = 1 - g.vignette * (dx * dx + dy * dy) * 2.8f
            px[i] = (0xFF shl 24) or (clamp(r * v, 0f, 255f).toInt() shl 16) or (clamp(gr * v, 0f, 255f).toInt() shl 8) or clamp(bl * v, 0f, 255f).toInt() }
        b.setPixels(px, 0, w, 0, 0, w, h); return b }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun PhotoBooth(cv: org.json.JSONObject, upd: ((org.json.JSONObject) -> Unit) -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); var busy by remember { mutableStateOf(false) }
    val photo = cv.optString("photo").takeIf { it.startsWith("data:") }; val style = cv.optString("photoStyle", "natural")
    var original by remember { mutableStateOf<Bitmap?>(null) }
    val bmp = remember(photo) { photo?.let { Headshot.decode(it) } }
    fun commit(b: Bitmap, enhanced: Boolean, st: String = style) { upd { it.put("photo", Headshot.encode(b)).put("photoEnhanced", enhanced).put("photoStyle", st) } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri ?: return@rememberLauncherForActivityResult
        scope.launch { busy = true; withContext(Dispatchers.Default) { ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }?.let { raw ->
            val c = withContext(Dispatchers.Default) { Headshot.crop(raw) }; original = c; commit(c, false, "natural") }; busy = false } }
    fun launchPhotoGallery() = pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(84.dp, 105.dp).clip(RoundedCornerShape(10.dp)).background(Raised).border(1.dp, Line, RoundedCornerShape(10.dp)).clickable { launchPhotoGallery() }, contentAlignment = Alignment.Center) {
            if (bmp != null) Image(bmp.asImageBitmap(), WebData.t(ctx, "cv.photo.alt"), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Outlined.AddAPhoto, null, tint = Muted); Text(WebData.t(ctx, "cv.photo.attach"), fontSize = 11.sp, color = Muted) }
            if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(WebData.t(ctx, "cv.photo.title"), fontWeight = FontWeight.SemiBold, color = Ink)
            Text(WebData.t(ctx, "cv.photo.hint"), fontSize = 12.sp, color = Muted, lineHeight = 17.sp)
            if (bmp != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip({ scope.launch { busy = true; val e = withContext(Dispatchers.Default) { Headshot.enhance(original ?: bmp) }; original = e; commit(Headshot.grade(e, style), true); busy = false } },
                    { Text(if (cv.optBoolean("photoEnhanced")) WebData.t(ctx, "cv.photo.enhanced") else WebData.t(ctx, "cv.photo.enhance")) })
                AssistChip({ launchPhotoGallery() }, { Text(WebData.t(ctx, "cv.photo.change")) })
                AssistChip({ original = null; upd { it.put("photo", org.json.JSONObject.NULL).put("photoEnhanced", false) } }, { Text(WebData.t(ctx, "cv.photo.remove")) }) }
        } }
    if (bmp != null) Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Headshot.STYLES.forEach { s -> FilterChip(style == s, { scope.launch { busy = true; val base = original ?: bmp; val g = withContext(Dispatchers.Default) { Headshot.grade(base, s) }
            if (original == null) original = base; commit(g, cv.optBoolean("photoEnhanced"), s); busy = false } }, { Text(WebData.t(ctx, "cv.photoStyle.$s", if (Lang.en) "Natural" else "طبيعي")) }) } }
    Text(WebData.t(ctx, "cv.photo.local"), fontSize = 11.sp, color = Muted.copy(alpha = .7f))
}
