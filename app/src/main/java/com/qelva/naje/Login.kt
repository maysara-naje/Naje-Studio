package com.qelva.naje

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.withLink
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val TAG_AR = listOf("لا أحد يعلم ما حدود ما أستطيع فعله", "من فكرة واحدة إلى صورة وصوت وفيديو", "أبني معك، طبقةً فوق طبقة", "اكتب ما تتخيّله، والباقي عليّ", "بنية تحتية لكل ما تريد أن تصنعه")
private val TAG_EN = listOf("No one knows the limits of what I can do", "From one idea to image, voice and video", "Building with you, layer upon layer", "Write what you imagine, leave the rest to me", "Infrastructure for everything you want to make")

/** Landing login: wordmark over an animated perspective grid with drifting connected nodes, typewriter tagline, pill buttons. */
@Composable
fun LoginScreen(still: Boolean = false, startEmail: Boolean = false, onDone: () -> Unit) {
    var email by remember { mutableStateOf(startEmail) }
    AnimatedContent(email, label = "login") { e -> if (e) EmailLogin({ email = false }, onDone) else Landing(still, { email = true }, onDone) }
}

@Composable
private fun Landing(still: Boolean, onEmail: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    val en = Lang.en
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
            Row {
                Text("Naje", fontSize = 76.sp, fontWeight = FontWeight.Bold, letterSpacing = (-3).sp, color = Ink, lineHeight = 80.sp, modifier = Modifier.alignByBaseline())
                Text("Studio", fontSize = 18.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp, color = Muted, modifier = Modifier.alignByBaseline().padding(start = 6.dp))
            }
        }
        Infra(still, Modifier.fillMaxWidth().requiredWidth(LocalConfiguration.current.screenWidthDp.dp).height(120.dp))
        Spacer(Modifier.height(20.dp))
        Typewriter(if (en) TAG_EN else TAG_AR, still)
        Spacer(Modifier.weight(1f))
        Pill(busy, { Image(painterResource(R.drawable.ic_google), null, Modifier.size(18.dp)) }, if (en) "Continue with Google" else "المتابعة باستخدام Google") {
            busy = true; err = null; scope.launch { runCatching { Backend.googleSignIn(ctx) }.onSuccess { onDone() }.onFailure {
                err = when (it) { is androidx.credentials.exceptions.GetCredentialCancellationException -> null
                    is androidx.credentials.exceptions.NoCredentialException -> if (en) "No Google account on this device" else "ما في حساب Google على الجهاز"
                    else -> authError(it) } }; busy = false } }
        Spacer(Modifier.height(12.dp))
        Pill(false, { Icon(Icons.Outlined.AlternateEmail, null, Modifier.size(18.dp), tint = Ink) }, if (en) "Continue with email" else "المتابعة باستخدام الإيميل", onEmail)
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
        Spacer(Modifier.height(40.dp))
        val uri = androidx.compose.ui.platform.LocalUriHandler.current
        val link = androidx.compose.ui.text.SpanStyle(color = Ink, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
        fun lk(url: String) = androidx.compose.ui.text.LinkAnnotation.Url(url, androidx.compose.ui.text.TextLinkStyles(link)) { uri.openUri(url) }
        val terms = androidx.compose.ui.text.buildAnnotatedString {
            append(if (en) "By continuing you agree to the " else "بالمتابعة فإنك توافق على ")
            withLink(lk(BuildConfig.API_BASE + "/Terms-of-Service")) { append(if (en) "Terms" else "الشروط") }
            append(if (en) " and " else " و")
            withLink(lk(BuildConfig.API_BASE + "/Privacy-Policy")) { append(if (en) "Privacy Policy" else "سياسة الخصوصية") }
        }
        Text(terms, color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 18.sp, modifier = Modifier.padding(bottom = 24.dp).heightIn(min = 48.dp).wrapContentHeight())
    }
}

@Composable
private fun Pill(busy: Boolean, icon: @Composable () -> Unit, label: String, onClick: () -> Unit) {
    Surface(onClick, Modifier.fillMaxWidth().height(56.dp), enabled = !busy, shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else icon()
            Spacer(Modifier.width(12.dp)); Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Ink)
        }
    }
}

@Composable
private fun Typewriter(lines: List<String>, still: Boolean) {
    var shown by remember(lines) { mutableStateOf(if (still) lines[0] else "") }
    var caret by remember { mutableStateOf(true) }
    if (!still) {
        LaunchedEffect(lines) { var i = 0; while (true) { val l = lines[i % lines.size]
            for (k in 1..l.length) { shown = l.take(k); delay(55) }; delay(1800)
            for (k in l.length downTo 0) { shown = l.take(k); delay(22) }; delay(350); i++ } }
        LaunchedEffect(Unit) { while (true) { delay(530); caret = !caret } }
    }
    Row(Modifier.height(28.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(shown, fontSize = 16.sp, color = Muted)
        Box(Modifier.padding(start = 3.dp).width(2.dp).height(18.dp).background(if (caret) Ink else Color.Transparent))
    }
}

/** Perspective grid receding to a horizon, lines streaming toward the viewer, with a few nodes joined by thin links. */
@Composable
private fun Infra(still: Boolean, modifier: Modifier) {
    val t = if (still) 0.35f else rememberInfiniteTransition(label = "grid").animateFloat(0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "t").value
    val line = MaterialTheme.colorScheme.onSurface; val node = MaterialTheme.colorScheme.onSurface
    Canvas(modifier) {
        val w = size.width; val h = size.height; val hz = 0f; val vp = Offset(w / 2, -h * 0.9f)
        drawLine(line.copy(alpha = .22f), Offset(0f, hz), Offset(w, hz), 1.2f)
        val rows = 9
        for (r in 0 until rows) { val f = ((r + t) / rows); val y = hz + h * f * f
            drawLine(line.copy(alpha = (.05f + .10f * (1 - f))), Offset(0f, y), Offset(w, y), 1f) }
        val cols = 22
        for (c in -cols..cols) { val xb = w / 2 + c * (w / 10f)
            val k = (hz - vp.y) / (h - vp.y); val xt = vp.x + (xb - vp.x) * k
            drawLine(line.copy(alpha = .07f), Offset(xt, hz), Offset(xb, h), 1f) }
        // nodes on grid intersections
        val pts = listOf(.18f to .30f, .34f to .62f, .52f to .22f, .68f to .55f, .84f to .34f, .45f to .85f)
        val ph = t * 2 * Math.PI.toFloat()
        val p = pts.mapIndexed { i, (x, y) -> Offset(w * x + 6f * kotlin.math.sin(ph + i), hz + h * y * y + 3f * kotlin.math.cos(ph + i * 1.7f)) }
        listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 1 to 5, 3 to 5).forEach { (a, b) -> drawLine(line.copy(alpha = .22f), p[a], p[b], 1.2f) }
        p.forEachIndexed { i, o -> drawCircle(node.copy(alpha = .7f), if (i == 2) 4.5f else 3.5f, o) }
    }
}

/** App language flag (Arabic default). Wired to the settings language switch. */
object Lang { var en by mutableStateOf(false) }
