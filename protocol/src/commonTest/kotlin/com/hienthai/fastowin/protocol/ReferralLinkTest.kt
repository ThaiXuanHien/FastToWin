package com.hienthai.fastowin.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReferralLinkTest {
    @Test
    fun `codes are normalised and links in every shape yield the code`() {
        assertEquals("AB12CD34EF", normalizeReferralCode(" ab12cd34ef "))
        assertNull(normalizeReferralCode("AB-12"))
        assertNull(normalizeReferralCode("ABC"))
        assertEquals("https://fasttowin.xyz/invite/AB12CD34EF", referralShareLink("AB12CD34EF"))
        listOf(
            "https://fasttowin.xyz/invite/ab12cd34ef",
            "https://fasttowin.xyz/invite/AB12CD34EF?utm_source=share#top",
            "HTTPS://WWW.FASTTOWIN.XYZ/invite/AB12CD34EF/",
            "fasttowin://invite/AB12CD34EF",
            "invite_AB12CD34EF&utm_medium=organic",
        ).forEach { assertEquals("AB12CD34EF", parseReferralLink(it), it) }
        listOf("https://evil.example/invite/AB12CD34EF", "fasttowin://room/AB12CD34EF", "invite_", "utm_source=google-play")
            .forEach { assertNull(parseReferralLink(it), it) }
    }
}
