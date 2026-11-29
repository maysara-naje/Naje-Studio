package com.qelva.naje

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Wide-screen frame without a WindowSizeClass dependency: the phone layout stays as-is below 600 dp,
 * and on a tablet/foldable the content column is centred at 720 dp so lines stay readable.
 */
object WideLayout {
    const val CONTENT_MAX_DP = 720
    const val WIDE_MIN_DP = 600

    @Composable
    fun WideColumn(modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
        BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            if (enabled && maxWidth >= WIDE_MIN_DP.dp) {
                Box(Modifier.widthIn(max = CONTENT_MAX_DP.dp).fillMaxWidth().fillMaxHeight()) { content() }
            } else {
                Box(Modifier.fillMaxSize()) { content() }
            }
        }
    }
}
