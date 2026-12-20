package com.qelva.naje

import android.app.Application
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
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
    fun set(ctx: Context, code: String) {
        val safe = AppLocale.normalize(code)
        ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).edit().putString("lang", safe).commit()
        apply(ctx.applicationContext, safe)
        AppLocale.push(ctx.applicationContext, safe)
    }

    /**
     * Cold start: follow an explicit per-app language from the system (API 33+),
     * otherwise keep the in-app choice and publish it so system settings show it.
     * Screenshot runs skip the system write — they call [apply] with an explicit code.
     */
    fun boot(ctx: Context) {
        if (Build.FINGERPRINT == "robolectric") { apply(ctx); return }
        adopt(ctx)
        AppLocale.push(ctx, code(ctx))
    }

    /** Read the system per-app choice into the in-app toggle. Does not write back. */
    fun adopt(ctx: Context) {
        val stored = code(ctx)
        val sys = AppLocale.readSystem(ctx)
        val resolved = if (sys == null) AppLocale.normalize(stored) else AppLocale.resolve(sys, stored)
        if (resolved != stored) ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).edit().putString("lang", resolved).commit()
        apply(ctx, resolved)
    }
}

/**
 * Android 13+ per-app language. Empty system list means "no explicit choice yet"
 * and the stored in-app value stays. "ar" / "en" from the system win over the stored value.
 */
object AppLocale {
    fun normalize(code: String?): String {
        val c = code?.lowercase()?.substringBefore('-')?.substringBefore('_').orEmpty()
        return if (c == "en") "en" else "ar"
    }

    fun resolve(systemLanguage: String?, stored: String): String {
        val sys = systemLanguage?.lowercase()?.substringBefore('-')?.substringBefore('_')?.takeIf { it.isNotBlank() }
        return when (sys) {
            "en", "ar" -> sys
            else -> normalize(stored)
        }
    }

    fun readSystem(ctx: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (Build.FINGERPRINT == "robolectric") return null
        return runCatching {
            val lm = ctx.getSystemService(LocaleManager::class.java) ?: return null
            val list = lm.applicationLocales
            if (list.isEmpty) null else list.get(0).language
        }.getOrNull()
    }

    fun push(ctx: Context, code: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (Build.FINGERPRINT == "robolectric") return
        val want = normalize(code)
        runCatching {
            val lm = ctx.getSystemService(LocaleManager::class.java) ?: return
            val cur = lm.applicationLocales
            val have = if (cur.isEmpty) null else cur.get(0).language
            if (have == want) return
            lm.applicationLocales = LocaleList.forLanguageTags(want)
        }
    }
}

fun tr(id: Int): String = runCatching { L10n.res.getString(id) }.getOrDefault("")
fun tr(id: Int, vararg a: Any?): String = runCatching { L10n.res.getString(id, *a) }.getOrDefault("")

class NajeApp : Application(), coil.ImageLoaderFactory {
    override fun onCreate() { super.onCreate(); L10n.boot(this); Net.ensure(this) }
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
    "OpenAI" to "Naje", "ChatGPT" to "Naje", "GPT(?:-\\d\\w*)?" to "Naje", "Flux" to "Naje Imagine", "Midjourney" to "Naje Imagine", "Sora" to "Naje Video", "Claude" to "Naje",
    "DeepSeek" to "Naje", "NVIDIA" to "Naje", "Kimi" to "Naje", "Moonshot" to "Naje",
    "NVIDIA(?: NIM)?" to "Naje", "NIM" to "Naje", "Nemotron" to "Naje", "DeepSeek" to "Naje", "Grok" to "Naje",
    "Qwen" to "Naje", "Llama" to "Naje", "Meta(?: AI)?" to "Naje", "Mistral" to "Naje", "Kimi" to "Naje",
    "(?i:DeepSeek)(?:[\\s-]*[VR]\\d+(?:\\.\\d+)?)?" to "Naje", "(?i:Anthropic)" to "Naje",
    "(?i:Kimi)(?:[\\s-]*K\\d+(?:\\.\\d+)?)?" to "Naje", "(?i:Moonshot)(?:\\s+AI)?" to "Naje", "(?i:NVIDIA)" to "Naje",
    "(?i:Gro[kq])(?:\\s+Bot)?" to "Naje", "(?i:xAI)" to "Naje", "(?i:Llama)(?:\\s+\\d\\w*)?" to "Naje", "(?i:Mistral)" to "Naje",
    "(?i:Qwen)\\d*\\w*" to "Naje", "(?i:ElevenLabs)" to "Naje", "Chirp" to "Naje", "(?i:Google\\s+Cloud)" to "Naje",
    "جيميني" to "ناجي", "جيمناي" to "ناجي"
).map { (a, b) -> Regex("(?<![\\w/._=-])(?:Naje )?$a(?![\\w/_=-]|\\.\\w)", RegexOption.IGNORE_CASE) to b }
fun brand(s: String): String = if (s.isEmpty()) s else BRAND.fold(s) { acc, (r, b) -> r.replace(acc, b) }

/** Server `error` text must never reach the user raw: scrub vendor/model names and tech traces. */
private val BRAND_VENDOR_ERR = Regex("gemini|vertex|nvidia|nim|kimi|deepseek|grok|openai|gpt|xai|claude|anthropic|veo|imagen|nemotron|mistral|exception|traceback|http[^0-9a-z]{0,3}\\d{3}|status[^0-9a-z]{0,3}\\d{3}", RegexOption.IGNORE_CASE)
internal fun safeBrandError(raw: String?): String {
    val clean = raw?.takeIf { it.isNotBlank() && !it.equals("null", true) }
        ?: return if (Lang.en) "The design stopped before finishing." else "توقّف التصميم قبل ما يكتمل."
    return if (BRAND_VENDOR_ERR.containsMatchIn(clean))
        if (Lang.en) "The design stopped due to a temporary issue. Please try again." else "توقّف التصميم بسبب مشكلة مؤقتة. جرّب مرة ثانية."
    else clean
}
