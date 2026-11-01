package com.qelva.naje

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Naje Bot mascots: 12 shapes × the palette below. Each mascot is the owner's animated SVG
 * (naje-bot-assets/asset-N.svg): a body group, an eye group and two eyes, each driven by a 30 s
 * CSS keyframe track (601 affine frames, eyes also carry opacity for blinks). The tracks are packed
 * into assets/bot_avatars.bin (int16: a,b,c,d ×1000, e,f ×100, opacity ×1000) and replayed here on a
 * Canvas with linear interpolation, so the motion is exactly the original and the colour is a parameter.
 */
object BotAvatars {
    const val SHAPES = 12
    private const val FRAMES = 601
    private const val TRACKS = 4 // body, eye group, left eye, right eye
    const val LOOP_MS = 30_000
    @Volatile private var data: ShortArray? = null
    fun data(ctx: Context): ShortArray = data ?: synchronized(this) {
        data ?: runCatching {
            val b = ctx.assets.open("bot_avatars.bin").use { it.readBytes() }
            val sb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            ShortArray(sb.remaining()).also { sb.get(it) }
        }.getOrDefault(ShortArray(0)).also { data = it }
    }
    private val paths = arrayOfNulls<List<Path>>(SHAPES)
    fun body(shape: Int): List<Path> = paths[shape] ?: BOT_SHAPES[shape].first.map { PathParser().parsePathString(it).toPath() }.also { paths[shape] = it }
    fun stroke(shape: Int) = BOT_SHAPES[shape].second

    /** Interpolated frame of one track at phase [0,1): a,b,c,d,e,f,opacity. */
    fun frame(d: ShortArray, shape: Int, track: Int, phase: Float, out: FloatArray) {
        if (d.isEmpty()) { out[0] = 1f; out[1] = 0f; out[2] = 0f; out[3] = 1f; out[4] = 0f; out[5] = 0f; out[6] = 1f; return }
        val x = (phase.coerceIn(0f, 1f)) * (FRAMES - 1)
        val i = x.toInt().coerceAtMost(FRAMES - 2); val t = x - i
        val base = ((shape * TRACKS + track) * FRAMES + i) * 7
        for (k in 0 until 7) {
            val a = d[base + k].toFloat(); val b = d[base + 7 + k].toFloat()
            val v = a + (b - a) * t
            out[k] = when (k) { 4, 5 -> v / 100f; else -> v / 1000f }
        }
    }
}

/** The 10 colours added for Naje Bot (after the original grey). Names are shown in the picker. */
data class BotColor(val hex: String, val ar: String, val en: String)
val BOT_PALETTE = listOf(
    BotColor("#777777", "رمادي", "Grey"),
    BotColor("#3f3f46", "فحمي", "Charcoal"),
    BotColor("#2563eb", "أزرق", "Blue"),
    BotColor("#0ea5e9", "سماوي", "Sky"),
    BotColor("#14b8a6", "فيروزي", "Teal"),
    BotColor("#10b981", "زمرّدي", "Emerald"),
    BotColor("#65a30d", "زيتوني", "Olive"),
    BotColor("#f59e0b", "كهرماني", "Amber"),
    BotColor("#d96548", "قرميدي", "Terracotta"),
    BotColor("#f43f5e", "وردي", "Rose"),
    BotColor("#8b5cf6", "بنفسجي", "Violet"),
)

private fun affine(m: Matrix, f: FloatArray) {
    m.reset()
    m.values[Matrix.ScaleX] = f[0]; m.values[Matrix.SkewY] = f[1]
    m.values[Matrix.SkewX] = f[2]; m.values[Matrix.ScaleY] = f[3]
    m.values[Matrix.TranslateX] = f[4]; m.values[Matrix.TranslateY] = f[5]
}

/**
 * One mascot. state: idle (the original loop), thinking (faster, eyes glance up), talking (faster, soft bob).
 * phase: fixed point of the loop for previews/static use; null = animate.
 */
