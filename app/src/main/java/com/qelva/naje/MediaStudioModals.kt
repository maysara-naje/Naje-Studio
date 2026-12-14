package com.qelva.naje

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage

private val LuCropModal: ImageVector by lazy {
    lu("crop-modal", "M6 2v14a2 2 0 0 0 2 2h14", "M18 22V8a2 2 0 0 0-2-2H2")
}
private val LuUploadCloudModal: ImageVector by lazy {
    lu("upload-cloud-modal", "M12 13v8", "M4 14.899A7 7 0 1 1 15.71 8h1.79a4.5 4.5 0 0 1 2.5 8.242", "m8 17 4-4 4 4")
}
private val LuSearchModal: ImageVector by lazy {
    lu("search-modal", "M21 21l-4.34-4.34", "M11 3a8 8 0 1 0 0 16a8 8 0 1 0 0-16")
}
private val LuCheckBoldModal: ImageVector by lazy {
    lu("check-bold-modal", "M20 6 9 17l-5-5", sw = 3f)
}

/** 1:1 port of NajeImageStudioModal.tsx `ASPECT_RATIO_PRESETS` (G4-011 / G4-012). */
data class AspectRatioPreset(
    val id: String,
    val label: String,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val pixels: String,
    val category: String,
    val previewW: Dp,
    val previewH: Dp,
)

val ASPECT_RATIO_PRESETS: List<AspectRatioPreset> = listOf(
    AspectRatioPreset(
        id = "1:1",
        label = "1:1",
        nameAr = "مربع متساوي",
        nameEn = "Square",
        descAr = "إنستغرام، فيسبوك، صور شخصية ومربعات الويب",
        descEn = "Instagram posts, Facebook, profile avatars",
        pixels = "1024 × 1024 px",
        category = "social",
        previewW = 28.dp,
        previewH = 28.dp,
    ),
    AspectRatioPreset(
        id = "9:16",
        label = "9:16",
        nameAr = "طولي كامل (ستوري)",
        nameEn = "Full Portrait (Story)",
        descAr = "تيك توك، ريلز إنستغرام، شورتس، سناب شات",
        descEn = "TikTok, Reels, Shorts, Snapchat Stories",
        pixels = "1080 × 1920 px",
        category = "social",
        previewW = 18.dp,
        previewH = 32.dp,
    ),
    AspectRatioPreset(
        id = "16:9",
        label = "16:9",
        nameAr = "شاشة عريضة",
        nameEn = "Widescreen",
        descAr = "يوتيوب، خلفيات الحاسوب، العروض التقديمية",
        descEn = "YouTube thumbnails, desktop wallpapers, slides",
        pixels = "1920 × 1080 px",
        category = "video",
        previewW = 32.dp,
        previewH = 18.dp,
    ),
    AspectRatioPreset(
        id = "4:3",
        label = "4:3",
        nameAr = "أفقي قياسي",
        nameEn = "Standard Landscape",
        descAr = "شاشات كلاسيكية، مقالات الويب، مدونات",
        descEn = "Standard screens, blog articles, classical print",
        pixels = "1152 × 864 px",
        category = "standard",
        previewW = 28.dp,
        previewH = 22.dp,
    ),
    AspectRatioPreset(
        id = "3:4",
        label = "3:4",
        nameAr = "عمودي بورتريه",
        nameEn = "Vertical Portrait",
        descAr = "بنترست، لقطات الأشخاص، ملصقات عمودية",
        descEn = "Pinterest pins, portrait photography",
        pixels = "864 × 1152 px",
        category = "standard",
        previewW = 22.dp,
        previewH = 28.dp,
    ),
    AspectRatioPreset(
        id = "3:2",
        label = "3:2",
        nameAr = "كاميرا فوتوغرافية",
        nameEn = "Photo 35mm",
        descAr = "التصوير الاحترافي 35mm، طباعة الصور",
        descEn = "Standard 35mm camera photography, print",
        pixels = "1200 × 800 px",
        category = "standard",
        previewW = 30.dp,
        previewH = 20.dp,
    ),
    AspectRatioPreset(
        id = "2:3",
        label = "2:3",
        nameAr = "ملصق وبوستر",
        nameEn = "Poster Vertical",
        descAr = "تصميم بوسترات، لوحات إعلانية، أغلفة كتب",
        descEn = "Posters, marketing flyers, book covers",
        pixels = "800 × 1200 px",
        category = "standard",
        previewW = 20.dp,
        previewH = 30.dp,
    ),
    AspectRatioPreset(
        id = "21:9",
        label = "21:9",
        nameAr = "سينمائي عريض جداً",
        nameEn = "Ultrawide Cinema",
        descAr = "شاشات سينمائية عريضة، لقطات بانورامية",
        descEn = "Cinematic widescreen, panoramas, ultrawide monitors",
        pixels = "2560 × 1080 px",
        category = "cinema",
        previewW = 34.dp,
        previewH = 14.dp,
    ),
)

enum class ImageStudioTab { Aspect, Reference, Styles }

fun findAspectRatioPreset(aspectRatio: String): AspectRatioPreset =
    ASPECT_RATIO_PRESETS.firstOrNull { it.id == aspectRatio } ?: ASPECT_RATIO_PRESETS.first()

