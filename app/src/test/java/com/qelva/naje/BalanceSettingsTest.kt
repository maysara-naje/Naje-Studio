package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// org.json comes from the Android stub jar in plain JVM unit tests: JSONObject throws
// "not mocked", BalanceSettingsParse.runCatching swallows it and returns null. Robolectric
// gives the real implementation, like every other test in this module.
@RunWith(RobolectricTestRunner::class)
class BalanceSettingsTest {
    @Test fun parsesServerView() {
        val v = BalanceSettingsParse.parse(
            """{"balance":60,"freeBalance":10,"extraBalance":50,"autoRechargeEnabled":true,
                "autoRechargeThresholdPoints":10,"autoRechargeTopupId":"topup20","autoRechargeDue":true,
                "monthlySpendLimitPoints":100,"monthSpentPoints":35,"monthlyLimitRemainingPoints":65}""",
        )!!
        assertEquals(50.0, v.extraBalance, 0.001)
        assertEquals(10.0, v.freeBalance, 0.001)
        assertTrue(v.autoRechargeEnabled && v.autoRechargeDue)
        assertEquals("topup20", v.autoRechargeTopupId)
        assertEquals(65.0, v.monthlyLimitRemainingPoints!!, 0.001)
    }

    @Test fun defaultsAndGarbage() {
        val v = BalanceSettingsParse.parse("""{"balance":10,"extraBalance":0,"monthlyLimitRemainingPoints":null}""")!!
        assertEquals(false, v.autoRechargeEnabled)
        assertEquals(0.0, v.monthlySpendLimitPoints, 0.001)
        assertNull(v.monthlyLimitRemainingPoints)
        assertNull(BalanceSettingsParse.parse(null))
        assertNull(BalanceSettingsParse.parse(""))
        assertNull(BalanceSettingsParse.parse("""{"error":"server_error"}"""))
    }
}
