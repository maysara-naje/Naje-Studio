package com.qelva.naje

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Findings [1] + [2]: pure deck image helpers (mime/bytes/ext/data fallback). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeckShareTest {
    @Test fun imageDataDecodesDataUrls() {
        val raw = byteArrayOf(1, 2, 3, 4, 5)
        val b64 = android.util.Base64.encodeToString(raw, android.util.Base64.NO_WRAP)
        val out = deckImageData("data:image/png;base64,$b64")
        assertTrue(out is ByteArray)
        assertArrayEquals(raw, out as ByteArray)
    }

    @Test fun imageDataPassesThroughRemoteUrls() {
        val u = "https://example.com/api/media-blob/abc"
        assertEquals(u, deckImageData(u))
    }

    @Test fun imageDataFallsBackOnBadBase64() {
        val u = "data:image/png;base64,!!!not-base64!!!"
        assertEquals(u, deckImageData(u))
    }

    @Test fun mimeParsing() {
        assertEquals("image/png", deckImageMime("data:image/png;base64,abcd"))
        assertEquals("image/jpeg", deckImageMime("data:image/jpeg;base64,abcd"))
        assertEquals("image/jpeg", deckImageMime("data:;base64,abcd"))
        assertEquals("image/jpeg", deckImageMime("https://example.com/x.jpg"))
    }

    @Test fun bytesRoundTripAndNulls() {
        val raw = "hello-deck".toByteArray()
        val b64 = android.util.Base64.encodeToString(raw, android.util.Base64.NO_WRAP)
        assertArrayEquals(raw, deckImageBytes("data:image/png;base64,$b64"))
        assertNull(deckImageBytes("data:image/png;base64,!!!"))
        assertNull(deckImageBytes("https://example.com/x.jpg"))
    }

    @Test fun extMapping() {
        assertEquals("png", deckImageExt("image/png"))
        assertEquals("jpeg", deckImageExt("image/jpeg"))
        assertEquals("svg", deckImageExt("image/svg+xml"))
        assertEquals("jpg", deckImageExt("application/octet-stream"))
        assertEquals("jpg", deckImageExt(""))
    }
}
