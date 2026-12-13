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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object StudioPrefill {
    var studioId by androidx.compose.runtime.mutableStateOf<String?>(null)
        private set
    var prompt by androidx.compose.runtime.mutableStateOf<String?>(null)
        private set
    var revision by androidx.compose.runtime.mutableIntStateOf(0)
        private set

    fun offer(id: String, text: String) {
        studioId = id
        prompt = text.trim().take(500)
        revision++
    }

    fun isPending(id: String): Boolean = studioId == id && !prompt.isNullOrBlank()

    fun consume(id: String): String? {
        if (studioId != id) return null
        val value = prompt
        studioId = null
        prompt = null
        return value
    }
}

@Composable
fun NajeRouteCards(
    cards: List<NajeRouteCard>,
    onOpen: (NajeRouteCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cards.take(2).forEach { card ->
            when (card.type) {
                "naje_telegram" -> NajeTelegramLinkCard()
                "naje_build" -> RouteStudioCard(
                    card = card,
                    title = if (Lang.en) "Naje Build" else "ناجي بيلد",
                    subtitle = if (Lang.en) "Build your site or app with live preview and publishing" else "ابنِ موقعك أو تطبيقك مع معاينة حيّة ونشر",
                    action = if (Lang.en) "Open Naje Build" else "افتح ناجي بيلد",
                    icon = LuHammer,
                    onOpen = { onOpen(card) },
                )
                "naje_brand" -> RouteStudioCard(
                    card = card,
                    title = if (Lang.en) "Naje Brand" else "ناجي براند",
                    subtitle = if (Lang.en) "Logos, brand identity and ads" else "شعار وهوية بصرية وإعلانات",
                    action = if (Lang.en) "Open Naje Brand" else "افتح ناجي براند",
                    icon = Icons.Outlined.AutoAwesome,
                    onOpen = { onOpen(card) },
                )
                "naje_imagine", "naje_video", "naje_voice" -> RouteStudioCard(
                    card = card,
                    title = when (card.type) {
                        "naje_imagine" -> if (Lang.en) "Naje Imagine" else "ناجي تخيّل"
                        "naje_video" -> if (Lang.en) "Naje Video" else "ناجي فيديو"
                        else -> if (Lang.en) "Naje Voice" else "ناجي صوت"
                    },
                    subtitle = card.prefill,
                    action = if (Lang.en) "Open" else "افتح",
                    icon = Icons.Outlined.AutoAwesome,
                    onOpen = { onOpen(card) },
                )
            }
        }
    }
}

@Composable
private fun RouteStudioCard(
    card: NajeRouteCard,
    title: String,
    subtitle: String,
    action: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onOpen: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val description = "$title. $subtitle. $action"
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides
            if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl,
    ) {
        Column(
            Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(vertical = 4.dp).clip(shape)
                .background(Tile).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                .clickable(role = Role.Button, onClickLabel = action, onClick = onOpen)
                .semantics { contentDescription = description; role = Role.Button }
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(11.dp))
                        .background(Field).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.size(25.dp))
                }
                Spacer(Modifier.width(10.dp))
                Icon(icon, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                subtitle, color = Muted, fontSize = 12.sp, textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Spacer(Modifier.height(6.dp))
            Button(onClick = onOpen, modifier = Modifier.height(48.dp)) { Text(action) }
        }
    }
}
