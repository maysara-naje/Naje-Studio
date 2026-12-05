package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Finding [1]: a started brief must survive an app restart so «start» can never bill twice. */
@RunWith(RobolectricTestRunner::class)
class BrandReadyTest {

    @Test
    fun readySnapshotPreservesStartedAndJobId() {
        val s = BrandSession("brand_test_started")
        val r = BrandFeed.Ready("ملخص الطلب", null)
        r.stale = true
        r.started = true
        r.jobId = "job_123"
        s.feed.add(r)

        val item = JSONObject(BrandStore.snapshot(s, emptyList(), emptyMap(), "job_123"))
            .optJSONArray("feed")!!.optJSONObject(0)

        assertEquals("r", item.optString("t"))
        assertTrue(item.optBoolean("stale"))
        assertTrue(item.optBoolean("started"))
        assertEquals("job_123", item.optString("jobId"))
    }

    @Test
    fun readyLoadRestoresStartedAndJobId() {
        val ctx = RuntimeEnvironment.getApplication()
        val s = BrandSession("brand_test_restore")
        val r = BrandFeed.Ready("ملخص", null)
        r.stale = true
        r.started = true
        r.jobId = "job_9"
        s.feed.add(r)
        BrandStore.write(ctx, "brand_test_restore", BrandStore.snapshot(s, emptyList(), emptyMap(), "job_9"))

        val loaded = BrandStore.load(ctx, "brand_test_restore")
        assertNotNull(loaded)
        val lr = loaded!!.feed.filterIsInstance<BrandFeed.Ready>().single()
        assertTrue(lr.stale)
        assertTrue(lr.started)
        assertEquals("job_9", lr.jobId)

        BrandStore.delete(ctx, "brand_test_restore")
    }

    @Test
    fun freshReadyStartsUnstartedWithoutJob() {
        val r = BrandFeed.Ready("s", null)
        assertFalse(r.started)
        assertNull(r.jobId)
    }
}
