package com.qelva.naje

/** Real option lists mirrored from the web app (src/components/chat/(Image|Video|Voice)ChatPanel.tsx, NajeModelTierSelector.tsx, lib/voiceCatalog.ts, pages/Store.tsx). */
data class Opt(val id: String, val label: String, val hint: String = "")

val TEXT_TIERS = listOf(Opt("lite", "Naje Lite", "الأسرع والأخفّ — استجابة فورية وتفكير مباشر وسريع."),
    Opt("core", "Naje Core", "المتوازن — ذكاء متطور وسرعة فائقة لمعظم المهام اليومية والمعقدة."),
    Opt("max", "Naje Pro", "الأعمق — تفكير استدلالي وتحليلي متقدم للمهام البرمجية والاستراتيجية."))
val IMAGE_MODELS = listOf(Opt("lite", "Naje Imagen Lite", "0.5 نقطة"), Opt("spectra", "Naje Imagen", "1 نقطة"), Opt("nova", "Naje Imagen Pro", "1.5 نقطة"))
val IMAGE_QUALITY = listOf(Opt("standard", "Standard 1K", "x1.0"), Opt("hd", "HD 2K", "x1.5"))
val IMAGE_PRESETS = listOf(Opt("", "حر", ""), Opt("ig_square", "إنستغرام مربع", "1:1"), Opt("ig_portrait", "إنستغرام طولي", "4:5"), Opt("ig_story", "ستوري", "9:16"),
    Opt("fb_post", "بوست فيسبوك", "1:1"), Opt("fb_cover", "غلاف فيسبوك", "16:9"), Opt("tw_post", "بوست X", "16:9"), Opt("tw_header", "غلاف X", "16:9"),
    Opt("yt_thumb", "صورة يوتيوب", "16:9"), Opt("yt_cover", "غلاف يوتيوب", "16:9"), Opt("li_post", "بوست لينكدإن", "1:1"), Opt("li_cover", "غلاف لينكدإن", "16:9"),
    Opt("sc_story", "سناب", "9:16"), Opt("tt_video", "تيك توك", "9:16"))
val ASPECTS = listOf(Opt("1:1", "مربع"), Opt("16:9", "عرضي"), Opt("9:16", "طولي"), Opt("4:5", "4:5"))
val VIDEO_MODELS = listOf(Opt("veo", "Naje Video Lite", "veo-3.1-lite"), Opt("core", "Naje Video Core", "omni-1.1-flash"), Opt("veo-pro", "Naje Video Pro", "10-30 ث"), Opt("veo-ultra", "Naje Video Ultra", "40 ث"))
val VIDEO_RES = listOf(Opt("360p", "360p SD"), Opt("720p", "720p HD"), Opt("1080p", "1080p Full HD"), Opt("4k", "4K Ultra HD"))
val VIDEO_DUR = listOf(Opt("4", "4 ثوانٍ"), Opt("6", "6 ثوانٍ"), Opt("8", "8 ثوانٍ"))
val VOICE_TIERS = listOf(Opt("lite", "Naje Voice Lite"), Opt("core", "Naje Voice Core"))
val DELIVERY = listOf(Opt("default", "طبيعي"), Opt("professional", "احترافي"), Opt("warm", "دافئ"), Opt("energetic", "حماسي"), Opt("news", "إخباري"))
data class Voice(val id: String, val ar: String, val gender: String, val tone: String)
private fun V(a: String, b: String, c: String, d: String) = Voice(a, b, c, d)
val VOICES = listOf(V("Kore","كور","female","قوي وحازم - نبرة قيادية"), V("Puck","بَك","male","حيوي ومرح - أسلوب تفاعلي"), V("Charon","كارون","male","هادئ واحترافي - نبرة وثائقية"), V("Zephyr","زفير","female","واضح ومشرق - نبرة إعلانية"), V("Aoede","أويدي","female","دافئ ولحني - مناسب للقصص"), V("Fenrir","فنرير","male","عميق ومهيب - صوت رخيم قادم من العمق"), V("Leda","ليدا","female","أنشطة ورزينة - نبرة راقية ومتقنة"), V("Orus","أوروس","male","متزن وإخباري - نبرة المذيع التلفزيوني"), V("Callirrhoe","كاليرو","female","ناعم وودود - مناسب للبودكاست"), V("Autonoe","أوتونو","female","مرح ومتحمس - نبرة حيوية جداً"), V("Enceladus","إنسيلادوس","male","جهوري وثقيل - طابع درامي قوي"), V("Iapetus","إيابيتوس","male","حكيم وهادئ - أسلوب تعليمي ورزين"), V("Umbriel","أومبريل","male","غامض ودافئ - نبرة سينمائية"), V("Algieba","الجبة","male","رسمي ومباشر - للمقاطع التعريفية"), V("Despina","ديسبينا","female","عذب وشبابي - إلقاء عصري خفيف"), V("Erinome","إرينومي","female","واثق وجاد - نبرة شروحات وتقارير"), V("Algenib","الجانب","male","حيوي وسريع - مناسب للرسائل القصيرة"), V("Rasalgethi","رأس الجاثي","male","عميق وفخم - نبرة وثائقية فاخرة"), V("Laomedeia","لاوميديا","female","طبيعي وقريب - نبرة محادثة عفوية"), V("Achernar","آخر النهر","female","مشجّع وإيجابي - أسلوب تدريبي وتوجيهي"), V("Alnilam","النظام","male","واضح وإرشادي - للتعليم والكتب الصوتية"), V("Schedar","الصدر","female","شجي ومؤثر - نبرة عاطفية تعبيرية"), V("Gacrux","جاكروكس","male","رخيم ومريح - أسلوب تأمل ومراجعة"), V("Pulcherrima","بولكيريما","female","راقي وإعلاني - نبرة شركات وتسويق"), V("Achird","أكيرد","male","ودود وعفوي - إلقاء بودكاست يومي"), V("Zubenelgenubi","الزبنى","male","صارم وإداري - للخطابات والتقارير"), V("Vindemiatrix","مقدم القطاف","female","دقيق وتثقيفي - سرد قصصي وتعليمي"), V("Sadachbia","سعد الأخبية","female","خفيف ومبهج - طابع تسويقي مشرق"), V("Sadaltager","سعد التاجر","male","روائي وقصصي - طابع تمثيلي درامي"), V("Sulafat","السلحفاة","female","هادئ وهامس - نبرة استرخاء وقراءة"))

