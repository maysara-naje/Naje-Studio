package com.qelva.naje

import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Build
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * NajeAvatar is Naje's own avatar system for bots and agents.
 *
 * A compact spec `s3-f7-c2` names one of 8 hand-drawn bodies, one of 16 faces and one of 12
 * Naje colours (each colour has a light and a dark variant). Everything is drawn as pure vector
 * paths: the Compose canvas, the 512px transparent PNG export and the SVG export all run through
 * the same geometry, so a saved spec looks identical everywhere.
 *
 * The drawing deliberately has no relation to third-party mascots: Naje's own rounded pebble,
 * cloud and drop silhouettes, its own eyes and mouths, and the terracotta-led Naje palette.
 */

// ── Spec & catalogue ─────────────────────────────────────────────────────────

data class NajeAvatarSpec(val shape: Int, val face: Int, val color: Int) {
    val code: String get() = "s${shape.coerceIn(1, 8)}-f${face.coerceIn(1, 16)}-c${color.coerceIn(1, 12)}"

    companion object {
        val DEFAULT = NajeAvatarSpec(1, 1, 9)
        private val RX = Regex("^s([1-8])-f(1[0-6]|[1-9])-c(1[0-2]|[1-9])$", RegexOption.IGNORE_CASE)

        /** Parses `s3-f7-c2`; returns null for blank or malformed values so old bots keep their mascot. */
        fun parse(raw: String?): NajeAvatarSpec? {
            val m = RX.matchEntire(raw?.trim().orEmpty()) ?: return null
            return NajeAvatarSpec(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }

        /** Best-effort mapping of a legacy (shape 0..11, hex colour) bot record to the new spec. */
        fun fromLegacy(shape: Int, hex: String): NajeAvatarSpec {
            val shapeId = (Math.floorMod(shape, 8)) + 1
            val target = runCatching { android.graphics.Color.parseColor(hex) }.getOrDefault(0xFF8A8A93.toInt()).toLong()
            val best = NAJE_AVATAR_COLORS.minByOrNull { c -> dist(c.light, target) }
            return NajeAvatarSpec(shapeId, 1, best?.id ?: 1)
        }

        fun random(seed: Random = Random.Default) =
            NajeAvatarSpec(seed.nextInt(1, 9), seed.nextInt(1, 17), seed.nextInt(1, 13))

        private fun dist(a: Long, b: Long): Long {
            val ar = (a shr 16) and 0xFFL; val ag = (a shr 8) and 0xFFL; val ab = a and 0xFFL
            val br = (b shr 16) and 0xFFL; val bg = (b shr 8) and 0xFFL; val bb = b and 0xFFL
            return (ar - br) * (ar - br) + (ag - bg) * (ag - bg) + (ab - bb) * (ab - bb)
        }
    }
}

enum class NajeAvatarShape(val id: Int, val ar: String, val en: String) {
    CIRCLE(1, "دائرة", "Circle"),
    PEBBLE(2, "حصاة", "Pebble"),
    SOFT_SQUARE(3, "مربع ناعم", "Soft square"),
    CAPSULE(4, "كبسولة", "Capsule"),
    TRIANGLE(5, "مثلث", "Triangle"),
    HEXAGON(6, "سداسي", "Hexagon"),
    CLOUD(7, "غيمة", "Cloud"),
    DROP(8, "قطرة", "Drop");

    val title: String get() = if (Lang.en) en else ar

    companion object {
        fun of(id: Int) = values().firstOrNull { it.id == id } ?: CIRCLE
    }
}

enum class NajeAvatarFace(val id: Int, val ar: String, val en: String) {
    NEUTRAL(1, "محايد", "Neutral"),
    ATTENTIVE(2, "منتبه", "Attentive"),
    SURPRISED(3, "مندهش", "Surprised"),
    EXCITED(4, "متحمس", "Excited"),
    HAPPY(5, "مبسوط", "Happy"),
    LAUGHING(6, "ضاحك", "Laughing"),
    ANGRY(7, "معصّب", "Angry"),
    SAD(8, "زعلان", "Sad"),
    SCARED(9, "خايف", "Scared"),
    SKEPTICAL(10, "شكّاك", "Skeptical"),
    CONFUSED(11, "محتار", "Confused"),
    CURIOUS(12, "فضولي", "Curious"),
    PROUD(13, "فخور", "Proud"),
    SHY(14, "خجول", "Shy"),
    UNIMPRESSED(15, "مش متأثر", "Unimpressed"),
    SLEEPY(16, "نعسان", "Sleepy");

    val title: String get() = if (Lang.en) en else ar

    companion object {
        fun of(id: Int) = values().firstOrNull { it.id == id } ?: NEUTRAL
    }
}

/** Naje body colours, each with a light-theme and a dark-theme variant. */
data class NajeAvatarColor(
    val id: Int,
    val ar: String,
    val en: String,
    val light: Long,
    val dark: Long,
    val edgeLight: Long,
    val edgeDark: Long,
) {
    val title: String get() = if (Lang.en) en else ar
    fun body(darkTheme: Boolean): Long = if (darkTheme) dark else light
    fun edge(darkTheme: Boolean): Long = if (darkTheme) edgeDark else edgeLight
    fun hex(darkTheme: Boolean): String = hexOf(body(darkTheme))
}

private fun hexOf(c: Long) = String.format(Locale.US, "#%06X", (c and 0xFFFFFFL).toInt())

val NAJE_AVATAR_COLORS = listOf(
    NajeAvatarColor(1, "رمادي", "Grey", 0xFF8A8A93, 0xFF9A9AA6, 0xFF5F5F68, 0xFF6A6A76),
    NajeAvatarColor(2, "فحمي", "Charcoal", 0xFF3F3F46, 0xFF6B6B78, 0xFF232329, 0xFF3C3C46),
    NajeAvatarColor(3, "أزرق", "Blue", 0xFF3556C9, 0xFF6C8CFF, 0xFF233A8E, 0xFF3E58C4),
    NajeAvatarColor(4, "سماوي", "Sky", 0xFF2A8FC4, 0xFF4FBCEF, 0xFF1A648D, 0xFF2D87B4),
    NajeAvatarColor(5, "فيروزي", "Teal", 0xFF148F8A, 0xFF2CC4BD, 0xFF0B615E, 0xFF168E89),
    NajeAvatarColor(6, "زمرّدي", "Emerald", 0xFF1F9D6B, 0xFF34C98B, 0xFF126B48, 0xFF1D9265),
    NajeAvatarColor(7, "زيتوني", "Olive", 0xFF7A8F3A, 0xFF9DBB4F, 0xFF4F5D22, 0xFF6B8030),
    NajeAvatarColor(8, "كهرماني", "Amber", 0xFFE8A317, 0xFFF5B942, 0xFFA36F06, 0xFFC08A0F),
    NajeAvatarColor(9, "قرميدي", "Terracotta", 0xFFD96548, 0xFFF07F60, 0xFF9B402A, 0xFFBB5137),
    NajeAvatarColor(10, "وردي", "Rose", 0xFFD84A6B, 0xFFFF7E9D, 0xFF9C2A45, 0xFFC45070),
    NajeAvatarColor(11, "بنفسجي", "Violet", 0xFF7650C8, 0xFFA98CFF, 0xFF4E3090, 0xFF6D4BBC),
    NajeAvatarColor(12, "رملي", "Sand", 0xFFB98A5A, 0xFFD8A97A, 0xFF825C34, 0xFFA8794A),
)

fun najeAvatarColor(id: Int) = NAJE_AVATAR_COLORS.firstOrNull { it.id == id } ?: NAJE_AVATAR_COLORS[0]

/** Fixed specs for Naje's built-in agents. */
object NajeAgentAvatars {
    val NajeBot = NajeAvatarSpec(1, 12, 11)
    val Build = NajeAvatarSpec(3, 13, 2)
    val Brand = NajeAvatarSpec(2, 5, 10)
    val Search = NajeAvatarSpec(6, 2, 4)
    val Developer = NajeAvatarSpec(4, 2, 6)
    val Learn = NajeAvatarSpec(7, 4, 8)

