package com.qelva.naje

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

internal val LuSlidersHoriz: ImageVector by lazy {
    lu(
        "sliders-horizontal",
        "M21 4h-7",
        "M10 4H3",
        "M21 12h-9",
        "M8 12H3",
        "M21 20h-5",
        "M12 20H3",
        "M14 2v4",
        "M8 10v4",
        "M16 18v4",
    )
}

// ───────────────────────── Clarification Models & Specs (NajeClarificationCard.tsx) ─────────────────────────

enum class ClarificationKind { GITHUB, ARCHITECTURE }

data class ClarificationOption(
    val id: String,
    val label: String,
)

data class ClarificationQuestion(
    val id: String,
    val number: Int,
    val question: String,
    val options: List<ClarificationOption>,
    val defaultOptionId: String? = null,
)

data class ClarificationFlowSpec(
    val heading: String? = null,
    val ctaLabel: String? = null,
    val questions: List<ClarificationQuestion>,
)

fun defaultGithubClarificationSpec(en: Boolean = Lang.en): ClarificationFlowSpec =
    if (en) {
        ClarificationFlowSpec(
            heading = "Let me pin down the right implementation",
            ctaLabel = "Prepare Naje's execution plan",
            questions = listOf(
                ClarificationQuestion(
                    id = "q1_scope",
                    number = 1,
                    question = "What do you want Naje to do on GitHub?",
                    defaultOptionId = "full_agent",
                    options = listOf(
                        ClarificationOption("read_only", "Read projects, analyze code, and detect bugs only"),
                        ClarificationOption("commits_prs", "Edit files and create Commits & Pull Requests"),
                        ClarificationOption("full_agent", "Full coding agent: understand request, edit, test, and prepare changes for merge"),
                    ),
                ),
                ClarificationQuestion(
                    id = "q2_users",
                    number = 2,
                    question = "Who will use this feature?",
                    defaultOptionId = "multi_user",
                    options = listOf(
                        ClarificationOption("multi_user", "Each user connects their own GitHub account"),
                        ClarificationOption("personal_only", "Only me, working on my repositories"),
                    ),
                ),
                ClarificationQuestion(
                    id = "q3_approval",
                    number = 3,
                    question = "How should changes be approved?",
                    defaultOptionId = "auto_scoped",
                    options = listOf(
                        ClarificationOption("manual_review", "Naje edits and tests, and I review before merging"),
                        ClarificationOption("auto_scoped", "Automatic execution within granted permissions"),
                    ),
                ),
            ),
        )
    } else {
        ClarificationFlowSpec(
            heading = "خليني أحدد لك التنفيذ المناسب",
            ctaLabel = "جهّز خطة التنفيذ لناجي",
            questions = listOf(
                ClarificationQuestion(
                    id = "q1_scope",
                    number = 1,
                    question = "شو بدك ناجي يعمل على GitHub؟",
                    defaultOptionId = "full_agent",
                    options = listOf(
                        ClarificationOption("read_only", "قراءة المشاريع وتحليلها واكتشاف الأخطاء فقط"),
                        ClarificationOption("commits_prs", "تعديل الملفات وإنشاء Commits وPull Requests"),
                        ClarificationOption("full_agent", "وكيل برمجي متكامل: يفهم الطلب، يعدّل، يختبر، ويجهّز التغييرات للدمج"),
                    ),
                ),
                ClarificationQuestion(
                    id = "q2_users",
                    number = 2,
                    question = "مين رح يستخدم الميزة؟",
                    defaultOptionId = "multi_user",
                    options = listOf(
                        ClarificationOption("multi_user", "كل مستخدم يربط حساب GitHub الخاص فيه"),
                        ClarificationOption("personal_only", "أنا فقط، للعمل على مستودعاتي"),
                    ),
                ),
                ClarificationQuestion(
                    id = "q3_approval",
                    number = 3,
                    question = "كيف تتم الموافقة على التغييرات؟",
                    defaultOptionId = "auto_scoped",
                    options = listOf(
                        ClarificationOption("manual_review", "ناجي يعدّل ويختبر، وأنا أراجع قبل الدمج"),
                        ClarificationOption("auto_scoped", "تنفيذ تلقائي ضمن الصلاحيات الممنوحة"),
                    ),
                ),
            ),
        )
    }

fun projectArchitectureClarificationSpec(en: Boolean = Lang.en): ClarificationFlowSpec =
    if (en) {
        ClarificationFlowSpec(
            heading = "Let me pin down the right implementation",
            ctaLabel = "Prepare Naje's execution plan",
            questions = listOf(
                ClarificationQuestion(
                    id = "q1_goal",
                    number = 1,
                    question = "What execution scope do you need from Naje?",
                    defaultOptionId = "full_system",
                    options = listOf(
                        ClarificationOption("architecture_plan", "Full architectural design with file structure and database schema"),
                        ClarificationOption("prototype_ui", "Build a complete interactive UI ready to test right away"),
                        ClarificationOption("full_system", "Full system: frontend, backend logic, and thorough end-to-end testing"),
                    ),
                ),
                ClarificationQuestion(
                    id = "q2_style",
                    number = 2,
                    question = "What visual direction and experience do you prefer?",
                    defaultOptionId = "editorial_minimal",
                    options = listOf(
                        ClarificationOption("editorial_minimal", "Clean, sharp editorial design free of generic templates"),
                        ClarificationOption("high_density_pro", "High-density pro dashboard for tools and data"),
                    ),
                ),
                ClarificationQuestion(
                    id = "q3_workflow",
                    number = 3,
                    question = "How would you like to receive the work steps?",
                    defaultOptionId = "smart_summary",
                    options = listOf(
                        ClarificationOption("smart_summary", "Direct smart reply in chat with technical details in the thinking summary"),
                        ClarificationOption("step_by_step", "Detailed engineering report with code and execution steps"),
                    ),
                ),
            ),
        )
    } else {
        ClarificationFlowSpec(
            heading = "خليني أحدد لك التنفيذ المناسب",
            ctaLabel = "جهّز خطة التنفيذ لناجي",
            questions = listOf(
                ClarificationQuestion(
                    id = "q1_goal",
                    number = 1,
                    question = "شو نطاق التنفيذ المطلوب من ناجي؟",
                    defaultOptionId = "full_system",
                    options = listOf(
                        ClarificationOption("architecture_plan", "تصميم معماري شامل مع هيكلة الملفات وقاعدة البيانات"),
                        ClarificationOption("prototype_ui", "بناء واجهة تفاعلية كاملة قابلة للتجربة الفورية"),
                        ClarificationOption("full_system", "نظام متكامل: واجهة أمامية، منطق خلفي، واختبار شامل للتفاصيل"),
                    ),
                ),
                ClarificationQuestion(
                    id = "q2_style",
                    number = 2,
                    question = "شو التوجه البصري والتجربة المفضّلة؟",
                    defaultOptionId = "editorial_minimal",
                    options = listOf(
                        ClarificationOption("editorial_minimal", "تصميم تحريري نظيف ودقيق بعيد عن أي قوالب مكررة"),
                        ClarificationOption("high_density_pro", "لوحة تحكم احترافية عالية الكثافة للأدوات والبيانات"),
                    ),
                ),
                ClarificationQuestion(
                    id = "q3_workflow",
                    number = 3,
                    question = "كيف بتفضّل تستلم خطوات الشغل؟",
                    defaultOptionId = "smart_summary",
                    options = listOf(
                        ClarificationOption("smart_summary", "رد ذكي ومباشر بالدردشة مع وضع التفاصيل التقنية بملخص التفكير"),
                        ClarificationOption("step_by_step", "تقرير هندسي مفصّل مع الكود والخطوات التنفيذية"),
                    ),
                ),
            ),
        )
    }

// ───────────────────────── NajeClarificationCard (1:1 NajeClarificationCard.tsx) ─────────────────────────

@Composable
fun ActiveClarificationThreadCard(
    kind: ClarificationKind,
    disabled: Boolean,
    onClose: () -> Unit,
    onSubmitPlan: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val en = Lang.en
    val dark = IsDark
    val spec = remember(kind, en) {
        when (kind) {
            ClarificationKind.GITHUB -> defaultGithubClarificationSpec(en)
            ClarificationKind.ARCHITECTURE -> projectArchitectureClarificationSpec(en)
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .padding(vertical = 8.dp),
    ) {
        NajeClarificationCard(
            spec = spec,
            disabled = disabled,
            onSubmitPlan = { compiled, _ -> onSubmitPlan(compiled) },
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 4.dp, end = 4.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5))
                .clickable(onClick = onClose)
                .semantics {
                    role = Role.Button
                    contentDescription = if (en) "Close planning card" else "إغلاق بطاقة التخطيط"
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(LuX, null, Modifier.size(14.dp), tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A))
        }
    }
}

