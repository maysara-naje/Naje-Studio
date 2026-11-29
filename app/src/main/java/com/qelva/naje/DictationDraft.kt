package com.qelva.naje

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Keeps an unfinished dictation recoverable: the transcript stays in the composer and this chip
 * offers «تابع» / «تجاهل», plus «إعادة المحاولة» after an error. Nothing is sent automatically.
 */
@Composable
fun DictationDraftChip(dictation: NajeDictationState, modifier: Modifier = Modifier) {
    val draft = dictation.draft
    val error = dictation.error
    AnimatedVisibility(
        draft != null || error != null,
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        val shape = RoundedCornerShape(14.dp)
        Column(
            Modifier.fillMaxWidth().clip(shape).background(Raised).border(1.dp, Line, shape).padding(start = 12.dp, end = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                    Text(
                        tr(R.string.cp_dictation_draft),
                        color = Ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    draft?.let {
                        Text(
                            it.replace('\n', ' ').take(90),
                            color = Muted,
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                    if (error != null && draft == null) {
                        Text(error, color = Muted, fontSize = 11.sp, maxLines = 1)
                    }
                }
                if (draft != null) {
                    TextButton({ dictation.resumeDraft() }) { Text(tr(R.string.cp_continue), color = Ink, fontSize = 12.sp) }
                }
                if (error != null) {
                    TextButton({ dictation.retry() }) { Text(tr(R.string.cp_retry), color = Ink, fontSize = 12.sp) }
                }
                TextButton({ dictation.dismissDraft() }) { Text(tr(R.string.cp_ignore), color = Muted, fontSize = 12.sp) }
            }
        }
    }
}
