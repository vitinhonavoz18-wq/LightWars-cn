package com.lightwars.ar

import org.junit.Assert.*
import org.junit.Test

class MessageTest {
    @Test fun roundTripAllMessages() {
        val all = listOf(
            Message.Hello("Ana"), Message.Hit(12, false), Message.Hit(24, true),
            Message.Flash, Message.HealthUpdate(76), Message.Defeated, Message.Rematch
        )
        all.forEach { assertEquals(it, Message.decode(it.encode())) }
    }

    @Test fun nameIsSanitized() {
        assertEquals("abc", (Message.decode(Message.Hello("a|b|c").encode()) as Message.Hello).name)
        assertEquals("Jogador", Message.sanitize("   "))
        assertEquals(Message.MAX_NAME, Message.sanitize("x".repeat(50)).length)
    }

    @Test fun rejectsInvalidMessages() {
        assertNull(Message.decode(""))
        assertNull(Message.decode("HIT|abc|0"))
        assertNull(Message.decode("HIT|999|1"))
        assertNull(Message.decode("HIT|0|0"))
        assertNull(Message.decode("HP|-5"))
        assertNull(Message.decode("HP|101"))
        assertNull(Message.decode("XYZ"))
    }
}
