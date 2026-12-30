package com.deniscerri.ytdl.ui.more.cookies

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebViewCookiesTest {
    @Test fun sameSiteRedirectKeepsAttributesAndDeduplicates() {
        val content = WebViewCookies.collect(
            "https://example.co.uk", "https://www.example.co.uk/watch",
            getInfo = { page ->
                buildList {
                    add("sid=a=b==; Domain=.example.co.uk; Path=/; Secure; HttpOnly; Expires=Tue, 01 Jan 2030 00:00:00 GMT")
                    if (page.endsWith("/watch")) add("local=yes; Domain=www.example.co.uk; Path=/watch")
                }
            },
            getHeader = { error("Unexpected fallback") }
        )
        assertEquals(listOf(
            ".example.co.uk\tTRUE\t/\tTRUE\t1893456000\tsid\ta=b==",
            "www.example.co.uk\tFALSE\t/watch\tFALSE\t0\tlocal\tyes"
        ), content!!.lines().filter { it.isNotEmpty() && !it.startsWith("#") })
    }

    @Test fun headerFallbackDoesNotIncludeUnrelatedLoginProvider() {
        val content = WebViewCookies.collect("https://example.co.uk", "https://other.co.uk",
            getInfo = { emptyList() },
            getHeader = {
                assertEquals("https://example.co.uk/", it)
                "sid=a=b; malformed; lang=zh"
            })
        assertEquals(listOf(
            "example.co.uk\tFALSE\t/\tTRUE\t0\tsid\ta=b",
            "example.co.uk\tFALSE\t/\tTRUE\t0\tlang\tzh"
        ), content!!.lines().filter { it.isNotEmpty() && !it.startsWith("#") })
    }

    @Test fun emptyValuesKeepTheSeventhField() {
        val content = WebViewCookies.collect("https://example.com", null,
            getInfo = { listOf("sid=ok", "empty=") }, getHeader = { null })
        assertEquals("example.com\tFALSE\t/\tFALSE\t0\tempty\t", content!!.lines()[2])
    }

    @Test fun missingCookiesDoNotProduceASuccessfulExport() {
        assertNull(WebViewCookies.collect("https://www.youtube.com", null, { emptyList() }, { null }))
    }
}
