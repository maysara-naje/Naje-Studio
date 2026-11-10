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

    fun set(b: Double?) { if (b != null && !b.isNaN()) value = b }

    suspend fun refresh() { runCatching { Backend.balance() }.onSuccess { set(it) } }

    /** Plain text for the drawer: two decimals, locale independent. */
    fun text(b: Double): String = "%.2f".format(java.util.Locale.US, b)
}
