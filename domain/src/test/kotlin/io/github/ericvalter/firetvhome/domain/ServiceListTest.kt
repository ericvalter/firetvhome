package io.github.ericvalter.firetvhome.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceListTest {
    @Test
    fun `liga e desliga sem mexer nos outros servicos`() {
        val on = ServiceList.with("a/.A:b/.B", "nosso/.S")
        assertEquals("a/.A:b/.B:nosso/.S", on)
        assertEquals(on, ServiceList.with(on, "nosso/.S"))
        assertTrue(ServiceList.contains(on, "nosso/.S"))
        assertEquals("a/.A:b/.B", ServiceList.without(on, "nosso/.S"))
    }

    @Test
    fun `lista vazia ou ausente`() {
        assertEquals("nosso/.S", ServiceList.with(null, "nosso/.S"))
        assertEquals("", ServiceList.without("nosso/.S", "nosso/.S"))
        assertFalse(ServiceList.contains("", "nosso/.S"))
    }
}
