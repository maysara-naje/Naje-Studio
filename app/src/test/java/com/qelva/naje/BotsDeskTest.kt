package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** GatesPanel allowlist input must never accept `action:*` rules or malformed hosts. */
class BotsDeskTest {

    @Test
    fun actionRulesAreNeverAddableHosts() {
        assertNull(normalizeAllowlistHost("action:read_file"))
        assertNull(normalizeAllowlistHost("action:shell"))
        assertNull(normalizeAllowlistHost("ACTION:Delete_File"))
        assertNull(normalizeAllowlistHost("  action:read_file  "))
        assertNull(normalizeAllowlistHost("https://action:read_file/x"))
        assertNull(normalizeAllowlistHost("http://action:shell"))
    }

    @Test
    fun validHostsNormalizeToBareDomain() {
        assertEquals("example.com", normalizeAllowlistHost("example.com"))
        assertEquals("example.com", normalizeAllowlistHost("  https://example.com/path?q=1  "))
        assertEquals("example.com", normalizeAllowlistHost("http://example.com/a/b"))
        assertEquals("sub.example.co.uk", normalizeAllowlistHost("https://sub.example.co.uk/"))
        assertEquals("example.com:8080", normalizeAllowlistHost("example.com:8080"))
    }

    @Test
    fun malformedHostsAreRejected() {
        assertNull(normalizeAllowlistHost(""))
        assertNull(normalizeAllowlistHost("   "))
        assertNull(normalizeAllowlistHost("not a domain"))
        assertNull(normalizeAllowlistHost("example"))
        assertNull(normalizeAllowlistHost("localhost"))
        assertNull(normalizeAllowlistHost("http://"))
        assertNull(normalizeAllowlistHost("https:///path-only"))
    }
}