    fun of(agent: String?): NajeAvatarSpec? = when (agent?.trim()?.lowercase()) {
        "bot", "naje", "naje_bot", "naje-bot", "agent" -> NajeBot
        "build", "builder", "naje_build" -> Build
        "brand", "naje_brand" -> Brand
        "search", "source", "sources" -> Search
        "developer", "dev", "code" -> Developer
        "learn", "learning" -> Learn
        else -> null
    }

    fun section(section: String?): NajeAvatarSpec = of(section) ?: NajeBot
}

// ── Motion & status ──────────────────────────────────────────────────────────

enum class NajeMotion(val id: Int, val ar: String, val en: String) {
    NONE(0, "ساكن", "Still"),
    IDLE(1, "تنفّس", "Breathe"),
    BLINK(2, "رمش", "Blink"),
    WINK(3, "غمزة", "Wink"),
    HOP(4, "قفزة", "Hop"),
    SHAKE(5, "هز", "Shake"),
    ORBIT(6, "دوران مداري", "Orbit"),
    NOD(7, "إيماءة", "Nod"),
    SLEEP(8, "نوم", "Sleep"),
    THINK(9, "تفكير", "Think"),
    WORK(10, "شغل", "Work"),
    CELEBRATE(11, "احتفال", "Celebrate"),
    WOBBLE(12, "ترنّح", "Wobble"),
    LOOK(13, "تلفّت", "Look");

    val title: String get() = if (Lang.en) en else ar
}

enum class NajeAvatarStatus(val id: Int) {
    IDLE(0),
    THINKING(1),
    WORKING(2),
    DONE(3),
    ERROR(4);

    val title: String
        get() = when (this) {
            IDLE -> if (Lang.en) "Idle" else "خامل"
            THINKING -> if (Lang.en) "Thinking" else "يفكّر"
            WORKING -> if (Lang.en) "Working" else "يشتغل"
            DONE -> if (Lang.en) "Done" else "خلص"
            ERROR -> if (Lang.en) "Error" else "خطأ"
        }

    /** Status owns the face while a bot is doing something. */
    fun face(): Int = when (this) {
        IDLE -> NajeAvatarFace.SLEEPY.id
        THINKING -> NajeAvatarFace.CURIOUS.id
        WORKING -> NajeAvatarFace.ATTENTIVE.id
        DONE -> NajeAvatarFace.HAPPY.id
        ERROR -> NajeAvatarFace.CONFUSED.id
    }

    fun motion(): NajeMotion = when (this) {
        IDLE -> NajeMotion.SLEEP
        THINKING -> NajeMotion.THINK
        WORKING -> NajeMotion.WORK
        DONE -> NajeMotion.CELEBRATE
        ERROR -> NajeMotion.WOBBLE
    }
}

private fun loopMs(m: NajeMotion): Int = when (m) {
    NajeMotion.NONE -> 1000
    NajeMotion.IDLE -> 4200
    NajeMotion.BLINK -> 2400
    NajeMotion.WINK -> 2600
    NajeMotion.HOP -> 1600
    NajeMotion.SHAKE -> 1400
    NajeMotion.ORBIT -> 6000
    NajeMotion.NOD -> 2200
    NajeMotion.SLEEP -> 5000
    NajeMotion.THINK -> 3200
    NajeMotion.WORK -> 3000
    NajeMotion.CELEBRATE -> 1800
    NajeMotion.WOBBLE -> 1500
    NajeMotion.LOOK -> 5200
}

private data class NajePose(
    val dx: Float = 0f,
    val dy: Float = 0f,
    val sx: Float = 1f,
    val sy: Float = 1f,
    val rot: Float = 0f,
    val gazeX: Float = 0f,
    val gazeY: Float = 0f,
    val eyeOpen: Float = 1f,
    val orbit: Float? = null,
    val dots: Int = 0,
    val zzz: Boolean = false,
    val ring: Float = 0f,
    val sparkle: Boolean = false,
    val wink: Boolean = false,
    val phase: Float = 0f,
)

private fun blinkPulse(t: Float): Float {
    val p = (t - 0.80f) / 0.10f
    return if (p in 0f..1f) 1f - sin(p * PI).toFloat() else 1f
}

private fun fastBlink(t: Float): Float {
    val q = (t * 3f) % 1f
    return if (q < 0.12f) 1f - sin(q / 0.12f * PI).toFloat() else 1f
}

private fun motionPose(motion: NajeMotion, t: Float): NajePose {
    val tau = (2 * PI).toFloat()
    return when (motion) {
        NajeMotion.NONE -> NajePose(phase = t)
        NajeMotion.IDLE -> NajePose(dy = sin(tau * t) * 1.5f, sy = 1f + 0.012f * sin(tau * t), eyeOpen = blinkPulse(t), phase = t)
        NajeMotion.BLINK -> NajePose(eyeOpen = fastBlink(t), phase = t)
        NajeMotion.WINK -> NajePose(rot = -3f * sin(tau * t), eyeOpen = 1f, wink = true, phase = t)
        NajeMotion.HOP -> {
            val h = abs(sin(PI * t)).toFloat()
            val land = cos(2 * PI * t).toFloat()
            NajePose(dy = -h * 22f, sy = 1f + 0.07f * land, sx = 1f - 0.04f * land, eyeOpen = blinkPulse(t), phase = t)
        }
        NajeMotion.SHAKE -> NajePose(dx = sin(6 * PI * t).toFloat() * 6f, rot = sin(6 * PI * t).toFloat() * 3f, eyeOpen = 1f, phase = t)
        NajeMotion.ORBIT -> NajePose(
            orbit = tau * t, dy = sin(tau * t) * 1.5f,
            gazeX = cos(tau * t) * 2.4f, gazeY = sin(tau * t) * 1.6f,
            eyeOpen = blinkPulse(t), phase = t,
        )
        NajeMotion.NOD -> NajePose(rot = sin(tau * t) * 6f, dy = -abs(sin(tau * t)) * 2.5f, eyeOpen = 1f, phase = t)
        NajeMotion.SLEEP -> NajePose(dy = 1.2f * sin(tau * t), sy = 1f - 0.02f * sin(tau * t), eyeOpen = 0f, zzz = true, phase = t)
        NajeMotion.THINK -> NajePose(
            dy = -1.5f + sin(tau * 2 * t) * 2.5f,
            gazeX = 1.6f, gazeY = -1.8f, eyeOpen = blinkPulse(t),
            dots = (t * 3f).toInt() % 3, phase = t,
        )
        NajeMotion.WORK -> NajePose(
            sx = 1f + 0.015f * sin(tau * 2 * t), sy = 1f - 0.010f * sin(tau * 2 * t),
            eyeOpen = blinkPulse(t), ring = (sin(tau * t) + 1f) / 2f, phase = t,
        )
        NajeMotion.CELEBRATE -> NajePose(
            dy = -abs(sin(tau * t)) * 14f, rot = sin(tau * 2 * t) * 6f,
            eyeOpen = 1f, sparkle = true, phase = t,
        )
        NajeMotion.WOBBLE -> NajePose(
            rot = sin(tau * 3 * t) * 8f,
            sx = 1f + 0.04f * sin(tau * 3 * t), sy = 1f - 0.04f * sin(tau * 3 * t),
            eyeOpen = 1f, phase = t,
        )
        NajeMotion.LOOK -> NajePose(
            gazeX = sin(tau * t) * 3.2f, gazeY = cos(tau * t) * 0.8f,
            eyeOpen = blinkPulse(t), phase = t,
        )
    }
}

// ── Vector primitives (shared by Compose and SVG) ────────────────────────────

private sealed interface Cmd {
    data class M(val x: Float, val y: Float) : Cmd
    data class L(val x: Float, val y: Float) : Cmd
    data class C(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x3: Float, val y3: Float) : Cmd
    data class Q(val x1: Float, val y1: Float, val x2: Float, val y2: Float) : Cmd
    data object Z : Cmd
}

private class VPath {
    val cmds = ArrayList<Cmd>(16)

