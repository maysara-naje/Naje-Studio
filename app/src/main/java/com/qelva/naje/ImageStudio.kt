package com.qelva.naje

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.*

/** Filled from the image tools. The open chat copies it into the composer. */
object ImageEditDraft {
    var tick by mutableIntStateOf(0)
    var listening by mutableStateOf(false)
    private var pending: String? = null
    private var pendingAspect: String? = null
    private var aspectSet = false
    fun offer(text: String, ratio: String? = null) { pending = text.trim(); pendingAspect = ratio; aspectSet = true; tick++ }
    fun take(): String? { val t = pending; pending = null; return t?.takeIf { it.isNotBlank() } }
    fun takeAspect(): String? { if (!aspectSet) return null; aspectSet = false; val a = pendingAspect; pendingAspect = null; return a?.takeIf { it.isNotBlank() } }
}

/** The open composer (chat, build, or brand) picks up the note. */
@Composable fun CollectImageEdits(apply: (String) -> Unit) {
    DisposableEffect(Unit) { ImageEditDraft.listening = true; onDispose { ImageEditDraft.listening = false } }
    LaunchedEffect(ImageEditDraft.tick) {
        val t = ImageEditDraft.take() ?: return@LaunchedEffect
        apply(t)
        ComposerFocus.request()
    }
}

private enum class StudioMode { View, Remove, Draw, Edit }
private data class Mark(val pts: List<Offset>, val color: Color, val width: Float, val kind: String)

private val STUDIO_RATIOS = listOf(
    "1:1" to ("مربع" to "Square"),
    "3:4" to ("عمودي" to "Portrait"),
    "9:16" to ("قصة" to "Story"),
    "4:3" to ("أفقي" to "Landscape"),
    "16:9" to ("شاشة عريضة" to "Wide"),
)
private val DRAW_COLORS = listOf(
    Color(0xFFF5A524), Color(0xFFE5484D), Color(0xFFB0B0B0), Color(0xFF111111), Color.White, Color(0xFF3B82F6),
)
private val SHAPES = listOf("circle", "square", "arrow", "line", "heart", "star", "diamond", "triangle")

