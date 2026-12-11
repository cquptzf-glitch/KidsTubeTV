package dev.kidstubetv.proxy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogBufferTest {
    @Test fun redactsSensitiveTokensAndPasswords() {
        CoreLogBuffer.clear()
        CoreLogBuffer.record("SUB", "GET https://sub.example.com/api?token=secret123&password=abc")
        val lines = CoreLogBuffer.snapshot(5)
        assertTrue(lines.isNotEmpty())
        assertFalse(lines.first().contains("secret123"))
        assertFalse(lines.first().contains("abc"))
        assertTrue(lines.first().contains("[REDACTED]"))
    }
}