    fun moveTo(x: Float, y: Float) { cmds += Cmd.M(x, y) }
    fun lineTo(x: Float, y: Float) { cmds += Cmd.L(x, y) }
    fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) { cmds += Cmd.C(x1, y1, x2, y2, x3, y3) }
    fun quadTo(x1: Float, y1: Float, x2: Float, y2: Float) { cmds += Cmd.Q(x1, y1, x2, y2) }
    fun close() { cmds += Cmd.Z }

    fun toComposePath(): Path {
        val p = Path()
        cmds.forEach { c ->
            when (c) {
                is Cmd.M -> p.moveTo(c.x, c.y)
                is Cmd.L -> p.lineTo(c.x, c.y)
                is Cmd.C -> p.cubicTo(c.x1, c.y1, c.x2, c.y2, c.x3, c.y3)
                is Cmd.Q -> p.quadraticTo(c.x1, c.y1, c.x2, c.y2)
                Cmd.Z -> p.close()
            }
        }
        return p
    }

    fun d(): String {
        val sb = StringBuilder()
        cmds.forEach { c ->
            when (c) {
                is Cmd.M -> sb.append("M${n(c.x)} ${n(c.y)} ")
                is Cmd.L -> sb.append("L${n(c.x)} ${n(c.y)} ")
                is Cmd.C -> sb.append("C${n(c.x1)} ${n(c.y1)} ${n(c.x2)} ${n(c.y2)} ${n(c.x3)} ${n(c.y3)} ")
                is Cmd.Q -> sb.append("Q${n(c.x1)} ${n(c.y1)} ${n(c.x2)} ${n(c.y2)} ")
                Cmd.Z -> sb.append("Z ")
            }
        }
        return sb.toString().trim()
    }
}

private fun n(v: Float) = String.format(Locale.US, "%.2f", v)

private fun vpath(block: VPath.() -> Unit) = VPath().apply(block)

private fun ellipseV(cx: Float, cy: Float, rx: Float, ry: Float): VPath = vpath {
    val k = 0.5522848f
    moveTo(cx, cy - ry)
    cubicTo(cx + rx * k, cy - ry, cx + rx, cy - ry * k, cx + rx, cy)
    cubicTo(cx + rx, cy + ry * k, cx + rx * k, cy + ry, cx, cy + ry)
    cubicTo(cx - rx * k, cy + ry, cx - rx, cy + ry * k, cx - rx, cy)
    cubicTo(cx - rx, cy - ry * k, cx - rx * k, cy - ry, cx, cy - ry)
    close()
}

private fun roundRectV(x: Float, y: Float, w: Float, h: Float, r: Float): VPath = vpath {
    val k = 0.5522848f * r
    moveTo(x + r, y)
    lineTo(x + w - r, y)
    cubicTo(x + w - r + k, y, x + w, y + r - k, x + w, y + r)
    lineTo(x + w, y + h - r)
    cubicTo(x + w, y + h - r + k, x + w - r + k, y + h, x + w - r, y + h)
    lineTo(x + r, y + h)
    cubicTo(x + r - k, y + h, x, y + h - r + k, x, y + h - r)
    lineTo(x, y + r)
    cubicTo(x, y + r - k, x + r - k, y, x + r, y)
    close()
}

private interface NajeSink {
    fun fill(path: VPath, color: Long, alpha: Float = 1f)
    fun stroke(path: VPath, color: Long, width: Float, alpha: Float = 1f)
    fun oval(cx: Float, cy: Float, rx: Float, ry: Float, color: Long, alpha: Float = 1f)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Long, width: Float, alpha: Float = 1f)
}

private class ComposeNajeSink(private val scope: DrawScope) : NajeSink {
    override fun fill(path: VPath, color: Long, alpha: Float) {
        scope.drawPath(path.toComposePath(), Color(color), alpha = alpha)
    }

    override fun stroke(path: VPath, color: Long, width: Float, alpha: Float) {
        scope.drawPath(
            path.toComposePath(), Color(color), alpha = alpha,
            style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }

    override fun oval(cx: Float, cy: Float, rx: Float, ry: Float, color: Long, alpha: Float) {
        scope.drawOval(Color(color), topLeft = Offset(cx - rx, cy - ry), size = Size(rx * 2, ry * 2), alpha = alpha)
    }

    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Long, width: Float, alpha: Float) {
        scope.drawLine(Color(color), Offset(x1, y1), Offset(x2, y2), strokeWidth = width, cap = StrokeCap.Round, alpha = alpha)
    }
}

private class SvgNajeSink : NajeSink {
    val out = StringBuilder()
    private fun hex(c: Long) = hexOf(c)

    override fun fill(path: VPath, color: Long, alpha: Float) {
        out.append("<path d=\"${path.d()}\" fill=\"${hex(color)}\" fill-opacity=\"${n(alpha)}\"/>")
    }

