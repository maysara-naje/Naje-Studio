package com.qelva.naje

import android.content.Context
import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.google.firebase.auth.EmailAuthProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private fun p(ctx: Context, k: String) = WebData.t(ctx, "shell.profile.$k")

/** Port of Profile.tsx: credentials (password/email), preferences, data export, account deletion. */
@Composable fun ProfileExtras(preview: Boolean, onOut: () -> Unit, showDelete: Boolean = true) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("naje", Context.MODE_PRIVATE) }
    var msg by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var form by remember { mutableStateOf(if (preview && PreviewFlags.sub in listOf("password", "pricing")) PreviewFlags.sub else "") }
    SystemEntry.bindMemory { form = "memory" }
    var busy by remember { mutableStateOf(false) }
    val user = Backend.auth?.currentUser
    val hasPassword = preview || user?.providerData?.any { it.providerId == "password" } == true
    var cur by remember { mutableStateOf("") }; var n1 by remember { mutableStateOf("") }; var n2 by remember { mutableStateOf("") }; var mail by remember { mutableStateOf("") }
    var del by remember { mutableIntStateOf(0) }
    PrivacyControls.bindDelete { del = 1 }

    Column(Modifier.fillMaxWidth().animateContentSize()) {
        Text(p(ctx, "credentialsHint"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp))
        msg?.let { (t, ok) -> Text(t, color = if (ok) Ink else MaterialTheme.colorScheme.error, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).clickable { msg = null }) }
        Row2(Icons.Outlined.Password, if (hasPassword) tr(R.string.pf_change_password) else p(ctx, "linkPasswordShort"), if (hasPassword) p(ctx, "passwordUpdateHint") else p(ctx, "passwordLinkHint"), open = form == "password") { form = if (form == "password") "" else "password"; msg = null }
        if (form == "password") Column(Modifier.padding(start = 60.dp, end = 16.dp, bottom = 8.dp)) {
            if (hasPassword) Field(cur, { cur = it }, tr(R.string.pf_current_password), secret = true)
            Field(n1, { n1 = it }, tr(R.string.pf_new_password), secret = true, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Field(n2, { n2 = it }, tr(R.string.pf_confirm_password), secret = true, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Btn(if (hasPassword) p(ctx, "confirmPasswordChange") else p(ctx, "saveLinkPassword"), busy) {
                if (n1.length < 6) { msg = p(ctx, "passwordMin") to false; return@Btn }
                if (n1 != n2) { msg = WebData.t(ctx, "auth.errPasswordsDontMatch") to false; return@Btn }
                val u = user; val email = u?.email; if (u == null || email == null) { msg = p(ctx, "reloginPassword") to false; return@Btn }; busy = true
                scope.launch { runCatching {
                    if (hasPassword) { u.reauthenticate(EmailAuthProvider.getCredential(email, cur)).await(); u.updatePassword(n1).await(); p(ctx, "passwordChanged") }
                    else { u.linkWithCredential(EmailAuthProvider.getCredential(email, n1)).await(); p(ctx, "passwordLinked") } }
                    .onSuccess { msg = it to true; form = ""; cur = ""; n1 = ""; n2 = "" }
                    .onFailure { e -> val m = e.message.orEmpty(); msg = when { "password is invalid" in m || "INVALID_LOGIN" in m || "credential" in m -> p(ctx, "wrongCurrentPassword"); "recent" in m -> p(ctx, "reloginPassword"); "WEAK" in m || "weak" in m -> p(ctx, "passwordWeak"); else -> p(ctx, "passwordProcessError") } to false }
                    busy = false } } }
        SetDivider()
        Row2(Icons.Outlined.Toll, tr(R.string.pr_title), tr(R.string.pr_sub), open = form == "pricing") { form = if (form == "pricing") "" else "pricing"; msg = null }
        if (form == "pricing") PricingTable(preview)
        SetDivider()
        Row2(Icons.Outlined.AlternateEmail, p(ctx, "accountEmail"), p(ctx, "currentEmail") + " " + (if (preview) "you@example.com" else user?.email ?: "—"), open = form == "email") { form = if (form == "email") "" else "email"; msg = null }
        if (form == "email") Column(Modifier.padding(start = 60.dp, end = 16.dp, bottom = 8.dp)) {
            Field(mail, { mail = it }, tr(R.string.pf_new_email), kb = KeyboardType.Email)
            if (hasPassword) Field(cur, { cur = it }, p(ctx, "currentPasswordConfirm"), secret = true, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Text(p(ctx, "emailVerifyNote"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            Btn(tr(R.string.pf_send_link), busy) {
                val u = user; val email = u?.email; if (u == null || email == null) { msg = p(ctx, "reloginEmail") to false; return@Btn }; val target = mail.trim().lowercase()
                if (target.isEmpty() || target == email.lowercase()) { msg = p(ctx, "emailMustDiffer") to false; return@Btn }
                if (hasPassword && cur.isEmpty()) { msg = p(ctx, "needCurrentPassword") to false; return@Btn }
                busy = true
                scope.launch { runCatching { if (hasPassword) u.reauthenticate(EmailAuthProvider.getCredential(email, cur)).await(); u.verifyBeforeUpdateEmail(target).await() }
                    .onSuccess { msg = p(ctx, "emailLinkSent").replace("{{email}}", target) to true; form = "" }
                    .onFailure { e -> val m = e.message.orEmpty(); msg = when { "already" in m -> p(ctx, "emailInUse"); "recent" in m -> p(ctx, "reloginEmail"); "credential" in m || "password" in m -> p(ctx, "wrongCurrentPassword"); else -> p(ctx, "emailChangeError") } to false }
                    busy = false } } }

        NajeDivider(Modifier.padding(vertical = 10.dp))
        Row2(Icons.Outlined.Psychology, Loc.pick("ذاكرة المحادثات", "Chat memory"), Loc.pick("شو بيتذكّر ناجي بين المحادثات. نفس قائمة الموقع.", "What Naje keeps across chats. Same list as the website."), open = form == "memory") { form = if (form == "memory") "" else "memory"; msg = null }
        if (form == "memory") Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) { ChatMemoryPanel() }
        listOf(
            // DETAILS #153 — notification preferences per type
            Triple("pref_notify_realtime", tr(R.string.pf_push), Icons.Outlined.NotificationsActive),
            Triple("pref_notify_runs", Loc.pick("تشغيلات جاهزة", "Runs finished"), Icons.Outlined.CheckCircle),
            Triple("pref_notify_balance", Loc.pick("رصيد منخفض", "Low balance"), Icons.Outlined.AccountBalanceWallet),
            Triple("pref_notify_offers", Loc.pick("عروض", "Offers"), Icons.Outlined.LocalOffer)).forEach { (k, l, ic) -> var on by remember { mutableStateOf(prefs.getBoolean(k, true)) }
            SetDivider()
            val toggle: (Boolean) -> Unit = { v -> on = v; prefs.edit().putBoolean(k, v).apply(); if (k == "pref_notify_realtime") msg = p(ctx, if (v) "pushOn" else "pushOff") to true }
            Row(Modifier.fillMaxWidth().clickable { toggle(!on) }.heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                SetIcon(ic); Text(l, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 12.dp).weight(1f))
                Switch(on, toggle,
                    colors = SwitchDefaults.colors(checkedTrackColor = NajeAccent.color, checkedThumbColor = NajeAccent.onColor, uncheckedTrackColor = W.zinc100, uncheckedBorderColor = W.line, uncheckedThumbColor = W.muted)) } }

        NajeDivider(Modifier.padding(vertical = 10.dp))
        Row2(Icons.Outlined.Download, tr(R.string.pf_export), tr(R.string.pf_export_sub)) { if (busy) return@Row2; if (preview) { msg = p(ctx, "exportFail") to false; return@Row2 }; busy = true
            scope.launch { runCatching { exportAll(ctx) }.onSuccess { msg = p(ctx, "exportOk") to true }.onFailure { msg = p(ctx, "exportFail") to false }; busy = false } }
        if (showDelete) { SetDivider(); Row2(Icons.Outlined.DeleteForever, tr(R.string.pf_danger), p(ctx, "deleteModalRest"), danger = true) { del = 1 } }
    }
    // DETAILS #281 — typed confirmation on the final step
    var delConfirm by remember { mutableStateOf("") }
    val needType = Loc.pick("حذف", "DELETE")
    if (del > 0) AlertDialog({ del = 0; delConfirm = "" },
        title = { Text(if (del == 1) p(ctx, "deleteModalTitle") else p(ctx, "deleteFinalWarn"), fontWeight = FontWeight.Bold) },
        text = { Column {
            if (del == 1) {
                Text(p(ctx, "deleteModalBody")); Text(p(ctx, "deleteModalStrong"), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)); Text(p(ctx, "deleteModalRest"), color = Muted, modifier = Modifier.padding(top = 8.dp))
            } else {
                Text(p(ctx, "deleteFinalBody"))
                Text(Loc.pick("اكتب $needType للتأكيد", "Type $needType to confirm"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                OutlinedTextField(delConfirm, { delConfirm = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, shape = RoundedCornerShape(12.dp))
            }
        } },
        confirmButton = { TextButton({
            if (del == 1) { del = 2; delConfirm = "" }
            else if (delConfirm.trim() == needType) {
                del = 0; delConfirm = ""; busy = true
                scope.launch { runCatching { Backend.deleteAccount() }.onSuccess { Backend.auth?.signOut(); onOut() }.onFailure { msg = (it.message ?: p(ctx, "deleteError")) to false }; busy = false }
            }
        }, enabled = del == 1 || delConfirm.trim() == needType) {
            Text(if (del == 1) p(ctx, "deleteContinue") else p(ctx, "deleteConfirmBtn"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton({ del = 0; delConfirm = "" }) { Text(p(ctx, "deleteCancel")) } })
}

@Composable private fun Row2(icon: androidx.compose.ui.graphics.vector.ImageVector, a: String, b: String, danger: Boolean = false, open: Boolean? = null, go: () -> Unit) =
    Row(Modifier.fillMaxWidth().pressScale(.99f).clickable { go() }.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SetIcon(icon)
        Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(a, color = if (danger) MaterialTheme.colorScheme.error else Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium); if (b.isNotBlank()) Text(b, color = Muted, fontSize = 12.sp, lineHeight = 18.sp, maxLines = 2) }
        Icon(when (open) { true -> Icons.Outlined.ExpandLess; false -> Icons.Outlined.ExpandMore; null -> if (!Lang.rtl) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft }, null, Modifier.size(18.dp), tint = Muted) }

@Composable private fun Btn(l: String, busy: Boolean, go: () -> Unit) = Button(go, Modifier.fillMaxWidth().padding(top = 10.dp).height(48.dp).pressScale(), enabled = !busy, shape = RoundedCornerShape(24.dp),
    colors = ButtonDefaults.buttonColors(NajeAccent.color, NajeAccent.onColor)) { if (busy) NajeThinking(20.dp) else Text(l, fontWeight = FontWeight.Bold) }

/** Web handleExportData: { exportedAt, user, chats, messages } as JSON, shared. */
private suspend fun exportAll(ctx: Context) {
    val uid = Backend.uid ?: error("auth"); val u = Backend.auth?.currentUser
    val chats = Backend.fsQuery("chats", mapOf("ownerId" to uid), 1000); val msgs = Backend.fsQuery("messages", mapOf("ownerId" to uid), 5000)
    val o = JSONObject().put("exportedAt", java.time.Instant.now().toString()).put("user", JSONObject().put("uid", uid).put("email", u?.email).put("displayName", u?.displayName))
        .put("chats", JSONArray(chats)).put("messages", JSONArray(msgs))
    val name = WebData.t(ctx, "shell.profile.backupTitle").replace("{{name}}", (u?.displayName ?: "").ifBlank { "naje" }).replace(Regex("\\s+"), "_")
    val f = File(File(ctx.cacheDir, "docs").apply { mkdirs() }, "$name.json"); f.writeText(o.toString(2))
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
}

/** Live point costs from GET /api/pricing/current (the same config the server charges with). */
@Composable private fun PricingTable(preview: Boolean) {
    var cfg by remember { mutableStateOf<JSONObject?>(if (preview) JSONObject("""{"image":{"liteBase":1.5,"base":3,"proBase":6},"video":{"perSecond":2},"document":{"pptx_bracket1_cost":3,"word_bracket1_cost":2,"a4PerPage":5},"ui":{"perGeneration":1},"voice":{"costPerClip":4,"per100Words":2}}""") else null) }
    var err by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    if (!preview) LaunchedEffect(attempt) { err = false; runCatching { cfg = JSONObject(Backend.get("/api/pricing/current")) }.onFailure { err = true } }
    fun n(o: String, k: String) = cfg?.optJSONObject(o)?.opt(k)?.toString()?.removeSuffix(".0")
    val rows = listOf(R.string.pr_img_lite to n("image", "liteBase"), R.string.pr_img to n("image", "base"), R.string.pr_img_pro to n("image", "proBase"),
        R.string.pr_video to n("video", "perSecond"), R.string.pr_deck to n("document", "pptx_bracket1_cost"), R.string.pr_word to n("document", "word_bracket1_cost"),
        R.string.pr_a4 to n("document", "a4PerPage"), R.string.pr_ui to n("ui", "perGeneration"), R.string.pr_voice to n("voice", "costPerClip"))
    Column(Modifier.padding(start = 60.dp, end = 16.dp, bottom = 8.dp)) {
        when { err -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr(R.string.pr_err), color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton({ attempt++ }, Modifier.heightIn(min = 40.dp)) { Text(Loc.pick("إعادة المحاولة", "Retry"), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) } }
            cfg == null -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
            else -> rows.filter { it.second != null }.forEachIndexed { i, (l, v) -> if (i > 0) NajeDivider()
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                Text(tr(l), Modifier.weight(1f), color = Ink, fontSize = 14.sp); Text(tr(R.string.pr_pts, v!!), color = Muted, fontSize = 14.sp) } } } }
}
