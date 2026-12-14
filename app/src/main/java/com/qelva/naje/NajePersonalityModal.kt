package com.qelva.naje

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONObject

/*
 * 1:1 Jetpack Compose port of NajePersonalityAssessmentModal.tsx (G10-031, G10-032, G10-033):
 * - Full-screen 15-question exploratory personality assessment modal ("ما وراء الشخصية")
 * - Glassy inset gradient textarea with live char count and starter suggestion chips
 * - Summary overview & jump grid with final 5-point compiled analysis prompt submission
 * - Local draft persistence via SharedPreferences
 */

private fun pmText(ar: String, en: String) = if (Lang.en) en else ar

private const val PERSONALITY_PREFS = "naje_personality_prefs"
private const val PERSONALITY_DRAFT_KEY = "naje_personality_answers_draft_v1"

private val LuPersonalityListFilter: ImageVector by lazy {
    lu("list-filter", "M3 6h18", "M7 12h10", "M10 18h4")
}
private val LuPersonalityRotateCcw: ImageVector by lazy {
    lu("rotate-ccw", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5")
}

data class PersonalityQuestion(
    val id: Int,
    val number: String,
    val title: String,
    val scenario: String,
    val placeholder: String,
    val starterTags: List<String> = emptyList(),
)

val PERSONALITY_QUESTIONS: List<PersonalityQuestion> = listOf(
    PersonalityQuestion(
        id = 1,
        number = "01",
        title = "الدور الغريزي",
        scenario = "تخيل أنك في وضع طارئ أو أزمة مفاجئة مع مجموعة من الناس. أي دور ستلعبه غريزيًا وتلقائيًا دون تفكير؟ (جندي، قائد، طبيب، معالج، مهندس، مخطط، مفاوض، مستشار... أو دور لم يخطر ببال أحد؟)",
        placeholder = "الدور الذي سألعبه تلقائيًا هو... لأنني...",
        starterTags = listOf("قائد يمسك زمام الأمور", "مخطط يحلل بهدوء", "معالج يحتوي الهلع", "جندي ينفذ فورًا", "مفاوض يمتص التوتر"),
    ),
    PersonalityQuestion(
        id = 2,
        number = "02",
        title = "الغرفة المغلقة",
        scenario = "دخلت غرفة لا يوجد فيها أحد، وعلى طاولتها مرآة ورسالة وصندوق مغلق. قيل لك إن شيئًا واحدًا منها سيكشف حقيقة عن نفسك لم تكن تعرفها. ماذا ستختار؟ وماذا تتوقع أن تجد؟",
        placeholder = "سأختار... لأنني أتوقع أن أكتشف...",
        starterTags = listOf("المرآة لرؤية صورتي الحقيقية", "الرسالة لمعرفة كلام غائب", "الصندوق المغلق لفك لغز خفي"),
    ),
    PersonalityQuestion(
        id = 3,
        number = "03",
        title = "الشخص الذي ظلمك",
        scenario = "شخص أساء إليك في الماضي، ثم عاد إليك في وقت أصبح فيه بحاجة حقيقية لمساعدتك. لا يوجد أحد يراقب موقفك. ماذا ستفعل؟ وما الذي سيحكم قرارك؟",
        placeholder = "سأساعده، سأرفض، سأواجهه أولًا... ما السبب الحقيقي؟",
        starterTags = listOf("أساعده احترامًا لمبادئي", "أرفض ليتحمل نتيجة أفعاله", "أواجهه بما فعل ثم أقرر", "أشترط اعتذارًا صريحًا"),
    ),
    PersonalityQuestion(
        id = 4,
        number = "04",
        title = "أمام الجميع",
        scenario = "تحدثت أمام مجموعة من الناس، وفهم الجميع كلامك بطريقة خاطئة، وأصبحوا يحكمون عليك بناءً على ذلك. لديك فرصة واحدة لتوضيح موقفك. كيف ستتصرف؟",
        placeholder = "سأشرح موقفي، سأصمت، سأغادر، سأواجههم...",
        starterTags = listOf("أشرح بحزم وهدوء لمرة واحدة", "أصمت لأن التبرير ضعف", "أواجه سوء الظن مباشرة", "أنسحب وأترك الأيام توضح"),
    ),
    PersonalityQuestion(
        id = 5,
        number = "05",
        title = "الثمن الخفي للنجاح",
        scenario = "عُرضت عليك فرصة تحقق بها أكبر أحلامك، لكنها تتطلب منك التنازل عن مبدأ أخلاقي تؤمن به. لن يعرف أحد أنك تنازلت عنه. ماذا ستقرر؟ وأين تضع حدودك؟",
        placeholder = "الشيء الذي لا يمكن أن أتنازل عنه هو...",
        starterTags = listOf("كرامتي ونزاهتي خط أحمر", "المبادئ تُكيّف بحسب الثمن والغاية", "أرفض تمامًا بلا تردد", "أحاول الالتفاف دون تنازل"),
    ),
    PersonalityQuestion(
        id = 6,
        number = "06",
        title = "حين ينهار الفريق",
        scenario = "أنت ضمن فريق يعمل على مشروع مهم، وفجأة فشل المشروع، وبدأ الجميع يلوم بعضهم بعضًا. لا أحد يعرف ماذا يفعل. ما أول شيء ستفعله؟ وأي دور ستأخذه تلقائيًا؟",
        placeholder = "سأجمع الفريق، سأبحث عن السبب، سأتحمل المسؤولية، سأعيد توزيع الأدوار...",
        starterTags = listOf("إيقاف اللوم والتركيز على الحل", "تحمل المسؤولية لحماية الجميع", "تشخيص الخطأ الفني ببرود", "إعادة هيكلة المهام فورًا"),
    ),
    PersonalityQuestion(
        id = 7,
        number = "07",
        title = "لقاء نفسك القديمة",
        scenario = "تخيّل أنك قابلت نفسك قبل خمس سنوات. لديك خمس دقائق فقط لتقول له شيئًا واحدًا. ماذا ستقول؟ وما الشيء الذي ستمنعه من فعله؟",
        placeholder = "سأقول له... وأتمنى لو أنه يعرف...",
        starterTags = listOf("لا تخف وكن أجرأ", "توقف عن إرضاء الجميع", "اختر من تثق به بعناية", "استمر فكل تعب سيؤتي ثماره"),
    ),
    PersonalityQuestion(
        id = 8,
        number = "08",
        title = "الحقيقة المؤلمة",
        scenario = "هناك شخص يعرفك جيدًا، اقترب منك وقال: أستطيع أن أخبرك بحقيقة واحدة عن نفسك تتجنب مواجهتها. ما الحقيقة التي تتوقع أن يقولها؟",
        placeholder = "ربما سيخبرني أنني...",
        starterTags = listOf("أقسو على نفسي أكثر من اللازم", "أخاف من الضعف أو إظهار حاجتي", "أتردد في اتخاذ قرارات حاسمة", "أهرب من المواجهة"),
    ),
    PersonalityQuestion(
        id = 9,
        number = "09",
        title = "الخيانة الصامتة",
        scenario = "اكتشفت أن شخصًا تثق به كان يخفي عنك جانبًا كبيرًا من حياته، لكنه لم يؤذك مباشرة. هل تتغير نظرتك إليه؟ وهل ستمنحه فرصة لتفسير نفسه؟",
        placeholder = "أول شيء سأشعر به... وبعدها سأفعل...",
        starterTags = listOf("تسقط الثقة تمامًا", "أسمع أسبابه بهدوء", "أتقبل حق خصوصيته بشرط الصدق", "أضع مسافة أمان جديدة"),
    ),
    PersonalityQuestion(
        id = 10,
        number = "10",
        title = "السلطة المطلقة",
        scenario = "أصبحت مسؤولًا عن مدينة كاملة لمدة سنة. لا يوجد أحد يملي عليك قراراتك، لكن كل قرار سيؤثر في حياة الناس. ما أول ثلاثة أشياء ستغيرها؟ وما الشيء الذي سترفض فعله مهما تعرضت للضغط؟",
        placeholder = "أول قرار... والثاني... والثالث...",
        starterTags = listOf("العدالة ومحاربة المحسوبية", "إعادة بناء التعليم والصحة", "رفض الظلم الفردي بحجة الصالح العام"),
    ),
    PersonalityQuestion(
        id = 11,
        number = "11",
        title = "الشيء الذي تحسده",
        scenario = "رأيت شخصًا يمتلك صفة لا تملكها، وشعرت بشيء من الغيرة تجاهه. ما الصفة التي قد تثير هذا الشعور لديك؟ ولماذا تعني لك الكثير؟",
        placeholder = "أغبط من يمتلك... لأنني أشعر أن...",
        starterTags = listOf("الهدوء النفسي وتجاهل آراء الناس", "الجرأة المطلقة في التعبير", "القدرة على التسامح والنسيان بسرعة", "الانضباط الحديدي"),
    ),
    PersonalityQuestion(
        id = 12,
        number = "12",
        title = "اختفاء الضجيج",
        scenario = "استيقظت يومًا واكتشفت أنك أصبحت وحيدًا في عالم هادئ، لا أحد ينتظر منك شيئًا، ولا توجد توقعات أو مسؤوليات اجتماعية. كيف ستعيش يومك؟ وما أول شيء ستفتقده؟",
        placeholder = "سأبدأ يومي بـ... وأكثر ما سأفتقده...",
        starterTags = listOf("سأتنفس بحرية لأول مرة", "سأفتقد دفء العلاقات والحوار", "سأمارس شغفي دون إثبات شيء لأحد", "سأشعر بالوحشة والفراغ"),
    ),
    PersonalityQuestion(
        id = 13,
        number = "13",
        title = "القرار الذي لا رجعة فيه",
        scenario = "أمامك طريقان: الأول آمن ومستقر لكنه لا يشبه طموحاتك، والثاني مجهول وقد يغير حياتك بالكامل، لكنه يحمل احتمال الفشل. كيف ستختار؟ وما الذي قد يجعلك تتراجع؟",
        placeholder = "سأختار... لأن... والشيء الذي قد يخيفني هو...",
        starterTags = listOf("أختار المجهول لأن الندم أسوأ من الفشل", "أختار الأمان أولاً ثم أوسع طموحي", "أحسب المخاطرة ثم أقفز", "المسؤولية تجاه أهلي قد تعيقني"),
    ),
    PersonalityQuestion(
        id = 14,
        number = "14",
        title = "ما وراء القناع",
        scenario = "تخيّل أن شخصًا استطاع رؤية أفكارك دون أن يسمع كلماتك، وعرف كل ما تخفيه من طموحات ومخاوف وتناقضات. ما أكثر شيء ستخشى أن يراه؟ وما أكثر شيء تتمنى أن يفهمه؟",
        placeholder = "أخشى أن يرى... وأتمنى أن يفهم...",
        starterTags = listOf("أخشى أن يرى قلقي المستمر", "أتمنى أن يفهم نقاء نواياي رغم قلة كلماتي", "أخشى أن يرى خوفي من الخذلان", "أتمنى أن يدرك عمق معاناتي بصمت"),
    ),
    PersonalityQuestion(
        id = 15,
        number = "15",
        title = "بعد مئة عام",
        scenario = "تخيّل أن مئة سنة مرت، ولم يعد أحد يعرفك شخصيًا، لكن بقيت آثار أفعالك. ماذا تتمنى أن يكون قد بقي منك؟ وما الجملة التي تتمنى أن يقولها شخص عنك بعد رحيلك؟",
        placeholder = "أتمنى أن يبقى... وأن يقولوا عني...",
        starterTags = listOf("أثر طيب خفف عن غيري", "«كان إنسانًا صادقًا لم يساوم على مبادئه»", "عمل علمي أو معرفي ينتفع به", "«ترك أثرًا لا يُمحى»"),
    ),
)

/**
 * Exact 5-point compiled personality analysis prompt from NajePersonalityAssessmentModal.tsx (lines 238-259).
 */
fun compilePersonalityAnalysisPrompt(answers: Map<Int, String>): String {
    val answersListFormatted = PERSONALITY_QUESTIONS.joinToString("\n") { q ->
        val ans = (answers[q.id] ?: "").trim()
        "### [السؤال ${q.number} | ${q.title}]\nالسؤال: ${q.scenario}\nالإجابة: ${ans.ifEmpty { "— (لم يقم بالإجابة)" }}\n"
    }

    return """أريدك أن تحلل شخصيتي بناءً على إجاباتي في الاختبار الاستكشافي: «ما وراء الشخصية» (15 سؤالًا).

ملاحظة مهمة من المستجيب:
لا تحاول أن تبدو مجاملاً أو تصفني بأنني شخص عظيم أو حكيم وشجاع بشكل مثالي ومبتذل. أريدك أن تكشف طريقة تفكيري الحقيقية ومخاوفي ودوافعي الداخلية، علاقتي بالناس والثقة، كيف أتعامل مع الفشل والضغط، والتناقضات الموجودة في شخصيتي، وتخرج لي بتحليل عميق يجعلني أتوقف أمام نفسي وأقول: «لم أنتبه لهذا الجانب من قبل».

---
إليك إجاباتي على الأسئلة الـ 15 كاملة:

$answersListFormatted
---

المطلوب منك في تحليلك:
1. **قراءة البوصلة النفسية المحركة**: ما هو الخوف الجوهري والدافع العميق المحرك لقراراتي؟
2. **الغريزة تحت الضغط والأزمات**: كيف تترجم إجاباتي سلوكي الحقيقي عند الانهيار أو التهديد؟
3. **ديناميكية الثقة والناس**: أين تقع حدودي الحقيقية بين التسامح والحذر والسيطرة؟
4. **التناقضات الصامتة غير المعلنة**: ما هي التناقضات الكامنة بين ما قلته في سؤال وآخر؟
5. **مرآة الحقيقة الصادمة**: فكرة واحدة صادمة أو ملهمة لم أفكر فيها من قبل تخص مستقبلي ومساري."""
}

private fun loadPersonalityDraft(ctx: Context): Map<Int, String> {
    return runCatching {
        val raw = ctx.getSharedPreferences(PERSONALITY_PREFS, Context.MODE_PRIVATE)
            .getString(PERSONALITY_DRAFT_KEY, null) ?: return emptyMap()
        val obj = JSONObject(raw)
        buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val id = k.toIntOrNull() ?: continue
                put(id, obj.optString(k, ""))
            }
        }
    }.getOrDefault(emptyMap())
}

