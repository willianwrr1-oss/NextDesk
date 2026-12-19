package com.nextdesk.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingTest {
    @Test fun morning() = assertEquals("Bom dia", greetingFor(8))
    @Test fun afternoon() = assertEquals("Boa tarde", greetingFor(15))
    @Test fun evening() = assertEquals("Boa noite", greetingFor(21))
    @Test fun dawn() = assertEquals("Boa noite", greetingFor(3))
    @Test fun boundaries() {
        assertEquals("Bom dia", greetingFor(5))
        assertEquals("Boa tarde", greetingFor(12))
        assertEquals("Boa noite", greetingFor(18))
    }
}
