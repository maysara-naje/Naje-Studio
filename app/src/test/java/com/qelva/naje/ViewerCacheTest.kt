package com.qelva.naje

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Viewer cache keys must be collision-safe and case-sensitive; localCopy guards its inputs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ViewerCacheTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun cacheKeyIsStableHexAndCaseSensitive() {
        val a = cacheKeyForUrl("https://naje-ai.qelvaai.com/api/media/AbC123")
        val b = cacheKeyForUrl("https://naje-ai.qelvaai.com/api/media/AbC123")
        val lower = cacheKeyForUrl("https://naje-ai.qelvaai.com/api/media/abc123")
        val other = cacheKeyForUrl("https://naje-ai.qelvaai.com/api/media/ba21")
        assertEquals(32, a.length)
        assertTrue(a.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals(a, b)
        assertNotEquals(a, lower)
        assertNotEquals(a, other)
    }

    @Test fun localCopyPassesThroughFileUrls() {
        val src = java.io.File(ctx.cacheDir, "vtest.pdf").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val out = runBlocking { localCopy(ctx, "file://" + src.absolutePath) }
        assertEquals(src.absolutePath, out.absolutePath)
    }

    @Test(expected = IllegalArgumentException::class)
    fun localCopyRejectsNonHttpSchemes() {
        runBlocking { localCopy(ctx, "content://media/external/images/1") }
    }
}
