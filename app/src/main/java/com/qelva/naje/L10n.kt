package com.qelva.naje

import android.app.Application
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

/**
 * Current app language. [code] is always one of the ten supported codes
 * (ar/en/fr/es/tr/pt/de/zh/ja/hi, resolved; "zh" = Simplified Chinese);
 * [pref] is the user's choice: "system" (default) or one of the ten.
 * Arabic is the only RTL language.
 */
object Lang {
    var code by mutableStateOf("ar")
    var pref by mutableStateOf("system")
    /** Legacy bilingual switch kept for tests/previews: true -> English, false -> Arabic. */
    var en: Boolean
        get() = code == "en"
        set(value) { code = if (value) "en" else "ar" }
    val ar: Boolean get() = code == "ar"
    val rtl: Boolean get() = code == "ar"
    val locale: Locale get() = if (code == "zh") Locale.forLanguageTag("zh-Hans") else Locale(code)
    val layoutDirection: LayoutDirection get() = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    /** Language sent to the backend: real ar/en, English for the other eight until the backend accepts them. */
    val serverCode: String get() = if (code == "ar") "ar" else "en"
}

/**
 * Picks the user-visible string for the current language from an Arabic/English
 * pair (the codebase's inline bilingual form). The other eight languages come from
 * the generated [I18nDict] tables keyed by the English (or Arabic) source text,
 * with English fallback so those languages never show Arabic. An empty side is
 * filled from the dictionaries keyed by the other side.
 */
object Loc {
    fun pick(ar: String, en: String): String = when (Lang.code) {
        "ar" -> ar.ifBlank { I18nDict.fromEn(en, "ar").ifBlank { en } }
        "en" -> en.ifBlank { I18nDict.fromAr(ar, "en").ifBlank { ar } }
        else -> I18nDict.fromEn(en, Lang.code)
            .ifBlank { I18nDict.fromAr(ar, Lang.code) }
            .ifBlank { I18nDict.fromEn(I18nDict.fromAr(ar, "en"), Lang.code) }
            .ifBlank { en.ifBlank { I18nDict.fromAr(ar, "en") } }
            .ifBlank { ar }
    }
    /**
     * Legacy bilingual call sites pass an explicit "English?" flag (tests pass true/false directly).
     * When the flag agrees with the current language direction the current language wins (so fr/es/...
     * get their own translation); when a caller forces the other side, that side is returned.
     */
    fun pick(ar: String, en: String, english: Boolean): String =
        if (english == !Lang.rtl) pick(ar, en) else if (english) en.ifBlank { I18nDict.fromAr(ar, "en").ifBlank { ar } } else ar.ifBlank { I18nDict.fromEn(en, "ar").ifBlank { en } }
    fun pickOrNull(ar: String?, en: String?, english: Boolean): String? =
        if (ar == null && en == null) null else pick(ar ?: "", en ?: "", english)
    fun pick(ar: List<String>, en: List<String>, english: Boolean): List<String> =
        if (english == !Lang.rtl) pick(ar, en) else if (english) en else ar
    /** Nullable Arabic/English pair (server-provided copy): null stays null. */
    fun pickOrNull(ar: String?, en: String?): String? =
        if (ar == null && en == null) null else pick(ar ?: "", en ?: "")
    /** Parallel Arabic/English lists: Arabic in Arabic, English in English, dictionary lookup elsewhere. */
    fun pick(ar: List<String>, en: List<String>): List<String> = when (Lang.code) {
        "ar" -> ar
        "en" -> en
        else -> List(maxOf(ar.size, en.size)) { i -> pick(ar.getOrElse(i) { "" }, en.getOrElse(i) { "" }) }
    }
    /** Arabic-only source text, translated for every other language. */
    fun ar(s: String): String = pick(s, "")
    /** English-only source text, translated for every other language. */
    fun en(s: String): String = pick("", s)
}

/**
 * App-wide language: preference "system" (default) + ten languages
 * (ar/en/fr/es/tr/pt/de/zh/ja/hi; "zh" = Simplified Chinese, resources in
 * values-b+zh+Hans, per-app tag "zh-Hans").
 * Resources: values/ = English (default fallback), values-<code> for the rest.
 * System mode picks the first supported device language, else English.
 * Traditional Chinese (zh-Hant/zh-TW/zh-HK/zh-MO) is not Simplified Chinese:
 * it is treated as unsupported and resolution continues down the device list,
 * falling back to English (documented in the PR).
 */
