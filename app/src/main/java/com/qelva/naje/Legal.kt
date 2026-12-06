package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** Terms + Privacy text, generated from the website's TermsOfService/PrivacyPolicy pages and i18n packs (tools/legal.ts → assets/legal.json). */
const val TERMS_VERSION = "2026-07-15"
private fun legal(ctx: Context, doc: String): List<Pair<String, String>>? = runCatching {
    val o = JSONObject(ctx.assets.open("legal.json").bufferedReader().readText()).getJSONObject(if (Lang.en) "en" else "ar").getJSONArray(doc)
    (0 until o.length()).map { o.getJSONArray(it).let { a -> a.getString(0) to a.getString(1) } }
}.getOrNull()

@Composable private fun LegalBlock(tag: String, text: String) = when (tag) {
    "h1" -> Text(text, style = MaterialTheme.typography.headlineSmall, color = Ink, modifier = Modifier.padding(top = 24.dp, bottom = 4.dp))
    "h2" -> Text(text, style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(top = 20.dp, bottom = 6.dp))
    "h3" -> Text(text, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.padding(top = 12.dp))
    "li" -> Row(Modifier.padding(vertical = 3.dp)) { Text("•  ", color = Muted); Text(text, color = Ink, style = MaterialTheme.typography.bodyMedium) }
    else -> Text(text, color = Ink.copy(alpha = .85f), style = MaterialTheme.typography.bodyMedium, lineHeight = 24.sp)
}

/** Local consent memory. "terms_pre" is the welcome-screen checkbox (before sign-in, no uid yet);
 *  "terms_ok_<uid>" is the per-account cache written after a verified/attempted server accept. */
object ConsentStore {
    private fun p(c: Context) = c.getSharedPreferences("naje", 0)
    fun pre(c: Context) = p(c).getString("terms_pre", "") == TERMS_VERSION
    fun setPre(c: Context, on: Boolean) = p(c).edit().putString("terms_pre", if (on) TERMS_VERSION else "").apply()
    fun ok(c: Context, uid: String) = p(c).getBoolean("terms_ok_$uid", false)
    fun mark(c: Context, uid: String) = p(c).edit().putBoolean("terms_ok_$uid", true).apply()
    /** Same Firestore field as the web (users/{uid}.hasAcceptedTerms) plus termsAcceptedAt/termsVersion. */
    suspend fun saveRemote(uid: String) = runCatching {
        Backend.fsPatch("users", uid, JSONObject().put("hasAcceptedTerms", true).put("termsAcceptedAt", java.time.Instant.now().toString()).put("termsVersion", TERMS_VERSION))
    }.isSuccess
}

/**
 * Consent never blocks a signed-in user who already agreed: agreement is given on the welcome screen
 * checkbox (before sign-in) and synced to the account right after sign-in. Only a signed-in account with
 * no record anywhere (e.g. signed in on an old build) sees a light one-tap card — never a scroll-to-end wall.
 */
@Composable fun ConsentGate(preview: Boolean, force: Boolean = false, content: @Composable () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var uid by remember { mutableStateOf(Backend.uid) }
    DisposableEffect(Unit) {
        val l = com.google.firebase.auth.FirebaseAuth.AuthStateListener { uid = it.currentUser?.uid }
        Backend.auth?.addAuthStateListener(l); onDispose { Backend.auth?.removeAuthStateListener(l) }
    }
    if (!preview && !force && uid == null) { content(); return }
    val u = uid
    val localOk = u != null && (ConsentStore.ok(ctx, u) || ConsentStore.pre(ctx))
    var state by remember(uid, force) { mutableStateOf(if (force) 1 else if (preview || localOk) 2 else 0) } // 0 checking, 1 light card, 2 accepted
    LaunchedEffect(uid, force) {
        if (preview || force || u == null) return@LaunchedEffect
        val remote = withTimeoutOrNull(6000) { runCatching { Backend.fsGet("users", u) }.getOrNull() }
        when {
            remote?.optBoolean("hasAcceptedTerms") == true -> { ConsentStore.mark(ctx, u); state = 2 }
            ConsentStore.ok(ctx, u) || ConsentStore.pre(ctx) -> { if (ConsentStore.saveRemote(u)) ConsentStore.mark(ctx, u); state = 2 }
            else -> if (state != 2) state = 1
        }
    }
    when (state) {
        2 -> content()
        0 -> Box(Modifier.fillMaxSize()) { Box(Modifier.align(Alignment.Center)) { NajeThinking() } }
        else -> LightConsent { ConsentStore.setPre(ctx, true); val id = Backend.uid
            if (id != null) { ConsentStore.mark(ctx, id); scope.launch { ConsentStore.saveRemote(id) } }
            state = 2 }
    }
}

