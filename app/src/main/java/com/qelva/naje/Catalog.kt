package com.qelva.naje

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Real option lists mirrored from the web app (src/components/chat/(Image|Video|Voice)ChatPanel.tsx, NajeModelTierSelector.tsx, lib/voiceCatalog.ts, pages/Store.tsx). */
data class Opt(val id: String, val label: String, val hint: String = "")

val TEXT_TIERS get() = listOf(Opt("lite", "Naje Lite", tr(R.string.s_bd1d1402)),
    Opt("core", "Naje Core", tr(R.string.s_633b895a)),
    Opt("max", "Naje Max", tr(R.string.s_9fbcd671)),
    Opt("ultra", "Naje Ultra", if (Lang.en) "Deepest — maximum reasoning capacity." else "الأعمق — أقصى قدرة استدلالية."))
// No fixed prices are shown here: the Play store price (Billing.prices) is the authority.
// usdFallback is display-only for the brief moment before Play prices load — and the
// point grants are the single source of truth for what each plan carries.
val IMAGE_MODELS = listOf(Opt("lite", "Naje Imagine Lite"), Opt("spectra", "Naje Imagine"), Opt("nova", "Naje Imagine Pro"))
/** "ultra" is 4K and needs a Pro plan (needImage); lite is locked to standard. */
val IMAGE_QUALITY = listOf(Opt("standard", "Standard 1K"), Opt("hd", "HD 2K"), Opt("ultra", "Ultra 4K"))
val IMAGE_PRESETS get() = listOf(Opt("", tr(R.string.s_503ef21e), ""), Opt("ig_square", tr(R.string.s_d76de130), "1:1"), Opt("ig_portrait", tr(R.string.s_aaefc168), "4:5"), Opt("ig_story", tr(R.string.s_17d305df), "9:16"),
    Opt("fb_post", tr(R.string.s_912be952), "1:1"), Opt("fb_cover", tr(R.string.s_e8f9155e), "16:9"), Opt("tw_post", tr(R.string.s_dc8b25ed), "16:9"), Opt("tw_header", tr(R.string.s_d53efacb), "16:9"),
    Opt("yt_thumb", tr(R.string.s_5abfc3b3), "16:9"), Opt("yt_cover", tr(R.string.s_3de8c8c2), "16:9"), Opt("li_post", tr(R.string.s_307b0ca7), "1:1"), Opt("li_cover", tr(R.string.s_f176671b), "16:9"),
    Opt("sc_story", tr(R.string.s_4ae80036), "9:16"), Opt("tt_video", tr(R.string.s_4d91be93), "9:16"))
val ASPECTS get() = listOf(Opt("1:1", tr(R.string.s_1afda052)), Opt("16:9", tr(R.string.s_c154c9cf)), Opt("9:16", tr(R.string.s_76edef5b)), Opt("4:5", "4:5"))
val VIDEO_MODELS get() = listOf(Opt("veo", "Naje Video Lite", "Naje Motion Lite"), Opt("core", "Naje Video Core", "Naje Motion"), Opt("veo-pro", "Naje Video Pro", tr(R.string.s_b3416de3)), Opt("veo-ultra", "Naje Video Ultra", tr(R.string.s_b33b035a)))
/**
 * Video resolution/duration pickers must be per-model (videoResFor/videoDursFor
 * in GenControls): the flat lists used to cap every model at 15s/any-res,
 * which hid the 10/20/30/40s durations the plans promise. No flat list here.
 */