    override fun stroke(path: VPath, color: Long, width: Float, alpha: Float) {
        out.append("<path d=\"${path.d()}\" fill=\"none\" stroke=\"${hex(color)}\" stroke-opacity=\"${n(alpha)}\" stroke-width=\"${n(width)}\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/>")
    }

    override fun oval(cx: Float, cy: Float, rx: Float, ry: Float, color: Long, alpha: Float) {
        out.append("<ellipse cx=\"${n(cx)}\" cy=\"${n(cy)}\" rx=\"${n(rx)}\" ry=\"${n(ry)}\" fill=\"${hex(color)}\" fill-opacity=\"${n(alpha)}\"/>")
    }

    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Long, width: Float, alpha: Float) {
        out.append("<line x1=\"${n(x1)}\" y1=\"${n(y1)}\" x2=\"${n(x2)}\" y2=\"${n(y2)}\" stroke=\"${hex(color)}\" stroke-opacity=\"${n(alpha)}\" stroke-width=\"${n(width)}\" stroke-linecap=\"round\"/>")
    }
}

// ── Geometry ─────────────────────────────────────────────────────────────────

private const val NAJE_VIEW = 240f
private val najeShapeCache = arrayOfNulls<VPath>(9)

private fun shapePath(id: Int): VPath {
    val s = id.coerceIn(1, 8)
    najeShapeCache[s]?.let { return it }
    val p = when (s) {
        1 -> ellipseV(0f, 0f, 78f, 78f)
        2 -> vpath {
            moveTo(-70f, 10f)
            cubicTo(-74f, -28f, -44f, -62f, -6f, -64f)
            cubicTo(34f, -66f, 72f, -40f, 74f, -2f)
            cubicTo(76f, 36f, 46f, 66f, 8f, 68f)
            cubicTo(-30f, 70f, -66f, 44f, -70f, 10f)
            close()
        }
        3 -> roundRectV(-66f, -64f, 132f, 128f, 34f)
        4 -> roundRectV(-72f, -44f, 144f, 88f, 44f)
        5 -> vpath {
            moveTo(0f, -74f)
            quadTo(8f, -74f, 13f, -62f)
            lineTo(67f, 44f)
            quadTo(75f, 58f, 58f, 58f)
            lineTo(-58f, 58f)
            quadTo(-75f, 58f, -67f, 44f)
            lineTo(-13f, -62f)
            quadTo(-8f, -74f, 0f, -74f)
            close()
        }
        6 -> vpath {
            moveTo(0f, -78f)
            lineTo(67f, -39f)
            lineTo(67f, 39f)
            lineTo(0f, 78f)
            lineTo(-67f, 39f)
            lineTo(-67f, -39f)
            close()
        }
        7 -> vpath {
            moveTo(-70f, 22f)
            cubicTo(-88f, 8f, -80f, -20f, -56f, -26f)
            cubicTo(-54f, -50f, -24f, -62f, -4f, -48f)
            cubicTo(14f, -68f, 48f, -56f, 52f, -30f)
            cubicTo(80f, -26f, 88f, 8f, 68f, 26f)
            cubicTo(50f, 46f, 24f, 50f, 0f, 46f)
            cubicTo(-26f, 50f, -54f, 44f, -70f, 22f)
            close()
        }
        else -> vpath {
            moveTo(0f, -78f)
            cubicTo(18f, -48f, 62f, -22f, 62f, 20f)
            cubicTo(62f, 54f, 34f, 78f, 0f, 78f)
            cubicTo(-34f, 78f, -62f, 54f, -62f, 20f)
            cubicTo(-62f, -22f, -18f, -48f, 0f, -78f)
            close()
        }
    }
    najeShapeCache[s] = p
    return p
}

private fun shapeFaceY(s: Int) = when (s) {
    1 -> 0f
    2 -> 2f
    3 -> 0f
    4 -> 4f
    5 -> 16f
    6 -> 2f
    7 -> 8f
    else -> 10f
}

private fun shapeFaceScale(s: Int) = when (s) {
    5 -> 0.80f
    7 -> 0.90f
    8 -> 0.92f
    4 -> 0.95f
    else -> 1f
}

// ── Face model ───────────────────────────────────────────────────────────────

private enum class EyeKind { OPEN, WIDE, NARROW, HALF, DROOPY, HAPPY, SLEEPY }
private enum class BrowKind { NONE, UP, ANGRY, WORRIED, FLAT, RAISED_LEFT }
private enum class MouthKind { SMALL, SMILE, BIG_SMILE, OPEN_SMILE, O, FROWN, FLAT, WAVY, SMIRK, YAWN }

private data class FaceStyle(
    val left: EyeKind = EyeKind.OPEN,
    val right: EyeKind = EyeKind.OPEN,
    val brow: BrowKind = BrowKind.NONE,
    val mouth: MouthKind = MouthKind.SMALL,
    val blush: Boolean = false,
    val sparkle: Boolean = false,
    val sweat: Boolean = false,
    val tear: Boolean = false,
    val sleepy: Boolean = false,
    val gazeY: Float = 0f,
)

private fun faceStyle(id: Int): FaceStyle = when (id) {
    1 -> FaceStyle()
    2 -> FaceStyle(brow = BrowKind.UP, mouth = MouthKind.SMILE)
    3 -> FaceStyle(EyeKind.WIDE, EyeKind.WIDE, BrowKind.UP, MouthKind.O)
    4 -> FaceStyle(EyeKind.WIDE, EyeKind.WIDE, BrowKind.UP, MouthKind.OPEN_SMILE, sparkle = true)
    5 -> FaceStyle(brow = BrowKind.UP, mouth = MouthKind.SMILE, blush = true)
    6 -> FaceStyle(EyeKind.HAPPY, EyeKind.HAPPY, brow = BrowKind.UP, mouth = MouthKind.BIG_SMILE, blush = true)
    7 -> FaceStyle(EyeKind.NARROW, EyeKind.NARROW, BrowKind.ANGRY, MouthKind.FROWN)
    8 -> FaceStyle(EyeKind.DROOPY, EyeKind.DROOPY, BrowKind.WORRIED, MouthKind.FROWN, tear = true, gazeY = 0.8f)
    9 -> FaceStyle(EyeKind.WIDE, EyeKind.WIDE, BrowKind.WORRIED, MouthKind.WAVY, sweat = true)
    10 -> FaceStyle(EyeKind.HALF, EyeKind.NARROW, BrowKind.RAISED_LEFT, MouthKind.SMIRK)
    11 -> FaceStyle(EyeKind.OPEN, EyeKind.NARROW, BrowKind.RAISED_LEFT, MouthKind.WAVY)
    12 -> FaceStyle(EyeKind.WIDE, EyeKind.OPEN, BrowKind.UP, MouthKind.O)
    13 -> FaceStyle(EyeKind.HAPPY, EyeKind.HAPPY, BrowKind.UP, MouthKind.SMIRK, sparkle = true)
    14 -> FaceStyle(brow = BrowKind.WORRIED, mouth = MouthKind.SMALL, blush = true, gazeY = 1.2f)
    15 -> FaceStyle(EyeKind.HALF, EyeKind.HALF, BrowKind.FLAT, MouthKind.FLAT)
    else -> FaceStyle(EyeKind.SLEEPY, EyeKind.SLEEPY, brow = BrowKind.NONE, mouth = MouthKind.YAWN, sleepy = true)
}

