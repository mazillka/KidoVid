package com.kidovid.offlinevideoplayer.data.manager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentPinTest {
    @Test
    fun `correct pin matches and wrong pin does not`() {
        val stored = ParentPin.create("1234")

        assertTrue(ParentPin.matches("1234", stored))
        assertFalse(ParentPin.matches("1235", stored))
    }

    @Test
    fun `stored value never contains the pin and differs per salt`() {
        val first = ParentPin.create("1234")
        val second = ParentPin.create("1234")

        assertFalse(first.contains("1234"))
        assertNotEquals(first, second)
    }

    @Test
    fun `corrupt stored values never match`() {
        assertFalse(ParentPin.matches("1234", ""))
        assertFalse(ParentPin.matches("1234", "zz:zz"))
        assertFalse(ParentPin.matches("1234", "abcd"))
    }

    @Test
    fun `only four digit pins are valid`() {
        assertTrue(ParentPin.isValid("0420"))
        assertFalse(ParentPin.isValid("123"))
        assertFalse(ParentPin.isValid("12a4"))
        assertEquals(4, ParentPin.LENGTH)
    }
}
