package com.qelva.naje

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import java.io.File

/**
 * Incoming share (ACTION_SEND / ACTION_SEND_MULTIPLE).
 * Text becomes a composer draft. Streams are copied into cacheDir/shared (20 MB each, 6 files).
 * Nothing is sent; the composer hook attaches the copies the same way the file picker does.
 */
data class ShareDraft(val text: String, val files: List<Uri>, val token: Long)

object ShareIntake {
    const val MAX_BYTES = 20L * 1024L * 1024L
    const val MAX_FILES = 6
    /** Keep the latest share folders so files already attached to a draft stay readable. */
    const val KEPT_SHARE_DIRS = 3

    /** True only if a future change starts sending by itself. Tests pin this to false. */
    const val sendsAutomatically = false

    val pending = mutableStateOf<ShareDraft?>(null)
    var armedToken by mutableLongStateOf(0L)

    fun armPending() {
        val token = pending.value?.token ?: return
        armedToken = token
    }

    fun ingest(ctx: Context, intent: Intent?): ShareDraft? {
        if (intent == null) return null
        val action = intent.action
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return null
        val text = draftText(intent)
        val copied = copyStreams(ctx, streamUris(intent))
        if (text.isEmpty() && copied.isEmpty()) return null
        val draft = ShareDraft(text, copied, System.nanoTime())
        pending.value = draft
        return draft
    }

    fun draftText(intent: Intent): String {
        val direct = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (direct.isNotEmpty()) return direct
        val clip = intent.clipData ?: return ""
        return clipTexts(clip).joinToString("\n")
    }

    fun streamUris(intent: Intent): List<Uri> {
        val out = LinkedHashSet<Uri>()
        if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            uriListExtra(intent, Intent.EXTRA_STREAM)?.forEach { out.add(it) }
        } else {
            uriExtra(intent, Intent.EXTRA_STREAM)?.let { out.add(it) }
        }
        val clip = intent.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) clip.getItemAt(i)?.uri?.let { out.add(it) }
        }
        return out.toList()
    }

    private fun clipTexts(clip: ClipData): List<String> {
        val parts = ArrayList<String>(clip.itemCount)
        for (i in 0 until clip.itemCount) {
            val t = clip.getItemAt(i)?.text?.toString()?.trim().orEmpty()
            if (t.isNotEmpty()) parts.add(t)
        }
        return parts
    }

    private fun copyStreams(ctx: Context, uris: List<Uri>): List<Uri> {
        if (uris.isEmpty()) return emptyList()
        val token = System.nanoTime()
        val dir = File(ctx.cacheDir, "shared/$token").apply { mkdirs() }
        prune(ctx, token.toString())
        val out = ArrayList<Uri>(MAX_FILES)
        uris.distinct().take(MAX_FILES).forEachIndexed { index, uri ->
            val size = declaredSize(ctx, uri)
            if (size > MAX_BYTES) return@forEachIndexed
            val dest = File(dir, fileName(ctx, uri, index))
            if (!copyCapped(ctx, uri, dest)) {
                dest.delete()
                return@forEachIndexed
            }
            out.add(expose(ctx, dest))
        }
        if (out.isEmpty()) dir.deleteRecursively()
        return out
    }

    private fun prune(ctx: Context, keep: String) {
        val root = File(ctx.cacheDir, "shared")
        val dirs = root.listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.lastModified() } ?: return
        var keptOthers = 0
        dirs.forEach { child ->
            if (child.name == keep) return@forEach
            keptOthers++
            if (keptOthers >= KEPT_SHARE_DIRS) child.deleteRecursively()
        }
    }

    internal fun declaredSize(ctx: Context, uri: Uri): Long {
        runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) {
                    val n = c.getLong(0)
                    if (n >= 0) return n
                }
            }
        }
        runCatching {
            ctx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length >= 0) return afd.length
            }
        }
        return -1L
    }

    private fun copyCapped(ctx: Context, uri: Uri, dest: File): Boolean {
        val input = runCatching { ctx.contentResolver.openInputStream(uri) }.getOrNull() ?: return false
        return runCatching {
            input.use { src ->
                dest.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val n = src.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) return false
                        out.write(buf, 0, n)
                    }
                }
            }
            dest.exists() && dest.length() <= MAX_BYTES
        }.getOrDefault(false)
    }

    private fun fileName(ctx: Context, uri: Uri, index: Int): String {
        var display: String? = null
        runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) display = c.getString(0)
            }
        }
        if (display.isNullOrBlank()) display = uri.lastPathSegment
        val cleaned = display.orEmpty()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .filter { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' || it == ' ' }
            .trim()
            .take(60)
            .ifBlank { "file" }
        return "${index}_$cleaned"
    }

    private fun expose(ctx: Context, file: File): Uri = runCatching {
        FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
    }.getOrElse { Uri.fromFile(file) }

    @Suppress("DEPRECATION")
    private fun uriExtra(intent: Intent, key: String): Uri? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(key, Uri::class.java) else intent.getParcelableExtra(key)

    @Suppress("DEPRECATION")
    private fun uriListExtra(intent: Intent, key: String): ArrayList<Uri>? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableArrayListExtra(key, Uri::class.java) else intent.getParcelableArrayListExtra(key)
}
