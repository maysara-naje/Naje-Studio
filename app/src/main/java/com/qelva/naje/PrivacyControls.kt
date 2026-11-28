package com.qelva.naje

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Data controls for the appearance screen.
 * Naje memory is a local preference: BotApi has memory items, not an on/off setting, so nothing is sent.
 * Cache clear removes Coil's cache and `cacheDir/shared` and reports the freed size. Failures stay quiet.
 */
object PrivacyControls {
    var memoryOn by mutableStateOf(true)
        private set
    var deleteEpoch by mutableIntStateOf(0)
        private set

    fun hydrate(ctx: Context) { memoryOn = Prefs.najeMemory(ctx) }

    fun setMemory(ctx: Context, v: Boolean) {
        memoryOn = v
        Prefs.setNajeMemory(ctx, v)
    }

    fun requestDelete() { deleteEpoch++ }

    @Composable
    fun bindDelete(open: () -> Unit) {
        val epoch = deleteEpoch
        LaunchedEffect(epoch) {
            if (epoch == 0) return@LaunchedEffect
            if (deleteEpoch == epoch) deleteEpoch = 0
            open()
        }
    }

    fun clearLocal(ctx: Context): Long {
        var freed = 0L
        runCatching {
            val loader = coil.Coil.imageLoader(ctx)
            freed += loader.memoryCache?.size?.toLong() ?: 0L
            loader.memoryCache?.clear()
            val disk = ctx.cacheDir.resolve("image_cache")
            freed += folderBytes(disk)
            loader.diskCache?.clear()
        }
        val shared = File(ctx.cacheDir, "shared")
        freed += folderBytes(shared)
        runCatching { if (shared.exists()) shared.deleteRecursively() }
        return freed
    }

    fun folderBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return runCatching { dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)
    }

    fun freedLabel(bytes: Long, en: Boolean): String {
        if (bytes <= 0L) return if (en) "Nothing cached locally" else "ما في كاش محلي"
        val mb = bytes / (1024.0 * 1024.0)
        val shown = if (mb < 0.1) String.format(Locale.US, "%.2f", mb) else String.format(Locale.US, "%.1f", mb)
        return if (en) "Freed $shown MB" else "تحرّر $shown م.ب"
    }

    @Composable
    fun Section(onDeleteAccount: () -> Unit) {
        val ctx = LocalContext.current
        val scope = rememberCoroutineScope()
        var busy by androidx.compose.runtime.remember { mutableStateOf(false) }
        var freed by androidx.compose.runtime.remember { mutableStateOf<String?>(null) }
        SetLabel(if (Lang.en) "Data" else "البيانات")
        SetCard {
            AppearanceToggle(
                if (Lang.en) "Naje memory" else "ذاكرة ناجي",
                if (Lang.en) "Remember details across chats on this device" else "يتذكر ناجي التفاصيل بين المحادثات على هذا الجهاز",
                Icons.Outlined.Psychology,
                memoryOn,
                "naje_memory_toggle",
            ) { setMemory(ctx, it) }
            SetDivider()
            SetRow(
                if (Lang.en) "Clear local cache" else "مسح الكاش المحلي",
                Icons.Outlined.DeleteSweep,
                freed ?: if (Lang.en) "Images and shared files on this device" else "الصور والملفات المشتركة على هذا الجهاز",
            ) {
                if (busy) return@SetRow
                busy = true
                scope.launch {
                    val bytes = runCatching { withContext(Dispatchers.IO) { clearLocal(ctx) } }.getOrNull()
                    freed = if (bytes == null) {
                        if (Lang.en) "Couldn't clear the cache" else "تعذّر مسح الكاش"
                    } else freedLabel(bytes, Lang.en)
                    busy = false
                }
            }
            SetDivider()
            SetRow(
                tr(R.string.pf_danger),
                Icons.Outlined.DeleteForever,
                if (Lang.en) "The same two-step confirmation" else "نفس التأكيد على خطوتين",
                onClick = onDeleteAccount,
            )
        }
    }
}
