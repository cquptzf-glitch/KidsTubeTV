package dev.kidstubetv.proxy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemDnsResolverTest {
    @Test fun sanitizesHostDnsAndAppendsReliableFallbacks() {
        val result = SystemDnsResolver.normalizeDnsList(
            listOf("127.0.0.1", "0.0.0.0", "172.19.0.2", "192.168.1.1", "invalid")
        )
        assertEquals("192.168.1.1", result.first())
        assertFalse(result.contains("127.0.0.1"))
        assertFalse(result.contains("172.19.0.2"))
        assertTrue(result.contains("223.5.5.5"))
        assertTrue(result.size <= 4)
    }

    @Test fun providesFallbacksWhenHostDnsIsEmpty() {
        val result = SystemDnsResolver.normalizeDnsList(emptyList())
        assertEquals(SystemDnsResolver.FALLBACK_DNS, result)
    }
}