@Composable
fun NajeClarificationCard(
    spec: ClarificationFlowSpec,
    onSubmitPlan: (compiledPrompt: String, selections: Map<String, String>) -> Unit,
    disabled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val en = Lang.en
    val dark = IsDark
    val still = LocalStill.current
    val selections = remember(spec) {
        mutableStateMapOf<String, String>().apply {
            spec.questions.forEach { q ->
                put(q.id, q.defaultOptionId ?: q.options.firstOrNull()?.id.orEmpty())
            }
        }
    }
    var submitted by remember(spec) { mutableStateOf(false) }

    val enterAnim = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(spec) {
        if (!still) {
            enterAnim.snapTo(0f)
            enterAnim.animateTo(1f, tween(250, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
        }
    }

    fun handleSubmit() {
        if (disabled || submitted) return
        submitted = true
        val snapshot = selections.toMap()
        val isGitHubSpec = spec.questions.any { it.question.contains("github", ignoreCase = true) }
        if (isGitHubSpec) {
            val q1 = spec.questions.getOrNull(0)?.let { q -> q.options.firstOrNull { it.id == snapshot[q.id] }?.label }.orEmpty()
            val q2 = spec.questions.getOrNull(1)?.let { q -> q.options.firstOrNull { it.id == snapshot[q.id] }?.label }.orEmpty()
            val q3 = spec.questions.getOrNull(2)?.let { q -> q.options.firstOrNull { it.id == snapshot[q.id] }?.label }.orEmpty()
            val compiledGitHubPrompt = if (en) {
                "Prepare an engineering execution plan to integrate GitHub with the current NAJE AI project, after inspecting the existing codebase without rebuilding the app. Capability level: $q1. Users: $q2. Change policy: $q3. Inspect the project structure, backend, and current authentication, define required APIs, permissions, secure storage, and tests, and do not assume unavailable keys or services."
            } else {
                "جهّز خطة تنفيذ هندسية لربط GitHub بمشروع NAJE AI الحالي، بعد فحص الكود الموجود وعدم إعادة بناء التطبيق. مستوى القدرة: $q1. المستخدمون: $q2. سياسة التغييرات: $q3. افحص بنية المشروع والـ Backend والمصادقة الحالية، وحدد واجهات API والصلاحيات والتخزين الآمن والاختبارات المطلوبة، ولا تفترض وجود مفاتيح أو خدمات غير متوفرة."
            }
            onSubmitPlan(compiledGitHubPrompt, snapshot)
            return
        }

        val summaryParts = spec.questions.map { q ->
            val chosenId = snapshot[q.id]
            val chosenOpt = q.options.firstOrNull { it.id == chosenId } ?: q.options.firstOrNull()
            "${q.question.trimEnd('؟', '?')}: ${chosenOpt?.label.orEmpty()}"
        }
        val compiledPrompt = if (en) {
            "Prepare a comprehensive engineering execution plan for the current NAJE AI project, after inspecting the existing codebase without rebuilding the app. ${summaryParts.joinToString(". ")}. Inspect the project structure, backend, and current authentication, define required APIs, permissions, secure storage, and tests, and do not assume unavailable keys or services."
        } else {
            "جهّز خطة تنفيذ هندسية متكاملة لمشروع NAJE AI الحالي، بعد فحص الكود الموجود وعدم إعادة بناء التطبيق. ${summaryParts.joinToString(". ")}. افحص بنية المشروع والـ Backend والمصادقة الحالية، وحدد واجهات API والصلاحيات والتخزين الآمن والاختبارات المطلوبة، ولا تفترض وجود مفاتيح أو خدمات غير متوفرة."
        }
        onSubmitPlan(compiledPrompt, snapshot)
    }

    val titleColor = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val mutedOptionColor = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
    val dividerColor = if (dark) Color.White.copy(alpha = 0.08f) else Color(0xBFE4E4E7)

    Column(
        modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .graphicsLayer {
                alpha = enterAnim.value
                translationY = (1f - enterAnim.value) * 8.dp.toPx()
            },
    ) {
        spec.heading?.takeIf { it.isNotBlank() }?.let { h ->
            Text(
                h,
                Modifier.padding(start = 4.dp, end = 36.dp, bottom = 14.dp),
                color = titleColor,
                fontFamily = FontFamily.Default,
                fontSize = 19.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
            )
        }

        Column(
            Modifier
                .fillMaxWidth()
                .najeGlass(radius = 26.dp, lift = 6.dp)
                .padding(20.dp),
        ) {
            spec.questions.forEachIndexed { qIdx, q ->
                val selectedOptionId = selections[q.id]
                val isLastQuestion = qIdx == spec.questions.lastIndex
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = if (qIdx == 0) 4.dp else 16.dp, bottom = if (isLastQuestion) 12.dp else 20.dp),
                ) {
                    Text(
                        "${q.number}. ${q.question}",
                        Modifier.padding(bottom = 14.dp),
                        color = titleColor,
                        fontFamily = FontFamily.Default,
                        fontSize = 16.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum", textDirection = TextDirection.Content),
                    )
                    Column(
                        Modifier.fillMaxWidth().selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        q.options.forEach { opt ->
                            val isSelected = selectedOptionId == opt.id
                            val dotScale by animateFloatAsState(
                                targetValue = if (isSelected) 1f else 0f,
                                animationSpec = tween(if (still) 0 else 200),
                                label = "radioDot",
                            )
                            val rowEnabled = !disabled && !submitted
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) {
                                            if (dark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.03f)
                                        } else Color.Transparent,
                                    )
                                    .clickable(enabled = rowEnabled) { selections[q.id] = opt.id }
                                    .alpha(if (rowEnabled) 1f else 0.75f)
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                    .semantics {
                                        role = Role.RadioButton
                                        selected = isSelected
                                    },
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    opt.label,
                                    Modifier.weight(1f),
                                    color = if (isSelected) titleColor else mutedOptionColor,
                                    fontFamily = FontFamily.Default,
                                    fontSize = 15.sp,
                                    lineHeight = 24.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                    style = TextStyle(textDirection = TextDirection.Content),
                                )
                                Box(
                                    Modifier
                                        .padding(top = 3.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) {
                                                if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
                                            } else Color.Transparent,
                                        )
                                        .border(
                                            width = 1.5.dp,
                                            color = if (isSelected) {
                                                if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
                                            } else {
                                                if (dark) Color.White.copy(alpha = 0.25f) else Color(0xFFD4D4D8)
                                            },
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (dotScale > 0.01f) {
                                        Box(
                                            Modifier
                                                .size(7.dp)
                                                .graphicsLayer {
                                                    scaleX = dotScale
                                                    scaleY = dotScale
                                                }
                                                .clip(CircleShape)
                                                .background(if (dark) Color(0xFF09090B) else Color.White),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (!isLastQuestion) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(dividerColor))
                }
            }

            // Full-width primary CTA button
            val ctaEnabled = !disabled && !submitted
            Box(
                Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .height(48.dp)
                    .pressScale(.99f)
                    .shadow(
                        elevation = 4.dp,
                        shape = CircleShape,
                        ambientColor = Color(0x1F000000),
                        spotColor = Color(0x1F000000),
                    )
                    .clip(CircleShape)
                    .background(if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B))
                    .alpha(if (submitted) 0.7f else 1f)
                    .clickable(enabled = ctaEnabled) { handleSubmit() }
                    .semantics { role = Role.Button },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (submitted) {
                        if (en) "Plan prepared & sent to Naje ✓" else "تم تجهيز وإرسال الخطة لناجي ✓"
                    } else {
                        spec.ctaLabel ?: (if (en) "Prepare Naje's execution plan" else "جهّز خطة التنفيذ لناجي")
                    },
                    color = if (dark) Color(0xFF09090B) else Color.White,
                    fontFamily = FontFamily.Default,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ───────────────────────── NajeLivingCharactersDuo (NajeLivingCharacters.tsx duo variant) ─────────────────────────

@Composable
fun NajeLivingCharactersDuo(
    size: Dp = 34.dp,
    isActive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val still = LocalStill.current
    var blinking by remember { mutableStateOf(false) }
    var excited by remember { mutableStateOf(false) }

    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        while (true) {
            delay(2800)
            blinking = true
            delay(140)
            blinking = false
        }
    }
    LaunchedEffect(excited) {
        if (excited) {
            delay(750)
            excited = false
        }
    }

    val inf = rememberInfiniteTransition(label = "livingDuo")
    val leftBob by inf.animateFloat(
        initialValue = 0f,
        targetValue = if (isActive && !still) -2.5f else 0f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "leftBob",
    )
    val rightBob by inf.animateFloat(
        initialValue = 0f,
        targetValue = if (isActive && !still) -3.2f else 0f,
        animationSpec = infiniteRepeatable(tween(1050, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "rightBob",
    )
    val cubeFloat by inf.animateFloat(
        initialValue = 0f,
        targetValue = if (isActive && !still) -5f else 0f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Reverse),
        label = "cubeFloat",
    )
    val cubeRot by inf.animateFloat(
        initialValue = -10f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "cubeRot",
    )

    val mainBody = if (dark) Color(0xFFFAF9F5) else Color(0xFF141413)
    val mainEyes = if (dark) Color(0xFF141413) else Color(0xFFFAF9F5)
    val terracotta = Color(0xFFD96548)
    val terracottaDark = Color(0xFFB84F35)
    val shadowCol = if (dark) Color.White.copy(alpha = 0.10f) else Color(0xFF18181B).copy(alpha = 0.08f)
    val cubeSecondary = if (dark) Color(0xFF71717A) else Color(0xFFA1A1AA)

    val jumpOffset = if (excited) -6f else 0f

    Canvas(
        modifier
            .size(width = size * 1.65f, height = size)
            .clickable(remember { MutableInteractionSource() }, null) { excited = true },
    ) {
        val sx = this.size.width / 110f
        val sy = this.size.height / 68f

        withTransform({ scale(sx, sy, Offset.Zero) }) {
            // Ground shadow
            drawOval(shadowCol, Offset(17f, 60f), Size(76f, 6f))

            // Floating satellite thought cubes
            rotate(if (still) 0f else cubeRot, Offset(51.5f, 10.5f + cubeFloat)) {
                drawRoundRect(terracotta, Offset(48f, 7f + cubeFloat), Size(7f, 7f), CornerRadius(2f, 2f))
            }
            drawRoundRect(cubeSecondary, Offset(60f, 14f + cubeFloat * 0.7f), Size(4.5f, 4.5f), CornerRadius(1.2f, 1.2f))
            drawCircle(terracotta.copy(alpha = 0.75f), 2.5f, Offset(41f, 15f + cubeFloat * 0.8f))

            // Left character: architectural robot-blob
            val ly = leftBob + jumpOffset
            drawLine(mainBody, Offset(28f, 14f + ly), Offset(28f, 20f + ly), strokeWidth = 2.2f, cap = StrokeCap.Round)
            drawCircle(terracotta, 2.5f, Offset(28f, 12.5f + ly))
            drawRoundRect(mainBody, Offset(13f, 19f + ly), Size(30f, 36f), CornerRadius(10f, 10f))
            if (blinking) {
                drawRoundRect(mainEyes, Offset(19f, 31f + ly), Size(5f, 1.6f), CornerRadius(0.8f, 0.8f))
                drawRoundRect(mainEyes, Offset(30f, 31f + ly), Size(5f, 1.6f), CornerRadius(0.8f, 0.8f))
            } else {
                drawRoundRect(mainEyes, Offset(19.5f, 28.5f + ly), Size(4.2f, 6f), CornerRadius(2.1f, 2.1f))
                drawRoundRect(mainEyes, Offset(30.5f, 28.5f + ly), Size(4.2f, 6f), CornerRadius(2.1f, 2.1f))
            }
            if (excited) {
                val smile = Path().apply {
                    moveTo(24f, 40f + ly)
                    quadraticTo(28f, 43f + ly, 32f, 40f + ly)
                }
                drawPath(smile, terracotta, style = Stroke(width = 2f, cap = StrokeCap.Round))
            }
            drawRoundRect(mainBody, Offset(19f, 54f + ly), Size(5f, 6f), CornerRadius(2.5f, 2.5f))
            drawRoundRect(mainBody, Offset(31f, 54f + ly), Size(5f, 6f), CornerRadius(2.5f, 2.5f))

            // Right character: warm terracotta companion blob
            val ry = rightBob + jumpOffset * 1.2f
            drawRoundRect(terracotta, Offset(64f, 26f + ry), Size(31f, 29f), CornerRadius(13f, 13f))
            if (blinking) {
                drawRoundRect(Color(0xFFFAF9F5), Offset(71.5f, 37.5f + ry), Size(4.5f, 1.5f), CornerRadius(0.75f, 0.75f))
                drawRoundRect(Color(0xFFFAF9F5), Offset(81.5f, 37.5f + ry), Size(4.5f, 1.5f), CornerRadius(0.75f, 0.75f))
            } else {
                drawCircle(Color(0xFFFAF9F5), 2.5f, Offset(73.8f, 37.5f + ry))
                drawCircle(Color(0xFFFAF9F5), 2.5f, Offset(83.8f, 37.5f + ry))
            }
            drawRoundRect(terracottaDark, Offset(71f, 54f + ry), Size(4.8f, 5.5f), CornerRadius(2.4f, 2.4f))
            drawRoundRect(terracottaDark, Offset(83f, 54f + ry), Size(4.8f, 5.5f), CornerRadius(2.4f, 2.4f))
        }
    }
}

// ───────────────────────── NajeMicroDetailsModal (1:1 NajeMicroDetailsModal.tsx) ─────────────────────────

data class MicroDetailItem(
    val id: Int,
    val category: String,
    val categoryId: String,
    val title: String,
    val spec: String,
)

data class MicroDetailCategory(
    val id: String,
    val titleAr: String,
    val subtitleAr: String,
    val items: List<Pair<String, String>>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NajeMicroDetailsModal(
    isOpen: Boolean,
    onClose: () -> Unit,
    onInsertPlanningCard: ((ClarificationKind) -> Unit)? = null,
) {
    if (!isOpen) return
    val en = Lang.en
    val dark = IsDark
    val still = LocalStill.current

    var selectedCategory by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }

    val filteredItems = remember(selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        NAJE_MICRO_DETAILS_250.filter { item ->
            if (selectedCategory != "all" && item.categoryId != selectedCategory) return@filter false
            if (q.isNotEmpty()) {
                return@filter item.title.lowercase().contains(q) ||
                    item.spec.lowercase().contains(q) ||
                    item.id.toString().contains(q)
            }
            true
        }
    }

    val sheetAnim = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) {
            sheetAnim.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 320f))
        }
    }

    val sheetBg = if (dark) Color(0xF5161618) else Color(0xFAFFFFFF)
    val barBg = if (dark) Color(0xFF1C1C20) else Color(0xFFFAFAFC)
    val wellBg = if (dark) Color.White.copy(alpha = 0.06f) else Color(0xFFF4F4F5)
    val hairline = if (dark) Color.White.copy(alpha = 0.08f) else Color(0xB3E4E4E7)
    val titleColor = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val subColor = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val invBg = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val invFg = if (dark) Color(0xFF18181B) else Color.White
    val totalCount = NAJE_MICRO_DETAILS_250.size

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f * sheetAnim.value))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onClose),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 768.dp)
                    .fillMaxHeight(0.88f)
                    .graphicsLayer {
                        alpha = sheetAnim.value
                        translationY = (1f - sheetAnim.value) * 40.dp.toPx()
                        val sc = 0.98f + 0.02f * sheetAnim.value
                        scaleX = sc
                        scaleY = sc
                    }
                    .shadow(24.dp, shape, ambientColor = Color(0x40000000), spotColor = Color(0x40000000))
                    .clip(shape)
                    .background(sheetBg)
                    .border(1.dp, hairline, shape)
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                // Header
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(barBg)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        NajeLivingCharactersDuo(size = 34.dp, isActive = true)
                        Column(Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    if (en) "Micro-Details Architecture ($totalCount)" else "هندسة التفاصيل الدقيقة ($totalCount نقطة منفذة)",
                                    Modifier.weight(1f, fill = false),
                                    color = titleColor,
                                    fontFamily = FontFamily.Default,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "$totalCount / $totalCount",
                                    Modifier
                                        .clip(CircleShape)
                                        .background(invBg)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    color = invFg,
                                    fontFamily = FontFamily.Default,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }
                            Text(
                                if (en) "Editorial design, live thinking timeline, and interactive planning cards"
                                else "تصميم تحريري أصيل، خط زمني حي للتفكير، وبطاقات تخطيط تفاعلية",
                                Modifier.padding(top = 2.dp),
                                color = subColor,
                                fontFamily = FontFamily.Default,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(wellBg)
                            .clickable(onClick = onClose)
                            .semantics {
                                role = Role.Button
                                contentDescription = if (en) "Close" else "إغلاق"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuX, null, Modifier.size(18.dp), tint = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B))
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(hairline))

                // Interactive Quick Actions Bar
                if (onInsertPlanningCard != null) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(barBg)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(LuSlidersHoriz, null, Modifier.size(14.dp), tint = if (dark) Color(0xFFE4E4E7) else Color(0xFF3F3F46))
                            Text(
                                if (en) "Try interactive cards directly in chat:" else "جرّب البطاقات التفاعلية مباشرة بالمحادثة:",
                                color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                fontFamily = FontFamily.Default,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                Modifier
                                    .pressScale(.96f)
                                    .clip(CircleShape)
                                    .background(invBg)
                                    .clickable {
                                        onInsertPlanningCard(ClarificationKind.GITHUB)
                                        onClose()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    if (en) "Naje GitHub planning card" else "بطاقة تخطيط GitHub لناجي",
                                    color = invFg,
                                    fontFamily = FontFamily.Default,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Box(
                                Modifier
                                    .pressScale(.96f)
                                    .clip(CircleShape)
                                    .background(wellBg)
                                    .border(1.dp, hairline, CircleShape)
                                    .clickable {
                                        onInsertPlanningCard(ClarificationKind.ARCHITECTURE)
                                        onClose()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    if (en) "Engineering execution card" else "بطاقة تحديد التنفيذ الهندسي",
                                    color = titleColor,
                                    fontFamily = FontFamily.Default,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(hairline))
                }

                // Search & Category Filter
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(wellBg)
                            .border(1.dp, hairline, RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Search, null, Modifier.size(16.dp), tint = Color(0xFFA1A1AA))
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    if (en) "Search $totalCount micro-details (thinking, GitHub, typography...)"
                                    else "ابحث في $totalCount تفصيلة ومهمة منفذة (مثل: التفكير، GitHub، الخطوط، الحاسوب...)",
                                    color = subColor,
                                    fontFamily = FontFamily.Default,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = titleColor,
                                    fontFamily = FontFamily.Default,
                                    fontSize = 13.sp,
                                ),
                                cursorBrush = SolidColor(titleColor),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .clickable { searchQuery = "" }
                                    .padding(2.dp),
                            ) {
                                Icon(LuX, null, Modifier.size(14.dp), tint = subColor)
                            }
                        }
                    }

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val allSelected = selectedCategory == "all"
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(if (allSelected) invBg else wellBg)
                                .clickable { selectedCategory = "all" }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                if (en) "All ($totalCount)" else "الكل ($totalCount)",
                                color = if (allSelected) invFg else subColor,
                                fontFamily = FontFamily.Default,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                        NAJE_MICRO_DETAIL_CATEGORIES.forEachIndexed { idx, cat ->
                            val isSel = selectedCategory == cat.id
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .background(if (isSel) invBg else wellBg)
                                    .clickable { selectedCategory = cat.id }
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    if (en) "Section ${idx + 1} (${cat.items.size})" else "القسم ${idx + 1} (${cat.items.size})",
                                    color = if (isSel) invFg else subColor,
                                    fontFamily = FontFamily.Default,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(hairline))

                // List of Executed Micro-Details
                if (filteredItems.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            if (en) "No matching details found" else "ما في نتائج مطابقة لبحثك",
                            color = subColor,
                            fontFamily = FontFamily.Default,
                            fontSize = 13.sp,
                        )
                    }
                } else {
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        itemsIndexed(filteredItems, key = { _, it -> it.id }) { idx, item ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    Modifier
                                        .padding(top = 2.dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(wellBg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        item.id.toString(),
                                        color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                    )
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.title,
                                        color = titleColor,
                                        fontFamily = FontFamily.Default,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        item.spec,
                                        Modifier.padding(top = 2.dp),
                                        color = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                                        fontFamily = FontFamily.Default,
                                        fontSize = 12.5.sp,
                                        lineHeight = 19.sp,
                                    )
                                }
                                Box(
                                    Modifier
                                        .padding(top = 4.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(invBg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(LuCheck, null, Modifier.size(12.dp), tint = invFg)
                                }
                            }
                            if (idx < filteredItems.lastIndex) {
                                Box(Modifier.fillMaxWidth().height(1.dp).background(hairline))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── Micro-Details Catalog (najeMicroDetails250.ts, Naje-branded) ─────────────────────────

val NAJE_MICRO_DETAIL_CATEGORIES: List<MicroDetailCategory> = listOf(
    MicroDetailCategory(
        id = "typography_bidi",
        titleAr = "1. الإيقاع التيبوغرافي ودمج العربية والإنجليزية (Bidi & Typography)",
        subtitleAr = "25 تفصيلة دقيقة لضبط قراءة النصوص العربية والمختلطة",
        items = listOf(
            "ارتفاع السطر العربي المريح في الرسائل الطويلة" to "ارتفاع سطر مريح للنصوص العربية لمنع تداخل التشكيل والحروف الهابطة",
            "عزل اتجاه الجمل المختلطة تلقائياً" to "تطبيق اتجاه نص تلقائي على فقرات الدردشة وعناوين الأسئلة",
            "ضبط المسافة بين الحروف العربية" to "منع التباعد المصطنع بين الحروف العربية للحفاظ على اتصالها الطبيعي",
            "محاذاة الأرقام المجدولة Tabular Numerals" to "محاذاة رقمية ثابتة لترقيم الأسئلة والعدادات والتكلفة",
            "توازن العناوين التحريرية" to "توازن بصري للعناوين الرئيسية والفرعية مثل «خليني أحدد لك التنفيذ المناسب»",
            "منع الكلمات اليتيمة في الفقرات" to "توزيع متزن لفقرات ملخص التفكير والردود الذكية",
            "دمج المصطلحات البرمجية الإنجليزية داخل السطر العربي" to "حفظ اتجاه LTR للكلمات مثل GitHub و Pull Requests و Commits داخل الجملة العربية",
            "تدرج أوزان الخط بين السؤال والخيارات" to "وزن عريض للسؤال المرقّم ووزن عادي/متوسط للخيارات لتوضيح التسلسل البصري",
            "إبراز حالة التفكير بلون التراكوتا" to "تمييز هادئ بلون #D96548 لنهاية الخط الزمني أثناء التفكير",
            "وضوح الكود المضمّن Inline Code" to "خلفية خافتة جداً بخط أحادي المسافة بدون حدود صاخبة",
            "تحسين عرض علامات الاقتباس العربية" to "هامش داخلي متدرج مع خط جانبي 2px بلون الحبر الدافئ",
            "تباعد الفقرات المتتالية في الردود" to "مسافة ثابتة بين الفقرات لفصل الأفكار بصرياً دون حشو",
            "تحجيم العناوين داخل ماركداون الدردشة" to "تحجيم متدرج لـ H1/H2/H3 لمنع تضخم العناوين داخل الفقاعات",
            "نعومة عرض الخطوط على الشاشات عالية الكثافة" to "تنعيم خطوط واضح وقابلية قراءة عالية على كل الكثافات",
            "ضبط عرض السطر المثالي للقراءة" to "عرض سطر مريح لفقرات المساعد لمنع إجهاد العين في الشاشات العريضة",
            "تنسيق أسماء الملفات البرمجية في الخط الزمني" to "خط أحادي المسافة بحجم 14sp ولون محايد هادئ لأسماء الملفات",
            "منع كسر الكلمات البرمجية الطويلة والروابط" to "التفاف ذكي للروابط الطويلة ومسارات الملفات بدون قص",
            "تباين النص الثانوي في الوضعين الفاتح والداكن" to "استخدام #52525B في الفاتح و #A1A1AA في الداكن لتحقيق معيار WCAG AA+",
            "وضوح نص التلميح في حقل الإدخال" to "لون هادئ قابل للقراءة مع إخفائه تلقائياً عند الكتابة أو التفكير الحي",
            "إيقاع القوائم النقطية والمرقمة" to "مسافة 6dp بين عناصر القائمة مع محاذاة النقطة مع السطر الأول بدقة",
            "استخدام خط النظام الافتراضي بسلاسة" to "تدرج أوزان 400 و 500 و 600 و 700 بدون قفزات في العرض",
            "ضبط المسافة البادئة للفقرات متعدّدة الأسطر" to "الحفاظ على استقامة الهامش الأيمن في RTL لجميع الأسطر الملتفة",
            "حجم خط متجاوب للهواتف" to "حجم 15sp-16sp للقراءة المريحة على شاشات الهواتف",
            "إبراز الكلمات المفتاحية باعتدال" to "لون حبر داكن #141413 للنص العريض بدلاً من الألوان الفاقعة",
            "تنسيق الجداول داخل الردود" to "حدود شعرية 1dp مع تمرير أفقي سلس ومحاذاة تلقائية للأعمدة",
        ),
    ),
    MicroDetailCategory(
        id = "surface_hairlines",
        titleAr = "2. هندسة الأسطح والحدود الشعرية (Surface & Hairline Architecture)",
        subtitleAr = "25 تفصيلة للألوان الدافئة والأسطح النظيفة بدون بهرجة",
        items = listOf(
            "لوحة الحبر والورق الدافئ Warm Alabaster & Ink" to "اعتماد أسطح تحريرية نظيفة و #141413 للحبر الأساسي",
            "الفواصل الشعرية الدقيقة 1dp Hairline Dividers" to "فصل الأسئلة داخل البطاقات بحدود شعرية هادئة",
            "انحناء الزوايا المعماري لبطاقات الأسئلة" to "زاوية 26dp للبطاقة الخارجية مع حشوة داخلية متوازنة 20dp",
            "انحناء الشيت السفلي للملخص" to "زاوية علوية 28dp مع مقبض سحب علوي بعرض 40dp وارتفاع 4dp",
            "ظلال خفيفة جداً خالية من التوهج النيوني" to "ظلال ناعمة هادئة بدلاً من الظلال الثقيلة",
            "تدرج طبقات الوضع الداكن Obsidian Hierarchy" to "تدرج نظيف بين الخلفية العامة والبطاقات والشيت السفلي",
            "إلغاء أي تدرجات لونية مبتذلة" to "حظر التدرجات الصاخبة والاعتماد على الحبر والتراكوتا الدافئ #D96548",
            "شفافية متزنة لشريط الرأس العلوي" to "خلفية شفافة مع حد سفلي شعري لا يحجب محتوى المحادثة",
            "تصميم فقاعة رسالة المستخدم الهادئة" to "خلفية رمادية فاتحة هادئة بدون كتل لونية ثقيلة",
            "إزالة الإطارات المزدوجة حول حقل الإدخال" to "حاوية إدخال موحدة بحد شعري واحد نظيف يتفاعل بهدوء عند التركيز",
            "تمييز حالة التركيز Focus Ring" to "حلقة تركيز دقيقة بلون الحبر بدون توهج أزرق افتراضي",
            "تناسق الحواشي الداخلية للبطاقات" to "توحيد المسافات الرأسية بين العنوان والخيارات وزر التنفيذ السفلي",
            "خلفية معتمة خفيفة عند فتح النوافذ" to "خلفية black/45 لعزل المحتوى الخلفي بنعومة",
            "تصميم زر الإغلاق الدائري في الشيت" to "دائرة 36x36dp بخلفية هادئة وأيقونة X متمركزة بدقة",
            "معالجة الصور المرفقة بحواف ناعمة" to "زوايا دائرية مع إطار داخلي 1dp لمنع اندماج الصور البيضاء مع الخلفية",
            "تمرير نظيف وخالٍ من الزحام" to "مساحة تمرير هادئة بدون أشرطة ثقيلة",
            "توازن المساحة البيضاء في شاشة البداية" to "تركيز بصري في منتصف الشاشة مع هوامش تنفس مريحة",
            "عدم تكديس الشارات فوق بعضها" to "صف واحد نظيف للأدوات النشطة مع إخفاء أي شارات تقنية غير ضرورية",
            "ثبات لون خلفية الصفحة أثناء السحب" to "تطابق الخلفية مع سمة التطبيق لمنع أي وميض في الوضع الداكن",
            "نعومة انتقال الألوان بين الوضع الفاتح والداكن" to "انتقال سلس للألوان في العناصر التفاعلية والأسطح",
            "فصل بصري نظيف لبطاقات المصادر" to "بطاقات مصغرة بحدود شعرية وأيقونة رابط خارجي هادئة",
            "تصميم موحّد لأزرار الإجراءات السريعة تحت الرسالة" to "صف أيقونات نظيف (نسخ، إعجاب، مشاركة، صوت) بدون خلفيات مزدحمة",
            "حماية الحواف السفلية على الهواتف الحديثة" to "مراعاة navigationBarsPadding و imePadding في الشيت السفلي وحقل الإدخال",
            "تباين حدود الدوائر غير المحددة في بطاقة الأسئلة" to "حدود 1.5dp متوازنة لوضوح تام في الفاتح والداكن",
            "نقاء بصري خالٍ من الضوضاء الزخرفية" to "حذف جميع الأيقونات العشوائية والزخارف غير الوظيفية",
        ),
    ),
    MicroDetailCategory(
        id = "thinking_summary",
        titleAr = "3. شريط التفكير الحي وملخص الخطوات (Inline Thinking & Summary Sheet)",
        subtitleAr = "25 تفصيلة مستوحاة من تجربة Summary الاحترافية والخط الزمني",
        items = listOf(
            "سطر التفكير المدمج Inline Ticker" to "عرض أحدث خطوة تفكير في سطر واحد نظيف مع سهم قابل للنقر",
            "تأثير اللمعان الهادئ للنص أثناء التفكير" to "تحريك تدرج الحبر بسلاسة على نص الخطوة الجارية فقط",
            "النقاط الثلاث المتحركة بلون التراكوتا الدافئ" to "تحريك النقاط (., .., ...) بلون #D96548 على طرف سطر التفكير",
            "فتح نافذة الملخص السفلية بنقرة واحدة" to "انزلاق ناعم من الأسفل يعرض كامل السجل الزمني للتفكير",
            "عنوان الملخص المتمركز في رأس النافذة" to "توسيط دقيق لعنوان الملخص مع زر إغلاق X وشخصية ناجي الحية",
            "العمود الزمني المتوافق مع العربية" to "مسار رأسي على يمين النص في RTL يربط خطوات التفكير المتسلسلة",
            "عُقد الخطوات المكتملة بلون الحجر الهادئ" to "دوائر 10x10dp تتصل بخط رأسي بعرض 1dp",
            "عقدة إنشاء الملفات Creating File Node" to "أيقونة ملف مع علامة زائد وسطر اسم الملف بخط أحادي",
            "عقدة التفكير السفلية النشطة" to "نقطة نابضة بلون #D96548 توضح التقدم الحي",
            "تحويل المخرجات التقنية إلى خطوات مفهومة" to "فصل خطوات المتصفح والحاسوب في الملخص وإبقاء رد الدردشة طبيعياً وذكياً",
            "تنقية نصوص التفكير من رموز الماركداون الخام" to "إزالة ### والرموز الميكانيكية لعرض فقرات تفكير سلسة",
            "إغلاق نافذة الملخص عبر الخلفية أو زر الرجوع" to "دعم كامل لإغلاق الشيت بالنقر خارج النافذة أو زر الرجوع",
            "حفظ موضع القراءة داخل نافذة الملخص" to "تمرير عمودي مستقل مع بقاء الرأس ثابتاً",
            "عرض عدد الخطوات المكتملة بعد انتهاء التفكير" to "تحديث الحالة عند الاكتمال مع عداد الخطوات",
            "دمج خطوات المهارات الحية مع التفكير" to "إدراج خطوات المهارات تلقائياً كعقد زمنية في بداية الملخص",
            "اكتشاف اسم ملف الواجهة تلقائياً في وضع UI" to "استخراج عنوان الصفحة وعرض ملف الواجهة في الخط الزمني",
            "تحديث فوري للسطر المدمج مع كل خطوة جديدة" to "عرض آخر جملة تفكير حية بدون القفز أو إرباك تخطيط الصفحة",
            "حجم نقر مريح لسطر التفكير على الجوال" to "ارتفاع تفاعلي مريح يسمح بالفتح السريع بالإبهام",
            "منع تسرب أسماء البنية التحتية في التفكير" to "استبدال أي إشارة داخلية باسم «حاسوب ناجي الذكي» تلقائياً",
            "تزامن حالة التفكير مع مؤشر الكتابة" to "انتقال سلس من مرحلة التفكير إلى تدفق النص النهائي",
            "دعم اتجاه النص التلقائي لكل عقدة زمنية" to "عرض الفقرات العربية من اليمين وأسطر الأكواد من اليسار",
            "تأثير ارتداد فيزيائي ناعم عند فتح الشيت" to "حركة Spring ناعمة لإحساس طبيعي غير آلي",
            "إتاحة مراجعة التفكير للرسائل السابقة في السجل" to "بقاء سطر الملخص قابلاً للفتح في أي وقت بعد انتهاء الرسالة",
            "تمييز بصري هادئ بين التفكير الجاري والمكتمل" to "توقف النبض واللمعان فور اكتمال الرد مع بقاء نقطة التراكوتا الهادئة",
            "عرض الشيت في طبقة مستقلة فوق المحادثة" to "منع أي قص أو تداخل مع حاويات التمرير داخل الدردشة",
        ),
    ),
    MicroDetailCategory(
        id = "clarification_cards",
        titleAr = "4. بطاقات تحديد التنفيذ والخيارات التفاعلية (Interactive Clarification Cards)",
        subtitleAr = "25 تفصيلة لبطاقات الأسئلة المتعددة وأزرار الاختيار الدائرية",
        items = listOf(
            "عنوان التمهيد الذكي أعلى البطاقة" to "عرض «خليني أحدد لك التنفيذ المناسب» بخط عريض واضح ومباشر",
            "ترقيم الأسئلة التسلسلي الواضح" to "1. ، 2. ، 3. مع محاذاة دقيقة للنص العربي والإنجليزي",
            "تصميم زر الاختيار الدائري المخصص 22dp" to "دائرة 22x22dp بحدود 1.5dp في الحالة العادية وامتلاء كامل عند الاختيار",
            "النقطة المركزية داخل الدائرة المختارة" to "نقطة داخلية 7x7dp في المنتصف تماماً مع حركة scale ناعمة",
            "تموضع الدائرة على اليسار والنص على اليمين في RTL" to "توزيع يضع نص الخيار في البداية والدائرة في النهاية",
            "قابلية النقر على كامل صف الخيار" to "جعل الصف بالكامل زراً تفاعلياً بارتفاع لا يقل عن 48dp لسهولة اللمس",
            "الفواصل الأفقية بين كل سؤال وآخر" to "خط فاصل 1dp هادئ يفصل السؤال الأول عن الثاني والثالث",
            "زر الإجراء السفلي الكبسولي الكامل العرض" to "زر ممتلئ دائري الحواف بارتفاع 48dp وعنوان «جهّز خطة التنفيذ لناجي»",
            "تجميع الاختيارات وإرسالها كخطة موحدة" to "تحويل إجابات الأسئلة الثلاثة إلى طلب هندسي منظم يُرسل بضغطة واحدة",
            "حالة التأكيد بعد إرسال الخطة" to "تحديث نص الزر إلى «تم تجهيز وإرسال الخطة لناجي ✓» ومنع التكرار",
            "التعرف التلقائي على أسئلة التوضيح في ردود ناجي" to "تحويل الأسئلة المرقمة ذات الخيارات تلقائياً إلى بطاقة تفاعلية",
            "دعم نموذج ربط GitHub والوكيل البرمجي الجاهز" to "توفير بطاقة تخصيص مهام GitHub والـ Pull Requests والصلاحيات فوراً",
            "تأثير لمس راقٍ على صفوف الخيارات" to "تغيير خلفية خفيف جداً عند الاختيار مع استجابة لمس فورية",
            "وضوح النص المختار مقابل غير المختار" to "زيادة طفيفة في سمك خط الخيار المحدد لتمييزه بصرياً",
            "دعم الوصول القياسي Accessibility" to "تضمين دلالات RadioButton و selected لكل خيار",
            "توافق كامل مع الوضع الداكن" to "تحول الزر السفلي والدائرة المختارة إلى اللون الفاتح في الوضع الداكن",
            "الاختيار الافتراضي الذكي لأفضل خيار" to "تحديد الخيار الأنسب مسبقاً لتوفير وقت المستخدم مع حرية التغيير",
            "التفاف النص الطويل في الخيارات بأناقة" to "بقاء الدائرة ثابتة في الأعلى مع التفاف النص العربي بانسيابية",
            "زر فتح مخطط التنفيذ السريع من قائمة الإضافات" to "إتاحة استدعاء بطاقة تخطيط التنفيذ في أي وقت من المحادثة",
            "عدم حجب المحادثة أثناء التفاعل مع البطاقة" to "اندماج البطاقة طبيعياً داخل سياق الرسائل بدون حجب الشاشة",
            "حركة ظهور هادئة للبطاقة" to "انزلاق رأسي 8dp مع تلاشي سريع خلال 250ms",
            "تنسيق المسافات بين الخيارات المتتالية" to "فجوة 6dp مدروسة بين خيارات السؤال الواحد",
            "حماية من النقر المزدوج أثناء التحميل" to "تعطيل تفاعلي تلقائي للبطاقة أثناء انتظار رد الخادم",
            "قوالب تخطيط متعددة للمشاريع البرمجية والأنظمة" to "دعم تخطيط GitHub وتخطيط معمارية الأنظمة الذكية",
            "ربط مباشر مع محرك الدردشة والوكيل" to "تنفيذ الخطة المختارة مباشرة في جلسة المحادثة الحالية",
        ),
    ),
    MicroDetailCategory(
        id = "living_characters",
        titleAr = "5. الشخصيات الحية والرسوم التفاعلية (Playful Living Characters)",
        subtitleAr = "25 تفصيلة لإعطاء حياة وحركة مرحة لأشكال ناجي الهندسية",
        items = listOf(
            "رمش العيون الطبيعي" to "رمش تلقائي بمدة إغلاق 140ms تحاكي الحركة الحية",
            "تتبع النظرات الفضولي أثناء التفكير" to "حركة لطيفة للعيون أثناء معالجة الطلب",
            "فيزياء التمدد والانضغاط الناعمة" to "تنفس مرن للجسم يمنح الشكل روحاً مرحة",
            "الثنائي التفاعلي (الروبوت المعماري + رفيق التراكوتا)" to "تجسيد شخصيتين متجاورتين تتفاعلان معاً بتناغم لوني وبصري",
            "المكعبات الفكرية الطافية حول الرأس" to "مكعبات صغيرة تدور وتطفو بفيزياء مدارية متدرجة",
            "تفاعل القفز المرح عند النقر أو اللمس" to "قفزة سريعة وابتسامة دافئة عند نقر المستخدم على الشخصية",
            "حركة الأقدام الصغيرة المتناوبة" to "إيقاع لطيف متناغم مع حركة الجسم",
            "هوائي الإشارة النابض" to "نقطة تراكوتا في قمة الهوائي تعكس النشاط والاتصال",
            "الظل الأرضي الديناميكي تحت الشخصيات" to "ظل بيضاوي خفيف يعزز الإحساس بالعمق والجاذبية",
            "نسخة مصغرة مدمجة للشريط والخط الزمني" to "اندماج سلس في المساحات الضيقة",
            "نسخة العرض الثنائية في رأس النافذة" to "إضافة لمسة حياة دافئة في أعلى نافذة التفاصيل",
            "تغير تعابير الوجه عند الحماس" to "ظهور قوس ابتسامة دافئ عند النقر التفاعلي",
            "رسوم متجهية نقية 100%" to "دقة فائقة على جميع الشاشات بدون أي صور نقطية أو تشوه",
            "تكيف الألوان التلقائي مع الوضع الداكن" to "تحول جسم الشخصية الأساسية من الأسود الفحمي إلى الأبيض الدافئ في الوضع الداكن",
            "استهلاك معالج منخفض جداً" to "تحريك خفيف ومستقر بدون إعادة رسم مكلفة",
            "احترام وضع الثبات وتقليل الحركة" to "تهدئة الحركات تلقائياً عند تفعيل تقليل الحركة أو المعاينة الثابتة",
            "انتقال ناعم لحركة العناصر" to "منحنيات حركة طبيعية غير حادة",
            "تناغم حركي بفرق توقيت بين الشخصيتين" to "توقيت متباين بين الشخصية الأولى والثانية لمنع الآلية الجامدة",
            "أطراف دائرية هندسية متناسقة مع هوية ناجي" to "زوايا ناعمة تجمع بين الدقة الهندسية والود البصري",
            "عزل نقرات الشخصية عن الأزرار المجاورة" to "تفاعل مستقل عند مداعبة الشخصية",
            "ثبات الأبعاد لمنع اهتزاز التخطيط" to "حجز مساحة ثابتة للشخصية أثناء القفز أو التمدد",
            "حضور بصري متناغم مع هوية ناجي" to "إضفاء روح ذكية وودودة للتطبيق",
            "تفاعل فوري باللمس على الجوال" to "استجابة لحظية للمس بدون تأخير",
            "انسجام تام مع هوية ناجي البصرية" to "تطوير مباشر للهوية البصرية الأصلية للتطبيق",
            "خلو تام من القوالب الكرتونية المبتذلة" to "تصميم تجريدي راقٍ خاص بمنصة ناجي فقط",
        ),
    ),
    MicroDetailCategory(
        id = "composer_ergonomics",
        titleAr = "6. هندسة حقل الإدخال وتجربة اللمس والصوت (Composer & Touch Ergonomics)",
        subtitleAr = "25 تفصيلة لحقل الكتابة، المايكروفون، والإرسال السريع",
        items = listOf(
            "تموضع زر المايكروفون بجانب زر الإرسال مباشرة" to "وضع زر الإملاء الصوتي بجوار زر الإرسال على اليسار لسهولة الوصول بالإبهام",
            "حماية كاملة لحالة التعرف الصوتي" to "تتبع الحالة ومنع الاستدعاءات المكررة أثناء الاستماع",
            "معالجة ذكية لرفض صلاحية المايكروفون" to "إيقاف هادئ مع تنبيه ودي واضح عند نقص الصلاحية",
            "تمدد تلقائي ناعم لحقل النص" to "تمدد تدريجي لحقل الكتابة حسب طول النص بسلاسة",
            "أهداف لمس مريحة على الجوال" to "ضمان سهولة النقر على أزرار الإرفاق والموديل والإرسال",
            "قائمة إرفاق موحدة ونظيفة (+)" to "زر زائد واحد يفتح خيارات رفع الصور والكاميرا والملفات بتصميم أنيق",
            "إرسال سريع وموثوق" to "زر إرسال واضح ودائم الجاهزية مع دعم المسودات",
            "استمرار التواصل أثناء العمل بالخلفية" to "إمكانية توجيه ناجي أو إرسال رسائل إضافية أثناء العمل",
            "معاينة مصغرة للملفات والصور المرفقة قبل الإرسال" to "عرض بطاقات مصغرة للمرفقات مع زر حذف سريع لكل مرفق",
            "حفظ المسودة تلقائياً أثناء التنقل" to "استرجاع النص المكتوب تلقائياً لعدم ضياع أفكار المستخدم",
            "وضوح حالة العمل الحي" to "إظهار حالة النشاط بوضوح في الشريط العلوي بدون تشويش المحادثة",
            "تبديل سلس بين أوضاع الدردشة" to "شريط أوضاع نظيف فوق حقل الإدخال في الشاشة الفارغة",
            "تمرير أفقي نظيف للأدوات" to "انسيابية كاملة على الشاشات الصغيرة",
            "إملاء صوتي بالعربية والإنجليزية" to "ضغطة قصيرة للإملاء وضغطة طويلة لتبديل اللغة",
            "دمج النص المُملى صوتياً مع النص المكتوب مسبقاً" to "إضافة الكلمات المنطوقة بسلاسة دون مسح النص السابق",
            "منع إرسال الرسائل الفارغة أو المكررة بالخطأ" to "تحقق ذكي قبل الإرسال مع طابور غير متصل للشبكة",
            "استقبال ملفات متعددة دفعة واحدة" to "دعم إرفاق صور ومستندات مع مؤشر تحميل فوري",
            "إعادة التركيز التلقائي على حقل النص بعد التعديل" to "فتح لوحة المفاتيح مباشرة عند تعديل رسالة أو الرد عليها",
            "منطقة شفافة حول حقل الإدخال" to "انسياب الرسائل خلف المساحة الشفافة حول الصندوق",
            "زر تفعيل البحث الحي على الويب" to "تبديل فوري لحالة البحث مع إشارة واضحة عند التفعيل",
            "دعم تفكير أعمق من قائمة الإرفاق" to "تفعيل التفكير العميق بضغطة واحدة للأسئلة المعقدة",
            "زر فتح بطاقة تخطيط التنفيذ التفاعلية" to "وصول مباشر لبطاقات التخطيط من قائمة الإرفاق",
            "تنظيف الحقل وإعادة ضبط ارتفاعه فور الإرسال" to "إعادة الحقل للوضع الافتراضي مباشرة بعد الإرسال",
            "دعم لصق الصور مباشرة من الحافظة" to "التقاط الصور المنسوخة وإضافتها للمرفقات تلقائياً",
            "ثبات حقل الإدخال فوق لوحة المفاتيح" to "استجابة دقيقة لتغيّر ارتفاع لوحة مفاتيح الجوال",
        ),
    ),
    MicroDetailCategory(
        id = "computer_use_privacy",
        titleAr = "7. حاسوب ناجي الذكي وسرية البنية التحتية (Smart Computer & Infrastructure Privacy)",
        subtitleAr = "25 تفصيلة لتشغيل الحاسوب، لقطات الشاشة، وإخفاء تفاصيل البنية التحتية",
        items = listOf(
            "هوية موحدة لحاسوب ناجي الذكي" to "عرض جميع الشارات والتلميحات باسم «حاسوب ناجي الذكي» فقط",
            "إخفاء أسماء النماذج والمعرفات الداخلية تماماً" to "عدم عرض أي معرفات أو أسماء نماذج داخلية للمستخدم نهائياً",
            "ردود ذكية وطبيعية في المحادثة الرئيسية" to "صياغة رد تحليلي ذكي يشرح محتوى الموقع بدلاً من سرد الأوامر الآلية",
            "نقل جميع التفاصيل التقنية والخطوات إلى قسم التفكير" to "وضع خطوات التصفح والتصوير داخل ملخص التفكير فقط",
            "التقاط وإرسال لقطة الشاشة الحية مباشرة في الدردشة" to "عرض لقطة الشاشة الملتقطة بجودة عالية مع إمكانية التكبير",
            "تخزين لقطات الشاشة وتقديمها عبر رابط سريع" to "ضمان ظهور لقطة الشاشة فوراً وبدون انقطاع",
            "دعم فتح المواقع تلقائياً عند وجود رابط في الطلب" to "اكتشاف الروابط وطلبات التصفح تلقائياً وتشغيل حاسوب ناجي الذكي",
            "بطاقة جلسة حاسوب ناجي التفاعلية النظيفة" to "عرض عنوان الموقع والرابط وعدد الخطوات بتصميم أنيق خالٍ من التعقيد",
            "إغلاق نوافذ ملفات تعريف الارتباط تلقائياً قبل التصوير" to "تصوير الصفحة نظيفة وواضحة للمستخدم",
            "استخلاص محتوى الصفحة وتحليله بذكاء" to "قراءة نصوص الموقع وتقديم ملخص استشاري مفيد للمستخدم",
            "حماية الجلسة من حقن الأوامر Prompt Injection" to "فحص أمني تلقائي يحمي جلسة المستخدم وبياناته",
            "دعم بيئة عمل معزولة للملفات والأوامر" to "تنفيذ المهام داخل جلسة آمنة ومستقلة",
            "إعادة المحاولة الذكية عند انشغال المتصفح" to "التبديل السلس وإكمال المهمة بدون توقف",
            "عرض شريط عنوان المتصفح بشكل أنيق في معاينة اللقطة" to "إطار نافذة بسيط يوضح الرابط الذي تمت زيارته",
            "إمكانية تحميل لقطة الشاشة بضغطة واحدة" to "زر تنزيل مباشر للصورة الملتقطة من المتصفح",
            "تكبير لقطة الشاشة في عارض الصور الكامل" to "فتح اللقطة بدقة كاملة عند النقر عليها",
            "تحديث النشاط الحي أثناء عمل الحاسوب" to "عرض حالة التنقل والتصفح بوضوح أثناء التنفيذ",
            "حفظ لقطة الشاشة في السجل مع الرسالة" to "بقاء لقطة الشاشة محفوظة عند إعادة تحميل المحادثة",
            "تنظيف تلقائي لأي نص تقني متسرب في السجل" to "فلتر عرض ينقي الرسائل من أي مصطلحات بنية تحتية داخلية",
            "دعم التمرير داخل الصفحات الطويلة قبل التصوير" to "استكشاف المحتوى الديناميكي في المواقع الطويلة",
            "دعم البحث المباشر على الويب عبر الحاسوب" to "الانتقال لمحرك البحث واستخراج النتائج الحية بالصورة والنص",
            "توقيت استجابة سريع ومستقر للمتصفح السحابي" to "ضغط متوازن للصور لسرعة النقل والعرض",
            "فصل جلسة كل مستخدم في مسار مستقل" to "بيئة معزولة ومحمية لكل حساب مستخدم",
            "تكامل سلس بين الدردشة النصية ووكيل ناجي" to "عمل الحاسوب الذكي بتناغم عبر مساحات العمل",
            "صياغة عربية طبيعية ولبقة عند تقديم لقطات الشاشة" to "أسلوب خبير يشرح ما يظهر في الصورة بوضوح وعمق",
        ),
    ),
    MicroDetailCategory(
        id = "code_artifacts",
        titleAr = "8. عرض الأكواد والملفات والمخرجات (Code & File Artifacts)",
        subtitleAr = "25 تفصيلة لصناديق الكود، المعاينات، والمستندات",
        items = listOf(
            "رأس صندوق الكود النظيف" to "عرض لغة البرمجة وزر النسخ مع علامة الصح عند النسخ",
            "إجبار اتجاه LTR لصناديق الكود البرمجي" to "بقاء الكود مرتباً من اليسار لليمين دائماً حتى داخل المحادثة العربية",
            "تلوين برمجي مريح للعين" to "تباين ألوان مدروس يسهل قراءة الدوال والمتغيرات بدون إبهار",
            "تمرير أفقي مستقل للأسطر البرمجية الطويلة" to "منع تمدد فقاعة الرسالة خارج عرض الشاشة على الجوال",
            "بطاقات الملفات القابلة للتنزيل (PDF, Word, PPTX)" to "تصميم بطاقة ملف واضحة مع نوع الملف وزر تحميل مباشر",
            "معاينة حية للواجهات المصممة في وضع UI" to "معاينة تفاعلية فورية مع إمكانية استعراض الكود",
            "عداد واضح للنسخ والتعديلات" to "سجل إصدارات منظم مع إمكانية الاستعادة",
            "تحديد نقطة تعديل دقيقة على الصور" to "نقر مباشر على الصورة لتحديد موضع التعديل أو استخدام الفرشاة",
            "دعم العروض التقديمية التفاعلية" to "إنشاء واستعراض الشرائح وتصديرها بصيغة PDF أو PPTX",
            "تنسيق الجداول والبيانات المهيكلة" to "رؤوس جداول مميزة بخلفية خفيفة وحدود دقيقة",
            "روابط خارجية آمنة مع أيقونة واضحة" to "فتح الروابط بأمان بعد التحقق من صحتها",
            "نسخ نص الرسالة بالكامل بضغطة واحدة" to "نسخ نظيف مع تأكيد بصري لمدة ثانيتين",
            "عرض مصادر البحث الموثقة في بطاقات أنيقة" to "قائمة قابلة للطي تعرض عناوين المواقع وروابطها الأصلية",
            "تصدير المحادثة الكاملة إلى ملف PDF منسق" to "حفظ سجل الحوار بتنسيق عربي قابل للطباعة والمشاركة",
            "حفظ الرسائل المميزة في المفضلة" to "الوصول السريع للردود والأكواد المهمة من قائمة المفضلة",
            "تعديل الرسالة السابقة وإعادة التوليد" to "تعديل نص الطلب السابق مع زر تراجع عن التعديل",
            "قراءة صوتية للردود بجودة طبيعية" to "تحويل النص إلى كلام محلي مع اكتشاف تلقائي للعربية والإنجليزية",
            "مشاركة الردود عبر نظام المشاركة الأصلي للجهاز" to "مشاركة فورية للنصوص والملفات مع أي تطبيق",
            "تخزين محلي ذكي للمحادثات" to "عرض النسخة المحفوظة على الجهاز حتى بدون إنترنت",
            "حماية ضد تكرار رسائل المساعد أثناء التدفق" to "مزامنة نظيفة تمنع ظهور أي فقاعة مكررة",
            "عرض الرسوم البيانية والمخططات بدقة كاملة" to "تحجيم تلقائي للرسوم المتجهية داخل الرسائل",
            "فصل النص الترحيبي عن كود HTML في وضع الواجهات" to "عرض الشرح في الدردشة والمعاينة في البطاقة المخصصة",
            "دعم قوالب البدء السريع" to "أمثلة عملية جاهزة للتجربة السريعة في كل وضع",
            "تفريع محادثة جديدة من أي رسالة" to "بدء مسار محادثة جديد من منتصف الحوار بضغطة واحدة",
            "معالجة أخطاء الشبكة بهدوء مع إعادة المحاولة" to "حفظ الرسائل محلياً وإرسالها تلقائياً فور عودة الاتصال",
        ),
    ),
    MicroDetailCategory(
        id = "motion_physics",
        titleAr = "9. فيزياء الحركة والانتقالات الدقيقة (Motion & Spring Physics)",
        subtitleAr = "25 تفصيلة لحركة سلسة بـ 60 إطاراً في الثانية",
        items = listOf(
            "تدفق النص الحرفي السلس Streaming Ink" to "كشف تدريجي للنص المتدفق بسرعة متكيفة مع طول الرد",
            "مؤشر الكتابة النابض في نهاية النص المتدفق" to "مؤشر حبر صغير ينبض بهدوء أثناء الكتابة ويختفي فور الانتهاء",
            "التمرير التلقائي الذكي الذي يحترم المستخدم" to "التمرير لأسفل أثناء التدفق مع التوقف فوراً إذا رفع المستخدم الشاشة للقراءة",
            "انتقال سلس بين الأوضاع والبطاقات" to "حركات متزنة غير مزعجة للعين",
            "استجابة اللمس الفورية للأزرار pressScale" to "إحساس فيزيائي ملموس عند الضغط على أي زر أداة",
            "فتح وإغلاق القائمة الجانبية بدون تقطيع" to "حركة سلسة تحافظ على ثبات 60fps",
            "تلاشي ناعم للرسائل الجديدة عند ظهورها" to "حركة دخول خفيفة لا تشتت العين أثناء المحادثة السريعة",
            "تفاعل واضح مع قائمة المرفقات" to "انبثاق ناعم وسريع لقائمة الإرفاق فوق الصندوق",
            "انزلاق القوائم المنسدلة والشيت السفلي بفيزياء Spring" to "استخدام منحنيات تسارع طبيعية بدلاً من الحركة الخطية الجامدة",
            "انتقال فوري بين المحادثات بدون شاشات بيضاء" to "استعادة سريعة للجلسات النشطة والذاكرة المحلية",
            "استجابة لمسية دقيقة Haptic Feedback" to "اهتزاز خفيف مدروس عند السحب للرد أو الإرسال أو التفاعل",
            "نبض هادئ لمؤشر القراءة الصوتية النشطة" to "تمييز واضح لأيقونة الصوت أثناء القراءة",
            "حركة ظهور الدائرة الداخلية في أزرار الاختيار" to "توسع ناعم خلال 200ms عند اختيار الإجابة",
            "تثبيت أبعاد الصور قبل تحميلها لمنع قفز الصفحة" to "حفظ نسبة الأبعاد لمنع اهتزاز القائمة",
            "تجميع تحديثات التدفق بنعومة" to "تحديث سلس للنص المتدفق بدون تقطيع",
            "تلاشي التنبيهات بهدوء" to "رسائل تنبيه قصيرة ومختصرة تختفي تلقائياً",
            "نعومة فتح نافذة معاينة الصور المكبرة" to "تكبير سلس مع خلفية داكنة معزولة",
            "حركة توسّع سلسة لتفاصيل التكلفة في القائمة" to "AnimatedVisibility ناعمة عند فتح وإغلاق التفاصيل",
            "استقرار كامل للواجهة أثناء تغيير حجم الشاشة" to "تكيّف فوري مع تدوير الشاشة وفتح لوحة المفاتيح",
            "تعطيل الحركات عند تفعيل وضع تقليل الحركة" to "احترام كامل لإعدادات النظام واللقطات الثابتة",
            "تزامن حركة الشخصيات الحية مع حالة المحرك" to "زيادة حيوية الشخصيات أثناء النشاط وهدوؤها عند الانتهاء",
            "انتقال سلس عند تفعيل وضع الدردشة المؤقتة" to "تغير واضح وفوري للخلفية مع شريط تأكيد الخصوصية",
            "حركة ارتدادية لطيفة لبطاقة التخطيط عند ظهورها" to "منحنى حركة تحريري فاخر خلال 250ms",
            "استجابة فورية لزر نسخ الرسالة والكود" to "تبديل فوري إلى علامة الصح لمدة ثانيتين ثم العودة",
            "انعدام تام لأي وميض عند فتح النوافذ" to "تحميل فوري للأصول المدمجة والمتجهات",
        ),
    ),
    MicroDetailCategory(
        id = "anti_slop_restraint",
        titleAr = "10. الانضباط البصري والابتعاد عن النمطية (Anti-Slop & Editorial Restraint)",
        subtitleAr = "25 تفصيلة تضمن أصالة التصميم وخلوه من كليشيهات الذكاء الاصطناعي",
        items = listOf(
            "منع تام للألوان النيونية والبنفسجي التقليدي" to "الالتزام الصارم بهوية الحبر الدافئ والتراكوتا والحجر الطبيعي",
            "منع عبارات الروبوت المكررة في بداية الردود" to "ردود تبدأ مباشرة في صلب الموضوع بذكاء ولباقة",
            "إلغاء شاشات التحميل المزدحمة بالأرقام الوهمية" to "اعتماد حالة عمل حقيقية ومباشرة بدل العدادات المصطنعة",
            "منع تكديس الأزرار غير الضرورية" to "الاكتفاء بالأدوات الوظيفية الأساسية في شريط الإدخال",
            "عدم استخدام نوافذ نظام خشنة" to "اعتماد مكونات واجهة أصلية متناسقة لجميع التنبيهات والاختيارات",
            "إخفاء أخطاء الشبكة التقنية عن المستخدم" to "استبدال الرسائل التقنية برسائل بشرية واضحة ومفيدة",
            "تصميم بطاقات خالٍ من الزخارف الفضائية أو السايبربانك" to "طابع هندسي تحريري يليق بمنصة أعمال وتطوير كبرى",
            "تسميات عربية طبيعية قريبة من المستخدم" to "استخدام عبارات سلسة وقريبة مثل «خليني أحدد لك التنفيذ المناسب»",
            "فصل صارم بين ما يراه المستخدم وما يدور في الخلفية" to "عدم إزعاج المستخدم بمعرفات الجلسات أو أسماء الحزم البرمجية",
            "توازن بصري بين كثافة المعلومات والهدوء" to "إتاحة التفاصيل الكاملة عند الطلب مع بقاء الدردشة نقية",
            "توحيد عائلة الأيقونات وسمك الخطوط" to "أيقونات Lucide موحدة بسمك متناسق عبر الواجهة",
            "منع النصوص المقتطعة بشكل مشوه" to "استخدام Ellipsis مدروس مع إتاحة النص الكامل عند الفتح",
            "احترام خصوصية الهوية التقنية للمنصة" to "جميع الأدوات والنماذج تحمل اسم وهوية ناجي الحصرية",
            "تجربة جوال تضاهي أفضل التطبيقات العالمية" to "تصميم الشيت السفلي والبطاقات التفاعلية بمعايير تطبيقات الجوال الحديثة",
            "خلو الواجهة من أي نصوص تجريبية وهمية" to "محتوى حقيقي ووظيفي في كل زاوية من التطبيق",
            "دقة محاذاة العناصر حتى مستوى البكسل الواحد" to "ضبط المسافات البادئة والداخلية بنظام 4dp/8dp متسق",
            "تناسق كامل بين مساحات العمل" to "توحيد اللغة البصرية والتفاعل عبر شاشات التطبيق",
            "سرعة استجابة الواجهة قبل وصول أول بايت من الخادم" to "استجابة فورية فور ضغط زر الإرسال",
            "معالجة ذكية للطلبات المعقدة عبر التخطيط التفاعلي" to "تمكين المستخدم من توجيه ناجي بدقة عبر بطاقة الخيارات",
            "إتاحة استعراض سجل الـ 250 تفصيلة منفذة بشفافية" to "نافذة مرجعية توثق كافة المعايير الهندسية والبصرية المطبقة",
            "مرونة التبديل بين الإيجاز والتفصيل العميق" to "تحكم كامل للمستخدم في مستوى التفاصيل المعروضة",
            "أناقة عرض رسائل الخطأ عند انقطاع الاتصال" to "رسائل هادئة وواضحة تقترح الحل بخطوة واحدة",
            "توافق تام مع العربية والإنجليزية والاتجاهين RTL/LTR" to "دعم كامل للاتجاهات واللمس والخطوط",
            "تكامل حي بين الذكاء الحواري وأدوات التنفيذ الفعلية" to "تحول ناجي من مجرد مجيب آلي إلى شريك ذكي يفكر وينفذ",
            "بنية برمجية نظيفة وقابلة للتوسع المستقبلي" to "فصل المكونات التفاعلية في وحدات مستقلة عالية الجودة",
        ),
    ),
)

val NAJE_MICRO_DETAILS_250: List<MicroDetailItem> by lazy {
    var counter = 1
    buildList {
        for (cat in NAJE_MICRO_DETAIL_CATEGORIES) {
            for ((title, spec) in cat.items) {
                add(
                    MicroDetailItem(
                        id = counter++,
                        category = cat.titleAr,
                        categoryId = cat.id,
                        title = title,
                        spec = spec,
                    )
                )
            }
        }
    }
}
