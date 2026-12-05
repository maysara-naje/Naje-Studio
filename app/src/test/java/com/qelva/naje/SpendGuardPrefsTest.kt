package com.qelva.naje

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** dec3-fix/android-Skills-84 [2]: save/load must stay symmetric (cap + auto flag). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SpendGuardPrefsTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun reset() {
        ctx.getSharedPreferences("spend_" + (Backend.uid ?: "anon"), 0).edit().clear().commit()
        SpendGuard.autoAllow = true
        SpendGuard.cap = 0
    }

    @Test fun loadDefaultsToAutoAllowAndNoCap() {
        SpendGuard.load(ctx)
        assertTrue(SpendGuard.autoAllow)
        assertEquals(0, SpendGuard.cap)
    }

    @Test fun saveRoundTripsCapAndAutoFlag() {
        SpendGuard.autoAllow = false
        SpendGuard.cap = 7
        SpendGuard.save(ctx)
        SpendGuard.autoAllow = true
        SpendGuard.cap = 0
        SpendGuard.load(ctx)
        assertFalse(SpendGuard.autoAllow)
        assertEquals(7, SpendGuard.cap)
    }
}
