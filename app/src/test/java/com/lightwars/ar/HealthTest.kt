package com.lightwars.ar

import org.junit.Assert.*
import org.junit.Test

class HealthTest {
    @Test fun bodyShotsKillInNineHits() {
        val h = Health()
        repeat(8) { h.takeDamage(GameRules.damageFor(LockType.BODY)) }
        assertFalse(h.isDead)
        assertEquals(4, h.hp)
        h.takeDamage(GameRules.damageFor(LockType.BODY))
        assertTrue(h.isDead)
        assertEquals(0, h.hp)
    }

    @Test fun headshotDoesDoubleDamage() {
        assertEquals(24, GameRules.damageFor(LockType.HEAD))
        assertEquals(12, GameRules.damageFor(LockType.BODY))
        assertEquals(0, GameRules.damageFor(LockType.NONE))
    }

    @Test fun resetRestoresFullHp() {
        val h = Health()
        h.takeDamage(500)
        assertEquals(0, h.hp)
        h.takeDamage(-10)
        assertEquals(0, h.hp)
        h.reset()
        assertEquals(GameRules.MAX_HP, h.hp)
    }
}
