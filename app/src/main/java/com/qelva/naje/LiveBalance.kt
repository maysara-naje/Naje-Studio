package com.qelva.naje

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The one live balance (metering v3). Shown ONLY in the side drawer, as a plain number (no animation).
 * Fed by (1) `balance` / `newBalance` events on every stream (set silently, nothing is drawn in chat or studio screens) and
 * (2) a poll of GET /api/user/balance every 3 s while the drawer is open, plus one fetch on open.
 */
object LiveBalance {
    var value by mutableStateOf<Double?>(null)
        private set

    fun set(b: Double?) { if (b != null && b.isFinite()) value = b }

    /** Sign-out wipe so the next account never flashes the previous balance. */
    fun clear() { value = null }

    suspend fun refresh() { runCatching { Backend.balance() }.onSuccess { set(it) } }

    /** Plain text for the drawer (GC-060, matches BalanceTopDropdown): integers without decimals, fractions with 2 decimals, locale independent. */
    fun text(b: Double): String {
        if (!b.isFinite()) return "0"
        return if (b == kotlin.math.floor(b) && kotlin.math.abs(b) < 9e15) b.toLong().toString()
        else "%.2f".format(java.util.Locale.US, b)
    }

    /** Settings card label: one decimal for fractions. Locale independent (Latin digits), so it stays parseable with toDouble(). */
    fun shortText(b: Double): String {
        if (!b.isFinite()) return "0"
        return if (b == kotlin.math.floor(b) && kotlin.math.abs(b) < 9e15) b.toLong().toString()
        else "%.1f".format(java.util.Locale.US, b)
    }
}
