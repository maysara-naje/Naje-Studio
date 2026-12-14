package com.qelva.naje

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray

/** One-shot prefill handoff when opening Naje Build or Naje Brand from an in-chat router card. */
object StudioPrefill {
    var studioId by mutableStateOf<String?>(null)
        private set
    var prompt by mutableStateOf<String?>(null)
        private set
    var revision by mutableIntStateOf(0)
        private set

    fun offer(id: String, text: String) {
        studioId = id
        prompt = text.trim().take(500)
        revision++
    }

    /** True whenever a routed card requested a fresh session for [id] (even if prefill text is empty). */
    fun isPending(id: String): Boolean = studioId == id

    fun consume(id: String): String? {
        if (studioId != id) return null
        val value = prompt
        studioId = null
        prompt = null
        return value
    }
}

private fun rStr(resId: Int, ar: String, en: String): String =
    tr(resId).ifBlank { if (Lang.en) en else ar }

@Composable
fun NajeRouteCards(
    cards: List<NajeRouteCard>,
    onOpen: (NajeRouteCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = cards.filter { it.type in NajeRoute.CARD_TYPES }
        .filterNot { it.type == "naje_build" && !Caps.build }
        .take(2)
    if (visible.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        visible.forEach { card ->
            when (card.type) {
                "naje_telegram" -> NajeTelegramLinkCard()
                "naje_build" -> RouteStudioCard(
                    title = rStr(R.string.route_card_build_title, "ناجي بيلد", "Naje Build"),
                    subtitle = rStr(
                        R.string.route_card_build_subtitle,
                        "ابنِ موقعك أو تطبيقك مع معاينة حيّة ونشر",
                        "Build your site or app with live preview and publishing",
                    ),
                    action = rStr(R.string.route_card_build_action, "افتح ناجي بيلد", "Open Naje Build"),
                    icon = LuHammer,
                    onOpen = { onOpen(card) },
                )
                "naje_brand" -> RouteStudioCard(
                    title = rStr(R.string.route_card_brand_title, "ناجي براند", "Naje Brand"),
                    subtitle = rStr(
                        R.string.route_card_brand_subtitle,
                        "شعار وهوية بصرية وإعلانات",
                        "Logo, brand identity and ads",
                    ),
                    action = rStr(R.string.route_card_brand_action, "افتح ناجي براند", "Open Naje Brand"),
                    icon = Icons.Outlined.AutoAwesome,
                    onOpen = { onOpen(card) },
                )
                "naje_imagine", "naje_video", "naje_voice" -> {
                    val title = when (card.type) {
                        "naje_imagine" -> rStr(R.string.route_card_imagine_title, "ناجي تخيّل", "Naje Imagine")
                        "naje_video" -> rStr(R.string.route_card_video_title, "ناجي فيديو", "Naje Video")
                        else -> rStr(R.string.route_card_voice_title, "ناجي صوت", "Naje Voice")
                    }
                    val fallbackSub = when (card.type) {
                        "naje_imagine" -> rStr(R.string.route_card_imagine_subtitle, "أنشئ وعدّل الصور بدقة عالية", "Create and edit high-resolution images")
                        "naje_video" -> rStr(R.string.route_card_video_subtitle, "اصنع مقاطع فيديو من وصفك", "Create videos from your prompt")
                        else -> rStr(R.string.route_card_voice_subtitle, "حوّل نصك إلى صوت طبيعي", "Turn your text into natural audio")
                    }
                    val icon = when (card.type) {
                        "naje_imagine" -> Icons.Outlined.Image
                        "naje_video" -> Icons.Outlined.Movie
                        else -> Icons.Outlined.RecordVoiceOver
                    }
                    RouteStudioCard(
                        title = title,
                        subtitle = card.prefill.ifBlank { fallbackSub },
                        action = rStr(R.string.route_card_open, "افتح", "Open"),
                        icon = icon,
                        onOpen = { onOpen(card) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteStudioCard(
    title: String,
    subtitle: String,
    action: String,
    icon: ImageVector,
    onOpen: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val tileShape = RoundedCornerShape(11.dp)
    val btnShape = RoundedCornerShape(10.dp)
    val description = "$title. $subtitle. $action"
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColors = ButtonDefaults.buttonColors(
        containerColor = Ink,
        contentColor = MaterialTheme.colorScheme.background,
    )
    val flatElevation = ButtonDefaults.buttonElevation(
        defaultElevation = 0.dp,
        pressedElevation = 0.dp,
        focusedElevation = 0.dp,
        hoveredElevation = 0.dp,
        disabledElevation = 0.dp,
    )
    CompositionLocalProvider(
        LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl,
    ) {
        Column(
            Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(shape)
                .background(Tile)
                .border(1.dp, borderColor, shape)
                .clickable(role = Role.Button, onClickLabel = action, onClick = onOpen)
                .semantics { contentDescription = description; role = Role.Button }
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(tileShape)
                        .background(Field)
                        .border(1.dp, borderColor, tileShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painterResource(if (IsDark) R.drawable.naje_n_white else R.drawable.naje_n_black),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Icon(icon, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    title,
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                subtitle,
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Start,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onOpen,
                shape = btnShape,
                colors = primaryColors,
                elevation = flatElevation,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(action, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/**
 * Subtle muted chip line above handoff image/video/voice/file results and progress.
 * Tapping opens the existing MediaDock controls pre-set to the router's choices (in a temporary
 * GenSettings copy so user defaults are untouched) and re-runs via the existing regenerate path.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NajeRouteParamsChip(
    info: RouteTurnInfo,
    busy: Boolean,
    onRegenerate: (NajeRoute, String, JSONArray?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = info.route.paramsChipText(Lang.en) ?: return
    val editable = info.route.canEditParams() && info.prompt.isNotBlank()
    var openSheet by remember(info.route.turnId, label) { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val a11y = if (editable) {
        tr(R.string.route_params_a11y_edit, label).ifBlank {
            if (Lang.en) "Generation settings: $label. Tap to change" else "إعدادات التوليد: $label. اضغط للتغيير"
        }
    } else {
        tr(R.string.route_params_a11y_readonly, label).ifBlank {
            if (Lang.en) "Generation settings: $label" else "إعدادات التوليد: $label"
        }
    }
    CompositionLocalProvider(
        LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl,
    ) {
        Row(
            modifier = modifier
                .padding(bottom = 6.dp)
                .heightIn(min = if (editable) 36.dp else 28.dp)
                .clip(shape)
                .background(Field)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                .then(
                    if (editable && !busy) {
                        Modifier.clickable(
                            role = Role.Button,
                            onClickLabel = rStr(R.string.route_params_change, "تغيير الإعدادات", "Change settings"),
                            onClick = { openSheet = true },
                        )
                    } else Modifier,
                )
                .semantics {
                    contentDescription = a11y
                    if (editable) role = Role.Button
                }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (editable) {
                Icon(Icons.Outlined.Tune, contentDescription = null, tint = Muted, modifier = Modifier.size(14.dp))
            }
            Text(
                label,
                color = Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    if (openSheet && editable) {
        val kind = info.route.effectiveChatType()
        val tempSettings = remember(info.route) {
            GenSettings().also { info.route.applyToTempSettings(it) }
        }
        val flatElevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { openSheet = false },
            sheetState = sheetState,
            containerColor = Tile,
            tonalElevation = 0.dp,
            dragHandle = { NajeGrabber() },
        ) {
            CompositionLocalProvider(
                LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        rStr(R.string.route_params_change, "تغيير الإعدادات", "Change settings"),
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                    )
                    MediaDock(kind, tempSettings)
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { openSheet = false },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(rStr(R.string.route_params_cancel, "إلغاء", "Cancel"), color = Muted)
                        }
                        Button(
                            onClick = {
                                val updated = info.route.withUpdatedSettings(tempSettings)
                                openSheet = false
                                onRegenerate(updated, info.prompt, info.carriedFiles)
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Ink,
                                contentColor = MaterialTheme.colorScheme.background,
                            ),
                            elevation = flatElevation,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                rStr(
                                    R.string.route_params_regenerate,
                                    "إعادة التوليد بهذه الإعدادات",
                                    "Regenerate with these settings",
                                ),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NajeRouteCardsArabicDarkPreview() {
    val prevLang = Lang.en
    val prevBuild = Caps.build
    Lang.en = false
    Caps.build = true
    MaterialTheme(colorScheme = DarkC) {
        Column(
            Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NajeRouteParamsChip(
                info = RouteTurnInfo(
                    route = NajeRoute(
                        v = 1, turnId = "rt_prev", intent = "image", confidence = 0.95,
                        source = "router", handoff = true, needsSearch = false, thinking = null,
                        asksCapabilities = false,
                        image = RouteImage("generate", "ultra", "4K", "16:9", false, 1),
                        video = null, voice = null, file = null, cards = emptyList(),
                    ),
                    prompt = "صورة غروب على البحر",
                ),
                busy = false,
                onRegenerate = { _, _, _ -> },
            )
            NajeRouteCards(
                cards = listOf(
                    NajeRouteCard("naje_build", "بدي موقع لمطعم شاورما", "card_1"),
                    NajeRouteCard("naje_brand", "بدي لوغو لمحل القهوة", "card_2"),
                ),
                onOpen = {},
            )
        }
    }
    Lang.en = prevLang
    Caps.build = prevBuild
}

@Composable
internal fun NajeRouteCardsEnglishLightPreview() {
    val prevLang = Lang.en
    val prevBuild = Caps.build
    Lang.en = true
    Caps.build = true
    MaterialTheme(colorScheme = LightC) {
        Column(
            Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NajeRouteParamsChip(
                info = RouteTurnInfo(
                    route = NajeRoute(
                        v = 1, turnId = "rt_prev_en", intent = "video", confidence = 0.92,
                        source = "router", handoff = true, needsSearch = false, thinking = null,
                        asksCapabilities = false,
                        image = null,
                        video = RouteVideo("pro", 10, "1080p", "16:9"),
                        voice = null, file = null, cards = emptyList(),
                    ),
                    prompt = "A cinematic sunset over the sea",
                ),
                busy = false,
                onRegenerate = { _, _, _ -> },
            )
            NajeRouteCards(
                cards = listOf(
                    NajeRouteCard("naje_build", "Build a portfolio website", "card_1"),
                    NajeRouteCard("naje_brand", "Design a logo for my cafe", "card_2"),
                ),
                onOpen = {},
            )
        }
    }
    Lang.en = prevLang
    Caps.build = prevBuild
}
