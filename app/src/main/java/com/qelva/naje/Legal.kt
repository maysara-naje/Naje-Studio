package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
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

/** Shown once after the first successful sign-in. Same Firestore field as the web (users/{uid}.hasAcceptedTerms) plus termsAcceptedAt/termsVersion. */
@Composable fun ConsentGate(preview: Boolean, force: Boolean = false, content: @Composable () -> Unit) {
    val ctx = LocalContext.current; val p = remember { ctx.getSharedPreferences("naje", 0) }
    // Follow sign-in live: signed-out users must reach the sign-in screen (inside content);
    // consent is shown right after sign-in, before onboarding collects any name/age.
    var uid by remember { mutableStateOf(Backend.uid) }
    DisposableEffect(Unit) {
        val l = com.google.firebase.auth.FirebaseAuth.AuthStateListener { uid = it.currentUser?.uid }
        Backend.auth?.addAuthStateListener(l); onDispose { Backend.auth?.removeAuthStateListener(l) }
    }
    if (!preview && !force && uid == null) { content(); return }
    val key = "terms_ok_" + (uid ?: "preview")
    // Never trust the local pref as a substitute for the server: always re-check on uid/force change.
    // The pref stays only as a fast display cache written after a verified accept.
    var state by remember(uid, force) { mutableStateOf(if (force) 1 else if (preview) 2 else 0) } // 0 checking, 1 show, 2 accepted
    LaunchedEffect(uid, force) {
        if (preview || force) return@LaunchedEffect
        val u = uid ?: return@LaunchedEffect
        val remote = runCatching { Backend.fsGet("users", u) }.getOrNull()
        val okRemote = remote?.optBoolean("hasAcceptedTerms") == true &&
            remote.optString("termsVersion") == TERMS_VERSION
        if (okRemote) { p.edit().putBoolean(key, true).apply(); state = 2 } else state = 1 }
    when (state) {
        2 -> content()
        0 -> Box(Modifier.fillMaxSize()) { Box(Modifier.align(androidx.compose.ui.Alignment.Center)) { NajeThinking() } }
        else -> Consent(preview) { p.edit().putBoolean(key, true).apply(); state = 2 }
    }
}

@Composable private fun Consent(preview: Boolean, onAccepted: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val list = rememberLazyListState()
    val blocks: List<Pair<String, String>>? = remember(Lang.en) {
        val t = legal(ctx, "terms") ?: return@remember null
        val p = legal(ctx, "privacy") ?: return@remember null
        t + ("hr" to "") + p
    }
    val loadFailed = blocks == null || blocks.isEmpty()
    val atEnd by remember { derivedStateOf { !list.canScrollForward && list.layoutInfo.totalItemsCount > 0 } }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    val hap = androidx.compose.ui.platform.LocalHapticFeedback.current
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp)) {
            Text(tr(R.string.s_e066d7ca), style = MaterialTheme.typography.headlineSmall, color = Ink)
            InkAccent(Modifier.padding(top = 6.dp).size(64.dp, 10.dp))
            Text(tr(R.string.consent_hint), color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        }
        NajeDivider(Modifier.padding(top = 16.dp))
        if (loadFailed) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp)) {
                Text(
                    if (Lang.en) "Couldn't load the text, try again" else "تعذّر تحميل النص، جرّب من جديد",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp)) {
                items(blocks!!) { (tag, text) -> if (tag == "hr") NajeDivider(Modifier.padding(top = 28.dp)) else LegalBlock(tag, text) }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
        NajeDivider()
        Column(Modifier.padding(24.dp)) {
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)) }
            Button({ hap.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); busy = true; err = null
                scope.launch {
                    val u = Backend.uid
                    if (!preview && u == null) {
                        err = if (Lang.en) "Sign in first" else "سجّل دخولك أولاً"
                        busy = false
                        return@launch
                    }
                    runCatching {
                        if (!preview) {
                            val id = Backend.uid ?: error("no uid")
                            Backend.fsPatch("users", id, JSONObject().put("hasAcceptedTerms", true).put("termsAcceptedAt", java.time.Instant.now().toString()).put("termsVersion", TERMS_VERSION))
                        }
                    }
                        .onSuccess { onAccepted() }.onFailure { err = it.message }
                    busy = false } },
                Modifier.fillMaxWidth().height(52.dp).pressScale(), enabled = atEnd && !busy && !loadFailed, shape = RoundedCornerShape(26.dp)) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(tr(if (atEnd) R.string.consent_agree else R.string.consent_scroll)) }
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
