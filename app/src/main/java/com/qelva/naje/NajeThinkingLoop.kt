package com.qelva.naje

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/**
 * حلقة التفكير تحت «Thinking» في الدردشة النصية: أيقونة التفكير الجديدة
 * حسب الثيم، زي ما هي على الواجهة بلا بطاقة ولا خلفية سوداء (كانت قبلًا
 * داخل صندوق أسود مدوّر). التنفيذ كله في [NajeLoader].
 */
@Composable
internal fun NajeThinkingLoop(size: Dp, modifier: Modifier = Modifier, stillOverride: Boolean = false) {
    NajeLoader(modifier = modifier.size(size), stillOverride = stillOverride)
}