/** One tappable sentence: "أوافق على شروط الخدمة وسياسة الخصوصية" with both documents opening in a sheet. */
@Composable fun ConsentText(color: Color, onDoc: (String) -> Unit, prefix: String? = null, fontSize: Int = 13) {
    val link = SpanStyle(color = Ink, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline)
    val s = buildAnnotatedString {
        append(prefix ?: if (Lang.en) "I agree to the " else "أوافق على ")
        withLink(LinkAnnotation.Clickable("terms", TextLinkStyles(link)) { onDoc("terms") }) { append(if (Lang.en) "Terms of Service" else "شروط الخدمة") }
        append(if (Lang.en) " and the " else " و")
        withLink(LinkAnnotation.Clickable("privacy", TextLinkStyles(link)) { onDoc("privacy") }) { append(if (Lang.en) "Privacy Policy" else "سياسة الخصوصية") }
    }
    Text(s, color = color, fontSize = fontSize.sp, lineHeight = (fontSize + 8).sp)
}

@Composable private fun LightConsent(onAccepted: () -> Unit) {
    var doc by remember { mutableStateOf<String?>(null) }
    val hap = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding().padding(24.dp)) {
        Column(Modifier.align(Alignment.Center).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tile).padding(24.dp)) {
            Text(if (Lang.en) "One quick step" else "خطوة صغيرة وبنبلّش", style = MaterialTheme.typography.titleLarge, color = Ink)
            InkAccent(Modifier.padding(top = 6.dp).size(56.dp, 10.dp))
            Spacer(Modifier.height(12.dp))
            ConsentText(Muted, { doc = it }, prefix = if (Lang.en) "To continue, please agree to the " else "للمتابعة، وافق على ", fontSize = 15)
            Spacer(Modifier.height(20.dp))
            Button({ hap.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); onAccepted() },
                Modifier.fillMaxWidth().height(52.dp).pressScale(), shape = RoundedCornerShape(26.dp)) {
                Text(if (Lang.en) "Agree and continue" else "أوافق وأكمل", fontWeight = FontWeight.SemiBold) }
        }
    }
    doc?.let { LegalSheet(it) { doc = null } }
}

/** Terms / Privacy in a bottom sheet (welcome screen + light consent). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun LegalSheet(doc: String, onClose: () -> Unit) {
    val ctx = LocalContext.current; val blocks = remember(doc, Lang.en) { legal(ctx, doc) }
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Tile) {
        if (blocks == null || blocks.isEmpty()) {
            Text(if (Lang.en) "Couldn't load the text, try again" else "تعذّر تحميل النص، جرّب من جديد",
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(24.dp))
        } else {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 640.dp), contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 32.dp)) { items(blocks) { (t, x) -> LegalBlock(t, x) } }
        }
    }
}

/** In-app reader for Settings → Terms / Privacy. */
@Composable fun LegalReader(doc: String, onClose: () -> Unit) = Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
    val ctx = LocalContext.current; val blocks = remember(doc, Lang.en) { legal(ctx, doc) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp)) { IconButton(onClose) { Icon(Icons.Outlined.Close, tr(R.string.s_eed790a8)) } }
            if (blocks == null || blocks.isEmpty()) {
                Text(
                    if (Lang.en) "Couldn't load the text, try again" else "تعذّر تحميل النص، جرّب من جديد",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 32.dp)) { items(blocks) { (t, x) -> LegalBlock(t, x) } }
            }
        }
    }
}
