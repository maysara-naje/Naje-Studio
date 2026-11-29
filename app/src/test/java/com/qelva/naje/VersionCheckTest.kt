package com.qelva.naje

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionCheckTest {
    @Test fun comparesStoreVersionCodesWithoutOverflow() {
        assertTrue(VersionCheck.isNewer("220", "221"))
        assertFalse(VersionCheck.isNewer("221", "220"))
        assertFalse(VersionCheck.isNewer("220", "220"))
        assertTrue(VersionCheck.isNewer("220", "999999999999999999999999"))
    }

    @Test fun comparesDottedNamesByEachNumericPart() {
        assertTrue(VersionCheck.isNewer("2.0.0.20", "2.0.0.21"))
        assertTrue(VersionCheck.isNewer("2.0.0.20", "v2.0.1"))
        assertTrue(VersionCheck.isNewer("2.0.0.20", "2.0.0.20.1"))
        assertFalse(VersionCheck.isNewer("2.0.1", "2.0.0.20"))
        assertFalse(VersionCheck.isNewer("2.0.0.20", "2.0.0.20"))
    }

    @Test fun minimumSupportedUsesInstalledOlderThanMinimum() {
        assertTrue(VersionCheck.isNewer("2.0.0.19", "2.0.0.20"))
        assertFalse(VersionCheck.isNewer("2.0.0.20", "2.0.0.20"))
        assertFalse(VersionCheck.isNewer("2.0.0.21", "2.0.0.20"))
    }

    @Test fun missingOrMalformedVersionsFailClosed() {
        assertFalse(VersionCheck.isNewer(null, "221"))
        assertFalse(VersionCheck.isNewer("220", null))
        assertFalse(VersionCheck.isNewer("2.0.0.20", "unknown"))
        assertFalse(VersionCheck.numeric("٢٢١"))
    }
}
