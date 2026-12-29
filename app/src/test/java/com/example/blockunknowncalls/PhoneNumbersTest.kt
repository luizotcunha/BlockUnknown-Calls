package com.example.blockunknowncalls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumbersTest {

    @Test
    fun `extrai DDD de todos os formatos`() {
        listOf(
            "+55 11 98765-4321", "5511987654321", "005511987654321", "11987654321",
            "011987654321", "01511987654321", "+551133334444", "1133334444",
            "01133334444", "0151133334444", "(11) 98765-4321"
        ).forEach { assertEquals(it, "11", PhoneNumbers.ddd(it)) }
    }

    @Test
    fun `DDD 55 nao se confunde com o DDI`() {
        assertEquals("55", PhoneNumbers.ddd("55987654321"))
        assertEquals("55", PhoneNumbers.ddd("5533334444"))
        assertEquals("55", PhoneNumbers.ddd("+5555987654321"))
    }

    @Test
    fun `sem DDD identificavel`() {
        listOf(
            "", "190", "10315", "987654321", "33334444", "40041234",
            "08001234567", "03031234567", "+12125551234", "+351912345678", "20987654321"
        ).forEach { assertNull(it, PhoneNumbers.ddd(it)) }
    }

    @Test
    fun `mesmo numero em formatos diferentes`() {
        assertTrue(PhoneNumbers.sameNumber("+5511987654321", "01511987654321"))
        assertTrue(PhoneNumbers.sameNumber("1187654321", "+5511987654321")) // sem o 9º dígito
        assertTrue(PhoneNumbers.sameNumber("98765-4321", "+5511987654321")) // salvo sem DDD
        assertTrue(PhoneNumbers.sameNumber("190", "190"))
    }

    @Test
    fun `DDD diferente e outro numero`() {
        assertFalse(PhoneNumbers.sameNumber("+5511987654321", "+5585987654321"))
        assertFalse(PhoneNumbers.sameNumber("", ""))
        assertFalse(PhoneNumbers.sameNumber("190", "+5511987650190"))
    }

    @Test
    fun `lista tem os 67 DDDs`() = assertEquals(67, PhoneNumbers.DDD_STATES.size)
}
