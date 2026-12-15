package de.alexandermora.autopickupmod

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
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

    @Test
    fun `pick takes LOCAL or COMMON wherever it sits and never SYNCED or STARTUP`() {
        val name: (String) -> String = { it }

        assertEquals("COMMON", ServerAutoPickupMod.pick(listOf("SYNCED", "COMMON", "STARTUP"), name))
        assertEquals("LOCAL", ServerAutoPickupMod.pick(listOf("CLIENT", "LOCAL", "SYNCED"), name))
        assertEquals("LOCAL", ServerAutoPickupMod.pick(listOf("LOCAL", "COMMON"), name))
    }

    @Test
    fun `pick returns null when no entry is loaded on both sides without syncing`() {
        assertNull(ServerAutoPickupMod.pick(listOf("SYNCED", "STARTUP", "CLIENT")) { it })
        assertNull(ServerAutoPickupMod.pick(emptyList<String>()) { it })
    }
}