private const val INK = 0xFF231E27

private fun featureInk(body: Long): Long {
    val r = ((body shr 16) and 0xFFL) / 255f
    val g = ((body shr 8) and 0xFFL) / 255f
    val b = (body and 0xFFL) / 255f
    val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
    return if (lum < 0.42f) 0xFFF6F1E8 else INK
}
private const val EYE_WHITE = 0xFFFFFBF4
private const val ROSE = 0xFFE0644F
private const val SKY = 0xFF4FBCEF
private const val AMBER = 0xFFF5B942

// ── Draw ─────────────────────────────────────────────────────────────────────

private fun drawEye(
    sink: NajeSink, cx: Float, cy: Float, kind: EyeKind, gazeX: Float, gazeY: Float,
    open: Float, s: Float, line: Long,
) {
    val gx = gazeX * 4.2f * s
    val gy = gazeY * 3.8f * s
    when (kind) {
        EyeKind.OPEN, EyeKind.WIDE, EyeKind.NARROW, EyeKind.HALF, EyeKind.DROOPY -> {
            val rx = (if (kind == EyeKind.WIDE) 11.5f else 10f) * s
            val ryBase = when (kind) {
                EyeKind.WIDE -> 15f
                EyeKind.NARROW -> 6.5f
                EyeKind.HALF -> 8.5f
                EyeKind.DROOPY -> 10f
                else -> 12f
            } * s
            if (open < 0.16f) {
                sink.stroke(vpath { moveTo(cx - 8f * s, cy); quadTo(cx, cy + 5f * s, cx + 8f * s, cy) }, line, 3.1f * s)
                return
            }
            val ry = ryBase * (0.35f + 0.65f * open)
            sink.oval(cx, cy, rx, ry, EYE_WHITE)
            val pr = when (kind) {
                EyeKind.WIDE -> 7f
                EyeKind.NARROW -> 4.2f
                EyeKind.HALF -> 4.8f
                else -> 5.4f
            } * s * (0.55f + 0.45f * open)
            sink.oval(cx + gx, cy + gy, pr, pr, INK)
            sink.oval(cx + gx - 1.4f * s, cy + gy - 1.6f * s, 1.5f * s, 1.5f * s, EYE_WHITE)
            when (kind) {
                EyeKind.HALF -> sink.line(cx - rx, cy - 4f * s, cx + rx, cy - 4f * s, line, 2.6f * s)
                EyeKind.DROOPY -> sink.line(cx - rx, cy - 2f * s, cx + rx, cy + 2.5f * s, line, 2.2f * s)
                EyeKind.NARROW -> sink.line(cx - rx, cy - 3f * s, cx + rx, cy - 3f * s, line, 2.2f * s)
                else -> Unit
            }
        }
        EyeKind.HAPPY -> {
            sink.stroke(vpath { moveTo(cx - 8f * s, cy + 2f * s); quadTo(cx, cy - 8f * s, cx + 8f * s, cy + 2f * s) }, line, 3.2f * s)
        }
        EyeKind.SLEEPY -> {
            sink.stroke(vpath { moveTo(cx - 8f * s, cy); quadTo(cx, cy + 5f * s, cx + 8f * s, cy) }, line, 3.1f * s)
        }
    }
}

private fun drawBrows(sink: NajeSink, gap: Float, eyeY: Float, kind: BrowKind, s: Float, ink: Long) {
    val y = eyeY - 17f * s
    val w = 9f * s
    when (kind) {
        BrowKind.NONE -> Unit
        BrowKind.UP -> {
            sink.stroke(vpath { moveTo(-gap - w, y + 2f * s); quadTo(-gap, y - 4f * s, -gap + w, y + 2f * s) }, ink, 3.1f * s)
            sink.stroke(vpath { moveTo(gap - w, y + 2f * s); quadTo(gap, y - 4f * s, gap + w, y + 2f * s) }, ink, 3.1f * s)
        }
        BrowKind.ANGRY -> {
            sink.stroke(vpath { moveTo(-gap - w, y - 3f * s); lineTo(-gap + w, y + 3f * s) }, ink, 3.2f * s)
            sink.stroke(vpath { moveTo(gap + w, y - 3f * s); lineTo(gap - w, y + 3f * s) }, ink, 3.2f * s)
        }
        BrowKind.WORRIED -> {
            sink.stroke(vpath { moveTo(-gap - w, y + 3f * s); lineTo(-gap + w, y - 2f * s) }, ink, 3.2f * s)
            sink.stroke(vpath { moveTo(gap + w, y + 3f * s); lineTo(gap - w, y - 2f * s) }, ink, 3.2f * s)
        }
        BrowKind.FLAT -> {
            sink.stroke(vpath { moveTo(-gap - w, y); lineTo(-gap + w, y) }, ink, 3f * s)
            sink.stroke(vpath { moveTo(gap - w, y); lineTo(gap + w, y) }, ink, 3f * s)
        }
        BrowKind.RAISED_LEFT -> {
            sink.stroke(vpath { moveTo(-gap - w, y - 3f * s); lineTo(-gap + w, y - 3f * s) }, ink, 3f * s)
            sink.stroke(vpath { moveTo(gap - w, y + 1f * s); lineTo(gap + w, y + 1f * s) }, ink, 3f * s)
        }
    }
}

