package com.tkleisas.readpdf.feature.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalLinkPolicyTest {

    @Test
    fun `web and mail links are supported case insensitively`() {
        assertTrue(ExternalLinkPolicy.isSupported("http"))
        assertTrue(ExternalLinkPolicy.isSupported("HTTPS"))
        assertTrue(ExternalLinkPolicy.isSupported("MailTo"))
    }

    @Test
    fun `local and executable schemes are not supported`() {
        assertFalse(ExternalLinkPolicy.isSupported("file"))
        assertFalse(ExternalLinkPolicy.isSupported("content"))
        assertFalse(ExternalLinkPolicy.isSupported("javascript"))
        assertFalse(ExternalLinkPolicy.isSupported("intent"))
        assertFalse(ExternalLinkPolicy.isSupported(null))
    }
}
