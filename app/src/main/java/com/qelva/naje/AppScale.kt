package com.qelva.naje

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * In-app text scale. Multiplies the system font scale; it never replaces it.
 * Steps: 0.85, 1.0, 1.15, 1.3, 1.5. Stored under `text_scale` in the `naje` prefs.
 * `code_wrap` is stored here for the chat code blocks (consumed by 13c).
 */
object AppScale {
    val STEPS = floatArrayOf(0.85f, 1f, 1.15f, 1.3f, 1.5f)
    private const val DEFAULT = 1f

    var scale by mutableFloatStateOf(DEFAULT)
    var codeWrap by mutableStateOf(false)

    fun nearest(v: Float): Float {
        if (!v.isFinite()) return DEFAULT
        return STEPS.minBy { abs(it - v) }
    }

    fun indexOf(v: Float): Int {
        val n = nearest(v)
        val i = STEPS.indexOfFirst { it == n }
        return if (i < 0) 1 else i
    }

    /** systemFontScale * appScale. A non-positive system scale is treated as 1. */
    fun appliedFontScale(system: Float, app: Float = scale): Float {
        val sys = if (system.isFinite() && system > 0.01f) system else 1f
        val a = if (app.isFinite() && app > 0.01f) app else DEFAULT
        return sys * a
    }

    fun percent(v: Float = scale): Int = (nearest(v) * 100).roundToInt()

    fun hydrate(c: Context) {
        scale = Prefs.textScale(c)
        codeWrap = Prefs.codeWrap(c)
    }

    fun setStep(c: Context, index: Int) {
        val s = STEPS[index.coerceIn(0, STEPS.lastIndex)]
        if (scale != s) scale = s
        Prefs.setTextScale(c, s)
    }

    fun setCodeWrap(c: Context, v: Boolean) {
        codeWrap = v
        Prefs.setCodeWrap(c, v)
    }

    fun reset(c: Context, setTheme: (String) -> Unit) {
        setStep(c, indexOf(DEFAULT))
        setCodeWrap(c, false)
        setTheme("light")
    }
}