private fun drawMouth(sink: NajeSink, x: Float, y: Float, kind: MouthKind, s: Float, ink: Long) {
    when (kind) {
        MouthKind.SMALL -> sink.line(x - 5f * s, y, x + 5f * s, y, ink, 3f * s)
        MouthKind.SMILE -> sink.stroke(vpath { moveTo(x - 13f * s, y); quadTo(x, y + 9f * s, x + 13f * s, y) }, ink, 3.2f * s)
        MouthKind.BIG_SMILE, MouthKind.OPEN_SMILE -> {
            if (kind == MouthKind.BIG_SMILE) {
                sink.fill(vpath {
                    moveTo(x - 18f * s, y - 1f * s)
                    quadTo(x, y + 22f * s, x + 18f * s, y - 1f * s)
                    quadTo(x, y + 9f * s, x - 18f * s, y - 1f * s)
                    close()
                }, INK)
                sink.oval(x, y + 11f * s, 8f * s, 3.5f * s, ROSE, 0.55f)
            } else {
                sink.oval(x, y + 5f * s, 11f * s, 9f * s, INK)
                sink.oval(x, y + 8f * s, 5f * s, 3.2f * s, ROSE, 0.5f)
            }
        }
        MouthKind.O -> sink.oval(x, y + 3f * s, 6.5f * s, 8f * s, INK)
        MouthKind.FROWN -> sink.stroke(vpath {
            moveTo(x - 13f * s, y + 5f * s)
            cubicTo(x - 7f * s, y - 4f * s, x + 7f * s, y - 4f * s, x + 13f * s, y + 5f * s)
        }, ink, 3.2f * s)
        MouthKind.FLAT -> sink.line(x - 11f * s, y, x + 11f * s, y, ink, 3f * s)
        MouthKind.WAVY -> sink.stroke(vpath {
            moveTo(x - 14f * s, y)
            cubicTo(x - 9f * s, y - 5f * s, x - 4f * s, y + 5f * s, x, y)
            cubicTo(x + 4f * s, y - 5f * s, x + 9f * s, y + 5f * s, x + 14f * s, y)
        }, ink, 3f * s)
        MouthKind.SMIRK -> sink.stroke(vpath {
            moveTo(x - 11f * s, y + 3f * s)
            cubicTo(x - 2f * s, y + 9f * s, x + 8f * s, y + 5f * s, x + 14f * s, y - 2f * s)
        }, ink, 3.1f * s)
        MouthKind.YAWN -> {
            sink.oval(x, y + 4f * s, 8f * s, 10f * s, INK)
            sink.oval(x, y + 6f * s, 4.5f * s, 5f * s, ROSE, 0.5f)
        }
    }
}

private fun drawSparkle(sink: NajeSink, x: Float, y: Float, r: Float, color: Long, alpha: Float = 0.9f) {
    val p = vpath {
        moveTo(x, y - r)
        quadTo(x + r * 0.18f, y - r * 0.18f, x + r, y)
        quadTo(x + r * 0.18f, y + r * 0.18f, x, y + r)
        quadTo(x - r * 0.18f, y + r * 0.18f, x - r, y)
        quadTo(x - r * 0.18f, y - r * 0.18f, x, y - r)
        close()
    }
    sink.fill(p, color, alpha)
}

private fun drawZ(sink: NajeSink, x: Float, y: Float, size: Float, alpha: Float, ink: Long) {
    sink.stroke(vpath {
        moveTo(x, y)
        lineTo(x + size, y)
        lineTo(x, y + size)
        lineTo(x + size, y + size)
    }, ink, 2.3f, alpha)
}

private fun drawNajeAvatar(sink: NajeSink, spec: NajeAvatarSpec, faceId: Int, pose: NajePose, dark: Boolean) {
    val shape = spec.shape.coerceIn(1, 8)
    val color = najeAvatarColor(spec.color)
    val body = color.body(dark)
    val edge = color.edge(dark)
    val ink = featureInk(body)
    val s = shapeFaceScale(shape)
    val anchor = shapeFaceY(shape)
    val style = faceStyle(faceId)
    val gap = 25f * s
    val eyeY = anchor - 3f * s
    val gazeX = pose.gazeX
    val gazeY = pose.gazeY + style.gazeY

    sink.oval(0f, 88f, 52f, 7f, 0xFF000000, 0.10f)
    val path = shapePath(shape)
    sink.fill(path, body)
    sink.stroke(path, edge, 3.5f)

    val hx = if (shape == 5) 0f else -26f
    val hy = when (shape) { 5 -> -30f; 7 -> -18f; 8 -> -28f; else -> -42f }
    sink.oval(hx, hy, 22f, 10f, 0xFFFFFFFF, 0.16f)

    if (style.blush) {
        sink.oval(-36f * s, anchor + 14f * s, 10f * s, 5f * s, ROSE, 0.30f)
        sink.oval(36f * s, anchor + 14f * s, 10f * s, 5f * s, ROSE, 0.30f)
    }

    if (pose.wink) {
        // WINK keeps the left eye closed for the whole loop.
        drawEye(sink, -gap, eyeY, EyeKind.HAPPY, gazeX, gazeY, pose.eyeOpen, s, ink)
        drawEye(sink, gap, eyeY, style.right, gazeX, gazeY, pose.eyeOpen, s, ink)
    } else {
        drawEye(sink, -gap, eyeY, style.left, gazeX, gazeY, pose.eyeOpen, s, ink)
        drawEye(sink, gap, eyeY, style.right, gazeX, gazeY, pose.eyeOpen, s, ink)
    }

    drawBrows(sink, gap, eyeY, style.brow, s, ink)
    drawMouth(sink, 0f, anchor + 22f * s, style.mouth, s, ink)

    if (style.sweat) {
        sink.fill(vpath {
            moveTo(46f, anchor - 24f)
            quadTo(53f, anchor - 13f, 48f, anchor - 9f)
            quadTo(41f, anchor - 13f, 46f, anchor - 24f)
            close()
        }, SKY, 0.9f)
    }
    if (style.tear) {
        sink.fill(vpath {
            moveTo(-gap - 4f * s, eyeY + 13f * s)
            quadTo(-gap + 3f * s, eyeY + 24f * s, -gap - 2f * s, eyeY + 28f * s)
            quadTo(-gap - 8f * s, eyeY + 22f * s, -gap - 4f * s, eyeY + 13f * s)
            close()
        }, SKY, 0.85f)
    }
    if (style.sparkle || pose.sparkle) {
        drawSparkle(sink, -56f, -48f, 7f, AMBER)
        drawSparkle(sink, 54f, -30f, 5.5f, 0xFFFFFFFF, 0.95f)
        if (pose.sparkle) {
            drawSparkle(sink, 58f, -58f, 4f, ROSE, 0.9f)
            drawSparkle(sink, -46f, 40f, 3.5f, SKY, 0.85f)
        }
    }
    if (pose.zzz || style.sleepy) {
        val a = 0.55f + 0.25f * sin(((pose.phase + 0.2f) * 2 * PI).toFloat())
        drawZ(sink, 38f, -58f, 6f, a.coerceIn(0f, 1f), ink)
        drawZ(sink, 48f, -70f, 7.5f, (a * 0.8f).coerceIn(0f, 1f), ink)
        drawZ(sink, 60f, -84f, 9f, (a * 0.6f).coerceIn(0f, 1f), ink)
    }
    if (pose.dots > 0) {
        repeat(3) { i ->
            val on = i < pose.dots
            sink.oval(42f + i * 11f, -58f - i * 3f, 3f, 3f, INK, if (on) 0.75f else 0.22f)
        }
    }
    if (pose.ring > 0f) {
        sink.stroke(ellipseV(0f, 0f, 96f, 96f), body, 4f, 0.14f + 0.18f * pose.ring)
    }
    pose.orbit?.let { angle ->
        val ox = cos(angle) * 96f
        val oy = sin(angle) * 96f
        sink.oval(ox, oy, 7f, 7f, body)
        sink.stroke(ellipseV(ox, oy, 7f, 7f), 0xFFFFFFFF, 1.6f, 0.7f)
    }
    if (pose.sparkle) {
        val p = pose.phase
        listOf(
            Triple(-88f, -20f, 0f), Triple(84f, 24f, 0.2f), Triple(-70f, 62f, 0.4f),
            Triple(78f, -62f, 0.6f), Triple(0f, -96f, 0.8f),
        ).forEach { (x, y, off) ->
            val a = (0.55f + 0.45f * sin(((p + off) * 2 * PI).toFloat())).coerceIn(0f, 1f)
            sink.oval(x, y, 3.2f, 3.2f, if (off % 0.4f == 0f) AMBER else body, a)
        }
    }
}