val VOICE_TIERS = listOf(Opt("core", "Naje Voice Core"), Opt("pro", "Naje Voice Pro"))
val DELIVERY get() = listOf(Opt("default", tr(R.string.s_56665fe8)), Opt("professional", tr(R.string.s_bd98ce60)), Opt("warm", tr(R.string.s_d0623d6c)), Opt("energetic", tr(R.string.s_f5d786c4)), Opt("news", tr(R.string.s_33083bea)))
data class Voice(val id: String, val ar: String, val gender: String, val tone: String)
private fun V(a: String, b: String, c: String, d: String) = Voice(a, b, c, d)
val VOICES get() = listOf(V("Kore",tr(R.string.s_a45599ca),"female",tr(R.string.s_64b43029)), V("Puck",tr(R.string.s_6e6caebc),"male",tr(R.string.s_ddd91f23)), V("Charon",tr(R.string.s_d9142bf4),"male",tr(R.string.s_eb6fbd9d)), V("Zephyr",tr(R.string.s_c5deb040),"female",tr(R.string.s_3e6ba34c)), V("Aoede",tr(R.string.s_25b35b15),"female",tr(R.string.s_a6f74dd3)), V("Fenrir",tr(R.string.s_1d8319fa),"male",tr(R.string.s_890670ca)), V("Leda",tr(R.string.s_88380d00),"female",tr(R.string.s_42b7e947)), V("Orus",tr(R.string.s_702be549),"male",tr(R.string.s_21e2a664)), V("Callirrhoe",tr(R.string.s_ebd34d4e),"female",tr(R.string.s_dc69c8fc)), V("Autonoe",tr(R.string.s_70b39c9d),"female",tr(R.string.s_9260b39a)), V("Enceladus",tr(R.string.s_6424395f),"male",tr(R.string.s_77e9775f)), V("Iapetus",tr(R.string.s_6c3555a7),"male",tr(R.string.s_97cd0d04)), V("Umbriel",tr(R.string.s_d659abbe),"male",tr(R.string.s_19a9c9e8)), V("Algieba",tr(R.string.s_91d4deca),"male",tr(R.string.s_293c4966)), V("Despina",tr(R.string.s_b4f889da),"female",tr(R.string.s_dad0d97c)), V("Erinome",tr(R.string.s_2c6ca37a),"female",tr(R.string.s_33ea5c82)), V("Algenib",tr(R.string.s_c25a9098),"male",tr(R.string.s_b7b82e2b)), V("Rasalgethi",tr(R.string.s_37ec7ee0),"male",tr(R.string.s_404af508)), V("Laomedeia",tr(R.string.s_9c4d51ef),"female",tr(R.string.s_7b3236a4)), V("Achernar",tr(R.string.s_308a092e),"female",tr(R.string.s_02f0051a)), V("Alnilam",tr(R.string.s_1cdc4165),"male",tr(R.string.s_3d2c090c)), V("Schedar",tr(R.string.s_1bc2cff2),"female",tr(R.string.s_44a76039)), V("Gacrux",tr(R.string.s_0491e90f),"male",tr(R.string.s_0701db8b)), V("Pulcherrima",tr(R.string.s_ac3ef6db),"female",tr(R.string.s_e9fdcb41)), V("Achird",tr(R.string.s_ae3d7724),"male",tr(R.string.s_ddc75f03)), V("Zubenelgenubi",tr(R.string.s_a562a3e8),"male",tr(R.string.s_780b0ed7)), V("Vindemiatrix",tr(R.string.s_1daa3721),"female",tr(R.string.s_b177c3dc)), V("Sadachbia",tr(R.string.s_b089174a),"female",tr(R.string.s_e87da925)), V("Sadaltager",tr(R.string.s_4a08e4be),"male",tr(R.string.s_a3ec6590)), V("Sulafat",tr(R.string.s_b52e5b26),"female",tr(R.string.s_c7bc2d47)))

data class ChatType(val id: String, val label: String, val hint: String)
val CHAT_TYPES get() = listOf(ChatType("text", tr(R.string.s_e52d3c00), tr(R.string.s_7deffb42)), ChatType("image", tr(R.string.s_22d88250), "Naje Imagine"), ChatType("video", tr(R.string.s_f58f599d), "Naje Video"),
    ChatType("voice", tr(R.string.s_2c65d311), tr(R.string.s_a0e2ae85)), ChatType("ui", tr(R.string.s_97959453), tr(R.string.s_c8b1832a)), ChatType("document", tr(R.string.s_741b3998), tr(R.string.s_6b1c21c7)))

