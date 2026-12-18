package com.linktoqr.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebLinkTest {
    @Test
    fun fullLinksKeepTheirQueryAndFragment() {
        val url = "https://example.com:8443/a%20b?name=A%2BB&other=2#top"
        assertEquals(url, normalizeWebLink("  $url  "))
        assertEquals("HTTP://example.com/a", normalizeWebLink("HTTP://example.com/a"))
    }

    @Test
    fun bareDomainsGetHttps() {
        assertEquals("https://example.com:8443/path?q=1#view", normalizeWebLink("example.com:8443/path?q=1#view"))
        assertEquals("https://例え.テスト/メニュー", normalizeWebLink("例え.テスト/メニュー"))
        assertEquals("https://example.com", normalizeWebLink("//example.com"))
    }

    @Test
    fun invalidLinksAndNonWebSchemesAreRejected() {
        listOf("", "hello", "https://", "https://not a host", "javascript:alert(1)", "ftp://example.com",
            "https://example.com:65536", "https://example.com/%xx", "fake@example.com").forEach {
            assertNull(it, normalizeWebLink(it))
        }
        assertFalse(isWebLink("example.com"))
        assertFalse(isWebLink("intent://example.com"))
        assertTrue(isWebLink("https://example.com"))
        assertTrue(isWebLink("http://[::1]:8080"))
    }
}
