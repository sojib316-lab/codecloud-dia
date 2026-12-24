package com.example

import com.example.domain.model.SipAccount
import com.example.domain.model.SipTransport
import com.example.domain.model.SipUriFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SipUriFormatterTest {

    private val sampleAccount = SipAccount(
        id = 1L,
        displayName = "Work",
        username = "1001",
        domain = "pbx.example.com",
        port = 5060,
        transport = SipTransport.UDP
    )

    @Test
    fun `buildTargetSipUri appends account domain for extension`() {
        val uri = SipUriFormatter.buildTargetSipUri("1002", sampleAccount)
        assertEquals("sip:1002@pbx.example.com", uri)
    }

    @Test
    fun `buildTargetSipUri preserves explicit sip uri`() {
        val uri = SipUriFormatter.buildTargetSipUri("sip:alice@iptel.org", sampleAccount)
        assertEquals("sip:alice@iptel.org", uri)
    }

    @Test
    fun `buildTargetSipUri strips spaces and dashes from phone numbers`() {
        val uri = SipUriFormatter.buildTargetSipUri("+1 (555) 234-5678", sampleAccount)
        assertEquals("sip:+15552345678@pbx.example.com", uri)
    }

    @Test
    fun `buildTargetSipUri returns null when blank`() {
        assertNull(SipUriFormatter.buildTargetSipUri("   ", sampleAccount))
    }

    @Test
    fun `buildServerUri appends port and transport`() {
        val server = SipUriFormatter.buildServerUri("sip.example.com", 5061, SipTransport.TLS)
        assertEquals("sip:sip.example.com:5061;transport=tls", server)
    }

    @Test
    fun `extractDisplayNumber extracts user part`() {
        assertEquals("1002", SipUriFormatter.extractDisplayNumber("sip:1002@pbx.example.com;transport=tls"))
    }

    @Test
    fun `formatDuration formats mm ss and hh mm ss`() {
        assertEquals("00:05", SipUriFormatter.formatDuration(5))
        assertEquals("02:05", SipUriFormatter.formatDuration(125))
        assertEquals("01:01:05", SipUriFormatter.formatDuration(3665))
    }

    @Test
    fun `validateAccountInput validates fields properly`() {
        assertTrue(
            SipUriFormatter.validateAccountInput(
                username = "1001",
                password = "secret",
                domain = "sip.example.com",
                portText = "5061",
                expiresText = "600"
            ) is SipUriFormatter.ValidationResult.Valid
        )

        assertTrue(
            SipUriFormatter.validateAccountInput(
                username = "",
                password = "secret",
                domain = "sip.example.com",
                portText = "5060",
                expiresText = "600"
            ) is SipUriFormatter.ValidationResult.Error
        )

        assertTrue(
            SipUriFormatter.validateAccountInput(
                username = "1001",
                password = "secret",
                domain = "sip.example.com",
                portText = "99999",
                expiresText = "600"
            ) is SipUriFormatter.ValidationResult.Error
        )
    }
}
