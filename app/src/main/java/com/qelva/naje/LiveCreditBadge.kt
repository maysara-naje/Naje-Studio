package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

// Single private colour block (flat dark theme literals; swap for theme tokens once #66 lands).
private val CreditDarkPillBg = Color(0xFF2F2F2F)
private val CreditDarkPillBorder = Color(0xFF3A3A3A)
private val CreditDarkLabel = Color(0xFFAFAFAF)
private val CreditDarkNumber = Color(0xFFFFFFFF)
private val CreditDarkLowGold = Color(0xFFF5B700)

private val CreditLightPillBg = Color(0xFFF4F4F5)
private val CreditLightPillBorder = Color(0xFFE4E4E7)
private val CreditLightLabel = Color(0xFF71717A)
private val CreditLightNumber = Color(0xFF18181B)
private val CreditLightLowGold = Color(0xFFB45309)

private fun fmtCreditNumber(v: Double): String {
    val safe = if (v.isFinite() && v > 0.0) v else 0.0
    return String.format(Locale.US, "%.2f", safe)
}

/**
 * Compact flat credit pill for both voice-call screens.
 * Shows used + remaining points (2 decimals, Locale.US tabular digits), omitting the remaining
 * segment when the server does not supply a balance. Flat dark style only (no gradients/glow/glass/shadow).
 */
@Composable
fun LiveCreditBadge(
    used: Double,
    remaining: Double?,
    low: Boolean,
    modifier: Modifier = Modifier,
    en: Boolean = !Lang.rtl,
) {
    val dark = IsDark
    val pillBg = if (dark) CreditDarkPillBg else CreditLightPillBg
    val lowGold = if (dark) CreditDarkLowGold else CreditLightLowGold
    val borderColor = if (low) lowGold else if (dark) CreditDarkPillBorder else CreditLightPillBorder
    val labelColor = if (dark) CreditDarkLabel else CreditLightLabel
    val numberColor = if (low) lowGold else if (dark) CreditDarkNumber else CreditLightNumber

    val usedStr = fmtCreditNumber(used)
    val remStr = remaining?.takeIf { it.isFinite() }?.let(::fmtCreditNumber)
    val plain = liveCallCreditLine(used, remaining, low, en)
    val desc = if (low) "$plain, ${liveLowBalanceNoticeText(null, en)}" else plain

    val styled = buildAnnotatedString {
        val labelStyle = SpanStyle(color = labelColor, fontWeight = FontWeight.Medium)
        val numStyle = SpanStyle(color = numberColor, fontWeight = FontWeight.SemiBold)
        if (en) {
            withStyle(labelStyle) { append(Loc.en("Used ")) }
            withStyle(numStyle) { append(usedStr) }
            if (remStr != null) {
                withStyle(labelStyle) { append(Loc.en(" · Left ")) }
                withStyle(numStyle) { append(remStr) }
            }
            withStyle(labelStyle) { append(" pts") }
        } else {
            withStyle(labelStyle) { append("المستهلك ") }
            withStyle(numStyle) { append(usedStr) }
            if (remStr != null) {
                withStyle(labelStyle) { append(" · المتبقي ") }
                withStyle(numStyle) { append(remStr) }
            }
            withStyle(labelStyle) { append(" نقطة") }
        }
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(pillBg)
            .border(1.dp, borderColor, CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .semantics(mergeDescendants = true) { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = styled,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

/** Compact flat inline notice shown on `low_balance` (and zero-credit end), using gold accent only. */
@Composable
fun LiveLowBalanceNotice(
    secondsLeft: Int?,
    modifier: Modifier = Modifier,
    en: Boolean = !Lang.rtl,
) {
    val dark = IsDark
    val pillBg = if (dark) CreditDarkPillBg else CreditLightPillBg
    val lowGold = if (dark) CreditDarkLowGold else CreditLightLowGold
    val text = liveLowBalanceNoticeText(secondsLeft, en)

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(pillBg)
            .border(1.dp, lowGold, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = lowGold,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}
