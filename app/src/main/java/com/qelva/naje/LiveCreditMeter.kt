package com.qelva.naje

import org.json.JSONObject
import java.util.Locale
import kotlin.math.round

/** Default remaining-balance threshold (points) below which the turn-based call badge shows its low state. */
internal const val LIVE_LOW_BALANCE_THRESHOLD = 0.5

/** Parses a finite JSON number (or numeric string) without treating JSON null/NaN/Infinity as valid. */
internal fun JSONObject.optLiveDouble(key: String): Double? {
    if (!has(key) || isNull(key)) return null
    val raw = opt(key) ?: return null
    if (raw == JSONObject.NULL) return null
    val value = when (raw) {
        is Number -> raw.toDouble()
        is String -> raw.trim().toDoubleOrNull()
        else -> null
    }
    return value?.takeIf { it.isFinite() }
}

/** Parses a non-negative integer field (rounded from finite JSON numbers), or null if absent/invalid. */
internal fun JSONObject.optLiveInt(key: String): Int? {
    val d = optLiveDouble(key) ?: return null
    if (d < 0.0) return null
    return round(d).toInt()
}

/** Parsed `/api/live` `meter` frame; new fields (`balance_points`, `points_per_minute`) are optional. */
internal data class LiveMeterFrame(
    val seconds: Int,
    val points: Double,
    val balancePoints: Double?,
    val pointsPerMinute: Double?,
)

internal fun parseLiveMeterFrame(
    j: JSONObject,
    fallbackSeconds: Int = 0,
    fallbackPoints: Double = 0.0,
): LiveMeterFrame = LiveMeterFrame(
    seconds = j.optLiveInt("seconds") ?: fallbackSeconds.coerceAtLeast(0),
    points = j.optLiveDouble("points")?.coerceAtLeast(0.0) ?: fallbackPoints.coerceAtLeast(0.0),
    balancePoints = j.optLiveDouble("balance_points")?.coerceAtLeast(0.0),
    pointsPerMinute = j.optLiveDouble("points_per_minute")?.takeIf { it >= 0.0 },
)

/** Parsed `/api/live` `low_balance` frame; `seconds_left` and `balance_points` are optional. */
internal data class LiveLowBalanceFrame(
    val secondsLeft: Int?,
    val balancePoints: Double?,
)

internal fun parseLiveLowBalanceFrame(j: JSONObject): LiveLowBalanceFrame = LiveLowBalanceFrame(
    secondsLeft = j.optLiveInt("seconds_left"),
    balancePoints = j.optLiveDouble("balance_points")?.coerceAtLeast(0.0),
)

/** True when `/api/live` signals a graceful call end due to zero credit. */
internal fun liveIsInsufficientEndingFrame(j: JSONObject): Boolean =
    j.optStr("type") == "ending" && j.optStr("reason").equals(Insufficient.CODE, ignoreCase = true)

/** Inline one-time low-credit notice for both voice-call screens (AR/EN, Locale.US digits). */
internal fun liveLowBalanceNoticeText(secondsLeft: Int?, en: Boolean): String {
    val base = Loc.pick("رصيدك قارب على النفاد", "Your credit is almost out", en)
    if (secondsLeft == null || secondsLeft < 0) return base
    val sec = String.format(Locale.US, "%d", secondsLeft)
    return Loc.pick("$base · ≈ $sec ث", "$base · ≈ ${sec}s left", en)
}

/** Credit state tracked across turns inside [NajeLiveCallOverlay]. */
internal data class LiveTurnCreditState(
    val usedThisCall: Double = 0.0,
    val remaining: Double? = null,
    val low: Boolean = false,
)

internal fun initialLiveTurnCreditState(
    initialBalance: Double?,
    lowThreshold: Double = LIVE_LOW_BALANCE_THRESHOLD,
): LiveTurnCreditState {
    val bal = initialBalance?.takeIf { it.isFinite() }?.coerceAtLeast(0.0)
    return LiveTurnCreditState(
        usedThisCall = 0.0,
        remaining = bal,
        low = bal != null && bal <= lowThreshold,
    )
}

/**
 * Computes points charged for one `/api/naje-live-turn` response:
 * prefers explicit `chargedPoints`, falling back to `previousBalance - newBalance` clamped to `>= 0`.
 */
internal fun liveTurnChargedDelta(
    chargedPoints: Double?,
    previousBalance: Double?,
    newBalance: Double?,
): Double {
    if (chargedPoints != null && chargedPoints.isFinite() && chargedPoints >= 0.0) {
        return chargedPoints
    }
    if (previousBalance != null && previousBalance.isFinite() &&
        newBalance != null && newBalance.isFinite()
    ) {
        return (previousBalance - newBalance).coerceAtLeast(0.0)
    }
    return 0.0
}

/** Updates turn-based call credit state from pre-parsed fields (pure JVM, testable without Robolectric). */
internal fun applyLiveTurnCreditValues(
    current: LiveTurnCreditState,
    chargedPoints: Double?,
    newBalance: Double?,
    serverLow: Boolean = false,
    lowThreshold: Double = LIVE_LOW_BALANCE_THRESHOLD,
): LiveTurnCreditState {
    val safeBal = newBalance?.takeIf { it.isFinite() }?.coerceAtLeast(0.0)
    val delta = liveTurnChargedDelta(chargedPoints, current.remaining, safeBal)
    val nextUsed = (current.usedThisCall + delta).coerceAtLeast(0.0)
    val isLow = serverLow || (safeBal != null && safeBal <= lowThreshold)
    return LiveTurnCreditState(
        usedThisCall = nextUsed,
        remaining = safeBal,
        low = isLow,
    )
}

/** Updates turn-based call credit state from `/api/naje-live-turn` JSON (all new fields optional). */
internal fun applyLiveTurnCredit(
    current: LiveTurnCreditState,
    response: JSONObject,
    lowThreshold: Double = LIVE_LOW_BALANCE_THRESHOLD,
): LiveTurnCreditState = applyLiveTurnCreditValues(
    current = current,
    chargedPoints = response.optLiveDouble("chargedPoints"),
    newBalance = response.optLiveDouble("newBalance"),
    serverLow = response.optBoolean("lowBalance", false) || response.optBoolean("low_balance", false),
    lowThreshold = lowThreshold,
)

/** Decision returned for a `/api/naje-live-turn` failure: 402/insufficient ends gracefully with plans sheet. */
internal data class LiveTurnErrorDecision(
    val endGracefullyWithPlans: Boolean,
    val shouldShowToast: Boolean,
    val insufficient: Insufficient?,
    val updatedCredit: LiveTurnCreditState,
)

internal fun decideLiveTurnErrorAction(
    e: Throwable,
    currentCredit: LiveTurnCreditState,
): LiveTurnErrorDecision {
    if (!liveCallIsPaywallError(e)) {
        return LiveTurnErrorDecision(
            endGracefullyWithPlans = false,
            shouldShowToast = true,
            insufficient = null,
            updatedCredit = currentCredit,
        )
    }
    val ins = (e as? ApiError)?.insufficient
    val nextRem = ins?.balance?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: currentCredit.remaining
    return LiveTurnErrorDecision(
        endGracefullyWithPlans = true,
        shouldShowToast = false,
        insufficient = ins,
        updatedCredit = currentCredit.copy(remaining = nextRem, low = true),
    )
}