/** Null-safe chat-type lookup: ids like "general"/"agent"/"cv"/"brand" are not in
 * CHAT_TYPES, so callers must never use `CHAT_TYPES.first { ... }` here. */
fun chatTypeOf(id: String): ChatType? = CHAT_TYPES.firstOrNull { it.id == id }

/** Chat types a user can start. Video chat is always available; Naje Motion (ident studio) stays gated by UserFlags.motion. */
val VISIBLE_CHAT_TYPES get() = CHAT_TYPES

data class Starter(val title: String, val desc: String, val prompt: String)
private fun S(a: String, b: String, c: String) = Starter(a, b, c)
val TEXT_STARTERS get() = listOf(S(tr(R.string.s_2b6cc7e6),tr(R.string.s_de593aa8),tr(R.string.s_fe3ace0c)), S(tr(R.string.s_eb7fa1f4),tr(R.string.s_4ebc9d9d),tr(R.string.s_b7cf30ad)), S(tr(R.string.s_982bdb20),tr(R.string.s_4d165365),tr(R.string.s_2ceb0a89)), S(tr(R.string.s_12a94f0a),tr(R.string.s_4c035d7e),tr(R.string.s_7eb2e034)))
val TYPE_STARTERS get() = mapOf(
    "document" to listOf(S(tr(R.string.s_135949db),tr(R.string.s_79346702),tr(R.string.s_a973cd7e)), S(tr(R.string.s_645016d8),tr(R.string.s_39488e14),tr(R.string.s_e6f20aa5))),
    "image" to listOf(Starter(tr(R.string.s_82017cbd), tr(R.string.s_241263e9), tr(R.string.s_08183ea4)), Starter(tr(R.string.s_83019169), tr(R.string.s_b032add0), tr(R.string.s_92392a75))),
    "video" to listOf(Starter(tr(R.string.s_8eb1b53b), tr(R.string.s_ed25322a), tr(R.string.s_c156814c)), Starter(tr(R.string.s_0eb41b06), tr(R.string.s_be35ad1f), tr(R.string.s_959fe4b3))),
    "voice" to listOf(Starter(tr(R.string.s_18c26bc7), tr(R.string.s_3706518d), tr(R.string.s_374de868)), Starter(tr(R.string.s_aa0b2657), tr(R.string.s_f7d6b297), tr(R.string.s_ddd59f0b))),
    "ui" to listOf(Starter(tr(R.string.s_d59318f5), tr(R.string.s_72f42675), tr(R.string.s_077b1911)), Starter(tr(R.string.s_7c039ae8), tr(R.string.s_f61e7772), tr(R.string.s_821f8fe9))))