/** Full-screen image tools: look, mark a region to remove, reframe, draw, or describe an edit. */
@Composable fun ImageStudio(url: String, dismiss: () -> Unit, onVote: ((String) -> Unit)? = null, voted: String? = null, fav: Boolean? = null, onFav: (() -> Unit)? = null) {
    val normUrl = remember(url) { normalizeMediaUrl(url) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = androidx.compose.ui.platform.LocalView.current
    val edit = LocalImageEdit.current
    var mode by remember { mutableStateOf(StudioMode.View) }
    var more by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    val marks = remember { mutableStateListOf<Mark>() }
    val redo = remember { mutableStateListOf<Mark>() }
    var brush by remember { mutableFloatStateOf(42f) }
    var color by remember { mutableStateOf(Color.White) }
    var kind by remember { mutableStateOf("free") }
    var shapesOpen by remember { mutableStateOf(false) }
    var aspect by remember { mutableStateOf<String?>(null) }
    var aspectOpen by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    val pins = remember { mutableStateListOf<Offset>() }
    var box by remember { mutableStateOf(IntSize.Zero) }
    var intrinsic by remember { mutableStateOf(Size.Unspecified) }
    val en = Lang.en
    fun t(ar: String, e: String) = if (en) e else ar
    fun clearMarks() { marks.clear(); redo.clear() }
    fun nearestRatio(): String? {
        if (!intrinsic.isSpecified || intrinsic.height < 1f) return null
        val r = intrinsic.width / intrinsic.height
        return listOf("1:1" to 1f, "3:4" to .75f, "9:16" to 9f / 16f, "4:3" to 4f / 3f, "16:9" to 16f / 9f).minBy { abs(it.second - r) }.first
    }
    fun canSendEdit() = edit != null || ImageEditDraft.listening
    fun commit(mask: String?, text: String, ratio: String?) {
        if (!canSendEdit()) {
            android.widget.Toast.makeText(ctx, t("هاي الأدوات بتشتغل على صورة داخل المحادثة.", "These tools work on an image inside a chat."), android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        edit?.invoke(url, mask)
        ImageEditDraft.offer(text, ratio)
        dismiss()
    }
    fun fit(): Rect {
        if (intrinsic == Size.Unspecified || box.width == 0) return Rect(0f, 0f, box.width.toFloat(), box.height.toFloat())
        val sc = min(box.width / intrinsic.width, box.height / intrinsic.height)
        val w = intrinsic.width * sc; val h = intrinsic.height * sc
        return Rect((box.width - w) / 2f, (box.height - h) / 2f, (box.width + w) / 2f, (box.height + h) / 2f)
    }
    fun saveDraw() {
        Haptic.confirm(view)
        scope.launch {
            val ok = withContext(Dispatchers.Default) { saveDrawing(ctx, url, marks.toList(), fit(), intrinsic) }
            if (!ok) android.widget.Toast.makeText(ctx, t("ما قدرنا نحفظ الرسم", "Couldn't save the drawing"), android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val drawing = mode == StudioMode.Remove || mode == StudioMode.Draw
    val drawKind = if (mode == StudioMode.Remove) "free" else kind
    val drawColor = if (mode == StudioMode.Remove) Color(0x803B82F6) else color
    var finger by remember { mutableStateOf<Offset?>(null) }
    val keep = nearestRatio()
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (mode == StudioMode.Edit) EditPane(url, note, { note = it }, pins, { pins.add(it); Haptic.tick(view) }, { if (pins.isNotEmpty()) { pins.removeAt(pins.lastIndex); Haptic.tick(view) } }, ::t)
            else Box(Modifier.fillMaxSize().padding(top = 92.dp, bottom = if (mode == StudioMode.View) 128.dp else 150.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxSize().onSizeChanged { box = it }, contentAlignment = Alignment.Center) {
                    var imgFailed by remember(normUrl) { mutableStateOf(false) }
                    var imgTick by remember(normUrl) { mutableIntStateOf(0) }
                    if (imgFailed) {
                        Column(
                            Modifier.clickable { imgFailed = false; imgTick++ }.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(Icons.Outlined.Refresh, t("إعادة المحاولة", "Retry"), tint = Color.White, modifier = Modifier.size(32.dp))
                            Text(t("تعذّر تحميل الصورة — اضغط لإعادة المحاولة", "Couldn't load image — tap to retry"), color = Color.White.copy(alpha = .85f), fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    } else key(imgTick) {
                        coil.compose.SubcomposeAsyncImage(
                            model = imageModel(normUrl, px = 1600, crossfade = false),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)),
                            contentScale = ContentScale.Fit,
                            loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp) } },
                            onSuccess = { intrinsic = it.painter.intrinsicSize },
                            onError = { imgFailed = true },
                        )
                    }
                    if (drawing || marks.isNotEmpty() || finger != null) Canvas(Modifier.fillMaxSize().then(if (drawing) Modifier.pointerInput(drawKind, brush, drawColor) {
                        detectDragGestures(
                            onDragStart = { p -> finger = p; redo.clear(); marks.add(Mark(listOf(p), drawColor, brush, drawKind)) },
                            onDragEnd = { finger = null },
                            onDragCancel = { finger = null },
                            onDrag = { ch, _ -> finger = ch.position
                                val last = marks.lastOrNull() ?: return@detectDragGestures
                                val pts = if (drawKind == "free" || drawKind == "eraser") last.pts + ch.position else listOf(last.pts.first(), ch.position)
                                marks[marks.lastIndex] = last.copy(pts = pts) },
                        )
                    } else Modifier)) {
                        marks.forEach { drawMark(it, mode == StudioMode.Remove) }
                        finger?.let { p ->
                            drawCircle(Color.White.copy(alpha = .16f), brush / 2f, p)
                            drawCircle(Color.White.copy(alpha = .9f), brush / 2f, p, style = Stroke(width = 1.6f))
                        }
                    }
                    if (mode == StudioMode.View && aspect != null) Canvas(Modifier.fillMaxSize()) {
                        val c = cropOf(aspect!!, fit())
                        val dim = Color.Black.copy(alpha = .55f)
                        drawRect(dim, Offset(0f, 0f), Size(size.width, c.top.coerceAtLeast(0f)))
                        drawRect(dim, Offset(0f, c.bottom), Size(size.width, (size.height - c.bottom).coerceAtLeast(0f)))
                        drawRect(dim, Offset(0f, c.top), Size(c.left.coerceAtLeast(0f), c.height))
                        drawRect(dim, Offset(c.right, c.top), Size((size.width - c.right).coerceAtLeast(0f), c.height))
                        drawRect(Color.White, Offset(c.left, c.top), Size(c.width, c.height), style = Stroke(width = 2.2f))
                        val hair = Color.White.copy(alpha = .28f)
                        for (i in 1..2) {
                            drawLine(hair, Offset(c.left + c.width * i / 3f, c.top), Offset(c.left + c.width * i / 3f, c.bottom), 1f)
                            drawLine(hair, Offset(c.left, c.top + c.height * i / 3f), Offset(c.right, c.top + c.height * i / 3f), 1f)
                        }
                        val tag = android.graphics.Paint()
                        tag.color = android.graphics.Color.WHITE
                        tag.textAlign = android.graphics.Paint.Align.CENTER
                        tag.textSize = 13.sp.toPx()
                        tag.isAntiAlias = true
                        tag.isFakeBoldText = true
                        drawContext.canvas.nativeCanvas.drawText(aspect!!, c.center.x, (c.top + 22.dp.toPx()).coerceAtMost(c.bottom - 8f), tag)
                    }
                    if (mode == StudioMode.Draw || mode == StudioMode.Remove) BrushRail(brush, { brush = it }, Modifier.align(Alignment.CenterEnd).padding(end = 6.dp))
                }
            }
            androidx.compose.animation.AnimatedVisibility(mode == StudioMode.Draw && shapesOpen, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 68.dp).padding(horizontal = 16.dp),
                enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)) + androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(200)) { -it / 5 },
                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120))) {
                ShapesPanel(kind, { kind = it; Haptic.tick(view) }, Modifier.fillMaxWidth())
            }
            StudioTop(mode, marks.isNotEmpty() || aspect != null || (mode == StudioMode.Edit && (note.isNotBlank() || pins.isNotEmpty())),
                onClose = {
                    when (mode) {
                        StudioMode.View -> if (aspectOpen) { aspectOpen = false; aspect = null } else dismiss()
                        else -> { mode = StudioMode.View; clearMarks(); aspect = null; shapesOpen = false }
                    }
                },
                onSend = {
                    when (mode) {
                        StudioMode.Remove -> scope.launch {
                            Haptic.confirm(view)
                            val mask = withContext(Dispatchers.Default) { maskPng(marks, fit(), intrinsic) }
                            commit(mask, t("أزل المنطقة المحددة وكمّل الخلفية بشكل طبيعي، بدون ما تغيّر باقي الصورة.", "Remove the marked region and fill the background naturally. Leave the rest of the image unchanged."), keep)
                        }
                        StudioMode.Edit -> {
                            Haptic.confirm(view)
                            val pinsNote = if (pins.isEmpty()) "" else "\n" + t("ملاحظات على الصورة: ${pins.size} نقاط.", "Notes on the image: ${pins.size} pins.")
                            commit(null, (note.ifBlank { t("عدّل الصورة حسب الملاحظات.", "Edit the image from the notes.") }) + pinsNote, keep)
                        }
                        else -> aspect?.let { r ->
                            Haptic.confirm(view)
                            val label = STUDIO_RATIOS.first { it.first == r }.second.let { if (en) it.second else it.first }
                            commit(null, t("أعد تأطير الصورة بنسبة $r ($label) مع الإبقاء على الأشخاص والمحتوى المهم.", "Reframe the image to $r ($label), keeping the people and the important content."), r)
                        }
                    }
                },
                onShare = {
                    ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, normUrl), t("مشاركة", "Share")))
                },
                onDownload = { if (normUrl.startsWith("file://")) saveToDownloads(ctx, normUrl) else download(ctx, normUrl) },
                onMore = { more = true },
                onSave = { saveDraw() },
                drawKind = kind, shapesOpen = shapesOpen, onDrawKind = { kind = it; if (it != "shapes") shapesOpen = false }, onToggleShapes = { shapesOpen = !shapesOpen },
                t = ::t,
            )
            if (mode == StudioMode.View) ToolRow(Modifier.align(Alignment.BottomCenter), if (aspectOpen) "resize" else null) { id ->
                Haptic.tick(view)
                when (id) {
                    "resize" -> aspectOpen = !aspectOpen
                    else -> {
                        aspectOpen = false; aspect = null; clearMarks(); shapesOpen = false
                        mode = when (id) { "remove" -> StudioMode.Remove; "draw" -> StudioMode.Draw; else -> StudioMode.Edit }
                    }
                }
            }
            if (mode == StudioMode.Remove && marks.isEmpty()) Text(t("ارسم على الصورة لتحديد المنطقة المراد إزالتها", "Draw on the image to mark what should go"),
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 28.dp, start = 24.dp, end = 24.dp), color = Color.White.copy(alpha = .9f), fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            androidx.compose.animation.AnimatedVisibility(aspectOpen && mode == StudioMode.View, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 112.dp),
                enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)) + androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(220)) { it / 4 },
                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120))) {
                AspectMenu(aspect, Modifier) { aspect = it; Haptic.segment(view) }
            }
            if (mode == StudioMode.Draw) ColorRow(color, { color = it; Haptic.tick(view) }, marks.isNotEmpty(), { if (marks.isNotEmpty()) { redo.add(marks.removeAt(marks.lastIndex)); Haptic.tick(view) } }, Modifier.align(Alignment.BottomCenter))
            if (drawing && mode != StudioMode.Draw) UndoPair(marks.isNotEmpty(), redo.isNotEmpty(),
                { if (marks.isNotEmpty()) { redo.add(marks.removeAt(marks.lastIndex)); Haptic.tick(view) } },
                { if (redo.isNotEmpty()) { marks.add(redo.removeAt(redo.lastIndex)); Haptic.tick(view) } },
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 78.dp))
            androidx.compose.animation.AnimatedVisibility(more, Modifier.fillMaxSize(), enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(140)), exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(100))) {
                MoreCard(voted, fav, onVote, onFav, { more = false; help = true }, { more = false }, ::t)
            }
            if (help) HelpCard({ help = false }, ::t)
        }
        }
    }
}