// ── Public composable ────────────────────────────────────────────────────────

/**
 * One Naje avatar.
 *
 * @param status when non-null, the bot status owns the face and motion (thinking → curious + bob,
 * working → attentive, done → happy, error → confused, idle → sleepy).
 * @param interactive lets the pupils follow a finger inside the canvas.
 */
@Composable
fun NajeAvatar(
    spec: NajeAvatarSpec,
    size: Dp,
    modifier: Modifier = Modifier,
    status: NajeAvatarStatus? = null,
    motion: NajeMotion = NajeMotion.IDLE,
    interactive: Boolean = false,
    animate: Boolean = true,
    staticPhase: Float = 0.18f,
) {
    val still = !animate || reducedMotion() || LocalInspectionMode.current || !MotionClock.foreground
    val activeMotion = if (status != null) status.motion() else motion
    val faceId = if (status != null) status.face() else spec.face
    val dark = IsDark

    var gazeTargetX by remember(spec) { mutableFloatStateOf(0f) }
    var gazeTargetY by remember(spec) { mutableFloatStateOf(0f) }
    val gazeX by animateFloatAsState(gazeTargetX, tween(110), label = "najeGazeX")
    val gazeY by animateFloatAsState(gazeTargetY, tween(110), label = "najeGazeY")

    val t = if (still) {
        staticPhase
    } else {
        rememberInfiniteTransition(label = "najeAvatar").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(loopMs(activeMotion), easing = LinearEasing)),
            label = "najeAvatarT",
        ).value
    }

    val gazeMod = if (interactive) {
        Modifier.pointerInput(spec, interactive) {
            val w = this.size.width.toFloat()
            val h = this.size.height.toFloat()
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    val p = e.changes.firstOrNull()?.position ?: continue
                    if (w > 0f && h > 0f) {
                        gazeTargetX = ((p.x / w) * 2f - 1f).coerceIn(-1f, 1f)
                        gazeTargetY = ((p.y / h) * 2f - 1f).coerceIn(-1f, 1f)
                    }
                    if (e.changes.none { it.pressed }) {
                        gazeTargetX = 0f
                        gazeTargetY = 0f
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Canvas(modifier.size(size).then(gazeMod)) {
        val pose = if (still) {
            NajePose(eyeOpen = if (activeMotion == NajeMotion.SLEEP) 0f else 1f, zzz = activeMotion == NajeMotion.SLEEP)
        } else {
            motionPose(activeMotion, t).let { it.copy(gazeX = it.gazeX + gazeX, gazeY = it.gazeY + gazeY) }
        }
        val canvasSize = this.size
        val k = canvasSize.minDimension / NAJE_VIEW
        val cw = canvasSize.width
        val ch = canvasSize.height
        withTransform({
            translate(cw / 2f, ch / 2f)
            rotate(pose.rot, pivot = Offset.Zero)
            scale(pose.sx * k, pose.sy * k, pivot = Offset.Zero)
            translate(pose.dx, pose.dy)
        }) {
            drawNajeAvatar(ComposeNajeSink(this), spec, faceId, pose, dark)
        }
    }
}

/** A built-in agent mark. Unknown sections fall back to the Naje Bot spec. */
@Composable
fun NajeAgentMark(
    agent: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    status: NajeAvatarStatus? = null,
    interactive: Boolean = false,
) {
    // Owner 12/07: Agent / Developer / Brand use a proper black-square line icon (like Build, UI Design, Ad), not a cartoon face.
    studioGlyph(agent)?.let { glyph -> StudioGlyphMark(glyph, size, modifier); return }
    NajeAvatar(
        NajeAgentAvatars.section(agent), size, modifier,
        status = status, motion = status?.motion() ?: NajeMotion.IDLE,
        interactive = interactive,
    )
}

// ── PNG / SVG export & share ─────────────────────────────────────────────────

/** Export pixel size clamped to the supported range (shared by PNG and SVG). */
internal fun avatarExportSize(px: Int): Int = px.coerceIn(64, 2048)

object NajeAvatarExport {
    fun pngBytes(spec: NajeAvatarSpec, dark: Boolean, px: Int = 512): ByteArray {
        val size = avatarExportSize(px)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        try {
            val canvas = androidx.compose.ui.graphics.Canvas(bmp.asImageBitmap())
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(size.toFloat(), size.toFloat())) {
                val canvasSize = this.size
                val k = canvasSize.minDimension / NAJE_VIEW
                val cw = canvasSize.width
                val ch = canvasSize.height
                withTransform({
                    translate(cw / 2f, ch / 2f)
                    scale(k, k, pivot = Offset.Zero)
                }) {
                    drawNajeAvatar(ComposeNajeSink(this), spec, spec.face, NajePose(), dark)
                }
            }
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            return out.toByteArray()
        } finally {
            bmp.recycle()
        }
    }

    fun svg(spec: NajeAvatarSpec, dark: Boolean, px: Int = 512): String {
        val size = avatarExportSize(px)
        val sink = SvgNajeSink()
        drawNajeAvatar(sink, spec, spec.face, NajePose(), dark)
        val k = size.toFloat() / NAJE_VIEW
        return buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"$size\" height=\"$size\" viewBox=\"0 0 $size $size\">\n")
            append("<title>Naje avatar ${spec.code}</title>\n")
            append("<g transform=\"translate(${size / 2f} ${size / 2f}) scale(${n(k)})\">\n")
            append(sink.out)
            append("\n</g>\n</svg>\n")
        }
    }

    suspend fun sharePng(ctx: Context, spec: NajeAvatarSpec, dark: Boolean) {
        val bytes = withContext(Dispatchers.Default) { pngBytes(spec, dark) }
        val f = write(ctx, spec.code, "png", bytes)
        share(ctx, f, "image/png")
    }

    suspend fun shareSvg(ctx: Context, spec: NajeAvatarSpec, dark: Boolean) {
        val text = withContext(Dispatchers.Default) { svg(spec, dark) }
        val f = write(ctx, spec.code, "svg", text.toByteArray())
        share(ctx, f, "image/svg+xml")
    }

    private suspend fun write(ctx: Context, code: String, ext: String, bytes: ByteArray): File =
        withContext(Dispatchers.IO) {
            val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
            File(dir, "naje-avatar-$code.$ext").apply { writeBytes(bytes) }
        }

    private fun share(ctx: Context, f: File, mime: String) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, if (Lang.en) "Share avatar" else "مشاركة الأفاتار").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (ctx !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(chooser)
    }
}