/** Naje tiers: monthly Play subscriptions naje_<id>_monthly, base plan `monthly` (t425u). The tier comes from the active subscription. */
data class Pkg(val id: String, val name: String, val tagline: String, val points: Int, val usdFallback: Int, val badge: String?, val features: List<String>, val tier: Int = 0)
val PACKAGES get() = listOf(   // PRICING.md §4: names and prices unchanged; Core/Pro/Ultra carry a quiet bonus.
    Pkg("lite", tr(R.string.t_lite), tr(R.string.t_lite_tag), 50, 5, null, listOf(tr(R.string.f_pts50), tr(R.string.f_img_all), tr(R.string.f_vid10), tr(R.string.f_caps_lite), tr(R.string.f_live_lite)), tier = 1),
    Pkg("core", tr(R.string.t_core), tr(R.string.t_core_tag), 110, 10, null, listOf(tr(R.string.f_pts100), tr(R.string.f_all_lite), tr(R.string.f_vid20), tr(R.string.f_vid_lite15), tr(R.string.f_caps_core), tr(R.string.f_live_core), tr(R.string.f_dev)), tier = 2),
    Pkg("pro", tr(R.string.t_pro), tr(R.string.t_pro_tag), 230, 20, if (Lang.en) "Most chosen" else "الأكثر اختياراً", listOf(tr(R.string.f_pts200), tr(R.string.f_all_core), tr(R.string.f_vid30), tr(R.string.f_caps_pro), tr(R.string.f_live_pro), tr(R.string.f_agent), tr(R.string.f_bot), tr(R.string.f_ad)), tier = 3),
    Pkg("ultra", tr(R.string.t_ultra), tr(R.string.t_ultra_tag), 600, 50, null, listOf(tr(R.string.f_pts500), tr(R.string.f_all_pro), tr(R.string.f_caps_ultra), tr(R.string.f_live_ultra), tr(R.string.f_build_ultra), tr(R.string.f_bots_ultra), tr(R.string.f_brand_ultra), tr(R.string.f_early), tr(R.string.f_queue), tr(R.string.f_badge)), tier = 4))

/** Specialist plans sit beside the 4 general tiers and never change highestPurchasedTier. */
val DESIGN_PACKAGES get() = listOf(
    Pkg("design_lite", if (Lang.en) "Design Lite" else "ديزاين لايت",
        if (Lang.en) "Naje Brand, Creatively, and Naje CV" else "ناجي براند، Creatively، والسيرة الذاتية",
        110, 10, null, if (Lang.en) listOf(
            "110 points every month",
            "Naje Brand designs your identity or ad, then reviews the result.",
            "Real product photos stay untouched.",
            "Access to Creatively and Naje CV",
            "Images up to 2K in Brand, with Imagine and Lite models",
            "Video up to 20 seconds when you ask Brand for video") else listOf(
            "110 نقاط كل شهر",
            "ناجي براند يصمّم هويتك أو إعلانك، ويراجع النتيجة.",
            "صور المنتج الحقيقية تبقى كما هي.",
            "وصول لاستوديو Creatively ولناجي للسيرة الذاتية",
            "صور حتى 2K بنماذج Imagine وLite في براند",
            "فيديو حتى 20 ثانية إذا طلبت فيديو من براند")),
    Pkg("design_pro", if (Lang.en) "Design Pro" else "ديزاين برو",
        if (Lang.en) "Everything in Design Lite, plus our strongest video model" else "كل مزايا ديزاين لايت، مع أقوى نموذج فيديو",
        230, 20, if (Lang.en) "For studios" else "للمحترفين", if (Lang.en) listOf(
            "230 points every month",
            "Everything in Design Lite, with video up to 40 seconds on Naje Video Ultra",
            "Every model in Creatively and Brand, including Pro models",
            "Access to Naje Ad for professional commercials",
            "Images up to 4K") else listOf(
            "230 نقطة كل شهر",
            "كل مزايا ديزاين لايت، مع فيديو حتى 40 ثانية بألترا فيديو",
            "كل النماذج في Creatively ومسار براند، بما فيها نماذج برو",
            "وصول لناجي آد لصناعة الإعلانات",
            "صور حتى 4K")))