@Composable private fun StudioTop(mode: StudioMode, canSend: Boolean, onClose: () -> Unit, onSend: () -> Unit, onShare: () -> Unit, onDownload: () -> Unit, onMore: () -> Unit, onSave: () -> Unit, drawKind: String, shapesOpen: Boolean, onDrawKind: (String) -> Unit, onToggleShapes: () -> Unit, t: (String, String) -> String) {
    val sendNow = canSend && mode != StudioMode.Draw
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 52.dp)) {
        Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
            if (mode == StudioMode.Draw) Box(Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xFF2A2A2A)).pressScale(.96f).clickable(onClick = onSave).heightIn(min = 40.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text(t("حفظ", "Save"), color = Color.White, fontSize = 15.sp)
            } else if (sendNow) Box(Modifier.clip(RoundedCornerShape(24.dp)).background(Color.White).pressScale(.96f).clickable(onClick = onSend).heightIn(min = 44.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                Text(t("إرسال", "Send"), color = Color.Black, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            } else if (mode == StudioMode.View) {
                Box(Modifier.clip(RoundedCornerShape(24.dp)).background(Color.White).pressScale(.96f).clickable(onClick = onShare).heightIn(min = 44.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text(t("مشاركة", "Share"), color = Color.Black, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
                Spacer(Modifier.width(8.dp))
                CircleBtn(onDownload) { Icon(Icons.Outlined.Download, t("تنزيل", "Download"), tint = Color.White) }
                Spacer(Modifier.width(8.dp))
                CircleBtn(onMore) { Icon(Icons.Outlined.MoreVert, t("المزيد", "More"), tint = Color.White) }
            }
        }
        if (mode == StudioMode.Draw) Row(Modifier.align(Alignment.Center).clip(RoundedCornerShape(28.dp)).background(Color(0xFF2A2A2A)).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            ToolMini(Icons.Outlined.AutoFixOff, drawKind == "eraser") { onDrawKind("eraser") }
            Spacer(Modifier.width(2.dp))
            ToolMini(Icons.Outlined.Category, shapesOpen) { onToggleShapes() }
            Spacer(Modifier.width(2.dp))
            ToolMini(Icons.Outlined.Draw, drawKind == "free") { onDrawKind("free") }
        } else if (!sendNow && mode != StudioMode.View) Text(when (mode) {
            StudioMode.Remove -> t("إزالة منطقة", "Remove a region")
            StudioMode.Edit -> t("تعديل الصورة", "Edit image")
            else -> ""
        }, Modifier.align(Alignment.Center), color = Color.White, fontSize = 18.sp)
        CircleBtn(onClose, Modifier.align(Alignment.CenterEnd)) { Icon(if (mode == StudioMode.View) Icons.Outlined.Close else Icons.AutoMirrored.Outlined.ArrowForward, t("رجوع", "Back"), tint = Color.White) }
    }
}

@Composable private fun CircleBtn(onClick: () -> Unit, modifier: Modifier = Modifier, icon: @Composable () -> Unit) =
    Box(modifier.pressScale(.92f).size(44.dp).clip(CircleShape).background(Color(0xFF2C2C2E)).clickable(onClick = onClick), contentAlignment = Alignment.Center) { icon() }

@Composable private fun ToolRow(mod: Modifier, active: String?, pick: (String) -> Unit) {
    val en = Lang.en
    Row(mod.fillMaxWidth().navigationBarsPadding().padding(bottom = 18.dp, start = 12.dp, end = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf("remove" to (Icons.Outlined.AutoFixOff to (if (en) "Remove" else "إزالة")),
            "resize" to (Icons.Outlined.Crop to (if (en) "Resize" else "تغيير الحجم")),
            "draw" to (Icons.Outlined.Draw to (if (en) "Draw" else "رسم")),
            "edit" to (Icons.Outlined.AddComment to (if (en) "Edit" else "تعديل"))).forEach { (id, pair) ->
            val on = active == id
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.pressScale(.94f).clickable { pick(id) }.padding(6.dp)) {
                Box(Modifier.size(52.dp).clip(CircleShape).background(if (on) Color(0xFF3A3A3C) else Color(0xFF2C2C2E)).border(if (on) 1.5.dp else 0.dp, Color.White.copy(alpha = .8f), CircleShape), contentAlignment = Alignment.Center) { Icon(pair.first, pair.second, tint = Color.White, modifier = Modifier.size(22.dp)) }
                Text(pair.second, color = Color.White, fontSize = 12.sp, fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable private fun AspectMenu(sel: String?, mod: Modifier, pick: (String) -> Unit) {
    Column(mod.padding(horizontal = 28.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xF22A2A2A)).padding(vertical = 8.dp)) {
        STUDIO_RATIOS.forEach { (id, names) ->
            val on = sel == id
            Row(Modifier.fillMaxWidth().clickable { pick(id) }.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text((if (Lang.en) names.second else names.first) + "  " + id, Modifier.weight(1f), color = Color.White, fontSize = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.size(22.dp).border(1.5.dp, Color.White, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
                    if (on) Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(Color.White))
                }
            }
        }
    }
}

@Composable private fun UndoPair(canUndo: Boolean, canRedo: Boolean, undo: () -> Unit, redo: () -> Unit, mod: Modifier) {
    Row(mod, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        CircleBtn(undo) { Icon(Icons.Outlined.Undo, null, tint = if (canUndo) Color.White else Color.White.copy(alpha = .35f)) }
        CircleBtn(redo) { Icon(Icons.Outlined.Redo, null, tint = if (canRedo) Color.White else Color.White.copy(alpha = .35f)) }
    }
}

@Composable private fun BrushRail(value: Float, onChange: (Float) -> Unit, mod: Modifier) {
    val frac = ((value - 8f) / (72f - 8f)).coerceIn(0f, 1f)
    val y by androidx.compose.animation.core.animateDpAsState((frac * 112f).dp, androidx.compose.animation.core.spring(dampingRatio = .78f, stiffness = 700f), label = "brush")
    Box(mod.width(36.dp).height(160.dp).pointerInput(Unit) {
        detectDragGestures { ch, _ ->
            val y = ch.position.y.coerceIn(0f, size.height.toFloat())
            onChange(8f + (1f - y / size.height) * 64f)
        }
    }, contentAlignment = Alignment.Center) {
        Box(Modifier.width(2.dp).height(140.dp).background(Color.White.copy(alpha = .7f)))
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = y).size((16f + frac * 16f).dp).clip(CircleShape).background(Color.White))
    }
}

@Composable private fun ShapesPanel(kind: String, onKind: (String) -> Unit, mod: Modifier) {
    Column(mod.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xF22A2A2A)).padding(12.dp)) {
        SHAPES.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { id ->
                    val on = kind == id
                    Box(Modifier.size(48.dp).pressScale(.92f).clip(RoundedCornerShape(14.dp)).background(if (on) Color(0xFF3A3A3C) else Color.Transparent).clickable { onKind(id) }, contentAlignment = Alignment.Center) {
                        Icon(shapeIcon(id), id, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

@Composable private fun ColorRow(color: Color, onColor: (Color) -> Unit, canUndo: Boolean, onUndo: () -> Unit, mod: Modifier) {
    Row(mod.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
        CircleBtn(onUndo) { Icon(Icons.Outlined.Undo, null, tint = if (canUndo) Color.White else Color.White.copy(alpha = .35f)) }
        listOf(Color(0xFFF5A524), Color(0xFFE5484D), Color(0xFFB0B0B0), Color(0xFF1A1A1A), Color.White).forEach { c ->
            val on = color == c
            Box(Modifier.size(if (on) 34.dp else 28.dp).pressScale(.9f).clip(CircleShape).background(c).border(if (on) 2.dp else if (c == Color.White) 1.dp else 0.dp, if (on) Color.White else Color.White.copy(alpha = .35f), CircleShape).clickable { onColor(c) })
        }
        Box(Modifier.size(32.dp).clip(CircleShape).border(if (color == Color(0xFF7C5CFF)) 2.dp else 0.dp, Color.White, CircleShape).background(androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Red))).clickable { onColor(Color(0xFF7C5CFF)) })
    }
}

@Composable private fun ToolMini(icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, go: () -> Unit) =
    Box(Modifier.pressScale(.9f).size(44.dp).clip(CircleShape).background(if (on) Color(0xFF3A3A3C) else Color(0xFF2C2C2E)).clickable(onClick = go), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
    }

@Composable private fun EditPane(url: String, note: String, onNote: (String) -> Unit, pins: List<Offset>, addPin: (Offset) -> Unit, undoPin: () -> Unit, t: (String, String) -> String) {
    val ctx = LocalContext.current
    val speech = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { res ->
        res.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { said ->
            onNote(if (note.isBlank()) said else note.trimEnd() + " " + said)
        }
    }
    Column(Modifier.fillMaxSize().padding(top = 88.dp, bottom = 8.dp).imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.padding(horizontal = 28.dp).fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(18.dp)).pointerInput(Unit) { detectTapGestures { addPin(it) } }) {
            AsyncImage(imageModel(url), null, Modifier.fillMaxWidth().heightIn(max = 220.dp), contentScale = ContentScale.Fit)
            Canvas(Modifier.matchParentSize()) {
                val paint = android.graphics.Paint().apply { color = android.graphics.Color.parseColor("#1D4ED8"); textAlign = android.graphics.Paint.Align.CENTER; textSize = 11.sp.toPx(); isFakeBoldText = true; isAntiAlias = true }
                pins.forEachIndexed { i, p ->
                    drawCircle(Color(0xFF3B82F6), 13.dp.toPx(), p)
                    drawCircle(Color.White, 10.dp.toPx(), p)
                    drawContext.canvas.nativeCanvas.drawText("${i + 1}", p.x, p.y + 4.dp.toPx(), paint)
                }
            }
        }
        Text(t("اضغط على الصورة لإضافة ملاحظات تعديل دقيقة", "Tap the image to drop a precise edit note"), color = Color.White.copy(alpha = .85f), fontSize = 14.sp, modifier = Modifier.padding(top = 18.dp, start = 28.dp, end = 28.dp))
        if (pins.isNotEmpty()) TextButton(undoPin) { Text(t("تراجع عن آخر نقطة", "Undo last pin"), color = Color.White) }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFF2C2C2E)).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({
                val i = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, if (Lang.en) "en" else "ar")
                runCatching { speech.launch(i) }
            }) { Icon(Icons.Outlined.Mic, null, tint = Color.White) }
            androidx.compose.foundation.text.BasicTextField(note, onNote, Modifier.weight(1f).padding(vertical = 12.dp),
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 16.sp, textAlign = if (Lang.en) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.End),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White)) { inner ->
                Box(Modifier.fillMaxWidth()) { if (note.isEmpty()) Text(t("صف التعديلات العامة", "Describe the overall edits"), color = Color.White.copy(alpha = .45f), fontSize = 16.sp, textAlign = if (Lang.en) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.fillMaxWidth()); inner() }
            }
        }
    }
}

