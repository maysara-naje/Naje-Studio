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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AppearancePrefsTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun reset() {
        ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).edit().clear().commit()
        AppScale.scale = 1f
        AppScale.codeWrap = false
        AppLock.sessionUnlocked = false
        AppLock.pendingEnable = false
        AppLock.hydrate(ctx)
        PrivacyControls.hydrate(ctx)
    }

    @Test fun textScaleStepsMultiplySystemAndSurviveRestart() {
        assertEquals(0.85f, AppScale.nearest(0.5f))
        assertEquals(1f, AppScale.nearest(1.02f))
        assertEquals(1.15f, AppScale.nearest(1.12f))
        assertEquals(1.3f, AppScale.nearest(1.28f))
        assertEquals(1.5f, AppScale.nearest(9f))
        assertEquals(1.95f, AppScale.appliedFontScale(1.3f, 1.5f), 0.001f)
        assertEquals(1.5f, AppScale.appliedFontScale(0f, 1.5f), 0.001f)
        AppScale.setStep(ctx, 4)
        assertEquals(1.5f, AppScale.scale)
        AppScale.scale = 1f
        AppScale.hydrate(ctx)
        assertEquals(1.5f, AppScale.scale)
        assertEquals(1.5f, Prefs.textScale(ctx))
    }

    @Test fun codeWrapAndMemoryStayLocal() {
        assertFalse(AppScale.codeWrap)
        assertTrue(PrivacyControls.memoryOn)
        AppScale.setCodeWrap(ctx, true)
        PrivacyControls.setMemory(ctx, false)
        AppScale.hydrate(ctx)
        PrivacyControls.hydrate(ctx)
        assertTrue(Prefs.codeWrap(ctx))
        assertFalse(Prefs.najeMemory(ctx))
    }

    @Test fun appLockRelocksAfterAMinuteAndNotOnRotation() {
        assertFalse(Prefs.appLock(ctx))
        assertFalse(AppLock.showCover(false))
        assertTrue(AppLock.shouldRelock(true, false, 0L, 10_000L))
        assertFalse(AppLock.shouldRelock(false, false, 0L, 10_000L))
        assertFalse(AppLock.shouldRelock(true, true, 1_000L, 61_000L))
        assertTrue(AppLock.shouldRelock(true, true, 1_000L, 61_001L))
        assertFalse(AppLock.shouldRelock(true, true, 0L, 99_000L))
        AppLock.pendingEnable = true
        AppLock.onAuthResult(true)
        assertTrue(Prefs.appLock(ctx))
        assertFalse(AppLock.showCover(false))
        AppLock.sessionUnlocked = false
        assertTrue(AppLock.showCover(false))
        assertFalse(AppLock.showCover(true))
    }

    @Test fun languageResolveSystemDefaultTenLanguages() {
        // New contract: preference is system + ten languages; system mode picks
        // the first supported device language, unsupported -> English.
        assertEquals("fr", AppLocale.resolve("system", listOf("fr-CA")))
        assertEquals("es", AppLocale.resolve("system", listOf("es-419")))
        assertEquals("de", AppLocale.resolve("system", listOf("de-DE", "tr")))
        assertEquals("pt", AppLocale.resolve("system", listOf("pt-BR")))
        assertEquals("zh", AppLocale.resolve("system", listOf("zh-CN")))
        assertEquals("en", AppLocale.resolve("system", listOf("zh-TW")))
        assertEquals("en", AppLocale.resolve("system", listOf("ko-KR")))
        assertEquals("ar", AppLocale.resolve("ar", listOf("fr-FR")))
        L10n.apply(ctx, "en")
        assertTrue(Lang.en)
        assertFalse(Lang.rtl)
        L10n.set(ctx, "ar")
        assertFalse(Lang.en)
        assertTrue(Lang.rtl)
        assertEquals("ar", L10n.code(ctx))
        L10n.set(ctx, "system")
        assertEquals("system", L10n.preference(ctx))
    }

    @Test fun clearSharedCacheReportsFreedBytes() {
        val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
        File(dir, "a.bin").writeBytes(ByteArray(256 * 1024))
        val freed = PrivacyControls.clearLocal(ctx)
        assertTrue(freed >= 256 * 1024)
        assertFalse(File(ctx.cacheDir, "shared/a.bin").exists())
    }
}