data class ChatType(val id: String, val label: String, val hint: String)
val CHAT_TYPES = listOf(ChatType("text", "عامة", "اسأل أي شي: نص، صور، صوت، مستندات، شرائح وواجهات. ناجي بيختار الأداة المناسبة"), ChatType("image", "صورة", "Naje Imagen"), ChatType("video", "فيديو", "Naje Video"),
    ChatType("voice", "صوت", "تعليق صوتي وحوار"), ChatType("ui", "واجهة", "تصميم واجهات HTML"), ChatType("document", "مستندات", "شرائح، Markdown، CSV، JSON وHTML"))

data class Starter(val title: String, val desc: String, val prompt: String)
private fun S(a: String, b: String, c: String) = Starter(a, b, c)
val TEXT_STARTERS = listOf(S("توليد مستندات وشرائح باذخة","صياغة ملفات Word، PDF، وسلايدات برزنتيشن منسقة وجاهزة بالكامل.","اكتب لي تقرير شامل عن الذكاء الاصطناعي التوليدي في 5 صفحات"), S("إنفوجرافيك مرئي احترافي — «المصمم»","تصميم إنفوجرافيك عالي الدقة لإبراز الإحصائيات والمقارنات والخطط.","صمم إنفوجرافيك شبكة إحصائيات احترافي لأهم مؤشرات الأداء والنمو"), S("بحث مباشر في Google Grounding","الوصول للنتائج الحية والمصادر الحديثة عبر محرك بحث جوجل المباشر.","أحدث المستجدات في العالم اليوم مع المصادر"), S("صياغة المراسلات والخطابات الرسمية","كتابة المقالات والخطابات والبريد الإلكتروني بأسلوب احترافي رفيع.","صغ خطاب رسمي بطلب دعم مشروع تقني موجه لمدير الشركة"))
val TYPE_STARTERS = mapOf(
    "document" to listOf(S("عرض تقديمي لمشروع","شرائح مرتبة بعناوين ونقاط واضحة.","اعمل عرض تقديمي عن خطة إطلاق متجر إلكتروني"), S("جدول بيانات CSV","ملف جاهز للفتح بإكسل أو Sheets.","جهّزلي جدول CSV لميزانية شهرية لعائلة من 4 أشخاص")),
    "image" to listOf(Starter("صورة منتج", "خلفية بسيطة وإضاءة ناعمة", "صورة منتج لعلبة قهوة على خلفية رمادية دافئة وإضاءة نافذة"), Starter("بوست إعلاني", "جاهز لإنستغرام", "بوست إعلاني لافتتاح مطعم شاورما مع مساحة للنص")),
    "video" to listOf(Starter("مقطع سينمائي", "8 ثوانٍ", "لقطة سينمائية بطيئة لفنجان قهوة يتصاعد منه البخار عند الفجر"), Starter("إعلان قصير", "عمودي للسوشال", "إعلان عمودي لتطبيق توصيل خضار طازجة")),
    "voice" to listOf(Starter("تعليق إعلاني", "صوت واحد", "أهلاً بكم في مطعم الزيتونة، حيث الطعم الأصيل يلتقي بالضيافة"), Starter("حوار بودكاست", "صوتين", "أحمد: شو رأيك بالذكاء الاصطناعي؟\nسارة: صار جزء من شغلنا اليومي")),
    "ui" to listOf(Starter("صفحة هبوط", "متجاوبة RTL", "صفحة هبوط لمتجر عطور بتصميم هادئ"), Starter("لوحة تحكم", "مخططات وجداول", "لوحة تحكم مبيعات بسيطة مع رسوم بيانية")))