/** G4-012: Live Visual Ratio Box Preview card from NajeImageStudioModal.tsx (lines 317-352). */
@Composable
fun AspectRatioLivePreview(
    aspectRatio: String,
    modifier: Modifier = Modifier,
) {
    val en = Lang.en
    val dark = IsDark
    val preset = remember(aspectRatio) { findAspectRatioPreset(aspectRatio) }
    val animW by animateDpAsState(preset.previewW, spring(dampingRatio = 0.8f, stiffness = 360f), label = "arW")
    val animH by animateDpAsState(preset.previewH, spring(dampingRatio = 0.8f, stiffness = 360f), label = "arH")
    val cardShape = RoundedCornerShape(16.dp)

    Column(
        modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(if (dark) Color(0xFF09090B) else Color.White)
            .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), cardShape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (dark) Color(0xFF18181B) else Color(0xFFFAFAFA))
                    .border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xFFD4D4D8), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(animW, animH)
                        .clip(RoundedCornerShape(4.dp))
                        .background((if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)).copy(alpha = 0.10f))
                        .border(2.dp, if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B), RoundedCornerShape(4.dp)),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        preset.label,
                        color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                        fontSize = 16.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        if (en) preset.nameEn else preset.nameAr,
                        color = if (dark) Color.White else Color(0xFF111827),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    if (en) preset.descEn else preset.descAr,
                    color = if (dark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0xFF27272A) else Color(0x99E5E7EB)))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                if (en) "EST. RESOLUTION" else "الدقة المقترحة",
                color = Color(0xFF9CA3AF),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
            )
            Text(
                preset.pixels,
                color = if (dark) Color(0xFFD1D5DB) else Color(0xFF374151),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** G4-012: 8 Aspect Ratio Preset Cards Grid from NajeImageStudioModal.tsx (lines 355-411). */
@Composable
fun AspectRatioPresetGrid(
    aspectRatio: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val en = Lang.en
    val dark = IsDark
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val cols = if (maxWidth >= 520.dp) 4 else 2
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ASPECT_RATIO_PRESETS.chunked(cols).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { preset ->
                        val isSelected = aspectRatio == preset.id
                        val shape = RoundedCornerShape(16.dp)
                        val cardBg = if (isSelected) {
                            if (dark) Color(0xFF18181B) else Color(0xFFF4F4F5)
                        } else {
                            if (dark) Color(0xFF212121) else Color(0xB3F9FAFB)
                        }
                        val cardBorder = if (isSelected) {
                            if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
                        } else {
                            if (dark) Color(0xFF3A3A3A) else Color(0xFFE5E7EB)
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 105.dp)
                                .pressScale(0.97f)
                                .clip(shape)
                                .background(cardBg)
                                .border(if (isSelected) 1.5.dp else 1.dp, cardBorder, shape)
                                .clickable { onSelect(preset.id) }
                                .padding(12.dp),
                        ) {
                            if (isSelected) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopStart)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        LuCheckBoldModal,
                                        null,
                                        Modifier.size(10.dp),
                                        tint = if (dark) Color(0xFF18181B) else Color.White,
                                    )
                                }
                            }
                            Column(
                                Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Box(
                                    Modifier.fillMaxWidth().height(40.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        Modifier
                                            .size(preset.previewW, preset.previewH)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (isSelected) (if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)).copy(alpha = 0.10f)
                                                else if (dark) Color(0xFF2F2F2F) else Color(0x80E5E7EB),
                                            )
                                            .border(
                                                if (isSelected) 1.5.dp else 1.dp,
                                                if (isSelected) (if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B))
                                                else if (dark) Color(0xFF8E8E8E) else Color(0xFF9CA3AF),
                                                RoundedCornerShape(4.dp),
                                            ),
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        preset.label,
                                        color = if (isSelected) (if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)) else (if (dark) Color.White else Color(0xFF111827)),
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                    )
                                    Text(
                                        if (en) preset.nameEn else preset.nameAr,
                                        color = if (dark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 4.dp),
                                    )
                                }
                                Text(
                                    preset.pixels,
                                    color = if (dark) Color(0xFF6B7280) else Color(0xFF9CA3AF),
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * G4-010 + G4-042: 1:1 port of AI Studio VideoChatPanel.tsx `VideoSettingsPanel`.
 * Inline expandable panel with spring height 0→auto animation, Film icon header,
 * 4-column responsive select grid (Model, Resolution locked on Lite, dynamic Duration, Frame 16:9/9:16),
 * and live instant cost readout (no underlying provider names, no price confirmation dialog).
 */
@Composable
fun VideoSettingsPanel(
    visible: Boolean,
    st: GenSettings,
    filesCount: Int,
    onClose: () -> Unit,
) {
    val en = Lang.en
    val dark = IsDark
    val calm = reducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = if (calm) fadeIn(tween(1)) else expandVertically(spring(dampingRatio = 0.85f, stiffness = 340f)) + fadeIn(tween(180)),
        exit = if (calm) fadeOut(tween(1)) else shrinkVertically(spring(dampingRatio = 0.92f, stiffness = 420f)) + fadeOut(tween(140)),
    ) {
        val labelColor = if (dark) Color(0xFF9CA3AF) else Color(0xFF1F2937)
        val panelBg = if (dark) Color(0x73030712) else Color(0xFFF9FAFB)
        val panelDivider = if (dark) Color(0xFF3A3A3A) else Color(0xFFE5E7EB)
        val headerDivider = if (dark) Color(0xFF3A3A3A) else Color(0xFFE5E7EB)
        val ptsShort = if (en) "pts" else "نقطة"
        val isLite = st.videoModel == "veo"
        val calculatedCost = GenPricing.video(st, filesCount)

        Column(Modifier.fillMaxWidth().background(panelBg)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(LuFilm, null, Modifier.size(16.dp), tint = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A))
                            Text(
                                if (en) "Video Settings" else "إعدادات الفيديو",
                                color = if (dark) Color.White else Color(0xFF111827),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onClose)
                                .padding(4.dp)
                                .semantics { role = Role.Button; contentDescription = if (en) "Close" else "إغلاق" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuX, null, Modifier.size(16.dp), tint = if (dark) Color(0xFF9CA3AF) else Color(0xFF1F2937))
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(headerDivider))
                }

                // 4 Controls Grid (grid-cols-1 sm:grid-cols-4 gap-4)
                val fields: List<@Composable () -> Unit> = listOf(
                    {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (en) "Generation Model" else "نموذج التوليد", color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            NajeSelectField(
                                value = st.videoModel,
                                options = listOf(
                                    "veo" to "Naje Video Lite",
                                    "core" to "Naje Video Core",
                                    "veo-pro" to "Naje Video Pro (10-30s)",
                                    "veo-ultra" to "Naje Video Ultra (40s)",
                                ),
                                onChange = { v -> trySetVideoModel(st, v) },
                            )
                        }
                    },
                    {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (en) "Video Resolution" else "دقة إخراج الفيديو", color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            val resOpts = if (isLite) {
                                listOf("720p" to "720p HD")
                            } else {
                                listOf(
                                    "360p" to "360p SD",
                                    "720p" to "720p HD",
                                    "1080p" to "1080p Full HD",
                                    "4k" to "4K Ultra HD",
                                )
                            }
                            NajeSelectField(
                                value = if (isLite) "720p" else st.videoRes,
                                options = resOpts,
                                onChange = { r ->
                                    if (isLite) {
                                        st.videoRes = "720p"
                                    } else {
                                        val sec = videoSecs(st.videoDur) ?: st.videoDur.toIntOrNull() ?: 4
                                        val need = needVideo(sec, r, st.videoModel)
                                        if (locked(need)) PayGate.show = true else st.videoRes = r
                                    }
                                },
                            )
                        }
                    },
                    {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (en) "Clip Duration" else "مدة الفيديو", color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            val durOpts = videoDursFor(st.videoModel).map { d -> d to durLabel(d) }
                            NajeSelectField(
                                value = st.videoDur,
                                options = durOpts,
                                onChange = { d ->
                                    val sec = videoSecs(d) ?: return@NajeSelectField
                                    val need = needVideo(sec, st.videoRes, st.videoModel)
                                    if (locked(need)) PayGate.show = true else st.videoDur = d
                                },
                            )
                        }
                    },
                    {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (en) "Video Frame" else "إطار الفيديو", color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            NajeSelectField(
                                value = if (st.videoAspect == "9:16") "9:16" else "16:9",
                                options = listOf(
                                    "16:9" to (if (en) "Landscape (16:9)" else "أفقي (16:9)"),
                                    "9:16" to (if (en) "Portrait (9:16)" else "عمودي (9:16)"),
                                ),
                                onChange = { st.videoAspect = it },
                            )
                        }
                    },
                )

                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val cols = if (maxWidth >= 560.dp) 4 else 1
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        fields.chunked(cols).forEach { row ->
                            if (cols == 1) {
                                row.first().invoke()
                            } else {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    row.forEach { field -> Box(Modifier.weight(1f)) { field() } }
                                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }

                // Instant Cost Footer + Done button (no price confirmation screen)
                val footShape = RoundedCornerShape(12.dp)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .clip(footShape)
                        .background(if (dark) Color(0xFF09090B) else Color.White)
                        .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), footShape)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (GenPricing.live) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(16.dp), tint = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A))
                            Row(
                                Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    GenPricing.costCaption(!isLite),
                                    color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Image(painterResource(R.drawable.naje_coins), null, Modifier.size(14.dp))
                                Text(
                                    GenPricing.fmtCompactVideo(calculatedCost, st.videoModel),
                                    color = if (dark) Color.White else Color(0xFF18181B),
                                    fontSize = 14.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    ptsShort,
                                    color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                if (filesCount > 0) {
                                    Text(
                                        if (en) "($filesCount source images)" else "($filesCount صور مرجعية)",
                                        color = if (dark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .pressScale(.97f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (dark) Color.White else Color(0xFF18181B))
                            .clickable(onClick = onClose)
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (en) "Done" else "تم وإغلاق",
                            color = if (dark) Color(0xFF18181B) else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(panelDivider))
        }
    }
}

/**
 * G4-011 / G4-012 / G4-013 / G4-014 / G4-042:
 * Full 1:1 port of AI Studio `NajeImageStudioModal.tsx` (3-tab bottom sheet / centered modal):
 * - Tab 1: Aspect Ratios (live geometric preview + 8 visual preset cards)
 * - Tab 2: Reference Image (explanation card + uploaded grid with delete + dashed upload box)
 * - Tab 3: 50 Styles (searchable grid of IMAGE_TEMPLATES with active reset pill + ✔ mark)
 */
@Composable
fun NajeImageStudioModal(
    isOpen: Boolean,
    onClose: () -> Unit,
    initialTab: ImageStudioTab = ImageStudioTab.Aspect,
    aspectRatio: String,
    onAspectRatioChange: (String) -> Unit,
    selectedTemplate: Tmpl?,
    onSelectTemplate: (Tmpl?) -> Unit,
    imageTemplates: List<Tmpl>,
    files: List<ComposerFile>,
    onPickReferenceImage: () -> Unit,
    onRemoveFile: (Int) -> Unit,
) {
    if (!isOpen) return

    val en = Lang.en
    val dark = IsDark
    val calm = reducedMotion()
    var activeTab by remember(isOpen, initialTab) { mutableStateOf(initialTab) }
    var styleSearch by remember { mutableStateOf("") }
    val currentPreset = remember(aspectRatio) { findAspectRatioPreset(aspectRatio) }

    val filteredStyles = remember(imageTemplates, styleSearch) {
        val q = styleSearch.trim()
        if (q.isEmpty()) imageTemplates
        else imageTemplates.filter {
            it.name.contains(q, ignoreCase = true) || it.desc.contains(q, ignoreCase = true)
        }
    }

    val anim = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!calm) anim.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 320f))
    }
    val density = LocalDensity.current
    val yOffsetPx = with(density) { 40.dp.toPx() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides if (en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 600.dp
                // Clean overlay black/50 without blur
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.50f * anim.value.coerceIn(0f, 1f)))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClose,
                        ),
                )

                val sheetShape = if (wide) RoundedCornerShape(24.dp) else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                val sheetBg = if (dark) Color(0xFF12151E) else Color.White
                val borderCol = if (dark) Color(0xFF3A3A3A) else Color(0xFFE5E7EB)
                val maxH = maxHeight * 0.90f

                Column(
                    Modifier
                        .align(if (wide) Alignment.Center else Alignment.BottomCenter)
                        .then(if (wide) Modifier.widthIn(max = 672.dp).fillMaxWidth(0.92f) else Modifier.fillMaxWidth())
                        .heightIn(max = maxH)
                        .graphicsLayer {
                            val p = anim.value
                            alpha = p.coerceIn(0f, 1f)
                            translationY = (1f - p) * yOffsetPx
                            val sc = 0.98f + 0.02f * p
                            scaleX = sc
                            scaleY = sc
                        }
                        .shadow(24.dp, sheetShape, ambientColor = Color(0x66000000), spotColor = Color(0x66000000))
                        .clip(sheetShape)
                        .background(sheetBg)
                        .border(1.dp, borderCol, sheetShape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                ) {
                    // Mobile Drag Indicator
                    if (!wide) {
                        Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier
                                    .width(48.dp)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(if (dark) Color(0xFF3A3A3A) else Color(0xFFD1D5DB)),
                            )
                        }
                    }

                    // Header
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5))
                                    .border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(LuCropModal, null, Modifier.size(20.dp), tint = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B))
                            }
                            Column(Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        if (en) "Image Studio Options" else "خيارات استوديو الصورة",
                                        color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = (-0.3).sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        aspectRatio,
                                        color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5))
                                            .border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    if (en) "3 studio options: Aspect Ratios, Reference Image, and 50 Styles"
                                    else "الخيارات الثلاثة: الأبعاد، صورة مرجعية، والأنماط الـ 50",
                                    color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onClose)
                                .semantics { role = Role.Button; contentDescription = if (en) "Close" else "إغلاق" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuX, null, Modifier.size(18.dp), tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A))
                        }
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)))

                    // 3-Tab Navigation Bar
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(if (dark) Color(0x9909090B) else Color(0xCCFAFAFA))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        @Composable
                        fun StudioTabBtn(
                            tab: ImageStudioTab,
                            icon: ImageVector,
                            label: String,
                            suffix: String? = null,
                            showDot: Boolean = false,
                        ) {
                            val on = activeTab == tab
                            val shape = RoundedCornerShape(12.dp)
                            Row(
                                Modifier
                                    .weight(1f)
                                    .clip(shape)
                                    .background(
                                        if (on) (if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B))
                                        else Color.Transparent,
                                    )
                                    .clickable { activeTab = tab }
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                val fg = if (on) (if (dark) Color(0xFF09090B) else Color.White) else (if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B))
                                Icon(icon, null, Modifier.size(14.dp), tint = fg)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    label,
                                    color = fg,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (suffix != null) {
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        suffix,
                                        color = fg.copy(alpha = 0.8f),
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                    )
                                }
                                if (showDot) {
                                    Spacer(Modifier.width(4.dp))
                                    Box(
                                        Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (on) fg else (if (dark) Color.White else Color(0xFF18181B))),
                                    )
                                }
                            }
                        }

                        StudioTabBtn(
                            tab = ImageStudioTab.Aspect,
                            icon = LuCropModal,
                            label = if (en) "Aspect" else "الأبعاد والنسب",
                            suffix = "($aspectRatio)",
                        )
                        StudioTabBtn(
                            tab = ImageStudioTab.Reference,
                            icon = LuUploadCloudModal,
                            label = if (en) "Reference" else "صورة مرجعية",
                            showDot = files.isNotEmpty(),
                        )
                        StudioTabBtn(
                            tab = ImageStudioTab.Styles,
                            icon = LuSparkles,
                            label = if (en) "50 Styles" else "الأنماط الـ 50",
                            showDot = selectedTemplate != null,
                        )
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0xCC27272A) else Color(0xFFE4E4E7)))

                    // Tab Body
                    Box(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                        when (activeTab) {
                            ImageStudioTab.Aspect -> {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    AspectRatioLivePreview(aspectRatio = aspectRatio)
                                    AspectRatioPresetGrid(
                                        aspectRatio = aspectRatio,
                                        onSelect = onAspectRatioChange,
                                    )
                                }
                            }

                            ImageStudioTab.Reference -> {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    // Explanation Card
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (dark) Color(0xFF18181B) else Color(0xFFFAFAFA))
                                            .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), RoundedCornerShape(16.dp))
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            LuUploadCloudModal,
                                            null,
                                            Modifier.size(20.dp).padding(top = 2.dp),
                                            tint = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                                        )
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                if (en) "Image Reference Guidance" else "استخدام صورة مرجعية (Image-to-Image)",
                                                color = if (dark) Color.White else Color(0xFF111827),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                if (en) "Upload an image reference for the AI to follow lighting, style, composition, or subject cues."
                                                else "ارفع صورة من جهازك ليسترشد فيها ناجي بتكوين الإضاءة، والأسلوب البصري، والتركيب الهندسي.",
                                                color = if (dark) Color(0xFF9CA3AF) else Color(0xFF4B5563),
                                                fontSize = 12.sp,
                                                lineHeight = 18.sp,
                                            )
                                        }
                                    }

                                    // Uploaded Files Grid
                                    if (files.isNotEmpty()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                if (en) "Uploaded Reference Images:" else "الصور المرجعية المرفوعة:",
                                                color = if (dark) Color(0xFFD1D5DB) else Color(0xFF374151),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            val cols = if (wide) 3 else 2
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                files.indices.toList().chunked(cols).forEach { idxRow ->
                                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                        idxRow.forEach { idx ->
                                                            val f = files[idx]
                                                            val cardShape = RoundedCornerShape(12.dp)
                                                            Box(
                                                                Modifier
                                                                    .weight(1f)
                                                                    .aspectRatio(1f)
                                                                    .clip(cardShape)
                                                                    .background(if (dark) Color(0xFF212121) else Color(0xFFF9FAFB))
                                                                    .border(1.dp, if (dark) Color(0xFF3A3A3A) else Color(0xFFE5E7EB), cardShape),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                val bmp = f.preview
                                                                if (bmp != null) {
                                                                    Image(
                                                                        bmp.asImageBitmap(),
                                                                        f.name,
                                                                        Modifier.fillMaxSize(),
                                                                        contentScale = ContentScale.Crop,
                                                                    )
                                                                } else {
                                                                    Icon(LuImage, null, Modifier.size(32.dp), tint = Color(0xFF9CA3AF))
                                                                }
                                                                if (f.loading) {
                                                                    Box(
                                                                        Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.56f)),
                                                                        contentAlignment = Alignment.Center,
                                                                    ) {
                                                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                                            ReadRing(f.progress, 24.dp, Color.White)
                                                                            if (f.progress >= 0f) {
                                                                                Text("${(f.progress * 100).toInt().coerceIn(0, 99)}%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                                            }
                                                                            if (f.totalBytes > 0L) {
                                                                                Text("${formatUploadBytes(f.sentBytes)} / ${formatUploadBytes(f.totalBytes)}", color = Color.White.copy(alpha = 0.85f), fontSize = 9.sp, maxLines = 1)
                                                                            }
                                                                        }
                                                                    }
                                                                    Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.Black.copy(alpha = 0.25f))) {
                                                                        Box(Modifier.fillMaxHeight().fillMaxWidth(f.progress.coerceIn(0f, 1f)).background(Color.White))
                                                                    }
                                                                } else if (f.error != null) {
                                                                    Box(
                                                                        Modifier.matchParentSize().background(Color(0xB8991B1B)),
                                                                        contentAlignment = Alignment.Center,
                                                                    ) {
                                                                        Text(
                                                                            if (en) "Upload failed" else "فشل الرفع",
                                                                            color = Color.White,
                                                                            fontSize = 11.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            textAlign = TextAlign.Center,
                                                                        )
                                                                    }
                                                                }
                                                                Box(
                                                                    Modifier
                                                                        .align(Alignment.TopStart)
                                                                        .padding(8.dp)
                                                                        .size(28.dp)
                                                                        .clip(RoundedCornerShape(8.dp))
                                                                        .background(if (dark) Color.White else Color(0xFF09090B))
                                                                        .clickable { onRemoveFile(idx) }
                                                                        .semantics { role = Role.Button; contentDescription = if (en) "Delete" else "حذف" },
                                                                    contentAlignment = Alignment.Center,
                                                                ) {
                                                                    Icon(
                                                                        LuTrash2,
                                                                        null,
                                                                        Modifier.size(14.dp),
                                                                        tint = if (dark) Color(0xFF09090B) else Color.White,
                                                                    )
                                                                }
                                                                Text(
                                                                    f.name.ifBlank { "Image" },
                                                                    color = Color.White,
                                                                    fontSize = 9.sp,
                                                                    fontFamily = FontFamily.Monospace,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                    modifier = Modifier
                                                                        .align(Alignment.BottomEnd)
                                                                        .padding(6.dp)
                                                                        .clip(RoundedCornerShape(4.dp))
                                                                        .background(Color.Black.copy(alpha = 0.60f))
                                                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                                                )
                                                            }
                                                        }
                                                        repeat(cols - idxRow.size) { Spacer(Modifier.weight(1f)) }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Dashed Upload Box
                                    val dashColor = if (dark) Color(0xFF3A3A3A) else Color(0xFFD1D5DB)
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (dark) Color(0xFF212121) else Color(0x80F9FAFB))
                                            .drawBehind {
                                                val strokePx = 2.dp.toPx()
                                                val rPx = 16.dp.toPx()
                                                drawRoundRect(
                                                    color = dashColor,
                                                    cornerRadius = CornerRadius(rPx, rPx),
                                                    style = Stroke(
                                                        width = strokePx,
                                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                                                    ),
                                                )
                                            }
                                            .clickable(onClick = onPickReferenceImage)
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(if (dark) Color(0xFF09090B) else Color.White)
                                                .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), RoundedCornerShape(16.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                LuUploadCloudModal,
                                                null,
                                                Modifier.size(24.dp),
                                                tint = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                                            )
                                        }
                                        Text(
                                            if (en) "Tap to upload reference image" else "اضغط لرفع صورة مرجعية من جهازك",
                                            color = if (dark) Color.White else Color(0xFF111827),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                        )
                                        Text(
                                            if (en) "PNG, JPG, WEBP (up to 20 MB)" else "PNG, JPG, WEBP (حتى 20 ميغابايت)",
                                            color = Color(0xFF9CA3AF),
                                            fontSize = 11.sp,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }

                            ImageStudioTab.Styles -> {
                                Column(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    // Search Bar
                                    StudioSearchBar(
                                        query = styleSearch,
                                        onQueryChange = { styleSearch = it },
                                        placeholder = if (en) "Search 50 visual styles..." else "ابحث بين الأنماط الـ 50 (واقعي، سينمائي، أنمي، زيتي...)",
                                    )

                                    // Active Style Reset Pill
                                    if (selectedTemplate != null) {
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (dark) Color(0xFF18181B) else Color(0xFFFAFAFA))
                                                .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), RoundedCornerShape(12.dp))
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Icon(LuCheckCircle2, null, Modifier.size(16.dp), tint = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B))
                                                Text(
                                                    if (en) "Active Style:" else "النمط المختار:",
                                                    color = if (dark) Color.White else Color(0xFF111827),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    selectedTemplate.name,
                                                    color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                if (en) "Clear" else "إلغاء التحديد",
                                                color = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { onSelectTemplate(null) }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }

                                    // 50 Styles Grid
                                    if (filteredStyles.isEmpty()) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(if (dark) Color(0x6618181B) else Color(0xFFFAFAFA))
                                                .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), RoundedCornerShape(16.dp))
                                                .padding(28.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                if (en) "No matching styles found" else "ما في أنماط مطابقة لبحثك",
                                                color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                                                fontSize = 12.sp,
                                            )
                                        }
                                    } else {
                                        LazyVerticalGrid(
                                            columns = GridCells.Fixed(if (wide) 3 else 2),
                                            modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            items(filteredStyles, key = { it.id }) { item ->
                                                val isSelected = selectedTemplate?.id == item.id
                                                val shape = RoundedCornerShape(12.dp)
                                                Column(
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .pressScale(0.97f)
                                                        .clip(shape)
                                                        .background(
                                                            if (isSelected) (if (dark) Color(0xFF18181B) else Color(0xFFFAFAFA))
                                                            else (if (dark) Color(0xFF212121) else Color(0x80F9FAFB)),
                                                        )
                                                        .border(
                                                            if (isSelected) 2.dp else 1.dp,
                                                            if (isSelected) (if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B))
                                                            else (if (dark) Color(0xFF3A3A3A) else Color(0xFFE5E7EB)),
                                                            shape,
                                                        )
                                                        .clickable { onSelectTemplate(if (isSelected) null else item) },
                                                ) {
                                                    Box(
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .aspectRatio(16f / 9f)
                                                            .background(if (dark) Color(0xFF3A3A3A) else Color(0xFFE5E7EB)),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        if (item.thumb != null) {
                                                            AsyncImage(
                                                                model = "file:///android_asset/${item.thumb}",
                                                                contentDescription = item.name,
                                                                modifier = Modifier.fillMaxSize(),
                                                                contentScale = ContentScale.Crop,
                                                            )
                                                        } else {
                                                            Icon(LuSparkles, null, Modifier.size(20.dp), tint = Color(0xFF71717A))
                                                        }
                                                        if (isSelected) {
                                                            NajeSelectedMark(
                                                                Modifier.align(Alignment.TopStart).padding(8.dp),
                                                            )
                                                        }
                                                    }
                                                    Column(Modifier.padding(8.dp)) {
                                                        Text(
                                                            item.name,
                                                            color = if (dark) Color.White else Color(0xFF111827),
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            item.desc,
                                                            color = if (dark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
                                                            fontSize = 10.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)))

                    // Bottom Action Bar
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(if (dark) Color(0xB309090B) else Color(0xE6FAFAFA))
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                if (en) "Selected ratio:" else "النسبة المحددة:",
                                color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                "$aspectRatio (${if (en) currentPreset.nameEn else currentPreset.nameAr})",
                                color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5))
                                    .border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Row(
                            Modifier
                                .pressScale(0.95f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B))
                                .clickable(onClick = onClose)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val fg = if (dark) Color(0xFF09090B) else Color.White
                            Icon(LuCheck, null, Modifier.size(16.dp), tint = fg)
                            Text(
                                if (en) "Apply & Done" else "تطبيق وإغلاق",
                                color = fg,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * G4-016 + G4-042:
 * Full 1:1 port of AI Studio `NajeVideoStudioModal.tsx` (Cinematic Video Styles & Templates modal):
 * - Spring dialog entrance (scale 0.95→1, y 15dp→0, opacity 0→1)
 * - Header with Film icon, title, count badge, subtitle, close X
 * - Search bar with clear X + rose Deselect Style pill when active
 * - 2-4 column grid of aspect-[16/10] cards with gradient overlay, bottom title, desc below, ✔ mark
 * - Footer with emerald "Style is pinned" indicator or prompt + Done button
 */
@Composable
fun NajeVideoStudioModal(
    isOpen: Boolean,
    onClose: () -> Unit,
    selectedTemplate: Tmpl?,
    onSelectTemplate: (Tmpl?) -> Unit,
    videoTemplates: List<Tmpl>,
) {
    if (!isOpen) return

    val en = Lang.en
    val dark = IsDark
    val calm = reducedMotion()
    var searchQuery by remember { mutableStateOf("") }

    val filteredTemplates = remember(videoTemplates, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) videoTemplates
        else videoTemplates.filter {
            it.name.contains(q, ignoreCase = true) || it.desc.contains(q, ignoreCase = true)
        }
    }

    val anim = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!calm) anim.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 360f))
    }
    val density = LocalDensity.current
    val yOffsetPx = with(density) { 15.dp.toPx() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides if (en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
            BoxWithConstraints(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val maxH = maxHeight * 0.88f
                val modalBg = if (dark) Color(0xFF0E1017) else Color.White
                val modalBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
                val cols = when {
                    maxWidth >= 760.dp -> 4
                    maxWidth >= 520.dp -> 3
                    else -> 2
                }

                // Scrim black/60
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.60f * anim.value.coerceIn(0f, 1f)))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClose,
                        ),
                )

                val cardShape = RoundedCornerShape(24.dp)
                Column(
                    Modifier
                        .padding(horizontal = 12.dp, vertical = 20.dp)
                        .widthIn(max = 896.dp)
                        .fillMaxWidth()
                        .heightIn(max = maxH)
                        .graphicsLayer {
                            val p = anim.value
                            alpha = p.coerceIn(0f, 1f)
                            translationY = (1f - p) * yOffsetPx
                            val sc = 0.95f + 0.05f * p
                            scaleX = sc
                            scaleY = sc
                        }
                        .shadow(24.dp, cardShape, ambientColor = Color(0x66000000), spotColor = Color(0x66000000))
                        .clip(cardShape)
                        .background(modalBg)
                        .border(1.dp, modalBorder, cardShape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                ) {
                    // Header
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(LuFilm, null, Modifier.size(20.dp), tint = if (dark) Color.White else Color(0xFF18181B))
                            }
                            Column(Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        if (en) "Cinematic Video Styles & Templates" else "أنماط وتصاميم الفيديو السينمائية",
                                        color = if (dark) Color.White else Color(0xFF09090B),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Text(
                                        "${videoTemplates.size} ${if (en) "styles" else "نمط"}",
                                        color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5))
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    if (en) "Pick a style to direct the lighting, pacing, and visual aesthetic"
                                    else "اختار نمط لتطبّقه مباشرة على كادر الفيديو وتوليده",
                                    color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onClose)
                                .semantics { role = Role.Button; contentDescription = if (en) "Close" else "إغلاق" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuX, null, Modifier.size(18.dp), tint = Color(0xFFA1A1AA))
                        }
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0xCC27272A) else Color(0xCCE4E4E7)))

                    // Search Bar & Active Clear
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(if (dark) Color(0x4D18181B) else Color(0xB3FAFAFA))
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StudioSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = if (en) "Search 50 styles (Anime, Cyberpunk, Documentary, Noir...)"
                            else "ابحث بالأنماط الـ 50 (أنمي، سايبربانك، وثائقي، نوار...)",
                        )
                        if (selectedTemplate != null) {
                            Row(
                                Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (dark) Color(0x4D4C0519) else Color(0xFFFFF1F2))
                                    .border(1.dp, if (dark) Color(0x80881337) else Color(0xFFFECDD3), RoundedCornerShape(12.dp))
                                    .clickable { onSelectTemplate(null) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val rose = if (dark) Color(0xFFFB7185) else Color(0xFFE11D48)
                                Icon(LuX, null, Modifier.size(12.dp), tint = rose)
                                Text(
                                    if (en) "Deselect Style (${selectedTemplate.name})" else "إلغاء النمط المحدد (${selectedTemplate.name})",
                                    color = rose,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0x8027272A) else Color(0xFFF4F4F5)))

                    // Grid
                    Box(Modifier.weight(1f, fill = false).fillMaxWidth().padding(14.dp)) {
                        if (filteredTemplates.isEmpty()) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (dark) Color(0x6618181B) else Color(0xFFFAFAFA))
                                    .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), RoundedCornerShape(16.dp))
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    if (en) "No matching video styles found" else "ما في أنماط مطابقة لبحثك",
                                    color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                                    fontSize = 12.sp,
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(cols),
                                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(filteredTemplates, key = { it.id }) { tmpl ->
                                    val isSelected = selectedTemplate?.id == tmpl.id
                                    val itemShape = RoundedCornerShape(16.dp)
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .pressScale(0.97f)
                                            .then(if (isSelected && !dark) Modifier.shadow(6.dp, itemShape) else Modifier)
                                            .clip(itemShape)
                                            .background(if (dark) Color(0xFF212121) else Color.White)
                                            .border(
                                                if (isSelected) 2.dp else 1.dp,
                                                if (isSelected) (if (dark) Color(0xFFFBBF24) else Color(0xFF09090B))
                                                else (if (dark) Color(0xFF3A3A3A) else Color(0xFFE4E4E7)),
                                                itemShape,
                                            )
                                            .clickable {
                                                onSelectTemplate(if (isSelected) null else tmpl)
                                                onClose()
                                            },
                                    ) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(16f / 10f)
                                                .background(if (dark) Color(0xFF2F2F2F) else Color(0xFFF4F4F5)),
                                        ) {
                                            if (tmpl.thumb != null) {
                                                AsyncImage(
                                                    model = "file:///android_asset/${tmpl.thumb}",
                                                    contentDescription = tmpl.name,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop,
                                                )
                                            }
                                            Box(
                                                Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            0.0f to Color.Transparent,
                                                            0.55f to Color.Black.copy(alpha = 0.35f),
                                                            1.0f to Color.Black.copy(alpha = 0.90f),
                                                        ),
                                                    ),
                                            )
                                            if (isSelected) {
                                                NajeSelectedMark(Modifier.align(Alignment.TopStart).padding(8.dp))
                                            }
                                            Text(
                                                tmpl.name,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.70f), Offset(0f, 1.5f), 4f)),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .fillMaxWidth()
                                                    .padding(8.dp),
                                            )
                                        }
                                        Text(
                                            tmpl.desc,
                                            color = if (dark) Color(0xFFAFAFAF) else Color(0xFF52525B),
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(10.dp).heightIn(min = 30.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(modalBorder))

                    // Footer
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(modalBg)
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (selectedTemplate != null) {
                            Row(
                                Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                val emerald = if (dark) Color(0xFF34D399) else Color(0xFF059669)
                                Icon(LuCheck, null, Modifier.size(14.dp), tint = emerald)
                                Text(
                                    if (en) "Style is pinned and active" else "تم تثبيت النمط المختار",
                                    color = emerald,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Text(
                                if (en) "Click any style to select it" else "اضغط على أي نمط لتختاره",
                                color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier
                                .pressScale(0.95f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (dark) Color.White else Color(0xFF18181B))
                                .clickable(onClick = onClose)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (en) "Done" else "تم",
                                color = if (dark) Color(0xFF18181B) else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
) {
    val dark = IsDark
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (dark) Color(0xFF18181B) else Color.White)
            .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(LuSearchModal, null, Modifier.size(16.dp), tint = Color(0xFF9CA3AF))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    placeholder,
                    color = Color(0xFF9CA3AF),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = if (dark) Color(0xFFE4E4E7) else Color(0xFF18181B),
                    fontSize = 12.sp,
                ),
                cursorBrush = SolidColor(if (dark) Color.White else Color(0xFF18181B)),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(LuX, null, Modifier.size(14.dp), tint = Color(0xFF9CA3AF))
            }
        }
    }
}

@Composable
private fun NajeSelectedMark(modifier: Modifier = Modifier) {
    val dark = IsDark
    Box(
        modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (dark) Color.White else Color(0xFF09090B)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "✔",
            color = if (dark) Color(0xFF09090B) else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
        )
    }
}
