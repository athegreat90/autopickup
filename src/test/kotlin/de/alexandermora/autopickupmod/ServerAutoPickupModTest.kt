package de.alexandermora.autopickupmod

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

class ServerAutoPickupModTest {

    @Test
    fun `modid constant matches expected value`() {
        assertEquals("autopickupmod", ServerAutoPickupMod.MODID)
    }

    @Test
    fun `config is registered as the type loaded on both sides (LOCAL, COMMON before FML 12), not by enum position`() {
        // Named by string on purpose: the constant is COMMON on NeoForge 26.1/26.2 and LOCAL on 26.3, so a literal would not compile on both.
        assertTrue(ServerAutoPickupMod.configType()?.name in setOf("LOCAL", "COMMON"))
    }
}
