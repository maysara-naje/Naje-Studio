package com.qelva.naje

import com.android.billingclient.api.BillingClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** android-GenControls-68 findings 8–10: no Billing hang, no state wipe on query failure, verified grants. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BillingFindingsTest {

    @Test
    fun connectAttemptIsBounded() {
        assertEquals(10_000L, Billing.CONNECT_TIMEOUT_MS)
    }

    @Test
    fun onlyOkQueriesMayTouchOwnedState() {
        assertTrue(Billing.purchasesQueryOk(BillingClient.BillingResponseCode.OK))
        assertFalse(Billing.purchasesQueryOk(BillingClient.BillingResponseCode.NETWORK_ERROR))
        assertFalse(Billing.purchasesQueryOk(BillingClient.BillingResponseCode.SERVICE_DISCONNECTED))
        assertFalse(Billing.purchasesQueryOk(BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE))
    }

    @Test
    fun errorPayloadNeverVerifies() {
        assertFalse(Billing.subscriptionVerifyOk(JSONObject().put("error", "invalid_token")))
        assertFalse(Billing.subscriptionVerifyOk(JSONObject().put("error", JSONObject().put("code", "invalid_token"))))
        assertFalse(Billing.subscriptionVerifyOk(JSONObject().put("status", "active").put("error", "invalid_token")))
    }

    @Test
    fun unknownStatusNeverVerifies() {
        assertFalse(Billing.subscriptionVerifyOk(JSONObject().put("status", "pending_review")))
    }

    @Test
    fun serverConfirmationVerifies() {
        assertTrue(Billing.subscriptionVerifyOk(JSONObject().put("status", "active").put("points_added", 0)))
        assertTrue(Billing.subscriptionVerifyOk(JSONObject().put("status", "credited").put("points_added", 100)))
        assertTrue(Billing.subscriptionVerifyOk(JSONObject().put("status", "already_credited")))
        assertTrue(Billing.subscriptionVerifyOk(JSONObject().put("success", true)))
        // Legacy-shaped empty success stays accepted (server 200 with no envelope).
        assertTrue(Billing.subscriptionVerifyOk(JSONObject()))
    }
}