private fun savePersonalityDraft(ctx: Context, answers: Map<Int, String>) {
    runCatching {
        val obj = JSONObject()
        answers.forEach { (k, v) -> obj.put(k.toString(), v) }
        ctx.getSharedPreferences(PERSONALITY_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(PERSONALITY_DRAFT_KEY, obj.toString())
            .apply()
    }
}

private fun clearPersonalityDraft(ctx: Context) {
    runCatching {
        ctx.getSharedPreferences(PERSONALITY_PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(PERSONALITY_DRAFT_KEY)
            .apply()
    }
}

/**
 * Full-screen 15-question Personality Assessment Modal (G10-031, G10-032, G10-033).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NajePersonalityAssessmentModal(
    isOpen: Boolean,
    onClose: () -> Unit,
    onSubmit: (compiledPrompt: String) -> Unit,
    preview: Boolean = false,
) {
    if (!isOpen) return

    val ctx = LocalContext.current
    val dark = IsDark
    val still = LocalStill.current
    val isRtl = !Lang.en

    var currentIndex by remember { mutableIntStateOf(0) }
    var showSummaryView by remember { mutableStateOf(false) }
    var askClearDraft by remember { mutableStateOf(false) }
    var answers by remember(preview) {
        mutableStateOf(
            if (preview) {
                mapOf(
                    1 to "مخطط يحلل بهدوء، لأن الهدوء يخليني أشوف الحل قبل ما يتوتر الكل.",
                    2 to "الرسالة لمعرفة كلام غائب",
                )
            } else {
                loadPersonalityDraft(ctx)
            },
        )
    }

    fun updateAnswer(questionId: Int, text: String) {
        val next = answers.toMutableMap().apply { put(questionId, text) }
        answers = next
        if (!preview) savePersonalityDraft(ctx, next)
    }

    val totalCount = PERSONALITY_QUESTIONS.size
    val currentQ = PERSONALITY_QUESTIONS[currentIndex.coerceIn(0, totalCount - 1)]
    val answeredCount = remember(answers) {
        answers.values.count { it.trim().isNotEmpty() }
    }
    val targetProgress = if (showSummaryView) {
        answeredCount.toFloat() / totalCount.toFloat()
    } else {
        (currentIndex + 1).toFloat() / totalCount.toFloat()
    }
    val pctDisplay = Math.round(targetProgress * 100f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = if (still) 0 else 300, easing = FastOutSlowInEasing),
        label = "personalityProgress",
    )

    val enterAnim = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) {
            enterAnim.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
        }
    }

    fun handleNext() {
        if (currentIndex < totalCount - 1) {
            currentIndex += 1
        } else {
            showSummaryView = true
        }
    }

    fun handlePrev() {
        if (showSummaryView) {
            showSummaryView = false
            return
        }
        if (currentIndex > 0) {
            currentIndex -= 1
        }
    }

    fun handleSubmitAnalysis() {
        val prompt = compilePersonalityAnalysisPrompt(answers)
        onSubmit(prompt)
        onClose()
    }

    val modalBg = if (dark) Color(0xFF2F2F2F) else Color.White
    val modalBorder = if (dark) Color(0xFF3A3A3A) else Color(0xE6E4E4E7)
    val headerBg = if (dark) Color(0xFF212121) else Color(0x99FAFAFA)
    val footerBg = if (dark) Color(0xFF212121) else Color(0xB3FAFAFA)
    val hairline = if (dark) Color(0xFF3A3A3A) else Color(0xFFF4F4F5)
    val titleColor = if (dark) Color.White else Color(0xFF18181B)
    val mutedColor = if (dark) Color(0xFFAFAFAF) else Color(0xFF71717A)
    val purpleAccent = if (dark) Color(0xFFAFAFAF) else Color(0xFF7E22CE)
    val purpleSolid = if (dark) Color(0xFF2F2F2F) else Color(0xFF9333EA)
    val indigoSolid = Color(0xFF4F46E5)

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f * enterAnim.value))
                    .clickable(remember { MutableInteractionSource() }, null, onClick = onClose)
                    .systemBarsPadding()
                    .imePadding()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                val modalShape = RoundedCornerShape(24.dp)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .widthIn(max = 672.dp)
                        .fillMaxHeight(0.92f)
                        .graphicsLayer {
                            alpha = enterAnim.value
                            val sc = 0.96f + 0.04f * enterAnim.value
                            scaleX = sc
                            scaleY = sc
                            translationY = (1f - enterAnim.value) * 12.dp.toPx()
                        }
                        .shadow(24.dp, modalShape, ambientColor = Color(0x4D000000), spotColor = Color(0x4D000000))
                        .clip(modalShape)
                        .background(modalBg)
                        .border(1.dp, modalBorder, modalShape)
                        .clickable(remember { MutableInteractionSource() }, null) {},
                ) {
                    // Subtle ambient purple & indigo glow blobs matching web lines 280-281
                    Canvas(Modifier.matchParentSize()) {
                        if (dark) return@Canvas
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFA855F7).copy(alpha = if (dark) 0.14f else 0.10f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.72f, size.height * 0.06f),
                                radius = size.width * 0.55f,
                            ),
                            center = Offset(size.width * 0.72f, size.height * 0.06f),
                            radius = size.width * 0.55f,
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF6366F1).copy(alpha = if (dark) 0.14f else 0.10f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.28f, size.height * 0.94f),
                                radius = size.width * 0.55f,
                            ),
                            center = Offset(size.width * 0.28f, size.height * 0.94f),
                            radius = size.width * 0.55f,
                        )
                    }

                    Column(Modifier.fillMaxSize()) {
                        // ── Header + Progress Track ───────────────────────────
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(headerBg)
                                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        Modifier
                                            .clip(CircleShape)
                                            .background(if (dark) Color(0xCC3B0764) else Color(0xFFF3E8FF))
                                            .border(
                                                1.dp,
                                                if (dark) Color(0x996B21A8) else Color(0x99E9D5FF),
                                                CircleShape,
                                            )
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            pmText("اختبار استكشافي", "Exploratory Test"),
                                            color = if (dark) Color(0xFFD8B4FE) else Color(0xFF6B21A8),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                    }
                                    Text(
                                        pmText("ما وراء الشخصية", "Beyond Personality"),
                                        color = titleColor,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (showSummaryView) purpleSolid else Color.Transparent)
                                            .clickable { showSummaryView = !showSummaryView }
                                            .padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            LuPersonalityListFilter,
                                            contentDescription = pmText("كل الأسئلة", "All questions"),
                                            tint = if (showSummaryView) Color.White else mutedColor,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            pmText("كل الأسئلة", "All"),
                                            color = if (showSummaryView) Color.White else mutedColor,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                        )
                                    }

                                    Box(
                                        Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { askClearDraft = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            LuPersonalityRotateCcw,
                                            contentDescription = pmText("إعادة ضبط الإجابات", "Reset answers"),
                                            tint = mutedColor,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }

                                    Box(
                                        Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(onClick = onClose),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            LuX,
                                            contentDescription = pmText("إغلاق", "Close"),
                                            tint = mutedColor,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                            }

                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (showSummaryView) {
                                        pmText(
                                            "ملخص الإجابات ($answeredCount من $totalCount مكتمل)",
                                            "Summary ($answeredCount of $totalCount completed)",
                                        )
                                    } else {
                                        pmText(
                                            "السؤال ${currentIndex + 1} من $totalCount",
                                            "Question ${currentIndex + 1} of $totalCount",
                                        )
                                    },
                                    color = mutedColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = pmText("$pctDisplay% مكتمل", "$pctDisplay% complete"),
                                    color = purpleAccent,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }

                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(if (dark) Color(0xFF27272A) else Color(0xCCE4E4E7)),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(animatedProgress.coerceAtLeast(0.02f))
                                        .clip(CircleShape)
                                        .then(if (dark) Modifier.background(Color(0xFFAFAFAF)) else Modifier.background(Brush.horizontalGradient(listOf(purpleSolid, indigoSolid)))),
                                )
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = hairline)

                        // ── Body (Summary Grid OR Single Question Card) ───────
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                        ) {
                            AnimatedContent(
                                targetState = if (showSummaryView) -1 else currentIndex,
                                transitionSpec = {
                                    if (still) {
                                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                    } else {
                                        val dir = if (targetState > initialState) 1 else -1
                                        (slideInHorizontally(tween(200)) { it / 14 * dir } + fadeIn(tween(200)))
                                            .togetherWith(slideOutHorizontally(tween(180)) { -it / 14 * dir } + fadeOut(tween(180)))
                                    }
                                },
                                label = "personalityStep",
                            ) { stateIdx ->
                                if (stateIdx == -1) {
                                    PersonalitySummaryView(
                                        answers = answers,
                                        dark = dark,
                                        onJump = { idx ->
                                            currentIndex = idx
                                            showSummaryView = false
                                        },
                                        onSubmit = ::handleSubmitAnalysis,
                                    )
                                } else {
                                    val q = PERSONALITY_QUESTIONS[stateIdx.coerceIn(0, totalCount - 1)]
                                    PersonalityQuestionCardView(
                                        question = q,
                                        answer = answers[q.id].orEmpty(),
                                        dark = dark,
                                        onAnswerChange = { updateAnswer(q.id, it) },
                                    )
                                }
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = hairline)

                        // ── Footer Navigation Bar ─────────────────────────────
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(footerBg)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                // Previous button
                                val prevDisabled = currentIndex == 0 && !showSummaryView
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            when {
                                                prevDisabled -> Color.Transparent
                                                dark -> Color(0xCC27272A)
                                                else -> Color.White
                                            },
                                        )
                                        .border(
                                            1.dp,
                                            when {
                                                prevDisabled -> if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
                                                dark -> Color(0xFF3F3F46)
                                                else -> Color(0xFFD4D4D8)
                                            },
                                            RoundedCornerShape(16.dp),
                                        )
                                        .clickable(enabled = !prevDisabled, onClick = ::handlePrev)
                                        .padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        if (isRtl) LuChevronRight else LuChevronLeft,
                                        contentDescription = null,
                                        tint = if (prevDisabled) mutedColor.copy(alpha = 0.4f) else titleColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        pmText("السابق", "Previous"),
                                        color = if (prevDisabled) mutedColor.copy(alpha = 0.4f) else titleColor,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }

                                // Middle scrollable quick-jump numbers (01..15)
                                Row(
                                    Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PERSONALITY_QUESTIONS.forEachIndexed { idx, q ->
                                        val isCur = idx == currentIndex && !showSummaryView
                                        val isFilled = answers[q.id]?.trim()?.isNotEmpty() == true
                                        Box(
                                            Modifier
                                                .size(24.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    when {
                                                        isCur -> purpleSolid
                                                        isFilled -> if (dark) Color(0xFF2F2F2F) else Color(0xFFF3E8FF)
                                                        else -> if (dark) Color(0xFF212121) else Color(0xFFF4F4F5)
                                                    },
                                                )
                                                .then(
                                                    if (isFilled && !isCur) {
                                                        Modifier.border(
                                                            1.dp,
                                                            if (dark) Color(0x996B21A8) else Color(0xFFE9D5FF),
                                                            RoundedCornerShape(8.dp),
                                                        )
                                                    } else {
                                                        Modifier
                                                    },
                                                )
                                                .clickable {
                                                    currentIndex = idx
                                                    showSummaryView = false
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                q.number,
                                                color = when {
                                                    isCur -> Color.White
                                                    isFilled -> purpleAccent
                                                    else -> mutedColor
                                                },
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                style = TextStyle(fontFeatureSettings = "tnum"),
                                            )
                                        }
                                    }
                                }

                                // Next or Final Submit button
                                val isFinal = currentIndex == totalCount - 1 || showSummaryView
                                if (isFinal) {
                                    val submitBg = if (dark) Color.White else Color(0xFF18181B)
                                    val submitFg = if (dark) Color(0xFF09090B) else Color.White
                                    Row(
                                        Modifier
                                            .pressScale(.96f)
                                            .shadow(4.dp, RoundedCornerShape(16.dp))
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(submitBg)
                                            .clickable(onClick = ::handleSubmitAnalysis)
                                            .padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            pmText("أرسل إجاباتي للتحليل", "Send for analysis"),
                                            color = submitFg,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                        Text("🧠", fontSize = 14.sp)
                                    }
                                } else {
                                    Row(
                                        Modifier
                                            .pressScale(.96f)
                                            .shadow(4.dp, RoundedCornerShape(16.dp))
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(purpleSolid)
                                            .clickable(onClick = ::handleNext)
                                            .padding(horizontal = 16.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            pmText("التالي", "Next"),
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Icon(
                                            if (isRtl) LuChevronLeft else LuChevronRight,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }

                            Text(
                                pmText(
                                    "بتقدر ترجع وتغيّر إجاباتك قبل الإرسال.",
                                    "You can go back and change your answers before submitting.",
                                ),
                                color = mutedColor,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }

    if (askClearDraft) {
        AlertDialog(
            onDismissRequest = { askClearDraft = false },
            title = { Text(pmText("إعادة ضبط الإجابات", "Reset answers")) },
            text = {
                Text(
                    pmText(
                        "بدك فعلاً تعيد ضبط كل الإجابات وتبلّش من جديد؟",
                        "Are you sure you want to clear all answers and start over?",
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        askClearDraft = false
                        answers = emptyMap()
                        currentIndex = 0
                        showSummaryView = false
                        if (!preview) clearPersonalityDraft(ctx)
                    },
                ) { Text(pmText("إعادة ضبط", "Reset"), color = W.rose) }
            },
            dismissButton = {
                TextButton(onClick = { askClearDraft = false }) {
                    Text(pmText("إلغاء", "Cancel"))
                }
            },
        )
    }
}

/**
 * G10-032: Single Question Card View with bordered scenario box, glassy inset gradient textarea,
 * live char count, and clickable starter tag chips that append to the answer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonalityQuestionCardView(
    question: PersonalityQuestion,
    answer: String,
    dark: Boolean,
    onAnswerChange: (String) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }

    val cardBg = if (dark) Color(0x8018181B) else Color(0xCCFAFAFA)
    val cardBorder = if (dark) Color(0xB327272A) else Color(0xB3E4E4E7)
    val titleColor = if (dark) Color.White else Color(0xFF18181B)
    val mutedColor = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val purpleLabel = if (dark) Color(0xFFC084FC) else Color(0xFF7E22CE)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Scenario in bordered box
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    question.number,
                    color = purpleLabel,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                )
                Text("|", color = purpleLabel.copy(alpha = 0.4f), fontSize = 12.sp)
                Text(
                    question.title,
                    color = purpleLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                question.scenario,
                color = titleColor,
                fontSize = 16.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        // Glassy Input Box ("صندوق الكتابة إلي جوا زجاجي")
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                pmText("اكتب شو بيخطر ببالك بصدق وبدون تجميل:", "Write what comes to mind honestly:"),
                color = mutedColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )

            val outerGradient = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.45f), Color.Transparent),
            )
            val innerBorderColor = when {
                focused && dark -> Color(0xFFFBBF24)
                focused -> Color(0xFFA855F7)
                dark -> Color(0xFF3A3A3A)
                else -> Color(0xCCE4E4E7)
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (dark) Modifier else Modifier.shadow(
                            elevation = 6.dp,
                            shape = RoundedCornerShape(16.dp),
                            ambientColor = Color(0x14000000),
                            spotColor = Color(0x14000000),
                        ),
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .then(if (dark) Modifier.background(Color(0xFF2F2F2F)) else Modifier.background(outerGradient))
                    .padding(2.dp),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(if (dark) Color(0xFF212121) else Color(0x99FFFFFF))
                        .border(
                            width = if (focused) 1.5.dp else 1.dp,
                            color = innerBorderColor,
                            shape = RoundedCornerShape(15.dp),
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BasicTextField(
                        value = answer,
                        onValueChange = onAnswerChange,
                        minLines = 4,
                        maxLines = 8,
                        textStyle = TextStyle(
                            color = if (dark) Color.White else Color(0xFF18181B),
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                        ),
                        cursorBrush = SolidColor(purpleLabel),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp)
                            .onFocusChanged { focused = it.isFocused },
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxWidth()) {
                                if (answer.isEmpty()) {
                                    Text(
                                        question.placeholder,
                                        color = if (dark) Color(0xE671717A) else Color(0xE6A1A1AA),
                                        fontSize = 14.sp,
                                        lineHeight = 22.sp,
                                    )
                                }
                                inner()
                            }
                        },
                    )

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = if (dark) Color(0x8027272A) else Color(0x80E4E4E7),
                    )

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (answer.trim().isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    LuCheck,
                                    contentDescription = null,
                                    tint = if (dark) Color(0xFF34D399) else Color(0xFF059669),
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    pmText("انحفظت إجابتك", "Answer noted"),
                                    color = if (dark) Color(0xFF34D399) else Color(0xFF059669),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        } else {
                            Text(
                                pmText("بتقدر تتجاوز وتكمّل إذا بدك", "You can skip and continue if you like"),
                                color = mutedColor,
                                fontSize = 11.sp,
                            )
                        }
                        Text(
                            pmText("${answer.length} حرف", "${answer.length} chars"),
                            color = mutedColor,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
        }

        // Starter suggestion tag chips (+text appends on click)
        if (question.starterTags.isNotEmpty()) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    pmText("أفكار ممكن تعبّر عنك:", "Ideas that might resonate:"),
                    color = mutedColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    question.starterTags.forEach { tag ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (dark) Color(0xFF2F2F2F) else Color(0xFFF4F4F5))
                                .border(
                                    1.dp,
                                    if (dark) Color(0xFF3A3A3A) else Color(0xB3E4E4E7),
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable {
                                    val cur = answer.trim()
                                    val next = if (cur.isNotEmpty()) "$cur، $tag" else tag
                                    onAnswerChange(next)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                "+ $tag",
                                color = if (dark) Color.White else Color(0xFF3F3F46),
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * G10-033: Summary overview & jump grid of all 15 questions + final gradient submission card.
 */
@Composable
private fun PersonalitySummaryView(
    answers: Map<Int, String>,
    dark: Boolean,
    onJump: (Int) -> Unit,
    onSubmit: () -> Unit,
) {
    val titleColor = if (dark) Color.White else Color(0xFF18181B)
    val mutedColor = if (dark) Color(0xFFAFAFAF) else Color(0xFF71717A)
    val purpleSolid = if (dark) Color(0xFF2F2F2F) else Color(0xFF9333EA)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Overview banner
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (dark) Color(0xFF212121) else Color(0xFFFAFAFA))
                .border(1.dp, if (dark) Color(0xFF3A3A3A) else Color(0xCCE4E4E7), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(LuSparkles, contentDescription = null, tint = if (dark) Color.White else Color(0xFFA855F7), modifier = Modifier.size(16.dp))
                Text(
                    pmText("استعراض الأسئلة الـ 15", "Overview of all 15 questions"),
                    color = titleColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                pmText(
                    "بتقدر تضغط على أي سؤال لتروح عليه وتعدّل إجابتك، أو اضغط على زر التحليل تحت مباشرة.",
                    "Tap any question to jump and edit your answer, or tap the analysis button below.",
                ),
                color = mutedColor,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }

        // Responsive 1-col / 2-col grid of all 15 question cards
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cols = if (maxWidth >= 460.dp) 2 else 1
            val rows = PERSONALITY_QUESTIONS.chunked(cols)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowQs ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowQs.forEach { q ->
                            val idx = q.id - 1
                            val ans = answers[q.id]?.trim().orEmpty()
                            val isAnswered = ans.isNotEmpty()
                            Row(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        when {
                                            isAnswered && dark -> Color(0xFF2F2F2F)
                                            isAnswered -> Color(0x80FAF5FF)
                                            dark -> Color(0xFF212121)
                                            else -> Color.White
                                        },
                                    )
                                    .border(
                                        1.dp,
                                        when {
                                            isAnswered && dark -> Color(0xFFFBBF24)
                                            isAnswered -> Color(0xCCE9D5FF)
                                            dark -> Color(0xFF3A3A3A)
                                            else -> Color(0xB3E4E4E7)
                                        },
                                        RoundedCornerShape(16.dp),
                                    )
                                    .clickable { onJump(idx) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    Modifier
                                        .padding(top = 2.dp)
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            when {
                                                isAnswered -> purpleSolid
                                                dark -> Color(0xFF212121)
                                                else -> Color(0xB3E4E4E7)
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isAnswered) {
                                        Icon(LuCheck, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    } else {
                                        Text(
                                            q.number,
                                            color = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                        )
                                    }
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        q.title,
                                        color = titleColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        ans.ifEmpty { pmText("ما انجاوب عليه لسا", "Not answered yet") },
                                        color = mutedColor,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        if (rowQs.size < cols) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Final Submission Gradient Card
        val submitCardGrad = Brush.verticalGradient(listOf(Color(0xCCFAF5FF), Color(0x66EEF2FF)))
        val submitBtnBg = if (dark) Color.White else Color(0xFF18181B)
        val submitBtnFg = if (dark) Color.Black else Color.White

        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(16.dp))
                .then(if (dark) Modifier.background(Color(0xFF212121)) else Modifier.background(submitCardGrad))
                .border(1.dp, if (dark) Color(0xFF3A3A3A) else Color(0xCCE9D5FF), RoundedCornerShape(16.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                pmText("خلّصت من كشف أوراقك؟", "Done laying your cards on the table?"),
                color = titleColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                pmText(
                    "ارسل الإجابات اللي كتبتها، وبحلّلها معك. بتقدر تترك أي سؤال بدون إجابة، وناجي بركّز على الجوانب الأعمق.",
                    "Send your written answers for deep analysis. You can leave any question blank and Naje will focus on the deepest patterns.",
                ),
                color = mutedColor,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 420.dp),
            )
            Row(
                Modifier
                    .pressScale(.96f)
                    .shadow(6.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(submitBtnBg)
                    .clickable(onClick = onSubmit)
                    .padding(horizontal = 24.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    pmText("أرسل إجاباتي للتحليل", "Send my answers for analysis"),
                    color = submitBtnFg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text("🧠", fontSize = 16.sp)
            }
        }
    }
}