/** Convenience for call sites that persist a bot record as JSON. */
fun NajeAvatarSpec.toJson(): JSONObject = JSONObject().put("avatar_spec", code)

// ── Avatar studio ────────────────────────────────────────────────────────────

@Composable
private fun NajeStudioChip(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(if (on) W.ink else W.canvas)
            .border(1.dp, if (on) W.ink else W.line, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (on) W.inverse else W.zinc700,
            fontSize = 12.sp,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun NajePickCell(
    selected: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp))
            .background(if (selected) W.zinc100 else W.canvas)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) W.ink else W.line.copy(alpha = .9f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        content()
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = if (selected) W.ink else W.zinc700,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun NajePickRows(
    count: Int,
    columns: Int,
    selected: Int,
    onPick: (Int) -> Unit,
    label: (Int) -> String,
    cell: @Composable (Int) -> Unit,
) {
    val ids = (1..count).toList()
    ids.chunked(columns).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { id ->
                Box(Modifier.weight(1f)) {
                    NajePickCell(selected == id, label(id), Modifier.fillMaxWidth(), onClick = { onPick(id) }) { cell(id) }
                }
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/**
 * Avatar studio used by the bot profile: shape / face / colour tabs, random, live preview,
 * motion and status previews, and 512px PNG + SVG sharing.
 */
@Composable
fun NajeAvatarStudio(
    spec: NajeAvatarSpec,
    onChange: (NajeAvatarSpec) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = IsDark
    var tab by remember { mutableIntStateOf(0) }
    var motion by remember { mutableStateOf(NajeMotion.IDLE) }
    var status by remember { mutableStateOf<NajeAvatarStatus?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    val tabs = listOf(
        if (Lang.en) "Shape" else "شكل",
        if (Lang.en) "Face" else "وجه",
        if (Lang.en) "Colour" else "لون",
    )

    // One export at a time: rapid taps must not write the same file twice or open stacked choosers.
    var exporting by remember { mutableStateOf(false) }

    fun export(kind: Int) {
        if (exporting) return
        exporting = true
        toast = null
        scope.launch {
            try {
                runCatching {
                    if (kind == 0) NajeAvatarExport.sharePng(ctx, spec, dark) else NajeAvatarExport.shareSvg(ctx, spec, dark)
                }.onFailure { toast = if (Lang.en) "Could not export the avatar" else "ما قدرنا نصدّر الأفاتار" }
            } finally {
                exporting = false
            }
        }
    }

    Column(modifier) {
        Box(
            Modifier.fillMaxWidth().height(188.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(W.elevated)
                .border(1.dp, W.line.copy(alpha = .8f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(156.dp).clip(CircleShape)
                    .background(if (dark) Color(0x14000000) else Color(0x0A09090B)),
                contentAlignment = Alignment.Center,
            ) {
                NajeAvatar(spec, 150.dp, status = status, motion = motion, interactive = true)
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (Lang.en) "Your assistant's look" else "شكل مساعدك",
                    color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                )
                Text(
                    spec.code,
                    color = W.muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                )
            }
            NajeStudioChip(if (Lang.en) "Surprise me" else "فاجئني", false) {
                val next = NajeAvatarSpec.random()
                onChange(next)
                status = null
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tabs.forEachIndexed { i, label ->
                NajeStudioChip(label, tab == i, Modifier.weight(1f)) { tab = i }
            }
        }

        Spacer(Modifier.height(10.dp))

        when (tab) {
            0 -> NajePickRows(8, 4, spec.shape, { onChange(spec.copy(shape = it)) }, { NajeAvatarShape.of(it).title }) { id ->
                NajeAvatar(spec.copy(shape = id), 34.dp, animate = false, motion = NajeMotion.NONE)
            }
            1 -> NajePickRows(16, 4, spec.face, { onChange(spec.copy(face = it)) }, { NajeAvatarFace.of(it).title }) { id ->
                NajeAvatar(spec.copy(face = id), 32.dp, animate = false, motion = NajeMotion.NONE)
            }
            else -> NajePickRows(12, 4, spec.color, { onChange(spec.copy(color = it)) }, { najeAvatarColor(it).title }) { id ->
                val c = najeAvatarColor(id)
                Box(
                    Modifier.size(30.dp).clip(CircleShape)
                        .background(Color(c.body(dark)))
                        .border(1.dp, Color(c.edge(dark)), CircleShape),
                )
            }
        }

        Text(
            if (Lang.en) "Status" else "الحالة",
            color = W.muted, fontSize = 11.sp, letterSpacing = 1.2.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NajeAvatarStatus.values().forEach { st ->
                NajeStudioChip(st.title, status == st) {
                    status = if (status == st) null else st
                    if (status == null) motion = NajeMotion.IDLE
                }
            }
        }

        Text(
            if (Lang.en) "Animation" else "حركة",
            color = W.muted, fontSize = 11.sp, letterSpacing = 1.2.sp,
            modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NajeMotion.values().filter { it != NajeMotion.NONE }.forEach { m ->
                NajeStudioChip(m.title, status == null && motion == m) {
                    status = null
                    motion = m
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(W.ink)
                    .clickable(enabled = !exporting) { export(0) }.padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (Lang.en) "PNG 512" else "PNG ٥١٢", color = W.inverse, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(W.canvas)
                    .border(1.dp, W.line, RoundedCornerShape(14.dp))
                    .clickable(enabled = !exporting) { export(1) }.padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("SVG", color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            toast ?: if (Lang.en) "Transparent, ready to share." else "شفاف وجاهز للمشاركة.",
            color = if (toast == null) W.muted else W.rose,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}


/** Line icon for studios that must not show a face avatar (owner 12/07). Null keeps the regular Naje avatar. */
fun studioGlyph(agent: String?): androidx.compose.ui.graphics.vector.ImageVector? = when (agent?.trim()?.lowercase()) {
    "agent", "naje_agent", "autonoma" -> androidx.compose.material.icons.Icons.Outlined.AutoAwesome
    "developer", "dev", "code", "naje_dev" -> androidx.compose.material.icons.Icons.Outlined.Terminal
    "brand", "naje_brand" -> androidx.compose.material.icons.Icons.Outlined.Palette
    "build", "naje_build", "builder" -> androidx.compose.material.icons.Icons.Outlined.Build
    "cv", "naje_cv", "resume" -> androidx.compose.material.icons.Icons.Outlined.Description
    "prompt", "naje_prompt" -> androidx.compose.material.icons.Icons.Outlined.EditNote
    // 229: no face icons anywhere — every other built-in agent gets the Naje line mark.
    else -> androidx.compose.material.icons.Icons.Outlined.AutoAwesome
}

@Composable
fun StudioGlyphMark(glyph: androidx.compose.ui.graphics.vector.ImageVector, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.31f)).background(if (IsDark) Color.White.copy(.10f) else Color(0xFF09090B)),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(glyph, null, Modifier.size(size * 0.54f), tint = if (IsDark) W.ink else Color.White)
    }
}