object L10n {
    val SUPPORTED = listOf("ar", "en", "fr", "es", "tr", "pt", "de", "zh", "ja", "hi")
    const val SYSTEM = "system"
    private var res0: Resources? = null
    val res: Resources get() = res0 ?: Resources.getSystem()

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("naje", Context.MODE_PRIVATE)

    /**
     * Stored preference. Migration: a legacy stored "en" was an explicit choice and
     * is kept; a legacy "ar" cannot be distinguished from the old Arabic default,
     * so it becomes "system" (documented in the PR).
     */
    fun preference(ctx: Context): String {
        val p = prefs(ctx)
        p.getString("lang_pref", null)?.let { return AppLocale.normalizePref(it) }
        return if (p.getString("lang", null) == "en") "en" else SYSTEM
    }

    fun systemLanguages(): List<String> {
        val locales = Resources.getSystem().configuration.locales
        return (0 until locales.size()).map { locales.get(it).toLanguageTag() }
    }

    /** Resolved language code (one of the ten) for the current preference. */
    fun code(ctx: Context): String = AppLocale.resolve(preference(ctx), systemLanguages())

    fun wrap(base: Context, code: String = code(base)): Context {
        val safe = AppLocale.normalize(code)
        val loc = if (safe == "zh") Locale.forLanguageTag("zh-Hans") else Locale(safe)
        Locale.setDefault(loc)
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocale(loc); cfg.setLocales(LocaleList(loc)); cfg.setLayoutDirection(loc)
        return base.createConfigurationContext(cfg)
    }

    fun apply(ctx: Context, code: String = code(ctx)) {
        val safe = AppLocale.normalize(code)
        res0 = wrap(ctx, safe).resources
        Lang.code = safe
        Lang.pref = preference(ctx)
    }

    /** Save a preference ("system" or a language), apply it now, sync per-app locale. */
    fun set(ctx: Context, pref: String) {
        val safePref = AppLocale.normalizePref(pref)
        val resolved = AppLocale.resolve(safePref, systemLanguages())
        prefs(ctx).edit().putString("lang_pref", safePref).putString("lang", resolved).commit()
        Lang.pref = safePref
        apply(ctx.applicationContext, resolved)
        Lang.pref = safePref
        AppLocale.push(ctx.applicationContext, safePref)
    }

    /**
     * Cold start: adopt an explicit per-app language from system Settings (API 33+),
     * otherwise keep the in-app preference and publish it so system Settings show it.
     * Screenshot runs skip the system write — they call [apply] with an explicit code.
     */
    fun boot(ctx: Context) {
        // JVM unit tests historically ran with the Arabic default; keep that unless a preference is stored.
        if (Build.FINGERPRINT == "robolectric") { val pref = preference(ctx); apply(ctx, if (pref == SYSTEM) "ar" else pref); return }
        adopt(ctx)
        AppLocale.push(ctx, preference(ctx))
    }

    /** Reconcile with the system per-app choice. Does not write back to the system. */
    fun adopt(ctx: Context) {
        val pref = preference(ctx)
        val sys = AppLocale.readSystem(ctx)
        val p = prefs(ctx)
        val sysCode = sys?.let { AppLocale.supportedCode(it) }
        when {
            sysCode != null -> {
                if (pref != sysCode) {
                    p.edit().putString("lang_pref", sysCode).putBoolean("lang_pushed", true).commit()
                }
            }
            sys == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && pref != SYSTEM && p.getBoolean("lang_pushed", false) -> {
                // We had published an explicit language and the system list is now
                // empty: the user chose "System default" in system Settings.
                p.edit().putString("lang_pref", SYSTEM).putBoolean("lang_pushed", false).commit()
            }
        }
        val resolved = code(ctx)
        p.edit().putString("lang", resolved).commit()
        apply(ctx, resolved)
    }

    /** System language changed while running: re-resolve in system mode. */
    fun onSystemConfigurationChanged(ctx: Context) {
        if (preference(ctx) == SYSTEM) apply(ctx)
    }
}

/**
 * Language resolution + Android 13+ per-app language.
 * Empty system list means "System default". On API 26-32 the preference lives
 * only in SharedPreferences (persisted by [L10n.set]).
 */
