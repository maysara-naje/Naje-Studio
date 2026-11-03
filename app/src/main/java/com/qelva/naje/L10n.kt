package com.qelva.naje

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale

/** App-wide language: "ar" (default, RTL) or "en" (LTR). Strings live in res/values (ar) and res/values-en. */
object L10n {
    private var res0: Resources? = null
    val res: Resources get() = res0 ?: Resources.getSystem()
    fun code(ctx: Context) = ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).getString("lang", "ar") ?: "ar"
    fun wrap(base: Context, code: String = code(base)): Context {
        val loc = Locale(code); Locale.setDefault(loc)
        val cfg = Configuration(base.resources.configuration); cfg.setLocale(loc); cfg.setLayoutDirection(loc)
        return base.createConfigurationContext(cfg)
    }
    fun apply(ctx: Context, code: String = code(ctx)) { res0 = wrap(ctx, code).resources; Lang.en = code == "en" }
    fun set(ctx: Context, code: String) { ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).edit().putString("lang", code).commit(); apply(ctx.applicationContext, code) }
}

fun tr(id: Int): String = runCatching { L10n.res.getString(id) }.getOrDefault("")
fun tr(id: Int, vararg a: Any?): String = runCatching { L10n.res.getString(id, *a) }.getOrDefault("")

class NajeApp : Application(), coil.ImageLoaderFactory {
    override fun onCreate() { super.onCreate(); L10n.apply(this); Net.ensure(this) }
    override fun newImageLoader(): coil.ImageLoader = coil.ImageLoader.Builder(this)
        .memoryCache { coil.memory.MemoryCache.Builder(this).maxSizePercent(0.25).build() }
        .diskCache { coil.disk.DiskCache.Builder().directory(cacheDir.resolve("image_cache")).maxSizePercent(0.02).build() }
        .crossfade(160)
        .respectCacheHeaders(true)
        .apply { if (BuildConfig.DEBUG) logger(coil.util.DebugLogger()) }
        .build()
}

/** User-visible text never names underlying model providers. Replaces prose mentions only; ids like "veo-3.1" / "gemini-2.5" (followed by - _ . / or word chars) are left intact. */
private val BRAND = listOf(
    "Gemini Omni(?: \\d(?:\\.\\d)?)?" to "Naje Motion", "Gemini TTS" to "Naje Voice", "Imagen(?: \\d(?:\\.\\d)?)?(?: Pro)?" to "Naje Imagine",
    "Veo(?: \\d(?:\\.\\d)?)?" to "Naje Video", "Vertex(?: AI)?" to "Naje", "Google AI Studio" to "Naje", "Google AI" to "Naje", "Gemini(?: \\d(?:\\.\\d)?)?(?: (?:Pro|Flash|Lite))?" to "Naje",
    "OpenAI" to "Naje", "ChatGPT" to "Naje", "GPT-\\d\\w*" to "Naje", "Flux" to "Naje Imagine", "Midjourney" to "Naje Imagine", "Sora" to "Naje Video", "Claude" to "Naje",
    "جيميني" to "ناجي", "جيمناي" to "ناجي"
).map { (a, b) -> Regex("(?<![\\w/._=-])(?:Naje )?$a(?![\\w/_=-]|\\.\\w)") to b }
fun brand(s: String): String = if (s.isEmpty()) s else BRAND.fold(s) { acc, (r, b) -> r.replace(acc, b) }
