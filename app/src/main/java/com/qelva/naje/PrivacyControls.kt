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
        if (bytes <= 0L) return Loc.pick("ما في كاش محلي", "Nothing cached locally", en)
        val mb = bytes / (1024.0 * 1024.0)
        val shown = if (mb < 0.1) String.format(Locale.US, "%.2f", mb) else String.format(Locale.US, "%.1f", mb)
        return Loc.pick("تحرّر $shown م.ب", "Freed $shown MB", en)
    }

    @Composable
    fun Section(onDeleteAccount: () -> Unit, showDelete: Boolean = true) {
        val ctx = LocalContext.current
        val scope = rememberCoroutineScope()
        var busy by androidx.compose.runtime.remember { mutableStateOf(false) }
        var freed by androidx.compose.runtime.remember { mutableStateOf<String?>(null) }
        SetLabel(Loc.pick("البيانات", "Data"))
        SetCard {
            AppearanceToggle(
                Loc.pick("ذاكرة ناجي", "Naje memory"),
                Loc.pick("يتذكر ناجي التفاصيل بين المحادثات على هذا الجهاز", "Remember details across chats on this device"),
                Icons.Outlined.Psychology,
                memoryOn,
                "naje_memory_toggle",
            ) { setMemory(ctx, it) }
            SetDivider()
            SetRow(
                Loc.pick("مسح الكاش المحلي", "Clear local cache"),
                Icons.Outlined.DeleteSweep,
                freed ?: Loc.pick("الصور والملفات المشتركة على هذا الجهاز", "Images and shared files on this device"),
            ) {
                if (busy) return@SetRow
                busy = true
                scope.launch {
                    val bytes = runCatching { withContext(Dispatchers.IO) { clearLocal(ctx) } }.getOrNull()
                    freed = if (bytes == null) {
                        Loc.pick("تعذّر مسح الكاش", "Couldn't clear the cache")
                    } else freedLabel(bytes, !Lang.rtl)
                    busy = false
                }
            }
            if (showDelete) {
            SetDivider()
            SetRow(
                tr(R.string.pf_danger),
                Icons.Outlined.DeleteForever,
                Loc.pick("نفس التأكيد على خطوتين", "The same two-step confirmation"),
                onClick = onDeleteAccount,
            )
            }
        }
    }
}