object AppLocale {
    /**
     * Supported code for a BCP-47 tag, or null when unsupported. Regional tags
     * match on language (pt-BR -> pt, de-DE -> de). Chinese: Simplified only
     * (zh, zh-CN, zh-Hans, zh-SG -> "zh"); Traditional (zh-Hant, zh-TW, zh-HK,
     * zh-MO) is unsupported so resolution continues / falls back to English.
     */
    fun supportedCode(tag: String?): String? {
        val parts = tag?.lowercase()?.replace('_', '-')?.split('-')?.filter { it.isNotEmpty() }
            ?: return null
        val lang = parts.firstOrNull() ?: return null
        if (lang == "zh") {
            val traditional = parts.any { it == "hant" || it == "tw" || it == "hk" || it == "mo" }
            return if (traditional) null else "zh"
        }
        return if (lang in L10n.SUPPORTED) lang else null
    }

    fun normalize(code: String?): String = supportedCode(code) ?: "en"

    fun normalizePref(pref: String?): String {
        if (pref?.lowercase() == L10n.SYSTEM) return L10n.SYSTEM
        return supportedCode(pref) ?: L10n.SYSTEM
    }

    /** BCP-47 tag published to the system per-app language list. */
    fun systemTag(code: String): String = if (code == "zh") "zh-Hans" else code

    /**
     * Resolve a preference against the device language list (priority order).
     * Explicit language wins; system mode picks the first supported device
     * language (regional tags normalized); unsupported everywhere -> English.
     */
    fun resolve(pref: String?, systemLanguages: List<String>): String {
        val p = normalizePref(pref)
        if (p != L10n.SYSTEM) return p
        for (tag in systemLanguages) {
            supportedCode(tag)?.let { return it }
        }
        return "en"
    }

    /** Direction for a resolved code: RTL only for Arabic. */
    fun isRtl(code: String?): Boolean = normalize(code) == "ar"

    fun readSystem(ctx: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (Build.FINGERPRINT == "robolectric") return null
        return runCatching {
            val lm = ctx.getSystemService(LocaleManager::class.java) ?: return null
            val list = lm.applicationLocales
            if (list.isEmpty) null else list.get(0).toLanguageTag()
        }.getOrNull()
    }

    /** Publish the preference: explicit language, or empty list for system default. */
    fun push(ctx: Context, pref: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (Build.FINGERPRINT == "robolectric") return
        val safePref = normalizePref(pref)
        runCatching {
            val lm = ctx.getSystemService(LocaleManager::class.java) ?: return
            val cur = lm.applicationLocales
            val have = if (cur.isEmpty) null else cur.get(0).toLanguageTag()
            val want = if (safePref == L10n.SYSTEM) null else systemTag(safePref)
            if (have == want) return
            lm.applicationLocales = if (want == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(want)
            ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).edit()
                .putBoolean("lang_pushed", want != null).commit()
        }
    }
}

fun tr(id: Int): String = runCatching { L10n.res.getString(id) }.getOrDefault("")
fun tr(id: Int, vararg a: Any?): String = runCatching { L10n.res.getString(id, *a) }.getOrDefault("")

class NajeApp : Application(), coil.ImageLoaderFactory {
    override fun onCreate() { super.onCreate(); L10n.boot(this); Net.ensure(this) }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig); L10n.onSystemConfigurationChanged(this)
    }
    override fun newImageLoader(): coil.ImageLoader = coil.ImageLoader.Builder(this)
        // Animated WebP «مساعدك» previews need an animated decoder on the shared
        // loader: without one Coil paints only the first frame, so the robot
        // would sit still instead of looping.
        .components {
            if (android.os.Build.VERSION.SDK_INT >= 28) add(coil.decode.ImageDecoderDecoder.Factory())
            else add(coil.decode.GifDecoder.Factory())
        }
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
        ?: return Loc.pick("توقّف التصميم قبل ما يكتمل.", "The design stopped before finishing.")
    return if (BRAND_VENDOR_ERR.containsMatchIn(clean))
        Loc.pick("توقّف التصميم بسبب مشكلة مؤقتة. جرّب مرة ثانية.", "The design stopped due to a temporary issue. Please try again.")
    else clean
}