data class Pkg(val id: String, val name: String, val tagline: String, val points: Int, val usd: Int, val badge: String?, val features: List<String>)
val PACKAGES = listOf(
    Pkg("pkg_5", "الشرارة", "أول خطوة نحو إبداعك الحقيقي", 50, 5, null, listOf("50 نقطة تضاف فوراً لرصيدك", "وصول كامل إلى Creatively AI", "وصول إلى ناجي من مصادرك — دردشة مقيّدة بمصادرك", "توليد صور وفيديوهات بأحدث نماذج الذكاء الاصطناعي", "يكفي لعشرات التصاميم أو عدة مقاطع فيديو")),
    Pkg("pkg_10", "المُبتكر", "رصيد أكبر، وأدوات أذكى تشتغل لحسابك", 100, 10, "الأكثر طلباً", listOf("كل مزايا باقة الشرارة", "100 نقطة لمشاريع متواصلة بلا توقف", "وصول كامل إلى Creatively AI", "وصول حصري إلى Naje AI Agent — وكيلك الذكي لتنفيذ المهام", "وصول إلى ناجي المطور — فحص أرشيف الموقع وكتابة بريف للوكيل")),
    Pkg("pkg_20", "الأسطورة", "كل أدوات ناجي بين إيديك، بلا أي حدود", 200, 20, "القوة الكاملة", listOf("كل مزايا باقة المُبتكر", "200 نقطة لأقصى إنتاجية وأعلى أولوية", "وصول كامل لكل أدوات المنصة بدون استثناء", "وصول إلى Naje Ad — أداة صناعة الإعلانات الاحترافية", "توليد فيديوهات تصل حتى 30 ثانية بجودة سينمائية")))

val CV_PERSONAS = listOf(Opt("student", "طالب", "التعليم والمشاريع أولاً"), Opt("graduate", "خرّيج", "تدريب + مشاريع + مهارات"), Opt("employee", "موظف", "خبرة ثم مهارات"),
    Opt("switcher", "أغيّر مجالي", "نقل المهارات بصدق"), Opt("freelancer", "مستقل", "عملاء ومشاريع لا شركة واحدة"), Opt("manager", "مدير", "قيادة وأرقام"),
    Opt("specialist", "مختص", "عمق تقني"), Opt("no_experience", "بدون خبرة بعد", "دراسة، تطوع، دورات"))

val DOC_FORMATS = listOf(Opt("deck", "عرض شرائح"), Opt("pdf_doc", "PDF"), Opt("docx", "Word"), Opt("markdown", "Markdown"), Opt("csv", "CSV"), Opt("json", "JSON"), Opt("html", "HTML"), Opt("txt", "نص"))

/** General chat router: mirrors web creationEngine.resolveOpenFormat + intent cues. Returns (type, docFormat). */
fun routeIntent(p: String): Pair<String, String?> {
    val t = p.lowercase()
    fun has(r: String) = Regex(r, RegexOption.IGNORE_CASE).containsMatchIn(t)
    return when {
        has("فيديو|فديو|\\bvideo\\b|مقطع متحرك|ريلز|\\breels?\\b|انيميشن|animation") -> "video" to null
        has("بوربوينت|powerpoint|\\bpptx\\b|عرض تقديمي|شرائح|سلايد|slides|deck") -> "document" to "deck"
        has("مارك\\s*داون|markdown|\\.md\\b") -> "document" to "markdown"
        has("\\bcsv\\b|قيم مفصولة|ملف جدول") -> "document" to "csv"
        has("\\bjson\\b|جيسون") -> "document" to "json"
        has("صفحة هبوط|landing page|واجهة|صفحة ويب|موقع ويب|\\bhtml\\b|\\bui\\b") -> "ui" to null
        has("بصوت|تعليق صوتي|اقرأ.*بصوت|حوّل.*لصوت|voice ?over|\\btts\\b|\\bmp3\\b|بودكاست") -> "voice" to null
        has("ارسم|رسمة|صورة|صوره|صور |لوقو|شعار|بوستر|ملصق|إنفوجرافيك|انفوجرافيك|\\bimage\\b|\\bpicture\\b|\\blogo\\b|\\bposter\\b") -> "image" to null
        else -> "text" to null
    }
}
fun autoAspect(p: String) = when { Regex("ستوري|story|ريل|عمودي|portrait|9:16").containsMatchIn(p) -> "9:16"; Regex("بانر|banner|غلاف|cover|يوتيوب|youtube|عريض|16:9").containsMatchIn(p) -> "16:9"; Regex("بوستر|poster|4:5").containsMatchIn(p) -> "4:5"; else -> "1:1" }
fun wantsLive(p: String) = Regex("اليوم|هلأ|الآن|آخر|أحدث|أخبار|سعر|latest|today|news|current").containsMatchIn(p)
