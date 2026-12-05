package com.qelva.naje

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The one live balance (metering v3). Shown ONLY in the side drawer, as a plain number (no animation).
 * Fed by (1) `balance` / `newBalance` events on every stream (set silently, nothing is drawn in chat or studio screens) and
 * (2) one fetch when the drawer opens, refreshed on reopen only after [OPEN_TTL_MS].
 * Event-driven `set()` calls from billing side-effects keep it fresh between opens, so no polling loop.
 */
object LiveBalance {
    /** Minimum age of the last fetch before the drawer triggers another one (45 s). */
    const val OPEN_TTL_MS = 45_000L

    var value by mutableStateOf<Double?>(null)
        private set

    @Volatile var lastFetchMs: Long = 0L
        private set

    fun set(b: Double?) { if (b != null && b.isFinite()) value = b }

    /** Sign-out wipe so the next account never flashes the previous balance. */
    fun clear() { value = null }

    suspend fun refresh() { runCatching { Backend.balance() }.onSuccess { set(it); lastFetchMs = System.currentTimeMillis() } }

    /** Fetch once when missing, otherwise only when the last fetch is older than [OPEN_TTL_MS]. */
    suspend fun refreshIfStale(ttlMs: Long = OPEN_TTL_MS) {
        if (value == null || System.currentTimeMillis() - lastFetchMs >= ttlMs) refresh()
    }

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
