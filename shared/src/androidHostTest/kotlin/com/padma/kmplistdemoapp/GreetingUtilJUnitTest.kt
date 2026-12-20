package com.padma.kmplistdemoapp

import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingUtilJUnitTest {

    @Test
    fun sayHello_includesName() {
        assertEquals("Hello, Padma!", sayHello("Padma"))
    }
}
