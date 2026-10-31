package com.qelva.naje

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color

/**
 * App-wide press feedback, taken from the web (`.naje-primary-action:active { transform: scale(0.98) }`, `active:scale-95`).
 * The pressed element itself shrinks a touch and settles back — no overlay is painted, so nothing can bleed outside a
 * pill, chip or rounded card (the old Material ripple drew a dark rectangle on unclipped clickables).
 * Small targets (icons, chips) dip a bit more than wide rows/cards so the motion reads the same everywhere.
 */
object NajePress : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)
    override fun hashCode() = 7
    override fun equals(other: Any?) = other === this
}

private val Ease = CubicBezierEasing(0.16f, 1f, 0.3f, 1f) // the web's cubic-bezier(0.16, 1, 0.3, 1)

private class PressNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private val p = Animatable(0f)
    override fun onAttach() {
        coroutineScope.launch {
            var pressed = 0
            source.interactions.collect { i ->
                when (i) {
                    is PressInteraction.Press -> pressed++
                    is PressInteraction.Release, is PressInteraction.Cancel -> pressed = (pressed - 1).coerceAtLeast(0)
                }
                val target = if (pressed > 0) 1f else 0f
                launch { p.animateTo(target, tween(if (target == 1f) 90 else 220, easing = Ease)); }
                launch { while (p.isRunning) { invalidateDraw(); kotlinx.coroutines.delay(8) }; invalidateDraw() }
            }
        }
    }
    override fun ContentDrawScope.draw() {
        val v = p.value
        if (v <= 0.001f) { drawContent(); return }
        val small = size.minDimension < 64f * density
        val wide = size.width > 220f * density
        val depth = when { small -> 0.06f; wide -> 0.015f; else -> 0.03f }
        scale(1f - depth * v) {
            this@draw.drawContent()
            // soft light veil clipped to a rounded shape (pill for short targets) — never a dark sharp rectangle
            val r = minOf(size.height / 2f, 16f * density)
            drawRoundRect(Color(0xFF71717A).copy(alpha = 0.06f * v), cornerRadius = CornerRadius(r, r))
        }
    }
}
