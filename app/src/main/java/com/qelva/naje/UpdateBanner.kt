package com.qelva.naje

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Version comparison used by the update banner; pure so it can be unit-tested. */
object VersionCheck {
    fun numeric(v: String?): Boolean = v != null && v.isNotBlank() && v.trim().all { it in '0'..'9' }

    private fun tokens(v: String): List<Long> =
        v.trim().removePrefix("v").removePrefix("V").split('.', '-', '_').map { part -> part.takeWhile { it.isDigit() }.toLongOrNull() ?: 0L }

    /** True when [latest] is newer than [installed]. Both may be store version codes or dotted names. */
    fun isNewer(installed: String?, latest: String?): Boolean {
        if (installed.isNullOrBlank() || latest.isNullOrBlank()) return false
        if (numeric(installed) && numeric(latest)) {
            return java.math.BigInteger(latest.trim()) > java.math.BigInteger(installed.trim())
        }
        val a = tokens(installed)
        val b = tokens(latest)
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0L }
            val y = b.getOrElse(i) { 0L }
            if (y != x) return y > x
        }
        return false
    }

    fun openStore(ctx: Context) {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.qelva.naje"))
        runCatching { ctx.startActivity(market) }.onFailure {
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.qelva.naje"))) }
        }
    }
}

/**
 * Once a day ask the server for the store version. A newer build shows a dismissible banner;
 * a build below the minimum supported version shows a blocking sheet. Both lead to the store listing.
 */
@Composable fun UpdateBanner(preview: Boolean) {
    if (preview) return
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("naje_update", Context.MODE_PRIVATE) }
    var latest by remember { mutableStateOf<String?>(null) }
    var minSupported by remember { mutableStateOf<String?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Restore the last answer so a process restart on the same day keeps the banner state.
        latest = prefs.getString("latest", null)
        minSupported = prefs.getString("minSupported", null)
        dismissed = latest != null && prefs.getString("dismissed", null) == latest
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (prefs.getString("day", "") == day) return@LaunchedEffect
        val body = runCatching { Backend.get("/api/app/version") }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val o = runCatching { JSONObject(body) }.getOrNull() ?: return@LaunchedEffect
        val newest = o.optString("latest").ifBlank { o.optString("version") }.takeIf { it.isNotBlank() }
        val minimum = o.optString("minSupported").ifBlank { o.optString("min_supported") }.takeIf { it.isNotBlank() }
        latest = newest
        minSupported = minimum
        prefs.edit().putString("day", day).putString("latest", newest).putString("minSupported", minimum).apply()
        dismissed = newest != null && prefs.getString("dismissed", null) == newest
    }
    val installed = BuildConfig.VERSION_CODE.toString()
    val installedName = BuildConfig.VERSION_NAME
    val newer = VersionCheck.isNewer(if (VersionCheck.numeric(latest)) installed else installedName, latest)
    val forced = VersionCheck.isNewer(if (VersionCheck.numeric(minSupported)) installed else installedName, minSupported)
    if (forced) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(if (Lang.en) "Update required" else "لازم تحدّث ناجي", color = Ink) },
            text = { Text(if (Lang.en) "This version is no longer supported. Update to keep your chats and work running." else "هالنسخة ما بقت مدعومة. حدّث التطبيق ليكمل شغلك ومحادثاتك.", color = Ink, lineHeight = 20.sp) },
            confirmButton = { TextButton({ VersionCheck.openStore(ctx) }) { Text(if (Lang.en) "Update" else "حدّث", fontWeight = FontWeight.SemiBold) } },
            containerColor = Tile,
        )
        return
    }
    if (!newer || dismissed) return
    Row(
        Modifier.fillMaxWidth().background(Field).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.SystemUpdate, null, Modifier.size(16.dp), tint = Ink)
        Text(
            if (Lang.en) "A new update is available" else "في تحديث جديد",
            Modifier.weight(1f).padding(horizontal = 8.dp), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        )
        TextButton({ VersionCheck.openStore(ctx) }) { Text(if (Lang.en) "Update" else "حدّث", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        IconButton({ dismissed = true; latest?.let { prefs.edit().putString("dismissed", it).apply() } }, Modifier.size(40.dp)) {
            Icon(Icons.Outlined.Close, if (Lang.en) "Dismiss" else "إغلاق", Modifier.size(16.dp), tint = Muted)
        }
    }
}
