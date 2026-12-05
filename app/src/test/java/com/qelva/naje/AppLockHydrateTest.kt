package com.qelva.naje

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AppLockHydrateTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun reset() {
        ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).edit().clear().commit()
        AppLock.sessionUnlocked = false
        AppLock.pendingEnable = false
        AppLock.hydrate(ctx)
    }

    @Test fun hydrateWithLockEnabledStartsLocked() {
        Prefs.setAppLock(ctx, true)
        AppLock.sessionUnlocked = false
        AppLock.hydrate(ctx)
        assertTrue(AppLock.enabled)
        assertTrue(AppLock.locked)
        assertFalse(AppLock.sessionUnlocked)
        assertTrue(AppLock.showCover(false))
        assertFalse(AppLock.showCover(true))
    }

    @Test fun hydrateWithLockDisabledLeavesSessionOpen() {
        Prefs.setAppLock(ctx, false)
        AppLock.hydrate(ctx)
        assertFalse(AppLock.enabled)
        assertFalse(AppLock.locked)
        assertTrue(AppLock.sessionUnlocked)
        assertFalse(AppLock.showCover(false))
    }

    @Test fun rehydrateKeepsLiveUnlockedSessionSoRotationDoesNotRelock() {
        Prefs.setAppLock(ctx, true)
        AppLock.sessionUnlocked = false
        AppLock.hydrate(ctx)
        assertTrue(AppLock.showCover(false))
        // User unlocks, then the activity is recreated (rotation): hydrate runs again
        // while the session is live in this process. It must not relock.
        AppLock.markUnlocked()
        assertFalse(AppLock.showCover(false))
        AppLock.hydrate(ctx)
        assertTrue(AppLock.sessionUnlocked)
        assertFalse(AppLock.showCover(false))
    }

    @Test fun disablingLockOpensSession() {
        Prefs.setAppLock(ctx, true)
        AppLock.sessionUnlocked = false
        AppLock.hydrate(ctx)
        assertTrue(AppLock.showCover(false))
        AppLock.setEnabled(ctx, false)
        assertFalse(AppLock.showCover(false))
    }
}