@Composable private fun MoreCard(voted: String?, fav: Boolean?, onVote: ((String) -> Unit)?, onFav: (() -> Unit)?, onHelp: () -> Unit, close: () -> Unit, t: (String, String) -> String) {
    Box(Modifier.fillMaxSize().clickable(onClick = close)) {
        Column(Modifier.padding(top = 72.dp, start = 24.dp, end = 24.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xF22A2A2A)).padding(vertical = 8.dp)) {
            if (onVote != null) {
                MoreRow(Icons.Outlined.ThumbUp, t("رد جيد", "Good"), voted == "up") { onVote("up"); close() }
                MoreRow(Icons.Outlined.ThumbDown, t("رد سيئ", "Bad"), voted == "down") { onVote("down"); close() }
                HorizontalDivider(color = Color.White.copy(alpha = .12f))
            }
            if (onFav != null) MoreRow(Icons.Outlined.BookmarkBorder, t("إضافة إلى المفضلة", "Add to saved"), fav == true) { onFav(); close() }
            MoreRow(Icons.Outlined.HelpOutline, t("تعرف على المزيد", "About these tools"), false, onHelp)
        }
    }
}

@Composable private fun MoreRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, go: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = go).padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Color.White, fontSize = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.End)
        Spacer(Modifier.width(12.dp))
        Icon(icon, null, tint = if (on) Color(0xFF7CB7FF) else Color.White)
    }