@Composable fun BotAvatar(shape: Int, color: Color, size: Dp, modifier: Modifier = Modifier, state: String = "idle", animate: Boolean = true, phase: Float? = null) {
    val ctx = LocalContext.current
    val d = remember { BotAvatars.data(ctx) }
    val s = Math.floorMod(shape, BotAvatars.SHAPES)
    val body = remember(s) { BotAvatars.body(s) }
    val still = !animate || phase != null || reducedMotion() || androidx.compose.ui.platform.LocalInspectionMode.current || !MotionClock.foreground
    val speed = when (state) { "thinking" -> 1.6f; "talking", "speaking" -> 1.3f; else -> 1f }
    val t = if (still) phase ?: 0.03f else rememberInfiniteTransition(label = "botav").animateFloat(0f, 1f,
        infiniteRepeatable(tween((BotAvatars.LOOP_MS / speed).toInt(), easing = LinearEasing)), label = "p").value
    val bob = if (still || state !in setOf("talking", "speaking")) 0f else rememberInfiniteTransition(label = "talk").animateFloat(0f, 6.2832f,
        infiniteRepeatable(tween(420, easing = LinearEasing)), label = "b").value
    val f = remember { FloatArray(7) }; val m = remember { Matrix() }
    Canvas(modifier.size(size)) { drawMascot(d, s, body, color, t, state, bob, f, m) }
}

private fun DrawScope.drawMascot(d: ShortArray, s: Int, body: List<Path>, color: Color, t: Float, state: String, bob: Float, f: FloatArray, m: Matrix) {
    val k = size.minDimension / 120f
    val breathe = if (state == "thinking" || state == "talking" || state == "speaking") 1f + .05f * kotlin.math.sin((t * 6.2832f * if (state == "thinking") 5f else 2.4f).toDouble()).toFloat() else 1f
    withTransform({ translate(size.width / 2f, size.height / 2f); scale(k * breathe, k * breathe, Offset.Zero) }) {
        val sw = BotAvatars.stroke(s)
        BotAvatars.frame(d, s, 0, t, f); affine(m, f)
        withTransform({ transform(m); if (bob != 0f) scale(1f + .015f * kotlin.math.sin(bob), 1f - .03f * kotlin.math.sin(bob), Offset(0f, 30f)) }) {
            body.forEach { p -> drawPath(p, color); if (sw > 0f) drawPath(p, color, style = Stroke(sw, join = StrokeJoin.Round)) }
        }
        BotAvatars.frame(d, s, 1, t, f); affine(m, f)
        withTransform({ transform(m); if (state == "thinking") translate(2.5f, -3.5f) }) {
            for (e in 2..3) {
                BotAvatars.frame(d, s, e, t, f); affine(m, f)
                val a = f[6].coerceIn(0f, 1f)
                withTransform({ transform(m) }) {
                    drawRoundRect(Color.White.copy(alpha = a), Offset(-3f, -7.5f), Size(6f, 15f), CornerRadius(3f, 3f))
                }
            }
        }
    }
}

/** Avatar picker: 12 shapes on a grid (the chosen one animates in the chosen colour) and the named palette. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun BotAvatarPicker(shape: Int, color: String, onShape: (Int) -> Unit, onColor: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = botColor(color)
    val sel = Math.floorMod(shape, BotAvatars.SHAPES)
    Column(modifier) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 6) {
            (0 until BotAvatars.SHAPES).forEach { k ->
                val on = k == sel
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(if (on) W.zinc100 else W.elevated)
                    .border(if (on) 1.5.dp else 1.dp, if (on) W.ink else W.line.copy(alpha = .9f), RoundedCornerShape(12.dp)).clickable { onShape(k) },
                    contentAlignment = Alignment.Center) { BotAvatar(k, c, 38.dp, animate = on, phase = if (on) null else (.03f + k * .07f) % 1f) }
            }
        }
        Spacer(Modifier.height(14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BOT_PALETTE.forEach { p ->
                val on = p.hex.equals(color, true)
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) W.zinc100 else W.canvas)
                    .border(1.dp, if (on) W.ink else W.line.copy(alpha = .9f), RoundedCornerShape(12.dp)).clickable { onColor(p.hex) }
                    .padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(14.dp).clip(CircleShape).background(botColor(p.hex)))
                    Text(if (Lang.en) p.en else p.ar, Modifier.padding(start = 6.dp), color = if (on) W.ink else W.zinc700, fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
                }
            }
        }
    }
}

fun botColor(h: String) = runCatching { Color(android.graphics.Color.parseColor(h)) }.getOrDefault(Color(0xFF777777))