val DEV_PACKAGES get() = listOf(
    Pkg("dev_lite", if (Lang.en) "Developer Lite" else "المطوّر لايت",
        if (Lang.en) "Build, inspect, and ship" else "ابنِ وافحص وانشر",
        110, 10, null, if (Lang.en) listOf(
            "110 points every month",
            "Build and Developer: make a site or app and edit the code",
            "Naje Source, Naje Prompt, and Naje Bot",
            "5 apps on Build, 2 GB each, plus a custom domain",
            "Images up to 1K, and video up to 10 seconds") else listOf(
            "110 نقاط كل شهر",
            "بيلد والمطوّر: ابنِ موقعاً أو تطبيقاً وعدّل الكود",
            "ناجي المصدر وناجي برومبت، مع ناجي بوت",
            "5 تطبيقات على بيلد، 2 غيغابايت لكل تطبيق، ونطاق خاص",
            "صور حتى 1K، وفيديو حتى 10 ثوانٍ")),
    Pkg("dev_pro", if (Lang.en) "Developer Pro" else "المطوّر برو",
        if (Lang.en) "Everything in Developer Lite, plus Brand at Design Lite strength" else "كل أدوات المطوّر لايت، مع براند بقوة ديزاين لايت",
        230, 20, null, if (Lang.en) listOf(
            "230 points every month",
            "Every Developer Lite tool: Build, Developer, Source, Prompt, and bots",
            "Naje Brand at Design Lite strength: designs and reviews the result.",
            "Real product photos stay untouched.",
            "Images up to 2K, and video up to 20 seconds with regular Imagine and Lite models",
            "5 apps on Build, 2 GB each, plus a custom domain") else listOf(
            "230 نقطة كل شهر",
            "كل أدوات المطوّر لايت: بيلد، المطوّر، المصدر، البرومبت، والبوتات",
            "ناجي براند بقوة ديزاين لايت: يصمّم ويراجع النتيجة.",
            "صور المنتج الحقيقية تبقى كما هي.",
            "صور حتى 2K، وفيديو حتى 20 ثانية بنماذج Imagine العادية وLite",
            "5 تطبيقات على بيلد، 2 غيغابايت لكل تطبيق، ونطاق خاص")))
val SPECIALIST_PACKAGES get() = DESIGN_PACKAGES + DEV_PACKAGES
fun planPkg(id: String): Pkg? {
    val key = when (id) { "design" -> "design_pro"; "dev" -> "dev_lite"; else -> id }
    return (PACKAGES + SPECIALIST_PACKAGES).firstOrNull { it.id == key || it.id == id }
}

@androidx.compose.runtime.Composable fun SpecialistSection() {
    SetLabel(if (Lang.en) "Specialist plans" else "باقات متخصصة")
    androidx.compose.material3.Text(if (Lang.en) "Added on top of your current plan without changing its level." else "تنضاف فوق باقتك الحالية بدون ما تغيّر مستواها.", color = Muted, fontSize = 13.sp,
        modifier = androidx.compose.ui.Modifier.padding(start = 6.dp, end = 6.dp, bottom = 8.dp))
    SetCard {
        SPECIALIST_PACKAGES.forEachIndexed { i, p -> if (i > 0) SetDivider(); PackageCard(p) }
    }
}

val CV_PERSONAS get() = listOf(Opt("student", tr(R.string.s_79c983e6), tr(R.string.s_427444b4)), Opt("graduate", tr(R.string.s_8af83380), tr(R.string.s_96ccd472)), Opt("employee", tr(R.string.s_841e1ac2), tr(R.string.s_dec635e0)),
    Opt("switcher", tr(R.string.s_494c5cea), tr(R.string.s_b0c3f89a)), Opt("freelancer", tr(R.string.s_409e38e8), tr(R.string.s_9bc53253)), Opt("manager", tr(R.string.s_bd4c63dd), tr(R.string.s_fd7a1fe2)),
    Opt("specialist", tr(R.string.s_285f4e03), tr(R.string.s_2042a341)), Opt("no_experience", tr(R.string.s_775ef592), tr(R.string.s_c14705ac)))

val DOC_FORMATS get() = listOf(Opt("deck", tr(R.string.s_1aa3d956)), Opt("pdf_doc", "PDF"), Opt("docx", "Word"), Opt("markdown", "Markdown"), Opt("csv", "CSV"), Opt("json", "JSON"), Opt("html", "HTML"), Opt("txt", tr(R.string.s_ea433dcf)))