@Composable private fun HelpCard(close: () -> Unit, t: (String, String) -> String) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .45f)).clickable(onClick = close), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(28.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF1C1C1E)).padding(18.dp)) {
            Text(t("أدوات الصورة", "Image tools"), color = Color.White, fontSize = 16.sp)
            Text(t("إزالة: ارسم على اللي بدك يروح، وبعدين إرسال. تغيير الحجم بيغيّر المقاس ويحافظ على الموضوع. الرسم بينحفظ على جهازك. التعديل بيوصل لناجي كملاحظة.",
                "Remove: draw over what should go, then send. Resize changes the frame and keeps the subject. Drawing is saved on this phone. Edit sends your note to Naje."),
                color = Color.White.copy(alpha = .85f), fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMark(m: Mark, remove: Boolean) {
    if (m.pts.isEmpty()) return
    val erase = m.kind == "eraser"
    val c = if (erase) Color.Black.copy(alpha = .55f) else m.color
    if (m.kind == "free" || erase) {
        if (remove && m.pts.size > 2) {
            val path = Path().apply { moveTo(m.pts.first().x, m.pts.first().y); m.pts.drop(1).forEach { lineTo(it.x, it.y) }; close() }
            drawPath(path, Color(0x663B82F6L))
            drawPath(path, Color.White, style = Stroke(width = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
        }
        for (i in 1 until m.pts.size) drawLine(c, m.pts[i - 1], m.pts[i], m.width, cap = StrokeCap.Round)
        if (m.pts.size == 1) drawCircle(c, m.width / 2f, m.pts[0])
        return
    }
    val a = m.pts.first(); val b = m.pts.getOrElse(1) { a }
    val stroke = Stroke(width = m.width.coerceAtMost(8f), cap = StrokeCap.Round)
    when (m.kind) {
        "line" -> drawLine(c, a, b, m.width.coerceAtMost(8f), cap = StrokeCap.Round)
        "arrow" -> { drawLine(c, a, b, m.width.coerceAtMost(8f), cap = StrokeCap.Round); arrowHead(c, a, b) }
        "circle" -> drawOval(c, topLeft = Offset(min(a.x, b.x), min(a.y, b.y)), size = Size(abs(b.x - a.x), abs(b.y - a.y)), style = stroke)
        "square" -> drawRect(c, topLeft = Offset(min(a.x, b.x), min(a.y, b.y)), size = Size(abs(b.x - a.x), abs(b.y - a.y)), style = stroke)
        else -> drawPath(shapePath(m.kind, a, b), c, style = stroke)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.arrowHead(c: Color, a: Offset, b: Offset) {
    val ang = atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())
    val len = 18.0
    val p1 = Offset((b.x - len * cos(ang - 0.45)).toFloat(), (b.y - len * sin(ang - 0.45)).toFloat())
    val p2 = Offset((b.x - len * cos(ang + 0.45)).toFloat(), (b.y - len * sin(ang + 0.45)).toFloat())
    drawLine(c, b, p1, 4f, cap = StrokeCap.Round); drawLine(c, b, p2, 4f, cap = StrokeCap.Round)
}

private fun shapePath(kind: String, a: Offset, b: Offset): Path {
    val l = min(a.x, b.x); val t = min(a.y, b.y); val r = max(a.x, b.x); val bot = max(a.y, b.y)
    val w = (r - l).coerceAtLeast(8f); val h = (bot - t).coerceAtLeast(8f)
    val cx = (l + r) / 2f; val cy = (t + bot) / 2f
    return Path().apply {
        when (kind) {
            "diamond" -> { moveTo(cx, t); lineTo(r, cy); lineTo(cx, bot); lineTo(l, cy); close() }
            "triangle" -> { moveTo(cx, t); lineTo(r, bot); lineTo(l, bot); close() }
            "star" -> {
                val pts = (0 until 10).map { i ->
                    val ang = Math.PI / 2 + i * Math.PI / 5
                    val rad = if (i % 2 == 0) min(w, h) / 2f else min(w, h) / 4.2f
                    Offset(cx + (rad * cos(ang)).toFloat(), cy - (rad * sin(ang)).toFloat())
                }
                moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) }; close()
            }
            else -> { // heart
                moveTo(cx, bot - h * .15f)
                cubicTo(l - w * .05f, cy, l + w * .1f, t, cx, t + h * .28f)
                cubicTo(r - w * .1f, t, r + w * .05f, cy, cx, bot - h * .15f)
                close()
            }
        }
    }
}

private fun shapeIcon(id: String) = when (id) {
    "circle" -> Icons.Outlined.Circle
    "square" -> Icons.Outlined.CropSquare
    "arrow" -> Icons.Outlined.NorthEast
    "line" -> Icons.Outlined.ShowChart
    "heart" -> Icons.Outlined.FavoriteBorder
    "star" -> Icons.Outlined.StarBorder
    "diamond" -> Icons.Outlined.Diamond
    else -> Icons.Outlined.ChangeHistory
}

private fun cropOf(ratio: String, fit: Rect): Rect {
    val (rw, rh) = when (ratio) { "3:4" -> 3f to 4f; "9:16" -> 9f to 16f; "4:3" -> 4f to 3f; "16:9" -> 16f to 9f; else -> 1f to 1f }
    val target = rw / rh
    val (cw, ch) = if (fit.height < 1f || fit.width / fit.height > target) (fit.height * target) to fit.height else fit.width to (fit.width / target)
    val l = fit.left + (fit.width - cw) / 2f
    val t = fit.top + (fit.height - ch) / 2f
    return Rect(l, t, l + cw, t + ch)
}

/** Uniform downscale for the remove-mask canvas: one scale for both axes so the mask keeps the source aspect ratio (max side 1600px, never upscales). Any bad dimension falls back to a 64x64 canvas wholesale. */
internal fun maskSizeFor(srcW: Float, srcH: Float, maxSide: Int = 1600): Pair<Int, Int> {
    if (!srcW.isFinite() || !srcH.isFinite() || srcW <= 0f || srcH <= 0f) return 64 to 64
    val s = min(maxSide / srcW, maxSide / srcH).coerceAtMost(1f).takeIf { it.isFinite() && it > 0f } ?: 1f
    return (srcW * s).toInt().coerceIn(1, maxSide) to (srcH * s).toInt().coerceIn(1, maxSide)
}

private fun maskPng(marks: List<Mark>, fit: Rect, intrinsic: Size): String? {
    if (marks.isEmpty() || fit.width < 2f) return null
    // One uniform scale (not per-axis clamps): independent 1600px clamps turn e.g. 3000x2000 into a square canvas.
    val srcW = if (intrinsic.isSpecified) intrinsic.width else fit.width
    val srcH = if (intrinsic.isSpecified) intrinsic.height else fit.height
    val (iw, ih) = maskSizeFor(srcW, srcH)
    val bmp = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawColor(android.graphics.Color.BLACK)
    // Uniform scale keeps x and y mapping identical, so mask strokes land on the right pixels.
    val k = iw / fit.width
    val p = Paint().apply { color = android.graphics.Color.WHITE; strokeCap = Paint.Cap.ROUND; isAntiAlias = true; style = Paint.Style.STROKE }
    marks.filter { it.kind != "eraser" }.forEach { m ->
        p.strokeWidth = m.width * k
        val pts = m.pts.map { ((it.x - fit.left) * k) to ((it.y - fit.top) * k) }
        if (pts.size == 1) c.drawCircle(pts[0].first, pts[0].second, m.width * k / 2f, Paint(p).apply { style = Paint.Style.FILL })
        val path = AndroidPath()
        pts.forEachIndexed { i, pt -> if (i == 0) path.moveTo(pt.first, pt.second) else path.lineTo(pt.first, pt.second) }
        if (pts.size > 2) path.close()
        if (pts.size > 2) c.drawPath(path, Paint(p).apply { style = Paint.Style.FILL })
        c.drawPath(path, p)
    }
    val out = java.io.ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
    bmp.recycle()
    return android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
}

private suspend fun saveDrawing(ctx: android.content.Context, url: String, marks: List<Mark>, fit: Rect, intrinsic: Size): Boolean = try {
    val req = ImageRequest.Builder(ctx).data(if (url.startsWith("data:")) android.util.Base64.decode(url.substringAfter(","), android.util.Base64.DEFAULT) else url).allowHardware(false).build()
    val res = ctx.imageLoader.execute(req) as? SuccessResult ?: return false
    val src = (res.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap ?: return false
    val bmp = src.copy(Bitmap.Config.ARGB_8888, true)
    val c = android.graphics.Canvas(bmp)
    val k = bmp.width / fit.width.coerceAtLeast(1f)
    val p = Paint().apply { strokeCap = Paint.Cap.ROUND; isAntiAlias = true; style = Paint.Style.STROKE }
    marks.forEach { m ->
        p.color = if (m.kind == "eraser") android.graphics.Color.TRANSPARENT else m.color.toArgb()
        p.strokeWidth = (if (m.kind == "free" || m.kind == "eraser") m.width else m.width.coerceAtMost(8f)) * k
        if (m.kind == "eraser") p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
        else p.xfermode = null
        val pts = m.pts.map { ((it.x - fit.left) * k) to ((it.y - fit.top) * k) }
        if (pts.isEmpty()) return@forEach
        val path = AndroidPath()
        pts.forEachIndexed { i, pt -> if (i == 0) path.moveTo(pt.first, pt.second) else path.lineTo(pt.first, pt.second) }
        c.drawPath(path, p)
    }
    val f = java.io.File(java.io.File(ctx.cacheDir, "shared").apply { mkdirs() }, "draw-${System.currentTimeMillis()}.png")
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()
    withContext(Dispatchers.Main) { saveToDownloads(ctx, "file://" + f.path) }
    true
} catch (e: Exception) {
    if (e is kotlinx.coroutines.CancellationException) throw e
    false
}

@Composable fun ZoomDialog(url: String, dismiss: () -> Unit, onVote: ((String) -> Unit)? = null, voted: String? = null, fav: Boolean? = null, onFav: (() -> Unit)? = null) =
    ImageStudio(url, dismiss, onVote, voted, fav, onFav)
